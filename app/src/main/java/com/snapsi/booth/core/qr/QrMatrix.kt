package com.snapsi.booth.core.qr

import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder

/** A QR code as a square grid of modules (true = dark), including the quiet zone. */
class QrMatrix(val size: Int, private val bits: BooleanArray) {
    operator fun get(x: Int, y: Int): Boolean = bits[y * size + x]

    companion object {
        /** Encodes [text] (UTF-8) with error-correction [ec] ('L','M','Q','H') and a quiet zone in modules. */
        fun encode(text: String, ec: Char = 'M', quietZone: Int = 2): QrMatrix {
            val level = when (ec.uppercaseChar()) {
                'L' -> ErrorCorrectionLevel.L
                'Q' -> ErrorCorrectionLevel.Q
                'H' -> ErrorCorrectionLevel.H
                else -> ErrorCorrectionLevel.M
            }
            val code = Encoder.encode(text, level, mapOf(EncodeHintType.CHARACTER_SET to "UTF-8"))
            val m = code.matrix
            val q = quietZone.coerceAtLeast(0)
            val size = m.width + 2 * q
            val bits = BooleanArray(size * size)
            for (y in 0 until m.height) for (x in 0 until m.width) {
                if (m.get(x, y).toInt() == 1) bits[(y + q) * size + (x + q)] = true
            }
            return QrMatrix(size, bits)
        }
    }
}
