package com.snapsi.booth.ui.settings

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.BuildConfig
import com.snapsi.booth.R
import com.snapsi.booth.core.print.DitherMethod
import com.snapsi.booth.core.print.PrinterPreset
import com.snapsi.booth.core.print.PrinterPresets
import com.snapsi.booth.core.print.PrinterSlot
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import com.snapsi.booth.core.print.ThermalTuning
import com.snapsi.booth.data.db.ShareStatus
import com.snapsi.booth.printing.PairedDevice
import com.snapsi.booth.printing.PrintQueue
import com.snapsi.booth.printing.PrinterException
import com.snapsi.booth.printing.TestPage
import com.snapsi.booth.printing.ThermalRaster
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.NumberField
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Settings → Printer (F20 Stage 1 + F41 setup): pick a paired Bluetooth printer, tune, test print. */
@Composable
fun PrinterTab() {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    val status by container.printQueue.status.collectAsState()
    val link = container.printQueue.link
    var refresh by remember { mutableIntStateOf(0) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    val okText = stringResource(R.string.printer_test_ok)
    val resources = LocalResources.current

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val enableLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh++ }
    // Re-check Bluetooth state periodically while the tab is open (user may toggle it in quick settings).
    LaunchedEffect(Unit) { while (true) { delay(3000); refresh++ } }

    val slot = device?.printer ?: PrinterSlot()
    fun save(s: PrinterSlot) { scope.launch { container.settings.setPrinter(s) } }

    val hasPerm = remember(refresh) { link.hasPermission() }
    val enabled = remember(refresh) { link.isEnabled() }
    val paired = remember(refresh, hasPerm, enabled) { if (hasPerm) link.bondedDevices() else emptyList() }

    FormColumn {
        SectionCard(stringResource(R.string.printer_section)) {
            when {
                link.adapter == null -> Text(stringResource(R.string.printer_no_bluetooth))
                !hasPerm -> {
                    Text(stringResource(R.string.printer_perm_body))
                    Button(onClick = { if (Build.VERSION.SDK_INT >= 31) permLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) }) {
                        Text(stringResource(R.string.printer_perm_grant))
                    }
                }
                !enabled -> {
                    Text(stringResource(R.string.printer_err_bt_off))
                    Button(onClick = { runCatching { enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) } }) {
                        Text(stringResource(R.string.printer_bt_enable))
                    }
                }
                else -> {
                    Text(stringResource(R.string.printer_paired_help), style = MaterialTheme.typography.bodySmall)
                    if (paired.isEmpty()) Text(stringResource(R.string.printer_none_paired), color = MaterialTheme.colorScheme.error)
                    paired.forEach { d -> PairedRow(d, d.address == slot.address) { save(slot.copy(address = d.address, name = d.name)); scope.launch { container.printQueue.warmUp() } } }
                }
            }
            OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } }) {
                Text(stringResource(R.string.printer_open_bt_settings))
            }
            if (slot.isSetUp && hasPerm && !link.isPaired(slot.address)) {
                Text(stringResource(R.string.printer_err_not_set_up), color = MaterialTheme.colorScheme.error)
            }
        }

        if (slot.isSetUp) {
            SectionCard(stringResource(R.string.printer_status_section)) {
                Text(stringResource(R.string.printer_selected, slot.name))
                Text(stringResource(if (status.connected) R.string.printer_connected else R.string.printer_not_connected_short))
                if (status.paperOut) Text(stringResource(R.string.printer_err_paper_out), color = MaterialTheme.colorScheme.error)
                else if (status.paperNearEnd) Text(stringResource(R.string.printer_paper_near_end), color = MaterialTheme.colorScheme.tertiary)
                status.lastError?.let { Text(stringResource(PrintQueue.messageFor(it)), color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(enabled = !testing, onClick = {
                        testing = true; testResult = null
                        scope.launch {
                            val name = device?.activeEventId?.let { container.events.get(it)?.name } ?: ""
                            val r = container.printQueue.testPrint(name)
                            testing = false
                            testResult = r.fold({ okText }, { e -> (e as? PrinterException)?.let { resources.getString(PrintQueue.messageFor(it.error)) } ?: (e.message ?: "Error") })
                        }
                    }) { Text(stringResource(if (testing) R.string.printer_testing else R.string.printer_test)) }
                    if (testing) CircularProgressIndicator(Modifier.padding(start = 8.dp))
                    TextButton(onClick = { container.printQueue.disconnect(); refresh++ }) { Text(stringResource(R.string.printer_disconnect)) }
                }
                testResult?.let { Text(it) }
                // 1.1.0 auto-reconnect while the booth runs.
                if (status.reconnecting) Text(stringResource(R.string.p11_reconnecting, status.reconnectAttempt), color = MaterialTheme.colorScheme.error)
                else if (status.reconnects > 0) Text(stringResource(R.string.p11_reconnected, status.reconnects), style = MaterialTheme.typography.bodySmall)
                SwitchRow(stringResource(R.string.p11_reconnect), device?.autoReconnect != false, { on -> scope.launch { container.settings.setAutoReconnect(on) } },
                    help = stringResource(R.string.p11_reconnect_help))
            }

            QuickButtonsSection(slot, busy = testing || status.printing)
            PresetSection(slot, device?.printerPresets.orEmpty()) { save(it) }

            SectionCard(stringResource(R.string.printer_paper_section)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(slot.paperDots == 576, { save(slot.copy(paperDots = 576)) }, label = { Text(stringResource(R.string.printer_80mm)) })
                    FilterChip(slot.paperDots == 384, { save(slot.copy(paperDots = 384)) }, label = { Text(stringResource(R.string.printer_58mm)) })
                }
                SwitchRow(stringResource(R.string.printer_cutter), slot.cutter, { save(slot.copy(cutter = it)) }, help = stringResource(R.string.printer_cutter_help))
            }
            PaperRollSection()
            LimitsSection()

            TuningSection(slot) { t -> save(slot.copy(tuning = t)) }
            QueueSection()
        }
    }
}

@Composable
private fun PairedRow(d: PairedDevice, selected: Boolean, onSelect: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onSelect)
        Column {
            Text(d.name)
            Text(d.address + if (d.looksLikePrinter) " · " + stringResource(R.string.printer_looks_like) else "", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TuningSection(slot: PrinterSlot, onChange: (ThermalTuning) -> Unit) {
    val t = slot.tuning
    var advanced by remember { mutableStateOf(false) }
    SectionCard(stringResource(R.string.printer_tuning_section)) {
        // 1.1.0: one "darkness" slider for staff; the sliders below stay for fine tuning.
        Text(stringResource(R.string.p11_darkness, if (t.darkness > 0) "+${t.darkness}" else t.darkness.toString()), style = MaterialTheme.typography.titleSmall)
        Slider(
            t.darkness.toFloat(), { onChange(t.copy(darkness = it.roundToInt())) },
            valueRange = ThermalTuning.DARKNESS_MIN.toFloat()..ThermalTuning.DARKNESS_MAX.toFloat(),
            steps = ThermalTuning.DARKNESS_MAX - ThermalTuning.DARKNESS_MIN - 1,
        )
        Text(stringResource(R.string.p11_darkness_help), style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Text(stringResource(R.string.printer_brightness, t.brightness))
        Slider(t.brightness.toFloat(), { onChange(t.copy(brightness = it.roundToInt())) }, valueRange = -50f..50f)
        Text(stringResource(R.string.printer_contrast, "%.2f".format(t.contrast)))
        Slider(t.contrast, { onChange(t.copy(contrast = (it * 20).roundToInt() / 20f)) }, valueRange = 0.5f..2.0f)
        Text(stringResource(R.string.printer_gamma, "%.1f".format(t.gamma)))
        Slider(t.gamma, { onChange(t.copy(gamma = (it * 10).roundToInt() / 10f)) }, valueRange = 1.0f..2.2f)
        Text(stringResource(R.string.printer_dither))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(t.dither == DitherMethod.FLOYD_STEINBERG, { onChange(t.copy(dither = DitherMethod.FLOYD_STEINBERG)) }, label = { Text("Floyd–Steinberg") })
            FilterChip(t.dither == DitherMethod.ATKINSON, { onChange(t.copy(dither = DitherMethod.ATKINSON)) }, label = { Text("Atkinson") })
            FilterChip(t.dither == DitherMethod.THRESHOLD, { onChange(t.copy(dither = DitherMethod.THRESHOLD)) }, label = { Text(stringResource(R.string.printer_threshold)) })
        }
        TextButton(onClick = { onChange(ThermalTuning()) }) { Text(stringResource(R.string.printer_reset_tuning)) }
        DitherPreview(slot)
        HorizontalDivider()
        TextButton(onClick = { advanced = !advanced }) { Text(stringResource(R.string.printer_advanced)) }
        if (advanced) {
            Text(stringResource(R.string.printer_advanced_help), style = MaterialTheme.typography.bodySmall)
            NumberField(stringResource(R.string.printer_band_rows), t.bandRows.toLong(), 8L..512L, { onChange(t.copy(bandRows = it.toInt())) })
            NumberField(stringResource(R.string.printer_chunk_size), t.chunkSize.toLong(), 64L..16384L, { onChange(t.copy(chunkSize = it.toInt())) }, suffix = "B")
            NumberField(stringResource(R.string.printer_chunk_delay), t.chunkDelayMs.toLong(), 0L..500L, { onChange(t.copy(chunkDelayMs = it.toInt())) }, suffix = "ms")
            NumberField(stringResource(R.string.printer_band_delay), t.bandDelayMs.toLong(), 0L..1000L, { onChange(t.copy(bandDelayMs = it.toInt())) }, suffix = "ms")
            SwitchRow(stringResource(R.string.p11_heat), t.sendHeat, { onChange(t.copy(sendHeat = it)) }, help = stringResource(R.string.p11_heat_help))
        }
    }
}

/** Dithered preview of the test page with the current tuning (F41 step 6). */
@Composable
private fun DitherPreview(slot: PrinterSlot) {
    val img by produceState<ImageBitmap?>(null, slot.tuning, slot.paperDots) {
        delay(150) // debounce slider drags
        value = withContext(Dispatchers.Default) {
            val page = TestPage.render(slot.paperDots, "Preview", BuildConfig.VERSION_NAME, slot.name)
            val raster = ThermalRaster.fromBitmap(page, slot)
            page.recycle()
            raster.preview().asImageBitmap()
        }
    }
    Text(stringResource(R.string.printer_preview), style = MaterialTheme.typography.labelLarge)
    img?.let {
        Image(it, null, Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(max = 560.dp).background(com.snapsi.booth.ui.theme.BoothTheme.colors.qrBackground), contentScale = ContentScale.Fit)
    }
}

/** Staff queue view: pending / failed / uncertain prints with Retry and Cancel (F13 Problem state, F32). */
@Composable
private fun QueueSection() {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val items by container.records.observePrintProblems().collectAsState(initial = emptyList())
    SectionCard(stringResource(R.string.printer_queue_section)) {
        if (items.isEmpty()) Text(stringResource(R.string.printer_queue_empty))
        items.forEach { r ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.printer_queue_item, r.sessionId, r.copies))
                    Text(statusLabel(r.status) + (r.lastError?.let { " · " + errorLabel(it) } ?: ""), style = MaterialTheme.typography.bodySmall)
                }
                if (r.status == ShareStatus.FAILED || r.status == ShareStatus.UNCERTAIN || r.status == ShareStatus.PENDING) {
                    TextButton(onClick = { scope.launch { container.printQueue.retry(r.id) } }) { Text(stringResource(R.string.retry)) }
                }
                if (r.status != ShareStatus.IN_PROGRESS) {
                    TextButton(onClick = { scope.launch { container.printQueue.cancel(r.id) } }) { Text(stringResource(R.string.cancel)) }
                }
            }
        }
    }
}

/** Printer error names stored in records → staff-readable text; other messages are shown as they are. */
@Composable
fun errorLabel(raw: String): String {
    val e = com.snapsi.booth.printing.PrinterError.entries.firstOrNull { it.name == raw } ?: return raw
    return stringResource(PrintQueue.messageFor(e))
}

@Composable
fun statusLabel(status: String): String = stringResource(
    when (status) {
        ShareStatus.PENDING -> R.string.status_pending
        ShareStatus.IN_PROGRESS -> R.string.status_in_progress
        ShareStatus.SENT -> R.string.status_sent
        ShareStatus.FAILED -> R.string.status_failed
        ShareStatus.UNCERTAIN -> R.string.status_uncertain
        else -> R.string.status_cancelled
    },
)

/** 1.1.0 presets: built-in "80 mm standar / pelan", "58 mm", staff presets (max 5), or "Kustom". */
@Composable
private fun PresetSection(slot: PrinterSlot, custom: List<PrinterPreset>, onApply: (PrinterSlot) -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var naming by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val current = PrinterPresets.current(slot, custom)
    val savedText = stringResource(R.string.p11_preset_saved)
    val fullText = stringResource(R.string.p11_preset_full)
    SectionCard(stringResource(R.string.p11_presets)) {
        Text(stringResource(R.string.p11_presets_help), style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrinterPresets.BUILT_IN.forEach { p ->
                FilterChip(current == p, { onApply(PrinterPresets.apply(slot, p)) }, label = { Text(stringResource(presetLabel(p))) })
            }
            custom.forEach { p ->
                FilterChip(current == p, { onApply(PrinterPresets.apply(slot, p)) }, label = { Text(p.name) })
            }
            FilterChip(current == null, {}, label = { Text(stringResource(R.string.p11_preset_custom)) })
        }
        custom.forEach { p ->
            TextButton(onClick = { scope.launch { container.settings.setPrinterPresets(PrinterPresets.delete(custom, p.name)) } }) {
                Text(stringResource(R.string.p11_preset_delete, p.name))
            }
        }
        OutlinedButton(onClick = { note = null; naming = true }) { Text(stringResource(R.string.p11_preset_save)) }
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
    if (naming) {
        var name by remember { mutableStateOf(slot.name.take(PrinterPresets.MAX_NAME)) }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text(stringResource(R.string.p11_preset_save)) },
            text = {
                OutlinedTextField(name, { name = it.take(PrinterPresets.MAX_NAME) }, label = { Text(stringResource(R.string.p11_preset_name)) }, singleLine = true)
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    naming = false
                    when (val r = PrinterPresets.save(custom, PrinterPresets.fromSlot(slot, name))) {
                        is PrinterPresets.SaveResult.Saved -> { scope.launch { container.settings.setPrinterPresets(r.list) }; note = savedText }
                        PrinterPresets.SaveResult.Full -> note = fullText
                        PrinterPresets.SaveResult.EmptyName -> Unit
                    }
                }) { Text(stringResource(R.string.p11_save)) }
            },
            dismissButton = { TextButton(onClick = { naming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private fun presetLabel(p: PrinterPreset): Int = when (p.builtIn) {
    PrinterPresets.SLOW_80.builtIn -> R.string.p11_preset_slow
    PrinterPresets.MM_58.builtIn -> R.string.p11_preset_58
    else -> R.string.p11_preset_std
}

/** 1.1.0 "Dorong kertas" (≈ 3 cm) and "Potong", through the queue's printer lock; off while something prints. */
@Composable
private fun QuickButtonsSection(slot: PrinterSlot, busy: Boolean) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val doneText = stringResource(R.string.p11_done)
    fun run(action: suspend () -> Result<Unit>) {
        running = true; result = null
        scope.launch {
            val r = action()
            running = false
            result = r.fold({ doneText }, { e -> (e as? PrinterException)?.let { resources.getString(PrintQueue.messageFor(it.error)) } ?: (e.message ?: "Error") })
        }
    }
    SectionCard(stringResource(R.string.p11_quick)) {
        Text(stringResource(R.string.p11_quick_help), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(enabled = !busy && !running, onClick = { run { container.printQueue.pushPaper() } }) { Text(stringResource(R.string.p11_feed)) }
            OutlinedButton(enabled = !busy && !running && slot.cutter, onClick = { run { container.printQueue.cutPaper() } }) { Text(stringResource(R.string.p11_cut)) }
            if (running) CircularProgressIndicator(Modifier.padding(start = 8.dp))
        }
        result?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

/** 1.1.0 per-session print limits (device setting): extra prints and staff reprints; 0 = no limit. */
@Composable
private fun LimitsSection() {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    val d = device ?: return
    SectionCard(stringResource(R.string.p11_limits)) {
        NumberField(stringResource(R.string.p11_max_extra), d.maxExtraPrints.toLong(), 0L..50L, { v -> scope.launch { container.settings.setPrintLimits(v.toInt(), d.maxStaffReprints) } })
        Text(stringResource(R.string.p11_max_extra_help), style = MaterialTheme.typography.bodySmall)
        NumberField(stringResource(R.string.p11_max_staff), d.maxStaffReprints.toLong(), 0L..50L, { v -> scope.launch { container.settings.setPrintLimits(d.maxExtraPrints, v.toInt()) } })
        Text(stringResource(R.string.p11_max_staff_help), style = MaterialTheme.typography.bodySmall)
    }
}
