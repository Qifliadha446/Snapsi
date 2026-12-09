package com.snapsi.booth.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.snapsi.booth.R
import com.snapsi.booth.kiosk.Kiosk
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.kiosk.LocalKiosk
import com.snapsi.booth.ui.pin.LocalStaffGate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Lock & kiosk tab (F28, Round A): PIN, kiosk on/exit, test mode, Android pinning settings, home app. */
@Composable
fun LockTab(onLockedAgain: () -> Unit, onHomeApp: () -> Unit) {
    val container = appContainer()
    val gate = LocalStaffGate.current
    val kiosk = LocalKiosk.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val device by container.settings.state.collectAsState(initial = null)
    val d = device ?: return
    // Pinning state is not observable; re-check after actions and every 2 s.
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(2000); tick++ } }
    val pinned = remember(tick, d.locked) { Kiosk.isPinned(context) }
    var exited by remember { mutableStateOf(false) }

    FormColumn {
        SectionCard(stringResource(R.string.lock_pin_section)) {
            Text(stringResource(if (d.hasPin) R.string.lock_pin_set else R.string.lock_pin_not_set))
            Button(onClick = {
                if (d.hasPin) gate.request(force = true) { gate.setPin() } else gate.setPin()
            }) { Text(stringResource(if (d.hasPin) R.string.lock_change_pin else R.string.lock_set_pin)) }
        }
        SectionCard(stringResource(R.string.kiosk_section)) {
            Text(
                stringResource(
                    when {
                        d.locked && pinned -> R.string.kiosk_status_on
                        d.locked -> R.string.kiosk_status_locked_unpinned
                        else -> R.string.kiosk_status_off
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (exited && !d.locked) Text(stringResource(R.string.kiosk_exited), color = MaterialTheme.colorScheme.primary)
            if (d.locked || pinned) {
                Button(onClick = { kiosk.exit(askPin = true) { exited = true; tick++ } }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.kiosk_exit))
                }
                Text(stringResource(R.string.kiosk_exit_help), style = MaterialTheme.typography.bodySmall)
            } else {
                Button(onClick = { kiosk.turnOn { tick++; onLockedAgain() } }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.kiosk_lock_again))
                }
                Text(stringResource(R.string.kiosk_lock_again_help), style = MaterialTheme.typography.bodySmall)
            }
            SwitchRow(
                stringResource(R.string.kiosk_test_mode), d.kioskTestMode,
                { v -> scope.launch { container.settings.setKioskTestMode(v) } },
                help = stringResource(R.string.kiosk_test_mode_help),
            )
        }
        SectionCard(stringResource(R.string.kiosk_android_section)) {
            Text(stringResource(R.string.kiosk_note_recommend), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { Kiosk.openPinningSettings(context) }) { Text(stringResource(R.string.kiosk_open_pinning_settings)) }
            if (pinned) Text(stringResource(R.string.kiosk_settings_blocked_while_pinned), style = MaterialTheme.typography.bodySmall)
        }
        SectionCard(stringResource(R.string.home_app_section)) {
            Text(
                stringResource(if (Kiosk.isHomeAliasEnabled(context)) R.string.home_app_state_on else R.string.home_app_state_off),
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(onClick = onHomeApp) { Text(stringResource(R.string.home_app_open)) }
        }
    }
}

@Composable
fun NoActiveEvent(onEvents: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Text(stringResource(R.string.no_active_event), textAlign = TextAlign.Center)
        Button(onClick = onEvents) { Text(stringResource(R.string.events_title)) }
    }
}

@Composable
fun ComingLater(text: String) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(text, textAlign = TextAlign.Center)
    }
}
