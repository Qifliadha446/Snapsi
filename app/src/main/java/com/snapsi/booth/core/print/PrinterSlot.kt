package com.snapsi.booth.core.print

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class PrintRoute {
    @SerialName("bluetoothThermal") BLUETOOTH_THERMAL,
    @SerialName("ipp") IPP,
}

@Serializable
enum class DitherMethod {
    @SerialName("floydSteinberg") FLOYD_STEINBERG,
    @SerialName("atkinson") ATKINSON,
    @SerialName("threshold") THRESHOLD,
}

/** Thermal tuning (F41 image pipeline + sending), with the spec defaults (D54). */
@Serializable
data class ThermalTuning(
    val brightness: Int = 10,
    val contrast: Float = 1.1f,
    val gamma: Float = 1.6f,
    val dither: DitherMethod = DitherMethod.FLOYD_STEINBERG,
    val bandRows: Int = 128,
    val chunkSize: Int = 1024,
    val chunkDelayMs: Int = 20,
    val bandDelayMs: Int = 50,
    /** 1.1.0 "Kepekatan cetak": −3 (lighter) … +3 (darker); shifts the software tone, see [effectiveBrightness]. */
    val darkness: Int = 0,
    /** 1.1.0 advanced, default off: send ESC 7 heating parameters before each job (many printers ignore it). */
    val sendHeat: Boolean = false,
) {
    /**
     * Brightness actually used by the image pipeline: each darkness step takes [DARKNESS_STEP] off (darker) or adds
     * it (lighter). Applied before dithering, so it moves the threshold of every dither method the same way.
     */
    fun effectiveBrightness(): Int = (brightness - darkness.coerceIn(DARKNESS_MIN, DARKNESS_MAX) * DARKNESS_STEP).coerceIn(-50, 50)

    /** ESC 7 n1 n2 n3 values: n1 heating dots (×8), n2 heating time (×10 µs), n3 heating interval (×10 µs). */
    fun heatParams(): Triple<Int, Int, Int> =
        Triple(HEAT_DOTS, (HEAT_TIME_BASE + darkness.coerceIn(DARKNESS_MIN, DARKNESS_MAX) * HEAT_TIME_STEP).coerceIn(3, 255), HEAT_INTERVAL)

    fun sanitised() = copy(
        brightness = brightness.coerceIn(-50, 50),
        contrast = contrast.coerceIn(0.5f, 2.0f),
        gamma = gamma.coerceIn(1.0f, 2.2f),
        bandRows = bandRows.coerceIn(8, 512),
        chunkSize = chunkSize.coerceIn(64, 16384),
        chunkDelayMs = chunkDelayMs.coerceIn(0, 500),
        bandDelayMs = bandDelayMs.coerceIn(0, 1000),
        darkness = darkness.coerceIn(DARKNESS_MIN, DARKNESS_MAX),
    )

    companion object {
        const val DARKNESS_MIN = -3
        const val DARKNESS_MAX = 3
        /** Brightness points per darkness step (brightness is −50…+50). */
        const val DARKNESS_STEP = 8
        /** ESC 7 values in the common ESC/POS manual: 7 (64 dots), 80 (800 µs), 2 (20 µs). */
        const val HEAT_DOTS = 7
        const val HEAT_TIME_BASE = 80
        const val HEAT_TIME_STEP = 20
        const val HEAT_INTERVAL = 2
    }
}

/** A printer slot (F20 + F41 data). Stage 1 has one slot with route = bluetoothThermal. */
@Serializable
data class PrinterSlot(
    val route: PrintRoute = PrintRoute.BLUETOOTH_THERMAL,
    val address: String = "",
    val name: String = "",
    /** 576 (80 mm) or 384 (58 mm). */
    val paperDots: Int = 576,
    val cutter: Boolean = true,
    val tuning: ThermalTuning = ThermalTuning(),
) {
    val isSetUp: Boolean get() = address.isNotBlank()
    val bytesPerRow: Int get() = paperDots / 8
}
