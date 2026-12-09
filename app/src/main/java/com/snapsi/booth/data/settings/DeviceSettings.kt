package com.snapsi.booth.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.snapsi.booth.core.pin.PinAttemptPolicy
import com.snapsi.booth.core.print.PrinterSlot
import com.snapsi.booth.core.qr.WifiSecurity
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.deviceStore: DataStore<Preferences> by preferencesDataStore(
    name = "device_settings",
    corruptionHandler = ReplaceFileCorruptionHandler {
        AppLog.w("Settings", "Device settings corrupt; reset to defaults")
        emptyPreferences()
    },
)

/** Snapshot of per-device settings (F29 per-device group, D11). */
data class DeviceState(
    val deviceId: String = "",
    val deviceName: String = "",
    val firstRunDone: Boolean = false,
    val language: String = "",
    val activeEventId: String? = null,
    val locked: Boolean = false,
    val pinHash: String? = null,
    val recoveryHash: String? = null,
    val pinAttempts: PinAttemptPolicy.State = PinAttemptPolicy.State(),
    val cameraId: String? = null,
    val printer: PrinterSlot = PrinterSlot(),
    val wifiSsid: String = "",
    val wifiSecurity: WifiSecurity = WifiSecurity.WPA,
    val wifiPasswordSealed: String? = null,
    val wifiHidden: Boolean = false,
    val qrisSealed: String? = null,
    val autoStart: Boolean = false,
    val resetPending: Boolean = false,
    val lastCleanShutdown: Long = 0L,
    val lastVersionCode: Int = 0,
    val lastExportAt: Long = 0L,
    /** Kiosk test mode: lock without screen pinning (default on in debug builds). */
    val kioskTestMode: Boolean = false,
    /** The one-time kiosk staff note was shown. */
    val kioskNoteShown: Boolean = false,
    /** Round D1 paper roll: length (m), feed per strip (mm), used so far (mm), last strip length (mm), roll start. */
    val paperRollM: Int = com.snapsi.booth.core.print.PaperRoll.DEFAULT_ROLL_M,
    val paperFeedMm: Int = com.snapsi.booth.core.print.PaperRoll.DEFAULT_FEED_MM,
    val paperUsedMm: Long = 0L,
    val lastStripMm: Int = 0,
    val paperRollStartedAt: Long = 0L,
    /** V1 readiness: when the last successful test print ran (0 = never). */
    val lastTestPrintAt: Long = 0L,
) {
    val stripsLeft: Int get() = com.snapsi.booth.core.print.PaperRoll.stripsLeft(paperRollM, paperUsedMm, lastStripMm, paperFeedMm)
    val paperLow: Boolean get() = com.snapsi.booth.core.print.PaperRoll.isLow(stripsLeft)
    val hasPin: Boolean get() = pinHash != null
}

class DeviceSettings(private val context: Context) {
    private object K {
        val deviceId = stringPreferencesKey("deviceId")
        val deviceName = stringPreferencesKey("deviceName")
        val firstRunDone = booleanPreferencesKey("firstRunDone")
        val language = stringPreferencesKey("language")
        val activeEventId = stringPreferencesKey("activeEventId")
        val locked = booleanPreferencesKey("locked")
        val pinHash = stringPreferencesKey("pinHash")
        val recoveryHash = stringPreferencesKey("recoveryHash")
        val pinFailures = intPreferencesKey("pinFailures")
        val pinBlocks = intPreferencesKey("pinBlocks")
        val pinBlockedUntil = longPreferencesKey("pinBlockedUntil")
        val cameraId = stringPreferencesKey("cameraId")
        val printer = stringPreferencesKey("printerSlot")
        val wifiSsid = stringPreferencesKey("wifiSsid")
        val wifiSecurity = stringPreferencesKey("wifiSecurity")
        val wifiPassword = stringPreferencesKey("wifiPasswordSealed")
        val wifiHidden = booleanPreferencesKey("wifiHidden")
        val qris = stringPreferencesKey("qrisSealed")
        val autoStart = booleanPreferencesKey("autoStart")
        val resetPending = booleanPreferencesKey("resetPending")
        val lastCleanShutdown = longPreferencesKey("lastCleanShutdown")
        val lastVersionCode = intPreferencesKey("lastVersionCode")
        val lastExportAt = longPreferencesKey("lastExportAt")
        val kioskTestMode = booleanPreferencesKey("kioskTestMode")
        val kioskNoteShown = booleanPreferencesKey("kioskNoteShown")
        val paperRollM = intPreferencesKey("paperRollM")
        val paperFeedMm = intPreferencesKey("paperFeedMm")
        val paperUsedMm = longPreferencesKey("paperUsedMm")
        val lastStripMm = intPreferencesKey("lastStripMm")
        val paperRollStartedAt = longPreferencesKey("paperRollStartedAt")
        val lastTestPrintAt = longPreferencesKey("lastTestPrintAt")
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val store get() = context.deviceStore

    val state: Flow<DeviceState> = store.data.map { p -> p.toState() }

    suspend fun current(): DeviceState = state.first()

    private fun Preferences.toState(): DeviceState = DeviceState(
        deviceId = this[K.deviceId] ?: "",
        deviceName = this[K.deviceName] ?: "",
        firstRunDone = this[K.firstRunDone] ?: false,
        language = this[K.language] ?: "",
        activeEventId = this[K.activeEventId],
        locked = this[K.locked] ?: false,
        pinHash = this[K.pinHash],
        recoveryHash = this[K.recoveryHash],
        pinAttempts = PinAttemptPolicy.State(
            this[K.pinFailures] ?: 0, this[K.pinBlocks] ?: 0, this[K.pinBlockedUntil] ?: 0L,
        ),
        cameraId = this[K.cameraId],
        printer = this[K.printer]?.let { runCatching { json.decodeFromString(PrinterSlot.serializer(), it) }.getOrNull() }
            ?: PrinterSlot(),
        wifiSsid = this[K.wifiSsid] ?: "",
        wifiSecurity = this[K.wifiSecurity]?.let { v -> WifiSecurity.entries.firstOrNull { it.name == v } } ?: WifiSecurity.WPA,
        wifiPasswordSealed = this[K.wifiPassword],
        wifiHidden = this[K.wifiHidden] ?: false,
        qrisSealed = this[K.qris],
        autoStart = this[K.autoStart] ?: false,
        resetPending = this[K.resetPending] ?: false,
        lastCleanShutdown = this[K.lastCleanShutdown] ?: 0L,
        lastVersionCode = this[K.lastVersionCode] ?: 0,
        lastExportAt = this[K.lastExportAt] ?: 0L,
        kioskTestMode = this[K.kioskTestMode] ?: com.snapsi.booth.BuildConfig.DEBUG,
        kioskNoteShown = this[K.kioskNoteShown] ?: false,
        paperRollM = this[K.paperRollM] ?: com.snapsi.booth.core.print.PaperRoll.DEFAULT_ROLL_M,
        paperFeedMm = this[K.paperFeedMm] ?: com.snapsi.booth.core.print.PaperRoll.DEFAULT_FEED_MM,
        paperUsedMm = this[K.paperUsedMm] ?: 0L,
        lastStripMm = this[K.lastStripMm] ?: 0,
        paperRollStartedAt = this[K.paperRollStartedAt] ?: 0L,
        lastTestPrintAt = this[K.lastTestPrintAt] ?: 0L,
    )

    /** Creates the device id on first run (F36: UUID v4, kept across resets) and the default name. */
    suspend fun ensureIdentity(): DeviceState {
        store.edit { p ->
            if (p[K.deviceId].isNullOrEmpty()) p[K.deviceId] = UUID.randomUUID().toString()
            if (p[K.deviceName].isNullOrEmpty()) p[K.deviceName] = "Booth-" + p[K.deviceId]!!.takeLast(4).uppercase()
        }
        return current()
    }

    suspend fun setDeviceName(name: String) = store.edit { it[K.deviceName] = name }
    suspend fun setFirstRunDone(done: Boolean) = store.edit { it[K.firstRunDone] = done }
    suspend fun setLanguage(tag: String) = store.edit { it[K.language] = tag }
    suspend fun setActiveEvent(id: String?) = store.edit { if (id == null) it.remove(K.activeEventId) else it[K.activeEventId] = id }
    suspend fun setLocked(locked: Boolean) = store.edit { it[K.locked] = locked }
    suspend fun setCamera(id: String?) = store.edit { if (id == null) it.remove(K.cameraId) else it[K.cameraId] = id }
    suspend fun setAutoStart(on: Boolean) = store.edit { it[K.autoStart] = on }
    suspend fun setResetPending(on: Boolean) = store.edit { it[K.resetPending] = on }
    suspend fun setLastCleanShutdown(at: Long) = store.edit { it[K.lastCleanShutdown] = at }
    suspend fun setLastVersionCode(code: Int) = store.edit { it[K.lastVersionCode] = code }
    suspend fun setLastExport(at: Long) = store.edit { it[K.lastExportAt] = at }
    suspend fun setKioskTestMode(on: Boolean) = store.edit { it[K.kioskTestMode] = on }
    suspend fun setKioskNoteShown(shown: Boolean) = store.edit { it[K.kioskNoteShown] = shown }

    suspend fun setPaperRoll(rollM: Int, feedMm: Int) = store.edit {
        it[K.paperRollM] = rollM.coerceIn(1, 500)
        it[K.paperFeedMm] = feedMm.coerceIn(0, 100)
    }

    /** Adds the paper of one print job (Round D1); [stripMm] is remembered for the "strips left" estimate. */
    suspend fun addPaperUsed(mm: Int, stripMm: Int) = store.edit {
        it[K.paperUsedMm] = (it[K.paperUsedMm] ?: 0L) + mm.coerceAtLeast(0)
        if (stripMm > 0) it[K.lastStripMm] = stripMm
    }

    suspend fun setLastTestPrint(at: Long) = store.edit { it[K.lastTestPrintAt] = at }

    /** "New roll": the counter starts again from zero. */
    suspend fun newPaperRoll(at: Long) = store.edit {
        it[K.paperUsedMm] = 0L
        it[K.paperRollStartedAt] = at
    }

    suspend fun setPin(pinHash: String, recoveryHash: String) = store.edit {
        it[K.pinHash] = pinHash
        it[K.recoveryHash] = recoveryHash
        it[K.pinFailures] = 0
        it[K.pinBlocks] = 0
        it[K.pinBlockedUntil] = 0L
    }

    suspend fun clearPin() = store.edit {
        it.remove(K.pinHash); it.remove(K.recoveryHash); it[K.locked] = false
    }

    suspend fun setPinAttempts(s: PinAttemptPolicy.State) = store.edit {
        it[K.pinFailures] = s.failures
        it[K.pinBlocks] = s.blocks
        it[K.pinBlockedUntil] = s.blockedUntil
    }

    suspend fun setPrinter(slot: PrinterSlot) = store.edit { it[K.printer] = json.encodeToString(PrinterSlot.serializer(), slot) }

    suspend fun setWifi(ssid: String, security: WifiSecurity, passwordSealed: String?, hidden: Boolean) = store.edit {
        it[K.wifiSsid] = ssid
        it[K.wifiSecurity] = security.name
        if (passwordSealed == null) it.remove(K.wifiPassword) else it[K.wifiPassword] = passwordSealed
        it[K.wifiHidden] = hidden
    }

    suspend fun setQris(sealed: String?) = store.edit { if (sealed == null) it.remove(K.qris) else it[K.qris] = sealed }

    /** Reset app data step 4 (F36): clear everything except the device id. */
    suspend fun resetKeepingDeviceId() = store.edit { p ->
        val id = p[K.deviceId]
        p.clear()
        if (id != null) p[K.deviceId] = id
    }
}
