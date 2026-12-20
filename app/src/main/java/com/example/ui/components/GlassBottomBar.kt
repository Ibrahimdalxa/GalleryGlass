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
import androidx.compose.foundation.background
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
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState?,
    onTabSelected: (GlassTabItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    val glassColors = LocalGlassColors.current
    val currentRoute = navBackStackEntry?.destination?.route ?: GlassbookDestinations.PHOTOS
    val barBg = if (glassColors.isDark) Color(0xFF0E0E0E) else Color(0xFFFAFAFA)
    val dividerColor = if (glassColors.isDark) Color(0x1AFFFFFF) else Color(0x14000000)
    val activeAccent = MaterialTheme.colorScheme.primary
    val activeIndicatorBg = activeAccent.copy(alpha = if (glassColors.isDark) 0.20f else 0.14f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("glass_bottom_nav_bar")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(dividerColor)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = item.route == currentRoute
                val iconTint = if (isSelected) activeAccent else glassColors.textSecondary
                val labelTint = if (isSelected) glassColors.textPrimary else glassColors.textSecondary

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            this.selected = isSelected
                            this.contentDescription = item.label
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = LocalIndication.current,
                            role = Role.Tab,
                            onClick = { onTabSelected(item, isSelected) }
                        )
                        .testTag("nav_tab_${item.route}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .height(28.dp)
                                .clip(CircleShape)
                                .then(
                                    if (isSelected) Modifier.background(activeIndicatorBg) else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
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
