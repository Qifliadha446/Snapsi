package com.snapsi.booth.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.snapsi.booth.core.capture.ImageSizing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A saved shot (F10 per-shot outputs). */
@kotlinx.serialization.Serializable
data class ShotFile(
    val path: String,
    val thumbPath: String,
    val fileName: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val captureTime: Long,
)

/**
 * CameraX binding (Preview + ImageCapture in maximise-quality mode, highest 4:3 resolution; D31) and the
 * still pipeline: decode, rotate upright, never mirror, cap the long edge, save JPEG 90 + 400×400 thumbnail.
 */
@SuppressLint("UnsafeOptInUsageError")
@OptIn(ExperimentalCamera2Interop::class)
class CaptureEngine(private val context: Context) {
    private var provider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var preview: Preview? = null
    private var analysis: ImageAnalysis? = null
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var frameSink: ((Bitmap) -> Unit)? = null

    /**
     * Binds the preview plus either ImageCapture (photo mode) or ImageAnalysis frames ([frames] = true, GIF and
     * boomerang: ~960×720 RGBA frames; avoids a third use case that low-end devices can't combine).
     */
    suspend fun bind(owner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider, option: CameraOption, frames: Boolean = false) {
        val p = cameraProvider(context)
        provider = p
        val selector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
            .build()
        val previewBuilder = Preview.Builder().setResolutionSelector(
            ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build(),
        )
        val captureBuilder = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setResolutionSelector(selector)
        // Physical lens selection needs Android 9+; older devices use the logical camera.
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            option.physicalId?.let { pid ->
                Camera2Interop.Extender(previewBuilder).setPhysicalCameraId(pid)
                Camera2Interop.Extender(captureBuilder).setPhysicalCameraId(pid)
            }
        }
        val pv = previewBuilder.build().also { it.surfaceProvider = surfaceProvider }
        p.unbindAll()
        if (frames) {
            val an = ImageAnalysis.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                        .setResolutionStrategy(ResolutionStrategy(android.util.Size(960, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                        .build(),
                )
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
            an.setAnalyzer(analysisExecutor) { img ->
                img.use { proxy ->
                    val sink = frameSink ?: return@use
                    val bmp = runCatching { upright(proxy.toBitmap(), proxy.imageInfo.rotationDegrees) }.getOrNull() ?: return@use
                    sink(bmp)
                }
            }
            p.bindToLifecycle(owner, CameraCatalog.selectorFor(option), pv, an)
            analysis = an
            imageCapture = null
        } else {
            val capture = captureBuilder.build()
            p.bindToLifecycle(owner, CameraCatalog.selectorFor(option), pv, capture)
            imageCapture = capture
            analysis = null
        }
        preview = pv
    }

    /** Releases only this engine's use cases, so a preview bound elsewhere (welcome screen) keeps running. */
    fun unbind() {
        frameSink = null
        val p = provider ?: return
        listOfNotNull(preview, imageCapture, analysis).forEach { uc -> runCatching { p.unbind(uc) } }
        preview = null
        imageCapture = null
        analysis = null
    }

    /** Unbinds and stops the analysis thread; the engine can't be used afterwards. */
    fun release() {
        unbind()
        analysisExecutor.shutdown()
    }

    /** The next upright camera frame (GIF mode). */
    suspend fun grabFrame(timeoutMs: Long = 3000): Bitmap {
        if (analysis == null) error("Frames not bound")
        return kotlinx.coroutines.withTimeout(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                frameSink = { bmp ->
                    frameSink = null
                    if (cont.isActive) cont.resume(bmp) else bmp.recycle()
                }
                cont.invokeOnCancellation { frameSink = null }
            }
        }
    }

    /**
     * Records frames for [durationMs] at about [fps] (boomerang). Each frame is handed to [onFrame] on the
     * analysis thread and recycled afterwards, so memory stays flat.
     */
    suspend fun recordFrames(durationMs: Long, fps: Int, onFrame: (Bitmap, Int) -> Unit): Int {
        if (analysis == null) error("Frames not bound")
        val minGapNs = 1_000_000_000L / fps
        var last = 0L
        var count = 0
        frameSink = { bmp ->
            val now = System.nanoTime()
            if (now - last >= minGapNs) {
                last = now
                runCatching { onFrame(bmp, count) }.onSuccess { count++ }
            }
            bmp.recycle()
        }
        try {
            kotlinx.coroutines.delay(durationMs)
        } finally {
            frameSink = null
        }
        return count
    }

    private fun upright(src: Bitmap, rotation: Int): Bitmap {
        if (rotation == 0) return src
        val m = Matrix().apply { postRotate(rotation.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true).also { if (it !== src) src.recycle() }
    }

    /** Takes one still and returns the JPEG bytes and the rotation needed to make it upright. */
    suspend fun takeJpeg(): Pair<ByteArray, Int> {
        val capture = imageCapture ?: error("Camera not bound")
        val image: ImageProxy = suspendCancellableCoroutine { cont ->
            capture.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) = cont.resume(image)
                override fun onError(exception: ImageCaptureException) = cont.resumeWithException(exception)
            })
        }
        return image.use {
            val buf = it.planes[0].buffer
            val bytes = ByteArray(buf.remaining()).also { b -> buf.get(b) }
            bytes to it.imageInfo.rotationDegrees
        }
    }

    companion object {
        /**
         * Decodes, rotates and saves a shot. Throws when the JPEG can't be decoded (counts as a capture failure).
         */
        suspend fun saveShot(jpeg: ByteArray, rotation: Int, dir: File, thumbDir: File, now: Long = System.currentTimeMillis()): ShotFile =
            withContext(Dispatchers.IO) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("JPEG decode failed")
                val opts = BitmapFactory.Options().apply { inSampleSize = ImageSizing.sampleSize(bounds.outWidth, bounds.outHeight) }
                val decoded = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, opts) ?: error("JPEG decode failed")
                val (tw, th) = ImageSizing.capped(decoded.width, decoded.height)
                val m = Matrix()
                if (tw != decoded.width) m.postScale(tw.toFloat() / decoded.width, th.toFloat() / decoded.height)
                if (rotation != 0) m.postRotate(rotation.toFloat())
                val upright = if (m.isIdentity) decoded else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
                if (upright !== decoded) decoded.recycle()

                val name = fileNameFor(now)
                val file = File(dir.apply { mkdirs() }, name)
                FileOutputStream(file).use { upright.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                val thumb = File(thumbDir.apply { mkdirs() }, "t_$name")
                writeSquareThumb(upright, thumb)
                val w = upright.width
                val h = upright.height
                upright.recycle()
                ShotFile(file.absolutePath, thumb.absolutePath, name, w, h, file.length(), now)
            }

        fun writeSquareThumb(src: Bitmap, out: File) {
            val (l, t, side) = ImageSizing.centreSquare(src.width, src.height)
            val sq = Bitmap.createBitmap(src, l, t, side, side)
            val scaled = Bitmap.createScaledBitmap(sq, ImageSizing.THUMB_SIZE, ImageSizing.THUMB_SIZE, true)
            FileOutputStream(out).use { scaled.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            if (scaled !== sq) scaled.recycle()
            if (sq !== src) sq.recycle()
        }

        /** Capture timestamp to the millisecond (F10 file naming). */
        fun fileNameFor(now: Long): String =
            java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS", java.util.Locale.US).format(java.util.Date(now)) + ".jpg"
    }
}
