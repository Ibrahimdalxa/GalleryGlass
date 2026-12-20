package com.example.ui.screens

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.domain.model.MediaItem
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismRose

/**
 * In-app Recently Deleted (Trash) screen querying `MediaStore` trashed items on API 30+
 * with Restore, Delete Permanently, and Empty Trash actions.
 */
@Composable
fun TrashScreen(
    trashedItems: List<MediaItem>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onRestoreItems: (List<MediaItem>) -> Unit,
    onDeletePermanently: (List<MediaItem>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val accent = MaterialTheme.colorScheme.primary
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showEmptyConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onRefresh() }
    LaunchedEffect(trashedItems) {
        val valid = trashedItems.mapTo(HashSet()) { it.id }
        selectedIds = selectedIds.intersect(valid)
    }

    BackHandler {
        when {
            showEmptyConfirm -> showEmptyConfirm = false
            selectedIds.isNotEmpty() -> selectedIds = emptySet()
            else -> onBack()
        }
    }

    val selectedItems = remember(trashedItems, selectedIds) {
        if (selectedIds.isEmpty()) emptyList() else trashedItems.filter { it.id in selectedIds }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("trash_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top App Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (glassColors.isDark) Color(0xFF121212) else Color(0xFFF7F7F7))
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (selectedIds.isNotEmpty()) selectedIds = emptySet() else onBack()
                    },
                    modifier = Modifier.testTag("trash_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = glassColors.textPrimary
                    )
                }
                Text(
                    text = if (selectedIds.isNotEmpty()) "${selectedIds.size} selected" else "Trash",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (trashedItems.isNotEmpty() && selectedIds.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showEmptyConfirm = true }
                            .padding(horizontal = 12.dp)
                            .testTag("trash_empty_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Empty",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = PrismRose
                        )
                    }
                } else if (trashedItems.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                selectedIds = if (selectedIds.size == trashedItems.size) {
                                    emptySet()
                                } else {
                                    trashedItems.mapTo(HashSet()) { it.id }
                                }
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedIds.size == trashedItems.size) "Deselect all" else "Select all",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = accent
                        )
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent)
                }
            } else if (trashedItems.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = glassColors.textSecondary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                            "Trash unavailable on this Android version"
                        } else {
                            "Trash is empty"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                            "In-app Recently Deleted requires Android 11 or newer."
                        } else {
                            "Under Android Scoped Storage, Trash shows items moved to the bin by GalleryGlass. Items trashed in other apps remain in the system Files app."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 84.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(
                        items = trashedItems,
                        key = { it.stableKey },
                        contentType = { if (it.isVideo) "video" else "photo" }
                    ) { item ->
                        val context = LocalContext.current
                        val isSelected = item.id in selectedIds
                        val req = remember(item.uriString, item.stableKey) {
                            ImageRequest.Builder(context)
                                .data(Uri.parse(item.uriString))
                                .size(256, 256)
                                .precision(Precision.INEXACT)
                                .bitmapConfig(Bitmap.Config.RGB_565)
                                .crossfade(false)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .build()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .background(if (glassColors.isDark) Color(0xFF1A1A1A) else Color(0xFFEEEEEE))
                                .clickable {
                                    selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                }
                                .then(
                                    if (isSelected) Modifier.border(2.dp, accent, RectangleShape) else Modifier
                                )
                        ) {
                            AsyncImage(
                                model = req,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (item.isVideo) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xCC000000))
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(10.dp))
                                    Text(item.formattedDuration, color = Color.White, fontSize = 9.5.sp)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) accent else Color(0x66000000))
                                    .border(1.5.dp, if (isSelected) accent else Color.White.copy(alpha = 0.85f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedItems.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(if (glassColors.isDark) Color(0xE6121212) else Color(0xE6FAFAFA))
                    .navigationBarsPadding()
                    .height(64.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable {
                            onRestoreItems(selectedItems)
                            selectedIds = emptySet()
                        }
                        .testTag("trash_restore_button"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Text("Restore", color = accent, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable {
                            onDeletePermanently(selectedItems)
                            selectedIds = emptySet()
                        }
                        .testTag("trash_delete_permanent_button"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = PrismRose, modifier = Modifier.size(20.dp))
                    Text("Delete forever", color = PrismRose, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (showEmptyConfirm) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showEmptyConfirm = false }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (glassColors.isDark) Color(0xFF1E1E1E) else Color.White)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Empty Trash?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = "All ${trashedItems.size} items in Trash will be permanently deleted and cannot be recovered.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = glassColors.textSecondary.copy(alpha = 0.2f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(indication = LocalIndication.current, interactionSource = remember { MutableInteractionSource() }) {
                                    showEmptyConfirm = false
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Cancel", color = glassColors.textSecondary, style = MaterialTheme.typography.labelLarge)
                        }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(PrismRose)
                                .clickable {
                                    showEmptyConfirm = false
                                    onDeletePermanently(trashedItems)
                                }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Empty Trash", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
