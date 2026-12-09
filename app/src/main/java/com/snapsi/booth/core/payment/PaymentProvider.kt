package com.snapsi.booth.core.payment

import com.snapsi.booth.core.qris.Qris
import com.snapsi.booth.core.qris.QrisResult

/** What the guest is paying for. [orderId] is the payment record id (unique, also usable as a gateway order id). */
data class PaymentRequest(val orderId: String, val amount: Long, val description: String)

/** What the payment screen shows. */
sealed interface PaymentDisplay {
    /** A QR to scan (QRIS) plus the merchant name, if known. */
    data class Qr(val payload: String, val merchantName: String?) : PaymentDisplay
    /** The provider is not set up (e.g. no merchant QRIS stored). */
    data object NotConfigured : PaymentDisplay
}

enum class ProviderStatus { PENDING, PAID, FAILED, EXPIRED }

/**
 * A way to take a guest payment (Round C). Mode A is [StaticQrisProvider]: a fixed merchant QRIS and a staff
 * confirmation. A gateway (e.g. Midtrans dynamic QRIS) implements the same interface later: it creates an order in
 * [start], reports [status] (the screen polls it) and needs no staff confirmation.
 */
interface PaymentProvider {
    /** Stored as the payment record's mode, e.g. "staticQris", "midtrans". */
    val id: String
    /** True when staff confirm the payment by hand (Mode A); false when [status] reports PAID by itself. */
    val needsStaffConfirm: Boolean
    /** How often the screen should poll [status]; 0 = never. */
    val pollIntervalMs: Long get() = 0L

    suspend fun start(request: PaymentRequest): PaymentDisplay
    suspend fun status(orderId: String): ProviderStatus = ProviderStatus.PENDING
    suspend fun cancel(orderId: String) {}
}

/**
 * Mode A (F42): the merchant's static QRIS sticker. With [embedAmount] the amount is written into the QR (tag 54,
 * dynamic indicator), otherwise the guest types it. Payment is confirmed by staff, so [status] stays PENDING.
 */
class StaticQrisProvider(
    private val payload: suspend () -> String?,
    private val embedAmount: Boolean,
) : PaymentProvider {
    override val id: String = ID
    override val needsStaffConfirm: Boolean = true

    override suspend fun start(request: PaymentRequest): PaymentDisplay {
        val p = payload() ?: return PaymentDisplay.NotConfigured
        val info = (Qris.validate(p) as? QrisResult.Valid)?.info ?: return PaymentDisplay.NotConfigured
        val qr = if (embedAmount && request.amount > 0) runCatching { Qris.withAmount(p, request.amount) }.getOrDefault(p) else p
        return PaymentDisplay.Qr(qr, info.merchantName)
    }

    companion object {
        const val ID = "staticQris"
    }
}
