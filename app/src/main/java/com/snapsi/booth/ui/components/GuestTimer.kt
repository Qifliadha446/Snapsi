package com.snapsi.booth.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** A resettable, pausable guest-screen countdown (F13 timeout pattern), driven by frame time. */
@Stable
class GuestCountdown internal constructor() {
    var elapsedMs by mutableLongStateOf(0L)
        internal set
    var timeoutMs by mutableLongStateOf(1L)
        internal set

    fun reset() { elapsedMs = 0L }

    /** Changes every frame: read it only in draw/layer lambdas (e.g. a progress bar's `progress = { … }`). */
    val progress: Float get() = (elapsedMs.toFloat() / timeoutMs).coerceIn(0f, 1f)
    // Phone polish: derived, so a reader recomposes once a second, not on every frame tick.
    private val seconds = derivedStateOf { (((timeoutMs - elapsedMs).coerceAtLeast(0L) + 999) / 1000).toInt() }
    val secondsLeft: Int get() = seconds.value
}

@Composable
fun rememberGuestCountdown(timeoutMs: Long, paused: Boolean = false, onTimeout: () -> Unit): GuestCountdown {
    val c = remember { GuestCountdown() }
    c.timeoutMs = timeoutMs.coerceAtLeast(1L)
    val latest by rememberUpdatedState(onTimeout)
    LaunchedEffect(paused, timeoutMs) {
        if (paused) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            c.elapsedMs += now - last
            last = now
            if (c.elapsedMs >= c.timeoutMs) {
                latest()
                break
            }
        }
    }
    return c
}

/** Any touch (observed before children consume it) resets the countdown. */
fun Modifier.resetsOnTouch(c: GuestCountdown): Modifier = pointerInput(c) {
    awaitEachGesture { awaitFirstDown(pass = PointerEventPass.Initial); c.reset() }
}
