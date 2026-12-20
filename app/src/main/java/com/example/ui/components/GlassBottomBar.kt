package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import com.example.ui.theme.BerkshireSwashFamily
import com.example.ui.theme.LocalGlassColors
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
    @param:DrawableRes val selectedIconRes: Int,
    @param:DrawableRes val unselectedIconRes: Int,
    val isCenterButton: Boolean = false
)

private val DarkPillBackground = Color(0xE61B1B1F)
private val DarkPillBorder = Color(0x24FFFFFF)
private val LightPillBackground = Color(0xEBFFFFFF)
private val LightPillBorder = Color(0x1A000000)

private val TabActiveColor = Color(0xFF3B82F6)
private val DarkTabInactiveColor = Color(0xFF94A3B8)
private val LightTabInactiveColor = Color(0xFF64748B)

private val CenterFillColor = Color(0xFF6440EC)
private val CenterRingIdleColor = Color(0xFF9AA8F2)
private val CenterRingActiveColor = Color(0xFFC7D2FE)

/**
 * Floating rounded pill bottom navigation bar with a protruding center Albums button.
 *
 * Uses pure Compose surfaces, strokes, and elevation shadows (no per-frame RenderEffect blur)
 * to preserve silky scroll performance across media grids.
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
    if (!visible || items.isEmpty()) return

    val glassColors = LocalGlassColors.current
    val pillBackground = if (glassColors.isDark) DarkPillBackground else LightPillBackground
    val pillBorder = if (glassColors.isDark) DarkPillBorder else LightPillBorder
    val inactiveTabColor = if (glassColors.isDark) DarkTabInactiveColor else LightTabInactiveColor

    val currentRoute = navBackStackEntry?.destination?.route ?: GlassbookDestinations.PHOTOS
    val centerItem = remember(items) {
        items.firstOrNull { it.isCenterButton } ?: items.firstOrNull { it.route == GlassbookDestinations.ALBUMS }
    }
    val sideItems = remember(items, centerItem) {
        items.filter { it != centerItem }
    }
    val leftItems = remember(sideItems) { sideItems.take(2) }
    val rightItems = remember(sideItems) { sideItems.drop(2).take(2) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .graphicsLayer { clip = false }
            .testTag("glass_bottom_nav_bar"),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Unclipped inner container sized to the 76.dp center button so the protruding rim
        // stays fully visible AND fully within touch bounds.
        // Pill (68.dp) sits 2.dp above bottom -> circle protrudes 6.dp above and 2.dp below.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .graphicsLayer { clip = false },
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp)
                    .height(68.dp),
                shape = RoundedCornerShape(22.dp),
                color = pillBackground,
                border = BorderStroke(0.8.dp, pillBorder),
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    leftItems.forEach { item ->
                        FloatingNavTab(
                            item = item,
                            isSelected = item.route == currentRoute,
                            inactiveColor = inactiveTabColor,
                            onClick = { onTabSelected(item, item.route == currentRoute) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Reserve clear space for the 76.dp protruding center button
                    Spacer(modifier = Modifier.width(80.dp))

                    rightItems.forEach { item ->
                        FloatingNavTab(
                            item = item,
                            isSelected = item.route == currentRoute,
                            inactiveColor = inactiveTabColor,
                            onClick = { onTabSelected(item, item.route == currentRoute) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (centerItem != null) {
                CenterAlbumsButton(
                    item = centerItem,
                    isSelected = centerItem.route == currentRoute,
                    onClick = { onTabSelected(centerItem, centerItem.route == currentRoute) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
private fun FloatingNavTab(
    item: GlassTabItem,
    isSelected: Boolean,
    inactiveColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val tint by animateColorAsState(
        targetValue = if (isSelected) TabActiveColor else inactiveColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_tab_tint_${item.route}"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_tab_scale_${item.route}"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .semantics {
                this.selected = isSelected
                this.contentDescription = item.label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = onClick
            )
            .testTag("nav_tab_${item.route}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
        ) {
            Icon(
                painter = painterResource(
                    id = if (isSelected) item.selectedIconRes else item.unselectedIconRes
                ),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = BerkshireSwashFamily,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = tint,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CenterAlbumsButton(
    item: GlassTabItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetScale = when {
        isPressed -> 0.93f
        isSelected -> 1.05f
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "center_albums_scale"
    )
    val ringColor by animateColorAsState(
        targetValue = if (isSelected) CenterRingActiveColor else CenterRingIdleColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "center_albums_ring_color"
    )
    val ringWidth by animateDpAsState(
        targetValue = if (isSelected) 5.dp else 4.5.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "center_albums_ring_width"
    )

    Box(
        modifier = modifier
            .size(76.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                clip = false
            }
            .shadow(
                elevation = if (isSelected) 12.dp else 8.dp,
                shape = CircleShape,
                ambientColor = Color(0x80000000),
                spotColor = Color(0x996440EC)
            )
            .clip(CircleShape)
            .background(CenterFillColor, CircleShape)
            .border(
                width = ringWidth,
                color = ringColor,
                shape = CircleShape
            )
            .semantics {
                this.selected = isSelected
                this.contentDescription = item.label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = onClick
            )
            .testTag("nav_tab_${item.route}"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = item.unselectedIconRes),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(28.dp)
        )
    }
}
