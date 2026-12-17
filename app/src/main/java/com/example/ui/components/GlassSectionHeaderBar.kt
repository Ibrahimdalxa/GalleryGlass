package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.SpaceGroteskFontFamily
import dev.chrisbanes.haze.HazeState

/**
 * Unified top header row matching the minimalist floating capsule + detached circular action
 * badge layout:
 *   `[  Photos                            ]  ( Z )`
 *
 * - Left pill (`weight(1f)`, `52.dp` height, `CircleShape`): frosted Liquid Glass capsule with
 *   bold wide `SpaceGrotesk` title aligned cleanly to the start and generous negative space.
 * - Right badge (`52.dp` circle, `12.dp` gap): matching frosted Liquid Glass circle housing either
 *   the bespoke bold geometric `Z` sort mark or an optional Material icon (e.g. Settings).
 */
@Composable
fun GlassSectionHeaderBar(
    title: String,
    accentColor: Color,
    hazeState: HazeState,
    onActionClick: () -> Unit,
    actionContentDescription: String,
    modifier: Modifier = Modifier,
    isActionActive: Boolean = false,
    actionIcon: ImageVector? = null,
    onHeaderClick: (() -> Unit)? = null,
    headerTestTag: String? = null,
    actionTestTag: String? = null,
    trailingPillContent: (@Composable RowScope.() -> Unit)? = null,
    customPillContent: (@Composable BoxScope.() -> Unit)? = null
) {
    val glassColors = LocalGlassColors.current

    // Refined frosted silver-slate tint in dark mode and soft translucent mist in light mode
    // so both the crisp title and the bold geometric action glyph hold strong AA+ contrast
    // while preserving live Liquid Glass backdrop blur behind scrolling media.
    val capsuleTint = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.70f)
    }
    val actionGlyphDefaultColor = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.85f)
    } else {
        Color(0xFF0F172A)
    }
    val resolvedActionGlyphColor by animateColorAsState(
        targetValue = if (isActionActive) accentColor else actionGlyphDefaultColor,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "header_action_glyph_color"
    )

    val actionInteraction = remember { MutableInteractionSource() }
    val isActionPressed by actionInteraction.collectIsPressedAsState()
    val actionScale by animateFloatAsState(
        targetValue = if (isActionPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "header_action_scale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                // Dedicated hardware compositing layer (translateZ(0) / will-change)
                clip = false
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val pillSurface: @Composable BoxScope.() -> Unit = {
            GlassSurface(
                hazeState = hazeState,
                shape = CircleShape,
                cornerRadiusDp = 26.dp,
                blurRadius = 16.dp,
                tintOverride = capsuleTint,
                shadowElevation = 14.dp,
                accentGlowColor = accentColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(CircleShape)
                    .then(
                        if (onHeaderClick != null) {
                            Modifier.clickable(
                                indication = LocalIndication.current,
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = onHeaderClick
                            )
                        } else {
                            Modifier
                        }
                    )
                    .then(if (headerTestTag != null) Modifier.testTag(headerTestTag) else Modifier)
            ) {
                if (customPillContent != null) {
                    customPillContent()
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 22.dp, end = if (trailingPillContent != null) 10.dp else 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 22.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp,
                            color = if (glassColors.isDark) Color(0xFFFDF8F8) else glassColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (trailingPillContent != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                content = trailingPillContent
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier.weight(1f),
            content = pillSurface
        )

        GlassSurface(
            hazeState = hazeState,
            shape = CircleShape,
            cornerRadiusDp = 26.dp,
            blurRadius = 16.dp,
            tintOverride = capsuleTint,
            overlayTint = if (isActionActive) {
                accentColor.copy(alpha = if (glassColors.isDark) 0.24f else 0.16f)
            } else {
                Color.Transparent
            },
            shadowElevation = 14.dp,
            accentGlowColor = if (isActionActive) accentColor else null,
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .graphicsLayer {
                    scaleX = actionScale
                    scaleY = actionScale
                }
                .clip(CircleShape)
                .semantics {
                    contentDescription = actionContentDescription
                    role = Role.Button
                }
                .clickable(
                    interactionSource = actionInteraction,
                    indication = LocalIndication.current,
                    onClick = onActionClick
                )
                .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier)
        ) {
            if (actionIcon != null) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = null,
                    tint = resolvedActionGlyphColor,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                ThreeVerticalDotsGlyph(
                    color = resolvedActionGlyphColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Three vertical dots glyph matching the reference image for the top-right menu button.
 */
@Composable
fun ThreeVerticalDotsGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    val latestColor = androidx.compose.runtime.rememberUpdatedState(color)
    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val radius = (w * 0.13f).coerceAtLeast(2.dp.toPx())
            val spacing = h * 0.30f
            val centerY = h * 0.5f

            onDrawBehind {
                val dotColor = latestColor.value
                drawCircle(color = dotColor, radius = radius, center = Offset(cx, centerY - spacing))
                drawCircle(color = dotColor, radius = radius, center = Offset(cx, centerY))
                drawCircle(color = dotColor, radius = radius, center = Offset(cx, centerY + spacing))
            }
        }
    )
}

/**
 * Shared quick-settings section rendered inside the top-right "Z" dropdown across tabs:
 * - Instant ON/OFF toggle switching between 3D Book Page View and Normal Swipe View.
 * - Direct shortcut to open the full Viewer & Glass Settings sheet.
 */
@Composable
fun ZMenuBookPageSettingsSection(
    isBookPageView: Boolean,
    accentColor: Color,
    onToggleBookPageView: (Boolean) -> Unit,
    onOpenFullSettings: () -> Unit,
    onOpenAboutDeveloper: () -> Unit = {},
    showDividerBelow: Boolean = true,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(R.string.z_menu_view_settings),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = glassColors.textSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (isBookPageView) {
                        accentColor.copy(alpha = if (glassColors.isDark) 0.16f else 0.10f)
                    } else {
                        Color.Transparent
                    }
                )
                .clickable { onToggleBookPageView(!isBookPageView) }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("z_menu_book_page_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isBookPageView) {
                    Icons.Outlined.AutoStories
                } else {
                    Icons.Outlined.SwapHoriz
                },
                contentDescription = null,
                tint = if (isBookPageView) accentColor else glassColors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.z_menu_book_page_view),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        if (isBookPageView) R.string.z_menu_book_page_on else R.string.z_menu_book_page_off
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = isBookPageView,
                onCheckedChange = onToggleBookPageView,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accentColor,
                    uncheckedThumbColor = glassColors.textPrimary.copy(alpha = 0.85f),
                    uncheckedTrackColor = glassColors.textSecondary.copy(alpha = 0.25f)
                ),
                modifier = Modifier.testTag("z_menu_book_page_switch")
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenFullSettings)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("z_menu_more_settings"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = glassColors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.z_menu_more_settings),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = glassColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenAboutDeveloper)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("z_menu_about_developer"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = glassColors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.z_menu_about_developer),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = glassColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (showDividerBelow) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                thickness = 0.8.dp,
                color = glassColors.textSecondary.copy(alpha = 0.22f)
            )
        }
    }
}
