package com.snapsi.booth.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.snapsi.booth.BuildConfig
import com.snapsi.booth.R
import com.snapsi.booth.data.repo.DataManager
import com.snapsi.booth.data.repo.EventBundleIO
import com.snapsi.booth.ui.components.Exporter
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.pin.LocalStaffGate
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Settings → About (F36): device, app, language, storage, exports/imports, deletions, reset. */
@Composable
fun AboutTab(onAfterReset: () -> Unit, onEvents: () -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val gate = LocalStaffGate.current
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    var refresh by remember { mutableIntStateOf(0) }
    val usage by produceState<List<DataManager.EventUsage>?>(null, refresh) { value = container.data.usage() }
    val assetBytes by produceState(0L, refresh) { value = container.data.assetBytes() }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var exportFor by remember { mutableStateOf<String?>(null) }
    var deleteMediaFor by remember { mutableStateOf<DataManager.EventUsage?>(null) }
    var resetStep by remember { mutableIntStateOf(0) }
    var importPeek by remember { mutableStateOf<EventBundleIO.Peek.Ready?>(null) }
    var licences by remember { mutableStateOf(false) }
    val exportTitle = stringResource(R.string.export)
    val doneText = stringResource(R.string.done_ok)
    val resources = LocalResources.current
    val d = device ?: return

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            when (val p = container.bundles.peek(context.contentResolver, uri)) {
                is EventBundleIO.Peek.Ready -> if (p.exists) importPeek = p else { container.bundles.commit(p, asCopy = false); message = doneText; refresh++ }
                is EventBundleIO.Peek.Invalid -> message = p.reasons.joinToString("\n")
            }
            busy = false
        }
    }

    FormColumn {
        SectionCard(stringResource(R.string.about_device)) {
            var name by remember(d.deviceName) { mutableStateOf(d.deviceName) }
            OutlinedTextField(name, { v -> name = v.take(40); if (v.isNotBlank()) scope.launch { container.settings.setDeviceName(v.trim().take(40)) } },
                label = { Text(stringResource(R.string.about_device_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.about_device_id, d.deviceId), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("device id", d.deviceId))
                }) { Text(stringResource(R.string.copy)) }
            }
            Text("${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", style = MaterialTheme.typography.bodySmall)
        }

        SectionCard(stringResource(R.string.about_app)) {
            Text("Snapsi ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            Text(stringResource(R.string.about_built, DateFormat.getDateTimeInstance().format(Date(BuildConfig.BUILD_TIME))), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { licences = true }) { Text(stringResource(R.string.about_licences)) }
            Text(stringResource(R.string.about_support), style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            Text(stringResource(R.string.about_language))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                FilterChip(current.isEmpty(), { setLanguage(container, scope, "") }, label = { Text(stringResource(R.string.lang_system)) })
                FilterChip(current.startsWith("en"), { setLanguage(container, scope, "en") }, label = { Text("English") })
                FilterChip(current.startsWith("in") || current.startsWith("id"), { setLanguage(container, scope, "in") }, label = { Text("Bahasa Indonesia") })
            }
            SwitchRow(stringResource(R.string.about_autostart), d.autoStart, { scope.launch { container.settings.setAutoStart(it) } }, help = stringResource(R.string.about_autostart_help))
        }

        // 1.1.0 in-app updater (GitHub Releases).
        UpdateSection()

        SectionCard(stringResource(R.string.about_storage)) {
            Text(stringResource(R.string.about_free, Formatter.formatShortFileSize(context, container.files.freeBytes())))
            Text(stringResource(R.string.about_assets, Formatter.formatShortFileSize(context, assetBytes)), style = MaterialTheme.typography.bodySmall)
            val list = usage
            if (list == null) CircularProgressIndicator() else list.forEach { u ->
                HorizontalDivider()
                Text(u.name, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.about_event_usage, Formatter.formatShortFileSize(context, u.mediaBytes), u.sessions, u.pendingPrints, u.pendingPayments), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { exportFor = u.eventId }) { Text(stringResource(R.string.about_export_event)) }
                    TextButton(onClick = { gate.request(force = true) { deleteMediaFor = u } }) { Text(stringResource(R.string.about_delete_media)) }
                }
            }
        }

        SectionCard(stringResource(R.string.about_actions)) {
            if (busy) CircularProgressIndicator()
            OutlinedButton(onClick = {
                scope.launch { busy = true; val f = container.data.exportDiagnostics(); busy = false; Exporter.share(context, f, "application/zip", exportTitle) }
            }) { Text(stringResource(R.string.about_export_diag)) }
            OutlinedButton(onClick = { importer.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) { Text(stringResource(R.string.about_import_event)) }
            OutlinedButton(onClick = { onEvents() }) { Text(stringResource(R.string.events_title)) }
            OutlinedButton(onClick = {
                scope.launch { val n = container.printQueue.clearQueue(); message = resources.getString(R.string.about_queue_cleared, n) }
            }) { Text(stringResource(R.string.about_clear_queue)) }
            Button(onClick = { resetStep = 1 }, colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                Text(stringResource(R.string.about_reset))
            }
        }
    }

    exportFor?.let { id ->
        var withRecords by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { exportFor = null },
            title = { Text(stringResource(R.string.about_export_event)) },
            text = {
                Column {
                    Text(stringResource(R.string.about_export_event_help))
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(withRecords, { withRecords = it }); Text(stringResource(R.string.about_include_records)) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    exportFor = null
                    scope.launch {
                        busy = true
                        val f = container.bundles.export(id, withRecords, File(container.files.exports, "event.boothevent"))
                        if (withRecords) container.settings.setLastExport(System.currentTimeMillis())
                        busy = false
                        Exporter.share(context, f, "application/zip", exportTitle)
                    }
                }) { Text(stringResource(R.string.export)) }
            },
            dismissButton = { TextButton(onClick = { exportFor = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    deleteMediaFor?.let { u ->
        AlertDialog(
            onDismissRequest = { deleteMediaFor = null },
            title = { Text(stringResource(R.string.about_delete_media)) },
            text = { Text(stringResource(R.string.about_delete_media_body, u.name, u.sessions, Formatter.formatShortFileSize(context, u.mediaBytes))) },
            confirmButton = {
                Button(onClick = { deleteMediaFor = null; scope.launch { container.data.deleteEventMedia(u.eventId); refresh++ } }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleteMediaFor = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    importPeek?.let { p ->
        AlertDialog(
            onDismissRequest = { importPeek = null; p.dir.deleteRecursively() },
            title = { Text(stringResource(R.string.about_import_exists_title)) },
            text = { Text(stringResource(R.string.about_import_exists_body, p.manifest.event.name)) },
            confirmButton = {
                Button(onClick = { importPeek = null; scope.launch { container.bundles.commit(p, asCopy = false); message = doneText; refresh++ } }) { Text(stringResource(R.string.about_import_replace)) }
            },
            dismissButton = {
                TextButton(onClick = { importPeek = null; scope.launch { container.bundles.commit(p, asCopy = true); message = doneText; refresh++ } }) { Text(stringResource(R.string.about_import_copy)) }
            },
        )
    }
    if (resetStep == 1) {
        val unsynced by produceState(0) { value = container.data.unexportedCount(container.settings.current().lastExportAt) }
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            title = { Text(stringResource(R.string.about_reset_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.about_reset_list))
                    if (unsynced > 0) Text(stringResource(R.string.about_reset_unsynced, unsynced), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { Button(onClick = { resetStep = 0; gate.request(force = true) { resetStep = 2 } }) { Text(stringResource(R.string.next)) } },
            dismissButton = { TextButton(onClick = { resetStep = 0 }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (resetStep == 2) {
        LaunchedEffect(Unit) {
            container.resetAppData()
            resetStep = 0
            onAfterReset()
        }
        AlertDialog(onDismissRequest = {}, text = { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(); Text(stringResource(R.string.about_resetting), Modifier.padding(start = 16.dp)) } }, confirmButton = {})
    }
    if (licences) {
        AlertDialog(
            onDismissRequest = { licences = false },
            title = { Text(stringResource(R.string.about_licences)) },
            text = { Text(LICENCES, style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton(onClick = { licences = false }) { Text(stringResource(R.string.close)) } },
        )
    }
    message?.let { m -> AlertDialog(onDismissRequest = { message = null }, text = { Text(m) }, confirmButton = { TextButton(onClick = { message = null }) { Text(stringResource(R.string.ok)) } }) }
}

fun setLanguage(container: com.snapsi.booth.AppContainer, scope: kotlinx.coroutines.CoroutineScope, tag: String) {
    scope.launch { container.settings.setLanguage(tag) }
    AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
}

private const val LICENCES = """Snapsi uses these open-source components:

• AndroidX (Jetpack Compose, CameraX, Room, DataStore, Navigation, Lifecycle, AppCompat, Core) — Apache License 2.0
• Kotlin, kotlinx.coroutines, kotlinx.serialization — Apache License 2.0
• ZXing core (QR encoding and decoding) — Apache License 2.0
• Material Icons — Apache License 2.0

Full licence text: https://www.apache.org/licenses/LICENSE-2.0"""
