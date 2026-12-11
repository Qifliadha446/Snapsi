package com.snapsi.booth.ui.events

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.nav.Routes
import com.snapsi.booth.ui.nav.resetTo
import com.snapsi.booth.ui.pin.LocalStaffGate
import com.snapsi.booth.ui.theme.LocalBoothDims
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Events list (F03 step 3): newest update first; select, edit, duplicate, delete; empty state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsScreen(nav: NavHostController) {
    val container = appContainer()
    val gate = LocalStaffGate.current
    val scope = rememberCoroutineScope()
    val events by container.events.events.collectAsState(initial = null)
    val activeId by remember { container.settings.state }.collectAsState(initial = null)
    var creating by remember { mutableStateOf(false) }
    var duplicating by remember { mutableStateOf<Event?>(null) }
    var deleting by remember { mutableStateOf<Event?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val blockedMsg = stringResource(R.string.event_delete_blocked)
    val dims = LocalBoothDims.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.events_title)) },
                actions = {
                    IconButton(onClick = { gate.request { nav.navigate(Routes.settings("about")) } }) {
                        Icon(Icons.Default.Settings, stringResource(R.string.settings_title))
                    }
                },
            )
        },
        floatingActionButton = {
            if (!events.isNullOrEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { gate.request { creating = true } },
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text(stringResource(R.string.event_new)) },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        val list = events
        when {
            list == null -> Unit
            list.isEmpty() -> EmptyEvents(Modifier.padding(pad)) { gate.request { creating = true } }
            else -> Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    Modifier.widthIn(max = dims.contentMaxWidth).fillMaxWidth(),
                    contentPadding = PaddingValues(dims.gutter, 16.dp, dims.gutter, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(list, key = { it.id }) { e ->
                        EventCard(
                            event = e,
                            active = e.id == activeId?.activeEventId,
                            onOpen = {
                                gate.request {
                                    scope.launch {
                                        container.events.setActive(e.id)
                                        nav.resetTo(Routes.DASHBOARD) // V1: "mulai booth" on the dashboard starts the guest screens
                                    }
                                }
                            },
                            onEdit = { gate.request { nav.navigate(Routes.editor(e.id)) } },
                            onDuplicate = { gate.request { duplicating = e } },
                            onDelete = { gate.request { deleting = e } },
                        )
                    }
                }
            }
        }
    }

    // 1.1.0: a new event opens "Siapkan acara" (the name is step 1).
    androidx.compose.runtime.LaunchedEffect(creating) {
        if (!creating) return@LaunchedEffect
        creating = false
        val e = container.events.create(com.snapsi.booth.core.setup.EventSetup.NAME_PREFIX.trim())
        container.onEventCreated(e.id)
        nav.navigate(Routes.setup(e.id, fresh = true))
    }
    duplicating?.let { src ->
        NameDialog(
            title = stringResource(R.string.event_duplicate),
            initial = stringResource(R.string.event_copy_name, src.name),
            onDismiss = { duplicating = null },
            onConfirm = { name ->
                duplicating = null
                // 1.1.0: the copy opens "Siapkan acara" (every step asks again, values kept).
                scope.launch { container.events.duplicate(src.id, name)?.let { copy -> nav.navigate(Routes.setup(copy.id)) } }
            },
        )
    }
    deleting?.let { e ->
        var alsoMedia by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.event_delete_title, e.name)) },
            text = {
                Column {
                    Text(stringResource(R.string.event_delete_body))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { alsoMedia = !alsoMedia }) {
                        Checkbox(alsoMedia, { alsoMedia = it })
                        Text(stringResource(R.string.event_delete_media))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch {
                        val ok = container.deleteEvent(e.id, alsoMedia)
                        if (!ok) snackbar.showSnackbar(blockedMsg)
                    }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun EmptyEvents(modifier: Modifier, onCreate: () -> Unit) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.Event, null, Modifier.padding(8.dp))
        Text(stringResource(R.string.events_empty_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(stringResource(R.string.events_empty_body), textAlign = TextAlign.Center)
        Button(onClick = onCreate) { Text(stringResource(R.string.event_create_first)) }
    }
}

@Composable
private fun EventCard(event: Event, active: Boolean, onOpen: () -> Unit, onEdit: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(event.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.event_updated, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(event.updatedAt))),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (active) Text(stringResource(R.string.event_active), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            }
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, stringResource(R.string.edit)) }
            IconButton(onClick = onDuplicate) { Icon(Icons.Default.ContentCopy, stringResource(R.string.event_duplicate)) }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, stringResource(R.string.delete)) }
        }
    }
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(name, { name = it.take(60) }, label = { Text(stringResource(R.string.event_name)) }, singleLine = true)
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
