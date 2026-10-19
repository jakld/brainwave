package com.jakld.brainwave.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colour tokens. Monochrome, taken from easy-total; the destructive red is the only accent. */
@Immutable
data class Palette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val text: Color,
    val textMuted: Color,
    val textFaint: Color,
    val border: Color,
    val divider: Color,
    val primary: Color,
    val primaryMuted: Color,
    val onPrimary: Color,
    val disabled: Color,
    val overlay: Color,
    /** Top bars and the navigation bar: one step above the background. */
    val bar: Color,
    /** Fill of secondary (tonal) buttons and "tomorrow" tags. */
    val tonal: Color,
    /** Emphasis without pure black/white: snackbar, switch track, "today" tags, the checked circle. */
    val strong: Color,
    val onStrong: Color,
    /** Selected chips and the navigation indicator. */
    val chipSelected: Color,
    val onChipSelected: Color,
    /** The one colour accent: delete actions and overdue tasks. */
    val destructive: Color,
    val destructiveBorder: Color,
    val destructiveMuted: Color,
    /** Thumb of a switch that is on. */
    val switchThumbOn: Color,
)

private fun hex(v: Long) = Color(0xFF000000 or v)
private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r, g, b, (a * 255).toInt())

val LightPalette = Palette(
    dark = false,
    bg = hex(0xf4f4f5),
    surface = hex(0xffffff),
    surfaceAlt = hex(0xf2f2f2),
    text = hex(0x000000),
    textMuted = hex(0x666666),
    textFaint = hex(0x7d7d7d),
    border = hex(0xe4e4e7),
    divider = hex(0xeaeaec),
    primary = hex(0x000000),
    primaryMuted = hex(0xededef),
    onPrimary = hex(0xffffff),
    disabled = hex(0xdcdcde),
    overlay = rgba(0, 0, 0, 0.35f),
    bar = hex(0xffffff),
    tonal = hex(0xe9e9eb),
    strong = hex(0x2e2e2e),
    onStrong = hex(0xffffff),
    chipSelected = hex(0xd9d9d9),
    onChipSelected = hex(0x000000),
    destructive = hex(0xc0392b),
    destructiveBorder = rgba(192, 57, 43, 0.40f),
    destructiveMuted = hex(0xfbeeec),
    switchThumbOn = hex(0xffffff),
)

val DarkPalette = Palette(
    dark = true,
    bg = hex(0x0b0b0b),
    surface = hex(0x18181a),
    surfaceAlt = hex(0x1e1e20),
    text = hex(0xffffff),
    textMuted = hex(0xb5b5b5),
    textFaint = hex(0x858585),
    border = hex(0x2e2e31),
    divider = hex(0x242427),
    primary = hex(0xffffff),
    primaryMuted = hex(0x2a2a2c),
    onPrimary = hex(0x000000),
    disabled = hex(0x333336),
    overlay = rgba(0, 0, 0, 0.72f),
    bar = hex(0x141414),
    tonal = hex(0x2a2a2c),
    strong = hex(0xd6d6d6),
    onStrong = hex(0x000000),
    chipSelected = hex(0x444446),
    onChipSelected = hex(0xffffff),
    destructive = hex(0xf28b82),
    destructiveBorder = rgba(242, 139, 130, 0.40f),
    destructiveMuted = hex(0x2c1d1c),
    // The thumb on the light grey track: the surface grey reads better than pure black.
    switchThumbOn = hex(0x18181a),
)

object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object Radius {
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 22.dp
    val pill = 999.dp
}

object TypeScale {
    val display = 34.sp
    val title = 22.sp
    val subtitle = 18.sp
    val body = 16.sp
    val label = 14.sp
    val caption = 12.sp
}

/** Content is centred and capped at this width on tablets and in landscape. */
val MaxContentWidth = 720.dp

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** Maps the palette onto every M3 role, so stock Material components match the custom ones. */
private fun Palette.toColorScheme(): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryMuted,
        onPrimaryContainer = text,
        secondary = strong,
        onSecondary = onStrong,
        secondaryContainer = chipSelected,
        onSecondaryContainer = onChipSelected,
        tertiary = strong,
        onTertiary = onStrong,
        tertiaryContainer = tonal,
        onTertiaryContainer = text,
        background = bg,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surfaceAlt,
        onSurfaceVariant = textMuted,
        surfaceTint = Color.Transparent,
        surfaceBright = surface,
        surfaceDim = bg,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = bar,
        surfaceContainerHigh = surface,
        surfaceContainerHighest = surfaceAlt,
        inverseSurface = strong,
        inverseOnSurface = onStrong,
        inversePrimary = onPrimary,
        outline = border,
        outlineVariant = divider,
        error = destructive,
        onError = onPrimary,
        errorContainer = destructiveMuted,
        onErrorContainer = destructive,
        scrim = Color.Black,
    )
}

private fun style(size: androidx.compose.ui.unit.TextUnit, weight: FontWeight, lineHeight: androidx.compose.ui.unit.TextUnit, letterSpacing: androidx.compose.ui.unit.TextUnit = 0.sp) =
    TextStyle(fontSize = size, fontWeight = weight, lineHeight = lineHeight, letterSpacing = letterSpacing)

/** The easy-total type scale (system font, heavy weights) mapped onto M3 roles. */
val BrainwaveTypography = Typography(
    displayLarge = style(TypeScale.display, FontWeight.ExtraBold, 40.sp, (-0.5).sp),
    displayMedium = style(30.sp, FontWeight.ExtraBold, 36.sp, (-0.5).sp),
    displaySmall = style(26.sp, FontWeight.ExtraBold, 32.sp, (-0.5).sp),
    headlineLarge = style(TypeScale.title, FontWeight.ExtraBold, 28.sp, (-0.5).sp),
    headlineMedium = style(20.sp, FontWeight.ExtraBold, 26.sp, (-0.3).sp),
    headlineSmall = style(TypeScale.subtitle, FontWeight.ExtraBold, 24.sp),
    titleLarge = style(TypeScale.subtitle, FontWeight.Bold, 24.sp),
    titleMedium = style(TypeScale.body, FontWeight.Bold, 22.sp),
    titleSmall = style(TypeScale.label, FontWeight.Bold, 20.sp),
    bodyLarge = style(TypeScale.body, FontWeight.Normal, 23.sp),
    bodyMedium = style(TypeScale.label, FontWeight.Normal, 20.sp),
    bodySmall = style(TypeScale.caption, FontWeight.Normal, 16.sp),
    labelLarge = style(TypeScale.label, FontWeight.Bold, 20.sp),
    labelMedium = style(TypeScale.caption, FontWeight.SemiBold, 16.sp),
    labelSmall = style(11.sp, FontWeight.SemiBold, 14.sp),
)

val BrainwaveShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.sm),
    small = RoundedCornerShape(Radius.sm),
    medium = RoundedCornerShape(Radius.md),
    large = RoundedCornerShape(Radius.lg),
    extraLarge = RoundedCornerShape(Radius.xl),
)

@Composable
fun BrainwaveTheme(dark: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkPalette else LightPalette
    MaterialTheme(colorScheme = c.toColorScheme(), typography = BrainwaveTypography, shapes = BrainwaveShapes) {
        CompositionLocalProvider(
            LocalPalette provides c,
            LocalIndication provides AlphaIndication,
            LocalTextSelectionColors provides TextSelectionColors(handleColor = c.text, backgroundColor = c.textFaint.copy(alpha = 0.4f)),
            content = content,
        )
    }
}
