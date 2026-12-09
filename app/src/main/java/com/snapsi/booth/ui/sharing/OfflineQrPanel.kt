package com.snapsi.booth.ui.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.core.qr.WifiConfig
import com.snapsi.booth.core.qr.WifiQr
import com.snapsi.booth.core.qr.WifiSecurity
import com.snapsi.booth.data.db.MediaEntity
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.components.QrImage
import com.snapsi.booth.ui.components.appContainer

private sealed interface LinkState {
    data object Loading : LinkState
    data class Ready(val url: String, val wifi: WifiConfig?) : LinkState
    data object NoNetwork : LinkState
    data object ServerFailed : LinkState
}

/** Offline QR (F18): Wi-Fi join QR + photo QR + Wi-Fi name/password as text. */
@Composable
fun OfflineQrPanel(event: Event, sessionId: String, media: List<MediaEntity>, modifier: Modifier = Modifier) {
    val container = appContainer()
    val state by produceState<LinkState>(LinkState.Loading, sessionId) {
        val share = container.share
        if (share.network.localIpv4() == null) { value = LinkState.NoNetwork; return@produceState }
        val url = share.linkFor(event.id, sessionId, event.config.sharing.offlineLinkHours)
        if (url == null) { value = LinkState.ServerFailed; return@produceState }
        container.records.ensureOfflineQrRecord(event.id, sessionId, media.map { it.id })
        val wifi = container.wifiConfig()?.takeIf { it.isUsable }
        // Encode both codes off the main thread before showing them (usually already cached by the printing screen).
        com.snapsi.booth.ui.components.QrCache.prewarm(url)
        wifi?.let { com.snapsi.booth.ui.components.QrCache.prewarm(WifiQr.payload(it)) }
        value = LinkState.Ready(url, wifi)
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        when (val s = state) {
            LinkState.Loading -> CircularProgressIndicator()
            LinkState.NoNetwork -> Text(stringResource(R.string.share_no_network), textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
            LinkState.ServerFailed -> Text(stringResource(R.string.share_server_failed), textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
            is LinkState.Ready -> QrPairContent(s.url, s.wifi)
        }
    }
}

/**
 * V1: the two white QR cards ("1. sambung ke wifi booth", "2. buka fotomu"); stateless for screenshots.
 * Phone polish: never scrolls. Side by side when both cards fit with a QR of at least [MIN_QR]; otherwise stacked,
 * each card a row (text left, QR right). The QR size follows the available width and height.
 */
@Composable
fun QrPairContent(url: String, wifi: WifiConfig?, modifier: Modifier = Modifier) {
    val c = com.snapsi.booth.ui.theme.BoothTheme.colors
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val gap = 16.dp
        val cardChrome = 32.dp + 16.dp  // card padding + QR white border
        val boundedH = constraints.hasBoundedHeight
        val h = if (boundedH) maxHeight else 2000.dp
        val wifiSub = wifi?.let { w ->
            stringResource(R.string.share_wifi_name, w.ssid) +
                if (w.security != WifiSecurity.NONE) "  •  " + stringResource(R.string.share_wifi_password, w.password) else ""
        }
        val sideBySideQr = minOf((maxWidth - gap) / 2 - cardChrome, h - 150.dp, 300.dp)
        when {
            wifi == null -> {
                val qr = minOf(maxWidth - 64.dp, h - 170.dp, 360.dp).coerceAtLeast(MIN_QR)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    com.snapsi.booth.ui.components.QrCard(stringResource(R.string.v1_qr_step_photo), stringResource(R.string.v1_qr_step_photo_sub)) { QrImage(url, qr) }
                    Text(stringResource(R.string.share_same_wifi), textAlign = TextAlign.Center, style = com.snapsi.booth.ui.theme.BoothTheme.type.guestBody, color = c.onGuest)
                }
            }
            sideBySideQr >= MIN_QR + 40.dp -> Row(horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                com.snapsi.booth.ui.components.QrCard("1. " + stringResource(R.string.v1_qr_step_wifi), wifiSub, Modifier.weight(1f, fill = false)) {
                    QrImage(WifiQr.payload(wifi), sideBySideQr)
                }
                com.snapsi.booth.ui.components.QrCard("2. " + stringResource(R.string.v1_qr_step_photo), stringResource(R.string.v1_qr_step_photo_sub), Modifier.weight(1f, fill = false)) {
                    QrImage(url, sideBySideQr)
                }
            }
            else -> {
                // Stacked: each card is a row, the QR takes ~45 % of the width and half the height.
                val qr = minOf(maxWidth * 0.45f, (h - gap) / 2 - cardChrome, 240.dp).coerceAtLeast(MIN_QR)
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    com.snapsi.booth.ui.components.QrCard("1. " + stringResource(R.string.v1_qr_step_wifi), wifiSub, Modifier.fillMaxWidth(), horizontal = true) {
                        QrImage(WifiQr.payload(wifi), qr)
                    }
                    com.snapsi.booth.ui.components.QrCard("2. " + stringResource(R.string.v1_qr_step_photo), stringResource(R.string.v1_qr_step_photo_sub), Modifier.fillMaxWidth(), horizontal = true) {
                        QrImage(url, qr)
                    }
                }
            }
        }
    }
}

/** Smallest QR the panel draws (phones held ~40 cm away still scan ~120 dp codes). */
private val MIN_QR = 120.dp

@Composable
private fun QrCard(title: String, payload: String, size: androidx.compose.ui.unit.Dp, footer: @Composable () -> Unit) {
    Card {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            QrImage(payload, size)
            footer()
        }
    }
}
