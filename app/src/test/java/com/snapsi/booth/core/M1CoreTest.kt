package com.snapsi.booth.core

import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.PaymentMode
import com.snapsi.booth.core.id.SessionId
import com.snapsi.booth.core.id.Tokens
import com.snapsi.booth.core.id.Ulid
import com.snapsi.booth.core.money.Idr
import com.snapsi.booth.core.pin.PinAttemptPolicy
import com.snapsi.booth.core.pin.PinHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {
    @Test fun hashVerifiesOnlyTheSamePin() {
        val h = PinHasher.hash("1234")
        assertTrue(PinHasher.verify("1234", h))
        assertFalse(PinHasher.verify("1235", h))
        assertFalse(PinHasher.verify("", h))
    }

    @Test fun saltMakesHashesDiffer() {
        val a = PinHasher.hash("1234")
        val b = PinHasher.hash("1234")
        assertNotEquals(a.hashB64, b.hashB64)
        assertNotEquals(a.saltB64, b.saltB64)
    }

    @Test fun encodeDecodeRoundTrip() {
        val h = PinHasher.hash("987654", iterations = 1000)
        val d = PinHasher.Hashed.decode(h.encode())!!
        assertEquals(h, d)
        assertTrue(PinHasher.verify("987654", d))
    }

    @Test fun decodeRejectsGarbage() {
        assertEquals(null, PinHasher.Hashed.decode(null))
        assertEquals(null, PinHasher.Hashed.decode("abc"))
        assertEquals(null, PinHasher.Hashed.decode("x:y:z"))
        assertFalse(PinHasher.verify("1234", PinHasher.Hashed("!!", "!!", 10)))
    }

    @Test fun pinRules() {
        assertTrue(PinHasher.isValidPin("1234"))
        assertTrue(PinHasher.isValidPin("12345678"))
        assertFalse(PinHasher.isValidPin("123"))
        assertFalse(PinHasher.isValidPin("123456789"))
        assertFalse(PinHasher.isValidPin("12a4"))
    }

    @Test fun recoveryCodeShapeAndNormalising() {
        val c = PinHasher.newRecoveryCode()
        assertEquals(8, c.length)
        assertTrue(c.none { it in "01ILO" })
        assertEquals("ABCD2345", PinHasher.normaliseRecoveryCode("abcd-2345 "))
    }
}

class PinAttemptPolicyTest {
    @Test fun warnsFromFourthAndBlocksOnFifth() {
        var s = PinAttemptPolicy.State()
        repeat(3) { s = PinAttemptPolicy.onFailure(s, 0) }
        assertFalse(PinAttemptPolicy.shouldWarn(s))
        s = PinAttemptPolicy.onFailure(s, 0)
        assertTrue(PinAttemptPolicy.shouldWarn(s))
        assertFalse(PinAttemptPolicy.isBlocked(s, 0))
        s = PinAttemptPolicy.onFailure(s, 1000)
        assertTrue(PinAttemptPolicy.isBlocked(s, 1000))
        assertEquals(30_000, PinAttemptPolicy.remainingBlockMs(s, 1000))
        assertFalse(PinAttemptPolicy.isBlocked(s, 31_000))
    }

    @Test fun blockDoublesAndCaps() {
        assertEquals(30_000, PinAttemptPolicy.blockDuration(0))
        assertEquals(60_000, PinAttemptPolicy.blockDuration(1))
        assertEquals(120_000, PinAttemptPolicy.blockDuration(2))
        assertEquals(240_000, PinAttemptPolicy.blockDuration(3))
        assertEquals(300_000, PinAttemptPolicy.blockDuration(4))
        assertEquals(300_000, PinAttemptPolicy.blockDuration(20))
    }

    @Test fun secondBlockIsLonger() {
        var s = PinAttemptPolicy.State()
        repeat(5) { s = PinAttemptPolicy.onFailure(s, 0) }
        repeat(5) { s = PinAttemptPolicy.onFailure(s, 100_000) }
        assertEquals(60_000, PinAttemptPolicy.remainingBlockMs(s, 100_000))
        assertEquals(PinAttemptPolicy.State(), PinAttemptPolicy.onSuccess())
    }
}

class IdsTest {
    @Test fun ulidIsSortableAndMonotonic() {
        val ids = List(1000) { Ulid.next(1_700_000_000_000) }
        assertEquals(ids.sorted(), ids)
        assertEquals(ids.size, ids.toSet().size)
        ids.forEach { assertEquals(26, it.length) }
        assertEquals(1_700_000_000_000, Ulid.timeOf(ids[0]))
        val later = Ulid.next(1_700_000_000_500)
        assertTrue(later > ids.last())
    }

    @Test fun ulidKnownEncoding() {
        assertEquals("00000000000000000000000000", Ulid.encode(0, ByteArray(10)))
        assertEquals("7ZZZZZZZZZZZZZZZZZZZZZZZZZ", Ulid.encode(0xFFFFFFFFFFFFL, ByteArray(10) { -1 }).replaceFirst("7ZZZZZZZZZ", "7ZZZZZZZZZ"))
    }

    @Test fun sessionIdShape() {
        repeat(100) { assertTrue(SessionId.isValid(SessionId.next())) }
        assertFalse(SessionId.isValid("ABCDEFGHIJ"))
    }

    @Test fun tokensAreWellFormedAndUnique() {
        val t = List(200) { Tokens.next() }
        t.forEach { assertTrue(Tokens.isWellFormed(it)) }
        assertEquals(200, t.toSet().size)
    }
}

class IdrTest {
    @Test fun formatsWithDots() {
        assertEquals("Rp 0", Idr.format(0))
        assertEquals("Rp 1.000", Idr.format(1000))
        assertEquals("Rp 25.000", Idr.format(25_000))
        assertEquals("Rp 1.250.000", Idr.format(1_250_000))
        assertEquals("Rp 999", Idr.format(999))
        assertEquals("-Rp 5.000", Idr.format(-5000))
    }

    @Test fun parses() {
        assertEquals(25_000L, Idr.parse("Rp 25.000"))
        assertEquals(25_000L, Idr.parse("25,000"))
        assertEquals(null, Idr.parse("abc"))
    }
}

class EventConfigTest {
    @Test fun defaultsAreUsable() {
        val c = EventConfig.newEventDefaults()
        assertTrue(c.modes.photo)
        assertFalse(c.modes.gif)
        assertTrue(c.sharing.offlineQr)
        assertEquals(21, c.sharing.timeoutSec)
        assertEquals(5, c.capture.firstDelaySec)
        assertEquals(5, c.capture.betweenDelaySec)
        assertEquals(2, c.capture.displaySec)
        assertEquals(PaymentMode.OFF, c.payment.mode)
        assertEquals(25_000, c.payment.pricePerSession)
    }

    @Test fun roundTrip() {
        val c = EventConfig().copy(payment = EventConfig().payment.copy(mode = PaymentMode.STATIC_QRIS, pricePerSession = 30_000))
        val (back, fell) = EventConfig.decode(EventConfig.encode(c))
        assertFalse(fell)
        assertEquals(c, back)
    }

    @Test fun missingGroupsUseDefaultsAndUnknownKeysAreIgnored() {
        val (c, fell) = EventConfig.decode("""{"settingsVersion":1,"future":{"x":1},"capture":{"firstDelaySec":3}}""")
        assertFalse(fell)
        assertEquals(3, c.capture.firstDelaySec)
        assertEquals(5, c.capture.betweenDelaySec)
        assertTrue(c.modes.photo)
    }

    @Test fun newerOrBrokenVersionFallsBack() {
        assertTrue(EventConfig.decode("""{"settingsVersion":99}""").second)
        assertTrue(EventConfig.decode("not json").second)
        assertTrue(EventConfig.decode(null).second)
        assertTrue(EventConfig.decode("""{"modes":{}}""").second) // version 0 = unknown
    }

    @Test fun unknownEnumValueCoercesToDefault() {
        val (c, _) = EventConfig.decode("""{"settingsVersion":1,"payment":{"mode":"bitcoin"}}""")
        assertEquals(PaymentMode.OFF, c.payment.mode)
    }

    @Test fun sanitiseClamps() {
        val c = EventConfig().copy(
            capture = EventConfig().capture.copy(firstDelaySec = 99),
            payment = EventConfig().payment.copy(pricePerSession = 10, timeoutSec = 5, quickConfirmSec = 500),
        ).sanitised()
        assertEquals(30, c.capture.firstDelaySec)
        assertEquals(1_000, c.payment.pricePerSession)
        assertEquals(60, c.payment.timeoutSec)
        assertEquals(120, c.payment.quickConfirmSec)
    }
}
