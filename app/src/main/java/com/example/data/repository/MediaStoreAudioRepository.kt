package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.example.domain.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest

/**
 * Offline-only MediaStore Audio repository.
 *
 * Queries `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI` on [Dispatchers.IO] and observes live
 * changes via a debounced [ContentObserver] so newly added offline songs appear automatically.
 */
class MediaStoreAudioRepository(
    private val context: Context
) {
    private val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

    @OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeDeviceAudioTracks(): Flow<List<AudioTrack>> = callbackFlow {
        trySend(Unit)

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(Unit)
            }
        }

        runCatching {
            context.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
        }

        awaitClose {
            runCatching {
                context.contentResolver.unregisterContentObserver(observer)
            }
        }
    }
        .conflate()
        .let { triggerFlow ->
            var isFirstEmission = true
            triggerFlow.debounce {
                if (isFirstEmission) {
                    isFirstEmission = false
                    0L
                } else {
                    300L
                }
            }
        }
        .mapLatest { queryDeviceAudioTracks() }
        .flowOn(Dispatchers.IO)

    fun queryDeviceAudioTracks(): List<AudioTrack> {
        var tracks = ArrayList<AudioTrack>()
        val contentResolver = context.contentResolver

        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            }
        }.toTypedArray()

        // Include music files (or audio clips >= 5s) while filtering out short UI/notification sounds
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 5000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        runCatching {
            contentResolver.query(
                collectionUri,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                tracks = ArrayList(cursor.count.coerceAtLeast(0))
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val durationMs = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                    if (durationMs < 1_000L) continue

                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                    val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol).orEmpty() else ""
                    val cleanTitle = rawTitle.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.').ifBlank { "Track $id" }

                    val artist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty() else ""
                    val album = if (albumCol >= 0) cursor.getString(albumCol).orEmpty() else ""
                    val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else -1L
                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val dateAdded = if (dateAddedCol >= 0) cursor.getLong(dateAddedCol) else 0L
                    val mimeType = if (mimeCol >= 0) {
                        cursor.getString(mimeCol) ?: "audio/mpeg"
                    } else {
                        "audio/mpeg"
                    }

                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""
                    val bucketName = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty() else ""
                    val folderName = bucketName.ifBlank {
                        relPath.trim('/').substringAfterLast('/').ifBlank { "Music" }
                    }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val artUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                    } else {
                        ""
                    }

                    tracks.add(
                        AudioTrack(
                            id = id,
                            uriString = contentUri.toString(),
                            title = cleanTitle,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            albumArtUri = artUri,
                            durationMs = durationMs,
                            sizeBytes = sizeBytes,
                            dateAddedSeconds = dateAdded,
                            folderName = folderName,
                            mimeType = mimeType
                        )
                    )
                }
            }
        }

        return tracks
    }
}
