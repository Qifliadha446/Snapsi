package com.snapsi.booth.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "event")
data class EventEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val appVersion: String,
    val deviceId: String,
    val settingsVersion: Int,
    val configJson: String,
)

@Entity(tableName = "layout")
data class LayoutEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** Folder holding layout.json, thumbnail and assets (absolute path). */
    val folder: String,
    val width: Int,
    val height: Int,
    val dpi: Int,
    val shotCount: Int,
    val thumbPath: String,
    val media: String?,
    val builtIn: Boolean,
    val importedAt: Long,
    /** Validation warnings, newline separated. */
    val warnings: String,
)

@Entity(tableName = "asset", indices = [Index(value = ["sha256"], unique = true)])
data class AssetEntity(
    @PrimaryKey val id: String,
    val sha256: String,
    val ext: String,
    val mime: String,
    val sizeBytes: Long,
    val width: Int?,
    val height: Int?,
    val originalName: String,
    val category: String,
    val importedAt: Long,
)

@Entity(tableName = "event_asset", primaryKeys = ["eventId", "assetId", "role"])
data class EventAssetEntity(
    val eventId: String,
    val assetId: String,
    val role: String,
    val sortOrder: Int,
)

object SessionState {
    const val IN_PROGRESS = "inProgress"
    const val COMPLETED = "completed"
    const val CANCELLED = "cancelled"
}

@Entity(tableName = "session", indices = [Index("eventId")])
data class SessionEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val layoutId: String?,
    val mode: String,
    val state: String,
    val shotCount: Int,
    /** JSON list of captured shot file paths, in order (saved state for resume, F10 step 9). */
    val capturedJson: String,
    val paymentId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    /** How many retakes led to this session (0 = first try). Limits retakes per paid session (Round A). */
    @ColumnInfo(defaultValue = "0") val retakeCount: Int = 0,
    /** Round C: the price package chosen for this session (id, name, listed price in IDR, strips to print). */
    val packageId: String? = null,
    val packageName: String? = null,
    @ColumnInfo(defaultValue = "0") val packagePrice: Long = 0,
    @ColumnInfo(defaultValue = "0") val packagePrints: Int = 0,
)

object MediaKind {
    const val ORIGINAL = "original"
    const val SINGLE = "single"
    const val COMPOSITE = "printComposite"
    const val ANIMATION = "animation"
    const val VIDEO = "video"
    const val BOOMERANG = "boomerang"
    /** Animated GIF version of an animation or boomerang (Round A, for the QR download). */
    const val GIF = "gif"
    const val BOOMERANG_GIF = "boomerangGif"
}

@Entity(tableName = "media", indices = [Index("sessionId"), Index("eventId")])
data class MediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val eventId: String,
    val album: String? = null,
    val kind: String,
    val path: String,
    val thumbPath: String?,
    val fileName: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val galleryUri: String? = null,
    val shotIndex: Int = 0,
    val captureTime: Long,
    val createdAt: Long,
    val deleted: Boolean = false,
)

object Channel {
    const val PRINT = "print"
    const val OFFLINE_QR = "offlineQr"
}

object ShareStatus {
    const val PENDING = "pending"
    const val IN_PROGRESS = "inProgress"
    const val SENT = "sent"
    const val FAILED = "failed"
    const val UNCERTAIN = "uncertain"
    const val CANCELLED = "cancelled"
}

@Entity(tableName = "share_record", indices = [Index("eventId"), Index("sessionId"), Index("status")])
data class ShareRecordEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val sessionId: String,
    /** Comma-separated media ids. */
    val mediaIds: String,
    val channel: String,
    val recipient: String?,
    val copies: Int,
    val status: String,
    val attempts: Int,
    val nextAttemptAt: Long?,
    val lastError: String?,
    val paymentId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val downloads: Int = 0,
    val mediaDeleted: Boolean = false,
    /** Progress for the print button (bands sent / total), persisted so the UI can observe it. */
    val progress: Float = 0f,
    /** When the record last entered the queue (created or staff retry); the 30-minute give-up rule counts from here. */
    val queuedAt: Long = createdAt,
)

object PaymentStatus {
    const val PENDING = "pending"
    const val PAID = "paid"
    const val EXPIRED = "expired"
    const val CANCELLED = "cancelled"
    const val NEEDS_REFUND = "needsRefund"
    const val REFUNDED = "refunded"
}

object PaymentModeName {
    const val FREE = "free"
    const val STATIC_QRIS = "staticQris"
    const val DYNAMIC_QRIS = "dynamicQris"
    const val VOUCHER = "voucher"
}

@Entity(tableName = "payment_record", indices = [Index("eventId"), Index("status")])
data class PaymentRecordEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val sessionId: String?,
    val deviceId: String,
    val mode: String,
    val amount: Long,
    /** session | extraPrint */
    val item: String,
    val quantity: Int,
    val status: String,
    /** staff | gateway | voucher | system */
    val confirmedBy: String?,
    val voucherCode: String?,
    val gatewayRef: String?,
    val staffRefNote: String?,
    val manualOverride: Boolean,
    val createdAt: Long,
    val paidAt: Long?,
    val refundedAt: Long?,
    val refundReason: String?,
    /** Round C: package bought with this payment (name as shown to the guest) and its number of strips. */
    val packageName: String? = null,
    @ColumnInfo(defaultValue = "0") val packagePrints: Int = 0,
)

@Entity(tableName = "record_event", indices = [Index("recordId")])
data class RecordEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordId: String,
    /** share | payment | qris | voucher */
    val kind: String,
    val fromStatus: String?,
    val toStatus: String,
    val reason: String?,
    /** system | staff | gateway | guest */
    val actor: String,
    val at: Long,
)

@Entity(tableName = "print_usage", indices = [Index("eventId"), Index("sessionId")])
data class PrintUsageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: String,
    val sessionId: String,
    val recordId: String,
    val sheets: Int,
    val at: Long,
    /** Round D: paper used by this print in millimetres (all copies, including feed). */
    @ColumnInfo(defaultValue = "0") val paperMm: Int = 0,
)

@Entity(tableName = "voucher", indices = [Index("eventId")])
data class VoucherEntity(
    @PrimaryKey val code: String,
    val eventId: String,
    val usesTotal: Int,
    val usesLeft: Int,
    /** 0 = covers a session; > 0 = number of free prints. */
    val prints: Int,
    val expiresAt: Long?,
    val createdAt: Long,
)

@Entity(tableName = "share_token", indices = [Index("sessionId")])
data class ShareTokenEntity(
    @PrimaryKey val token: String,
    val eventId: String,
    val sessionId: String,
    val mediaIds: String,
    val createdAt: Long,
    val expiresAt: Long,
)

/** One survey answer or disclaimer acceptance (F12 observed shape: id, date, media file name, question, answer). */
@Entity(tableName = "survey_answer", indices = [Index("eventId"), Index("sessionId")])
data class SurveyAnswerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: String,
    val sessionId: String,
    /** File name of the session's composite (or animation), filled when it is known. */
    val mediaFileName: String?,
    val question: String,
    val answer: String,
    val at: Long,
)
