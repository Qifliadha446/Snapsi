package com.snapsi.booth.ui.settings

import androidx.compose.runtime.remember
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.events.EventEditorContent
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import kotlinx.coroutines.launch

/** Stage 1 settings tabs (F29, D15). The route can open a tab directly by key. */
enum class SettingsTab(val key: String, val label: Int) {
    EVENT("event", R.string.tab_event),
    IDLE("idle", R.string.tab_idle),
    SOUND("sound", R.string.tab_sound),
    CAMERA("camera", R.string.tab_camera),
    LAYOUTS("layouts", R.string.tab_layouts),
    PACKAGES("packages", R.string.v1_tile_packages),
    FLOW("flow", R.string.v1_tile_flow),
    PRINTER("printer", R.string.tab_printer),
    SHARING("sharing", R.string.tab_sharing),
    PAYMENT("payment", R.string.tab_payment),
    RECORDS("records", R.string.tab_records),
    SURVEY("survey", R.string.tab_survey),
    DISPLAY("display", R.string.tab_display),
    LOCK("lock", R.string.tab_lock),
    ABOUT("about", R.string.tab_about),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(nav: NavHostController, initialTab: String) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    val activeId = device?.activeEventId
    var tab by rememberSaveable {
        mutableIntStateOf(SettingsTab.entries.indexOfFirst { it.key == initialTab }.coerceAtLeast(0))
    }
    val start = com.snapsi.booth.ui.staff.rememberStartBooth(nav)
    val tablet = com.snapsi.booth.ui.theme.BoothTheme.dims.isTablet
    com.snapsi.booth.ui.staff.StaffScaffold(
        nav, stringResource(SettingsTab.entries[tab].label), com.snapsi.booth.ui.staff.StaffDest.SETTINGS,
        onBack = { if (!nav.popBackStack()) nav.resetTo(Routes.DASHBOARD) },
        actions = {
            if (activeId != null) {
                IconButton(onClick = start) {
                    Icon(Icons.Default.PlayArrow, stringResource(R.string.v1_start_booth), tint = MaterialTheme.colorScheme.primary)
                }
            }
        },
    ) { pad ->
        // V1: tablets list the tabs on the left; phones keep the scrollable tab row.
        @Composable
        fun Body(m: Modifier) = Column(m) {
            when (SettingsTab.entries[tab]) {
                SettingsTab.EVENT -> if (activeId != null) {
                    EventEditorContent(activeId, onStart = start, onSetup = { nav.navigate(Routes.setup(activeId)) })
                } else NoActiveEvent { nav.resetTo(Routes.EVENTS) }
                SettingsTab.IDLE -> if (activeId != null) IdleTab(activeId) else NoActiveEvent { nav.resetTo(Routes.EVENTS) }
                SettingsTab.SOUND -> if (activeId != null) SoundTab(activeId) else NoActiveEvent { nav.resetTo(Routes.EVENTS) }
                SettingsTab.CAMERA -> CameraTab()
                SettingsTab.LAYOUTS -> LayoutsTab(activeId, onImportFrame = { nav.navigate(Routes.FRAME_EDITOR) })
                SettingsTab.PRINTER -> PrinterTab()
                SettingsTab.SHARING -> SharingTab()
                SettingsTab.PAYMENT -> PaymentTab(activeId)
                SettingsTab.RECORDS -> RecordsTab(activeId, onMedia = { nav.navigate(Routes.media()) }, onReport = { nav.navigate(Routes.REPORT) }, onBackup = { nav.navigate(Routes.BACKUP) })
                SettingsTab.SURVEY -> if (activeId != null) SurveyTab(activeId) else NoActiveEvent { nav.resetTo(Routes.EVENTS) }
                SettingsTab.DISPLAY -> if (activeId != null) DisplayTab(activeId, onSlideshow = { nav.navigate(Routes.SLIDESHOW) }) else NoActiveEvent { nav.resetTo(Routes.EVENTS) }
                SettingsTab.LOCK -> LockTab(
                    onLockedAgain = { if (activeId != null) nav.resetTo(Routes.WELCOME) },
                    onHomeApp = { nav.navigate(Routes.HOME_APP) },
                )
                SettingsTab.ABOUT -> AboutTab(onAfterReset = { scope.launch { nav.resetTo(Routes.SPLASH) } }, onEvents = { nav.navigate(Routes.EVENTS) })
                SettingsTab.PACKAGES -> PaymentTab(activeId, packagesOnly = true)
                SettingsTab.FLOW -> if (activeId != null) FlowTab(activeId) else NoActiveEvent { nav.resetTo(Routes.DASHBOARD) }
            }
        }
        if (tablet) {
            Row(pad.fillMaxSize()) {
                Column(Modifier.width(232.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                    SettingsTab.entries.forEachIndexed { i, t ->
                        androidx.compose.material3.NavigationDrawerItem(
                            label = { Text(stringResource(t.label)) }, selected = tab == i, onClick = { tab = i },
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
                Body(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(pad.fillMaxSize()) {
                PrimaryScrollableTabRow(selectedTabIndex = tab) {
                    SettingsTab.entries.forEachIndexed { i, t ->
                        Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(t.label)) })
                    }
                }
                Body(Modifier.weight(1f))
            }
        }
    }
}

/** V1 "Alur Tamu": the per-event guest flow toggles and the camera shot trigger (tap each shot / automatic). */
@Composable
fun FlowTab(activeId: String) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val event by remember(activeId) { container.events.observe(activeId) }.collectAsState(initial = null)
    val e = event ?: return
    val update: ((com.snapsi.booth.core.event.EventConfig) -> com.snapsi.booth.core.event.EventConfig) -> Unit = { t -> scope.launch { container.events.updateConfig(activeId, t) } }
    com.snapsi.booth.ui.components.FormColumn {
        Text(stringResource(R.string.v1_flow_help), style = MaterialTheme.typography.bodyMedium)
        com.snapsi.booth.ui.events.GuestFlowSection(e.config, update)
        com.snapsi.booth.ui.events.CaptureSection(e.config, update)
    }
}
