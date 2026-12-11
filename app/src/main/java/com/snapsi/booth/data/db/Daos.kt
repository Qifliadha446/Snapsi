package com.snapsi.booth.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    @Query("SELECT * FROM event ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<EventEntity>>

    @Query("SELECT * FROM event ORDER BY updatedAt DESC")
    suspend fun all(): List<EventEntity>

    @Query("SELECT * FROM event WHERE id = :id")
    suspend fun get(id: String): EventEntity?

    @Query("SELECT * FROM event WHERE id = :id")
    fun observe(id: String): Flow<EventEntity?>

    @Upsert
    suspend fun upsert(event: EventEntity)

    @Query("DELETE FROM event WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COUNT(*) FROM event")
    suspend fun count(): Int
}

@Dao
interface LayoutDao {
    @Query("SELECT * FROM layout ORDER BY builtIn DESC, importedAt ASC")
    fun observeAll(): Flow<List<LayoutEntity>>

    @Query("SELECT * FROM layout ORDER BY builtIn DESC, importedAt ASC")
    suspend fun all(): List<LayoutEntity>

    @Query("SELECT * FROM layout WHERE id = :id")
    suspend fun get(id: String): LayoutEntity?

    @Query("SELECT * FROM layout WHERE id IN (:ids)")
    suspend fun getMany(ids: List<String>): List<LayoutEntity>

    @Upsert
    suspend fun upsert(layout: LayoutEntity)

    @Query("DELETE FROM layout WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface AssetDao {
    @Query("SELECT * FROM asset WHERE id = :id")
    suspend fun get(id: String): AssetEntity?

    @Query("SELECT * FROM asset WHERE sha256 = :sha")
    suspend fun bySha(sha: String): AssetEntity?

    @Query("SELECT * FROM asset")
    suspend fun all(): List<AssetEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(asset: AssetEntity)

    @Query("DELETE FROM asset WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM event_asset WHERE eventId = :eventId ORDER BY sortOrder")
    suspend fun forEvent(eventId: String): List<EventAssetEntity>

    @Query("SELECT * FROM event_asset")
    suspend fun allLinks(): List<EventAssetEntity>

    @Upsert
    suspend fun link(link: EventAssetEntity)

    @Query("DELETE FROM event_asset WHERE eventId = :eventId AND role = :role")
    suspend fun unlinkRole(eventId: String, role: String)

    @Query("DELETE FROM event_asset WHERE eventId = :eventId")
    suspend fun unlinkEvent(eventId: String)

    @Query("DELETE FROM event_asset WHERE assetId = :assetId")
    suspend fun unlinkAsset(assetId: String)
}

@Dao
interface SessionDao {
    @Upsert
    suspend fun upsert(session: SessionEntity)

    @Query("SELECT * FROM session WHERE id = :id")
    suspend fun get(id: String): SessionEntity?

    @Query("SELECT * FROM session WHERE state = 'inProgress' ORDER BY updatedAt DESC")
    suspend fun inProgress(): List<SessionEntity>

    @Query("SELECT * FROM session WHERE eventId = :eventId")
    suspend fun forEvent(eventId: String): List<SessionEntity>

    @Query("DELETE FROM session WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM session WHERE eventId = :eventId")
    suspend fun deleteForEvent(eventId: String)

    @Query("SELECT COUNT(*) FROM session WHERE eventId = :eventId AND state = 'completed'")
    suspend fun completedCount(eventId: String): Int
}

@Dao
interface MediaDao {
    @Insert
    suspend fun insert(media: MediaEntity): Long

    @Query("SELECT * FROM media WHERE id = :id")
    suspend fun get(id: Long): MediaEntity?

    @Query("SELECT * FROM media WHERE sessionId = :sessionId AND deleted = 0 ORDER BY id")
    suspend fun forSession(sessionId: String): List<MediaEntity>

    @Query("SELECT * FROM media WHERE sessionId = :sessionId AND deleted = 0 ORDER BY id")
    fun observeSession(sessionId: String): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media WHERE eventId = :eventId AND deleted = 0 ORDER BY id")
    suspend fun forEvent(eventId: String): List<MediaEntity>

    @Query("SELECT * FROM media WHERE eventId = :eventId AND deleted = 0 ORDER BY createdAt DESC, id DESC")
    fun observeEvent(eventId: String): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media WHERE eventId = :eventId AND kind = 'printComposite' AND deleted = 0 ORDER BY id DESC LIMIT :limit")
    suspend fun recentComposites(eventId: String, limit: Int): List<MediaEntity>

    @Query("UPDATE media SET sizeBytes = :size, width = :w, height = :h WHERE id = :id")
    suspend fun setFileInfo(id: Long, size: Long, w: Int, h: Int)

    @Query("UPDATE media SET galleryUri = :uri WHERE id = :id")
    suspend fun setGalleryUri(id: Long, uri: String)

    @Query("DELETE FROM media WHERE sessionId = :sessionId")
    suspend fun deleteSession(sessionId: String)

    @Query("DELETE FROM media WHERE eventId = :eventId")
    suspend fun deleteEvent(eventId: String)

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM media WHERE eventId = :eventId AND deleted = 0 AND kind != 'single'")
    suspend fun bytesForEvent(eventId: String): Long
}

@Dao
interface ShareDao {
    @Insert
    suspend fun insert(record: ShareRecordEntity)

    @Upsert
    suspend fun upsert(record: ShareRecordEntity)

    @Query("SELECT * FROM share_record WHERE id = :id")
    suspend fun get(id: String): ShareRecordEntity?

    @Query("SELECT * FROM share_record WHERE sessionId = :sessionId AND channel = :channel ORDER BY id DESC")
    fun observeForSession(sessionId: String, channel: String): Flow<List<ShareRecordEntity>>

    @Query("SELECT * FROM share_record WHERE sessionId = :sessionId AND channel = :channel ORDER BY id DESC")
    suspend fun forSession(sessionId: String, channel: String): List<ShareRecordEntity>

    @Query("SELECT * FROM share_record WHERE channel = 'print' AND status IN ('pending','inProgress') ORDER BY id")
    suspend fun openPrints(): List<ShareRecordEntity>

    @Query("SELECT * FROM share_record WHERE channel = 'print' AND status IN ('pending','inProgress','failed','uncertain') ORDER BY id")
    fun observePrintProblems(): Flow<List<ShareRecordEntity>>

    @Query("UPDATE share_record SET status = 'pending', updatedAt = :now WHERE status = 'inProgress'")
    suspend fun resetInProgress(now: Long): Int

    @Query("SELECT * FROM share_record WHERE eventId = :eventId ORDER BY id DESC")
    fun observeForEvent(eventId: String): Flow<List<ShareRecordEntity>>

    @Query("SELECT * FROM share_record WHERE eventId = :eventId ORDER BY id")
    suspend fun forEvent(eventId: String): List<ShareRecordEntity>

    @Query("SELECT * FROM share_record ORDER BY id")
    suspend fun all(): List<ShareRecordEntity>

    @Query("UPDATE share_record SET downloads = downloads + 1 WHERE sessionId = :sessionId AND channel = 'offlineQr'")
    suspend fun countDownload(sessionId: String)

    @Query("UPDATE share_record SET mediaDeleted = 1 WHERE sessionId = :sessionId")
    suspend fun markMediaDeleted(sessionId: String)

    @Query("UPDATE share_record SET mediaDeleted = 1 WHERE eventId = :eventId")
    suspend fun markEventMediaDeleted(eventId: String)

    @Query("DELETE FROM share_record WHERE eventId = :eventId")
    suspend fun deleteForEvent(eventId: String)

    @Query("SELECT COALESCE(SUM(copies), 0) FROM share_record WHERE eventId = :eventId AND channel = 'print' AND status IN ('pending','inProgress')")
    suspend fun reservedSheetsForEvent(eventId: String): Int

    @Query("SELECT COALESCE(SUM(copies), 0) FROM share_record WHERE sessionId = :sessionId AND channel = 'print' AND status IN ('pending','inProgress')")
    suspend fun reservedSheetsForSession(sessionId: String): Int

    @Query("SELECT COUNT(*) FROM share_record WHERE channel = 'print' AND status IN ('pending','inProgress')")
    suspend fun openPrintCount(): Int

    /** 1.1.0: sheets staff printed or queued for a session (the record's "created" audit row has a staff actor). */
    @Query(
        "SELECT COALESCE(SUM(s.copies), 0) FROM share_record s WHERE s.sessionId = :sessionId AND s.channel = 'print' " +
            "AND s.status IN ('pending','inProgress','sent') AND EXISTS (SELECT 1 FROM record_event e " +
            "WHERE e.recordId = s.id AND e.fromStatus IS NULL AND e.actor LIKE 'staff%')",
    )
    suspend fun staffSheetsForSession(sessionId: String): Int
}

@Dao
interface PaymentDao {
    @Insert
    suspend fun insert(record: PaymentRecordEntity)

    @Upsert
    suspend fun upsert(record: PaymentRecordEntity)

    @Query("SELECT * FROM payment_record WHERE id = :id")
    suspend fun get(id: String): PaymentRecordEntity?

    @Query("SELECT * FROM payment_record WHERE eventId = :eventId ORDER BY id DESC")
    fun observeForEvent(eventId: String): Flow<List<PaymentRecordEntity>>

    @Query("SELECT * FROM payment_record WHERE eventId = :eventId ORDER BY id")
    suspend fun forEvent(eventId: String): List<PaymentRecordEntity>

    @Query("SELECT * FROM payment_record ORDER BY id")
    suspend fun all(): List<PaymentRecordEntity>

    @Query("SELECT * FROM payment_record WHERE status = 'pending'")
    suspend fun pending(): List<PaymentRecordEntity>

    @Query("SELECT COUNT(*) FROM payment_record WHERE eventId = :eventId AND status IN ('pending','needsRefund')")
    suspend fun blockingCount(eventId: String): Int

    @Query("DELETE FROM payment_record WHERE eventId = :eventId")
    suspend fun deleteForEvent(eventId: String)

    @Query("SELECT COALESCE(SUM(quantity), 0) FROM payment_record WHERE sessionId = :sessionId AND item = 'extraPrint' AND status = 'paid'")
    suspend fun paidExtraCopies(sessionId: String): Int

    @Query("SELECT * FROM payment_record WHERE sessionId = :sessionId ORDER BY id")
    suspend fun forSession(sessionId: String): List<PaymentRecordEntity>
}

@Dao
interface RecordEventDao {
    @Insert
    suspend fun insert(event: RecordEventEntity)

    @Query("SELECT * FROM record_event WHERE recordId = :recordId ORDER BY id")
    suspend fun forRecord(recordId: String): List<RecordEventEntity>

    @Query("SELECT * FROM record_event WHERE kind = :kind ORDER BY id DESC LIMIT :limit")
    suspend fun recentOfKind(kind: String, limit: Int): List<RecordEventEntity>

    @Query("DELETE FROM record_event WHERE recordId IN (:ids)")
    suspend fun deleteFor(ids: List<String>)
}

@Dao
interface PrintUsageDao {
    @Insert
    suspend fun insert(usage: PrintUsageEntity)

    @Query("SELECT COALESCE(SUM(sheets), 0) FROM print_usage WHERE eventId = :eventId")
    suspend fun sheetsForEvent(eventId: String): Int

    @Query("SELECT COALESCE(SUM(sheets), 0) FROM print_usage WHERE sessionId = :sessionId")
    suspend fun sheetsForSession(sessionId: String): Int

    /** Round D4 event report. */
    @Query("SELECT * FROM print_usage WHERE eventId = :eventId ORDER BY at")
    suspend fun forEvent(eventId: String): List<PrintUsageEntity>

    @Query("DELETE FROM print_usage WHERE eventId = :eventId")
    suspend fun deleteForEvent(eventId: String)
}

@Dao
interface VoucherDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(vouchers: List<VoucherEntity>): List<Long>

    @Query("SELECT * FROM voucher WHERE code = :code")
    suspend fun get(code: String): VoucherEntity?

    @Query("SELECT * FROM voucher WHERE eventId = :eventId ORDER BY createdAt DESC, code")
    fun observeForEvent(eventId: String): Flow<List<VoucherEntity>>

    @Query("SELECT * FROM voucher WHERE eventId = :eventId ORDER BY createdAt DESC, code")
    suspend fun forEvent(eventId: String): List<VoucherEntity>

    @Query("UPDATE voucher SET usesLeft = usesLeft - 1 WHERE code = :code AND usesLeft > 0")
    suspend fun consume(code: String): Int

    @Query("DELETE FROM voucher WHERE code = :code")
    suspend fun delete(code: String)

    @Query("DELETE FROM voucher WHERE eventId = :eventId")
    suspend fun deleteForEvent(eventId: String)
}

@Dao
interface ShareTokenDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(token: ShareTokenEntity)

    @Query("SELECT * FROM share_token WHERE token = :token")
    suspend fun get(token: String): ShareTokenEntity?

    @Query("SELECT * FROM share_token WHERE sessionId = :sessionId AND expiresAt > :now ORDER BY createdAt DESC LIMIT 1")
    suspend fun activeForSession(sessionId: String, now: Long): ShareTokenEntity?

    @Query("DELETE FROM share_token WHERE expiresAt < :now")
    suspend fun deleteExpired(now: Long)

    @Query("DELETE FROM share_token WHERE sessionId = :sessionId")
    suspend fun deleteSession(sessionId: String)

    @Query("DELETE FROM share_token WHERE eventId = :eventId")
    suspend fun deleteEvent(eventId: String)
}

@Dao
interface SurveyDao {
    @Insert
    suspend fun insertAll(rows: List<SurveyAnswerEntity>)

    @Query("SELECT * FROM survey_answer WHERE eventId = :eventId ORDER BY id")
    suspend fun forEvent(eventId: String): List<SurveyAnswerEntity>

    @Query("SELECT * FROM survey_answer WHERE sessionId = :sessionId ORDER BY id")
    suspend fun forSession(sessionId: String): List<SurveyAnswerEntity>

    @Query("SELECT COUNT(*) FROM survey_answer WHERE eventId = :eventId")
    fun observeCount(eventId: String): Flow<Int>

    @Query("UPDATE survey_answer SET mediaFileName = :fileName WHERE sessionId = :sessionId")
    suspend fun setFileName(sessionId: String, fileName: String)

    @Query("DELETE FROM survey_answer WHERE sessionId = :sessionId")
    suspend fun deleteSession(sessionId: String)

    @Query("DELETE FROM survey_answer WHERE eventId = :eventId")
    suspend fun deleteForEvent(eventId: String)
}
