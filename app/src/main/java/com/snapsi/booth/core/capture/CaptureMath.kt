package com.snapsi.booth.core.capture

import com.snapsi.booth.core.event.CaptureConfig
import kotlin.math.ceil
import kotlin.math.max

/** Timing plan for the shot loop (F10 step 7; values in seconds in settings, used in ms). */
data class ShotPlan(val firstDelayMs: Long, val betweenDelayMs: Long, val displayMs: Long) {
    fun delayBefore(shotIndex: Int): Long = if (shotIndex == 0) firstDelayMs else betweenDelayMs

    companion object {
        fun from(c: CaptureConfig) = ShotPlan(
            firstDelayMs = c.firstDelaySec * 1000L,
            betweenDelayMs = c.betweenDelaySec * 1000L,
            // "Time to show each shot", 0 means 1 s (F10 step 7.4).
            displayMs = if (c.displaySec <= 0) 1000L else c.displaySec * 1000L,
        )
    }
}

/** Countdown tick values, updated every 100 ms (F10 step 7.1). */
object Countdown {
    const val TICK_MS = 100L

    /** Whole seconds remaining, rounded up (4.01 s -> 5; 0 -> 0). */
    fun secondsLeft(totalMs: Long, elapsedMs: Long): Int {
        val left = (totalMs - elapsedMs).coerceAtLeast(0)
        return ceil(left / 1000.0).toInt()
    }

    /** Fraction of the countdown that has elapsed, 0..1. A zero-length countdown is complete. */
    fun progress(totalMs: Long, elapsedMs: Long): Float =
        if (totalMs <= 0) 1f else (elapsedMs.toFloat() / totalMs).coerceIn(0f, 1f)

    /** Tick times from 0 to totalMs inclusive, in TICK_MS steps. */
    fun ticks(totalMs: Long): List<Long> {
        if (totalMs <= 0) return listOf(0L)
        val out = ArrayList<Long>()
        var t = 0L
        while (t < totalMs) { out += t; t += TICK_MS }
        out += totalMs
        return out
    }
}

/** Image size helpers for the capture pipeline (D31). */
object ImageSizing {
    const val MAX_LONG_EDGE = 4000
    const val THUMB_SIZE = 400

    /** Largest power-of-two sample size that keeps the long edge >= maxEdge (decoding stays above the cap, then scales). */
    fun sampleSize(width: Int, height: Int, maxEdge: Int = MAX_LONG_EDGE): Int {
        val long = max(width, height)
        var s = 1
        while (long / (s * 2) >= maxEdge) s *= 2
        return s
    }

    /** Target size after capping the long edge, keeping aspect ratio. */
    fun capped(width: Int, height: Int, maxEdge: Int = MAX_LONG_EDGE): Pair<Int, Int> {
        val long = max(width, height)
        if (long <= maxEdge) return width to height
        val scale = maxEdge.toDouble() / long
        return max(1, Math.round(width * scale).toInt()) to max(1, Math.round(height * scale).toInt())
    }

    /** Centre square crop of a w×h image: returns (left, top, side). */
    fun centreSquare(width: Int, height: Int): Triple<Int, Int, Int> {
        val side = minOf(width, height)
        return Triple((width - side) / 2, (height - side) / 2, side)
    }

    /** Size after rotating by a multiple of 90 degrees. */
    fun rotated(width: Int, height: Int, degrees: Int): Pair<Int, Int> =
        if (((degrees % 360) + 360) % 180 == 90) height to width else width to height
}
