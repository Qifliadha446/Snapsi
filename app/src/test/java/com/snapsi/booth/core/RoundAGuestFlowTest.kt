package com.snapsi.booth.core

import com.snapsi.booth.core.capture.SlotFrame
import com.snapsi.booth.core.capture.SlotInfo
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.filter.FilterMath
import com.snapsi.booth.core.filter.PhotoFilter
import com.snapsi.booth.core.layout.BuiltInLayouts
import com.snapsi.booth.core.layout.CompositeContext
import com.snapsi.booth.core.layout.FieldSource
import com.snapsi.booth.core.layout.FieldText
import com.snapsi.booth.core.layout.Fit
import com.snapsi.booth.core.layout.HAlign
import com.snapsi.booth.core.layout.Layer
import com.snapsi.booth.core.layout.LayerCommon
import com.snapsi.booth.core.layout.FontSpec
import com.snapsi.booth.core.layout.TextStyle
import com.snapsi.booth.core.layout.VAlign
import com.snapsi.booth.core.print.PrintPhase
import com.snapsi.booth.core.print.PrintPhaseRules
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FilterMathTest {
    private fun px(f: PhotoFilter, r: Int, g: Int, b: Int) = FilterMath.apply(FilterMath.matrix(f), r, g, b)

    @Test fun noneIsIdentity() {
        for (c in listOf(intArrayOf(0, 0, 0), intArrayOf(12, 200, 99), intArrayOf(255, 255, 255))) {
            assertArrayEquals(c, px(PhotoFilter.NONE, c[0], c[1], c[2]))
        }
    }

    @Test fun blackAndWhiteIsLumaGrey() {
        val red = px(PhotoFilter.BW, 255, 0, 0)
        assertEquals(red[0], red[1]); assertEquals(red[1], red[2])
        assertEquals(76, red[0]) // 0.299 × 255
        assertArrayEquals(intArrayOf(150, 150, 150), px(PhotoFilter.BW, 0, 255, 0)) // 0.587 × 255 = 149.7
        assertArrayEquals(intArrayOf(255, 255, 255), px(PhotoFilter.BW, 255, 255, 255))
        assertArrayEquals(intArrayOf(0, 0, 0), px(PhotoFilter.BW, 0, 0, 0))
    }

    @Test fun sepiaIsWarmAndClamped() {
        val white = px(PhotoFilter.SEPIA, 255, 255, 255)
        assertEquals(255, white[0]); assertEquals(255, white[1]) // clamped
        assertEquals(239, white[2]) // 0.937 × 255
        val grey = px(PhotoFilter.SEPIA, 100, 100, 100)
        assertTrue(grey[0] > grey[1] && grey[1] > grey[2]) // R > G > B: warm tone
    }

    @Test fun highContrastPushesAwayFromMidGrey() {
        assertArrayEquals(intArrayOf(128, 128, 128), px(PhotoFilter.HIGH_CONTRAST, 128, 128, 128))
        assertTrue(px(PhotoFilter.HIGH_CONTRAST, 60, 60, 60)[0] < 60)
        assertTrue(px(PhotoFilter.HIGH_CONTRAST, 200, 200, 200)[0] > 200)
        assertArrayEquals(intArrayOf(0, 0, 0), px(PhotoFilter.HIGH_CONTRAST, 10, 10, 10))
    }

    @Test fun fadedLiftsBlacksAndLowersWhites() {
        val black = px(PhotoFilter.FADED, 0, 0, 0)
        assertArrayEquals(intArrayOf(38, 32, 24), black)
        val white = px(PhotoFilter.FADED, 255, 255, 255)
        assertTrue(white.all { it < 255 })
        // Saturation drops: a pure red keeps less difference between channels.
        val red = px(PhotoFilter.FADED, 255, 0, 0)
        assertTrue(red[0] - red[2] < 255 * FilterMath.FADE_SCALE)
    }

    @Test fun concatAppliesRightThenLeft() {
        val a = FilterMath.saturation(0f)
        val b = FilterMath.matrix(PhotoFilter.SEPIA)
        val m = FilterMath.concat(a, b)
        val viaConcat = FilterMath.apply(m, 30, 140, 220)
        val stepB = FilterMath.apply(b, 30, 140, 220)
        val stepped = FilterMath.apply(a, stepB[0], stepB[1], stepB[2])
        for (i in 0..2) assertTrue(abs(viaConcat[i] - stepped[i]) <= 1)
    }

    @Test fun applyArgbKeepsAlpha() {
        val px = intArrayOf(0x80FF0000.toInt())
        FilterMath.applyArgb(FilterMath.matrix(PhotoFilter.BW), px)
        assertEquals(0x80, (px[0] ushr 24) and 0xFF)
        assertEquals(76, (px[0] shr 16) and 0xFF)
    }
}

class SlotFrameTest {
    @Test fun fitRectLetterboxesPortraitFrame() {
        val r = SlotFrame.fitRect(1000f, 2000f, 3, 4) // 3:4 image in a 1:2 container → full width, centred vertically
        assertEquals(0f, r.left, 0.01f); assertEquals(1000f, r.right, 0.01f)
        assertEquals(1333.33f, r.height, 0.1f)
        assertEquals((2000f - 1333.33f) / 2, r.top, 0.1f)
    }

    @Test fun coverSlotIsCentredCrop() {
        // Wide slot (2:1) in a 3:4 image: full image width, height = width / 2, centred.
        val r = SlotFrame.slotRect(900f, 1200f, 3000, 4000, SlotInfo(2000, 1000, Fit.COVER, 0.5f, 0.5f))
        assertEquals(0f, r.left, 1f); assertEquals(900f, r.right, 1f)
        assertEquals(450f, r.height, 1f)
        assertEquals(600f, (r.top + r.bottom) / 2, 1f)
    }

    @Test fun focusMovesTheCrop() {
        val top = SlotFrame.slotRect(900f, 1200f, 3000, 4000, SlotInfo(2000, 1000, Fit.COVER, 0.5f, 0f))
        assertEquals(0f, top.top, 1f)
    }

    @Test fun containSlotIsTheWholeFrame() {
        val r = SlotFrame.slotRect(900f, 1200f, 3000, 4000, SlotInfo(2000, 1000, Fit.CONTAIN, 0.5f, 0.5f))
        assertEquals(SlotFrame.fitRect(900f, 1200f, 3000, 4000), r)
    }

    @Test fun builtInStripHasOneSlotPerShot() {
        val layout = com.snapsi.booth.core.layout.LayoutParser.parse(BuiltInLayouts.THERMAL_STRIP).layout!!
        val slots = SlotFrame.slots(layout)
        assertEquals(layout.shotCount, slots.size)
        assertEquals((1..layout.shotCount).toSet(), slots.keys)
    }
}

class PrintPhaseTest {
    @Test fun phases() {
        assertEquals(PrintPhase.WAITING, PrintPhaseRules.phase(null, null, false))
        assertEquals(PrintPhase.WAITING, PrintPhaseRules.phase("pending", null, false))
        assertEquals(PrintPhase.NOT_CONNECTED, PrintPhaseRules.phase("pending", "NOT_CONNECTED", false))
        assertEquals(PrintPhase.NOT_CONNECTED, PrintPhaseRules.phase("pending", "BLUETOOTH_OFF", false))
        assertEquals(PrintPhase.PAPER_OUT, PrintPhaseRules.phase("pending", "NOT_CONNECTED", true))
        assertEquals(PrintPhase.PAPER_OUT, PrintPhaseRules.phase("pending", "PAPER_OUT", false))
        assertEquals(PrintPhase.PRINTING, PrintPhaseRules.phase("inProgress", null, false))
        assertEquals(PrintPhase.DONE, PrintPhaseRules.phase("sent", null, false))
        assertEquals(PrintPhase.FAILED, PrintPhaseRules.phase("failed", "x", false))
        assertEquals(PrintPhase.FAILED, PrintPhaseRules.phase("uncertain", null, false))
        assertEquals(PrintPhase.CANCELLED, PrintPhaseRules.phase("cancelled", null, false))
        assertTrue(PrintPhaseRules.needsStaff(PrintPhase.PAPER_OUT))
        assertFalse(PrintPhaseRules.needsStaff(PrintPhase.PRINTING))
    }

    @Test fun retakesLeft() {
        assertEquals(1, PrintPhaseRules.retakesLeft(true, 0, 1))
        assertEquals(0, PrintPhaseRules.retakesLeft(true, 1, 1))
        assertEquals(0, PrintPhaseRules.retakesLeft(false, 0, 3))
        assertEquals(2, PrintPhaseRules.retakesLeft(true, 1, 3))
        assertEquals(0, PrintPhaseRules.retakesLeft(true, 5, 1))
    }
}

class RoundAConfigTest {
    @Test fun oldConfigGetsRoundADefaults() {
        val (c, fellBack) = EventConfig.decode("""{"settingsVersion":1,"welcome":{"title":"Hi"},"sharing":{"retakeEnabled":true}}""")
        assertFalse(fellBack)
        assertEquals("Hi", c.welcome.title)
        assertTrue(c.welcome.attract)
        assertTrue(c.welcome.liveCamera)
        assertFalse(c.welcome.idleSlideshow)
        assertEquals(60, c.welcome.idleSlideshowSec)
        assertEquals(1, c.sharing.retakesPerSession)
        assertEquals(PhotoFilter.NONE, c.capture.filter)
        assertTrue(c.capture.flash && c.capture.shutterSound && c.capture.slotOverlay)
    }

    @Test fun filterRoundTripsAndClamps() {
        val c = EventConfig().copy(
            capture = EventConfig().capture.copy(filter = PhotoFilter.SEPIA, guestFilterChoice = true),
            sharing = EventConfig().sharing.copy(retakesPerSession = 9),
            welcome = EventConfig().welcome.copy(idleSlideshowSec = 1),
        )
        val (d, _) = EventConfig.decode(EventConfig.encode(c))
        assertEquals(PhotoFilter.SEPIA, d.capture.filter)
        assertTrue(d.capture.guestFilterChoice)
        assertEquals(5, d.sharing.retakesPerSession)
        assertEquals(15, d.welcome.idleSlideshowSec)
    }

    @Test fun surveyAnswerFieldUsesOneBasedIndex() {
        val style = TextStyle(FontSpec(), 0, HAlign.LEFT, VAlign.TOP, false)
        fun field(i: Int?) = Layer.Field(LayerCommon("f", 0, 0, 10, 10), FieldSource.SURVEY_ANSWER, i, null, "…", style)
        val ctx = CompositeContext("E", "s", "f.jpg", 0L, surveyAnswers = listOf("Yes", "Blue"))
        assertEquals("Yes", FieldText.value(field(1), ctx))
        assertEquals("Blue", FieldText.value(field(2), ctx))
        assertNull(FieldText.value(field(3), ctx))
        assertEquals("…", FieldText.display(field(3), ctx))
    }
}
