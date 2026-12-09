package com.snapsi.booth.core.report

import com.snapsi.booth.core.csv.Csv
import com.snapsi.booth.core.money.Idr
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Report inputs, copied from the database rows so this stays pure and testable (Round D4). */
data class ReportSession(val createdAt: Long, val state: String, val mode: String, val packageName: String?, val packagePrints: Int)
data class ReportPayment(
    val createdAt: Long, val paidAt: Long?, val mode: String, val item: String, val amount: Long, val quantity: Int,
    val status: String, val voucherCode: String?, val packageName: String?,
)
data class ReportPrint(val at: Long, val sheets: Int, val paperMm: Int)

/** One line of a breakdown: how many and how much (whole rupiah). */
data class ReportLine(val key: String, val count: Int, val amount: Long)

data class EventReport(
    val eventName: String,
    /** null = all days of the event. */
    val day: LocalDate?,
    val sessionsCompleted: Int,
    val sessionsCancelled: Int,
    val sessionsByMode: List<ReportLine>,
    val revenue: Long,
    val revenueByPackage: List<ReportLine>,
    val revenueByPaymentType: List<ReportLine>,
    /** Refunded or waiting for a refund; not in [revenue]. */
    val refunds: ReportLine,
    val stripsPrinted: Int,
    val paperMm: Long,
    val vouchersUsed: Int,
    val voucherCodes: Int,
    val firstAt: Long?,
    val lastAt: Long?,
)

object EventReports {
    /** Payment-type keys (shown translated in the app; as is in the CSV). */
    const val TYPE_QRIS = "qris"
    const val TYPE_VOUCHER = "voucher"
    const val TYPE_FREE = "free"
    const val TYPE_GATEWAY = "gateway"
    /** Package keys for payments without a package. */
    const val PACKAGE_EXTRA_PRINTS = "extraPrints"
    const val PACKAGE_NONE = "other"

    private const val PAID = "paid"
    private const val REFUNDED = "refunded"
    private const val NEEDS_REFUND = "needsRefund"
    private const val COMPLETED = "completed"
    private const val CANCELLED = "cancelled"

    fun dayOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    /** Days with any activity, newest first. */
    fun days(sessions: List<ReportSession>, payments: List<ReportPayment>, prints: List<ReportPrint>, zone: ZoneId): List<LocalDate> =
        (sessions.map { it.createdAt } + payments.map { it.paidAt ?: it.createdAt } + prints.map { it.at })
            .map { dayOf(it, zone) }.distinct().sortedDescending()

    fun paymentType(mode: String, confirmedByGateway: Boolean = false): String = when {
        mode == "voucher" -> TYPE_VOUCHER
        mode == "free" -> TYPE_FREE
        mode == "dynamicQris" || confirmedByGateway -> TYPE_GATEWAY
        else -> TYPE_QRIS
    }

    fun build(
        eventName: String, sessions: List<ReportSession>, payments: List<ReportPayment>, prints: List<ReportPrint>,
        day: LocalDate?, zone: ZoneId,
    ): EventReport {
        fun inDay(ms: Long) = day == null || dayOf(ms, zone) == day
        val s = sessions.filter { inDay(it.createdAt) }
        val p = payments.filter { inDay(it.paidAt ?: it.createdAt) }
        val pr = prints.filter { inDay(it.at) }
        val paid = p.filter { it.status == PAID }
        val refunded = p.filter { it.status == REFUNDED || it.status == NEEDS_REFUND }
        fun lines(list: List<ReportPayment>, key: (ReportPayment) -> String) =
            list.groupBy(key).map { (k, v) -> ReportLine(k, v.size, v.sumOf { it.amount }) }.sortedWith(compareByDescending<ReportLine> { it.amount }.thenBy { it.key })
        val completed = s.filter { it.state == COMPLETED }
        val vouchers = paid.filter { it.mode == "voucher" }
        val times = s.map { it.createdAt } + p.map { it.paidAt ?: it.createdAt } + pr.map { it.at }
        return EventReport(
            eventName = eventName,
            day = day,
            sessionsCompleted = completed.size,
            sessionsCancelled = s.count { it.state == CANCELLED },
            sessionsByMode = completed.groupBy { it.mode }.map { (k, v) -> ReportLine(k, v.size, 0) }.sortedByDescending { it.count },
            revenue = paid.sumOf { it.amount },
            revenueByPackage = lines(paid) { it.packageName?.takeIf { n -> n.isNotBlank() } ?: if (it.item == "extraPrint") PACKAGE_EXTRA_PRINTS else PACKAGE_NONE },
            revenueByPaymentType = lines(paid) { paymentType(it.mode) },
            refunds = ReportLine("refunds", refunded.size, refunded.sumOf { it.amount }),
            stripsPrinted = pr.sumOf { it.sheets },
            paperMm = pr.sumOf { it.paperMm.toLong() },
            vouchersUsed = vouchers.size,
            voucherCodes = vouchers.mapNotNull { it.voucherCode }.distinct().size,
            firstAt = times.minOrNull(),
            lastAt = times.maxOrNull(),
        )
    }

    /** The report as a CSV: one row per figure (section, item, count, amount in rupiah, amount formatted). */
    fun csv(r: EventReport): String {
        val rows = mutableListOf<List<String?>>()
        fun row(section: String, item: String, count: Int?, amount: Long?) =
            rows.add(listOf(section, item, count?.toString(), amount?.toString(), amount?.let(Idr::format)))
        row("event", r.eventName, null, null)
        row("day", r.day?.toString() ?: "all", null, null)
        row("sessions", "completed", r.sessionsCompleted, null)
        row("sessions", "cancelled", r.sessionsCancelled, null)
        r.sessionsByMode.forEach { row("sessions by mode", it.key, it.count, null) }
        row("revenue", "total", r.revenueByPaymentType.sumOf { it.count }, r.revenue)
        r.revenueByPackage.forEach { row("revenue by package", it.key, it.count, it.amount) }
        r.revenueByPaymentType.forEach { row("revenue by payment type", it.key, it.count, it.amount) }
        row("refunds", "refunded or to refund", r.refunds.count, r.refunds.amount)
        row("printing", "strips printed", r.stripsPrinted, null)
        row("printing", "paper used (mm)", r.paperMm.toInt(), null)
        row("vouchers", "used", r.vouchersUsed, null)
        row("vouchers", "different codes", r.voucherCodes, null)
        rows.add(listOf("time", "first", null, null, Csv.time(r.firstAt)))
        rows.add(listOf("time", "last", null, null, Csv.time(r.lastAt)))
        return Csv.write(listOf("section", "item", "count", "amount_idr", "amount"), rows)
    }
}
