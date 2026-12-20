package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.domain.model.MediaFilter
import com.example.domain.model.MediaItem
import com.example.domain.model.MediaSortOption
import com.example.domain.model.MediaType
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassPopupReveal
import com.example.ui.components.GlassSectionHeaderBar
import com.example.ui.components.GlassSurface
import com.example.ui.components.ZMenuBookPageSettingsSection
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismAmber
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismRose
import com.example.ui.viewmodel.PhotoPermissionState
import dev.chrisbanes.haze.HazeState

private val BannerCardShape = RoundedCornerShape(10.dp)
private val VideoDurationPillShape = RoundedCornerShape(4.dp)
private val VideoDurationScrimColor = Color(0xCC000000)
private val FavoriteHaloColor = Color(0x99000000)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun TimelineScreen(
    dateGroupedPhotos: Map<String, List<MediaItem>>,
    sortedFlatPhotos: List<MediaItem>,
    mediaFilter: MediaFilter,
    mediaSortOption: MediaSortOption,
    permissionState: PhotoPermissionState,
    dateSectionCounts: Map<String, String> = emptyMap(),
    includeCuratedShowcase: Boolean,
    isFavoritesOnly: Boolean,
    selectedAlbumTitle: String?,
    hazeState: HazeState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onPhotoClick: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onSelectMediaSort: (MediaSortOption) -> Unit,
    onRequestPermission: () -> Unit,
    onToggleShowcase: (Boolean) -> Unit,
    onClearAlbumFilter: () -> Unit,
    isBookPageView: Boolean = true,
    onToggleBookPageView: (Boolean) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenAboutDeveloper: () -> Unit = {},
    suppressMenus: Boolean = false,
    gridState: LazyGridState = rememberLazyGridState(),
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val haptic = LocalHapticFeedback.current
    val isDedicatedMediaSection = !isFavoritesOnly && selectedAlbumTitle == null &&
        (mediaFilter == MediaFilter.PHOTOS || mediaFilter == MediaFilter.VIDEOS)
    val showTopSectionHeader = selectedAlbumTitle == null && (isDedicatedMediaSection || isFavoritesOnly)
    val sectionAccent = MaterialTheme.colorScheme.primary
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val gridTopPadding = if (showTopSectionHeader) {
        statusBarTopPadding + 56.dp
    } else {
        statusBarTopPadding + 8.dp
    }
    var isSortMenuOpen by remember { mutableStateOf(false) }
    var phoneColumnCount by rememberSaveable { mutableIntStateOf(4) }
    var selectedKeys by remember { mutableStateOf(setOf<String>()) }
    val isSelectionMode = selectedKeys.isNotEmpty()

    LaunchedEffect(suppressMenus) {
        if (suppressMenus) {
            isSortMenuOpen = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { isSortMenuOpen = false }
    }

    val effectiveSortMenuOpen = isSortMenuOpen && !suppressMenus && !isSelectionMode

    BackHandler(enabled = isSelectionMode) {
        selectedKeys = emptySet()
    }
    BackHandler(enabled = showTopSectionHeader && effectiveSortMenuOpen) {
        isSortMenuOpen = false
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columnCount = when {
            maxWidth >= 840.dp -> 8
            maxWidth >= 600.dp -> 6
            else -> phoneColumnCount
        }

        if (sortedFlatPhotos.isEmpty()) {
            EmptyOrPermissionState(
                permissionState = permissionState,
                isFavoritesOnly = isFavoritesOnly,
                mediaFilter = mediaFilter,
                includeCuratedShowcase = includeCuratedShowcase,
                onRequestPermission = onRequestPermission,
                onToggleShowcase = onToggleShowcase,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columnCount),
                state = gridState,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        // Two-finger pinch-to-zoom smoothly switches density: 3 <-> 4 <-> 5 columns
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var pinchAccum = 1f
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    val zoom = event.calculateZoom()
                                    if (zoom != 1f) {
                                        pinchAccum *= zoom
                                        if (pinchAccum < 0.84f && phoneColumnCount < 5) {
                                            phoneColumnCount += 1
                                            pinchAccum = 1f
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else if (pinchAccum > 1.18f && phoneColumnCount > 3) {
                                            phoneColumnCount -= 1
                                            pinchAccum = 1f
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        event.changes.forEach { it.consume() }
                                    }
                                } else {
                                    pinchAccum = 1f
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .testTag("timeline_staggered_grid"),
                contentPadding = PaddingValues(
                    start = 0.dp,
                    end = 0.dp,
                    top = gridTopPadding,
                    bottom = 84.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                verticalArrangement = Arrangement.spacedBy(1.5.dp)
            ) {
                if (permissionState != PhotoPermissionState.GRANTED_FULL && !isFavoritesOnly) {
                    item(
                        key = "permission_banner",
                        contentType = "permission_banner",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        PermissionGlassBanner(
                            permissionState = permissionState,
                            accentColor = sectionAccent,
                            onRequestPermission = onRequestPermission,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }

                if (selectedAlbumTitle != null) {
                    item(
                        key = "album_filter_header",
                        contentType = "album_header",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        GlassSurface(
                            shape = BannerCardShape,
                            cornerRadiusDp = 24.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Album collection",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glassColors.textSecondary
                                    )
                                    Text(
                                        text = selectedAlbumTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = glassColors.textPrimary
                                    )
                                }
                                GlassButton(
                                    onClick = onClearAlbumFilter,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "All Albums",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }

                if (mediaSortOption.isDateSort || !isDedicatedMediaSection) {
                    dateGroupedPhotos.forEach { (dateLabel, sectionItems) ->
                        item(
                            key = "header_$dateLabel",
                            contentType = "date_header",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            val precomputedCount = dateSectionCounts[dateLabel] ?: ""
                            DateSectionHeader(
                                dateLabel = dateLabel,
                                countText = precomputedCount,
                                itemsFallback = if (precomputedCount.isEmpty()) sectionItems else emptyList(),
                                accentColor = sectionAccent,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }

                        items(
                            items = sectionItems,
                            key = { item -> item.stableKey },
                            contentType = { item -> if (item.isVideo) "video" else "photo" }
                        ) { item ->
                            PhotoGridThumbnailCard(
                                photo = item,
                                isSelected = selectedKeys.contains(item.stableKey),
                                isSelectionMode = isSelectionMode,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                onClick = {
                                    if (isSelectionMode) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedKeys = if (selectedKeys.contains(item.stableKey)) {
                                            selectedKeys - item.stableKey
                                        } else {
                                            selectedKeys + item.stableKey
                                        }
                                    } else {
                                        onPhotoClick(item)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedKeys = if (selectedKeys.contains(item.stableKey)) {
                                        selectedKeys - item.stableKey
                                    } else {
                                        selectedKeys + item.stableKey
                                    }
                                },
                                onFavoriteClick = { onToggleFavorite(item) }
                            )
                        }
                    }
                } else {
                    items(
                        items = sortedFlatPhotos,
                        key = { item -> item.stableKey },
                        contentType = { item -> if (item.isVideo) "video" else "photo" }
                    ) { item ->
                        PhotoGridThumbnailCard(
                            photo = item,
                            isSelected = selectedKeys.contains(item.stableKey),
                            isSelectionMode = isSelectionMode,
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            onClick = {
                                if (isSelectionMode) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedKeys = if (selectedKeys.contains(item.stableKey)) {
                                        selectedKeys - item.stableKey
                                    } else {
                                        selectedKeys + item.stableKey
                                    }
                                } else {
                                    onPhotoClick(item)
                                }
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedKeys = if (selectedKeys.contains(item.stableKey)) {
                                    selectedKeys - item.stableKey
                                } else {
                                    selectedKeys + item.stableKey
                                }
                            },
                            onFavoriteClick = { onToggleFavorite(item) }
                        )
                    }
                }
            }
        }

        if (showTopSectionHeader && effectiveSortMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { isSortMenuOpen = false }
                    )
                    .testTag("timeline_sort_dismiss_scrim")
            )
        }

        if (isSelectionMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(if (glassColors.isDark) Color(0xFF121212) else Color(0xFFF2F2F2))
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { selectedKeys = emptySet() }
                        .testTag("selection_clear_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear selection",
                        tint = glassColors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = "${selectedKeys.size} selected",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                )
            }
        } else if (showTopSectionHeader) {
            SectionHeaderAndSortBar(
                sectionFilter = mediaFilter,
                isFavoritesOnly = isFavoritesOnly,
                selectedSort = mediaSortOption,
                isBookPageView = isBookPageView,
                isSortMenuOpen = effectiveSortMenuOpen,
                onSortMenuOpenChanged = { isSortMenuOpen = it },
                accentColor = sectionAccent,
                hazeState = hazeState,
                onSelectSort = onSelectMediaSort,
                onToggleBookPageView = onToggleBookPageView,
                onOpenSettings = onOpenSettings,
                onOpenAboutDeveloper = onOpenAboutDeveloper,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

@Composable
private fun SectionHeaderAndSortBar(
    sectionFilter: MediaFilter,
    isFavoritesOnly: Boolean,
    selectedSort: MediaSortOption,
    isBookPageView: Boolean,
    isSortMenuOpen: Boolean,
    onSortMenuOpenChanged: (Boolean) -> Unit,
    accentColor: Color,
    hazeState: HazeState,
    onSelectSort: (MediaSortOption) -> Unit,
    onToggleBookPageView: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAboutDeveloper: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current

    val sectionTitle = when {
        isFavoritesOnly -> stringResource(R.string.nav_favorites)
        sectionFilter == MediaFilter.VIDEOS -> stringResource(R.string.nav_videos)
        else -> stringResource(R.string.nav_photos)
    }
    val headerTag = when {
        isFavoritesOnly -> "section_header_favorites"
        else -> "section_header_${sectionFilter.name.lowercase()}"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        GlassSectionHeaderBar(
            title = sectionTitle,
            accentColor = accentColor,
            hazeState = hazeState,
            onActionClick = {
                onSortMenuOpenChanged(!isSortMenuOpen)
            },
            actionContentDescription = "Menu",
            isActionActive = isSortMenuOpen,
            headerTestTag = headerTag,
            actionTestTag = "timeline_sort_button",
            modifier = Modifier.zIndex(1f)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 56.dp, end = 8.dp)
                .zIndex(2f),
            contentAlignment = Alignment.TopEnd
        ) {
            GlassPopupReveal(
                visible = isSortMenuOpen,
                initialScale = 0.96f,
                transformOrigin = TransformOrigin(1f, 0f)
            ) {
                GlassSurface(
                    hazeState = null,
                    shape = RoundedCornerShape(12.dp),
                    cornerRadiusDp = 12.dp,
                    tintOverride = if (glassColors.isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF),
                    shadowElevation = 2.dp,
                    borderWidth = 0.5.dp,
                    accentGlowColor = null,
                    modifier = Modifier
                        .widthIn(min = 232.dp, max = 264.dp)
                        .testTag("timeline_sort_dropdown")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ZMenuBookPageSettingsSection(
                            isBookPageView = isBookPageView,
                            accentColor = accentColor,
                            onToggleBookPageView = onToggleBookPageView,
                            onOpenFullSettings = {
                                onSortMenuOpenChanged(false)
                                onOpenSettings()
                            },
                            onOpenAboutDeveloper = {
                                onSortMenuOpenChanged(false)
                                onOpenAboutDeveloper()
                            },
                            showDividerBelow = true
                        )

                        Text(
                            text = stringResource(R.string.z_menu_sort_by),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = glassColors.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )

                        MediaSortOption.entries.forEach { option ->
                            val isSelected = option == selectedSort
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) {
                                            accentColor.copy(alpha = if (glassColors.isDark) 0.25f else 0.18f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .clickable {
                                        onSelectSort(option)
                                        onSortMenuOpenChanged(false)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                                    .testTag("sort_option_${option.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) accentColor else glassColors.textPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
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

@Composable
private fun DateSectionHeader(
    dateLabel: String,
    countText: String,
    itemsFallback: List<MediaItem>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val resolvedCountText = if (countText.isNotEmpty()) {
        countText
    } else {
        remember(itemsFallback) {
            var photos = 0
            var videos = 0
            for (item in itemsFallback) {
                if (item.type == MediaType.VIDEO) videos++ else photos++
            }
            when {
                photos > 0 && videos > 0 ->
                    "$photos ${if (photos == 1) "photo" else "photos"}, $videos ${if (videos == 1) "video" else "videos"}"
                videos > 0 ->
                    "$videos ${if (videos == 1) "video" else "videos"}"
                else ->
                    "$photos ${if (photos == 1) "photo" else "photos"}"
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = glassColors.textPrimary
        )
        GlassPillBadge(
            text = resolvedCountText,
            accentColor = accentColor
        )
    }
}

/**
 * Clean, sharp square 4-column gallery tile matching the reference grid layout:
 * flush edge-to-edge thumbnails separated by crisp 2.dp hairline grid lines, with no heavy scrims
 * or album labels obscuring the image.
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)
@Composable
private fun PhotoGridThumbnailCard(
    photo: MediaItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glassColors = LocalGlassColors.current
    val accentColor = MaterialTheme.colorScheme.primary

    val tilePlaceholderBg = if (glassColors.isDark) {
        Color(0xFF1A1A1A)
    } else {
        Color(0xFFEEEEEE)
    }

    with(sharedTransitionScope) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .sharedBounds(
                    sharedContentState = rememberSharedContentState(key = "media_${photo.stableKey}"),
                    animatedVisibilityScope = animatedVisibilityScope
                )
                .clip(RectangleShape)
                .background(tilePlaceholderBg)
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = LocalIndication.current,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .then(
                    if (isSelected) {
                        Modifier.border(width = 2.5.dp, color = accentColor, shape = RectangleShape)
                    } else Modifier
                )
                .testTag("photo_card_${photo.stableKey}")
        ) {
            val imageRequest = remember(photo.uriString, photo.sampleDrawableRes, photo.stableKey) {
                ImageRequest.Builder(context)
                    .data(photo.sampleDrawableRes ?: android.net.Uri.parse(photo.uriString))
                    .size(256, 256)
                    .precision(Precision.INEXACT)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .crossfade(false)
                    .allowHardware(true)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCacheKey(photo.stableKey)
                    .diskCacheKey(photo.stableKey)
                    .build()
            }

            AsyncImage(
                model = imageRequest,
                contentDescription = photo.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Compact duration tag on videos only (keeps photos 100% clean and uncluttered)
            if (photo.isVideo) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(VideoDurationPillShape)
                        .background(VideoDurationScrimColor)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("video_badge_${photo.stableKey}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Video",
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = photo.formattedDuration,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (photo.isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(FavoriteHaloColor)
                        .clickable(onClick = onFavoriteClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = stringResource(R.string.action_favorite),
                        tint = PrismRose,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            if (isSelected || isSelectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) accentColor else Color(0x66000000))
                        .border(
                            width = 1.5.dp,
                            color = if (isSelected) accentColor else Color.White.copy(alpha = 0.85f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionGlassBanner(
    permissionState: PhotoPermissionState,
    accentColor: Color,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val isPartial = permissionState == PhotoPermissionState.GRANTED_PARTIAL

    GlassSurface(
        shape = RoundedCornerShape(26.dp),
        cornerRadiusDp = 26.dp,
        accentGlowColor = accentColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("permission_banner_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isPartial) "Partial Media Access Active" else "Device MediaStore Access",
                    style = MaterialTheme.typography.titleMedium,
                    color = glassColors.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isPartial) {
                        "Android 14+ selected photos & videos active. Tap to grant more media."
                    } else {
                        "Grant MediaStore permission to load your personal device photos and videos alongside the GalleryGlass Showcase."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.textSecondary
                )
            }

            GlassButton(
                onClick = onRequestPermission,
                isSelected = true,
                accentColor = accentColor,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.testTag("grant_permission_button")
            ) {
                Text(
                    text = if (isPartial) "Manage" else "Allow",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun EmptyOrPermissionState(
    permissionState: PhotoPermissionState,
    isFavoritesOnly: Boolean,
    mediaFilter: MediaFilter,
    includeCuratedShowcase: Boolean,
    onRequestPermission: () -> Unit,
    onToggleShowcase: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val accentColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .testTag("empty_state_glass_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = when {
                isFavoritesOnly -> Icons.Filled.Favorite
                mediaFilter == MediaFilter.VIDEOS -> Icons.Outlined.VideoLibrary
                else -> Icons.Outlined.PhotoLibrary
            },
            contentDescription = null,
            tint = glassColors.textSecondary,
            modifier = Modifier.size(44.dp)
        )

        Text(
            text = when {
                isFavoritesOnly -> stringResource(R.string.empty_favorites_title)
                permissionState == PhotoPermissionState.DENIED -> stringResource(R.string.permission_title)
                mediaFilter == MediaFilter.VIDEOS -> "No videos found"
                else -> stringResource(R.string.empty_photos_title)
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = glassColors.textPrimary,
            textAlign = TextAlign.Center
        )

        Text(
            text = when {
                isFavoritesOnly -> stringResource(R.string.empty_favorites_subtitle)
                permissionState == PhotoPermissionState.DENIED -> stringResource(R.string.permission_subtitle)
                mediaFilter == MediaFilter.VIDEOS -> "Videos on this device appear here."
                else -> stringResource(R.string.empty_photos_subtitle)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = glassColors.textSecondary,
            textAlign = TextAlign.Center
        )

        if (!isFavoritesOnly && permissionState != PhotoPermissionState.GRANTED_FULL) {
            GlassButton(
                onClick = onRequestPermission,
                isSelected = true,
                accentColor = accentColor,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("empty_grant_permission_button")
            ) {
                Text(
                    text = stringResource(R.string.permission_grant_button),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        if (!isFavoritesOnly) {
            Row(
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.settings_include_samples),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = includeCuratedShowcase,
                    onCheckedChange = onToggleShowcase,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accentColor
                    )
                )
            }
        }
    }
}
