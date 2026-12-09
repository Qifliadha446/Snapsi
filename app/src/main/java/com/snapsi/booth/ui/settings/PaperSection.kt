package com.snapsi.booth.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.core.print.PaperRoll
import com.snapsi.booth.data.settings.DeviceState
import com.snapsi.booth.ui.components.NumberField
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.appContainer
import kotlinx.coroutines.launch

/** One line for staff: "About N strips left (x of y m)"; red below the warning level (Round D1). */
@Composable
fun PaperStatusText(d: DeviceState, modifier: Modifier = Modifier) {
    val left = d.stripsLeft
    val usedM = d.paperUsedMm / 1000f
    Text(
        stringResource(R.string.paper_strips_left, left, "%.1f".format(usedM), d.paperRollM) +
            if (d.paperLow) "\n" + stringResource(R.string.paper_low_warning, PaperRoll.LOW_STRIPS) else "",
        color = if (d.paperLow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier,
    )
}

/** Settings → Printer → Paper roll (Round D1): roll length, feed per strip, status, New roll. Staff only. */
@Composable
fun PaperRollSection() {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    val d = device ?: return
    var confirm by remember { mutableStateOf(false) }
    SectionCard(stringResource(R.string.paper_section)) {
        PaperStatusText(d)
        LinearProgressIndicator(progress = { 1f - PaperRoll.usedFraction(d.paperRollM, d.paperUsedMm) }, modifier = Modifier.fillMaxWidth())
        NumberField(stringResource(R.string.paper_roll_length), d.paperRollM.toLong(), 1L..500L, { v -> scope.launch { container.settings.setPaperRoll(v.toInt(), d.paperFeedMm) } }, suffix = "m")
        Text(stringResource(R.string.paper_roll_length_help), style = MaterialTheme.typography.bodySmall)
        NumberField(stringResource(R.string.paper_feed), d.paperFeedMm.toLong(), 0L..100L, { v -> scope.launch { container.settings.setPaperRoll(d.paperRollM, v.toInt()) } }, suffix = "mm")
        Text(stringResource(R.string.paper_feed_help), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { confirm = true }) { Text(stringResource(R.string.paper_new_roll)) }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.paper_new_roll)) },
            text = { Text(stringResource(R.string.paper_new_roll_body, d.paperRollM)) },
            confirmButton = {
                Button(onClick = {
                    confirm = false
                    scope.launch {
                        val now = System.currentTimeMillis()
                        container.records.audit("paper", "paper", "${d.paperUsedMm} mm", "0 mm", "new roll (${d.paperRollM} m)", "staff", now)
                        container.printQueue.newRoll()
                    }
                }) { Text(stringResource(R.string.paper_new_roll)) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Compact staff-menu version (status + New roll shortcut opens the Printer tab). */
@Composable
fun PaperMenuLine(onOpen: () -> Unit) {
    val container = appContainer()
    val device by container.settings.state.collectAsState(initial = null)
    val d = device ?: return
    if (!d.printer.isSetUp) return
    OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { PaperStatusText(d) }
}

/**
 * V1 "ganti rol kertas?" prompt: shown to staff when the paper counter reached 0 strips and a print waits.
 * New roll → counter reset + print continues; Print anyway → keeps printing until the next new roll.
 */
@Composable
fun RollEmptyDialog(onDismiss: () -> Unit, onCancelPrint: (() -> Unit)? = null) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.v1_roll_empty_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.v1_roll_empty_body))
                if (onCancelPrint != null) TextButton(onClick = { onDismiss(); onCancelPrint() }) { Text(stringResource(R.string.print_cancel_job)) }
            }
        },
        confirmButton = {
            Button(onClick = {
                onDismiss()
                scope.launch {
                    val d = container.settings.current()
                    container.records.audit("paper", "paper", "${d.paperUsedMm} mm", "0 mm", "new roll at 0 strips (${d.paperRollM} m)", "staff", System.currentTimeMillis())
                    container.printQueue.newRoll()
                }
            }) { Text(stringResource(R.string.v1_roll_new)) }
        },
        dismissButton = {
            TextButton(onClick = {
                onDismiss()
                scope.launch {
                    container.records.audit("paper", "paper", "0 strips", "override", "print anyway at 0 strips", "staff", System.currentTimeMillis())
                    container.printQueue.overrideRollEmpty()
                }
            }) { Text(stringResource(R.string.v1_roll_override)) }
        },
    )
}
