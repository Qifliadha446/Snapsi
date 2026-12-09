package com.snapsi.booth.data.repo

import android.content.Context
import android.os.Build
import androidx.room.withTransaction
import com.snapsi.booth.BuildConfig
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.db.ShareStatus
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.settings.DeviceSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Storage use, diagnostics, media deletion and the ordered, resumable full reset (F36). */
class DataManager(
    private val context: Context,
    private val db: AppDatabase,
    private val files: AppFiles,
    private val settings: DeviceSettings,
) {
    data class EventUsage(val eventId: String, val name: String, val mediaBytes: Long, val sessions: Int, val pendingPrints: Int, val pendingPayments: Int)

    suspend fun usage(): List<EventUsage> = withContext(Dispatchers.IO) {
        db.events().all().map { e ->
            EventUsage(
                e.id, e.name, AppFiles.sizeOf(files.eventMedia(e.id)),
                db.sessions().completedCount(e.id),
                db.shares().forEvent(e.id).count { it.channel == "print" && (it.status == ShareStatus.PENDING || it.status == ShareStatus.IN_PROGRESS) },
                db.payments().blockingCount(e.id),
            )
        }
    }

    suspend fun assetBytes(): Long = withContext(Dispatchers.IO) { AppFiles.sizeOf(files.assets) + AppFiles.sizeOf(files.layouts) }

    /** Deletes one event's media files and sessions; records stay and are marked "media deleted" (F36). */
    suspend fun deleteEventMedia(eventId: String): Int = withContext(Dispatchers.IO) {
        val count = db.sessions().forEvent(eventId).size
        db.withTransaction {
            db.media().deleteEvent(eventId)
            db.sessions().deleteForEvent(eventId)
            db.shareTokens().deleteEvent(eventId)
            db.shares().markEventMediaDeleted(eventId)
        }
        files.eventMedia(eventId).deleteRecursively()
        AppLog.i("Data", "Deleted media of event $eventId ($count sessions)")
        count
    }

    /** Records and payments created since the last export (the unsynced warning before a reset, F36). */
    suspend fun unexportedCount(since: Long): Int = withContext(Dispatchers.IO) {
        db.shares().all().count { it.createdAt > since } + db.payments().all().count { it.createdAt > since }
    }

    /** Zip of the last 7 days of logs (masked), device/app info, settings without secrets, record counts (F36). */
    suspend fun exportDiagnostics(): File = withContext(Dispatchers.IO) {
        val s = settings.current()
        val info = buildJsonObject {
            put("app", BuildConfig.VERSION_NAME)
            put("versionCode", BuildConfig.VERSION_CODE)
            put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("android", Build.VERSION.RELEASE)
            put("sdk", Build.VERSION.SDK_INT)
            put("deviceId", s.deviceId)
            put("deviceName", s.deviceName)
            put("activeEvent", s.activeEventId ?: "")
            put("locked", s.locked)
            put("pinSet", s.hasPin)
            put("printerSetUp", s.printer.isSetUp)
            put("printerName", s.printer.name)
            put("paperDots", s.printer.paperDots)
            put("tuning", Json.encodeToString(com.snapsi.booth.core.print.ThermalTuning.serializer(), s.printer.tuning))
            put("wifiSsidSet", s.wifiSsid.isNotBlank())
            put("qrisSet", s.qrisSealed != null)
            put("events", db.events().count())
            put("shareRecords", db.shares().all().size)
            put("paymentRecords", db.payments().all().size)
            put("freeBytes", files.freeBytes())
        }
        val out = File(files.exports, "snapsi-diagnostics.zip")
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("info.json")); zip.write(info.toString().toByteArray()); zip.closeEntry()
            AppLog.files().forEach { f ->
                zip.putNextEntry(ZipEntry("logs/${f.name}")); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
            }
        }
        out
    }

    /**
     * Reset app data (F36), in order: stop workers (by the caller), database, files, settings (keeping the device id).
     * A "reset pending" flag makes start-up finish an interrupted reset.
     */
    suspend fun resetAll() = withContext(Dispatchers.IO) {
        settings.setResetPending(true)
        AppLog.w("Data", "Reset app data started")
        db.clearAllTables()
        listOf(files.media, files.assets, files.layouts, files.cache).forEach { dir -> dir.listFiles()?.forEach { it.deleteRecursively() } }
        files.logs.listFiles()?.forEach { it.delete() }
        settings.resetKeepingDeviceId()
        AppLog.i("Data", "Reset app data finished")
    }
}
