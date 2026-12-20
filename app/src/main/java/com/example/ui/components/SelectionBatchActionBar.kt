package com.example.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismRose

/**
 * Translucent contextual bottom action bar shown in place of [GlassBottomBar] while
 * multi-selection mode is active. Provides one-tap batch Share, Favorite, Move/Copy, Lock, and Delete.
 */
@Composable
fun SelectionBatchActionBar(
    allSelectedFavorited: Boolean,
    onShareClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onMoveCopyClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onLockToVaultClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val barBg = if (glassColors.isDark) Color(0xD9121212) else Color(0xD9FAFAFA)
    val dividerColor = if (glassColors.isDark) Color(0x1AFFFFFF) else Color(0x14000000)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .testTag("selection_batch_action_bar")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerColor)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BatchActionItem(
                icon = Icons.Outlined.Share,
                label = "Share",
                tint = glassColors.textPrimary,
                testTag = "batch_action_share",
                onClick = onShareClick,
                modifier = Modifier.weight(1f)
            )
            BatchActionItem(
                icon = if (allSelectedFavorited) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                label = "Favorite",
                tint = if (allSelectedFavorited) PrismRose else glassColors.textPrimary,
                testTag = "batch_action_favorite",
                onClick = onFavoriteClick,
                modifier = Modifier.weight(1f)
            )
            BatchActionItem(
                icon = Icons.Outlined.DriveFileMove,
                label = "Move",
                tint = glassColors.textPrimary,
                testTag = "batch_action_move_copy",
                onClick = onMoveCopyClick,
                modifier = Modifier.weight(1f)
            )
            if (onLockToVaultClick != null) {
                BatchActionItem(
                    icon = Icons.Outlined.Lock,
                    label = "Lock",
                    tint = glassColors.textPrimary,
                    testTag = "batch_action_lock",
                    onClick = onLockToVaultClick,
                    modifier = Modifier.weight(1f)
                )
            }
            BatchActionItem(
                icon = Icons.Outlined.DeleteOutline,
                label = "Delete",
                tint = PrismRose,
                testTag = "batch_action_delete",
                onClick = onDeleteClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BatchActionItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    Box(
        modifier = modifier
            .fillMaxHeight()
            .semantics {
                contentDescription = label
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = if (tint == PrismRose) PrismRose else glassColors.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
