package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.repository.CleanupScanResult
import com.example.domain.model.MediaItem
import com.example.ui.components.BatchDeleteConfirmDialog
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismRose
import java.util.Locale

/**
 * Duplicate & Large Video cleanup utility scanning on [kotlinx.coroutines.Dispatchers.IO].
 * Exact duplicates are matched by file size first, then SHA-256 content hash.
 */
@Composable
fun CleanupScreen(
    scanResult: CleanupScanResult?,
    isScanning: Boolean,
    onRescan: () -> Unit,
    onPreviewItem: (MediaItem) -> Unit,
    onDeleteItems: (items: List<MediaItem>, moveToTrash: Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val accent = MaterialTheme.colorScheme.primary
    val surfaceBg = if (glassColors.isDark) Color(0xFF1A1A1A) else Color(0xFFF2F2F2)
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (scanResult == null && !isScanning) onRescan()
    }

    val allCandidateItems = remember(scanResult) {
        if (scanResult == null) emptyList()
        else (scanResult.duplicateGroups.flatMap { it.items } + scanResult.largeVideos).distinctBy { it.id }
    }
    val selectedItems = remember(allCandidateItems, selectedIds) {
        if (selectedIds.isEmpty()) emptyList() else allCandidateItems.filter { it.id in selectedIds }
    }

    BackHandler {
        when {
            showDeleteDialog -> showDeleteDialog = false
            selectedIds.isNotEmpty() -> selectedIds = emptySet()
            else -> onBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("cleanup_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (glassColors.isDark) Color(0xFF121212) else Color(0xFFF7F7F7))
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("cleanup_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = glassColors.textPrimary)
                }
                Text(
                    text = if (selectedIds.isNotEmpty()) "${selectedIds.size} selected" else "Cleanup",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    selectedIds = emptySet()
                    onRescan()
                }, modifier = Modifier.testTag("cleanup_rescan_button")) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Rescan", tint = glassColors.textPrimary)
                }
            }

            if (isScanning) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                ) {
                    CircularProgressIndicator(color = accent)
                    Text(
                        text = "Checking file sizes & SHA-256 hashes…",
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val dupGroups = scanResult?.duplicateGroups.orEmpty()
                    val largeVideos = scanResult?.largeVideos.orEmpty()

                    if (dupGroups.isNotEmpty()) {
                        item(key = "dup_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Exact duplicates (${dupGroups.size} groups)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.textPrimary
                                    )
                                    Text(
                                        text = "Reclaimable: ${formatBytes(scanResult?.totalReclaimableDuplicateBytes ?: 0L)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = accent
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val extraIds = dupGroups.flatMap { it.items.drop(1) }.map { it.id }.toSet()
                                            selectedIds = selectedIds + extraIds
                                        }
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Select extras",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accent
                                    )
                                }
                            }
                        }

                        items(items = dupGroups, key = { it.hashKey }) { group ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(surfaceBg)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${group.items.size} identical copies • ${formatBytes(group.fileSizeBytes)} each",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glassColors.textSecondary
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(items = group.items, key = { it.stableKey }) { item ->
                                        CleanupThumbCard(
                                            item = item,
                                            isSelected = item.id in selectedIds,
                                            onToggleSelect = {
                                                selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                                            },
                                            onPreview = { onPreviewItem(item) }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "dup_empty") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(surfaceBg)
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Outlined.CleaningServices, contentDescription = null, tint = accent)
                                Text(
                                    text = "No exact duplicate files found.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glassColors.textPrimary
                                )
                            }
                        }
                    }

                    if (largeVideos.isNotEmpty()) {
                        item(key = "large_videos_header") {
                            Text(
                                text = "Large videos (${largeVideos.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = glassColors.textPrimary,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(items = largeVideos, key = { "large_${it.stableKey}" }) { video ->
                            val isSelected = video.id in selectedIds
                            val context = LocalContext.current
                            val req = remember(video.uriString, video.stableKey) {
                                ImageRequest.Builder(context)
                                    .data(Uri.parse(video.uriString))
                                    .size(160, 160)
                                    .precision(Precision.INEXACT)
                                    .bitmapConfig(Bitmap.Config.RGB_565)
                                    .crossfade(false)
                                    .memoryCachePolicy(CachePolicy.ENABLED)
                                    .diskCachePolicy(CachePolicy.ENABLED)
                                    .build()
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) accent.copy(alpha = 0.14f) else surfaceBg)
                                    .clickable {
                                        selectedIds = if (isSelected) selectedIds - video.id else selectedIds + video.id
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black.copy(alpha = 0.2f))
                                        .clickable { onPreviewItem(video) }
                                ) {
                                    AsyncImage(
                                        model = req,
                                        contentDescription = video.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = video.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = glassColors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${video.formattedSize} • ${video.formattedDuration} • ${video.bucketName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glassColors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) accent else Color.Transparent)
                                        .border(1.5.dp, if (isSelected) accent else glassColors.textSecondary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "videos_empty") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(surfaceBg)
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Outlined.VideoFile, contentDescription = null, tint = glassColors.textSecondary)
                                Text(
                                    text = "No videos found on device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glassColors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedItems.isNotEmpty()) {
            val totalSelectedBytes = remember(selectedItems) { selectedItems.sumOf { it.sizeBytes.coerceAtLeast(0L) } }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(if (glassColors.isDark) Color(0xE6121212) else Color(0xE6FAFAFA))
                    .navigationBarsPadding()
                    .height(64.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Free up ${formatBytes(totalSelectedBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary
                )
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PrismRose)
                        .clickable { showDeleteDialog = true }
                        .padding(horizontal = 16.dp)
                        .testTag("cleanup_delete_selected_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("Delete", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (showDeleteDialog && selectedItems.isNotEmpty()) {
            BatchDeleteConfirmDialog(
                selectedCount = selectedItems.size,
                onMoveToTrash = {
                    showDeleteDialog = false
                    onDeleteItems(selectedItems, true)
                    selectedIds = emptySet()
                },
                onDeletePermanently = {
                    showDeleteDialog = false
                    onDeleteItems(selectedItems, false)
                    selectedIds = emptySet()
                },
                onDismiss = { showDeleteDialog = false }
            )
        }
    }
}

@Composable
private fun CleanupThumbCard(
    item: MediaItem,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onPreview: () -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val req = remember(item.uriString, item.stableKey) {
        ImageRequest.Builder(context)
            .data(Uri.parse(item.uriString))
            .size(200, 200)
            .precision(Precision.INEXACT)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .crossfade(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
    }
    Column(
        modifier = Modifier.widthIn(max = 104.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onPreview)
                .then(if (isSelected) Modifier.border(2.dp, accent, RoundedCornerShape(8.dp)) else Modifier)
        ) {
            AsyncImage(
                model = req,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) accent else Color(0x88000000))
                    .border(1.5.dp, if (isSelected) accent else Color.White, CircleShape)
                    .clickable(onClick = onToggleSelect),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelSmall,
            color = LocalGlassColors.current.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
    else String.format(Locale.US, "%.0f KB", bytes / 1024.0)
}
