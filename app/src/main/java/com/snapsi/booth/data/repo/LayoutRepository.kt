package com.snapsi.booth.data.repo

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import com.snapsi.booth.compose.Compositor
import com.snapsi.booth.compose.PlaceholderShots
import com.snapsi.booth.core.layout.BoothLayout
import com.snapsi.booth.core.layout.BuiltInLayouts
import com.snapsi.booth.core.layout.CompositeContext
import com.snapsi.booth.core.layout.LayoutPackage
import com.snapsi.booth.core.layout.LayoutParser
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.db.LayoutEntity
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** A layout ready for capture and compositing. */
data class LoadedLayout(val entity: LayoutEntity, val doc: BoothLayout) {
    val id: String get() = entity.id
    val shotCount: Int get() = doc.shotCount
    val folder: File get() = File(entity.folder)
}

/** Installed layouts: built-ins, `.boothlayout` import, per-event lists (F09, F05 layout category). */
class LayoutRepository(private val db: AppDatabase, private val files: AppFiles) {
    private val dao = db.layouts()
    private val installLock = Mutex()

    val all: Flow<List<LayoutEntity>> = dao.observeAll()

    suspend fun allNow(): List<LayoutEntity> = dao.all()

    /** Installs or refreshes the bundled layouts (D40). Idempotent. */
    suspend fun ensureBuiltIns() = installLock.withLock {
        withContext(Dispatchers.IO) {
            for ((id, json) in BuiltInLayouts.ALL) {
                val existing = dao.get(id)
                val folder = files.layoutFolder(id)
                val doc = File(folder, "layout.json")
                val thumb = File(folder, "thumbnail.png")
                if (existing != null && doc.isFile && thumb.isFile && doc.readText() == json) continue
                folder.mkdirs()
                doc.writeText(json)
                val parsed = LayoutParser.parse(json)
                val layout = parsed.layout ?: error("Built-in layout $id invalid: ${parsed.errors}")
                writeThumbnail(layout, folder, thumb)
                dao.upsert(entityFor(layout, folder, thumb, builtIn = true, warnings = parsed.warnings))
            }
        }
    }

    /** Imports a `.boothlayout` package from the system picker (F09-layout-format import rules). */
    suspend fun import(resolver: ContentResolver, uri: Uri): Result<LayoutEntity> = withContext(Dispatchers.IO) {
        val tmp = File(files.temp, "import-" + System.nanoTime())
        try {
            val size = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            if (size > LayoutPackage.MAX_BYTES) throw LayoutPackage.ImportException("Package is larger than 50 MB")
            val extracted = resolver.openInputStream(uri)?.use { LayoutPackage.extract(it, tmp) }
                ?: throw LayoutPackage.ImportException("Can't open the file")
            val layout = extracted.layout
            val target = files.layoutFolder(layout.id)
            if (dao.get(layout.id)?.builtIn == true) throw LayoutPackage.ImportException("This id belongs to a built-in layout")
            target.deleteRecursively()
            if (!tmp.renameTo(target)) {
                tmp.copyRecursively(target, overwrite = true)
                tmp.deleteRecursively()
            }
            val entity = entityFor(layout, target, File(target, "thumbnail.png"), builtIn = false, warnings = extracted.warnings)
            dao.upsert(entity)
            AppLog.i("Layout", "Imported ${layout.id} '${layout.name}' (${extracted.warnings.size} warnings)")
            Result.success(entity)
        } catch (e: Exception) {
            tmp.deleteRecursively()
            AppLog.w("Layout", "Import failed", e)
            Result.failure(e)
        }
    }

    /**
     * Saves an imported frame (Round C2) as a normal layout package: `layout.json`, the frame image as an asset
     * (`frame.png` keeps transparency, otherwise `frame.jpg`) and a rendered thumbnail. [frame] is already scaled
     * to its final size. Returns the new layout row.
     */
    suspend fun saveFrame(
        name: String, frame: Bitmap, png: Boolean, slots: List<com.snapsi.booth.core.frame.SlotBox>, frameOnTop: Boolean,
    ): Result<LayoutEntity> = withContext(Dispatchers.IO) {
        val id = java.util.UUID.randomUUID().toString()
        val folder = files.layoutFolder(id)
        try {
            folder.mkdirs()
            val src = if (png) "frame.png" else "frame.jpg"
            FileOutputStream(File(folder, src)).use {
                frame.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, if (png) 100 else 95, it)
            }
            val json = com.snapsi.booth.core.frame.FrameLayoutBuilder.build(id, name.ifBlank { "Frame" }, frame.width, frame.height, src, slots, frameOnTop)
            File(folder, "layout.json").writeText(json)
            val parsed = LayoutParser.parse(json) { rel -> LayoutPackage.safeTarget(folder, rel)?.isFile == true }
            val layout = parsed.layout ?: throw LayoutPackage.ImportException(parsed.errors.joinToString("; "))
            val thumb = File(folder, "thumbnail.png")
            writeThumbnail(layout, folder, thumb)
            val entity = entityFor(layout, folder, thumb, builtIn = false, warnings = parsed.warnings)
            dao.upsert(entity)
            AppLog.i("Layout", "Frame saved as layout $id '${layout.name}' (${slots.size} photos, frame ${if (frameOnTop) "on top" else "below"})")
            Result.success(entity)
        } catch (e: Exception) {
            folder.deleteRecursively()
            AppLog.w("Layout", "Saving frame failed", e)
            Result.failure(e)
        }
    }

    /** Zips a layout's folder as a `.boothlayout` file in the exports folder (for sharing to another booth). */
    suspend fun exportPackage(id: String): File? = withContext(Dispatchers.IO) {
        val e = dao.get(id) ?: return@withContext null
        val folder = File(e.folder)
        if (!File(folder, "layout.json").isFile) return@withContext null
        val safe = e.name.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "layout" }
        val out = File(files.exports, "$safe.boothlayout")
        java.util.zip.ZipOutputStream(FileOutputStream(out)).use { zip ->
            folder.walkTopDown().filter { it.isFile }.forEach { f ->
                zip.putNextEntry(java.util.zip.ZipEntry(f.relativeTo(folder).invariantSeparatorsPath))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        out
    }

    suspend fun load(id: String): LoadedLayout? = withContext(Dispatchers.IO) {
        val e = dao.get(id) ?: return@withContext null
        val doc = File(e.folder, "layout.json")
        if (!doc.isFile) return@withContext null
        val folder = File(e.folder)
        val parsed = LayoutParser.parse(doc.readText()) { rel -> LayoutPackage.safeTarget(folder, rel)?.isFile == true }
        if (!parsed.ok) throw IllegalStateException(parsed.errors.joinToString("; "))
        LoadedLayout(e, parsed.layout!!)
    }

    /** The event's layouts in order; missing ones are skipped. */
    suspend fun forEvent(event: Event): List<LayoutEntity> {
        val ids = event.config.layouts.layoutIds
        if (ids.isEmpty()) return emptyList()
        val byId = dao.getMany(ids).associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    /** Deletes an imported layout's files and row. Built-ins can't be deleted. */
    suspend fun delete(id: String): Boolean {
        val e = dao.get(id) ?: return false
        if (e.builtIn) return false
        dao.delete(id)
        File(e.folder).deleteRecursively()
        return true
    }

    private fun entityFor(layout: BoothLayout, folder: File, thumb: File, builtIn: Boolean, warnings: List<String>) = LayoutEntity(
        id = layout.id, name = layout.name, folder = folder.absolutePath,
        width = layout.canvas.width, height = layout.canvas.height, dpi = layout.canvas.dpi,
        shotCount = layout.shotCount, thumbPath = thumb.absolutePath, media = layout.print.media,
        builtIn = builtIn, importedAt = System.currentTimeMillis(), warnings = warnings.joinToString("\n"),
    )

    private fun writeThumbnail(layout: BoothLayout, folder: File, out: File) {
        val scale = (600f / maxOf(layout.canvas.width, layout.canvas.height)).coerceAtMost(1f)
        val ctx = CompositeContext("Event name", "session", "photo.jpg", System.currentTimeMillis(), offlineLink = "http://192.168.1.10:8080/s/preview")
        val bmp = Compositor(folder).render(layout, PlaceholderShots, ctx, scale)
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
    }
}
