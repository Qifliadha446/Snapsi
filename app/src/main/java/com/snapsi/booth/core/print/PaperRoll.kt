package com.snapsi.booth.core.print

import kotlin.math.ceil

/** How staff give the size of a roll (1.1.0): its length in metres (Round D1) or how many strips it holds. */
enum class RollSizeUnit { METERS, STRIPS }

/**
 * Paper-roll counter (Round D1). The printer prints 203 dpi ≈ 8 dots per mm; every strip also uses the feed to the
 * cutter (ESC d 5 + cut margin), a staff setting. Counts are estimates: staff reset them with "New roll" or, since
 * 1.1.0, type the strips left directly ("Atur kertas").
 */
object PaperRoll {
    const val DOTS_PER_MM = 8.0
    const val DEFAULT_ROLL_M = 30
    const val DEFAULT_FEED_MM = 15
    /** Default warning level: staff are warned at or below this many strips (a setting since 1.1.0). */
    const val LOW_STRIPS = 15
    /** Default "strips per roll" when staff switch the roll size to strips (only a starting value). */
    const val DEFAULT_STRIPS_PER_ROLL = 120
    /** Strip length used before anything was printed: the built-in 3-photo strip (1,960 rows ≈ 245 mm). */
    const val FALLBACK_STRIP_MM = 245
    /** Spare rolls at or below this count are "running out" when the paper is also low. */
    const val SPARE_WARN_AT = 1

    fun stripMm(rows: Int, dotsPerMm: Double = DOTS_PER_MM): Int = if (rows <= 0) 0 else ceil(rows / dotsPerMm).toInt()

    /** Paper for one print job: every copy is the strip plus the feed. */
    fun printMm(rows: Int, copies: Int, feedMm: Int): Int = (stripMm(rows) + feedMm.coerceAtLeast(0)) * copies.coerceAtLeast(0)

    fun rollMm(rollM: Int): Long = rollM.coerceAtLeast(0) * 1000L

    fun remainingMm(rollM: Int, usedMm: Long): Long = (rollMm(rollM) - usedMm).coerceAtLeast(0)

    /** Paper one strip takes: the last strip's length (or the fallback) plus the feed. */
    fun perStripMm(lastStripMm: Int, feedMm: Int): Int =
        ((if (lastStripMm > 0) lastStripMm else FALLBACK_STRIP_MM) + feedMm.coerceAtLeast(0)).coerceAtLeast(1)

    /**
     * Paper on a full roll in mm. In [RollSizeUnit.STRIPS] the roll holds [stripsPerRoll] strips of the current
     * strip length, so the estimate follows what staff counted rather than the printed metre figure.
     */
    fun capacityMm(unit: RollSizeUnit, rollM: Int, stripsPerRoll: Int, perStripMm: Int): Long = when (unit) {
        RollSizeUnit.METERS -> rollMm(rollM)
        RollSizeUnit.STRIPS -> stripsPerRoll.coerceAtLeast(0).toLong() * perStripMm.coerceAtLeast(1)
    }

    /** About how many more strips fit on a roll of [capacityMm]. */
    fun stripsLeft(capacityMm: Long, usedMm: Long, perStripMm: Int): Int =
        ((capacityMm - usedMm).coerceAtLeast(0) / perStripMm.coerceAtLeast(1)).toInt()

    /** Round D1 form (metres), kept for callers and tests that use the roll length directly. */
    fun stripsLeft(rollM: Int, usedMm: Long, lastStripMm: Int, feedMm: Int): Int =
        stripsLeft(rollMm(rollM), usedMm, perStripMm(lastStripMm, feedMm))

    /** The most strips staff can type as "left": a full roll. */
    fun maxStrips(capacityMm: Long, perStripMm: Int): Int = stripsLeft(capacityMm, 0L, perStripMm)

    /**
     * "Sisa strip di rol ini" typed by staff → the paper-used counter, so that [stripsLeft] reads back exactly
     * [stripsLeft] (clamped to 0..a full roll).
     */
    fun usedMmForStripsLeft(capacityMm: Long, stripsLeft: Int, perStripMm: Int): Long {
        val left = stripsLeft.coerceIn(0, maxStrips(capacityMm, perStripMm))
        return (capacityMm - left.toLong() * perStripMm.coerceAtLeast(1)).coerceAtLeast(0)
    }

    /** At or below the warning level (D165); level 0 = never warn. */
    fun isLow(stripsLeft: Int, threshold: Int = LOW_STRIPS): Boolean = threshold > 0 && stripsLeft <= threshold

    /** Warn about spare rolls only when the paper on the printer is low too. */
    fun spareWarning(spareRolls: Int, paperLow: Boolean): Boolean = paperLow && spareRolls <= SPARE_WARN_AT

    /** "Rol baru" takes one roll from the spare stock (never below 0). */
    fun sparesAfterNewRoll(spareRolls: Int): Int = (spareRolls - 1).coerceAtLeast(0)

    /** V1: at 0 strips left the next print waits for staff ("ganti rol kertas?") unless they overrode it. */
    fun needsNewRoll(stripsLeft: Int, override: Boolean): Boolean = stripsLeft <= 0 && !override

    /** Share of the roll used, 0..1, for a progress bar. */
    fun usedFraction(rollM: Int, usedMm: Long): Float = usedFraction(rollMm(rollM), usedMm)

    fun usedFraction(capacityMm: Long, usedMm: Long): Float =
        if (capacityMm <= 0) 1f else (usedMm.toFloat() / capacityMm).coerceIn(0f, 1f)
}
