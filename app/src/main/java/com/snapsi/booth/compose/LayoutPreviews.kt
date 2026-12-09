package com.snapsi.booth.compose

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.snapsi.booth.core.event.withTexts
import com.snapsi.booth.core.layout.BoothLayout
import com.snapsi.booth.core.layout.CompositeContext
import com.snapsi.booth.core.layout.LayoutPackage
import com.snapsi.booth.core.layout.LayoutParser
import com.snapsi.booth.data.db.LayoutEntity
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.repo.Event
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

/**
 * Phone polish round: placeholder photo for layout previews — light grey with a camera icon in the middle, at the
 * slot's exact size, so the compositor's cover crop puts it at the slot's true position and aspect ratio.
 */
object CameraSlotShots : ShotProvider {
    private const val FILL = 0xFFE4E1E0.toInt()
    private const val ICON = 0xFF9C9594.toInt()

    override fun shot(n: Int, minW: Int, minH: Int): Bitmap {
        val w = max(1, minW); val h = max(1, minH)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(FILL)
        drawCamera(c, w / 2f, h / 2f, min(w, h) * 0.32f)
        return bmp
    }

    /** Outline camera (body, viewfinder bump, lens) of width [size] centred on (cx, cy). */
    private fun drawCamera(c: Canvas, cx: Float, cy: Float, size: Float) {
        if (size < 4f) return
        val stroke = max(1f, size * 0.08f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ICON; style = Paint.Style.STROKE; strokeWidth = stroke; strokeJoin = Paint.Join.ROUND }
        val bodyH = size * 0.68f
        val body = RectF(cx - size / 2, cy - bodyH / 2 + size * 0.06f, cx + size / 2, cy + bodyH / 2 + size * 0.06f)
        c.drawRoundRect(body, size * 0.12f, size * 0.12f, p)
        val bump = RectF(cx - size * 0.18f, body.top - size * 0.12f, cx + size * 0.18f, body.top + stroke / 2)
        c.drawRoundRect(bump, size * 0.05f, size * 0.05f, p)
        c.drawCircle(cx, body.centerY(), bodyH * 0.28f, p)
    }
}

/** Renders a layout preview: the real frame/background/texts with [CameraSlotShots] in the photo slots. */
object LayoutPreviewRenderer {
    /** Largest scale used: small canvases may be drawn a little larger, never more than 1.5×. */
    private const val MAX_UPSCALE = 1.5f

    fun render(layout: BoothLayout, folder: File?, ctx: CompositeContext, maxPx: Int): Bitmap {
        val scale = (maxPx.toFloat() / max(layout.canvas.width, layout.canvas.height)).coerceAtMost(MAX_UPSCALE)
        return Compositor(folder).render(layout, CameraSlotShots, ctx, scale)
    }

    fun sampleContext(event: Event?, now: Long = System.currentTimeMillis()): CompositeContext {
        val ctx = CompositeContext(event?.name ?: "Snapsi", "preview", "photo.jpg", now, offlineLink = "http://192.168.1.10:8080/s/preview")
        return if (event != null) ctx.withTexts(event.config.texts) else ctx
    }
}

/**
 * Layout preview cache: memory (LRU, ~24 MB) + disk (`cache/layout-previews/`). Previews are rendered off the main
 * thread and regenerated when the layout changes (layout.json size/time, import time), when the event's strip
 * texts change or on a new day (date fields). [cached] returns the last preview at once for the first frame.
 */
class LayoutPreviews(private val files: AppFiles) {
    companion object {
        /** Long edge of the preview bitmap: about the card's size on screen (load at display size). */
        fun maxPxFor(tablet: Boolean): Int = if (tablet) 1400 else 1000
    }

    private val mem = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }
    /** Latest key per layout id + size, so a stale preview can still be shown while the new one renders. */
    private val latest = ConcurrentHashMap<String, String>()
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val dir: File get() = File(files.cache, "layout-previews").apply { mkdirs() }

    fun cached(entity: LayoutEntity, maxPx: Int): ImageBitmap? = latest["${entity.id}@$maxPx"]?.let { mem.get(it) }

    suspend fun get(entity: LayoutEntity, event: Event?, maxPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val doc = File(entity.folder, "layout.json")
        if (!doc.isFile) return@withContext null
        val ctx = LayoutPreviewRenderer.sampleContext(event)
        val day = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ROOT).format(java.util.Date(ctx.nowMs))
        val sig = listOf(entity.id, doc.length(), doc.lastModified(), entity.importedAt, maxPx, ctx.eventName, event?.config?.texts, day)
            .joinToString("|").hashCode().toUInt().toString(16)
        val key = "${entity.id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(48)}.$sig"
        mem.get(key)?.let { latest["${entity.id}@$maxPx"] = key; return@withContext it }
        locks.getOrPut(key) { Mutex() }.withLock {
            mem.get(key)?.let { return@withLock it }
            val file = File(dir, "$key.png")
            val fromDisk = if (file.isFile) runCatching { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull() else null
            val img = fromDisk ?: renderAndStore(entity, doc, ctx, maxPx, file) ?: return@withLock null
            mem.put(key, img)
            latest["${entity.id}@$maxPx"] = key
            img
        }
    }

    /** Renders previews for the next screen ahead of time (welcome → layout chooser). */
    suspend fun prewarm(entities: List<LayoutEntity>, event: Event?, maxPx: Int) = coroutineScope {
        entities.map { e -> async { runCatching { get(e, event, maxPx) } } }.awaitAll()
        Unit
    }

    private suspend fun renderAndStore(entity: LayoutEntity, doc: File, ctx: CompositeContext, maxPx: Int, out: File): ImageBitmap? = try {
        val folder = File(entity.folder)
        val parsed = LayoutParser.parse(doc.readText()) { rel -> LayoutPackage.safeTarget(folder, rel)?.isFile == true }
        val layout = parsed.layout ?: return null
        // Compositing is CPU work: off the I/O pool.
        val bmp = withContext(Dispatchers.Default) { LayoutPreviewRenderer.render(layout, folder, ctx, maxPx) }
        // Drop older previews of this layout, then store the new one.
        dir.listFiles { f -> f.name.startsWith(out.name.substringBefore('.') + ".") }?.forEach { it.delete() }
        runCatching { out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        bmp.asImageBitmap()
    } catch (e: Exception) {
        AppLog.w("Layout", "Preview failed for ${entity.id}", e)
        null
    } catch (e: OutOfMemoryError) {
        AppLog.w("Layout", "Preview out of memory for ${entity.id}")
        null
    }
}
