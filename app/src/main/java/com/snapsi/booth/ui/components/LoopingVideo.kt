package com.snapsi.booth.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.snapsi.booth.data.files.AppLog

/**
 * A muted, looping video that fills its box (centre crop), for the Round C idle screen. Uses a TextureView and
 * MediaPlayer (no extra libraries, D97). [onError] is called when the file can't be played.
 */
@Composable
fun LoopingVideo(path: String, modifier: Modifier = Modifier, onError: () -> Unit = {}) {
    val holder = remember(path) { VideoHolder(path, onError) }
    DisposableEffect(holder) { onDispose { holder.release() } }
    AndroidView(factory = { ctx -> TextureView(ctx).also { holder.attach(it) } }, modifier = modifier)
}

private class VideoHolder(private val path: String, private val onError: () -> Unit) : TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var view: TextureView? = null
    private var videoW = 0
    private var videoH = 0

    fun attach(v: TextureView) {
        view = v
        v.surfaceTextureListener = this
        if (v.isAvailable) v.surfaceTexture?.let { start(it) }
    }

    private fun start(texture: SurfaceTexture) {
        if (player != null) return
        val s = Surface(texture).also { surface = it }
        player = runCatching {
            MediaPlayer().apply {
                setDataSource(path)
                setSurface(s)
                isLooping = true
                setVolume(0f, 0f)
                setOnVideoSizeChangedListener { _, w, h -> videoW = w; videoH = h; applyCrop() }
                setOnErrorListener { _, what, extra -> AppLog.w("IdleVideo", "Playback error $what/$extra"); onError(); true }
                setOnPreparedListener { it.start() }
                prepareAsync()
            }
        }.onFailure { AppLog.w("IdleVideo", "Can't play the idle video", it); onError() }.getOrNull()
    }

    /** Centre crop: scale the texture so the video covers the view, keeping its aspect ratio. */
    private fun applyCrop() {
        val v = view ?: return
        val vw = v.width.toFloat()
        val vh = v.height.toFloat()
        if (vw <= 0 || vh <= 0 || videoW <= 0 || videoH <= 0) return
        val scale = maxOf(vw / videoW, vh / videoH)
        val sx = videoW * scale / vw
        val sy = videoH * scale / vh
        v.setTransform(Matrix().apply { setScale(sx, sy, vw / 2f, vh / 2f) })
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) = start(texture)
    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = applyCrop()
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean { release(); return true }
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    fun release() {
        runCatching { player?.release() }
        player = null
        surface?.release()
        surface = null
    }
}
