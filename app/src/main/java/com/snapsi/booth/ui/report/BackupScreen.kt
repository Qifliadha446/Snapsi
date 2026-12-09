package com.snapsi.booth.ui.report

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.core.backup.BackupCancelled
import com.snapsi.booth.core.backup.BackupZip
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.repo.BackupContents
import com.snapsi.booth.ui.components.Exporter
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.settings.exportCsv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FilterOutputStream
import java.io.OutputStream
import java.util.Locale

/** Counts bytes written, for the final zip size when writing to a picker Uri. */
private class CountingStream(out: OutputStream) : FilterOutputStream(out) {
    var count = 0L
    override fun write(b: Int) { out.write(b); count++ }
    override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len); count += len }
}

fun megabytes(bytes: Long): String = String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))

/**
 * End-of-event backup (Round D5): one zip with every photo, strip and record of the active event, saved through the
 * file picker (Files, USB drive, Google Drive) or the share sheet. Shows progress and size; can be cancelled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(nav: NavHostController) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var eventId by remember { mutableStateOf<String?>(null) }
    var contents by remember { mutableStateOf<BackupContents?>(null) }
    var running by remember { mutableStateOf(false) }
    var cancelled by remember { mutableStateOf(false) }
    var done by remember { mutableLongStateOf(0L) }
    var total by remember { mutableLongStateOf(0L) }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val doneText = stringResource(R.string.backup_done)
    val cancelledText = stringResource(R.string.backup_cancelled)
    val noSpace = stringResource(R.string.backup_no_space)

    LaunchedEffect(Unit) {
        val id = container.settings.current().activeEventId ?: return@LaunchedEffect
        eventId = id
        contents = runCatching { container.backups.contents(id) { exportCsv(container, id) } }
            .onFailure { AppLog.w("Backup", "Listing failed", it); error = it.message }.getOrNull()
    }

    /** Re-reads the contents (new photos may have arrived) and zips them into [open]'s stream. */
    fun startBackup(discard: () -> Unit = {}, open: suspend (String) -> Pair<OutputStream, () -> Unit>?) {
        val id = eventId ?: return
        cancelled = false
        result = null
        error = null
        done = 0
        running = true
        scope.launch {
            try {
                val c = container.backups.contents(id) { exportCsv(container, id) }
                contents = c
                total = c.totalBytes
                val name = BackupZip.fileName(c.eventName, System.currentTimeMillis())
                val (stream, after) = open(name) ?: return@launch
                val size = withContext(Dispatchers.IO) {
                    CountingStream(stream).use { out ->
                        BackupZip.write(c.entries, out, onProgress = { d, _ -> done = d }, cancelled = { cancelled })
                        out.count
                    }
                }
                result = String.format(doneText, name, megabytes(size))
                AppLog.i("Backup", "Backup written: ${c.entries.size} files, $size bytes")
                after()
            } catch (e: BackupCancelled) {
                // V1: never leave a half-written zip behind.
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { runCatching(discard) }
                result = cancelledText
            } catch (e: Throwable) {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { runCatching(discard) }
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLog.w("Backup", "Backup failed", e)
                error = e.message ?: e.javaClass.simpleName
            } finally {
                running = false
            }
        }
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        startBackup(discard = { deletePartial(context, uri) }) { _ ->
            val s = withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "w") } ?: error("Cannot open the chosen file")
            s to {}
        }
    }

    BackHandler(enabled = running) { cancelled = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.backup_title)) },
                navigationIcon = {
                    IconButton(onClick = { if (running) cancelled = true else nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { pad ->
        FormColumn(Modifier.padding(pad)) {
            val c = contents
            SectionCard(stringResource(R.string.backup_title)) {
                Text(stringResource(R.string.backup_help), style = MaterialTheme.typography.bodySmall)
                if (c == null) {
                    Text(stringResource(if (eventId == null) R.string.no_active_event else R.string.loading))
                } else {
                    Text(c.eventName, style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.backup_summary, c.photoFiles, c.entries.size, megabytes(c.totalBytes)), style = MaterialTheme.typography.bodyLarge)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { c?.let { saver.launch(BackupZip.fileName(it.eventName, System.currentTimeMillis())) } }, enabled = c != null && !running) {
                        Text(stringResource(R.string.backup_save))
                    }
                    OutlinedButton(onClick = {
                        var partial: File? = null
                        startBackup(discard = { partial?.delete() }) { name ->
                            val c2 = contents ?: return@startBackup null
                            val free = container.files.freeBytes()
                            if (free > 0 && free < c2.totalBytes + 20L * 1024 * 1024) { error = noSpace; return@startBackup null }
                            val f = File(container.files.exports, name).also { partial = it }
                            withContext(Dispatchers.IO) { container.files.exports.listFiles { x -> x.name.startsWith("snapsi-backup-") }?.forEach { it.delete() } }
                            f.outputStream() to { Exporter.share(context, f, "application/zip", name) }
                        }
                    }, enabled = c != null && !running) { Text(stringResource(R.string.backup_share)) }
                }
                Text(stringResource(R.string.backup_where), style = MaterialTheme.typography.bodySmall)
            }
            if (running || done > 0) {
                SectionCard(stringResource(R.string.backup_progress)) {
                    LinearProgressIndicator(progress = { if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.backup_progress_bytes, megabytes(done), megabytes(total)))
                    if (running) OutlinedButton(onClick = { cancelled = true }) { Text(stringResource(R.string.cancel)) }
                }
            }
            result?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

/** Deletes a partially written "Save to…" document (V1 gap fix); falls back to truncating it. */
internal fun deletePartial(context: android.content.Context, uri: Uri) {
    val deleted = runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)
    if (!deleted) runCatching { context.contentResolver.openOutputStream(uri, "wt")?.close() }
    AppLog.i("Backup", "Partial backup removed (deleted=$deleted)")
}
