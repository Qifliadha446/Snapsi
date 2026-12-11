package com.snapsi.booth.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.snapsi.booth.update.pendingInfo
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.money.Idr
import com.snapsi.booth.core.print.PaperRoll
import com.snapsi.booth.core.readiness.ReadinessInput
import com.snapsi.booth.core.report.EventReports
import com.snapsi.booth.ui.components.PillButton
import com.snapsi.booth.ui.components.PillKind
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.events.NameDialog
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.theme.BoothSpace
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** The 15 dashboard tiles (V1) and where each one goes. */
enum class DashTile(val label: Int, val icon: ImageVector, val route: String) {
    EVENTS(R.string.v1_tile_events, Icons.Rounded.Event, Routes.EVENTS),
    LAYOUTS(R.string.v1_tile_layouts, Icons.Rounded.Dashboard, Routes.settings("layouts")),
    PACKAGES(R.string.v1_tile_packages, Icons.Rounded.Sell, Routes.settings("packages")),
    PAYMENT(R.string.v1_tile_payment, Icons.Rounded.Payments, Routes.settings("payment")),
    PRINTER(R.string.v1_tile_printer, Icons.Rounded.Print, Routes.settings("printer")),
    WIFI(R.string.v1_tile_wifi, Icons.Rounded.Wifi, Routes.settings("sharing")),
    CAMERA(R.string.v1_tile_camera, Icons.Rounded.CameraAlt, Routes.settings("camera")),
    FLOW(R.string.v1_tile_flow, Icons.Rounded.Route, Routes.settings("flow")),
    IDLE(R.string.v1_tile_idle, Icons.Rounded.MusicNote, Routes.settings("idle")),
    SURVEY(R.string.v1_tile_survey, Icons.Rounded.Poll, Routes.settings("survey")),
    GALLERY(R.string.v1_tile_gallery, Icons.Rounded.PhotoLibrary, Routes.settings("display")),
    REPORT(R.string.v1_tile_report, Icons.Rounded.Assessment, Routes.REPORT),
    BACKUP(R.string.v1_tile_backup, Icons.Rounded.Backup, Routes.BACKUP),
    KIOSK(R.string.v1_tile_kiosk, Icons.Rounded.Lock, Routes.settings("lock")),
    ABOUT(R.string.v1_tile_about, Icons.Rounded.Info, Routes.settings("about")),
}

/** Everything the dashboard shows (stateless; screenshot tests feed sample values). */
data class DashboardState(
    val eventName: String?,
    val eventDate: String?,
    val otherEvents: List<Pair<String, String>>,
    val sessionsToday: Int,
    val revenueToday: Long,
    val stripsToday: Int,
    val stripsLeft: Int,
    val readiness: List<ReadyRow>?,
    /** 1.1.0: low-paper level, spare rolls, "printer not connected" line, soft warnings, available update. */
    val paperLowLevel: Int = PaperRoll.LOW_STRIPS,
    val spareRolls: Int = 0,
    val spareLow: Boolean = false,
    val printerLine: String? = null,
    val softWarnings: List<String> = emptyList(),
    val updateVersion: String? = null,
    /** 1.1.0 "Siapkan acara" card: steps done (null = no card), all required steps done, the missing required steps. */
    val setupDone: Int? = null,
    val setupTotal: Int = com.snapsi.booth.core.setup.EventSetup.STEPS.size,
    val setupComplete: Boolean = false,
    val setupMissing: String? = null,
    /** 1.1.0: the active event's "Acara" checks, counted with the device checks in the readiness card. */
    val eventReadiness: List<EventRow> = emptyList(),
)

/** V1 staff home: event + switch, live stats, "mulai booth", readiness card, tiles, "selesai acara". */
@Composable
fun DashboardScreen(nav: NavHostController) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    val events by container.events.events.collectAsState(initial = emptyList())
    val activeId = device?.activeEventId
    val event = events.firstOrNull { it.id == activeId }
    var stats by remember { mutableStateOf(Triple(0, 0L, 0)) }
    var readiness by remember { mutableStateOf<ReadinessInput?>(null) }
    var creating by remember { mutableStateOf(false) }
    val start = rememberStartBooth(nav)

    LaunchedEffect(activeId) {
        while (activeId != null) {
            val data = container.reports.load(activeId)
            val zone = ZoneId.systemDefault()
            val r = EventReports.build(event?.name.orEmpty(), data.sessions, data.payments, data.prints, LocalDate.now(zone), zone)
            stats = Triple(r.sessionsCompleted, r.revenue, r.stripsPrinted)
            delay(15_000)
        }
    }
    LaunchedEffect(Unit) {
        // 1.1.0: the dashboard is the other place an automatic update check may run (at most every 6 h).
        container.updates.checkIfDue()
        readiness = runCatching { container.readiness.gather() }.getOrNull()
    }
    val rows = readiness?.let { readyRows(it) }
    val soft = readiness?.let { softLines(it) }.orEmpty()
    // 1.1.0: "Setup acara n/10" for the active event.
    val setupFacts by androidx.compose.runtime.produceState<com.snapsi.booth.core.setup.SetupFacts?>(null, event) { value = event?.let { container.setupFacts(it) } }
    val setup = com.snapsi.booth.core.setup.EventSetup
    val setupMissing = if (event != null && setupFacts != null) setup.missingRequired(event.config, setupFacts!!).map { stringResource(com.snapsi.booth.ui.setup.stepTitle(it)) } else emptyList()
    val printer by container.printQueue.status.collectAsState()
    val update by container.updates.state.collectAsState()
    var paperSetup by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    val updatedText = device?.updateDoneVersionName?.let { stringResource(R.string.u11_updated, it) }
    // 1.1.0: one-time "Snapsi sudah diperbarui ke …" with the release notes after an in-app update.
    LaunchedEffect(updatedText) {
        val d = device ?: return@LaunchedEffect
        if (updatedText == null) return@LaunchedEffect
        val notes = (if (language == "in" || language == "id") d.updateNotesId.ifBlank { d.updateNotesEn } else d.updateNotesEn.ifBlank { d.updateNotesId }).trim()
        // Shown from the screen scope: clearing the flag below changes this effect's key but must not hide it.
        scope.launch { snackbar.showSnackbar(if (notes.isEmpty()) updatedText else updatedText + "\n" + notes, actionLabel = "OK", duration = SnackbarDuration.Indefinite) }
        container.settings.clearUpdateDone()
    }

    StaffScaffold(nav, stringResource(R.string.v1_dashboard_title), StaffDest.HOME, onBack = null) { m ->
      Box(m) {
        DashboardContent(
            state = DashboardState(
                eventName = event?.name,
                eventDate = com.snapsi.booth.core.event.EventDates.label(event?.config?.date, androidx.compose.ui.platform.LocalConfiguration.current.locales[0]),
                otherEvents = events.filter { it.id != activeId }.map { it.id to it.name },
                sessionsToday = stats.first,
                revenueToday = stats.second,
                stripsToday = stats.third,
                stripsLeft = device?.stripsLeft ?: 0,
                readiness = rows,
                paperLowLevel = device?.paperLowStrips ?: PaperRoll.LOW_STRIPS,
                spareRolls = device?.spareRolls ?: 0,
                spareLow = device?.spareLow == true,
                printerLine = if (printer.linkFailed) stringResource(R.string.p11_link_failed) else null,
                softWarnings = soft,
                updateVersion = update.pendingInfo?.versionName,
                setupDone = if (event != null && setupFacts != null) setup.doneCount(event.config, setupFacts!!) else null,
                setupComplete = setupMissing.isEmpty(),
                setupMissing = setupMissing.joinToString(", "),
                eventReadiness = if (event != null && setupFacts != null) eventRows(event, setupFacts!!) else emptyList(),
            ),
            onSetup = { activeId?.let { nav.navigate(Routes.setup(it)) } },
            onPaper = { paperSetup = true },
            onUpdate = { nav.navigate(Routes.settings("about")) },
            onSwitch = { id -> scope.launch { container.events.setActive(id) } },
            onNewEvent = { creating = true },
            onStart = start,
            onReadiness = { nav.navigate(Routes.READINESS) },
            onTile = { t -> nav.navigate(t.route) },
            onMedia = { nav.navigate(Routes.media()) },
            onSlideshow = { nav.navigate(Routes.SLIDESHOW) },
            onEndEvent = { nav.navigate(Routes.END_EVENT) },
            modifier = Modifier.fillMaxSize(),
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(BoothSpace.s))
      }
    }
    if (paperSetup) com.snapsi.booth.ui.settings.PaperSetupDialog(onDismiss = { paperSetup = false })
    // 1.1.0: a new event opens "Siapkan acara" (name is step 1).
    LaunchedEffect(creating) {
        if (!creating) return@LaunchedEffect
        creating = false
        val ne = container.events.create(com.snapsi.booth.core.setup.EventSetup.NAME_PREFIX.trim())
        container.onEventCreated(ne.id)
        container.events.setActive(ne.id)
        nav.navigate(Routes.setup(ne.id, fresh = true))
    }
}

@Composable
fun DashboardContent(
    state: DashboardState,
    onSwitch: (String) -> Unit,
    onNewEvent: () -> Unit,
    onStart: () -> Unit,
    onReadiness: () -> Unit,
    onTile: (DashTile) -> Unit,
    onMedia: () -> Unit,
    onSlideshow: () -> Unit,
    onEndEvent: () -> Unit,
    modifier: Modifier = Modifier,
    onPaper: () -> Unit = {},
    onUpdate: () -> Unit = {},
    onSetup: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = BoothSpace.safe, vertical = BoothSpace.s),
        verticalArrangement = Arrangement.spacedBy(BoothSpace.s),
    ) {
        StaffModePill(stringResource(R.string.v1_staff_mode))
        // 1.1.0: small update banner (staff dashboard only, never on guest screens).
        state.updateVersion?.let { v ->
            Row(
                Modifier.fillMaxWidth().clip(BoothTheme.shapes.cardSmall).background(scheme.primaryContainer).padding(horizontal = BoothSpace.s, vertical = BoothSpace.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.SystemUpdate, null, tint = scheme.primary)
                Text(stringResource(R.string.u11_banner, v), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(start = BoothSpace.xs))
                TextButton(onClick = onUpdate) { Text(stringResource(R.string.u11_banner_button)) }
            }
        }
        // Event + switch.
        var menu by remember { mutableStateOf(false) }
        Row(
            Modifier.fillMaxWidth().clip(BoothTheme.shapes.card).background(scheme.primary).padding(BoothSpace.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.v1_active_event), style = MaterialTheme.typography.labelLarge, color = scheme.onPrimary.copy(alpha = 0.8f))
                Text(state.eventName ?: stringResource(R.string.v1_no_event), style = MaterialTheme.typography.headlineSmall, color = scheme.onPrimary)
                state.eventDate?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.onPrimary.copy(alpha = 0.8f)) }
            }
            Box {
                TextButton(onClick = { menu = true }) {
                    Text(stringResource(R.string.v1_switch_event), color = scheme.onPrimary)
                    Icon(Icons.Rounded.ExpandMore, null, tint = scheme.onPrimary)
                }
                DropdownMenu(menu, { menu = false }) {
                    state.otherEvents.forEach { (id, name) -> DropdownMenuItem(text = { Text(name) }, onClick = { menu = false; onSwitch(id) }) }
                    DropdownMenuItem(text = { Text(stringResource(R.string.event_new)) }, onClick = { menu = false; onNewEvent() })
                }
            }
        }
        // 1.1.0: guided setup progress of the active event.
        state.setupDone?.let { done ->
            com.snapsi.booth.ui.setup.SetupProgressCard(done, state.setupTotal, state.setupComplete, state.setupMissing, onSetup)
        }
        // Live stats.
        val stats = listOf(
            Triple(stringResource(R.string.v1_stat_sessions), state.sessionsToday.toString(), Icons.Rounded.CameraAlt),
            Triple(stringResource(R.string.v1_stat_revenue), Idr.format(state.revenueToday), Icons.Rounded.AttachMoney),
            Triple(stringResource(R.string.v1_stat_strips), state.stripsToday.toString(), Icons.Rounded.Print),
            Triple(stringResource(R.string.v1_stat_paper), stringResource(R.string.v1_stat_paper_value, state.stripsLeft), Icons.Rounded.Print),
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val perRow = if (maxWidth >= 600.dp) 4 else 2
            Column(verticalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
                stats.chunked(perRow).forEachIndexed { rowIndex, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
                        row.forEachIndexed { i, (label, value, icon) ->
                            val paper = rowIndex * perRow + i == 3
                            // D165: red only when empty or at/below the warning level; spare rolls alone never turn it red.
                            val warn = paper && (state.stripsLeft <= 0 || PaperRoll.isLow(state.stripsLeft, state.paperLowLevel))
                            // 1.1.0: tapping "sisa kertas" opens "Atur kertas".
                            StatCard(
                                if (paper) label + "\n" + stringResource(R.string.p11_spare_line, state.spareRolls) else label, value, icon, warn, Modifier.weight(1f),
                                onClick = if (paper) onPaper else null,
                            )
                        }
                    }
                }
            }
        }
        if (state.spareLow) Text(if (state.spareRolls <= 0) stringResource(R.string.g11_soft_no_spare) else stringResource(R.string.p11_spare_warning, state.spareRolls), style = MaterialTheme.typography.bodyMedium, color = scheme.primary)
        state.printerLine?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.primary) }
        PillButton(stringResource(R.string.v1_start_booth), onStart, Modifier.fillMaxWidth().heightIn(min = 72.dp), kind = PillKind.Red, icon = Icons.Rounded.CameraAlt, arrow = true, enabled = state.eventName != null)
        ReadinessCard(state.readiness, state.eventReadiness, onReadiness)
        if (state.softWarnings.isNotEmpty()) SoftWarningsCard(state.softWarnings)
        Row(horizontalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
            TextButton(onClick = onMedia) { Icon(Icons.Rounded.PhotoLibrary, null); Text(stringResource(R.string.media_event_list), modifier = Modifier.padding(start = BoothSpace.xs)) }
            TextButton(onClick = onSlideshow) { Icon(Icons.Rounded.Slideshow, null); Text(stringResource(R.string.display_start_slideshow), modifier = Modifier.padding(start = BoothSpace.xs)) }
        }
        // Tiles.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Phone polish: 2 tiles per row on phones (single column screen); 3–5 on tablets.
            val cols = if (maxWidth < 600.dp) 2 else (maxWidth / 150.dp).toInt().coerceIn(3, 5)
            Column(verticalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
                DashTile.entries.chunked(cols).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
                        row.forEach { t -> Tile(t, Modifier.weight(1f)) { onTile(t) } }
                        repeat(cols - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
        PillButton(stringResource(R.string.v1_end_event), onEndEvent, Modifier.fillMaxWidth(), kind = PillKind.OutlineRed, enabled = state.eventName != null)
        com.snapsi.booth.ui.components.GuestFooter(Modifier.align(Alignment.CenterHorizontally), color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun StatCard(label: String, value: String, icon: ImageVector, warn: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.clip(BoothTheme.shapes.cardSmall).background(if (warn) BoothTheme.colors.problemSoft else scheme.surfaceVariant)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(BoothSpace.s),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(20.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = if (warn) scheme.primary else scheme.onSurface, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 3)
    }
}

@Composable
private fun ReadinessCard(rows: List<ReadyRow>?, eventRows: List<EventRow>, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    // The shared count (same as Cek kesiapan and the mulai booth dialog); optional items never count.
    val sum = rows?.let { readySummary(it, eventRows) }
    val bad = eventRows.filter { it.state.isProblem }.map { stringResource(eventCheckTitle(it.check)) + " — " + it.detail } +
        rows?.filter { !it.ok }.orEmpty().map { stringResource(readyTitle(it.check)) + " — " + it.detail }
    Column(
        Modifier.fillMaxWidth().clip(BoothTheme.shapes.cardSmall)
            .background(if (rows != null && bad.isEmpty()) BoothTheme.colors.okSoft else if (rows == null) scheme.surfaceVariant else BoothTheme.colors.problemSoft)
            .clickable(role = Role.Button, onClick = onOpen).padding(BoothSpace.s),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
            Icon(Icons.Rounded.FactCheck, null, tint = if (rows != null && bad.isEmpty()) BoothTheme.colors.success else scheme.primary)
            Text(
                when {
                    rows == null -> stringResource(R.string.v1_checking)
                    bad.isEmpty() -> stringResource(R.string.v1_ready_all_ok)
                    else -> stringResource(R.string.v1_ready_n_problems, sum!!.problems, sum.total)
                },
                style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
            )
            Text(stringResource(R.string.v1_ready_open), color = scheme.primary, style = MaterialTheme.typography.labelLarge)
        }
        bad.forEach { Text("•  " + it, style = MaterialTheme.typography.bodySmall, color = scheme.primary) }
    }
}

@Composable
private fun Tile(t: DashTile, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.heightIn(min = 104.dp).clip(BoothTheme.shapes.cardSmall).background(scheme.surface)
            .border(1.dp, scheme.outlineVariant, BoothTheme.shapes.cardSmall)
            .clickable(role = Role.Button, onClick = onClick).padding(BoothSpace.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(44.dp).clip(BoothTheme.shapes.round).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(t.icon, null, tint = scheme.primary)
        }
        Text(stringResource(t.label), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.widthIn(max = 160.dp))
    }
}
