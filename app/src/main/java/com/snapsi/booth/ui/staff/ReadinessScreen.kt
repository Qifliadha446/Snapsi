package com.snapsi.booth.ui.staff

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.readiness.ReadinessInput
import com.snapsi.booth.core.readiness.Readiness
import com.snapsi.booth.core.readiness.ReadyCheck
import com.snapsi.booth.ui.components.GuestFooter
import com.snapsi.booth.ui.components.PillButton
import com.snapsi.booth.ui.components.PillKind
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.settings.RollEmptyDialog
import com.snapsi.booth.ui.theme.BoothSpace
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.launch

/** One readiness row as shown (stateless). */
data class ReadyRow(val check: ReadyCheck, val ok: Boolean, val detail: String)

/** 1.1.0: one row of the "Acara" group as shown (stateless). */
data class EventRow(val check: com.snapsi.booth.core.readiness.EventCheck, val ok: Boolean, val detail: String)

/** "cek kesiapan booth" (V1, mockup S8): seven checks, green or red with a fix button each; "mulai booth" warns only. */
@Composable
fun ReadinessScreen(nav: NavHostController) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf<ReadinessInput?>(null) }
    var eventData by remember { mutableStateOf<Pair<com.snapsi.booth.data.repo.Event, com.snapsi.booth.core.setup.SetupFacts>?>(null) }
    var busy by remember { mutableStateOf(true) }
    var roll by remember { mutableStateOf(false) }
    var paperSetup by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(refresh) {
        busy = true
        input = runCatching { container.readiness.gather() }.getOrNull()
        eventData = runCatching { container.readiness.gatherEvent() }.getOrNull()
        busy = false
    }
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val start = rememberStartBooth(nav)
    val rows = input?.let { readyRows(it) }.orEmpty()
    val soft = input?.let { softLines(it) }.orEmpty()
    val eventRows = eventData?.let { (ev, f) -> eventRows(ev, f) }.orEmpty()
    val testFailed = stringResource(R.string.v1_test_print_failed)

    StaffScaffold(nav, stringResource(R.string.v1_ready_title), StaffDest.READY, onBack = { if (!nav.popBackStack()) nav.resetTo(Routes.DASHBOARD) },
        actions = { IconButton(onClick = { refresh++ }, enabled = !busy) { Icon(Icons.Rounded.Refresh, stringResource(R.string.v1_recheck), tint = MaterialTheme.colorScheme.primary) } },
    ) { m ->
        ReadinessContent(
            rows = rows,
            soft = soft,
            eventRows = eventRows,
            // 1.1.0: a red "Acara" row opens the matching "Siapkan acara" step.
            onFixEvent = { check -> eventData?.first?.id?.let { nav.navigate(Routes.setup(it, check.step.key)) } },
            loading = busy,
            message = message,
            onFix = { check ->
                message = null
                when (check) {
                    ReadyCheck.PRINTER -> nav.navigate(Routes.settings("printer"))
                    ReadyCheck.TEST_PRINT -> scope.launch {
                        busy = true
                        val name = container.settings.current().activeEventId?.let { container.events.get(it)?.name }.orEmpty()
                        container.printQueue.testPrint(name).onFailure { message = testFailed }
                        refresh++
                    }
                    // 1.1.0: an empty roll asks for a new roll; otherwise "Atur kertas" (warning level, spare rolls).
                    ReadyCheck.PAPER -> if ((input?.stripsLeft ?: 0) <= 0) roll = true else paperSetup = true
                    ReadyCheck.WIFI -> nav.navigate(Routes.settings("sharing"))
                    ReadyCheck.CAMERA -> if (input?.cameraPermission == false) camLauncher.launch(Manifest.permission.CAMERA)
                    else context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                    ReadyCheck.STORAGE -> nav.navigate(Routes.media())
                    ReadyCheck.BATTERY -> refresh++
                }
            },
            onStart = start,
            modifier = m,
        )
    }
    if (roll) RollEmptyDialog(onDismiss = { roll = false; refresh++ })
    if (paperSetup) com.snapsi.booth.ui.settings.PaperSetupDialog(onDismiss = { paperSetup = false; refresh++ })
}

@Composable
fun readyRows(i: ReadinessInput): List<ReadyRow> {
    val context = LocalContext.current
    return Readiness.evaluate(i).map { item ->
        val detail = when (item.check) {
            ReadyCheck.PRINTER -> stringResource(if (!i.printerSetUp) R.string.v1_ready_printer_none else if (i.printerConnected) R.string.v1_ready_printer_ok else R.string.v1_ready_printer_off)
            ReadyCheck.TEST_PRINT -> stringResource(if (item.ok) R.string.v1_ready_test_ok else R.string.v1_ready_test_none)
            ReadyCheck.PAPER -> when {
                item.ok -> stringResource(R.string.v1_ready_paper_ok, i.stripsLeft) +
                    if (i.spareRolls != Int.MAX_VALUE) " · " + stringResource(R.string.p11_spare_line, i.spareRolls) else ""
                i.stripsLeft <= 0 -> stringResource(R.string.v1_ready_paper_empty)
                i.stripsLeft <= i.paperWarnAt -> stringResource(R.string.g11_ready_paper_warn, i.stripsLeft, i.paperWarnAt)
                else -> stringResource(R.string.g11_ready_paper_spare)
            }
            ReadyCheck.WIFI -> stringResource(if (!i.hasWifiAddress) R.string.v1_ready_wifi_none else if (i.downloadTestOk) R.string.v1_ready_wifi_ok else R.string.v1_ready_wifi_fail)
            ReadyCheck.CAMERA -> if (!i.cameraPermission) stringResource(R.string.v1_ready_camera_perm) else if (i.cameraCount == 0) stringResource(R.string.v1_ready_camera_none) else stringResource(R.string.v1_ready_camera_ok, i.cameraCount)
            ReadyCheck.STORAGE -> stringResource(if (item.ok) R.string.v1_ready_storage_ok else R.string.v1_ready_storage_low, Formatter.formatShortFileSize(context, i.freeBytes))
            ReadyCheck.BATTERY -> stringResource(if (i.charging) R.string.v1_ready_battery_charging else if (item.ok) R.string.v1_ready_battery_ok else R.string.v1_ready_battery_low, i.batteryPercent)
        }
        ReadyRow(item.check, item.ok, detail)
    }
}

/** 1.1.0 "Acara" group rows for [e]. */
@Composable
fun eventRows(e: com.snapsi.booth.data.repo.Event, f: com.snapsi.booth.core.setup.SetupFacts): List<EventRow> {
    val c = e.config
    return Readiness.evaluateEvent(c, f).map { item ->
        val detail = when (item.check) {
            com.snapsi.booth.core.readiness.EventCheck.NAME -> if (item.ok) f.name else stringResource(R.string.g11_check_name_bad)
            com.snapsi.booth.core.readiness.EventCheck.LAYOUTS -> if (item.ok) stringResource(R.string.g11_layouts_count, f.layoutCount) else stringResource(R.string.g11_check_layouts_bad)
            com.snapsi.booth.core.readiness.EventCheck.PACKAGES -> stringResource(if (item.ok) R.string.g11_check_packages_ok else R.string.g11_check_packages_bad)
            com.snapsi.booth.core.readiness.EventCheck.QRIS -> stringResource(
                if (!com.snapsi.booth.core.setup.EventSetup.paid(c)) R.string.g11_check_qris_free else if (item.ok) R.string.g11_check_qris_ok else R.string.g11_check_qris_bad,
            )
            com.snapsi.booth.core.readiness.EventCheck.IDLE -> stringResource(if (item.ok) R.string.g11_check_idle_ok else R.string.g11_check_idle_bad)
            com.snapsi.booth.core.readiness.EventCheck.SURVEY -> stringResource(if (item.ok) R.string.g11_check_survey_ok else R.string.g11_check_survey_bad)
        }
        EventRow(item.check, item.ok, detail)
    }
}

fun eventCheckTitle(c: com.snapsi.booth.core.readiness.EventCheck): Int = when (c) {
    com.snapsi.booth.core.readiness.EventCheck.NAME -> R.string.g11_check_name
    com.snapsi.booth.core.readiness.EventCheck.LAYOUTS -> R.string.g11_check_layouts
    com.snapsi.booth.core.readiness.EventCheck.PACKAGES -> R.string.g11_check_packages
    com.snapsi.booth.core.readiness.EventCheck.QRIS -> R.string.g11_check_qris
    com.snapsi.booth.core.readiness.EventCheck.IDLE -> R.string.g11_check_idle
    com.snapsi.booth.core.readiness.EventCheck.SURVEY -> R.string.g11_check_survey
}

/** 1.1.0 soft warnings as text (spare rolls). */
@Composable
fun softLines(i: ReadinessInput): List<String> = Readiness.softWarnings(i).map { w ->
    when (w) {
        com.snapsi.booth.core.readiness.SoftWarning.SPARE_ROLLS_LOW -> stringResource(R.string.p11_soft_spare, i.spareRolls)
    }
}

fun readyIcon(c: ReadyCheck): ImageVector = when (c) {
    ReadyCheck.PRINTER, ReadyCheck.TEST_PRINT, ReadyCheck.PAPER -> Icons.Rounded.Print
    ReadyCheck.WIFI -> Icons.Rounded.Wifi
    ReadyCheck.CAMERA -> Icons.Rounded.CameraAlt
    ReadyCheck.STORAGE -> Icons.Rounded.SdStorage
    ReadyCheck.BATTERY -> Icons.Rounded.BatteryChargingFull
}

/** Stateless readiness list (screenshot-tested). */
@Composable
fun ReadinessContent(
    rows: List<ReadyRow>, loading: Boolean, message: String?, onFix: (ReadyCheck) -> Unit, onStart: () -> Unit, modifier: Modifier = Modifier,
    soft: List<String> = emptyList(),
    eventRows: List<EventRow> = emptyList(),
    onFixEvent: (com.snapsi.booth.core.readiness.EventCheck) -> Unit = {},
) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).widthIn(max = BoothTheme.dims.contentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = BoothSpace.safe),
            verticalArrangement = Arrangement.spacedBy(BoothSpace.s),
        ) {
            StaffModePill(stringResource(R.string.v1_staff_mode_prep))
            Text(stringResource(R.string.v1_ready_heading), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.v1_ready_sub), style = MaterialTheme.typography.bodyLarge)
            if (loading && rows.isEmpty()) Box(Modifier.fillMaxWidth().padding(BoothSpace.l), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            // 1.1.0: two groups, "Acara" (this event) and "Perangkat" (this tablet).
            if (eventRows.isNotEmpty()) {
                GroupTitle(stringResource(R.string.g11_group_event))
                eventRows.forEach { r ->
                    CheckRowCard(
                        stringResource(eventCheckTitle(r.check)) + if (r.check.required) "" else "  ·  " + stringResource(R.string.g11_optional),
                        r.detail, r.ok, Icons.Rounded.Build, stringResource(R.string.v1_fix), enabled = !loading,
                    ) { onFixEvent(r.check) }
                }
                GroupTitle(stringResource(R.string.g11_group_device))
            }
            rows.forEach { r -> ReadyRowCard(r, enabled = !loading) { onFix(r.check) } }
            if (soft.isNotEmpty()) SoftWarningsCard(soft)
        }
        Column(Modifier.widthIn(max = BoothTheme.dims.contentMaxWidth).fillMaxWidth().padding(horizontal = BoothSpace.safe, vertical = BoothSpace.s), horizontalAlignment = Alignment.CenterHorizontally) {
            PillButton(stringResource(R.string.v1_start_booth), onStart, Modifier.fillMaxWidth(), kind = PillKind.Red, icon = Icons.Rounded.CameraAlt, arrow = true, enabled = !loading)
            GuestFooter(color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 1.1.0: soft warnings ("perhatian") under the checks; they never block or warn on "mulai booth". */
@Composable
fun SoftWarningsCard(lines: List<String>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().clip(BoothTheme.shapes.cardSmall).border(1.dp, scheme.outlineVariant, BoothTheme.shapes.cardSmall).padding(BoothSpace.s),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.p11_soft_title), style = MaterialTheme.typography.titleSmall, color = scheme.primary)
        lines.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = BoothSpace.xs))
}

@Composable
private fun ReadyRowCard(r: ReadyRow, enabled: Boolean, onFix: () -> Unit) {
    val battery = r.check == ReadyCheck.BATTERY
    CheckRowCard(
        stringResource(readyTitle(r.check)), r.detail, r.ok, if (battery) Icons.Rounded.Refresh else Icons.Rounded.Build,
        stringResource(if (battery) R.string.v1_recheck else R.string.v1_fix), enabled, onFix,
    )
}

/** One green/red check with its fix button (device and event rows). */
@Composable
private fun CheckRowCard(title: String, detail: String, ok: Boolean, fixIcon: ImageVector, fixLabel: String, enabled: Boolean, onFix: () -> Unit) {
    val c = BoothTheme.colors
    val scheme = MaterialTheme.colorScheme
    // Phones: the fix button goes under the text so the explanation keeps the full width.
    val wide = BoothTheme.dims.isTablet
    val fix: @Composable () -> Unit = {
        Button(
            onClick = onFix, enabled = enabled, shape = BoothTheme.shapes.pill,
            colors = ButtonDefaults.buttonColors(containerColor = scheme.primary),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Icon(fixIcon, null, Modifier.size(18.dp))
            Text(fixLabel, modifier = Modifier.padding(start = BoothSpace.xs))
        }
    }
    Row(
        Modifier.fillMaxWidth().clip(BoothTheme.shapes.cardSmall).background(if (ok) scheme.surface else c.problemSoft)
            .then(if (ok) Modifier.border(1.dp, scheme.outlineVariant, BoothTheme.shapes.cardSmall) else Modifier)
            .padding(BoothSpace.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BoothSpace.s),
    ) {
        Box(
            Modifier.size(40.dp).clip(BoothTheme.shapes.round).background(if (ok) c.success else scheme.primary),
            contentAlignment = Alignment.Center,
        ) { Icon(if (ok) Icons.Rounded.Check else Icons.Rounded.Close, null, tint = scheme.onPrimary) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = if (ok) scheme.onSurfaceVariant else scheme.primary)
            if (!ok && !wide) Box(Modifier.padding(top = BoothSpace.xs)) { fix() }
        }
        if (!ok && wide) fix()
    }
}
