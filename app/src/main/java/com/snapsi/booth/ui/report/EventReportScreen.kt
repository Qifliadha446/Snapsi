package com.snapsi.booth.ui.report

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.money.Idr
import com.snapsi.booth.core.report.EventReport
import com.snapsi.booth.core.report.EventReports
import com.snapsi.booth.core.report.ReportLine
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.data.repo.ReportData
import com.snapsi.booth.ui.components.Exporter
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.appContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** Staff-only event report (Round D4): per event, all days or one day; CSV and one-page PDF export. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventReportScreen(nav: NavHostController) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    var event by remember { mutableStateOf<Event?>(null) }
    var data by remember { mutableStateOf<ReportData?>(null) }
    var day by remember { mutableStateOf<LocalDate?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val id = container.settings.current().activeEventId ?: return@LaunchedEffect
        event = container.events.get(id)
        data = container.reports.load(id)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.report_title)) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { pad ->
        FormColumn(Modifier.padding(pad)) {
            val e = event
            val d = data
            if (e == null || d == null) {
                Text(stringResource(if (e == null && d == null) R.string.loading else R.string.no_active_event))
                return@FormColumn
            }
            val days = remember(d) { EventReports.days(d.sessions, d.payments, d.prints, zone) }
            val r = remember(d, day) { EventReports.build(e.name, d.sessions, d.payments, d.prints, day, zone) }

            Text(e.name, style = MaterialTheme.typography.headlineSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(day == null, { day = null }, label = { Text(stringResource(R.string.report_all_days)) })
                days.forEach { dd -> FilterChip(day == dd, { day = dd }, label = { Text(dd.toString()) }) }
            }

            SectionCard(stringResource(R.string.report_sessions)) {
                Line(stringResource(R.string.report_sessions_completed), r.sessionsCompleted.toString())
                Line(stringResource(R.string.report_sessions_cancelled), r.sessionsCancelled.toString())
                r.sessionsByMode.forEach { Line("  " + reportLabel(context, it.key), it.count.toString()) }
            }
            SectionCard(stringResource(R.string.report_revenue)) {
                Text(Idr.format(r.revenue), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.report_by_package), style = MaterialTheme.typography.labelLarge)
                Lines(r.revenueByPackage)
                Text(stringResource(R.string.report_by_payment), style = MaterialTheme.typography.labelLarge)
                Lines(r.revenueByPaymentType)
                if (r.refunds.count > 0) Line(stringResource(R.string.report_refunds), "${r.refunds.count} × · ${Idr.format(r.refunds.amount)}")
            }
            SectionCard(stringResource(R.string.report_printing)) {
                Line(stringResource(R.string.report_strips), r.stripsPrinted.toString())
                Line(stringResource(R.string.report_paper), paperMetres(r.paperMm))
            }
            SectionCard(stringResource(R.string.report_vouchers)) {
                Line(stringResource(R.string.report_vouchers_used), r.vouchersUsed.toString())
                Line(stringResource(R.string.report_voucher_codes), r.voucherCodes.toString())
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { export(scope, context, r, pdf = false, { busy = it }, { error = it }) }, enabled = !busy) { Text(stringResource(R.string.report_export_csv)) }
                OutlinedButton(onClick = { export(scope, context, r, pdf = true, { busy = it }, { error = it }) }, enabled = !busy) { Text(stringResource(R.string.report_export_pdf)) }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Lines(list: List<ReportLine>) {
    val context = LocalContext.current
    if (list.isEmpty()) Text("—", style = MaterialTheme.typography.bodyMedium)
    list.forEach { Line("  " + reportLabel(context, it.key), "${it.count} × · ${Idr.format(it.amount)}") }
}

private fun export(
    scope: kotlinx.coroutines.CoroutineScope, context: android.content.Context, r: EventReport, pdf: Boolean,
    setBusy: (Boolean) -> Unit, setError: (String?) -> Unit,
) {
    setBusy(true)
    setError(null)
    scope.launch {
        runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val base = "report-" + r.eventName.replace(Regex("[^A-Za-z0-9._-]+"), "_").take(40) + "-" + (r.day?.toString() ?: "all")
            withContext(Dispatchers.IO) {
                if (pdf) File(dir, "$base.pdf").also { ReportPdf.write(context, r, it) }
                else File(dir, "$base.csv").also { it.writeText(EventReports.csv(r)) }
            }
        }.onSuccess { f -> Exporter.share(context, f, if (pdf) "application/pdf" else "text/csv", f.name) }
            .onFailure { AppLog.w("Report", "Export failed", it); setError(it.message) }
        setBusy(false)
    }
}
