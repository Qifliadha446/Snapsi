package com.snapsi.booth.ui.slideshow

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.snapsi.booth.data.db.MediaEntity
import com.snapsi.booth.ui.capture.AsyncThumb
import com.snapsi.booth.ui.components.AnimatedMedia
import com.snapsi.booth.ui.theme.BoothTheme
import kotlinx.coroutines.delay

/** Full-screen crossfading slideshow of media items (idle slideshow and slideshow mode; F34 local part). */
@Composable
fun SlideshowView(items: List<MediaEntity>, intervalMs: Long, modifier: Modifier = Modifier) {
    var index by remember(items) { mutableIntStateOf(0) }
    LaunchedEffect(items, intervalMs) {
        if (items.size <= 1) return@LaunchedEffect
        while (true) {
            delay(intervalMs)
            index = (index + 1) % items.size
        }
    }
    Box(modifier.fillMaxSize().background(BoothTheme.colors.camera), contentAlignment = Alignment.Center) {
        val item = items.getOrNull(index) ?: return@Box
        Crossfade(item, animationSpec = tween(700), label = "slide") { m ->
            Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                if (m.path.endsWith(".gif", true) || m.path.endsWith(".mp4", true)) AnimatedMedia(m.path, m.thumbPath, Modifier.fillMaxSize())
                else AsyncThumb(m.path, Modifier.fillMaxSize(), ContentScale.Fit, maxPx = 1800)
            }
        }
    }
}
