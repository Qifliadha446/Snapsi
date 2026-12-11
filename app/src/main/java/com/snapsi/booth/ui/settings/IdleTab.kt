package com.snapsi.booth.ui.settings

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.data.repo.EventFileStore
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.LoopingVideo
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.appContainer
import kotlinx.coroutines.launch

/** Settings → Idle screen (Round C): the looping video guests see between sessions. */
@Composable
fun IdleTab(activeId: String) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val event by remember(activeId) { container.events.observe(activeId) }.collectAsState(initial = null)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val e = event ?: return
    val current = container.eventFiles.file(e.id, e.config.idle.videoFile)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        error = null
        scope.launch {
            container.eventFiles.import(e.id, uri, EventFileStore.Kind.IDLE_VIDEO)
                .onSuccess { name ->
                    val old = e.config.idle.videoFile
                    container.events.updateConfig(e.id) { it.copy(idle = it.idle.copy(videoFile = name)) }
                    if (old != name) container.eventFiles.delete(e.id, old)
                }
                .onFailure { error = it.message }
            busy = false
        }
    }

    val update: ((com.snapsi.booth.core.event.EventConfig) -> com.snapsi.booth.core.event.EventConfig) -> Unit = { t -> scope.launch { container.events.updateConfig(e.id, t) } }
    val w = e.config.welcome
    FormColumn {
        // V1: idle screen options per event (video default; Round A live camera and slideshow are back).
        SectionCard(stringResource(R.string.v1_idle_mode_section)) {
            Text(stringResource(R.string.v1_idle_mode_help), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                com.snapsi.booth.core.event.IdleMode.entries.forEach { m ->
                    androidx.compose.material3.FilterChip(
                        e.config.idle.mode == m, { update { it.copy(idle = it.idle.copy(mode = m)) } },
                        label = { Text(stringResource(idleModeLabel(m))) },
                    )
                }
            }
            // 1.1.0: "Gambar" — a JPG/PNG copied into the event's files (travels with export and backup).
            if (e.config.idle.mode == com.snapsi.booth.core.event.IdleMode.IMAGE) IdleImageRows(e)
            if (e.config.idle.mode == com.snapsi.booth.core.event.IdleMode.SLIDESHOW) {
                com.snapsi.booth.ui.components.NumberField(
                    stringResource(R.string.v1_idle_slide_seconds), w.idleSlideshowSec.toLong(), 3L..600L,
                    { v -> update { it.copy(welcome = it.welcome.copy(idleSlideshowSec = v.toInt())) } }, suffix = stringResource(R.string.unit_seconds),
                )
            }
            androidx.compose.material3.OutlinedTextField(
                w.title, { v -> update { it.copy(welcome = it.welcome.copy(title = v.take(60))) } },
                label = { Text(stringResource(R.string.v1_idle_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            androidx.compose.material3.OutlinedTextField(
                w.subtitle, { v -> update { it.copy(welcome = it.welcome.copy(subtitle = v.take(80))) } },
                label = { Text(stringResource(R.string.v1_idle_subtitle)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            com.snapsi.booth.ui.components.SwitchRow(stringResource(R.string.v1_idle_attract), w.attract, { v -> update { it.copy(welcome = it.welcome.copy(attract = v)) } })
            com.snapsi.booth.ui.components.SwitchRow(stringResource(R.string.v1_idle_gallery), w.showGalleryButton, { v -> update { it.copy(welcome = it.welcome.copy(showGalleryButton = v)) } })
            com.snapsi.booth.ui.events.WelcomeBackdropRow(e.config, update, e.id)
        }
        SectionCard(stringResource(R.string.idle_section)) {
            Text(stringResource(R.string.idle_help), style = MaterialTheme.typography.bodySmall)
            if (current != null) {
                Text(stringResource(R.string.idle_video_set, current.length() / (1024 * 1024)), style = MaterialTheme.typography.bodyMedium)
                Box(Modifier.widthIn(max = 240.dp).fillMaxWidth().aspectRatio(9f / 16f)) {
                    LoopingVideo(current.path, Modifier.fillMaxWidth().aspectRatio(9f / 16f))
                }
            } else {
                Text(stringResource(R.string.idle_video_none), style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { picker.launch(arrayOf("video/mp4")) }, enabled = !busy) {
                    Text(stringResource(if (busy) R.string.loading else if (current == null) R.string.idle_video_pick else R.string.idle_video_change))
                }
                if (current != null) OutlinedButton(onClick = {
                    scope.launch {
                        container.events.updateConfig(e.id) { it.copy(idle = it.idle.copy(videoFile = null)) }
                        container.eventFiles.delete(e.id, e.config.idle.videoFile)
                    }
                }, enabled = !busy) { Text(stringResource(R.string.idle_video_remove)) }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

fun idleModeLabel(m: com.snapsi.booth.core.event.IdleMode): Int = when (m) {
    com.snapsi.booth.core.event.IdleMode.VIDEO -> R.string.v1_idle_mode_video
    com.snapsi.booth.core.event.IdleMode.IMAGE -> R.string.g11_idle_mode_image
    com.snapsi.booth.core.event.IdleMode.LIVE_CAMERA -> R.string.v1_idle_mode_camera
    com.snapsi.booth.core.event.IdleMode.SLIDESHOW -> R.string.v1_idle_mode_slideshow
    com.snapsi.booth.core.event.IdleMode.LOGO -> R.string.g11_idle_mode_logo
}

/** 1.1.0 idle image: choose a JPG/PNG, see it, fill or fit, remove. */
@Composable
internal fun IdleImageRows(e: com.snapsi.booth.data.repo.Event) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val current = container.eventFiles.file(e.id, e.config.idle.imageFile)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        error = null
        scope.launch {
            container.eventFiles.import(e.id, uri, EventFileStore.Kind.IDLE_IMAGE)
                .onSuccess { name ->
                    val old = e.config.idle.imageFile
                    container.events.updateConfig(e.id) { it.copy(idle = it.idle.copy(imageFile = name, mode = com.snapsi.booth.core.event.IdleMode.IMAGE)) }
                    if (old != name) container.eventFiles.delete(e.id, old)
                }
                .onFailure { error = it.message }
            busy = false
        }
    }
    if (current != null) {
        com.snapsi.booth.ui.capture.AsyncThumb(
            current.path, Modifier.widthIn(max = 240.dp).fillMaxWidth().aspectRatio(9f / 16f),
            if (e.config.idle.imageFill) androidx.compose.ui.layout.ContentScale.Crop else androidx.compose.ui.layout.ContentScale.Fit,
        )
    } else {
        Text(stringResource(R.string.g11_idle_image_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { picker.launch(arrayOf("image/jpeg", "image/png")) }, enabled = !busy) {
            Text(stringResource(if (busy) R.string.loading else if (current == null) R.string.g11_idle_image_pick else R.string.g11_idle_image_change))
        }
        if (current != null) OutlinedButton(onClick = {
            scope.launch {
                container.events.updateConfig(e.id) { it.copy(idle = it.idle.copy(imageFile = null)) }
                container.eventFiles.delete(e.id, e.config.idle.imageFile)
            }
        }, enabled = !busy) { Text(stringResource(R.string.g11_idle_image_remove)) }
    }
    if (current != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.FilterChip(e.config.idle.imageFill, {
                scope.launch { container.events.updateConfig(e.id) { it.copy(idle = it.idle.copy(imageFill = true)) } }
            }, label = { Text(stringResource(R.string.g11_idle_image_fill)) })
            androidx.compose.material3.FilterChip(!e.config.idle.imageFill, {
                scope.launch { container.events.updateConfig(e.id) { it.copy(idle = it.idle.copy(imageFill = false)) } }
            }, label = { Text(stringResource(R.string.g11_idle_image_fit)) })
        }
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}
