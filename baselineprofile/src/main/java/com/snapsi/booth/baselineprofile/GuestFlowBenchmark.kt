package com.snapsi.booth.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Macrobenchmarks (phone polish round). "Before/after" = without a Baseline Profile (CompilationMode.None) and
 * with it (Partial, profile required). Results → docs/PERFORMANCE.md.
 * Run: gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class GuestFlowBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test fun startupNoProfile() = startup(CompilationMode.None())
    @Test fun startupBaselineProfile() = startup(CompilationMode.Partial(BaselineProfileMode.Require))
    @Test fun guestFlowNoProfile() = flow(CompilationMode.None())
    @Test fun guestFlowBaselineProfile() = flow(CompilationMode.Partial(BaselineProfileMode.Require))

    /** Cold start of a running booth: launcher → idle screen drawn. */
    private fun startup(mode: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 8,
        setupBlock = {
            // Make sure the booth is set up and running (first iteration walks the wizard), then go home.
            startActivityAndWait()
            reachLayoutChooser()
            pressHome()
        },
    ) {
        startActivityAndWait()
    }

    /** Frame timing over one full guest: layouts (swipe) → package → 3 shots → QR → play again → idle. */
    private fun flow(mode: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.WARM,
        iterations = 4,
        setupBlock = {
            startActivityAndWait()
            reachLayoutChooser()
            device.pressBack() // back to idle; the measured block starts from there
        },
    ) {
        guestFlow()
    }
}
