package com.snapsi.booth.ui.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.BuildConfig
import com.snapsi.booth.R
import com.snapsi.booth.Startup
import com.snapsi.booth.data.db.SessionEntity
import com.snapsi.booth.ui.components.Exporter
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.pin.LocalStaffGate
import kotlinx.coroutines.launch

/** Splash: runs the start-up sequence and routes (F01). */
@Composable
fun SplashScreen(nav: NavHostController) {
    val container = appContainer()
    var result by remember { mutableStateOf<Startup?>(null) }
    LaunchedEffect(Unit) { result = container.startup.run() }

    when (val r = result) {
        null -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium)
            CircularProgressIndicator()
        }
        is Startup.StorageProblem -> StorageProblem(r.message) { nav.resetTo(Routes.SPLASH) }
        is Startup.Route -> RouteAfterChecks(nav, r)
    }
}

@Composable
private fun RouteAfterChecks(nav: NavHostController, r: Startup.Route) {
    val container = appContainer()
    val gate = LocalStaffGate.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf(r.recover) }
    var whatsNew by remember { mutableStateOf(r.whatsNew) }

    // V1: staff land on the dashboard; a booth that was left in kiosk mode (locked) goes straight back to idle.
    fun go() {
        scope.launch {
            val locked = container.settings.current().locked
            nav.resetTo(
                when (r.target) {
                    Startup.Target.WIZARD -> Routes.WIZARD
                    Startup.Target.EVENTS -> Routes.DASHBOARD
                    Startup.Target.WELCOME -> if (locked) Routes.WELCOME else Routes.DASHBOARD
                },
            )
        }
    }

    val first: SessionEntity? = pending.firstOrNull()
    when {
        whatsNew -> AlertDialog(
            onDismissRequest = { whatsNew = false },
            title = { Text(stringResource(R.string.whats_new_title, BuildConfig.VERSION_NAME)) },
            text = { Text(stringResource(R.string.whats_new_body)) },
            confirmButton = { TextButton(onClick = { whatsNew = false }) { Text(stringResource(R.string.ok)) } },
        )
        first != null -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.recover_title)) },
            text = { Text(stringResource(R.string.recover_body, container.sessions.shotsOf(first).size, first.shotCount)) },
            confirmButton = {
                Button(onClick = {
                    gate.request(force = true) {
                        pending = emptyList()
                        nav.resetTo(Routes.WELCOME)
                        nav.navigate(Routes.capture(first.layoutId.orEmpty(), first.paymentId.orEmpty(), first.id, mode = first.mode, retake = first.retakeCount))
                    }
                }) { Text(stringResource(R.string.recover_resume)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    gate.request(force = true) {
                        scope.launch {
                            container.sessions.discard(first.id)
                            pending = pending.drop(1)
                        }
                    }
                }) { Text(stringResource(R.string.recover_discard)) }
            },
        )
        else -> LaunchedEffect(Unit) { go() }
    }
}

/** Database could not be opened (F01 step 1.3): export diagnostics or reset (PIN-guarded). */
@Composable
private fun StorageProblem(message: String, onRetry: () -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val gate = LocalStaffGate.current
    val scope = rememberCoroutineScope()
    val exportTitle = stringResource(R.string.export)
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.storage_problem_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.storage_problem_body), textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodySmall)
        Button(onClick = { scope.launch { Exporter.share(context, container.data.exportDiagnostics(), "application/zip", exportTitle) } }) {
            Text(stringResource(R.string.about_export_diag))
        }
        OutlinedButton(onClick = { gate.request(force = true) { scope.launch { container.resetAppData(); onRetry() } } }) {
            Text(stringResource(R.string.about_reset))
        }
        TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}
