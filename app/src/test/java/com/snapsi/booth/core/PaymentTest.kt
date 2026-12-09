package com.snapsi.booth.core

import com.snapsi.booth.core.csv.Csv
import com.snapsi.booth.core.qris.Qris
import com.snapsi.booth.core.qris.QrisResult
import com.snapsi.booth.core.qris.Tlv
import com.snapsi.booth.core.voucher.VoucherThrottle
import com.snapsi.booth.core.voucher.Vouchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Random

class QrisTest {
    /** A static merchant QRIS built from realistic fields (merchant account template 51 with the national id). */
    private val sample = Qris.build(
        listOf(
            Tlv("00", "01"),
            Tlv("01", "11"),
            Tlv("26", Tlv("00", "COM.GO-JEK.WWW").encode() + Tlv("01", "936009140000000000").encode() + Tlv("02", "G000000000").encode() + Tlv("03", "UMI").encode()),
            Tlv("51", Tlv("00", "ID.CO.QRIS.WWW").encode() + Tlv("02", "ID1020000000000").encode() + Tlv("03", "UMI").encode()),
            Tlv("52", "7221"),
            Tlv("53", "360"),
            Tlv("58", "ID"),
            Tlv("59", "SNAPSI PHOTOBOOTH"),
            Tlv("60", "JAKARTA SELATAN"),
            Tlv("61", "12345"),
            Tlv("62", Tlv("07", "A01").encode()),
        ),
    )

    @Test fun crcCheckValue() {
        // CRC-16/CCITT-FALSE check value.
        assertEquals(0x29B1, Qris.crc16("123456789"))
        assertEquals("29B1", Qris.crcHex("123456789"))
    }

    @Test fun parsesTlv() {
        val t = Qris.parse("000201010211")!!
        assertEquals(listOf(Tlv("00", "01"), Tlv("01", "11")), t)
        assertNull(Qris.parse("0002"))       // truncated value
        assertNull(Qris.parse("AB0201"))     // non-digit tag
    }

    @Test fun validSampleIsAccepted() {
        val r = Qris.validate(sample)
        assertTrue(r.toString(), r is QrisResult.Valid)
        val info = (r as QrisResult.Valid).info
        assertEquals("SNAPSI PHOTOBOOTH", info.merchantName)
        assertEquals("JAKARTA SELATAN", info.merchantCity)
        assertFalse(info.isDynamic)
        assertNull(info.amount)
        assertTrue(sample.endsWith(Qris.crcHex(sample.dropLast(4))))
        assertTrue(sample.contains("6304"))
    }

    @Test fun rejectsDamagedOrForeignCodes() {
        val flipped = sample.replace("SNAPSI", "SNAPSY")
        assertTrue((Qris.validate(flipped) as QrisResult.Invalid).reasons.any { "Checksum" in it })
        val noNational = Qris.build(listOf(Tlv("00", "01"), Tlv("26", Tlv("00", "COM.EXAMPLE").encode()), Tlv("53", "360"), Tlv("58", "ID"), Tlv("59", "X"), Tlv("60", "Y")))
        assertTrue((Qris.validate(noNational) as QrisResult.Invalid).reasons.any { "QRIS merchant" in it })
        assertTrue(Qris.validate("https://example.com") is QrisResult.Invalid)
        val usd = Qris.build(listOf(Tlv("00", "01"), Tlv("51", Tlv("00", Qris.NATIONAL_ID).encode()), Tlv("53", "840"), Tlv("58", "ID"), Tlv("59", "X"), Tlv("60", "Y")))
        assertTrue((Qris.validate(usd) as QrisResult.Invalid).reasons.any { "rupiah" in it })
    }

    @Test fun embedsAmount() {
        val withAmount = Qris.withAmount(sample, 25_000)
        val r = Qris.validate(withAmount) as QrisResult.Valid
        assertTrue(r.info.isDynamic)
        assertEquals(25_000L, r.info.amount)
        val tags = Qris.parse(withAmount)!!.map { it.tag }
        assertEquals(tags.dropLast(1).sorted(), tags.dropLast(1)) // ascending order kept
        assertEquals("63", tags.last())
        assertTrue(tags.indexOf("54") == tags.indexOf("53") + 1)
        // Replacing an amount keeps a single tag 54.
        val again = Qris.withAmount(withAmount, 30_000)
        assertEquals(1, Qris.parse(again)!!.count { it.tag == "54" })
        assertEquals(30_000L, (Qris.validate(again) as QrisResult.Valid).info.amount)
    }
}

class VouchersTest {
    @Test fun alphabetHasNoAmbiguousCharacters() {
        assertEquals(31, Vouchers.ALPHABET.length)
        assertEquals(31, Vouchers.ALPHABET.toSet().size)
        assertTrue(Vouchers.ALPHABET.none { it in "01OIL" })
    }

    @Test fun generatesUniqueCodes() {
        val codes = Vouchers.generate(500, random = Random(42))
        assertEquals(500, codes.toSet().size)
        codes.forEach { c -> assertEquals(8, c.length); assertTrue(c.all { it in Vouchers.ALPHABET }) }
        val more = Vouchers.generate(50, existing = codes.toSet(), random = Random(42))
        assertTrue(more.none { it in codes })
    }

    @Test fun displayAndNormalise() {
        assertEquals("ABCD-2345", Vouchers.display("ABCD2345"))
        assertEquals("ABCD2345", Vouchers.normalise(" abcd-2345 "))
        assertEquals("ABCD2345", Vouchers.normalise("ABCD 2345"))
        assertNull(Vouchers.normalise("ABCD-234"))     // too short
        assertNull(Vouchers.normalise("ABCD-2340"))    // 0 not in alphabet
        assertNull(Vouchers.normalise("OBCD-2345"))    // O not in alphabet
    }

    @Test fun redemptionRules() {
        val now = 1_000_000L
        val session = Vouchers.Voucher("AAAA2222", "ev", 1, 0, null)
        val prints = Vouchers.Voucher("BBBB3333", "ev", 2, 3, now + 1)
        assertEquals(Vouchers.Verdict.OK, Vouchers.check(session, "ev", Vouchers.Kind.SESSION, now))
        assertEquals(Vouchers.Verdict.NOT_FOUND, Vouchers.check(null, "ev", Vouchers.Kind.SESSION, now))
        assertEquals(Vouchers.Verdict.OTHER_EVENT, Vouchers.check(session, "other", Vouchers.Kind.SESSION, now))
        assertEquals(Vouchers.Verdict.USED_UP, Vouchers.check(session.copy(usesLeft = 0), "ev", Vouchers.Kind.SESSION, now))
        assertEquals(Vouchers.Verdict.WRONG_KIND, Vouchers.check(session, "ev", Vouchers.Kind.PRINTS, now))
        assertEquals(Vouchers.Verdict.OK, Vouchers.check(prints, "ev", Vouchers.Kind.PRINTS, now))
        assertEquals(Vouchers.Verdict.EXPIRED, Vouchers.check(prints, "ev", Vouchers.Kind.PRINTS, now + 2))
    }

    @Test fun throttleThreePerMinute() {
        val t = VoucherThrottle()
        assertFalse(t.isBlocked(0))
        t.onFailure(0); t.onFailure(1000)
        assertFalse(t.isBlocked(2000))
        t.onFailure(2000)
        assertTrue(t.isBlocked(2000))
        assertEquals(58_000, t.remainingMs(2000))
        assertTrue(t.isBlocked(59_999))
        assertFalse(t.isBlocked(60_000)) // first failure left the window
    }
}

class CsvTest {
    @Test fun bomHeaderAndCrlf() {
        val s = Csv.write(listOf("a", "b"), listOf(listOf("1", "2"), listOf(null, "x")))
        assertTrue(s.startsWith("﻿a,b\r\n"))
        assertEquals("﻿a,b\r\n1,2\r\n,x\r\n", s)
    }

    @Test fun escaping() {
        assertEquals("plain", Csv.escape("plain"))
        assertEquals("\"a,b\"", Csv.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", Csv.escape("say \"hi\""))
        assertEquals("\"line\nbreak\"", Csv.escape("line\nbreak"))
        assertEquals("\"'=SUM(A1)\"", Csv.escape("=SUM(A1)"))
        assertEquals("-5000", Csv.escape("-5000"))
    }

    @Test fun isoTimeWithOffset() {
        assertEquals("2023-11-15T05:13:20+07:00", Csv.time(1_700_000_000_000, ZoneId.of("Asia/Jakarta")))
        assertEquals("", Csv.time(null))
    }
}
