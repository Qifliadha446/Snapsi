package com.snapsi.booth.data.repo

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.snapsi.booth.AppContainer
import com.snapsi.booth.core.readiness.ReadinessInput
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.time.ZoneId

/** Gathers the V1 readiness facts from the device (printer, test print, paper, Wi-Fi download, camera, storage, battery). */
class ReadinessChecker(private val context: Context, private val container: AppContainer) {

    suspend fun gather(): ReadinessInput = withContext(Dispatchers.IO) {
        val device = container.settings.current()
        if (device.printer.isSetUp && !container.printQueue.status.value.connected) {
            withTimeoutOrNull(10_000) { runCatching { container.printQueue.warmUp() } }
        }
        val printer = container.printQueue.status.value
        val ip = container.share.network.localIpv4()
        val download = if (ip == null) false else downloadTest()
        val camPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val cameras = runCatching { (context.getSystemService(Context.CAMERA_SERVICE) as CameraManager).cameraIdList.size }.getOrDefault(0)
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        ReadinessInput(
            printerSetUp = device.printer.isSetUp,
            printerConnected = printer.connected,
            lastTestPrintAt = device.lastTestPrintAt,
            stripsLeft = device.stripsLeft,
            hasWifiAddress = ip != null,
            downloadTestOk = download,
            cameraPermission = camPerm,
            cameraCount = cameras,
            freeBytes = container.files.freeBytes(),
            batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else 100,
            charging = plugged || status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            now = System.currentTimeMillis(),
            zone = ZoneId.systemDefault(),
            spareRolls = device.spareRolls,
            paperLow = device.paperLow,
            paperWarnAt = device.paperLowStrips,
        )
    }

    /** 1.1.0 "Acara" group for the active event: its config and facts, or null without an active event. */
    suspend fun gatherEvent(): Pair<Event, com.snapsi.booth.core.setup.SetupFacts>? {
        val id = container.settings.current().activeEventId ?: return null
        val e = container.events.get(id) ?: return null
        return e to container.setupFacts(e)
    }

    /** Asks the booth's own download server for its test page, the way a guest phone would. */
    private suspend fun downloadTest(): Boolean {
        val url = runCatching { container.share.testLink() }.getOrNull() ?: return false
        return runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 3000; c.readTimeout = 3000
            try { c.responseCode in 200..299 } finally { c.disconnect() }
        }.onFailure { AppLog.w("Readiness", "Download test failed", it) }.getOrDefault(false)
    }
}
