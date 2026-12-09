package com.snapsi.booth.core.print

import kotlin.math.ceil

/**
 * Paper-roll counter (Round D1). The printer prints 203 dpi ≈ 8 dots per mm; every strip also uses the feed to the
 * cutter (ESC d 5 + cut margin), a staff setting. Counts are estimates: staff reset them with "New roll".
 */
object PaperRoll {
    const val DOTS_PER_MM = 8.0
    const val DEFAULT_ROLL_M = 30
    const val DEFAULT_FEED_MM = 15
    /** Staff are warned below this many strips. */
    const val LOW_STRIPS = 15
    /** Strip length used before anything was printed: the built-in 3-photo strip (1,960 rows ≈ 245 mm). */
    const val FALLBACK_STRIP_MM = 245

    fun stripMm(rows: Int, dotsPerMm: Double = DOTS_PER_MM): Int = if (rows <= 0) 0 else ceil(rows / dotsPerMm).toInt()

    /** Paper for one print job: every copy is the strip plus the feed. */
    fun printMm(rows: Int, copies: Int, feedMm: Int): Int = (stripMm(rows) + feedMm.coerceAtLeast(0)) * copies.coerceAtLeast(0)

    fun rollMm(rollM: Int): Long = rollM.coerceAtLeast(0) * 1000L

    fun remainingMm(rollM: Int, usedMm: Long): Long = (rollMm(rollM) - usedMm).coerceAtLeast(0)

    /** About how many more strips fit, using the last strip's length (or the fallback) plus the feed. */
    fun stripsLeft(rollM: Int, usedMm: Long, lastStripMm: Int, feedMm: Int): Int {
        val per = (if (lastStripMm > 0) lastStripMm else FALLBACK_STRIP_MM) + feedMm.coerceAtLeast(0)
        return (remainingMm(rollM, usedMm) / per.coerceAtLeast(1)).toInt()
    }

    fun isLow(stripsLeft: Int, threshold: Int = LOW_STRIPS): Boolean = stripsLeft < threshold

    /** V1: at 0 strips left the next print waits for staff ("ganti rol kertas?") unless they overrode it. */
    fun needsNewRoll(stripsLeft: Int, override: Boolean): Boolean = stripsLeft <= 0 && !override

    /** Share of the roll used, 0..1, for a progress bar. */
    fun usedFraction(rollM: Int, usedMm: Long): Float = if (rollM <= 0) 1f else (usedMm.toFloat() / rollMm(rollM)).coerceIn(0f, 1f)
}
