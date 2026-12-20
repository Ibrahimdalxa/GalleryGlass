package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.GlassbookDatabase
import com.example.data.preferences.SettingsPreferencesRepository
import com.example.data.preferences.UserSettings
import com.example.data.repository.MediaStorePhotoRepository
import com.example.domain.model.AlbumItem
import com.example.domain.model.MediaFilter
import com.example.domain.model.MediaItem
import com.example.domain.model.MediaSortOption
import com.example.domain.model.PhotoPalette
import com.example.domain.model.ViewerTransitionStyle
import com.example.domain.usecase.BuildAlbumsUseCase
import com.example.domain.usecase.GroupPhotosByDateUseCase
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismRose
import com.example.ui.theme.PrismViolet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PhotoPermissionState {
    GRANTED_FULL,
    GRANTED_PARTIAL,
    DENIED
}

enum class GlassbookTab {
    PHOTOS,
    VIDEOS,
    ALBUMS,
    FAVORITES
}

@Immutable
data class GalleryUiState(
    val isLoading: Boolean = true,
    val permissionState: PhotoPermissionState = PhotoPermissionState.DENIED,
    val activeTab: GlassbookTab = GlassbookTab.PHOTOS,
    val selectedAlbumId: String? = null,
    val selectedAlbumTitle: String? = null,
    val mediaFilter: MediaFilter = MediaFilter.PHOTOS,
    val mediaSortOption: MediaSortOption = MediaSortOption.NEWEST_FIRST,
    val allPhotos: List<MediaItem> = emptyList(),
    val photosSortedFlat: List<MediaItem> = emptyList(),
    val photosDateGrouped: Map<String, List<MediaItem>> = emptyMap(),
    val photosDateSectionCounts: Map<String, String> = emptyMap(),
    val videosSortedFlat: List<MediaItem> = emptyList(),
    val videosDateGrouped: Map<String, List<MediaItem>> = emptyMap(),
    val videosDateSectionCounts: Map<String, String> = emptyMap(),
    val sortedFlatPhotos: List<MediaItem> = emptyList(),
    val dateGroupedPhotos: Map<String, List<MediaItem>> = emptyMap(),
    val dateSectionCounts: Map<String, String> = emptyMap(),
    val albums: List<AlbumItem> = emptyList(),
    val favoritePhotos: List<MediaItem> = emptyList(),
    val viewerPhotos: List<MediaItem> = emptyList(),
    val currentViewerIndex: Int = 0,
    val currentViewerMediaKey: String? = null,
    val isViewerOpen: Boolean = false,
    val isInfoSheetVisible: Boolean = false,
    val isSettingsSheetVisible: Boolean = false,
    val currentPalette: PhotoPalette = PhotoPalette(
        dominant = PrismCyan,
        vibrant = PrismViolet,
        muted = Color(0xFF475569),
        darkVibrant = Color(0xFF0E7490),
        lightVibrant = Color(0xFF7DD3FC)
    ),
    val transitionStyle: ViewerTransitionStyle = ViewerTransitionStyle.BOOK_PAGE,
    val includeCuratedShowcase: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true
)

class GalleryViewModel(
    application: Application,
    private val photoRepository: MediaStorePhotoRepository,
    private val settingsRepository: SettingsPreferencesRepository,
    private val groupPhotosByDateUseCase: GroupPhotosByDateUseCase = GroupPhotosByDateUseCase(),
    private val buildAlbumsUseCase: BuildAlbumsUseCase = BuildAlbumsUseCase()
) : AndroidViewModel(application) {

    private val _permissionState = MutableStateFlow(checkPermissionState(application))
    private val _reloadGeneration = MutableStateFlow(0L)
    private val _isLoading = MutableStateFlow(true)
    private val _activeTab = MutableStateFlow(GlassbookTab.PHOTOS)
    private val _selectedAlbumId = MutableStateFlow<String?>(null)
    private val _isViewerOpen = MutableStateFlow(false)
    private val _currentViewerIndex = MutableStateFlow(0)
    private val _currentViewerMediaKey = MutableStateFlow<String?>(null)
    private val _isInfoSheetVisible = MutableStateFlow(false)
    private val _isSettingsSheetVisible = MutableStateFlow(false)
    private val _currentPalette = MutableStateFlow(
        PhotoPalette(
            dominant = PrismCyan,
            vibrant = PrismViolet,
            muted = PrismRose,
            darkVibrant = Color(0xFF0284C7),
            lightVibrant = Color(0xFF7DD3FC)
        )
    )

    // Emits Android 11+ MediaStore.createDeleteRequest IntentSender to launch system confirmation dialog
    private val _deleteIntentSenderRequests = MutableSharedFlow<IntentSender>(extraBufferCapacity = 1)
    val deleteIntentSenderRequests: SharedFlow<IntentSender> = _deleteIntentSenderRequests.asSharedFlow()

    /**
     * Reactive MediaStore flow that automatically restarts whenever permission state changes
     * (including Android 14 partial access changes) or the app resumes to the foreground.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val liveDevicePhotosFlow: StateFlow<List<MediaItem>> = combine(
        _permissionState,
        _reloadGeneration
    ) { perm, gen -> perm to gen }
        .flatMapLatest { (perm, _) ->
            if (perm == PhotoPermissionState.DENIED) {
                _isLoading.value = false
                flowOf(emptyList())
            } else {
                photoRepository.observeDevicePhotos()
                    .onEach { deviceList ->
                        _isLoading.value = false
                        // Prune any favorites whose MediaStore item was deleted externally
                        photoRepository.pruneOrphanedFavorites(deviceList.map { it.stableKey }.toSet())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private data class GalleryLibrarySnapshot(
        val settings: UserSettings = UserSettings(),
        val activeTab: GlassbookTab = GlassbookTab.PHOTOS,
        val effectiveFilter: MediaFilter = MediaFilter.PHOTOS,
        val selectedAlbumId: String? = null,
        val selectedAlbumTitle: String? = null,
        val mergedPhotos: List<MediaItem> = emptyList(),
        val photosSortedFlat: List<MediaItem> = emptyList(),
        val photosDateGrouped: Map<String, List<MediaItem>> = emptyMap(),
        val photosDateSectionCounts: Map<String, String> = emptyMap(),
        val videosSortedFlat: List<MediaItem> = emptyList(),
        val videosDateGrouped: Map<String, List<MediaItem>> = emptyMap(),
        val videosDateSectionCounts: Map<String, String> = emptyMap(),
        val sortedFlatPhotos: List<MediaItem> = emptyList(),
        val dateGroupedPhotos: Map<String, List<MediaItem>> = emptyMap(),
        val dateSectionCounts: Map<String, String> = emptyMap(),
        val albums: List<AlbumItem> = emptyList(),
        val favorites: List<MediaItem> = emptyList(),
        val viewerPhotos: List<MediaItem> = emptyList()
    )

    /**
     * Stage 1 (Off-Main-Thread on Dispatchers.Default):
     * Merges, filters, sorts, and groups the media library ONLY when actual media, favorites,
     * settings, active tab, or selected album change — NEVER on viewer swipes or sheet toggles.
     */
    private val librarySnapshotFlow: StateFlow<GalleryLibrarySnapshot> = combine(
        listOf(
            liveDevicePhotosFlow,
            photoRepository.favoriteKeysFlow,
            photoRepository.hiddenKeysFlow,
            settingsRepository.settingsFlow,
            _activeTab,
            _selectedAlbumId
        )
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val devicePhotos = values[0] as List<MediaItem>
        @Suppress("UNCHECKED_CAST")
        val favoriteKeys = (values[1] as List<String>).toHashSet()
        @Suppress("UNCHECKED_CAST")
        val hiddenKeys = (values[2] as List<String>).toHashSet()
        val settings = values[3] as UserSettings
        val tab = values[4] as GlassbookTab
        val albumId = values[5] as String?

        val showcasePhotos = if (settings.includeCuratedShowcase) {
            photoRepository.getCuratedShowcasePhotos()
        } else {
            emptyList()
        }

        // Single pass filter + favorite marking; sort once newest-first if showcase items were merged
        val rawMerged = ArrayList<MediaItem>(devicePhotos.size + showcasePhotos.size)
        for (item in devicePhotos) {
            if (!hiddenKeys.contains(item.stableKey)) {
                val isFav = favoriteKeys.contains(item.stableKey)
                rawMerged.add(if (item.isFavorite == isFav) item else item.copy(isFavorite = isFav))
            }
        }
        for (item in showcasePhotos) {
            if (!hiddenKeys.contains(item.stableKey)) {
                val isFav = favoriteKeys.contains(item.stableKey)
                rawMerged.add(if (item.isFavorite == isFav) item else item.copy(isFavorite = isFav))
            }
        }

        val mergedPhotos = if (showcasePhotos.isEmpty()) {
            // Device query already returns items sorted newest-first
            rawMerged
        } else {
            rawMerged.apply { sortByDescending { it.dateTakenMillis } }
        }

        val albums = buildAlbumsUseCase(mergedPhotos, isAlreadySortedNewestFirst = true)
        val favorites = if (favoriteKeys.isEmpty()) {
            emptyList()
        } else {
            mergedPhotos.filter { it.isFavorite }
        }

        // Strictly separated Photos-only and Videos-only collections (zero cross-tab bleed)
        val photosSorted = groupPhotosByDateUseCase.filterAndSort(
            items = mergedPhotos,
            filter = MediaFilter.PHOTOS,
            sortOption = settings.mediaSortOption,
            isAlreadySortedNewestFirst = true
        )
        val photosGrouped = if (settings.mediaSortOption.isDateSort) {
            groupPhotosByDateUseCase.groupPreSorted(photosSorted)
        } else {
            emptyMap()
        }
        val photosSectionCounts = groupPhotosByDateUseCase.computeSectionCounts(photosGrouped)

        val videosSorted = groupPhotosByDateUseCase.filterAndSort(
            items = mergedPhotos,
            filter = MediaFilter.VIDEOS,
            sortOption = settings.mediaSortOption,
            isAlreadySortedNewestFirst = true
        )
        val videosGrouped = if (settings.mediaSortOption.isDateSort) {
            groupPhotosByDateUseCase.groupPreSorted(videosSorted)
        } else {
            emptyMap()
        }
        val videosSectionCounts = groupPhotosByDateUseCase.computeSectionCounts(videosGrouped)

        val effectiveFilter = when {
            albumId != null -> MediaFilter.ALL
            tab == GlassbookTab.PHOTOS -> MediaFilter.PHOTOS
            tab == GlassbookTab.VIDEOS -> MediaFilter.VIDEOS
            else -> MediaFilter.ALL
        }

        val filteredAndSorted: List<MediaItem>
        val grouped: Map<String, List<MediaItem>>
        when {
            albumId == "ALL_PHOTOS" -> {
                filteredAndSorted = mergedPhotos
                grouped = groupPhotosByDateUseCase.groupPreSorted(mergedPhotos)
            }
            albumId == "FAVORITES" || (albumId == null && tab == GlassbookTab.FAVORITES) -> {
                filteredAndSorted = favorites
                grouped = groupPhotosByDateUseCase.groupPreSorted(favorites)
            }
            albumId != null -> {
                val albumItems = mergedPhotos.filter { it.bucketId == albumId }
                filteredAndSorted = albumItems
                grouped = groupPhotosByDateUseCase.groupPreSorted(albumItems)
            }
            tab == GlassbookTab.PHOTOS -> {
                filteredAndSorted = photosSorted
                grouped = photosGrouped
            }
            tab == GlassbookTab.VIDEOS -> {
                filteredAndSorted = videosSorted
                grouped = videosGrouped
            }
            else -> {
                filteredAndSorted = mergedPhotos
                grouped = groupPhotosByDateUseCase.groupPreSorted(mergedPhotos)
            }
        }

        val viewerList = filteredAndSorted
        val selectedAlbumTitle = if (albumId != null) {
            albums.firstOrNull { it.id == albumId }?.name
        } else {
            null
        }

        val sectionCounts = when {
            grouped === photosGrouped -> photosSectionCounts
            grouped === videosGrouped -> videosSectionCounts
            else -> groupPhotosByDateUseCase.computeSectionCounts(grouped)
        }

        GalleryLibrarySnapshot(
            settings = settings,
            activeTab = tab,
            effectiveFilter = effectiveFilter,
            selectedAlbumId = albumId,
            selectedAlbumTitle = selectedAlbumTitle,
            mergedPhotos = mergedPhotos,
            photosSortedFlat = photosSorted,
            photosDateGrouped = photosGrouped,
            photosDateSectionCounts = photosSectionCounts,
            videosSortedFlat = videosSorted,
            videosDateGrouped = videosGrouped,
            videosDateSectionCounts = videosSectionCounts,
            sortedFlatPhotos = filteredAndSorted,
            dateGroupedPhotos = grouped,
            dateSectionCounts = sectionCounts,
            albums = albums,
            favorites = favorites,
            viewerPhotos = viewerList
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = GalleryLibrarySnapshot()
        )

    /**
     * Stage 2 (O(1) Lightweight UI State Assembly):
     * Combines the cached [librarySnapshotFlow] with fast-changing viewer/overlay UI flags.
     */
    val uiState: StateFlow<GalleryUiState> = combine(
        listOf(
            librarySnapshotFlow,
            _isLoading,
            _permissionState,
            _isViewerOpen,
            _currentViewerIndex,
            _currentViewerMediaKey,
            _isInfoSheetVisible,
            _isSettingsSheetVisible,
            _currentPalette
        )
    ) { values ->
        val snapshot = values[0] as GalleryLibrarySnapshot
        val loading = values[1] as Boolean
        val permState = values[2] as PhotoPermissionState
        val viewerOpen = values[3] as Boolean
        val viewerIdx = values[4] as Int
        val viewerMediaKey = values[5] as String?
        val infoVisible = values[6] as Boolean
        val settingsVisible = values[7] as Boolean
        val palette = values[8] as PhotoPalette

        val viewerList = snapshot.viewerPhotos

        val resolvedViewerOpen: Boolean
        val resolvedViewerIdx: Int
        val resolvedViewerMediaKey: String?

        if (!viewerOpen || viewerList.isEmpty()) {
            resolvedViewerOpen = false
            resolvedViewerIdx = 0
            resolvedViewerMediaKey = null
        } else {
            resolvedViewerOpen = true
            val matchingIdx = if (viewerMediaKey != null) {
                viewerList.indexOfFirst { it.stableKey == viewerMediaKey }
            } else {
                -1
            }
            resolvedViewerIdx = if (matchingIdx >= 0) {
                matchingIdx
            } else {
                viewerIdx.coerceIn(0, viewerList.lastIndex)
            }
            resolvedViewerMediaKey = viewerList.getOrNull(resolvedViewerIdx)?.stableKey
        }

        if (viewerOpen && viewerList.isEmpty()) {
            _isViewerOpen.value = false
            _isInfoSheetVisible.value = false
            _currentViewerMediaKey.value = null
        } else if (viewerOpen && resolvedViewerMediaKey != viewerMediaKey) {
            _currentViewerIndex.value = resolvedViewerIdx
            _currentViewerMediaKey.value = resolvedViewerMediaKey
            viewerList.getOrNull(resolvedViewerIdx)?.let { neighborItem ->
                updatePaletteForPhoto(neighborItem)
            }
        }

        GalleryUiState(
            isLoading = loading,
            permissionState = permState,
            activeTab = snapshot.activeTab,
            selectedAlbumId = snapshot.selectedAlbumId,
            selectedAlbumTitle = snapshot.selectedAlbumTitle,
            mediaFilter = snapshot.effectiveFilter,
            mediaSortOption = snapshot.settings.mediaSortOption,
            allPhotos = snapshot.mergedPhotos,
            photosSortedFlat = snapshot.photosSortedFlat,
            photosDateGrouped = snapshot.photosDateGrouped,
            photosDateSectionCounts = snapshot.photosDateSectionCounts,
            videosSortedFlat = snapshot.videosSortedFlat,
            videosDateGrouped = snapshot.videosDateGrouped,
            videosDateSectionCounts = snapshot.videosDateSectionCounts,
            sortedFlatPhotos = snapshot.sortedFlatPhotos,
            dateGroupedPhotos = snapshot.dateGroupedPhotos,
            dateSectionCounts = snapshot.dateSectionCounts,
            albums = snapshot.albums,
            favoritePhotos = snapshot.favorites,
            viewerPhotos = viewerList,
            currentViewerIndex = resolvedViewerIdx,
            currentViewerMediaKey = resolvedViewerMediaKey,
            isViewerOpen = resolvedViewerOpen,
            isInfoSheetVisible = infoVisible && resolvedViewerOpen,
            isSettingsSheetVisible = settingsVisible,
            currentPalette = palette,
            transitionStyle = snapshot.settings.transitionStyle,
            includeCuratedShowcase = snapshot.settings.includeCuratedShowcase,
            hapticFeedbackEnabled = snapshot.settings.hapticFeedbackEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GalleryUiState()
    )

    init {
        viewModelScope.launch {
            val initialSample = photoRepository.getCuratedShowcasePhotos().firstOrNull()
            if (initialSample != null) {
                updatePaletteForPhoto(initialSample)
            }
        }
    }

    fun onPermissionOrLifecycleRefresh(context: Context, forceReload: Boolean = false) {
        val previousPerm = _permissionState.value
        val currentPerm = checkPermissionState(context)
        _permissionState.value = currentPerm
        // Only trigger a full MediaStore re-query if permission changed, partial selection may have
        // updated, or caller explicitly requested a refresh; ContentObserver handles live edits.
        if (forceReload || currentPerm != previousPerm || currentPerm == PhotoPermissionState.GRANTED_PARTIAL) {
            _reloadGeneration.value += 1L
        }
    }

    fun selectTab(tab: GlassbookTab) {
        _activeTab.value = tab
        if (tab != GlassbookTab.ALBUMS) {
            _selectedAlbumId.value = null
        }
    }

    fun openAlbum(albumId: String?) {
        _selectedAlbumId.value = albumId
    }

    fun setMediaFilter(filter: MediaFilter) {
        viewModelScope.launch {
            settingsRepository.setMediaFilter(filter)
        }
    }

    fun setMediaSortOption(sortOption: MediaSortOption) {
        viewModelScope.launch {
            settingsRepository.setMediaSortOption(sortOption)
        }
    }

    fun openPhotoInViewer(photo: MediaItem) {
        val currentList = uiState.value.viewerPhotos
        val idx = currentList.indexOfFirst { it.stableKey == photo.stableKey }.coerceAtLeast(0)
        _currentViewerIndex.value = idx
        _currentViewerMediaKey.value = photo.stableKey
        _isViewerOpen.value = true
        updatePaletteForPhoto(photo)
        prewarmViewerWindow(currentList, idx)
    }

    fun closeViewer() {
        _isViewerOpen.value = false
        _isInfoSheetVisible.value = false
        _currentViewerMediaKey.value = null
    }

    fun onViewerPageChanged(newIndex: Int) {
        val list = uiState.value.viewerPhotos
        if (newIndex in list.indices) {
            val photo = list[newIndex]
            _currentViewerIndex.value = newIndex
            _currentViewerMediaKey.value = photo.stableKey
            updatePaletteForPhoto(photo)
            prewarmViewerWindow(list, newIndex)
        }
    }

    fun toggleFavorite(photo: MediaItem) {
        viewModelScope.launch {
            photoRepository.toggleFavorite(photo)
        }
    }

    fun requestDeletePhoto(photo: MediaItem) {
        val pendingIntent = photoRepository.createDeleteRequestPendingIntent(photo)
        if (pendingIntent != null) {
            _deleteIntentSenderRequests.tryEmit(pendingIntent.intentSender)
        } else {
            viewModelScope.launch {
                photoRepository.deletePhotoLegacyOrSample(photo)
            }
        }
    }

    fun setInfoSheetVisible(visible: Boolean) {
        _isInfoSheetVisible.value = visible
    }

    fun setSettingsSheetVisible(visible: Boolean) {
        _isSettingsSheetVisible.value = visible
    }

    fun setTransitionStyle(style: ViewerTransitionStyle) {
        viewModelScope.launch {
            settingsRepository.setTransitionStyle(style)
        }
    }

    fun setIncludeCuratedShowcase(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setIncludeCuratedShowcase(enabled)
        }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setHapticFeedback(enabled)
        }
    }

    fun getCachedPageBitmap(photo: MediaItem): Bitmap? {
        return photoRepository.getCachedPageBitmap(photo)
    }

    suspend fun loadPageBitmap(photo: MediaItem): Bitmap {
        return photoRepository.getOrLoadPageBitmap(photo)
    }

    private fun prewarmViewerWindow(list: List<MediaItem>, centerIndex: Int) {
        val offsets = intArrayOf(0, 1, -1, 2, -2)
        offsets.forEach { offset ->
            val target = list.getOrNull(centerIndex + offset) ?: return@forEach
            if (photoRepository.getCachedPageBitmap(target) == null) {
                viewModelScope.launch {
                    runCatching { photoRepository.getOrLoadPageBitmap(target) }
                }
            }
        }
    }

    private fun updatePaletteForPhoto(photo: MediaItem) {
        viewModelScope.launch {
            val palette = photoRepository.getOrExtractPalette(photo)
            _currentPalette.value = palette
        }
    }

    companion object {
        fun checkPermissionState(context: Context): PhotoPermissionState {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val fullImages = ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.READ_MEDIA_IMAGES
                ) == PackageManager.PERMISSION_GRANTED
                val fullVideos = ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.READ_MEDIA_VIDEO
                ) == PackageManager.PERMISSION_GRANTED
                val partial = ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                ) == PackageManager.PERMISSION_GRANTED
                when {
                    fullImages && fullVideos -> PhotoPermissionState.GRANTED_FULL
                    fullImages || fullVideos || partial -> PhotoPermissionState.GRANTED_PARTIAL
                    else -> PhotoPermissionState.DENIED
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val fullImages = ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.READ_MEDIA_IMAGES
                ) == PackageManager.PERMISSION_GRANTED
                val fullVideos = ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.READ_MEDIA_VIDEO
                ) == PackageManager.PERMISSION_GRANTED
                when {
                    fullImages && fullVideos -> PhotoPermissionState.GRANTED_FULL
                    fullImages || fullVideos -> PhotoPermissionState.GRANTED_PARTIAL
                    else -> PhotoPermissionState.DENIED
                }
            } else {
                val legacy = ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
                if (legacy) PhotoPermissionState.GRANTED_FULL else PhotoPermissionState.DENIED
            }
        }

        fun provideFactory(application: Application): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = GlassbookDatabase.getInstance(application)
                    val photoRepo = MediaStorePhotoRepository(application, db.favoritePhotoDao())
                    val settingsRepo = SettingsPreferencesRepository(application)
                    return GalleryViewModel(
                        application = application,
                        photoRepository = photoRepo,
                        settingsRepository = settingsRepo
                    ) as T
                }
            }
        }
    }
}
