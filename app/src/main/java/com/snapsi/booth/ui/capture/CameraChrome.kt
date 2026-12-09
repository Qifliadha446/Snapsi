package com.snapsi.booth.ui.capture

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.ui.components.CountdownCircle
import com.snapsi.booth.ui.components.GuestFooter
import com.snapsi.booth.ui.components.PhotoCountPill
import com.snapsi.booth.ui.components.SnapsiLogo
import com.snapsi.booth.ui.theme.BoothSpace
import com.snapsi.booth.ui.theme.BoothTheme

/** What the camera chrome shows over the live preview. */
enum class CameraPhase { TAP, COUNTDOWN, CAPTURING, OTHER }

/**
 * V1 camera screen chrome (mockups 05/06): red top bar with "← batal" and the logo, "foto n dari 3" pill,
 * white corner brackets over the preview, "tap kalau sudah siap" + shutter, the countdown in a red circle,
 * and a red bottom bar with the shots so far. Stateless; the preview is drawn underneath by the caller.
 */
@Composable
fun CameraChrome(
    phase: CameraPhase,
    shot: Int,
    total: Int,
    secondsLeft: Int,
    thumbs: List<String?>,
    showCancel: Boolean,
    onCancel: () -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = BoothTheme.colors
    Column(modifier.fillMaxSize()) {
        // Top bar.
        Box(
            Modifier.fillMaxWidth().background(c.guest)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = BoothSpace.s, vertical = BoothSpace.xs),
        ) {
            if (showCancel) {
                Row(
                    Modifier.align(Alignment.CenterStart).clip(BoothTheme.shapes.pill).background(c.guestCard)
                        .clickable(role = Role.Button, onClick = onCancel).padding(horizontal = BoothSpace.s, vertical = BoothSpace.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = c.onGuestCard, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.v1_cancel_short), style = BoothTheme.type.guestLabel, color = c.onGuestCard, modifier = Modifier.padding(start = 4.dp))
                }
            }
            SnapsiLogo(Modifier.align(Alignment.CenterEnd).widthIn(max = 96.dp).padding(vertical = BoothSpace.xs))
        }
        // Preview area (transparent) with brackets and the phase overlay.
        val tapMod = if (phase == CameraPhase.TAP) Modifier.clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTap) else Modifier
        Box(Modifier.weight(1f).fillMaxWidth().then(tapMod)) {
            CornerBrackets(Modifier.fillMaxSize().padding(BoothSpace.m))
            if (total > 0 && shot > 0) PhotoCountPill(shot, total, Modifier.align(Alignment.TopCenter).padding(top = BoothSpace.m))
            when (phase) {
                CameraPhase.TAP -> Column(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = BoothSpace.l),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(BoothSpace.s),
                ) {
                    Text(
                        stringResource(R.string.v1_tap_when_ready), style = BoothTheme.type.guestTitle, color = c.onGuest, textAlign = TextAlign.Center,
                        modifier = Modifier.background(c.cameraScrim, BoothTheme.shapes.cardSmall).padding(horizontal = BoothSpace.m, vertical = BoothSpace.xs),
                    )
                    ShutterButton(onTap)
                }
                CameraPhase.COUNTDOWN -> if (secondsLeft > 0) CountdownCircle(secondsLeft, Modifier.align(Alignment.Center))
                else -> Unit
            }
        }
        // Bottom bar: shots so far.
        if (total > 0) {
            Column(
                Modifier.fillMaxWidth().background(c.guest)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(top = BoothSpace.s),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(BoothSpace.s)) {
                    repeat(total) { i ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(BoothTheme.dims.thumb).clip(BoothTheme.shapes.thumb).background(c.guestGlass)
                                    .border(2.dp, if (i + 1 == shot) c.onGuest else c.guestGlass, BoothTheme.shapes.thumb),
                                contentAlignment = Alignment.Center,
                            ) {
                                val t = thumbs.getOrNull(i)
                                if (t != null) AsyncThumb(t) else Icon(Icons.Rounded.PhotoCamera, null, tint = c.onGuestMuted)
                            }
                            Text(stringResource(R.string.v1_photo_n, i + 1), style = BoothTheme.type.footer, color = c.onGuest)
                        }
                    }
                }
                GuestFooter()
            }
        }
    }
}

@Composable
private fun ShutterButton(onTap: () -> Unit) {
    val c = BoothTheme.colors
    Box(
        Modifier.size(88.dp).clip(BoothTheme.shapes.round).border(6.dp, c.onGuest, BoothTheme.shapes.round)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.v1_tap_when_ready), onClick = onTap).padding(12.dp),
    ) { Box(Modifier.fillMaxSize().clip(BoothTheme.shapes.round).background(c.guest)) }
}

/** White L-shaped corners framing the preview. */
@Composable
private fun CornerBrackets(modifier: Modifier = Modifier) {
    val color = BoothTheme.colors.onGuest
    Canvas(modifier) {
        val len = size.minDimension * 0.12f
        val w = 6.dp.toPx()
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(color, Offset(x, y), Offset(x + dx * len, y), w, StrokeCap.Round)
            drawLine(color, Offset(x, y), Offset(x, y + dy * len), w, StrokeCap.Round)
        }
        corner(0f, 0f, 1f, 1f)
        corner(size.width, 0f, -1f, 1f)
        corner(0f, size.height, 1f, -1f)
        corner(size.width, size.height, -1f, -1f)
    }
}
