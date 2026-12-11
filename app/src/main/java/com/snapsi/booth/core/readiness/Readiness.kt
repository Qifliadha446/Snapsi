package com.snapsi.booth.core.readiness

import java.time.Instant
import java.time.ZoneId

/** The seven V1 readiness checks, in the order the staff screen lists them. */
enum class ReadyCheck { PRINTER, TEST_PRINT, PAPER, WIFI, CAMERA, STORAGE, BATTERY }

/** Facts gathered from the device (data layer); pure input so the rules are unit-tested. */
data class ReadinessInput(
    val printerSetUp: Boolean,
    val printerConnected: Boolean,
    val lastTestPrintAt: Long,
    val stripsLeft: Int,
    val hasWifiAddress: Boolean,
    val downloadTestOk: Boolean,
    val cameraPermission: Boolean,
    val cameraCount: Int,
    val freeBytes: Long,
    val batteryPercent: Int,
    val charging: Boolean,
    val now: Long,
    val zone: ZoneId,
    /** 1.1.0 soft warnings (never red): spare paper rolls, paper low, printer auto-reconnect. */
    val spareRolls: Int = Int.MAX_VALUE,
    val paperLow: Boolean = false,
    val autoReconnect: Boolean = true,
)

/** 1.1.0 soft warnings: shown on the readiness screen and dashboard, but "mulai booth" doesn't warn about them. */
enum class SoftWarning { SPARE_ROLLS_LOW, AUTO_RECONNECT_OFF }

/** One row: green ([ok]) or red with a fix button. */
data class ReadyItem(val check: ReadyCheck, val ok: Boolean)

/** V1 readiness rules ("cek kesiapan booth"). "Mulai booth" only warns when something is red. */
object Readiness {
    /** Free storage needed for an event (1 GB). */
    const val MIN_FREE_BYTES = 1L shl 30
    /** Battery needed unless charging (30 %). */
    const val MIN_BATTERY = 30

    fun evaluate(i: ReadinessInput): List<ReadyItem> = listOf(
        ReadyItem(ReadyCheck.PRINTER, i.printerSetUp && i.printerConnected),
        ReadyItem(ReadyCheck.TEST_PRINT, i.lastTestPrintAt > 0 && sameDay(i.lastTestPrintAt, i.now, i.zone)),
        ReadyItem(ReadyCheck.PAPER, i.stripsLeft > 0),
        ReadyItem(ReadyCheck.WIFI, i.hasWifiAddress && i.downloadTestOk),
        ReadyItem(ReadyCheck.CAMERA, i.cameraPermission && i.cameraCount > 0),
        ReadyItem(ReadyCheck.STORAGE, i.freeBytes >= MIN_FREE_BYTES),
        ReadyItem(ReadyCheck.BATTERY, i.charging || i.batteryPercent >= MIN_BATTERY),
    )

    /** Soft warnings: spare rolls ≤ 1 while the paper is low; auto-reconnect off while a printer is set up. */
    fun softWarnings(i: ReadinessInput): List<SoftWarning> = buildList {
        if (com.snapsi.booth.core.print.PaperRoll.spareWarning(i.spareRolls, i.paperLow)) add(SoftWarning.SPARE_ROLLS_LOW)
        if (i.printerSetUp && !i.autoReconnect) add(SoftWarning.AUTO_RECONNECT_OFF)
    }

    fun sameDay(a: Long, b: Long, zone: ZoneId): Boolean =
        Instant.ofEpochMilli(a).atZone(zone).toLocalDate() == Instant.ofEpochMilli(b).atZone(zone).toLocalDate()

    fun problems(items: List<ReadyItem>): List<ReadyCheck> = items.filter { !it.ok }.map { it.check }

    fun allOk(items: List<ReadyItem>): Boolean = items.isNotEmpty() && items.all { it.ok }
}
