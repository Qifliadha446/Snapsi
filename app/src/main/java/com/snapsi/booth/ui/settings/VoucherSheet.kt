package com.snapsi.booth.ui.settings

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.snapsi.booth.core.qr.QrMatrix
import com.snapsi.booth.core.voucher.Vouchers
import com.snapsi.booth.data.db.VoucherEntity
import java.io.File

/** Printable A4 PDF sheet of voucher QR codes (F42: "export and print them as a sheet of QR codes"). */
object VoucherSheet {
    private const val W = 595 // A4 in points
    private const val H = 842
    private const val COLS = 3
    private const val ROWS = 5

    fun write(vouchers: List<VoucherEntity>, eventName: String, out: File) {
        val doc = PdfDocument()
        val perPage = COLS * ROWS
        val cellW = (W - 60) / COLS.toFloat()
        val cellH = (H - 90) / ROWS.toFloat()
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textAlign = Paint.Align.CENTER }
        val dark = Paint().apply { color = Color.BLACK }
        val frame = Paint().apply { color = Color.LTGRAY; style = Paint.Style.STROKE; strokeWidth = 0.5f }
        vouchers.chunked(perPage).forEachIndexed { pageIndex, chunk ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageIndex + 1).create())
            val c = page.canvas
            text.textSize = 14f; text.typeface = Typeface.DEFAULT_BOLD
            c.drawText(eventName.take(60), W / 2f, 40f, text)
            chunk.forEachIndexed { i, v ->
                val col = i % COLS
                val row = i / COLS
                val x = 30 + col * cellW
                val y = 60 + row * cellH
                c.drawRect(x + 4, y + 4, x + cellW - 4, y + cellH - 4, frame)
                val code = Vouchers.display(v.code)
                val m = QrMatrix.encode(code, 'M', 2)
                val side = minOf(cellW, cellH) - 50
                val mod = side / m.size
                val qx = x + (cellW - side) / 2
                val qy = y + 10
                for (yy in 0 until m.size) for (xx in 0 until m.size) {
                    if (m[xx, yy]) c.drawRect(qx + xx * mod, qy + yy * mod, qx + (xx + 1) * mod, qy + (yy + 1) * mod, dark)
                }
                text.textSize = 13f; text.typeface = Typeface.MONOSPACE
                c.drawText(code, x + cellW / 2, qy + side + 16, text)
                text.textSize = 8f; text.typeface = Typeface.DEFAULT
                val kind = if (v.prints > 0) "${v.prints} print(s)" else "1 session"
                c.drawText("$kind · ${v.usesTotal} use(s)", x + cellW / 2, qy + side + 28, text)
            }
            doc.finishPage(page)
        }
        out.outputStream().use { doc.writeTo(it) }
        doc.close()
    }
}
