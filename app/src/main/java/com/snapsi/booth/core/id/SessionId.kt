package com.snapsi.booth.core.id

import java.security.SecureRandom

/** Random 10-character guest-session id (F10 step 2). */
object SessionId {
    private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
    private val random = SecureRandom()

    fun next(): String = buildString(10) { repeat(10) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }

    fun isValid(id: String): Boolean = id.length == 10 && id.all { it in ALPHABET }
}

/** Unguessable tokens (128 bits, lowercase base32, 26 chars) for offline-QR share links (F18, D61). */
object Tokens {
    private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz234567"
    private val random = SecureRandom()

    fun next(): String {
        val bytes = ByteArray(16).also { random.nextBytes(it) }
        val sb = StringBuilder(26)
        var buffer = 0
        var bits = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                sb.append(ALPHABET[(buffer ushr bits) and 31])
            }
        }
        if (bits > 0) sb.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return sb.toString()
    }

    fun isWellFormed(token: String): Boolean = token.length == 26 && token.all { it in ALPHABET }
}
