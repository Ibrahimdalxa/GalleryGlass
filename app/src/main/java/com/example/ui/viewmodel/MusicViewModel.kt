package com.example.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.audio.OfflineAudioPlayer
import com.example.data.repository.MediaStoreAudioRepository
import com.example.domain.model.AudioTrack
import com.example.domain.model.MusicBrowseTab
import com.example.domain.model.MusicGroup
import com.example.domain.model.MusicRepeatMode
import com.example.domain.model.MusicSortOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val AUDIO_SPEEDS = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)

/**
 * Isolated `@Stable` progress state so playback ticks only redraw the mini-player progress bar
 * and the Now Playing scrubber canvas without recomposing the Music song list or blur layers.
 */
@Stable
class AudioProgressState {
    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(1_000L)
    var isScrubbing by mutableStateOf(false)
    var scrubFraction by mutableFloatStateOf(0f)
}

@Immutable
data class MusicUiState(
    val hasAudioPermission: Boolean = false,
    val isLoading: Boolean = true,
    val allTracks: List<AudioTrack> = emptyList(),
    val visibleTracks: List<AudioTrack> = emptyList(),
    val groups: List<MusicGroup> = emptyList(),
    val activeBrowseTab: MusicBrowseTab = MusicBrowseTab.SONGS,
    val selectedGroupId: String? = null,
    val selectedGroupTitle: String? = null,
    val searchQuery: String = "",
    val sortOption: MusicSortOption = MusicSortOption.TITLE_A_Z,
    val queue: List<AudioTrack> = emptyList(),
    val currentQueueIndex: Int = -1,
    val currentTrack: AudioTrack? = null,
    val isPlaying: Boolean = false,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val isPlayerSheetOpen: Boolean = false
)

class MusicViewModel(
    application: Application,
    private val audioRepository: MediaStoreAudioRepository
) : AndroidViewModel(application) {

    val progressState = AudioProgressState()

    private val _hasPermission = MutableStateFlow(hasAudioPermission(application))
    private val _reloadGeneration = MutableStateFlow(0L)
    private val _isLoading = MutableStateFlow(true)
    private val _browseTab = MutableStateFlow(MusicBrowseTab.SONGS)
    private val _selectedGroupId = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _sortOption = MutableStateFlow(MusicSortOption.TITLE_A_Z)

    private val _queue = MutableStateFlow<List<AudioTrack>>(emptyList())
    private val _originalQueue = MutableStateFlow<List<AudioTrack>>(emptyList())
    private val _currentQueueIndex = MutableStateFlow(-1)
    private val _isPlaying = MutableStateFlow(false)
    private val _isShuffleEnabled = MutableStateFlow(false)
    private val _repeatMode = MutableStateFlow(MusicRepeatMode.OFF)
    private val _playbackSpeed = MutableStateFlow(1.0f)
    private val _isPlayerSheetOpen = MutableStateFlow(false)

    private var progressPollingJob: Job? = null

    private val audioPlayer = OfflineAudioPlayer(
        context = application,
        onPrepared = { duration ->
            progressState.durationMs = duration.coerceAtLeast(1_000L)
        },
        onCompleted = {
            handleTrackCompleted()
        },
        onPlaybackStateChanged = { playing ->
            _isPlaying.value = playing
            if (playing) {
                startProgressPolling()
            } else {
                stopProgressPolling()
            }
        },
        onError = {
            _isPlaying.value = false
            stopProgressPolling()
        }
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val deviceAudioFlow: StateFlow<List<AudioTrack>> = combine(
        _hasPermission,
        _reloadGeneration
    ) { granted, gen -> granted to gen }
        .flatMapLatest { (granted, _) ->
            if (!granted) {
                _isLoading.value = false
                flowOf(emptyList())
            } else {
                audioRepository.observeDeviceAudioTracks()
                    .onEach { _isLoading.value = false }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private data class MusicLibrarySnapshot(
        val allTracks: List<AudioTrack> = emptyList(),
        val visibleTracks: List<AudioTrack> = emptyList(),
        val groups: List<MusicGroup> = emptyList(),
        val activeBrowseTab: MusicBrowseTab = MusicBrowseTab.SONGS,
        val selectedGroupId: String? = null,
        val selectedGroupTitle: String? = null,
        val searchQuery: String = "",
        val sortOption: MusicSortOption = MusicSortOption.TITLE_A_Z
    )

    /**
     * Stage 1 (Off-Main-Thread on Dispatchers.Default):
     * Performs search filtering, sorting, and album/artist/folder grouping ONLY when library data
     * or browse/search/sort criteria change — NEVER on play/pause, skip, speed, or sheet toggles.
     */
    private val musicLibraryFlow: StateFlow<MusicLibrarySnapshot> = combine(
        deviceAudioFlow,
        _browseTab,
        _selectedGroupId,
        _searchQuery,
        _sortOption
    ) { allTracks, browseTab, selectedGroupId, query, sortOpt ->
        val trimmedQuery = query.trim()
        val queriedTracks = if (trimmedQuery.isEmpty()) {
            allTracks
        } else {
            allTracks.filter { track ->
                track.title.contains(trimmedQuery, ignoreCase = true) ||
                    track.displayArtist.contains(trimmedQuery, ignoreCase = true) ||
                    track.displayAlbum.contains(trimmedQuery, ignoreCase = true) ||
                    track.folderName.contains(trimmedQuery, ignoreCase = true)
            }
        }

        val sortedTracks = sortTracks(queriedTracks, sortOpt)
        val groups = buildGroups(sortedTracks, browseTab)
        val activeGroup = if (selectedGroupId != null) {
            groups.firstOrNull { it.id == selectedGroupId }
        } else {
            null
        }

        MusicLibrarySnapshot(
            allTracks = allTracks,
            visibleTracks = activeGroup?.tracks ?: sortedTracks,
            groups = groups,
            activeBrowseTab = browseTab,
            selectedGroupId = activeGroup?.id,
            selectedGroupTitle = activeGroup?.name,
            searchQuery = query,
            sortOption = sortOpt
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MusicLibrarySnapshot()
        )

    /**
     * Stage 2 (O(1) Lightweight UI State Assembly):
     * Combines cached [musicLibraryFlow] with real-time playback transport state.
     */
    val uiState: StateFlow<MusicUiState> = combine(
        listOf(
            _hasPermission,
            _isLoading,
            musicLibraryFlow,
            _queue,
            _currentQueueIndex,
            _isPlaying,
            _isShuffleEnabled,
            _repeatMode,
            _playbackSpeed,
            _isPlayerSheetOpen
        )
    ) { values ->
        val hasPerm = values[0] as Boolean
        val loading = values[1] as Boolean
        val library = values[2] as MusicLibrarySnapshot
        @Suppress("UNCHECKED_CAST")
        val queue = values[3] as List<AudioTrack>
        val queueIndex = values[4] as Int
        val playing = values[5] as Boolean
        val shuffle = values[6] as Boolean
        val repeat = values[7] as MusicRepeatMode
        val speed = values[8] as Float
        val sheetOpen = values[9] as Boolean

        val currentTrack = queue.getOrNull(queueIndex)

        MusicUiState(
            hasAudioPermission = hasPerm,
            isLoading = loading,
            allTracks = library.allTracks,
            visibleTracks = library.visibleTracks,
            groups = library.groups,
            activeBrowseTab = library.activeBrowseTab,
            selectedGroupId = library.selectedGroupId,
            selectedGroupTitle = library.selectedGroupTitle,
            searchQuery = library.searchQuery,
            sortOption = library.sortOption,
            queue = queue,
            currentQueueIndex = queueIndex,
            currentTrack = currentTrack,
            isPlaying = playing,
            isShuffleEnabled = shuffle,
            repeatMode = repeat,
            playbackSpeed = speed,
            isPlayerSheetOpen = sheetOpen && currentTrack != null
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MusicUiState()
    )

    fun refreshPermissionAndLibrary(context: Context, forceReload: Boolean = false) {
        val previous = _hasPermission.value
        val granted = hasAudioPermission(context)
        _hasPermission.value = granted
        // Avoid redundant MediaStore re-queries on ON_RESUME when permission is unchanged;
        // ContentObserver handles live audio additions/removals automatically.
        if (forceReload || granted != previous) {
            _reloadGeneration.value += 1L
        }
    }

    fun selectBrowseTab(tab: MusicBrowseTab) {
        _browseTab.value = tab
        _selectedGroupId.value = null
    }

    fun openGroup(groupId: String?) {
        _selectedGroupId.value = groupId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectSortOption(option: MusicSortOption) {
        _sortOption.value = option
    }

    fun setPlayerSheetOpen(open: Boolean) {
        _isPlayerSheetOpen.value = open
    }

    fun playTrackFromList(track: AudioTrack, sourceList: List<AudioTrack>) {
        val safeList = sourceList.ifEmpty { listOf(track) }
        _originalQueue.value = safeList

        if (_isShuffleEnabled.value && safeList.size > 1) {
            val remaining = safeList.filterNot { it.id == track.id }.shuffled()
            val shuffledQueue = listOf(track) + remaining
            _queue.value = shuffledQueue
            playIndexInQueue(0)
        } else {
            _queue.value = safeList
            val idx = safeList.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
            playIndexInQueue(idx)
        }
    }

    fun playAll(tracks: List<AudioTrack>, shuffle: Boolean) {
        if (tracks.isEmpty()) return
        _originalQueue.value = tracks
        _isShuffleEnabled.value = shuffle
        _queue.value = if (shuffle && tracks.size > 1) tracks.shuffled() else tracks
        playIndexInQueue(0)
    }

    fun playQueueIndex(index: Int) {
        if (index in _queue.value.indices) {
            playIndexInQueue(index)
        }
    }

    fun togglePlayPause() {
        val current = uiState.value.currentTrack
        if (current == null) {
            val firstAvailable = uiState.value.visibleTracks.firstOrNull() ?: return
            playTrackFromList(firstAvailable, uiState.value.visibleTracks)
            return
        }
        if (_isPlaying.value) {
            audioPlayer.pause()
        } else {
            if (progressState.positionMs >= progressState.durationMs - 250L && progressState.durationMs > 1_000L) {
                progressState.positionMs = 0L
                audioPlayer.seekTo(0L)
            }
            audioPlayer.resume()
        }
    }

    fun pauseIfPlaying() {
        if (_isPlaying.value) {
            audioPlayer.pause()
        }
    }

    /**
     * Immediately stops and terminates audio playback, releases system audio focus, closes the
     * Now Playing sheet, and dismisses the floating mini-player bar.
     */
    fun stopAndClosePlayback() {
        stopProgressPolling()
        audioPlayer.stopAndReset()
        _isPlaying.value = false
        _isPlayerSheetOpen.value = false
        _queue.value = emptyList()
        _originalQueue.value = emptyList()
        _currentQueueIndex.value = -1
        progressState.positionMs = 0L
        progressState.durationMs = 1_000L
        progressState.isScrubbing = false
        progressState.scrubFraction = 0f
    }

    fun skipNext() {
        val q = _queue.value
        if (q.isEmpty()) return
        val nextIdx = _currentQueueIndex.value + 1
        when {
            nextIdx < q.size -> playIndexInQueue(nextIdx)
            _repeatMode.value == MusicRepeatMode.ALL -> playIndexInQueue(0)
            else -> {
                audioPlayer.pause()
                progressState.positionMs = progressState.durationMs
            }
        }
    }

    fun skipPrevious() {
        val q = _queue.value
        if (q.isEmpty()) return
        // Classic Apple Music behavior: if > 3 seconds in, restart current song first
        if (progressState.positionMs > 3_000L) {
            seekTo(0L)
            return
        }
        val prevIdx = _currentQueueIndex.value - 1
        when {
            prevIdx >= 0 -> playIndexInQueue(prevIdx)
            _repeatMode.value == MusicRepeatMode.ALL -> playIndexInQueue(q.lastIndex)
            else -> seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, progressState.durationMs.coerceAtLeast(1_000L))
        progressState.positionMs = clamped
        audioPlayer.seekTo(clamped)
    }

    fun toggleShuffle() {
        val nextShuffle = !_isShuffleEnabled.value
        _isShuffleEnabled.value = nextShuffle

        val currentTrack = _queue.value.getOrNull(_currentQueueIndex.value) ?: return
        val base = _originalQueue.value.ifEmpty { _queue.value }
        if (base.size <= 1) return

        if (nextShuffle) {
            val rest = base.filterNot { it.id == currentTrack.id }.shuffled()
            _queue.value = listOf(currentTrack) + rest
            _currentQueueIndex.value = 0
        } else {
            _queue.value = base
            _currentQueueIndex.value = base.indexOfFirst { it.id == currentTrack.id }.coerceAtLeast(0)
        }
    }

    fun cycleRepeatMode() {
        _repeatMode.value = when (_repeatMode.value) {
            MusicRepeatMode.OFF -> MusicRepeatMode.ALL
            MusicRepeatMode.ALL -> MusicRepeatMode.ONE
            MusicRepeatMode.ONE -> MusicRepeatMode.OFF
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _playbackSpeed.value = clamped
        audioPlayer.setPlaybackSpeed(clamped)
    }

    fun cyclePlaybackSpeed() {
        val currentIdx = AUDIO_SPEEDS.indexOfFirst { kotlin.math.abs(it - _playbackSpeed.value) < 0.05f }
        val nextSpeed = AUDIO_SPEEDS[if (currentIdx < 0) 0 else (currentIdx + 1) % AUDIO_SPEEDS.size]
        setPlaybackSpeed(nextSpeed)
    }

    private fun playIndexInQueue(index: Int) {
        val track = _queue.value.getOrNull(index) ?: return
        _currentQueueIndex.value = index
        progressState.positionMs = 0L
        progressState.durationMs = track.durationMs.coerceAtLeast(1_000L)
        audioPlayer.playUri(track.uriString, _playbackSpeed.value)
    }

    private fun handleTrackCompleted() {
        val q = _queue.value
        val currIdx = _currentQueueIndex.value
        if (q.isEmpty() || currIdx !in q.indices) return

        when (_repeatMode.value) {
            MusicRepeatMode.ONE -> {
                playIndexInQueue(currIdx)
            }
            MusicRepeatMode.ALL -> {
                val nextIdx = (currIdx + 1) % q.size
                playIndexInQueue(nextIdx)
            }
            MusicRepeatMode.OFF -> {
                if (currIdx + 1 < q.size) {
                    playIndexInQueue(currIdx + 1)
                } else {
                    progressState.positionMs = progressState.durationMs
                }
            }
        }
    }

    private fun startProgressPolling() {
        progressPollingJob?.cancel()
        progressPollingJob = viewModelScope.launch {
            while (isActive && _isPlaying.value) {
                if (!progressState.isScrubbing) {
                    progressState.positionMs = audioPlayer.currentPositionMs()
                }
                // Adaptive cadence: 100ms for tactile scrubber in full sheet, 250ms when minimized
                delay(if (_isPlayerSheetOpen.value) 100L else 250L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressPollingJob?.cancel()
        progressPollingJob = null
    }

    override fun onCleared() {
        stopProgressPolling()
        audioPlayer.release()
        super.onCleared()
    }

    companion object {
        fun hasAudioPermission(context: Context): Boolean {
            val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            return ContextCompat.checkSelfPermission(
                context,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        }

        internal fun sortTracks(
            tracks: List<AudioTrack>,
            sortOption: MusicSortOption
        ): List<AudioTrack> {
            return when (sortOption) {
                MusicSortOption.TITLE_A_Z -> tracks.sortedBy { it.title.lowercase() }
                MusicSortOption.RECENTLY_ADDED -> tracks.sortedByDescending { it.dateAddedSeconds }
                MusicSortOption.ARTIST -> tracks.sortedWith(
                    compareBy<AudioTrack> { it.displayArtist.lowercase() }
                        .thenBy { it.title.lowercase() }
                )
                MusicSortOption.LONGEST -> tracks.sortedByDescending { it.durationMs }
            }
        }

        internal fun buildGroups(
            tracks: List<AudioTrack>,
            browseTab: MusicBrowseTab
        ): List<MusicGroup> {
            return when (browseTab) {
                MusicBrowseTab.SONGS -> emptyList()
                MusicBrowseTab.ALBUMS -> tracks
                    .groupBy { it.albumId to it.displayAlbum }
                    .map { (key, albumTracks) ->
                        val (albumId, albumName) = key
                        MusicGroup(
                            id = "album_${albumId}_$albumName",
                            name = albumName,
                            subtitle = albumTracks.first().displayArtist,
                            coverArtUri = albumTracks.firstOrNull { it.albumArtUri.isNotBlank() }?.albumArtUri,
                            tracks = albumTracks
                        )
                    }
                    .sortedBy { it.name.lowercase() }
                MusicBrowseTab.ARTISTS -> tracks
                    .groupBy { it.displayArtist }
                    .map { (artistName, artistTracks) ->
                        MusicGroup(
                            id = "artist_$artistName",
                            name = artistName,
                            subtitle = "${artistTracks.map { it.displayAlbum }.distinct().size} albums",
                            coverArtUri = artistTracks.firstOrNull { it.albumArtUri.isNotBlank() }?.albumArtUri,
                            tracks = artistTracks
                        )
                    }
                    .sortedBy { it.name.lowercase() }
                MusicBrowseTab.FOLDERS -> tracks
                    .groupBy { it.folderName }
                    .map { (folder, folderTracks) ->
                        MusicGroup(
                            id = "folder_$folder",
                            name = folder,
                            subtitle = "Offline folder",
                            coverArtUri = folderTracks.firstOrNull { it.albumArtUri.isNotBlank() }?.albumArtUri,
                            tracks = folderTracks
                        )
                    }
                    .sortedBy { it.name.lowercase() }
            }
        }

        fun provideFactory(application: Application): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MusicViewModel(
                        application = application,
                        audioRepository = MediaStoreAudioRepository(application)
                    ) as T
                }
            }
        }
    }
}
