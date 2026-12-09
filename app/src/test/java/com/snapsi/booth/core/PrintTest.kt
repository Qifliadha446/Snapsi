package com.snapsi.booth.core

import com.snapsi.booth.core.print.DitherMethod
import com.snapsi.booth.core.print.EscPos
import com.snapsi.booth.core.print.PrintButtonRules
import com.snapsi.booth.core.print.PrintButtonState
import com.snapsi.booth.core.print.PrintLimits
import com.snapsi.booth.core.print.RetryPolicy
import com.snapsi.booth.core.print.ThermalImage
import com.snapsi.booth.core.print.ThermalTuning
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermalImageTest {
    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

    @Test fun greyUsesLuminanceAndTransparencyIsWhite() {
        val g = ThermalImage.toGrey(intArrayOf(argb(255, 255, 0, 0), argb(255, 0, 255, 0), argb(255, 0, 0, 255), argb(0, 0, 0, 0), argb(255, 255, 255, 255)))
        assertEquals(76.245f, g[0], 0.01f)
        assertEquals(149.685f, g[1], 0.01f)
        assertEquals(29.07f, g[2], 0.01f)
        assertEquals(255f, g[3], 0.01f)
        assertEquals(255f, g[4], 0.01f)
    }

    @Test fun toneNeutralSettingsKeepValues() {
        val g = floatArrayOf(0f, 64f, 128f, 200f, 255f)
        ThermalImage.applyTone(g, 0, 1f, 1f)
        assertArrayEquals(floatArrayOf(0f, 64f, 128f, 200f, 255f), g, 0.001f)
    }

    @Test fun gammaLightensMidtonesBrightnessShifts() {
        val g = floatArrayOf(128f)
        ThermalImage.applyTone(g, 0, 1f, 1.6f)
        assertTrue(g[0] > 128f)
        val b = floatArrayOf(100f)
        ThermalImage.applyTone(b, 10, 1f, 1f)
        assertEquals(125.5f, b[0], 0.01f)
        val clamp = floatArrayOf(250f)
        ThermalImage.applyTone(clamp, 50, 2f, 1f)
        assertEquals(255f, clamp[0], 0.01f)
    }

    @Test fun ditherExtremes() {
        val w = 16; val h = 8
        for (m in DitherMethod.entries) {
            assertTrue(ThermalImage.dither(FloatArray(w * h) { 0f }, w, h, m).all { it })
            assertTrue(ThermalImage.dither(FloatArray(w * h) { 255f }, w, h, m).none { it })
        }
    }

    @Test fun midGreyIsAboutHalfBlackAndAtkinsonIsLighter() {
        val w = 64; val h = 64
        val grey = FloatArray(w * h) { 127.5f }
        val fs = ThermalImage.dither(grey, w, h, DitherMethod.FLOYD_STEINBERG).count { it }.toDouble() / (w * h)
        assertEquals(0.5, fs, 0.03)
        val dark = FloatArray(w * h) { 64f }
        val fsDark = ThermalImage.dither(dark, w, h, DitherMethod.FLOYD_STEINBERG).count { it }
        assertEquals(0.75, fsDark.toDouble() / (w * h), 0.03)
        // Atkinson drops 1/4 of the error: highlights come out lighter than Floyd-Steinberg.
        val light = FloatArray(w * h) { 192f }
        val fsLight = ThermalImage.dither(light, w, h, DitherMethod.FLOYD_STEINBERG).count { it }
        val atLight = ThermalImage.dither(light, w, h, DitherMethod.ATKINSON).count { it }
        assertTrue("Atkinson $atLight should be lighter than FS $fsLight", atLight < fsLight)
        assertEquals(128f, grey.first(), 1f) // input untouched
    }

    @Test fun thresholdIsSharp() {
        val bits = ThermalImage.dither(floatArrayOf(10f, 127f, 128f, 250f), 4, 1, DitherMethod.THRESHOLD)
        assertArrayEquals(booleanArrayOf(true, true, false, false), bits)
    }

    @Test fun packIsMsbLeftAndPadsRows() {
        val w = 10; val h = 2
        val bits = BooleanArray(w * h)
        bits[0] = true            // row 0, x0 -> 0x80
        bits[7] = true            // row 0, x7 -> 0x01
        bits[8] = true            // row 0, x8 -> byte1 0x80
        bits[w + 9] = true        // row 1, x9 -> byte1 0x40
        val packed = ThermalImage.pack(bits, w, h, rowBytes = 72)
        assertEquals(144, packed.size)
        assertEquals(0x81.toByte(), packed[0])
        assertEquals(0x80.toByte(), packed[1])
        assertEquals(0, packed[2].toInt())
        assertEquals(0x40.toByte(), packed[73])
    }

    @Test fun fullWidthRowIs72Bytes() {
        val bits = BooleanArray(576) { true }
        val packed = ThermalImage.pack(bits, 576, 1, 72)
        assertEquals(72, packed.size)
        assertTrue(packed.all { it == 0xFF.toByte() })
    }
}

class EscPosTest {
    @Test fun commandBytes() {
        assertArrayEquals(byteArrayOf(0x1B, 0x40), EscPos.INIT)
        assertArrayEquals(byteArrayOf(0x10, 0x04, 0x04), EscPos.STATUS_PAPER)
        assertArrayEquals(byteArrayOf(0x1D, 0x56, 0x42, 0x00), EscPos.PARTIAL_CUT)
        assertArrayEquals(byteArrayOf(0x1B, 0x64, 0x05), EscPos.feed(5))
    }

    @Test fun rasterHeaderLittleEndian() {
        assertArrayEquals(byteArrayOf(0x1D, 0x76, 0x30, 0x00, 72, 0, (128).toByte(), 0), EscPos.rasterHeader(72, 128))
        assertArrayEquals(byteArrayOf(0x1D, 0x76, 0x30, 0x00, 72, 0, 0x2C, 0x01), EscPos.rasterHeader(72, 300))
    }

    @Test fun bandsOf128Rows() {
        val rows = 300
        val packed = ByteArray(72 * rows) { (it % 251).toByte() }
        val bands = EscPos.bands(packed, 72, 128)
        assertEquals(3, bands.size)
        assertEquals(72 * 128 + 8, bands[0].size) // 9,216 + 8
        assertEquals(72 * 128 + 8, bands[1].size)
        assertEquals(72 * 44 + 8, bands[2].size)
        assertEquals(44, bands[2][6].toInt())
        // Data follows the header unchanged.
        assertEquals(packed[0], bands[0][8])
        assertEquals(packed[72 * 128], bands[1][8])
    }

    @Test fun jobChunksAndPauses() {
        val rows = 130
        val packed = ByteArray(72 * rows)
        val t = ThermalTuning(chunkSize = 1024, chunkDelayMs = 20, bandDelayMs = 50, bandRows = 128)
        val segs = EscPos.job(packed, 72, t, cut = true)
        // init+spacing, band1 (9224 bytes → 10 chunks), band2 (152 bytes → 1 chunk), feed+cut
        assertEquals(1 + 10 + 1 + 1, segs.size)
        assertArrayEquals(EscPos.INIT + EscPos.LINE_SPACING_0, segs[0].bytes)
        assertEquals(1024, segs[1].bytes.size)
        assertEquals(20, segs[1].pauseAfterMs)
        assertEquals(9224 - 9 * 1024, segs[10].bytes.size)
        assertEquals(50, segs[10].pauseAfterMs) // end of band
        assertEquals(152, segs[11].bytes.size)
        assertEquals(50, segs[11].pauseAfterMs)
        assertArrayEquals(EscPos.feed(5) + EscPos.PARTIAL_CUT, segs[12].bytes)
        assertEquals(9224 + 152, segs.subList(1, 12).sumOf { it.bytes.size })
        val noCut = EscPos.job(packed, 72, t, cut = false)
        assertArrayEquals(EscPos.feed(5), noCut.last().bytes)
    }

    @Test fun paperStatusBits() {
        assertFalse(EscPos.parsePaperStatus(0x12).paperOut)
        assertFalse(EscPos.parsePaperStatus(0x12).nearEnd)
        assertTrue(EscPos.parsePaperStatus(0x72).paperOut)
        assertTrue(EscPos.parsePaperStatus(0x1E).nearEnd)
        assertFalse(EscPos.parsePaperStatus(0x1E).paperOut)
    }

    @Test fun timeBudget() {
        assertEquals(2000, EscPos.timeBudgetMs(0))
        assertEquals(21_600, EscPos.timeBudgetMs(1960))
    }
}

class PrintRulesTest {
    @Test fun reconnectSchedule() {
        assertEquals(listOf(1000L, 2000L, 4000L, 8000L, 15000L, 15000L), (1..6).map { RetryPolicy.reconnectDelayMs(it) })
    }

    @Test fun giveUp() {
        assertFalse(RetryPolicy.shouldGiveUp(9, 0, 29 * 60_000))
        assertTrue(RetryPolicy.shouldGiveUp(10, 0, 1000))
        assertTrue(RetryPolicy.shouldGiveUp(1, 0, 30 * 60_000))
    }

    @Test fun limits() {
        assertEquals(PrintLimits.Verdict.ALLOWED, PrintLimits.check(1, 0, 0, 1, false, 0))
        assertEquals(PrintLimits.Verdict.GUEST_LIMIT, PrintLimits.check(1, 0, 1, 1, false, 0))
        assertEquals(PrintLimits.Verdict.GUEST_LIMIT, PrintLimits.check(3, 0, 0, 2, false, 0))
        assertEquals(PrintLimits.Verdict.EVENT_LIMIT, PrintLimits.check(1, 100, 0, 2, true, 100))
        assertEquals(PrintLimits.Verdict.ALLOWED, PrintLimits.check(1, 99, 0, 2, true, 100))
        assertEquals(PrintLimits.Verdict.ALLOWED, PrintLimits.check(1, 1000, 0, 2, false, 100)) // limit off
        assertEquals(2, PrintLimits.remainingForGuest(0, 2, false, 0, 0))
        assertEquals(1, PrintLimits.remainingForGuest(0, 3, true, 10, 9))
        assertEquals(0, PrintLimits.remainingForGuest(5, 3, false, 0, 0))
    }

    @Test fun buttonStates() {
        fun st(enabled: Boolean = true, setUp: Boolean = true, newest: String? = null, rem: Int = 1, paid: Boolean = false, evLimit: Boolean = false) =
            PrintButtonRules.state(enabled, setUp, newest, rem, paid, evLimit)
        assertEquals(PrintButtonState.HIDDEN, st(enabled = false))
        assertEquals(PrintButtonState.HIDDEN, st(setUp = false))
        assertEquals(PrintButtonState.READY, st())
        assertEquals(PrintButtonState.QUEUED, st(newest = "pending"))
        assertEquals(PrintButtonState.PRINTING, st(newest = "inProgress"))
        assertEquals(PrintButtonState.PROBLEM, st(newest = "failed"))
        assertEquals(PrintButtonState.PROBLEM, st(newest = "uncertain"))
        assertEquals(PrintButtonState.PRINTED, st(newest = "sent", rem = 0))
        assertEquals(PrintButtonState.READY, st(newest = "sent", rem = 1))
        assertEquals(PrintButtonState.NEEDS_PAYMENT, st(newest = "sent", rem = 0, paid = true))
        assertEquals(PrintButtonState.LIMIT_REACHED, st(rem = 0))
        assertEquals(PrintButtonState.LIMIT_REACHED, st(evLimit = true))
        assertEquals(PrintButtonState.READY, st(newest = "cancelled"))
    }
}
