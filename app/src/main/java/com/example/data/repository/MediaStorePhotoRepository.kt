package com.example.data.repository

import android.app.PendingIntent
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.format.DateUtils
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import com.example.R
import com.example.data.local.FavoriteMediaEntity
import com.example.data.local.FavoritePhotoDao
import com.example.data.local.HiddenMediaEntity
import com.example.domain.model.MediaItem
import com.example.domain.model.MediaType
import com.example.domain.model.PhotoPalette
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Repository responsible for real-time reactive MediaStore synchronization of both Images and Videos
 * via [callbackFlow] + [ContentObserver], pruning orphaned Room favorites, creating system deletion
 * requests on Android 11+, and decoding downsampled bitmaps + Palette swatches for the 3D PageCurlPager.
 */
class MediaStorePhotoRepository(
    private val context: Context,
    private val favoriteDao: FavoritePhotoDao
) {
    // Reuse the single app-wide Coil ImageLoader configured in GlassbookApplication
    private val sharedImageLoader: ImageLoader
        get() = context.imageLoader

    // Memory-bounded true LRU cache (max 36 MB or 1/7th VM heap) keyed by stableKey
    // Holds ~10–14 screen-sized RGB_565 viewer bitmaps for instant zero-latency page turns.
    private val bitmapCache: LruCache<String, Bitmap> = run {
        val maxKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 7L)
            .toInt()
            .coerceIn(12 * 1024, 36 * 1024)
        object : LruCache<String, Bitmap>(maxKb) {
            override fun sizeOf(key: String, value: Bitmap): Int {
                return (value.allocationByteCount / 1024).coerceAtLeast(1)
            }
        }
    }
    private val paletteCache = ConcurrentHashMap<String, PhotoPalette>()
    private val inFlightDecodes = ConcurrentHashMap<String, Deferred<Bitmap>>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(3)

    private val cachedShowcaseItems: List<MediaItem> by lazy { buildCuratedShowcasePhotos() }

    val favoriteKeysFlow: Flow<List<String>> = favoriteDao.observeFavoriteKeys()
    val hiddenKeysFlow: Flow<List<String>> = favoriteDao.observeHiddenKeys()

    /**
     * Real-time reactive Flow of device photos and videos built with [callbackFlow].
     *
     * - Registers a [ContentObserver] on both [MediaStore.Images.Media.EXTERNAL_CONTENT_URI]
     *   and [MediaStore.Video.Media.EXTERNAL_CONTENT_URI] with `notifyForDescendants = true`.
     * - Emits immediately on collection start, then re-queries on every debounced change (300 ms)
     *   so camera bursts, screen recordings, edits/renames, or bulk deletes coalesce into a single reload.
     * - Unregisters the observer cleanly in [awaitClose].
     * - Runs all MediaStore queries on [Dispatchers.IO] via [flowOn].
     */
    @OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeDevicePhotos(): Flow<List<MediaItem>> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(Unit)
            }
        }

        // Register ContentObserver for both Images and Videos with notifyForDescendants = true
        runCatching {
            context.contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
            context.contentResolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
        }

        // Emit once immediately on collection start
        trySend(Unit)

        awaitClose {
            runCatching {
                context.contentResolver.unregisterContentObserver(observer)
            }
        }
    }
        .conflate()
        // Debounce change bursts (300 ms) while allowing the very first emission through immediately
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
        .mapLatest {
            loadDeviceMediaInternal()
        }
        .flowOn(Dispatchers.IO)

    /**
     * Queries both MediaStore Images and Videos and returns a single merged list sorted newest first.
     */
    suspend fun loadDevicePhotos(): List<MediaItem> = withContext(Dispatchers.IO) {
        loadDeviceMediaInternal()
    }

    private fun loadDeviceMediaInternal(): List<MediaItem> {
        // Reuse a single DateFormat + day-bucket map across the entire query pass
        val dateLabelCache = HashMap<Long, String>(64)
        val dateFormatter = SimpleDateFormat("MMMM d, yyyy", Locale.US)
        val images = queryMediaStoreImages(dateLabelCache, dateFormatter)
        val videos = queryMediaStoreVideos(dateLabelCache, dateFormatter)
        if (videos.isEmpty()) return images
        if (images.isEmpty()) return videos
        val merged = ArrayList<MediaItem>(images.size + videos.size)
        merged.addAll(images)
        merged.addAll(videos)
        merged.sortWith(
            compareByDescending<MediaItem> { it.dateTakenMillis }
                .thenByDescending { it.dateAddedMillis }
        )
        return merged
    }

    private fun queryMediaStoreImages(
        dateLabelCache: HashMap<Long, String>,
        dateFormatter: SimpleDateFormat
    ): List<MediaItem> {
        var items = ArrayList<MediaItem>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.RELATIVE_PATH
            } else {
                MediaStore.Images.Media.DATA
            }
        )

        val sortOrder = "${MediaStore.Images.Media.DATE_TAKEN} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                items = ArrayList(cursor.count.coerceAtLeast(0))
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateTakenCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
                val bucketNameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
                } else {
                    cursor.getColumnIndex(MediaStore.Images.Media.DATA)
                }

                val nowMillis = System.currentTimeMillis()
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(nameCol) ?: "IMG_$id.jpg"
                    val dateAddedMillis = cursor.getLong(dateAddedCol) * 1000L
                    val takenMillis = cursor.getLong(dateTakenCol).let { taken ->
                        if (taken > 0L) taken else dateAddedMillis
                    }.let { valid ->
                        if (valid > 0L) valid else nowMillis
                    }
                    val width = cursor.getInt(widthCol).coerceAtLeast(1080)
                    val height = cursor.getInt(heightCol).coerceAtLeast(1350)
                    val size = cursor.getLong(sizeCol).coerceAtLeast(512_000L)
                    val bucketId = cursor.getString(bucketIdCol) ?: "default_bucket"
                    val bucketName = cursor.getString(bucketNameCol) ?: "Camera"
                    val mimeType = cursor.getString(mimeCol) ?: "image/jpeg"
                    val relPath = if (pathCol >= 0) {
                        cursor.getString(pathCol) ?: "DCIM/Camera/"
                    } else {
                        "DCIM/Camera/"
                    }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    items.add(
                        MediaItem(
                            id = id,
                            uriString = contentUri.toString(),
                            type = MediaType.PHOTO,
                            title = title,
                            dateAddedMillis = if (dateAddedMillis > 0L) dateAddedMillis else takenMillis,
                            dateTakenMillis = takenMillis,
                            dateGroupLabel = formatDateGroupLabelCached(takenMillis, dateLabelCache, dateFormatter),
                            width = width,
                            height = height,
                            sizeBytes = size,
                            durationMs = 0L,
                            bucketId = bucketId,
                            bucketName = bucketName,
                            relativePath = relPath,
                            mimeType = mimeType,
                            isFavorite = false,
                            isSample = false
                        )
                    )
                }
            }
        }
        return items
    }

    private fun queryMediaStoreVideos(
        dateLabelCache: HashMap<Long, String>,
        dateFormatter: SimpleDateFormat
    ): List<MediaItem> {
        var items = ArrayList<MediaItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATE_TAKEN,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.RELATIVE_PATH
            } else {
                MediaStore.Video.Media.DATA
            }
        )

        val sortOrder = "${MediaStore.Video.Media.DATE_TAKEN} DESC, ${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                items = ArrayList(cursor.count.coerceAtLeast(0))
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val dateTakenCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_TAKEN)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
                val bucketNameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                }

                val nowMillis = System.currentTimeMillis()
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(nameCol) ?: "VID_$id.mp4"
                    val dateAddedMillis = cursor.getLong(dateAddedCol) * 1000L
                    val takenMillis = cursor.getLong(dateTakenCol).let { taken ->
                        if (taken > 0L) taken else dateAddedMillis
                    }.let { valid ->
                        if (valid > 0L) valid else nowMillis
                    }
                    val width = cursor.getInt(widthCol).coerceAtLeast(1920)
                    val height = cursor.getInt(heightCol).coerceAtLeast(1080)
                    val size = cursor.getLong(sizeCol).coerceAtLeast(2_048_000L)
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(1_000L)
                    val bucketId = cursor.getString(bucketIdCol) ?: "default_bucket"
                    val bucketName = cursor.getString(bucketNameCol) ?: "Camera"
                    val mimeType = cursor.getString(mimeCol) ?: "video/mp4"
                    val relPath = if (pathCol >= 0) {
                        cursor.getString(pathCol) ?: "DCIM/Camera/"
                    } else {
                        "DCIM/Camera/"
                    }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    items.add(
                        MediaItem(
                            id = id,
                            uriString = contentUri.toString(),
                            type = MediaType.VIDEO,
                            title = title,
                            dateAddedMillis = if (dateAddedMillis > 0L) dateAddedMillis else takenMillis,
                            dateTakenMillis = takenMillis,
                            dateGroupLabel = formatDateGroupLabelCached(takenMillis, dateLabelCache, dateFormatter),
                            width = width,
                            height = height,
                            sizeBytes = size,
                            durationMs = durationMs,
                            bucketId = bucketId,
                            bucketName = bucketName,
                            relativePath = relPath,
                            mimeType = mimeType,
                            isFavorite = false,
                            isSample = false
                        )
                    )
                }
            }
        }
        return items
    }

    /**
     * Removes any favorite entries whose positive MediaStore mediaId no longer exists
     * on the device (when full or partial MediaStore access is active).
     */
    suspend fun pruneOrphanedFavorites(validMediaKeys: Set<String>) = withContext(Dispatchers.IO) {
        val storedFavorites = favoriteDao.getAllFavorites()
        val orphanedKeys = storedFavorites
            .filter { entity -> entity.mediaId > 0L && !validMediaKeys.contains(entity.mediaKey) }
            .map { it.mediaKey }
        if (orphanedKeys.isNotEmpty()) {
            favoriteDao.removeFavoritesByKeys(orphanedKeys)
        }
    }

    /**
     * Built-in high-resolution curated GalleryGlass showcase items (both photos and videos)
     * so the user can test filters, sorting, video duration badges, album counts, and the
     * 3D book page-turn viewer immediately even on a fresh emulator with an empty MediaStore.
     */
    fun getCuratedShowcasePhotos(): List<MediaItem> = cachedShowcaseItems

    private fun buildCuratedShowcasePhotos(): List<MediaItem> {
        val todayBase = (System.currentTimeMillis() / DateUtils.DAY_IN_MILLIS) * DateUtils.DAY_IN_MILLIS + 12 * 3_600_000L
        val hourMs = 3_600_000L
        val dayMs = 86_400_000L

        val resAurora = R.drawable.img_sample_aurora_1794908639494
        val resArch = R.drawable.img_sample_architecture_1794908641119
        val resBotanical = R.drawable.img_sample_botanical_1794908641249
        val resCoastal = R.drawable.img_sample_coastal_1794908641575

        return listOf(
            MediaItem(
                id = -101L,
                uriString = drawableUri(resAurora),
                type = MediaType.PHOTO,
                title = "Jokulsarlon_Aurora_Twilight.RAW",
                dateAddedMillis = todayBase - 2 * hourMs,
                dateTakenMillis = todayBase - 2 * hourMs,
                dateGroupLabel = formatDateGroupLabel(todayBase - 2 * hourMs),
                width = 3840,
                height = 2160,
                sizeBytes = 6_840_200L,
                durationMs = 0L,
                bucketId = "showcase_nordic",
                bucketName = "Nordic Light",
                relativePath = "Pictures/GalleryGlass/Nordic Light/",
                mimeType = "image/jpeg",
                isSample = true,
                sampleDrawableRes = resAurora,
                defaultDominantColorArgb = 0xFF10B981.toInt()
            ),
            MediaItem(
                id = -102L,
                uriString = drawableUri(resArch),
                type = MediaType.VIDEO,
                title = "Solstice_Glass_Pavilion_4K.MP4",
                dateAddedMillis = todayBase - 5 * hourMs,
                dateTakenMillis = todayBase - 5 * hourMs,
                dateGroupLabel = formatDateGroupLabel(todayBase - 5 * hourMs),
                width = 3840,
                height = 2160,
                sizeBytes = 42_120_900L,
                durationMs = 48_000L,
                bucketId = "showcase_arch",
                bucketName = "Liquid Architecture",
                relativePath = "Movies/GalleryGlass/Architecture/",
                mimeType = "video/mp4",
                isSample = true,
                sampleDrawableRes = resArch,
                defaultDominantColorArgb = 0xFFF59E0B.toInt()
            ),
            MediaItem(
                id = -103L,
                uriString = drawableUri(resBotanical),
                type = MediaType.PHOTO,
                title = "Bioluminescent_Orchid_Dew.RAW",
                dateAddedMillis = todayBase - dayMs - 3 * hourMs,
                dateTakenMillis = todayBase - dayMs - 3 * hourMs,
                dateGroupLabel = formatDateGroupLabel(todayBase - dayMs - 3 * hourMs),
                width = 3200,
                height = 2400,
                sizeBytes = 4_610_400L,
                durationMs = 0L,
                bucketId = "showcase_flora",
                bucketName = "Macro Flora",
                relativePath = "Pictures/GalleryGlass/Macro Flora/",
                mimeType = "image/jpeg",
                isSample = true,
                sampleDrawableRes = resBotanical,
                defaultDominantColorArgb = 0xFF38BDF8.toInt()
            ),
            MediaItem(
                id = -104L,
                uriString = drawableUri(resCoastal),
                type = MediaType.VIDEO,
                title = "Big_Sur_Aerial_Waves.MOV",
                dateAddedMillis = todayBase - dayMs - 7 * hourMs,
                dateTakenMillis = todayBase - dayMs - 7 * hourMs,
                dateGroupLabel = formatDateGroupLabel(todayBase - dayMs - 7 * hourMs),
                width = 3840,
                height = 2160,
                sizeBytes = 68_310_000L,
                durationMs = 134_000L,
                bucketId = "showcase_coastal",
                bucketName = "Pacific Horizons",
                relativePath = "Movies/GalleryGlass/Pacific Horizons/",
                mimeType = "video/mp4",
                isSample = true,
                sampleDrawableRes = resCoastal,
                defaultDominantColorArgb = 0xFF06B6D4.toInt()
            ),
            MediaItem(
                id = -105L,
                uriString = drawableUri(resArch),
                type = MediaType.PHOTO,
                title = "Prism_Vault_Reflections.HEIC",
                dateAddedMillis = todayBase - 3 * dayMs - 2 * hourMs,
                dateTakenMillis = todayBase - 3 * dayMs - 2 * hourMs,
                dateGroupLabel = formatDateGroupLabel(todayBase - 3 * dayMs - 2 * hourMs),
                width = 2700,
                height = 3600,
                sizeBytes = 4_920_110L,
                durationMs = 0L,
                bucketId = "showcase_arch",
                bucketName = "Liquid Architecture",
                relativePath = "Pictures/GalleryGlass/Architecture/",
                mimeType = "image/jpeg",
                isSample = true,
                sampleDrawableRes = resArch,
                defaultDominantColorArgb = 0xFFD97706.toInt()
            ),
            MediaItem(
                id = -106L,
                uriString = drawableUri(resAurora),
                type = MediaType.VIDEO,
                title = "Subzero_Lagoon_Timelapse.MP4",
                dateAddedMillis = todayBase - 3 * dayMs - 6 * hourMs,
                dateTakenMillis = todayBase - 3 * dayMs - 6 * hourMs,
                dateGroupLabel = formatDateGroupLabel(todayBase - 3 * dayMs - 6 * hourMs),
                width = 3840,
                height = 2160,
                sizeBytes = 29_190_500L,
                durationMs = 27_000L,
                bucketId = "showcase_nordic",
                bucketName = "Nordic Light",
                relativePath = "Movies/GalleryGlass/Nordic Light/",
                mimeType = "video/mp4",
                isSample = true,
                sampleDrawableRes = resAurora,
                defaultDominantColorArgb = 0xFF8B5CF6.toInt()
            ),
            MediaItem(
                id = -107L,
                uriString = drawableUri(resBotanical),
                type = MediaType.PHOTO,
                title = "Crystalline_Petal_Refraction.DNG",
                dateAddedMillis = todayBase - 5 * dayMs,
                dateTakenMillis = todayBase - 5 * dayMs,
                dateGroupLabel = formatDateGroupLabel(todayBase - 5 * dayMs),
                width = 3200,
                height = 2400,
                sizeBytes = 4_480_000L,
                durationMs = 0L,
                bucketId = "showcase_flora",
                bucketName = "Macro Flora",
                relativePath = "Pictures/GalleryGlass/Macro Flora/",
                mimeType = "image/jpeg",
                isSample = true,
                sampleDrawableRes = resBotanical,
                defaultDominantColorArgb = 0xFF6366F1.toInt()
            ),
            MediaItem(
                id = -108L,
                uriString = drawableUri(resCoastal),
                type = MediaType.PHOTO,
                title = "Emerald_Tide_Aerial.RAW",
                dateAddedMillis = todayBase - 5 * dayMs - 4 * hourMs,
                dateTakenMillis = todayBase - 5 * dayMs - 4 * hourMs,
                dateGroupLabel = formatDateGroupLabel(todayBase - 5 * dayMs - 4 * hourMs),
                width = 2700,
                height = 3600,
                sizeBytes = 6_980_300L,
                durationMs = 0L,
                bucketId = "showcase_coastal",
                bucketName = "Pacific Horizons",
                relativePath = "Pictures/GalleryGlass/Pacific Horizons/",
                mimeType = "image/jpeg",
                isSample = true,
                sampleDrawableRes = resCoastal,
                defaultDominantColorArgb = 0xFF0EA5E9.toInt()
            )
        )
    }

    private fun drawableUri(resId: Int): String {
        return "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$resId"
    }

    suspend fun toggleFavorite(item: MediaItem) = withContext(Dispatchers.IO) {
        val key = item.stableKey
        val exists = favoriteDao.isFavorite(key)
        if (exists) {
            favoriteDao.removeFavorite(key)
        } else {
            favoriteDao.addFavorite(
                FavoriteMediaEntity(
                    mediaKey = key,
                    mediaId = item.id,
                    mediaType = item.type.name,
                    uriString = item.uriString
                )
            )
        }
    }

    /**
     * Creates a system confirmation [PendingIntent] via [MediaStore.createDeleteRequest] on
     * Android 11+ (API 30+) for both device photos and device videos so the OS handles deletion
     * and triggers our [ContentObserver] automatically.
     */
    fun createDeleteRequestPendingIntent(item: MediaItem): PendingIntent? {
        if (item.isSample) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return runCatching {
                MediaStore.createDeleteRequest(
                    context.contentResolver,
                    listOf(Uri.parse(item.uriString))
                )
            }.getOrNull()
        }
        return null
    }

    /**
     * Deletes a media item on Android 10 and below via ContentResolver, or hides built-in showcase
     * sample items in Room.
     */
    suspend fun deletePhotoLegacyOrSample(item: MediaItem) = withContext(Dispatchers.IO) {
        val key = item.stableKey
        if (item.isSample) {
            favoriteDao.hideMedia(HiddenMediaEntity(mediaKey = key))
            favoriteDao.removeFavorite(key)
        } else {
            runCatching {
                val deletedRows = context.contentResolver.delete(Uri.parse(item.uriString), null, null)
                if (deletedRows <= 0) {
                    favoriteDao.hideMedia(HiddenMediaEntity(mediaKey = key))
                }
            }.onFailure {
                favoriteDao.hideMedia(HiddenMediaEntity(mediaKey = key))
            }
        }
    }

    /**
     * Synchronous O(1) cache hit check for the viewer UI thread so already-decoded pages render
     * on the very first frame with zero coroutine dispatch latency.
     */
    fun getCachedPageBitmap(photo: MediaItem): Bitmap? {
        return bitmapCache.get(photo.stableKey)?.takeIf { !it.isRecycled }
    }

    /**
     * Loads a screen-sized downsampled software Bitmap for the 3D PageCurlPager
     * (supporting both photos and video frames via coil-video).
     *
     * Uses per-key in-flight deduplication and a bounded parallel IO dispatcher so foreground
     * page loads never stall behind background prefetches or CPU Palette quantization.
     */
    suspend fun getOrLoadPageBitmap(
        photo: MediaItem,
        maxDimensionPx: Int = 1280
    ): Bitmap {
        val cacheKey = photo.stableKey
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }

        // Deduplicate concurrent requests for the same key without blocking other keys
        inFlightDecodes[cacheKey]?.let { existing ->
            return existing.await()
        }

        val deferred = CompletableDeferred<Bitmap>()
        val racer = inFlightDecodes.putIfAbsent(cacheKey, deferred)
        if (racer != null) {
            return racer.await()
        }

        return try {
            val loadedBitmap = withContext(decodeDispatcher) {
                bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }
                    ?: decodeSoftwareBitmap(photo, maxDimensionPx)
                    ?: createFallbackArtworkBitmap(photo)
            }
            bitmapCache.put(cacheKey, loadedBitmap)
            deferred.complete(loadedBitmap)
            loadedBitmap
        } catch (t: Throwable) {
            deferred.completeExceptionally(t)
            throw t
        } finally {
            inFlightDecodes.remove(cacheKey, deferred)
        }
    }

    /**
     * Fast palette extraction: reuses an already cached full-res bitmap if present, otherwise
     * decodes a tiny 160px thumbnail without polluting the full-res viewer [bitmapCache].
     */
    suspend fun getOrExtractPalette(photo: MediaItem): PhotoPalette = withContext(Dispatchers.Default) {
        val cacheKey = photo.stableKey
        paletteCache[cacheKey]?.let { return@withContext it }

        val existingBmp = bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }
        val palette = if (existingBmp != null) {
            extractPaletteFromBitmap(existingBmp, photo.defaultDominantColorArgb)
        } else {
            val tinyBmp = withContext(decodeDispatcher) {
                decodeSoftwareBitmap(photo, maxDimensionPx = 160)
            }
            if (tinyBmp != null) {
                extractPaletteFromBitmap(tinyBmp, photo.defaultDominantColorArgb)
            } else {
                fallbackPalette(photo.defaultDominantColorArgb)
            }
        }
        paletteCache[cacheKey] = palette
        palette
    }

    private suspend fun decodeSoftwareBitmap(
        photo: MediaItem,
        maxDimensionPx: Int
    ): Bitmap? {
        return runCatching {
            if (photo.sampleDrawableRes != null) {
                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeResource(context.resources, photo.sampleDrawableRes, options)
                val sampleSize = calculateInSampleSize(
                    options.outWidth,
                    options.outHeight,
                    maxDimensionPx,
                    maxDimensionPx
                )
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeResource(context.resources, photo.sampleDrawableRes, decodeOptions)
            } else {
                val request = ImageRequest.Builder(context)
                    .data(Uri.parse(photo.uriString))
                    .size(maxDimensionPx, maxDimensionPx)
                    .scale(Scale.FIT)
                    .allowHardware(false)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .apply {
                        if (photo.isVideo) {
                            decoderFactory(VideoFrameDecoder.Factory())
                        }
                    }
                    .build()
                val result = sharedImageLoader.execute(request)
                if (result is SuccessResult) {
                    (result.drawable as? BitmapDrawable)?.bitmap?.takeIf { !it.isRecycled }
                        ?: result.drawable.toBitmap()
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun fallbackPalette(fallbackArgb: Int): PhotoPalette {
        val base = androidx.compose.ui.graphics.Color(fallbackArgb)
        return PhotoPalette(
            dominant = base,
            vibrant = base,
            muted = base.copy(alpha = 0.7f),
            darkVibrant = base,
            lightVibrant = base
        )
    }

    private fun extractPaletteFromBitmap(bitmap: Bitmap, fallbackArgb: Int): PhotoPalette {
        return runCatching {
            val p = Palette.from(bitmap).maximumColorCount(16).generate()
            val dom = p.getDominantColor(fallbackArgb)
            val vib = p.getVibrantColor(dom)
            val mut = p.getMutedColor(dom)
            val darkVib = p.getDarkVibrantColor(dom)
            val lightVib = p.getLightVibrantColor(vib)

            PhotoPalette(
                dominant = androidx.compose.ui.graphics.Color(dom),
                vibrant = androidx.compose.ui.graphics.Color(vib),
                muted = androidx.compose.ui.graphics.Color(mut),
                darkVibrant = androidx.compose.ui.graphics.Color(darkVib),
                lightVibrant = androidx.compose.ui.graphics.Color(lightVib)
            )
        }.getOrElse {
            val base = androidx.compose.ui.graphics.Color(fallbackArgb)
            PhotoPalette(
                dominant = base,
                vibrant = base,
                muted = base.copy(alpha = 0.7f),
                darkVibrant = base,
                lightVibrant = base
            )
        }
    }

    private fun calculateInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (rawHeight > reqHeight || rawWidth > reqWidth) {
            val halfHeight = rawHeight / 2
            val halfWidth = rawWidth / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun createFallbackArtworkBitmap(photo: MediaItem): Bitmap {
        val w = 900
        val h = 1200
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(0xFF0F172A.toInt(), photo.defaultDominantColorArgb, 0xFF311042.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        orbPaint.shader = RadialGradient(
            w * 0.65f, h * 0.35f, w * 0.45f,
            intArrayOf(0xAA38BDF8.toInt(), 0x0038BDF8),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(w * 0.65f, h * 0.35f, w * 0.45f, orbPaint)
        return bmp
    }

    private fun formatDateGroupLabelCached(
        timestampMillis: Long,
        cache: HashMap<Long, String>,
        formatter: SimpleDateFormat
    ): String {
        val dayBucket = timestampMillis / DateUtils.DAY_IN_MILLIS
        return cache.getOrPut(dayBucket) {
            when {
                DateUtils.isToday(timestampMillis) -> "Today"
                DateUtils.isToday(timestampMillis + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
                else -> formatter.format(Date(timestampMillis))
            }
        }
    }

    private fun formatDateGroupLabel(timestampMillis: Long): String {
        return when {
            DateUtils.isToday(timestampMillis) -> "Today"
            DateUtils.isToday(timestampMillis + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
            else -> SimpleDateFormat("MMMM d, yyyy", Locale.US).format(Date(timestampMillis))
        }
    }
}
