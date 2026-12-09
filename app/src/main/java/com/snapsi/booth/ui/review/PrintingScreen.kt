package com.snapsi.booth.ui.review

import androidx.compose.foundation.layout.Box

import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.print.PrintPhase
import com.snapsi.booth.core.print.PrintPhaseRules
import com.snapsi.booth.printing.PrintQueue
import com.snapsi.booth.ui.components.KioskWindow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.components.rememberGuestCountdown
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.pin.LocalStaffGate
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Printing screen (Round A): progress of the session's newest print and clear guest messages for paper out
 * and printer-not-connected ("please call staff"). Staff fix it behind the PIN (retry / cancel). The guest
 * can always continue to the QR screen; the print queue keeps working in the background (F19).
 */
@Composable
fun PrintingScreen(nav: NavHostController, sessionId: String) {
    val container = appContainer()
    val gate = LocalStaffGate.current
    val scope = rememberCoroutineScope()
    val dims = BoothTheme.dims
    KioskWindow(keepOn = true, hideBars = true)
    val records by remember(sessionId) { container.records.observeSessionPrints(sessionId) }.collectAsState(initial = emptyList())
    val printer by container.printQueue.status.collectAsState()
    val newest = records.firstOrNull()
    val phase = PrintPhaseRules.phase(newest?.status, newest?.lastError ?: printer.lastError?.name, printer.paperOut)
    var staffOpen by remember { mutableStateOf(false) }
    var left by remember { mutableStateOf(false) }
    val d = rememberSessionData(sessionId, 0) { nav.navigate(Routes.WELCOME) }

    fun next() {
        if (left) return
        left = true
        nav.navigate(Routes.sharing(sessionId)) { popUpTo(Routes.WELCOME) }
    }

    // Phone polish: while the strip prints, get the download link and encode both QR codes off the main thread,
    // so the QR screen shows them on its first frame (the token is the same one the QR screen uses).
    LaunchedEffect(d?.event?.id) {
        val e = d?.event ?: return@LaunchedEffect
        if (!e.config.sharing.offlineQr) return@LaunchedEffect
        runCatching {
            container.share.linkFor(e.id, sessionId, e.config.sharing.offlineLinkHours)?.let { com.snapsi.booth.ui.components.QrCache.prewarm(it) }
            container.wifiConfig()?.takeIf { it.isUsable }?.let { com.snapsi.booth.ui.components.QrCache.prewarm(com.snapsi.booth.core.qr.WifiQr.payload(it)) }
        }
    }
    LaunchedEffect(phase) {
        if (phase == PrintPhase.DONE) { delay(2500); next() }
        if (phase == PrintPhase.CANCELLED) next()
    }
    // While a problem waits for staff, move on after a while so the booth doesn't stay stuck here.
    val stuckTimeout = (d?.event?.config?.sharing?.timeoutSec ?: 21) * 4000L
    rememberGuestCountdown(stuckTimeout, paused = !PrintPhaseRules.needsStaff(phase) || staffOpen) { next() }

    PrintingContent(
        phase = phase,
        progress = newest?.progress ?: 0f,
        onStaffFix = { gate.request(force = true) { staffOpen = true } },
        onContinue = { next() },
    )

    if (staffOpen && newest != null && newest.lastError == PrintQueue.ROLL_EMPTY) {
        com.snapsi.booth.ui.settings.RollEmptyDialog(
            onDismiss = { staffOpen = false },
            onCancelPrint = { scope.launch { container.printQueue.cancel(newest.id) } },
        )
    } else if (staffOpen && newest != null) {
        AlertDialog(
            onDismissRequest = { staffOpen = false },
            title = { Text(stringResource(R.string.print_problem_title)) },
            text = { Text(printer.lastError?.let { stringResource(PrintQueue.messageFor(it)) } ?: (newest.lastError ?: "")) },
            confirmButton = { Button(onClick = { staffOpen = false; scope.launch { container.printQueue.retry(newest.id) } }) { Text(stringResource(R.string.retry)) } },
            dismissButton = { TextButton(onClick = { staffOpen = false; scope.launch { container.printQueue.cancel(newest.id) } }) { Text(stringResource(R.string.print_cancel_job)) } },
        )
    }
}

/** Stateless printing screen (V1 mockup 07): logo, printer-with-strip illustration, message, striped progress. */
@Composable
fun PrintingContent(phase: PrintPhase, progress: Float, onStaffFix: () -> Unit, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val c = BoothTheme.colors
    val needsStaff = PrintPhaseRules.needsStaff(phase)
    com.snapsi.booth.ui.components.GuestScaffold(modifier) {
        com.snapsi.booth.ui.components.SnapsiLogo(Modifier.widthIn(max = 200.dp))
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(R.drawable.illus_printer_strip), null,
            Modifier.size(if (BoothTheme.dims.isTablet) 320.dp else 220.dp),
        )
        com.snapsi.booth.ui.components.GuestTitle(
            stringResource(
                when (phase) {
                    PrintPhase.WAITING, PrintPhase.PRINTING -> R.string.v1_printing_title
                    PrintPhase.DONE -> R.string.printing_done
                    PrintPhase.PAPER_OUT -> R.string.printing_paper_out
                    PrintPhase.NOT_CONNECTED -> R.string.printing_not_connected
                    PrintPhase.FAILED -> R.string.printing_failed
                    PrintPhase.CANCELLED -> R.string.printing_cancelled
                },
            ),
        )
        com.snapsi.booth.ui.components.GuestSubtitle(
            stringResource(if (needsStaff) R.string.printing_call_staff else R.string.v1_printing_sub),
        )
        if (phase == PrintPhase.WAITING || phase == PrintPhase.PRINTING) {
            StripedProgress(if (phase == PrintPhase.PRINTING) progress else 0.08f, Modifier.widthIn(max = 520.dp).fillMaxWidth())
            Text(
                if (phase == PrintPhase.PRINTING) "${(progress * 100).toInt()} %" else stringResource(R.string.v1_printing_preparing),
                style = BoothTheme.type.guestBody, color = c.onGuestMuted,
            )
        }
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(com.snapsi.booth.ui.theme.BoothSpace.xs)) {
            if (needsStaff) com.snapsi.booth.ui.components.PillButton(stringResource(R.string.printing_staff_fix), onStaffFix, Modifier.fillMaxWidth())
            if (phase != PrintPhase.DONE) com.snapsi.booth.ui.components.PillButton(
                stringResource(R.string.printing_continue), onContinue, Modifier.fillMaxWidth(), kind = com.snapsi.booth.ui.components.PillKind.OutlineOnRed,
            )
        }
    }
}

/** White striped progress bar with a camera "thumb" riding on its end. */
@Composable
private fun StripedProgress(fraction: Float, modifier: Modifier = Modifier) {
    val c = BoothTheme.colors
    Box(modifier.height(40.dp), contentAlignment = Alignment.CenterStart) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(20.dp).clip(BoothTheme.shapes.pill)) {
            drawRect(c.guestGlass)
            val w = size.width * fraction.coerceIn(0f, 1f)
            drawRect(c.onGuest, size = androidx.compose.ui.geometry.Size(w, size.height))
            val step = size.height
            var x = -size.height
            while (x < w) {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(x, size.height); lineTo(x + step / 2, size.height); lineTo(x + step / 2 + size.height, 0f); lineTo(x + size.height, 0f); close()
                }
                drawPath(p, c.problemSoft)
                x += step * 1.5f
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val pos = (maxWidth - 40.dp) * fraction.coerceIn(0f, 1f)
            Box(
                Modifier.padding(start = pos).size(40.dp).clip(BoothTheme.shapes.round).background(c.guestCard),
                contentAlignment = Alignment.Center,
            ) { Icon(androidx.compose.material.icons.Icons.Rounded.PhotoCamera, null, tint = c.onGuestCard, modifier = Modifier.size(22.dp)) }
        }
    }
}
