package com.snapsi.booth.data.repo

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Staff media files per event (Round C/D): the idle video, idle music and a recorded countdown voice; 1.1.0 adds the
 * idle image. Files are copied into `files/eventfiles/<eventId>/` and checked (MediaMetadataRetriever, or the image
 * header for pictures) before they are used. The folder travels with backups; the idle image also with event export.
 */
class EventFileStore(private val context: Context, private val files: AppFiles) {
    enum class Kind(val prefix: String, val video: Boolean, val maxBytes: Long, val image: Boolean = false) {
        IDLE_VIDEO("idle", true, 500L * 1024 * 1024),
        IDLE_MUSIC("music", false, 60L * 1024 * 1024),
        COUNTDOWN_VOICE("voice", false, 10L * 1024 * 1024),
        IDLE_IMAGE("idleimage", false, 40L * 1024 * 1024, image = true),
    }

    class ImportException(message: String) : Exception(message)

    fun file(eventId: String, name: String?): File? = name?.let { File(files.eventFiles(eventId), it) }?.takeIf { it.isFile }

    /** Copies [uri] in, checks it plays as the right kind, returns the stored file name. The old file is not touched. */
    suspend fun import(eventId: String, uri: Uri, kind: Kind): Result<String> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val dir = files.eventFiles(eventId)
        val mime = resolver.getType(uri)
        if (kind.image && mime != null && mime !in IMAGE_MIMES) {
            return@withContext Result.failure(ImportException("Choose a JPG or PNG image"))
        }
        val ext = extensionFor(mime, kind)
        val out = File(dir, "${kind.prefix}_${System.currentTimeMillis()}.$ext")
        try {
            val size = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            if (size > kind.maxBytes) throw ImportException("File is larger than ${kind.maxBytes / (1024 * 1024)} MB")
            val free = files.freeBytes()
            if (free > 0 && free < size.coerceAtLeast(0) + AppFiles.CAPTURE_MIN_FREE) throw ImportException("Not enough free storage")
            resolver.openInputStream(uri)?.use { input -> out.outputStream().use { input.copyTo(it, 64 * 1024) } }
                ?: throw ImportException("Can't open the file")
            check(out, kind)
            AppLog.i("EventFiles", "Imported ${kind.name} for event $eventId (${out.length()} bytes)")
            Result.success(out.name)
        } catch (e: Exception) {
            out.delete()
            AppLog.w("EventFiles", "Import ${kind.name} failed", e)
            Result.failure(e)
        }
    }

    fun delete(eventId: String, name: String?) {
        file(eventId, name)?.delete()
    }

    private fun check(f: File, kind: Kind) {
        if (kind.image) {
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(f.path, o)
            if (o.outWidth <= 0 || o.outHeight <= 0) throw ImportException("This image can't be read")
            if (o.outMimeType != null && o.outMimeType !in IMAGE_MIMES) throw ImportException("Choose a JPG or PNG image")
            return
        }
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(f.path)
            val hasVideo = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            val hasAudio = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            val duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (kind.video && !hasVideo) throw ImportException("This file has no video")
            if (!kind.video && !hasAudio) throw ImportException("This file has no sound")
            if (duration <= 0) throw ImportException("Can't read the length of this file")
        } catch (e: ImportException) {
            throw e
        } catch (e: Exception) {
            throw ImportException("This file can't be played on this device")
        } finally {
            runCatching { r.release() }
        }
    }

    private fun extensionFor(mime: String?, kind: Kind): String = when {
        kind.image -> if (mime == "image/png") "png" else "jpg"
        kind.video -> "mp4"
        mime == "audio/mpeg" -> "mp3"
        mime == "audio/mp4" || mime == "audio/aac" || mime == "audio/x-m4a" -> "m4a"
        mime == "audio/ogg" -> "ogg"
        mime == "audio/wav" || mime == "audio/x-wav" -> "wav"
        else -> "mp3"
    }

    companion object {
        /** 1.1.0 idle image: JPG or PNG only. */
        val IMAGE_MIMES = setOf("image/jpeg", "image/jpg", "image/png")
    }
}
