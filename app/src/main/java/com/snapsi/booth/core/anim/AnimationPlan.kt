package com.snapsi.booth.core.anim

import kotlin.math.roundToInt

/**
 * Timing for GIF and boomerang modes (F10 later-stage modes, Round A design choices; see DECISIONS D95–D96).
 * GIF: a few stills a second apart, shown 0.5 s each. Boomerang: ~2 s of frames played forward then backward.
 */
object AnimationPlan {
    const val GIF_FRAMES = 4
    const val GIF_BETWEEN_MS = 1_000L
    const val GIF_FRAME_MS = 500

    const val BOOMERANG_RECORD_MS = 2_000L
    const val BOOMERANG_FPS = 15

    /** MP4 output frame rate and how often the sequence repeats inside the clip. */
    const val MP4_FPS = 15
    const val MP4_LOOPS = 3

    /** Output sizes (3:4 portrait). The GIF is smaller to keep the download light. */
    const val VIDEO_W = 720
    const val VIDEO_H = 960
    const val GIF_W = 360
    const val GIF_H = 480

    /** Frame order: GIF plays the stills in order. */
    fun gifOrder(n: Int): List<Int> = (0 until n).toList()

    /** Boomerang ping-pong without repeating the turn-around frames: 0..n-1, n-2..1. */
    fun boomerangOrder(n: Int): List<Int> = when {
        n <= 0 -> emptyList()
        n == 1 -> listOf(0)
        else -> (0 until n).toList() + (n - 2 downTo 1).toList()
    }

    /** GIF delay per frame in 1/100 s. */
    fun gifDelayCs(boomerang: Boolean): Int =
        if (boomerang) (100.0 / BOOMERANG_FPS).roundToInt().coerceAtLeast(2) else GIF_FRAME_MS / 10

    /**
     * MP4 frame list: each entry of [order] is held for [frameMs] at [fps] (at least one frame), and the
     * whole sequence repeats [loops] times.
     */
    fun mp4Frames(order: List<Int>, frameMs: Int, fps: Int = MP4_FPS, loops: Int = MP4_LOOPS): List<Int> {
        val hold = (frameMs * fps / 1000.0).roundToInt().coerceAtLeast(1)
        val one = order.flatMap { i -> List(hold) { i } }
        return List(loops.coerceAtLeast(1)) { one }.flatten()
    }

    /** Presentation time of output frame [i] in microseconds. */
    fun ptsUs(i: Int, fps: Int = MP4_FPS): Long = i * 1_000_000L / fps

    /** Centre crop of a w×h frame to the 3:4 output aspect: returns left, top, width, height. */
    fun cropTo3x4(w: Int, h: Int): IntArray {
        return if (w * 4 > h * 3) {
            val cw = h * 3 / 4
            intArrayOf((w - cw) / 2, 0, cw, h)
        } else {
            val ch = w * 4 / 3
            intArrayOf(0, (h - ch) / 2, w, ch)
        }
    }
}

/** ARGB → I420 (BT.601 limited range), used to feed the H.264 encoder. */
object Yuv {
    fun y(r: Int, g: Int, b: Int): Int = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
    fun u(r: Int, g: Int, b: Int): Int = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
    fun v(r: Int, g: Int, b: Int): Int = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128

    /** Planar Y (w×h), U and V (w/2 × h/2, top-left sample of each 2×2 block). [w] and [h] must be even. */
    fun argbToI420(argb: IntArray, w: Int, h: Int): Triple<ByteArray, ByteArray, ByteArray> {
        require(w % 2 == 0 && h % 2 == 0 && argb.size == w * h)
        val yp = ByteArray(w * h)
        val up = ByteArray(w * h / 4)
        val vp = ByteArray(w * h / 4)
        for (j in 0 until h) for (i in 0 until w) {
            val p = argb[j * w + i]
            val r = (p shr 16) and 0xFF; val g = (p shr 8) and 0xFF; val b = p and 0xFF
            yp[j * w + i] = y(r, g, b).toByte()
            if (j % 2 == 0 && i % 2 == 0) {
                val k = (j / 2) * (w / 2) + i / 2
                up[k] = u(r, g, b).toByte()
                vp[k] = v(r, g, b).toByte()
            }
        }
        return Triple(yp, up, vp)
    }
}
