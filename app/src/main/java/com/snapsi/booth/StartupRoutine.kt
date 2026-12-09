package com.snapsi.booth

import com.snapsi.booth.data.db.SessionEntity
import com.snapsi.booth.data.files.AppFiles
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the splash should do after start-up (F01 routing table). */
sealed interface Startup {
    data class Route(
        val target: Target,
        val recover: List<SessionEntity>,
        val whatsNew: Boolean,
    ) : Startup

    data class StorageProblem(val message: String) : Startup

    enum class Target { WIZARD, EVENTS, WELCOME }
}

/** The start-up sequence on the splash (F01): storage, state, validation, recovery, warm-up, route. */
class StartupRoutine(private val c: AppContainer) {

    suspend fun run(): Startup = withContext(Dispatchers.IO) { runSteps() }

    private suspend fun runSteps(): Startup {
        val s0 = c.settings.ensureIdentity()
        // An interrupted "Reset app data" is finished before anything else (F36 edge case).
        if (s0.resetPending) {
            AppLog.w("Startup", "Finishing an interrupted reset")
            c.resetAppData()
        }
        // 1. Storage: open the database (migrations run here). A failure is fatal → storage problem screen.
        try {
            c.db.openHelper.writableDatabase
        } catch (e: Exception) {
            AppLog.e("Startup", "Database failed to open", e)
            return Startup.StorageProblem(e.message ?: e.javaClass.simpleName)
        }
        val s = c.settings.ensureIdentity()
        val whatsNew = s.lastVersionCode in 1 until BuildConfig.VERSION_CODE
        if (s.lastVersionCode != BuildConfig.VERSION_CODE) c.settings.setLastVersionCode(BuildConfig.VERSION_CODE)

        // 4. Recovery: payments left pending can't be re-checked offline in Mode A → expired (F42/F01).
        c.db.payments().pending().forEach { p -> c.payments.expire(p.id) }
        // Print records left printing go back to pending: done when the queue starts (PrintQueue.start).

        val banners = mutableListOf<String>()
        val now = System.currentTimeMillis()
        if (now < BuildConfig.BUILD_TIME - 86_400_000L) banners += c.app.getString(R.string.startup_clock_wrong)
        if (c.files.freeBytes() < AppFiles.STARTUP_WARN_FREE) banners += c.app.getString(R.string.startup_storage_low)

        // 3. Validate the active event; incomplete events still route, with a staff banner.
        val active = s.activeEventId?.let { c.events.get(it) }
        if (s.activeEventId != null && active == null) c.settings.setActiveEvent(null)
        var recover = emptyList<SessionEntity>()
        if (active != null) {
            val problems = mutableListOf<String>()
            if (active.config.enabledModes.isEmpty()) problems += c.app.getString(R.string.startup_no_modes)
            val layouts = runCatching { c.layoutsForEvent(active) }.getOrDefault(emptyList())
            val bad = layouts.filter { l -> runCatching { c.layouts.load(l.id) }.getOrNull() == null }
            if (bad.isNotEmpty()) problems += c.app.getString(R.string.startup_bad_layouts, bad.joinToString { it.name })
            if (c.assets.check(active.id, full = false).isNotEmpty()) problems += c.app.getString(R.string.startup_missing_assets)
            if (problems.isNotEmpty()) banners += c.app.getString(R.string.startup_incomplete, problems.joinToString("; "))
            recover = c.sessions.inProgress().filter { it.eventId == active.id && c.sessions.shotsOf(it).isNotEmpty() }
            // In-progress sessions without any shot are just discarded.
            c.sessions.inProgress().filter { c.sessions.shotsOf(it).isEmpty() }.forEach { c.sessions.discard(it.id) }
        }
        if (banners.isNotEmpty()) c.staffBanner.value = StaffMessage(banners.joinToString("\n"))

        // 5. Background housekeeping (doesn't block routing).
        c.appScope.launch {
            runCatching { c.assets.garbageCollect() }
            runCatching { c.db.shareTokens().deleteExpired(System.currentTimeMillis() - 7 * 86_400_000L) }
        }

        // 6. Route.
        val target = when {
            c.events.count() == 0 && !s.hasPin && !s.firstRunDone -> Startup.Target.WIZARD
            active == null -> Startup.Target.EVENTS
            else -> Startup.Target.WELCOME
        }
        AppLog.i("Startup", "Route $target (recover=${recover.size})")
        return Startup.Route(target, recover, whatsNew)
    }
}
