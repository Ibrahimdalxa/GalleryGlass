package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.exifinterface.media.ExifInterface
import com.example.data.local.VaultDao
import com.example.data.local.VaultItemEntity
import com.example.domain.model.ExifMetadata
import com.example.domain.model.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.IvParameterSpec

data class DuplicateGroup(
    val hashKey: String,
    val fileSizeBytes: Long,
    val items: List<MediaItem>
) {
    val reclaimableBytes: Long
        get() = fileSizeBytes * (items.size - 1).coerceAtLeast(0)
}

data class CleanupScanResult(
    val duplicateGroups: List<DuplicateGroup>,
    val largeVideos: List<MediaItem>
) {
    val totalReclaimableDuplicateBytes: Long
        get() = duplicateGroups.sumOf { it.reclaimableBytes }
}

data class VaultPreviewResult(
    val file: File? = null,
    val errorMessage: String? = null
)

/**
 * Handles power-user utilities on [Dispatchers.IO]:
 * - Real EXIF metadata parsing via [ExifInterface] (no `ACCESS_MEDIA_LOCATION` required).
 * - App-private encrypted Locked Vault storage (`filesDir/vault`) using AndroidKeyStore AES-CBC.
 * - Duplicate SHA-256 scanning (size match first) and large video discovery.
 * - Non-destructive image editing export (`_edited.jpg`) & [MediaExtractor]/[MediaMuxer] video trim.
 */
class MediaUtilitiesRepository(
    private val context: Context,
    private val vaultDao: VaultDao
) {
    private val _vaultError = MutableStateFlow<String?>(null)
    val vaultError: StateFlow<String?> = _vaultError.asStateFlow()

    private val vaultDir: File by lazy {
        File(context.filesDir, "vault").apply {
            runCatching {
                if (!exists()) mkdirs()
                val nomedia = File(this, ".nomedia")
                if (!nomedia.exists()) nomedia.createNewFile()
            }.onFailure { err ->
                _vaultError.value = "Could not initialize Vault storage: ${err.localizedMessage ?: err::class.java.simpleName}"
            }
        }
    }

    private val vaultTempDir: File by lazy {
        File(context.cacheDir, "vault_preview").apply {
            runCatching {
                if (!exists()) mkdirs()
            }.onFailure { err ->
                _vaultError.value = "Could not initialize Vault preview cache: ${err.localizedMessage ?: err::class.java.simpleName}"
            }
        }
    }

    val vaultItemsFlow: Flow<List<VaultItemEntity>> = vaultDao.observeVaultItems()
        .catch { err ->
            if (err is CancellationException) throw err
            _vaultError.value = "Could not load Vault items: ${err.localizedMessage ?: err::class.java.simpleName}"
            emit(emptyList())
        }

    fun clearVaultError() {
        _vaultError.value = null
    }

    suspend fun parseExifMetadata(item: MediaItem): ExifMetadata = withContext(Dispatchers.IO) {
        if (item.isSample || item.isVideo) return@withContext ExifMetadata()
        runCatching {
            val uri = Uri.parse(item.uriString)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()?.takeIf { it.isNotEmpty() }
                val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()?.takeIf { it.isNotEmpty() }
                val makeModel = when {
                    make != null && model != null -> {
                        if (model.startsWith(make, ignoreCase = true)) model else "$make $model"
                    }
                    model != null -> model
                    make != null -> make
                    else -> null
                }

                val focalLength = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                    .takeIf { it > 0.0 }
                    ?.let { String.format(Locale.US, "%.1f mm", it) }

                val aperture = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, -1.0)
                    .takeIf { it > 0.0 }
                    ?.let { String.format(Locale.US, "f/%.1f", it) }

                val exposureSeconds = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, -1.0)
                    .takeIf { it > 0.0 }
                val shutterSpeed = exposureSeconds?.let { exp ->
                    if (exp >= 1.0) {
                        String.format(Locale.US, "%.1fs", exp)
                    } else {
                        val denom = Math.round(1.0 / exp).coerceAtLeast(1L)
                        "1/${denom}s"
                    }
                }

                val iso = exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, -1)
                    .takeIf { it > 0 }
                    ?.let { "ISO $it" }

                val flashAttr = exif.getAttributeInt(ExifInterface.TAG_FLASH, -1)
                val flashStatus = if (flashAttr >= 0) {
                    if ((flashAttr and 1) != 0) "Fired" else "Did not fire"
                } else {
                    null
                }

                val latLong = exif.latLong
                val lat = latLong?.getOrNull(0)
                val lng = latLong?.getOrNull(1)

                ExifMetadata(
                    cameraMakeModel = makeModel,
                    focalLength = focalLength,
                    aperture = aperture,
                    shutterSpeed = shutterSpeed,
                    iso = iso,
                    flashStatus = flashStatus,
                    latitude = lat,
                    longitude = lng
                )
            } ?: ExifMetadata()
        }.getOrDefault(ExifMetadata())
    }

    /**
     * Copies a media item into app-private `filesDir/vault` (AES-CBC encrypted with AndroidKeyStore
     * when available, falling back to private internal bytes) and records it in Room `vault_items`.
     * Returns the saved [VaultItemEntity] only after verifying the file was completely written.
     */
    suspend fun copyMediaToVault(item: MediaItem): VaultItemEntity? = withContext(Dispatchers.IO) {
        if (item.isSample) return@withContext null
        try {
            val vaultId = UUID.randomUUID().toString()
            val storedFileName = "$vaultId.vault"
            val destFile = File(vaultDir, storedFileName)
            val uri = Uri.parse(item.uriString)
            val resolver = context.contentResolver

            val keyResult = getOrCreateVaultKeyResult()
            val secretKey = keyResult.first
            val encrypted = secretKey != null
            if (secretKey == null && keyResult.second != null) {
                _vaultError.value = keyResult.second
            }
            val copySuccess = try {
                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { rawOut ->
                        if (secretKey != null) {
                            val cipher = Cipher.getInstance("AES/CBC/PKCS7Padding")
                            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                            val iv = cipher.iv
                            rawOut.write(iv.size)
                            rawOut.write(iv)
                            CipherOutputStream(rawOut, cipher).use { encOut ->
                                input.copyTo(encOut, bufferSize = 64 * 1024)
                            }
                        } else {
                            input.copyTo(rawOut, bufferSize = 64 * 1024)
                        }
                    }
                } ?: false
                destFile.exists() && destFile.length() > 0L
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                _vaultError.value = "Could not encrypt item for Vault: ${err.localizedMessage ?: err::class.java.simpleName}"
                false
            }

            if (!copySuccess) {
                runCatching { destFile.delete() }
                return@withContext null
            }

            val entity = VaultItemEntity(
                vaultId = vaultId,
                originalMediaId = item.id,
                mediaType = item.type.name,
                title = item.title,
                mimeType = item.mimeType,
                width = item.width,
                height = item.height,
                sizeBytes = item.sizeBytes,
                durationMs = item.durationMs,
                dateTakenMillis = item.dateTakenMillis,
                bucketName = item.bucketName,
                originalRelativePath = item.relativePath,
                storedFileName = storedFileName,
                isEncrypted = encrypted
            )
            vaultDao.insertVaultItem(entity)
            entity
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            _vaultError.value = "Vault save failed: ${err.localizedMessage ?: err::class.java.simpleName}"
            null
        }
    }

    /**
     * Decrypts a vaulted file into a temporary cache file for preview inside the locked Vault screen.
     */
    suspend fun prepareVaultPreviewFile(entity: VaultItemEntity): File? =
        prepareVaultPreviewResult(entity).file

    /**
     * Decrypts a vaulted file and surfaces any Keystore or I/O error message instead of failing silently.
     */
    suspend fun prepareVaultPreviewResult(entity: VaultItemEntity): VaultPreviewResult = withContext(Dispatchers.IO) {
        val source = File(vaultDir, entity.storedFileName)
        if (!source.exists()) {
            val msg = "Encrypted Vault file is missing for ${entity.title}."
            _vaultError.value = msg
            return@withContext VaultPreviewResult(errorMessage = msg)
        }
        val ext = entity.title.substringAfterLast('.', missingDelimiterValue = "").takeIf { it.isNotEmpty() }
        val targetName = if (ext != null) "${entity.vaultId}.$ext" else entity.vaultId
        val target = File(vaultTempDir, targetName)
        if (target.exists() && target.length() > 0L) {
            return@withContext VaultPreviewResult(file = target)
        }

        return@withContext try {
            FileInputStream(source).use { rawIn ->
                FileOutputStream(target).use { out ->
                    if (entity.isEncrypted) {
                        val (key, keyErr) = getOrCreateVaultKeyResult()
                        if (key == null) {
                            error(keyErr ?: "Vault encryption key is unavailable in AndroidKeyStore.")
                        }
                        val ivLen = rawIn.read()
                        if (ivLen <= 0 || ivLen > 32) error("Invalid encryption header (IV length).")
                        val iv = ByteArray(ivLen)
                        val readBytes = rawIn.read(iv)
                        if (readBytes != ivLen) error("Truncated encryption header.")
                        val cipher = Cipher.getInstance("AES/CBC/PKCS7Padding")
                        cipher.init(Cipher.DECRYPT_MODE, key, IvParameterSpec(iv))
                        CipherInputStream(rawIn, cipher).use { decIn ->
                            decIn.copyTo(out, bufferSize = 64 * 1024)
                        }
                    } else {
                        rawIn.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
            }
            if (target.exists() && target.length() > 0L) {
                VaultPreviewResult(file = target)
            } else {
                runCatching { target.delete() }
                val msg = "Decrypted preview file was empty for ${entity.title}."
                _vaultError.value = msg
                VaultPreviewResult(errorMessage = msg)
            }
        } catch (ce: CancellationException) {
            runCatching { target.delete() }
            throw ce
        } catch (err: Throwable) {
            runCatching { target.delete() }
            val msg = "Unable to decrypt ${entity.title}: ${err.localizedMessage ?: err::class.java.simpleName}"
            _vaultError.value = msg
            VaultPreviewResult(errorMessage = msg)
        }
    }

    fun clearVaultPreviewCache() {
        runCatching {
            vaultTempDir.listFiles()?.forEach { it.delete() }
        }
    }

    /**
     * Restores a vaulted item back into the public MediaStore gallery and removes it from Vault.
     */
    suspend fun restoreVaultItemToGallery(entity: VaultItemEntity): Boolean = withContext(Dispatchers.IO) {
        val tempFile = prepareVaultPreviewFile(entity) ?: return@withContext false
        val isVideo = entity.mediaType == "VIDEO"
        val collection = if (isVideo) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
        }
        val relPath = entity.originalRelativePath.takeIf { it.endsWith("/") } ?: if (isVideo) {
            "${Environment.DIRECTORY_MOVIES}/GalleryGlass/"
        } else {
            "${Environment.DIRECTORY_PICTURES}/GalleryGlass/"
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, entity.title)
            put(MediaStore.MediaColumns.MIME_TYPE, entity.mimeType.ifBlank { if (isVideo) "video/mp4" else "image/jpeg" })
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val destUri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return@withContext false
        val writeOk = runCatching {
            FileInputStream(tempFile).use { input ->
                resolver.openOutputStream(destUri)?.use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                } ?: error("Output stream unavailable")
            }
            true
        }.getOrDefault(false)

        if (!writeOk) {
            runCatching { resolver.delete(destUri, null, null) }
            return@withContext false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val publish = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            runCatching { resolver.update(destUri, publish, null, null) }
        }
        deleteVaultItemInternal(entity)
        true
    }

    suspend fun deleteVaultItemPermanently(entity: VaultItemEntity) = withContext(Dispatchers.IO) {
        try {
            deleteVaultItemInternal(entity)
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            _vaultError.value = "Could not delete Vault item: ${err.localizedMessage ?: err::class.java.simpleName}"
        }
    }

    private suspend fun deleteVaultItemInternal(entity: VaultItemEntity) {
        runCatching { File(vaultDir, entity.storedFileName).delete() }
        val ext = entity.title.substringAfterLast('.', missingDelimiterValue = "")
        val previewName = if (ext.isNotEmpty()) "${entity.vaultId}.$ext" else entity.vaultId
        runCatching { File(vaultTempDir, previewName).delete() }
        vaultDao.deleteVaultItem(entity.vaultId)
    }

    private fun getOrCreateVaultKeyResult(): Pair<SecretKey?, String?> {
        return try {
            val alias = "galleryglass_vault_aes_key"
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = keyStore.getKey(alias, null) as? SecretKey
            if (existing != null) return Pair(existing, null)
            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_CBC)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_PKCS7)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            Pair(keyGen.generateKey(), null)
        } catch (err: Throwable) {
            val message = "AndroidKeyStore error: ${err.localizedMessage ?: err::class.java.simpleName}"
            Pair(null, message)
        }
    }

    /**
     * Scans device media on [Dispatchers.IO]:
     * 1. Exact duplicate grouping: groups candidates by identical [MediaItem.sizeBytes] (> 0) first,
     *    then computes SHA-256 digests only for same-size candidates.
     * 2. Lists large videos sorted largest-first.
     */
    suspend fun scanCleanupCandidates(allItems: List<MediaItem>): CleanupScanResult = withContext(Dispatchers.IO) {
        val realItems = allItems.filterNot { it.isSample }
        val bySize = realItems
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .filter { it.value.size > 1 }

        val duplicateGroups = ArrayList<DuplicateGroup>()
        val resolver = context.contentResolver
        val buffer = ByteArray(64 * 1024)

        for ((sizeBytes, candidates) in bySize) {
            currentCoroutineContext().ensureActive()
            val byHash = HashMap<String, ArrayList<MediaItem>>()
            for (item in candidates) {
                currentCoroutineContext().ensureActive()
                val hash = computeSha256(resolver, Uri.parse(item.uriString), buffer) ?: continue
                byHash.getOrPut(hash) { ArrayList() }.add(item)
            }
            for ((hash, dupes) in byHash) {
                if (dupes.size > 1) {
                    val sorted = dupes.sortedByDescending { it.dateTakenMillis }
                    duplicateGroups.add(
                        DuplicateGroup(
                            hashKey = hash,
                            fileSizeBytes = sizeBytes,
                            items = sorted
                        )
                    )
                }
            }
        }

        duplicateGroups.sortByDescending { it.reclaimableBytes }
        val largeVideos = realItems
            .filter { it.isVideo && it.sizeBytes > 0L }
            .sortedByDescending { it.sizeBytes }
            .take(50)

        CleanupScanResult(
            duplicateGroups = duplicateGroups,
            largeVideos = largeVideos
        )
    }

    private fun computeSha256(
        resolver: android.content.ContentResolver,
        uri: Uri,
        buffer: ByteArray
    ): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            resolver.openInputStream(uri)?.use { input ->
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            } ?: return@runCatching null
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    /**
     * Applies rotation, flips, normalized crop rect, and [ColorMatrix] adjustments to [item]
     * and saves strictly as a NEW JPEG copy (`_edited.jpg`) via MediaStore `IS_PENDING`.
     */
    suspend fun saveEditedImageCopy(
        item: MediaItem,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        flipVertical: Boolean,
        cropRectNormalized: RectF,
        colorMatrixValues: FloatArray
    ): Uri? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val maxEditEdgePx = 2048
        val sourceBitmap = runCatching {
            if (item.sampleDrawableRes != null) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, item.sampleDrawableRes, bounds)
                val sampleSize = calculatePowerOfTwoSampleSize(bounds.outWidth, bounds.outHeight, maxEditEdgePx)
                val decodeOpts = BitmapFactory.Options().apply {
                    inJustDecodeBounds = false
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeResource(context.resources, item.sampleDrawableRes, decodeOpts)
            } else {
                val uri = Uri.parse(item.uriString)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val sampleSize = calculatePowerOfTwoSampleSize(bounds.outWidth, bounds.outHeight, maxEditEdgePx)
                val decodeOpts = BitmapFactory.Options().apply {
                    inJustDecodeBounds = false
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            }
        }.getOrNull() ?: return@withContext null

        val orientationAdjusted = if (!item.isSample) {
            val exifRotation = runCatching {
                resolver.openInputStream(Uri.parse(item.uriString))?.use { s ->
                    when (ExifInterface(s).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            }.getOrDefault(0f)
            if (exifRotation != 0f) {
                val m = Matrix().apply { postRotate(exifRotation) }
                Bitmap.createBitmap(sourceBitmap, 0, 0, sourceBitmap.width, sourceBitmap.height, m, true).also {
                    if (it !== sourceBitmap) sourceBitmap.recycle()
                }
            } else {
                sourceBitmap
            }
        } else {
            sourceBitmap
        }

        val transformMatrix = Matrix().apply {
            val sx = if (flipHorizontal) -1f else 1f
            val sy = if (flipVertical) -1f else 1f
            postScale(sx, sy)
            postRotate(rotationDegrees.toFloat())
        }
        val transformed = Bitmap.createBitmap(
            orientationAdjusted,
            0,
            0,
            orientationAdjusted.width,
            orientationAdjusted.height,
            transformMatrix,
            true
        )
        if (transformed !== orientationAdjusted) orientationAdjusted.recycle()

        val left = (cropRectNormalized.left.coerceIn(0f, 0.95f) * transformed.width).toInt()
        val top = (cropRectNormalized.top.coerceIn(0f, 0.95f) * transformed.height).toInt()
        val right = (cropRectNormalized.right.coerceIn(0.05f, 1f) * transformed.width).toInt().coerceAtLeast(left + 1)
        val bottom = (cropRectNormalized.bottom.coerceIn(0.05f, 1f) * transformed.height).toInt().coerceAtLeast(top + 1)
        val cropped = Bitmap.createBitmap(
            transformed,
            left.coerceIn(0, transformed.width - 1),
            top.coerceIn(0, transformed.height - 1),
            (right - left).coerceIn(1, transformed.width - left.coerceIn(0, transformed.width - 1)),
            (bottom - top).coerceIn(1, transformed.height - top.coerceIn(0, transformed.height - 1))
        )
        if (cropped !== transformed) transformed.recycle()

        val outputBitmap = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(colorMatrixValues))
        }
        canvas.drawBitmap(cropped, 0f, 0f, paint)
        cropped.recycle()

        val baseName = item.title.substringBeforeLast('.').ifBlank { "IMG_${item.id}" }
        val newName = "${baseName}_edited_${System.currentTimeMillis() % 10000}.jpg"
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val relPath = item.relativePath.takeIf { it.startsWith("Pictures/") || it.startsWith("DCIM/") }
            ?: "${Environment.DIRECTORY_PICTURES}/GalleryGlass/"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, newName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, relPath)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val destUri = runCatching { resolver.insert(collection, values) }.getOrNull()
        if (destUri == null) {
            outputBitmap.recycle()
            return@withContext null
        }

        val saved = runCatching {
            resolver.openOutputStream(destUri)?.use { out ->
                outputBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            } ?: error("Output stream unavailable")
            true
        }.getOrDefault(false)
        outputBitmap.recycle()

        if (!saved) {
            runCatching { resolver.delete(destUri, null, null) }
            return@withContext null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val publish = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            runCatching { resolver.update(destUri, publish, null, null) }
        }
        destUri
    }

    /**
     * Non-destructively trims a video between [startMs] and [endMs] using Android's native
     * [MediaExtractor] and [MediaMuxer] on [Dispatchers.IO] (zero FFmpeg binary bloat).
     * Saves strictly as a new `_trimmed.mp4` copy via MediaStore `IS_PENDING`.
     */
    suspend fun trimVideoCopy(
        item: MediaItem,
        startMs: Long,
        endMs: Long,
        onProgress: (Float) -> Unit
    ): Uri? = withContext(Dispatchers.IO) {
        if (item.isSample || endMs <= startMs) return@withContext null
        val resolver = context.contentResolver
        val tempOut = File(context.cacheDir, "trim_${UUID.randomUUID()}.mp4")
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            extractor.setDataSource(context, Uri.parse(item.uriString), null)
            val trackCount = extractor.trackCount
            if (trackCount <= 0) return@withContext null

            muxer = MediaMuxer(tempOut.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val indexMap = HashMap<Int, Int>(trackCount)
            var maxBufferSize = 1024 * 1024
            var rotationDegrees = 0

            var sourceVideoTrackIndex = -1
            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val dstIndex = muxer.addTrack(format)
                    indexMap[i] = dstIndex
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        val size = format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                        if (size > maxBufferSize) maxBufferSize = size
                    }
                    if (mime.startsWith("video/")) {
                        if (sourceVideoTrackIndex == -1) sourceVideoTrackIndex = i
                        if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                            rotationDegrees = format.getInteger(MediaFormat.KEY_ROTATION)
                        }
                    }
                }
            }

            if (indexMap.isEmpty()) return@withContext null
            if (rotationDegrees != 0) {
                runCatching { muxer.setOrientationHint(rotationDegrees) }
            }

            val startUs = startMs * 1000L
            val endUs = endMs * 1000L

            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val buffer = ByteBuffer.allocate(maxBufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            muxer.start()
            muxerStarted = true

            var clipOriginUs = -1L
            var lastReported = 0f
            while (true) {
                currentCoroutineContext().ensureActive()
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs) break

                val trackIndex = extractor.sampleTrackIndex
                val dstTrack = indexMap[trackIndex]
                @Suppress("DEPRECATION")
                val sampleFlags = extractor.sampleFlags
                val isSyncFrame = (sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0

                // Anchor the output timeline to the first valid video sync frame at or before startUs
                // so no leading frames are dropped between keyframes and audio stays aligned.
                if (clipOriginUs < 0L) {
                    if (sourceVideoTrackIndex >= 0) {
                        if (trackIndex == sourceVideoTrackIndex && isSyncFrame) {
                            clipOriginUs = sampleTimeUs
                        } else {
                            extractor.advance()
                            continue
                        }
                    } else {
                        clipOriginUs = sampleTimeUs
                    }
                }

                if (dstTrack != null && sampleTimeUs >= clipOriginUs) {
                    bufferInfo.presentationTimeUs = sampleTimeUs - clipOriginUs
                    bufferInfo.flags = sampleFlags
                    muxer.writeSampleData(dstTrack, buffer, bufferInfo)

                    val effectiveRangeUs = (endUs - clipOriginUs).coerceAtLeast(1L)
                    val p = ((sampleTimeUs - clipOriginUs).toFloat() / effectiveRangeUs.toFloat()).coerceIn(0f, 1f)
                    if (p - lastReported >= 0.03f || p >= 0.99f) {
                        lastReported = p
                        onProgress(p)
                    }
                }
                extractor.advance()
            }

            muxer.stop()
            muxerStarted = false
            muxer.release()
            muxer = null
            extractor.release()

            if (!tempOut.exists() || tempOut.length() <= 0L) return@withContext null

            val baseName = item.title.substringBeforeLast('.').ifBlank { "VID_${item.id}" }
            val newName = "${baseName}_trimmed_${System.currentTimeMillis() % 10000}.mp4"
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            val relPath = item.relativePath.takeIf { it.startsWith("Movies/") || it.startsWith("DCIM/") }
                ?: "${Environment.DIRECTORY_MOVIES}/GalleryGlass/"

            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, newName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, relPath)
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val destUri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return@withContext null
            val copied = runCatching {
                FileInputStream(tempOut).use { input ->
                    resolver.openOutputStream(destUri)?.use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    } ?: error("Output stream unavailable")
                }
                true
            }.getOrDefault(false)

            if (!copied) {
                runCatching { resolver.delete(destUri, null, null) }
                return@withContext null
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publish = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                runCatching { resolver.update(destUri, publish, null, null) }
            }
            onProgress(1f)
            destUri
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            runCatching { tempOut.delete() }
        }
    }

    private fun calculatePowerOfTwoSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        maxEdgePx: Int
    ): Int {
        var inSampleSize = 1
        val longest = maxOf(rawWidth, rawHeight)
        if (longest > maxEdgePx) {
            while (longest / (inSampleSize * 2) >= maxEdgePx) {
                inSampleSize *= 2
            }
            if (longest / inSampleSize > maxEdgePx) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
