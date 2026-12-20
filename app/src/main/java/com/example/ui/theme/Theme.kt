package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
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
        glassStrongTint = NeutralSurfaceDark,
        borderTopLeft = GlassBorderTopLeftDark,
        borderBottomRight = GlassBorderBottomRightDark,
        innerHighlight = Color.Transparent,
        ambientGlowDefault = NativeAccentDark,
        textPrimary = TextPrimaryDark,
        textSecondary = TextSecondaryDark
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = NativeAccentDark,
    secondary = NativeAccentDark,
    tertiary = MutedDestructive,
    background = DeepObsidian,
    surface = DeepSlate,
    surfaceVariant = NeutralSurfaceDark,
    onPrimary = Color(0xFF0B141F),
    onSecondary = Color(0xFF0B141F),
    onTertiary = Color.White,
    onBackground = TextPrimaryDark,
    onSurface = TextPrimaryDark,
    onSurfaceVariant = TextSecondaryDark
)

private val LightColorScheme = lightColorScheme(
    primary = NativeAccentLight,
    secondary = NativeAccentLight,
    tertiary = MutedDestructive,
    background = CrispAlabaster,
    surface = SoftPorcelain,
    surfaceVariant = NeutralSurfaceLight,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = TextPrimaryLight,
    onSurface = TextPrimaryLight,
    onSurfaceVariant = TextSecondaryLight
)

val GlassShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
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
            glassStrongTint = NeutralSurfaceDark,
            borderTopLeft = GlassBorderTopLeftDark,
            borderBottomRight = GlassBorderBottomRightDark,
            innerHighlight = Color.Transparent,
            ambientGlowDefault = NativeAccentDark,
            textPrimary = TextPrimaryDark,
            textSecondary = TextSecondaryDark
        )
    } else {
        GlassThemeColors(
            isDark = false,
            glassTint = GlassSurfaceLight,
            glassStrongTint = NeutralSurfaceLight,
            borderTopLeft = GlassBorderTopLeftLight,
            borderBottomRight = GlassBorderBottomRightLight,
            innerHighlight = Color.Transparent,
            ambientGlowDefault = NativeAccentLight,
            textPrimary = TextPrimaryLight,
            textSecondary = TextSecondaryLight
        )
    }

    CompositionLocalProvider(LocalGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = GlassShapes
        ) {
            ProvideTextStyle(value = Typography.bodyLarge, content = content)
        }
    }
}
