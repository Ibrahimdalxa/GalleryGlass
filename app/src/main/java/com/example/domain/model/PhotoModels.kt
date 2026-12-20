package com.example.domain.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import java.util.Locale

enum class MediaType {
    PHOTO,
    VIDEO
}

enum class MediaFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos")
}

enum class MediaSortOption(val label: String, val isDateSort: Boolean) {
    NEWEST_FIRST("Newest first", true),
    OLDEST_FIRST("Oldest first", true),
    LARGEST_FIRST("Largest first", false),
    NAME_A_Z("Name A-Z", false)
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

enum class QuickFilterChip(val label: String) {
    ALL("All"),
    GIF("GIF"),
    SCREENSHOTS("Screenshots"),
    RAW("RAW"),
    VIDEOS("Videos"),
    LARGE("Large")
}

@Immutable
data class ExifMetadata(
    val cameraMakeModel: String? = null,
    val focalLength: String? = null,
    val aperture: String? = null,
    val shutterSpeed: String? = null,
    val iso: String? = null,
    val flashStatus: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
) {
    val hasAnyCameraInfo: Boolean
        get() = cameraMakeModel != null || focalLength != null || aperture != null ||
            shutterSpeed != null || iso != null || flashStatus != null

    val hasLocation: Boolean
        get() = latitude != null && longitude != null
}

/**
 * Unified MediaItem model representing either a device/showcase photo or video.
 */
@Immutable
data class MediaItem(
    val id: Long,
    val uriString: String,
    val type: MediaType = MediaType.PHOTO,
    val title: String,
    val dateAddedMillis: Long = 0L,
    val dateTakenMillis: Long,
    val dateGroupLabel: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val bucketId: String,
    val bucketName: String,
    val relativePath: String,
    val mimeType: String,
    val isFavorite: Boolean = false,
    val isSample: Boolean = false,
    val sampleDrawableRes: Int? = null,
    val defaultDominantColorArgb: Int = 0xFF38BDF8.toInt()
) {
    val stableKey: String
        get() = "${type.name}_$id"

    val uri: String
        get() = uriString

    val dateAdded: Long
        get() = dateAddedMillis

    val dateTaken: Long
        get() = dateTakenMillis

    val size: Long
        get() = sizeBytes

    val isVideo: Boolean
        get() = type == MediaType.VIDEO

    val isGif: Boolean
        get() = mimeType.equals("image/gif", ignoreCase = true) ||
            title.endsWith(".gif", ignoreCase = true)

    val isRaw: Boolean
        get() {
            val lowerTitle = title.lowercase(Locale.US)
            val lowerMime = mimeType.lowercase(Locale.US)
            return lowerMime.contains("dng") || lowerMime.contains("raw") ||
                lowerMime.contains("x-adobe-dng") ||
                lowerTitle.endsWith(".dng") || lowerTitle.endsWith(".raw") ||
                lowerTitle.endsWith(".cr2") || lowerTitle.endsWith(".cr3") ||
                lowerTitle.endsWith(".nef") || lowerTitle.endsWith(".arw") ||
                lowerTitle.endsWith(".orf") || lowerTitle.endsWith(".rw2")
        }

    val isScreenshot: Boolean
        get() {
            val b = bucketName.lowercase(Locale.US)
            val p = relativePath.lowercase(Locale.US)
            val t = title.lowercase(Locale.US)
            return b.contains("screenshot") || p.contains("screenshot") || t.startsWith("screenshot")
        }

    val isLargeFile: Boolean
        get() = sizeBytes >= 10L * 1024L * 1024L

    val aspectRatio: Float
        get() = if (height > 0 && width > 0) {
            (width.toFloat() / height.toFloat()).coerceIn(0.55f, 1.85f)
        } else {
            0.75f
        }

    val hasValidResolution: Boolean
        get() = width > 0 && height > 0

    val resolutionText: String
        get() = if (hasValidResolution) "${width} × ${height} px" else ""

    val formattedDuration: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (durationMs <= 0L) return@lazy "00:00"
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    val formattedSize: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (sizeBytes <= 0L) return@lazy "Unknown"
        val kb = sizeBytes / 1024.0
        val mb = kb / 1024.0
        if (mb >= 1.0) {
            String.format(Locale.US, "%.2f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", kb)
        }
    }
}

typealias PhotoItem = MediaItem

/**
 * Represents a media album grouped by MediaStore bucket or category, tracking both photo and video counts.
 */
@Immutable
data class AlbumItem(
    val id: String,
    val name: String,
    val coverPhoto: MediaItem,
    val count: Int,
    val photoCount: Int = count,
    val videoCount: Int = 0,
    val isPinned: Boolean = false
) {
    val countSummary: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        when {
            photoCount > 0 && videoCount > 0 -> {
                "$photoCount ${if (photoCount == 1) "photo" else "photos"}, $videoCount ${if (videoCount == 1) "video" else "videos"}"
            }
            videoCount > 0 -> {
                "$videoCount ${if (videoCount == 1) "video" else "videos"}"
            }
            else -> {
                "$photoCount ${if (photoCount == 1) "photo" else "photos"}"
            }
        }
    }
}

/**
 * Extracted dominant and vibrant color swatches for a media item using AndroidX Palette.
 */
@Immutable
data class PhotoPalette(
    val dominant: Color,
    val vibrant: Color,
    val muted: Color,
    val darkVibrant: Color,
    val lightVibrant: Color
) {
    val swatches: List<Color>
        get() = listOf(dominant, vibrant, lightVibrant, muted, darkVibrant).distinct()
}

/**
 * Available transition styles in the full-screen Photo Viewer.
 */
enum class ViewerTransitionStyle(val displayName: String, val subtitle: String) {
    BOOK_PAGE("Book Page", "Realistic 3D cylindrical curl & shadow"),
    SLIDE("Slide", "Smooth spring-driven parallax slide"),
    FADE("Fade", "Atmospheric cross-dissolve with gentle scale")
}
