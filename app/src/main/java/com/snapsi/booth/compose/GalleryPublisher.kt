package com.snapsi.booth.compose

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Publishes finished media to the shared gallery under Pictures/Snapsi/<event> (F10, D36):
 * pending-then-publish insert on Android 10+, legacy file copy + media scanner on 8–9.
 */
class GalleryPublisher(private val context: Context) {

    suspend fun publish(file: File, eventName: String, displayName: String): String? = withContext(Dispatchers.IO) {
        val folder = "Snapsi/" + safeFolder(eventName)
        val mime = com.snapsi.booth.core.http.HttpRouting.mimeFor(displayName).takeIf { it != "application/octet-stream" } ?: "image/jpeg"
        val video = mime.startsWith("video/")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + folder)
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val collection = if (video) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val uri = resolver.insert(collection, values)
                    ?: return@withContext null
                resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri.toString()
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), folder).apply { mkdirs() }
                val out = File(dir, displayName)
                file.copyTo(out, overwrite = true)
                MediaScannerConnection.scanFile(context, arrayOf(out.absolutePath), arrayOf(mime), null)
                out.toURI().toString()
            }
        } catch (e: Exception) {
            AppLog.w("Gallery", "Publish failed", e)
            null
        }
    }

    companion object {
        fun safeFolder(name: String): String =
            name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifEmpty { "Event" }.take(60)
    }
}
