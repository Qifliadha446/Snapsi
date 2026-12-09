package com.snapsi.booth.core

import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.EventDates
import com.snapsi.booth.core.event.IdleConfig
import com.snapsi.booth.core.event.IdleMode
import com.snapsi.booth.core.readiness.Readiness
import com.snapsi.booth.core.readiness.ReadinessInput
import com.snapsi.booth.core.readiness.ReadyCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** V1 workflow rules: readiness checks, event date, idle mode. */
class V1WorkflowTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val now = LocalDate.of(2026, 12, 12).atTime(14, 0).atZone(zone).toInstant().toEpochMilli()

    private fun ready() = ReadinessInput(
        printerSetUp = true, printerConnected = true, lastTestPrintAt = now - 3_600_000, stripsLeft = 80,
        hasWifiAddress = true, downloadTestOk = true, cameraPermission = true, cameraCount = 2,
        freeBytes = 5L shl 30, batteryPercent = 80, charging = false, now = now, zone = zone,
    )

    @Test fun allGreenWhenEverythingIsReady() {
        val items = Readiness.evaluate(ready())
        assertEquals(ReadyCheck.entries.toList(), items.map { it.check })
        assertTrue(Readiness.allOk(items))
        assertTrue(Readiness.problems(items).isEmpty())
    }

    @Test fun eachProblemTurnsItsRowRed() {
        val cases = mapOf(
            ReadyCheck.PRINTER to ready().copy(printerConnected = false),
            ReadyCheck.TEST_PRINT to ready().copy(lastTestPrintAt = 0),
            ReadyCheck.PAPER to ready().copy(stripsLeft = 0),
            ReadyCheck.WIFI to ready().copy(downloadTestOk = false),
            ReadyCheck.CAMERA to ready().copy(cameraCount = 0),
            ReadyCheck.STORAGE to ready().copy(freeBytes = Readiness.MIN_FREE_BYTES - 1),
            ReadyCheck.BATTERY to ready().copy(batteryPercent = 29),
        )
        cases.forEach { (check, input) -> assertEquals(check.name, listOf(check), Readiness.problems(Readiness.evaluate(input))) }
    }

    @Test fun printerNotSetUpIsRed() {
        assertEquals(listOf(ReadyCheck.PRINTER), Readiness.problems(Readiness.evaluate(ready().copy(printerSetUp = false))))
    }

    @Test fun testPrintMustBeToday() {
        val yesterday = LocalDate.of(2026, 12, 11).atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
        assertFalse(Readiness.evaluate(ready().copy(lastTestPrintAt = yesterday)).first { it.check == ReadyCheck.TEST_PRINT }.ok)
        val earlyToday = LocalDate.of(2026, 12, 12).atTime(0, 5).atZone(zone).toInstant().toEpochMilli()
        assertTrue(Readiness.evaluate(ready().copy(lastTestPrintAt = earlyToday)).first { it.check == ReadyCheck.TEST_PRINT }.ok)
    }

    @Test fun lowBatteryIsFineWhileCharging() {
        assertTrue(Readiness.allOk(Readiness.evaluate(ready().copy(batteryPercent = 5, charging = true))))
        assertTrue(Readiness.allOk(Readiness.evaluate(ready().copy(batteryPercent = Readiness.MIN_BATTERY))))
    }

    @Test fun storageLimitIsOneGigabyte() {
        assertTrue(Readiness.allOk(Readiness.evaluate(ready().copy(freeBytes = Readiness.MIN_FREE_BYTES))))
        assertFalse(Readiness.allOk(emptyList()))
    }

    @Test fun eventDateRoundTripsThroughThePicker() {
        val ms = EventDates.toUtcMillis("2026-12-12")!!
        assertEquals("2026-12-12", EventDates.fromUtcMillis(ms))
        assertNull(EventDates.parse("12/12/2026"))
        assertNull(EventDates.label(null, Locale.ENGLISH))
        assertTrue(EventDates.label("2026-12-12", Locale.forLanguageTag("in"))!!.contains("2026"))
    }

    @Test fun idleModeDefaultsToVideoAndSurvivesSaving() {
        assertEquals(IdleMode.VIDEO, IdleConfig().mode)
        val cfg = EventConfig().copy(idle = IdleConfig(mode = IdleMode.SLIDESHOW), date = "2026-12-12")
        val (back, broken) = EventConfig.decode(EventConfig.encode(cfg))
        assertFalse(broken)
        assertEquals(IdleMode.SLIDESHOW, back.idle.mode)
        assertEquals("2026-12-12", back.date)
        assertTrue(EventConfig.encode(cfg).contains("\"slideshow\""))
    }
}
