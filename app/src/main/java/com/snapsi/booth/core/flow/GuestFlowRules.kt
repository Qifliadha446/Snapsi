package com.snapsi.booth.core.flow

import com.snapsi.booth.core.event.CaptureMode
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.PaymentMode
import com.snapsi.booth.core.event.PricePackage

/** Decisions of the Round C guest flow, kept free of Android so they can be unit-tested. */
object GuestFlowRules {
    /** The package step is shown when staff offer a choice (two or more packages). */
    fun showPackageStep(config: EventConfig, mode: CaptureMode): Boolean =
        mode == CaptureMode.PHOTO && config.flow.packages.size >= 2

    /** Price of a session: the package price for photo strips; the event's GIF/boomerang price otherwise. */
    fun price(config: EventConfig, pkg: PricePackage?, mode: CaptureMode): Long =
        if (mode == CaptureMode.PHOTO) (pkg ?: config.flow.packages.first()).price else config.payment.pricePerSession

    /** Strips printed automatically after the session; animations don't print. */
    fun prints(pkg: PricePackage?, mode: CaptureMode): Int = if (mode == CaptureMode.PHOTO) (pkg?.prints ?: 0) else 0

    /** Payment is asked only when a payment mode is on and the price is above zero. */
    fun paymentNeeded(config: EventConfig, pkg: PricePackage?, mode: CaptureMode): Boolean =
        config.payment.mode == PaymentMode.STATIC_QRIS && price(config, pkg, mode) > 0

    /**
     * Copies to queue when the guest leaves processing/review: the package prints (if the session had a package),
     * else one copy when the classic "automatic print" is on. Nothing when printing is off, the printer is not set
     * up, or something was already queued for the session.
     */
    fun autoPrintCopies(packagePrints: Int, printEnabled: Boolean, automatic: Boolean, printerReady: Boolean, alreadyQueued: Boolean): Int = when {
        !printEnabled || !printerReady || alreadyQueued -> 0
        packagePrints > 0 -> packagePrints
        automatic -> 1
        else -> 0
    }

    /** A guest may print at least as many copies as the package bought, plus paid extras. */
    fun copyAllowance(maxCopiesPerGuest: Int, packagePrints: Int, paidExtras: Int): Int = maxOf(maxCopiesPerGuest, packagePrints) + paidExtras
}
