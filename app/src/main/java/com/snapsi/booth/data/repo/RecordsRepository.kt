package com.snapsi.booth.data.repo

import androidx.room.withTransaction
import com.snapsi.booth.core.id.Ulid
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.db.Channel
import com.snapsi.booth.data.db.PrintUsageEntity
import com.snapsi.booth.data.db.RecordEventEntity
import com.snapsi.booth.data.db.ShareRecordEntity
import com.snapsi.booth.data.db.ShareStatus
import kotlinx.coroutines.flow.Flow

/** Share/print records with an append-only audit trail and print-usage accounting (F32). */
class RecordsRepository(private val db: AppDatabase) {
    private val shares = db.shares()

    /** Sheets printed + reserved (pending / in progress) for the event and the session (F32 limits, D53). */
    suspend fun eventSheets(eventId: String): Int = db.printUsage().sheetsForEvent(eventId) + shares.reservedSheetsForEvent(eventId)
    suspend fun sessionSheets(sessionId: String): Int = db.printUsage().sheetsForSession(sessionId) + shares.reservedSheetsForSession(sessionId)
    /** 1.1.0: of [sessionSheets], the ones staff printed (reprints, staff prints from the media screens). */
    suspend fun staffSheets(sessionId: String): Int = shares.staffSheetsForSession(sessionId)

    /** Writes a pending print record before any work starts (F32: a guest action is never lost). */
    suspend fun createPrint(eventId: String, sessionId: String, mediaId: Long, copies: Int, printerName: String?, paymentId: String?, actor: String): ShareRecordEntity {
        val now = System.currentTimeMillis()
        val r = ShareRecordEntity(
            id = Ulid.next(now), eventId = eventId, sessionId = sessionId, mediaIds = mediaId.toString(),
            channel = Channel.PRINT, recipient = printerName, copies = copies, status = ShareStatus.PENDING,
            attempts = 0, nextAttemptAt = now, lastError = null, paymentId = paymentId, createdAt = now, updatedAt = now,
        )
        db.withTransaction {
            shares.insert(r)
            audit(r.id, "share", null, ShareStatus.PENDING, "created", actor, now)
        }
        return r
    }

    /** Offline QR is written as sent when the QR is shown (F32, D66). One per session. */
    suspend fun ensureOfflineQrRecord(eventId: String, sessionId: String, mediaIds: List<Long>) {
        if (shares.forSession(sessionId, Channel.OFFLINE_QR).isNotEmpty()) return
        val now = System.currentTimeMillis()
        val r = ShareRecordEntity(
            id = Ulid.next(now), eventId = eventId, sessionId = sessionId, mediaIds = mediaIds.joinToString(","),
            channel = Channel.OFFLINE_QR, recipient = null, copies = 1, status = ShareStatus.SENT, attempts = 1,
            nextAttemptAt = null, lastError = null, paymentId = null, createdAt = now, updatedAt = now,
        )
        db.withTransaction {
            shares.insert(r)
            audit(r.id, "share", null, ShareStatus.SENT, "QR shown", "system", now)
        }
    }

    suspend fun get(id: String): ShareRecordEntity? = shares.get(id)

    /** Moves a record to a new status, recording the change in the audit table. */
    suspend fun transition(
        id: String, to: String, reason: String?, actor: String, paperMm: Int = 0,
        change: (ShareRecordEntity) -> ShareRecordEntity = { it },
    ): ShareRecordEntity? {
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val r = shares.get(id) ?: return@withTransaction null
            val next = change(r).copy(status = to, updatedAt = now)
            shares.upsert(next)
            if (r.status != to) audit(id, "share", r.status, to, reason, actor, now)
            if (to == ShareStatus.SENT && r.channel == Channel.PRINT && r.status != ShareStatus.SENT) {
                db.printUsage().insert(PrintUsageEntity(eventId = r.eventId, sessionId = r.sessionId, recordId = r.id, sheets = r.copies, at = now, paperMm = paperMm))
            }
            next
        }
    }

    /** Updates non-status fields (attempts, next attempt, progress, last error) without an audit row. */
    suspend fun update(r: ShareRecordEntity) = shares.upsert(r.copy(updatedAt = System.currentTimeMillis()))

    suspend fun openPrints(): List<ShareRecordEntity> = shares.openPrints()
    suspend fun openPrintCount(): Int = shares.openPrintCount()
    suspend fun resetStuckPrints(): Int = shares.resetInProgress(System.currentTimeMillis())

    fun observeSessionPrints(sessionId: String): Flow<List<ShareRecordEntity>> = shares.observeForSession(sessionId, Channel.PRINT)
    fun observePrintProblems(): Flow<List<ShareRecordEntity>> = shares.observePrintProblems()
    fun observeEvent(eventId: String): Flow<List<ShareRecordEntity>> = shares.observeForEvent(eventId)

    suspend fun history(recordId: String): List<RecordEventEntity> = db.recordEvents().forRecord(recordId)

    suspend fun audit(recordId: String, kind: String, from: String?, to: String, reason: String?, actor: String, at: Long = System.currentTimeMillis()) {
        db.recordEvents().insert(RecordEventEntity(recordId = recordId, kind = kind, fromStatus = from, toStatus = to, reason = reason, actor = actor, at = at))
    }
}
