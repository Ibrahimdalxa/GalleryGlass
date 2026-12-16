package com.example

import com.example.domain.model.AudioTrack
import com.example.domain.model.MusicBrowseTab
import com.example.domain.model.MusicSortOption
import com.example.domain.model.formatAudioDuration
import com.example.ui.components.VideoAspectRatioMode
import com.example.ui.components.computeVideoTransformScale
import com.example.ui.viewmodel.MusicViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Local unit tests for video player aspect ratio transforms and offline music library logic.
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun computeVideoTransformScale_handlesAllAspectRatioModes() {
        // Portrait 1080x2400 screen playing a 16:9 (1920x1080) landscape video
        val (fitX, fitY) = computeVideoTransformScale(1080, 2400, 1920, 1080, VideoAspectRatioMode.FIT)
        assertEquals(1f, fitX, 0.001f)
        assertEquals((1080f / 2400f) / (16f / 9f), fitY, 0.001f)

        val (fillX, fillY) = computeVideoTransformScale(1080, 2400, 1920, 1080, VideoAspectRatioMode.FILL)
        assertEquals((16f / 9f) / (1080f / 2400f), fillX, 0.001f)
        assertEquals(1f, fillY, 0.001f)

        val (stretchX, stretchY) = computeVideoTransformScale(1080, 2400, 1920, 1080, VideoAspectRatioMode.STRETCH)
        assertEquals(1f, stretchX, 0.001f)
        assertEquals(1f, stretchY, 0.001f)

        // Landscape 2400x1080 screen forcing 4:3
        val (fourThreeX, fourThreeY) = computeVideoTransformScale(2400, 1080, 1920, 1080, VideoAspectRatioMode.RATIO_4_3)
        assertEquals((4f / 3f) / (2400f / 1080f), fourThreeX, 0.001f)
        assertEquals(1f, fourThreeY, 0.001f)

        // Landscape 2400x1080 screen forcing 16:9
        val (sixteenNineX, sixteenNineY) = computeVideoTransformScale(2400, 1080, 1080, 1920, VideoAspectRatioMode.RATIO_16_9)
        assertEquals((16f / 9f) / (2400f / 1080f), sixteenNineX, 0.001f)
        assertEquals(1f, sixteenNineY, 0.001f)
    }

    @Test
    fun formatAudioDuration_formatsMinutesAndHours() {
        assertEquals("00:00", formatAudioDuration(0L))
        assertEquals("00:45", formatAudioDuration(45_000L))
        assertEquals("03:05", formatAudioDuration(185_000L))
        assertEquals("1:02:09", formatAudioDuration(3_729_000L))
    }

    @Test
    fun musicSortAndGrouping_ordersAndGroupsTracksCorrectly() {
        val sampleTracks = listOf(
            AudioTrack(
                id = 1L,
                uriString = "content://media/external/audio/media/1",
                title = "Zephyr",
                artist = "Beta Band",
                album = "Skies",
                albumId = 10L,
                albumArtUri = "",
                durationMs = 180_000L,
                dateAddedSeconds = 100L,
                sizeBytes = 3_000_000L,
                folderName = "Downloads",
                mimeType = "audio/mpeg"
            ),
            AudioTrack(
                id = 2L,
                uriString = "content://media/external/audio/media/2",
                title = "Aurora",
                artist = "Alpha Artist",
                album = "Dawn",
                albumId = 20L,
                albumArtUri = "",
                durationMs = 310_000L,
                dateAddedSeconds = 300L,
                sizeBytes = 6_000_000L,
                folderName = "Music",
                mimeType = "audio/flac"
            ),
            AudioTrack(
                id = 3L,
                uriString = "content://media/external/audio/media/3",
                title = "Horizon",
                artist = "Alpha Artist",
                album = "Dawn",
                albumId = 20L,
                albumArtUri = "",
                durationMs = 240_000L,
                dateAddedSeconds = 200L,
                sizeBytes = 4_500_000L,
                folderName = "Music",
                mimeType = "audio/mpeg"
            )
        )

        assertEquals(
            listOf("Aurora", "Horizon", "Zephyr"),
            MusicViewModel.sortTracks(sampleTracks, MusicSortOption.TITLE_A_Z).map { it.title }
        )
        assertEquals(
            listOf(2L, 3L, 1L),
            MusicViewModel.sortTracks(sampleTracks, MusicSortOption.RECENTLY_ADDED).map { it.id }
        )
        assertEquals(
            listOf(2L, 3L, 1L),
            MusicViewModel.sortTracks(sampleTracks, MusicSortOption.LONGEST).map { it.id }
        )
        assertEquals(
            listOf("Aurora", "Horizon", "Zephyr"),
            MusicViewModel.sortTracks(sampleTracks, MusicSortOption.ARTIST).map { it.title }
        )

        val albums = MusicViewModel.buildGroups(sampleTracks, MusicBrowseTab.ALBUMS)
        assertEquals(2, albums.size)
        assertEquals("Dawn", albums[0].name)
        assertEquals(2, albums[0].tracks.size)

        val folders = MusicViewModel.buildGroups(sampleTracks, MusicBrowseTab.FOLDERS)
        assertEquals(listOf("Downloads", "Music"), folders.map { it.name })
    }
}
