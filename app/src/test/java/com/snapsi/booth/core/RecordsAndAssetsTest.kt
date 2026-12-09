package com.snapsi.booth.core

import com.snapsi.booth.core.assets.AssetRules
import com.snapsi.booth.core.bundle.BundleAsset
import com.snapsi.booth.core.bundle.BundleEvent
import com.snapsi.booth.core.bundle.BundleManifest
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.records.DailySummary
import com.snapsi.booth.core.records.PaymentRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId

class DailySummaryTest {
    private val jkt = ZoneId.of("Asia/Jakarta")
    private fun ms(y: Int, m: Int, d: Int, h: Int) = LocalDate.of(y, m, d).atTime(h, 0).atZone(jkt).toInstant().toEpochMilli()

    @Test fun groupsByDayAndMode() {
        val rows = listOf(
            PaymentRow("staticQris", "session", 1, 25_000, "paid", false, ms(2026, 12, 8, 10), ms(2026, 12, 8, 10)),
            PaymentRow("staticQris", "session", 1, 25_000, "paid", false, ms(2026, 12, 8, 11), ms(2026, 12, 8, 11)),
            PaymentRow("staticQris", "extraPrint", 1, 10_000, "paid", false, ms(2026, 12, 8, 12), ms(2026, 12, 8, 12)),
            PaymentRow("voucher", "session", 1, 0, "paid", false, ms(2026, 12, 8, 13), ms(2026, 12, 8, 13)),
            PaymentRow("free", "session", 1, 0, "paid", false, ms(2026, 12, 8, 14), ms(2026, 12, 8, 14)),
            PaymentRow("staticQris", "session", 1, 25_000, "cancelled", false, ms(2026, 12, 8, 15), null),
            PaymentRow("staticQris", "session", 1, 25_000, "expired", false, ms(2026, 12, 8, 16), null),
            PaymentRow("staticQris", "session", 1, 25_000, "paid", true, ms(2026, 12, 9, 1), ms(2026, 12, 9, 1)),
        )
        val s = DailySummary.of(rows, jkt)
        assertEquals(2, s.size)
        assertEquals(LocalDate.of(2026, 12, 9), s[0].day) // newest first
        val d8 = s[1]
        assertEquals(4, d8.sessions)
        assertEquals(1, d8.extraPrints)
        assertEquals(3, d8.byMode["staticQris"]!!.count)
        assertEquals(60_000, d8.byMode["staticQris"]!!.idr)
        assertEquals(1, d8.byMode["voucher"]!!.count)
        assertEquals(1, d8.byMode["free"]!!.count)
        assertEquals(60_000, d8.totalIdr)
        assertEquals(2, d8.cancelledOrExpired)
        assertEquals(1, s[0].manualOverrides)
    }

    @Test fun dayUsesLocalTimeZone() {
        // 23:30 UTC on Dec 8 is Dec 9 in Jakarta.
        val t = LocalDate.of(2026, 12, 8).atTime(23, 30).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()
        val s = DailySummary.of(listOf(PaymentRow("free", "session", 1, 0, "paid", false, t, t)), jkt)
        assertEquals(LocalDate.of(2026, 12, 9), s.single().day)
    }
}

class AssetRulesTest {
    private fun bytes(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }

    @Test fun sniffsByContent() {
        assertEquals("jpg", AssetRules.sniff(bytes(0xFF, 0xD8, 0xFF, 0xE0)))
        assertEquals("png", AssetRules.sniff(bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A)))
        assertEquals("webp", AssetRules.sniff("RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.ISO_8859_1)))
        assertEquals("ttf", AssetRules.sniff(bytes(0, 1, 0, 0)))
        assertEquals("otf", AssetRules.sniff("OTTO".toByteArray()))
        assertNull(AssetRules.sniff("GIF89a".toByteArray()))
        assertNull(AssetRules.sniff(ByteArray(0)))
    }

    @Test fun limits() {
        val bg = AssetRules.Category.BACKGROUND
        assertEquals(AssetRules.Check.Ok, AssetRules.check(bg, "jpg", 1_000_000, 4000, 3000))
        assertTrue(AssetRules.check(bg, "ttf", 1000) is AssetRules.Check.WrongType)
        assertTrue(AssetRules.check(bg, null, 1000) is AssetRules.Check.WrongType)
        assertTrue(AssetRules.check(bg, "png", 21L * 1024 * 1024) is AssetRules.Check.TooLarge)
        assertTrue(AssetRules.check(bg, "png", 1000, 9000, 100) is AssetRules.Check.TooManyPixels)
        assertTrue(AssetRules.check(AssetRules.Category.OVERLAY, "jpg", 1000) is AssetRules.Check.WrongType) // overlays need alpha
        assertTrue(AssetRules.needsDownscale(5000, 100))
        assertTrue(!AssetRules.needsDownscale(4096, 4096))
    }

    @Test fun hashWhileCopying() {
        val data = "abc".toByteArray()
        val out = ByteArrayOutputStream()
        val (hash, n) = AssetRules.copyHashing(ByteArrayInputStream(data), out)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hash)
        assertEquals(3L, n)
        assertEquals("abc", out.toString())
        assertEquals(hash, AssetRules.sha256(ByteArrayInputStream(data)))
    }
}

class BundleManifestTest {
    private val sha = "a".repeat(64)
    private fun manifest() = BundleManifest(
        exportedAt = 1L, app = "Snapsi 0.1.0",
        event = BundleEvent("01HX", "Wedding", 1L, 2L, EventConfig.encode(EventConfig())),
        layoutIds = listOf("6d0b7c52-1f4e-4a8e-b0f5-2e9a7c3d1b44"),
        assets = listOf(BundleAsset("A1", sha, "jpg", "image/jpeg", 10, 100, 100, "bg.jpg", "background", "welcome.background")),
        includesRecords = true,
    )

    @Test fun roundTrip() {
        val (m, errors) = BundleManifest.decode(BundleManifest.encode(manifest()))
        assertTrue(errors.toString(), errors.isEmpty())
        assertNotNull(m)
        assertEquals("Wedding", m!!.event.name)
        assertEquals("assets/$sha.jpg", m.assets.single().path)
    }

    @Test fun rejectsBadBundles() {
        assertTrue(BundleManifest.decode("nope").second.isNotEmpty())
        val newer = BundleManifest.encode(manifest().copy(formatVersion = 2))
        assertTrue(BundleManifest.decode(newer).second.any { "newer" in it })
        val badAsset = BundleManifest.encode(manifest().copy(assets = listOf(manifest().assets[0].copy(sha256 = "../../etc"))))
        assertTrue(BundleManifest.decode(badAsset).second.any { "asset" in it })
        val badLayout = BundleManifest.encode(manifest().copy(layoutIds = listOf("../x")))
        assertTrue(BundleManifest.decode(badLayout).second.any { "layout" in it })
        val badConfig = BundleManifest.encode(manifest().copy(event = manifest().event.copy(configJson = "{}")))
        assertTrue(BundleManifest.decode(badConfig).second.any { "settings" in it })
        val wrongFormat = BundleManifest.encode(manifest().copy(format = "zip"))
        assertTrue(BundleManifest.decode(wrongFormat).second.isNotEmpty())
    }
}
