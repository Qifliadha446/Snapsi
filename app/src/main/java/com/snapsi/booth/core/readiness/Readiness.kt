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
    /** 1.1.0 soft warnings (never red): spare paper rolls while the paper is low. */
    val spareRolls: Int = Int.MAX_VALUE,
    val paperLow: Boolean = false,
    /** 1.1.0 "Perangkat" paper check: strips left must be above the low-paper warning level. */
    val paperWarnAt: Int = 0,
)

/**
 * 1.1.0 "Acara" group of the readiness screen (D163): each check belongs to a "Siapkan acara" step. [required] checks
 * make "mulai booth" ask first; optional ones never block.
 */
enum class EventCheck(val step: com.snapsi.booth.core.setup.SetupStep, val required: Boolean) {
    NAME(com.snapsi.booth.core.setup.SetupStep.NAME, true),
    LAYOUTS(com.snapsi.booth.core.setup.SetupStep.LAYOUTS, true),
    PACKAGES(com.snapsi.booth.core.setup.SetupStep.PACKAGES, true),
    QRIS(com.snapsi.booth.core.setup.SetupStep.PAYMENT, true),
    IDLE(com.snapsi.booth.core.setup.SetupStep.IDLE, false),
    SURVEY(com.snapsi.booth.core.setup.SetupStep.SURVEY, false),
}

data class EventReadyItem(val check: EventCheck, val ok: Boolean)

/** What stops "mulai booth" from starting without asking: red device checks and red required event checks. */
data class StartBlockers(val device: List<ReadyCheck>, val event: List<EventCheck>) {
    val isEmpty: Boolean get() = device.isEmpty() && event.isEmpty()
}

/** 1.1.0 soft warnings: shown on the readiness screen and dashboard, but "mulai booth" doesn't warn about them. */
enum class SoftWarning {
    /** Paper low and only one spare roll left. */
    SPARE_ROLLS_LOW,
    /** Paper low and no spare roll at all ("Kertas hampir habis dan tidak ada rol cadangan"). */
    NO_SPARE_ROLL,
}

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
        // 1.1.0 (D165): red only when the roll is empty or at/below the warning level. Spare rolls never turn it red.
        ReadyItem(ReadyCheck.PAPER, i.stripsLeft > 0 && i.stripsLeft > i.paperWarnAt && i.spareRolls >= 1),
        ReadyItem(ReadyCheck.WIFI, i.hasWifiAddress && i.downloadTestOk),
        ReadyItem(ReadyCheck.CAMERA, i.cameraPermission && i.cameraCount > 0),
        ReadyItem(ReadyCheck.STORAGE, i.freeBytes >= MIN_FREE_BYTES),
        ReadyItem(ReadyCheck.BATTERY, i.charging || i.batteryPercent >= MIN_BATTERY),
    )

    /** Soft warnings: no spare roll, or only one, while the paper is low. Never a red check. */
    fun softWarnings(i: ReadinessInput): List<SoftWarning> = buildList {
        if (com.snapsi.booth.core.print.PaperRoll.spareWarning(i.spareRolls, i.paperLow)) add(if (i.spareRolls <= 0) SoftWarning.NO_SPARE_ROLL else SoftWarning.SPARE_ROLLS_LOW)
    }

    /**
     * 1.1.0 "Acara" group: name, at least one layout, packages or free chosen, a valid QRIS when guests pay, idle
     * screen set or skipped, survey checked or skipped.
     */
    fun evaluateEvent(c: com.snapsi.booth.core.event.EventConfig, f: com.snapsi.booth.core.setup.SetupFacts): List<EventReadyItem> {
        val setup = com.snapsi.booth.core.setup.EventSetup
        val done = { s: com.snapsi.booth.core.setup.SetupStep ->
            setup.status(s, c, f).let { it == com.snapsi.booth.core.setup.StepStatus.DONE || it == com.snapsi.booth.core.setup.StepStatus.SKIPPED }
        }
        return listOf(
            EventReadyItem(EventCheck.NAME, setup.nameValid(f.name)),
            EventReadyItem(EventCheck.LAYOUTS, f.layoutCount >= 1),
            EventReadyItem(EventCheck.PACKAGES, done(com.snapsi.booth.core.setup.SetupStep.PACKAGES)),
            EventReadyItem(EventCheck.QRIS, !setup.paid(c) || f.qrisValid),
            EventReadyItem(EventCheck.IDLE, done(com.snapsi.booth.core.setup.SetupStep.IDLE)),
            EventReadyItem(EventCheck.SURVEY, done(com.snapsi.booth.core.setup.SetupStep.SURVEY)),
        )
    }

    /** Red device checks and red required event checks; optional event checks never block. */
    fun startBlockers(device: List<ReadyItem>, event: List<EventReadyItem>): StartBlockers =
        StartBlockers(problems(device), event.filter { !it.ok && it.check.required }.map { it.check })

    fun sameDay(a: Long, b: Long, zone: ZoneId): Boolean =
        Instant.ofEpochMilli(a).atZone(zone).toLocalDate() == Instant.ofEpochMilli(b).atZone(zone).toLocalDate()

    fun problems(items: List<ReadyItem>): List<ReadyCheck> = items.filter { !it.ok }.map { it.check }

    fun allOk(items: List<ReadyItem>): Boolean = items.isNotEmpty() && items.all { it.ok }
}
