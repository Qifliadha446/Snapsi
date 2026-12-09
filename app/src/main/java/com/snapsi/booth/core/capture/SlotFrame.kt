package com.snapsi.booth.core.capture

import com.snapsi.booth.core.layout.BoothLayout
import com.snapsi.booth.core.layout.Fit
import com.snapsi.booth.core.layout.FloatRect
import com.snapsi.booth.core.layout.Layer
import com.snapsi.booth.core.layout.LayoutGeometry

/** The photo slot a shot fills (Round A capture overlay). */
data class SlotInfo(val w: Int, val h: Int, val fit: Fit, val focusX: Float, val focusY: Float)

/**
 * Where the current layout slot sits on the live preview. The preview shows the whole camera frame
 * (fit/contain); the slot rectangle is the part of that frame the compositor will use (cover crop with
 * focus, or the whole frame for contain/stretch), so what is inside the frame is what gets printed.
 */
object SlotFrame {
    /** Slot of each shot number 1..n (first visible photo layer for that shot). */
    fun slots(layout: BoothLayout): Map<Int, SlotInfo> =
        layout.layers.filterIsInstance<Layer.Photo>().filter { it.common.visible && it.shot >= 1 }
            .groupBy { it.shot }
            .mapValues { (_, l) -> l.first().let { p -> SlotInfo(p.common.w, p.common.h, p.fit, p.focusX, p.focusY) } }

    /** The camera frame shown with contain inside the container, centred. */
    fun fitRect(containerW: Float, containerH: Float, imgW: Int, imgH: Int): FloatRect =
        LayoutGeometry.containDest(imgW, imgH, 0f, 0f, containerW, containerH)

    /** The slot area on screen (container coordinates). */
    fun slotRect(containerW: Float, containerH: Float, imgW: Int, imgH: Int, slot: SlotInfo): FloatRect {
        val img = fitRect(containerW, containerH, imgW, imgH)
        if (slot.fit != Fit.COVER || slot.w <= 0 || slot.h <= 0) return img
        val s = LayoutGeometry.coverSource(imgW, imgH, slot.w, slot.h, slot.focusX, slot.focusY)
        val k = img.width / imgW
        return FloatRect(img.left + s.left * k, img.top + s.top * k, img.left + s.right * k, img.top + s.bottom * k)
    }
}
