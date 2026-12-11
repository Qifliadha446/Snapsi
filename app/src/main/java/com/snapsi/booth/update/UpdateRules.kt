package com.snapsi.booth.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * The update feed (1.1.0), published as `update.json` next to the APK in every GitHub release:
 * `{"versionCode":2,"versionName":"1.1.0","apk":"Snapsi-1.1.0.apk","sha256":"<hex>","size":123,
 *   "notesEn":"…","notesId":"…","minVersionCode":1}`. Kept by R8 (proguard-rules.pro).
 */
@Serializable
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apk: String,
    val sha256: String,
    val size: Long,
    val notesEn: String = "",
    val notesId: String = "",
    /** Installed versions below this can't update in-app (they need a manual install). */
    val minVersionCode: Int = 1,
)

/** Why a downloaded APK is refused before it is installed. */
enum class ApkProblem { SIZE_MISMATCH, HASH_MISMATCH, NOT_AN_APK, WRONG_PACKAGE, NOT_NEWER, WRONG_SIGNATURE }

/** What the APK file says about itself (PackageManager.getPackageArchiveInfo); null fields = unreadable. */
data class ApkFacts(val packageName: String?, val versionCode: Long, val certSha256: Set<String>)

/** Why "Update sekarang" can't run right now. */
enum class InstallBlocker { GUEST_SESSION, BOOTH_RUNNING, KIOSK_ACTIVE, BATTERY_LOW, PRINTING }

/** Device facts for [UpdateRules.installBlockers]. */
data class InstallFacts(
    val guestSessionActive: Boolean,
    val boothRunning: Boolean,
    val lockTaskActive: Boolean,
    val batteryPercent: Int,
    val charging: Boolean,
    val printsOpen: Boolean,
)

/** Pure updater rules (no Android): feed URLs, parsing, version compare, checksums, APK checks, install rules. */
object UpdateRules {
    const val REPO = "Qifliadha446/Snapsi"
    const val FEED_URL = "https://github.com/$REPO/releases/latest/download/update.json"
    const val PACKAGE = "com.snapsi.booth"
    /** Automatic checks run at most this often. */
    const val CHECK_INTERVAL_MS = 6 * 60 * 60_000L
    /** After a failed automatic check (no internet), wait this long before trying again in this process. */
    const val FAILED_RETRY_MS = 30 * 60_000L
    const val MIN_BATTERY = 30
    /** A session not touched for this long is an interrupted one, not a guest at the booth. */
    const val ACTIVE_SESSION_MS = 15 * 60_000L
    /** The biggest APK we accept (sanity limit for the feed). */
    const val MAX_APK_BYTES = 300L * 1024 * 1024

    private val json = Json { ignoreUnknownKeys = true; isLenient = false }
    private val SAFE_VERSION = Regex("^[0-9A-Za-z][0-9A-Za-z.\\-]{0,31}$")
    private val SAFE_APK = Regex("^[A-Za-z0-9][A-Za-z0-9._\\-]{0,99}\\.apk$")
    private val HEX64 = Regex("^[0-9a-fA-F]{64}$")

    fun apkUrl(info: UpdateInfo): String = "https://github.com/$REPO/releases/download/v${info.versionName}/${info.apk}"

    /** Parses and validates update.json; null when anything is missing or unsafe (names end up in a URL/file). */
    fun parse(text: String): UpdateInfo? {
        val info = runCatching { json.decodeFromString(UpdateInfo.serializer(), text.trimStart('\uFEFF').trim()) }.getOrNull() ?: return null
        val ok = info.versionCode > 0 && SAFE_VERSION.matches(info.versionName) && SAFE_APK.matches(info.apk) &&
            HEX64.matches(info.sha256) && info.size in 1..MAX_APK_BYTES && info.minVersionCode >= 0
        return if (ok) info.copy(sha256 = info.sha256.lowercase()) else null
    }

    fun isNewer(currentVersionCode: Int, remote: UpdateInfo): Boolean = remote.versionCode > currentVersionCode

    /** The installed version is too old to take this update in-app. */
    fun needsManualInstall(currentVersionCode: Int, remote: UpdateInfo): Boolean = currentVersionCode < remote.minVersionCode

    /** Automatic checks: due after [CHECK_INTERVAL_MS], or when the clock went backwards. */
    fun checkDue(lastCheckAt: Long, now: Long): Boolean = lastCheckAt <= 0L || now - lastCheckAt >= CHECK_INTERVAL_MS || now < lastCheckAt

    /** Release notes in the app language: Indonesian for `in`/`id`, else English; falls back to the other one. */
    fun notesFor(info: UpdateInfo, languageTag: String): String {
        val indonesian = languageTag.startsWith("in") || languageTag.startsWith("id")
        val first = if (indonesian) info.notesId else info.notesEn
        return first.ifBlank { if (indonesian) info.notesEn else info.notesId }.trim()
    }

    fun sha256Hex(input: InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
        return md.digest().toHex()
    }

    fun sha256Hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    fun sha256Hex(file: File): String = file.inputStream().use { sha256Hex(it) }

    fun shaMatches(expected: String, actual: String): Boolean = expected.isNotBlank() && expected.equals(actual, ignoreCase = true)

    /** Size and checksum against update.json (before the APK is even opened). */
    fun checkFile(info: UpdateInfo, actualSize: Long, actualSha256: String): ApkProblem? = when {
        actualSize != info.size -> ApkProblem.SIZE_MISMATCH
        !shaMatches(info.sha256, actualSha256) -> ApkProblem.HASH_MISMATCH
        else -> null
    }

    /**
     * The APK itself: our package, newer than what is installed, and signed with exactly the installed app's
     * certificate(s). [facts] null = Android could not read it as an APK.
     */
    fun checkApk(facts: ApkFacts?, installedVersionCode: Long, installedCertSha256: Set<String>): ApkProblem? = when {
        facts == null || facts.packageName == null -> ApkProblem.NOT_AN_APK
        facts.packageName != PACKAGE -> ApkProblem.WRONG_PACKAGE
        facts.versionCode <= installedVersionCode -> ApkProblem.NOT_NEWER
        installedCertSha256.isEmpty() || facts.certSha256.isEmpty() -> ApkProblem.WRONG_SIGNATURE
        facts.certSha256.map { it.lowercase() }.toSet() != installedCertSha256.map { it.lowercase() }.toSet() -> ApkProblem.WRONG_SIGNATURE
        else -> null
    }

    /** Everything that stops "Update sekarang" right now (empty = allowed). */
    fun installBlockers(f: InstallFacts): List<InstallBlocker> = buildList {
        if (f.guestSessionActive) add(InstallBlocker.GUEST_SESSION)
        if (f.boothRunning) add(InstallBlocker.BOOTH_RUNNING)
        if (f.lockTaskActive) add(InstallBlocker.KIOSK_ACTIVE)
        if (!f.charging && f.batteryPercent < MIN_BATTERY) add(InstallBlocker.BATTERY_LOW)
        if (f.printsOpen) add(InstallBlocker.PRINTING)
    }

    /** A guest session counts as running when it is in progress and was touched in the last [ACTIVE_SESSION_MS]. */
    fun sessionActive(inProgressUpdatedAt: List<Long>, now: Long): Boolean = inProgressUpdatedAt.any { now - it < ACTIVE_SESSION_MS }

    /** Name of the file in cacheDir/updates for this release. */
    fun cacheName(info: UpdateInfo): String = "Snapsi-${info.versionName}-${info.versionCode}.apk"

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
