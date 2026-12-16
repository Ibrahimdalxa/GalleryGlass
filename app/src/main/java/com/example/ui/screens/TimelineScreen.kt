package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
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
import com.example.ui.components.hazeClean
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismAmber
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismRose
import com.example.ui.viewmodel.PhotoPermissionState
import dev.chrisbanes.haze.HazeState

private val BannerCardShape = RoundedCornerShape(24.dp)
private val VideoDurationPillShape = RoundedCornerShape(6.dp)
private val VideoDurationScrimColor = Color(0xB3070B14)
private val FavoriteHaloColor = Color(0x73070B14)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun TimelineScreen(
    dateGroupedPhotos: Map<String, List<MediaItem>>,
    sortedFlatPhotos: List<MediaItem>,
    mediaFilter: MediaFilter,
    mediaSortOption: MediaSortOption,
    permissionState: PhotoPermissionState,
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
    val isDedicatedMediaSection = !isFavoritesOnly && selectedAlbumTitle == null &&
        (mediaFilter == MediaFilter.PHOTOS || mediaFilter == MediaFilter.VIDEOS)
    val showTopSectionHeader = selectedAlbumTitle == null && (isDedicatedMediaSection || isFavoritesOnly)
    val sectionAccent = when {
        isFavoritesOnly -> PrismRose
        mediaFilter == MediaFilter.VIDEOS -> PrismAmber
        else -> PrismCyan
    }
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val gridTopPadding = if (showTopSectionHeader) {
        statusBarTopPadding + 86.dp
    } else {
        statusBarTopPadding + 12.dp
    }
    var isSortMenuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(suppressMenus) {
        if (suppressMenus) {
            isSortMenuOpen = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { isSortMenuOpen = false }
    }

    val effectiveSortMenuOpen = isSortMenuOpen && !suppressMenus

    BackHandler(enabled = showTopSectionHeader && effectiveSortMenuOpen) {
        isSortMenuOpen = false
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Dense 4-column classic gallery mosaic on phones (matches reference sketch);
        // scales cleanly to 6 columns on Medium and 8 columns on Expanded tablets.
        val columnCount = when {
            maxWidth >= 840.dp -> 8
            maxWidth >= 600.dp -> 6
            else -> 4
        }

        if (sortedFlatPhotos.isEmpty()) {
            EmptyOrPermissionState(
                permissionState = permissionState,
                isFavoritesOnly = isFavoritesOnly,
                mediaFilter = mediaFilter,
                includeCuratedShowcase = includeCuratedShowcase,
                onRequestPermission = onRequestPermission,
                onToggleShowcase = onToggleShowcase,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeClean(state = hazeState)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columnCount),
                state = gridState,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeClean(state = hazeState)
                    .testTag("timeline_staggered_grid"),
                contentPadding = PaddingValues(
                    start = 0.dp,
                    end = 0.dp,
                    top = gridTopPadding,
                    bottom = 132.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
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
                            modifier = Modifier
                                .animateItem()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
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
                                .animateItem()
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
                                        text = "ALBUM COLLECTION",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrismCyan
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
                            DateSectionHeader(
                                dateLabel = dateLabel,
                                items = sectionItems,
                                accentColor = sectionAccent,
                                modifier = Modifier
                                    .animateItem()
                                    .padding(horizontal = 16.dp)
                            )
                        }

                        items(
                            items = sectionItems,
                            key = { item -> item.stableKey },
                            contentType = { "media_card" }
                        ) { item ->
                            PhotoGridThumbnailCard(
                                photo = item,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                onClick = { onPhotoClick(item) },
                                onFavoriteClick = { onToggleFavorite(item) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                } else {
                    items(
                        items = sortedFlatPhotos,
                        key = { item -> item.stableKey },
                        contentType = { "media_card" }
                    ) { item ->
                        PhotoGridThumbnailCard(
                            photo = item,
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            onClick = { onPhotoClick(item) },
                            onFavoriteClick = { onToggleFavorite(item) },
                            modifier = Modifier.animateItem()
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

        if (showTopSectionHeader) {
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
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        GlassSectionHeaderBar(
            title = sectionTitle,
            accentColor = accentColor,
            hazeState = hazeState,
            onActionClick = {
                onSortMenuOpenChanged(!isSortMenuOpen)
            },
            actionContentDescription = "View settings and sort $sectionTitle (${selectedSort.label})",
            isActionActive = isSortMenuOpen,
            headerTestTag = headerTag,
            actionTestTag = "timeline_sort_button",
            modifier = Modifier.zIndex(1f)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 60.dp)
                .zIndex(2f),
            contentAlignment = Alignment.TopEnd
        ) {
            GlassPopupReveal(
                visible = isSortMenuOpen,
                initialScale = 0.92f,
                transformOrigin = TransformOrigin(1f, 0f)
            ) {
                GlassSurface(
                    hazeState = hazeState,
                    shape = RoundedCornerShape(24.dp),
                    cornerRadiusDp = 24.dp,
                    blurRadius = 24.dp,
                    tintOverride = if (glassColors.isDark) Color(0xD112141A) else null,
                    shadowElevation = 18.dp,
                    borderWidth = 0.5.dp,
                    accentGlowColor = accentColor,
                    modifier = Modifier
                        .widthIn(min = 256.dp, max = 282.dp)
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
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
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
    items: List<MediaItem>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val countText = remember(items) {
        val photos = items.count { it.type == MediaType.PHOTO }
        val videos = items.count { it.type == MediaType.VIDEO }
        when {
            photos > 0 && videos > 0 -> {
                "$photos ${if (photos == 1) "photo" else "photos"}, $videos ${if (videos == 1) "video" else "videos"}"
            }
            videos > 0 -> {
                "$videos ${if (videos == 1) "video" else "videos"}"
            }
            else -> {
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
            text = countText,
            accentColor = accentColor
        )
    }
}

/**
 * Clean, sharp square 4-column gallery tile matching the reference grid layout:
 * flush edge-to-edge thumbnails separated by crisp 2.dp hairline grid lines, with no heavy scrims
 * or album labels obscuring the image.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun PhotoGridThumbnailCard(
    photo: MediaItem,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glassColors = LocalGlassColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "thumbnail_scale"
    )

    val tilePlaceholderBg = if (glassColors.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color(0x140F172A)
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
                .then(
                    if (isPressed) {
                        Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                    } else Modifier
                )
                .clip(RectangleShape)
                .background(tilePlaceholderBg)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick
                )
                .testTag("photo_card_${photo.stableKey}")
        ) {
            val imageRequest = remember(photo.uriString, photo.sampleDrawableRes) {
                ImageRequest.Builder(context)
                    .data(photo.sampleDrawableRes ?: android.net.Uri.parse(photo.uriString))
                    .size(320, 320)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .crossfade(false)
                    .allowHardware(true)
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
    val accentColor = when {
        isFavoritesOnly -> PrismRose
        mediaFilter == MediaFilter.VIDEOS -> PrismAmber
        else -> PrismCyan
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            hazeState = null,
            shape = RoundedCornerShape(32.dp),
            cornerRadiusDp = 32.dp,
            accentGlowColor = accentColor,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("empty_state_glass_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.28f),
                                    PrismRose.copy(alpha = 0.20f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isFavoritesOnly -> Icons.Filled.Favorite
                            mediaFilter == MediaFilter.VIDEOS -> Icons.Outlined.VideoLibrary
                            else -> Icons.Outlined.AutoStories
                        },
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = when {
                        isFavoritesOnly -> stringResource(R.string.empty_favorites_title)
                        permissionState == PhotoPermissionState.DENIED -> stringResource(R.string.permission_title)
                        mediaFilter == MediaFilter.VIDEOS -> "No Videos Found"
                        mediaFilter == MediaFilter.PHOTOS -> "No Photos Found"
                        else -> stringResource(R.string.empty_photos_title)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = glassColors.textPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = when {
                        isFavoritesOnly -> stringResource(R.string.empty_favorites_subtitle)
                        permissionState == PhotoPermissionState.DENIED -> stringResource(R.string.permission_subtitle)
                        mediaFilter == MediaFilter.VIDEOS -> "Record or add videos to your device, or enable the Curated Showcase below."
                        mediaFilter == MediaFilter.PHOTOS -> "Capture or add photos to your device, or enable the Curated Showcase below."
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
                        modifier = Modifier.testTag("empty_grant_permission_button")
                    ) {
                        Icon(
                            imageVector = if (mediaFilter == MediaFilter.VIDEOS) {
                                Icons.Outlined.VideoLibrary
                            } else {
                                Icons.Outlined.PhotoLibrary
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.permission_grant_button),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                if (!isFavoritesOnly) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.settings_include_samples),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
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
    }
}
