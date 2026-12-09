package com.snapsi.booth.core

import com.snapsi.booth.core.frame.FrameLayoutBuilder
import com.snapsi.booth.core.frame.FrameMath
import com.snapsi.booth.core.frame.SlotBox
import com.snapsi.booth.core.frame.TransparencyDetector
import com.snapsi.booth.core.layout.Layer
import com.snapsi.booth.core.layout.LayoutGeometry
import com.snapsi.booth.core.layout.LayoutParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round C2: frame import geometry, transparency detection and the generated layout. */
class RoundCFrameTest {
    @Test fun scaleToPrintWidth() {
        assertEquals(576 to 1960, FrameMath.scaledSize(576, 1960))
        assertEquals(576 to 1960, FrameMath.scaledSize(1152, 3920))
        assertEquals(576 to 1728, FrameMath.scaledSize(600, 1800))
        assertTrue(FrameMath.widthMatches(576))
        assertFalse(FrameMath.widthMatches(600))
    }

    @Test fun slotScalingKeepsSharedEdges() {
        // Two slots touching at x = 600 on a 1200-wide frame scaled to 576 (factor 0.48).
        val slots = listOf(SlotBox(0, 0, 600, 300), SlotBox(600, 0, 600, 300))
        val scaled = FrameMath.scaleSlots(slots, 576.0 / 1200, 576, 1000)
        assertEquals(SlotBox(0, 0, 288, 144), scaled[0])
        assertEquals(scaled[0].right, scaled[1].x)
        assertEquals(576, scaled[1].right)
        // Upscaling keeps boxes on the canvas.
        val up = FrameMath.scaleSlots(listOf(SlotBox(300, 900, 200, 200)), 2.0, 576, 1960)
        assertTrue(up[0].right <= 576 && up[0].bottom <= 1960)
    }

    @Test fun snapping() {
        assertEquals(16, FrameMath.snap(13, 8))
        assertEquals(8, FrameMath.snap(11, 8))
        assertEquals(13, FrameMath.snap(13, 1))
        val b = FrameMath.snapBox(SlotBox(13, 21, 99, 77), 8, 576, 1000)
        assertTrue(listOf(b.x, b.y, b.right, b.bottom).all { it % 8 == 0 })
        // A box pushed off the canvas is pulled back in.
        assertEquals(SlotBox(476, 0, 100, 50), SlotBox(500, -20, 100, 50).clampTo(576, 1000))
        // Never smaller than the minimum.
        assertEquals(FrameMath.MIN_SLOT, SlotBox(0, 0, 2, 2).clampTo(576, 1000).w)
    }

    @Test fun defaultSlotsForStripAndGrid() {
        val strip = FrameMath.defaultSlots(3, 576, 1960)
        assertEquals(3, strip.size)
        strip.zipWithNext().forEach { (a, b) -> assertTrue("stacked without overlap", a.bottom <= b.y) }
        assertTrue(strip.all { it.x >= 0 && it.right <= 576 && it.bottom <= 1960 })
        val grid = FrameMath.defaultSlots(4, 1200, 900)
        assertEquals(4, grid.size)
        assertEquals(grid[0].y, grid[1].y)
        assertTrue(grid[1].x > grid[0].right - 1)
        assertEquals(FrameMath.MAX_PHOTOS, FrameMath.defaultSlots(9, 576, 1960).size)
        assertEquals(1, FrameMath.defaultSlots(0, 576, 1960).size)
    }

    @Test fun readingOrderIsRowsThenColumns() {
        val a = SlotBox(300, 10, 200, 100)
        val b = SlotBox(10, 20, 200, 100)
        val c = SlotBox(10, 300, 200, 100)
        assertEquals(listOf(b, a, c), FrameMath.readingOrder(listOf(c, a, b)))
    }

    /** An opaque 100×300 frame with three transparent windows and one tiny transparent speck. */
    private fun frameAlpha(): ByteArray {
        val w = 100
        val h = 300
        val a = ByteArray(w * h) { 0xFF.toByte() }
        fun hole(x0: Int, y0: Int, x1: Int, y1: Int) { for (y in y0 until y1) for (x in x0 until x1) a[y * w + x] = 0 }
        hole(10, 10, 90, 80)
        hole(10, 100, 90, 170)
        hole(10, 190, 90, 260)
        hole(50, 285, 52, 287) // noise, far below 1 % of the area
        return a
    }

    @Test fun detectsTransparentWindowsInOrder() {
        val alpha = frameAlpha()
        assertTrue(TransparencyDetector.hasTransparency(alpha))
        val found = TransparencyDetector.detect(alpha, 100, 300)
        assertEquals(listOf(SlotBox(10, 10, 80, 70), SlotBox(10, 100, 80, 70), SlotBox(10, 190, 80, 70)), found)
        // At most maxSlots, the largest win.
        assertEquals(2, TransparencyDetector.detect(alpha, 100, 300, maxSlots = 2).size)
        // Semi-transparent pixels above the threshold count as frame.
        val faint = ByteArray(100 * 300) { 200.toByte() }
        assertFalse(TransparencyDetector.hasTransparency(faint))
        assertTrue(TransparencyDetector.detect(faint, 100, 300).isEmpty())
    }

    @Test fun windowsTouchingDiagonallyStaySeparate() {
        val w = 40
        val h = 40
        val a = ByteArray(w * h) { 0xFF.toByte() }
        for (y in 0 until 20) for (x in 0 until 20) a[y * w + x] = 0
        for (y in 20 until 40) for (x in 20 until 40) a[y * w + x] = 0
        assertEquals(2, TransparencyDetector.detect(a, w, h).size)
    }

    @Test fun generatedLayoutParsesWithTheRightOrder() {
        val slots = listOf(SlotBox(16, 16, 544, 400), SlotBox(16, 432, 544, 400), SlotBox(16, 848, 544, 400))
        for (onTop in listOf(true, false)) {
            val json = FrameLayoutBuilder.build("0c7e3a9d-0000-4000-8000-000000000001", "Wedding", 576, 1960, if (onTop) "frame.png" else "frame.jpg", slots, onTop)
            val r = LayoutParser.parse(json)
            assertTrue(r.errors.toString(), r.ok)
            val layout = r.layout!!
            assertEquals(3, layout.shotCount)
            assertEquals(576, layout.canvas.width)
            val order = LayoutGeometry.drawOrder(layout.layers)
            val frameIndex = order.indexOfFirst { it is Layer.Image }
            val lastPhoto = order.indexOfLast { it is Layer.Photo }
            if (onTop) assertTrue("PNG frame drawn after the photos", frameIndex > lastPhoto) else assertEquals("JPG frame drawn first", 0, frameIndex)
            val photos = layout.layers.filterIsInstance<Layer.Photo>()
            assertEquals(listOf(1, 2, 3), photos.map { it.shot })
            assertEquals(slots.map { it.y }, photos.map { it.common.y })
        }
    }
}
