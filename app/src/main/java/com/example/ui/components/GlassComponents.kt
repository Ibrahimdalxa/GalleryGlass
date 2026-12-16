package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGlassColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import kotlin.math.min

/**
 * Core Apple-inspired "Liquid Glass" Surface Composable (zero-jitter optical architecture).
 *
 * Design & Performance Engineering:
 * 1. Real backdrop blur via `dev.chrisbanes.haze` on Android 12+ (API 31+) with `noiseFactor = 0f`
 *    to completely eliminate shader shimmer/jitter over scrolling grids and live video playback.
 * 2. Stable `HazeStyle` that is decoupled from per-frame interactive animations (`overlayTint` is
 *    rendered in a lightweight draw layer instead of mutating `HazeStyle.tint` and thrashing RenderEffects).
 * 3. Single zero-allocation `Modifier.drawWithCache` optical pass using actual measured `size`:
 *    - Crystal-clear translucent lens body with subtle top meniscus sheen and bottom bounce glow
 *    - Dual-catchlight Apple Liquid Glass specular rim (luminous top-left catchlight, cool prismatic
 *      refraction mid-band, and subtle opposing bottom-right catchlight)
 *    - Delicate recessed inner top-edge highlight that mathematically conforms to pills & circles.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    shape: Shape = RoundedCornerShape(28.dp),
    cornerRadiusDp: Dp = 28.dp,
    blurRadius: Dp = 24.dp,
    tintOverride: Color? = null,
    overlayTint: Color = Color.Transparent,
    accentGlowColor: Color? = null,
    shadowElevation: Dp = 14.dp,
    borderWidth: Dp = 0.75.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val glassColors = LocalGlassColors.current
    val supportsRealBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null
    val overlayTintState = rememberUpdatedState(overlayTint)

    val stableBlurTint = when {
        tintOverride != null && supportsRealBlur -> Color.Transparent
        tintOverride != null -> tintOverride
        supportsRealBlur -> glassColors.glassTint
        else -> glassColors.glassStrongTint
    }

    // Keep HazeStyle completely stable (noiseFactor = 0f eliminates grain shimmer/jitter)
    val hazeStyle = remember(stableBlurTint, blurRadius) {
        HazeStyle(
            tint = stableBlurTint,
            blurRadius = blurRadius,
            noiseFactor = 0f
        )
    }

    val blurModifier = if (hazeState != null) {
        Modifier.hazeChild(
            state = hazeState,
            shape = shape,
            style = hazeStyle
        )
    } else {
        Modifier
    }

    val shadowModifier = if (shadowElevation > 0.dp) {
        Modifier.shadow(
            elevation = shadowElevation,
            shape = shape,
            ambientColor = (accentGlowColor ?: Color.Black).copy(alpha = if (glassColors.isDark) 0.24f else 0.12f),
            spotColor = Color.Black.copy(alpha = if (glassColors.isDark) 0.36f else 0.15f)
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(shadowModifier)
            .clip(shape)
            .then(blurModifier)
            .drawWithCache {
                val maxPossibleRadius = min(size.width, size.height) * 0.5f
                val cornerPx = min(cornerRadiusDp.toPx(), maxPossibleRadius).coerceAtLeast(0f)
                val cornerRadius = CornerRadius(cornerPx, cornerPx)
                val strokePx = borderWidth.toPx()
                val halfStroke = strokePx * 0.5f

                // 1. Authentic visionOS subtle translucent fill (or explicit dark frosted tintOverride)
                val lensFillBrush = if (glassColors.isDark) {
                    if (tintOverride != null) {
                        val topSheen = Color(
                            red = tintOverride.red + (1f - tintOverride.red) * 0.04f,
                            green = tintOverride.green + (1f - tintOverride.green) * 0.04f,
                            blue = tintOverride.blue + (1f - tintOverride.blue) * 0.04f,
                            alpha = tintOverride.alpha
                        )
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to topSheen,
                                0.28f to tintOverride,
                                1.0f to tintOverride
                            ),
                            startY = 0f,
                            endY = size.height
                        )
                    } else {
                        val topSheen = Color.White.copy(alpha = if (supportsRealBlur) 0.08f else 0.12f)
                        val centerLens = if (supportsRealBlur) {
                            Color(0x0E0B1324)
                        } else {
                            stableBlurTint
                        }
                        val bottomBounce = (accentGlowColor ?: Color.White).copy(
                            alpha = if (supportsRealBlur) 0.04f else 0.08f
                        )
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to topSheen,
                                0.35f to centerLens,
                                1.0f to bottomBounce
                            ),
                            startY = 0f,
                            endY = size.height
                        )
                    }
                } else {
                    val topSheen = Color.White.copy(alpha = if (supportsRealBlur) 0.70f else 0.90f)
                    val centerLens = Color.White.copy(alpha = if (supportsRealBlur) 0.35f else 0.75f)
                    val bottomBounce = (accentGlowColor ?: Color(0xFFE2E8F0)).copy(
                        alpha = if (supportsRealBlur) 0.20f else 0.40f
                    )
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to topSheen,
                            0.4f to centerLens,
                            1.0f to bottomBounce
                        ),
                        startY = 0f,
                        endY = size.height
                    )
                }

                // 2. Hairline specular rim (rgba(255,255,255,0.15) fading to rgba(255,255,255,0.03))
                val outerRimBrush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to Color.White.copy(alpha = if (glassColors.isDark) 0.16f else 0.85f),
                        0.5f to (accentGlowColor?.copy(alpha = 0.25f) ?: Color.White.copy(alpha = if (glassColors.isDark) 0.08f else 0.40f)),
                        1.0f to Color.White.copy(alpha = if (glassColors.isDark) 0.03f else 0.20f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )

                // 3. Soft recessed top-meniscus inner highlight (simulates curved liquid glass thickness)
                val innerMeniscusBrush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to glassColors.innerHighlight,
                        0.34f to glassColors.innerHighlight.copy(alpha = 0.08f),
                        0.55f to Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height
                )

                val innerInset = strokePx + 0.6.dp.toPx()
                val innerRadiusPx = (cornerPx - innerInset).coerceAtLeast(0f)
                val innerCornerRadius = CornerRadius(innerRadiusPx, innerRadiusPx)
                val innerSize = Size(
                    width = (size.width - innerInset * 2f).coerceAtLeast(0f),
                    height = (size.height - innerInset * 2f).coerceAtLeast(0f)
                )
                val outerSize = Size(
                    width = (size.width - strokePx).coerceAtLeast(0f),
                    height = (size.height - strokePx).coerceAtLeast(0f)
                )
                val innerStroke = Stroke(width = 1.dp.toPx())
                val outerStroke = Stroke(width = strokePx)

                onDrawWithContent {
                    // Base optical refraction tint
                    drawRoundRect(
                        brush = lensFillBrush,
                        cornerRadius = cornerRadius
                    )
                    val currentOverlay = overlayTintState.value
                    if (currentOverlay.alpha > 0.001f) {
                        drawRoundRect(
                            color = currentOverlay,
                            cornerRadius = cornerRadius
                        )
                    }

                    // Foreground content inside the glass vessel
                    drawContent()

                    // Soft recessed liquid glass meniscus sheen along the top interior arc
                    if (innerSize.width > 0f && innerSize.height > 0f) {
                        drawRoundRect(
                            brush = innerMeniscusBrush,
                            topLeft = Offset(innerInset, innerInset),
                            size = innerSize,
                            cornerRadius = innerCornerRadius,
                            style = innerStroke
                        )
                    }

                    // Crisp outer specular rim catchlight
                    if (strokePx > 0f && outerSize.width > 0f && outerSize.height > 0f) {
                        drawRoundRect(
                            brush = outerRimBrush,
                            topLeft = Offset(halfStroke, halfStroke),
                            size = outerSize,
                            cornerRadius = cornerRadius,
                            style = outerStroke
                        )
                    }
                }
            },
        contentAlignment = contentAlignment
    ) {
        CompositionLocalProvider(LocalContentColor provides glassColors.textPrimary) {
            content()
        }
    }
}

/**
 * Interactive pill-shaped Liquid Glass Button with silky spring press physics
 * (scale down to 0.95f + specular brightness flash without recreating backdrop blur).
 * Meets 48.dp minimum touch target size.
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    enabled: Boolean = true,
    isSelected: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    shape: Shape = CircleShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
    enforceMinTouchTarget: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val glassColors = LocalGlassColors.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glass_button_scale"
    )

    val brightnessOverlayAlpha by animateFloatAsState(
        targetValue = when {
            isPressed && enabled -> 0.22f
            isSelected -> 0.12f
            else -> 0f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "glass_button_brightness"
    )

    // Animated selection tint is applied via lightweight overlayTint, NOT HazeStyle.tint,
    // so tapping/selecting never rebuilds the GPU RenderEffect!
    val dynamicOverlayTint by animateColorAsState(
        targetValue = if (isSelected) {
            accentColor.copy(alpha = if (glassColors.isDark) 0.28f else 0.20f)
        } else {
            Color.Transparent
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "glass_button_overlay_tint"
    )

    GlassSurface(
        modifier = modifier
            .then(if (enforceMinTouchTarget) Modifier.minimumInteractiveComponentSize() else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.48f
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        hazeState = hazeState,
        shape = shape,
        cornerRadiusDp = 28.dp,
        overlayTint = dynamicOverlayTint,
        accentGlowColor = if (isSelected || isPressed) accentColor else null,
        shadowElevation = if (hazeState != null) (if (isSelected) 10.dp else 6.dp) else 0.dp,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    if (brightnessOverlayAlpha > 0.001f) {
                        drawRect(Color.White.copy(alpha = brightnessOverlayAlpha))
                    }
                }
        )
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

/**
 * Circular Liquid Glass Icon Button with spring press scale + specular flash.
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    isActive: Boolean = false,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    iconTint: Color? = null,
    buttonSize: Dp = 48.dp,
    iconSize: Dp = 22.dp
) {
    val glassColors = LocalGlassColors.current
    val resolvedTint = iconTint ?: if (isActive) activeColor else glassColors.textPrimary

    GlassButton(
        onClick = onClick,
        modifier = modifier.size(buttonSize),
        hazeState = hazeState,
        isSelected = isActive,
        accentColor = activeColor,
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp),
        enforceMinTouchTarget = buttonSize >= 48.dp
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Lightweight solid translucent pill badge for repeating scrolling items (date headers, counts).
 * Uses a lightweight solid translucent fill (rgba(255, 255, 255, 0.06)) without backdrop-filter
 * so the GPU never has to re-blur dozens of items while scrolling.
 */
@Composable
fun GlassPillBadge(
    text: String,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState? = null,
    accentColor: Color? = null
) {
    val glassColors = LocalGlassColors.current
    val fillBg = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color(0x140F172A)
    }
    val hairlineBorder = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color(0x240F172A)
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(fillBg)
            .border(width = 0.5.dp, color = hairlineBorder, shape = CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            ),
            color = accentColor ?: glassColors.textSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Immediate conditional mount wrapper for floating frosted-glass dropdowns, popups, and modals.
 * Avoids exit opacity/scale transitions over `hazeChild` so no `RenderNode` blur square can linger
 * on the GPU compositor when closed.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun GlassPopupReveal(
    visible: Boolean,
    modifier: Modifier = Modifier,
    initialScale: Float = 0.93f,
    transformOrigin: TransformOrigin = TransformOrigin.Center,
    content: @Composable BoxScope.() -> Unit
) {
    if (!visible) return
    Box(
        modifier = modifier,
        content = content
    )
}

/**
 * Haze source modifier that observes `state.areas.size` in the draw scope so `Haze 0.7.3`
 * always invalidates and clears detached blur rectangles immediately when an overlay closes
 * while other `hazeChild` surfaces (like header bars or bottom dock) remain mounted.
 */
fun Modifier.hazeClean(state: HazeState): Modifier = this
    .drawWithContent {
        state.areas.size
        drawContent()
    }
    .haze(state = state)


