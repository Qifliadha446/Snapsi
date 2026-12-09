package com.snapsi.booth.compose

import com.snapsi.booth.core.event.withTexts
import android.graphics.Bitmap
import com.snapsi.booth.core.filter.PhotoFilter
import com.snapsi.booth.core.layout.CompositeContext
import com.snapsi.booth.data.db.MediaEntity
import com.snapsi.booth.data.db.MediaKind
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.data.repo.LoadedLayout
import com.snapsi.booth.data.repo.SessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** Extra values for field layers (F12 survey answers and signature, Round A). */
data class SessionExtras(val surveyAnswers: List<String> = emptyList(), val signaturePath: String? = null)

/**
 * Processing after the last shot (F10 steps 11–13): composite the shots into the layout (F09) with the
 * 75 % out-of-memory retry, write JPEG 95 + 400 px-wide thumbnail, save media rows. Gallery publishing is a
 * separate step ([publish]) that runs when the guest leaves the review screen, after any filter change.
 */
class SessionProcessor(
    private val files: AppFiles,
    private val sessions: SessionRepository,
    private val gallery: GalleryPublisher,
    private val setGalleryUri: suspend (Long, String) -> Unit,
    private val setFileInfo: suspend (Long, Long, Int, Int) -> Unit,
) {
    class ProcessingException(message: String) : Exception(message)

    suspend fun finish(
        event: Event, sessionId: String, layout: LoadedLayout, offlineLink: String?,
        filter: PhotoFilter, extras: SessionExtras = SessionExtras(),
    ): MediaEntity? {
        val session = sessions.get(sessionId) ?: throw ProcessingException("Session not found")
        val shots = sessions.shotsOf(session)
        val now = System.currentTimeMillis()
        val name = "c_" + (shots.lastOrNull()?.fileName ?: "${now}.jpg")
        val out = File(files.composites(event.id), name)
        val thumb = File(files.composites(event.id), "t_$name")
        val (w, h) = render(event, sessionId, layout, offlineLink, filter, extras, shots.map { it.path }, out, thumb, name, now)
        val composite = MediaEntity(
            sessionId = sessionId, eventId = event.id, kind = MediaKind.COMPOSITE, path = out.absolutePath,
            thumbPath = thumb.absolutePath, fileName = name, width = w, height = h, sizeBytes = out.length(),
            captureTime = now, createdAt = now,
        )
        val id = sessions.complete(sessionId, composite)
        return id?.let { composite.copy(id = it) }
    }

    /** Re-renders the composite in place with another filter (guest choice on the review screen). */
    suspend fun rerender(event: Event, composite: MediaEntity, layout: LoadedLayout, offlineLink: String?, filter: PhotoFilter, extras: SessionExtras) {
        val session = sessions.get(composite.sessionId) ?: throw ProcessingException("Session not found")
        val out = File(composite.path)
        val thumb = composite.thumbPath?.let(::File) ?: File(out.parentFile, "t_" + out.name)
        val (w, h) = render(
            event, composite.sessionId, layout, offlineLink, filter, extras, sessions.shotsOf(session).map { it.path },
            out, thumb, composite.fileName, composite.captureTime,
        )
        setFileInfo(composite.id, out.length(), w, h)
    }

    /** Publishes composite and singles to the shared gallery once (F10 step 13). Skips items already published. */
    suspend fun publish(event: Event, sessionId: String) {
        if (!event.config.capture.publishToGallery) return
        sessions.media(sessionId)
            .filter { it.galleryUri == null && it.kind in PUBLISHED_KINDS }
            .forEach { m -> gallery.publish(File(m.path), event.name, m.fileName)?.let { uri -> setGalleryUri(m.id, uri) } }
    }

    private suspend fun render(
        event: Event, sessionId: String, layout: LoadedLayout, offlineLink: String?, filter: PhotoFilter,
        extras: SessionExtras, shots: List<String>, out: File, thumb: File, name: String, now: Long,
    ): Pair<Int, Int> = withContext(Dispatchers.Default) {
        val ctx = CompositeContext(
            event.name, sessionId, name, now, offlineLink = offlineLink,
            surveyAnswers = extras.surveyAnswers, signaturePath = extras.signaturePath,
        ).withTexts(event.config.texts)
        val compositor = Compositor(layout.folder, filter)
        val provider = FileShots(shots)
        val bmp = try {
            compositor.render(layout.doc, provider, ctx, 1f)
        } catch (e: OutOfMemoryError) {
            AppLog.w("Process", "OOM compositing; retrying at 75%")
            System.gc()
            try {
                compositor.render(layout.doc, provider, ctx, 0.75f)
            } catch (e2: OutOfMemoryError) {
                throw ProcessingException("Not enough memory to create the photo")
            }
        }
        try {
            FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            val tw = 400
            val th = (bmp.height.toLong() * tw / bmp.width).toInt().coerceAtLeast(1)
            val t = Bitmap.createScaledBitmap(bmp, tw, th, true)
            FileOutputStream(thumb).use { t.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            if (t !== bmp) t.recycle()
            bmp.width to bmp.height
        } finally {
            bmp.recycle()
        }
    }

    companion object {
        val PUBLISHED_KINDS = setOf(MediaKind.COMPOSITE, MediaKind.SINGLE, MediaKind.ANIMATION, MediaKind.BOOMERANG, MediaKind.GIF, MediaKind.BOOMERANG_GIF)
    }
}
