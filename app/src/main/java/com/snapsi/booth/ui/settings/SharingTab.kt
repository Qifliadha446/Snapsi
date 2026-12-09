package com.snapsi.booth.ui.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.core.qr.WifiConfig
import com.snapsi.booth.core.qr.WifiQr
import com.snapsi.booth.core.qr.WifiSecurity
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.QrImage
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import kotlinx.coroutines.launch

/** Settings → Sharing & Wi-Fi (F18): booth Wi-Fi details for the join QR, server status, test QR. */
@Composable
fun SharingTab() {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val server by container.share.state.collectAsState()
    var loaded by remember { mutableStateOf(false) }
    var ssid by remember { mutableStateOf("") }
    var security by remember { mutableStateOf(WifiSecurity.WPA) }
    var password by remember { mutableStateOf("") }
    var hidden by remember { mutableStateOf(false) }
    var showPw by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var ssidMsg by remember { mutableStateOf<String?>(null) }
    var testUrl by remember { mutableStateOf<String?>(null) }
    var testError by remember { mutableStateOf(false) }
    val noSsid = stringResource(R.string.wifi_ssid_unavailable)

    LaunchedEffect(Unit) {
        container.wifiConfig()?.let { w -> ssid = w.ssid; security = w.security; password = w.password; hidden = w.hidden }
        loaded = true
    }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val name = if (granted) container.share.network.currentSsid() else null
        if (name != null) { ssid = name; saved = false } else ssidMsg = noSsid
    }
    if (!loaded) return

    FormColumn {
        SectionCard(stringResource(R.string.wifi_section)) {
            Text(stringResource(R.string.wifi_help), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(ssid, { ssid = it.take(32); saved = false }, label = { Text(stringResource(R.string.wifi_ssid)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = {
                ssidMsg = null
                val name = container.share.network.currentSsid()
                if (name != null) { ssid = name; saved = false } else locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }) { Text(stringResource(R.string.wifi_use_current)) }
            ssidMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Text(stringResource(R.string.wifi_security))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(security == WifiSecurity.NONE, { security = WifiSecurity.NONE; saved = false }, label = { Text(stringResource(R.string.wifi_open)) })
                FilterChip(security == WifiSecurity.WEP, { security = WifiSecurity.WEP; saved = false }, label = { Text("WEP") })
                FilterChip(security == WifiSecurity.WPA, { security = WifiSecurity.WPA; saved = false }, label = { Text("WPA/WPA2/WPA3") })
            }
            if (security != WifiSecurity.NONE) {
                OutlinedTextField(
                    password, { password = it.take(63); saved = false },
                    label = { Text(stringResource(R.string.wifi_password)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = { IconButton(onClick = { showPw = !showPw }) { Icon(if (showPw) Icons.Default.VisibilityOff else Icons.Default.Visibility, null) } },
                )
            }
            SwitchRow(stringResource(R.string.wifi_hidden), hidden, { hidden = it; saved = false })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    scope.launch {
                        val sealed = if (security == WifiSecurity.NONE || password.isEmpty()) null else container.secrets.encrypt(password)
                        container.settings.setWifi(ssid.trim(), security, sealed, hidden)
                        saved = true
                    }
                }) { Text(stringResource(R.string.save)) }
                if (saved) Text(stringResource(R.string.saved), modifier = Modifier.align(androidx.compose.ui.Alignment.CenterVertically))
            }
            val cfg = WifiConfig(ssid.trim(), security, password, hidden)
            if (cfg.isUsable) {
                Text(stringResource(R.string.wifi_qr_preview), style = MaterialTheme.typography.labelLarge)
                QrImage(WifiQr.payload(cfg), 180.dp)
            } else {
                Text(stringResource(R.string.wifi_incomplete), style = MaterialTheme.typography.bodySmall)
            }
        }

        SectionCard(stringResource(R.string.server_section)) {
            Text(
                if (server.running) stringResource(R.string.server_running, container.share.network.localIpv4() ?: "-", server.port)
                else stringResource(R.string.server_stopped),
            )
            server.error?.let { Text(stringResource(R.string.share_server_failed) + " ($it)", color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    scope.launch {
                        val url = container.share.testLink()
                        if (url == null) testError = true else testUrl = url
                    }
                }) { Text(stringResource(R.string.server_test_qr)) }
                if (server.running) OutlinedButton(onClick = { container.share.stop() }) { Text(stringResource(R.string.server_stop)) }
            }
            Text(stringResource(R.string.server_help), style = MaterialTheme.typography.bodySmall)
        }
    }

    testUrl?.let { url ->
        AlertDialog(
            onDismissRequest = { testUrl = null },
            title = { Text(stringResource(R.string.server_test_qr)) },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text(stringResource(R.string.server_test_help))
                    QrImage(url, 260.dp)
                    Text(url, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { testUrl = null }) { Text(stringResource(R.string.close)) } },
        )
    }
    if (testError) {
        AlertDialog(
            onDismissRequest = { testError = false },
            title = { Text(stringResource(R.string.server_test_qr)) },
            text = { Text(stringResource(R.string.share_no_network)) },
            confirmButton = { TextButton(onClick = { testError = false }) { Text(stringResource(R.string.ok)) } },
        )
    }
}
