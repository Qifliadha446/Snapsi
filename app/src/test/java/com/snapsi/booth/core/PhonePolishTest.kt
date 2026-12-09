package com.snapsi.booth.core

import com.snapsi.booth.compose.LayoutPreviews
import com.snapsi.booth.ui.components.FitMath
import com.snapsi.booth.ui.nav.ScreenTransition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phone polish round: guest-screen fit maths, preview sizes, transition timing. */
class PhonePolishTest {

    @Test fun fitsWithoutScaling() {
        assertEquals(1f, FitMath.scale(available = 1000, needed = 800, minScale = 0.75f))
        assertEquals(1f, FitMath.scale(available = 1000, needed = 1000, minScale = 0.75f))
        assertEquals(1f, FitMath.scale(available = 1000, needed = 0, minScale = 0.75f))
    }

    @Test fun scalesDownProportionally() {
        assertEquals(0.8f, FitMath.scale(available = 800, needed = 1000, minScale = 0.75f), 1e-6f)
    }

    @Test fun neverBelowMinimumScale() {
        // Phone: 64 dp pills must stay ≥ 48 dp → 0.75; tablet: 72 dp pills ≥ 64 dp → 0.889.
        assertEquals(0.75f, FitMath.scale(available = 500, needed = 1000, minScale = 48f / 64f), 1e-6f)
        val tablet = FitMath.scale(available = 500, needed = 1000, minScale = 64f / 72f)
        assertTrue(72f * tablet >= 64f - 1e-3f)
    }

    @Test fun previewSizeFollowsDevice() {
        assertTrue(LayoutPreviews.maxPxFor(tablet = true) > LayoutPreviews.maxPxFor(tablet = false))
        assertTrue(LayoutPreviews.maxPxFor(tablet = false) >= 800)
    }

    @Test fun transitionIsShort() {
        assertTrue(ScreenTransition.IN_MS in 250..300)
        assertTrue(ScreenTransition.OUT_MS <= ScreenTransition.IN_MS)
    }
}
