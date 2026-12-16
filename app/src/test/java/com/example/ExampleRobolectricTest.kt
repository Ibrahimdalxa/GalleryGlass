package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.MediaFilter
import com.example.domain.model.MediaItem
import com.example.domain.model.MediaSortOption
import com.example.domain.model.MediaType
import com.example.domain.usecase.BuildAlbumsUseCase
import com.example.domain.usecase.GroupPhotosByDateUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app_name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("GalleryGlass", appName)
    }

    @Test
    fun `filterAndSort filters photos and videos and sorts accurately`() {
        val useCase = GroupPhotosByDateUseCase()
        val items = listOf(
            MediaItem(
                id = 1L,
                uriString = "content://media/external/images/media/1",
                type = MediaType.PHOTO,
                title = "Bravo.jpg",
                dateTakenMillis = 1000L,
                dateGroupLabel = "Today",
                width = 1000,
                height = 1000,
                sizeBytes = 2000L,
                bucketId = "b1",
                bucketName = "Camera",
                relativePath = "DCIM/Camera/",
                mimeType = "image/jpeg"
            ),
            MediaItem(
                id = 2L,
                uriString = "content://media/external/video/media/2",
                type = MediaType.VIDEO,
                title = "Alpha.mp4",
                dateTakenMillis = 3000L,
                dateGroupLabel = "Today",
                width = 1920,
                height = 1080,
                sizeBytes = 9000L,
                durationMs = 65_000L,
                bucketId = "b1",
                bucketName = "Camera",
                relativePath = "DCIM/Camera/",
                mimeType = "video/mp4"
            ),
            MediaItem(
                id = 3L,
                uriString = "content://media/external/images/media/3",
                type = MediaType.PHOTO,
                title = "Charlie.jpg",
                dateTakenMillis = 2000L,
                dateGroupLabel = "Yesterday",
                width = 1000,
                height = 1000,
                sizeBytes = 5000L,
                bucketId = "b1",
                bucketName = "Camera",
                relativePath = "DCIM/Camera/",
                mimeType = "image/jpeg"
            )
        )

        val videosOnly = useCase.filterAndSort(items, MediaFilter.VIDEOS, MediaSortOption.NEWEST_FIRST)
        assertEquals(1, videosOnly.size)
        assertEquals("VIDEO_2", videosOnly.first().stableKey)
        assertEquals("01:05", videosOnly.first().formattedDuration)

        val photosOldestFirst = useCase.filterAndSort(items, MediaFilter.PHOTOS, MediaSortOption.OLDEST_FIRST)
        assertEquals(listOf(1L, 3L), photosOldestFirst.map { it.id })

        val largestFirst = useCase.filterAndSort(items, MediaFilter.ALL, MediaSortOption.LARGEST_FIRST)
        assertEquals(listOf(2L, 3L, 1L), largestFirst.map { it.id })

        val nameAZ = useCase.filterAndSort(items, MediaFilter.ALL, MediaSortOption.NAME_A_Z)
        assertEquals(listOf("Alpha.mp4", "Bravo.jpg", "Charlie.jpg"), nameAZ.map { it.title })

        val buildAlbums = BuildAlbumsUseCase()
        val albums = buildAlbums(items)
        val cameraAlbum = albums.first { it.id == "b1" }
        assertEquals(2, cameraAlbum.photoCount)
        assertEquals(1, cameraAlbum.videoCount)
        assertTrue(cameraAlbum.countSummary.contains("2 photos, 1 video"))
    }
}
