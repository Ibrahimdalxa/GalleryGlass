package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGlassColors
import dev.chrisbanes.haze.HazeState
import java.util.Locale
import kotlin.math.abs

/**
 * Shared playback speed presets for both the Video Player and Offline Music Player.
 */
enum class PlaybackSpeedOption(
    val speed: Float,
    val shortLabel: String,
    val displayName: String,
    val description: String
) {
    SPEED_0_5(0.5f, "0.5x", "0.5x Slow", "Half playback speed"),
    SPEED_0_75(0.75f, "0.75x", "0.75x Relaxed", "Gentle slow tempo"),
    SPEED_1_0(1.0f, "1x", "1x Normal", "Standard playback speed"),
    SPEED_1_25(1.25f, "1.25x", "1.25x Brisk", "Slightly faster tempo"),
    SPEED_1_5(1.5f, "1.5x", "1.5x Fast", "Quick playback speed"),
    SPEED_2_0(2.0f, "2x", "2x Double", "Double playback speed");

    companion object {
        fun fromSpeed(speed: Float): PlaybackSpeedOption {
            return entries.minByOrNull { abs(it.speed - speed) } ?: SPEED_1_0
        }
    }
}

fun formatPlaybackSpeedLabel(speed: Float): String {
    val matched = PlaybackSpeedOption.entries.firstOrNull { abs(it.speed - speed) < 0.04f }
    return matched?.shortLabel ?: String.format(Locale.US, "%.2gx", speed)
}

/**
 * Floating Apple Liquid Glass Speed Selector Menu shared by the Video Player and Offline Music
 * Player — matching the visual structure and interaction feel of the Aspect Ratio selector menu.
 */
@Composable
fun PlaybackSpeedSelectorMenu(
    visible: Boolean,
    currentSpeed: Float,
    accentColor: Color,
    hazeState: HazeState?,
    onSelectSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier,
    transformOrigin: TransformOrigin = TransformOrigin(0f, 1f),
    menuTestTag: String = "playback_speed_menu"
) {
    val glassColors = LocalGlassColors.current
    val selectedOption = PlaybackSpeedOption.fromSpeed(currentSpeed)

    GlassPopupReveal(
        visible = visible,
        initialScale = 0.92f,
        transformOrigin = transformOrigin,
        modifier = modifier
    ) {
        GlassSurface(
            hazeState = hazeState,
            shape = RoundedCornerShape(24.dp),
            cornerRadiusDp = 24.dp,
            blurRadius = 24.dp,
            tintOverride = if (glassColors.isDark) Color(0xD112141A) else null,
            accentGlowColor = accentColor,
            shadowElevation = 18.dp,
            borderWidth = 0.5.dp,
            modifier = Modifier
                .width(224.dp)
                .testTag(menuTestTag)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                PlaybackSpeedOption.entries.forEach { option ->
                    val isSelected = option == selectedOption
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isSelected) {
                                    accentColor.copy(alpha = if (glassColors.isDark) 0.28f else 0.20f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .clickable { onSelectSpeed(option.speed) }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("${menuTestTag}_option_${option.shortLabel}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) accentColor else glassColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = option.description,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = glassColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = accentColor,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
