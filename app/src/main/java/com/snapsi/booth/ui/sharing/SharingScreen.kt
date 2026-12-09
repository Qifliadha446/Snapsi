package com.snapsi.booth.ui.sharing

import androidx.compose.material.icons.rounded.Timer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.snapsi.booth.ui.components.AnimatedMedia
import com.snapsi.booth.ui.components.KioskWindow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.components.rememberGuestCountdown
import com.snapsi.booth.ui.components.resetsOnTouch
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.review.MediaPreview
import com.snapsi.booth.ui.review.rememberSessionData
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.launch

/**
 * Sharing screen (F13/F18, Round A flow): photo QR + Wi-Fi QR with short steps and a countdown back to the
 * start. Print and retake live on the review screen now. Without offline QR it shows the photo and a thank-you.
 */
@Composable
fun SharingScreen(nav: NavHostController, sessionId: String) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val dims = BoothTheme.dims
    KioskWindow(keepOn = true, hideBars = true)
    val d = rememberSessionData(sessionId, 0) { nav.resetTo(Routes.WELCOME) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val cfg = d.event.config.sharing
    // Round C step 7: the QR screen stays for the flow setting (default 30 s), then "Play again?".
    val timeoutMs = d.event.config.flow.qrScreenSec * 1000L
    val playAgain = { nav.navigate(Routes.playAgain(sessionId)) { popUpTo(Routes.WELCOME) } }
    val countdown = rememberGuestCountdown(timeoutMs, paused = confirmDelete) { playAgain() }

    DownloadQrContent(
        title = cfg.title.ifBlank { stringResource(if (cfg.offlineQr) R.string.v1_qr_title else R.string.share_thanks) },
        secondsLeft = { countdown.secondsLeft },
        offline = cfg.offlineQr,
        onDone = { playAgain() },
        onDelete = { confirmDelete = true },
        modifier = Modifier.resetsOnTouch(countdown),
    ) {
        if (cfg.offlineQr) OfflineQrPanel(d.event, sessionId, d.media, Modifier.fillMaxWidth())
        else if (d.isPhoto) MediaPreview(d.composite) else AnimatedMedia(d.animation?.path, d.animation?.thumbPath, Modifier.fillMaxSize())
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.share_delete_title)) },
            text = { Text(stringResource(R.string.share_delete_body)) },
            confirmButton = {
                Button(onClick = {
                    confirmDelete = false
                    scope.launch {
                        container.sessions.discard(sessionId)
                        nav.resetTo(Routes.WELCOME)
                    }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false; countdown.reset() }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Stateless download-QR screen (V1 mockup 08): title, hint, [body] (QR cards or the photo), countdown pill. */
@Composable
fun DownloadQrContent(
    title: String,
    secondsLeft: () -> Int,
    offline: Boolean,
    onDone: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    body: @Composable () -> Unit,
) {
    val c = com.snapsi.booth.ui.theme.BoothTheme.colors
    val space = com.snapsi.booth.ui.theme.BoothSpace
    com.snapsi.booth.ui.components.GuestScaffold(modifier, contentAlignment = Arrangement.spacedBy(space.s, Alignment.CenterVertically)) {
        com.snapsi.booth.ui.components.GuestTitle(title)
        if (offline) com.snapsi.booth.ui.components.GuestSubtitle(stringResource(R.string.v1_qr_sub))
        // Not weighted: the QR panel sizes itself from the width; GuestScaffold scales the screen if it's too tall.
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { body() }
        if (offline) {
            Text(
                stringResource(R.string.v1_qr_print_shop), style = com.snapsi.booth.ui.theme.BoothTheme.type.guestBody, color = c.onGuest, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().background(c.guestGlass, com.snapsi.booth.ui.theme.BoothTheme.shapes.cardSmall).padding(space.s),
            )
        }
        QrCountdownPill(secondsLeft)
        com.snapsi.booth.ui.components.PillButton(stringResource(R.string.v1_qr_done), onDone, Modifier.widthIn(max = 560.dp).fillMaxWidth())
        TextButton(onClick = onDelete) { Text(stringResource(R.string.share_delete), color = c.onGuestMuted) }
    }
}

/** "lanjut dalam N detik": reads the seconds in its own scope (one small recomposition per second). */
@Composable
private fun QrCountdownPill(secondsLeft: () -> Int) {
    val c = com.snapsi.booth.ui.theme.BoothTheme.colors
    val space = com.snapsi.booth.ui.theme.BoothSpace
    Row(
        Modifier.background(c.guestCard, com.snapsi.booth.ui.theme.BoothTheme.shapes.pill).padding(horizontal = space.s, vertical = space.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(space.xs),
    ) {
        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Timer, null, tint = c.onGuestCard)
        Text(stringResource(R.string.v1_qr_back_in, secondsLeft()), style = com.snapsi.booth.ui.theme.BoothTheme.type.guestLabel, color = c.onGuestCard)
    }
}
