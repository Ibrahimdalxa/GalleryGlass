package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismCyan
import dev.chrisbanes.haze.HazeState

/**
 * Navigation route constants for Glassbook tabs.
 */
object GlassbookDestinations {
    const val PHOTOS = "photos"
    const val VIDEOS = "videos"
    const val ALBUMS = "albums"
    const val FAVORITES = "favorites"
    const val MUSIC = "music"
}

/**
 * Data class representing a single tab item in [GlassBottomBar].
 */
@Immutable
data class GlassTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val accentColor: Color = PrismCyan
)

/**
 * Reusable iOS 18 / visionOS styled Floating Bottom Navigation Bar (`GlassBottomBar`).
 *
 * Features:
 * - Max-width 360.dp centered floating dock with backdrop blur & saturation.
 * - GPU-only `translationX` indicator glide with silky spring physics (zero relayout per frame).
 * - Smooth animated icon & label color transitions + tactile press micro-interactions.
 */
@Composable
fun GlassBottomBar(
    items: List<GlassTabItem>,
    navBackStackEntry: NavBackStackEntry?,
    visible: Boolean,
    hazeState: HazeState?,
    onTabSelected: (GlassTabItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val density = LocalDensity.current
    val currentRoute = navBackStackEntry?.destination?.route ?: GlassbookDestinations.PHOTOS
    val selectedIndex = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val activeAccent = items.getOrNull(selectedIndex)?.accentColor ?: PrismCyan

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
            slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetY = { it }
            ),
        exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
            slideOutVertically(
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                targetOffsetY = { it }
            ),
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    // Dedicated hardware compositing layer (translateZ(0) / will-change)
                    clip = false
                },
            contentAlignment = Alignment.Center
        ) {
            GlassSurface(
                hazeState = if (visible) hazeState else null,
                shape = CircleShape,
                cornerRadiusDp = 34.dp,
                blurRadius = 16.dp,
                accentGlowColor = activeAccent,
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .testTag("glass_bottom_nav_bar")
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 5.dp)
                        .height(56.dp)
                ) {
                    val tabCount = items.size.coerceAtLeast(1)
                    val tabWidth = maxWidth / tabCount
                    val tabWidthPx = with(density) { tabWidth.toPx() }

                    // GPU-only spring sliding transition (no layout pass during animation)
                    val indicatorTranslationX by animateFloatAsState(
                        targetValue = tabWidthPx * selectedIndex,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = 340f
                        ),
                        label = "glass_tab_indicator_translation"
                    )

                    // Refined active pill with 5dp inner padding from top/bottom and soft inner specular highlight
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                translationX = indicatorTranslationX
                            }
                            .width(tabWidth)
                            .fillMaxHeight()
                            .padding(horizontal = 4.dp, vertical = 5.dp)
                            .clip(CircleShape)
                            .drawWithCache {
                                val radius = size.height * 0.5f
                                val cornerRadius = CornerRadius(radius, radius)
                                val fillBrush = Brush.verticalGradient(
                                    colorStops = if (glassColors.isDark) {
                                        arrayOf(
                                            0.0f to Color.White.copy(alpha = 0.16f),
                                            0.5f to activeAccent.copy(alpha = 0.14f),
                                            1.0f to Color.White.copy(alpha = 0.06f)
                                        )
                                    } else {
                                        arrayOf(
                                            0.0f to Color.White.copy(alpha = 0.90f),
                                            0.6f to Color.White.copy(alpha = 0.60f),
                                            1.0f to activeAccent.copy(alpha = 0.18f)
                                        )
                                    }
                                )
                                // Soft inner top specular highlight (rgba(255,255,255,0.1)) with zero outer stroke
                                val innerSheen = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (glassColors.isDark) 0.12f else 0.50f),
                                        Color.Transparent
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.5f
                                )
                                onDrawBehind {
                                    drawRoundRect(brush = fillBrush, cornerRadius = cornerRadius)
                                    drawRoundRect(brush = innerSheen, cornerRadius = cornerRadius)
                                }
                            }
                    )

                    // Row of tab items with tactile scale press effect & smooth color transitions
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEach { item ->
                            val isSelected = item.route == currentRoute
                            val interactionSource = remember { MutableInteractionSource() }
                            val isPressed by interactionSource.collectIsPressedAsState()

                            val tabScale by animateFloatAsState(
                                targetValue = if (isPressed) 0.92f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "tab_scale_${item.route}"
                            )

                            val iconTint by animateColorAsState(
                                targetValue = if (isSelected) {
                                    item.accentColor
                                } else if (glassColors.isDark) {
                                    Color.White.copy(alpha = 0.45f)
                                } else {
                                    glassColors.textSecondary.copy(alpha = 0.72f)
                                },
                                animationSpec = tween(durationMillis = 240),
                                label = "tab_icon_tint_${item.route}"
                            )

                            val labelTint by animateColorAsState(
                                targetValue = if (isSelected) {
                                    glassColors.textPrimary
                                } else if (glassColors.isDark) {
                                    Color.White.copy(alpha = 0.45f)
                                } else {
                                    glassColors.textSecondary.copy(alpha = 0.72f)
                                },
                                animationSpec = tween(durationMillis = 240),
                                label = "tab_label_tint_${item.route}"
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        scaleX = tabScale
                                        scaleY = tabScale
                                    }
                                    .clip(CircleShape)
                                    .semantics {
                                        this.selected = isSelected
                                        this.contentDescription = item.label
                                    }
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = LocalIndication.current,
                                        role = Role.Tab,
                                        onClick = { onTabSelected(item, isSelected) }
                                    )
                                    .testTag("nav_tab_${item.route}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(
                                        space = 2.dp,
                                        alignment = Alignment.CenterVertically
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = null,
                                        tint = iconTint,
                                        modifier = Modifier.size(20.dp)
                                    )

                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 10.sp,
                                            lineHeight = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = labelTint,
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
            }
        }
    }
}
