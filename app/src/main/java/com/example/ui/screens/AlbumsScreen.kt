package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.domain.model.AlbumItem
import com.example.ui.components.BatchDeleteConfirmDialog
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassPopupReveal
import com.example.ui.components.GlassSectionHeaderBar
import com.example.ui.components.GlassSurface
import com.example.ui.components.OverflowMenuItemRow
import com.example.ui.components.RenameInputDialog
import com.example.ui.components.ZMenuBookPageSettingsSection
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismRose
import com.example.ui.theme.PrismViolet
import dev.chrisbanes.haze.HazeState

private val AlbumCardShape = RoundedCornerShape(10.dp)

@Composable
fun AlbumsScreen(
    albums: List<AlbumItem>,
    hazeState: HazeState,
    onAlbumClick: (AlbumItem) -> Unit,
    onOpenTrash: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onOpenCleanup: () -> Unit = {},
    onTogglePinAlbum: (String) -> Unit = {},
    onHideAlbum: (String) -> Unit = {},
    onRenameAlbum: (albumId: String, newName: String) -> Unit = { _, _ -> },
    onDeleteAlbum: (albumId: String, moveToTrash: Boolean) -> Unit = { _, _ -> },
    isBookPageView: Boolean = true,
    onToggleBookPageView: (Boolean) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenAboutDeveloper: () -> Unit = {},
    suppressMenus: Boolean = false,
    gridState: LazyGridState = rememberLazyGridState(),
    modifier: Modifier = Modifier
) {
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val glassColors = LocalGlassColors.current
    var isZMenuOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<AlbumItem?>(null) }
    var deleteTarget by remember { mutableStateOf<AlbumItem?>(null) }

    LaunchedEffect(suppressMenus) {
        if (suppressMenus) {
            isZMenuOpen = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { isZMenuOpen = false }
    }

    val effectiveZMenuOpen = isZMenuOpen && !suppressMenus

    BackHandler(enabled = effectiveZMenuOpen) {
        isZMenuOpen = false
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 168.dp),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("albums_grid"),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = statusBarTopPadding + 64.dp,
                bottom = 104.dp + navBarBottomPadding
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(
                key = "albums_utilities_row",
                contentType = "utilities_row",
                span = { GridItemSpan(maxLineSpan) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AlbumUtilityTile(
                        icon = Icons.Outlined.DeleteOutline,
                        label = "Trash",
                        testTag = "albums_utility_trash",
                        onClick = onOpenTrash,
                        modifier = Modifier.weight(1f)
                    )
                    AlbumUtilityTile(
                        icon = Icons.Outlined.Lock,
                        label = "Vault",
                        testTag = "albums_utility_vault",
                        onClick = onOpenVault,
                        modifier = Modifier.weight(1f)
                    )
                    AlbumUtilityTile(
                        icon = Icons.Outlined.CleaningServices,
                        label = "Cleanup",
                        testTag = "albums_utility_cleanup",
                        onClick = onOpenCleanup,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            items(
                items = albums,
                key = { album -> album.id },
                contentType = { "album_card" }
            ) { album ->
                val isManageable = album.id != "ALL_PHOTOS" && album.id != "FAVORITES" && !album.id.startsWith("SAMPLE")
                AlbumGlassCard(
                    album = album,
                    isManageable = isManageable,
                    onClick = { onAlbumClick(album) },
                    onTogglePin = { onTogglePinAlbum(album.id) },
                    onHide = { onHideAlbum(album.id) },
                    onRename = { renameTarget = album },
                    onDelete = { deleteTarget = album }
                )
            }
        }

        if (effectiveZMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { isZMenuOpen = false }
                    )
                    .testTag("albums_z_dismiss_scrim")
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            GlassSectionHeaderBar(
                title = stringResource(R.string.nav_albums),
                accentColor = MaterialTheme.colorScheme.primary,
                hazeState = hazeState,
                onActionClick = { isZMenuOpen = !isZMenuOpen },
                actionContentDescription = stringResource(R.string.action_settings),
                isActionActive = effectiveZMenuOpen,
                headerTestTag = "section_header_albums",
                actionTestTag = "albums_settings_button",
                modifier = Modifier.zIndex(1f)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusBarTopPadding + 56.dp, end = 8.dp)
                    .zIndex(2f),
                contentAlignment = Alignment.TopEnd
            ) {
                GlassPopupReveal(
                    visible = effectiveZMenuOpen,
                    initialScale = 0.96f,
                    transformOrigin = TransformOrigin(1f, 0f)
                ) {
                    GlassSurface(
                        hazeState = null,
                        shape = RoundedCornerShape(12.dp),
                        cornerRadiusDp = 12.dp,
                        tintOverride = if (LocalGlassColors.current.isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF),
                        shadowElevation = 2.dp,
                        borderWidth = 0.5.dp,
                        accentGlowColor = null,
                        modifier = Modifier
                            .widthIn(min = 232.dp, max = 264.dp)
                            .testTag("albums_z_dropdown")
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)) {
                            ZMenuBookPageSettingsSection(
                                isBookPageView = isBookPageView,
                                accentColor = PrismCyan,
                                onToggleBookPageView = onToggleBookPageView,
                                onOpenFullSettings = {
                                    isZMenuOpen = false
                                    onOpenSettings()
                                },
                                onOpenAboutDeveloper = {
                                    isZMenuOpen = false
                                    onOpenAboutDeveloper()
                                },
                                showDividerBelow = false
                            )
                        }
                    }
                }
            }
        }
        renameTarget?.let { target ->
            RenameInputDialog(
                title = "Rename album",
                initialValue = target.name,
                confirmLabel = "Rename",
                onConfirm = { newName ->
                    renameTarget = null
                    onRenameAlbum(target.id, newName)
                },
                onDismiss = { renameTarget = null }
            )
        }

        deleteTarget?.let { target ->
            BatchDeleteConfirmDialog(
                selectedCount = target.count,
                onMoveToTrash = {
                    deleteTarget = null
                    onDeleteAlbum(target.id, true)
                },
                onDeletePermanently = {
                    deleteTarget = null
                    onDeleteAlbum(target.id, false)
                },
                onDismiss = { deleteTarget = null }
            )
        }
    }
}

@Composable
private fun AlbumUtilityTile(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val bg = if (glassColors.isDark) Color(0xFF1A1A1A) else Color(0xFFF2F2F2)
    val border = if (glassColors.isDark) Color(0x1AFFFFFF) else Color(0x14000000)

    Row(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(0.5.dp, border, RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = glassColors.textPrimary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            fontWeight = FontWeight.Medium,
            color = glassColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumGlassCard(
    album: AlbumItem,
    isManageable: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onHide: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glassColors = LocalGlassColors.current
    val haptic = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }
    val cover = album.coverPhoto
    val imageRequest = remember(cover.uriString, cover.sampleDrawableRes, cover.stableKey) {
        ImageRequest.Builder(context)
            .data(cover.sampleDrawableRes ?: android.net.Uri.parse(cover.uriString))
            .size(300, 300)
            .precision(Precision.INEXACT)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .crossfade(false)
            .allowHardware(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCacheKey(cover.stableKey)
            .diskCacheKey(cover.stableKey)
            .build()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AlbumCardShape)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = if (isManageable) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuExpanded = true
                    }
                } else null
            )
            .testTag("album_card_${album.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(AlbumCardShape)
        ) {
            AsyncImage(
                model = imageRequest,
                contentDescription = album.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            if (album.isPinned) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xA6000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "Pinned",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            if (isManageable) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(40.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { menuExpanded = true }
                        )
                        .testTag("album_menu_button_${album.id}"),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Box(
                        modifier = Modifier
                            .padding(6.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0x8C000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Album options",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(
                            if (glassColors.isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
                        )
                    ) {
                        Box(modifier = Modifier.widthIn(min = 200.dp)) {
                            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                                OverflowMenuItemRow(
                                    icon = if (album.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    label = if (album.isPinned) "Unpin" else "Pin to top",
                                    testTag = "album_action_pin_${album.id}",
                                    onClick = {
                                        menuExpanded = false
                                        onTogglePin()
                                    }
                                )
                                OverflowMenuItemRow(
                                    icon = Icons.Outlined.VisibilityOff,
                                    label = "Hide from timeline",
                                    testTag = "album_action_hide_${album.id}",
                                    onClick = {
                                        menuExpanded = false
                                        onHide()
                                    }
                                )
                                OverflowMenuItemRow(
                                    icon = Icons.Outlined.DriveFileRenameOutline,
                                    label = "Rename",
                                    testTag = "album_action_rename_${album.id}",
                                    onClick = {
                                        menuExpanded = false
                                        onRename()
                                    }
                                )
                                OverflowMenuItemRow(
                                    icon = Icons.Outlined.DeleteOutline,
                                    label = "Delete album",
                                    tint = PrismRose,
                                    testTag = "album_action_delete_${album.id}",
                                    onClick = {
                                        menuExpanded = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = album.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = glassColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.count.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = glassColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
