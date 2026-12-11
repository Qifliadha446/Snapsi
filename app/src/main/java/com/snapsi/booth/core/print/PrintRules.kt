package com.snapsi.booth.core.print

/** Queue retry rules (F41 reconnect schedule + F19 give-up rule, D51). */
object RetryPolicy {
    const val MAX_ATTEMPTS = 10
    const val MAX_AGE_MS = 30 * 60_000L
    const val PAPER_POLL_MS = 5_000L

    /** Delay before the next try after [attempts] failed connection attempts: 1, 2, 4, 8 s, then every 15 s. */
    fun reconnectDelayMs(attempts: Int): Long = when {
        attempts <= 1 -> 1_000
        attempts == 2 -> 2_000
        attempts == 3 -> 4_000
        attempts == 4 -> 8_000
        else -> 15_000
    }

    /**
     * 1.1.0 auto-reconnect while the booth runs: wait before reconnect try [attempt] (1-based): 2, 5, 10, 30 s,
     * then every 60 s.
     */
    fun autoReconnectDelayMs(attempt: Int): Long = when {
        attempt <= 1 -> 2_000
        attempt == 2 -> 5_000
        attempt == 3 -> 10_000
        attempt == 4 -> 30_000
        else -> 60_000
    }

    /** A record gives up (becomes failed) after 10 attempts or 30 minutes. */
    fun shouldGiveUp(attempts: Int, createdAt: Long, now: Long): Boolean =
        attempts >= MAX_ATTEMPTS || now - createdAt >= MAX_AGE_MS
}

/** Print limits (F32 Limits, F19 settings, D38, D53). */
object PrintLimits {
    enum class Verdict { ALLOWED, EVENT_LIMIT, GUEST_LIMIT, EXTRA_LIMIT, STAFF_LIMIT }

    /** 1.1.0 defaults: "Maks cetak tambahan per sesi" and "Maks cetak ulang staf per sesi" (0 = no limit). */
    const val DEFAULT_MAX_EXTRA = 3
    const val DEFAULT_MAX_STAFF_REPRINTS = 2

    /**
     * Extra prints ("cetak tambahan") are the guest's sheets beyond the session's base allowance (the package prints
     * or the event's copies per guest), i.e. the paid / voucher copies.
     */
    fun extraUsed(guestSheets: Int, baseAllowance: Int): Int = (guestSheets - baseAllowance).coerceAtLeast(0)

    /** Extra prints this session may still get; [Int.MAX_VALUE] when [maxExtra] is 0 (no limit). */
    fun extrasLeft(guestSheets: Int, baseAllowance: Int, maxExtra: Int): Int =
        if (maxExtra <= 0) Int.MAX_VALUE else (maxExtra - extraUsed(guestSheets, baseAllowance)).coerceAtLeast(0)

    /** May the guest print [copies] more without going over the extra-print limit? */
    fun extraAllowed(copies: Int, guestSheets: Int, baseAllowance: Int, maxExtra: Int): Boolean =
        maxExtra <= 0 || extraUsed(guestSheets + copies, baseAllowance) <= maxExtra

    /** Staff reprints of a session ([staffSheets] already printed or queued by staff); 0 = no limit. */
    fun staffReprintAllowed(copies: Int, staffSheets: Int, maxStaff: Int): Boolean =
        maxStaff <= 0 || staffSheets + copies <= maxStaff

    /**
     * All 1.1.0 checks for one request. Staff prints ([staff] = true) skip the guest limits but count against
     * [maxStaff]; guest/system prints get [check] plus the extra-print limit. The event limit applies to both.
     */
    fun checkAll(
        copies: Int,
        staff: Boolean,
        eventSheets: Int,
        guestSheets: Int,
        staffSheets: Int,
        baseAllowance: Int,
        guestAllowance: Int,
        limitEvent: Boolean,
        maxPrintsPerEvent: Int,
        maxExtra: Int,
        maxStaff: Int,
    ): Verdict {
        if (staff) {
            if (!staffReprintAllowed(copies, staffSheets, maxStaff)) return Verdict.STAFF_LIMIT
            return check(copies, eventSheets, 0, Int.MAX_VALUE, limitEvent, maxPrintsPerEvent)
        }
        val v = check(copies, eventSheets, guestSheets, guestAllowance, limitEvent, maxPrintsPerEvent)
        if (v != Verdict.ALLOWED) return v
        return if (extraAllowed(copies, guestSheets, baseAllowance, maxExtra)) Verdict.ALLOWED else Verdict.EXTRA_LIMIT
    }

    /**
     * @param eventSheets sheets already printed or reserved (pending/in progress) for the event
     * @param sessionSheets sheets printed or reserved for this guest session
     */
    fun check(
        copies: Int,
        eventSheets: Int,
        sessionSheets: Int,
        maxCopiesPerGuest: Int,
        limitEvent: Boolean,
        maxPrintsPerEvent: Int,
    ): Verdict = when {
        sessionSheets + copies > maxCopiesPerGuest -> Verdict.GUEST_LIMIT
        limitEvent && eventSheets + copies > maxPrintsPerEvent -> Verdict.EVENT_LIMIT
        else -> Verdict.ALLOWED
    }

    /** Copies the guest may still request in one go. */
    fun remainingForGuest(sessionSheets: Int, maxCopiesPerGuest: Int, limitEvent: Boolean, maxPrintsPerEvent: Int, eventSheets: Int): Int {
        val guest = maxCopiesPerGuest - sessionSheets
        val event = if (limitEvent) maxPrintsPerEvent - eventSheets else Int.MAX_VALUE
        return minOf(guest, event).coerceAtLeast(0)
    }
}

/** Sharing-screen print button state (F13 phase 4 table). */
enum class PrintButtonState { HIDDEN, READY, NEEDS_PAYMENT, QUEUED, PRINTING, PRINTED, PROBLEM, LIMIT_REACHED }

object PrintButtonRules {
    /**
     * @param newestStatus status of the session's newest print record, or null if none
     * @param paidExtraAvailable extra copies can be bought (price > 0) once the free allowance is used
     */
    fun state(
        printEnabled: Boolean,
        printerSetUp: Boolean,
        newestStatus: String?,
        remainingFree: Int,
        paidExtraAvailable: Boolean,
        eventLimitReached: Boolean,
    ): PrintButtonState {
        if (!printEnabled || !printerSetUp) return PrintButtonState.HIDDEN
        when (newestStatus) {
            "pending" -> return PrintButtonState.QUEUED
            "inProgress" -> return PrintButtonState.PRINTING
            "failed", "uncertain" -> return PrintButtonState.PROBLEM
        }
        if (eventLimitReached) return if (newestStatus == "sent") PrintButtonState.PRINTED else PrintButtonState.LIMIT_REACHED
        // "Printed ✓" becomes Ready again while more copies are allowed (free or paid).
        if (remainingFree > 0) return PrintButtonState.READY
        if (paidExtraAvailable) return PrintButtonState.NEEDS_PAYMENT
        return if (newestStatus == "sent") PrintButtonState.PRINTED else PrintButtonState.LIMIT_REACHED
    }
}

/** What the guest printing screen shows (Round A). */
enum class PrintPhase { WAITING, PRINTING, DONE, PAPER_OUT, NOT_CONNECTED, FAILED, CANCELLED }

object PrintPhaseRules {
    /** Printer errors (PrinterError names) that mean "the printer isn't reachable" for the guest. */
    private val NOT_CONNECTED = setOf("BLUETOOTH_OFF", "NO_PERMISSION", "NOT_SET_UP", "NOT_CONNECTED", "NOT_RESPONDING", "INTERRUPTED")

    /**
     * [recordStatus] = newest print record status of the session (F32), [printerError] = the queue's last error
     * name while that record waits, [paperOut] = paper sensor. Pending records with a printer problem are shown
     * as that problem ("please call staff"); paper-out wins over a connection problem.
     */
    fun phase(recordStatus: String?, printerError: String?, paperOut: Boolean): PrintPhase = when (recordStatus) {
        null -> PrintPhase.WAITING
        "sent" -> PrintPhase.DONE
        "failed", "uncertain" -> if (paperOut || printerError == "PAPER_OUT") PrintPhase.PAPER_OUT else PrintPhase.FAILED
        "cancelled" -> PrintPhase.CANCELLED
        "inProgress" -> if (paperOut) PrintPhase.PAPER_OUT else PrintPhase.PRINTING
        else -> when {
            paperOut || printerError == "PAPER_OUT" || printerError == "ROLL_EMPTY" -> PrintPhase.PAPER_OUT
            printerError in NOT_CONNECTED -> PrintPhase.NOT_CONNECTED
            else -> PrintPhase.WAITING
        }
    }

    fun needsStaff(p: PrintPhase): Boolean = p == PrintPhase.PAPER_OUT || p == PrintPhase.NOT_CONNECTED || p == PrintPhase.FAILED

    /** Retakes left for a session (Round A): [used] = the session's retake count. */
    fun retakesLeft(enabled: Boolean, used: Int, allowed: Int): Int = if (!enabled) 0 else (allowed - used).coerceAtLeast(0)
}
