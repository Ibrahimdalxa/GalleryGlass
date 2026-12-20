package com.example.ui.screens

import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.domain.model.MediaItem
import com.example.ui.theme.PrismRose
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

private enum class CropPreset(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    SIXTEEN_NINE("16:9", 16f / 9f)
}

private enum class FilterPreset(
    val label: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float
) {
    ORIGINAL("Original", 0f, 1f, 1f, 0f),
    VIVID("Vivid", 0.04f, 1.15f, 1.32f, 0.05f),
    MONO("Mono", 0.02f, 1.12f, 0f, 0f),
    WARM("Warm", 0.04f, 1.04f, 1.1f, 0.25f),
    MATTE("Matte", 0.08f, 0.90f, 0.85f, -0.05f)
}

/**
 * Non-destructive built-in Editor:
 * - For images: Rotate 90° L/R, Flip H/V, Crop presets (`Free`, `1:1`, `4:3`, `16:9`),
 *   Brightness/Contrast/Saturation/Warmth sliders + 5 subtle [ColorMatrix] presets.
 *   Saves strictly as a new `_edited.jpg` copy.
 * - For videos: Start/End Trim range slider using native Android `MediaExtractor`/`MediaMuxer`
 *   with live progress and Cancel button.
 */
@Composable
fun EditorScreen(
    item: MediaItem,
    onSaveEditedImage: suspend (
        rotationDegrees: Int,
        flipH: Boolean,
        flipV: Boolean,
        cropRect: RectF,
        colorMatrixValues: FloatArray
    ) -> Uri?,
    onTrimVideo: suspend (startMs: Long, endMs: Long, onProgress: (Float) -> Unit) -> Uri?,
    onSavedSuccess: (String) -> Unit,
    onError: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    if (item.isVideo) {
        VideoTrimEditorContent(
            item = item,
            onTrimVideo = onTrimVideo,
            onSavedSuccess = onSavedSuccess,
            onError = onError,
            onBack = onBack,
            modifier = modifier
        )
    } else {
        ImageEditorContent(
            item = item,
            onSaveEditedImage = onSaveEditedImage,
            onSavedSuccess = onSavedSuccess,
            onError = onError,
            onBack = onBack,
            modifier = modifier
        )
    }
}

@Composable
private fun ImageEditorContent(
    item: MediaItem,
    onSaveEditedImage: suspend (Int, Boolean, Boolean, RectF, FloatArray) -> Uri?,
    onSavedSuccess: (String) -> Unit,
    onError: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary

    var rotationDeg by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var flipV by remember { mutableStateOf(false) }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Adjust, 1=Crop, 2=Filters
    var cropPreset by remember { mutableStateOf(CropPreset.FREE) }
    var filterPreset by remember { mutableStateOf(FilterPreset.ORIGINAL) }

    var brightness by remember { mutableFloatStateOf(0f) } // -0.5..0.5
    var contrast by remember { mutableFloatStateOf(1f) }   // 0.5..1.8
    var saturation by remember { mutableFloatStateOf(1f) } // 0..2
    var warmth by remember { mutableFloatStateOf(0f) }     // -0.4..0.4
    var isSaving by remember { mutableStateOf(false) }

    val colorMatrixValues = remember(brightness, contrast, saturation, warmth) {
        buildColorMatrixValues(brightness, contrast, saturation, warmth)
    }
    val composeColorMatrix = remember(colorMatrixValues) { ColorMatrix(colorMatrixValues) }

    val normalizedCrop = remember(cropPreset, item.width, item.height, rotationDeg) {
        val ratio = cropPreset.ratio ?: return@remember RectF(0f, 0f, 1f, 1f)
        val effW = if (rotationDeg % 180 == 0) item.width.coerceAtLeast(1) else item.height.coerceAtLeast(1)
        val effH = if (rotationDeg % 180 == 0) item.height.coerceAtLeast(1) else item.width.coerceAtLeast(1)
        val imgRatio = effW.toFloat() / effH.toFloat()
        if (imgRatio > ratio) {
            val cropW = (ratio / imgRatio).coerceIn(0.1f, 1f)
            val left = (1f - cropW) / 2f
            RectF(left, 0f, left + cropW, 1f)
        } else {
            val cropH = (imgRatio / ratio).coerceIn(0.1f, 1f)
            val top = (1f - cropH) / 2f
            RectF(0f, top, 1f, top + cropH)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("image_editor_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, enabled = !isSaving, modifier = Modifier.testTag("editor_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = "Edit photo",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSaving) Color(0xFF333333) else accent)
                    .clickable(enabled = !isSaving) {
                        isSaving = true
                        scope.launch {
                            val savedUri = onSaveEditedImage(rotationDeg, flipH, flipV, normalizedCrop, colorMatrixValues)
                            isSaving = false
                            if (savedUri != null) {
                                onSavedSuccess("Saved edited copy to Gallery")
                            } else {
                                onError("Could not save edited copy")
                            }
                        }
                    }
                    .padding(horizontal = 16.dp)
                    .testTag("editor_save_button"),
                contentAlignment = Alignment.Center
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text("Save copy", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Live preview with hardware ColorMatrix + crop overlay
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val req = remember(item.uriString, item.sampleDrawableRes) {
                ImageRequest.Builder(context)
                    .data(item.sampleDrawableRes ?: Uri.parse(item.uriString))
                    .size(1280, 1280)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = item.title,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.colorMatrix(composeColorMatrix),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = rotationDeg.toFloat()
                        scaleX = if (flipH) -1f else 1f
                        scaleY = if (flipV) -1f else 1f
                    }
            )
            if (cropPreset != CropPreset.FREE) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val left = normalizedCrop.left * size.width
                    val top = normalizedCrop.top * size.height
                    val w = normalizedCrop.width() * size.width
                    val h = normalizedCrop.height() * size.height
                    drawRect(
                        color = Color.White,
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }

        // Quick Transform Row (Rotate L/R, Flip H/V)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF121212))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = { rotationDeg = (rotationDeg - 90) % 360 }) {
                Icon(Icons.AutoMirrored.Outlined.RotateLeft, contentDescription = "Rotate left", tint = Color.White)
            }
            IconButton(onClick = { rotationDeg = (rotationDeg + 90) % 360 }) {
                Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = "Rotate right", tint = Color.White)
            }
            IconButton(onClick = { flipH = !flipH }) {
                Icon(Icons.Outlined.Flip, contentDescription = "Flip horizontal", tint = if (flipH) accent else Color.White)
            }
            IconButton(onClick = { flipV = !flipV }) {
                Icon(
                    Icons.Outlined.Flip,
                    contentDescription = "Flip vertical",
                    tint = if (flipV) accent else Color.White,
                    modifier = Modifier.graphicsLayer { rotationZ = 90f }
                )
            }
        }

        // Controls Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF161616))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (activeTab) {
                0 -> {
                    EditorSliderRow("Brightness", brightness, -0.45f..0.45f) { brightness = it }
                    EditorSliderRow("Contrast", contrast, 0.5f..1.8f) { contrast = it }
                    EditorSliderRow("Saturation", saturation, 0f..2f) { saturation = it }
                    EditorSliderRow("Warmth", warmth, -0.35f..0.35f) { warmth = it }
                }
                1 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CropPreset.entries.forEach { preset ->
                            val selected = preset == cropPreset
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent else Color(0xFF282828))
                                    .clickable { cropPreset = preset }
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(preset.label, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            }
                        }
                    }
                }
                2 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterPreset.entries.forEach { preset ->
                            val selected = preset == filterPreset
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent else Color(0xFF282828))
                                    .clickable {
                                        filterPreset = preset
                                        brightness = preset.brightness
                                        contrast = preset.contrast
                                        saturation = preset.saturation
                                        warmth = preset.warmth
                                    }
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(preset.label, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(
                    Triple(0, Icons.Outlined.Tune, "Adjust"),
                    Triple(1, Icons.Outlined.Crop, "Crop"),
                    Triple(2, Icons.Outlined.Tune, "Filters")
                ).forEach { (idx, icon, label) ->
                    val selected = activeTab == idx
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { activeTab = idx }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = if (selected) accent else Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                        Text(label, color = if (selected) accent else Color.White.copy(alpha = 0.7f), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.size(width = 68.dp, height = 20.dp)
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun VideoTrimEditorContent(
    item: MediaItem,
    onTrimVideo: suspend (Long, Long, (Float) -> Unit) -> Uri?,
    onSavedSuccess: (String) -> Unit,
    onError: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary
    val totalMs = item.durationMs.coerceAtLeast(1_000L)

    var range by remember(item.stableKey) { mutableStateOf(0f..1f) }
    var isTrimming by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var trimJob by remember { mutableStateOf<Job?>(null) }

    val startMs = (range.start * totalMs).toLong()
    val endMs = (range.endInclusive * totalMs).toLong().coerceAtLeast(startMs + 500L)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("video_trim_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    trimJob?.cancel()
                    onBack()
                },
                modifier = Modifier.testTag("trim_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = "Trim video",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            if (isTrimming) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PrismRose)
                        .clickable {
                            trimJob?.cancel()
                            isTrimming = false
                            progress = 0f
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent)
                        .clickable {
                            isTrimming = true
                            progress = 0f
                            trimJob = scope.launch {
                                val savedUri = onTrimVideo(startMs, endMs) { p -> progress = p }
                                isTrimming = false
                                if (savedUri != null) {
                                    onSavedSuccess("Saved trimmed video copy")
                                } else {
                                    onError("Could not trim video")
                                }
                            }
                        }
                        .padding(horizontal = 16.dp)
                        .testTag("trim_save_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Save clip", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val req = remember(item.uriString) {
                ImageRequest.Builder(context)
                    .data(Uri.parse(item.uriString))
                    .size(960, 960)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = item.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF161616))
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Start: ${formatTrimTime(startMs)}", color = Color.White, fontSize = 13.sp)
                Text("Clip: ${formatTrimTime(endMs - startMs)}", color = accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text("End: ${formatTrimTime(endMs)}", color = Color.White, fontSize = 13.sp)
            }
            RangeSlider(
                value = range,
                onValueChange = { if (!isTrimming) range = it },
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth()
            )
            if (isTrimming) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = accent,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Exporting clip… ${(progress * 100).toInt()}%",
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                Text(
                    text = "Saves a new trimmed MP4 copy without modifying the original video.",
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

private fun formatTrimTime(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", sec / 60L, sec % 60L)
}

private fun buildColorMatrixValues(
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float
): FloatArray {
    val invSat = 1f - saturation
    val rLum = 0.213f * invSat
    val gLum = 0.715f * invSat
    val bLum = 0.072f * invSat
    val offset = brightness * 255f + (1f - contrast) * 128f
    val warmR = warmth * 48f
    val warmB = -warmth * 48f
    return floatArrayOf(
        contrast * (rLum + saturation), contrast * gLum, contrast * bLum, 0f, offset + warmR,
        contrast * rLum, contrast * (gLum + saturation), contrast * bLum, 0f, offset,
        contrast * rLum, contrast * gLum, contrast * (bLum + saturation), 0f, offset + warmB,
        0f, 0f, 0f, 1f, 0f
    )
}
