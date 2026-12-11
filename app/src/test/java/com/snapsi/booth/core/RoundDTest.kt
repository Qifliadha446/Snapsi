package com.snapsi.booth.core

import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.StripTexts
import com.snapsi.booth.core.event.withTexts
import com.snapsi.booth.core.layout.BuiltInLayouts
import com.snapsi.booth.core.layout.CompositeContext
import com.snapsi.booth.core.layout.FieldText
import com.snapsi.booth.core.layout.Layer
import com.snapsi.booth.core.layout.LayoutParser
import com.snapsi.booth.core.event.SoundConfig
import com.snapsi.booth.core.event.VoiceLanguage
import com.snapsi.booth.core.print.PaperRoll
import com.snapsi.booth.core.report.EventReports
import com.snapsi.booth.core.report.ReportLine
import com.snapsi.booth.core.report.ReportPayment
import com.snapsi.booth.core.report.ReportPrint
import com.snapsi.booth.core.report.ReportSession
import java.time.LocalDate
import java.time.ZoneId
import com.snapsi.booth.core.sound.CountdownVoice
import com.snapsi.booth.core.sound.ShutterClick
import kotlinx.serialization.json.Json
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round D: paper roll (D1), strip texts (D2), sounds (D3), event report (D4). Later parts add their tests below. */
class RoundDTest {
    @Test fun paperPerPrint() {
        // 1,960 rows at 8 dots/mm = 245 mm; + 15 mm feed; two copies.
        assertEquals(245, PaperRoll.stripMm(1960))
        assertEquals(246, PaperRoll.stripMm(1961))
        assertEquals(0, PaperRoll.stripMm(0))
        assertEquals(520, PaperRoll.printMm(1960, 2, 15))
        assertEquals(0, PaperRoll.printMm(1960, 0, 15))
    }

    @Test fun stripsLeftAndWarning() {
        // A fresh 30 m roll with 245 + 15 mm per strip → 115 strips.
        assertEquals(115, PaperRoll.stripsLeft(30, 0, 245, 15))
        // Nothing printed yet → the built-in strip length is assumed.
        assertEquals(115, PaperRoll.stripsLeft(30, 0, 0, 15))
        // Shorter strips fit more.
        assertEquals(30_000 / (130 + 15), PaperRoll.stripsLeft(30, 0, 130, 15))
        val used = 30_000L - 14 * 260
        assertEquals(14, PaperRoll.stripsLeft(30, used, 245, 15))
        assertTrue(PaperRoll.isLow(14))
        // 1.1.0 (D165): "at or below" the warning level.
        assertTrue(PaperRoll.isLow(15))
        assertFalse(PaperRoll.isLow(16))
        // Used more than the roll → 0 left, never negative.
        assertEquals(0, PaperRoll.stripsLeft(30, 40_000, 245, 15))
        assertEquals(1f, PaperRoll.usedFraction(30, 40_000))
        assertEquals(0.5f, PaperRoll.usedFraction(30, 15_000))
    }

    // ---- D2 strip texts ----

    private val utc = TimeZone.getTimeZone("UTC")
    // 2026-12-09 14:30 UTC
    private val at = 1_796_826_600_000L
    private fun ctx() = CompositeContext("Rina's Wedding", "s1", "p.jpg", at, timeZone = utc, locale = Locale.US)
    private val strip by lazy { LayoutParser.parse(BuiltInLayouts.THERMAL_STRIP).layout!! }
    private fun field(id: String) = strip.layers.filterIsInstance<Layer.Field>().first { it.common.id == id }

    @Test fun stripFieldsUseEventTexts() {
        val texts = StripTexts(coupleNames = "  Rina & Dimas ", eventTitle = "The Wedding", hashtag = "Rina Dimas", customText = "Thank you!")
        val c = ctx().withTexts(texts)
        assertEquals("Rina & Dimas", FieldText.value(field("couple"), c))
        assertEquals("#RinaDimas", FieldText.value(field("hashtag"), c))
        assertEquals("Thank you!", FieldText.value(field("custom"), c))
        assertEquals("The Wedding", FieldText.value(field("title"), c))
        // Empty texts print nothing; an empty title keeps the event name.
        val none = ctx().withTexts(StripTexts())
        assertEquals("", FieldText.display(field("couple"), none))
        assertEquals("", FieldText.display(field("hashtag"), none))
        assertEquals("Rina's Wedding", FieldText.value(field("title"), none))
    }

    @Test fun hashtagNormalising() {
        assertEquals("#abc", FieldText.hashtag("abc"))
        assertEquals("#abc", FieldText.hashtag(" #abc "))
        assertEquals("#ab", FieldText.hashtag("a b"))
        assertEquals(null, FieldText.hashtag(" # "))
        assertEquals(null, FieldText.hashtag(""))
    }

    @Test fun dateFormatOverride() {
        // The layout's own format when the event has none…
        assertEquals("09/12/2026 14:30", FieldText.value(field("date"), ctx().withTexts(StripTexts())))
        // …the event's format otherwise.
        assertEquals("9 December 2026", FieldText.value(field("date"), ctx().withTexts(StripTexts(dateFormat = "d MMMM yyyy"))))
        // A broken pattern never crashes the render.
        FieldText.value(field("date"), ctx().withTexts(StripTexts(dateFormat = "qqq")))
    }

    @Test fun placeholdersInTextLayers() {
        val c = ctx().withTexts(StripTexts(coupleNames = "A & B", hashtag = "ab", customText = "hi", dateFormat = "yyyy"))
        assertEquals("A & B · #ab · hi · Rina's Wedding · 2026", FieldText.expand("{couple} · {hashtag} · {custom} · {event} · {date}", c))
        assertEquals("Scan to download {unknown}", FieldText.expand("Scan to download {unknown}", c))
        assertEquals("plain", FieldText.expand("plain", c))
    }

    @Test fun oldConfigHasEmptyTexts() {
        val json = Json { ignoreUnknownKeys = true }
        val cfg = json.decodeFromString(EventConfig.serializer(), "{}")
        assertEquals(StripTexts(), cfg.texts)
        assertTrue(LayoutParser.parse(BuiltInLayouts.THERMAL_STRIP).ok)
    }

    // ---- D3 sounds ----

    @Test fun countdownCues() {
        assertEquals(mapOf(4 to "Siap?", 3 to "Tiga", 2 to "Dua", 1 to "Satu!"), CountdownVoice.cues(VoiceLanguage.ID, 5))
        assertEquals(mapOf(3 to "Three", 2 to "Two", 1 to "One!"), CountdownVoice.cues(VoiceLanguage.EN, 3))
        assertEquals(mapOf(1 to "Satu!"), CountdownVoice.cues(VoiceLanguage.ID, 1))
        assertTrue(CountdownVoice.cues(VoiceLanguage.ID, 0).isEmpty())
        assertEquals(4, CountdownVoice.fileStartSecondsLeft(10))
        assertEquals(2, CountdownVoice.fileStartSecondsLeft(2))
    }

    @Test fun volumeAndDefaults() {
        assertEquals(0f, CountdownVoice.gain(0))
        assertEquals(1f, CountdownVoice.gain(100))
        assertEquals(0.25f, CountdownVoice.gain(50))
        assertEquals(1f, CountdownVoice.gain(300))
        val d = SoundConfig()
        assertTrue(d.enabled && d.countdownVoice && d.idleMusic)
        assertEquals(VoiceLanguage.ID, d.voiceLanguage)
        assertEquals(null, d.musicFile)
        assertEquals(100, SoundConfig(volume = 500, musicVolume = -3).sanitised().volume)
        assertEquals(0, SoundConfig(musicVolume = -3).sanitised().musicVolume)
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val cfg = json.decodeFromString(EventConfig.serializer(), """{"sound":{"voiceLanguage":"en","enabled":false}}""")
        assertEquals(VoiceLanguage.EN, cfg.sound.voiceLanguage)
        assertFalse(cfg.sound.enabled)
    }

    @Test fun shutterClickIsShortAndNotClipped() {
        val pcm = ShutterClick.pcm()
        assertEquals(ShutterClick.SAMPLE_RATE * 120 / 1000, pcm.size)
        assertTrue(pcm.any { it > 3000 })
        assertTrue(pcm.all { it in -32767..32767 })
        // Fades out by the end.
        assertTrue(pcm.takeLast(200).all { kotlin.math.abs(it.toInt()) < 3000 })
        assertTrue(pcm.contentEquals(ShutterClick.pcm()))
    }

    // ---- D4 event report ----

    private val jakarta = ZoneId.of("Asia/Jakarta")
    private fun ms(d: String, h: Int) = LocalDate.parse(d).atTime(h, 0).atZone(jakarta).toInstant().toEpochMilli()
    private val sessions = listOf(
        ReportSession(ms("2026-12-05", 10), "completed", "photo", "1 strip", 1),
        ReportSession(ms("2026-12-05", 11), "completed", "photo", "2 strips", 2),
        ReportSession(ms("2026-12-05", 12), "cancelled", "photo", "1 strip", 1),
        ReportSession(ms("2026-12-06", 23), "completed", "gif", null, 0),
    )
    private fun pay(d: String, h: Int, mode: String, amount: Long, status: String = "paid", pkg: String? = "1 strip", item: String = "session", code: String? = null) =
        ReportPayment(ms(d, h), ms(d, h), mode, item, amount, 1, status, code, pkg)
    private val payments = listOf(
        pay("2026-12-05", 10, "staticQris", 15_000),
        pay("2026-12-05", 11, "staticQris", 25_000, pkg = "2 strips"),
        pay("2026-12-05", 12, "voucher", 0, code = "ABC"),
        pay("2026-12-05", 13, "voucher", 0, code = "ABC"),
        pay("2026-12-05", 14, "staticQris", 15_000, status = "refunded"),
        pay("2026-12-05", 15, "staticQris", 15_000, status = "pending"),
        pay("2026-12-06", 23, "staticQris", 5_000, pkg = null, item = "extraPrint"),
    )
    private val prints = listOf(ReportPrint(ms("2026-12-05", 10), 1, 260), ReportPrint(ms("2026-12-05", 11), 2, 520), ReportPrint(ms("2026-12-06", 23), 1, 260))

    @Test fun reportAllDays() {
        val r = EventReports.build("Wedding", sessions, payments, prints, null, jakarta)
        assertEquals(3, r.sessionsCompleted)
        assertEquals(1, r.sessionsCancelled)
        assertEquals(listOf(ReportLine("photo", 2, 0), ReportLine("gif", 1, 0)), r.sessionsByMode)
        assertEquals(45_000L, r.revenue) // pending and refunded are not revenue
        assertEquals(ReportLine("refunds", 1, 15_000), r.refunds)
        assertEquals(
            listOf(ReportLine("2 strips", 1, 25_000), ReportLine("1 strip", 3, 15_000), ReportLine(EventReports.PACKAGE_EXTRA_PRINTS, 1, 5_000)),
            r.revenueByPackage,
        )
        assertEquals(listOf(ReportLine(EventReports.TYPE_QRIS, 3, 45_000), ReportLine(EventReports.TYPE_VOUCHER, 2, 0)), r.revenueByPaymentType)
        assertEquals(4, r.stripsPrinted)
        assertEquals(1040L, r.paperMm)
        assertEquals(2, r.vouchersUsed)
        assertEquals(1, r.voucherCodes)
    }

    @Test fun reportPerDayUsesLocalDates() {
        assertEquals(listOf(LocalDate.parse("2026-12-06"), LocalDate.parse("2026-12-05")), EventReports.days(sessions, payments, prints, jakarta))
        // 23:00 in Jakarta is still the 6th even though it is 16:00 UTC.
        val d6 = EventReports.build("Wedding", sessions, payments, prints, LocalDate.parse("2026-12-06"), jakarta)
        assertEquals(1, d6.sessionsCompleted)
        assertEquals(5_000L, d6.revenue)
        assertEquals(1, d6.stripsPrinted)
        assertEquals(0, d6.vouchersUsed)
        val empty = EventReports.build("Wedding", sessions, payments, prints, LocalDate.parse("2026-01-01"), jakarta)
        assertEquals(0L, empty.revenue)
        assertEquals(null, empty.firstAt)
    }

    @Test fun reportCsv() {
        val csv = EventReports.csv(EventReports.build("Wedding, Rina", sessions, payments, prints, null, jakarta))
        val nl = "\r\n"
        assertTrue(csv.startsWith("\uFEFFsection,item,count,amount_idr,amount" + nl))
        assertTrue(csv.contains("event,\"Wedding, Rina\",,," + nl))
        assertTrue(csv.contains("revenue,total,5,45000,Rp 45.000" + nl))
        assertTrue(csv.contains("revenue by package,2 strips,1,25000,Rp 25.000" + nl))
        assertTrue(csv.contains("printing,strips printed,4,," + nl))
        assertTrue(csv.contains("vouchers,used,2,," + nl))
    }
}
