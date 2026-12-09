package com.snapsi.booth.data.repo

import com.snapsi.booth.camera.ShotFile
import com.snapsi.booth.core.id.SessionId
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.db.MediaEntity
import com.snapsi.booth.data.db.MediaKind
import com.snapsi.booth.data.db.SessionEntity
import com.snapsi.booth.data.db.SessionState
import com.snapsi.booth.data.files.AppLog
import androidx.room.withTransaction
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** Guest sessions and their media (F10 steps 2, 9, 13, 15). */
/** [signatureOf] locates a session's signature PNG (F12) so discarding a session removes it too. */
class SessionRepository(private val db: AppDatabase, private val signatureOf: (eventId: String, sessionId: String) -> File? = { _, _ -> null }) {
    private val json = Json { ignoreUnknownKeys = true }
    private val listSer = ListSerializer(ShotFile.serializer())

    suspend fun start(
        eventId: String, layoutId: String?, shotCount: Int, mode: String, paymentId: String?, retakeCount: Int = 0,
        pkg: com.snapsi.booth.core.event.PricePackage? = null,
    ): SessionEntity {
        val now = System.currentTimeMillis()
        val s = SessionEntity(
            SessionId.next(), eventId, layoutId, mode, SessionState.IN_PROGRESS, shotCount, "[]", paymentId, now, now, retakeCount,
            packageId = pkg?.id, packageName = pkg?.name, packagePrice = pkg?.price ?: 0, packagePrints = pkg?.prints ?: 0,
        )
        db.sessions().upsert(s)
        AppLog.i("Session", "Started ${s.id} for event $eventId ($shotCount shots)")
        return s
    }

    suspend fun get(id: String): SessionEntity? = db.sessions().get(id)

    fun shotsOf(s: SessionEntity): List<ShotFile> = runCatching { json.decodeFromString(listSer, s.capturedJson) }.getOrDefault(emptyList())

    /** Saves the captured list after each shot, so it survives the process being killed (F10 step 9). */
    suspend fun addShot(sessionId: String, shot: ShotFile) {
        val s = db.sessions().get(sessionId) ?: return
        val list = shotsOf(s) + shot
        db.sessions().upsert(s.copy(capturedJson = json.encodeToString(listSer, list), updatedAt = System.currentTimeMillis()))
    }

    /** Restart: deletes the shots taken so far and empties the list. */
    suspend fun clearShots(sessionId: String) {
        val s = db.sessions().get(sessionId) ?: return
        shotsOf(s).forEach { deleteShotFiles(it) }
        db.sessions().upsert(s.copy(capturedJson = "[]", updatedAt = System.currentTimeMillis()))
    }

    suspend fun setLayout(sessionId: String, layoutId: String?, shotCount: Int) {
        val s = db.sessions().get(sessionId) ?: return
        db.sessions().upsert(s.copy(layoutId = layoutId, shotCount = shotCount, updatedAt = System.currentTimeMillis()))
    }

    suspend fun inProgress(): List<SessionEntity> = db.sessions().inProgress()

    suspend fun forEvent(eventId: String): List<SessionEntity> = db.sessions().forEvent(eventId)

    /**
     * Writes the media rows (F10 step 13). One file per shot is registered as both original and single (D32).
     * Returns the inserted composite id, if any.
     */
    suspend fun complete(sessionId: String, composite: MediaEntity?): Long? = db.withTransaction {
        val s = db.sessions().get(sessionId) ?: return@withTransaction null
        val now = System.currentTimeMillis()
        shotsOf(s).forEachIndexed { i, shot ->
            for (kind in listOf(MediaKind.ORIGINAL, MediaKind.SINGLE)) {
                db.media().insert(
                    MediaEntity(
                        sessionId = s.id, eventId = s.eventId, kind = kind, path = shot.path, thumbPath = shot.thumbPath,
                        fileName = shot.fileName, width = shot.width, height = shot.height, sizeBytes = shot.sizeBytes,
                        shotIndex = i + 1, captureTime = shot.captureTime, createdAt = now,
                    ),
                )
            }
        }
        val compositeId = composite?.let { db.media().insert(it.copy(sessionId = s.id, eventId = s.eventId, createdAt = now)) }
        db.sessions().upsert(s.copy(state = SessionState.COMPLETED, updatedAt = now))
        compositeId
    }

    /** GIF/boomerang sessions: inserts the animation media rows and completes the session. */
    suspend fun completeAnimation(sessionId: String, items: List<MediaEntity>) = db.withTransaction {
        val s = db.sessions().get(sessionId) ?: return@withTransaction
        items.forEach { db.media().insert(it) }
        // The frames were working files (deleted by the caller); the outputs are media rows now.
        db.sessions().upsert(s.copy(state = SessionState.COMPLETED, capturedJson = "[]", updatedAt = System.currentTimeMillis()))
    }

    suspend fun media(sessionId: String): List<MediaEntity> = db.media().forSession(sessionId)

    /**
     * Deletes every file of a session (temp, shots, composite) and its media rows (F10 step 15 retake, F13 delete).
     * Share and payment records are kept and marked "media deleted" (F32).
     */
    suspend fun discard(sessionId: String) {
        val s = db.sessions().get(sessionId)
        val media = db.media().forSession(sessionId)
        media.forEach { m ->
            File(m.path).delete()
            m.thumbPath?.let { File(it).delete() }
        }
        s?.let { shotsOf(it).forEach(::deleteShotFiles) }
        s?.let { signatureOf(it.eventId, sessionId)?.delete() }
        db.withTransaction {
            db.media().deleteSession(sessionId)
            db.shareTokens().deleteSession(sessionId)
            db.survey().deleteSession(sessionId)
            db.shares().markMediaDeleted(sessionId)
            if (s != null) db.sessions().upsert(s.copy(state = SessionState.CANCELLED, capturedJson = "[]", updatedAt = System.currentTimeMillis()))
        }
        AppLog.i("Session", "Discarded $sessionId")
    }

    private fun deleteShotFiles(shot: ShotFile) {
        File(shot.path).delete()
        File(shot.thumbPath).delete()
    }
}
