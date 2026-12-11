package com.snapsi.booth.printing

import com.snapsi.booth.core.print.PaperRoll
import android.content.Context
import com.snapsi.booth.BuildConfig
import com.snapsi.booth.R
import com.snapsi.booth.StaffMessage
import com.snapsi.booth.core.print.EscPos
import com.snapsi.booth.core.print.PrintLimits
import com.snapsi.booth.core.print.PrinterSlot
import com.snapsi.booth.core.print.RetryPolicy
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.data.db.ShareRecordEntity
import com.snapsi.booth.data.db.ShareStatus
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.data.repo.RecordsRepository
import com.snapsi.booth.data.settings.DeviceSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class PrinterStatus(
    val setUp: Boolean = false,
    val connected: Boolean = false,
    val paperOut: Boolean = false,
    val paperNearEnd: Boolean = false,
    val lastError: PrinterError? = null,
    val lastErrorAt: Long = 0,
    /** V1: the paper counter reached 0 strips; prints wait until staff fit a new roll or print anyway. */
    val rollEmpty: Boolean = false,
    /** 1.1.0: a job, test page, feed or cut is being sent right now. */
    val printing: Boolean = false,
    /** 1.1.0 auto-reconnect: trying to get the link back (attempt n, next try at). */
    val reconnecting: Boolean = false,
    val reconnectAttempt: Int = 0,
    val nextReconnectAt: Long = 0,
    /** Reconnects that worked since the app started, and when the last one did. */
    val reconnects: Int = 0,
    val lastReconnectAt: Long = 0,
)

/**
 * The app-wide print queue (F41/F19 shared queue, F32 records). A single worker processes pending print
 * records in order, keeps running after the sharing screen closes, and holds the queue on paper-out.
 */
class PrintQueue(
    private val context: Context,
    private val db: AppDatabase,
    private val records: RecordsRepository,
    private val settings: DeviceSettings,
    private val banner: MutableStateFlow<StaffMessage?>,
) {
    val link = BluetoothPrinterLink(context)
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val printLock = Mutex()
    private val _status = MutableStateFlow(PrinterStatus())
    val status: StateFlow<PrinterStatus> = _status

    sealed interface EnqueueResult {
        data class Queued(val record: ShareRecordEntity) : EnqueueResult
        data class Limit(val verdict: PrintLimits.Verdict) : EnqueueResult
        data object NotSetUp : EnqueueResult
    }

    fun start(scope: CoroutineScope) {
        scope.launch {
            val reset = records.resetStuckPrints() // F01 recovery: printing → pending
            if (reset > 0) AppLog.i("PrintQueue", "Reset $reset stuck print records")
            loop()
        }
    }

    fun kick() { wake.trySend(Unit) }

    /** V1: staff chose "print anyway" at 0 strips left; holds until the next new roll. */
    @Volatile var rollOverride: Boolean = false
        private set

    /** V1 "ganti rol": count a fresh roll and release prints held by the empty-roll prompt. */
    suspend fun newRoll() {
        settings.newPaperRoll(System.currentTimeMillis())
        rollOverride = false
        releaseRollHolds("new roll")
    }

    /** V1: keep printing although the counter says 0 strips (the counter is an estimate). */
    suspend fun overrideRollEmpty() {
        rollOverride = true
        releaseRollHolds("staff override: print anyway")
    }

    /** 1.1.0 "Atur kertas": staff typed the strips left (> 0); release prints held at 0 without an override. */
    suspend fun paperRecounted() {
        rollOverride = false
        if (_status.value.rollEmpty) releaseRollHolds("paper recounted by staff")
    }

    private suspend fun releaseRollHolds(reason: String) {
        val now = System.currentTimeMillis()
        records.openPrints().filter { it.status == ShareStatus.PENDING && it.lastError == ROLL_EMPTY }.forEach {
            records.transition(it.id, ShareStatus.PENDING, reason, "staff") { r -> r.copy(nextAttemptAt = now, lastError = null) }
        }
        _status.value = _status.value.copy(rollEmpty = false)
        if (banner.value?.text == context.getString(R.string.v1_roll_empty_banner)) banner.value = null
        kick()
    }

    /** Checks limits, writes the pending record, wakes the worker (F13 print tap / automatic print). */
    suspend fun enqueue(event: Event, sessionId: String, compositeId: Long, copies: Int, paymentId: String?, actor: String, bypassGuestLimit: Boolean = false): EnqueueResult {
        val slot = settings.current().printer
        if (!slot.isSetUp) return EnqueueResult.NotSetUp
        val p = event.config.print
        val device = settings.current()
        // Paid extra copies (F42) raise this guest's allowance.
        // Round C: the package bought for the session counts too.
        val packagePrints = db.sessions().get(sessionId)?.packagePrints ?: 0
        val base = com.snapsi.booth.core.flow.GuestFlowRules.copyAllowance(p.maxCopiesPerGuest, packagePrints, 0)
        val allowance = com.snapsi.booth.core.flow.GuestFlowRules.copyAllowance(p.maxCopiesPerGuest, packagePrints, db.payments().paidExtraCopies(sessionId))
        // 1.1.0: staff prints count against "Maks cetak ulang staf per sesi"; guest prints against "Maks cetak tambahan".
        val staffSheets = records.staffSheets(sessionId)
        val guestSheets = (records.sessionSheets(sessionId) - staffSheets).coerceAtLeast(0)
        val verdict = PrintLimits.checkAll(
            copies = copies, staff = bypassGuestLimit || actor.startsWith("staff"),
            eventSheets = records.eventSheets(event.id), guestSheets = guestSheets, staffSheets = staffSheets,
            baseAllowance = base, guestAllowance = allowance, limitEvent = p.limitPrints, maxPrintsPerEvent = p.maxPrintsPerEvent,
            maxExtra = device.maxExtraPrints, maxStaff = device.maxStaffReprints,
        )
        if (verdict != PrintLimits.Verdict.ALLOWED) return EnqueueResult.Limit(verdict)
        val r = records.createPrint(event.id, sessionId, compositeId, copies, slot.name, paymentId, actor)
        kick()
        return EnqueueResult.Queued(r)
    }

    /** Staff retry of a failed / uncertain / held record: back to pending with a fresh attempt budget. */
    suspend fun retry(recordId: String) {
        val now = System.currentTimeMillis()
        records.transition(recordId, ShareStatus.PENDING, "staff retry", "staff") { it.copy(attempts = 0, nextAttemptAt = now, queuedAt = now, lastError = null, progress = 0f) }
        _status.value = _status.value.copy(paperOut = false)
        kick()
    }

    suspend fun cancel(recordId: String) {
        records.transition(recordId, ShareStatus.CANCELLED, "staff cancel", "staff")
        kick()
    }

    /** Cancels every pending print (F36 "Clear print queue"). */
    suspend fun clearQueue(): Int {
        var n = 0
        records.openPrints().filter { it.status == ShareStatus.PENDING }.forEach { records.transition(it.id, ShareStatus.CANCELLED, "queue cleared", "staff"); n++ }
        return n
    }

    private suspend fun loop() {
        while (true) {
            val waitMs = try {
                processDue()
            } catch (e: Exception) {
                AppLog.e("PrintQueue", "Worker error", e)
                5_000L
            }
            if (waitMs == null) {
                PrintForegroundService.stop(context)
                wake.receive()
            } else {
                withTimeoutOrNull(waitMs.coerceAtLeast(100)) { wake.receive() }
            }
        }
    }

    /** Processes due records; returns ms until the next due one, or null when the queue is empty. */
    private suspend fun processDue(): Long? {
        val open = records.openPrints()
        if (open.isEmpty()) {
            if (!_status.value.paperOut) clearBanner()
            return null
        }
        PrintForegroundService.start(context)
        val now = System.currentTimeMillis()
        val next = open.firstOrNull { it.status == ShareStatus.PENDING && (it.nextAttemptAt ?: 0) <= now }
            ?: return open.mapNotNull { it.nextAttemptAt }.minOrNull()?.minus(now)?.coerceAtLeast(500) ?: 1_000
        process(next)
        return 0
    }

    /** Runs [block] holding the printer, with [PrinterStatus.printing] set meanwhile (1.1.0). */
    private suspend fun <T> locked(block: suspend () -> T): T = printLock.withLock {
        _status.update { it.copy(printing = true) }
        try { block() } finally { _status.update { it.copy(printing = false) } }
    }

    private suspend fun process(r: ShareRecordEntity) = locked {
        val slot = settings.current().printer
        _status.value = _status.value.copy(setUp = slot.isSetUp)
        val now = System.currentTimeMillis()
        if (!slot.isSetUp) return@locked hold(r, PrinterError.NOT_SET_UP, 15_000)
        if (!link.hasPermission()) return@locked hold(r, PrinterError.NO_PERMISSION, 5_000)
        if (!link.isEnabled()) return@locked hold(r, PrinterError.BLUETOOTH_OFF, 5_000)

        // V1: counter at 0 strips → ask staff "ganti rol kertas?" before this print (they can override).
        if (PaperRoll.needsNewRoll(settings.current().stripsLeft, rollOverride)) {
            records.update(r.copy(nextAttemptAt = now + ROLL_HOLD_MS, lastError = ROLL_EMPTY))
            _status.value = _status.value.copy(rollEmpty = true)
            banner.value = StaffMessage(context.getString(R.string.v1_roll_empty_banner))
            AppLog.i("PrintQueue", "Print ${r.id} held: paper counter at 0")
            return@locked
        }
        val attempts = r.attempts + 1
        val working = records.transition(r.id, ShareStatus.IN_PROGRESS, "attempt $attempts", "system") { it.copy(attempts = attempts, progress = 0f) } ?: return@locked
        try {
            link.ensureConnected(slot.address)
            _status.value = _status.value.copy(connected = true)
            val before = link.paperStatus()
            if (before?.paperOut == true) {
                _status.value = _status.value.copy(paperOut = true)
                records.transition(r.id, ShareStatus.PENDING, "paper out", "system") { it.copy(attempts = r.attempts, nextAttemptAt = now + RetryPolicy.PAPER_POLL_MS, lastError = PrinterError.PAPER_OUT.name) }
                showProblem(PrinterError.PAPER_OUT)
                return@locked
            }
            _status.value = _status.value.copy(paperOut = false, paperNearEnd = before?.nearEnd == true)
            val media = r.mediaIds.split(',').firstOrNull()?.toLongOrNull()?.let { db.media().get(it) }
                ?: throw IllegalStateException("Photo for this print no longer exists")
            val raster = withContext(Dispatchers.Default) { ThermalRaster.fromFile(media.path, slot) }
            sendCopies(raster, slot, r.copies) { p -> records.update(working.copy(progress = p)) }
            // Round D1: paper used by this job (strip + feed per copy) for the roll counter and the event report.
            val device = settings.current()
            val paperMm = PaperRoll.printMm(raster.rows, r.copies, device.paperFeedMm)
            records.transition(r.id, ShareStatus.SENT, "printed", "system", paperMm) { it.copy(progress = 1f, lastError = null, nextAttemptAt = null) }
            settings.addPaperUsed(paperMm, PaperRoll.stripMm(raster.rows))
            val after = runCatching { link.paperStatus() }.getOrNull()
            if (after?.paperOut == true) { _status.value = _status.value.copy(paperOut = true); showProblem(PrinterError.PAPER_OUT) }
            else if (records.openPrintCount() == 0) clearBanner()
            _status.value = _status.value.copy(lastError = null, paperNearEnd = after?.nearEnd == true)
            AppLog.i("PrintQueue", "Printed ${r.id} (${r.copies} copies)")
        } catch (e: PrinterException) {
            handleError(r, attempts, e.error)
        } catch (e: Exception) {
            AppLog.e("PrintQueue", "Print ${r.id} failed", e)
            records.transition(r.id, ShareStatus.FAILED, e.message, "system") { it.copy(lastError = e.message?.take(120)) }
        }
    }

    private suspend fun sendCopies(raster: RasterJob, slot: PrinterSlot, copies: Int, onProgress: suspend (Float) -> Unit) {
        val segs = EscPos.job(raster.packed, raster.rowBytes, slot.tuning, slot.cutter)
        val total = segs.size * copies
        var lastReported = -1
        repeat(copies) { c ->
            var done = 0
            link.send(segs, EscPos.timeBudgetMs(raster.rows)) { i -> done = i + 1 }
            val pct = ((c * segs.size + done) * 100) / total
            if (pct != lastReported) { lastReported = pct; onProgress(pct / 100f) }
        }
    }

    private suspend fun handleError(r: ShareRecordEntity, attempts: Int, error: PrinterError) {
        val now = System.currentTimeMillis()
        _status.value = _status.value.copy(connected = link.isConnected, lastError = error, lastErrorAt = now)
        AppLog.w("PrintQueue", "Print ${r.id} attempt $attempts: $error")
        when (error) {
            PrinterError.NOT_CONNECTED -> {
                if (RetryPolicy.shouldGiveUp(attempts, r.queuedAt, now)) {
                    records.transition(r.id, ShareStatus.FAILED, "not connected after $attempts attempts", "system") { it.copy(lastError = error.name) }
                } else {
                    records.transition(r.id, ShareStatus.PENDING, "not connected", "system") { it.copy(nextAttemptAt = now + RetryPolicy.reconnectDelayMs(attempts), lastError = error.name) }
                }
            }
            PrinterError.INTERRUPTED -> records.transition(r.id, ShareStatus.FAILED, "print interrupted", "system") { it.copy(lastError = error.name) }
            PrinterError.NOT_RESPONDING -> records.transition(r.id, ShareStatus.UNCERTAIN, "printer not responding", "system") { it.copy(lastError = error.name) }
            else -> records.transition(r.id, ShareStatus.PENDING, error.name, "system") { it.copy(attempts = r.attempts, nextAttemptAt = now + 5_000, lastError = error.name) }
        }
        showProblem(error)
    }

    private suspend fun hold(r: ShareRecordEntity, error: PrinterError, retryMs: Long) {
        records.update(r.copy(nextAttemptAt = System.currentTimeMillis() + retryMs, lastError = error.name))
        _status.value = _status.value.copy(lastError = error, connected = false, lastErrorAt = System.currentTimeMillis())
        showProblem(error)
    }

    private fun showProblem(e: PrinterError) {
        banner.value = StaffMessage(context.getString(messageFor(e)))
    }

    private fun clearBanner() {
        if (banner.value?.text?.let { t -> PrinterError.entries.any { context.getString(messageFor(it)) == t } } == true) banner.value = null
    }

    /** Test print through the same link (not counted, no record; D55). */
    suspend fun testPrint(eventName: String): Result<Unit> = locked {
        val slot = settings.current().printer
        try {
            if (!slot.isSetUp) throw PrinterException(PrinterError.NOT_SET_UP)
            link.ensureConnected(slot.address)
            if (link.paperStatus()?.paperOut == true) throw PrinterException(PrinterError.PAPER_OUT)
            val bmp = TestPage.render(slot.paperDots, eventName, BuildConfig.VERSION_NAME, slot.name)
            val raster = withContext(Dispatchers.Default) { ThermalRaster.fromBitmap(bmp, slot) }
            bmp.recycle()
            link.send(EscPos.job(raster.packed, raster.rowBytes, slot.tuning, slot.cutter), EscPos.timeBudgetMs(raster.rows)) {}
            // The test page uses paper too (not the strip length estimate, though).
            settings.addPaperUsed(PaperRoll.printMm(raster.rows, 1, settings.current().paperFeedMm), 0)
            _status.value = _status.value.copy(connected = true, lastError = null, paperOut = false)
            settings.setLastTestPrint(System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: PrinterException) {
            _status.value = _status.value.copy(lastError = e.error, connected = link.isConnected)
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** 1.1.0 "Dorong kertas": about 3 cm of blank paper through the same link (counted as paper used). */
    suspend fun pushPaper(): Result<Unit> = quickCommand(EscPos.pushFeed()).onSuccess {
        settings.addPaperUsed(EscPos.PUSH_FEED_MM, 0)
    }

    /** 1.1.0 "Potong": feed to the cutter and cut (only offered when the cutter is on). */
    suspend fun cutPaper(): Result<Unit> = quickCommand(EscPos.cutOnly())

    private suspend fun quickCommand(bytes: ByteArray): Result<Unit> = locked {
        val slot = settings.current().printer
        try {
            if (!slot.isSetUp) throw PrinterException(PrinterError.NOT_SET_UP)
            link.ensureConnected(slot.address)
            link.send(listOf(com.snapsi.booth.core.print.Segment(bytes, 0)), QUICK_BUDGET_MS) {}
            _status.update { it.copy(connected = true) }
            Result.success(Unit)
        } catch (e: PrinterException) {
            _status.update { it.copy(lastError = e.error, connected = link.isConnected) }
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 1.1.0 auto-reconnect: while the booth runs (locked) with a printer set up and the switch on, check the link
     * every [PROBE_MS] when idle and reconnect with back-off (2, 5, 10, 30 s, then every 60 s). Reconnects are
     * logged and shown in [status].
     */
    fun startAutoReconnect(scope: CoroutineScope) {
        scope.launch {
            settings.state.map { Triple(it.locked, it.autoReconnect, it.printer.address) }.distinctUntilChanged().collectLatest { (running, on, addr) ->
                _status.update { it.copy(reconnecting = false, reconnectAttempt = 0, nextReconnectAt = 0) }
                if (running && on && addr.isNotBlank()) keepConnected(addr)
            }
        }
    }

    private suspend fun keepConnected(addr: String) {
        var attempt = 0
        while (true) {
            if (!link.hasPermission() || !link.isEnabled()) {
                _status.update { it.copy(reconnecting = false, connected = false) }
                delay(10_000)
                continue
            }
            if (isAlive()) {
                if (attempt > 0) {
                    val now = System.currentTimeMillis()
                    AppLog.i("Printer", "Auto-reconnect: link back after $attempt tries")
                    _status.update { it.copy(reconnects = it.reconnects + 1, lastReconnectAt = now) }
                }
                attempt = 0
                _status.update { it.copy(reconnecting = false, reconnectAttempt = 0, nextReconnectAt = 0, connected = true) }
                delay(PROBE_MS)
                continue
            }
            attempt++
            val wait = RetryPolicy.autoReconnectDelayMs(attempt)
            if (attempt == 1) AppLog.w("Printer", "Auto-reconnect: link lost, trying again")
            _status.update { it.copy(connected = false, reconnecting = true, reconnectAttempt = attempt, nextReconnectAt = System.currentTimeMillis() + wait) }
            delay(wait)
            printLock.withLock { runCatching { link.ensureConnected(addr) } }
                .onFailure { AppLog.w("Printer", "Auto-reconnect try $attempt failed: ${it.message}") }
        }
    }

    /** True when connected; asks the printer for its paper status when idle so a dropped link is noticed. */
    private suspend fun isAlive(): Boolean {
        if (printLock.isLocked) return true // a job is talking to the printer right now
        return printLock.withLock {
            if (!link.isConnected) false else runCatching { link.paperStatus(); true }.getOrDefault(false)
        }
    }

    /** Connects in the background on event start (F01 warm-up). */
    suspend fun warmUp() {
        val slot = settings.current().printer
        if (!slot.isSetUp || !link.hasPermission() || !link.isEnabled()) return
        printLock.withLock { runCatching { link.ensureConnected(slot.address) }.onSuccess { _status.value = _status.value.copy(connected = true, setUp = true) } }
    }

    fun disconnect() = link.close()

    companion object {
        /** lastError marker of a print held by the empty-roll prompt (not a PrinterError). */
        const val ROLL_EMPTY = "ROLL_EMPTY"
        private const val ROLL_HOLD_MS = 30 * 60_000L
        private const val QUICK_BUDGET_MS = 5_000L
        /** How often an idle link is checked while the booth runs. */
        private const val PROBE_MS = 20_000L

        fun messageFor(e: PrinterError): Int = when (e) {
            PrinterError.BLUETOOTH_OFF -> R.string.printer_err_bt_off
            PrinterError.NO_PERMISSION -> R.string.printer_err_permission
            PrinterError.NOT_SET_UP -> R.string.printer_err_not_set_up
            PrinterError.NOT_CONNECTED -> R.string.printer_err_not_connected
            PrinterError.PAPER_OUT -> R.string.printer_err_paper_out
            PrinterError.INTERRUPTED -> R.string.printer_err_interrupted
            PrinterError.NOT_RESPONDING -> R.string.printer_err_not_responding
        }
    }
}
