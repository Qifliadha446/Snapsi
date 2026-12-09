package com.snapsi.booth.ui.settings

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.snapsi.booth.R
import com.snapsi.booth.core.csv.Csv
import com.snapsi.booth.core.money.Idr
import com.snapsi.booth.core.records.DailySummary
import com.snapsi.booth.core.records.PaymentRow
import com.snapsi.booth.data.db.Channel
import com.snapsi.booth.data.db.PaymentRecordEntity
import com.snapsi.booth.data.db.RecordEventEntity
import com.snapsi.booth.data.db.ShareRecordEntity
import com.snapsi.booth.data.db.ShareStatus
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.pin.LocalStaffGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Settings → Records (F32): status counts, items with history and retry/cancel, payments + daily summary, export. */
@Composable
fun RecordsTab(activeId: String?, onMedia: () -> Unit = {}, onReport: () -> Unit = {}, onBackup: () -> Unit = {}) {
    if (activeId == null) { ComingLater(stringResource(R.string.no_active_event)); return }
    val container = appContainer()
    val context = LocalContext.current
    val gate = LocalStaffGate.current
    val scope = rememberCoroutineScope()
    val shares by remember(activeId) { container.records.observeEvent(activeId) }.collectAsState(initial = emptyList())
    val payments by remember(activeId) { container.payments.observeEvent(activeId) }.collectAsState(initial = emptyList())
    var channel by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<ShareRecordEntity?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val exportTitle = stringResource(R.string.export)
    val blockedText = stringResource(R.string.event_delete_blocked)

    FormColumn {
        // Round D4/D5: end-of-event tools.
        SectionCard(stringResource(R.string.report_section)) {
            Text(stringResource(R.string.report_section_help))
            androidx.compose.material3.Button(onClick = onReport) { Text(stringResource(R.string.report_title)) }
            androidx.compose.material3.OutlinedButton(onClick = onBackup) { Text(stringResource(R.string.backup_title)) }
        }
        SectionCard(stringResource(R.string.media_section)) {
            Text(stringResource(R.string.media_section_help))
            androidx.compose.material3.Button(onClick = onMedia) { Text(stringResource(R.string.media_open_list)) }
        }
        SectionCard(stringResource(R.string.records_status_section)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(channel == null, { channel = null }, label = { Text(stringResource(R.string.records_all)) })
                FilterChip(channel == Channel.PRINT, { channel = Channel.PRINT }, label = { Text(stringResource(R.string.records_print)) })
                FilterChip(channel == Channel.OFFLINE_QR, { channel = Channel.OFFLINE_QR }, label = { Text(stringResource(R.string.records_offline_qr)) })
            }
            val filtered = shares.filter { channel == null || it.channel == channel }
            val counts = filtered.groupingBy { it.status }.eachCount()
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(ShareStatus.PENDING, ShareStatus.IN_PROGRESS, ShareStatus.SENT, ShareStatus.FAILED, ShareStatus.UNCERTAIN, ShareStatus.CANCELLED).forEach { st ->
                    val n = counts[st] ?: 0
                    if (n > 0) FilterChip(status == st, { status = if (status == st) null else st }, label = { Text("${statusLabel(st)} $n") })
                }
            }
            val list = filtered.filter { status == null || it.status == status }
            if (list.isEmpty()) Text(stringResource(R.string.records_none))
            list.take(300).forEach { r ->
                Column(Modifier.fillMaxWidth().clickable { detail = r }.padding(vertical = 6.dp)) {
                    Text("${if (r.channel == Channel.PRINT) stringResource(R.string.records_print) else stringResource(R.string.records_offline_qr)} · ${statusLabel(r.status)}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.records_item_meta, r.sessionId, r.copies, DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(r.createdAt))) +
                            (if (r.downloads > 0) " · ↓${r.downloads}" else "") + (if (r.mediaDeleted) " · " + stringResource(R.string.records_media_deleted) else ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                HorizontalDivider()
            }
        }

        PaymentsSection(payments)

        SectionCard(stringResource(R.string.records_export_section)) {
            Text(stringResource(R.string.records_export_help), style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                scope.launch {
                    val filesOut = withContext(Dispatchers.IO) { exportCsv(container, activeId) }
                    container.settings.setLastExport(System.currentTimeMillis())
                    val uris = ArrayList(filesOut.map { FileProvider.getUriForFile(context, context.packageName + ".files", it) })
                    val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                        type = "text/csv"
                        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                        clipData = ClipData.newRawUri("shares.csv", uris[0]).apply { addItem(ClipData.Item(uris[1])) }
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(send, exportTitle))
                }
            }) { Text(stringResource(R.string.records_export_csv)) }
            OutlinedButton(onClick = { gate.request(force = true) { confirmDelete = true } }) { Text(stringResource(R.string.records_delete_all)) }
        }
    }

    detail?.let { r -> RecordDetail(r) { detail = null } }
    message?.let { m -> AlertDialog(onDismissRequest = { message = null }, text = { Text(m) }, confirmButton = { TextButton(onClick = { message = null }) { Text(stringResource(R.string.ok)) } }) }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.records_delete_all)) },
            text = { Text(stringResource(R.string.records_delete_body, shares.size, payments.size)) },
            confirmButton = {
                Button(onClick = {
                    confirmDelete = false
                    scope.launch { if (!container.deleteEventRecords(activeId)) message = blockedText }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun PaymentsSection(payments: List<PaymentRecordEntity>) {
    val summary = remember(payments) {
        DailySummary.of(payments.map { PaymentRow(it.mode, it.item, it.quantity, it.amount, it.status, it.manualOverride, it.createdAt, it.paidAt) })
    }
    SectionCard(stringResource(R.string.records_payments_section)) {
        if (summary.isEmpty()) Text(stringResource(R.string.records_none))
        summary.forEach { d ->
            Text(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date.from(d.day.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant())), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.summary_sessions, d.sessions, d.extraPrints))
            Text(stringResource(R.string.summary_qris, d.byMode["staticQris"]?.count ?: 0, Idr.format(d.byMode["staticQris"]?.idr ?: 0)))
            Text(stringResource(R.string.summary_voucher, d.byMode["voucher"]?.count ?: 0))
            Text(stringResource(R.string.summary_free, d.byMode["free"]?.count ?: 0))
            Text(stringResource(R.string.summary_total, Idr.format(d.totalIdr)), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.summary_other, d.cancelledOrExpired, d.refunds.count, d.manualOverrides), style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
        }
        val pending = payments.filter { it.status == "pending" }
        if (pending.isNotEmpty()) {
            Text(stringResource(R.string.records_pending_payments), style = MaterialTheme.typography.titleSmall)
            pending.forEach { p -> Text("${Idr.format(p.amount)} · ${p.item} · ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(p.createdAt))}", style = MaterialTheme.typography.bodySmall) }
        }
        Text(stringResource(R.string.records_latest_payments), style = MaterialTheme.typography.titleSmall)
        payments.take(50).forEach { p ->
            Text(
                "${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(p.paidAt ?: p.createdAt))} · ${p.mode} · ${Idr.format(p.amount)} · ${p.status}" +
                    (p.voucherCode?.let { " · $it" } ?: "") + (p.staffRefNote?.let { " · ref $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun RecordDetail(r: ShareRecordEntity, onClose: () -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val history by produceState<List<RecordEventEntity>>(emptyList(), r.id) { value = container.records.history(r.id) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.records_detail_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${r.channel} · ${statusLabel(r.status)} · ${r.copies}×")
                Text(stringResource(R.string.records_session, r.sessionId), style = MaterialTheme.typography.bodySmall)
                r.lastError?.let { Text(errorLabel(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                r.paymentId?.let { Text(stringResource(R.string.records_paid_by, it), style = MaterialTheme.typography.bodySmall) }
                HorizontalDivider()
                history.forEach { h ->
                    Text("${DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(h.at))} ${h.fromStatus ?: "—"} → ${h.toStatus} (${h.actor}) ${h.reason ?: ""}", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Row {
                if (r.channel == Channel.PRINT && (r.status == ShareStatus.FAILED || r.status == ShareStatus.UNCERTAIN)) {
                    TextButton(onClick = { scope.launch { container.printQueue.retry(r.id) }; onClose() }) { Text(stringResource(R.string.retry)) }
                }
                if (r.channel == Channel.PRINT && r.status == ShareStatus.PENDING) {
                    TextButton(onClick = { scope.launch { container.printQueue.cancel(r.id) }; onClose() }) { Text(stringResource(R.string.cancel)) }
                }
                TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
            }
        },
    )
}

/** Writes shares.csv and payments.csv with the F32 columns. */
internal suspend fun exportCsv(container: com.snapsi.booth.AppContainer, eventId: String): List<File> {
    val eventName = container.events.get(eventId)?.name.orEmpty()
    val shares = container.db.shares().forEvent(eventId)
    val payments = container.db.payments().forEvent(eventId)
    val sharesCsv = Csv.write(
        listOf("id", "event", "session", "channel", "recipient_masked", "copies", "status", "attempts", "last_error", "created_at", "updated_at"),
        shares.map { listOf(it.id, eventName, it.sessionId, it.channel, it.recipient?.let(AppLog::mask), it.copies.toString(), it.status, it.attempts.toString(), it.lastError, Csv.time(it.createdAt), Csv.time(it.updatedAt)) },
    )
    val paymentsCsv = Csv.write(
        listOf("id", "event", "session", "mode", "item", "quantity", "amount_idr", "status", "confirmed_by", "voucher", "gateway_ref", "staff_note", "manual_override", "created_at", "paid_at", "refunded_at", "refund_reason", "package", "package_prints"),
        payments.map {
            listOf(it.id, eventName, it.sessionId, it.mode, it.item, it.quantity.toString(), it.amount.toString(), it.status, it.confirmedBy, it.voucherCode,
                it.gatewayRef, it.staffRefNote, it.manualOverride.toString(), Csv.time(it.createdAt), Csv.time(it.paidAt), Csv.time(it.refundedAt), it.refundReason,
                it.packageName, it.packagePrints.toString())
        },
    )
    val a = File(container.files.exports, "shares.csv").apply { writeText(sharesCsv, Charsets.UTF_8) }
    val b = File(container.files.exports, "payments.csv").apply { writeText(paymentsCsv, Charsets.UTF_8) }
    return listOf(a, b)
}
