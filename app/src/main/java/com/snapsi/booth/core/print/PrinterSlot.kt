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
) {
    fun sanitised() = copy(
        brightness = brightness.coerceIn(-50, 50),
        contrast = contrast.coerceIn(0.5f, 2.0f),
        gamma = gamma.coerceIn(1.0f, 2.2f),
        bandRows = bandRows.coerceIn(8, 512),
        chunkSize = chunkSize.coerceIn(64, 16384),
        chunkDelayMs = chunkDelayMs.coerceIn(0, 500),
        bandDelayMs = bandDelayMs.coerceIn(0, 1000),
    )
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
