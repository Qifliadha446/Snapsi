package com.snapsi.booth.data.repo

import com.snapsi.booth.BuildConfig
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.id.Ulid
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.db.EventEntity
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.settings.DeviceSettings
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** An event row with its decoded configuration. */
data class Event(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val config: EventConfig,
)

/** Local event management (F03): create, list, edit, duplicate, delete, choose active. */
class EventRepository(
    private val db: AppDatabase,
    private val settings: DeviceSettings,
    private val files: AppFiles,
) {
    private val dao = db.events()
    private val copier = EventCopy(db, files)

    val events: Flow<List<Event>> = dao.observeAll().map { list -> list.map { it.toEvent() } }

    fun observe(id: String): Flow<Event?> = dao.observe(id).map { it?.toEvent() }

    suspend fun get(id: String): Event? = dao.get(id)?.toEvent()

    suspend fun all(): List<Event> = dao.all().map { it.toEvent() }

    suspend fun count(): Int = dao.count()

    suspend fun create(name: String, config: EventConfig = EventConfig.newEventDefaults()): Event {
        val now = System.currentTimeMillis()
        val deviceId = settings.current().deviceId
        val entity = EventEntity(
            id = Ulid.next(now),
            name = name.trim(),
            createdAt = now,
            updatedAt = now,
            appVersion = "Snapsi ${BuildConfig.VERSION_NAME}",
            deviceId = deviceId,
            settingsVersion = EventConfig.CURRENT_VERSION,
            configJson = EventConfig.encode(config),
        )
        dao.upsert(entity)
        AppLog.i("Event", "Created event ${entity.id}")
        return entity.toEvent()
    }

    suspend fun rename(id: String, name: String) {
        val e = dao.get(id) ?: return
        dao.upsert(e.copy(name = name.trim(), updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateConfig(id: String, transform: (EventConfig) -> EventConfig) {
        db.withTransaction {
            val e = dao.get(id) ?: return@withTransaction
            val (cfg, _) = EventConfig.decode(e.configJson)
            val next = transform(cfg).sanitised()
            dao.upsert(
                e.copy(
                    configJson = EventConfig.encode(next),
                    settingsVersion = EventConfig.CURRENT_VERSION,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    /**
     * Copies all configuration and asset references under a new id and name (F03 step 6). 1.1.0: also the event's
     * staff files (idle video/image, music, voice), and the copy starts a fresh "Siapkan acara" guide.
     */
    suspend fun duplicate(id: String, newName: String): Event? {
        val src = dao.get(id) ?: return null
        val now = System.currentTimeMillis()
        val cfg = EventConfig.decode(src.configJson).first
        val copy = src.copy(
            id = Ulid.next(now), name = newName.trim(), createdAt = now, updatedAt = now,
            settingsVersion = EventConfig.CURRENT_VERSION, configJson = EventConfig.encode(com.snapsi.booth.core.setup.EventSetup.copyFrom(cfg, cfg)),
        )
        copier.copyFiles(id, copy.id)
        db.withTransaction {
            dao.upsert(copy)
            db.assets().forEvent(id).forEach { db.assets().link(it.copy(eventId = copy.id)) }
        }
        return copy.toEvent()
    }

    /** 1.1.0 "Salin dari acara sebelumnya": [sourceId]'s setup into [targetId] (no records or photos). */
    suspend fun copySetup(sourceId: String, targetId: String): Boolean = copier.copySetup(sourceId, targetId)

    /**
     * Deletes the event row and its asset links. With [deleteMedia] also its sessions, media files and
     * records (D12). Returns false when records must be kept because a payment is still open (F32).
     */
    suspend fun delete(id: String, deleteMedia: Boolean): Boolean {
        if (deleteMedia && db.payments().blockingCount(id) > 0) return false
        db.withTransaction {
            dao.delete(id)
            db.assets().unlinkEvent(id)
            if (deleteMedia) {
                db.media().deleteEvent(id)
                db.sessions().deleteForEvent(id)
                db.shares().deleteForEvent(id)
                db.payments().deleteForEvent(id)
                db.printUsage().deleteForEvent(id)
                db.vouchers().deleteForEvent(id)
                db.shareTokens().deleteEvent(id)
                db.survey().deleteForEvent(id)
            }
        }
        if (deleteMedia) files.eventMedia(id).deleteRecursively()
        if (settings.current().activeEventId == id) settings.setActiveEvent(null)
        AppLog.i("Event", "Deleted event $id (media=$deleteMedia)")
        return true
    }

    suspend fun setActive(id: String?) = settings.setActiveEvent(id)

    private fun EventEntity.toEvent(): Event {
        val (cfg, fellBack) = EventConfig.decode(configJson)
        if (fellBack) AppLog.w("Event", "Config of $id unreadable or newer (v$settingsVersion); using defaults")
        return Event(id, name, createdAt, updatedAt, cfg)
    }
}
