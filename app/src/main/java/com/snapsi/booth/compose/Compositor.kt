package com.snapsi.booth.compose

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.snapsi.booth.core.filter.FilterMath
import com.snapsi.booth.core.filter.PhotoFilter
import com.snapsi.booth.core.layout.BoothLayout
import com.snapsi.booth.core.layout.CompositeContext
import com.snapsi.booth.core.layout.FieldText
import com.snapsi.booth.core.layout.Fit
import com.snapsi.booth.core.layout.HAlign
import com.snapsi.booth.core.layout.Layer
import com.snapsi.booth.core.layout.LayoutGeometry
import com.snapsi.booth.core.layout.LayoutPackage
import com.snapsi.booth.core.layout.ShapeKind
import com.snapsi.booth.core.layout.TextStyle
import com.snapsi.booth.core.layout.VAlign
import com.snapsi.booth.core.qr.QrMatrix
import com.snapsi.booth.data.files.AppLog
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** Supplies shot n (1-based) as a bitmap of at least roughly the requested size, or null if missing. */
fun interface ShotProvider {
    fun shot(n: Int, minW: Int, minH: Int): Bitmap?
}

/** Shots from files, decoded with a sample size suited to the slot. */
class FileShots(private val paths: List<String>) : ShotProvider {
    override fun shot(n: Int, minW: Int, minH: Int): Bitmap? {
        val path = paths.getOrNull(n - 1) ?: return null
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, b)
        if (b.outWidth <= 0) return null
        var sample = 1
        while (b.outWidth / (sample * 2) >= minW && b.outHeight / (sample * 2) >= minH) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}

/** Grey placeholder shots with the shot number, used for built-in thumbnails and previews. */
object PlaceholderShots : ShotProvider {
    override fun shot(n: Int, minW: Int, minH: Int): Bitmap {
        val w = max(1, minW); val h = max(1, minH)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(150, 150, 150))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = h * 0.4f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
        c.drawText(n.toString(), w / 2f, h / 2f - (p.descent() + p.ascent()) / 2, p)
        return bmp
    }
}

/**
 * Renders a layout to a bitmap following the normative algorithm (F09-layout-format):
 * background fill → stable z order → per layer: rotate about centre, opacity, shadow, draw.
 * [scale] < 1 renders a smaller canvas (OOM retry at 75 %, F09).
 */
class Compositor(private val folder: File?, filter: PhotoFilter = PhotoFilter.NONE) {
    private val typefaces = HashMap<String, Typeface>()
    /** Colour filter for photo layers only; frame graphics keep their colours (Round A). */
    private val photoFilter: ColorMatrixColorFilter? =
        if (filter == PhotoFilter.NONE) null else ColorMatrixColorFilter(ColorMatrix(FilterMath.matrix(filter)))

    fun render(layout: BoothLayout, shots: ShotProvider, ctx: CompositeContext, scale: Float = 1f): Bitmap {
        val w = max(1, (layout.canvas.width * scale).roundToInt())
        val h = max(1, (layout.canvas.height * scale).roundToInt())
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(layout.canvas.background)
        canvas.scale(scale, scale)
        for (layer in LayoutGeometry.drawOrder(layout.layers)) {
            if (!layer.common.visible) continue
            try {
                drawLayer(canvas, layer, shots, ctx)
            } catch (e: OutOfMemoryError) {
                throw e
            } catch (e: Exception) {
                AppLog.w("Compositor", "Layer ${layer.common.id} skipped", e)
            }
        }
        return bmp
    }

    private fun drawLayer(canvas: Canvas, layer: Layer, shots: ShotProvider, ctx: CompositeContext) {
        val c = layer.common
        val frame = RectF(c.x.toFloat(), c.y.toFloat(), (c.x + c.w).toFloat(), (c.y + c.h).toFloat())
        // QR with no content is skipped entirely, before anything (incl. shadow) is drawn.
        val qrText = if (layer is Layer.Qr) FieldText.qrContent(layer, ctx) ?: return else null
        val save = canvas.save()
        if (c.rotation != 0f) canvas.rotate(c.rotation, frame.centerX(), frame.centerY())
        val layered = c.opacity < 1f
        if (layered) canvas.saveLayerAlpha(frame.left - 64, frame.top - 64, frame.right + 64, frame.bottom + 64, (c.opacity * 255).roundToInt())
        c.shadow?.let { s ->
            if (layer !is Layer.Text && layer !is Layer.Field) {
                val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = s.color
                    if (s.blur > 0) setShadowLayer(s.blur, s.dx, s.dy, s.color)
                }
                if (s.blur <= 0) canvas.drawRect(frame.left + s.dx, frame.top + s.dy, frame.right + s.dx, frame.bottom + s.dy, sp)
                else canvas.drawRect(frame, sp)
            }
        }
        when (layer) {
            is Layer.Photo -> drawPhoto(canvas, layer, frame, shots)
            is Layer.Image -> drawImage(canvas, layer, frame)
            is Layer.Text -> drawText(canvas, FieldText.expand(layer.text, ctx), layer.style, frame, c.shadow)
            is Layer.Field -> {
                val sig = ctx.signaturePath?.takeIf { layer.source == com.snapsi.booth.core.layout.FieldSource.SIGNATURE }
                    ?.let { BitmapFactory.decodeFile(it) }
                if (sig != null) {
                    val d = LayoutGeometry.containDest(sig.width, sig.height, frame.left, frame.top, frame.width(), frame.height())
                    canvas.drawBitmap(sig, null, RectF(d.left, d.top, d.right, d.bottom), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    sig.recycle()
                } else drawText(canvas, FieldText.display(layer, ctx), layer.style, frame, c.shadow)
            }
            is Layer.Shape -> drawShape(canvas, layer, frame)
            is Layer.Qr -> drawQr(canvas, layer, qrText!!, frame)
        }
        canvas.restoreToCount(save)
    }

    private fun drawPhoto(canvas: Canvas, p: Layer.Photo, frame: RectF, shots: ShotProvider) {
        val bmp = shots.shot(p.shot, frame.width().roundToInt(), frame.height().roundToInt()) ?: return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { colorFilter = photoFilter }
        val clip = canvas.save()
        if (p.cornerRadius > 0) {
            canvas.clipPath(Path().apply { addRoundRect(frame, p.cornerRadius.toFloat(), p.cornerRadius.toFloat(), Path.Direction.CW) })
        }
        if (p.fit == Fit.CONTAIN) {
            val d = LayoutGeometry.containDest(bmp.width, bmp.height, frame.left, frame.top, frame.width(), frame.height())
            canvas.drawBitmap(bmp, null, RectF(d.left, d.top, d.right, d.bottom), paint)
        } else {
            val s = LayoutGeometry.coverSource(bmp.width, bmp.height, frame.width().roundToInt(), frame.height().roundToInt(), p.focusX, p.focusY)
            canvas.drawBitmap(bmp, Rect(s.left, s.top, s.right, s.bottom), frame, paint)
        }
        canvas.restoreToCount(clip)
        bmp.recycle()
        p.border?.let { drawBorder(canvas, frame, it.width, it.color, p.cornerRadius) }
    }

    private fun drawImage(canvas: Canvas, img: Layer.Image, frame: RectF) {
        val dir = folder ?: return
        val file = LayoutPackage.safeTarget(dir, img.src) ?: return
        if (!file.isFile) return // missing image → skip the layer (F09 inferred)
        val bmp = BitmapFactory.decodeFile(file.path) ?: return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        when (img.fit) {
            Fit.STRETCH -> canvas.drawBitmap(bmp, null, frame, paint)
            Fit.CONTAIN -> {
                val d = LayoutGeometry.containDest(bmp.width, bmp.height, frame.left, frame.top, frame.width(), frame.height())
                canvas.drawBitmap(bmp, null, RectF(d.left, d.top, d.right, d.bottom), paint)
            }
            Fit.COVER -> {
                val s = LayoutGeometry.coverSource(bmp.width, bmp.height, frame.width().roundToInt(), frame.height().roundToInt())
                canvas.drawBitmap(bmp, Rect(s.left, s.top, s.right, s.bottom), frame, paint)
            }
        }
        bmp.recycle()
        img.border?.let { drawBorder(canvas, frame, it.width, it.color, 0) }
    }

    /** Border drawn inside the frame (F09-layout-format photo.border). */
    private fun drawBorder(canvas: Canvas, frame: RectF, width: Int, color: Int, radius: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = width.toFloat(); this.color = color }
        val half = width / 2f
        val r = RectF(frame.left + half, frame.top + half, frame.right - half, frame.bottom - half)
        if (radius > 0) canvas.drawRoundRect(r, radius.toFloat(), radius.toFloat(), p) else canvas.drawRect(r, p)
    }

    private fun drawShape(canvas: Canvas, s: Layer.Shape, frame: RectF) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = s.fill; style = Paint.Style.FILL }
        val r = s.cornerRadius.toFloat()
        if (Color.alpha(s.fill) > 0) {
            if (s.shape == ShapeKind.ELLIPSE) canvas.drawOval(frame, fill)
            else if (r > 0) canvas.drawRoundRect(frame, r, r, fill) else canvas.drawRect(frame, fill)
        }
        s.stroke?.takeIf { it.width > 0 }?.let { st ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = st.color; style = Paint.Style.STROKE; strokeWidth = st.width.toFloat() }
            val half = st.width / 2f
            val inner = RectF(frame.left + half, frame.top + half, frame.right - half, frame.bottom - half)
            if (s.shape == ShapeKind.ELLIPSE) canvas.drawOval(inner, p)
            else if (r > 0) canvas.drawRoundRect(inner, r, r, p) else canvas.drawRect(inner, p)
        }
    }

    private fun drawQr(canvas: Canvas, q: Layer.Qr, text: String, frame: RectF) {
        val m = QrMatrix.encode(text, q.errorCorrection, q.quietZone)
        val side = minOf(frame.width(), frame.height())
        val module = side / m.size
        val left = frame.left + (frame.width() - side) / 2
        val top = frame.top + (frame.height() - side) / 2
        canvas.drawRect(left, top, left + side, top + side, Paint().apply { color = q.background })
        val dark = Paint().apply { color = q.foreground; isAntiAlias = false }
        for (y in 0 until m.size) for (x in 0 until m.size) {
            if (m[x, y]) canvas.drawRect(left + x * module, top + y * module, left + (x + 1) * module, top + (y + 1) * module, dark)
        }
    }

    private fun drawText(canvas: Canvas, text: String, style: TextStyle, frame: RectF, shadow: com.snapsi.booth.core.layout.Shadow?) {
        if (text.isEmpty()) return
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.color
            typeface = typefaceFor(style)
            textSize = style.font.size
            if (shadow != null) setShadowLayer(max(shadow.blur, 0.1f), shadow.dx, shadow.dy, shadow.color)
        }
        val width = max(1, frame.width().roundToInt())
        val align = when (style.align) {
            HAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
            HAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
            HAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
        }
        fun build() = StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setAlignment(align).setIncludePad(false).build()
        var layout = build()
        if (style.autoShrink) {
            while ((layout.height > frame.height() || widestLine(layout) > width) && paint.textSize > 8f) {
                paint.textSize = max(8f, paint.textSize * 0.92f)
                layout = build()
            }
        }
        val dy = when (style.valign) {
            VAlign.TOP -> 0f
            VAlign.MIDDLE -> (frame.height() - layout.height) / 2
            VAlign.BOTTOM -> frame.height() - layout.height
        }
        val save = canvas.save()
        canvas.clipRect(frame.left - 4, frame.top - 4, frame.right + 4, frame.bottom + 4)
        canvas.translate(frame.left, frame.top + dy)
        layout.draw(canvas)
        canvas.restoreToCount(save)
    }

    private fun widestLine(l: StaticLayout): Float = (0 until l.lineCount).maxOfOrNull { l.getLineWidth(it) } ?: 0f

    private fun typefaceFor(style: TextStyle): Typeface {
        val f = style.font
        val key = "${f.src}|${f.family}|${f.weight}|${f.italic}"
        return typefaces.getOrPut(key) {
            val fromFile = f.src?.let { src ->
                folder?.let { LayoutPackage.safeTarget(it, src) }?.takeIf { it.isFile }?.let { runCatching { Typeface.createFromFile(it) }.getOrNull() }
            }
            val base = fromFile ?: when (f.family.lowercase()) {
                "serif" -> Typeface.SERIF
                "monospace" -> Typeface.MONOSPACE
                else -> Typeface.SANS_SERIF
            }
            if (android.os.Build.VERSION.SDK_INT >= 28) Typeface.create(base, f.weight, f.italic)
            else Typeface.create(
                base,
                when {
                    f.weight >= 600 && f.italic -> Typeface.BOLD_ITALIC
                    f.weight >= 600 -> Typeface.BOLD
                    f.italic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                },
            )
        }
    }
}
