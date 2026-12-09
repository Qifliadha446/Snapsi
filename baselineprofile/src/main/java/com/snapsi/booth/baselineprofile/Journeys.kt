package com.snapsi.booth.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

/*
 * UI journeys shared by the Baseline Profile generator and the Macrobenchmarks. They drive the real app with
 * UiAutomator and work in both app languages (Indonesian default, English). Labels come from res/values*.
 */

const val PACKAGE = "com.snapsi.booth"
/** PIN the journeys set on a fresh install (test device only). */
private const val TEST_PIN = "1234"

private fun p(vararg alts: String): Pattern =
    Pattern.compile("(?i)^\\s*(" + alts.joinToString("|") { Pattern.quote(it) } + ")\\s*$")

object Labels {
    val wizardPill: Pattern = Pattern.compile("(?i)^(setup|persiapan) • .*")
    val next = p("Next", "Lanjut")
    val openDashboard = p("Open dashboard", "Buka dasbor")
    val staffMode = p("staff mode", "mode staf")
    val startBooth = p("start booth", "mulai booth")
    val startAnyway = p("Start anyway", "Tetap mulai")
    val pinTitle = p("Set a new PIN", "Buat PIN baru", "Enter the PIN again", "Masukkan PIN sekali lagi")
    val recoverySaved = p("I wrote it down", "Sudah saya catat")
    val kioskOn = p("Turn on kiosk", "Aktifkan kios")
    val systemOk = p("Got it", "GOT IT", "Mengerti", "OK")
    val kioskTile = p("Kiosk & PIN")
    val testMode = p("Test mode", "Mode uji")
    val readinessTab = p("Readiness", "Kesiapan")
    val idleTouch = p("touch the screen to start", "sentuh layar untuk mulai")
    val layoutTitle = p("choose your layout", "pilih layout kamu")
    val guestNext = p("next", "lanjut")
    val packageTitle = p("choose a package", "pilih paket")
    val tapReady = p("tap when you are ready", "tap kalau sudah siap")
    val qrTitle = p("save your photo", "simpan fotomu", "thank you!", "terima kasih!")
    val done = p("done", "selesai")
    val playAgain = p("one more?", "mau foto lagi?")
}

private fun MacrobenchmarkScope.find(pattern: Pattern): UiObject2? = device.findObject(By.text(pattern))
private fun MacrobenchmarkScope.has(pattern: Pattern) = find(pattern) != null
private fun MacrobenchmarkScope.waitFor(sel: BySelector, ms: Long = 10_000): UiObject2? {
    device.wait(Until.hasObject(sel), ms)
    return device.findObject(sel)
}
/**
 * Clicks the node matching [sel], finding it again on every attempt: Compose may replace the node between
 * finding and clicking (StaleObjectException), e.g. while a screen transition runs.
 */
private fun MacrobenchmarkScope.clickFresh(sel: BySelector, ms: Long = 10_000): Boolean {
    device.wait(Until.hasObject(sel), ms)
    repeat(5) {
        val o = device.findObject(sel) ?: return false
        try {
            o.click()
            device.waitForIdle()
            return true
        } catch (_: StaleObjectException) {
            device.waitForIdle()
        }
    }
    return false
}

private fun MacrobenchmarkScope.tap(pattern: Pattern, ms: Long = 10_000): Boolean = clickFresh(By.text(pattern), ms)

/** Types [TEST_PIN] on the Snapsi PIN pad (digits are plain text buttons) and confirms. */
private fun MacrobenchmarkScope.enterPin() {
    device.waitForIdle()
    TEST_PIN.forEach { d -> clickFresh(By.text(d.toString()), 2_000) }
    tap(Labels.next, 2_000)
}

/** Turns on kiosk "test mode" (no screen pinning) from Settings → Lock & kiosk, so runs never pin the screen. */
private fun MacrobenchmarkScope.ensureTestMode() {
    if (!tap(Labels.kioskTile, 3_000)) {
        device.findObject(By.scrollable(true))?.scroll(Direction.DOWN, 1f)
        if (!tap(Labels.kioskTile, 3_000)) return
    }
    val label = waitFor(By.text(Labels.testMode), 5_000)
    if (label == null) { device.pressBack(); return }
    try {
        val y = label.visibleCenter.y
        val switch = device.findObjects(By.checkable(true)).minByOrNull { kotlin.math.abs(it.visibleCenter.y - y) }
        if (switch != null && !switch.isChecked) switch.click()
    } catch (_: StaleObjectException) { /* retried on the next run */ }
    device.waitForIdle()
    device.pressBack()
    waitFor(By.text(Labels.startBooth), 5_000)
}

/**
 * From a fresh install or any later state, walks to the guest flow's layout chooser: wizard (Next through all
 * steps) → dashboard (test mode on) → start booth → anyway → PIN + recovery code → kiosk note → idle → tap.
 * Returns true when the layout chooser is showing.
 */
fun MacrobenchmarkScope.reachLayoutChooser(): Boolean {
    var testModeDone = false
    repeat(40) {
        device.waitForIdle()
        when {
            has(Labels.layoutTitle) -> return true
            has(Labels.wizardPill) -> { if (!tap(Labels.openDashboard, 500)) tap(Labels.next, 2_000) }
            has(Labels.pinTitle) -> enterPin()
            has(Labels.recoverySaved) -> tap(Labels.recoverySaved)
            has(Labels.kioskOn) -> tap(Labels.kioskOn)
            has(Labels.startAnyway) -> tap(Labels.startAnyway)
            has(Labels.systemOk) -> tap(Labels.systemOk)
            has(Labels.startBooth) -> {
                if (!testModeDone) { testModeDone = true; ensureTestMode() }
                tap(Labels.startBooth)
            }
            has(Labels.playAgain) || has(Labels.qrTitle) -> tap(Labels.done)
            else -> {
                // Idle screen (logo, idle video or live camera): any touch starts the guest flow.
                val w = device.displayWidth; val h = device.displayHeight
                device.click(w / 2, h / 2)
                device.wait(Until.hasObject(By.text(Labels.layoutTitle)), 3_000)
            }
        }
    }
    return has(Labels.layoutTitle)
}

/** Staff dashboard journey: fling through the dashboard, open Readiness and come back. */
fun MacrobenchmarkScope.staffDashboard() {
    repeat(20) {
        if (has(Labels.staffMode)) return@repeat
        when {
            has(Labels.wizardPill) -> { if (!tap(Labels.openDashboard, 500)) tap(Labels.next, 2_000) }
            else -> device.waitForIdle()
        }
    }
    waitFor(By.text(Labels.staffMode), 10_000) ?: return
    try {
        val list = device.findObject(By.scrollable(true))
        if (list != null) {
            list.setGestureMargin(device.displayWidth / 10)
            list.fling(Direction.DOWN); device.waitForIdle()
            device.findObject(By.scrollable(true))?.fling(Direction.UP); device.waitForIdle()
        }
    } catch (_: StaleObjectException) { device.waitForIdle() }
    if (tap(Labels.readinessTab, 3_000)) {
        device.wait(Until.hasObject(By.text(Labels.startBooth)), 15_000)
        device.pressBack()
        waitFor(By.text(Labels.staffMode), 5_000)
    }
}

/**
 * One guest: layout chooser (swipe the carousel if there are several layouts) → package → camera, three shots
 * (tap + countdown each) → download QR → done → play again → done (back to idle).
 */
fun MacrobenchmarkScope.guestFlow() {
    if (!reachLayoutChooser()) return
    val w = device.displayWidth; val h = device.displayHeight
    device.swipe(w * 3 / 4, h / 2, w / 4, h / 2, 20); device.waitForIdle()
    device.swipe(w / 4, h / 2, w * 3 / 4, h / 2, 20); device.waitForIdle()
    tap(Labels.guestNext)
    if (waitFor(By.text(Labels.packageTitle), 5_000) != null) tap(Labels.guestNext)
    repeat(3) {
        // The whole camera area takes the tap; click the screen centre once "tap when ready" shows.
        waitFor(By.text(Labels.tapReady), 20_000) ?: return@repeat
        device.click(w / 2, h / 2)
        device.waitForIdle()
        device.wait(Until.gone(By.text(Labels.tapReady)), 3_000)
    }
    // Countdown + processing, then the QR screen (printing is skipped without a printer).
    if (waitFor(By.text(Labels.qrTitle), 40_000) != null) tap(Labels.done)
    if (waitFor(By.text(Labels.playAgain), 10_000) != null) tap(Labels.done)
    device.wait(Until.gone(By.text(Labels.playAgain)), 5_000)
}

/** Fresh state for a run: clears app data and grants the camera (as staff would on first start). */
fun MacrobenchmarkScope.freshInstallState() {
    device.executeShellCommand("pm clear $PACKAGE")
    device.executeShellCommand("pm grant $PACKAGE android.permission.CAMERA")
}
