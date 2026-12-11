package com.snapsi.booth.core.print

import kotlinx.serialization.Serializable

/**
 * A printer preset (1.1.0): the paper width, cutter and sending speed that suit a kind of printer. Built-in presets
 * have a [builtIn] id and their name comes from the app's strings; staff presets carry the name staff typed.
 */
@Serializable
data class PrinterPreset(
    val name: String,
    val paperDots: Int,
    val cutter: Boolean,
    val chunkSize: Int,
    val chunkDelayMs: Int,
    val bandDelayMs: Int,
    val builtIn: String? = null,
)

/** Built-in and staff printer presets (Settings → Printer). No brand-specific values. */
object PrinterPresets {
    const val MAX_CUSTOM = 5
    const val MAX_NAME = 30

    private val defaults = ThermalTuning()

    /** "80 mm standar": the defaults Snapsi has always used (D54). */
    val STANDARD_80 = PrinterPreset("80 mm", 576, true, defaults.chunkSize, defaults.chunkDelayMs, defaults.bandDelayMs, builtIn = "std80")

    /**
     * "80 mm pelan" for cheap or old printers that stop half way: the slower values from our docs
     * (TEST-CHECKLIST M4.12: 512-byte chunks, 40 ms between chunks; troubleshooting: 100 ms between bands).
     */
    val SLOW_80 = PrinterPreset("80 mm slow", 576, true, 512, 40, 100, builtIn = "slow80")

    /** "58 mm": 384 dots; most 58 mm printers have no cutter. Sending speed as the standard preset. */
    val MM_58 = PrinterPreset("58 mm", 384, false, defaults.chunkSize, defaults.chunkDelayMs, defaults.bandDelayMs, builtIn = "mm58")

    val BUILT_IN = listOf(STANDARD_80, SLOW_80, MM_58)

    /** Fills paper width, cutter, chunk size, chunk delay and band delay; everything else (printer, tone) stays. */
    fun apply(slot: PrinterSlot, p: PrinterPreset): PrinterSlot = slot.copy(
        paperDots = p.paperDots,
        cutter = p.cutter,
        tuning = slot.tuning.copy(chunkSize = p.chunkSize, chunkDelayMs = p.chunkDelayMs, bandDelayMs = p.bandDelayMs).sanitised(),
    )

    /** The current settings as a preset named [name] (staff "Simpan pengaturan sekarang sebagai preset"). */
    fun fromSlot(slot: PrinterSlot, name: String): PrinterPreset = PrinterPreset(
        name.trim().take(MAX_NAME), slot.paperDots, slot.cutter, slot.tuning.chunkSize, slot.tuning.chunkDelayMs, slot.tuning.bandDelayMs,
    )

    fun matches(slot: PrinterSlot, p: PrinterPreset): Boolean =
        slot.paperDots == p.paperDots && slot.cutter == p.cutter && slot.tuning.chunkSize == p.chunkSize &&
            slot.tuning.chunkDelayMs == p.chunkDelayMs && slot.tuning.bandDelayMs == p.bandDelayMs

    /** The first built-in, then staff preset matching the slot; null = "Kustom". */
    fun current(slot: PrinterSlot, custom: List<PrinterPreset>): PrinterPreset? =
        BUILT_IN.firstOrNull { matches(slot, it) } ?: custom.firstOrNull { matches(slot, it) }

    sealed interface SaveResult {
        data class Saved(val list: List<PrinterPreset>) : SaveResult
        data object EmptyName : SaveResult
        data object Full : SaveResult
    }

    /** Adds a staff preset; the same name (any case) replaces the old one; at most [MAX_CUSTOM]. */
    fun save(list: List<PrinterPreset>, preset: PrinterPreset): SaveResult {
        val name = preset.name.trim()
        if (name.isEmpty()) return SaveResult.EmptyName
        val p = preset.copy(name = name.take(MAX_NAME), builtIn = null)
        val i = list.indexOfFirst { it.name.equals(p.name, ignoreCase = true) }
        if (i >= 0) return SaveResult.Saved(list.toMutableList().also { it[i] = p })
        if (list.size >= MAX_CUSTOM) return SaveResult.Full
        return SaveResult.Saved(list + p)
    }

    fun delete(list: List<PrinterPreset>, name: String): List<PrinterPreset> = list.filterNot { it.name.equals(name, ignoreCase = true) }
}
