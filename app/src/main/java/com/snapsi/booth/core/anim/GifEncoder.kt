package com.snapsi.booth.core.anim

import java.io.OutputStream

/**
 * Animated GIF89a writer (F10 GIF / boomerang output, Round A). Pure Kotlin: one global palette (median cut
 * over samples of all frames), no dithering, NETSCAPE loop extension, LZW image data in 255-byte sub-blocks.
 */
class GifEncoder(
    private val out: OutputStream,
    private val width: Int,
    private val height: Int,
    palette: IntArray,
    loopCount: Int = 0,
) {
    private val mapper = PaletteMapper(palette)
    private var finished = false

    init {
        require(width in 1..65535 && height in 1..65535)
        require(palette.size in 1..256)
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        le16(width); le16(height)
        out.write(0xF7) // global colour table, 8 bits colour resolution, 256 entries
        out.write(0)    // background colour index
        out.write(0)    // pixel aspect ratio
        for (i in 0 until 256) {
            val c = palette.getOrElse(i) { 0 }
            out.write((c shr 16) and 0xFF); out.write((c shr 8) and 0xFF); out.write(c and 0xFF)
        }
        // NETSCAPE2.0 application extension: loop forever (0) or n times.
        out.write(0x21); out.write(0xFF); out.write(11)
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(3); out.write(1); le16(loopCount); out.write(0)
    }

    /** Adds one frame of packed ARGB pixels (alpha ignored); [delayCs] in 1/100 s. */
    fun addFrame(argb: IntArray, delayCs: Int) {
        check(!finished)
        require(argb.size == width * height)
        // Graphic control extension: disposal "do not dispose", no transparency.
        out.write(0x21); out.write(0xF9); out.write(4); out.write(0x04)
        le16(delayCs.coerceIn(0, 65535)); out.write(0); out.write(0)
        // Image descriptor: full frame, no local colour table.
        out.write(0x2C); le16(0); le16(0); le16(width); le16(height); out.write(0)
        val indices = ByteArray(argb.size)
        for (i in argb.indices) indices[i] = mapper.index(argb[i]).toByte()
        out.write(MIN_CODE_SIZE)
        Lzw.encode(indices, MIN_CODE_SIZE, out)
    }

    fun finish() {
        if (finished) return
        finished = true
        out.write(0x3B)
        out.flush()
    }

    private fun le16(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }

    companion object {
        const val MIN_CODE_SIZE = 8
    }
}

/** Nearest-colour lookup with a 15-bit (5-5-5) cache. */
class PaletteMapper(private val palette: IntArray) {
    private val cache = IntArray(32768) { -1 }

    fun index(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        val key = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
        val hit = cache[key]
        if (hit >= 0) return hit
        // Search with the bin centre, so every pixel in the bin maps the same way.
        val cr = ((r shr 3) shl 3) + 4
        val cg = ((g shr 3) shl 3) + 4
        val cb = ((b shr 3) shl 3) + 4
        var best = 0
        var bestD = Int.MAX_VALUE
        for (i in palette.indices) {
            val p = palette[i]
            val dr = ((p shr 16) and 0xFF) - cr
            val dg = ((p shr 8) and 0xFF) - cg
            val db = (p and 0xFF) - cb
            val d = 3 * dr * dr + 4 * dg * dg + 2 * db * db
            if (d < bestD) { bestD = d; best = i }
        }
        cache[key] = best
        return best
    }
}

/** Median-cut palette over a 5-5-5 histogram of sample pixels. */
object GifPalette {
    fun build(samples: IntArray, maxColors: Int = 256): IntArray {
        val hist = IntArray(32768)
        for (p in samples) {
            val key = ((((p shr 16) and 0xFF) shr 3) shl 10) or ((((p shr 8) and 0xFF) shr 3) shl 5) or ((p and 0xFF) shr 3)
            hist[key]++
        }
        val bins = (0 until 32768).filter { hist[it] > 0 }.toIntArray()
        if (bins.isEmpty()) return intArrayOf(0)
        val boxes = ArrayList<IntArray>().apply { add(bins) }
        while (boxes.size < maxColors) {
            // Split the box with the widest channel range (ties: most pixels).
            var pick = -1
            var pickRange = 0
            var pickChannel = 0
            for ((i, box) in boxes.withIndex()) {
                if (box.size < 2) continue
                for (ch in 0..2) {
                    var lo = 31; var hi = 0
                    for (k in box) { val v = channel(k, ch); if (v < lo) lo = v; if (v > hi) hi = v }
                    if (hi - lo > pickRange) { pickRange = hi - lo; pick = i; pickChannel = ch }
                }
            }
            if (pick < 0) break
            val box = boxes[pick]
            val sorted = box.sortedBy { channel(it, pickChannel) }
            val total = sorted.sumOf { hist[it].toLong() }
            var acc = 0L
            var cut = 1
            for ((i, k) in sorted.withIndex()) {
                acc += hist[k]
                if (acc * 2 >= total) { cut = (i + 1).coerceIn(1, sorted.size - 1); break }
            }
            boxes[pick] = sorted.subList(0, cut).toIntArray()
            boxes.add(sorted.subList(cut, sorted.size).toIntArray())
        }
        return IntArray(boxes.size) { i ->
            var n = 0L; var r = 0L; var g = 0L; var b = 0L
            for (k in boxes[i]) {
                val c = hist[k].toLong()
                n += c
                r += c * ((channel(k, 0) shl 3) + 4)
                g += c * ((channel(k, 1) shl 3) + 4)
                b += c * ((channel(k, 2) shl 3) + 4)
            }
            (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
        }
    }

    private fun channel(key: Int, ch: Int): Int = when (ch) {
        0 -> (key shr 10) and 31
        1 -> (key shr 5) and 31
        else -> key and 31
    }
}

/** GIF LZW: variable code width from minCodeSize + 1 up to 12 bits, clear on a full table, LSB-first packing. */
object Lzw {
    private const val MAX_CODES = 4096

    fun encode(indices: ByteArray, minCodeSize: Int, out: OutputStream) {
        val clear = 1 shl minCodeSize
        val eoi = clear + 1
        val blocks = SubBlockWriter(out)
        var codeSize = minCodeSize + 1
        var next = eoi + 1
        // (prefix << 8 | byte) → code, valid only for the current generation (avoids clearing the table).
        val table = IntArray(MAX_CODES shl 8)
        val gen = IntArray(MAX_CODES shl 8)
        var g = 1
        var bitBuf = 0L
        var bitCount = 0
        fun emit(code: Int) {
            bitBuf = bitBuf or (code.toLong() shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                blocks.write((bitBuf and 0xFF).toInt())
                bitBuf = bitBuf ushr 8
                bitCount -= 8
            }
        }
        emit(clear)
        if (indices.isEmpty()) {
            emit(eoi)
        } else {
            var prefix = indices[0].toInt() and 0xFF
            for (i in 1 until indices.size) {
                val k = indices[i].toInt() and 0xFF
                val key = (prefix shl 8) or k
                if (gen[key] == g) {
                    prefix = table[key]
                    continue
                }
                emit(prefix)
                if (next < MAX_CODES) {
                    table[key] = next
                    gen[key] = g
                    // Widen after the code that needs the extra bit has been assigned (decoder lags by one).
                    if (next == (1 shl codeSize) && codeSize < 12) codeSize++
                    next++
                } else {
                    emit(clear)
                    g++
                    codeSize = minCodeSize + 1
                    next = eoi + 1
                }
                prefix = k
            }
            emit(prefix)
            // The decoder adds one more entry after reading the last code and may widen before EOI.
            if (next < MAX_CODES && next == (1 shl codeSize) && codeSize < 12) codeSize++
            emit(eoi)
        }
        if (bitCount > 0) blocks.write((bitBuf and 0xFF).toInt())
        blocks.finish()
    }

    private class SubBlockWriter(private val out: OutputStream) {
        private val buf = ByteArray(255)
        private var n = 0
        fun write(b: Int) {
            buf[n++] = b.toByte()
            if (n == 255) flush()
        }
        private fun flush() {
            if (n == 0) return
            out.write(n); out.write(buf, 0, n); n = 0
        }
        fun finish() { flush(); out.write(0) }
    }
}
