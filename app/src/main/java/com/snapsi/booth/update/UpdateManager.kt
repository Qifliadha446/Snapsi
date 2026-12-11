package com.snapsi.booth.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import androidx.annotation.RequiresApi
import android.provider.Settings
import com.snapsi.booth.AppContainer
import com.snapsi.booth.BuildConfig
import com.snapsi.booth.data.files.AppLog
import com.snapsi.booth.kiosk.Kiosk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** What went wrong, as a key the UI turns into EN/ID text. */
enum class UpdateError {
    NO_INTERNET, FEED_NOT_FOUND, FEED_INVALID, DOWNLOAD_FAILED, NO_SPACE, MANUAL_INSTALL_NEEDED,
    SIZE_MISMATCH, HASH_MISMATCH, NOT_AN_APK, WRONG_PACKAGE, NOT_NEWER, WRONG_SIGNATURE,
    INSTALL_FAILED, INSTALL_ABORTED, INSTALL_BLOCKED, INSTALL_CONFLICT, INSTALL_INCOMPATIBLE, INSTALL_INVALID, INSTALL_STORAGE,
}

/** The updater's state for Settings → About and the dashboard banner. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class Ready(val info: UpdateInfo, val file: File) : UpdateState
    data class Installing(val info: UpdateInfo) : UpdateState
    /** [info] / [file] kept so "Coba lagi" can retry the download or the install. */
    data class Failed(val error: UpdateError, val info: UpdateInfo? = null, val file: File? = null, val detail: String? = null) : UpdateState
}

/** The update the UI can act on (banner + "Update sekarang"), whatever the current step is. */
val UpdateState.pendingInfo: UpdateInfo?
    get() = when (this) {
        is UpdateState.Available -> info
        is UpdateState.Downloading -> info
        is UpdateState.Ready -> info
        is UpdateState.Installing -> info
        is UpdateState.Failed -> info?.takeIf { error != UpdateError.MANUAL_INSTALL_NEEDED }
        else -> null
    }

/**
 * In-app updater from GitHub Releases (1.1.0): reads update.json from the latest release (no API, no token),
 * downloads the APK to cacheDir/updates/, verifies size, SHA-256, package, version and signing certificate, then
 * installs it with the PackageInstaller session API. Staff only; never shown on guest screens.
 */
class UpdateManager(private val context: Context, private val c: AppContainer) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state
    private val mutex = Mutex()
    private var lastAutoFailureAt = 0L
    private var downloadJob: Job? = null

    val updatesDir: File get() = File(context.cacheDir, UPDATES_DIR)

    /** App start / dashboard: checks when automatic checks are on and the last one is 6 h old. Silent on failure. */
    fun checkIfDue() {
        c.appScope.launch {
            val s = c.settings.current()
            val now = System.currentTimeMillis()
            if (!s.updateAutoCheck) return@launch
            if (!UpdateRules.checkDue(s.updateLastCheckAt, now)) return@launch
            if (lastAutoFailureAt > 0 && now - lastAutoFailureAt < UpdateRules.FAILED_RETRY_MS) return@launch
            check(manual = false)
        }
    }

    /** "Cek update". On a manual check every problem is shown; automatic checks fail silently. */
    suspend fun check(manual: Boolean) {
        if (!mutex.tryLock()) return
        try {
            val busy = _state.value
            if (busy is UpdateState.Downloading || busy is UpdateState.Installing) return
            val before = busy
            if (manual) _state.value = UpdateState.Checking
            val result = withContext(Dispatchers.IO) { runCatching { fetchFeed() } }
            val now = System.currentTimeMillis()
            result.onFailure { e ->
                AppLog.w("Update", "Check failed: ${e.javaClass.simpleName} ${e.message}")
                if (manual) _state.value = UpdateState.Failed(errorFor(e), before.pendingInfo)
                else lastAutoFailureAt = now
                return
            }
            val info = result.getOrThrow()
            c.settings.setUpdateLastCheck(now)
            lastAutoFailureAt = 0
            when {
                !UpdateRules.isNewer(BuildConfig.VERSION_CODE, info) -> {
                    _state.value = UpdateState.UpToDate
                    withContext(Dispatchers.IO) { clearDownloads() }
                }
                UpdateRules.needsManualInstall(BuildConfig.VERSION_CODE, info) ->
                    _state.value = UpdateState.Failed(UpdateError.MANUAL_INSTALL_NEEDED, info)
                else -> {
                    AppLog.i("Update", "Update ${info.versionName} (${info.versionCode}) available")
                    val cached = withContext(Dispatchers.IO) { verifiedCache(info) }
                    _state.value = if (cached != null) UpdateState.Ready(info, cached) else UpdateState.Available(info)
                    if (cached == null && c.settings.current().updateAutoDownload) startDownload(info)
                }
            }
        } finally {
            mutex.unlock()
        }
    }

    /** Starts (or restarts) the download of [info]; progress goes to [state]. */
    fun startDownload(info: UpdateInfo) {
        if (downloadJob?.isActive == true) return
        downloadJob = c.appScope.launch { download(info) }
    }

    private suspend fun download(info: UpdateInfo) {
        _state.value = UpdateState.Downloading(info, 0f)
        val target = File(updatesDir.apply { mkdirs() }, UpdateRules.cacheName(info))
        val part = File(updatesDir, target.name + ".part")
        try {
            withContext(Dispatchers.IO) {
                // Only the current download lives here.
                updatesDir.listFiles()?.filter { it.name != target.name && it.name != part.name }?.forEach { it.deleteRecursively() }
                if (c.files.freeBytes() < info.size * 2 + 50L * 1024 * 1024) throw NoSpace()
                val md = MessageDigest.getInstance("SHA-256")
                val conn = open(UpdateRules.apkUrl(info))
                try {
                    if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
                    var done = 0L
                    var lastPct = -1
                    conn.inputStream.use { input ->
                        part.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                done += n
                                if (done > info.size) throw ApkRejected(ApkProblem.SIZE_MISMATCH)
                                out.write(buf, 0, n)
                                md.update(buf, 0, n)
                                val pct = (done * 100 / info.size).toInt()
                                if (pct != lastPct) { lastPct = pct; _state.value = UpdateState.Downloading(info, pct / 100f) }
                            }
                            out.fd.sync()
                        }
                    }
                    val sha = md.digest().joinToString("") { "%02x".format(it) }
                    UpdateRules.checkFile(info, part.length(), sha)?.let { throw ApkRejected(it) }
                } finally {
                    conn.disconnect()
                }
                target.delete()
                if (!part.renameTo(target)) throw IOException("rename failed")
                verifyApk(info, target, checkFile = false)?.let { target.delete(); throw ApkRejected(it) }
            }
            AppLog.i("Update", "Downloaded and verified ${info.versionName}")
            _state.value = UpdateState.Ready(info, target)
        } catch (e: ApkRejected) {
            part.delete(); target.delete()
            AppLog.w("Update", "Downloaded APK refused: ${e.problem}")
            _state.value = UpdateState.Failed(errorFor(e.problem), info)
        } catch (e: NoSpace) {
            part.delete()
            _state.value = UpdateState.Failed(UpdateError.NO_SPACE, info)
        } catch (e: Exception) {
            part.delete()
            AppLog.w("Update", "Download failed: ${e.javaClass.simpleName} ${e.message}")
            _state.value = UpdateState.Failed(if (e is java.net.UnknownHostException || e is java.net.ConnectException) UpdateError.NO_INTERNET else UpdateError.DOWNLOAD_FAILED, info)
        }
    }

    /** Facts for the install rules: guest session, booth running, screen pinning, battery, open prints. */
    suspend fun installBlockers(): List<InstallBlocker> {
        val s = c.settings.current()
        val now = System.currentTimeMillis()
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        return UpdateRules.installBlockers(
            InstallFacts(
                guestSessionActive = UpdateRules.sessionActive(c.sessions.inProgress().map { it.updatedAt }, now),
                boothRunning = s.locked,
                lockTaskActive = Kiosk.isPinned(context),
                batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else 100,
                charging = plugged || status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
                printsOpen = c.records.openPrintCount() > 0,
            ),
        )
    }

    /** Android's "Install unknown apps" switch for Snapsi (needed once). */
    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun unknownSourcesIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Installs the downloaded update. The UI has already asked the staff PIN, checked [installBlockers] and
     * [canInstall]. Verifies the file again, saves the version we come from, then commits a PackageInstaller session;
     * the result arrives in [UpdateInstallReceiver].
     */
    suspend fun install(): Boolean {
        val ready = _state.value as? UpdateState.Ready ?: (_state.value as? UpdateState.Failed)?.let { f ->
            if (f.info != null && f.file?.isFile == true) UpdateState.Ready(f.info, f.file) else null
        } ?: return false
        val info = ready.info
        val problem = withContext(Dispatchers.IO) { verifyApk(info, ready.file, checkFile = true) }
        if (problem != null) {
            ready.file.delete()
            _state.value = UpdateState.Failed(errorFor(problem), info)
            return false
        }
        _state.value = UpdateState.Installing(info)
        c.settings.setPendingUpdate(BuildConfig.VERSION_NAME, info.versionName, info.notesEn, info.notesId)
        return try {
            withContext(Dispatchers.IO) { commitSession(ready.file) }
            AppLog.i("Update", "Install of ${info.versionName} committed")
            true
        } catch (e: Exception) {
            AppLog.e("Update", "Install session failed", e)
            _state.value = UpdateState.Failed(UpdateError.INSTALL_FAILED, info, ready.file, e.message)
            false
        }
    }

    private fun commitSession(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            apk.inputStream().use { input ->
                session.openWrite("base.apk", 0, apk.length()).use { out ->
                    input.copyTo(out, 64 * 1024)
                    session.fsync(out)
                }
            }
            val intent = Intent(context, UpdateInstallReceiver::class.java).setAction(UpdateInstallReceiver.ACTION).setPackage(context.packageName)
            // Mutable: the installer adds the status extras. The intent is explicit, so nobody else can receive it.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(context, id, intent, flags)
            session.commit(pi.intentSender)
        }
    }

    /** Called by [UpdateInstallReceiver] for anything but success (success ends this process). */
    fun onInstallResult(status: Int, message: String?) {
        val current = _state.value
        val info = current.pendingInfo
        val file = info?.let { File(updatesDir, UpdateRules.cacheName(it)) }?.takeIf { it.isFile }
        val error = when (status) {
            PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateError.INSTALL_ABORTED
            PackageInstaller.STATUS_FAILURE_BLOCKED -> UpdateError.INSTALL_BLOCKED
            PackageInstaller.STATUS_FAILURE_CONFLICT -> UpdateError.INSTALL_CONFLICT
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> UpdateError.INSTALL_INCOMPATIBLE
            PackageInstaller.STATUS_FAILURE_INVALID -> UpdateError.INSTALL_INVALID
            PackageInstaller.STATUS_FAILURE_STORAGE -> UpdateError.INSTALL_STORAGE
            else -> UpdateError.INSTALL_FAILED
        }
        AppLog.w("Update", "Install failed: status $status $message")
        c.appScope.launch { c.settings.clearPendingUpdate() }
        _state.value = UpdateState.Failed(error, info, file, message)
    }

    /** "Coba lagi": install again when the file is still there, else download again, else check again. */
    fun retry() {
        val f = _state.value as? UpdateState.Failed
        val info = f?.info
        when {
            info == null -> c.appScope.launch { check(manual = true) }
            f.file?.isFile == true -> _state.value = UpdateState.Ready(info, f.file)
            else -> startDownload(info)
        }
    }

    /** A verified APK for [info] already in the cache (e.g. downloaded before the app restarted). */
    private fun verifiedCache(info: UpdateInfo): File? {
        val f = File(updatesDir, UpdateRules.cacheName(info))
        if (!f.isFile) return null
        return if (verifyApk(info, f, checkFile = true) == null) f else { f.delete(); null }
    }

    /** Size + SHA-256 (optional, already done while downloading) and the APK's package, version and signer. */
    private fun verifyApk(info: UpdateInfo, file: File, checkFile: Boolean): ApkProblem? {
        if (checkFile) UpdateRules.checkFile(info, file.length(), UpdateRules.sha256Hex(file))?.let { return it }
        val pm = context.packageManager
        val archive = archiveInfo(pm, file.path)
        val facts = archive?.let { ApkFacts(it.packageName, versionCodeOf(it), certDigests(it)) }
        val installed = runCatching { installedInfo(pm) }.getOrNull()
        return UpdateRules.checkApk(facts, installed?.let { versionCodeOf(it) } ?: BuildConfig.VERSION_CODE.toLong(), installed?.let { certDigests(it) }.orEmpty())
    }

    @Suppress("DEPRECATION")
    private fun archiveInfo(pm: PackageManager, path: String): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Both flags: some Android 9–12 builds leave signingInfo empty for archives; signatures is the fallback.
            pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES)
        } else {
            pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES)
        }
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun installedInfo(pm: PackageManager): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        }

    @Suppress("DEPRECATION")
    private fun versionCodeOf(p: PackageInfo): Long = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) p.longVersionCode else p.versionCode.toLong()

    /** SHA-256 of the current signing certificate(s). */
    @Suppress("DEPRECATION")
    private fun certDigests(p: PackageInfo): Set<String> {
        val sigs = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) signersP(p) else null) ?: p.signatures ?: return emptySet()
        return sigs.filterNotNull().map { UpdateRules.sha256Hex(it.toByteArray()) }.toSet()
    }

    /** API 28+: current signer(s) from signingInfo; null when the archive has none (then fall back to signatures). */
    @RequiresApi(Build.VERSION_CODES.P)
    private fun signersP(p: PackageInfo): Array<android.content.pm.Signature>? {
        val si = p.signingInfo ?: return null
        return if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory?.takeLast(1)?.toTypedArray()
    }

    private fun fetchFeed(): UpdateInfo {
        val conn = open(UpdateRules.FEED_URL)
        try {
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) throw FeedNotFound()
            if (code !in 200..299) throw IOException("HTTP $code")
            val text = conn.inputStream.use { it.readBytes().take(MAX_FEED_BYTES).toByteArray().toString(Charsets.UTF_8) }
            return UpdateRules.parse(text) ?: throw FeedInvalid()
        } finally {
            conn.disconnect()
        }
    }

    /** HTTPS GET following redirects (GitHub sends release files through a CDN), 15 s timeouts. */
    private fun open(url: String): HttpURLConnection {
        var current = URL(url)
        repeat(MAX_REDIRECTS) {
            val conn = (current.openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Snapsi-Updater")
                setRequestProperty("Accept", "application/octet-stream, application/json")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location") ?: throw IOException("Redirect without location")
                conn.disconnect()
                val next = URL(current, loc)
                if (next.protocol != "https") throw IOException("Refusing non-HTTPS redirect")
                current = next
            } else {
                return conn
            }
        }
        throw IOException("Too many redirects")
    }

    /** Removes downloaded updates (not newer than us any more, or after the update). */
    fun clearDownloads() {
        updatesDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    /** App start: drop cached APKs that are not newer than the installed version (e.g. left by an update). */
    fun housekeeping() {
        c.appScope.launch(Dispatchers.IO) {
            val versionInName = Regex("-(\\d+)\\.apk(\\.part)?$")
            updatesDir.listFiles()?.forEach { f ->
                val code = versionInName.find(f.name)?.groupValues?.get(1)?.toIntOrNull()
                if (code == null || code <= BuildConfig.VERSION_CODE) f.deleteRecursively()
            }
        }
    }

    private class FeedNotFound : IOException()
    private class FeedInvalid : IOException()
    private class NoSpace : IOException()
    private class ApkRejected(val problem: ApkProblem) : IOException(problem.name)

    private fun errorFor(e: Throwable): UpdateError = when (e) {
        is FeedNotFound -> UpdateError.FEED_NOT_FOUND
        is FeedInvalid -> UpdateError.FEED_INVALID
        else -> UpdateError.NO_INTERNET
    }

    private fun errorFor(p: ApkProblem): UpdateError = when (p) {
        ApkProblem.SIZE_MISMATCH -> UpdateError.SIZE_MISMATCH
        ApkProblem.HASH_MISMATCH -> UpdateError.HASH_MISMATCH
        ApkProblem.NOT_AN_APK -> UpdateError.NOT_AN_APK
        ApkProblem.WRONG_PACKAGE -> UpdateError.WRONG_PACKAGE
        ApkProblem.NOT_NEWER -> UpdateError.NOT_NEWER
        ApkProblem.WRONG_SIGNATURE -> UpdateError.WRONG_SIGNATURE
    }

    companion object {
        const val UPDATES_DIR = "updates"
        private const val TIMEOUT_MS = 15_000
        private const val MAX_REDIRECTS = 6
        private const val MAX_FEED_BYTES = 64 * 1024
    }
}
