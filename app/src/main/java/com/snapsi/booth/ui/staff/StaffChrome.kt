package com.snapsi.booth.ui.staff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.readiness.ReadyCheck
import com.snapsi.booth.core.readiness.Readiness
import com.snapsi.booth.ui.components.SnapsiLogo
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.kiosk.LocalKiosk
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.theme.BoothSpace
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.launch

/** Top-level staff destinations shown in the tablet navigation rail. */
enum class StaffDest(val route: String, val label: Int, val icon: ImageVector) {
    HOME(Routes.DASHBOARD, R.string.v1_nav_home, Icons.Rounded.Home),
    EVENTS(Routes.EVENTS, R.string.v1_tile_events, Icons.Rounded.Event),
    READY(Routes.READINESS, R.string.v1_nav_ready, Icons.Rounded.FactCheck),
    SETTINGS(Routes.settings(), R.string.settings_title, Icons.Rounded.Settings),
    REPORT(Routes.REPORT, R.string.v1_tile_report, Icons.Rounded.Assessment),
}

/**
 * V1 staff screen frame: white, red accents, red logo top-right. Tablets (≥ 600 dp) get a navigation rail with
 * the main staff destinations; phones get a top bar with Back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffScaffold(
    nav: NavHostController,
    title: String,
    current: StaffDest?,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    content: @Composable (Modifier) -> Unit,
) {
    val tablet = BoothTheme.dims.isTablet
    Row(modifier.fillMaxSize()) {
        if (tablet) {
            NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceVariant, header = { SnapsiLogo(Modifier.widthIn(max = 72.dp).padding(vertical = BoothSpace.s), tint = MaterialTheme.colorScheme.primary) }) {
                StaffDest.entries.forEach { d ->
                    NavigationRailItem(
                        selected = d == current,
                        onClick = { if (d != current) { if (d == StaffDest.HOME) nav.resetTo(Routes.DASHBOARD) else nav.navigate(d.route) { launchSingleTop = true } } },
                        icon = { Icon(d.icon, null) },
                        label = { Text(stringResource(d.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = { Text(title, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), tint = MaterialTheme.colorScheme.primary) }
                    },
                    actions = {
                        actions()
                        if (!tablet) SnapsiLogo(Modifier.widthIn(max = 84.dp).padding(end = BoothSpace.s), tint = MaterialTheme.colorScheme.primary)
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            },
        ) { pad -> content(Modifier.padding(pad)) }
    }
}

/** "mode staf • persiapan" style label. */
@Composable
fun StaffModePill(text: String, modifier: Modifier = Modifier) {
    com.snapsi.booth.ui.components.BrandBadge(text, modifier)
}

/**
 * "Mulai booth": checks readiness, warns (never blocks) when something is red, then turns kiosk on (screen
 * pinning unless test mode) and opens the guest idle screen. Returns the function to call.
 */
@Composable
fun rememberStartBooth(nav: NavHostController): () -> Unit {
    val container = appContainer()
    val kiosk = LocalKiosk.current
    val scope = rememberCoroutineScope()
    var problems by remember { mutableStateOf<List<ReadyCheck>?>(null) }
    var checking by remember { mutableStateOf(false) }
    val go: () -> Unit = { container.onBoothStart(); kiosk.turnOn { nav.resetTo(Routes.WELCOME) } }
    problems?.let { list ->
        AlertDialog(
            onDismissRequest = { problems = null },
            title = { Text(stringResource(R.string.v1_start_warn_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
                    Text(stringResource(R.string.v1_start_warn_body))
                    list.forEach { Text("•  " + stringResource(readyTitle(it)), color = MaterialTheme.colorScheme.primary) }
                }
            },
            confirmButton = { TextButton(onClick = { problems = null; go() }) { Text(stringResource(R.string.v1_start_anyway)) } },
            dismissButton = { TextButton(onClick = { problems = null; nav.navigate(Routes.READINESS) }) { Text(stringResource(R.string.v1_check_first)) } },
        )
    }
    if (checking) {
        AlertDialog(onDismissRequest = {}, confirmButton = {}, title = { Text(stringResource(R.string.v1_checking)) },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { androidx.compose.material3.CircularProgressIndicator() } })
    }
    return {
        if (!checking) {
            checking = true
            scope.launch {
                val items = runCatching { Readiness.evaluate(container.readiness.gather()) }.getOrDefault(emptyList())
                checking = false
                val bad = Readiness.problems(items)
                if (bad.isEmpty()) go() else problems = bad
            }
        }
    }
}

fun readyTitle(c: ReadyCheck): Int = when (c) {
    ReadyCheck.PRINTER -> R.string.v1_ready_printer
    ReadyCheck.TEST_PRINT -> R.string.v1_ready_test_print
    ReadyCheck.PAPER -> R.string.v1_ready_paper
    ReadyCheck.WIFI -> R.string.v1_ready_wifi
    ReadyCheck.CAMERA -> R.string.v1_ready_camera
    ReadyCheck.STORAGE -> R.string.v1_ready_storage
    ReadyCheck.BATTERY -> R.string.v1_ready_battery
}
