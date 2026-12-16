package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class GlassThemeColors(
    val isDark: Boolean,
    val glassTint: Color,
    val glassStrongTint: Color,
    val borderTopLeft: Color,
    val borderBottomRight: Color,
    val innerHighlight: Color,
    val ambientGlowDefault: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

val LocalGlassColors = staticCompositionLocalOf {
    GlassThemeColors(
        isDark = true,
        glassTint = GlassSurfaceDark,
        glassStrongTint = Color(0xB8111829),
        borderTopLeft = GlassBorderTopLeftDark,
        borderBottomRight = GlassBorderBottomRightDark,
        innerHighlight = GlassHighlightDark,
        ambientGlowDefault = PrismCyan,
        textPrimary = TextPrimaryDark,
        textSecondary = TextSecondaryDark
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = PrismCyan,
    secondary = PrismViolet,
    tertiary = PrismRose,
    background = DeepObsidian,
    surface = DeepSlate,
    onPrimary = DeepObsidian,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = TextPrimaryDark,
    onSurface = TextPrimaryDark,
    onSurfaceVariant = TextSecondaryDark
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    secondary = Color(0xFF7E22CE),
    tertiary = PrismRose,
    background = CrispAlabaster,
    surface = SoftPorcelain,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = TextPrimaryLight,
    onSurface = TextPrimaryLight,
    onSurfaceVariant = TextSecondaryLight
)

val GlassShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun GlassbookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val glassColors = if (darkTheme) {
        GlassThemeColors(
            isDark = true,
            glassTint = GlassSurfaceDark,
            glassStrongTint = Color(0xB8111829),
            borderTopLeft = GlassBorderTopLeftDark,
            borderBottomRight = GlassBorderBottomRightDark,
            innerHighlight = GlassHighlightDark,
            ambientGlowDefault = PrismCyan,
            textPrimary = TextPrimaryDark,
            textSecondary = TextSecondaryDark
        )
    } else {
        GlassThemeColors(
            isDark = false,
            glassTint = GlassSurfaceLight,
            glassStrongTint = Color(0xD4F8FAFF),
            borderTopLeft = GlassBorderTopLeftLight,
            borderBottomRight = GlassBorderBottomRightLight,
            innerHighlight = GlassHighlightLight,
            ambientGlowDefault = PrismViolet,
            textPrimary = TextPrimaryLight,
            textSecondary = TextSecondaryLight
        )
    }

    CompositionLocalProvider(LocalGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = GlassShapes,
            content = content
        )
    }
}
