package com.snapsi.booth.core.filter

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** Colour filters for the colour output (Round A). Thermal printing always converts to dithered B&W. */
@Serializable
enum class PhotoFilter {
    @SerialName("none") NONE,
    @SerialName("bw") BW,
    @SerialName("sepia") SEPIA,
    @SerialName("highContrast") HIGH_CONTRAST,
    @SerialName("faded") FADED,
}

/**
 * Colour maths as 4×5 matrices in Android `ColorMatrix` order (row-major, rows R, G, B, A; columns
 * r, g, b, a, offset with the offset in 0–255 units). Pure Kotlin so it is unit-tested; the compositor
 * hands [matrix] to `ColorMatrixColorFilter`.
 */
object FilterMath {
    /** Rec. 601 luma weights. */
    const val LR = 0.299f
    const val LG = 0.587f
    const val LB = 0.114f

    /** High-contrast slope; pivots around mid-grey 128. */
    const val CONTRAST = 1.5f
    /** Faded film: saturation, tone range compression and lifted blacks with a warm tint. */
    const val FADE_SATURATION = 0.75f
    const val FADE_SCALE = 0.8f
    val FADE_OFFSET = floatArrayOf(38f, 32f, 24f)

    val IDENTITY = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    fun matrix(filter: PhotoFilter): FloatArray = when (filter) {
        PhotoFilter.NONE -> IDENTITY.copyOf()
        PhotoFilter.BW -> saturation(0f)
        PhotoFilter.SEPIA -> floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        PhotoFilter.HIGH_CONTRAST -> {
            val o = 128f * (1f - CONTRAST)
            concat(
                floatArrayOf(
                    CONTRAST, 0f, 0f, 0f, o,
                    0f, CONTRAST, 0f, 0f, o,
                    0f, 0f, CONTRAST, 0f, o,
                    0f, 0f, 0f, 1f, 0f,
                ),
                saturation(1.15f),
            )
        }
        PhotoFilter.FADED -> concat(
            floatArrayOf(
                FADE_SCALE, 0f, 0f, 0f, FADE_OFFSET[0],
                0f, FADE_SCALE, 0f, 0f, FADE_OFFSET[1],
                0f, 0f, FADE_SCALE, 0f, FADE_OFFSET[2],
                0f, 0f, 0f, 1f, 0f,
            ),
            saturation(FADE_SATURATION),
        )
    }

    /** Saturation matrix: 0 = grey (luma), 1 = unchanged, > 1 = more saturated. */
    fun saturation(s: Float): FloatArray {
        val ir = (1 - s) * LR
        val ig = (1 - s) * LG
        val ib = (1 - s) * LB
        return floatArrayOf(
            ir + s, ig, ib, 0f, 0f,
            ir, ig + s, ib, 0f, 0f,
            ir, ig, ib + s, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /** a ∘ b: applies [b] first, then [a] (same as `ColorMatrix.setConcat(a, b)`). */
    fun concat(a: FloatArray, b: FloatArray): FloatArray {
        require(a.size == 20 && b.size == 20)
        val out = FloatArray(20)
        for (row in 0 until 4) {
            for (col in 0 until 5) {
                var v = 0f
                for (k in 0 until 4) v += a[row * 5 + k] * b[k * 5 + col]
                if (col == 4) v += a[row * 5 + 4]
                out[row * 5 + col] = v
            }
        }
        return out
    }

    /** Applies [m] to one opaque pixel (0–255 channels), clamped, like Android does. */
    fun apply(m: FloatArray, r: Int, g: Int, b: Int): IntArray {
        fun ch(row: Int): Int {
            val v = m[row * 5] * r + m[row * 5 + 1] * g + m[row * 5 + 2] * b + m[row * 5 + 3] * 255 + m[row * 5 + 4]
            return v.roundToInt().coerceIn(0, 255)
        }
        return intArrayOf(ch(0), ch(1), ch(2))
    }

    /** Applies [m] to packed ARGB pixels in place (used for previews and tests). */
    fun applyArgb(m: FloatArray, pixels: IntArray) {
        for (i in pixels.indices) {
            val p = pixels[i]
            val out = apply(m, (p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF)
            pixels[i] = (p and 0xFF000000.toInt()) or (out[0] shl 16) or (out[1] shl 8) or out[2]
        }
    }
}
