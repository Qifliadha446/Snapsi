package com.snapsi.booth.core.records

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The fields of a payment record the summary needs (F32 Payments screen). */
data class PaymentRow(
    val mode: String,
    val item: String,
    val quantity: Int,
    val amount: Long,
    val status: String,
    val manualOverride: Boolean,
    val createdAt: Long,
    val paidAt: Long?,
)

data class ModeTotal(val count: Int, val idr: Long)

data class DaySummary(
    val day: LocalDate,
    /** Paid sessions (all modes, including free and voucher). */
    val sessions: Int,
    /** Paid extra-print records. */
    val extraPrints: Int,
    /** Paid records by mode: staticQris, dynamicQris, voucher, free. */
    val byMode: Map<String, ModeTotal>,
    val refunds: ModeTotal,
    val manualOverrides: Int,
    val cancelledOrExpired: Int,
) {
    val totalIdr: Long get() = byMode.values.sumOf { it.idr }
}

/** Daily summary per event: count and IDR total by mode, for reconciliation with the merchant report (F42, F32). */
object DailySummary {
    val MODES = listOf("staticQris", "dynamicQris", "voucher", "free")

    fun of(rows: List<PaymentRow>, zone: ZoneId = ZoneId.systemDefault()): List<DaySummary> {
        fun dayOf(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        return rows.groupBy { dayOf(it.paidAt ?: it.createdAt) }.toSortedMap(compareByDescending { it }).map { (day, list) ->
            val paid = list.filter { it.status == "paid" }
            DaySummary(
                day = day,
                sessions = paid.filter { it.item == "session" }.sumOf { it.quantity },
                extraPrints = paid.filter { it.item == "extraPrint" }.sumOf { it.quantity },
                byMode = MODES.associateWith { m -> paid.filter { it.mode == m }.let { ModeTotal(it.size, it.sumOf { r -> r.amount }) } },
                refunds = list.filter { it.status == "refunded" }.let { ModeTotal(it.size, it.sumOf { r -> r.amount }) },
                manualOverrides = list.count { it.manualOverride },
                cancelledOrExpired = list.count { it.status == "cancelled" || it.status == "expired" },
            )
        }
    }
}
