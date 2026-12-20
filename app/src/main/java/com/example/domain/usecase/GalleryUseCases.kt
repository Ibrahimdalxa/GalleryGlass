package com.example.domain.usecase

import com.example.domain.model.AlbumItem
import com.example.domain.model.MediaFilter
import com.example.domain.model.MediaItem
import com.example.domain.model.MediaSortOption
import com.example.domain.model.MediaType

/**
 * Filters and sorts media items according to the active [MediaFilter] and [MediaSortOption],
 * and groups them by date when a date sort is active.
 */
class GroupPhotosByDateUseCase {
    fun filterAndSort(
        items: List<MediaItem>,
        filter: MediaFilter,
        sortOption: MediaSortOption,
        isAlreadySortedNewestFirst: Boolean = false
    ): List<MediaItem> {
        val filtered = when (filter) {
            MediaFilter.ALL -> items
            MediaFilter.PHOTOS -> items.filter { it.type == MediaType.PHOTO }
            MediaFilter.VIDEOS -> items.filter { it.type == MediaType.VIDEO }
        }
        return when (sortOption) {
            MediaSortOption.NEWEST_FIRST -> {
                if (isAlreadySortedNewestFirst) filtered else filtered.sortedByDescending { it.dateTakenMillis }
            }
            MediaSortOption.OLDEST_FIRST -> {
                if (isAlreadySortedNewestFirst) filtered.asReversed() else filtered.sortedBy { it.dateTakenMillis }
            }
            MediaSortOption.LARGEST_FIRST -> filtered.sortedByDescending { it.sizeBytes }
            MediaSortOption.NAME_A_Z -> filtered.sortedBy { it.title.lowercase() }
        }
    }

    /**
     * Groups an already-sorted list by [MediaItem.dateGroupLabel] in O(n) without re-sorting.
     */
    fun groupPreSorted(sortedItems: List<MediaItem>): Map<String, List<MediaItem>> {
        return sortedItems.groupBy { it.dateGroupLabel }
    }

    /**
     * Pre-computes formatted photo/video count labels for each date header on a background thread
     * so `DateSectionHeader` never iterates over section items during scroll.
     */
    fun computeSectionCounts(grouped: Map<String, List<MediaItem>>): Map<String, String> {
        if (grouped.isEmpty()) return emptyMap()
        val result = HashMap<String, String>(grouped.size)
        for ((label, items) in grouped) {
            var photos = 0
            var videos = 0
            for (item in items) {
                if (item.type == MediaType.VIDEO) videos++ else photos++
            }
            result[label] = when {
                photos > 0 && videos > 0 ->
                    "$photos ${if (photos == 1) "photo" else "photos"}, $videos ${if (videos == 1) "video" else "videos"}"
                videos > 0 ->
                    "$videos ${if (videos == 1) "video" else "videos"}"
                else ->
                    "$photos ${if (photos == 1) "photo" else "photos"}"
            }
        }
        return result
    }

    operator fun invoke(
        items: List<MediaItem>,
        sortOption: MediaSortOption = MediaSortOption.NEWEST_FIRST
    ): Map<String, List<MediaItem>> {
        val sorted = when (sortOption) {
            MediaSortOption.NEWEST_FIRST -> items.sortedByDescending { it.dateTakenMillis }
            MediaSortOption.OLDEST_FIRST -> items.sortedBy { it.dateTakenMillis }
            MediaSortOption.LARGEST_FIRST -> items.sortedByDescending { it.sizeBytes }
            MediaSortOption.NAME_A_Z -> items.sortedBy { it.title.lowercase() }
        }
        return sorted.groupBy { it.dateGroupLabel }
    }

    fun applyQuickFilterAndSearch(
        items: List<MediaItem>,
        chip: com.example.domain.model.QuickFilterChip,
        searchQuery: String
    ): List<MediaItem> {
        val trimmedQuery = searchQuery.trim().lowercase()
        val hasChip = chip != com.example.domain.model.QuickFilterChip.ALL
        if (!hasChip && trimmedQuery.isEmpty()) return items
        return items.filter { item ->
            val chipMatches = when (chip) {
                com.example.domain.model.QuickFilterChip.ALL -> true
                com.example.domain.model.QuickFilterChip.GIF -> item.isGif
                com.example.domain.model.QuickFilterChip.SCREENSHOTS -> item.isScreenshot
                com.example.domain.model.QuickFilterChip.RAW -> item.isRaw
                com.example.domain.model.QuickFilterChip.VIDEOS -> item.type == MediaType.VIDEO
                com.example.domain.model.QuickFilterChip.LARGE -> item.isLargeFile
            }
            if (!chipMatches) return@filter false
            if (trimmedQuery.isEmpty()) return@filter true
            item.title.lowercase().contains(trimmedQuery) ||
                item.bucketName.lowercase().contains(trimmedQuery) ||
                item.dateGroupLabel.lowercase().contains(trimmedQuery)
        }
    }
}

/**
 * Builds AlbumItem cards from the loaded media items, grouping both photos and videos by bucket
 * and computing photoCount and videoCount for each album in a single pass.
 */
class BuildAlbumsUseCase {
    operator fun invoke(
        items: List<MediaItem>,
        isAlreadySortedNewestFirst: Boolean = false,
        pinnedAlbumIds: Set<String> = emptySet(),
        excludedAlbumIds: Set<String> = emptySet()
    ): List<AlbumItem> {
        if (items.isEmpty()) return emptyList()

        val sorted = if (isAlreadySortedNewestFirst) {
            items
        } else {
            items.sortedByDescending { it.dateTakenMillis }
        }

        val favorites = ArrayList<MediaItem>()
        val byBucket = LinkedHashMap<String, ArrayList<MediaItem>>()
        for (item in sorted) {
            if (item.isFavorite && item.bucketId !in excludedAlbumIds) {
                favorites.add(item)
            }
            byBucket.getOrPut(item.bucketId) { ArrayList() }.add(item)
        }

        val result = ArrayList<AlbumItem>(byBucket.size + 2)
        val visibleTimelineItems = if (excludedAlbumIds.isEmpty()) {
            sorted
        } else {
            sorted.filterNot { it.bucketId in excludedAlbumIds }
        }

        // 1. All Media virtual album
        if (visibleTimelineItems.isNotEmpty()) {
            result.add(
                createAlbumItem(
                    id = "ALL_PHOTOS",
                    name = "All Media",
                    albumItems = visibleTimelineItems,
                    isPinned = false
                )
            )
        }

        // 2. Favorites virtual album (if non-empty)
        if (favorites.isNotEmpty()) {
            result.add(
                createAlbumItem(
                    id = "FAVORITES",
                    name = "Favorites",
                    albumItems = favorites,
                    isPinned = false
                )
            )
        }

        // 3. Bucket albums (pinned first, then non-excluded, keeping excluded hidden from Albums only via Settings? No, exclude hides from main Photos timeline!)
        val pinnedAlbums = ArrayList<AlbumItem>()
        val regularAlbums = ArrayList<AlbumItem>()
        for ((bucketId, bucketItems) in byBucket) {
            if (bucketItems.isNotEmpty() && bucketId !in excludedAlbumIds) {
                val first = bucketItems[0]
                val isPinned = bucketId in pinnedAlbumIds
                val album = createAlbumItem(
                    id = bucketId,
                    name = first.bucketName.ifBlank { "Library" },
                    albumItems = bucketItems,
                    isPinned = isPinned
                )
                if (isPinned) pinnedAlbums.add(album) else regularAlbums.add(album)
            }
        }
        result.addAll(pinnedAlbums)
        result.addAll(regularAlbums)

        return result
    }

    private fun createAlbumItem(
        id: String,
        name: String,
        albumItems: List<MediaItem>,
        isPinned: Boolean
    ): AlbumItem {
        var photoCount = 0
        var videoCount = 0
        for (item in albumItems) {
            if (item.type == MediaType.VIDEO) videoCount++ else photoCount++
        }
        return AlbumItem(
            id = id,
            name = name,
            coverPhoto = albumItems[0],
            count = albumItems.size,
            photoCount = photoCount,
            videoCount = videoCount,
            isPinned = isPinned
        )
    }
}
