package com.snapsi.booth.core.trigger

import kotlin.math.sqrt

/**
 * Gyroscope trigger (F07). Fires when the rotation rate reaches a threshold set by [sensitivity] (0..1,
 * default 0.5 as observed), then waits [cooldownMs] before it can fire again. It arms only [armMs] after
 * start, so the tap that opened the screen doesn't count.
 */
class MotionDetector(sensitivity: Float, private val cooldownMs: Long = 5_000L, private val armMs: Long = 1_000L) {
    /** rad/s: 0 → 4.0 (hard), 0.5 → 2.4, 1 → 0.8 (easy). */
    val threshold: Float = MAX_THRESHOLD - (MAX_THRESHOLD - MIN_THRESHOLD) * sensitivity.coerceIn(0f, 1f)
    private var startedAt = -1L
    private var lastFired = Long.MIN_VALUE / 2

    fun onSample(x: Float, y: Float, z: Float, timeMs: Long): Boolean {
        if (startedAt < 0) startedAt = timeMs
        if (timeMs - startedAt < armMs) return false
        if (timeMs - lastFired < cooldownMs) return false
        val m = sqrt(x * x + y * y + z * z)
        if (m < threshold) return false
        lastFired = timeMs
        return true
    }

    companion object {
        const val MAX_THRESHOLD = 4.0f
        const val MIN_THRESHOLD = 0.8f
    }
}
