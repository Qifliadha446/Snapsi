package com.snapsi.booth.ui.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.core.event.PaymentMode
import com.snapsi.booth.core.money.Idr
import com.snapsi.booth.core.print.PrintButtonRules
import com.snapsi.booth.core.print.PrintButtonState
import com.snapsi.booth.core.print.PrintLimits
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.printing.PrintQueue
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.pin.LocalStaffGate
import com.snapsi.booth.ui.theme.LocalBoothDims
import kotlinx.coroutines.launch

/**
 * Print button reflecting the session's newest print record and the printer slot (F13 phase 4 table).
 * [onBusy] reports Queued/Printing so the sharing timeout can pause.
 */
@Composable
fun PrintButton(
    event: Event,
    sessionId: String,
    compositeId: Long?,
    onBusy: (Boolean) -> Unit,
    onInteract: () -> Unit,
    onBuyExtra: () -> Unit,
    modifier: Modifier = Modifier,
    onQueued: () -> Unit = {},
) {
    val container = appContainer()
    val gate = LocalStaffGate.current
    val scope = rememberCoroutineScope()
    val dims = LocalBoothDims.current
    val device by container.settings.state.collectAsState(initial = null)
    val records by remember(sessionId) { container.records.observeSessionPrints(sessionId) }.collectAsState(initial = emptyList())
    val printerStatus by container.printQueue.status.collectAsState()
    val newest = records.firstOrNull()
    val p = event.config.print
    val maxExtra = device?.maxExtraPrints ?: PrintLimits.DEFAULT_MAX_EXTRA
    val usage by produceState(Triple(0, 0, Int.MAX_VALUE), records, maxExtra) {
        val ev = container.records.eventSheets(event.id)
        // 1.1.0: staff reprints don't use up the guest's copies; extra prints are capped per session.
        val guest = (container.records.sessionSheets(sessionId) - container.records.staffSheets(sessionId)).coerceAtLeast(0)
        val packagePrints = container.sessions.get(sessionId)?.packagePrints ?: 0
        val base = com.snapsi.booth.core.flow.GuestFlowRules.copyAllowance(p.maxCopiesPerGuest, packagePrints, 0)
        val allowance = com.snapsi.booth.core.flow.GuestFlowRules.copyAllowance(p.maxCopiesPerGuest, packagePrints, container.payments.paidExtraCopies(sessionId))
        val extrasLeft = PrintLimits.extrasLeft(guest, base, maxExtra)
        val extraCap = if (maxExtra <= 0) Int.MAX_VALUE else (base + maxExtra - guest).coerceAtLeast(0)
        value = Triple(ev, minOf(PrintLimits.remainingForGuest(guest, allowance, p.limitPrints, p.maxPrintsPerEvent, ev), extraCap), extrasLeft)
    }
    val (eventSheets, remaining, extrasLeft) = usage
    val paidExtra = event.config.payment.mode == PaymentMode.STATIC_QRIS && event.config.payment.pricePerExtraCopy > 0
    val eventLimitReached = p.limitPrints && eventSheets >= p.maxPrintsPerEvent
    val state = PrintButtonRules.state(p.enabled, device?.printer?.isSetUp == true, newest?.status, remaining, paidExtra && extrasLeft > 0, eventLimitReached)
    // Friendly note when the guest would buy more but the session's extra prints are used up.
    val extraLimitHit = paidExtra && extrasLeft == 0 && !eventLimitReached
    LaunchedEffect(state) { onBusy(state == PrintButtonState.QUEUED || state == PrintButtonState.PRINTING) }
    var picking by remember { mutableStateOf(false) }
    var staffProblem by remember { mutableStateOf(false) }

    fun queue(copies: Int) {
        val id = compositeId ?: return
        scope.launch {
            if (container.printQueue.enqueue(event, sessionId, id, copies, null, "guest") is PrintQueue.EnqueueResult.Queued) onQueued()
        }
    }

    val btnMod = modifier.fillMaxWidth().heightIn(min = dims.touchTarget)
    when (state) {
        PrintButtonState.HIDDEN -> Unit
        PrintButtonState.READY -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
            if (newest?.status == "sent") Text(stringResource(R.string.print_printed), style = MaterialTheme.typography.labelLarge)
            Button(onClick = { onInteract(); if (remaining > 1) picking = true else queue(1) }, enabled = compositeId != null, modifier = btnMod) {
                Icon(Icons.Default.Print, null, Modifier.padding(end = 8.dp))
                Text(stringResource(if (newest?.status == "sent") R.string.print_another else R.string.print_button), style = MaterialTheme.typography.titleMedium)
            }
        }
        PrintButtonState.NEEDS_PAYMENT -> Button(onClick = { onInteract(); onBuyExtra() }, modifier = btnMod) {
            Icon(Icons.Default.Print, null, Modifier.padding(end = 8.dp))
            Text(stringResource(R.string.print_buy_extra, Idr.format(event.config.payment.pricePerExtraCopy)), style = MaterialTheme.typography.titleMedium)
        }
        PrintButtonState.QUEUED -> FilledTonalButton(onClick = {}, enabled = false, modifier = btnMod) {
            CircularProgressIndicator(Modifier.size(20.dp).padding(end = 4.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.print_waiting), modifier = Modifier.padding(start = 8.dp))
        }
        PrintButtonState.PRINTING -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            FilledTonalButton(onClick = {}, enabled = false, modifier = btnMod) { Text(stringResource(R.string.print_printing)) }
            LinearProgressIndicator(progress = { newest?.progress ?: 0f }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        }
        PrintButtonState.PRINTED -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            FilledTonalButton(onClick = {}, enabled = false, modifier = btnMod) {
                Icon(Icons.Default.Check, null, Modifier.padding(end = 8.dp)); Text(stringResource(R.string.print_printed))
            }
            if (extraLimitHit) Text(stringResource(R.string.p11_extra_limit), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
        PrintButtonState.PROBLEM -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            OutlinedButton(onClick = { onInteract(); gate.request(force = true) { staffProblem = true } }, modifier = btnMod) {
                Text(stringResource(R.string.print_ask_staff))
            }
        }
        PrintButtonState.LIMIT_REACHED -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            FilledTonalButton(onClick = {}, enabled = false, modifier = btnMod) { Text(stringResource(R.string.print_limit_reached)) }
            if (extraLimitHit) Text(stringResource(R.string.p11_extra_limit), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }

    if (picking) {
        var copies by remember { mutableIntStateOf(1) }
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(R.string.print_copies_title)) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    (1..remaining.coerceAtMost(10)).forEach { n ->
                        if (n == copies) Button(onClick = { copies = n }) { Text("$n") } else OutlinedButton(onClick = { copies = n }) { Text("$n") }
                    }
                }
            },
            confirmButton = { Button(onClick = { picking = false; queue(copies) }) { Text(stringResource(R.string.print_button)) } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (staffProblem && newest != null) {
        AlertDialog(
            onDismissRequest = { staffProblem = false },
            title = { Text(stringResource(R.string.print_problem_title)) },
            text = {
                Text(
                    printerStatus.lastError?.let { stringResource(PrintQueue.messageFor(it)) } ?: (newest.lastError ?: ""),
                    textAlign = TextAlign.Start,
                )
            },
            confirmButton = { Button(onClick = { staffProblem = false; scope.launch { container.printQueue.retry(newest.id) } }) { Text(stringResource(R.string.retry)) } },
            dismissButton = { TextButton(onClick = { staffProblem = false; scope.launch { container.printQueue.cancel(newest.id) } }) { Text(stringResource(R.string.print_cancel_job)) } },
        )
    }
}
