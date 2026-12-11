package com.snapsi.booth.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.data.db.LayoutEntity
import com.snapsi.booth.ui.capture.AsyncThumb
import com.snapsi.booth.ui.capture.MessageDialog
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.appContainer
import kotlinx.coroutines.launch

/** Layouts tab (F09): which layouts the event offers, their order, import of `.boothlayout` packages. */
@Composable
fun LayoutsTab(activeId: String?, onImportFrame: () -> Unit = {}, showTexts: Boolean = true) {
    if (activeId == null) { ComingLater(stringResource(R.string.no_active_event)); return }
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val event by remember(activeId) { container.events.observe(activeId) }.collectAsState(initial = null)
    val installed by container.layouts.all.collectAsState(initial = emptyList())
    var message by remember { mutableStateOf<Pair<String, String>?>(null) }
    var busy by remember { mutableStateOf(false) }
    val importedTitle = stringResource(R.string.layouts_imported)
    val failedTitle = stringResource(R.string.layouts_import_failed)
    LaunchedEffect(Unit) { container.layouts.ensureBuiltIns() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val r = container.layouts.import(context.contentResolver, uri)
            busy = false
            r.onSuccess { l ->
                container.events.updateConfig(activeId) { c ->
                    if (l.id in c.layouts.layoutIds) c else c.copy(layouts = c.layouts.copy(layoutIds = c.layouts.layoutIds + l.id))
                }
                message = importedTitle to (l.name + if (l.warnings.isNotBlank()) "\n\n" + l.warnings else "")
            }.onFailure { message = failedTitle to (it.message ?: "") }
        }
    }

    val e = event ?: return
    val ids = e.config.layouts.layoutIds
    val ordered = ids.mapNotNull { id -> installed.firstOrNull { it.id == id } } + installed.filter { it.id !in ids }

    FormColumn {
        SectionCard(stringResource(R.string.layouts_section)) {
            Text(stringResource(R.string.layouts_help), style = MaterialTheme.typography.bodySmall)
            Button(onClick = { picker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }, enabled = !busy) {
                Icon(Icons.Default.Upload, null, Modifier.padding(end = 8.dp))
                Text(stringResource(if (busy) R.string.loading else R.string.layouts_import))
            }
            // Round C2: build a layout from a JPG/PNG frame image.
            OutlinedButton(onClick = onImportFrame, enabled = !busy) {
                Icon(Icons.Default.Image, null, Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.frame_import))
            }
            if (ids.isEmpty()) Text(stringResource(R.string.layouts_none_selected), color = MaterialTheme.colorScheme.error)
        }
        ordered.forEach { l ->
            val used = l.id in ids
            val pos = ids.indexOf(l.id)
            LayoutRow(
                l, used,
                onToggle = { on ->
                    scope.launch {
                        container.events.updateConfig(activeId) { c ->
                            val list = if (on) c.layouts.layoutIds + l.id else c.layouts.layoutIds - l.id
                            c.copy(layouts = c.layouts.copy(layoutIds = list.distinct(), selectedIndex = 0))
                        }
                    }
                },
                onUp = if (used && pos > 0) ({ scope.launch { move(container, activeId, pos, pos - 1) } }) else null,
                onDown = if (used && pos < ids.lastIndex) ({ scope.launch { move(container, activeId, pos, pos + 1) } }) else null,
                onShare = if (!l.builtIn) ({
                    scope.launch {
                        container.layouts.exportPackage(l.id)?.let { f -> com.snapsi.booth.ui.components.Exporter.share(context, f, "application/zip", l.name) }
                    }
                }) else null,
                onDelete = if (!l.builtIn) ({
                    scope.launch {
                        container.events.all().forEach { ev ->
                            if (l.id in ev.config.layouts.layoutIds) container.events.updateConfig(ev.id) { c -> c.copy(layouts = c.layouts.copy(layoutIds = c.layouts.layoutIds - l.id, selectedIndex = 0)) }
                        }
                        container.layouts.delete(l.id)
                    }
                }) else null,
            )
        }
        // Round D2: per-event texts on the strip, previewed with the event's layouts (the guide has its own step for them).
        if (showTexts) StripTextSection(e, ids.mapNotNull { id -> installed.firstOrNull { it.id == id } })
    }
    message?.let { (t, b) -> MessageDialog(t, b, stringResource(R.string.ok), { message = null }, { message = null }) }
}

private suspend fun move(container: com.snapsi.booth.AppContainer, eventId: String, from: Int, to: Int) {
    container.events.updateConfig(eventId) { c ->
        val l = c.layouts.layoutIds.toMutableList()
        val item = l.removeAt(from)
        l.add(to, item)
        c.copy(layouts = c.layouts.copy(layoutIds = l, selectedIndex = 0))
    }
}

@Composable
private fun LayoutRow(l: LayoutEntity, used: Boolean, onToggle: (Boolean) -> Unit, onUp: (() -> Unit)?, onDown: (() -> Unit)?, onShare: (() -> Unit)?, onDelete: (() -> Unit)?) {
    var showWarnings by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Checkbox(used, onToggle)
            AsyncThumb(l.thumbPath, Modifier.width(64.dp).height(96.dp), ContentScale.Fit)
            Column(Modifier.weight(1f)) {
                Text(l.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.layouts_meta, l.shotCount, l.width, l.height, l.dpi) + if (l.builtIn) " · " + stringResource(R.string.layouts_builtin) else "",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (l.warnings.isNotBlank()) TextButton(onClick = { showWarnings = !showWarnings }) { Text(stringResource(R.string.layouts_warnings)) }
                if (showWarnings) Text(l.warnings, style = MaterialTheme.typography.bodySmall)
            }
            Column {
                if (onUp != null) IconButton(onClick = onUp) { Icon(Icons.Default.KeyboardArrowUp, stringResource(R.string.move_up)) }
                if (onDown != null) IconButton(onClick = onDown) { Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.move_down)) }
            }
            if (onShare != null) IconButton(onClick = onShare) { Icon(Icons.Default.Share, stringResource(R.string.layouts_share)) }
            if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
        }
    }
}
