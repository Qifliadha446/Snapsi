package com.snapsi.booth.sound

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snapsi.booth.core.sound.CountdownVoice
import com.snapsi.booth.data.files.AppLog
import java.io.File

/**
 * Loops [file] while this composable is shown and the app is in the foreground (Round D3 idle music). Stops as
 * soon as the guest leaves the idle screen.
 */
@Composable
fun LoopingMusic(file: File?, volume: Int) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(file?.path, volume, owner) {
        if (file == null) return@DisposableEffect onDispose { }
        val g = CountdownVoice.gain(volume)
        var prepared = false
        val player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(file.path)
                isLooping = true
                setVolume(g, g)
                setOnPreparedListener {
                    prepared = true
                    if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) it.start()
                }
                setOnErrorListener { _, what, extra -> AppLog.w("Sound", "Idle music error $what/$extra"); true }
                prepareAsync()
            }
        }.onFailure { AppLog.w("Sound", "Idle music failed", it) }.getOrNull()
        val observer = LifecycleEventObserver { _, ev ->
            runCatching {
                when (ev) {
                    Lifecycle.Event.ON_PAUSE -> if (prepared && player?.isPlaying == true) player.pause()
                    Lifecycle.Event.ON_RESUME -> if (prepared) player?.start()
                    else -> Unit
                }
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            runCatching { player?.release() }
        }
    }
}
