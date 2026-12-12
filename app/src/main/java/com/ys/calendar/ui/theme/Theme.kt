package com.ys.calendar.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/**
 * One UI inspired design tokens.
 *
 * The palette is built by hand rather than generated from a seed: One UI keeps a
 * very particular relationship between the page, the card and the recessed
 * container (page slightly grey, card pure white, inner wells a touch darker),
 * and a tonal generator flattens exactly that contrast.
 */
@Immutable
data class YsColors(
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val page: Color,
    val card: Color,
    val well: Color,
    val wellStrong: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkFaint: Color,
    val hairline: Color,
    val sunday: Color,
    val saturday: Color,
    val holiday: Color,
    val isDark: Boolean,
)

private val Light = YsColors(
    accent = Color(0xFF3482FF),
    onAccent = Color.White,
    accentSoft = Color(0x1A3482FF),
    page = Color(0xFFF3F4F7),
    card = Color(0xFFFFFFFF),
    well = Color(0xFFEDEEF2),
    wellStrong = Color(0xFFE3E5EA),
    ink = Color(0xFF111318),
    inkMuted = Color(0xFF585C65),
    inkFaint = Color(0xFF858B95),
    hairline = Color(0xFFE6E7EC),
    sunday = Color(0xFFE0574F),
    saturday = Color(0xFF3B82F6),
    holiday = Color(0xFFE0574F),
    isDark = false,
)

private val Dark = YsColors(
    accent = Color(0xFF4C93FF),
    onAccent = Color(0xFF04121F),
    accentSoft = Color(0x294C93FF),
    page = Color(0xFF000000),
    card = Color(0xFF141518),
    well = Color(0xFF1E2024),
    wellStrong = Color(0xFF272A2F),
    ink = Color(0xFFF1F2F5),
    inkMuted = Color(0xFFB6BCC6),
    inkFaint = Color(0xFF8D94A0),
    hairline = Color(0xFF26282D),
    sunday = Color(0xFFFF7A70),
    saturday = Color(0xFF6FA8FF),
    holiday = Color(0xFFFF7A70),
    isDark = true,
)

/** Accent seeds offered on the Appearance page, in One UI order. */
val AccentSeeds: List<AccentOption> = listOf(
    AccentOption("Blue", Color(0xFF3482FF), Color(0xFF4C93FF)),
    AccentOption("Green", Color(0xFF12A150), Color(0xFF35C46F)),
    AccentOption("Mint", Color(0xFF00A19C), Color(0xFF33C2BD)),
    AccentOption("Purple", Color(0xFF7C5CFF), Color(0xFF9C82FF)),
    AccentOption("Pink", Color(0xFFE8457E), Color(0xFFFF6E9E)),
    AccentOption("Red", Color(0xFFE5484D), Color(0xFFFF6B6F)),
    AccentOption("Orange", Color(0xFFEE7B1A), Color(0xFFFF9642)),
    AccentOption("Yellow", Color(0xFFD9A500), Color(0xFFF2BE1F)),
    AccentOption("Graphite", Color(0xFF5A6472), Color(0xFF8A94A3)),
)

data class AccentOption(val name: String, val light: Color, val dark: Color)

val LocalYsColors = staticCompositionLocalOf { Light }

@Composable
fun YsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentIndex: Int = 0,
    useSystemAccent: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val seed = AccentSeeds.getOrElse(accentIndex) { AccentSeeds[0] }
    val base = if (darkTheme) Dark else Light

    val accent = when {
        useSystemAccent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            (if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
        darkTheme -> seed.dark
        else -> seed.light
    }
    val ys = base.copy(
        accent = accent,
        accentSoft = accent.copy(alpha = if (darkTheme) 0.22f else 0.12f),
        onAccent = if (darkTheme) readableOn(accent, dark = true) else Color.White,
    )

    val scheme: ColorScheme = if (darkTheme) {
        darkColorScheme(
            primary = ys.accent,
            onPrimary = ys.onAccent,
            primaryContainer = ys.accentSoft,
            onPrimaryContainer = ys.accent,
            secondary = ys.accent,
            onSecondary = ys.onAccent,
            background = ys.page,
            onBackground = ys.ink,
            surface = ys.card,
            onSurface = ys.ink,
            surfaceVariant = ys.well,
            onSurfaceVariant = ys.inkMuted,
            surfaceContainer = ys.card,
            surfaceContainerHigh = ys.well,
            surfaceContainerHighest = ys.wellStrong,
            outline = ys.hairline,
            outlineVariant = ys.hairline,
            error = ys.sunday,
        )
    } else {
        lightColorScheme(
            primary = ys.accent,
            onPrimary = ys.onAccent,
            primaryContainer = ys.accentSoft,
            onPrimaryContainer = ys.accent,
            secondary = ys.accent,
            onSecondary = ys.onAccent,
            background = ys.page,
            onBackground = ys.ink,
            surface = ys.card,
            onSurface = ys.ink,
            surfaceVariant = ys.well,
            onSurfaceVariant = ys.inkMuted,
            surfaceContainer = ys.card,
            surfaceContainerHigh = ys.well,
            surfaceContainerHighest = ys.wellStrong,
            outline = ys.hairline,
            outlineVariant = ys.hairline,
            error = ys.sunday,
        )
    }

    CompositionLocalProvider(LocalYsColors provides ys) {
        MaterialTheme(
            colorScheme = scheme,
            typography = YsTypography,
            shapes = YsShapes,
            content = content,
        )
    }
}

/** Picks black or white text for an accent fill, weighted for One UI's contrast. */
fun readableOn(color: Color, dark: Boolean): Color {
    val luminance = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
    return if (luminance > 0.62f) Color(0xFF10131A) else Color.White
}

/** Blend helper used for tonal containers. */
fun Color.mix(other: Color, ratio: Float): Color {
    val r = ratio.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * r,
        green = green + (other.green - green) * r,
        blue = blue + (other.blue - blue) * r,
        alpha = alpha + (other.alpha - alpha) * r,
    )
}

fun Color.lighten(amount: Float): Color = mix(Color.White, amount)
fun Color.darken(amount: Float): Color = mix(Color.Black, amount)

/** Rough perceptual distance, used to pick a legible ink for arbitrary event colours. */
fun Color.contrastInk(dark: Boolean): Color {
    val l = 0.2126f * red + 0.7152f * green + 0.0722f * blue
    val target = if (dark) 0.45f else 0.68f
    return if (abs(l - target) > 0.25f && l < target) Color.White else Color(0xFF14161B)
}

private val Sans = FontFamily.Default

val YsTypography = Typography(
    displayLarge = TextStyle(fontFamily = Sans, fontSize = 35.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    displayMedium = TextStyle(fontFamily = Sans, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontFamily = Sans, fontSize = 27.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = Sans, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = Sans, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = Sans, fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontFamily = Sans, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontFamily = Sans, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = Sans, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontFamily = Sans, fontSize = 15.5.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontFamily = Sans, fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontFamily = Sans, fontSize = 15.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = Sans, fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = Sans, fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
)

val YsShapes = androidx.compose.material3.Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
)
