package com.snapsi.booth.core.sound

import com.snapsi.booth.core.event.VoiceLanguage
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Countdown voice plan (Round D3): "Siap? Tiga… dua… satu!" / "Ready? Three… two… one!". A word is spoken when the
 * on-screen seconds reach its number; "Siap?" needs a free second before "three", so it is left out of countdowns
 * shorter than 4 s.
 */
object CountdownVoice {
    fun words(lang: VoiceLanguage): List<String> = when (lang) {
        VoiceLanguage.ID -> listOf("Siap?", "Tiga", "Dua", "Satu!")
        VoiceLanguage.EN -> listOf("Ready?", "Three", "Two", "One!")
    }

    /** Seconds left → the word to say at that moment. */
    fun cues(lang: VoiceLanguage, totalSec: Int): Map<Int, String> {
        val w = words(lang)
        return buildMap {
            if (totalSec >= 4) put(4, w[0])
            for (n in 3 downTo 1) if (n <= totalSec) put(n, w[4 - n])
        }
    }

    /** A recorded file ("Siap? Tiga, dua, satu!", about 4 s) starts when this many seconds are left. */
    fun fileStartSecondsLeft(totalSec: Int): Int = minOf(4, totalSec).coerceAtLeast(1)

    /** 0–100 % volume to a 0..1 gain; squared, so the slider feels even to the ear. */
    fun gain(volume: Int): Float {
        val v = volume.coerceIn(0, 100) / 100f
        return v * v
    }
}

/** A short two-part mechanical shutter click as 16-bit mono PCM (no audio asset needed). */
object ShutterClick {
    const val SAMPLE_RATE = 44_100

    fun pcm(sampleRate: Int = SAMPLE_RATE): ShortArray {
        val n = sampleRate * 120 / 1000 // 120 ms
        val second = sampleRate * 55 / 1000 // the mirror coming back down
        var seed = 0x2545F491
        val out = ShortArray(n)
        for (i in 0 until n) {
            seed = seed xor (seed shl 13); seed = seed xor (seed ushr 17); seed = seed xor (seed shl 5)
            val noise = (seed and 0xFFFF) / 32768f - 1f
            val t1 = i.toFloat() / sampleRate
            val a = exp(-t1 * 90f) + if (i >= second) 0.7f * exp(-(i - second).toFloat() / sampleRate * 110f) else 0f
            val tone = sin(2 * PI * 1800 * t1).toFloat() * 0.25f
            out[i] = ((noise * 0.75f + tone) * a * 0.8f * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }
}
