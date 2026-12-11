package com.snapsi.booth.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.compose.Compositor
import com.snapsi.booth.compose.PlaceholderShots
import com.snapsi.booth.core.event.StripTexts
import com.snapsi.booth.core.event.withTexts
import com.snapsi.booth.core.layout.CompositeContext
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.data.db.LayoutEntity
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** True when [pattern] is blank (layout default) or a valid date pattern. */
fun validDateFormat(pattern: String, locale: Locale = Locale.US): Boolean =
    pattern.isBlank() || runCatching { SimpleDateFormat(pattern, locale).format(Date()) }.isSuccess

/**
 * Settings → Layouts → Text on the strip (Round D2): per-event texts and date format used by layout field/text
 * layers, with a live preview of one of the event's layouts.
 */
@Composable
fun StripTextSection(e: Event, layouts: List<LayoutEntity>) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val t = e.config.texts
    val locale = LocalConfiguration.current.locales[0]
    var title by remember(e.id) { mutableStateOf(t.eventTitle) }
    var couple by remember(e.id) { mutableStateOf(t.coupleNames) }
    var tag by remember(e.id) { mutableStateOf(t.hashtag) }
    var custom by remember(e.id) { mutableStateOf(t.customText) }
    var date by remember(e.id) { mutableStateOf(t.dateFormat) }
    var previewId by remember(e.id) { mutableStateOf(layouts.firstOrNull()?.id) }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }

    fun save(change: (StripTexts) -> StripTexts) {
        scope.launch { container.events.updateConfig(e.id) { c -> c.copy(texts = change(c.texts)) } }
    }

    SectionCard(stringResource(R.string.text_section)) {
        Text(stringResource(R.string.text_help), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(title, { v -> title = v.take(60); save { it.copy(eventTitle = title) } }, label = { Text(stringResource(R.string.text_event_title)) },
            placeholder = { Text(e.name) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(couple, { v -> couple = v.take(60); save { it.copy(coupleNames = couple) } }, label = { Text(stringResource(R.string.text_couple)) },
            placeholder = { Text(stringResource(R.string.text_couple_example)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(tag, { v -> tag = v.take(40); save { it.copy(hashtag = tag) } }, label = { Text(stringResource(R.string.text_hashtag)) },
            placeholder = { Text(stringResource(R.string.text_hashtag_example)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(custom, { v -> custom = v.take(80); save { it.copy(customText = custom) } }, label = { Text(stringResource(R.string.text_custom)) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.text_date_format), style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StripTexts.DATE_FORMATS.forEach { f ->
                val label = if (f.isBlank()) stringResource(R.string.text_date_layout) else SimpleDateFormat(f, locale).format(Date())
                FilterChip(date == f, { date = f; save { it.copy(dateFormat = f) } }, label = { Text(label) })
            }
        }
        val dateOk = validDateFormat(date, locale)
        OutlinedTextField(date, { v ->
            date = v.take(40)
            if (validDateFormat(date, locale)) save { it.copy(dateFormat = date.trim()) }
        }, label = { Text(stringResource(R.string.text_date_pattern)) }, isError = !dateOk,
            supportingText = { Text(stringResource(if (dateOk) R.string.text_date_pattern_help else R.string.text_date_pattern_invalid)) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.text_placeholders_help), style = MaterialTheme.typography.bodySmall)

        if (layouts.isNotEmpty()) {
            Text(stringResource(R.string.text_preview), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                layouts.forEach { l -> FilterChip(previewId == l.id, { previewId = l.id }, label = { Text(l.name) }) }
            }
            // Re-render shortly after typing stops.
            LaunchedEffect(previewId, e.config.texts, e.name) {
                delay(400)
                val id = previewId ?: return@LaunchedEffect
                preview = withContext(Dispatchers.Default) {
                    runCatching {
                        val loaded = container.layouts.load(id) ?: return@runCatching null
                        val doc = loaded.doc
                        val scale = (900f / maxOf(doc.canvas.width, doc.canvas.height)).coerceAtMost(1f)
                        val ctx = CompositeContext(e.name, "preview", "photo.jpg", System.currentTimeMillis(), offlineLink = "http://192.168.1.10:8080/s/preview")
                            .withTexts(e.config.texts)
                        val bmp: Bitmap = Compositor(loaded.folder).render(doc, PlaceholderShots, ctx, scale)
                        bmp.asImageBitmap()
                    }.onFailure { AppLog.w("Texts", "Preview failed", it) }.getOrNull()
                }
            }
            preview?.let {
                Image(it, null, Modifier.widthIn(max = 360.dp).fillMaxWidth().heightIn(max = 640.dp).background(BoothTheme.colors.qrBackground), contentScale = ContentScale.Fit)
            }
        }
    }
}

/** 1.1.0 "Siapkan acara" step 3: the strip texts with their live preview, on their own. */
@Composable
fun StripTextTab(eventId: String) {
    val container = appContainer()
    val event by remember(eventId) { container.events.observe(eventId) }.collectAsState(initial = null)
    val installed by container.layouts.all.collectAsState(initial = emptyList())
    val e = event ?: return
    com.snapsi.booth.ui.components.FormColumn {
        StripTextSection(e, e.config.layouts.layoutIds.mapNotNull { id -> installed.firstOrNull { it.id == id } })
    }
}
