package com.snapsi.booth.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates Snapsi's Baseline Profile (startup + guest flow + staff dashboard).
 * Run: gradlew :app:generateBaselineProfile (device or emulator connected). The result is written to
 * app/src/release/generated/baselineProfiles/ and shipped in the release build.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /** Fresh install → wizard → staff dashboard (scroll, readiness) → start booth → one full guest. */
    @Test
    fun staffDashboardAndGuestFlow() = rule.collect(PACKAGE, maxIterations = 4, stableIterations = 2, includeInStartupProfile = true) {
        freshInstallState()
        pressHome()
        startActivityAndWait()
        staffDashboard()
        guestFlow()
    }

    /** The booth already running (kiosk on): cold start straight into the idle screen, then two guests. */
    @Test
    fun guestFlowOnly() = rule.collect(PACKAGE, maxIterations = 4, stableIterations = 2, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        guestFlow()
        guestFlow()
    }
}
