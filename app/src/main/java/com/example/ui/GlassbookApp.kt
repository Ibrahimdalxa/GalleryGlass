package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.AboutDeveloperDialog
import com.example.ui.components.GlassBottomBar
import com.example.ui.components.GlassTabItem
import com.example.ui.components.GlassbookDestinations
import com.example.ui.components.MusicNowPlayingSheet
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.PhotoViewerScreen
import com.example.ui.screens.SettingsGlassSheet
import com.example.ui.screens.TimelineScreen
import com.example.domain.model.MediaFilter
import com.example.domain.model.ViewerTransitionStyle
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismAmber
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.PrismRose
import com.example.ui.theme.PrismViolet
import com.example.ui.viewmodel.GalleryViewModel
import com.example.ui.viewmodel.GlassbookTab
import com.example.ui.viewmodel.MusicViewModel
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GlassbookApp(
    viewModel: GalleryViewModel,
    musicViewModel: MusicViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val musicUiState by musicViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val glassColors = LocalGlassColors.current
    val mainHazeState = remember { HazeState() }
    val coroutineScope = rememberCoroutineScope()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: GlassbookDestinations.PHOTOS

    val photosGridState = rememberLazyGridState()
    val videosGridState = rememberLazyGridState()
    val albumsGridState = rememberLazyGridState()
    val favoritesGridState = rememberLazyGridState()
    val musicListState = rememberLazyListState()
    val isBookPageView = uiState.transitionStyle == ViewerTransitionStyle.BOOK_PAGE
    val toggleBookPageView: (Boolean) -> Unit = { enabled ->
        viewModel.setTransitionStyle(
            if (enabled) ViewerTransitionStyle.BOOK_PAGE else ViewerTransitionStyle.SLIDE
        )
    }
    val openSettingsSheet: () -> Unit = { viewModel.setSettingsSheetVisible(true) }
    var isAboutDeveloperOpen by remember { mutableStateOf(false) }
    val openAboutDeveloper = { isAboutDeveloperOpen = true }
    val suppressMenus = isAboutDeveloperOpen || uiState.isSettingsSheetVisible

    val tabItems = remember {
        listOf(
            GlassTabItem(
                route = GlassbookDestinations.PHOTOS,
                label = "Photos",
                selectedIcon = Icons.Filled.PhotoLibrary,
                unselectedIcon = Icons.Outlined.PhotoLibrary,
                accentColor = PrismCyan
            ),
            GlassTabItem(
                route = GlassbookDestinations.VIDEOS,
                label = "Videos",
                selectedIcon = Icons.Filled.VideoLibrary,
                unselectedIcon = Icons.Outlined.VideoLibrary,
                accentColor = PrismCyan
            ),
            GlassTabItem(
                route = GlassbookDestinations.ALBUMS,
                label = "Albums",
                selectedIcon = Icons.Filled.Collections,
                unselectedIcon = Icons.Outlined.Collections,
                accentColor = PrismCyan
            ),
            GlassTabItem(
                route = GlassbookDestinations.FAVORITES,
                label = "Favorites",
                selectedIcon = Icons.Filled.Favorite,
                unselectedIcon = Icons.Outlined.FavoriteBorder,
                accentColor = PrismCyan
            ),
            GlassTabItem(
                route = GlassbookDestinations.MUSIC,
                label = "Music",
                selectedIcon = Icons.Filled.MusicNote,
                unselectedIcon = Icons.Outlined.MusicNote,
                accentColor = PrismCyan
            )
        )
    }

    LaunchedEffect(currentRoute) {
        when (currentRoute) {
            GlassbookDestinations.PHOTOS -> viewModel.selectTab(GlassbookTab.PHOTOS)
            GlassbookDestinations.VIDEOS -> viewModel.selectTab(GlassbookTab.VIDEOS)
            GlassbookDestinations.ALBUMS -> viewModel.selectTab(GlassbookTab.ALBUMS)
            GlassbookDestinations.FAVORITES -> viewModel.selectTab(GlassbookTab.FAVORITES)
            GlassbookDestinations.MUSIC -> Unit
        }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.onPermissionOrLifecycleRefresh(context)
            musicViewModel.refreshPermissionAndLibrary(context)
        }
    }

    // Automatically pause offline music whenever the user opens or swipes onto a video
    LaunchedEffect(uiState.isViewerOpen, uiState.currentViewerIndex, uiState.viewerPhotos) {
        if (uiState.isViewerOpen) {
            val activeItem = uiState.viewerPhotos.getOrNull(uiState.currentViewerIndex)
            if (activeItem?.isVideo == true) {
                musicViewModel.pauseIfPlaying()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onPermissionOrLifecycleRefresh(context, forceReload = true)
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        musicViewModel.refreshPermissionAndLibrary(context, forceReload = true)
    }

    val deleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) {
        // ContentObserver automatically emits the updated media list after system deletion completes
    }

    LaunchedEffect(viewModel) {
        viewModel.deleteIntentSenderRequests.collectLatest { intentSender ->
            runCatching {
                deleteRequestLauncher.launch(
                    IntentSenderRequest.Builder(intentSender).build()
                )
            }
        }
    }

    val requestMediaPermissions: () -> Unit = {
        val permissions = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }
        permissionLauncher.launch(permissions)
    }

    val requestAudioPermission: () -> Unit = {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        audioPermissionLauncher.launch(permission)
    }

    BackHandler(enabled = !uiState.isViewerOpen && !musicUiState.isPlayerSheetOpen && uiState.selectedAlbumId != null) {
        viewModel.openAlbum(null)
    }

    SharedTransitionLayout {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            AppAmbientBackdrop(
                dominant = uiState.currentPalette.dominant,
                vibrant = uiState.currentPalette.vibrant,
                isDark = glassColors.isDark,
                modifier = Modifier.fillMaxSize()
            )
            val tabOrder = remember(tabItems) {
                tabItems.mapIndexed { idx, tab -> tab.route to idx }.toMap()
            }
            val smoothTabEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
            NavHost(
                navController = navController,
                startDestination = GlassbookDestinations.PHOTOS,
                enterTransition = {
                    val fromIdx = tabOrder[initialState.destination.route] ?: 0
                    val toIdx = tabOrder[targetState.destination.route] ?: 0
                    val dir = if (toIdx >= fromIdx) 1 else -1
                    slideInHorizontally(
                        animationSpec = tween(durationMillis = 260, easing = smoothTabEase),
                        initialOffsetX = { fullWidth -> dir * (fullWidth / 14) }
                    ) + fadeIn(animationSpec = tween(durationMillis = 210))
                },
                exitTransition = {
                    val fromIdx = tabOrder[initialState.destination.route] ?: 0
                    val toIdx = tabOrder[targetState.destination.route] ?: 0
                    val dir = if (toIdx >= fromIdx) 1 else -1
                    slideOutHorizontally(
                        animationSpec = tween(durationMillis = 240, easing = smoothTabEase),
                        targetOffsetX = { fullWidth -> -dir * (fullWidth / 16) }
                    ) + fadeOut(animationSpec = tween(durationMillis = 170))
                },
                popEnterTransition = {
                    val fromIdx = tabOrder[initialState.destination.route] ?: 0
                    val toIdx = tabOrder[targetState.destination.route] ?: 0
                    val dir = if (toIdx >= fromIdx) 1 else -1
                    slideInHorizontally(
                        animationSpec = tween(durationMillis = 260, easing = smoothTabEase),
                        initialOffsetX = { fullWidth -> dir * (fullWidth / 14) }
                    ) + fadeIn(animationSpec = tween(durationMillis = 210))
                },
                popExitTransition = {
                    val fromIdx = tabOrder[initialState.destination.route] ?: 0
                    val toIdx = tabOrder[targetState.destination.route] ?: 0
                    val dir = if (toIdx >= fromIdx) 1 else -1
                    slideOutHorizontally(
                        animationSpec = tween(durationMillis = 240, easing = smoothTabEase),
                        targetOffsetX = { fullWidth -> -dir * (fullWidth / 16) }
                    ) + fadeOut(animationSpec = tween(durationMillis = 170))
                },
                modifier = Modifier.fillMaxSize()
            ) {
                composable(route = GlassbookDestinations.PHOTOS) {
                    AnimatedContent(
                        targetState = !uiState.isViewerOpen,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "photos_shared_scope"
                    ) { showGrid ->
                        if (showGrid) {
                            TimelineScreen(
                                dateGroupedPhotos = uiState.photosDateGrouped,
                                sortedFlatPhotos = uiState.photosSortedFlat,
                                mediaFilter = MediaFilter.PHOTOS,
                                mediaSortOption = uiState.mediaSortOption,
                                permissionState = uiState.permissionState,
                                includeCuratedShowcase = uiState.includeCuratedShowcase,
                                isFavoritesOnly = false,
                                selectedAlbumTitle = null,
                                hazeState = mainHazeState,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = this@AnimatedContent,
                                onPhotoClick = { photo ->
                                    viewModel.openPhotoInViewer(photo)
                                },
                                onToggleFavorite = { photo -> viewModel.toggleFavorite(photo) },
                                onSelectMediaSort = { sort -> viewModel.setMediaSortOption(sort) },
                                onRequestPermission = requestMediaPermissions,
                                onToggleShowcase = { enabled ->
                                    viewModel.setIncludeCuratedShowcase(enabled)
                                },
                                onClearAlbumFilter = { viewModel.openAlbum(null) },
                                isBookPageView = isBookPageView,
                                onToggleBookPageView = toggleBookPageView,
                                onOpenSettings = openSettingsSheet,
                                onOpenAboutDeveloper = openAboutDeveloper,
                                suppressMenus = suppressMenus,
                                gridState = photosGridState
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize())
                        }
                    }
                }

                composable(route = GlassbookDestinations.VIDEOS) {
                    AnimatedContent(
                        targetState = !uiState.isViewerOpen,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "videos_shared_scope"
                    ) { showGrid ->
                        if (showGrid) {
                            TimelineScreen(
                                dateGroupedPhotos = uiState.videosDateGrouped,
                                sortedFlatPhotos = uiState.videosSortedFlat,
                                mediaFilter = MediaFilter.VIDEOS,
                                mediaSortOption = uiState.mediaSortOption,
                                permissionState = uiState.permissionState,
                                includeCuratedShowcase = uiState.includeCuratedShowcase,
                                isFavoritesOnly = false,
                                selectedAlbumTitle = null,
                                hazeState = mainHazeState,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = this@AnimatedContent,
                                onPhotoClick = { video ->
                                    musicViewModel.pauseIfPlaying()
                                    viewModel.openPhotoInViewer(video)
                                },
                                onToggleFavorite = { video -> viewModel.toggleFavorite(video) },
                                onSelectMediaSort = { sort -> viewModel.setMediaSortOption(sort) },
                                onRequestPermission = requestMediaPermissions,
                                onToggleShowcase = { enabled ->
                                    viewModel.setIncludeCuratedShowcase(enabled)
                                },
                                onClearAlbumFilter = { viewModel.openAlbum(null) },
                                isBookPageView = isBookPageView,
                                onToggleBookPageView = toggleBookPageView,
                                onOpenSettings = openSettingsSheet,
                                onOpenAboutDeveloper = openAboutDeveloper,
                                suppressMenus = suppressMenus,
                                gridState = videosGridState
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize())
                        }
                    }
                }

                composable(route = GlassbookDestinations.ALBUMS) {
                    AnimatedContent(
                        targetState = !uiState.isViewerOpen,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "albums_shared_scope"
                    ) { showGrid ->
                        if (showGrid) {
                            if (uiState.selectedAlbumId == null) {
                                AlbumsScreen(
                                    albums = uiState.albums,
                                    hazeState = mainHazeState,
                                    onAlbumClick = { album -> viewModel.openAlbum(album.id) },
                                    isBookPageView = isBookPageView,
                                    onToggleBookPageView = toggleBookPageView,
                                    onOpenSettings = openSettingsSheet,
                                    onOpenAboutDeveloper = openAboutDeveloper,
                                    suppressMenus = suppressMenus,
                                    gridState = albumsGridState
                                )
                            } else {
                                TimelineScreen(
                                    dateGroupedPhotos = uiState.dateGroupedPhotos,
                                    sortedFlatPhotos = uiState.sortedFlatPhotos,
                                    mediaFilter = MediaFilter.ALL,
                                    mediaSortOption = uiState.mediaSortOption,
                                    permissionState = uiState.permissionState,
                                    includeCuratedShowcase = uiState.includeCuratedShowcase,
                                    isFavoritesOnly = uiState.selectedAlbumId == "FAVORITES",
                                    selectedAlbumTitle = uiState.selectedAlbumTitle,
                                    hazeState = mainHazeState,
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this@AnimatedContent,
                                    onPhotoClick = { photo ->
                                        if (photo.isVideo) musicViewModel.pauseIfPlaying()
                                        viewModel.openPhotoInViewer(photo)
                                    },
                                    onToggleFavorite = { photo -> viewModel.toggleFavorite(photo) },
                                    onSelectMediaSort = { sort -> viewModel.setMediaSortOption(sort) },
                                    onRequestPermission = requestMediaPermissions,
                                    onToggleShowcase = { enabled ->
                                        viewModel.setIncludeCuratedShowcase(enabled)
                                    },
                                    onClearAlbumFilter = { viewModel.openAlbum(null) },
                                    isBookPageView = isBookPageView,
                                    onToggleBookPageView = toggleBookPageView,
                                    onOpenSettings = openSettingsSheet,
                                    onOpenAboutDeveloper = openAboutDeveloper,
                                    suppressMenus = suppressMenus,
                                    gridState = photosGridState
                                )
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize())
                        }
                    }
                }

                composable(route = GlassbookDestinations.FAVORITES) {
                    AnimatedContent(
                        targetState = !uiState.isViewerOpen,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "favorites_shared_scope"
                    ) { showGrid ->
                        if (showGrid) {
                            TimelineScreen(
                                dateGroupedPhotos = uiState.dateGroupedPhotos,
                                sortedFlatPhotos = uiState.sortedFlatPhotos,
                                mediaFilter = MediaFilter.ALL,
                                mediaSortOption = uiState.mediaSortOption,
                                permissionState = uiState.permissionState,
                                includeCuratedShowcase = uiState.includeCuratedShowcase,
                                isFavoritesOnly = true,
                                selectedAlbumTitle = null,
                                hazeState = mainHazeState,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = this@AnimatedContent,
                                onPhotoClick = { photo ->
                                    if (photo.isVideo) musicViewModel.pauseIfPlaying()
                                    viewModel.openPhotoInViewer(photo)
                                },
                                onToggleFavorite = { photo -> viewModel.toggleFavorite(photo) },
                                onSelectMediaSort = { sort -> viewModel.setMediaSortOption(sort) },
                                onRequestPermission = requestMediaPermissions,
                                onToggleShowcase = { enabled ->
                                    viewModel.setIncludeCuratedShowcase(enabled)
                                },
                                onClearAlbumFilter = { viewModel.openAlbum(null) },
                                isBookPageView = isBookPageView,
                                onToggleBookPageView = toggleBookPageView,
                                onOpenSettings = openSettingsSheet,
                                onOpenAboutDeveloper = openAboutDeveloper,
                                suppressMenus = suppressMenus,
                                gridState = favoritesGridState
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize())
                        }
                    }
                }

                composable(route = GlassbookDestinations.MUSIC) {
                    MusicScreen(
                        uiState = musicUiState,
                        progressState = musicViewModel.progressState,
                        hazeState = mainHazeState,
                        onRequestAudioPermission = requestAudioPermission,
                        onRescanAudio = { musicViewModel.refreshPermissionAndLibrary(context, forceReload = true) },
                        onSelectBrowseTab = { tab -> musicViewModel.selectBrowseTab(tab) },
                        onOpenGroup = { groupId -> musicViewModel.openGroup(groupId) },
                        onSearchQueryChanged = { q -> musicViewModel.updateSearchQuery(q) },
                        onSelectSortOption = { sort -> musicViewModel.selectSortOption(sort) },
                        onPlayTrack = { track, list -> musicViewModel.playTrackFromList(track, list) },
                        onPlayAll = { list, shuffle -> musicViewModel.playAll(list, shuffle) },
                        onOpenNowPlayingSheet = { musicViewModel.setPlayerSheetOpen(true) },
                        onTogglePlayPause = { musicViewModel.togglePlayPause() },
                        onSkipNext = { musicViewModel.skipNext() },
                        onClosePlayback = { musicViewModel.stopAndClosePlayback() },
                        isBookPageView = isBookPageView,
                        onToggleBookPageView = toggleBookPageView,
                        onOpenSettings = openSettingsSheet,
                        onOpenAboutDeveloper = openAboutDeveloper,
                        suppressMenus = suppressMenus,
                        listState = musicListState
                    )
                }
            }

            AnimatedContent(
                targetState = uiState.isViewerOpen,
                transitionSpec = {
                    fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                        fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
                },
                label = "viewer_shared_transition"
            ) { isViewerOpen ->
                if (isViewerOpen) {
                    PhotoViewerScreen(
                        photos = uiState.viewerPhotos,
                        currentIndex = uiState.currentViewerIndex,
                        currentPalette = uiState.currentPalette,
                        transitionStyle = uiState.transitionStyle,
                        hapticEnabled = uiState.hapticFeedbackEnabled,
                        isInfoSheetVisible = uiState.isInfoSheetVisible,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedContent,
                        getCachedBitmapForPhoto = { photo -> viewModel.getCachedPageBitmap(photo) },
                        loadBitmapForPhoto = { photo -> viewModel.loadPageBitmap(photo) },
                        onIndexChanged = { idx -> viewModel.onViewerPageChanged(idx) },
                        onBack = { viewModel.closeViewer() },
                        onToggleFavorite = { photo -> viewModel.toggleFavorite(photo) },
                        onDeletePhoto = { photo -> viewModel.requestDeletePhoto(photo) },
                        onToggleInfoSheet = { visible -> viewModel.setInfoSheetVisible(visible) },
                        onOpenSettings = { viewModel.setSettingsSheetVisible(true) }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }

            GlassBottomBar(
                items = tabItems,
                navBackStackEntry = navBackStackEntry,
                visible = !uiState.isViewerOpen && !musicUiState.isPlayerSheetOpen,
                hazeState = mainHazeState,
                onTabSelected = { item, isAlreadySelected ->
                    if (isAlreadySelected) {
                        coroutineScope.launch {
                            when (item.route) {
                                GlassbookDestinations.PHOTOS -> {
                                    photosGridState.animateScrollToItem(0)
                                }
                                GlassbookDestinations.VIDEOS -> {
                                    videosGridState.animateScrollToItem(0)
                                }
                                GlassbookDestinations.ALBUMS -> {
                                    if (uiState.selectedAlbumId != null) {
                                        viewModel.openAlbum(null)
                                    } else {
                                        albumsGridState.animateScrollToItem(0)
                                    }
                                }
                                GlassbookDestinations.FAVORITES -> {
                                    favoritesGridState.animateScrollToItem(0)
                                }
                                GlassbookDestinations.MUSIC -> {
                                    if (musicUiState.selectedGroupId != null) {
                                        musicViewModel.openGroup(null)
                                    } else {
                                        musicListState.animateScrollToItem(0)
                                    }
                                }
                            }
                        }
                    } else {
                        if (uiState.selectedAlbumId != null) {
                            viewModel.openAlbum(null)
                        }
                        navController.navigate(item.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )

            AnimatedVisibility(
                visible = musicUiState.isPlayerSheetOpen && musicUiState.currentTrack != null,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                    slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetY = { it / 3 }
                    ),
                exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                    slideOutVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        targetOffsetY = { it / 3 }
                    ),
                modifier = Modifier.fillMaxSize()
            ) {
                val activeTrack = musicUiState.currentTrack
                if (activeTrack != null) {
                    MusicNowPlayingSheet(
                        track = activeTrack,
                        queue = musicUiState.queue,
                        currentQueueIndex = musicUiState.currentQueueIndex,
                        isPlaying = musicUiState.isPlaying,
                        isShuffleEnabled = musicUiState.isShuffleEnabled,
                        repeatMode = musicUiState.repeatMode,
                        playbackSpeed = musicUiState.playbackSpeed,
                        progressState = musicViewModel.progressState,
                        onDismiss = { musicViewModel.setPlayerSheetOpen(false) },
                        onClosePlayback = { musicViewModel.stopAndClosePlayback() },
                        onTogglePlayPause = { musicViewModel.togglePlayPause() },
                        onSkipPrevious = { musicViewModel.skipPrevious() },
                        onSkipNext = { musicViewModel.skipNext() },
                        onSeekTo = { pos -> musicViewModel.seekTo(pos) },
                        onToggleShuffle = { musicViewModel.toggleShuffle() },
                        onCycleRepeat = { musicViewModel.cycleRepeatMode() },
                        onSelectSpeed = { speed -> musicViewModel.setPlaybackSpeed(speed) },
                        onSelectQueueIndex = { idx -> musicViewModel.playQueueIndex(idx) }
                    )
                }
            }

            if (uiState.isSettingsSheetVisible) {
                SettingsGlassSheet(
                    currentTransitionStyle = uiState.transitionStyle,
                    includeCuratedShowcase = uiState.includeCuratedShowcase,
                    hapticFeedbackEnabled = uiState.hapticFeedbackEnabled,
                    hazeState = mainHazeState,
                    onSelectTransitionStyle = { style -> viewModel.setTransitionStyle(style) },
                    onToggleShowcase = { enabled -> viewModel.setIncludeCuratedShowcase(enabled) },
                    onToggleHaptics = { enabled -> viewModel.setHapticFeedback(enabled) },
                    onDismiss = { viewModel.setSettingsSheetVisible(false) }
                )
            }

            if (isAboutDeveloperOpen) {
                AboutDeveloperDialog(
                    visible = isAboutDeveloperOpen,
                    hazeState = mainHazeState,
                    onDismiss = { isAboutDeveloperOpen = false }
                )
            }
        }
    }
}

/**
 * Isolated leaf composable for the subtle ambient radial glow so color spring transitions
 * never trigger root recompositions across NavHost, SharedTransitionLayout, or GlassBottomBar.
 */
@Composable
private fun AppAmbientBackdrop(
    dominant: Color,
    vibrant: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val ambientGlowPrimary by animateColorAsState(
        targetValue = dominant,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "app_ambient_primary"
    )
    val ambientGlowSecondary by animateColorAsState(
        targetValue = vibrant,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "app_ambient_secondary"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                // Dedicated isolated RenderNode GPU layer (translateZ(0)): zero repaints during scroll
                clip = false
            }
            .drawWithCache {
            val primaryBrush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to ambientGlowPrimary.copy(alpha = if (isDark) 0.09f else 0.06f),
                    0.5f to ambientGlowPrimary.copy(alpha = if (isDark) 0.04f else 0.02f),
                    1.0f to Color.Transparent
                ),
                center = Offset(size.width * 0.18f, size.height * 0.14f),
                radius = size.width * 1.6f
            )
            val secondaryBrush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to ambientGlowSecondary.copy(alpha = if (isDark) 0.08f else 0.05f),
                    0.5f to ambientGlowSecondary.copy(alpha = if (isDark) 0.03f else 0.02f),
                    1.0f to Color.Transparent
                ),
                center = Offset(size.width * 0.85f, size.height * 0.82f),
                radius = size.width * 1.6f
            )
            onDrawBehind {
                drawCircle(brush = primaryBrush)
                drawCircle(brush = secondaryBrush)
            }
        }
    )
}
