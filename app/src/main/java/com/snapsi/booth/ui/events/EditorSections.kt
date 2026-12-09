package com.snapsi.booth.ui.events

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.core.assets.AssetRules
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.data.repo.AssetRepository
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.ui.capture.AsyncThumb
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.launch

/** Extra editor sections: the event check (F05 integrity) and a payment summary. */
@Composable
fun EditorExtraSections(e: Event, update: ((EventConfig) -> EventConfig) -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<List<String>?>(null) }
    val ready = stringResource(R.string.check_ready)
    SectionCard(stringResource(R.string.check_section)) {
        Text(stringResource(R.string.check_help), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = {
            scope.launch {
                val problems = mutableListOf<String>()
                container.assets.check(e.id, full = true).forEach { p ->
                    problems += (p.asset?.originalName ?: p.role) + ": " + container.app.getString(if (p.missing) R.string.check_missing else R.string.check_corrupt)
                }
                container.layoutsForEvent(e).forEach { l ->
                    runCatching { container.layouts.load(l.id) }.onFailure { problems += l.name + ": " + (it.message ?: "") }
                }
                if (e.config.enabledModes.isEmpty()) problems += container.app.getString(R.string.startup_no_modes)
                result = problems.ifEmpty { listOf(ready) }
            }
        }) { Text(stringResource(R.string.check_run)) }
    }
    result?.let { r ->
        AlertDialog(
            onDismissRequest = { result = null },
            title = { Text(stringResource(R.string.check_section)) },
            text = { Text(r.joinToString("\n")) },
            confirmButton = { TextButton(onClick = { result = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
}

/** Welcome backdrop image (F06 backdrop, F05 background category): import, on/off, fill vs fit, remove. */
@Composable
fun WelcomeBackdropRow(c: EventConfig, update: ((EventConfig) -> EventConfig) -> Unit, eventId: String) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    val asset by produceState<com.snapsi.booth.data.db.AssetEntity?>(null, c.welcome.backdropAssetId) {
        value = c.welcome.backdropAssetId?.let { container.assets.get(it) }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            container.assets.import(context.contentResolver, uri, eventId, AssetRepository.ROLE_BACKDROP, AssetRules.Category.BACKGROUND)
                .onSuccess { a -> error = null; update { it.copy(welcome = it.welcome.copy(backdropAssetId = a.id, backdropEnabled = true)) } }
                .onFailure { error = it.message }
        }
    }
    Text(stringResource(R.string.backdrop_label), style = MaterialTheme.typography.bodyMedium)
    asset?.let { a -> AsyncThumb(container.assets.fileOf(a).path, Modifier.width(160.dp).height(120.dp), ContentScale.Crop) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
            Text(stringResource(if (asset == null) R.string.backdrop_choose else R.string.backdrop_change))
        }
        if (asset != null) OutlinedButton(onClick = {
            scope.launch {
                container.assets.unlink(eventId, AssetRepository.ROLE_BACKDROP)
                update { it.copy(welcome = it.welcome.copy(backdropAssetId = null, backdropEnabled = false)) }
            }
        }) { Text(stringResource(R.string.backdrop_remove)) }
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if (asset != null) {
        SwitchRow(stringResource(R.string.backdrop_show), c.welcome.backdropEnabled, { v -> update { it.copy(welcome = it.welcome.copy(backdropEnabled = v)) } })
        SwitchRow(stringResource(R.string.backdrop_fill), c.welcome.fillScreen, { v -> update { it.copy(welcome = it.welcome.copy(fillScreen = v)) } }, help = stringResource(R.string.backdrop_fill_help))
    }
}

fun parseColor(hex: String, fallback: Color): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (e: IllegalArgumentException) {
    fallback
}

@Composable
fun ColorDot(hex: String) {
    Box(
        Modifier.size(20.dp)
            .background(parseColor(hex, MaterialTheme.colorScheme.surface), BoothTheme.shapes.round)
            .border(1.dp, MaterialTheme.colorScheme.outline, BoothTheme.shapes.round),
    )
}
