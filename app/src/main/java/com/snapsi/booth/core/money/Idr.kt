package com.snapsi.booth.core.money

/** Whole-rupiah formatting: 25000 -> "Rp 25.000" (F42). */
object Idr {
    fun format(amount: Long): String {
        val digits = kotlin.math.abs(amount).toString()
        val sb = StringBuilder()
        digits.forEachIndexed { i, c ->
            if (i > 0 && (digits.length - i) % 3 == 0) sb.append('.')
            sb.append(c)
        }
        return (if (amount < 0) "-Rp " else "Rp ") + sb
    }

    /** Parses input like "25.000", "Rp 25000" or "25,000" into whole rupiah; null when there is no number. */
    fun parse(input: String): Long? {
        val digits = input.filter { it.isDigit() }
        if (digits.isEmpty() || digits.length > 12) return null
        return digits.toLong()
    }
}
