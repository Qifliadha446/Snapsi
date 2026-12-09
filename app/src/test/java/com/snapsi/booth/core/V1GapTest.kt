package com.snapsi.booth.core

import com.snapsi.booth.core.print.PaperRoll
import com.snapsi.booth.core.print.PrintPhase
import com.snapsi.booth.core.print.PrintPhaseRules
import com.snapsi.booth.core.report.PageFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Snapsi V1 gap fixes: multi-page PDF cursor, empty-roll prompt. */
class V1GapTest {
    @Test fun pageFlowBreaksOnlyWhenTheBlockDoesNotFit() {
        val f = PageFlow(top = 50f, bottom = 100f)
        assertFalse(f.reserve(40f))
        f.advance(40f)
        assertFalse(f.reserve(10f)) // 90 + 10 = 100 still fits
        f.advance(10f)
        assertTrue(f.reserve(16f))
        assertEquals(2, f.page)
        assertEquals(50f, f.y)
    }

    @Test fun pageFlowNeverLoopsOnABlockTallerThanAPage() {
        val f = PageFlow(top = 50f, bottom = 100f)
        assertFalse(f.reserve(500f)) // at the top of a page: draw it anyway
        assertEquals(1, f.page)
    }

    @Test fun pageFlowManyLinesUseSeveralPages() {
        val f = PageFlow(top = 58f, bottom = 778f)
        repeat(200) { if (!f.reserve(16f)) Unit; f.advance(16f) }
        assertTrue(f.page >= 4)
    }

    @Test fun emptyRollNeedsStaffUnlessOverridden() {
        assertTrue(PaperRoll.needsNewRoll(0, override = false))
        assertTrue(PaperRoll.needsNewRoll(-2, override = false))
        assertFalse(PaperRoll.needsNewRoll(0, override = true))
        assertFalse(PaperRoll.needsNewRoll(1, override = false))
    }

    @Test fun heldEmptyRollPrintShowsCallStaff() {
        val p = PrintPhaseRules.phase("pending", "ROLL_EMPTY", paperOut = false)
        assertEquals(PrintPhase.PAPER_OUT, p)
        assertTrue(PrintPhaseRules.needsStaff(p))
    }
}
