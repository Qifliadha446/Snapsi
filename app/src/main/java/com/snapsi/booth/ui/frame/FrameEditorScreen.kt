package com.snapsi.booth.ui.frame

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.compose.Compositor
import com.snapsi.booth.compose.PlaceholderShots
import com.snapsi.booth.core.frame.FrameLayoutBuilder
import com.snapsi.booth.core.frame.FrameMath
import com.snapsi.booth.core.frame.SlotBox
import com.snapsi.booth.core.frame.TransparencyDetector
import com.snapsi.booth.core.layout.CompositeContext
import com.snapsi.booth.core.layout.LayoutPackage
import com.snapsi.booth.core.layout.LayoutParser
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.printing.ThermalRaster
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.NumberField
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

/** A loaded frame, already scaled to the print width. */
private class LoadedFrame(
    val bitmap: Bitmap,
    val image: ImageBitmap,
    val png: Boolean,
    val transparent: Boolean,
    val originalWidth: Int,
    val originalHeight: Int,
    val alpha: ByteArray?,
    val name: String,
) {
    val w: Int get() = bitmap.width
    val h: Int get() = bitmap.height
}

/**
 * Settings → Layouts → Import frame image (Round C2): pick a JPG/PNG frame, place 1–4 photo slots (drag to move,
 * drag the corner to resize, snap to grid, exact x/y/w/h), auto-detect a PNG's transparent windows, check the
 * dithered thermal preview and save it as a normal layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrameEditorScreen(nav: NavHostController) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var frame by remember { mutableStateOf<LoadedFrame?>(null) }
    var name by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(FrameMath.DEFAULT_PHOTOS) }
    var slots by remember { mutableStateOf(emptyList<SlotBox>()) }
    var selected by remember { mutableIntStateOf(0) }
    var snap by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    val noAreas = stringResource(R.string.frame_detect_none)
    val unreadable = stringResource(R.string.frame_unreadable)

    fun detect(f: LoadedFrame): Boolean {
        val a = f.alpha ?: return false
        val found = TransparencyDetector.detect(a, f.w, f.h)
        if (found.isEmpty()) return false
        slots = found
        count = found.size
        selected = 0
        return true
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        error = null
        preview = null
        scope.launch {
            val f = withContext(Dispatchers.Default) { runCatching { loadFrame(context, uri) }.onFailure { AppLog.w("Frame", "Load failed", it) }.getOrNull() }
            busy = false
            if (f == null) { error = unreadable; return@launch }
            frame = f
            name = f.name
            // A transparent PNG gets its windows as slots right away; otherwise the default positions.
            if (!(f.transparent && detect(f))) {
                count = FrameMath.DEFAULT_PHOTOS
                slots = FrameMath.defaultSlots(count, f.w, f.h)
                selected = 0
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.frame_title)) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { pad ->
        FormColumn(Modifier.padding(pad)) {
            SectionCard(stringResource(R.string.frame_pick_section)) {
                Text(stringResource(R.string.frame_help), style = MaterialTheme.typography.bodySmall)
                Button(onClick = { picker.launch(arrayOf("image/png", "image/jpeg")) }, enabled = !busy) {
                    Text(stringResource(if (busy) R.string.loading else if (frame == null) R.string.frame_pick else R.string.frame_pick_other))
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            val f = frame ?: return@FormColumn

            SectionCard(stringResource(R.string.frame_details)) {
                if (!FrameMath.widthMatches(f.originalWidth)) {
                    Text(
                        stringResource(R.string.frame_width_warning, f.originalWidth, FrameMath.PRINT_WIDTH, f.w, f.h),
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    stringResource(
                        when {
                            f.png && f.transparent -> R.string.frame_kind_png_transparent
                            f.png -> R.string.frame_kind_png_opaque
                            else -> R.string.frame_kind_jpg
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(name, { name = it.take(60) }, label = { Text(stringResource(R.string.frame_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.frame_photo_count), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (FrameMath.MIN_PHOTOS..FrameMath.MAX_PHOTOS).forEach { n ->
                        FilterChip(count == n, {
                            count = n
                            slots = FrameMath.defaultSlots(n, f.w, f.h)
                            selected = 0
                            preview = null
                        }, label = { Text(n.toString()) })
                    }
                }
                if (f.png) {
                    OutlinedButton(onClick = {
                        preview = null
                        info = if (detect(f)) null else noAreas
                    }) { Text(stringResource(R.string.frame_detect)) }
                    info?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
                SwitchRow(stringResource(R.string.frame_snap), snap, { snap = it }, help = stringResource(R.string.frame_snap_help, FrameMath.DEFAULT_GRID))
            }

            SectionCard(stringResource(R.string.frame_slots_section)) {
                Text(stringResource(R.string.frame_slots_help), style = MaterialTheme.typography.bodySmall)
                SlotCanvas(f, slots, selected, if (snap) FrameMath.DEFAULT_GRID else 1, onSelect = { selected = it }) { i, b ->
                    slots = slots.toMutableList().also { it[i] = b }
                    preview = null
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    slots.indices.forEach { i -> FilterChip(i == selected, { selected = i }, label = { Text(stringResource(R.string.frame_photo_n, i + 1)) }) }
                }
                slots.getOrNull(selected)?.let { b ->
                    fun set(nb: SlotBox) { slots = slots.toMutableList().also { it[selected] = nb.clampTo(f.w, f.h) }; preview = null }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("x", b.x.toLong(), 0L..f.w.toLong(), { set(b.copy(x = it.toInt())) }, Modifier.weight(1f))
                        NumberField("y", b.y.toLong(), 0L..f.h.toLong(), { set(b.copy(y = it.toInt())) }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("w", b.w.toLong(), FrameMath.MIN_SLOT.toLong()..f.w.toLong(), { set(b.copy(w = it.toInt())) }, Modifier.weight(1f))
                        NumberField("h", b.h.toLong(), FrameMath.MIN_SLOT.toLong()..f.h.toLong(), { set(b.copy(h = it.toInt())) }, Modifier.weight(1f))
                    }
                }
            }

            SectionCard(stringResource(R.string.frame_preview_section)) {
                Text(stringResource(R.string.frame_preview_help), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = {
                    busy = true
                    scope.launch {
                        preview = withContext(Dispatchers.Default) {
                            runCatching { thermalPreview(container, f, slots) }.onFailure { AppLog.w("Frame", "Preview failed", it) }.getOrNull()
                        }
                        busy = false
                    }
                }, enabled = !busy) { Text(stringResource(R.string.frame_preview_show)) }
                preview?.let {
                    Image(it, null, Modifier.widthIn(max = 360.dp).fillMaxWidth().heightIn(max = 640.dp).background(BoothTheme.colors.qrBackground), contentScale = ContentScale.Fit)
                }
            }

            Button(
                onClick = {
                    busy = true
                    scope.launch {
                        val r = container.layouts.saveFrame(name, f.bitmap, f.png && f.transparent, FrameMath.readingOrder(slots), frameOnTop = f.png && f.transparent)
                        busy = false
                        r.onSuccess { l ->
                            container.settings.current().activeEventId?.let { id ->
                                container.events.updateConfig(id) { c ->
                                    if (l.id in c.layouts.layoutIds) c else c.copy(layouts = c.layouts.copy(layoutIds = c.layouts.layoutIds + l.id))
                                }
                            }
                            nav.popBackStack()
                        }.onFailure { error = it.message }
                    }
                },
                enabled = !busy && slots.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = BoothTheme.dims.touchTarget),
            ) { Text(stringResource(R.string.frame_save)) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

/** The frame with its slots; drag inside a slot to move it, drag its bottom-right corner to resize, tap to select. */
@Composable
private fun SlotCanvas(f: LoadedFrame, slots: List<SlotBox>, selected: Int, grid: Int, onSelect: (Int) -> Unit, onChange: (Int, SlotBox) -> Unit) {
    val density = LocalDensity.current
    val handlePx = with(density) { 28.dp.toPx() }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val currentSlots by rememberUpdatedState(slots)
    val currentSelected by rememberUpdatedState(selected)
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // Fit the frame into the available width and at most 560 dp of height.
        val maxW = constraints.maxWidth.toFloat()
        val maxH = with(density) { 560.dp.toPx() }
        val scale = minOf(maxW / f.w, maxH / f.h)
        val wDp = with(density) { (f.w * scale).toDp() }
        val hDp = with(density) { (f.h * scale).toDp() }
        Box(Modifier.size(wDp, hDp)) {
            Image(f.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            var dragIndex by remember { mutableIntStateOf(-1) }
            var resizing by remember { mutableStateOf(false) }
            var start by remember { mutableStateOf(SlotBox(0, 0, 1, 1)) }
            var total by remember { mutableStateOf(Offset.Zero) }
            Canvas(
                Modifier.fillMaxSize()
                    .pointerInputTap(scale, currentSlots) { i -> onSelect(i) }
                    .pointerInputDrag(
                        key = scale,
                        onStart = { p ->
                            val list = currentSlots
                            // The selected slot's corner handle wins, then any slot under the finger (topmost last).
                            val sel = list.getOrNull(currentSelected)
                            val corner = sel?.let { Offset(it.right * scale, it.bottom * scale) }
                            if (sel != null && corner != null && abs(p.x - corner.x) < handlePx && abs(p.y - corner.y) < handlePx) {
                                dragIndex = currentSelected; resizing = true
                            } else {
                                dragIndex = list.indexOfLast { p.x in it.x * scale..it.right * scale && p.y in it.y * scale..it.bottom * scale }
                                resizing = false
                                if (dragIndex >= 0) onSelect(dragIndex)
                            }
                            start = list.getOrNull(dragIndex) ?: SlotBox(0, 0, 1, 1)
                            total = Offset.Zero
                        },
                        onDrag = { d ->
                            if (dragIndex < 0) return@pointerInputDrag
                            total += d
                            val dx = (total.x / scale).toInt()
                            val dy = (total.y / scale).toInt()
                            val moved = if (resizing) start.copy(w = start.w + dx, h = start.h + dy) else start.copy(x = start.x + dx, y = start.y + dy)
                            val snapped = if (resizing) {
                                FrameMath.snapBox(moved, grid, f.w, f.h).let { it.copy(x = start.x, y = start.y, w = minOf(it.w, f.w - start.x), h = minOf(it.h, f.h - start.y)) }
                            } else {
                                SlotBox(FrameMath.snap(moved.x, grid), FrameMath.snap(moved.y, grid), start.w, start.h)
                            }
                            onChange(dragIndex, snapped.clampTo(f.w, f.h))
                        },
                        onEnd = { dragIndex = -1 },
                    ),
            ) {
                if (grid > 1) {
                    val step = grid * scale * 8 // a visible line every 8 grid steps
                    var x = 0f
                    while (x < size.width) { drawLine(outline, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
                    var y = 0f
                    while (y < size.height) { drawLine(outline, Offset(0f, y), Offset(size.width, y), 1f); y += step }
                }
                slots.forEachIndexed { i, b ->
                    val tl = Offset(b.x * scale, b.y * scale)
                    val sz = Size(b.w * scale, b.h * scale)
                    val c = if (i == selected) primary else secondary
                    drawRect(c.copy(alpha = 0.25f), tl, sz)
                    drawRect(c, tl, sz, style = Stroke(if (i == selected) 6f else 3f))
                    if (i == selected) drawCircle(c, handlePx / 2, Offset(tl.x + sz.width, tl.y + sz.height))
                }
            }
        }
    }
}

private fun Modifier.pointerInputTap(scale: Float, slots: List<SlotBox>, onTap: (Int) -> Unit): Modifier =
    pointerInput(slots, scale) {
        detectTapGestures { p ->
            val i = slots.indexOfLast { p.x in it.x * scale..it.right * scale && p.y in it.y * scale..it.bottom * scale }
            if (i >= 0) onTap(i)
        }
    }

private fun Modifier.pointerInputDrag(key: Any, onStart: (Offset) -> Unit, onDrag: (Offset) -> Unit, onEnd: () -> Unit): Modifier =
    pointerInput(key) {
        detectDragGestures(onDragStart = onStart, onDragEnd = onEnd, onDragCancel = onEnd) { change, amount -> change.consume(); onDrag(amount) }
    }

/** Decodes the picked image, scales it to the print width and reads its alpha channel (PNG). */
private fun loadFrame(context: android.content.Context, uri: Uri): LoadedFrame {
    val resolver = context.contentResolver
    val head = ByteArray(8)
    val n = resolver.openInputStream(uri)?.use { it.read(head) } ?: 0
    val png = n >= 8 && head[0] == 0x89.toByte() && head[1] == 'P'.code.toByte() && head[2] == 'N'.code.toByte() && head[3] == 'G'.code.toByte()
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0)
    require(bounds.outWidth <= 8000 && bounds.outHeight <= 8000) { "Image larger than 8,000 px" }
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= FrameMath.PRINT_WIDTH) sample *= 2
    val decoded = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })
    } ?: error("decode failed")
    val (w, h) = FrameMath.scaledSize(decoded.width, decoded.height)
    val scaled = if (decoded.width == w && decoded.height == h) decoded else Bitmap.createScaledBitmap(decoded, w, h, true).also { decoded.recycle() }
    val alpha = if (png) {
        val px = IntArray(w * h)
        scaled.getPixels(px, 0, w, 0, 0, w, h)
        ByteArray(px.size) { (px[it] ushr 24).toByte() }
    } else null
    val transparent = alpha?.let { TransparencyDetector.hasTransparency(it) } ?: false
    val display = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.take(40).orEmpty()
    return LoadedFrame(scaled, scaled.asImageBitmap(), png, transparent, bounds.outWidth, bounds.outHeight, if (transparent) alpha else null, display.ifBlank { "Frame" })
}

/** Renders the frame with grey placeholder photos and dithers it like the printer would. */
private suspend fun thermalPreview(container: com.snapsi.booth.AppContainer, f: LoadedFrame, slots: List<SlotBox>): ImageBitmap {
    val dir = File(container.files.temp, "frame-preview").apply { deleteRecursively(); mkdirs() }
    val transparentPng = f.png && f.transparent
    val src = if (transparentPng) "frame.png" else "frame.jpg"
    FileOutputStream(File(dir, src)).use { f.bitmap.compress(if (transparentPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it) }
    val json = FrameLayoutBuilder.build("preview", "preview", f.w, f.h, src, FrameMath.readingOrder(slots), frameOnTop = transparentPng)
    val layout = LayoutParser.parse(json) { rel -> LayoutPackage.safeTarget(dir, rel)?.isFile == true }.layout ?: error("invalid preview layout")
    val ctx = CompositeContext("Event", "preview", "preview.jpg", System.currentTimeMillis())
    val bmp = Compositor(dir).render(layout, PlaceholderShots, ctx)
    val slot = container.settings.current().printer
    val raster = ThermalRaster.fromBitmap(bmp, slot)
    bmp.recycle()
    return raster.preview().asImageBitmap()
}
