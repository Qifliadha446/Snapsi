package com.snapsi.booth

import android.app.Application
import com.snapsi.booth.compose.GalleryPublisher
import com.snapsi.booth.data.db.AppDatabase
import com.snapsi.booth.compose.SessionProcessor
import com.snapsi.booth.compose.SessionExtras
import com.snapsi.booth.core.layout.BuiltInLayouts
import com.snapsi.booth.data.db.LayoutEntity
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.data.repo.LayoutRepository
import com.snapsi.booth.data.repo.RecordsRepository
import com.snapsi.booth.printing.PrintQueue
import com.snapsi.booth.server.OfflineShareService
import com.snapsi.booth.data.repo.PaymentRepository
import com.snapsi.booth.data.repo.AssetRepository
import com.snapsi.booth.data.repo.DataManager
import com.snapsi.booth.data.repo.EventBundleIO
import androidx.room.withTransaction
import com.snapsi.booth.core.event.PaymentMode
import com.snapsi.booth.core.qris.Qris
import com.snapsi.booth.core.qris.QrisResult
import com.snapsi.booth.core.qr.WifiConfig
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.repo.Event
import com.snapsi.booth.data.repo.EventRepository
import com.snapsi.booth.data.repo.LoadedLayout
import com.snapsi.booth.data.repo.LockManager
import com.snapsi.booth.data.repo.SessionRepository
import com.snapsi.booth.data.secure.SecretBox
import com.snapsi.booth.data.settings.DeviceSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

/** Survey rows whose question starts with this are disclaimer acceptances, not survey answers (F12). */
const val DISCLAIMER_PREFIX = "[disclaimer]"

/** A message for the staff banner on guest screens (printer problems, incomplete event). */
data class StaffMessage(val text: String, val forGuests: Boolean = false)

/** Manual dependency container (D5). One per process, owned by [SnapsiApp]. */
class AppContainer(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val files = AppFiles(app)
    val db: AppDatabase by lazy { AppDatabase.build(app) }
    val settings = DeviceSettings(app)
    val secrets = SecretBox()
    val events by lazy { EventRepository(db, settings, files) }
    val lock by lazy { LockManager(settings) }
    val sessions by lazy { SessionRepository(db) { eventId, sessionId -> files.signatureFile(eventId, sessionId) } }
    val gallery by lazy { GalleryPublisher(app) }
    val layouts by lazy { LayoutRepository(db, files) }
    /** Phone polish round: rendered layout previews for the chooser (off the main thread, cached). */
    val layoutPreviews by lazy { com.snapsi.booth.compose.LayoutPreviews(files) }
    val records by lazy { RecordsRepository(db) }
    val printQueue by lazy { PrintQueue(app, db, records, settings, staffBanner) }
    val share by lazy { OfflineShareService(app, db, files, appScope) }
    val payments by lazy { PaymentRepository(db, settings, records) }
    val assets by lazy { AssetRepository(db, files) }
    val data by lazy { DataManager(app, db, files, settings) }
    val bundles by lazy { EventBundleIO(db, files) { settings.current().deviceId } }
    val startup by lazy { StartupRoutine(this) }
    val eventFiles by lazy { com.snapsi.booth.data.repo.EventFileStore(app, files) }
    /** Round D3 sounds (TTS starts on first use). */
    val sounds by lazy { com.snapsi.booth.sound.SoundEngine(app) }
    /** Round D4 event report data. */
    val reports by lazy { com.snapsi.booth.data.repo.ReportRepository(db) }
    /** Round D5 end-of-event backup. */
    val backups by lazy { com.snapsi.booth.data.repo.BackupRepository(this) }
    /** 1.1.0 in-app updater (GitHub Releases). */
    val updates by lazy { com.snapsi.booth.update.UpdateManager(app, this) }
    /** V1 readiness check (dashboard + "cek kesiapan booth"). */
    val readiness by lazy { com.snapsi.booth.data.repo.ReadinessChecker(app, this) }
    val processor by lazy {
        SessionProcessor(files, sessions, gallery, { id, uri -> db.media().setGalleryUri(id, uri) }, { id, size, w, h -> db.media().setFileInfo(id, size, w, h) })
    }

    private val _hardwareTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Volume-key presses forwarded by the activity (F06 hardware trigger). */
    val hardwareTriggers: SharedFlow<Unit> = _hardwareTriggers
    fun emitHardwareTrigger() { _hardwareTriggers.tryEmit(Unit) }

    /** Set while the welcome screen is visible, so volume keys only start sessions there. */
    @Volatile var volumeTriggerActive = false

    val staffBanner = MutableStateFlow<StaffMessage?>(null)

    fun onAppStart() {
        appScope.launch { runCatching { layouts.ensureBuiltIns() }.onFailure { AppLog.e("App", "Built-in layouts", it) } }
        printQueue.start(appScope)
        // 1.1.0: old update downloads go; check for an update.
        updates.housekeeping()
        updates.checkIfDue()
        ProcessLifecycleOwner.get().lifecycle.addObserver(LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_STOP -> share.onAppBackground()
                Lifecycle.Event.ON_START -> share.onAppForeground()
                else -> Unit
            }
        })
    }

    /**
     * 1.1.0 (D158) "mulai booth": open the printer link in the background (never blocks the start) and keep it
     * until the event ends — closeEvent, deleting the active event, reset, or staff "Putuskan".
     */
    fun onBoothStart() {
        appScope.launch { runCatching { printQueue.openForBooth() }.onFailure { AppLog.e("Printer", "Booth start connect", it) } }
    }

    /** The welcome screen of an event opened (F01 warm-up, D63): start the server, connect the printer. */
    fun onEventLaunched(event: Event) {
        appScope.launch {
            if (event.config.sharing.offlineQr) share.ensureRunning()
            printQueue.warmUp()
        }
    }

    /** Items for the idle slideshow and slideshow mode: newest first (display filters are applied in A3). */
    suspend fun slideshowItems(event: Event, limit: Int = 40): List<com.snapsi.booth.data.db.MediaEntity> =
        displayFilter(event, db.media().forEvent(event.id)).sortedByDescending { it.createdAt }.take(limit)

    /** F30 display filter (type flags + last N hours) over media rows whose file still exists. */
    fun displayFilter(event: Event, items: List<com.snapsi.booth.data.db.MediaEntity>, now: Long = System.currentTimeMillis()) =
        com.snapsi.booth.core.display.DisplayRules.filter(items, event.config.display, now) { it.toDisplayItem() }
            .filter { java.io.File(it.path).isFile }

    /** Wi-Fi join details with the decrypted password (F18). */
    suspend fun wifiConfig(): WifiConfig? {
        val s = settings.current()
        if (s.wifiSsid.isBlank()) return null
        return WifiConfig(s.wifiSsid, s.wifiSecurity, secrets.decrypt(s.wifiPasswordSealed).orEmpty(), s.wifiHidden)
    }

    /** After an event is created: attach the default layout (F09 built-in default, D40). */
    suspend fun onEventCreated(eventId: String) {
        layouts.ensureBuiltIns()
        events.updateConfig(eventId) { c ->
            if (c.layouts.layoutIds.isNotEmpty()) c else c.copy(layouts = c.layouts.copy(layoutIds = listOf(BuiltInLayouts.DEFAULT_ID)))
        }
    }

    /** The event's layouts; installs and attaches the built-in default when it has none (F09). */
    suspend fun layoutsForEvent(event: Event): List<LayoutEntity> {
        val list = layouts.forEvent(event)
        if (list.isNotEmpty()) return list
        onEventCreated(event.id)
        return listOfNotNull(db.layouts().get(BuiltInLayouts.DEFAULT_ID))
    }

    suspend fun deleteEvent(eventId: String, deleteMedia: Boolean): Boolean {
        val wasActive = settings.current().activeEventId == eventId
        val ok = events.delete(eventId, deleteMedia)
        if (ok && wasActive) { share.stop(); printQueue.disconnect() }
        // Layouts only this event used are removed; assets are collected by the GC after the grace period (D12, F05).
        if (ok) {
            val used = events.all().flatMap { it.config.layouts.layoutIds }.toSet()
            layouts.allNow().filter { !it.builtIn && it.id !in used }.forEach { layouts.delete(it.id) }
        }
        return ok
    }

    /** Deletes all share and payment records of an event (F32); refused while a payment is open. */
    suspend fun deleteEventRecords(eventId: String): Boolean {
        if (db.payments().blockingCount(eventId) > 0) return false
        val ids = db.shares().forEvent(eventId).map { it.id } + db.payments().forEvent(eventId).map { it.id }
        db.withTransaction {
            ids.chunked(500).forEach { db.recordEvents().deleteFor(it) }
            db.shares().deleteForEvent(eventId)
            db.payments().deleteForEvent(eventId)
            db.printUsage().deleteForEvent(eventId)
            db.survey().deleteForEvent(eventId)
        }
        AppLog.i("Records", "Deleted records of event $eventId")
        return true
    }

    /** Reset app data (F36): stop workers and the server, disconnect the printer, then wipe in order. */
    suspend fun resetAppData() {
        share.stop()
        printQueue.disconnect()
        staffBanner.value = null
        data.resetAll()
        kotlinx.coroutines.withContext(Dispatchers.Main) {
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.getEmptyLocaleList())
        }
    }

    /** Closes the running event (F01: back to the splash). */
    suspend fun closeEvent() {
        events.setActive(null)
        share.stop()
        printQueue.disconnect()
    }

    /**
     * Resolves the layout for a capture (F09): the requested one, else the event's selected one (index clamped),
     * else the built-in default. A layout that fails to parse throws (layout-load error with retry, F10).
     */
    suspend fun resolveLayout(event: Event, layoutId: String?): LoadedLayout {
        val list = layoutsForEvent(event)
        val id = layoutId?.takeIf { want -> list.any { it.id == want } || db.layouts().get(want) != null }
            ?: list.getOrNull(event.config.layouts.selectedIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0)))?.id
            ?: BuiltInLayouts.DEFAULT_ID
        return layouts.load(id) ?: run {
            layouts.ensureBuiltIns()
            layouts.load(BuiltInLayouts.DEFAULT_ID) ?: error("No layout available")
        }
    }

    /** The on-device download link for a session, used by QR layers (F18; M5). */
    suspend fun offlineLinkFor(event: Event, sessionId: String): String? =
        if (!event.config.sharing.offlineQr) null else share.linkFor(event.id, sessionId, event.config.sharing.offlineLinkHours)

    /** Links a payment to the session it paid for (F42/F32). */
    suspend fun onPaymentUsed(paymentId: String, sessionId: String) = payments.linkSession(paymentId, sessionId)

    /**
     * Free sessions still write a `free` payment record (F06 phase 4, F32): payment off, or a package priced 0
     * (Round C). Returns its id, or null when the session must be paid.
     */
    suspend fun recordFreeIfNeeded(event: Event, pkg: com.snapsi.booth.core.event.PricePackage?, mode: com.snapsi.booth.core.event.CaptureMode): String? =
        if (!com.snapsi.booth.core.flow.GuestFlowRules.paymentNeeded(event.config, pkg, mode)) payments.recordFree(event.id, pkg).id else null

    /** The payment provider for the event (Round C): Mode A static QRIS now; a gateway can be plugged in here. */
    fun paymentProvider(event: Event): com.snapsi.booth.core.payment.PaymentProvider =
        com.snapsi.booth.core.payment.StaticQrisProvider({ qrisPayload() }, event.config.payment.embedAmount)

    /** 1.1.0 "Siapkan acara": the facts the guide and the "Acara" readiness group need for [event]. */
    suspend fun setupFacts(event: Event): com.snapsi.booth.core.setup.SetupFacts = com.snapsi.booth.core.setup.SetupFacts(
        name = event.name,
        layoutCount = runCatching { layouts.forEvent(event).size }.getOrDefault(0),
        qrisValid = qrisPayload()?.let { Qris.validate(it) is QrisResult.Valid } == true,
    )

    /** The merchant QRIS payload (decrypted), or null when not set up (F42 Mode A). */
    suspend fun qrisPayload(): String? = secrets.decrypt(settings.current().qrisSealed)

    /** Stores a new QRIS payload; every change is logged with the old and new merchant name (F42 Security). */
    suspend fun setQris(payload: String) {
        val old = qrisPayload()?.let { (Qris.validate(it) as? QrisResult.Valid)?.info?.merchantName } ?: "-"
        val new = (Qris.validate(payload) as? QrisResult.Valid)?.info?.merchantName ?: "?"
        settings.setQris(secrets.encrypt(payload))
        records.audit("qris", "qris", old, new, "merchant QR changed", "staff")
        AppLog.i("Payment", "QRIS changed")
    }

    /** A paid extra copy (F42 extra print) goes straight to the print queue, linked to its payment. */
    suspend fun enqueuePaidExtra(event: Event, sessionId: String, paymentId: String) {
        val media = sessions.media(sessionId).firstOrNull { it.kind == com.snapsi.booth.data.db.MediaKind.COMPOSITE } ?: return
        printQueue.enqueue(event, sessionId, media.id, 1, paymentId, "guest")
    }

    /** Processing after the last shot (F10 steps 11–13): composite with the event's default filter, media rows. */
    suspend fun finishSession(event: Event, sessionId: String) {
        val session = sessions.get(sessionId) ?: error("Session not found")
        val layout = resolveLayout(event, session.layoutId)
        val composite = processor.finish(event, sessionId, layout, offlineLinkFor(event, sessionId), event.config.capture.filter, extrasFor(event.id, sessionId))
        composite?.let { db.survey().setFileName(sessionId, it.fileName) }
        AppLog.i("Session", "Finished $sessionId")
    }

    /** GIF/boomerang processing (Round A): MP4 + GIF + thumbnail from the session's frames, then media rows. */
    suspend fun finishAnimation(event: Event, sessionId: String, boomerang: Boolean) {
        val session = sessions.get(sessionId) ?: error("Session not found")
        val frames = sessions.shotsOf(session).map { it.path }.filter { java.io.File(it).isFile }
        if (frames.isEmpty()) error("No frames captured")
        val items = com.snapsi.booth.compose.AnimationMaker(event.config.capture.filter)
            .make(frames, boomerang, files.animations(event.id), sessionId, event.id)
        sessions.completeAnimation(sessionId, items)
        items.firstOrNull { it.kind == com.snapsi.booth.data.db.MediaKind.GIF || it.kind == com.snapsi.booth.data.db.MediaKind.BOOMERANG_GIF }
            ?.let { db.survey().setFileName(sessionId, it.fileName) }
        // Frames were temporary working files.
        frames.forEach { java.io.File(it).delete() }
        AppLog.i("Session", "Finished ${if (boomerang) "boomerang" else "GIF"} $sessionId (${frames.size} frames)")
    }

    /** Stores the gate result (F12): disclaimer acceptance row, survey answers, signature PNG. */
    suspend fun saveGate(event: Event, sessionId: String, disclaimerAccepted: Boolean, answers: List<Pair<String, String>>, signature: android.graphics.Bitmap?) {
        val now = System.currentTimeMillis()
        val rows = buildList {
            if (disclaimerAccepted) add(com.snapsi.booth.data.db.SurveyAnswerEntity(eventId = event.id, sessionId = sessionId, mediaFileName = null,
                question = DISCLAIMER_PREFIX + " " + event.config.disclaimer.text.take(80), answer = "accepted", at = now))
            answers.forEach { (q, a) -> add(com.snapsi.booth.data.db.SurveyAnswerEntity(eventId = event.id, sessionId = sessionId, mediaFileName = null, question = q, answer = a, at = now)) }
        }
        db.survey().deleteSession(sessionId)
        if (rows.isNotEmpty()) db.survey().insertAll(rows)
        signature?.let { bmp ->
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                java.io.FileOutputStream(files.signatureFile(event.id, sessionId)).use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    /** Survey answers (in order, disclaimer rows excluded) and the signature file for field layers (F12). */
    suspend fun extrasFor(eventId: String, sessionId: String): SessionExtras = SessionExtras(
        surveyAnswers = db.survey().forSession(sessionId).filter { !it.question.startsWith(DISCLAIMER_PREFIX) }.map { it.answer },
        signaturePath = files.signatureFile(eventId, sessionId).takeIf { it.isFile }?.path,
    )

    /** Guest filter choice on the review screen: re-renders the composite in place (Round A). */
    suspend fun applyFilter(event: Event, sessionId: String, filter: com.snapsi.booth.core.filter.PhotoFilter) {
        val session = sessions.get(sessionId) ?: return
        val composite = sessions.media(sessionId).firstOrNull { it.kind == com.snapsi.booth.data.db.MediaKind.COMPOSITE } ?: return
        processor.rerender(event, composite, resolveLayout(event, session.layoutId), offlineLinkFor(event, sessionId), filter, extrasFor(event.id, sessionId))
    }

    /**
     * The session is finished (Round C: after processing, or when the guest leaves the optional review): publish to
     * the gallery and queue the package's prints (or one copy with the classic automatic print) unless something
     * was queued already (F13/F19). Idempotent. Returns true if a print was queued.
     */
    suspend fun confirmSession(event: Event, sessionId: String): Boolean {
        runCatching { processor.publish(event, sessionId) }.onFailure { AppLog.w("Session", "Publish failed", it) }
        val p = event.config.print
        val session = sessions.get(sessionId) ?: return false
        val composite = sessions.media(sessionId).firstOrNull { it.kind == com.snapsi.booth.data.db.MediaKind.COMPOSITE } ?: return false
        val printer = settings.current().printer
        val copies = com.snapsi.booth.core.flow.GuestFlowRules.autoPrintCopies(
            session.packagePrints, p.enabled, p.automatic, printer.isSetUp,
            alreadyQueued = db.shares().forSession(sessionId, com.snapsi.booth.data.db.Channel.PRINT).isNotEmpty(),
        )
        if (copies == 0) {
            if (session.packagePrints > 0 && p.enabled && !printer.isSetUp) AppLog.w("Session", "Package prints for $sessionId not queued: printer not set up")
            return false
        }
        val r = printQueue.enqueue(event, sessionId, composite.id, copies, session.paymentId, "system")
        if (r !is PrintQueue.EnqueueResult.Queued) AppLog.w("Session", "Package prints for $sessionId not queued: $r")
        return r is PrintQueue.EnqueueResult.Queued
    }
}

fun com.snapsi.booth.data.db.MediaEntity.toDisplayItem() =
    com.snapsi.booth.core.display.DisplayItem(id, sessionId, kind, createdAt)
