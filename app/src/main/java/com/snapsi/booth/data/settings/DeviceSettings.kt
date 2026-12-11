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
import com.snapsi.booth.core.print.PaperRoll
import com.snapsi.booth.core.print.PrintLimits
import com.snapsi.booth.core.print.PrinterPreset
import com.snapsi.booth.core.print.PrinterSlot
import com.snapsi.booth.core.print.RollSizeUnit
import kotlinx.serialization.builtins.ListSerializer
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
    /** 1.1.0 paper: roll size in metres (Round D1) or strips per roll; warning level; spare rolls in stock. */
    val paperUnit: RollSizeUnit = RollSizeUnit.METERS,
    val stripsPerRoll: Int = PaperRoll.DEFAULT_STRIPS_PER_ROLL,
    val paperLowStrips: Int = PaperRoll.LOW_STRIPS,
    val spareRolls: Int = 0,
    /** 1.1.0 printer: staff presets (max 5) and auto-reconnect while the booth runs. */
    val printerPresets: List<PrinterPreset> = emptyList(),
    val autoReconnect: Boolean = true,
    /** 1.1.0 print limits per session (0 = no limit). */
    val maxExtraPrints: Int = PrintLimits.DEFAULT_MAX_EXTRA,
    val maxStaffReprints: Int = PrintLimits.DEFAULT_MAX_STAFF_REPRINTS,
    /** 1.1.0 in-app updater. */
    val updateAutoCheck: Boolean = true,
    val updateAutoDownload: Boolean = true,
    val updateLastCheckAt: Long = 0L,
    val updateUnknownSourcesExplained: Boolean = false,
    /** Written just before installing, read by the package-replaced receiver. */
    val updatePrevVersionName: String? = null,
    val updateTargetVersionName: String? = null,
    val updateNotesEn: String = "",
    val updateNotesId: String = "",
    /** Set by the receiver after an update: the dashboard shows "Snapsi sudah diperbarui ke …" once. */
    val updateDoneVersionName: String? = null,
) {
    val perStripMm: Int get() = PaperRoll.perStripMm(lastStripMm, paperFeedMm)
    val paperCapacityMm: Long get() = PaperRoll.capacityMm(paperUnit, paperRollM, stripsPerRoll, perStripMm)
    val stripsLeft: Int get() = PaperRoll.stripsLeft(paperCapacityMm, paperUsedMm, perStripMm)
    val paperLow: Boolean get() = PaperRoll.isLow(stripsLeft, paperLowStrips)
    /** Spare rolls ≤ 1 while the paper is low. */
    val spareLow: Boolean get() = PaperRoll.spareWarning(spareRolls, paperLow)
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
        val paperUnit = stringPreferencesKey("paperUnit")
        val stripsPerRoll = intPreferencesKey("stripsPerRoll")
        val paperLowStrips = intPreferencesKey("paperLowStrips")
        val spareRolls = intPreferencesKey("spareRolls")
        val printerPresets = stringPreferencesKey("printerPresets")
        val autoReconnect = booleanPreferencesKey("printerAutoReconnect")
        val maxExtraPrints = intPreferencesKey("maxExtraPrints")
        val maxStaffReprints = intPreferencesKey("maxStaffReprints")
        val updateAutoCheck = booleanPreferencesKey("updateAutoCheck")
        val updateAutoDownload = booleanPreferencesKey("updateAutoDownload")
        val updateLastCheckAt = longPreferencesKey("updateLastCheckAt")
        val updateUnknownSourcesExplained = booleanPreferencesKey("updateUnknownSourcesExplained")
        val updatePrevVersionName = stringPreferencesKey("updatePrevVersionName")
        val updateTargetVersionName = stringPreferencesKey("updateTargetVersionName")
        val updateNotesEn = stringPreferencesKey("updateNotesEn")
        val updateNotesId = stringPreferencesKey("updateNotesId")
        val updateDoneVersionName = stringPreferencesKey("updateDoneVersionName")
    }
    private val presetsSer = ListSerializer(PrinterPreset.serializer())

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
        paperUnit = this[K.paperUnit]?.let { v -> RollSizeUnit.entries.firstOrNull { it.name == v } } ?: RollSizeUnit.METERS,
        stripsPerRoll = this[K.stripsPerRoll] ?: PaperRoll.DEFAULT_STRIPS_PER_ROLL,
        paperLowStrips = this[K.paperLowStrips] ?: PaperRoll.LOW_STRIPS,
        spareRolls = this[K.spareRolls] ?: 0,
        printerPresets = this[K.printerPresets]?.let { runCatching { json.decodeFromString(presetsSer, it) }.getOrNull() } ?: emptyList(),
        autoReconnect = this[K.autoReconnect] ?: true,
        maxExtraPrints = this[K.maxExtraPrints] ?: PrintLimits.DEFAULT_MAX_EXTRA,
        maxStaffReprints = this[K.maxStaffReprints] ?: PrintLimits.DEFAULT_MAX_STAFF_REPRINTS,
        updateAutoCheck = this[K.updateAutoCheck] ?: true,
        updateAutoDownload = this[K.updateAutoDownload] ?: true,
        updateLastCheckAt = this[K.updateLastCheckAt] ?: 0L,
        updateUnknownSourcesExplained = this[K.updateUnknownSourcesExplained] ?: false,
        updatePrevVersionName = this[K.updatePrevVersionName],
        updateTargetVersionName = this[K.updateTargetVersionName],
        updateNotesEn = this[K.updateNotesEn] ?: "",
        updateNotesId = this[K.updateNotesId] ?: "",
        updateDoneVersionName = this[K.updateDoneVersionName],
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

    /** "New roll": the counter starts again from zero and one spare roll is taken from the stock (1.1.0). */
    suspend fun newPaperRoll(at: Long) = store.edit {
        it[K.paperUsedMm] = 0L
        it[K.paperRollStartedAt] = at
        it[K.spareRolls] = PaperRoll.sparesAfterNewRoll(it[K.spareRolls] ?: 0)
    }

    /** 1.1.0 "Atur kertas": every value at once (the strips-left figure is already converted to [usedMm]). */
    suspend fun setPaperSetup(unit: RollSizeUnit, rollM: Int, stripsPerRoll: Int, lowStrips: Int, spareRolls: Int, usedMm: Long?) = store.edit {
        it[K.paperUnit] = unit.name
        it[K.paperRollM] = rollM.coerceIn(1, 500)
        it[K.stripsPerRoll] = stripsPerRoll.coerceIn(1, 5000)
        it[K.paperLowStrips] = lowStrips.coerceIn(0, 500)
        it[K.spareRolls] = spareRolls.coerceIn(0, 999)
        if (usedMm != null) it[K.paperUsedMm] = usedMm.coerceAtLeast(0L)
    }

    suspend fun setPrinterPresets(list: List<PrinterPreset>) = store.edit { it[K.printerPresets] = json.encodeToString(presetsSer, list) }
    suspend fun setAutoReconnect(on: Boolean) = store.edit { it[K.autoReconnect] = on }
    suspend fun setPrintLimits(maxExtra: Int, maxStaff: Int) = store.edit {
        it[K.maxExtraPrints] = maxExtra.coerceIn(0, 50)
        it[K.maxStaffReprints] = maxStaff.coerceIn(0, 50)
    }

    suspend fun setUpdateAutoCheck(on: Boolean) = store.edit { it[K.updateAutoCheck] = on }
    suspend fun setUpdateAutoDownload(on: Boolean) = store.edit { it[K.updateAutoDownload] = on }
    suspend fun setUpdateLastCheck(at: Long) = store.edit { it[K.updateLastCheckAt] = at }
    suspend fun setUnknownSourcesExplained() = store.edit { it[K.updateUnknownSourcesExplained] = true }

    /** Saved right before the installer starts, so the new version knows where it came from. */
    suspend fun setPendingUpdate(prevVersionName: String, targetVersionName: String, notesEn: String, notesId: String) = store.edit {
        it[K.updatePrevVersionName] = prevVersionName
        it[K.updateTargetVersionName] = targetVersionName
        it[K.updateNotesEn] = notesEn.take(4000)
        it[K.updateNotesId] = notesId.take(4000)
    }

    /** The install failed or was cancelled: forget the pending marker. */
    suspend fun clearPendingUpdate() = store.edit {
        it.remove(K.updatePrevVersionName)
        it.remove(K.updateTargetVersionName)
    }

    /** After the update: the pending marker becomes the one-time "updated" note for the dashboard. */
    suspend fun completeUpdate(newVersionName: String) = store.edit {
        it.remove(K.updatePrevVersionName)
        it.remove(K.updateTargetVersionName)
        it[K.updateDoneVersionName] = newVersionName
    }

    /** The dashboard showed the "updated" note: forget it and its notes. */
    suspend fun clearUpdateDone() = store.edit {
        it.remove(K.updateDoneVersionName)
        it.remove(K.updateNotesEn)
        it.remove(K.updateNotesId)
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
