package com.snapsi.booth.ui.components

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import android.widget.VideoView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import com.snapsi.booth.ui.capture.AsyncThumb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Plays a GIF (Android 9+, AnimatedImageDrawable) or an MP4 (looping VideoView, muted by having no audio
 * track); otherwise shows the thumbnail. Used for GIF/boomerang previews and the media viewer.
 */
@Composable
fun AnimatedMedia(path: String?, thumbPath: String?, modifier: Modifier = Modifier) {
    val file = path?.let(::File)?.takeIf { it.isFile }
    when {
        file == null -> AsyncThumb(thumbPath, modifier, ContentScale.Fit, maxPx = 1200)
        file.name.endsWith(".mp4", true) -> LoopingVideo(file, modifier)
        file.name.endsWith(".gif", true) && Build.VERSION.SDK_INT >= 28 -> AnimatedGif(file, modifier)
        else -> AsyncThumb(thumbPath ?: file.path, modifier, ContentScale.Fit, maxPx = 1200)
    }
}

@Composable
private fun AnimatedGif(file: File, modifier: Modifier) {
    if (Build.VERSION.SDK_INT < 28) return
    val drawable by produceState<android.graphics.drawable.Drawable?>(null, file) {
        value = withContext(Dispatchers.IO) { runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) }.getOrNull() }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        val d = drawable ?: return@Box
        AndroidView(
            factory = { ctx -> ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER; adjustViewBounds = true } },
            update = { v ->
                if (v.drawable !== d) {
                    v.setImageDrawable(d)
                    (d as? AnimatedImageDrawable)?.apply { repeatCount = AnimatedImageDrawable.REPEAT_INFINITE; start() }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun LoopingVideo(file: File, modifier: Modifier) {
    var view: VideoView? = null
    Box(modifier, contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setOnPreparedListener { mp -> mp.isLooping = true; mp.setVolume(0f, 0f); start() }
                    setVideoPath(file.path)
                }.also { view = it }
            },
        )
    }
    DisposableEffect(file) { onDispose { runCatching { view?.stopPlayback() } } }
}
