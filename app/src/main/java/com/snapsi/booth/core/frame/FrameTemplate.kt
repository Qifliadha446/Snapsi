package com.snapsi.booth.core.frame

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.roundToInt

/** A photo slot in frame-image pixels (Round C2). */
data class SlotBox(val x: Int, val y: Int, val w: Int, val h: Int) {
    val right: Int get() = x + w
    val bottom: Int get() = y + h

    /** Keeps the box inside a [cw]×[ch] canvas with at least [min] px per side. */
    fun clampTo(cw: Int, ch: Int, min: Int = FrameMath.MIN_SLOT): SlotBox {
        val nw = w.coerceIn(min.coerceAtMost(cw), cw)
        val nh = h.coerceIn(min.coerceAtMost(ch), ch)
        return SlotBox(x.coerceIn(0, cw - nw), y.coerceIn(0, ch - nh), nw, nh)
    }
}

/** Geometry for the frame import: scaling to the print width, snapping and default slot positions. */
object FrameMath {
    const val PRINT_WIDTH = 576
    const val MIN_SLOT = 32
    const val MIN_PHOTOS = 1
    const val MAX_PHOTOS = 4
    const val DEFAULT_PHOTOS = 3
    const val DEFAULT_GRID = 8

    /** Size after scaling an image to [targetW] wide, keeping the aspect ratio; the scale factor is target/width. */
    fun scaledSize(w: Int, h: Int, targetW: Int = PRINT_WIDTH): Pair<Int, Int> {
        require(w > 0 && h > 0)
        return targetW to (h.toLong() * targetW / w).toInt().coerceAtLeast(1)
    }

    fun widthMatches(w: Int, targetW: Int = PRINT_WIDTH) = w == targetW

    /** Scales slots by [scale] (e.g. after the frame was resized to the print width) and keeps them on the canvas. */
    fun scaleSlots(slots: List<SlotBox>, scale: Double, cw: Int, ch: Int): List<SlotBox> = slots.map { s ->
        val x = (s.x * scale).roundToInt()
        val y = (s.y * scale).roundToInt()
        // Scale the edges, not the size, so neighbouring slots keep their shared edges.
        val r = (s.right * scale).roundToInt()
        val b = (s.bottom * scale).roundToInt()
        SlotBox(x, y, r - x, b - y).clampTo(cw, ch)
    }

    fun snap(v: Int, grid: Int): Int = if (grid <= 1) v else ((v.toDouble() / grid).roundToInt() * grid)

    fun snapBox(b: SlotBox, grid: Int, cw: Int, ch: Int): SlotBox {
        val x = snap(b.x, grid)
        val y = snap(b.y, grid)
        val r = snap(b.right, grid)
        val bt = snap(b.bottom, grid)
        return SlotBox(x, y, (r - x).coerceAtLeast(grid.coerceAtLeast(MIN_SLOT)), (bt - y).coerceAtLeast(grid.coerceAtLeast(MIN_SLOT))).clampTo(cw, ch)
    }

    /**
     * Starting positions for [count] photos on a [cw]×[ch] frame: a vertical stack for strips (tall frames),
     * otherwise one row (2) or a 2×2 grid (3–4), with a margin of 4 % of the width and 4:3 photos where they fit.
     */
    fun defaultSlots(count: Int, cw: Int, ch: Int): List<SlotBox> {
        val n = count.coerceIn(MIN_PHOTOS, MAX_PHOTOS)
        val m = (cw * 0.04).roundToInt().coerceAtLeast(4)
        val tall = ch >= cw * 1.5
        return if (tall || n == 1) {
            // Strip: photos stacked in the top 80 %, the rest is left for the frame's text/logo.
            val usableH = (ch * if (n == 1 && !tall) 0.9 else 0.8).roundToInt() - m
            val slotH = ((usableH - m * (n - 1)) / n).coerceAtLeast(MIN_SLOT)
            val slotW = cw - 2 * m
            val h = minOf(slotH, (slotW * 3 / 4).coerceAtLeast(MIN_SLOT))
            (0 until n).map { i -> SlotBox(m, m + i * (h + m), slotW, h).clampTo(cw, ch) }
        } else {
            val cols = 2
            val rows = (n + 1) / 2
            val slotW = (cw - m * (cols + 1)) / cols
            val slotH = minOf((ch - m * (rows + 1)) / rows, slotW * 3 / 4).coerceAtLeast(MIN_SLOT)
            (0 until n).map { i -> SlotBox(m + (i % cols) * (slotW + m), m + (i / cols) * (slotH + m), slotW, slotH).clampTo(cw, ch) }
        }
    }

    /** Reading order: rows top to bottom (a slot joins a row when its centre lies inside a slot of that row), then left to right. */
    fun readingOrder(slots: List<SlotBox>): List<SlotBox> {
        val rows = mutableListOf<MutableList<SlotBox>>()
        for (s in slots.sortedBy { it.y }) {
            val cy = s.y + s.h / 2
            val row = rows.firstOrNull { r -> r.any { cy in it.y..it.bottom } }
            if (row != null) row += s else rows += mutableListOf(s)
        }
        return rows.flatMap { r -> r.sortedBy { it.x } }
    }
}

/**
 * Finds the transparent windows of a PNG frame (Round C2 "Detect transparent areas"): connected regions of pixels
 * with alpha below [alphaThreshold], 4-connected, larger than [minAreaFraction] of the image, as bounding boxes in
 * reading order, at most [maxSlots] (the largest ones win).
 */
object TransparencyDetector {
    fun hasTransparency(alpha: ByteArray, alphaThreshold: Int = 128): Boolean = alpha.any { (it.toInt() and 0xFF) < alphaThreshold }

    fun detect(
        alpha: ByteArray, w: Int, h: Int,
        alphaThreshold: Int = 128, minAreaFraction: Double = 0.01, maxSlots: Int = FrameMath.MAX_PHOTOS,
    ): List<SlotBox> {
        require(alpha.size == w * h)
        val seen = BooleanArray(w * h)
        val minArea = (w.toLong() * h * minAreaFraction).toLong().coerceAtLeast(16)
        val found = mutableListOf<Pair<SlotBox, Int>>()
        val stack = IntArray(w * h)
        for (start in 0 until w * h) {
            if (seen[start] || (alpha[start].toInt() and 0xFF) >= alphaThreshold) continue
            var top = 0
            stack[top++] = start
            seen[start] = true
            var minX = w; var minY = h; var maxX = -1; var maxY = -1; var area = 0
            while (top > 0) {
                val p = stack[--top]
                val x = p % w
                val y = p / w
                area++
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                // 4-connected neighbours.
                if (x > 0) top = push(alpha, seen, stack, top, p - 1, alphaThreshold)
                if (x < w - 1) top = push(alpha, seen, stack, top, p + 1, alphaThreshold)
                if (y > 0) top = push(alpha, seen, stack, top, p - w, alphaThreshold)
                if (y < h - 1) top = push(alpha, seen, stack, top, p + w, alphaThreshold)
            }
            if (area >= minArea) found += SlotBox(minX, minY, maxX - minX + 1, maxY - minY + 1) to area
        }
        val biggest = found.sortedByDescending { it.second }.take(maxSlots).map { it.first }
        return FrameMath.readingOrder(biggest)
    }

    private fun push(alpha: ByteArray, seen: BooleanArray, stack: IntArray, top: Int, p: Int, threshold: Int): Int {
        if (seen[p] || (alpha[p].toInt() and 0xFF) >= threshold) return top
        seen[p] = true
        stack[top] = p
        return top + 1
    }
}

/**
 * Builds the layout.json of an imported frame (Round C2) in the normal `.boothlayout` format: the frame image as
 * an image layer and one photo layer per slot. JPG (or a PNG without transparency): photos drawn on top of the
 * frame. PNG with transparency: photos underneath, frame on top.
 */
object FrameLayoutBuilder {
    fun build(id: String, name: String, width: Int, height: Int, frameSrc: String, slots: List<SlotBox>, frameOnTop: Boolean, dpi: Int = 203): String {
        val frameZ = if (frameOnTop) 2 else 0
        val photoZ = 1
        val layers: JsonArray = buildJsonArray {
            add(buildJsonObject {
                put("id", "frame"); put("type", "image"); put("x", 0); put("y", 0); put("w", width); put("h", height); put("z", frameZ)
                put("src", frameSrc); put("fit", "stretch")
            })
            slots.forEachIndexed { i, s ->
                add(buildJsonObject {
                    put("id", "photo${i + 1}"); put("type", "photo"); put("x", s.x); put("y", s.y); put("w", s.w); put("h", s.h); put("z", photoZ)
                    put("shot", i + 1); put("fit", "cover")
                })
            }
        }
        val doc = buildJsonObject {
            put("format", "boothlayout")
            put("formatVersion", 1)
            put("id", id)
            put("name", name)
            put("canvas", buildJsonObject { put("width", width); put("height", height); put("dpi", dpi); put("background", "#FFFFFF") })
            put("print", buildJsonObject { put("media", "80mm") })
            put("tags", buildJsonArray { add(JsonPrimitive("thermal")); add(JsonPrimitive("frame")) })
            put("layers", layers)
        }
        return doc.toString()
    }
}
