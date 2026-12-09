package com.snapsi.booth.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.ui.components.PillButton
import com.snapsi.booth.ui.components.PillKind
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.kiosk.LocalKiosk
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.pin.LocalStaffGate
import com.snapsi.booth.ui.theme.BoothSpace
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.launch

/** One step of "selesai acara" (stateless). */
data class EndStep(val title: String, val body: String, val done: Boolean, val action: String, val optional: Boolean = false)

/**
 * V1 end of event: report → backup → exit kiosk → optional delete event photos (PIN) → close the event.
 * Each step can be opened in any order; the list ticks what was done in this visit.
 */
@Composable
fun EndEventScreen(nav: NavHostController) {
    val container = appContainer()
    val kiosk = LocalKiosk.current
    val gate = LocalStaffGate.current
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    var reportDone by rememberSaveable { mutableStateOf(false) }
    var backupDone by rememberSaveable { mutableStateOf(false) }
    var deleted by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val locked = device?.locked == true
    val activeId = device?.activeEventId

    StaffScaffold(nav, stringResource(R.string.v1_end_title), null, onBack = { if (!nav.popBackStack()) nav.resetTo(Routes.DASHBOARD) }) { m ->
        EndEventContent(
            steps = listOf(
                EndStep(stringResource(R.string.v1_end_report), stringResource(R.string.v1_end_report_body), reportDone, stringResource(R.string.v1_open)),
                EndStep(stringResource(R.string.v1_end_backup), stringResource(R.string.v1_end_backup_body), backupDone, stringResource(R.string.v1_open)),
                EndStep(stringResource(R.string.v1_end_kiosk), stringResource(R.string.v1_end_kiosk_body), !locked, stringResource(R.string.v1_quick_exit_kiosk)),
                EndStep(
                    stringResource(R.string.v1_end_delete), deleted?.let { stringResource(R.string.v1_end_deleted, it) } ?: stringResource(R.string.v1_end_delete_body),
                    deleted != null, stringResource(R.string.delete), optional = true,
                ),
            ),
            onStep = { i ->
                when (i) {
                    0 -> { reportDone = true; nav.navigate(Routes.REPORT) }
                    1 -> { backupDone = true; nav.navigate(Routes.BACKUP) }
                    2 -> kiosk.exit(askPin = true) {}
                    3 -> gate.request(force = true) { confirmDelete = true }
                }
            },
            onFinish = {
                scope.launch {
                    container.closeEvent()
                    nav.resetTo(Routes.DASHBOARD)
                }
            },
            finishEnabled = activeId != null,
            modifier = m,
        )
    }
    if (confirmDelete && activeId != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.v1_end_delete)) },
            text = { Text(stringResource(R.string.v1_end_delete_confirm)) },
            confirmButton = {
                Button(onClick = {
                    confirmDelete = false
                    scope.launch { deleted = container.data.deleteEventMedia(activeId) }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
fun EndEventContent(steps: List<EndStep>, onStep: (Int) -> Unit, onFinish: () -> Unit, finishEnabled: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).widthIn(max = BoothTheme.dims.contentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = BoothSpace.safe),
            verticalArrangement = Arrangement.spacedBy(BoothSpace.s),
        ) {
            StaffModePill(stringResource(R.string.v1_staff_mode_end))
            Text(stringResource(R.string.v1_end_heading), style = MaterialTheme.typography.headlineMedium, color = scheme.primary)
            Text(stringResource(R.string.v1_end_sub), style = MaterialTheme.typography.bodyLarge)
            steps.forEachIndexed { i, s ->
                Row(
                    Modifier.fillMaxWidth().clip(BoothTheme.shapes.cardSmall).background(if (s.done) BoothTheme.colors.okSoft else scheme.surface)
                        .border(1.dp, scheme.outlineVariant, BoothTheme.shapes.cardSmall).padding(BoothSpace.s),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BoothSpace.s),
                ) {
                    Box(
                        Modifier.size(40.dp).clip(BoothTheme.shapes.round).background(if (s.done) BoothTheme.colors.success else scheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (s.done) Icon(Icons.Rounded.Check, null, tint = scheme.onPrimary)
                        else Text((i + 1).toString(), color = scheme.onPrimary, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(s.title + if (s.optional) "  " + stringResource(R.string.v1_optional) else "", style = MaterialTheme.typography.titleMedium)
                        Text(s.body, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        // Phones: the action goes under the text so the step keeps the full width.
                        if (!BoothTheme.dims.isTablet) OutlinedButton(onClick = { onStep(i) }, shape = BoothTheme.shapes.pill, modifier = Modifier.padding(top = BoothSpace.xs)) { Text(s.action) }
                    }
                    if (BoothTheme.dims.isTablet) OutlinedButton(onClick = { onStep(i) }, shape = BoothTheme.shapes.pill) { Text(s.action) }
                }
            }
        }
        Column(Modifier.widthIn(max = BoothTheme.dims.contentMaxWidth).fillMaxWidth().padding(horizontal = BoothSpace.safe, vertical = BoothSpace.s)) {
            PillButton(stringResource(R.string.v1_end_finish), onFinish, Modifier.fillMaxWidth(), kind = PillKind.Red, enabled = finishEnabled)
        }
    }
}
