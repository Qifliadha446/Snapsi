package com.snapsi.booth.core.print

/** A piece of data to write, followed by a pause (F41 sending: chunks and band gaps). */
data class Segment(val bytes: ByteArray, val pauseAfterMs: Int) {
    override fun equals(other: Any?) = other is Segment && bytes.contentEquals(other.bytes) && pauseAfterMs == other.pauseAfterMs
    override fun hashCode() = bytes.contentHashCode() * 31 + pauseAfterMs
}

/** ESC/POS command encoding for 80/58 mm receipt printers (F41 Sending). No vendor SDK. */
object EscPos {
    /** ESC @ — initialise. */
    val INIT = byteArrayOf(0x1B, 0x40)
    /** ESC 3 0 — line spacing 0, so raster bands butt together. */
    val LINE_SPACING_0 = byteArrayOf(0x1B, 0x33, 0x00)
    /** DLE EOT 4 — real-time paper sensor status. */
    val STATUS_PAPER = byteArrayOf(0x10, 0x04, 0x04)
    /** GS V 66 0 — feed to the cutter and partial cut. */
    val PARTIAL_CUT = byteArrayOf(0x1D, 0x56, 66, 0)

    /** ESC 7 n1 n2 n3 — heating dots / time / interval (1.1.0, optional; printers that don't know it ignore it). */
    fun heat(dots: Int, time: Int, interval: Int): ByteArray =
        byteArrayOf(0x1B, 0x37, dots.coerceIn(0, 255).toByte(), time.coerceIn(0, 255).toByte(), interval.coerceIn(0, 255).toByte())

    /** ESC J n — print and feed n dot rows (8 rows ≈ 1 mm at 203 dpi). */
    fun feedDots(dots: Int): ByteArray = byteArrayOf(0x1B, 0x4A, dots.coerceIn(0, 255).toByte())

    /** Staff "Dorong kertas" (1.1.0): about 3 cm of blank paper. */
    const val PUSH_FEED_MM = 30

    /** Bytes for "Dorong kertas": init then [mm] of feed in ESC J steps of at most 255 dots. */
    fun pushFeed(mm: Int = PUSH_FEED_MM, dotsPerMm: Int = 8): ByteArray {
        var dots = (mm.coerceIn(1, 200) * dotsPerMm)
        var out = INIT
        while (dots > 0) { val n = minOf(255, dots); out += feedDots(n); dots -= n }
        return out
    }

    /** Bytes for "Potong" (1.1.0): init, then feed to the cutter and partial cut. */
    fun cutOnly(): ByteArray = INIT + PARTIAL_CUT

    /** ESC d n — print and feed n lines. */
    fun feed(lines: Int): ByteArray = byteArrayOf(0x1B, 0x64, lines.coerceIn(0, 255).toByte())

    /** GS v 0 m xL xH yL yH d… — one raster bit image band (m = 0, normal density). */
    fun rasterHeader(rowBytes: Int, rows: Int): ByteArray = byteArrayOf(
        0x1D, 0x76, 0x30, 0x00,
        (rowBytes and 0xFF).toByte(), ((rowBytes shr 8) and 0xFF).toByte(),
        (rows and 0xFF).toByte(), ((rows shr 8) and 0xFF).toByte(),
    )

    /** Splits packed rows into bands of [bandRows] rows, each as header + data (72 × 128 + 8 bytes by default). */
    fun bands(packed: ByteArray, rowBytes: Int, bandRows: Int): List<ByteArray> {
        require(rowBytes > 0 && packed.size % rowBytes == 0)
        val rows = packed.size / rowBytes
        val out = ArrayList<ByteArray>()
        var r = 0
        while (r < rows) {
            val n = minOf(bandRows, rows - r)
            val header = rasterHeader(rowBytes, n)
            val band = ByteArray(header.size + n * rowBytes)
            System.arraycopy(header, 0, band, 0, header.size)
            System.arraycopy(packed, r * rowBytes, band, header.size, n * rowBytes)
            out += band
            r += n
        }
        return out
    }

    /**
     * The full byte stream of one copy as write segments: init, line spacing, each band split into
     * [chunkSize] chunks with [chunkDelayMs] between chunks and [bandDelayMs] after each band, then feed and cut.
     */
    fun job(packed: ByteArray, rowBytes: Int, tuning: ThermalTuning, cut: Boolean): List<Segment> {
        val t = tuning.sanitised()
        val segs = ArrayList<Segment>()
        val (hDots, hTime, hInterval) = t.heatParams()
        segs += Segment(INIT + LINE_SPACING_0 + if (t.sendHeat) heat(hDots, hTime, hInterval) else ByteArray(0), 0)
        for (band in bands(packed, rowBytes, t.bandRows)) {
            var off = 0
            while (off < band.size) {
                val end = minOf(band.size, off + t.chunkSize)
                val last = end == band.size
                segs += Segment(band.copyOfRange(off, end), if (last) t.bandDelayMs else t.chunkDelayMs)
                off = end
            }
        }
        segs += Segment(feed(5) + if (cut) PARTIAL_CUT else ByteArray(0), 0)
        return segs
    }

    /** Timing guard (F41): budget = 2 s + rows ÷ 100 s. */
    fun timeBudgetMs(rows: Int): Long = 2000L + rows * 10L

    data class PaperStatus(val paperOut: Boolean, val nearEnd: Boolean)

    /** Decodes the DLE EOT 4 reply: bits 5–6 = paper out, bits 2–3 = paper near end. */
    fun parsePaperStatus(b: Int): PaperStatus = PaperStatus(paperOut = (b and 0x60) != 0, nearEnd = (b and 0x0C) != 0)
}
