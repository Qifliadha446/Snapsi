package com.snapsi.booth.ui.report

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.snapsi.booth.R
import com.snapsi.booth.core.money.Idr
import com.snapsi.booth.core.report.EventReport
import com.snapsi.booth.core.report.EventReports
import com.snapsi.booth.core.report.ReportLine
import java.io.File
import java.io.FileOutputStream
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Readable name for a report key (payment type, package placeholder, capture mode). */
fun reportLabel(context: Context, key: String): String = when (key) {
    EventReports.TYPE_QRIS -> context.getString(R.string.report_type_qris)
    EventReports.TYPE_VOUCHER -> context.getString(R.string.report_type_voucher)
    EventReports.TYPE_FREE -> context.getString(R.string.report_type_free)
    EventReports.TYPE_GATEWAY -> context.getString(R.string.report_type_gateway)
    EventReports.PACKAGE_EXTRA_PRINTS -> context.getString(R.string.report_extra_prints)
    EventReports.PACKAGE_NONE -> context.getString(R.string.report_no_package)
    "photo" -> context.getString(R.string.mode_photo)
    "gif" -> context.getString(R.string.mode_gif)
    "boomerang" -> context.getString(R.string.mode_boomerang)
    "video" -> context.getString(R.string.mode_video)
    else -> key
}

fun reportDayLabel(context: Context, r: EventReport): String =
    r.day?.let { DateFormat.getDateInstance(DateFormat.LONG).format(Date.from(it.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant())) }
        ?: context.getString(R.string.report_all_days)

fun paperMetres(mm: Long): String = String.format(Locale.getDefault(), "%.1f m", mm / 1000.0)

/** A one-page A4 summary of [r] (Round D4), written with Android's PdfDocument. */
object ReportPdf {
    private const val W = 595
    private const val H = 842
    private const val MARGIN = 48f

    fun write(context: Context, r: EventReport, out: File) {
        val doc = PdfDocument()
        val ink = android.graphics.Color.BLACK
        val grey = android.graphics.Color.DKGRAY
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 22f; typeface = Typeface.DEFAULT_BOLD }
        val head = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 13f; typeface = Typeface.DEFAULT_BOLD }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 11f }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = grey; textSize = 9f }
        val right = Paint(body).apply { textAlign = Paint.Align.RIGHT }
        val smallRight = Paint(small).apply { textAlign = Paint.Align.RIGHT }
        val rule = Paint().apply { color = grey; strokeWidth = 0.5f }
        val flow = com.snapsi.booth.core.report.PageFlow(MARGIN + 10, H - MARGIN - 16)
        var page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, 1).create())
        var c = page.canvas

        fun finish() {
            c.drawText(context.getString(R.string.report_pdf_footer), MARGIN, H - MARGIN / 2, small)
            c.drawText(flow.page.toString(), W - MARGIN, H - MARGIN / 2, smallRight)
            doc.finishPage(page)
        }
        // V1: continue on a new page instead of dropping lines past the bottom margin.
        fun room(dy: Float) {
            val old = flow.page
            if (!flow.reserve(dy)) return
            c.drawText(context.getString(R.string.report_pdf_footer), MARGIN, H - MARGIN / 2, small)
            c.drawText(old.toString(), W - MARGIN, H - MARGIN / 2, smallRight)
            doc.finishPage(page)
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, flow.page).create())
            c = page.canvas
            c.drawText(r.eventName.take(60), MARGIN, MARGIN - 16, small)
        }
        fun text(t: String, p: Paint, dy: Float) { room(dy); c.drawText(t, MARGIN, flow.y, p); flow.advance(dy) }
        fun line(label: String, count: String, amount: String) {
            room(16f)
            c.drawText(label.take(48), MARGIN + 8, flow.y, body)
            c.drawText(count, W - MARGIN - 130, flow.y, right)
            c.drawText(amount, W - MARGIN, flow.y, right)
            flow.advance(16f)
        }
        fun section(name: String) {
            room(48f) // keep a heading with at least two lines under it
            flow.advance(8f); text(name, head, 6f); c.drawLine(MARGIN, flow.y, W - MARGIN, flow.y, rule); flow.advance(14f)
        }
        fun gap(dy: Float) = flow.advance(dy)
        fun lines(list: List<ReportLine>, amounts: Boolean = true) {
            if (list.isEmpty()) line("—", "", "")
            list.forEach { line(reportLabel(context, it.key), it.count.toString(), if (amounts) Idr.format(it.amount) else "") }
        }

        text(r.eventName.take(60), title, 22f)
        text(context.getString(R.string.report_pdf_subtitle, reportDayLabel(context, r)), body, 14f)
        text(context.getString(R.string.report_pdf_generated, DateFormat.getDateTimeInstance().format(Date())), small, 8f)

        section(context.getString(R.string.report_sessions))
        line(context.getString(R.string.report_sessions_completed), r.sessionsCompleted.toString(), "")
        line(context.getString(R.string.report_sessions_cancelled), r.sessionsCancelled.toString(), "")
        lines(r.sessionsByMode, amounts = false)

        section(context.getString(R.string.report_revenue))
        line(context.getString(R.string.report_revenue_total), r.revenueByPaymentType.sumOf { it.count }.toString(), Idr.format(r.revenue))
        gap(4f); text(context.getString(R.string.report_by_package), small, 14f)
        lines(r.revenueByPackage)
        gap(4f); text(context.getString(R.string.report_by_payment), small, 14f)
        lines(r.revenueByPaymentType)
        line(context.getString(R.string.report_refunds), r.refunds.count.toString(), Idr.format(r.refunds.amount))

        section(context.getString(R.string.report_printing))
        line(context.getString(R.string.report_strips), r.stripsPrinted.toString(), "")
        line(context.getString(R.string.report_paper), "", paperMetres(r.paperMm))

        section(context.getString(R.string.report_vouchers))
        line(context.getString(R.string.report_vouchers_used), r.vouchersUsed.toString(), "")
        line(context.getString(R.string.report_voucher_codes), r.voucherCodes.toString(), "")

        finish()
        out.parentFile?.mkdirs()
        FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
    }
}
