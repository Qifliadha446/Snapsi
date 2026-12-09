package com.snapsi.booth.camera

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.util.SizeF
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class Facing { FRONT, BACK, EXTERNAL }

/**
 * One selectable lens (F10 camera selection). [id] combines the logical camera and an optional physical
 * camera: "logicalId" or "logicalId/physicalId".
 */
data class CameraOption(
    val id: String,
    val logicalId: String,
    val physicalId: String?,
    val facing: Facing,
    val equivalentFocalMm: Int?,
    val label: String,
)

@SuppressLint("UnsafeOptInUsageError")
@OptIn(ExperimentalCamera2Interop::class)
object CameraCatalog {

    suspend fun list(context: Context): List<CameraOption> {
        val provider = cameraProvider(context)
        val out = mutableListOf<CameraOption>()
        var frontSeen = false
        for (info: CameraInfo in provider.availableCameraInfos.toList()) {
            val logicalId = runCatching { Camera2CameraInfo.from(info).cameraId }.getOrNull() ?: continue
            val facing = facingOf(info)
            // Hide auxiliary front cameras: keep only the first logical front camera (F10).
            if (facing == Facing.FRONT) {
                if (frontSeen) continue
                frontSeen = true
            }
            val focal = runCatching { equivalentFocal(Camera2CameraInfo.from(info)) }.getOrNull()
            out += CameraOption(logicalId, logicalId, null, facing, focal, labelFor(facing, focal, null))
            val physical: Set<CameraInfo> = runCatching { info.physicalCameraInfos }.getOrDefault(emptySet())
            if (physical.size > 1) {
                for (p: CameraInfo in physical.toList()) {
                    val pid = runCatching { Camera2CameraInfo.from(p).cameraId }.getOrNull() ?: continue
                    val pf = runCatching { equivalentFocal(Camera2CameraInfo.from(p)) }.getOrNull()
                    out += CameraOption("$logicalId/$pid", logicalId, pid, facing, pf, labelFor(facing, pf, pid))
                }
            }
        }
        return out
    }

    /** Default when nothing is stored (D30): front, else back, else the first one. */
    fun defaultOf(options: List<CameraOption>): CameraOption? =
        options.firstOrNull { it.facing == Facing.FRONT && it.physicalId == null }
            ?: options.firstOrNull { it.facing == Facing.BACK && it.physicalId == null }
            ?: options.firstOrNull()

    fun resolve(options: List<CameraOption>, storedId: String?): CameraOption? =
        options.firstOrNull { it.id == storedId } ?: defaultOf(options)

    fun selectorFor(option: CameraOption): CameraSelector = CameraSelector.Builder()
        .addCameraFilter { infos -> infos.filter { runCatching { Camera2CameraInfo.from(it).cameraId }.getOrNull() == option.logicalId } }
        .build()

    private fun facingOf(info: CameraInfo): Facing = when (info.lensFacing) {
        CameraSelector.LENS_FACING_FRONT -> Facing.FRONT
        CameraSelector.LENS_FACING_BACK -> Facing.BACK
        else -> Facing.EXTERNAL
    }

    private fun equivalentFocal(info: Camera2CameraInfo): Int? {
        val focals: FloatArray = info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS) ?: return null
        val sensor: SizeF = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) ?: return null
        val f = focals.firstOrNull() ?: return null
        val diag = sqrt(sensor.width * sensor.width + sensor.height * sensor.height)
        if (diag <= 0f) return null
        return (f * 43.27f / diag).roundToInt()
    }

    private fun labelFor(facing: Facing, focal: Int?, physicalId: String?): String {
        val base = when (facing) {
            Facing.FRONT -> "Front"
            Facing.BACK -> "Back"
            Facing.EXTERNAL -> "External"
        }
        val lens = focal?.let { " ${it}mm" } ?: ""
        val phys = physicalId?.let { " (lens $it)" } ?: ""
        return base + lens + phys
    }
}

/** Awaits the process camera provider without the futures-ktx dependency. */
suspend fun cameraProvider(context: Context): ProcessCameraProvider =
    kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        val f = ProcessCameraProvider.getInstance(context)
        f.addListener({
            try { cont.resumeWith(Result.success(f.get())) } catch (e: Exception) { cont.resumeWith(Result.failure(e)) }
        }, androidx.core.content.ContextCompat.getMainExecutor(context))
    }
