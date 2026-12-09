package com.snapsi.booth.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import com.snapsi.booth.core.event.SoundConfig
import com.snapsi.booth.core.event.VoiceLanguage
import com.snapsi.booth.core.sound.CountdownVoice
import com.snapsi.booth.core.sound.ShutterClick
import com.snapsi.booth.data.files.AppLog
import java.io.File
import java.util.Locale

/**
 * Booth sounds (Round D3): countdown voice (recorded file, else Android text-to-speech), the shutter click and a
 * test player. One instance per app (the TTS engine takes a moment to start). Every call is best-effort: a sound
 * that fails is logged and skipped, never shown to guests.
 */
class SoundEngine(context: Context) {
    private val app = context.applicationContext
    @Volatile private var ttsReady = false
    @Volatile private var indonesianOk = false
    private val tts: TextToSpeech? = runCatching {
        TextToSpeech(app) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                indonesianOk = runCatching { (ttsInstance?.isLanguageAvailable(INDONESIAN) ?: -1) >= TextToSpeech.LANG_AVAILABLE }.getOrDefault(false)
                AppLog.i("Sound", "TTS ready; Indonesian voice ${if (indonesianOk) "available" else "missing (English used)"}")
            } else AppLog.w("Sound", "TTS not available ($status)")
        }
    }.getOrNull()
    private val ttsInstance: TextToSpeech? get() = tts
    private var voicePlayer: MediaPlayer? = null
    private var shutterTrack: AudioTrack? = null
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

    /** The language actually spoken: Indonesian needs a TTS voice for it, else English. A recorded file is used as is. */
    fun effectiveLanguage(lang: VoiceLanguage): VoiceLanguage = if (lang == VoiceLanguage.ID && !indonesianOk) VoiceLanguage.EN else lang

    val textToSpeechReady: Boolean get() = ttsReady
    val indonesianAvailable: Boolean get() = indonesianOk

    /** Called whenever the on-screen countdown changes; says the word for [secondsLeft] (or starts the recording). */
    fun countdownTick(sound: SoundConfig, voiceFile: File?, secondsLeft: Int, totalSec: Int) {
        if (!sound.enabled || !sound.countdownVoice || totalSec <= 0) return
        if (voiceFile != null) {
            if (secondsLeft == CountdownVoice.fileStartSecondsLeft(totalSec)) playFile(voiceFile, sound.volume)
            return
        }
        val lang = effectiveLanguage(sound.voiceLanguage)
        CountdownVoice.cues(lang, totalSec)[secondsLeft]?.let { speak(it, lang, sound.volume) }
    }

    fun speak(text: String, lang: VoiceLanguage, volume: Int) {
        val t = tts ?: return
        if (!ttsReady) return
        runCatching {
            t.language = if (lang == VoiceLanguage.ID) INDONESIAN else Locale.US
            t.setSpeechRate(1.1f)
            t.setAudioAttributes(attrs)
            val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, CountdownVoice.gain(volume)) }
            t.speak(text, TextToSpeech.QUEUE_FLUSH, params, "countdown")
        }.onFailure { AppLog.w("Sound", "TTS failed", it) }
    }

    /** Plays a recorded voice (or any short file) once at the voice volume. */
    fun playFile(file: File, volume: Int) {
        stopVoice()
        runCatching {
            val g = CountdownVoice.gain(volume)
            voicePlayer = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(file.path)
                setVolume(g, g)
                setOnCompletionListener { it.release(); if (voicePlayer === it) voicePlayer = null }
                prepare()
                start()
            }
        }.onFailure { AppLog.w("Sound", "Voice file failed", it); stopVoice() }
    }

    fun stopVoice() {
        runCatching { tts?.stop() }
        voicePlayer?.let { runCatching { it.release() } }
        voicePlayer = null
    }

    /** The shutter click at the voice volume; [shutterOn] is the event's shutter-sound switch. */
    fun shutter(sound: SoundConfig, shutterOn: Boolean) {
        if (!sound.enabled || !shutterOn) return
        runCatching {
            val track = shutterTrack ?: buildShutter().also { shutterTrack = it }
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.reloadStaticData()
            track.setVolume(CountdownVoice.gain(sound.volume))
            track.play()
        }.onFailure { AppLog.w("Sound", "Shutter sound failed", it) }
    }

    private fun buildShutter(): AudioTrack {
        val pcm = ShutterClick.pcm()
        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(
                AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(ShutterClick.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        track.write(pcm, 0, pcm.size)
        return track
    }

    private companion object {
        val INDONESIAN: Locale = Locale.forLanguageTag("id-ID")
    }
}
