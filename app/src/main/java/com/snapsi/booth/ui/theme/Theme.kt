package com.snapsi.booth.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.snapsi.booth.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * THE single place for Snapsi's look. Every colour, font and shape used by the UI comes from here:
 *  - Material 3 colour schemes, typography and shapes (used by all standard components), and
 *  - Booth tokens (BoothColors / BoothShapes / BoothType) for the camera, countdown, flash and other
 *    guest-screen elements that Material has no slot for.
 * Snapsi V1 design: brand red #B12512, white, ink #1E1E1E for small text on white; Fredoka (bold lowercase
 * headings, regular body); spacing in multiples of 8 ([BoothSpace]); pill buttons at least 64 dp high.
 * Guest screens are white-on-red ([BoothColors.guest]…); staff screens are calm: white with red accents.
 * Event-specific colours chosen by staff (welcome background, start-button colour) are event data and
 * are applied on top of this theme.
 */

// ---- Palette (raw values; referenced only inside this file) ----
private object Palette {
    val brand = Color(0xFFB12512)
    val brandDark = Color(0xFF8A1C0D)
    val brandDeep = Color(0xFF5E1207)
    val blush = Color(0xFFFCE8E5)
    val blushStrong = Color(0xFFF6CFC9)
    val ink = Color(0xFF1E1E1E)
    val inkMuted = Color(0xFF5F5A59)
    val line = Color(0xFFE6DEDC)
    val mist = Color(0xFFF7F4F3)
    val paper = Color(0xFFFFFFFF)
    val black = Color(0xFF000000)
    val white = Color(0xFFFFFFFF)
    val green = Color(0xFF2E8B57)
    val greenSoft = Color(0xFFE6F4EC)
    val slotGrey = Color(0xFFE4E1E0)
    val slotIcon = Color(0xFF9C9594)
}

/** One light scheme: staff screens are white with red accents (V1); guest screens draw their own red. */
private val LightScheme = lightColorScheme(
    primary = Palette.brand,
    onPrimary = Palette.white,
    primaryContainer = Palette.blush,
    onPrimaryContainer = Palette.brandDeep,
    secondary = Palette.ink,
    onSecondary = Palette.white,
    secondaryContainer = Palette.mist,
    onSecondaryContainer = Palette.ink,
    tertiary = Palette.green,
    onTertiary = Palette.white,
    tertiaryContainer = Palette.greenSoft,
    onTertiaryContainer = Palette.ink,
    background = Palette.paper,
    onBackground = Palette.ink,
    surface = Palette.paper,
    onSurface = Palette.ink,
    surfaceVariant = Palette.mist,
    onSurfaceVariant = Palette.inkMuted,
    surfaceContainerLowest = Palette.paper,
    surfaceContainerLow = Palette.paper,
    surfaceContainer = Palette.mist,
    surfaceContainerHigh = Palette.mist,
    surfaceContainerHighest = Palette.line,
    outline = Palette.inkMuted,
    outlineVariant = Palette.line,
    error = Palette.brand,
    onError = Palette.white,
    errorContainer = Palette.blush,
    onErrorContainer = Palette.brandDeep,
)

/** Colours Material has no role for: the camera screens, flash, slot frame, readable text on event colours. */
@Immutable
data class BoothColors(
    val camera: Color,
    val onCamera: Color,
    val cameraScrim: Color,
    val flash: Color,
    val countdownTrack: Color,
    val slotFrame: Color,
    val slotOutside: Color,
    val thumbPlaceholder: Color,
    /** Text/icon colour on a light event colour, and on a dark one. */
    val inkOnLight: Color,
    val inkOnDark: Color,
    /** Background behind a QR code or a thermal preview (must stay white for scanning / paper look). */
    val qrBackground: Color,
    val attractHint: Color,
    val success: Color,
    /** Signature strokes: printed on paper, so always dark. */
    val signatureInk: Color,
    /** V1 guest screens: red background, white text and cards, red text on white cards. */
    val guest: Color,
    val onGuest: Color,
    val onGuestMuted: Color,
    val guestCard: Color,
    val onGuestCard: Color,
    val guestCardInk: Color,
    val guestDecor: Color,
    val guestGlass: Color,
    /** Staff readiness rows: ok (green) and problem (pink card, red text). */
    val okSoft: Color,
    val problemSoft: Color,
    val brandDark: Color,
    /** Layout previews: empty photo slot (light grey) and its camera icon. */
    val slotPlaceholder: Color,
    val slotPlaceholderIcon: Color,
)

private val DefaultBoothColors = BoothColors(
    camera = Palette.black,
    onCamera = Palette.white,
    cameraScrim = Palette.black.copy(alpha = 0.4f),
    flash = Palette.white,
    countdownTrack = Palette.white.copy(alpha = 0.25f),
    slotFrame = Palette.white,
    slotOutside = Palette.black.copy(alpha = 0.55f),
    thumbPlaceholder = Palette.white.copy(alpha = 0.25f),
    inkOnLight = Palette.ink,
    inkOnDark = Palette.white,
    qrBackground = Palette.paper,
    attractHint = Palette.black.copy(alpha = 0.45f),
    success = Palette.green,
    signatureInk = Palette.ink,
    guest = Palette.brand,
    onGuest = Palette.white,
    onGuestMuted = Palette.white.copy(alpha = 0.82f),
    guestCard = Palette.white,
    onGuestCard = Palette.brand,
    guestCardInk = Palette.ink,
    guestDecor = Palette.white.copy(alpha = 0.12f),
    guestGlass = Palette.white.copy(alpha = 0.16f),
    okSoft = Palette.greenSoft,
    problemSoft = Palette.blush,
    brandDark = Palette.brandDark,
    slotPlaceholder = Palette.slotGrey,
    slotPlaceholderIcon = Palette.slotIcon,
)

/** Shapes for booth elements (Material components use [AppShapes]). */
@Immutable
data class BoothShapes(
    val thumb: Shape,
    val preview: Shape,
    val badge: Shape,
    val pill: Shape,
    val round: Shape,
    /** V1: white rounded cards on red (layout, package, QR, play-again) and staff cards. */
    val card: Shape,
    val cardSmall: Shape,
)

private val DefaultBoothShapes = BoothShapes(
    thumb = RoundedCornerShape(8.dp),
    preview = RoundedCornerShape(12.dp),
    badge = RoundedCornerShape(12.dp),
    pill = RoundedCornerShape(50),
    round = CircleShape,
    card = RoundedCornerShape(24.dp),
    cardSmall = RoundedCornerShape(16.dp),
)

/** Type for booth elements (Material text uses [AppTypography]). */
@Immutable
data class BoothType(
    val countdown: TextStyle,
    val countdownSmall: TextStyle,
    val attractTitle: TextStyle,
    val attractHint: TextStyle,
    /** V1 guest type scale (Fredoka): bold lowercase headings, regular body. */
    val guestHero: TextStyle,
    val guestTitle: TextStyle,
    val guestSubtitle: TextStyle,
    val guestBody: TextStyle,
    val guestLabel: TextStyle,
    val guestPrice: TextStyle,
    val pill: TextStyle,
    val footer: TextStyle,
)

/** Fredoka (Design/Font), bundled in res/font. */
val Fredoka = FontFamily(
    Font(R.font.fredoka_regular, FontWeight.Normal),
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
    Font(R.font.fredoka_bold, FontWeight.Bold),
)
private val BaseFont = Fredoka

private fun boothType(tablet: Boolean) = BoothType(
    countdown = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.Bold, fontSize = if (tablet) 160.sp else 110.sp),
    countdownSmall = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.Bold, fontSize = if (tablet) 96.sp else 72.sp),
    attractTitle = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.Bold, fontSize = if (tablet) 56.sp else 36.sp),
    attractHint = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.SemiBold, fontSize = if (tablet) 32.sp else 24.sp),
    guestHero = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.Bold, fontSize = if (tablet) 56.sp else 36.sp, lineHeight = if (tablet) 64.sp else 42.sp),
    guestTitle = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.Bold, fontSize = if (tablet) 44.sp else 30.sp, lineHeight = if (tablet) 52.sp else 36.sp),
    guestSubtitle = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.Normal, fontSize = if (tablet) 24.sp else 18.sp, lineHeight = if (tablet) 32.sp else 24.sp),
    guestBody = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.Normal, fontSize = if (tablet) 20.sp else 16.sp, lineHeight = if (tablet) 28.sp else 22.sp),
    guestLabel = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.SemiBold, fontSize = if (tablet) 24.sp else 18.sp, lineHeight = if (tablet) 30.sp else 24.sp),
    guestPrice = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.Bold, fontSize = if (tablet) 32.sp else 24.sp),
    pill = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.SemiBold, fontSize = if (tablet) 24.sp else 20.sp),
    footer = TextStyle(fontFamily = BaseFont, fontWeight = FontWeight.Medium, fontSize = if (tablet) 16.sp else 13.sp),
)

/** Material typography: the default type scale on [BaseFont]. Swap the font family here to restyle all text. */
private val AppTypography: Typography = Typography().let { t ->
    fun TextStyle.f() = copy(fontFamily = BaseFont)
    fun TextStyle.b() = copy(fontFamily = BaseFont, fontWeight = FontWeight.Bold)
    fun TextStyle.s() = copy(fontFamily = BaseFont, fontWeight = FontWeight.SemiBold)
    Typography(
        displayLarge = t.displayLarge.b(), displayMedium = t.displayMedium.b(), displaySmall = t.displaySmall.b(),
        headlineLarge = t.headlineLarge.b(), headlineMedium = t.headlineMedium.b(), headlineSmall = t.headlineSmall.b(),
        titleLarge = t.titleLarge.s(), titleMedium = t.titleMedium.s(), titleSmall = t.titleSmall.s(),
        bodyLarge = t.bodyLarge.f(), bodyMedium = t.bodyMedium.f(), bodySmall = t.bodySmall.f(),
        labelLarge = t.labelLarge.s(), labelMedium = t.labelMedium.s(), labelSmall = t.labelSmall.s(),
    )
}

/** Material shapes (buttons, cards, dialogs, sheets). */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** V1 spacing scale: multiples of 8 dp; [safe] is the guest/staff screen margin. */
object BoothSpace {
    val xs: Dp = 8.dp
    val s: Dp = 16.dp
    val m: Dp = 24.dp
    val l: Dp = 32.dp
    val xl: Dp = 48.dp
    val xxl: Dp = 64.dp
    val safe: Dp = 24.dp
}

/** Colour presets offered in the event editor for event colours (staff can pick one). */
val EventColorPresets = listOf("#FFFFFF", "#1E1E1E", "#B12512", "#8A1C0D", "#0B57D0", "#146C2E", "#E8A317", "#FF6F91")

/** Size class for the two targets: portrait tablet (primary) and portrait phone (F06 responsive). */
data class BoothDims(
    val isTablet: Boolean,
    val touchTarget: Dp,
    val gutter: Dp,
    val contentMaxWidth: Dp,
    val thumb: Dp,
    val countdownRing: Dp,
)

// V1: pill buttons ≥ 64 dp; 24 dp safe margins on every size.
private val PhoneDims = BoothDims(false, 64.dp, 24.dp, 720.dp, 64.dp, 180.dp)
private val TabletDims = BoothDims(true, 72.dp, 24.dp, 720.dp, 96.dp, 260.dp)

val LocalBoothDims = staticCompositionLocalOf { PhoneDims }
private val LocalBoothColors = staticCompositionLocalOf { DefaultBoothColors }
private val LocalBoothShapes = staticCompositionLocalOf { DefaultBoothShapes }
private val LocalBoothType = staticCompositionLocalOf { boothType(false) }

/** Accessors: `BoothTheme.colors.flash`, `BoothTheme.shapes.thumb`, `BoothTheme.type.countdown`. */
object BoothTheme {
    val colors: BoothColors @Composable @ReadOnlyComposable get() = LocalBoothColors.current
    val shapes: BoothShapes @Composable @ReadOnlyComposable get() = LocalBoothShapes.current
    val type: BoothType @Composable @ReadOnlyComposable get() = LocalBoothType.current
    val dims: BoothDims @Composable @ReadOnlyComposable get() = LocalBoothDims.current

    /** Readable ink on an arbitrary (event) colour. */
    fun inkOn(background: Color, colors: BoothColors = DefaultBoothColors): Color =
        if (background.luminance() > 0.5f) colors.inkOnLight else colors.inkOnDark
}

@Composable
fun SnapsiTheme(content: @Composable () -> Unit) {
    val cfg = LocalConfiguration.current
    val tablet = cfg.smallestScreenWidthDp >= 600
    // V1: Snapsi is always the light brand look (staff screens white with red accents, guest screens red).
    val scheme: ColorScheme = LightScheme
    CompositionLocalProvider(
        LocalBoothDims provides if (tablet) TabletDims else PhoneDims,
        LocalBoothColors provides DefaultBoothColors,
        LocalBoothShapes provides DefaultBoothShapes,
        LocalBoothType provides boothType(tablet),
    ) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
