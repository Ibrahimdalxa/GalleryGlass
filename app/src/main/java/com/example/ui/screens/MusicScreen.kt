package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Person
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.domain.model.AudioTrack
import com.example.domain.model.MusicBrowseTab
import com.example.domain.model.MusicGroup
import com.example.domain.model.MusicSortOption
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassGliderEasing
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassPopupReveal
import com.example.ui.components.GlassSectionHeaderBar
import com.example.ui.components.GlassSurface
import com.example.ui.components.MusicArtworkCard
import com.example.ui.components.MusicMiniPlayerBar
import com.example.ui.components.ZMenuBookPageSettingsSection
import com.example.ui.components.hazeClean
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.viewmodel.AudioProgressState
import com.example.ui.viewmodel.MusicUiState
import dev.chrisbanes.haze.HazeState

/**
 * Completely separate Offline-Only Music Section with Apple Liquid Glass UI.
 *
 * Features:
 * - Floating Liquid Glass search bar + sort menu + 4-way spring-sliding browse tabs
 *   (`Songs | Albums | Artists | Folders`).
 * - Play All & Shuffle quick controls, album/artist/folder drill-down views, and instant search.
 * - Floating Liquid Glass mini-player bar docked above the bottom navigation pill.
 */
@Composable
fun MusicScreen(
    uiState: MusicUiState,
    progressState: AudioProgressState,
    hazeState: HazeState,
    onRequestAudioPermission: () -> Unit,
    onRescanAudio: () -> Unit,
    onSelectBrowseTab: (MusicBrowseTab) -> Unit,
    onOpenGroup: (String?) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSelectSortOption: (MusicSortOption) -> Unit,
    onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
    onPlayAll: (List<AudioTrack>, Boolean) -> Unit,
    onOpenNowPlayingSheet: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onClosePlayback: () -> Unit,
    isBookPageView: Boolean = true,
    onToggleBookPageView: (Boolean) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenAboutDeveloper: () -> Unit = {},
    suppressMenus: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hasMiniPlayer = uiState.currentTrack != null
    val bottomContentPadding = if (hasMiniPlayer) 208.dp else 132.dp
    val showFullHeader = uiState.hasAudioPermission && uiState.allTracks.isNotEmpty()
    var isSortMenuOpen by remember { mutableStateOf(false) }
    var isSearchExpanded by remember { mutableStateOf(uiState.searchQuery.isNotEmpty()) }
    val showSearchField = isSearchExpanded || uiState.searchQuery.isNotEmpty()

    LaunchedEffect(suppressMenus) {
        if (suppressMenus) {
            isSortMenuOpen = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { isSortMenuOpen = false }
    }

    val effectiveSortMenuOpen = isSortMenuOpen && !suppressMenus

    BackHandler(enabled = uiState.selectedGroupId != null) {
        onOpenGroup(null)
    }
    BackHandler(enabled = showFullHeader && showSearchField) {
        onSearchQueryChanged("")
        isSearchExpanded = false
    }
    BackHandler(enabled = showFullHeader && effectiveSortMenuOpen) {
        isSortMenuOpen = false
    }

    Box(modifier = modifier.fillMaxSize().testTag("music_screen")) {
        when {
            !uiState.hasAudioPermission -> {
                MusicPermissionOrEmptyState(
                    isPermissionMissing = true,
                    onPrimaryAction = onRequestAudioPermission,
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeClean(state = hazeState)
                )
            }

            uiState.allTracks.isEmpty() && !uiState.isLoading -> {
                MusicPermissionOrEmptyState(
                    isPermissionMissing = false,
                    onPrimaryAction = onRescanAudio,
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeClean(state = hazeState)
                )
            }

            else -> {
                val browseEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
                AnimatedContent(
                    targetState = Pair(uiState.activeBrowseTab, uiState.selectedGroupId),
                    transitionSpec = {
                        val fromIdx = MusicBrowseTab.entries.indexOf(initialState.first)
                        val toIdx = MusicBrowseTab.entries.indexOf(targetState.first)
                        val dir = if (toIdx >= fromIdx) 1 else -1
                        (slideInHorizontally(
                            animationSpec = tween(durationMillis = 250, easing = browseEase),
                            initialOffsetX = { fullWidth -> dir * (fullWidth / 14) }
                        ) + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(durationMillis = 210, easing = browseEase),
                                targetOffsetX = { fullWidth -> -dir * (fullWidth / 16) }
                            ) + fadeOut(tween(160)))
                    },
                    label = "music_browse_tab_content",
                    modifier = Modifier.fillMaxSize()
                ) { (browseTab, selectedGroupId) ->
                    when {
                        browseTab == MusicBrowseTab.ALBUMS && selectedGroupId == null -> {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 158.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .hazeClean(state = hazeState)
                                    .testTag("music_albums_grid"),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = statusBarTopPadding + 140.dp,
                                    bottom = bottomContentPadding
                                ),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(
                                    items = uiState.groups,
                                    key = { it.id },
                                    contentType = { "music_album" }
                                ) { group ->
                                    MusicAlbumGridCard(
                                        group = group,
                                        onClick = { onOpenGroup(group.id) }
                                    )
                                }
                            }
                        }

                        (browseTab == MusicBrowseTab.ARTISTS || browseTab == MusicBrowseTab.FOLDERS) &&
                            selectedGroupId == null -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .hazeClean(state = hazeState)
                                    .testTag("music_groups_list"),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = statusBarTopPadding + 140.dp,
                                    bottom = bottomContentPadding
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(
                                    items = uiState.groups,
                                    key = { it.id },
                                    contentType = { "music_group" }
                                ) { group ->
                                    MusicGroupRowCard(
                                        group = group,
                                        isFolder = browseTab == MusicBrowseTab.FOLDERS,
                                        onClick = { onOpenGroup(group.id) }
                                    )
                                }
                            }
                        }

                        else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeClean(state = hazeState)
                        .testTag("music_songs_list"),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = statusBarTopPadding + 140.dp,
                        bottom = bottomContentPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (uiState.selectedGroupTitle != null) {
                        item(
                            key = "selected_group_header",
                            contentType = "selected_group_header"
                        ) {
                            GlassSurface(
                                hazeState = null,
                                shape = RoundedCornerShape(24.dp),
                                cornerRadiusDp = 24.dp,
                                accentGlowColor = null,
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(PrismCyan.copy(alpha = 0.20f))
                                            .clickable { onOpenGroup(null) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Back to ${uiState.activeBrowseTab.label}",
                                            tint = PrismCyan,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = uiState.activeBrowseTab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glassColors.textSecondary
                                        )
                                        Text(
                                            text = uiState.selectedGroupTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = glassColors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    GlassPillBadge(
                                        text = "${uiState.visibleTracks.size}",
                                        accentColor = PrismCyan
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.visibleTracks.isNotEmpty()) {
                        item(
                            key = "music_quick_actions",
                            contentType = "music_action_bar"
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassButton(
                                    onClick = { onPlayAll(uiState.visibleTracks, false) },
                                    isSelected = true,
                                    accentColor = PrismCyan,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("music_play_all_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = glassColors.textPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = "Play All",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }

                                GlassButton(
                                    onClick = { onPlayAll(uiState.visibleTracks, true) },
                                    accentColor = PrismCyan,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("music_shuffle_all_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Shuffle,
                                        contentDescription = null,
                                        tint = glassColors.textPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Shuffle",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = uiState.visibleTracks,
                        key = { track -> track.id },
                        contentType = { "music_track" }
                    ) { track ->
                        val isCurrent = uiState.currentTrack?.id == track.id
                        MusicTrackRowCard(
                            track = track,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && uiState.isPlaying,
                            onClick = { onPlayTrack(track, uiState.visibleTracks) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
                        }
                    }
                }
            }
        }

        // Full-screen transparent dismiss scrim when the Music Z menu is open
        if (showFullHeader && effectiveSortMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { isSortMenuOpen = false }
                    )
                    .testTag("music_sort_dismiss_scrim")
            )
        }

        // Floating Liquid Glass Top Header + Inline Search + Sort + Category Filter Bar
        if (showFullHeader) {
            MusicTopControlBar(
                searchQuery = uiState.searchQuery,
                activeTab = uiState.activeBrowseTab,
                sortOption = uiState.sortOption,
                isBookPageView = isBookPageView,
                isSortMenuOpen = effectiveSortMenuOpen,
                onSortMenuOpenChanged = { isSortMenuOpen = it },
                isSearchExpanded = showSearchField,
                onSearchExpandedChanged = { isSearchExpanded = it },
                hazeState = hazeState,
                onSearchQueryChanged = onSearchQueryChanged,
                onSelectTab = onSelectBrowseTab,
                onSelectSort = onSelectSortOption,
                onToggleBookPageView = onToggleBookPageView,
                onOpenSettings = onOpenSettings,
                onOpenAboutDeveloper = onOpenAboutDeveloper,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        } else {
            MusicCompactHeader(
                hazeState = hazeState,
                onRescanOrRequest = if (uiState.hasAudioPermission) onRescanAudio else onRequestAudioPermission,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        // Floating Liquid Glass Mini-Player docked cleanly above GlassBottomBar
        AnimatedVisibility(
            visible = uiState.currentTrack != null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp)
                .padding(bottom = 94.dp)
                .widthIn(max = 540.dp)
        ) {
            val isTrackPresent = uiState.currentTrack != null
            uiState.currentTrack?.let { activeTrack ->
                MusicMiniPlayerBar(
                    track = activeTrack,
                    isPlaying = uiState.isPlaying,
                    progressState = progressState,
                    hazeState = if (isTrackPresent) hazeState else null,
                    onOpenSheet = onOpenNowPlayingSheet,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onClosePlayback = onClosePlayback
                )
            }
        }
    }
}

@Composable
private fun MusicCompactHeader(
    hazeState: HazeState,
    onRescanOrRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        GlassSectionHeaderBar(
            title = stringResource(R.string.nav_music),
            accentColor = PrismEmerald,
            hazeState = hazeState,
            onActionClick = onRescanOrRequest,
            actionContentDescription = "Refresh offline music library",
            actionIcon = Icons.Filled.Refresh,
            headerTestTag = "music_compact_header",
            actionTestTag = "music_compact_refresh_button"
        )
    }
}

@Composable
private fun MusicTopControlBar(
    searchQuery: String,
    activeTab: MusicBrowseTab,
    sortOption: MusicSortOption,
    isBookPageView: Boolean,
    isSortMenuOpen: Boolean,
    onSortMenuOpenChanged: (Boolean) -> Unit,
    isSearchExpanded: Boolean,
    onSearchExpandedChanged: (Boolean) -> Unit,
    hazeState: HazeState,
    onSearchQueryChanged: (String) -> Unit,
    onSelectTab: (MusicBrowseTab) -> Unit,
    onSelectSort: (MusicSortOption) -> Unit,
    onToggleBookPageView: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAboutDeveloper: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val tabs = remember { MusicBrowseTab.entries }
    val selectedIdx = tabs.indexOf(activeTab).coerceAtLeast(0)
    val showSearchField = isSearchExpanded || searchQuery.isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.zIndex(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Unified minimalist "Music" pill (with 1-tap inline search) + detached circular Z-sort badge
            GlassSectionHeaderBar(
                title = stringResource(R.string.nav_music),
                accentColor = PrismCyan,
                hazeState = hazeState,
                onActionClick = {
                    onSortMenuOpenChanged(!isSortMenuOpen)
                },
                actionContentDescription = "Sort music (${sortOption.label})",
                isActionActive = isSortMenuOpen,
                headerTestTag = "music_search_bar",
                actionTestTag = "music_sort_button",
                trailingPillContent = if (!showSearchField) {
                    {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    onSortMenuOpenChanged(false)
                                    onSearchExpandedChanged(true)
                                }
                                .testTag("music_expand_search_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search offline music",
                                tint = if (glassColors.isDark) Color(0xD9FFFFFF) else glassColors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    null
                },
                customPillContent = if (showSearchField) {
                    {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search offline music",
                                tint = if (glassColors.isDark) Color(0xE6FFFFFF) else glassColors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.music_search_placeholder),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (glassColors.isDark) Color(0xCCFFFFFF) else glassColors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChanged,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = if (glassColors.isDark) Color.White else glassColors.textPrimary
                                    ),
                                    cursorBrush = SolidColor(PrismCyan),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onSearchQueryChanged("")
                                        onSearchExpandedChanged(false)
                                    }
                                    .testTag("music_close_search_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close search",
                                    tint = if (glassColors.isDark) Color(0xE6FFFFFF) else glassColors.textPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                } else {
                    null
                }
            )

            // Row 2: Equal-width spring-sliding Liquid Glass Browse Tabs
            GlassSurface(
                hazeState = hazeState,
                shape = CircleShape,
                cornerRadiusDp = 24.dp,
                blurRadius = 20.dp,
                accentGlowColor = null,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("music_browse_tabs")
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                ) {
                    val density = LocalDensity.current
                    val tabWidth = maxWidth / tabs.size
                    val tabWidthPx = with(density) { tabWidth.toPx() }
                    val gliderTranslationX by animateFloatAsState(
                        targetValue = tabWidthPx * selectedIdx,
                        animationSpec = tween(
                            durationMillis = 480,
                            easing = GlassGliderEasing
                        ),
                        label = "music_tab_slide"
                    )

                    val pillBrush = remember(glassColors.isDark) {
                        Brush.verticalGradient(
                            colors = if (glassColors.isDark) {
                                listOf(
                                    Color.White.copy(alpha = 0.22f),
                                    PrismCyan.copy(alpha = 0.26f)
                                )
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.96f),
                                    PrismCyan.copy(alpha = 0.18f)
                                )
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                translationX = gliderTranslationX
                            }
                            .width(tabWidth)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(pillBrush)
                            .border(
                                width = 0.75.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (glassColors.isDark) 0.65f else 0.90f),
                                        PrismCyan.copy(alpha = 0.30f)
                                    )
                                ),
                                shape = CircleShape
                            )
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEach { tab ->
                            val isSelected = tab == activeTab
                            val interaction = remember { MutableInteractionSource() }
                            val tabLabelColor by animateColorAsState(
                                targetValue = if (isSelected) {
                                    glassColors.textPrimary
                                } else {
                                    glassColors.textPrimary.copy(alpha = 0.62f)
                                },
                                animationSpec = tween(durationMillis = 260),
                                label = "music_tab_label_${tab.name}"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .semantics {
                                        selected = isSelected
                                        role = Role.Tab
                                        contentDescription = "${tab.label} tab"
                                    }
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = null,
                                        onClick = {
                                            onSortMenuOpenChanged(false)
                                            onSelectTab(tab)
                                        }
                                    )
                                    .testTag("music_tab_${tab.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.label,
                                    color = tabLabelColor,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Liquid Glass Sort Dropdown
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
                    accentGlowColor = PrismEmerald,
                    shadowElevation = 18.dp,
                    borderWidth = 0.5.dp,
                    modifier = Modifier
                        .widthIn(min = 256.dp, max = 282.dp)
                        .testTag("music_sort_dropdown")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ZMenuBookPageSettingsSection(
                            isBookPageView = isBookPageView,
                            accentColor = PrismEmerald,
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
                            color = PrismEmerald,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )

                        MusicSortOption.entries.forEach { opt ->
                            val isSelected = opt == sortOption
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) {
                                            PrismEmerald.copy(alpha = if (glassColors.isDark) 0.25f else 0.18f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .clickable {
                                        onSelectSort(opt)
                                        onSortMenuOpenChanged(false)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = opt.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) PrismEmerald else glassColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = PrismEmerald,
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
private fun MusicTrackRowCard(
    track: AudioTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    GlassSurface(
        hazeState = null,
        shape = RoundedCornerShape(20.dp),
        cornerRadiusDp = 20.dp,
        overlayTint = if (isCurrent) {
            PrismCyan.copy(alpha = if (glassColors.isDark) 0.16f else 0.12f)
        } else {
            Color.Transparent
        },
        accentGlowColor = null,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("music_track_${track.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MusicArtworkCard(
                albumArtUri = track.albumArtUri,
                contentDescription = track.title,
                cornerRadius = 12.dp,
                accentColor = PrismCyan,
                artworkSizePx = 160,
                modifier = Modifier.size(48.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isCurrent) PrismCyan else glassColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.displayArtist} • ${track.displayAlbum}",
                    style = MaterialTheme.typography.bodySmall,
                    color = glassColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isCurrent) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = if (isPlaying) "Playing" else "Paused",
                    tint = PrismCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = track.formattedDuration,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (isCurrent) PrismEmerald else glassColors.textSecondary
            )
        }
    }
}

@Composable
private fun MusicAlbumGridCard(
    group: MusicGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    GlassSurface(
        hazeState = null,
        shape = RoundedCornerShape(24.dp),
        cornerRadiusDp = 24.dp,
        accentGlowColor = PrismEmerald,
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("music_album_${group.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MusicArtworkCard(
                albumArtUri = group.coverArtUri,
                contentDescription = group.name,
                cornerRadius = 18.dp,
                accentColor = PrismEmerald,
                artworkSizePx = 420,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${group.subtitle} • ${group.trackCountText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MusicGroupRowCard(
    group: MusicGroup,
    isFolder: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    GlassSurface(
        hazeState = null,
        shape = RoundedCornerShape(22.dp),
        cornerRadiusDp = 22.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("music_group_${group.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(PrismEmerald.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFolder) Icons.Outlined.Folder else Icons.Outlined.Person,
                    contentDescription = null,
                    tint = PrismEmerald,
                    modifier = Modifier.size(23.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = glassColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = group.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = glassColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            GlassPillBadge(
                text = group.trackCountText,
                accentColor = PrismEmerald
            )
        }
    }
}

@Composable
private fun MusicPermissionOrEmptyState(
    isPermissionMissing: Boolean,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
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
            accentGlowColor = PrismEmerald,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(if (isPermissionMissing) "music_permission_card" else "music_empty_card")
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
                                    PrismEmerald.copy(alpha = 0.30f),
                                    PrismCyan.copy(alpha = 0.24f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPermissionMissing) Icons.Filled.LibraryMusic else Icons.Outlined.Album,
                        contentDescription = null,
                        tint = PrismEmerald,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = stringResource(
                        if (isPermissionMissing) R.string.music_permission_title else R.string.music_empty_title
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    color = glassColors.textPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(
                        if (isPermissionMissing) R.string.music_permission_subtitle else R.string.music_empty_subtitle
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textSecondary,
                    textAlign = TextAlign.Center
                )

                GlassButton(
                    onClick = onPrimaryAction,
                    isSelected = true,
                    accentColor = PrismEmerald,
                    modifier = Modifier.testTag(
                        if (isPermissionMissing) "music_grant_permission_button" else "music_rescan_button"
                    )
                ) {
                    Icon(
                        imageVector = if (isPermissionMissing) Icons.Filled.LibraryMusic else Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPermissionMissing) {
                            stringResource(R.string.music_permission_button)
                        } else {
                            "Rescan Device"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
