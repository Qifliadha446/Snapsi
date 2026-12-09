package com.snapsi.booth.core

import com.snapsi.booth.core.anim.AnimationPlan
import com.snapsi.booth.core.anim.GifEncoder
import com.snapsi.booth.core.anim.GifPalette
import com.snapsi.booth.core.anim.Lzw
import com.snapsi.booth.core.anim.PaletteMapper
import com.snapsi.booth.core.anim.Yuv
import com.snapsi.booth.core.display.DisplayItem
import com.snapsi.booth.core.display.DisplayRules
import com.snapsi.booth.core.event.CaptureMode
import com.snapsi.booth.core.event.DisclaimerConfig
import com.snapsi.booth.core.event.DisplayConfig
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.QuestionType
import com.snapsi.booth.core.event.SurveyConfig
import com.snapsi.booth.core.event.SurveyQuestion
import com.snapsi.booth.core.event.TriggerConfig
import com.snapsi.booth.core.survey.AnswerRow
import com.snapsi.booth.core.survey.SurveyRules
import com.snapsi.booth.core.trigger.MotionDetector
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.random.Random

/** Minimal GIF reader for the encoder round trip: global palette, delays, frames as palette indices. */
private class GifReader(private val b: ByteArray) {
    var pos = 0
    var width = 0
    var height = 0
    val palette = IntArray(256)
    val frames = mutableListOf<ByteArray>()
    val delays = mutableListOf<Int>()
    var loop: Int? = null

    private fun u8() = b[pos++].toInt() and 0xFF
    private fun u16() = u8() or (u8() shl 8)

    fun read(): GifReader {
        assertEquals("GIF89a", String(b, 0, 6, Charsets.US_ASCII)); pos = 6
        width = u16(); height = u16()
        val flags = u8(); u8(); u8()
        assertTrue(flags and 0x80 != 0)
        val n = 1 shl ((flags and 7) + 1)
        for (i in 0 until n) palette[i] = (u8() shl 16) or (u8() shl 8) or u8()
        while (true) {
            when (u8()) {
                0x21 -> {
                    val label = u8()
                    val first = subBlocks()
                    if (label == 0xF9) delays += (first[1].toInt() and 0xFF) or ((first[2].toInt() and 0xFF) shl 8)
                    if (label == 0xFF && String(first, 0, 11, Charsets.US_ASCII) == "NETSCAPE2.0") loop = (first[12].toInt() and 0xFF) or ((first[13].toInt() and 0xFF) shl 8)
                }
                0x2C -> {
                    u16(); u16(); val w = u16(); val h = u16(); u8()
                    val min = u8()
                    frames += decodeLzw(subBlocks(), min, w * h)
                }
                0x3B -> return this
                else -> error("bad block at $pos")
            }
        }
    }

    fun subBlocks(): ByteArray {
        val out = ByteArrayOutputStream()
        while (true) {
            val n = u8()
            if (n == 0) return out.toByteArray()
            out.write(b, pos, n); pos += n
        }
    }

    fun decodeLzw(data: ByteArray, min: Int, count: Int): ByteArray {
        val clear = 1 shl min
        val eoi = clear + 1
        var size = min + 1
        val dict = ArrayList<ByteArray>()
        fun reset() { dict.clear(); for (i in 0 until clear) dict += byteArrayOf(i.toByte()); dict += ByteArray(0); dict += ByteArray(0); size = min + 1 }
        reset()
        val out = ByteArrayOutputStream()
        var bit = 0
        var prev: ByteArray? = null
        fun next(): Int {
            var v = 0
            for (i in 0 until size) {
                val byte = data[(bit + i) / 8].toInt() and 0xFF
                if ((byte shr ((bit + i) % 8)) and 1 == 1) v = v or (1 shl i)
            }
            bit += size
            return v
        }
        while (true) {
            val code = next()
            if (code == clear) { reset(); prev = null; continue }
            if (code == eoi) break
            val entry = when {
                code < dict.size -> dict[code]
                code == dict.size && prev != null -> prev + prev[0]
                else -> error("bad code $code (dict ${dict.size})")
            }
            out.write(entry)
            if (prev != null && dict.size < 4096) dict += prev + entry[0]
            if (dict.size == (1 shl size) && size < 12) size++
            prev = entry
        }
        val r = out.toByteArray()
        assertEquals(count, r.size)
        return r
    }
}

class GifEncoderTest {
    private fun roundTrip(indices: ByteArray) {
        val out = ByteArrayOutputStream()
        Lzw.encode(indices, 8, out)
        val reader = GifReader(out.toByteArray())
        assertArrayEquals(indices, reader.decodeLzw(reader.subBlocks(), 8, indices.size))
        assertEquals(out.size(), reader.pos) // terminator consumed, nothing left over
    }

    @Test fun lzwRoundTripsRandomAndRepetitiveData() {
        val rnd = Random(7)
        roundTrip(ByteArray(1) { 5 })
        roundTrip(ByteArray(5000) { 3 })                       // long runs: codes grow fast
        roundTrip(ByteArray(20000) { rnd.nextInt(256).toByte() }) // table fills: clear codes
        roundTrip(ByteArray(30000) { (rnd.nextInt(4) * 60).toByte() })
    }

    @Test fun animatedGifHasFramesDelaysAndLoop() {
        val w = 32; val h = 24
        val colors = intArrayOf(0xFF0000, 0x00FF00, 0x0000FF, 0xFFFFFF)
        val frames = colors.map { c -> IntArray(w * h) { 0xFF000000.toInt() or c } }
        val palette = GifPalette.build(frames.flatMap { it.toList() }.toIntArray())
        val out = ByteArrayOutputStream()
        val enc = GifEncoder(out, w, h, palette)
        frames.forEach { enc.addFrame(it, 50) }
        enc.finish()
        val r = GifReader(out.toByteArray()).read()
        assertEquals(w, r.width); assertEquals(h, r.height)
        assertEquals(4, r.frames.size)
        assertEquals(listOf(50, 50, 50, 50), r.delays)
        assertEquals(0, r.loop)
        // Each frame decodes to one palette colour close to the source colour.
        r.frames.forEachIndexed { i, f ->
            val p = r.palette[f[0].toInt() and 0xFF]
            assertTrue(f.all { it == f[0] })
            for (sh in intArrayOf(16, 8, 0)) assertTrue(Math.abs(((p shr sh) and 0xFF) - ((colors[i] shr sh) and 0xFF)) <= 8)
        }
    }

    @Test fun paletteCapsAt256AndMapsToNearest() {
        val rnd = Random(3)
        val samples = IntArray(50_000) { rnd.nextInt(0x1000000) }
        val pal = GifPalette.build(samples)
        assertTrue(pal.size in 200..256)
        val m = PaletteMapper(intArrayOf(0x000000, 0xFFFFFF, 0xFF0000))
        assertEquals(0, m.index(0x101010))
        assertEquals(1, m.index(0xF0F0F0))
        assertEquals(2, m.index(0xE01010))
    }

    @Test fun singleColourPaletteStillEncodes() {
        val pal = GifPalette.build(IntArray(100) { 0x123456 })
        assertEquals(1, pal.size)
        val out = ByteArrayOutputStream()
        GifEncoder(out, 4, 4, pal).apply { addFrame(IntArray(16) { 0x123456 }, 10); finish() }
        assertEquals(1, GifReader(out.toByteArray()).read().frames.size)
    }
}

class AnimationPlanTest {
    @Test fun boomerangPingPongsWithoutRepeatingEnds() {
        assertEquals(listOf(0, 1, 2, 3, 2, 1), AnimationPlan.boomerangOrder(4))
        assertEquals(listOf(0, 1), AnimationPlan.boomerangOrder(2))
        assertEquals(listOf(0), AnimationPlan.boomerangOrder(1))
        assertEquals(emptyList<Int>(), AnimationPlan.boomerangOrder(0))
    }

    @Test fun mp4FramesHoldAndLoop() {
        // GIF mode: 4 stills × 0.5 s at 15 fps = 8 frames each (7.5 rounded), 3 loops.
        val f = AnimationPlan.mp4Frames(listOf(0, 1, 2, 3), 500, fps = 15, loops = 3)
        assertEquals(4 * 8 * 3, f.size)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0, 0, 1), f.take(9))
        // Boomerang: one output frame per input frame.
        assertEquals(listOf(0, 1, 2, 1), AnimationPlan.mp4Frames(listOf(0, 1, 2, 1), 66, fps = 15, loops = 1))
        assertEquals(1_000_000L, AnimationPlan.ptsUs(15, 15))
    }

    @Test fun gifDelays() {
        assertEquals(50, AnimationPlan.gifDelayCs(false))
        assertEquals(7, AnimationPlan.gifDelayCs(true))
    }

    @Test fun cropTo3x4() {
        assertArrayEquals(intArrayOf(0, 0, 720, 960), AnimationPlan.cropTo3x4(720, 960))
        assertArrayEquals(intArrayOf(0, 160, 720, 960), AnimationPlan.cropTo3x4(720, 1280)) // tall → crop top/bottom
        assertArrayEquals(intArrayOf(240, 0, 480, 640), AnimationPlan.cropTo3x4(960, 640))  // wide → crop sides
    }

    @Test fun yuvLimitedRange() {
        assertEquals(16, Yuv.y(0, 0, 0)); assertEquals(235, Yuv.y(255, 255, 255))
        assertEquals(128, Yuv.u(128, 128, 128)); assertEquals(128, Yuv.v(128, 128, 128))
        assertEquals(240, Yuv.v(255, 0, 0))
        val (y, u, v) = Yuv.argbToI420(IntArray(16) { 0xFFFFFF }, 4, 4)
        assertEquals(16, y.size); assertEquals(4, u.size); assertEquals(4, v.size)
        assertEquals(235, y[0].toInt() and 0xFF)
    }
}

class MotionDetectorTest {
    @Test fun sensitivityMapsToThreshold() {
        assertEquals(4.0f, MotionDetector(0f).threshold, 1e-4f)
        assertEquals(2.4f, MotionDetector(0.5f).threshold, 1e-4f)
        assertEquals(0.8f, MotionDetector(1f).threshold, 1e-4f)
        assertEquals(0.8f, MotionDetector(7f).threshold, 1e-4f)
    }

    @Test fun armsThenFiresOnceperCooldown() {
        val d = MotionDetector(0.5f, cooldownMs = 5_000, armMs = 1_000)
        assertFalse(d.onSample(0f, 0f, 0f, 0))
        assertFalse(d.onSample(5f, 0f, 0f, 500))   // not armed yet
        assertFalse(d.onSample(1f, 1f, 1f, 1_500)) // |ω| ≈ 1.73 < 2.4
        assertTrue(d.onSample(2f, 2f, 0f, 1_600))  // ≈ 2.83
        assertFalse(d.onSample(5f, 5f, 5f, 3_000)) // cooldown
        assertTrue(d.onSample(0f, 0f, -3f, 6_700))
    }
}

class DisplayRulesTest {
    private val now = 100 * 3_600_000L
    private fun item(id: Long, s: String, kind: String, hoursAgo: Double) = DisplayItem(id, s, kind, now - (hoursAgo * 3_600_000).toLong())

    @Test fun typeFlagsAndTimeWindow() {
        val items = listOf(
            item(1, "a", DisplayRules.KIND_PRINT, 0.5), item(2, "a", "original", 0.5), item(3, "b", DisplayRules.KIND_GIF, 2.0),
            item(4, "b", "animation", 2.0), item(5, "c", DisplayRules.KIND_BOOMERANG_GIF, 5.0), item(6, "d", DisplayRules.KIND_SINGLE, 0.1),
        )
        val def = DisplayConfig()
        assertEquals(listOf(1L, 3L, 5L), DisplayRules.filter(items, def, now) { it }.map { it.id })
        assertEquals(listOf(1L, 3L), DisplayRules.filter(items, def.copy(lastHours = 3), now) { it }.map { it.id })
        assertEquals(listOf(6L), DisplayRules.filter(items, DisplayConfig(prints = false, gifs = false, clips = false, videos = false, singles = true), now) { it }.map { it.id })
        // Sessions newest first.
        assertEquals(listOf("a", "b", "c"), DisplayRules.sessions(items, def, now) { it }.map { it.first })
    }

    @Test fun lastTypeCannotBeTurnedOff() {
        val only = DisplayConfig(prints = true, singles = false, gifs = false, clips = false, videos = false)
        assertFalse(DisplayRules.canTurnOff(only) { it.prints })
        assertTrue(DisplayRules.canTurnOff(only) { it.gifs }) // already off
        assertTrue(DisplayRules.canTurnOff(DisplayConfig()) { it.prints })
    }

    @Test fun decodeKeepsOneTypeAndValidHours() {
        val (c, _) = EventConfig.decode("""{"display":{"prints":false,"gifs":false,"clips":false,"videos":false,"lastHours":5}}""")
        assertTrue(c.display.anySelected)
        assertTrue(c.display.prints)
        assertEquals(0, c.display.lastHours)
    }
}

class SurveyRulesTest {
    private val q1 = SurveyQuestion("q1", "Fav colour?", QuestionType.CHOICE, listOf("Red", "Blue"), required = true)
    private val q2 = SurveyQuestion("q2", "Comments", QuestionType.TEXT, listOf(""))
    private val blank = SurveyQuestion("q3", "  ")

    @Test fun gateAndVisibleQuestions() {
        assertFalse(SurveyRules.gateNeeded(DisclaimerConfig(), SurveyConfig()))
        assertTrue(SurveyRules.gateNeeded(DisclaimerConfig(enabled = true), SurveyConfig()))
        assertFalse(SurveyRules.gateNeeded(DisclaimerConfig(), SurveyConfig(enabled = true, questions = listOf(blank))))
        val s = SurveyConfig(enabled = true, questions = listOf(q1, blank, q2))
        assertTrue(SurveyRules.gateNeeded(DisclaimerConfig(), s))
        assertEquals(listOf("q1", "q2"), SurveyRules.visibleQuestions(s).map { it.id })
        assertEquals(emptyList<SurveyQuestion>(), SurveyRules.visibleQuestions(s.copy(enabled = false)))
    }

    @Test fun requiredAndChoiceRemoval() {
        assertFalse(SurveyRules.canAdvance(q1, null))
        assertFalse(SurveyRules.canAdvance(q1, " "))
        assertTrue(SurveyRules.canAdvance(q1, "Red"))
        assertTrue(SurveyRules.canAdvance(q2, null))
        assertEquals(listOf("Blue"), SurveyRules.removeChoice(q1, 0))
        assertNull(SurveyRules.removeChoice(q1.copy(choices = listOf("Only")), 0))
    }

    @Test fun layoutAnswersFollowQuestionOrder() {
        assertEquals(listOf("Blue", ""), SurveyRules.layoutAnswers(listOf(q1, q2), mapOf("q1" to "Blue")))
    }

    @Test fun csvHasHeaderAndEscapes() {
        val csv = SurveyRules.csv(listOf(AnswerRow(1, 0, "s1", "a.gif", "Say \"hi\"", "x, y")))
        val lines = csv.trimStart('﻿').lines()
        assertEquals("id,date,session,fileName,question,answer", lines[0])
        assertTrue(lines[1].endsWith(",s1,a.gif,\"Say \"\"hi\"\"\",\"x, y\""))
    }

    @Test fun configRoundTripAndCaps() {
        val qs = (1..12).map { SurveyQuestion("q$it", "Q$it", choices = emptyList()) }
        val c = EventConfig().copy(
            survey = SurveyConfig(enabled = true, questions = qs),
            disclaimer = DisclaimerConfig(enabled = true, text = "OK?", signature = true),
            triggers = TriggerConfig(motion = true, motionSensitivity = 3f, motionMode = CaptureMode.BOOMERANG),
        )
        val (d, fellBack) = EventConfig.decode(EventConfig.encode(c))
        assertFalse(fellBack)
        assertEquals(SurveyConfig.MAX_QUESTIONS, d.survey.questions.size)
        assertEquals(listOf(""), d.survey.questions[0].choices)
        assertTrue(d.disclaimer.signature)
        assertEquals(1f, d.triggers.motionSensitivity)
        assertEquals(CaptureMode.BOOMERANG, d.triggers.motionMode)
        assertTrue(EventConfig.encode(c).contains("\"boomerang\""))
    }

    @Test fun oldConfigGetsStage2Defaults() {
        val (c, _) = EventConfig.decode("""{"settingsVersion":1}""")
        assertFalse(c.disclaimer.enabled)
        assertFalse(c.survey.enabled)
        assertTrue(c.triggers.volumeKeys)
        assertFalse(c.triggers.motion)
        assertEquals(0.5f, c.triggers.motionSensitivity)
        assertTrue(c.display.prints && c.display.gifs && c.display.clips && !c.display.singles)
    }
}
