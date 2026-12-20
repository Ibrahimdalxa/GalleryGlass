/*
From Uiverse.io by chase2k25 - https://uiverse.io/chase2k25/slimy-chipmunk-97
MIT License, Copyright (c) chase2k25 (chandu.exe)
*/

package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.BerkshireSwashFamily
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeChild

/**
 * Exact elastic glider timing curve from the Uiverse.io glass-radio-group component:
 * `cubic-bezier(0.37, 1.95, 0.66, 0.56)` over 500ms.
 */
val GlassGliderEasing = CubicBezierEasing(0.37f, 1.95f, 0.66f, 0.56f)

/**
 * Visual gradient + glow preset for a single option inside [GlassRadioGroup].
 */
@Immutable
data class GlassRadioGliderStyle(
    val gradientStart: Color,
    val gradientEnd: Color,
    val outerGlow: Color,
    val innerGlow: Color
)

object GlassRadioPresets {
    val Silver = GlassRadioGliderStyle(
        gradientStart = Color(0x55C0C0C0),
        gradientEnd = Color(0xFFE0E0E0),
        outerGlow = Color(0x80C0C0C0),
        innerGlow = Color(0x66FFFFFF)
    )
    val Gold = GlassRadioGliderStyle(
        gradientStart = Color(0x55FFD700),
        gradientEnd = Color(0xFFFFCC00),
        outerGlow = Color(0x80FFD700),
        innerGlow = Color(0x66FFEB96)
    )
    val Platinum = GlassRadioGliderStyle(
        gradientStart = Color(0x55D0E7FF),
        gradientEnd = Color(0xFFA0D8FF),
        outerGlow = Color(0x80A0D8FF),
        innerGlow = Color(0x66C8F0FF)
    )

    val DefaultOrder = listOf(Silver, Gold, Platinum)
}

@Immutable
data class GlassRadioOption<T>(
    val value: T,
    val label: String,
    val style: GlassRadioGliderStyle = GlassRadioPresets.Silver,
    val testTag: String? = null
)

/**
 * Scoped Compose adaptation of Uiverse.io `glass-radio-group` (`slimy-chipmunk-97`):
 * - Translucent frosted container (`rgba(255, 255, 255, 0.06)`) with backdrop blur and
 *   dual inset top-left white / bottom-right dark specular highlights.
 * - Elastic sliding `glass-glider` using `cubic-bezier(0.37, 1.95, 0.66, 0.56)` (500ms) on GPU
 *   `translationX` for zero-relayout frame-locked motion.
 * - Smooth 400ms gradient & luminous glow transitions + 300ms label color transitions.
 * - Enforces >= 48.dp touch target height for Android accessibility.
 */
@Composable
fun <T> GlassRadioGroup(
    options: List<GlassRadioOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    cornerRadius: Dp = 16.dp,
    minHeight: Dp = 48.dp,
    gliderEasing: CubicBezierEasing = GlassGliderEasing,
    gliderDurationMs: Int = 500,
    semanticRole: Role = Role.RadioButton
) {
    if (options.isEmpty()) return

    val glassColors = LocalGlassColors.current
    val density = LocalDensity.current
    val selectedIndex = options.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)
    val activeOption = options[selectedIndex]
    val shape: Shape = RoundedCornerShape(cornerRadius)

    val containerBg = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color(0x140F172A)
    }

    val hazeStyle = remember(containerBg) {
        HazeStyle(
            tint = Color.Transparent,
            blurRadius = 12.dp,
            noiseFactor = 0f
        )
    }

    val blurModifier = if (hazeState != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        Modifier.hazeChild(
            state = hazeState,
            shape = shape,
            style = hazeStyle
        )
    } else {
        Modifier
    }

    // Smooth 400ms ease-in-out transitions for glider gradient and luminous shadow
    val animatedStart by animateColorAsState(
        targetValue = activeOption.style.gradientStart,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "glass_glider_start"
    )
    val animatedEnd by animateColorAsState(
        targetValue = activeOption.style.gradientEnd,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "glass_glider_end"
    )
    val animatedOuterGlow by animateColorAsState(
        targetValue = activeOption.style.outerGlow,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "glass_glider_outer_glow"
    )
    val animatedInnerGlow by animateColorAsState(
        targetValue = activeOption.style.innerGlow,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "glass_glider_inner_glow"
    )

    BoxWithConstraints(
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.15f),
                spotColor = Color.Black.copy(alpha = 0.20f)
            )
            .clip(shape)
            .then(blurModifier)
            .background(containerBg)
            .drawWithCache {
                val radiusPx = cornerRadius.toPx()
                val cr = CornerRadius(radiusPx, radiusPx)
                val insetBrush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to Color.White.copy(alpha = if (glassColors.isDark) 0.20f else 0.55f),
                        0.5f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = if (glassColors.isDark) 0.30f else 0.12f)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                val strokeWidth = 1.dp.toPx()
                val halfStroke = strokeWidth * 0.5f
                onDrawWithContent {
                    drawContent()
                    drawRoundRect(
                        brush = insetBrush,
                        topLeft = Offset(halfStroke, halfStroke),
                        size = Size(
                            (size.width - strokeWidth).coerceAtLeast(0f),
                            (size.height - strokeWidth).coerceAtLeast(0f)
                        ),
                        cornerRadius = cr,
                        style = Stroke(width = strokeWidth)
                    )
                }
            }
            .heightIn(min = minHeight)
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val optionWidthDp = maxWidth / options.size
        val optionWidthPx = totalWidthPx / options.size.toFloat()

        // GPU-only translationX animation with elastic cubic-bezier(0.37, 1.95, 0.66, 0.56)
        val gliderX by animateFloatAsState(
            targetValue = selectedIndex * optionWidthPx,
            animationSpec = tween(
                durationMillis = gliderDurationMs,
                easing = gliderEasing
            ),
            label = "glass_glider_translation_x"
        )

        // Glider pill layer (z-index 1)
        Box(
            modifier = Modifier.matchParentSize()
        ) {
            Box(
                modifier = Modifier
                    .width(optionWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = gliderX
                        clip = false
                    }
                    .drawBehind {
                        val radiusPx = cornerRadius.toPx()
                        val cr = CornerRadius(radiusPx, radiusPx)
                        // Outer soft ambient glow (0 0 18px)
                        drawRoundRect(
                            color = animatedOuterGlow.copy(alpha = animatedOuterGlow.alpha * 0.45f),
                            topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                            size = Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
                            cornerRadius = CornerRadius(radiusPx + 3.dp.toPx(), radiusPx + 3.dp.toPx())
                        )
                        // 135deg linear gradient fill
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(animatedStart, animatedEnd),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            ),
                            cornerRadius = cr
                        )
                        // Inset luminous specular rim (0 0 10px inset)
                        val strokePx = 1.5.dp.toPx()
                        drawRoundRect(
                            color = animatedInnerGlow,
                            topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                            size = Size(
                                (size.width - strokePx).coerceAtLeast(0f),
                                (size.height - strokePx).coerceAtLeast(0f)
                            ),
                            cornerRadius = cr,
                            style = Stroke(width = strokePx)
                        )
                    }
            )
        }

        // Interactive options row (z-index 2)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { option ->
                val isSelected = option.value == selectedValue
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()

                val labelColor by animateColorAsState(
                    targetValue = when {
                        isSelected -> Color.White
                        isPressed -> Color.White
                        glassColors.isDark -> Color(0xFFE5E5E5).copy(alpha = 0.80f)
                        else -> glassColors.textPrimary.copy(alpha = 0.72f)
                    },
                    animationSpec = tween(durationMillis = 300, easing = EaseInOut),
                    label = "glass_radio_label_${option.label}"
                )

                val pressScale by animateFloatAsState(
                    targetValue = if (isPressed) 0.96f else 1f,
                    animationSpec = tween(durationMillis = 120),
                    label = "glass_radio_scale_${option.label}"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = minHeight)
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clip(shape)
                        .semantics {
                            selected = isSelected
                            role = semanticRole
                            contentDescription = option.label
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelect(option.value) }
                        )
                        .then(if (option.testTag != null) Modifier.testTag(option.testTag) else Modifier)
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        color = labelColor,
                        style = androidx.compose.material3.MaterialTheme.typography.labelLarge.copy(
                            fontFamily = BerkshireSwashFamily,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.2.sp,
                            shadow = if (isSelected) {
                                androidx.compose.ui.graphics.Shadow(
                                    color = Color.Black.copy(alpha = 0.42f),
                                    offset = Offset(0f, 1f),
                                    blurRadius = 4f
                                )
                            } else null
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
