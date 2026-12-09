package com.snapsi.booth.core

import com.snapsi.booth.core.capture.Countdown
import com.snapsi.booth.core.capture.ImageSizing
import com.snapsi.booth.core.capture.ShotPlan
import com.snapsi.booth.core.event.CaptureConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureMathTest {
    @Test fun shotPlanDefaults() {
        val p = ShotPlan.from(CaptureConfig())
        assertEquals(5000, p.delayBefore(0))
        assertEquals(5000, p.delayBefore(1))
        assertEquals(2000, p.displayMs)
    }

    @Test fun firstAndBetweenDelaysDiffer() {
        val p = ShotPlan.from(CaptureConfig(firstDelaySec = 7, betweenDelaySec = 3, displaySec = 4))
        assertEquals(7000, p.delayBefore(0))
        assertEquals(3000, p.delayBefore(1))
        assertEquals(3000, p.delayBefore(5))
        assertEquals(4000, p.displayMs)
    }

    @Test fun zeroDisplayMeansOneSecond() {
        assertEquals(1000, ShotPlan.from(CaptureConfig(displaySec = 0)).displayMs)
    }

    @Test fun secondsLeftRoundsUp() {
        assertEquals(5, Countdown.secondsLeft(5000, 0))
        assertEquals(5, Countdown.secondsLeft(5000, 1))
        assertEquals(4, Countdown.secondsLeft(5000, 1000))
        assertEquals(1, Countdown.secondsLeft(5000, 4900))
        assertEquals(0, Countdown.secondsLeft(5000, 5000))
        assertEquals(0, Countdown.secondsLeft(5000, 9000))
    }

    @Test fun progress() {
        assertEquals(0f, Countdown.progress(5000, 0), 0f)
        assertEquals(0.5f, Countdown.progress(5000, 2500), 0f)
        assertEquals(1f, Countdown.progress(5000, 6000), 0f)
        assertEquals(1f, Countdown.progress(0, 0), 0f)
    }

    @Test fun ticksEvery100ms() {
        val t = Countdown.ticks(1000)
        assertEquals(11, t.size)
        assertEquals(0L, t.first())
        assertEquals(1000L, t.last())
        assertEquals(listOf(0L), Countdown.ticks(0))
        assertEquals(listOf(0L, 100L, 150L), Countdown.ticks(150))
    }

    @Test fun sampleSizeKeepsAboveCap() {
        assertEquals(1, ImageSizing.sampleSize(4000, 3000))
        assertEquals(1, ImageSizing.sampleSize(6000, 4500))
        assertEquals(2, ImageSizing.sampleSize(8000, 6000))
        assertEquals(2, ImageSizing.sampleSize(12000, 9000))
        assertEquals(4, ImageSizing.sampleSize(16000, 12000))
    }

    @Test fun cappedKeepsAspect() {
        assertEquals(4000 to 3000, ImageSizing.capped(8000, 6000))
        assertEquals(3000 to 4000, ImageSizing.capped(6000, 8000))
        assertEquals(1920 to 1080, ImageSizing.capped(1920, 1080))
    }

    @Test fun centreSquare() {
        assertEquals(Triple(500, 0, 3000), ImageSizing.centreSquare(4000, 3000))
        assertEquals(Triple(0, 500, 3000), ImageSizing.centreSquare(3000, 4000))
    }

    @Test fun rotatedSize() {
        assertEquals(3000 to 4000, ImageSizing.rotated(4000, 3000, 90))
        assertEquals(4000 to 3000, ImageSizing.rotated(4000, 3000, 180))
        assertEquals(3000 to 4000, ImageSizing.rotated(4000, 3000, 270))
        assertEquals(3000 to 4000, ImageSizing.rotated(4000, 3000, -90))
    }
}
