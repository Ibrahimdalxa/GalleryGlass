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
import android.graphics.RectF
import android.net.Uri
import com.example.data.local.VaultItemEntity
import com.example.data.repository.CleanupScanResult
import com.example.data.repository.MediaUtilitiesRepository
import com.example.domain.model.ExifMetadata
import com.example.domain.model.QuickFilterChip
import com.example.domain.model.ThemeMode
import com.example.domain.usecase.BuildAlbumsUseCase
import com.example.domain.usecase.GroupPhotosByDateUseCase
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismRose
import com.example.ui.theme.PrismViolet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.security.MessageDigest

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
    val selectedIds: Set<Long> = emptySet(),
    val currentPalette: PhotoPalette = PhotoPalette(
        dominant = PrismCyan,
        vibrant = PrismViolet,
        muted = Color(0xFF475569),
        darkVibrant = Color(0xFF0E7490),
        lightVibrant = Color(0xFF7DD3FC)
    ),
    val transitionStyle: ViewerTransitionStyle = ViewerTransitionStyle.BOOK_PAGE,
    val includeCuratedShowcase: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val searchQuery: String = "",
    val activeQuickFilter: QuickFilterChip = QuickFilterChip.ALL,
    val pinnedAlbumIds: Set<String> = emptySet(),
    val excludedAlbumIds: Set<String> = emptySet(),
    val excludedAlbums: List<Pair<String, String>> = emptyList(),
    val vaultPinHash: String? = null
) {
    val isSelectionMode: Boolean
        get() = selectedIds.isNotEmpty()
}

class GalleryViewModel(
    application: Application,
    private val photoRepository: MediaStorePhotoRepository,
    private val settingsRepository: SettingsPreferencesRepository,
    private val utilitiesRepository: MediaUtilitiesRepository,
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
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery
    @OptIn(FlowPreview::class)
    private val debouncedSearchQuery = _searchQuery.debounce(180L).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ""
    )
    private val _activeQuickFilter = MutableStateFlow(QuickFilterChip.ALL)
    private val _currentPalette = MutableStateFlow(
        PhotoPalette(
            dominant = PrismCyan,
            vibrant = PrismViolet,
            muted = PrismRose,
            darkVibrant = Color(0xFF0284C7),
            lightVibrant = Color(0xFF7DD3FC)
        )
    )

    // Power-user feature screen states
    private val _trashedItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val trashedItems: StateFlow<List<MediaItem>> = _trashedItems
    private val _isTrashLoading = MutableStateFlow(false)
    val isTrashLoading: StateFlow<Boolean> = _isTrashLoading

    val vaultError: StateFlow<String?> = utilitiesRepository.vaultError

    val vaultItems: StateFlow<List<VaultItemEntity>> = utilitiesRepository.vaultItemsFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _cleanupResult = MutableStateFlow<CleanupScanResult?>(null)
    val cleanupResult: StateFlow<CleanupScanResult?> = _cleanupResult
    private val _isCleanupScanning = MutableStateFlow(false)
    val isCleanupScanning: StateFlow<Boolean> = _isCleanupScanning

    // Immutable Set<Long> selection state (never mutates MediaItem instances or triggers re-sorting)
    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds

    // Temporarily hides items that just succeeded deletion/move until MediaStore ContentObserver emits
    private val _optimisticallyRemovedKeys = MutableStateFlow<Set<String>>(emptySet())

    // Emits Android 11+ MediaStore.createDeleteRequest / createTrashRequest IntentSender
    private val _deleteIntentSenderRequests = MutableSharedFlow<IntentSender>(extraBufferCapacity = 1)
    val deleteIntentSenderRequests: SharedFlow<IntentSender> = _deleteIntentSenderRequests.asSharedFlow()

    // Emits Android 11+ MediaStore.createWriteRequest IntentSender for in-place album moves/renames
    private val _writeIntentSenderRequests = MutableSharedFlow<IntentSender>(extraBufferCapacity = 1)
    val writeIntentSenderRequests: SharedFlow<IntentSender> = _writeIntentSenderRequests.asSharedFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private data class PendingDeleteRequest(
        val items: List<MediaItem>,
        val isTrash: Boolean,
        val clearSelectionOnSuccess: Boolean,
        val onSuccessCallback: (() -> Unit)? = null,
        val customSuccessMessage: String? = null
    )

    private sealed interface PendingWriteAction {
        data class Move(
            val items: List<MediaItem>,
            val targetFolderName: String,
            val existingRelativePath: String?
        ) : PendingWriteAction

        data class RenameItem(
            val item: MediaItem,
            val newBaseName: String
        ) : PendingWriteAction

        data class RenameAlbum(
            val items: List<MediaItem>,
            val newFolderName: String
        ) : PendingWriteAction
    }

    private var pendingDeleteRequest: PendingDeleteRequest? = null
    private var pendingWriteAction: PendingWriteAction? = null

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
                        // Reconcile optimistic removals once MediaStore reflects the latest state
                        val removed = _optimisticallyRemovedKeys.value
                        if (removed.isNotEmpty()) {
                            val presentKeys = deviceList.mapTo(HashSet(deviceList.size)) { it.stableKey }
                            val stillPending = removed.filterTo(HashSet()) { it in presentKeys }
                            if (stillPending.size != removed.size) {
                                _optimisticallyRemovedKeys.value = stillPending
                            }
                        }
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
        val excludedAlbums: List<Pair<String, String>> = emptyList(),
        val favorites: List<MediaItem> = emptyList(),
        val viewerPhotos: List<MediaItem> = emptyList(),
        val activeQuickFilter: QuickFilterChip = QuickFilterChip.ALL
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
            _selectedAlbumId,
            _optimisticallyRemovedKeys,
            debouncedSearchQuery,
            _activeQuickFilter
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
        @Suppress("UNCHECKED_CAST")
        val optimisticallyRemoved = values[6] as Set<String>
        val query = values[7] as String
        val quickChip = values[8] as QuickFilterChip

        val showcasePhotos = if (settings.includeCuratedShowcase) {
            photoRepository.getCuratedShowcasePhotos()
        } else {
            emptyList()
        }

        // Single pass filter + favorite marking; sort once newest-first if showcase items were merged
        val rawMerged = ArrayList<MediaItem>(devicePhotos.size + showcasePhotos.size)
        for (item in devicePhotos) {
            if (!hiddenKeys.contains(item.stableKey) && !optimisticallyRemoved.contains(item.stableKey)) {
                val isFav = favoriteKeys.contains(item.stableKey)
                rawMerged.add(if (item.isFavorite == isFav) item else item.copy(isFavorite = isFav))
            }
        }
        for (item in showcasePhotos) {
            if (!hiddenKeys.contains(item.stableKey) && !optimisticallyRemoved.contains(item.stableKey)) {
                val isFav = favoriteKeys.contains(item.stableKey)
                rawMerged.add(if (item.isFavorite == isFav) item else item.copy(isFavorite = isFav))
            }
        }

        val mergedPhotos = if (showcasePhotos.isEmpty()) {
            rawMerged
        } else {
            rawMerged.apply { sortByDescending { it.dateTakenMillis } }
        }

        val excludedIds = settings.excludedAlbumIds
        val excludedNamesMap = LinkedHashMap<String, String>()
        if (excludedIds.isNotEmpty()) {
            for (item in mergedPhotos) {
                if (item.bucketId in excludedIds && item.bucketId !in excludedNamesMap) {
                    excludedNamesMap[item.bucketId] = item.bucketName.ifBlank { "Folder" }
                }
            }
            for (id in excludedIds) {
                if (id !in excludedNamesMap) excludedNamesMap[id] = "Hidden folder"
            }
        }

        val visibleTimelinePool = if (excludedIds.isEmpty()) {
            mergedPhotos
        } else {
            mergedPhotos.filterNot { it.bucketId in excludedIds }
        }

        val albums = buildAlbumsUseCase(
            items = mergedPhotos,
            isAlreadySortedNewestFirst = true,
            pinnedAlbumIds = settings.pinnedAlbumIds,
            excludedAlbumIds = excludedIds
        )
        val favorites = if (favoriteKeys.isEmpty()) {
            emptyList()
        } else {
            visibleTimelinePool.filter { it.isFavorite }
        }

        // Apply quick filter chip & debounced search on Dispatchers.Default
        val photosBase = if (quickChip == QuickFilterChip.VIDEOS) {
            visibleTimelinePool
        } else {
            visibleTimelinePool
        }
        val photosFilteredByTab = if (quickChip == QuickFilterChip.ALL) {
            groupPhotosByDateUseCase.filterAndSort(
                items = photosBase,
                filter = MediaFilter.PHOTOS,
                sortOption = settings.mediaSortOption,
                isAlreadySortedNewestFirst = true
            )
        } else {
            groupPhotosByDateUseCase.filterAndSort(
                items = photosBase,
                filter = if (quickChip == QuickFilterChip.VIDEOS) MediaFilter.VIDEOS else MediaFilter.ALL,
                sortOption = settings.mediaSortOption,
                isAlreadySortedNewestFirst = true
            )
        }
        val photosSorted = groupPhotosByDateUseCase.applyQuickFilterAndSearch(
            items = photosFilteredByTab,
            chip = quickChip,
            searchQuery = query
        )
        val photosGrouped = if (settings.mediaSortOption.isDateSort) {
            groupPhotosByDateUseCase.groupPreSorted(photosSorted)
        } else {
            emptyMap()
        }
        val photosSectionCounts = groupPhotosByDateUseCase.computeSectionCounts(photosGrouped)

        val videosSortedBase = groupPhotosByDateUseCase.filterAndSort(
            items = visibleTimelinePool,
            filter = MediaFilter.VIDEOS,
            sortOption = settings.mediaSortOption,
            isAlreadySortedNewestFirst = true
        )
        val videosSorted = groupPhotosByDateUseCase.applyQuickFilterAndSearch(
            items = videosSortedBase,
            chip = if (quickChip == QuickFilterChip.LARGE) QuickFilterChip.LARGE else QuickFilterChip.ALL,
            searchQuery = query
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
                filteredAndSorted = groupPhotosByDateUseCase.applyQuickFilterAndSearch(visibleTimelinePool, quickChip, query)
                grouped = groupPhotosByDateUseCase.groupPreSorted(filteredAndSorted)
            }
            albumId == "FAVORITES" || (albumId == null && tab == GlassbookTab.FAVORITES) -> {
                filteredAndSorted = groupPhotosByDateUseCase.applyQuickFilterAndSearch(favorites, quickChip, query)
                grouped = groupPhotosByDateUseCase.groupPreSorted(filteredAndSorted)
            }
            albumId != null -> {
                val albumItems = mergedPhotos.filter { it.bucketId == albumId }
                filteredAndSorted = groupPhotosByDateUseCase.applyQuickFilterAndSearch(albumItems, quickChip, query)
                grouped = groupPhotosByDateUseCase.groupPreSorted(filteredAndSorted)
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
                filteredAndSorted = visibleTimelinePool
                grouped = groupPhotosByDateUseCase.groupPreSorted(visibleTimelinePool)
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
            excludedAlbums = excludedNamesMap.entries.map { it.key to it.value },
            favorites = favorites,
            viewerPhotos = viewerList,
            activeQuickFilter = quickChip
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
            _currentPalette,
            _selectedIds,
            _searchQuery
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
        @Suppress("UNCHECKED_CAST")
        val selectedIds = values[9] as Set<Long>
        val rawQuery = values[10] as String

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
            selectedIds = selectedIds,
            currentPalette = palette,
            transitionStyle = snapshot.settings.transitionStyle,
            includeCuratedShowcase = snapshot.settings.includeCuratedShowcase,
            hapticFeedbackEnabled = snapshot.settings.hapticFeedbackEnabled,
            themeMode = snapshot.settings.themeMode,
            searchQuery = rawQuery,
            activeQuickFilter = snapshot.activeQuickFilter,
            pinnedAlbumIds = snapshot.settings.pinnedAlbumIds,
            excludedAlbumIds = snapshot.settings.excludedAlbumIds,
            excludedAlbums = snapshot.excludedAlbums,
            vaultPinHash = snapshot.settings.vaultPinHash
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
        if (_activeTab.value != tab && _selectedIds.value.isNotEmpty()) {
            _selectedIds.value = emptySet()
        }
        _activeTab.value = tab
        if (tab != GlassbookTab.ALBUMS) {
            _selectedAlbumId.value = null
        }
    }

    fun openAlbum(albumId: String?) {
        if (_selectedIds.value.isNotEmpty()) {
            _selectedIds.value = emptySet()
        }
        _selectedAlbumId.value = albumId
    }

    fun toggleSelection(id: Long) {
        val current = _selectedIds.value
        _selectedIds.value = if (id in current) current - id else current + id
    }

    fun toggleSelectGroup(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val current = _selectedIds.value
        val allSelected = ids.all { it in current }
        _selectedIds.value = if (allSelected) {
            current - ids.toSet()
        } else {
            current + ids
        }
    }

    fun toggleSelectAllVisible(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val visibleIds = items.mapTo(HashSet(items.size)) { it.id }
        val current = _selectedIds.value
        val allVisibleSelected = visibleIds.all { it in current }
        _selectedIds.value = if (allVisibleSelected) {
            emptySet()
        } else {
            visibleIds
        }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun applyDragSelection(toSelect: Set<Long>, toDeselect: Set<Long>) {
        if (toSelect.isEmpty() && toDeselect.isEmpty()) return
        val next = (_selectedIds.value - toDeselect) + toSelect
        if (next != _selectedIds.value) {
            _selectedIds.value = next
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setQuickFilterChip(chip: QuickFilterChip) {
        _activeQuickFilter.value = chip
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun togglePinAlbum(albumId: String) {
        viewModelScope.launch {
            settingsRepository.togglePinAlbum(albumId)
        }
    }

    fun setAlbumExcluded(albumId: String, excluded: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAlbumExcluded(albumId, excluded)
            _snackbarMessages.tryEmit(
                if (excluded) "Folder hidden from Photos timeline" else "Folder restored to timeline"
            )
        }
    }

    fun emitMessage(message: String) {
        _snackbarMessages.tryEmit(message)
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

    fun toggleFavoriteSelected(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val count = items.size
        viewModelScope.launch {
            val added = photoRepository.toggleFavoritesBatch(items)
            _selectedIds.value = emptySet()
            val label = if (count == 1) "item" else "items"
            _snackbarMessages.tryEmit(
                if (added) "$count $label added to Favs" else "$count $label removed from Favs"
            )
        }
    }

    fun requestDeletePhoto(photo: MediaItem, moveToTrash: Boolean = true) {
        requestTrashOrDeleteSelected(listOf(photo), moveToTrash = moveToTrash, clearSelectionOnSuccess = false)
    }

    fun requestTrashOrDeleteSelected(
        items: List<MediaItem>,
        moveToTrash: Boolean,
        clearSelectionOnSuccess: Boolean = true,
        onSuccessCallback: (() -> Unit)? = null,
        customSuccessMessage: String? = null
    ) {
        if (items.isEmpty()) return
        val deviceItems = items.filterNot { it.isSample }
        val sampleItems = items.filter { it.isSample }

        if (deviceItems.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val pendingIntent = if (moveToTrash) {
                photoRepository.createTrashRequestPendingIntent(deviceItems, trashed = true)
            } else {
                photoRepository.createDeleteRequestPendingIntent(deviceItems)
            }
            if (pendingIntent != null) {
                pendingDeleteRequest = PendingDeleteRequest(
                    items = items,
                    isTrash = moveToTrash,
                    clearSelectionOnSuccess = clearSelectionOnSuccess,
                    onSuccessCallback = onSuccessCallback,
                    customSuccessMessage = customSuccessMessage
                )
                _deleteIntentSenderRequests.tryEmit(pendingIntent.intentSender)
                return
            }
        }

        // Android 10 and below sequential delete on Dispatchers.IO, or sample-only batch
        viewModelScope.launch {
            val removed = photoRepository.deleteMediaBatchLegacyOrSample(items)
            if (removed > 0) {
                _optimisticallyRemovedKeys.value = _optimisticallyRemovedKeys.value + items.map { it.stableKey }
                if (clearSelectionOnSuccess) {
                    _selectedIds.value = emptySet()
                }
                _reloadGeneration.value += 1L
                onSuccessCallback?.invoke()
                val label = if (removed == 1) "item" else "items"
                val suffix = if (moveToTrash && sampleItems.size < items.size) "deleted" else "removed"
                _snackbarMessages.tryEmit(customSuccessMessage ?: "$removed $label $suffix")
            } else {
                _snackbarMessages.tryEmit("Could not delete selected items")
            }
        }
    }

    fun onDeleteRequestResult(isConfirmed: Boolean) {
        val request = pendingDeleteRequest
        pendingDeleteRequest = null
        if (!isConfirmed || request == null) return

        val items = request.items
        val removedKeys = items.map { it.stableKey }.toSet()
        _optimisticallyRemovedKeys.value = _optimisticallyRemovedKeys.value + removedKeys
        if (request.clearSelectionOnSuccess) {
            _selectedIds.value = emptySet()
        }
        viewModelScope.launch {
            photoRepository.hideSampleItems(items)
            photoRepository.removeFavoritesForItems(items)
            _reloadGeneration.value += 1L
            request.onSuccessCallback?.invoke()
            val count = items.size
            val label = if (count == 1) "item" else "items"
            _snackbarMessages.tryEmit(
                request.customSuccessMessage ?: if (request.isTrash) "$count $label moved to Trash" else "$count $label deleted"
            )
        }
    }

    // --- Trash Management ---
    fun refreshTrash() {
        viewModelScope.launch {
            _isTrashLoading.value = true
            _trashedItems.value = photoRepository.loadTrashedMedia()
            _isTrashLoading.value = false
        }
    }

    fun requestRestoreTrashedItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val pi = photoRepository.createTrashRequestPendingIntent(items, trashed = false)
            if (pi != null) {
                pendingDeleteRequest = PendingDeleteRequest(
                    items = items,
                    isTrash = false,
                    clearSelectionOnSuccess = false,
                    onSuccessCallback = {
                        refreshTrash()
                        _reloadGeneration.value += 1L
                    },
                    customSuccessMessage = "Restored ${items.size} ${if (items.size == 1) "item" else "items"}"
                )
                _deleteIntentSenderRequests.tryEmit(pi.intentSender)
                return
            }
        }
        _snackbarMessages.tryEmit("Restore requires Android 11+")
    }

    fun requestDeleteTrashedPermanently(items: List<MediaItem>) {
        if (items.isEmpty()) return
        requestTrashOrDeleteSelected(
            items = items,
            moveToTrash = false,
            clearSelectionOnSuccess = false,
            onSuccessCallback = { refreshTrash() },
            customSuccessMessage = "Deleted ${items.size} ${if (items.size == 1) "item" else "items"} permanently"
        )
    }

    // --- Vault (Private Folder) ---
    fun saveVaultPin(pin: String) {
        val hash = sha256(pin)
        viewModelScope.launch {
            settingsRepository.setVaultPinHash(hash)
        }
    }

    fun verifyVaultPin(pin: String): Boolean {
        val stored = uiState.value.vaultPinHash ?: return false
        return sha256(pin) == stored
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun lockItemsToVault(items: List<MediaItem>) {
        val realItems = items.filterNot { it.isSample }
        if (realItems.isEmpty()) {
            _snackbarMessages.tryEmit("Only device photos and videos can be moved to Vault")
            return
        }
        viewModelScope.launch {
            val lockedItems = mutableListOf<MediaItem>()
            for (item in realItems) {
                val entity = utilitiesRepository.copyMediaToVault(item)
                if (entity != null) {
                    lockedItems.add(item)
                }
            }
            if (lockedItems.isEmpty()) {
                _snackbarMessages.tryEmit("Could not copy items to Vault")
                return@launch
            }
            // Now delete original from MediaStore via Scoped Storage request
            requestTrashOrDeleteSelected(
                items = lockedItems,
                moveToTrash = false,
                clearSelectionOnSuccess = true,
                customSuccessMessage = "Moved ${lockedItems.size} ${if (lockedItems.size == 1) "item" else "items"} to Vault"
            )
        }
    }

    fun unlockVaultItem(entity: VaultItemEntity) {
        viewModelScope.launch {
            val ok = utilitiesRepository.restoreVaultItemToGallery(entity)
            if (ok) {
                _reloadGeneration.value += 1L
                _snackbarMessages.tryEmit("Restored ${entity.title} to Gallery")
            } else {
                _snackbarMessages.tryEmit("Could not restore ${entity.title}")
            }
        }
    }

    fun deleteVaultItem(entity: VaultItemEntity) {
        viewModelScope.launch {
            utilitiesRepository.deleteVaultItemPermanently(entity)
            _snackbarMessages.tryEmit("Deleted from Vault")
        }
    }

    suspend fun prepareVaultPreviewFile(entity: VaultItemEntity) =
        utilitiesRepository.prepareVaultPreviewFile(entity)

    suspend fun prepareVaultPreviewResult(entity: VaultItemEntity) =
        utilitiesRepository.prepareVaultPreviewResult(entity)

    fun clearVaultError() {
        utilitiesRepository.clearVaultError()
    }

    fun clearVaultPreviewCache() {
        utilitiesRepository.clearVaultPreviewCache()
    }

    // --- Cleanup / Duplicate Scanner ---
    fun scanForCleanup() {
        viewModelScope.launch {
            _isCleanupScanning.value = true
            _cleanupResult.value = utilitiesRepository.scanCleanupCandidates(uiState.value.allPhotos)
            _isCleanupScanning.value = false
        }
    }

    // --- EXIF & Editor ---
    suspend fun loadExifMetadata(item: MediaItem): ExifMetadata =
        utilitiesRepository.parseExifMetadata(item)

    suspend fun saveEditedImageCopy(
        item: MediaItem,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        flipVertical: Boolean,
        cropRectNormalized: RectF,
        colorMatrixValues: FloatArray
    ): Uri? {
        val uri = utilitiesRepository.saveEditedImageCopy(
            item = item,
            rotationDegrees = rotationDegrees,
            flipHorizontal = flipHorizontal,
            flipVertical = flipVertical,
            cropRectNormalized = cropRectNormalized,
            colorMatrixValues = colorMatrixValues
        )
        if (uri != null) {
            _reloadGeneration.value += 1L
        }
        return uri
    }

    suspend fun trimVideoCopy(
        item: MediaItem,
        startMs: Long,
        endMs: Long,
        onProgress: (Float) -> Unit
    ): Uri? {
        val uri = utilitiesRepository.trimVideoCopy(item, startMs, endMs, onProgress)
        if (uri != null) {
            _reloadGeneration.value += 1L
        }
        return uri
    }

    // --- Move / Copy / Rename / Delete Album ---
    fun requestMoveOrCopySelected(
        items: List<MediaItem>,
        targetFolderName: String,
        existingRelativePath: String?,
        isMove: Boolean
    ) {
        val cleanName = targetFolderName.trim()
        if (items.isEmpty() || cleanName.isEmpty()) return
        val deviceItems = items.filterNot { it.isSample }
        if (deviceItems.isEmpty()) {
            _snackbarMessages.tryEmit("Sample items cannot be moved or copied")
            _selectedIds.value = emptySet()
            return
        }

        if (!isMove) {
            viewModelScope.launch {
                val count = photoRepository.copyMediaBatchToFolder(
                    items = deviceItems,
                    targetFolderName = cleanName,
                    existingRelativePath = existingRelativePath
                )
                _selectedIds.value = emptySet()
                if (count > 0) {
                    _reloadGeneration.value += 1L
                    val label = if (count == 1) "item" else "items"
                    _snackbarMessages.tryEmit("Copied $count $label to $cleanName")
                } else {
                    _snackbarMessages.tryEmit("Could not copy items to $cleanName")
                }
            }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val writeIntent = photoRepository.createWriteRequestPendingIntent(deviceItems)
            if (writeIntent != null) {
                pendingWriteAction = PendingWriteAction.Move(
                    items = deviceItems,
                    targetFolderName = cleanName,
                    existingRelativePath = existingRelativePath
                )
                _writeIntentSenderRequests.tryEmit(writeIntent.intentSender)
                return
            }
        }

        performMoveBatch(deviceItems, cleanName, existingRelativePath)
    }

    fun requestRenameMediaItem(item: MediaItem, newBaseName: String) {
        if (item.isSample) {
            _snackbarMessages.tryEmit("Demo items cannot be renamed")
            return
        }
        viewModelScope.launch {
            val ok = photoRepository.renameMediaItem(item, newBaseName)
            if (ok) {
                _reloadGeneration.value += 1L
                _snackbarMessages.tryEmit("Renamed successfully")
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val writeIntent = photoRepository.createWriteRequestPendingIntent(listOf(item))
                if (writeIntent != null) {
                    pendingWriteAction = PendingWriteAction.RenameItem(item, newBaseName)
                    _writeIntentSenderRequests.tryEmit(writeIntent.intentSender)
                } else {
                    _snackbarMessages.tryEmit("Could not rename item")
                }
            } else {
                _snackbarMessages.tryEmit("Could not rename item")
            }
        }
    }

    fun requestRenameAlbum(albumId: String, newFolderName: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            _snackbarMessages.tryEmit("Renaming albums requires Android 10+")
            return
        }
        val items = uiState.value.allPhotos.filter { it.bucketId == albumId && !it.isSample }
        if (items.isEmpty()) {
            _snackbarMessages.tryEmit("No device files in this album")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val writeIntent = photoRepository.createWriteRequestPendingIntent(items)
            if (writeIntent != null) {
                pendingWriteAction = PendingWriteAction.RenameAlbum(items, newFolderName)
                _writeIntentSenderRequests.tryEmit(writeIntent.intentSender)
                return
            }
        }
        performRenameAlbum(items, newFolderName)
    }

    fun requestDeleteAlbum(albumId: String, moveToTrash: Boolean = true) {
        val items = uiState.value.allPhotos.filter { it.bucketId == albumId }
        if (items.isEmpty()) return
        requestTrashOrDeleteSelected(items, moveToTrash = moveToTrash, clearSelectionOnSuccess = false)
    }

    fun onWriteRequestResult(isConfirmed: Boolean) {
        val action = pendingWriteAction
        pendingWriteAction = null
        if (!isConfirmed || action == null) return
        when (action) {
            is PendingWriteAction.Move -> {
                performMoveBatch(action.items, action.targetFolderName, action.existingRelativePath)
            }
            is PendingWriteAction.RenameItem -> {
                viewModelScope.launch {
                    val ok = photoRepository.renameMediaItem(action.item, action.newBaseName)
                    if (ok) {
                        _reloadGeneration.value += 1L
                        _snackbarMessages.tryEmit("Renamed successfully")
                    } else {
                        _snackbarMessages.tryEmit("Could not rename item")
                    }
                }
            }
            is PendingWriteAction.RenameAlbum -> {
                performRenameAlbum(action.items, action.newFolderName)
            }
        }
    }

    private fun performRenameAlbum(items: List<MediaItem>, newFolderName: String) {
        viewModelScope.launch {
            val moved = photoRepository.renameAlbumFolder(items, newFolderName)
            if (moved > 0) {
                _reloadGeneration.value += 1L
                _snackbarMessages.tryEmit("Renamed album to $newFolderName")
            } else {
                _snackbarMessages.tryEmit("Could not rename album")
            }
        }
    }

    private fun performMoveBatch(
        deviceItems: List<MediaItem>,
        targetFolderName: String,
        existingRelativePath: String?
    ) {
        viewModelScope.launch {
            val moved = photoRepository.moveMediaBatchToFolder(
                items = deviceItems,
                targetFolderName = targetFolderName,
                existingRelativePath = existingRelativePath
            )
            _selectedIds.value = emptySet()
            if (moved > 0) {
                _reloadGeneration.value += 1L
                val label = if (moved == 1) "item" else "items"
                _snackbarMessages.tryEmit("Moved $moved $label to $targetFolderName")
            } else {
                _snackbarMessages.tryEmit("Could not move items to $targetFolderName")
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
                    val utilitiesRepo = MediaUtilitiesRepository(application, db.vaultDao())
                    val settingsRepo = SettingsPreferencesRepository(application)
                    return GalleryViewModel(
                        application = application,
                        photoRepository = photoRepo,
                        settingsRepository = settingsRepo,
                        utilitiesRepository = utilitiesRepo
                    ) as T
                }
            }
        }
    }
}
