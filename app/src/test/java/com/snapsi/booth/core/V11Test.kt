package com.snapsi.booth.core

import com.snapsi.booth.core.print.EscPos
import com.snapsi.booth.core.print.PaperRoll
import com.snapsi.booth.core.print.PrintLimits
import com.snapsi.booth.core.print.PrinterPreset
import com.snapsi.booth.core.print.PrinterPresets
import com.snapsi.booth.core.print.PrinterSlot
import com.snapsi.booth.core.print.RetryPolicy
import com.snapsi.booth.core.print.RollSizeUnit
import com.snapsi.booth.core.print.ThermalImage
import com.snapsi.booth.core.print.ThermalTuning
import com.snapsi.booth.core.readiness.Readiness
import com.snapsi.booth.core.readiness.ReadinessInput
import com.snapsi.booth.core.readiness.SoftWarning
import com.snapsi.booth.update.ApkFacts
import com.snapsi.booth.update.ApkProblem
import com.snapsi.booth.update.InstallBlocker
import com.snapsi.booth.update.InstallFacts
import com.snapsi.booth.update.UpdateInfo
import com.snapsi.booth.update.UpdateRules
import com.snapsi.booth.update.UpdatedReceiver
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.time.ZoneId

/** Snapsi 1.1.0: in-app updater rules, paper setup, printer presets, darkness, auto-reconnect, print limits. */
class V11Test {
    private val sha = "a".repeat(64)
    private val feed = """{"versionCode":2,"versionName":"1.1.0","apk":"Snapsi-1.1.0.apk","sha256":"${sha.uppercase()}","size":12345678,
        "notesEn":"Updater and paper settings","notesId":"Updater dan pengaturan kertas","minVersionCode":1}"""

    // ---- update.json parsing ----

    @Test fun parsesUpdateJson() {
        val info = UpdateRules.parse(feed)!!
        assertEquals(2, info.versionCode)
        assertEquals("1.1.0", info.versionName)
        assertEquals("Snapsi-1.1.0.apk", info.apk)
        assertEquals(sha, info.sha256) // stored lower-case
        assertEquals(12_345_678L, info.size)
        assertEquals(1, info.minVersionCode)
        assertEquals("https://github.com/Qifliadha446/Snapsi/releases/download/v1.1.0/Snapsi-1.1.0.apk", UpdateRules.apkUrl(info))
        assertEquals("https://github.com/Qifliadha446/Snapsi/releases/latest/download/update.json", UpdateRules.FEED_URL)
    }

    @Test fun parseToleratesBomUnknownKeysAndMissingOptionals() {
        val info = UpdateRules.parse("﻿{\"versionCode\":3,\"versionName\":\"1.1.1\",\"apk\":\"Snapsi-1.1.1.apk\",\"sha256\":\"$sha\",\"size\":10,\"extra\":true}")!!
        assertEquals(3, info.versionCode)
        assertEquals("", info.notesEn)
        assertEquals(1, info.minVersionCode)
    }

    @Test fun parseRejectsBadOrUnsafeFeeds() {
        fun f(code: Int = 2, name: String = "1.1.0", apk: String = "Snapsi-1.1.0.apk", hash: String = sha, size: Long = 10) =
            """{"versionCode":$code,"versionName":"$name","apk":"$apk","sha256":"$hash","size":$size}"""
        assertNotNull(UpdateRules.parse(f()))
        assertNull(UpdateRules.parse("not json"))
        assertNull(UpdateRules.parse("{}"))
        assertNull(UpdateRules.parse(f(code = 0)))
        assertNull(UpdateRules.parse(f(name = "../1.1")))
        assertNull(UpdateRules.parse(f(apk = "../evil.apk")))
        assertNull(UpdateRules.parse(f(apk = "Snapsi.zip")))
        assertNull(UpdateRules.parse(f(hash = "abc")))
        assertNull(UpdateRules.parse(f(hash = "g".repeat(64))))
        assertNull(UpdateRules.parse(f(size = 0)))
        assertNull(UpdateRules.parse(f(size = UpdateRules.MAX_APK_BYTES + 1)))
    }

    @Test fun isNewerAndManualInstall() {
        val info = UpdateRules.parse(feed)!!
        assertTrue(UpdateRules.isNewer(1, info))
        assertFalse(UpdateRules.isNewer(2, info))
        assertFalse(UpdateRules.isNewer(3, info))
        assertFalse(UpdateRules.needsManualInstall(1, info))
        assertTrue(UpdateRules.needsManualInstall(1, info.copy(minVersionCode = 2)))
    }

    @Test fun checkIntervalSixHours() {
        val h = 3_600_000L
        assertTrue(UpdateRules.checkDue(0, 10 * h))
        assertFalse(UpdateRules.checkDue(10 * h, 10 * h + 5 * h))
        assertTrue(UpdateRules.checkDue(10 * h, 16 * h))
        assertTrue(UpdateRules.checkDue(10 * h, 9 * h)) // clock went back
    }

    @Test fun notesInAppLanguage() {
        val info = UpdateRules.parse(feed)!!
        assertEquals("Updater dan pengaturan kertas", UpdateRules.notesFor(info, "in"))
        assertEquals("Updater dan pengaturan kertas", UpdateRules.notesFor(info, "id-ID"))
        assertEquals("Updater and paper settings", UpdateRules.notesFor(info, "en"))
        assertEquals("Updater and paper settings", UpdateRules.notesFor(info.copy(notesId = ""), "in"))
    }

    // ---- SHA-256 and APK checks ----

    @Test fun sha256KnownValuesAndVerify() {
        val abc = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertEquals(abc, UpdateRules.sha256Hex("abc".toByteArray()))
        assertEquals(abc, UpdateRules.sha256Hex(ByteArrayInputStream("abc".toByteArray())))
        val f = Files.createTempFile("snapsi", ".apk").toFile()
        try {
            f.writeBytes("abc".toByteArray())
            assertEquals(abc, UpdateRules.sha256Hex(f))
        } finally { f.delete() }
        assertTrue(UpdateRules.shaMatches(abc.uppercase(), abc))
        assertFalse(UpdateRules.shaMatches("", abc))
        val info = UpdateInfo(2, "1.1.0", "Snapsi-1.1.0.apk", abc, 3)
        assertNull(UpdateRules.checkFile(info, 3, abc))
        assertEquals(ApkProblem.SIZE_MISMATCH, UpdateRules.checkFile(info, 4, abc))
        assertEquals(ApkProblem.HASH_MISMATCH, UpdateRules.checkFile(info, 3, sha))
    }

    @Test fun apkMustBeSnapsiNewerAndSameSigner() {
        val cert = setOf("c0ffee")
        assertNull(UpdateRules.checkApk(ApkFacts("com.snapsi.booth", 2, setOf("C0FFEE")), 1, cert))
        assertEquals(ApkProblem.NOT_AN_APK, UpdateRules.checkApk(null, 1, cert))
        assertEquals(ApkProblem.NOT_AN_APK, UpdateRules.checkApk(ApkFacts(null, 2, cert), 1, cert))
        assertEquals(ApkProblem.WRONG_PACKAGE, UpdateRules.checkApk(ApkFacts("com.other.app", 2, cert), 1, cert))
        assertEquals(ApkProblem.NOT_NEWER, UpdateRules.checkApk(ApkFacts("com.snapsi.booth", 1, cert), 1, cert))
        assertEquals(ApkProblem.WRONG_SIGNATURE, UpdateRules.checkApk(ApkFacts("com.snapsi.booth", 2, setOf("bad")), 1, cert))
        assertEquals(ApkProblem.WRONG_SIGNATURE, UpdateRules.checkApk(ApkFacts("com.snapsi.booth", 2, emptySet()), 1, cert))
        assertEquals(ApkProblem.WRONG_SIGNATURE, UpdateRules.checkApk(ApkFacts("com.snapsi.booth", 2, cert), 1, emptySet()))
        // An extra signer is not the same signing identity.
        assertEquals(ApkProblem.WRONG_SIGNATURE, UpdateRules.checkApk(ApkFacts("com.snapsi.booth", 2, cert + "other"), 1, cert))
    }

    // ---- install rules ----

    @Test fun installAllowedOnlyWhenIdleAndCharged() {
        val ok = InstallFacts(guestSessionActive = false, boothRunning = false, lockTaskActive = false, batteryPercent = 80, charging = false, printsOpen = false)
        assertTrue(UpdateRules.installBlockers(ok).isEmpty())
        assertEquals(listOf(InstallBlocker.GUEST_SESSION), UpdateRules.installBlockers(ok.copy(guestSessionActive = true)))
        assertEquals(listOf(InstallBlocker.BOOTH_RUNNING), UpdateRules.installBlockers(ok.copy(boothRunning = true)))
        assertEquals(listOf(InstallBlocker.KIOSK_ACTIVE), UpdateRules.installBlockers(ok.copy(lockTaskActive = true)))
        assertEquals(listOf(InstallBlocker.BATTERY_LOW), UpdateRules.installBlockers(ok.copy(batteryPercent = 29)))
        assertTrue(UpdateRules.installBlockers(ok.copy(batteryPercent = 30)).isEmpty())
        assertTrue(UpdateRules.installBlockers(ok.copy(batteryPercent = 5, charging = true)).isEmpty())
        assertEquals(listOf(InstallBlocker.PRINTING), UpdateRules.installBlockers(ok.copy(printsOpen = true)))
        assertEquals(5, UpdateRules.installBlockers(InstallFacts(true, true, true, 10, false, true)).size)
    }

    @Test fun onlyRecentInProgressSessionsBlock() {
        val now = 100 * 60_000L
        assertFalse(UpdateRules.sessionActive(emptyList(), now))
        assertTrue(UpdateRules.sessionActive(listOf(now - 60_000), now))
        assertFalse(UpdateRules.sessionActive(listOf(now - UpdateRules.ACTIVE_SESSION_MS), now)) // interrupted, kept for recovery
    }

    @Test fun afterUpdateCleanupKeepsCaptureFramesAndEverythingOutsideCache() {
        val root = Files.createTempDirectory("snapsi").toFile()
        try {
            val cache = File(root, "cache").apply { mkdirs() }
            val files = File(root, "files/media/ev1").apply { mkdirs() }
            File(files, "photo.jpg").writeText("x")
            File(cache, "updates").mkdirs(); File(cache, "updates/Snapsi-1.1.0-2.apk").writeText("apk")
            File(cache, "exports").mkdirs(); File(cache, "exports/vouchers.csv").writeText("v")
            File(cache, "temp/bundle-1").mkdirs()
            File(cache, "temp/session/s1").mkdirs(); File(cache, "temp/session/s1/f1.jpg").writeText("frame")
            File(cache, "layout-previews").mkdirs(); File(cache, "layout-previews/p.png").writeText("p")
            UpdatedReceiver.cleanCache(cache)
            assertFalse(File(cache, "updates").exists())
            assertTrue(File(cache, "exports").list()!!.isEmpty())
            assertFalse(File(cache, "temp/bundle-1").exists())
            assertTrue(File(cache, "temp/session/s1/f1.jpg").isFile)
            assertTrue(File(cache, "layout-previews/p.png").isFile)
            assertTrue(File(files, "photo.jpg").isFile)
        } finally { root.deleteRecursively() }
    }

    // ---- paper math ----

    @Test fun metresStayBackwardCompatible() {
        // 30 m / 15 mm with the built-in strip: same figure as Round D1.
        val per = PaperRoll.perStripMm(245, 15)
        val cap = PaperRoll.capacityMm(RollSizeUnit.METERS, 30, 120, per)
        assertEquals(30_000L, cap)
        assertEquals(115, PaperRoll.stripsLeft(cap, 0, per))
        assertEquals(PaperRoll.stripsLeft(30, 1_000, 245, 15), PaperRoll.stripsLeft(cap, 1_000, per))
    }

    @Test fun stripsPerRollEstimate() {
        val per = PaperRoll.perStripMm(245, 15) // 260 mm
        val cap = PaperRoll.capacityMm(RollSizeUnit.STRIPS, 30, 120, per)
        assertEquals(120 * 260L, cap)
        assertEquals(120, PaperRoll.stripsLeft(cap, 0, per))
        assertEquals(110, PaperRoll.stripsLeft(cap, 10 * 260L, per))
        assertEquals(0, PaperRoll.stripsLeft(cap, cap + 500, per))
    }

    @Test fun setStripsLeftReadsBackExactly() {
        val per = PaperRoll.perStripMm(245, 15)
        for (unit in RollSizeUnit.entries) {
            val cap = PaperRoll.capacityMm(unit, 30, 120, per)
            for (left in listOf(0, 1, 15, 40, PaperRoll.maxStrips(cap, per))) {
                val used = PaperRoll.usedMmForStripsLeft(cap, left, per)
                assertEquals("$unit $left", left, PaperRoll.stripsLeft(cap, used, per))
            }
            // More than a full roll is clamped to a full roll; negative to 0.
            assertEquals(PaperRoll.maxStrips(cap, per), PaperRoll.stripsLeft(cap, PaperRoll.usedMmForStripsLeft(cap, 10_000, per), per))
            assertEquals(0, PaperRoll.stripsLeft(cap, PaperRoll.usedMmForStripsLeft(cap, -5, per), per))
        }
    }

    @Test fun spareRollsAndCustomWarningLevel() {
        assertEquals(2, PaperRoll.sparesAfterNewRoll(3))
        assertEquals(0, PaperRoll.sparesAfterNewRoll(0))
        assertTrue(PaperRoll.isLow(14, 15))
        assertFalse(PaperRoll.isLow(15, 15))
        assertTrue(PaperRoll.isLow(29, 30))
        assertFalse(PaperRoll.isLow(5, 0)) // level 0 = never warn
        assertTrue(PaperRoll.spareWarning(1, paperLow = true))
        assertTrue(PaperRoll.spareWarning(0, paperLow = true))
        assertFalse(PaperRoll.spareWarning(2, paperLow = true))
        assertFalse(PaperRoll.spareWarning(0, paperLow = false))
    }

    // ---- presets ----

    @Test fun builtInPresetsFillOnlyPaperAndSpeed() {
        val slot = PrinterSlot(address = "AA:BB", name = "Booth printer", tuning = ThermalTuning(brightness = 20, darkness = 2))
        assertEquals(PrinterPresets.STANDARD_80, PrinterPresets.current(slot, emptyList()))
        val slow = PrinterPresets.apply(slot, PrinterPresets.SLOW_80)
        assertEquals(512, slow.tuning.chunkSize)
        assertEquals(40, slow.tuning.chunkDelayMs)
        assertEquals(576, slow.paperDots)
        assertEquals("AA:BB", slow.address)
        assertEquals(20, slow.tuning.brightness)
        assertEquals(2, slow.tuning.darkness)
        assertEquals(PrinterPresets.SLOW_80, PrinterPresets.current(slow, emptyList()))
        val small = PrinterPresets.apply(slot, PrinterPresets.MM_58)
        assertEquals(384, small.paperDots)
        assertEquals(48, small.bytesPerRow)
        // Standard = the current defaults.
        val std = PrinterPresets.apply(small, PrinterPresets.STANDARD_80)
        assertEquals(ThermalTuning().chunkSize, std.tuning.chunkSize)
        assertEquals(ThermalTuning().chunkDelayMs, std.tuning.chunkDelayMs)
        assertEquals(ThermalTuning().bandDelayMs, std.tuning.bandDelayMs)
        assertTrue(std.cutter)
        assertNull(PrinterPresets.current(std.copy(tuning = std.tuning.copy(chunkSize = 777)), emptyList()))
    }

    @Test fun staffPresetsMaxFiveAndReplaceByName() {
        val slot = PrinterSlot(tuning = ThermalTuning(chunkSize = 256, chunkDelayMs = 60, bandDelayMs = 150))
        var list = emptyList<PrinterPreset>()
        repeat(5) { i ->
            list = (PrinterPresets.save(list, PrinterPresets.fromSlot(slot, "P$i")) as PrinterPresets.SaveResult.Saved).list
        }
        assertEquals(5, list.size)
        assertEquals(PrinterPresets.SaveResult.Full, PrinterPresets.save(list, PrinterPresets.fromSlot(slot, "P6")))
        val replaced = PrinterPresets.save(list, PrinterPresets.fromSlot(slot.copy(cutter = false), "p2")) as PrinterPresets.SaveResult.Saved
        assertEquals(5, replaced.list.size)
        assertFalse(replaced.list[2].cutter)
        assertEquals(PrinterPresets.SaveResult.EmptyName, PrinterPresets.save(emptyList(), PrinterPresets.fromSlot(slot, "  ")))
        assertEquals(4, PrinterPresets.delete(list, "P0").size)
        assertEquals(list[3], PrinterPresets.current(slot, list.drop(3)))
        // Stored as JSON in DataStore.
        val json = Json { ignoreUnknownKeys = true }
        val back = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(PrinterPreset.serializer()), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(PrinterPreset.serializer()), list))
        assertEquals(list, back)
    }

    // ---- darkness and heat ----

    @Test fun darknessShiftsBrightnessAndHeat() {
        val t = ThermalTuning(brightness = 10)
        assertEquals(10, t.effectiveBrightness())
        assertEquals(10 - 24, t.copy(darkness = 3).effectiveBrightness())
        assertEquals(10 + 24, t.copy(darkness = -3).effectiveBrightness())
        assertEquals(-50, ThermalTuning(brightness = -45, darkness = 3).effectiveBrightness())
        assertEquals(3, t.copy(darkness = 9).sanitised().darkness)
        assertEquals(Triple(7, 80, 2), t.heatParams())
        assertEquals(Triple(7, 140, 2), t.copy(darkness = 3).heatParams())
        assertEquals(Triple(7, 20, 2), t.copy(darkness = -3).heatParams())
        // Darker setting → more black dots on a mid-grey image.
        val grey = IntArray(64) { 0xFF909090.toInt() }
        val light = ThermalImage.process(grey, 8, 8, t.copy(darkness = -3), 1).first.count { it }
        val dark = ThermalImage.process(grey, 8, 8, t.copy(darkness = 3), 1).first.count { it }
        assertTrue("dark=$dark light=$light", dark > light)
    }

    @Test fun heatCommandOnlyWhenSwitchedOn() {
        val packed = ByteArray(72 * 2)
        val off = EscPos.job(packed, 72, ThermalTuning(), cut = true).first().bytes
        assertArrayEquals(EscPos.INIT + EscPos.LINE_SPACING_0, off)
        val on = EscPos.job(packed, 72, ThermalTuning(sendHeat = true, darkness = 1), cut = true).first().bytes
        assertArrayEquals(EscPos.INIT + EscPos.LINE_SPACING_0 + byteArrayOf(0x1B, 0x37, 7, 100, 2), on)
    }

    @Test fun quickFeedAndCutBytes() {
        // 30 mm × 8 dots = 240 dots → one ESC J 240 after init.
        assertArrayEquals(EscPos.INIT + byteArrayOf(0x1B, 0x4A, 240.toByte()), EscPos.pushFeed())
        assertArrayEquals(EscPos.INIT + byteArrayOf(0x1B, 0x4A, 255.toByte(), 0x1B, 0x4A, 145.toByte()), EscPos.pushFeed(50))
        assertArrayEquals(EscPos.INIT + EscPos.PARTIAL_CUT, EscPos.cutOnly())
    }

    // ---- auto-reconnect ----

    @Test fun autoReconnectBackoff() {
        assertEquals(listOf(2_000L, 5_000L, 10_000L, 30_000L, 60_000L, 60_000L), (1..6).map { RetryPolicy.autoReconnectDelayMs(it) })
    }

    // ---- print limits ----

    @Test fun extraPrintsLimit() {
        // Package of 1 strip; up to 3 extra copies.
        assertEquals(0, PrintLimits.extraUsed(1, 1))
        assertEquals(2, PrintLimits.extraUsed(3, 1))
        assertEquals(3, PrintLimits.extrasLeft(1, 1, 3))
        assertEquals(0, PrintLimits.extrasLeft(4, 1, 3))
        assertEquals(Int.MAX_VALUE, PrintLimits.extrasLeft(40, 1, 0))
        assertTrue(PrintLimits.extraAllowed(3, 1, 1, 3))
        assertFalse(PrintLimits.extraAllowed(4, 1, 1, 3))
        assertTrue(PrintLimits.extraAllowed(10, 1, 1, 0))
        // Package prints themselves are never "extra".
        assertTrue(PrintLimits.extraAllowed(3, 0, 3, 1))
    }

    @Test fun staffReprintLimit() {
        assertTrue(PrintLimits.staffReprintAllowed(1, 0, 2))
        assertTrue(PrintLimits.staffReprintAllowed(1, 1, 2))
        assertFalse(PrintLimits.staffReprintAllowed(1, 2, 2))
        assertTrue(PrintLimits.staffReprintAllowed(1, 99, 0))
    }

    @Test fun checkAllCombinesTheLimits() {
        fun guest(copies: Int, guestSheets: Int, allowance: Int, maxExtra: Int = 3, event: Int = 0, limitEvent: Boolean = false, max: Int = 0) =
            PrintLimits.checkAll(copies, false, event, guestSheets, 0, 1, allowance, limitEvent, max, maxExtra, 2)
        assertEquals(PrintLimits.Verdict.ALLOWED, guest(1, 1, 2))
        assertEquals(PrintLimits.Verdict.GUEST_LIMIT, guest(1, 2, 2))
        // Paid 5 extras but only 3 extra prints allowed per session.
        assertEquals(PrintLimits.Verdict.ALLOWED, guest(1, 3, 6))
        assertEquals(PrintLimits.Verdict.EXTRA_LIMIT, guest(1, 4, 6))
        assertEquals(PrintLimits.Verdict.ALLOWED, guest(1, 4, 6, maxExtra = 0))
        assertEquals(PrintLimits.Verdict.EVENT_LIMIT, guest(1, 1, 2, event = 10, limitEvent = true, max = 10))
        fun staff(staffSheets: Int, maxStaff: Int, event: Int = 0, limitEvent: Boolean = false) =
            PrintLimits.checkAll(1, true, event, 50, staffSheets, 1, 1, limitEvent, 10, 3, maxStaff)
        assertEquals(PrintLimits.Verdict.ALLOWED, staff(1, 2))
        assertEquals(PrintLimits.Verdict.STAFF_LIMIT, staff(2, 2))
        assertEquals(PrintLimits.Verdict.ALLOWED, staff(9, 0))
        assertEquals(PrintLimits.Verdict.EVENT_LIMIT, staff(0, 2, event = 10, limitEvent = true))
    }

    // ---- readiness soft warnings ----

    @Test fun readinessSoftWarnings() {
        val base = ReadinessInput(
            printerSetUp = true, printerConnected = true, lastTestPrintAt = 1, stripsLeft = 10, hasWifiAddress = true, downloadTestOk = true,
            cameraPermission = true, cameraCount = 1, freeBytes = Readiness.MIN_FREE_BYTES, batteryPercent = 90, charging = false,
            now = 1, zone = ZoneId.of("UTC"),
        )
        assertTrue(Readiness.softWarnings(base).isEmpty())
        assertEquals(listOf(SoftWarning.SPARE_ROLLS_LOW), Readiness.softWarnings(base.copy(spareRolls = 1, paperLow = true)))
        assertTrue(Readiness.softWarnings(base.copy(spareRolls = 1, paperLow = false)).isEmpty())
        assertEquals(listOf(SoftWarning.AUTO_RECONNECT_OFF), Readiness.softWarnings(base.copy(autoReconnect = false)))
        assertTrue(Readiness.softWarnings(base.copy(autoReconnect = false, printerSetUp = false)).isEmpty())
        // Soft warnings never change the seven red/green checks.
        assertEquals(Readiness.evaluate(base), Readiness.evaluate(base.copy(spareRolls = 0, paperLow = true, autoReconnect = false)))
    }
}
