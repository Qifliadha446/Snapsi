package com.snapsi.booth.ui.pin

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.snapsi.booth.R
import com.snapsi.booth.core.pin.PinHasher
import com.snapsi.booth.data.repo.LockManager
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.theme.BoothTheme
import com.snapsi.booth.ui.theme.LocalBoothDims
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Guards staff actions (F28). [request] runs the action directly when no PIN is set or the booth is unlocked;
 * otherwise it first asks for the PIN. With force = true the PIN is asked even when unlocked (payment "Paid").
 */
class StaffGate {
    internal var pending by mutableStateOf<Pending?>(null)
    internal var setPinThen by mutableStateOf<(() -> Unit)?>(null)

    internal class Pending(val force: Boolean, val action: () -> Unit)

    fun request(force: Boolean = false, action: () -> Unit) {
        pending = Pending(force, action)
    }

    /** Opens the set-PIN flow, then runs [then]. */
    fun setPin(then: () -> Unit = {}) {
        setPinThen = then
    }
}

val LocalStaffGate = staticCompositionLocalOf { StaffGate() }

@Composable
fun StaffGateHost(content: @Composable () -> Unit) {
    val gate = remember { StaffGate() }
    val container = appContainer()
    CompositionLocalProvider(LocalStaffGate provides gate) {
        content()
        val p = gate.pending
        if (p != null) {
            var checked by remember(p) { mutableStateOf(false) }
            LaunchedEffect(p) {
                val s = container.settings.current()
                if (!s.hasPin || (!p.force && !s.locked)) {
                    gate.pending = null
                    p.action()
                } else checked = true
            }
            if (checked) {
                PinDialog(
                    onDismiss = { gate.pending = null },
                    onSuccess = { gate.pending = null; p.action() },
                    onRecovered = { gate.pending = null; gate.setPinThen = p.action },
                )
            }
        }
        val then = gate.setPinThen
        if (then != null) {
            SetPinDialog(onDismiss = { gate.setPinThen = null }, onDone = { gate.setPinThen = null; then() })
        }
    }
}

/** V1 big PIN pad: white round keys with red digits (shown on the red PIN screen). */
@Composable
fun PinPad(onDigit: (Char) -> Unit, onBackspace: () -> Unit, enabled: Boolean = true) {
    val dims = LocalBoothDims.current
    val c = BoothTheme.colors
    val keys = listOf("123", "456", "789", " 0<")
    val size = dims.touchTarget + 16.dp
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { k ->
                    when (k) {
                        ' ' -> Box(Modifier.size(size))
                        '<' -> Box(
                            Modifier.size(size).clip(BoothTheme.shapes.round).background(c.guestGlass)
                                .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onBackspace),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = stringResource(R.string.pin_backspace), tint = c.onGuest) }
                        else -> Box(
                            Modifier.size(size).clip(BoothTheme.shapes.round).background(if (enabled) c.guestCard else c.guestGlass)
                                .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button) { onDigit(k) },
                            contentAlignment = Alignment.Center,
                        ) { Text(k.toString(), style = BoothTheme.type.guestPrice, color = c.onGuestCard) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDots(count: Int) {
    val c = BoothTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 12.dp)) {
        repeat(maxOf(count, 4)) { i ->
            Box(
                Modifier.size(18.dp).clip(BoothTheme.shapes.round)
                    .background(if (i < count) c.onGuest else c.guestGlass),
            )
        }
    }
}

/**
 * Full-screen red PIN frame (V1 "big PIN pad on red"). Same slots as AlertDialog so the PIN logic is unchanged;
 * inside it the Material colours are white-on-red.
 */
@Composable
private fun RedPinFrame(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    @Suppress("UNUSED_PARAMETER") properties: DialogProperties = DialogProperties(),
    @Suppress("UNUSED_PARAMETER") modifier: Modifier = Modifier,
) {
    val c = BoothTheme.colors
    val base = MaterialTheme.colorScheme
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        MaterialTheme(
            colorScheme = base.copy(
                primary = c.onGuest, onPrimary = c.onGuestCard, error = c.onGuest, onSurface = c.onGuest, onSurfaceVariant = c.onGuestMuted,
                outline = c.onGuestMuted, surface = c.guest, background = c.guest,
            ),
            typography = MaterialTheme.typography, shapes = MaterialTheme.shapes,
        ) {
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides c.onGuest) {
                Box(Modifier.fillMaxSize().background(c.guest)) {
                    Column(
                        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    ) {
                        com.snapsi.booth.ui.components.SnapsiLogo(Modifier.widthIn(max = 160.dp))
                        androidx.compose.material3.ProvideTextStyle(BoothTheme.type.guestTitle) { title() }
                        Box(Modifier.widthIn(max = 420.dp).fillMaxWidth(), contentAlignment = Alignment.Center) { text() }
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { dismissButton(); confirmButton() }
                    }
                }
            }
        }
    }
}

/** PIN prompt with wrong-attempt warning, lockout countdown and the recovery-code path (F28, D21, D22). */
@Composable
fun PinDialog(onDismiss: () -> Unit, onSuccess: () -> Unit, onRecovered: () -> Unit, title: String? = null) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var blockedMs by remember { mutableStateOf(0L) }
    var recovery by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    val wrongText = stringResource(R.string.pin_wrong)
    val warnText = stringResource(R.string.pin_wrong_warning)
    val wrongCode = stringResource(R.string.pin_recovery_wrong)

    LaunchedEffect(blockedMs > 0) {
        while (blockedMs > 0) {
            delay(1000); blockedMs = (blockedMs - 1000).coerceAtLeast(0)
        }
    }

    fun handle(r: LockManager.Result, isRecovery: Boolean) {
        when (r) {
            LockManager.Result.Ok -> if (isRecovery) onRecovered() else onSuccess()
            LockManager.Result.NoPin -> onSuccess()
            is LockManager.Result.Blocked -> { blockedMs = r.remainingMs; error = null; pin = "" }
            is LockManager.Result.Wrong -> {
                error = if (isRecovery) wrongCode else if (r.warn) warnText else wrongText
                pin = ""
            }
        }
    }

    RedPinFrame(
        onDismissRequest = onDismiss,
        title = { Text(if (recovery) stringResource(R.string.pin_recovery_title) else title ?: stringResource(R.string.pin_enter_title)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (blockedMs > 0) {
                    Text(stringResource(R.string.pin_blocked, (blockedMs + 999) / 1000), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
                if (recovery) {
                    Text(stringResource(R.string.pin_recovery_help))
                    OutlinedTextField(code, { code = it.take(12) }, singleLine = true, label = { Text(stringResource(R.string.pin_recovery_code)) })
                } else {
                    PinDots(pin.length)
                    PinPad(
                        enabled = blockedMs == 0L,
                        onDigit = { d ->
                            if (pin.length < 8) pin += d
                            error = null
                        },
                        onBackspace = { pin = pin.dropLast(1) },
                    )
                }
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                if (!recovery) TextButton(onClick = { recovery = true; error = null }) { Text(stringResource(R.string.pin_forgot)) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = blockedMs == 0L && (if (recovery) code.length >= 8 else pin.length >= 4),
                onClick = {
                    scope.launch {
                        if (recovery) handle(container.lock.verifyRecovery(code), true)
                        else handle(container.lock.verify(pin), false)
                    }
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Set a new PIN: enter, confirm, then show the one-time recovery code (F28, D22). */
@Composable
fun SetPinDialog(onDismiss: () -> Unit, onDone: () -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var recoveryCode by remember { mutableStateOf<String?>(null) }
    val mismatch = stringResource(R.string.pin_mismatch)
    val tooShort = stringResource(R.string.pin_too_short)

    if (recoveryCode != null) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.pin_recovery_show_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.pin_recovery_show_body))
                    Text(
                        recoveryCode!!.chunked(4).joinToString("-"),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            },
            confirmButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.pin_recovery_saved)) } },
        )
        return
    }

    RedPinFrame(
        onDismissRequest = onDismiss,
        title = { Text(if (first == null) stringResource(R.string.pin_new_title) else stringResource(R.string.pin_confirm_title)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.pin_rules), style = MaterialTheme.typography.bodySmall)
                PinDots(pin.length)
                PinPad(onDigit = { if (pin.length < 8) pin += it; error = null }, onBackspace = { pin = pin.dropLast(1) })
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!PinHasher.isValidPin(pin)) { error = tooShort; return@TextButton }
                val f = first
                if (f == null) { first = pin; pin = "" }
                else if (f != pin) { error = mismatch; first = null; pin = "" }
                else scope.launch { recoveryCode = container.lock.setPin(pin) }
            }) { Text(stringResource(R.string.next)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
