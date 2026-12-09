package com.snapsi.booth.data.files

import android.content.Context
import android.os.StatFs
import java.io.File

/** App-private folder layout (F10 locations, F05 asset store). */
class AppFiles(context: Context) {
    val root: File = context.filesDir
    val cache: File = context.cacheDir

    val media: File get() = dir(root, "media")
    val assets: File get() = dir(root, "assets")
    val layouts: File get() = dir(root, "layouts")
    val logs: File get() = dir(root, "logs")
    val temp: File get() = dir(cache, "temp")
    val exports: File get() = dir(cache, "exports")

    fun originals(eventId: String) = dir(media, "$eventId/originals")
    fun thumbs(eventId: String) = dir(media, "$eventId/thumbs")
    fun composites(eventId: String) = dir(media, "$eventId/composites")
    fun animations(eventId: String) = dir(media, "$eventId/animations")
    fun signatures(eventId: String) = dir(media, "$eventId/signatures")
    fun signatureFile(eventId: String, sessionId: String) = File(signatures(eventId), "sig_$sessionId.png")
    fun eventMedia(eventId: String) = File(media, eventId)
    fun sessionTemp(): File = dir(temp, "session")
    fun layoutFolder(layoutId: String) = File(layouts, layoutId)

    /** Per-event staff files (Round C/D): idle video, idle music, recorded countdown voice. */
    fun eventFiles(eventId: String) = dir(root, "eventfiles/$eventId")

    /** Free bytes on the app's internal storage (F10: StatFs). */
    fun freeBytes(): Long = runCatching { StatFs(root.absolutePath).availableBytes }.getOrDefault(0L)

    fun totalBytes(): Long = runCatching { StatFs(root.absolutePath).totalBytes }.getOrDefault(0L)

    private fun dir(parent: File, name: String): File = File(parent, name).apply { mkdirs() }

    companion object {
        const val CAPTURE_MIN_FREE = 50L * 1024 * 1024
        const val STARTUP_WARN_FREE = 200L * 1024 * 1024

        fun sizeOf(f: File): Long = if (!f.exists()) 0 else if (f.isFile) f.length() else (f.listFiles()?.sumOf { sizeOf(it) } ?: 0)
    }
}
