package com.snapsi.booth.data.repo

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import com.snapsi.booth.core.assets.AssetRules
import com.snapsi.booth.core.id.Ulid
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.db.AssetEntity
import com.snapsi.booth.data.db.EventAssetEntity
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** Content-addressed asset store with local import, integrity check and cleanup (F05). */
class AssetRepository(private val db: AppDatabase, private val files: AppFiles) {
    private val dao = db.assets()

    class ImportError(val reason: String) : Exception(reason)

    data class Problem(val asset: AssetEntity?, val role: String, val missing: Boolean)

    fun fileOf(a: AssetEntity): File = File(files.assets, "${a.sha256}.${a.ext}")

    suspend fun get(id: String): AssetEntity? = dao.get(id)

    /** Imports one picked file into the store and attaches it to the event under [role] (replacing that role). */
    suspend fun import(resolver: ContentResolver, uri: Uri, eventId: String, role: String, category: AssetRules.Category): Result<AssetEntity> = withContext(Dispatchers.IO) {
        val tmp = File(files.temp, "asset-" + System.nanoTime())
        try {
            val name = displayName(resolver, uri) ?: "file"
            val head = resolver.openInputStream(uri)?.use { s -> ByteArray(16).also { s.read(it) } } ?: throw ImportError("Can't open the file")
            val type = AssetRules.sniff(head)
            val (sha0, size0) = resolver.openInputStream(uri)!!.use { input -> FileOutputStream(tmp).use { AssetRules.copyHashing(input, it) } }
            var sha = sha0
            var size = size0
            var w: Int? = null
            var h: Int? = null
            if (category != AssetRules.Category.FONT) {
                val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(tmp.path, b)
                if (b.outWidth <= 0) throw ImportError("The image is damaged or not supported")
                w = b.outWidth; h = b.outHeight
            }
            when (val c = AssetRules.check(category, type, size, w, h)) {
                is AssetRules.Check.WrongType -> throw ImportError("Wrong file type (${c.found ?: "unknown"})")
                is AssetRules.Check.TooLarge -> throw ImportError("File too large (max ${c.max / 1024 / 1024} MB)")
                is AssetRules.Check.TooManyPixels -> throw ImportError("Image too large (${c.longEdge} px; max ${AssetRules.MAX_LONG_EDGE})")
                AssetRules.Check.Ok -> Unit
            }
            var ext = type!!
            // Huge backgrounds are downscaled to 4,096 px on the long edge (F05 edge cases).
            if (w != null && h != null && AssetRules.needsDownscale(w, h)) {
                var sample = 1
                while (maxOf(w, h) / (sample * 2) >= AssetRules.DOWNSCALE_TO) sample *= 2
                val bmp = BitmapFactory.decodeFile(tmp.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: throw ImportError("The image is damaged")
                val scale = AssetRules.DOWNSCALE_TO.toFloat() / maxOf(bmp.width, bmp.height)
                val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
                val fmt = if (ext == "png") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                if (ext == "webp") ext = "jpg"
                FileOutputStream(tmp).use { scaled.compress(fmt, 92, it) }
                w = scaled.width; h = scaled.height
                if (scaled !== bmp) scaled.recycle()
                bmp.recycle()
                tmp.inputStream().use { sha = AssetRules.sha256(it) }
                size = tmp.length()
            }
            val existing = dao.bySha(sha)
            val asset = existing ?: AssetEntity(Ulid.next(), sha, ext, AssetRules.mimeOf(ext), size, w, h, name, category.key, System.currentTimeMillis())
            val target = File(files.assets, "$sha.$ext")
            if (!target.isFile || target.length() != size) {
                if (!tmp.renameTo(target)) { tmp.copyTo(target, overwrite = true) }
            }
            db.withTransaction {
                if (existing == null) dao.insert(asset)
                dao.unlinkRole(eventId, role)
                dao.link(EventAssetEntity(eventId, asset.id, role, 0))
            }
            AppLog.i("Assets", "Imported ${asset.id} as $role (${if (existing != null) "dedupe" else "new"})")
            Result.success(asset)
        } catch (e: ImportError) {
            Result.failure(e)
        } catch (e: java.io.IOException) {
            AppLog.w("Assets", "Import failed", e)
            Result.failure(ImportError(if (files.freeBytes() < 5_000_000) "Storage full" else (e.message ?: "Import failed")))
        } finally {
            tmp.delete()
        }
    }

    suspend fun unlink(eventId: String, role: String) = dao.unlinkRole(eventId, role)

    suspend fun forRole(eventId: String, role: String): AssetEntity? =
        dao.forEvent(eventId).firstOrNull { it.role == role }?.let { dao.get(it.assetId) }

    /**
     * Integrity check (F05): quick = file exists and size matches; full = re-hash every file.
     * Returns the problems (empty = ready).
     */
    suspend fun check(eventId: String, full: Boolean): List<Problem> = withContext(Dispatchers.IO) {
        dao.forEvent(eventId).mapNotNull { link ->
            val a = dao.get(link.assetId) ?: return@mapNotNull Problem(null, link.role, true)
            val f = fileOf(a)
            when {
                !f.isFile || f.length() != a.sizeBytes -> Problem(a, link.role, true)
                full && f.inputStream().use { AssetRules.sha256(it) } != a.sha256 -> Problem(a, link.role, false)
                else -> null
            }
        }
    }

    /** Deletes assets nothing references (after a 24 h grace period) and temp files older than 1 h (F05 Cleanup). */
    suspend fun garbageCollect(now: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        val used = dao.allLinks().map { it.assetId }.toSet()
        dao.all().filter { it.id !in used && now - it.importedAt > 24 * 3_600_000L }.forEach { a ->
            fileOf(a).delete()
            dao.delete(a.id)
            AppLog.i("Assets", "GC removed ${a.id}")
        }
        files.temp.listFiles()?.filter { now - it.lastModified() > 3_600_000L }?.forEach { it.deleteRecursively() }
    }

    private fun displayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()

    companion object {
        const val ROLE_BACKDROP = "welcome.background"
    }
}
