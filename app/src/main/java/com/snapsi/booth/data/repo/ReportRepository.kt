package com.snapsi.booth.data.repo

import com.snapsi.booth.core.report.ReportPayment
import com.snapsi.booth.core.report.ReportPrint
import com.snapsi.booth.core.report.ReportSession
import com.snapsi.booth.data.db.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Everything the event report (Round D4) needs, read once. */
data class ReportData(val sessions: List<ReportSession>, val payments: List<ReportPayment>, val prints: List<ReportPrint>)

class ReportRepository(private val db: AppDatabase) {
    suspend fun load(eventId: String): ReportData = withContext(Dispatchers.IO) {
        ReportData(
            sessions = db.sessions().forEvent(eventId).map { ReportSession(it.createdAt, it.state, it.mode, it.packageName, it.packagePrints) },
            payments = db.payments().forEvent(eventId).map {
                ReportPayment(it.createdAt, it.paidAt, it.mode, it.item, it.amount, it.quantity, it.status, it.voucherCode, it.packageName)
            },
            prints = db.printUsage().forEvent(eventId).map { ReportPrint(it.at, it.sheets, it.paperMm) },
        )
    }
}
