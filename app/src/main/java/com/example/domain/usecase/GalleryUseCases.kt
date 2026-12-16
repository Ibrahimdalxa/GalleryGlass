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
}

/**
 * Builds AlbumItem cards from the loaded media items, grouping both photos and videos by bucket
 * and computing photoCount and videoCount for each album in a single pass.
 */
class BuildAlbumsUseCase {
    operator fun invoke(
        items: List<MediaItem>,
        isAlreadySortedNewestFirst: Boolean = false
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
            if (item.isFavorite) {
                favorites.add(item)
            }
            byBucket.getOrPut(item.bucketId) { ArrayList() }.add(item)
        }

        val result = ArrayList<AlbumItem>(byBucket.size + 2)

        // 1. All Media virtual album
        result.add(
            createAlbumItem(
                id = "ALL_PHOTOS",
                name = "All Media",
                albumItems = sorted
            )
        )

        // 2. Favorites virtual album (if non-empty)
        if (favorites.isNotEmpty()) {
            result.add(
                createAlbumItem(
                    id = "FAVORITES",
                    name = "Favorites",
                    albumItems = favorites
                )
            )
        }

        // 3. Bucket albums (grouping both photos and videos by bucketName / bucketId)
        for ((bucketId, bucketItems) in byBucket) {
            if (bucketItems.isNotEmpty()) {
                val first = bucketItems[0]
                result.add(
                    createAlbumItem(
                        id = bucketId,
                        name = first.bucketName.ifBlank { "Library" },
                        albumItems = bucketItems
                    )
                )
            }
        }

        return result
    }

    private fun createAlbumItem(
        id: String,
        name: String,
        albumItems: List<MediaItem>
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
            videoCount = videoCount
        )
    }
}
