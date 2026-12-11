package com.snapsi.booth.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.FilterChip
import com.snapsi.booth.core.print.PaperRoll
import com.snapsi.booth.core.print.RollSizeUnit
import com.snapsi.booth.data.settings.DeviceState
import com.snapsi.booth.ui.components.NumberField
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.appContainer
import kotlinx.coroutines.launch

/**
 * One line for staff: "About N strips left (x of y m)" or, with the roll size in strips, "(roll of N strips)";
 * red below the staff's warning level (Round D1, 1.1.0), plus the spare-roll stock.
 */
@Composable
fun PaperStatusText(d: DeviceState, modifier: Modifier = Modifier) {
    val left = d.stripsLeft
    val usedM = d.paperUsedMm / 1000f
    val main = if (d.paperUnit == RollSizeUnit.STRIPS) stringResource(R.string.p11_strips_left_count, left, d.stripsPerRoll)
    else stringResource(R.string.paper_strips_left, left, "%.1f".format(usedM), d.paperRollM)
    Text(
        main + "\n" + stringResource(R.string.p11_spare_line, d.spareRolls) +
            (if (d.paperLow) "\n" + stringResource(R.string.paper_low_warning, d.paperLowStrips) else "") +
            (if (d.spareLow) "\n" + stringResource(R.string.p11_spare_warning, d.spareRolls) else ""),
        color = if (d.paperLow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier,
    )
}

/**
 * Settings → Printer → Paper roll (Round D1, 1.1.0): status, feed per strip, "Atur kertas" (strips left, spare rolls,
 * roll size, warning level) and New roll. Staff only.
 */
@Composable
fun PaperRollSection() {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    val d = device ?: return
    var confirm by remember { mutableStateOf(false) }
    var setup by remember { mutableStateOf(false) }
    SectionCard(stringResource(R.string.paper_section)) {
        PaperStatusText(d)
        LinearProgressIndicator(progress = { 1f - PaperRoll.usedFraction(d.paperCapacityMm, d.paperUsedMm) }, modifier = Modifier.fillMaxWidth())
        NumberField(stringResource(R.string.paper_feed), d.paperFeedMm.toLong(), 0L..100L, { v -> scope.launch { container.settings.setPaperRoll(d.paperRollM, v.toInt()) } }, suffix = "mm")
        Text(stringResource(R.string.paper_feed_help), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { setup = true }) { Text(stringResource(R.string.p11_open)) }
            OutlinedButton(onClick = { confirm = true }) { Text(stringResource(R.string.paper_new_roll)) }
        }
    }
    if (setup) PaperSetupDialog(onDismiss = { setup = false })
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

/**
 * 1.1.0 "Atur kertas" (dashboard paper card and Settings → Printer): strips left on this roll (sets the counter),
 * spare rolls in stock, roll size in metres or strips per roll, and the low-paper warning level. Saved together.
 */
@Composable
fun PaperSetupDialog(onDismiss: () -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    val d = device ?: return
    var unit by remember { mutableStateOf(d.paperUnit) }
    var rollM by remember { mutableStateOf(d.paperRollM.toLong()) }
    var stripsPerRoll by remember { mutableStateOf(d.stripsPerRoll.toLong()) }
    var low by remember { mutableStateOf(d.paperLowStrips.toLong()) }
    var spare by remember { mutableStateOf(d.spareRolls.toLong()) }
    var left by remember { mutableStateOf(d.stripsLeft.toLong()) }
    var leftTouched by remember { mutableStateOf(false) }
    val capacity = PaperRoll.capacityMm(unit, rollM.toInt(), stripsPerRoll.toInt(), d.perStripMm)
    val maxLeft = PaperRoll.maxStrips(capacity, d.perStripMm).coerceAtLeast(0)
    val strip = stringResource(R.string.p11_strip_unit)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.p11_dialog_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(stringResource(R.string.p11_strips_left), left, 0L..maxLeft.toLong(), { left = it; leftTouched = true }, suffix = strip)
                Text(stringResource(R.string.p11_strips_left_help, maxLeft), style = MaterialTheme.typography.bodySmall)
                NumberField(stringResource(R.string.p11_spare), spare, 0L..999L, { spare = it }, suffix = stringResource(R.string.p11_rolls_unit))
                Text(stringResource(R.string.p11_spare_help), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.p11_roll_size), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(unit == RollSizeUnit.METERS, { unit = RollSizeUnit.METERS }, label = { Text(stringResource(R.string.p11_unit_meters)) })
                    FilterChip(unit == RollSizeUnit.STRIPS, { unit = RollSizeUnit.STRIPS }, label = { Text(stringResource(R.string.p11_unit_strips)) })
                }
                if (unit == RollSizeUnit.METERS) {
                    NumberField(stringResource(R.string.paper_roll_length), rollM, 1L..500L, { rollM = it }, suffix = "m")
                    Text(stringResource(R.string.paper_roll_length_help), style = MaterialTheme.typography.bodySmall)
                } else {
                    NumberField(stringResource(R.string.p11_roll_strips), stripsPerRoll, 1L..5000L, { stripsPerRoll = it }, suffix = strip)
                }
                NumberField(stringResource(R.string.p11_low_level), low, 0L..500L, { low = it }, suffix = strip)
                Text(stringResource(R.string.p11_low_level_help), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                onDismiss()
                scope.launch {
                    val now = System.currentTimeMillis()
                    val used = if (leftTouched) PaperRoll.usedMmForStripsLeft(capacity, left.toInt(), d.perStripMm) else null
                    container.settings.setPaperSetup(unit, rollM.toInt(), stripsPerRoll.toInt(), low.toInt(), spare.toInt(), used)
                    if (used != null) {
                        container.records.audit("paper", "paper", "${d.stripsLeft} strips", "${left} strips", "strips left set by staff (used ${d.paperUsedMm} → $used mm)", "staff", now)
                    }
                    if (spare.toInt() != d.spareRolls) {
                        container.records.audit("paper", "paper", "${d.spareRolls} spare", "$spare spare", "spare rolls set by staff", "staff", now)
                    }
                    // A fresh count above 0 releases prints held by the empty-roll prompt.
                    if (used != null && left > 0) container.printQueue.paperRecounted()
                }
            }) { Text(stringResource(R.string.p11_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
