package com.openweibo.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class AppPalette(
    val bg: Color,
    val chrome: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val surfaceRaised: Color,
    val border: Color,
    val borderSoft: Color,
    val text: Color,
    val textDim: Color,
    val textFaint: Color,
    val accent: Color,
    val onAccent: Color,
    val success: Color,
    val danger: Color,
    val dangerSoft: Color,
    val onDanger: Color,
    val highlight: Color,
    val scrim: Color
)

private val FallbackDarkPalette = AppPalette(
    bg = Color(0xFF101318),
    chrome = Color(0xFF151920),
    surface = Color(0xFF1A1F28),
    surfaceAlt = Color(0xFF222834),
    surfaceRaised = Color(0xFF282F3D),
    border = Color(0xFF333C4B),
    borderSoft = Color(0xFF242B37),
    text = Color(0xFFE6ECF5),
    textDim = Color(0xFFAAB4C4),
    textFaint = Color(0xFF7B8698),
    accent = Color(0xFF8AB4F8),
    onAccent = Color(0xFF0A254E),
    success = Color(0xFF7ED99A),
    danger = Color(0xFFFFB4AB),
    dangerSoft = Color(0xFF4F1D1B),
    onDanger = Color(0xFF690005),
    highlight = Color(0xFFF6C26B),
    scrim = Color(0xB3000000)
)

private fun ColorScheme.toAppPalette(darkTheme: Boolean): AppPalette = AppPalette(
    bg = if (darkTheme) background else surfaceContainerLow,
    chrome = if (darkTheme) surfaceContainerLow else surfaceContainerLowest,
    surface = if (darkTheme) surfaceContainer else surfaceContainerLowest,
    surfaceAlt = if (darkTheme) surfaceContainerHigh else surfaceContainer,
    surfaceRaised = if (darkTheme) surfaceContainerHighest else surfaceContainerHigh,
    border = outlineVariant,
    borderSoft = outlineVariant.copy(alpha = if (darkTheme) 0.45f else 0.5f),
    text = onSurface,
    textDim = onSurfaceVariant,
    textFaint = onSurfaceVariant.copy(alpha = 0.7f),
    accent = primary,
    onAccent = onPrimary,
    success = if (darkTheme) Color(0xFF7ED99A) else Color(0xFF1F7A3E),
    danger = error,
    dangerSoft = errorContainer,
    onDanger = onError,
    highlight = tertiary,
    scrim = scrim.copy(alpha = if (darkTheme) 0.72f else 0.45f)
)

val LocalPalette = staticCompositionLocalOf { FallbackDarkPalette }

object AppTheme {
    val colors: AppPalette
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current
}

val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 15.5.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontFeatureSettings = "tnum"
    )
)

fun monoStyle(
    size: Number = 11,
    weight: FontWeight = FontWeight.Medium,
    letterSpacing: Double = 0.2
): TextStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.toFloat().sp,
    letterSpacing = letterSpacing.sp,
    fontFeatureSettings = "tnum"
)

@Composable
fun OpenWeiboTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scheme = if (darkTheme) {
        dynamicDarkColorScheme(context)
    } else {
        dynamicLightColorScheme(context)
    }
    val palette = scheme.toAppPalette(darkTheme)

    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            content = content
        )
    }
}
