package com.snapsi.booth.core.print

import kotlin.math.pow

/**
 * Strip → printer bits (F41 image pipeline), on plain arrays so it is unit-testable.
 * Grey values are 0 (black) … 255 (white).
 */
object ThermalImage {

    /** Luminance 0.299R + 0.587G + 0.114B, with alpha composited over white (transparent → white). */
    fun toGrey(argb: IntArray): FloatArray = FloatArray(argb.size) { i ->
        val c = argb[i]
        val a = (c ushr 24) and 0xFF
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        val lum = 0.299f * r + 0.587f * g + 0.114f * b
        val alpha = a / 255f
        lum * alpha + 255f * (1f - alpha)
    }

    /**
     * Tone curve: brightness (−50…+50, % of full range), contrast around mid-grey, then gamma (1.0–2.2;
     * > 1 lightens mid-tones, which thermal paper prints too dark). In place; returns [grey].
     */
    fun applyTone(grey: FloatArray, brightness: Int, contrast: Float, gamma: Float): FloatArray {
        val add = brightness * 2.55f
        val invGamma = 1.0 / gamma.coerceAtLeast(0.1f)
        for (i in grey.indices) {
            var v = grey[i] + add
            v = (v - 128f) * contrast + 128f
            v = v.coerceIn(0f, 255f)
            if (gamma != 1f) v = (255.0 * (v / 255.0).pow(invGamma)).toFloat()
            grey[i] = v
        }
        return grey
    }

    /** Dithers to 1 bit (true = black). Error-diffusion methods use serpentine scanning. Does not modify [grey]. */
    fun dither(grey: FloatArray, width: Int, height: Int, method: DitherMethod): BooleanArray {
        require(grey.size == width * height)
        val out = BooleanArray(grey.size)
        if (method == DitherMethod.THRESHOLD) {
            for (i in grey.indices) out[i] = grey[i] < 128f
            return out
        }
        val buf = grey.copyOf()
        for (y in 0 until height) {
            val ltr = y % 2 == 0
            var x = if (ltr) 0 else width - 1
            val dir = if (ltr) 1 else -1
            repeat(width) {
                val i = y * width + x
                val old = buf[i]
                val black = old < 128f
                out[i] = black
                val err = old - (if (black) 0f else 255f)
                when (method) {
                    DitherMethod.FLOYD_STEINBERG -> {
                        spread(buf, width, height, x + dir, y, err * 7f / 16f)
                        spread(buf, width, height, x - dir, y + 1, err * 3f / 16f)
                        spread(buf, width, height, x, y + 1, err * 5f / 16f)
                        spread(buf, width, height, x + dir, y + 1, err * 1f / 16f)
                    }
                    DitherMethod.ATKINSON -> {
                        val e = err / 8f // only 6/8 of the error is diffused: lighter result
                        spread(buf, width, height, x + dir, y, e)
                        spread(buf, width, height, x + 2 * dir, y, e)
                        spread(buf, width, height, x - dir, y + 1, e)
                        spread(buf, width, height, x, y + 1, e)
                        spread(buf, width, height, x + dir, y + 1, e)
                        spread(buf, width, height, x, y + 2, e)
                    }
                    DitherMethod.THRESHOLD -> Unit
                }
                x += dir
            }
        }
        return out
    }

    private fun spread(buf: FloatArray, w: Int, h: Int, x: Int, y: Int, e: Float) {
        if (x < 0 || x >= w || y < 0 || y >= h) return
        buf[y * w + x] += e
    }

    /**
     * Packs bits into printer rows: 1 = black, 8 pixels per byte, MSB = leftmost. Each row is
     * [rowBytes] bytes (72 for 576 dots); pixels beyond [width] are white, a narrower image is left-aligned.
     */
    fun pack(bits: BooleanArray, width: Int, height: Int, rowBytes: Int): ByteArray {
        val out = ByteArray(rowBytes * height)
        val w = minOf(width, rowBytes * 8)
        for (y in 0 until height) {
            val rowOff = y * rowBytes
            val src = y * width
            for (x in 0 until w) {
                if (bits[src + x]) {
                    val idx = rowOff + (x ushr 3)
                    out[idx] = (out[idx].toInt() or (0x80 ushr (x and 7))).toByte()
                }
            }
        }
        return out
    }

    /** Full pipeline: ARGB pixels of an image already scaled to the paper width → packed rows. */
    fun process(argb: IntArray, width: Int, height: Int, tuning: ThermalTuning, rowBytes: Int): Pair<BooleanArray, ByteArray> {
        val grey = applyTone(toGrey(argb), tuning.effectiveBrightness(), tuning.contrast, tuning.gamma)
        val bits = dither(grey, width, height, tuning.dither)
        return bits to pack(bits, width, height, rowBytes)
    }
}
