package com.snapsi.booth.compose

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import com.snapsi.booth.core.anim.AnimationPlan
import com.snapsi.booth.core.anim.GifEncoder
import com.snapsi.booth.core.anim.GifPalette
import com.snapsi.booth.core.filter.FilterMath
import com.snapsi.booth.core.filter.PhotoFilter
import com.snapsi.booth.data.db.MediaEntity
import com.snapsi.booth.data.db.MediaKind
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Builds the GIF/boomerang outputs from captured frames (F10 later-stage modes, Round A): a looping MP4
 * (H.264, 720×960) and an animated GIF (360×480) for the QR download, plus a 400 px thumbnail.
 * Frames are decoded on demand, so memory stays low. A failing MP4 encoder leaves the GIF only.
 */
class AnimationMaker(private val filter: PhotoFilter) {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        if (filter != PhotoFilter.NONE) colorFilter = ColorMatrixColorFilter(ColorMatrix(FilterMath.matrix(filter)))
    }

    suspend fun make(frames: List<String>, boomerang: Boolean, outDir: File, sessionId: String, eventId: String, now: Long = System.currentTimeMillis()): List<MediaEntity> =
        withContext(Dispatchers.Default) {
            require(frames.isNotEmpty()) { "No frames" }
            outDir.mkdirs()
            val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS", java.util.Locale.US).format(java.util.Date(now))
            val prefix = if (boomerang) "b_" else "g_"
            val order = if (boomerang) AnimationPlan.boomerangOrder(frames.size) else AnimationPlan.gifOrder(frames.size)
            val frameMs = if (boomerang) 1000 / AnimationPlan.BOOMERANG_FPS else AnimationPlan.GIF_FRAME_MS
            val result = mutableListOf<MediaEntity>()

            // Thumbnail from the first frame.
            val thumb = File(outDir, "t_$prefix$stamp.jpg")
            load(frames[0], 400, 534).let { b -> FileOutputStream(thumb).use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }; b.recycle() }

            // MP4.
            val mp4 = File(outDir, "$prefix$stamp.mp4")
            val mp4Ok = runCatching {
                val w = Mp4Writer(mp4, AnimationPlan.VIDEO_W, AnimationPlan.VIDEO_H)
                try {
                    var lastIndex = -1
                    var last: Bitmap? = null
                    for (i in AnimationPlan.mp4Frames(order, frameMs)) {
                        if (i != lastIndex) { last?.recycle(); last = load(frames[i], AnimationPlan.VIDEO_W, AnimationPlan.VIDEO_H); lastIndex = i }
                        w.add(last!!)
                    }
                    last?.recycle()
                    w.finish()
                } catch (e: Throwable) {
                    w.abort(); throw e
                }
            }.onFailure { AppLog.w("Animation", "MP4 encoding failed; GIF only", it) }.isSuccess
            if (mp4Ok && mp4.isFile && mp4.length() > 0) {
                result += media(sessionId, eventId, if (boomerang) MediaKind.BOOMERANG else MediaKind.ANIMATION, mp4, thumb, AnimationPlan.VIDEO_W, AnimationPlan.VIDEO_H, now)
            }

            // GIF: palette from samples of every frame, then the frames in order.
            val gif = File(outDir, "$prefix$stamp.gif")
            val gw = AnimationPlan.GIF_W
            val gh = AnimationPlan.GIF_H
            val samples = ArrayList<Int>()
            val px = IntArray(gw * gh)
            for (f in frames.distinct()) {
                val b = load(f, gw, gh)
                b.getPixels(px, 0, gw, 0, 0, gw, gh)
                b.recycle()
                var k = 0
                while (k < px.size) { samples += px[k]; k += 7 }
            }
            val palette = GifPalette.build(samples.toIntArray())
            FileOutputStream(gif).buffered().use { os ->
                val enc = GifEncoder(os, gw, gh, palette)
                val delay = AnimationPlan.gifDelayCs(boomerang)
                for (i in order) {
                    val b = load(frames[i], gw, gh)
                    b.getPixels(px, 0, gw, 0, 0, gw, gh)
                    b.recycle()
                    enc.addFrame(px, delay)
                }
                enc.finish()
            }
            result += media(sessionId, eventId, if (boomerang) MediaKind.BOOMERANG_GIF else MediaKind.GIF, gif, thumb, gw, gh, now)
            result
        }

    /** Decodes a frame, centre-crops it to 3:4 and scales it to w×h with the event filter. */
    private fun load(path: String, w: Int, h: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= w && bounds.outHeight / (sample * 2) >= h) sample *= 2
        val src = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: error("Frame decode failed")
        val c = AnimationPlan.cropTo3x4(src.width, src.height)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, Rect(c[0], c[1], c[0] + c[2], c[1] + c[3]), Rect(0, 0, w, h), paint)
        src.recycle()
        return out
    }

    private fun media(sessionId: String, eventId: String, kind: String, f: File, thumb: File, w: Int, h: Int, now: Long) = MediaEntity(
        sessionId = sessionId, eventId = eventId, kind = kind, path = f.absolutePath, thumbPath = thumb.absolutePath,
        fileName = f.name, width = w, height = h, sizeBytes = f.length(), captureTime = now, createdAt = now,
    )
}
