package com.example.domain.model

import androidx.compose.runtime.Immutable
import java.util.Locale

enum class MusicBrowseTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders")
}

enum class MusicSortOption(val label: String) {
    TITLE_A_Z("Title A–Z"),
    RECENTLY_ADDED("Recently added"),
    ARTIST("Artist A–Z"),
    LONGEST("Longest first")
}

enum class MusicRepeatMode(val label: String) {
    OFF("Repeat Off"),
    ALL("Repeat All"),
    ONE("Repeat One")
}

@Immutable
data class AudioTrack(
    val id: Long,
    val uriString: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val albumArtUri: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSeconds: Long,
    val folderName: String,
    val mimeType: String
) {
    val displayArtist: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        artist.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
            ?: "Unknown Artist"
    }

    val displayAlbum: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        album.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
            ?: "Unknown Album"
    }

    val formattedDuration: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        formatAudioDuration(durationMs)
    }

    val formattedSize: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val kb = sizeBytes / 1024.0
        val mb = kb / 1024.0
        if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        }
    }
}

@Immutable
data class MusicGroup(
    val id: String,
    val name: String,
    val subtitle: String,
    val coverArtUri: String?,
    val tracks: List<AudioTrack>
) {
    val trackCountText: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        "${tracks.size} ${if (tracks.size == 1) "track" else "tracks"}"
    }
}

fun formatAudioDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
