package com.snapsi.booth.ui.start

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.pin.LocalStaffGate
import com.snapsi.booth.ui.settings.setLanguage
import kotlinx.coroutines.launch

/**
 * V1 first-run setup: language → permissions → staff PIN + recovery code → printer pair + test print → Wi-Fi for
 * downloads → QRIS import → staff dashboard. Every step can be skipped ("finish later in Settings").
 */
@Composable
fun WizardScreen(nav: NavHostController) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(0) }
    val titles = listOf(R.string.wizard_language, R.string.wizard_permissions, R.string.wizard_pin, R.string.wizard_printer, R.string.v1_wizard_wifi, R.string.v1_wizard_qris)
    val steps = titles.size
    val firstEventName = stringResource(R.string.v1_first_event_name)
    val finish: () -> Unit = {
        scope.launch {
            container.settings.setFirstRunDone(true)
            // The dashboard needs an active event; create a first one the staff can rename in Acara.
            if (container.events.count() == 0) {
                val e = container.events.create(firstEventName)
                container.onEventCreated(e.id)
                container.events.setActive(e.id)
            }
            nav.resetTo(Routes.DASHBOARD)
        }
    }
    val next: () -> Unit = { if (step < steps - 1) step++ else finish() }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                com.snapsi.booth.ui.staff.StaffModePill(stringResource(R.string.v1_wizard_pill, step + 1, steps))
                Text(stringResource(titles[step]), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
            }
            com.snapsi.booth.ui.components.SnapsiLogo(Modifier.widthIn(max = 96.dp), tint = MaterialTheme.colorScheme.primary)
        }
        LinearProgressIndicator(progress = { (step + 1f) / steps }, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (step) {
                0 -> LanguageStep()
                1 -> PermissionStep()
                2 -> PinStep()
                3 -> com.snapsi.booth.ui.settings.PrinterTab()
                4 -> com.snapsi.booth.ui.settings.SharingTab()
                else -> FormColumn {
                    Text(stringResource(R.string.v1_wizard_qris_help), style = MaterialTheme.typography.bodyMedium)
                    com.snapsi.booth.ui.settings.QrisSection()
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) TextButton(onClick = { step-- }) { Text(stringResource(R.string.back)) }
            Box(Modifier.weight(1f))
            if (step > 0) TextButton(onClick = next) { Text(stringResource(R.string.v1_wizard_skip)) }
            com.snapsi.booth.ui.components.PillButton(
                stringResource(if (step == steps - 1) R.string.v1_wizard_done else R.string.next), next,
                kind = com.snapsi.booth.ui.components.PillKind.Red,
            )
        }
    }
}

@Composable
private fun LanguageStep() {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    FormColumn {
        SectionCard(stringResource(R.string.wizard_language)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                FilterChip(current.startsWith("in") || current.startsWith("id"), { setLanguage(container, scope, "in") }, label = { Text("Bahasa Indonesia") })
                FilterChip(current.startsWith("en"), { setLanguage(container, scope, "en") }, label = { Text("English") })
            }
        }
        Text(stringResource(R.string.v1_wizard_later), style = MaterialTheme.typography.bodySmall)
    }
}

private data class Perm(val name: String, val label: Int, val help: Int)

@Composable
private fun PermissionStep() {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val perms = buildList {
        add(Perm(Manifest.permission.CAMERA, R.string.perm_camera, R.string.perm_camera_help))
        if (Build.VERSION.SDK_INT >= 31) add(Perm(Manifest.permission.BLUETOOTH_CONNECT, R.string.perm_bluetooth, R.string.perm_bluetooth_help))
        add(Perm(Manifest.permission.ACCESS_FINE_LOCATION, R.string.perm_location, R.string.perm_location_help))
        if (Build.VERSION.SDK_INT >= 33) add(Perm(Manifest.permission.POST_NOTIFICATIONS, R.string.perm_notifications, R.string.perm_notifications_help))
        if (Build.VERSION.SDK_INT <= 28) add(Perm(Manifest.permission.WRITE_EXTERNAL_STORAGE, R.string.perm_storage, R.string.perm_storage_help))
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    FormColumn {
        SectionCard(stringResource(R.string.wizard_permissions)) {
            perms.forEach { p ->
                val granted = remember(refresh) { ContextCompat.checkSelfPermission(context, p.name) == PackageManager.PERMISSION_GRANTED }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(p.label))
                        Text(stringResource(p.help), style = MaterialTheme.typography.bodySmall)
                    }
                    if (granted) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                    else TextButton(onClick = { launcher.launch(arrayOf(p.name)) }) { Text(stringResource(R.string.allow)) }
                }
            }
            OutlinedButton(onClick = { launcher.launch(perms.map { it.name }.toTypedArray()) }) { Text(stringResource(R.string.allow_all)) }
        }
    }
}


@Composable
private fun PinStep() {
    val container = appContainer()
    val gate = LocalStaffGate.current
    val device by container.settings.state.collectAsState(initial = null)
    FormColumn {
        SectionCard(stringResource(R.string.wizard_pin)) {
            Text(stringResource(R.string.wizard_pin_help))
            if (device?.hasPin == true) Text(stringResource(R.string.lock_pin_set), color = MaterialTheme.colorScheme.primary)
            else Button(onClick = { gate.setPin() }) { Text(stringResource(R.string.lock_set_pin)) }
        }
    }
}

