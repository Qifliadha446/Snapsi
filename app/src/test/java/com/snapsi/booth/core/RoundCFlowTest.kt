package com.snapsi.booth.core

import com.snapsi.booth.core.event.CaptureMode
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.GuestFlowConfig
import com.snapsi.booth.core.event.PaymentMode
import com.snapsi.booth.core.event.PricePackage
import com.snapsi.booth.core.event.ShotTrigger
import com.snapsi.booth.core.flow.GuestFlowRules
import com.snapsi.booth.core.payment.PaymentDisplay
import com.snapsi.booth.core.payment.PaymentRequest
import com.snapsi.booth.core.payment.StaticQrisProvider
import com.snapsi.booth.core.qris.Qris
import com.snapsi.booth.core.qris.QrisResult
import com.snapsi.booth.core.qris.Tlv
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round C1: guest flow rules, packages, shot trigger and the payment-provider interface. */
class RoundCFlowTest {
    private val paid = EventConfig().let { it.copy(payment = it.payment.copy(mode = PaymentMode.STATIC_QRIS)) }

    @Test fun defaultsMatchTheBrief() {
        val c = EventConfig()
        assertEquals(listOf("1 strip" to 15_000L, "2 strips" to 25_000L, "3 strips" to 35_000L), c.flow.packages.map { it.name to it.price })
        assertEquals(listOf(1, 2, 3), c.flow.packages.map { it.prints })
        assertEquals(ShotTrigger.TAP, c.capture.shotTrigger)
        assertFalse(c.flow.review)
        assertEquals(30, c.flow.qrScreenSec)
        assertEquals(60, c.flow.playAgainSec)
        assertFalse(c.flow.animationModes)
        assertFalse(c.disclaimer.enabled)
        assertFalse(c.survey.enabled)
        assertEquals(null, c.idle.videoFile)
    }

    @Test fun oldConfigWithoutFlowGetsDefaults() {
        val (c, fellBack) = EventConfig.decode("""{"settingsVersion":1,"modes":{"photo":true,"gif":true}}""")
        assertFalse(fellBack)
        assertEquals(3, c.flow.packages.size)
        // GIF stays hidden until staff turn on the extra modes.
        assertEquals(listOf(CaptureMode.PHOTO), c.enabledModes)
        val shown = c.copy(flow = c.flow.copy(animationModes = true))
        assertEquals(listOf(CaptureMode.PHOTO, CaptureMode.GIF), shown.enabledModes)
    }

    @Test fun packagesAreSanitised() {
        val many = (1..5).map { PricePackage("p$it", "P$it", -5, 99) }
        val s = GuestFlowConfig(packages = many, qrScreenSec = 1, playAgainSec = 9999).sanitised()
        assertEquals(GuestFlowConfig.MAX_PACKAGES, s.packages.size)
        assertTrue(s.packages.all { it.price == 0L && it.prints == PricePackage.MAX_PRINTS })
        assertEquals(10, s.qrScreenSec)
        assertEquals(600, s.playAgainSec)
        // Empty → one default package; duplicate or blank ids get unique ones.
        assertEquals(1, GuestFlowConfig(packages = emptyList()).sanitised().packages.size)
        val ids = GuestFlowConfig(packages = listOf(PricePackage("a"), PricePackage("a"), PricePackage(""))).sanitised().packages.map { it.id }
        assertEquals(3, ids.toSet().size)
        assertEquals("a", ids[0])
    }

    @Test fun packageLookupFallsBackToFirst() {
        val f = GuestFlowConfig()
        assertEquals("p2", f.packageOrDefault("p2").id)
        assertEquals("p1", f.packageOrDefault("gone").id)
        assertEquals("p1", f.packageOrDefault(null).id)
    }

    @Test fun packageStepOnlyWithAChoice() {
        assertTrue(GuestFlowRules.showPackageStep(EventConfig(), CaptureMode.PHOTO))
        val one = EventConfig().let { it.copy(flow = it.flow.copy(packages = it.flow.packages.take(1))) }
        assertFalse(GuestFlowRules.showPackageStep(one, CaptureMode.PHOTO))
        assertFalse(GuestFlowRules.showPackageStep(EventConfig(), CaptureMode.GIF))
    }

    @Test fun priceAndPaymentDecision() {
        val p2 = paid.flow.packages[1]
        assertEquals(25_000L, GuestFlowRules.price(paid, p2, CaptureMode.PHOTO))
        assertEquals(paid.payment.pricePerSession, GuestFlowRules.price(paid, null, CaptureMode.BOOMERANG))
        assertTrue(GuestFlowRules.paymentNeeded(paid, p2, CaptureMode.PHOTO))
        // Payment off, or a free package → no payment step.
        assertFalse(GuestFlowRules.paymentNeeded(EventConfig(), p2, CaptureMode.PHOTO))
        assertFalse(GuestFlowRules.paymentNeeded(paid, p2.copy(price = 0), CaptureMode.PHOTO))
        assertEquals(2, GuestFlowRules.prints(p2, CaptureMode.PHOTO))
        assertEquals(0, GuestFlowRules.prints(p2, CaptureMode.GIF))
    }

    @Test fun automaticPrintsFollowThePackage() {
        assertEquals(3, GuestFlowRules.autoPrintCopies(3, printEnabled = true, automatic = false, printerReady = true, alreadyQueued = false))
        assertEquals(0, GuestFlowRules.autoPrintCopies(3, printEnabled = true, automatic = false, printerReady = true, alreadyQueued = true))
        assertEquals(0, GuestFlowRules.autoPrintCopies(3, printEnabled = false, automatic = true, printerReady = true, alreadyQueued = false))
        assertEquals(0, GuestFlowRules.autoPrintCopies(3, printEnabled = true, automatic = true, printerReady = false, alreadyQueued = false))
        // No package (old sessions): the classic automatic print = one copy.
        assertEquals(1, GuestFlowRules.autoPrintCopies(0, printEnabled = true, automatic = true, printerReady = true, alreadyQueued = false))
        assertEquals(0, GuestFlowRules.autoPrintCopies(0, printEnabled = true, automatic = false, printerReady = true, alreadyQueued = false))
        // The guest copy limit never blocks what the package paid for.
        assertEquals(3, GuestFlowRules.copyAllowance(1, 3, 0))
        assertEquals(5, GuestFlowRules.copyAllowance(4, 3, 1))
    }

    @Test fun staticQrisProvider() = runBlocking {
        val qris = Qris.build(
            listOf(
                Tlv("00", "01"), Tlv("01", "11"),
                Tlv("51", Tlv("00", "ID.CO.QRIS.WWW").encode() + Tlv("02", "ID1020000000000").encode()),
                Tlv("52", "7221"), Tlv("53", "360"), Tlv("58", "ID"), Tlv("59", "SNAPSI"), Tlv("60", "JAKARTA"),
            ),
        )
        val req = PaymentRequest("01ORDER", 25_000, "2 strips")
        assertEquals(PaymentDisplay.NotConfigured, StaticQrisProvider({ null }, false).start(req))
        assertEquals(PaymentDisplay.NotConfigured, StaticQrisProvider({ "not a qris" }, false).start(req))
        val plain = StaticQrisProvider({ qris }, false)
        assertTrue(plain.needsStaffConfirm)
        assertEquals(StaticQrisProvider.ID, plain.id)
        assertEquals(PaymentDisplay.Qr(qris, "SNAPSI"), plain.start(req))
        val embedded = StaticQrisProvider({ qris }, true).start(req) as PaymentDisplay.Qr
        val info = (Qris.validate(embedded.payload) as QrisResult.Valid).info
        assertEquals(25_000L, info.amount)
    }
}
