package com.snapsi.booth.ui.kiosk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.snapsi.booth.R
import com.snapsi.booth.kiosk.Kiosk
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.components.findActivity
import com.snapsi.booth.ui.pin.LocalStaffGate
import kotlinx.coroutines.launch

/**
 * Kiosk actions (F28, Round A): turn kiosk on ("Lock again") and exit it. Exiting always asks for the PIN
 * again unless the caller already did. Turning it on the first time shows a one-time staff note.
 */
class KioskActions internal constructor() {
    internal var request by mutableStateOf<Request?>(null)

    internal sealed interface Request {
        data class TurnOn(val then: () -> Unit) : Request
        data class Exit(val askPin: Boolean, val then: () -> Unit) : Request
    }

    fun turnOn(then: () -> Unit = {}) { request = Request.TurnOn(then) }
    fun exit(askPin: Boolean = true, then: () -> Unit = {}) { request = Request.Exit(askPin, then) }
}

val LocalKiosk = staticCompositionLocalOf { KioskActions() }

/** Must sit inside the StaffGateHost. */
@Composable
fun KioskHost(content: @Composable () -> Unit) {
    val actions = remember { KioskActions() }
    val container = appContainer()
    val gate = LocalStaffGate.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf<(() -> Unit)?>(null) }
    var noteTestMode by remember { mutableStateOf(false) }

    fun lockNow(then: () -> Unit) {
        scope.launch {
            val d = container.settings.current()
            container.lock.lock()
            if (!d.kioskTestMode) context.findActivity()?.let { Kiosk.startPinning(it) }
            then()
        }
    }

    CompositionLocalProvider(LocalKiosk provides actions) {
        content()
        val r = actions.request
        LaunchedEffect(r) {
            if (r == null) return@LaunchedEffect
            actions.request = null
            when (r) {
                is KioskActions.Request.TurnOn -> {
                    val proceed: () -> Unit = {
                        scope.launch {
                            val s = container.settings.current()
                            if (!s.kioskNoteShown) {
                                noteTestMode = s.kioskTestMode
                                note = { lockNow(r.then) }
                            } else lockNow(r.then)
                        }
                    }
                    if (!container.settings.current().hasPin) gate.setPin { proceed() } else proceed()
                }
                is KioskActions.Request.Exit -> {
                    val doExit: () -> Unit = {
                        context.findActivity()?.let { Kiosk.stopPinning(it) }
                        scope.launch { container.lock.unlock(); r.then() }
                    }
                    if (r.askPin) gate.request(force = true) { doExit() } else doExit()
                }
            }
        }
        note?.let { then ->
            KioskNoteDialog(
                testMode = noteTestMode,
                onOpenSettings = { Kiosk.openPinningSettings(context) },
                onContinue = {
                    note = null
                    scope.launch { container.settings.setKioskNoteShown(true) }
                    then()
                },
            )
        }
    }
}

@Composable
private fun KioskNoteDialog(testMode: Boolean, onOpenSettings: () -> Unit, onContinue: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.kiosk_note_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.kiosk_note_exit))
                Text(stringResource(R.string.kiosk_note_recommend), style = MaterialTheme.typography.bodyMedium)
                if (testMode) Text(stringResource(R.string.kiosk_note_test_mode), color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = onOpenSettings) { Text(stringResource(R.string.kiosk_open_pinning_settings)) }
            }
        },
        confirmButton = { Button(onClick = onContinue) { Text(stringResource(R.string.kiosk_note_continue)) } },
    )
}
