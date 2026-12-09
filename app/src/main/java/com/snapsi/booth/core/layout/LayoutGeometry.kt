package com.snapsi.booth.core.layout

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class IntRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

data class FloatRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/** Normative compositing geometry (F09 Compositing, F09-layout-format Rendering algorithm). */
object LayoutGeometry {

    /**
     * Cover: the source crop that fills a slot of slotW×slotH, scale = max(slotW/imgW, slotH/imgH),
     * positioned around [focusX],[focusY] (0..1, default centre) and clamped inside the image.
     */
    fun coverSource(imgW: Int, imgH: Int, slotW: Int, slotH: Int, focusX: Float = 0.5f, focusY: Float = 0.5f): IntRect {
        require(imgW > 0 && imgH > 0 && slotW > 0 && slotH > 0)
        val scale = max(slotW.toDouble() / imgW, slotH.toDouble() / imgH)
        val cropW = min(imgW.toDouble(), slotW / scale)
        val cropH = min(imgH.toDouble(), slotH / scale)
        val cx = focusX.coerceIn(0f, 1f) * imgW
        val cy = focusY.coerceIn(0f, 1f) * imgH
        val left = (cx - cropW / 2).coerceIn(0.0, imgW - cropW)
        val top = (cy - cropH / 2).coerceIn(0.0, imgH - cropH)
        val l = left.roundToInt()
        val t = top.roundToInt()
        return IntRect(l, t, min(imgW, l + cropW.roundToInt()), min(imgH, t + cropH.roundToInt()))
    }

    /** Contain: the destination rect inside the slot, scale = min(…), centred (letterbox). */
    fun containDest(imgW: Int, imgH: Int, slotX: Float, slotY: Float, slotW: Float, slotH: Float): FloatRect {
        val scale = min(slotW / imgW, slotH / imgH)
        val w = imgW * scale
        val h = imgH * scale
        val l = slotX + (slotW - w) / 2
        val t = slotY + (slotH - h) / 2
        return FloatRect(l, t, l + w, t + h)
    }

    /** Stable sort by z ascending: lower values drawn first; equal values keep document order. */
    fun drawOrder(layers: List<Layer>): List<Layer> = layers.withIndex().sortedWith(compareBy({ it.value.common.z }, { it.index })).map { it.value }

    /** Scale for fitting a w×h composite to a printer width (F41: any other layout is scaled to 576 wide). */
    fun scaledToWidth(w: Int, h: Int, targetW: Int): Pair<Int, Int> =
        targetW to max(1, Math.round(h.toDouble() * targetW / w).toInt())
}
