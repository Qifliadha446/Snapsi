package com.snapsi.booth.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snapsi.booth.BuildConfig
import com.snapsi.booth.R
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.pin.LocalStaffGate
import com.snapsi.booth.update.InstallBlocker
import com.snapsi.booth.update.UpdateError
import com.snapsi.booth.update.UpdateRules
import com.snapsi.booth.update.UpdateState
import com.snapsi.booth.update.pendingInfo
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/**
 * Settings → About → "Update aplikasi" (1.1.0): version, last check, status, release notes, "Cek update" and
 * "Update sekarang" (staff PIN, install rules, one-time "Install unknown apps" step), and the two switches.
 */
@Composable
fun UpdateSection() {
    val container = appContainer()
    val context = LocalContext.current
    val gate = LocalStaffGate.current
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    val state by container.updates.state.collectAsState()
    val language = LocalConfiguration.current.locales[0].language
    var blockers by remember { mutableStateOf<List<InstallBlocker>?>(null) }
    var askUnknown by remember { mutableStateOf(false) }
    var waitingForPermission by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var installWhenReady by remember { mutableStateOf(false) }
    val d = device ?: return

    /** Rules first (guest session, booth, kiosk, battery, prints), then Android's install permission, then install. */
    fun startInstall() {
        scope.launch {
            val b = container.updates.installBlockers()
            if (b.isNotEmpty()) { blockers = b; return@launch }
            if (!container.updates.canInstall()) { askUnknown = true; return@launch }
            container.updates.install()
        }
    }

    // Back from Android's "Install unknown apps" screen: continue by itself once it is allowed.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME && waitingForPermission && container.updates.canInstall()) {
                waitingForPermission = false
                startInstall()
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    // "Update sekarang" before the download finished: install as soon as it is verified.
    LaunchedEffect(state) {
        if (installWhenReady && state is UpdateState.Ready) { installWhenReady = false; startInstall() }
        if (state is UpdateState.Failed) installWhenReady = false
    }

    SectionCard(stringResource(R.string.u11_section)) {
        Text(stringResource(R.string.u11_current, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE))
        Text(
            if (d.updateLastCheckAt > 0) stringResource(R.string.u11_last_checked, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(d.updateLastCheckAt)))
            else stringResource(R.string.u11_never_checked),
            style = MaterialTheme.typography.bodySmall,
        )
        val s = state
        Text(
            when (s) {
                UpdateState.Idle -> stringResource(R.string.u11_status_idle)
                UpdateState.Checking -> stringResource(R.string.u11_status_checking)
                UpdateState.UpToDate -> stringResource(R.string.u11_status_uptodate)
                is UpdateState.Available -> stringResource(R.string.u11_status_available, s.info.versionName)
                is UpdateState.Downloading -> stringResource(R.string.u11_status_downloading, (s.progress * 100).toInt())
                is UpdateState.Ready -> stringResource(R.string.u11_status_ready, s.info.versionName)
                is UpdateState.Installing -> stringResource(R.string.u11_status_installing)
                is UpdateState.Failed -> stringResource(errorText(s.error)) + (s.detail?.let { " ($it)" } ?: "")
            },
            style = MaterialTheme.typography.titleSmall,
            color = if (s is UpdateState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        if (s is UpdateState.Downloading) LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
        s.pendingInfo?.let { info ->
            val notes = UpdateRules.notesFor(info, language)
            if (notes.isNotEmpty()) {
                Text(stringResource(R.string.u11_notes), style = MaterialTheme.typography.labelLarge)
                Text(notes, style = MaterialTheme.typography.bodyMedium)
            }
        }
        val busy = s is UpdateState.Checking || s is UpdateState.Downloading || s is UpdateState.Installing
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !busy, onClick = { scope.launch { container.updates.check(manual = true) } }) { Text(stringResource(R.string.u11_check)) }
            val info = s.pendingInfo
            if (info != null && s !is UpdateState.Installing) {
                Button(enabled = s !is UpdateState.Downloading || !installWhenReady, onClick = {
                    gate.request(force = true) {
                        when (s) {
                            is UpdateState.Ready -> confirm = true
                            is UpdateState.Failed -> if (s.file?.isFile == true) { container.updates.retry(); confirm = true } else { installWhenReady = true; container.updates.retry() }
                            is UpdateState.Downloading -> installWhenReady = true
                            else -> { installWhenReady = true; container.updates.startDownload(info) }
                        }
                    }
                }) { Text(stringResource(R.string.u11_update_now)) }
            }
            if (s is UpdateState.Failed && info != null) TextButton(onClick = { container.updates.retry() }) { Text(stringResource(R.string.u11_retry)) }
        }
        SwitchRow(stringResource(R.string.u11_auto_check), d.updateAutoCheck, { on -> scope.launch { container.settings.setUpdateAutoCheck(on) } }, help = stringResource(R.string.u11_auto_check_help))
        SwitchRow(stringResource(R.string.u11_auto_download), d.updateAutoDownload, { on -> scope.launch { container.settings.setUpdateAutoDownload(on) } }, help = stringResource(R.string.u11_auto_download_help))
        Text(stringResource(R.string.u11_verified_note), style = MaterialTheme.typography.bodySmall)
    }

    if (confirm) {
        val v = state.pendingInfo?.versionName.orEmpty()
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.u11_confirm_title, v)) },
            text = { Text(stringResource(R.string.u11_confirm_body)) },
            confirmButton = { Button(onClick = { confirm = false; startInstall() }) { Text(stringResource(R.string.u11_update_now)) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    blockers?.let { list ->
        AlertDialog(
            onDismissRequest = { blockers = null },
            title = { Text(stringResource(R.string.u11_blocked_title)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { list.forEach { Text("•  " + stringResource(blockerText(it))) } } },
            confirmButton = { TextButton(onClick = { blockers = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
    if (askUnknown) {
        AlertDialog(
            onDismissRequest = { askUnknown = false },
            title = { Text(stringResource(R.string.u11_unknown_title)) },
            text = { Text(stringResource(R.string.u11_unknown_body)) },
            confirmButton = {
                Button(onClick = {
                    askUnknown = false
                    waitingForPermission = true
                    scope.launch { container.settings.setUnknownSourcesExplained() }
                    runCatching { context.startActivity(container.updates.unknownSourcesIntent()) }
                }) { Text(stringResource(R.string.u11_unknown_open)) }
            },
            dismissButton = { TextButton(onClick = { askUnknown = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

fun blockerText(b: InstallBlocker): Int = when (b) {
    InstallBlocker.GUEST_SESSION -> R.string.u11_block_guest
    InstallBlocker.BOOTH_RUNNING -> R.string.u11_block_booth
    InstallBlocker.KIOSK_ACTIVE -> R.string.u11_block_kiosk
    InstallBlocker.BATTERY_LOW -> R.string.u11_block_battery
    InstallBlocker.PRINTING -> R.string.u11_block_printing
}

fun errorText(e: UpdateError): Int = when (e) {
    UpdateError.NO_INTERNET -> R.string.u11_err_no_internet
    UpdateError.FEED_NOT_FOUND -> R.string.u11_err_feed_not_found
    UpdateError.FEED_INVALID -> R.string.u11_err_feed_invalid
    UpdateError.DOWNLOAD_FAILED -> R.string.u11_err_download
    UpdateError.NO_SPACE -> R.string.u11_err_no_space
    UpdateError.MANUAL_INSTALL_NEEDED -> R.string.u11_err_manual
    UpdateError.SIZE_MISMATCH -> R.string.u11_err_size
    UpdateError.HASH_MISMATCH -> R.string.u11_err_hash
    UpdateError.NOT_AN_APK -> R.string.u11_err_not_apk
    UpdateError.WRONG_PACKAGE -> R.string.u11_err_package
    UpdateError.NOT_NEWER -> R.string.u11_err_not_newer
    UpdateError.WRONG_SIGNATURE -> R.string.u11_err_signature
    UpdateError.INSTALL_FAILED -> R.string.u11_err_install
    UpdateError.INSTALL_ABORTED -> R.string.u11_err_aborted
    UpdateError.INSTALL_BLOCKED -> R.string.u11_err_blocked
    UpdateError.INSTALL_CONFLICT -> R.string.u11_err_conflict
    UpdateError.INSTALL_INCOMPATIBLE -> R.string.u11_err_incompatible
    UpdateError.INSTALL_INVALID -> R.string.u11_err_invalid
    UpdateError.INSTALL_STORAGE -> R.string.u11_err_storage
}
