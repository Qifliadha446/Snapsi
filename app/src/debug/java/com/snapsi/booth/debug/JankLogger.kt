package com.snapsi.booth.debug

import android.app.Activity
import android.util.Log
import androidx.metrics.performance.JankStats
import com.snapsi.booth.ui.nav.ScreenTracker

/**
 * Debug builds only (phone polish round): JankStats frame logging. Every janky frame is logged with the screen
 * it happened on (tag "SnapsiJank"); every 10 s a summary per screen: frames, janky frames, %.
 * Watch with: adb logcat -s SnapsiJank
 * Installed by MainActivity through reflection when BuildConfig.DEBUG, so release builds carry none of it.
 */
object JankLogger {
    private const val TAG = "SnapsiJank"
    private var stats: JankStats? = null
    private val frames = HashMap<String, IntArray>() // screen -> [total, janky]
    private var lastSummary = 0L

    @JvmStatic
    fun install(activity: Activity) {
        stats = JankStats.createAndTrack(activity.window) { f ->
            val screen = ScreenTracker.current
            val c = frames.getOrPut(screen) { IntArray(2) }
            c[0]++
            if (f.isJank) {
                c[1]++
                Log.w(TAG, "jank on $screen: ${f.frameDurationUiNanos / 1_000_000} ms")
            }
            val now = f.frameStartNanos / 1_000_000
            if (now - lastSummary > 10_000) {
                lastSummary = now
                frames.forEach { (s, v) -> if (v[0] > 0) Log.i(TAG, "summary $s: ${v[0]} frames, ${v[1]} janky (${v[1] * 100 / v[0]} %)") }
                frames.clear()
            }
        }
        Log.i(TAG, "JankStats tracking on")
    }

    @JvmStatic
    fun setEnabled(on: Boolean) { stats?.isTrackingEnabled = on }
}
