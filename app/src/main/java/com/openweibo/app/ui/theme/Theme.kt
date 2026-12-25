package com.openweibo.app.ui.theme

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
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.openweibo.app.data.FontSizeScale
import com.openweibo.app.data.ThemePreset

@Immutable
data class AppPalette(
    val bg: Color,
    val chrome: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val surfaceRaised: Color,
    val glassSurface: Color,
    val glassBorder: Color,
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
    val scrim: Color,
    val isDark: Boolean = false
)

@Immutable
data class MorandiPresetSpec(
    val preset: ThemePreset,
    val swatchA: Color,
    val swatchB: Color,
    val lightPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val lightBg: Color,
    val lightSurfaceAlt: Color,
    val lightBorder: Color,
    val darkPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val darkBg: Color,
    val darkSurface: Color,
    val darkSurfaceAlt: Color,
    val darkSurfaceRaised: Color,
    val darkBorder: Color
)

object MorandiPresets {
    val specs: Map<ThemePreset, MorandiPresetSpec> = mapOf(
        ThemePreset.MistBlue to MorandiPresetSpec(
            preset = ThemePreset.MistBlue,
            swatchA = Color(0xFF5E819D),
            swatchB = Color(0xFFCBDCE8),
            lightPrimary = Color(0xFF5E819D),
            lightPrimaryContainer = Color(0xFFDCE7F0),
            lightOnPrimaryContainer = Color(0xFF284257),
            lightBg = Color(0xFFF0F4F8),
            lightSurfaceAlt = Color(0xFFF3F6FA),
            lightBorder = Color(0xFFDCE4EC),
            darkPrimary = Color(0xFF93B7D4),
            darkPrimaryContainer = Color(0xFF2B4256),
            darkOnPrimaryContainer = Color(0xFFDDEBF6),
            darkBg = Color(0xFF10151C),
            darkSurface = Color(0xFF18202B),
            darkSurfaceAlt = Color(0xFF202A38),
            darkSurfaceRaised = Color(0xFF273344),
            darkBorder = Color(0xFF313F52)
        ),
        ThemePreset.SageGreen to MorandiPresetSpec(
            preset = ThemePreset.SageGreen,
            swatchA = Color(0xFF648773),
            swatchB = Color(0xFFCDE0D4),
            lightPrimary = Color(0xFF648773),
            lightPrimaryContainer = Color(0xFFDCEDE3),
            lightOnPrimaryContainer = Color(0xFF254233),
            lightBg = Color(0xFFF1F5F2),
            lightSurfaceAlt = Color(0xFFF3F7F4),
            lightBorder = Color(0xFFDCE6DF),
            darkPrimary = Color(0xFF94BA9F),
            darkPrimaryContainer = Color(0xFF264032),
            darkOnPrimaryContainer = Color(0xFFDDF0E4),
            darkBg = Color(0xFF101714),
            darkSurface = Color(0xFF18221D),
            darkSurfaceAlt = Color(0xFF202D27),
            darkSurfaceRaised = Color(0xFF27362F),
            darkBorder = Color(0xFF30423A)
        ),
        ThemePreset.WarmOat to MorandiPresetSpec(
            preset = ThemePreset.WarmOat,
            swatchA = Color(0xFFA67F5B),
            swatchB = Color(0xFFE8D8C8),
            lightPrimary = Color(0xFF9E7754),
            lightPrimaryContainer = Color(0xFFF2E6DA),
            lightOnPrimaryContainer = Color(0xFF4A331F),
            lightBg = Color(0xFFF6F3EE),
            lightSurfaceAlt = Color(0xFFF8F5F0),
            lightBorder = Color(0xFFE7DFD5),
            darkPrimary = Color(0xFFD6B48C),
            darkPrimaryContainer = Color(0xFF473726),
            darkOnPrimaryContainer = Color(0xFFF6E8D8),
            darkBg = Color(0xFF161310),
            darkSurface = Color(0xFF201C18),
            darkSurfaceAlt = Color(0xFF2A241F),
            darkSurfaceRaised = Color(0xFF332D27),
            darkBorder = Color(0xFF423A32)
        ),
        ThemePreset.BlushRose to MorandiPresetSpec(
            preset = ThemePreset.BlushRose,
            swatchA = Color(0xFFB27583),
            swatchB = Color(0xFFF0D8DE),
            lightPrimary = Color(0xFFB27583),
            lightPrimaryContainer = Color(0xFFF3DFE4),
            lightOnPrimaryContainer = Color(0xFF562C37),
            lightBg = Color(0xFFF7F2F4),
            lightSurfaceAlt = Color(0xFFF9F4F6),
            lightBorder = Color(0xFFE9DDE1),
            darkPrimary = Color(0xFFDCA2B0),
            darkPrimaryContainer = Color(0xFF4F2B35),
            darkOnPrimaryContainer = Color(0xFFF9E4EA),
            darkBg = Color(0xFF171215),
            darkSurface = Color(0xFF221A1F),
            darkSurfaceAlt = Color(0xFF2C2228),
            darkSurfaceRaised = Color(0xFF362A31),
            darkBorder = Color(0xFF463740)
        ),
        ThemePreset.TwilightViolet to MorandiPresetSpec(
            preset = ThemePreset.TwilightViolet,
            swatchA = Color(0xFF7B6FA0),
            swatchB = Color(0xFFDDD8EE),
            lightPrimary = Color(0xFF776A9C),
            lightPrimaryContainer = Color(0xFFE8E3F4),
            lightOnPrimaryContainer = Color(0xFF332A4D),
            lightBg = Color(0xFFF3F2F7),
            lightSurfaceAlt = Color(0xFFF5F4F9),
            lightBorder = Color(0xFFE1DFEC),
            darkPrimary = Color(0xFFB5A9DC),
            darkPrimaryContainer = Color(0xFF362E52),
            darkOnPrimaryContainer = Color(0xFFEBE6FA),
            darkBg = Color(0xFF13121A),
            darkSurface = Color(0xFF1C1A26),
            darkSurfaceAlt = Color(0xFF242232),
            darkSurfaceRaised = Color(0xFF2D2A3D),
            darkBorder = Color(0xFF3B3850)
        )
    )

    fun swatchFor(preset: ThemePreset): Pair<Color, Color> =
        specs[preset]?.let { it.swatchA to it.swatchB }
            ?: (Color(0xFF5E819D) to Color(0xFFB5A9DC))
}

private val FallbackDarkPalette = AppPalette(
    bg = Color(0xFF101318),
    chrome = Color(0xFF151920),
    surface = Color(0xFF1A1F28),
    surfaceAlt = Color(0xFF222834),
    surfaceRaised = Color(0xFF282F3D),
    glassSurface = Color(0xD61A1F28),
    glassBorder = Color(0x26FFFFFF),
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
    scrim = Color(0xB3000000),
    isDark = true
)

private fun ColorScheme.toAppPalette(darkTheme: Boolean): AppPalette = AppPalette(
    bg = if (darkTheme) background else surfaceContainerLow,
    chrome = if (darkTheme) surfaceContainerLow else surfaceContainerLowest,
    surface = if (darkTheme) surfaceContainer else surfaceContainerLowest,
    surfaceAlt = if (darkTheme) surfaceContainerHigh else surfaceContainer,
    surfaceRaised = if (darkTheme) surfaceContainerHighest else surfaceContainerHigh,
    glassSurface = if (darkTheme) surfaceContainer.copy(alpha = 0.84f) else Color.White.copy(alpha = 0.84f),
    glassBorder = if (darkTheme) Color.White.copy(alpha = 0.14f) else outlineVariant.copy(alpha = 0.62f),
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
    scrim = scrim.copy(alpha = if (darkTheme) 0.72f else 0.45f),
    isDark = darkTheme
)

private fun MorandiPresetSpec.toColorScheme(darkTheme: Boolean): ColorScheme = if (darkTheme) {
    darkColorScheme(
        primary = darkPrimary,
        onPrimary = Color(0xFF131922),
        primaryContainer = darkPrimaryContainer,
        onPrimaryContainer = darkOnPrimaryContainer,
        secondary = darkPrimary.copy(alpha = 0.85f),
        onSecondary = Color(0xFF131922),
        tertiary = Color(0xFFF2C172),
        background = darkBg,
        onBackground = Color(0xFFE8ECF2),
        surface = darkSurface,
        onSurface = Color(0xFFE8ECF2),
        surfaceVariant = darkSurfaceAlt,
        onSurfaceVariant = Color(0xFFA6B0C0),
        surfaceContainerLowest = darkBg,
        surfaceContainerLow = darkBg,
        surfaceContainer = darkSurface,
        surfaceContainerHigh = darkSurfaceAlt,
        surfaceContainerHighest = darkSurfaceRaised,
        outline = Color(0xFF8A95A5),
        outlineVariant = darkBorder,
        error = Color(0xFFE3949E),
        errorContainer = Color(0xFF4A2026),
        onError = Color(0xFF3E0F15)
    )
} else {
    lightColorScheme(
        primary = lightPrimary,
        onPrimary = Color.White,
        primaryContainer = lightPrimaryContainer,
        onPrimaryContainer = lightOnPrimaryContainer,
        secondary = lightPrimary.copy(alpha = 0.85f),
        onSecondary = Color.White,
        tertiary = Color(0xFFD9953C),
        background = lightBg,
        onBackground = Color(0xFF1E242B),
        surface = Color.White,
        onSurface = Color(0xFF1E242B),
        surfaceVariant = lightSurfaceAlt,
        onSurfaceVariant = Color(0xFF5D6774),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = lightBg,
        surfaceContainer = lightSurfaceAlt,
        surfaceContainerHigh = Color.White,
        surfaceContainerHighest = lightBorder,
        outline = Color(0xFF727D8C),
        outlineVariant = lightBorder,
        error = Color(0xFFC25C68),
        errorContainer = Color(0xFFF9E1E4),
        onError = Color.White
    )
}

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
    themePreset: ThemePreset = ThemePreset.Dynamic,
    fontSizeScale: FontSizeScale = FontSizeScale.Standard,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = baseDensity.fontScale * fontSizeScale.scale
    )
    val morandi = MorandiPresets.specs[themePreset]
    val scheme = if (morandi != null) {
        morandi.toColorScheme(darkTheme)
    } else if (darkTheme) {
        dynamicDarkColorScheme(context)
    } else {
        dynamicLightColorScheme(context)
    }
    val palette = scheme.toAppPalette(darkTheme)

    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            content = content
        )
    }
}
