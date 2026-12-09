package com.snapsi.booth.core.pin

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Salted PBKDF2 hashing for the staff PIN and the recovery code (F28, D20, D22). */
object PinHasher {
    const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val RECOVERY_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
    private val random = SecureRandom()

    data class Hashed(val saltB64: String, val hashB64: String, val iterations: Int = ITERATIONS) {
        fun encode(): String = "$iterations:$saltB64:$hashB64"

        companion object {
            fun decode(s: String?): Hashed? {
                val parts = s?.split(':') ?: return null
                if (parts.size != 3) return null
                val it = parts[0].toIntOrNull() ?: return null
                return Hashed(parts[1], parts[2], it)
            }
        }
    }

    fun isValidPin(pin: String): Boolean = pin.length in 4..8 && pin.all { it in '0'..'9' }

    fun newSalt(): ByteArray = ByteArray(16).also { random.nextBytes(it) }

    fun hash(secret: String, salt: ByteArray = newSalt(), iterations: Int = ITERATIONS): Hashed {
        val raw = derive(secret, salt, iterations)
        val enc = Base64.getEncoder()
        return Hashed(enc.encodeToString(salt), enc.encodeToString(raw), iterations)
    }

    fun verify(secret: String, stored: Hashed): Boolean {
        val dec = Base64.getDecoder()
        val salt = runCatching { dec.decode(stored.saltB64) }.getOrNull() ?: return false
        val expected = runCatching { dec.decode(stored.hashB64) }.getOrNull() ?: return false
        if (stored.iterations <= 0) return false
        val actual = derive(secret, salt, stored.iterations)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun derive(secret: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** 8-character one-time recovery code shown when a PIN is set (D22). */
    fun newRecoveryCode(): String = buildString(8) {
        repeat(8) { append(RECOVERY_ALPHABET[random.nextInt(RECOVERY_ALPHABET.length)]) }
    }

    fun normaliseRecoveryCode(input: String): String = input.uppercase().filter { it.isLetterOrDigit() }
}
