package com.snapsi.booth.core

import com.snapsi.booth.core.event.DisclaimerConfig
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.GuestFlowConfig
import com.snapsi.booth.core.event.IdleConfig
import com.snapsi.booth.core.event.IdleMode
import com.snapsi.booth.core.event.LayoutSelection
import com.snapsi.booth.core.event.PaymentMode
import com.snapsi.booth.core.event.PricePackage
import com.snapsi.booth.core.event.SetupState
import com.snapsi.booth.core.event.SoundConfig
import com.snapsi.booth.core.event.StripTexts
import com.snapsi.booth.core.event.SurveyConfig
import com.snapsi.booth.core.event.SurveyQuestion
import com.snapsi.booth.core.readiness.CheckState
import com.snapsi.booth.core.readiness.EventCheck
import com.snapsi.booth.core.readiness.SoftWarning
import com.snapsi.booth.core.readiness.ReadinessInput
import com.snapsi.booth.core.readiness.Readiness
import com.snapsi.booth.core.readiness.ReadyCheck
import com.snapsi.booth.core.setup.EventSetup
import com.snapsi.booth.core.setup.SetupFacts
import com.snapsi.booth.core.setup.SetupStep
import com.snapsi.booth.core.setup.StepStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** Snapsi 1.1.0 "Siapkan acara": step rules, readiness groups, copy-from-event, idle image setting. */
class SetupGuideTest {

    private val good = SetupFacts(name = "Snapsi x Ayu & Bima", layoutCount = 1, qrisValid = false)
    private val fresh = EventConfig.newEventDefaults()
    private fun confirmAll(c: EventConfig, vararg steps: SetupStep) = steps.fold(c) { acc, s -> EventSetup.confirm(acc, s) }
    private val paid = fresh.copy(payment = fresh.payment.copy(mode = PaymentMode.STATIC_QRIS))

    // ---- steps ----

    @Test fun tenStepsInOrderWithRequiredOnes() {
        assertEquals(
            listOf("name", "layouts", "texts", "packages", "payment", "idle", "sound", "survey", "flow", "summary"),
            EventSetup.STEPS.map { it.key },
        )
        assertEquals(listOf(SetupStep.NAME, SetupStep.LAYOUTS, SetupStep.PACKAGES, SetupStep.PAYMENT), EventSetup.STEPS.filter { it.required })
        assertEquals(SetupStep.IDLE, SetupStep.byKey("idle"))
        assertNull(SetupStep.byKey("nope"))
    }

    @Test fun nameNeedsMoreThanThePrefix() {
        assertFalse(EventSetup.nameValid(""))
        assertFalse(EventSetup.nameValid("Snapsi x"))
        assertFalse(EventSetup.nameValid("  snapsi X  "))
        assertTrue(EventSetup.nameValid("Snapsi x Ayu"))
        assertTrue(EventSetup.nameValid("Ulang tahun Raka"))
    }

    @Test fun newEventIsTrackedAndOldEventsAreNot() {
        assertTrue(fresh.setup.tracked)
        assertFalse(EventConfig().setup.tracked)
        // An event stored before 1.1.0 has no "setup" key: it loads as untracked.
        val old = EventConfig.encode(EventConfig()).replace(Regex(",?\"setup\":\\{[^}]*\\}"), "")
        assertFalse(old.contains("\"setup\""))
        val (back, fell) = EventConfig.decode(old)
        assertFalse(fell)
        assertFalse(back.setup.tracked)
    }

    @Test fun requiredStepsAreMissingUntilConfirmedOptionalOnesTodo() {
        val s = EventSetup.statuses(fresh, good)
        assertEquals(StepStatus.MISSING, s[SetupStep.NAME])
        assertEquals(StepStatus.MISSING, s[SetupStep.LAYOUTS])
        assertEquals(StepStatus.MISSING, s[SetupStep.PACKAGES])
        assertEquals(StepStatus.TODO, s[SetupStep.TEXTS])
        assertEquals(StepStatus.TODO, s[SetupStep.IDLE])
        // Free event (default): payment is optional.
        assertEquals(StepStatus.TODO, s[SetupStep.PAYMENT])
        assertEquals(0, EventSetup.doneCount(fresh, good))
        assertFalse(EventSetup.requiredDone(fresh, good))
    }

    @Test fun confirmSkipAndFacts() {
        var c = EventSetup.confirm(fresh, SetupStep.NAME)
        assertEquals(StepStatus.DONE, EventSetup.status(SetupStep.NAME, c, good))
        // Confirmed but the facts went away (name cleared) → red again.
        assertEquals(StepStatus.MISSING, EventSetup.status(SetupStep.NAME, c, good.copy(name = "Snapsi x")))
        // Optional steps can be skipped; required ones can't.
        c = EventSetup.skip(c, SetupStep.IDLE)
        assertEquals(StepStatus.SKIPPED, EventSetup.status(SetupStep.IDLE, c, good))
        assertEquals(c, EventSetup.skip(c, SetupStep.LAYOUTS))
        // Confirming a skipped step un-skips it; confirming twice keeps one entry.
        c = EventSetup.confirm(EventSetup.confirm(c, SetupStep.IDLE), SetupStep.IDLE)
        assertEquals(StepStatus.DONE, EventSetup.status(SetupStep.IDLE, c, good))
        assertEquals(1, c.setup.confirmed.count { it == "idle" })
        assertFalse("idle" in c.setup.skipped)
    }

    @Test fun paymentIsRequiredOnlyWhenGuestsPay() {
        assertFalse(EventSetup.isRequired(SetupStep.PAYMENT, fresh))
        assertTrue(EventSetup.paid(paid))
        assertTrue(EventSetup.isRequired(SetupStep.PAYMENT, paid))
        // Paid mode but every package is free and no GIF/boomerang: nobody pays.
        val allFree = paid.copy(flow = GuestFlowConfig(packages = listOf(PricePackage("p1", "gratis", 0, 1))))
        assertFalse(EventSetup.paid(allFree))
        // Paid without a valid QRIS: can't confirm, stays red even when confirmed; with QRIS → done.
        assertFalse(EventSetup.canConfirm(SetupStep.PAYMENT, paid, good))
        val confirmed = EventSetup.confirm(paid, SetupStep.PAYMENT)
        assertEquals(StepStatus.MISSING, EventSetup.status(SetupStep.PAYMENT, confirmed, good))
        assertEquals(StepStatus.DONE, EventSetup.status(SetupStep.PAYMENT, confirmed, good.copy(qrisValid = true)))
        // Free payment step can be skipped.
        assertEquals(StepStatus.SKIPPED, EventSetup.status(SetupStep.PAYMENT, EventSetup.skip(fresh, SetupStep.PAYMENT), good))
        assertEquals(paid, EventSetup.skip(paid, SetupStep.PAYMENT))
    }

    @Test fun layoutsNeedAtLeastOne() {
        val c = EventSetup.confirm(fresh, SetupStep.LAYOUTS)
        assertEquals(StepStatus.MISSING, EventSetup.status(SetupStep.LAYOUTS, c, good.copy(layoutCount = 0)))
        assertFalse(EventSetup.canConfirm(SetupStep.LAYOUTS, fresh, good.copy(layoutCount = 0)))
        assertEquals(StepStatus.DONE, EventSetup.status(SetupStep.LAYOUTS, c, good))
    }

    @Test fun progressCountsAndResume() {
        assertEquals(SetupStep.NAME, EventSetup.resumeStep(fresh, good))
        var c = confirmAll(fresh, SetupStep.NAME, SetupStep.LAYOUTS)
        assertEquals(SetupStep.TEXTS, EventSetup.resumeStep(c, good))
        c = EventSetup.skip(c, SetupStep.TEXTS)
        assertEquals(SetupStep.PACKAGES, EventSetup.resumeStep(c, good))
        c = confirmAll(c, SetupStep.PACKAGES)
        assertTrue(EventSetup.requiredDone(c, good))
        assertEquals(4, EventSetup.doneCount(c, good))
        assertEquals(SetupStep.PAYMENT, EventSetup.resumeStep(c, good))
        c = confirmAll(c, SetupStep.PAYMENT, SetupStep.IDLE, SetupStep.SOUND, SetupStep.SURVEY, SetupStep.FLOW)
        assertEquals(SetupStep.SUMMARY, EventSetup.resumeStep(c, good))
        assertEquals(9, EventSetup.doneCount(c, good))
        assertEquals(10, EventSetup.doneCount(EventSetup.confirm(c, SetupStep.SUMMARY), good))
        // A required step that breaks later (layout deleted) is where staff resume.
        assertEquals(SetupStep.LAYOUTS, EventSetup.resumeStep(c, good.copy(layoutCount = 0)))
        assertEquals(listOf(SetupStep.LAYOUTS), EventSetup.missingRequired(c, good.copy(layoutCount = 0)))
    }

    @Test fun oldEventsCountAsDoneWhenTheirFactsAreFine() {
        val old = EventConfig()
        assertEquals(10, EventSetup.doneCount(old, good))
        assertTrue(EventSetup.requiredDone(old, good))
        assertEquals(SetupStep.SUMMARY, EventSetup.resumeStep(old, good))
        // …but a missing fact still shows.
        assertEquals(listOf(SetupStep.LAYOUTS), EventSetup.missingRequired(old, good.copy(layoutCount = 0)))
    }

    // ---- readiness groups ----

    private val device = ReadinessInput(
        printerSetUp = true, printerConnected = true, lastTestPrintAt = 1, stripsLeft = 80, hasWifiAddress = true, downloadTestOk = true,
        cameraPermission = true, cameraCount = 1, freeBytes = Readiness.MIN_FREE_BYTES, batteryPercent = 90, charging = false,
        now = 1, zone = ZoneId.of("UTC"), spareRolls = 2, paperWarnAt = 15,
    )

    @Test fun eventGroupUsesTheGuideStatesAndOnlyRequiredItemsAreRed() {
        assertEquals(EventCheck.entries, Readiness.evaluateEvent(fresh, good).map { it.check })
        // A new event: required steps not confirmed yet are red, optional ones neutral, free event's QRIS fine.
        val s = Readiness.evaluateEvent(fresh, good).associate { it.check to it.state }
        assertEquals(CheckState.PROBLEM, s[EventCheck.NAME])
        assertEquals(CheckState.PROBLEM, s[EventCheck.LAYOUTS])
        assertEquals(CheckState.PROBLEM, s[EventCheck.PACKAGES])
        assertEquals(CheckState.OK, s[EventCheck.QRIS])
        assertEquals(CheckState.OPTIONAL, s[EventCheck.IDLE])
        assertEquals(CheckState.OPTIONAL, s[EventCheck.SURVEY])
        // Confirmed + skipped: skipped counts as done (green, not a problem).
        val done = EventSetup.skip(confirmAll(paid, SetupStep.NAME, SetupStep.LAYOUTS, SetupStep.PACKAGES, SetupStep.IDLE), SetupStep.SURVEY)
        val after = Readiness.evaluateEvent(done, good).associate { it.check to it.state }
        assertEquals(CheckState.OK, after[EventCheck.NAME])
        assertEquals(CheckState.OK, after[EventCheck.IDLE])
        assertEquals(CheckState.SKIPPED, after[EventCheck.SURVEY])
        assertEquals(CheckState.PROBLEM, after[EventCheck.QRIS]) // paid, payment step not done
        val withQris = EventSetup.confirm(done, SetupStep.PAYMENT)
        assertTrue(Readiness.evaluateEvent(withQris, good.copy(qrisValid = true)).none { it.state.isProblem })
        assertEquals(CheckState.PROBLEM, Readiness.evaluateEvent(withQris, good).first { it.check == EventCheck.QRIS }.state)
        // Optional items can never be red, whatever their state.
        for (c in listOf(fresh, done, withQris, EventConfig())) for (f in listOf(good, good.copy(name = "", layoutCount = 0))) {
            assertTrue(Readiness.evaluateEvent(c, f).filter { !it.check.required }.none { it.state.isProblem })
        }
    }

    @Test fun oneSharedCountForEveryView() {
        val deviceOk = Readiness.evaluate(device)
        assertTrue(deviceOk.all { it.ok })
        // Optional idle/survey untouched → nothing to fix, nothing blocks.
        val c = confirmAll(fresh, SetupStep.NAME, SetupStep.LAYOUTS, SetupStep.PACKAGES)
        val clean = Readiness.summary(deviceOk, Readiness.evaluateEvent(c, good))
        assertTrue(clean.isEmpty)
        assertEquals(0, clean.problems)
        assertEquals(13, clean.total) // 7 device + 6 event rows
        // Red required items: listed in order, counted with red device checks.
        val noPrinter = Readiness.evaluate(device.copy(printerConnected = false))
        val sum = Readiness.summary(noPrinter, Readiness.evaluateEvent(fresh, good.copy(name = "Snapsi x")))
        assertEquals(listOf(EventCheck.NAME, EventCheck.LAYOUTS, EventCheck.PACKAGES), sum.event)
        assertEquals(listOf(ReadyCheck.PRINTER), sum.device)
        assertEquals(4, sum.problems)
        assertEquals(13, sum.total)
    }

    @Test fun readinessProblemsMatchTheGuidesMissingSteps() {
        val configs = listOf(
            fresh, paid, EventConfig(), confirmAll(fresh, SetupStep.NAME, SetupStep.LAYOUTS),
            EventSetup.skip(confirmAll(paid, SetupStep.NAME, SetupStep.LAYOUTS, SetupStep.PACKAGES, SetupStep.PAYMENT), SetupStep.IDLE),
        )
        val facts = listOf(good, good.copy(qrisValid = true), good.copy(name = "", layoutCount = 0))
        for (c in configs) for (f in facts) {
            val red = Readiness.summary(emptyList(), Readiness.evaluateEvent(c, f)).event.map { it.step }
            assertEquals("$c / $f", EventSetup.missingRequired(c, f), red)
            // The guide summary's colour rule is the same function.
            for (s in EventSetup.STEPS) assertEquals(EventSetup.status(s, c, f) == StepStatus.MISSING, EventSetup.checkState(s, c, f) == CheckState.PROBLEM)
        }
    }

    @Test fun paperIsRedOnlyAtOrBelowTheWarningLevel() {
        fun paper(i: ReadinessInput) = Readiness.evaluate(i).first { it.check == ReadyCheck.PAPER }.ok
        assertTrue(paper(device))
        assertFalse(paper(device.copy(stripsLeft = 15)))
        assertTrue(paper(device.copy(stripsLeft = 16)))
        assertFalse(paper(device.copy(stripsLeft = 0, paperWarnAt = 0)))
        assertTrue(paper(device.copy(stripsLeft = 1, paperWarnAt = 0)))
        // Spare rolls never turn it red by themselves.
        assertTrue(paper(device.copy(spareRolls = 0)))
        assertTrue(paper(device.copy(spareRolls = 0, stripsLeft = 16)))
        // No spare roll is a soft warning only while the paper is low.
        assertTrue(Readiness.softWarnings(device.copy(spareRolls = 0)).isEmpty())
        assertEquals(listOf(SoftWarning.NO_SPARE_ROLL), Readiness.softWarnings(device.copy(spareRolls = 0, stripsLeft = 10, paperLow = true)))
        assertEquals(listOf(SoftWarning.SPARE_ROLLS_LOW), Readiness.softWarnings(device.copy(spareRolls = 1, stripsLeft = 10, paperLow = true)))
        assertTrue(Readiness.softWarnings(device.copy(spareRolls = 2, stripsLeft = 10, paperLow = true)).isEmpty())
    }

    // ---- copy from an earlier event ----

    @Test fun copyFromTakesTheSetupButNotDateLocationOrProgress() {
        val source = EventConfig(
            layouts = LayoutSelection(listOf("l1", "l2"), 1),
            texts = StripTexts(coupleNames = "Ayu & Bima", hashtag = "#ayubima"),
            flow = GuestFlowConfig(packages = listOf(PricePackage("p1", "1 strip", 20_000, 1)), review = true),
            payment = fresh.payment.copy(mode = PaymentMode.STATIC_QRIS, vouchersEnabled = true),
            idle = IdleConfig(mode = IdleMode.IMAGE, imageFile = "idleimage_1.jpg", imageFill = false),
            sound = SoundConfig(countdownVoice = false, musicFile = "music_1.mp3"),
            survey = SurveyConfig(enabled = true, questions = listOf(SurveyQuestion("q1", "Dari mana?"))),
            disclaimer = DisclaimerConfig(enabled = true, text = "Boleh dipakai"),
            date = "2026-12-12", location = "Gedung A",
            setup = SetupState(tracked = true, confirmed = listOf("name", "layouts"), skipped = listOf("idle")),
        )
        val target = fresh.copy(date = "2027-01-05", location = "")
        val c = EventSetup.copyFrom(target, source)
        assertEquals(source.layouts, c.layouts)
        assertEquals(source.texts, c.texts)
        assertEquals(source.flow, c.flow)
        assertEquals(source.payment, c.payment)
        assertEquals(source.idle, c.idle)
        assertEquals(source.sound, c.sound)
        assertEquals(source.survey, c.survey)
        assertEquals(source.disclaimer, c.disclaimer)
        assertEquals(source.capture, c.capture)
        assertEquals("2027-01-05", c.date)
        assertEquals("", c.location)
        assertEquals(SetupState(tracked = true), c.setup)
        assertEquals(SetupStep.NAME, EventSetup.resumeStep(c, good))
    }

    // ---- idle image setting ----

    @Test fun idleImageSettingRoundTrip() {
        val c = fresh.copy(idle = IdleConfig(mode = IdleMode.IMAGE, imageFile = "idleimage_99.png", imageFill = false), location = "Aula")
        val (back, fell) = EventConfig.decode(EventConfig.encode(c))
        assertFalse(fell)
        assertEquals(c, back)
        assertEquals(IdleMode.IMAGE, back.idle.mode)
        assertEquals("idleimage_99.png", back.idle.imageFile)
        assertFalse(back.idle.imageFill)
        assertTrue(EventConfig.encode(c).contains("\"mode\":\"image\""))
        // Logo mode round-trips; an old idle block without the image keys gets the defaults.
        assertEquals(IdleMode.LOGO, EventConfig.decode(EventConfig.encode(fresh.copy(idle = IdleConfig(mode = IdleMode.LOGO)))).first.idle.mode)
        val old = EventConfig.decode("""{"settingsVersion":1,"idle":{"videoFile":"idle_1.mp4","mode":"video"}}""").first.idle
        assertEquals(IdleConfig(videoFile = "idle_1.mp4"), old)
        assertNull(old.imageFile)
        assertTrue(old.imageFill)
    }
}
