package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Semantic high-contrast accent helpers that automatically adapt between dark & light themes
data class ChenuxSemanticColors(
    val isDark: Boolean,
    val accentText: Color,
    val successText: Color,
    val warningText: Color,
    val errorText: Color,
    val disabledText: Color,
    val accentGlow: Color,
    val chipSelectedBg: Color,
    val chipSelectedText: Color,
    val inlineCodeBg: Color,
    val inlineCodeText: Color
)

private val DarkSemanticColors = ChenuxSemanticColors(
    isDark = true,
    accentText = CyanAccentTextDark,
    successText = EmeraldSuccess,
    warningText = AmberWarning,
    errorText = CoralError,
    disabledText = TextDisabledDark,
    accentGlow = NeonCyan,
    chipSelectedBg = Color(0xFF0E3A6E),
    chipSelectedText = Color(0xFFF0F9FF),
    inlineCodeBg = Color(0xFF102442),
    inlineCodeText = Color(0xFF7BF2FF)
)

private val LightSemanticColors = ChenuxSemanticColors(
    isDark = false,
    accentText = LightSecondary,
    successText = LightSuccess,
    warningText = LightWarning,
    errorText = LightError,
    disabledText = TextDisabledLight,
    accentGlow = LightPrimary,
    chipSelectedBg = Color(0xFF0052B8),
    chipSelectedText = Color.White,
    inlineCodeBg = Color(0xFFDAE8FA),
    inlineCodeText = Color(0xFF003B75)
)

val LocalChenuxColors = staticCompositionLocalOf { DarkSemanticColors }

private val ChenuxDarkColorScheme = darkColorScheme(
    primary = ElectricBlueBright,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0E3668),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = CyanAccentTextDark,
    onSecondary = Color(0xFF001F26),
    secondaryContainer = Color(0xFF0B3A4A),
    onSecondaryContainer = Color(0xFFD6FAFF),
    tertiary = CyberIndigo,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF232C68),
    onTertiaryContainer = Color(0xFFE3E7FF),
    background = VoidBlack,
    onBackground = TextPrimaryDark,
    surface = DeepNavy,
    onSurface = TextPrimaryDark,
    surfaceVariant = GlassSurface,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = MidnightSurface,
    surfaceContainerHigh = GlassSurface,
    surfaceContainerHighest = GlassSurfaceHigh,
    outline = GlassBorder,
    outlineVariant = Color(0xFF243656),
    error = CoralError,
    onError = Color(0xFF2A0404),
    errorContainer = Color(0xFF47161A),
    onErrorContainer = Color(0xFFFFD1CC)
)

private val ChenuxLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2E4FF),
    onPrimaryContainer = Color(0xFF001B3F),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC4ECF5),
    onSecondaryContainer = Color(0xFF00242E),
    tertiary = LightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCE0FF),
    onTertiaryContainer = Color(0xFF0A145A),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F9FE),
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = LightSurfaceHigh,
    outline = LightBorder,
    outlineVariant = Color(0xFFCAD8EB),
    error = LightError,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val ChenuxShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ChenuxTechTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ChenuxDarkColorScheme else ChenuxLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(LocalChenuxColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ChenuxTypography,
            shapes = ChenuxShapes,
            content = content
        )
    }
}
