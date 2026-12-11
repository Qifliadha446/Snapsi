package com.snapsi.booth.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.PrintDisabled
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.money.Idr
import com.snapsi.booth.data.db.PaymentRecordEntity
import com.snapsi.booth.data.db.PaymentStatus
import com.snapsi.booth.data.db.ShareRecordEntity
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.kiosk.LocalKiosk
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.pin.LocalStaffGate
import com.snapsi.booth.ui.settings.RollEmptyDialog
import com.snapsi.booth.ui.settings.errorLabel
import com.snapsi.booth.ui.theme.BoothSpace
import kotlinx.coroutines.launch

/** Taps on the hidden corner needed to open the staff PIN (so guests don't open it by accident). */
const val HIDDEN_CORNER_TAPS = 3
private const val HIDDEN_CORNER_WINDOW_MS = 1500L

/**
 * V1: invisible top-right corner on every guest screen. Three quick taps → PIN (always asked) → staff quick menu.
 */
@Composable
fun HiddenStaffCorner(nav: NavHostController, modifier: Modifier = Modifier) {
    val gate = LocalStaffGate.current
    var taps by remember { mutableIntStateOf(0) }
    var first by remember { mutableLongStateOf(0L) }
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.v1_staff_corner)
    Box(
        modifier.safeDrawingPadding().size(72.dp).semantics { contentDescription = label }
            .clickable(remember { MutableInteractionSource() }, indication = null) {
                val now = System.currentTimeMillis()
                if (now - first > HIDDEN_CORNER_WINDOW_MS) { first = now; taps = 0 }
                taps++
                if (taps >= HIDDEN_CORNER_TAPS) { taps = 0; first = 0; gate.request(force = true) { open = true } }
            },
    )
    if (open) StaffQuickMenu(nav) { open = false }
}

/** Staff quick menu during the event (V1 part 2D). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffQuickMenu(nav: NavHostController, onClose: () -> Unit) {
    val container = appContainer()
    val kiosk = LocalKiosk.current
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    val printer by container.printQueue.status.collectAsState()
    val activeId = device?.activeEventId
    val payments by remember(activeId) { activeId?.let { container.payments.observeEvent(it) } ?: kotlinx.coroutines.flow.flowOf(emptyList()) }
        .collectAsState(initial = emptyList())
    var openPrints by remember { mutableStateOf<List<ShareRecordEntity>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) { openPrints = container.records.openPrints() }
    val pending = payments.filter { it.status == PaymentStatus.PENDING }
    var payOpen by remember { mutableStateOf(false) }
    var printOpen by remember { mutableStateOf(false) }
    var rollOpen by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val reprintOk = stringResource(R.string.v1_reprint_queued)
    val reprintNone = stringResource(R.string.v1_reprint_none)
    val reprintFail = stringResource(R.string.v1_reprint_failed)
    val reprintLimit = stringResource(R.string.p11_staff_limit, device?.maxStaffReprints ?: 0)

    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = BoothSpace.m)) {
            Text(stringResource(R.string.v1_quick_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = BoothSpace.m, vertical = BoothSpace.xs))
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = BoothSpace.m)) }
            QuickItem(Icons.Rounded.Payments, stringResource(R.string.v1_quick_confirm_pay), stringResource(R.string.v1_quick_confirm_pay_sub, pending.size)) { payOpen = true }
            val problem = if (printer.reconnecting) stringResource(R.string.p11_reconnecting, printer.reconnectAttempt)
                else printer.lastError?.let { stringResource(com.snapsi.booth.printing.PrintQueue.messageFor(it)) }
                    ?: if (printer.rollEmpty) stringResource(R.string.v1_roll_empty_title) else null
            QuickItem(Icons.Rounded.PrintDisabled, stringResource(R.string.v1_quick_printer), problem ?: stringResource(R.string.v1_quick_printer_ok, openPrints.size)) { refresh++; printOpen = true }
            QuickItem(
                Icons.Rounded.Sync, stringResource(R.string.v1_quick_new_roll),
                stringResource(R.string.v1_ready_paper_ok, device?.stripsLeft ?: 0) + " · " + stringResource(R.string.p11_spare_line, device?.spareRolls ?: 0) +
                    if (device?.spareLow == true) "\n" + stringResource(R.string.p11_spare_warning, device?.spareRolls ?: 0) else "",
            ) { rollOpen = true }
            QuickItem(Icons.Rounded.Replay, stringResource(R.string.v1_quick_reprint), stringResource(R.string.v1_quick_reprint_sub)) {
                scope.launch {
                    message = when (container.reprintLastStrip()) {
                        ReprintResult.QUEUED -> reprintOk
                        ReprintResult.NOTHING -> reprintNone
                        ReprintResult.FAILED -> reprintFail
                        ReprintResult.LIMIT -> reprintLimit
                    }
                }
            }
            QuickItem(Icons.Rounded.Coffee, stringResource(R.string.v1_quick_pause), stringResource(R.string.v1_quick_pause_sub)) {
                onClose(); nav.navigate(Routes.PAUSE) { launchSingleTop = true }
            }
            QuickItem(Icons.Rounded.Dashboard, stringResource(R.string.v1_quick_dashboard), stringResource(R.string.v1_quick_dashboard_sub)) {
                onClose(); scope.launch { container.lock.unlock(); nav.resetTo(Routes.DASHBOARD) }
            }
            QuickItem(Icons.AutoMirrored.Rounded.ExitToApp, stringResource(R.string.v1_quick_exit_kiosk), stringResource(R.string.staff_unlock_help)) {
                onClose(); kiosk.exit(askPin = false) { nav.resetTo(Routes.DASHBOARD) }
            }
        }
    }
    if (payOpen) PendingPaymentsDialog(pending, onDismiss = { payOpen = false })
    if (printOpen) PrintProblemsDialog(openPrints, onDismiss = { printOpen = false }, onChanged = { refresh++ })
    if (rollOpen) RollEmptyDialog(onDismiss = { rollOpen = false })
}

@Composable
private fun QuickItem(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(sub) },
        leadingContent = {
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, com.snapsi.booth.ui.theme.BoothTheme.shapes.round), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            }
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** Confirm a waiting payment from the quick menu; opens the quick-confirm window like the payment screen. */
@Composable
private fun PendingPaymentsDialog(pending: List<PaymentRecordEntity>, onDismiss: () -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.v1_quick_confirm_pay)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
                if (pending.isEmpty()) Text(stringResource(R.string.v1_quick_no_pending))
                pending.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(Idr.format(p.amount), style = MaterialTheme.typography.titleMedium)
                            Text(p.packageName ?: p.item, style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = {
                            scope.launch {
                                container.payments.markPaid(p.id, "quick menu")
                                val e = container.events.get(p.eventId)
                                val q = e?.config?.payment?.quickConfirmSec ?: 0
                                if (q > 0) container.lock.quickConfirmUntil = System.currentTimeMillis() + q * 1000L
                            }
                        }) { Text(stringResource(R.string.pay_confirm)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}

/** Printer problems: retry or cancel each open print; the empty-roll hold offers "ganti rol". */
@Composable
private fun PrintProblemsDialog(prints: List<ShareRecordEntity>, onDismiss: () -> Unit, onChanged: () -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var roll by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.v1_quick_printer)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(BoothSpace.s)) {
                if (prints.isEmpty()) Text(stringResource(R.string.v1_quick_no_prints))
                prints.forEach { r ->
                    Column(Modifier.fillMaxWidth()) {
                        Text(com.snapsi.booth.ui.settings.statusLabel(r.status) + (r.lastError?.let { " — " + errorLabel(it) } ?: ""), style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
                            if (r.lastError == com.snapsi.booth.printing.PrintQueue.ROLL_EMPTY) {
                                Button(onClick = { roll = true }) { Text(stringResource(R.string.v1_roll_empty_title)) }
                            } else {
                                Button(onClick = { scope.launch { container.printQueue.retry(r.id); onChanged() } }) { Text(stringResource(R.string.retry)) }
                            }
                            OutlinedButton(onClick = { scope.launch { container.printQueue.cancel(r.id); onChanged() } }) { Text(stringResource(R.string.print_cancel_job)) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
    if (roll) RollEmptyDialog(onDismiss = { roll = false; onChanged() })
}

enum class ReprintResult { QUEUED, NOTHING, FAILED, LIMIT }

/** V1 "reprint last strip": the newest strip of the active event, 1 copy, free, logged in the audit trail. */
suspend fun com.snapsi.booth.AppContainer.reprintLastStrip(): ReprintResult {
    val eventId = settings.current().activeEventId ?: return ReprintResult.NOTHING
    val event = events.get(eventId) ?: return ReprintResult.NOTHING
    val last = db.media().forEvent(eventId)
        .filter { it.kind == com.snapsi.booth.data.db.MediaKind.COMPOSITE && !it.deleted && java.io.File(it.path).isFile }
        .maxByOrNull { it.createdAt } ?: return ReprintResult.NOTHING
    return when (val r = printQueue.enqueue(event, last.sessionId, last.id, 1, paymentId = null, actor = "staff-reprint", bypassGuestLimit = true)) {
        is com.snapsi.booth.printing.PrintQueue.EnqueueResult.Queued -> {
            records.audit(last.sessionId, "reprint", null, "1", "free reprint of the last strip", "staff")
            ReprintResult.QUEUED
        }
        is com.snapsi.booth.printing.PrintQueue.EnqueueResult.Limit -> ReprintResult.LIMIT.takeIf { r.verdict == com.snapsi.booth.core.print.PrintLimits.Verdict.STAFF_LIMIT } ?: ReprintResult.FAILED
        else -> ReprintResult.FAILED
    }
}
