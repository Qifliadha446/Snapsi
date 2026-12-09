package com.snapsi.booth.core.assets

import java.io.InputStream
import java.security.MessageDigest

/** Asset store rules (F05): content sniffing, size limits, hashing. */
object AssetRules {
    enum class Category(val key: String, val maxBytes: Long, val types: Set<String>) {
        BACKGROUND("background", 20L * 1024 * 1024, setOf("jpg", "png", "webp")),
        OVERLAY("overlay", 10L * 1024 * 1024, setOf("png", "webp")),
        FONT("font", 5L * 1024 * 1024, setOf("ttf", "otf")),
    }

    const val MAX_LONG_EDGE = 8000
    const val DOWNSCALE_TO = 4096

    /** Detects the real type from the first bytes, not the extension. */
    fun sniff(head: ByteArray): String? {
        fun at(i: Int) = if (i < head.size) head[i].toInt() and 0xFF else -1
        return when {
            at(0) == 0xFF && at(1) == 0xD8 && at(2) == 0xFF -> "jpg"
            at(0) == 0x89 && at(1) == 0x50 && at(2) == 0x4E && at(3) == 0x47 -> "png"
            at(0) == 'R'.code && at(1) == 'I'.code && at(2) == 'F'.code && at(3) == 'F'.code &&
                at(8) == 'W'.code && at(9) == 'E'.code && at(10) == 'B'.code && at(11) == 'P'.code -> "webp"
            at(0) == 0x00 && at(1) == 0x01 && at(2) == 0x00 && at(3) == 0x00 -> "ttf"
            at(0) == 'O'.code && at(1) == 'T'.code && at(2) == 'T'.code && at(3) == 'O'.code -> "otf"
            at(0) == 'P'.code && at(1) == 'K'.code && at(2) == 3 && at(3) == 4 -> "zip"
            else -> null
        }
    }

    fun mimeOf(ext: String): String = when (ext) {
        "jpg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "ttf" -> "font/ttf"
        "otf" -> "font/otf"
        else -> "application/octet-stream"
    }

    sealed interface Check {
        data object Ok : Check
        data class WrongType(val found: String?) : Check
        data class TooLarge(val bytes: Long, val max: Long) : Check
        data class TooManyPixels(val longEdge: Int) : Check
    }

    fun check(category: Category, type: String?, sizeBytes: Long, width: Int? = null, height: Int? = null): Check = when {
        type == null || type !in category.types -> Check.WrongType(type)
        sizeBytes > category.maxBytes -> Check.TooLarge(sizeBytes, category.maxBytes)
        width != null && height != null && maxOf(width, height) > MAX_LONG_EDGE -> Check.TooManyPixels(maxOf(width, height))
        else -> Check.Ok
    }

    fun needsDownscale(width: Int, height: Int): Boolean = maxOf(width, height) > DOWNSCALE_TO

    /** Copies [input] to [out] while hashing; returns the lowercase hex SHA-256 and the byte count. */
    fun copyHashing(input: InputStream, out: java.io.OutputStream): Pair<String, Long> {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
            out.write(buf, 0, n)
            total += n
        }
        return md.digest().joinToString("") { "%02x".format(it) } to total
    }

    fun sha256(input: InputStream): String = copyHashing(input, object : java.io.OutputStream() { override fun write(b: Int) = Unit; override fun write(b: ByteArray, off: Int, len: Int) = Unit }).first
}
