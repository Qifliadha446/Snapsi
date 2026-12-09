package com.snapsi.booth.core.id

import java.security.SecureRandom

/**
 * ULID: 48-bit millisecond time + 80 random bits, Crockford base32 (26 chars).
 * Monotonic within one process: ids created in the same millisecond increment the random part,
 * so ordering by id matches creation order even if the clock stands still (F32 edge cases).
 */
object Ulid {
    private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    private val random = SecureRandom()
    private var lastTime = -1L
    private val lastRandom = ByteArray(10)

    @Synchronized
    fun next(nowMs: Long = System.currentTimeMillis()): String {
        if (nowMs <= lastTime) {
            increment(lastRandom)
        } else {
            lastTime = nowMs
            random.nextBytes(lastRandom)
        }
        return encode(lastTime, lastRandom)
    }

    fun encode(timeMs: Long, randomness: ByteArray): String {
        require(randomness.size == 10)
        val out = CharArray(26)
        var t = timeMs
        for (i in 9 downTo 0) {
            out[i] = ALPHABET[(t and 31).toInt()]
            t = t ushr 5
        }
        var bitBuffer = 0L
        var bits = 0
        var pos = 10
        for (b in randomness) {
            bitBuffer = (bitBuffer shl 8) or (b.toLong() and 0xFF)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                out[pos++] = ALPHABET[((bitBuffer ushr bits) and 31).toInt()]
            }
        }
        return String(out)
    }

    fun timeOf(ulid: String): Long {
        var t = 0L
        for (i in 0 until 10) t = (t shl 5) or ALPHABET.indexOf(ulid[i].uppercaseChar()).toLong()
        return t
    }

    private fun increment(bytes: ByteArray) {
        for (i in bytes.indices.reversed()) {
            val v = (bytes[i].toInt() and 0xFF) + 1
            bytes[i] = v.toByte()
            if (v <= 0xFF) return
        }
    }
}
