package com.snapsi.booth.data.repo

import android.content.ContentResolver
import android.net.Uri
import androidx.room.withTransaction
import com.snapsi.booth.BuildConfig
import com.snapsi.booth.core.assets.AssetRules
import com.snapsi.booth.core.bundle.BundleAsset
import com.snapsi.booth.core.bundle.BundleEvent
import com.snapsi.booth.core.bundle.BundleManifest
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.id.Ulid
import com.snapsi.booth.core.layout.LayoutPackage
import com.snapsi.booth.core.layout.LayoutParser
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.db.AssetEntity
import com.snapsi.booth.data.db.EventAssetEntity
import com.snapsi.booth.data.db.EventEntity
import com.snapsi.booth.data.db.LayoutEntity
import com.snapsi.booth.data.db.PaymentRecordEntity
import com.snapsi.booth.data.db.ShareRecordEntity
import com.snapsi.booth.data.db.VoucherEntity
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Export and import of `.boothevent` bundles (F05, F36, D85). Media files are not included in Stage 1. */
class EventBundleIO(private val db: AppDatabase, private val files: AppFiles, private val deviceId: suspend () -> String) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private data class Records(
        val shares: List<ShareRow> = emptyList(),
        val payments: List<PaymentRow> = emptyList(),
        val vouchers: List<VoucherRow> = emptyList(),
    )

    @Serializable
    private data class ShareRow(
        val id: String, val sessionId: String, val mediaIds: String, val channel: String, val recipient: String?, val copies: Int,
        val status: String, val attempts: Int, val lastError: String?, val paymentId: String?, val createdAt: Long, val updatedAt: Long, val downloads: Int,
    )

    @Serializable
    private data class PaymentRow(
        val id: String, val sessionId: String?, val deviceId: String, val mode: String, val amount: Long, val item: String, val quantity: Int,
        val status: String, val confirmedBy: String?, val voucherCode: String?, val staffRefNote: String?, val manualOverride: Boolean,
        val createdAt: Long, val paidAt: Long?, val refundedAt: Long?, val refundReason: String?,
    )

    @Serializable
    private data class VoucherRow(val code: String, val usesTotal: Int, val usesLeft: Int, val prints: Int, val expiresAt: Long?, val createdAt: Long)

    suspend fun export(eventId: String, includeRecords: Boolean, out: File): File = withContext(Dispatchers.IO) {
        val e = db.events().get(eventId) ?: error("Event not found")
        val cfg = EventConfig.decode(e.configJson).first
        val links = db.assets().forEvent(eventId)
        val assets = links.mapNotNull { l -> db.assets().get(l.assetId)?.let { a -> l to a } }
        val layouts = cfg.layouts.layoutIds.mapNotNull { db.layouts().get(it) }.filter { !it.builtIn }
        val manifest = BundleManifest(
            exportedAt = System.currentTimeMillis(), app = "Snapsi ${BuildConfig.VERSION_NAME}",
            event = BundleEvent(e.id, e.name, e.createdAt, e.updatedAt, e.configJson),
            layoutIds = layouts.map { it.id },
            assets = assets.map { (l, a) -> BundleAsset(a.id, a.sha256, a.ext, a.mime, a.sizeBytes, a.width, a.height, a.originalName, a.category, l.role, l.sortOrder) },
            includesRecords = includeRecords,
        )
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("event.json")); zip.write(BundleManifest.encode(manifest).toByteArray()); zip.closeEntry()
            for ((_, a) in assets) {
                val f = File(files.assets, "${a.sha256}.${a.ext}")
                if (f.isFile) { zip.putNextEntry(ZipEntry("assets/${a.sha256}.${a.ext}")); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry() }
            }
            // 1.1.0: the idle image travels with the event (video/music stay in backups: they can be large).
            cfg.idle.imageFile?.let { name -> File(files.eventFiles(eventId), name) }?.takeIf { it.isFile }?.let { f ->
                zip.putNextEntry(ZipEntry("eventfiles/${f.name}")); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
            }
            for (l in layouts) {
                val dir = File(l.folder)
                dir.walkTopDown().filter { it.isFile }.forEach { f ->
                    zip.putNextEntry(ZipEntry("layouts/${l.id}/" + f.relativeTo(dir).invariantSeparatorsPath))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            if (includeRecords) {
                val rec = Records(
                    shares = db.shares().forEvent(eventId).map { ShareRow(it.id, it.sessionId, it.mediaIds, it.channel, it.recipient, it.copies, it.status, it.attempts, it.lastError, it.paymentId, it.createdAt, it.updatedAt, it.downloads) },
                    payments = db.payments().forEvent(eventId).map { PaymentRow(it.id, it.sessionId, it.deviceId, it.mode, it.amount, it.item, it.quantity, it.status, it.confirmedBy, it.voucherCode, it.staffRefNote, it.manualOverride, it.createdAt, it.paidAt, it.refundedAt, it.refundReason) },
                    vouchers = db.vouchers().forEvent(eventId).map { VoucherRow(it.code, it.usesTotal, it.usesLeft, it.prints, it.expiresAt, it.createdAt) },
                )
                zip.putNextEntry(ZipEntry("records/records.json")); zip.write(json.encodeToString(Records.serializer(), rec).toByteArray()); zip.closeEntry()
            }
        }
        AppLog.i("Bundle", "Exported event $eventId (records=$includeRecords)")
        out
    }

    sealed interface Peek {
        data class Ready(val manifest: BundleManifest, val dir: File, val exists: Boolean) : Peek
        data class Invalid(val reasons: List<String>) : Peek
    }

    /** Extracts and validates a bundle into a temp folder without touching the database ("validate everything first"). */
    suspend fun peek(resolver: ContentResolver, uri: Uri): Peek = withContext(Dispatchers.IO) {
        val dir = File(files.temp, "bundle-" + System.nanoTime()).apply { mkdirs() }
        try {
            resolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input.buffered()).use { zip ->
                    var count = 0
                    var total = 0L
                    while (true) {
                        val e = zip.nextEntry ?: break
                        if (++count > 2000) return@withContext fail(dir, "Too many files in the bundle")
                        val target = LayoutPackage.safeTarget(dir, e.name) ?: return@withContext fail(dir, "Unsafe path in bundle: ${e.name}")
                        if (e.isDirectory) { target.mkdirs(); continue }
                        target.parentFile?.mkdirs()
                        target.outputStream().use { o ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = zip.read(buf); if (n < 0) break
                                total += n
                                if (total > 500L * 1024 * 1024) return@withContext fail(dir, "Bundle larger than 500 MB")
                                o.write(buf, 0, n)
                            }
                        }
                    }
                }
            } ?: return@withContext fail(dir, "Can't open the file")
            val doc = File(dir, "event.json")
            if (!doc.isFile) return@withContext fail(dir, "event.json is missing")
            val (m, errors) = BundleManifest.decode(doc.readText())
            if (m == null) return@withContext fail(dir, *errors.toTypedArray())
            val problems = mutableListOf<String>()
            for (a in m.assets) {
                val f = File(dir, a.path)
                if (!f.isFile) problems += "Missing asset ${a.originalName}"
                else if (f.inputStream().use { AssetRules.sha256(it) } != a.sha256) problems += "Damaged asset ${a.originalName}"
            }
            for (id in m.layoutIds) {
                val ld = File(dir, "layouts/$id")
                val json = File(ld, "layout.json")
                if (!json.isFile || !File(ld, "thumbnail.png").isFile) { problems += "Layout $id is incomplete"; continue }
                val r = LayoutParser.parse(json.readText()) { rel -> LayoutPackage.safeTarget(ld, rel)?.isFile == true }
                if (!r.ok) problems += "Layout $id: " + r.errors.joinToString("; ")
            }
            if (problems.isNotEmpty()) return@withContext fail(dir, *problems.toTypedArray())
            Peek.Ready(m, dir, db.events().get(m.event.id) != null)
        } catch (e: Exception) {
            AppLog.w("Bundle", "Peek failed", e)
            fail(dir, e.message ?: "Import failed")
        }
    }

    private fun fail(dir: File, vararg reasons: String): Peek {
        dir.deleteRecursively()
        return Peek.Invalid(reasons.toList())
    }

    /** Commits a validated bundle in one transaction. [asCopy] imports under a new event id. Returns the event id. */
    suspend fun commit(peek: Peek.Ready, asCopy: Boolean): String = withContext(Dispatchers.IO) {
        val m = peek.manifest
        val now = System.currentTimeMillis()
        val eventId = if (asCopy) Ulid.next(now) else m.event.id
        try {
            // Files first (content-addressed / per-layout folders are idempotent), then rows in one transaction.
            for (a in m.assets) {
                val target = File(files.assets, "${a.sha256}.${a.ext}")
                if (!target.isFile) File(peek.dir, a.path).copyTo(target, overwrite = true)
            }
            val layoutRows = m.layoutIds.map { id ->
                val src = File(peek.dir, "layouts/$id")
                val target = files.layoutFolder(id)
                target.deleteRecursively()
                src.copyRecursively(target, overwrite = true)
                val r = LayoutParser.parse(File(target, "layout.json").readText()) { rel -> LayoutPackage.safeTarget(target, rel)?.isFile == true }
                val l = r.layout!!
                LayoutEntity(l.id, l.name, target.absolutePath, l.canvas.width, l.canvas.height, l.canvas.dpi, l.shotCount,
                    File(target, "thumbnail.png").absolutePath, l.print.media, false, now, r.warnings.joinToString("\n"))
            }
            // 1.1.0: staff files shipped with the bundle (the idle image).
            File(peek.dir, "eventfiles").listFiles()?.filter { it.isFile }?.forEach { f ->
                f.copyTo(File(files.eventFiles(eventId), f.name), overwrite = true)
            }
            val recFile = File(peek.dir, "records/records.json")
            val rec = if (m.includesRecords && recFile.isFile && !asCopy) runCatching { json.decodeFromString(Records.serializer(), recFile.readText()) }.getOrNull() else null
            val dev = deviceId()
            db.withTransaction {
                db.events().upsert(EventEntity(eventId, if (asCopy) m.event.name + " (import)" else m.event.name, m.event.createdAt, now,
                    m.app, dev, EventConfig.CURRENT_VERSION, m.event.configJson))
                db.assets().unlinkEvent(eventId)
                for (a in m.assets) {
                    val existing = db.assets().bySha(a.sha256)
                    val assetId = existing?.id ?: a.id.also {
                        db.assets().insert(AssetEntity(a.id, a.sha256, a.ext, a.mime, a.sizeBytes, a.width, a.height, a.originalName, a.category, now))
                    }
                    db.assets().link(EventAssetEntity(eventId, assetId, a.role, a.order))
                }
                layoutRows.forEach { db.layouts().upsert(it) }
                rec?.let { r ->
                    r.shares.forEach { s -> db.shares().upsert(ShareRecordEntity(s.id, eventId, s.sessionId, s.mediaIds, s.channel, s.recipient, s.copies, s.status, s.attempts, null, s.lastError, s.paymentId, s.createdAt, s.updatedAt, s.downloads, mediaDeleted = true)) }
                    r.payments.forEach { p -> db.payments().upsert(PaymentRecordEntity(p.id, eventId, p.sessionId, p.deviceId, p.mode, p.amount, p.item, p.quantity, p.status, p.confirmedBy, p.voucherCode, null, p.staffRefNote, p.manualOverride, p.createdAt, p.paidAt, p.refundedAt, p.refundReason)) }
                    db.vouchers().insertAll(r.vouchers.map { v -> VoucherEntity(v.code, eventId, v.usesTotal, v.usesLeft, v.prints, v.expiresAt, v.createdAt) })
                }
            }
            AppLog.i("Bundle", "Imported event $eventId (copy=$asCopy)")
            eventId
        } finally {
            peek.dir.deleteRecursively()
        }
    }
}
