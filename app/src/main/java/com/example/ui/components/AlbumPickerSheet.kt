package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.domain.model.AlbumItem
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismRose

/**
 * Compact bottom sheet for batch Moving or Copying selected media items into an existing
 * device album or a newly created folder.
 */
@Composable
fun AlbumPickerSheet(
    selectedCount: Int,
    albums: List<AlbumItem>,
    onConfirm: (targetFolderName: String, existingRelativePath: String?, isMove: Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val sheetBg = if (glassColors.isDark) Color(0xFF1A1A1A) else Color(0xFFFFFFFF)
    val surfaceBg = if (glassColors.isDark) Color(0xFF252525) else Color(0xFFF2F2F2)
    val dividerColor = if (glassColors.isDark) Color(0x1AFFFFFF) else Color(0x14000000)

    var isMove by remember { mutableStateOf(true) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    // Exclude virtual summary albums & sample-only showcase entries
    val targetAlbums = remember(albums) {
        albums.filter { album ->
            album.id != "ALL_PHOTOS" &&
                album.id != "FAVORITES" &&
                !album.coverPhoto.isSample
        }
    }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("album_picker_scrim"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(sheetBg)
                .border(
                    width = 0.5.dp,
                    color = dividerColor,
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .navigationBarsPadding()
                .imePadding()
                .padding(top = 10.dp, bottom = 12.dp)
                .testTag("album_picker_sheet")
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(glassColors.textSecondary.copy(alpha = 0.35f))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${if (isMove) "Move" else "Copy"} $selectedCount ${if (selectedCount == 1) "item" else "items"}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onDismiss
                        )
                        .testTag("album_picker_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = glassColors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Segmented Move / Copy switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(surfaceBg)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(true to "Move", false to "Copy").forEach { (moveOption, label) ->
                    val active = isMove == moveOption
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = LocalIndication.current,
                                role = Role.Tab,
                                onClick = { isMove = moveOption }
                            )
                            .testTag("album_picker_mode_${label.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) accent else glassColors.textSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // New folder row / inline input
            if (isCreatingNew) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(surfaceBg)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (newFolderName.isEmpty()) {
                            Text(
                                text = "Folder name",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glassColors.textSecondary
                            )
                        }
                        BasicTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = glassColors.textPrimary
                            ),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("album_picker_new_folder_input")
                        )
                    }
                    Box(
                        modifier = Modifier
                            .height(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (newFolderName.isNotBlank()) accent else surfaceBg
                            )
                            .clickable(enabled = newFolderName.isNotBlank()) {
                                onConfirm(newFolderName.trim(), null, isMove)
                            }
                            .padding(horizontal = 16.dp)
                            .testTag("album_picker_create_confirm"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isMove) "Move" else "Copy",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (newFolderName.isNotBlank()) Color.White else glassColors.textSecondary
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = LocalIndication.current,
                            onClick = { isCreatingNew = true }
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("album_picker_new_folder_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreateNewFolder,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "New folder",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = dividerColor,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            if (targetAlbums.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No device folders yet. Create a new folder above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                ) {
                    items(
                        items = targetAlbums,
                        key = { it.id }
                    ) { album ->
                        val cover = album.coverPhoto
                        val coverReq = remember(cover.uriString, cover.stableKey) {
                            ImageRequest.Builder(context)
                                .data(Uri.parse(cover.uriString))
                                .size(128, 128)
                                .precision(Precision.INEXACT)
                                .bitmapConfig(Bitmap.Config.RGB_565)
                                .crossfade(false)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .memoryCacheKey(cover.stableKey)
                                .diskCacheKey(cover.stableKey)
                                .build()
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 58.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = LocalIndication.current,
                                    onClick = {
                                        val relPath = cover.relativePath.takeIf { it.endsWith("/") }
                                        onConfirm(album.name, relPath, isMove)
                                    }
                                )
                                .padding(horizontal = 16.dp, vertical = 7.dp)
                                .testTag("album_picker_item_${album.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(surfaceBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = glassColors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                AsyncImage(
                                    model = coverReq,
                                    contentDescription = album.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = album.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = glassColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = album.countSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glassColors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact confirmation dialog for batch Trash / Permanent Delete actions.
 * On Android 11+ (API 30+), lets the user choose between [MediaStore.createTrashRequest]
 * and [MediaStore.createDeleteRequest] before launching the single system confirmation sheet.
 */
@Composable
fun BatchDeleteConfirmDialog(
    selectedCount: Int,
    onMoveToTrash: () -> Unit,
    onDeletePermanently: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val sheetBg = if (glassColors.isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val dividerColor = if (glassColors.isDark) Color(0x1AFFFFFF) else Color(0x14000000)
    val isAndroid11Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    val itemWord = if (selectedCount == 1) "item" else "items"

    BackHandler(onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("batch_delete_dialog_scrim"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(sheetBg)
                .border(0.5.dp, dividerColor, RoundedCornerShape(14.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(vertical = 18.dp)
                .testTag("batch_delete_dialog"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Delete $selectedCount $itemWord?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = glassColors.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Text(
                text = if (isAndroid11Plus) {
                    "Move to Trash or permanently remove them using Android system confirmation."
                } else {
                    "Selected items will be permanently removed from this device."
                },
                style = MaterialTheme.typography.bodySmall,
                color = glassColors.textSecondary,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 6.dp)
            )

            HorizontalDivider(thickness = 0.5.dp, color = dividerColor)

            if (isAndroid11Plus) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = LocalIndication.current,
                            onClick = onMoveToTrash
                        )
                        .padding(horizontal = 20.dp)
                        .testTag("batch_delete_trash_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = glassColors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Move to Trash",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = glassColors.textPrimary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = LocalIndication.current,
                        onClick = onDeletePermanently
                    )
                    .padding(horizontal = 20.dp)
                    .testTag("batch_delete_permanent_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteForever,
                    contentDescription = null,
                    tint = PrismRose,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Delete permanently",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = PrismRose
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = LocalIndication.current,
                        onClick = onDismiss
                    )
                    .padding(horizontal = 20.dp)
                    .testTag("batch_delete_cancel_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = glassColors.textSecondary
                )
            }
        }
    }
}
