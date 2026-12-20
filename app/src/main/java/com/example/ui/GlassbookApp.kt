package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import com.example.R
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.AlbumPickerSheet
import com.example.ui.components.BatchDeleteConfirmDialog
import com.example.ui.components.GlassBottomBar
import com.example.ui.components.GlassTabItem
import com.example.ui.components.GlassbookDestinations
import com.example.ui.components.MusicNowPlayingSheet
import com.example.ui.components.SelectionBatchActionBar
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.CleanupScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.PhotoViewerScreen
import com.example.ui.screens.SettingsGlassSheet
import com.example.ui.screens.TimelineScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.VaultScreen
import com.example.domain.model.MediaFilter
import com.example.domain.model.MediaItem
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
    musicViewModel: MusicViewModel,
    isInPictureInPictureMode: Boolean = false,
    onEnterVideoPip: (width: Int, height: Int) -> Boolean = { _, _ -> false }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val trashedItems by viewModel.trashedItems.collectAsStateWithLifecycle()
    val isTrashLoading by viewModel.isTrashLoading.collectAsStateWithLifecycle()
    val vaultItems by viewModel.vaultItems.collectAsStateWithLifecycle()
    val vaultError by viewModel.vaultError.collectAsStateWithLifecycle()
    val cleanupResult by viewModel.cleanupResult.collectAsStateWithLifecycle()
    val isCleanupScanning by viewModel.isCleanupScanning.collectAsStateWithLifecycle()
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
    var isAlbumPickerOpen by remember { mutableStateOf(false) }
    var isBatchDeleteDialogOpen by remember { mutableStateOf(false) }
    var isTrashOpen by remember { mutableStateOf(false) }
    var isVaultOpen by remember { mutableStateOf(false) }
    var isCleanupOpen by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<MediaItem?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val openAboutDeveloper = { isAboutDeveloperOpen = true }
    val openTrash = { isTrashOpen = true }
    val openVault = {
        viewModel.setSettingsSheetVisible(false)
        isVaultOpen = true
    }
    val openCleanup = { isCleanupOpen = true }
    val suppressMenus = isAboutDeveloperOpen || uiState.isSettingsSheetVisible || isAlbumPickerOpen ||
        isBatchDeleteDialogOpen || isTrashOpen || isVaultOpen || isCleanupOpen || editingItem != null
    val selectedItems = remember(uiState.allPhotos, uiState.selectedIds) {
        if (uiState.selectedIds.isEmpty()) emptyList()
        else uiState.allPhotos.filter { it.id in uiState.selectedIds }
    }
    val allSelectedFavorited = remember(selectedItems) {
        selectedItems.isNotEmpty() && selectedItems.all { it.isFavorite }
    }

    LaunchedEffect(uiState.isSelectionMode) {
        if (!uiState.isSelectionMode) {
            isAlbumPickerOpen = false
            isBatchDeleteDialogOpen = false
        }
    }

    val tabItems = remember {
        listOf(
            GlassTabItem(
                route = GlassbookDestinations.PHOTOS,
                label = "Photos",
                selectedIconRes = R.drawable.ic_nav_photos_filled,
                unselectedIconRes = R.drawable.ic_nav_photos_outlined
            ),
            GlassTabItem(
                route = GlassbookDestinations.VIDEOS,
                label = "Videos",
                selectedIconRes = R.drawable.ic_nav_videos_filled,
                unselectedIconRes = R.drawable.ic_nav_videos_outlined
            ),
            GlassTabItem(
                route = GlassbookDestinations.ALBUMS,
                label = "Albums",
                selectedIconRes = R.drawable.ic_nav_albums_filled,
                unselectedIconRes = R.drawable.ic_nav_albums_center,
                isCenterButton = true
            ),
            GlassTabItem(
                route = GlassbookDestinations.FAVORITES,
                label = "Favs",
                selectedIconRes = R.drawable.ic_nav_favs_filled,
                unselectedIconRes = R.drawable.ic_nav_favs_outlined
            ),
            GlassTabItem(
                route = GlassbookDestinations.MUSIC,
                label = "Music",
                selectedIconRes = R.drawable.ic_nav_music_filled,
                unselectedIconRes = R.drawable.ic_nav_music_outlined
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
    ) { result ->
        viewModel.onDeleteRequestResult(result.resultCode == Activity.RESULT_OK)
    }

    val writeRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onWriteRequestResult(result.resultCode == Activity.RESULT_OK)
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

    LaunchedEffect(viewModel) {
        viewModel.writeIntentSenderRequests.collectLatest { intentSender ->
            runCatching {
                writeRequestLauncher.launch(
                    IntentSenderRequest.Builder(intentSender).build()
                )
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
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
        viewModel.setSearchQuery("")
        viewModel.openAlbum(null)
    }

    SharedTransitionLayout {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            NavHost(
                navController = navController,
                startDestination = GlassbookDestinations.PHOTOS,
                enterTransition = { fadeIn(animationSpec = tween(durationMillis = 90)) },
                exitTransition = { fadeOut(animationSpec = tween(durationMillis = 70)) },
                popEnterTransition = { fadeIn(animationSpec = tween(durationMillis = 90)) },
                popExitTransition = { fadeOut(animationSpec = tween(durationMillis = 70)) },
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
                                dateSectionCounts = uiState.photosDateSectionCounts,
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
                                selectedIds = uiState.selectedIds,
                                onToggleSelection = { id -> viewModel.toggleSelection(id) },
                                onToggleSelectGroup = { ids -> viewModel.toggleSelectGroup(ids) },
                                onToggleSelectAllVisible = { items -> viewModel.toggleSelectAllVisible(items) },
                                onApplyDragSelection = { toSelect, toDeselect ->
                                    viewModel.applyDragSelection(toSelect, toDeselect)
                                },
                                onClearSelection = { viewModel.clearSelection() },
                                searchQuery = searchQuery,
                                onSearchQueryChanged = { viewModel.setSearchQuery(it) },
                                activeQuickFilter = uiState.activeQuickFilter,
                                onSelectQuickFilter = { viewModel.setQuickFilterChip(it) },
                                onOpenTrash = openTrash,
                                onOpenVault = openVault,
                                onOpenCleanup = openCleanup,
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
                                dateSectionCounts = uiState.videosDateSectionCounts,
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
                                selectedIds = uiState.selectedIds,
                                onToggleSelection = { id -> viewModel.toggleSelection(id) },
                                onToggleSelectGroup = { ids -> viewModel.toggleSelectGroup(ids) },
                                onToggleSelectAllVisible = { items -> viewModel.toggleSelectAllVisible(items) },
                                onApplyDragSelection = { toSelect, toDeselect ->
                                    viewModel.applyDragSelection(toSelect, toDeselect)
                                },
                                onClearSelection = { viewModel.clearSelection() },
                                searchQuery = searchQuery,
                                onSearchQueryChanged = { viewModel.setSearchQuery(it) },
                                onOpenTrash = openTrash,
                                onOpenVault = openVault,
                                onOpenCleanup = openCleanup,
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
                                    onOpenTrash = openTrash,
                                    onOpenVault = openVault,
                                    onOpenCleanup = openCleanup,
                                    onTogglePinAlbum = { albumId -> viewModel.togglePinAlbum(albumId) },
                                    onHideAlbum = { albumId -> viewModel.setAlbumExcluded(albumId, true) },
                                    onRenameAlbum = { albumId, newName -> viewModel.requestRenameAlbum(albumId, newName) },
                                    onDeleteAlbum = { albumId, moveToTrash -> viewModel.requestDeleteAlbum(albumId, moveToTrash) },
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
                                    dateSectionCounts = uiState.dateSectionCounts,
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
                                    onClearAlbumFilter = {
                                        viewModel.setSearchQuery("")
                                        viewModel.openAlbum(null)
                                    },
                                    selectedIds = uiState.selectedIds,
                                    onToggleSelection = { id -> viewModel.toggleSelection(id) },
                                    onToggleSelectGroup = { ids -> viewModel.toggleSelectGroup(ids) },
                                    onToggleSelectAllVisible = { items -> viewModel.toggleSelectAllVisible(items) },
                                    onApplyDragSelection = { toSelect, toDeselect ->
                                        viewModel.applyDragSelection(toSelect, toDeselect)
                                    },
                                    onClearSelection = { viewModel.clearSelection() },
                                    searchQuery = searchQuery,
                                    onSearchQueryChanged = { viewModel.setSearchQuery(it) },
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
                                dateSectionCounts = uiState.dateSectionCounts,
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
                                selectedIds = uiState.selectedIds,
                                onToggleSelection = { id -> viewModel.toggleSelection(id) },
                                onToggleSelectGroup = { ids -> viewModel.toggleSelectGroup(ids) },
                                onToggleSelectAllVisible = { items -> viewModel.toggleSelectAllVisible(items) },
                                onApplyDragSelection = { toSelect, toDeselect ->
                                    viewModel.applyDragSelection(toSelect, toDeselect)
                                },
                                onClearSelection = { viewModel.clearSelection() },
                                searchQuery = searchQuery,
                                onSearchQueryChanged = { viewModel.setSearchQuery(it) },
                                onOpenTrash = openTrash,
                                onOpenVault = openVault,
                                onOpenCleanup = openCleanup,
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
                    fadeIn(tween(110)) togetherWith fadeOut(tween(90))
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
                        loadExifMetadata = { photo -> viewModel.loadExifMetadata(photo) },
                        onIndexChanged = { idx -> viewModel.onViewerPageChanged(idx) },
                        onBack = { viewModel.closeViewer() },
                        onToggleFavorite = { photo -> viewModel.toggleFavorite(photo) },
                        onDeletePhoto = { photo, moveToTrash -> viewModel.requestDeletePhoto(photo, moveToTrash) },
                        onToggleInfoSheet = { visible -> viewModel.setInfoSheetVisible(visible) },
                        onOpenSettings = { viewModel.setSettingsSheetVisible(true) },
                        onEditPhoto = { photo -> editingItem = photo },
                        onRenamePhoto = { photo, newBaseName -> viewModel.requestRenameMediaItem(photo, newBaseName) },
                        onLockToVault = { photo -> viewModel.lockItemsToVault(listOf(photo)) },
                        isInPictureInPictureMode = isInPictureInPictureMode,
                        onEnterVideoPip = onEnterVideoPip
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }

            if (uiState.isSelectionMode && !uiState.isViewerOpen && !musicUiState.isPlayerSheetOpen && !isInPictureInPictureMode) {
                SelectionBatchActionBar(
                    allSelectedFavorited = allSelectedFavorited,
                    onShareClick = {
                        val shared = shareSelectedMedia(context, selectedItems)
                        if (!shared) {
                            viewModel.emitMessage("Select device photos or videos to share")
                        }
                    },
                    onFavoriteClick = {
                        viewModel.toggleFavoriteSelected(selectedItems)
                    },
                    onMoveCopyClick = {
                        isAlbumPickerOpen = true
                    },
                    onLockToVaultClick = {
                        viewModel.lockItemsToVault(selectedItems)
                    },
                    onDeleteClick = {
                        isBatchDeleteDialogOpen = true
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            } else {
                GlassBottomBar(
                    items = tabItems,
                    navBackStackEntry = navBackStackEntry,
                    visible = !uiState.isViewerOpen && !musicUiState.isPlayerSheetOpen && !isTrashOpen &&
                        !isVaultOpen && !isCleanupOpen && editingItem == null && !isInPictureInPictureMode,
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
                                            viewModel.setSearchQuery("")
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
                                viewModel.setSearchQuery("")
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
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 98.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = if (glassColors.isDark) Color(0xFF262626) else Color(0xFF1E1E1E),
                    contentColor = Color.White
                )
            }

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

            if (isTrashOpen) {
                TrashScreen(
                    trashedItems = trashedItems,
                    isLoading = isTrashLoading,
                    onRefresh = { viewModel.refreshTrash() },
                    onRestoreItems = { items -> viewModel.requestRestoreTrashedItems(items) },
                    onDeletePermanently = { items -> viewModel.requestDeleteTrashedPermanently(items) },
                    onBack = { isTrashOpen = false }
                )
            }

            if (isVaultOpen) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    VaultScreen(
                        vaultItems = vaultItems,
                        vaultError = vaultError,
                        hasVaultPin = !uiState.vaultPinHash.isNullOrBlank(),
                        onClearVaultError = { viewModel.clearVaultError() },
                        onSaveVaultPin = { pin -> viewModel.saveVaultPin(pin) },
                        onVerifyVaultPin = { pin -> viewModel.verifyVaultPin(pin) },
                        preparePreviewResult = { entity -> viewModel.prepareVaultPreviewResult(entity) },
                        onClearPreviewCache = { viewModel.clearVaultPreviewCache() },
                        onUnlockItem = { entity -> viewModel.unlockVaultItem(entity) },
                        onDeleteItem = { entity -> viewModel.deleteVaultItem(entity) },
                        onBack = { isVaultOpen = false }
                    )
                }
            }

            if (isCleanupOpen) {
                CleanupScreen(
                    scanResult = cleanupResult,
                    isScanning = isCleanupScanning,
                    onRescan = { viewModel.scanForCleanup() },
                    onPreviewItem = { item ->
                        isCleanupOpen = false
                        viewModel.openPhotoInViewer(item)
                    },
                    onDeleteItems = { items, moveToTrash ->
                        viewModel.requestTrashOrDeleteSelected(items, moveToTrash = moveToTrash)
                    },
                    onBack = { isCleanupOpen = false }
                )
            }

            val currentEditing = editingItem
            if (currentEditing != null) {
                EditorScreen(
                    item = currentEditing,
                    onSaveEditedImage = { rotation, flipH, flipV, cropRect, matrixValues ->
                        viewModel.saveEditedImageCopy(
                            item = currentEditing,
                            rotationDegrees = rotation,
                            flipHorizontal = flipH,
                            flipVertical = flipV,
                            cropRectNormalized = cropRect,
                            colorMatrixValues = matrixValues
                        )
                    },
                    onTrimVideo = { startMs, endMs, onProgress ->
                        viewModel.trimVideoCopy(
                            item = currentEditing,
                            startMs = startMs,
                            endMs = endMs,
                            onProgress = onProgress
                        )
                    },
                    onSavedSuccess = { message ->
                        editingItem = null
                        viewModel.emitMessage(message)
                    },
                    onError = { message ->
                        viewModel.emitMessage(message)
                    },
                    onBack = { editingItem = null }
                )
            }

            if (uiState.isSettingsSheetVisible) {
                SettingsGlassSheet(
                    currentTransitionStyle = uiState.transitionStyle,
                    currentThemeMode = uiState.themeMode,
                    includeCuratedShowcase = uiState.includeCuratedShowcase,
                    hapticFeedbackEnabled = uiState.hapticFeedbackEnabled,
                    excludedAlbums = uiState.excludedAlbums,
                    hazeState = mainHazeState,
                    onSelectTransitionStyle = { style -> viewModel.setTransitionStyle(style) },
                    onSelectThemeMode = { mode -> viewModel.setThemeMode(mode) },
                    onToggleShowcase = { enabled -> viewModel.setIncludeCuratedShowcase(enabled) },
                    onToggleHaptics = { enabled -> viewModel.setHapticFeedback(enabled) },
                    onUnhideAlbum = { albumId -> viewModel.setAlbumExcluded(albumId, false) },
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

            if (isAlbumPickerOpen && selectedItems.isNotEmpty()) {
                AlbumPickerSheet(
                    selectedCount = selectedItems.size,
                    albums = uiState.albums,
                    onConfirm = { folderName, existingRelPath, isMove ->
                        isAlbumPickerOpen = false
                        viewModel.requestMoveOrCopySelected(
                            items = selectedItems,
                            targetFolderName = folderName,
                            existingRelativePath = existingRelPath,
                            isMove = isMove
                        )
                    },
                    onDismiss = { isAlbumPickerOpen = false }
                )
            }

            if (isBatchDeleteDialogOpen && selectedItems.isNotEmpty()) {
                BatchDeleteConfirmDialog(
                    selectedCount = selectedItems.size,
                    onMoveToTrash = {
                        isBatchDeleteDialogOpen = false
                        viewModel.requestTrashOrDeleteSelected(selectedItems, moveToTrash = true)
                    },
                    onDeletePermanently = {
                        isBatchDeleteDialogOpen = false
                        viewModel.requestTrashOrDeleteSelected(selectedItems, moveToTrash = false)
                    },
                    onDismiss = { isBatchDeleteDialogOpen = false }
                )
            }
        }
    }
}

private fun shareSelectedMedia(context: Context, items: List<MediaItem>): Boolean {
    val shareable = items.filterNot { it.isSample }
    if (shareable.isEmpty()) return false

    val uris = ArrayList<Uri>(shareable.size)
    var hasImages = false
    var hasVideos = false
    shareable.forEach { item ->
        uris.add(Uri.parse(item.uriString))
        if (item.isVideo) hasVideos = true else hasImages = true
    }

    val mimeType = when {
        hasImages && hasVideos -> "*/*"
        hasVideos -> "video/*"
        else -> "image/*"
    }

    val shareIntent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uris.first())
            clipData = ClipData.newRawUri("Shared media", uris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mimeType
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            val clip = ClipData.newRawUri("Shared media", uris.first())
            for (i in 1 until uris.size) {
                clip.addItem(ClipData.Item(uris[i]))
            }
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    return runCatching {
        context.startActivity(
            Intent.createChooser(shareIntent, "Share ${uris.size} ${if (uris.size == 1) "item" else "items"}")
        )
        true
    }.getOrDefault(false)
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
