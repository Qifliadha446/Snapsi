package com.snapsi.booth.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.ui.theme.BoothSpace
import com.snapsi.booth.ui.theme.BoothTheme

/*
 * Snapsi V1 brand components (Part 3). Guest screens: white on red, white rounded cards, pill buttons ≥ 64 dp,
 * footer "snapsi • Every Moment, Everyone.". Every colour, shape and text style comes from BoothTheme.
 */

/** The snapsi wordmark (Design/Logo, tagline removed); white on red, tint it red on white staff screens. */
@Composable
fun SnapsiLogo(modifier: Modifier = Modifier, tint: Color = BoothTheme.colors.onGuest) {
    Image(
        painterResource(R.drawable.snapsi_logo), contentDescription = stringResource(R.string.v1_brand),
        colorFilter = ColorFilter.tint(tint), contentScale = ContentScale.Fit, modifier = modifier,
    )
}

/** Guest footer: "snapsi • Every Moment, Everyone." */
@Composable
fun GuestFooter(modifier: Modifier = Modifier, color: Color = BoothTheme.colors.onGuestMuted) {
    Row(modifier.padding(vertical = BoothSpace.xs), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.v1_brand), style = BoothTheme.type.footer.copy(fontWeight = FontWeight.Bold), color = color)
        Text("  •  ", style = BoothTheme.type.footer, color = color)
        Text(stringResource(R.string.v1_tagline), style = BoothTheme.type.footer, color = color)
    }
}

/** Faint camera/sparkle decorations behind guest screens (fixed positions, so screenshots are stable). */
@Composable
fun GuestDecor(modifier: Modifier = Modifier) {
    val c = BoothTheme.colors.guestDecor
    Canvas(modifier.fillMaxSize()) {
        val spots = listOf(0.08f to 0.12f, 0.88f to 0.08f, 0.93f to 0.42f, 0.06f to 0.58f, 0.84f to 0.78f, 0.14f to 0.9f, 0.5f to 0.04f)
        spots.forEachIndexed { i, (fx, fy) ->
            val r = size.minDimension * (if (i % 3 == 0) 0.035f else 0.022f)
            sparkle(Offset(size.width * fx, size.height * fy), r, c)
        }
        val ring = size.minDimension * 0.09f
        drawCircle(c, ring, Offset(size.width * 0.9f, size.height * 0.26f), style = Stroke(ring * 0.12f))
        drawCircle(c, ring * 0.7f, Offset(size.width * 0.1f, size.height * 0.34f), style = Stroke(ring * 0.1f))
        cameraMotif(Offset(size.width * 0.18f, size.height * 0.74f), ring * 0.9f, c)
        cameraMotif(Offset(size.width * 0.8f, size.height * 0.6f), ring * 0.7f, c)
    }
}

private fun DrawScope.sparkle(center: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x, center.y, center.x + r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + r)
        quadraticTo(center.x, center.y, center.x - r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - r)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.cameraMotif(center: Offset, w: Float, color: Color) {
    val h = w * 0.7f
    val stroke = Stroke(w * 0.08f, cap = StrokeCap.Round)
    drawRoundRect(color, Offset(center.x - w / 2, center.y - h / 2), androidx.compose.ui.geometry.Size(w, h), androidx.compose.ui.geometry.CornerRadius(w * 0.16f), style = stroke)
    drawCircle(color, h * 0.28f, center, style = stroke)
}

/**
 * Red guest screen with decorations, 24 dp safe margins and the footer. [top] sits above the centred content.
 */
@Composable
fun GuestScaffold(
    modifier: Modifier = Modifier,
    decor: Boolean = true,
    footer: Boolean = true,
    top: (@Composable () -> Unit)? = null,
    contentAlignment: Arrangement.Vertical = Arrangement.spacedBy(BoothSpace.m, Alignment.CenterVertically),
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxSize().background(BoothTheme.colors.guest)) {
        if (decor) GuestDecor()
        CompositionLocalProvider(LocalContentColor provides BoothTheme.colors.onGuest) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = BoothSpace.safe, vertical = BoothSpace.s)) {
                top?.invoke()
                // Phone polish: never scroll; scale down when the content doesn't fit (small phone, large text).
                FitColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = contentAlignment,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    minScale = guestMinScale(),
                    content = content,
                )
                if (footer) GuestFooter(Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

/**
 * Lowest uniform scale for guest content: 64 dp pills stay ≥ 48 dp on phones and tablets' 72 dp pills ≥ 64 dp.
 */
@Composable
fun guestMinScale(): Float = if (BoothTheme.dims.isTablet) 64f / 72f else 48f / 64f

/** Bold lowercase guest heading (white on red). */
@Composable
fun GuestTitle(text: String, modifier: Modifier = Modifier, hero: Boolean = false) {
    // Phone polish: at large font scales the heading shrinks (down to 60 %) to stay on at most two lines.
    val style = (if (hero) BoothTheme.type.guestHero else BoothTheme.type.guestTitle)
        .copy(color = BoothTheme.colors.onGuest, textAlign = TextAlign.Center)
    BasicText(
        text, modifier, style = style, maxLines = 2,
        autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.6f, maxFontSize = style.fontSize, stepSize = 1.sp),
    )
}

/** Spring press feedback: scales the element down a little while pressed (drawn on a layer, no recomposition). */
@Composable
fun Modifier.springPress(interaction: InteractionSource, pressedScale: Float = 0.95f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val anim = animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "press",
    )
    return this.graphicsLayer { scaleX = anim.value; scaleY = anim.value }
}

@Composable
fun GuestSubtitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = BoothTheme.type.guestSubtitle, color = BoothTheme.colors.onGuestMuted, textAlign = TextAlign.Center, modifier = modifier)
}

/** "langkah n dari 3" (+ optional " • extra"). */
@Composable
fun StepLabel(step: Int, of: Int = 3, extra: String? = null, modifier: Modifier = Modifier) {
    val base = stringResource(R.string.v1_step, step, of)
    GuestSubtitle(if (extra.isNullOrBlank()) base else "$base  •  $extra", modifier)
}

enum class PillKind { OnRed, OutlineOnRed, Red, OutlineRed, Neutral }

/** Pill button ≥ 64 dp; [kind] picks the brand colour pairing for red or white backgrounds. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: PillKind = PillKind.OnRed,
    icon: ImageVector? = null,
    arrow: Boolean = false,
    enabled: Boolean = true,
) {
    val c = BoothTheme.colors
    val scheme = MaterialTheme.colorScheme
    val (bg, fg, border) = when (kind) {
        PillKind.OnRed -> Triple(c.guestCard, c.onGuestCard, null)
        PillKind.OutlineOnRed -> Triple(Color.Transparent, c.onGuest, BorderStroke(2.dp, c.onGuest))
        PillKind.Red -> Triple(scheme.primary, scheme.onPrimary, null)
        PillKind.OutlineRed -> Triple(c.guestCard, scheme.primary, BorderStroke(2.dp, scheme.primary))
        PillKind.Neutral -> Triple(c.guestCard, c.guestCardInk, BorderStroke(2.dp, scheme.outlineVariant))
    }
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = BoothTheme.shapes.pill,
        border = border,
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg, disabledContainerColor = bg.copy(alpha = 0.5f), disabledContentColor = fg.copy(alpha = 0.6f)),
        contentPadding = PaddingValues(horizontal = BoothSpace.l, vertical = BoothSpace.s),
        modifier = modifier.springPress(interaction).heightIn(min = maxOf(64.dp, BoothTheme.dims.touchTarget)),
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = BoothSpace.xs))
        Text(text, style = BoothTheme.type.pill, textAlign = TextAlign.Center)
        if (arrow) Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.padding(start = BoothSpace.xs))
    }
}

/** Small pill label: "paling laris", "mode staf • persiapan". [inverted] = white pill with red text. */
@Composable
fun BrandBadge(text: String, modifier: Modifier = Modifier, inverted: Boolean = false) {
    val c = BoothTheme.colors
    val bg = if (inverted) c.guestCard else MaterialTheme.colorScheme.primary
    val fg = if (inverted) c.onGuestCard else MaterialTheme.colorScheme.onPrimary
    Text(
        text, style = BoothTheme.type.footer.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1, softWrap = false,
        modifier = modifier.background(bg, BoothTheme.shapes.pill).padding(horizontal = BoothSpace.s, vertical = 6.dp),
    )
}

/** "foto n dari 3" pill on the camera screen. */
@Composable
fun PhotoCountPill(n: Int, total: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.v1_photo_n_of, n, total), style = BoothTheme.type.guestLabel, color = BoothTheme.colors.onGuestCard,
        modifier = modifier.background(BoothTheme.colors.guestCard, BoothTheme.shapes.pill).padding(horizontal = BoothSpace.m, vertical = BoothSpace.xs),
    )
}

/** Countdown number in a red circle with a white ring. */
@Composable
fun CountdownCircle(number: Int, modifier: Modifier = Modifier, size: Dp = BoothTheme.dims.countdownRing) {
    Box(
        modifier.size(size).clip(BoothTheme.shapes.round).background(BoothTheme.colors.guest)
            .border(size / 24, BoothTheme.colors.onGuest, BoothTheme.shapes.round),
        contentAlignment = Alignment.Center,
    ) {
        Text(number.toString(), style = BoothTheme.type.countdown, color = BoothTheme.colors.onGuest)
    }
}

/** Ring that empties over [total] seconds, number + "detik" in the middle (play-again 60 s). */
@Composable
fun CountdownRing(secondsLeft: Int, total: Int, modifier: Modifier = Modifier, size: Dp = 112.dp, color: Color = BoothTheme.colors.onGuest) {
    val track = color.copy(alpha = 0.25f)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.minDimension * 0.08f
            drawCircle(track, radius = (this.size.minDimension - w) / 2, style = Stroke(w))
            val frac = if (total <= 0) 0f else secondsLeft.coerceIn(0, total).toFloat() / total
            drawArc(color, -90f, 360f * frac, false, topLeft = Offset(w / 2, w / 2),
                size = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w), style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(secondsLeft.coerceAtLeast(0).toString(), style = BoothTheme.type.guestPrice, color = color)
            Text(stringResource(R.string.v1_seconds), style = BoothTheme.type.footer, color = color)
        }
    }
}

/** White rounded card on red. */
@Composable
fun GuestCard(modifier: Modifier = Modifier, padding: Dp = BoothSpace.m, content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalContentColor provides BoothTheme.colors.guestCardInk) {
        Column(
            modifier.clip(BoothTheme.shapes.card).background(BoothTheme.colors.guestCard).padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BoothSpace.xs),
            content = content,
        )
    }
}

/** Download QR card: "1. sambung ke wifi booth" + subtitle + the QR. */
@Composable
fun QrCard(title: String, subtitle: String?, modifier: Modifier = Modifier, horizontal: Boolean = false, qr: @Composable () -> Unit) {
    if (horizontal) {
        // Phone polish: stacked cards are rows (text left, QR right) so two codes fit one phone screen.
        CompositionLocalProvider(LocalContentColor provides BoothTheme.colors.guestCardInk) {
            Row(
                modifier.clip(BoothTheme.shapes.card).background(BoothTheme.colors.guestCard).padding(BoothSpace.s),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BoothSpace.s),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(BoothSpace.xs)) {
                    Text(title, style = BoothTheme.type.guestLabel, color = BoothTheme.colors.onGuestCard)
                    if (!subtitle.isNullOrBlank()) Text(subtitle, style = BoothTheme.type.guestBody)
                }
                Box(Modifier.background(BoothTheme.colors.qrBackground).padding(BoothSpace.xs)) { qr() }
            }
        }
        return
    }
    GuestCard(modifier, padding = BoothSpace.s) {
        Text(title, style = BoothTheme.type.guestLabel, color = BoothTheme.colors.onGuestCard, textAlign = TextAlign.Center)
        if (!subtitle.isNullOrBlank()) Text(subtitle, style = BoothTheme.type.guestBody, textAlign = TextAlign.Center)
        Box(Modifier.background(BoothTheme.colors.qrBackground).padding(BoothSpace.xs)) { qr() }
    }
}

/**
 * Selectable white card (layout / package). Selected: red outline + check badge, or ([filledWhenSelected])
 * red fill with a white outline; [badge] adds the "paling laris" pill on top.
 */
@Composable
fun SelectCard(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    filledWhenSelected: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = BoothTheme.colors
    val filled = selected && filledWhenSelected
    val bg = if (filled) c.guest else c.guestCard
    val fg = if (filled) c.onGuest else c.guestCardInk
    val borderColor = if (filled) c.onGuest else if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val interaction = remember { MutableInteractionSource() }
    Box(modifier.springPress(interaction, 0.97f)) {
        CompositionLocalProvider(LocalContentColor provides fg) {
            Column(
                Modifier.padding(top = if (badge != null) 14.dp else 0.dp).fillMaxWidth()
                    .clip(BoothTheme.shapes.card).background(bg)
                    .border(4.dp, borderColor, BoothTheme.shapes.card)
                    .clickable(interaction, LocalIndication.current, role = Role.RadioButton, onClick = onClick)
                    .padding(BoothSpace.s),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BoothSpace.xs),
                content = content,
            )
        }
        if (badge != null) BrandBadge(badge, Modifier.align(Alignment.TopCenter), inverted = filled)
        if (selected) CheckBadge(Modifier.align(Alignment.TopEnd).padding(top = if (badge != null) 6.dp else 0.dp), inverted = filled)
    }
}

@Composable
fun CheckBadge(modifier: Modifier = Modifier, inverted: Boolean = false) {
    val c = BoothTheme.colors
    Box(
        modifier.size(32.dp).clip(BoothTheme.shapes.round).background(if (inverted) c.guestCard else MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Rounded.Check, null, tint = if (inverted) c.onGuestCard else MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp)) }
}

/** Round back button (top-left of guest screens). */
@Composable
fun BackCircleButton(onClick: () -> Unit, modifier: Modifier = Modifier, onRed: Boolean = true) {
    val c = BoothTheme.colors
    Box(
        modifier.size(56.dp).clip(BoothTheme.shapes.round)
            .background(if (onRed) c.guestGlass else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), tint = if (onRed) c.onGuest else MaterialTheme.colorScheme.primary)
    }
}

/** Centred, width-limited column for guest content on tablets. */
@Composable
fun GuestContentColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.widthIn(max = BoothTheme.dims.contentMaxWidth).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BoothSpace.s),
        content = content,
    )
}

/** Top row of guest screens: optional back button left, small logo right. */
@Composable
fun GuestTopBar(onBack: (() -> Unit)?, modifier: Modifier = Modifier, end: @Composable BoxScope.() -> Unit = {
    SnapsiLogo(Modifier.align(Alignment.CenterEnd).widthIn(max = 112.dp))
}) {
    Box(modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        if (onBack != null) BackCircleButton(onBack, Modifier.align(Alignment.CenterStart))
        end()
    }
}

/**
 * Material colours for guest screens built from standard components (review, consent/survey, guest gallery):
 * red background, white text, white buttons with red text. Behaviour is untouched; only the look changes.
 */
@Composable
fun GuestTheme(content: @Composable () -> Unit) {
    val c = BoothTheme.colors
    val base = MaterialTheme.colorScheme
    MaterialTheme(
        colorScheme = base.copy(
            primary = c.guestCard, onPrimary = c.onGuestCard,
            primaryContainer = c.guestCard, onPrimaryContainer = c.onGuestCard,
            secondaryContainer = c.guestGlass, onSecondaryContainer = c.onGuest,
            background = c.guest, onBackground = c.onGuest,
            surface = c.guest, onSurface = c.onGuest, onSurfaceVariant = c.onGuestMuted,
            surfaceVariant = c.guestGlass, surfaceContainer = c.guestGlass, surfaceContainerHigh = c.brandDark, surfaceContainerHighest = c.guestGlass,
            surfaceContainerLow = c.guestGlass,
            outline = c.onGuestMuted, outlineVariant = c.guestGlass,
            error = c.guestCard, onError = c.onGuestCard, errorContainer = c.guestCard, onErrorContainer = c.onGuestCard,
        ),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
    ) {
        CompositionLocalProvider(LocalContentColor provides c.onGuest, content = content)
    }
}
