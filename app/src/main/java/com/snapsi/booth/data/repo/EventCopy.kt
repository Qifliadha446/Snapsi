package com.snapsi.booth.data.repo

import androidx.room.withTransaction
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.setup.EventSetup
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 1.1.0 "Salin dari acara sebelumnya" and Duplikat (D164): copies an event's setup — config groups
 * ([EventSetup.copyFrom]), asset links (backdrop) and its staff files (idle video/image, music, voice) — into
 * another event. Records, sessions, payments, vouchers, survey answers and photos are never copied.
 */
class EventCopy(private val db: AppDatabase, private val files: AppFiles) {

    /** Copies [sourceId]'s setup into the existing event [targetId]; false when either event is missing. */
    suspend fun copySetup(sourceId: String, targetId: String): Boolean = withContext(Dispatchers.IO) {
        if (sourceId == targetId) return@withContext false
        val src = db.events().get(sourceId) ?: return@withContext false
        val dst = db.events().get(targetId) ?: return@withContext false
        val next = EventSetup.copyFrom(EventConfig.decode(dst.configJson).first, EventConfig.decode(src.configJson).first)
        copyFiles(sourceId, targetId)
        db.withTransaction {
            db.events().upsert(
                dst.copy(configJson = EventConfig.encode(next), settingsVersion = EventConfig.CURRENT_VERSION, updatedAt = System.currentTimeMillis()),
            )
            db.assets().unlinkEvent(targetId)
            db.assets().forEvent(sourceId).forEach { db.assets().link(it.copy(eventId = targetId)) }
        }
        AppLog.i("Event", "Copied setup of $sourceId into $targetId")
        true
    }

    /** The staff files of an event (same names, so the copied config finds them). */
    fun copyFiles(sourceId: String, targetId: String) {
        val from = files.eventFiles(sourceId)
        val to = files.eventFiles(targetId)
        from.listFiles()?.filter { it.isFile }?.forEach { f ->
            runCatching { f.copyTo(File(to, f.name), overwrite = true) }.onFailure { AppLog.w("Event", "Copy ${f.name} failed", it) }
        }
    }
}
