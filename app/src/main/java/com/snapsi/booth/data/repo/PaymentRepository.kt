package com.snapsi.booth.data.repo

import androidx.room.withTransaction
import com.snapsi.booth.core.event.PricePackage
import com.snapsi.booth.core.id.Ulid
import com.snapsi.booth.core.voucher.Vouchers
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.db.PaymentModeName
import com.snapsi.booth.data.db.PaymentRecordEntity
import com.snapsi.booth.data.db.PaymentStatus
import com.snapsi.booth.data.db.VoucherEntity
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.settings.DeviceSettings
import kotlinx.coroutines.flow.Flow

/**
 * Guest payments (F42 Mode A, free, vouchers) as append-only records with an audit trail (F32): rows change only
 * their status/time fields, every change writes a record_event.
 */
class PaymentRepository(
    private val db: AppDatabase,
    private val settings: DeviceSettings,
    private val records: RecordsRepository,
) {
    private val dao = db.payments()

    object Item {
        const val SESSION = "session"
        const val EXTRA_PRINT = "extraPrint"
    }

    suspend fun get(id: String): PaymentRecordEntity? = dao.get(id)
    fun observeEvent(eventId: String): Flow<List<PaymentRecordEntity>> = dao.observeForEvent(eventId)
    suspend fun forEvent(eventId: String): List<PaymentRecordEntity> = dao.forEvent(eventId)
    suspend fun paidExtraCopies(sessionId: String): Int = dao.paidExtraCopies(sessionId)

    /** Pending record written when the payment screen opens (D75). */
    suspend fun startPending(
        eventId: String, sessionId: String?, item: String, quantity: Int, amount: Long,
        pkg: PricePackage? = null, mode: String = PaymentModeName.STATIC_QRIS,
    ): PaymentRecordEntity {
        val now = System.currentTimeMillis()
        val r = PaymentRecordEntity(
            id = Ulid.next(now), eventId = eventId, sessionId = sessionId, deviceId = settings.current().deviceId,
            mode = mode, amount = amount, item = item, quantity = quantity, status = PaymentStatus.PENDING,
            confirmedBy = null, voucherCode = null, gatewayRef = null, staffRefNote = null, manualOverride = false,
            createdAt = now, paidAt = null, refundedAt = null, refundReason = null,
            packageName = pkg?.name, packagePrints = pkg?.prints ?: 0,
        )
        db.withTransaction {
            dao.insert(r)
            records.audit(r.id, "payment", null, PaymentStatus.PENDING, "payment screen opened", "guest", now)
        }
        return r
    }

    /** Staff confirmed the guest's QRIS payment (Mode A step 3). */
    suspend fun markPaid(id: String, staffRefNote: String?): PaymentRecordEntity? = transition(id, PaymentStatus.PAID, "staff confirmed", "staff") {
        it.copy(confirmedBy = "staff", paidAt = System.currentTimeMillis(), staffRefNote = staffRefNote?.trim()?.takeIf { n -> n.isNotEmpty() })
    }

    /** A payment provider (gateway) reported the payment as paid (Round C provider interface). */
    suspend fun markPaidByGateway(id: String, gatewayRef: String?): PaymentRecordEntity? = transition(id, PaymentStatus.PAID, "gateway confirmed", "gateway") {
        it.copy(confirmedBy = "gateway", paidAt = System.currentTimeMillis(), gatewayRef = gatewayRef)
    }

    suspend fun cancel(id: String, reason: String) = transition(id, PaymentStatus.CANCELLED, reason, "guest") { it }
    suspend fun expire(id: String) = transition(id, PaymentStatus.EXPIRED, "payment timeout", "system") { it }

    /** Free mode: every session is still logged, amount 0 (F42, F32). */
    suspend fun recordFree(eventId: String, pkg: PricePackage? = null): PaymentRecordEntity {
        val now = System.currentTimeMillis()
        val r = PaymentRecordEntity(
            id = Ulid.next(now), eventId = eventId, sessionId = null, deviceId = settings.current().deviceId,
            mode = PaymentModeName.FREE, amount = 0, item = Item.SESSION, quantity = 1, status = PaymentStatus.PAID,
            confirmedBy = "system", voucherCode = null, gatewayRef = null, staffRefNote = null, manualOverride = false,
            createdAt = now, paidAt = now, refundedAt = null, refundReason = null,
            packageName = pkg?.name, packagePrints = pkg?.prints ?: 0,
        )
        db.withTransaction {
            dao.insert(r)
            records.audit(r.id, "payment", null, PaymentStatus.PAID, "free session", "system", now)
        }
        return r
    }

    sealed interface RedeemResult {
        data class Ok(val payment: PaymentRecordEntity, val prints: Int) : RedeemResult
        data class Rejected(val verdict: Vouchers.Verdict) : RedeemResult
    }

    /** Redeems a voucher offline and writes a voucher payment record (F42, D76). */
    suspend fun redeem(input: String, eventId: String, sessionId: String?, wanted: Vouchers.Kind, pkg: PricePackage? = null): RedeemResult {
        val code = Vouchers.normalise(input) ?: return RedeemResult.Rejected(Vouchers.Verdict.NOT_FOUND)
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val v = db.vouchers().get(code)
            val verdict = Vouchers.check(v?.let { Vouchers.Voucher(it.code, it.eventId, it.usesLeft, it.prints, it.expiresAt) }, eventId, wanted, now)
            if (verdict != Vouchers.Verdict.OK || v == null) return@withTransaction RedeemResult.Rejected(verdict)
            if (db.vouchers().consume(code) != 1) return@withTransaction RedeemResult.Rejected(Vouchers.Verdict.USED_UP)
            val item = if (wanted == Vouchers.Kind.PRINTS) Item.EXTRA_PRINT else Item.SESSION
            val qty = if (wanted == Vouchers.Kind.PRINTS) v.prints else 1
            val r = PaymentRecordEntity(
                id = Ulid.next(now), eventId = eventId, sessionId = sessionId, deviceId = settings.current().deviceId,
                mode = PaymentModeName.VOUCHER, amount = 0, item = item, quantity = qty, status = PaymentStatus.PAID,
                confirmedBy = "voucher", voucherCode = code, gatewayRef = null, staffRefNote = null, manualOverride = false,
                createdAt = now, paidAt = now, refundedAt = null, refundReason = null,
                packageName = if (wanted == Vouchers.Kind.SESSION) pkg?.name else null,
                packagePrints = if (wanted == Vouchers.Kind.SESSION) pkg?.prints ?: 0 else 0,
            )
            dao.insert(r)
            records.audit(r.id, "payment", null, PaymentStatus.PAID, "voucher ${Vouchers.display(code)}", "guest", now)
            records.audit(code, "voucher", "${v.usesLeft}", "${v.usesLeft - 1}", "redeemed", "guest", now)
            AppLog.i("Payment", "Voucher redeemed for event $eventId")
            RedeemResult.Ok(r, qty)
        }
    }

    /** Links a session payment to the session it paid for (first link wins; a retake keeps the payment). */
    suspend fun linkSession(paymentId: String, sessionId: String) {
        val r = dao.get(paymentId) ?: return
        if (r.sessionId == sessionId) return
        dao.upsert(r.copy(sessionId = sessionId))
        records.audit(paymentId, "payment", r.status, r.status, "linked to session $sessionId", "system")
    }

    // Vouchers ----------------------------------------------------------------------------------------------

    fun observeVouchers(eventId: String): Flow<List<VoucherEntity>> = db.vouchers().observeForEvent(eventId)
    suspend fun vouchers(eventId: String): List<VoucherEntity> = db.vouchers().forEvent(eventId)

    suspend fun generateVouchers(eventId: String, count: Int, uses: Int, prints: Int, expiresAt: Long?): List<VoucherEntity> {
        val existing = db.vouchers().forEvent(eventId).map { it.code }.toSet()
        val now = System.currentTimeMillis()
        val list = Vouchers.generate(count.coerceIn(1, 500), existing).map { VoucherEntity(it, eventId, uses, uses, prints, expiresAt, now) }
        db.vouchers().insertAll(list)
        records.audit(eventId, "voucher", null, "generated", "$count codes, $uses uses, prints=$prints", "staff", now)
        return list
    }

    suspend fun deleteVoucher(code: String) {
        db.vouchers().delete(code)
        records.audit(code, "voucher", null, "deleted", null, "staff")
    }

    private suspend fun transition(id: String, to: String, reason: String, actor: String, change: (PaymentRecordEntity) -> PaymentRecordEntity): PaymentRecordEntity? {
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val r = dao.get(id) ?: return@withTransaction null
            if (r.status == to) return@withTransaction r
            // Only pending payments move; finished ones are corrected with new records, never edited (F42).
            if (r.status != PaymentStatus.PENDING) return@withTransaction r
            val next = change(r).copy(status = to)
            dao.upsert(next)
            records.audit(id, "payment", r.status, to, reason, actor, now)
            next
        }
    }
}
