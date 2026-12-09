package com.snapsi.booth.core.voucher

import java.security.SecureRandom
import java.util.Random

/** Voucher codes and redemption rules (F42 Free mode and vouchers, D76). */
object Vouchers {
    /** 31 characters, no 0/O, 1/I/L. */
    const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
    const val LENGTH = 8

    fun generate(count: Int, existing: Set<String> = emptySet(), random: Random = SecureRandom()): List<String> {
        val out = LinkedHashSet<String>()
        while (out.size < count) {
            val c = buildString(LENGTH) { repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }
            if (c !in existing) out += c
        }
        return out.toList()
    }

    /** "ABCD2345" → "ABCD-2345". */
    fun display(code: String): String = if (code.length == LENGTH) code.substring(0, 4) + "-" + code.substring(4) else code

    /** Upper-cases and strips spaces and dashes; null when the result isn't 8 alphabet characters. */
    fun normalise(input: String): String? {
        val c = input.uppercase().filter { it != ' ' && it != '-' }
        return c.takeIf { it.length == LENGTH && it.all { ch -> ch in ALPHABET } }
    }

    enum class Kind { SESSION, PRINTS }

    enum class Verdict { OK, NOT_FOUND, USED_UP, EXPIRED, WRONG_KIND, OTHER_EVENT }

    data class Voucher(val code: String, val eventId: String, val usesLeft: Int, val prints: Int, val expiresAt: Long?) {
        val kind: Kind get() = if (prints > 0) Kind.PRINTS else Kind.SESSION
    }

    /** A session voucher pays for a session; a prints voucher pays for N extra prints. */
    fun check(v: Voucher?, eventId: String, wanted: Kind, now: Long): Verdict = when {
        v == null -> Verdict.NOT_FOUND
        v.eventId != eventId -> Verdict.OTHER_EVENT
        v.expiresAt != null && now > v.expiresAt -> Verdict.EXPIRED
        v.usesLeft <= 0 -> Verdict.USED_UP
        v.kind != wanted -> Verdict.WRONG_KIND
        else -> Verdict.OK
    }
}

/** 3 wrong tries per minute on the guest screen (F42), then blocked for the rest of that minute. */
class VoucherThrottle(private val maxTries: Int = 3, private val windowMs: Long = 60_000) {
    private val failures = ArrayDeque<Long>()

    fun isBlocked(now: Long): Boolean {
        prune(now)
        return failures.size >= maxTries
    }

    fun remainingMs(now: Long): Long {
        prune(now)
        return if (failures.size >= maxTries) (failures.first() + windowMs - now).coerceAtLeast(0) else 0
    }

    fun onFailure(now: Long) {
        prune(now)
        failures.addLast(now)
    }

    private fun prune(now: Long) {
        while (failures.isNotEmpty() && now - failures.first() >= windowMs) failures.removeFirst()
    }
}
