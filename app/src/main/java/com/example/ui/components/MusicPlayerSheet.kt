package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.domain.model.AudioTrack
import com.example.domain.model.MusicRepeatMode
import com.example.domain.model.formatAudioDuration
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.PrismRose
import com.example.ui.theme.PrismViolet
import com.example.ui.viewmodel.AudioProgressState
import dev.chrisbanes.haze.HazeState
import java.util.Locale

private val MiniPlayerProgressBrush = Brush.horizontalGradient(listOf(PrismEmerald, PrismCyan))

/**
 * Reusable Album Artwork component with graceful offline vinyl/glass fallback when a track
 * does not have embedded cover art. Uses standard [AsyncImage] layered over the lightweight
 * placeholder (avoiding `SubcomposeAsyncImage` subcomposition jank in lazy scrolling lists).
 */
@Composable
fun MusicArtworkCard(
    albumArtUri: String?,
    contentDescription: String,
    cornerRadius: Dp = 14.dp,
    accentColor: Color = PrismEmerald,
    artworkSizePx: Int = 256,
    enableCrossfade: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

    Box(
        modifier = modifier
            .clip(shape)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.24f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        MusicArtworkPlaceholder(accentColor = accentColor)
        if (!albumArtUri.isNullOrBlank()) {
            val cacheKey = remember(albumArtUri, artworkSizePx) {
                "art_${albumArtUri}_${artworkSizePx}"
            }
            val request = remember(albumArtUri, artworkSizePx, enableCrossfade, cacheKey) {
                ImageRequest.Builder(context)
                    .data(Uri.parse(albumArtUri))
                    .size(artworkSizePx, artworkSizePx)
                    .precision(Precision.INEXACT)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .crossfade(enableCrossfade)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCacheKey(cacheKey)
                    .diskCacheKey(cacheKey)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun MusicArtworkPlaceholder(
    accentColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.42f),
                        PrismCyan.copy(alpha = 0.28f),
                        PrismViolet.copy(alpha = 0.36f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.90f),
            modifier = Modifier.fillMaxSize(0.42f)
        )
    }
}

/**
 * Floating Apple Liquid Glass Mini-Player docked smoothly above the bottom nav bar inside the
 * offline Music section whenever a track is loaded.
 */
@Composable
fun MusicMiniPlayerBar(
    track: AudioTrack,
    isPlaying: Boolean,
    progressState: AudioProgressState,
    hazeState: HazeState? = null,
    onOpenSheet: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onClosePlayback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current

    GlassSurface(
        hazeState = null,
        shape = RoundedCornerShape(26.dp),
        cornerRadiusDp = 26.dp,
        tintOverride = if (glassColors.isDark) Color(0xDE0E121B) else Color(0xEBF6F8FC),
        accentGlowColor = PrismEmerald,
        shadowElevation = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenSheet)
            .testTag("music_mini_player")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MusicArtworkCard(
                    albumArtUri = track.albumArtUri,
                    contentDescription = track.title,
                    cornerRadius = 12.dp,
                    accentColor = PrismEmerald,
                    artworkSizePx = 160,
                    modifier = Modifier.size(44.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.displayArtist,
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MiniPlayerActionButton(
                        icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause music" else "Play music",
                        isPrimary = true,
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("music_mini_play_pause")
                    )

                    MiniPlayerActionButton(
                        icon = Icons.Filled.SkipNext,
                        contentDescription = "Next track",
                        isPrimary = false,
                        onClick = onSkipNext,
                        modifier = Modifier.testTag("music_mini_next")
                    )

                    MiniPlayerActionButton(
                        icon = Icons.Filled.Close,
                        contentDescription = "Stop and close music",
                        isPrimary = false,
                        accentOverride = PrismRose,
                        onClick = onClosePlayback,
                        modifier = Modifier.testTag("music_mini_close")
                    )
                }
            }

            // Thin zero-recomposition progress line along the bottom of the mini-player
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 5.dp)
                    .height(2.5.dp)
            ) {
                val dur = progressState.durationMs.coerceAtLeast(1_000L)
                val frac = (progressState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                val radius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                drawRoundRect(
                    color = Color.White.copy(alpha = if (glassColors.isDark) 0.16f else 0.30f),
                    cornerRadius = radius
                )
                if (frac > 0.002f) {
                    drawRoundRect(
                        brush = MiniPlayerProgressBrush,
                        size = Size(size.width * frac, size.height),
                        cornerRadius = radius
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerActionButton(
    icon: ImageVector,
    contentDescription: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentOverride: Color? = null
) {
    val glassColors = LocalGlassColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "mini_btn_scale"
    )

    Box(
        modifier = modifier
            .size(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                when {
                    accentOverride != null -> accentOverride.copy(alpha = if (glassColors.isDark) 0.22f else 0.14f)
                    isPrimary -> PrismEmerald.copy(alpha = if (glassColors.isDark) 0.28f else 0.20f)
                    else -> Color.White.copy(alpha = if (glassColors.isDark) 0.10f else 0.42f)
                }
            )
            .border(
                width = 0.85.dp,
                color = when {
                    accentOverride != null -> accentOverride.copy(alpha = 0.50f)
                    isPrimary -> PrismEmerald.copy(alpha = 0.55f)
                    else -> Color.White.copy(alpha = if (glassColors.isDark) 0.24f else 0.72f)
                },
                shape = CircleShape
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = accentOverride ?: glassColors.textPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Full-screen Apple Liquid Glass Now Playing Sheet for offline device music.
 */
@Composable
fun MusicNowPlayingSheet(
    track: AudioTrack,
    queue: List<AudioTrack>,
    currentQueueIndex: Int,
    isPlaying: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: MusicRepeatMode,
    playbackSpeed: Float,
    progressState: AudioProgressState,
    onDismiss: () -> Unit,
    onClosePlayback: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val haptic = LocalHapticFeedback.current
    var showQueue by remember { mutableStateOf(false) }
    var isSpeedMenuOpen by remember { mutableStateOf(false) }

    BackHandler {
        when {
            isSpeedMenuOpen -> isSpeedMenuOpen = false
            showQueue -> showQueue = false
            else -> onDismiss()
        }
    }

    val artworkScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.91f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "now_playing_artwork_scale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawWithCache {
                val topGlow = Brush.radialGradient(
                    colors = listOf(
                        PrismCyan.copy(alpha = if (glassColors.isDark) 0.12f else 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.22f, size.height * 0.18f),
                    radius = size.width * 0.92f
                )
                val bottomGlow = Brush.radialGradient(
                    colors = listOf(
                        PrismCyan.copy(alpha = if (glassColors.isDark) 0.08f else 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.78f),
                    radius = size.width * 0.88f
                )
                onDrawBehind {
                    drawCircle(brush = topGlow)
                    drawCircle(brush = bottomGlow)
                }
            }
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("music_now_playing_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassIconButton(
                    icon = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Collapse music player",
                    hazeState = null,
                    onClick = onDismiss,
                    modifier = Modifier.testTag("music_sheet_close_button")
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Offline music",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = glassColors.textSecondary,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.displayAlbum,
                        style = MaterialTheme.typography.bodySmall,
                        color = glassColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Outlined.QueueMusic,
                        contentDescription = "Toggle up next queue",
                        hazeState = null,
                        isActive = showQueue,
                        activeColor = PrismCyan,
                        onClick = {
                            isSpeedMenuOpen = false
                            showQueue = !showQueue
                        },
                        modifier = Modifier.testTag("music_sheet_queue_button")
                    )

                    GlassIconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = "Stop and close music",
                        hazeState = null,
                        isActive = true,
                        activeColor = PrismRose,
                        onClick = {
                            isSpeedMenuOpen = false
                            onClosePlayback()
                        },
                        modifier = Modifier.testTag("music_sheet_stop_close_button")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Center Area: Animated Hero Artwork OR Interactive Up Next Queue
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = showQueue,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(180)) },
                    label = "artwork_vs_queue"
                ) { queueVisible ->
                    if (queueVisible) {
                        GlassSurface(
                            hazeState = null,
                            shape = RoundedCornerShape(28.dp),
                            cornerRadiusDp = 28.dp,
                            accentGlowColor = null,
                            shadowElevation = 10.dp,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "Up Next • ${queue.size} tracks",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = glassColors.textPrimary,
                                    modifier = Modifier.padding(bottom = 10.dp, start = 4.dp)
                                )
                                val queueKeys = remember(queue) {
                                    val counts = HashMap<Long, Int>(queue.size)
                                    queue.map { item ->
                                        val occurrence = (counts[item.id] ?: 0) + 1
                                        counts[item.id] = occurrence
                                        if (occurrence == 1) item.id.toString() else "${item.id}#$occurrence"
                                    }
                                }
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    contentPadding = PaddingValues(bottom = 8.dp)
                                ) {
                                    itemsIndexed(
                                        items = queue,
                                        key = { idx, _ -> queueKeys[idx] },
                                        contentType = { _, _ -> "queue_item" }
                                    ) { idx, queueItem ->
                                        val isCurrent = idx == currentQueueIndex
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(
                                                    if (isCurrent) {
                                                        PrismEmerald.copy(alpha = if (glassColors.isDark) 0.24f else 0.16f)
                                                    } else {
                                                        Color.Transparent
                                                    }
                                                )
                                                .clickable { onSelectQueueIndex(idx) }
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            MusicArtworkCard(
                                                albumArtUri = queueItem.albumArtUri,
                                                contentDescription = queueItem.title,
                                                cornerRadius = 10.dp,
                                                artworkSizePx = 144,
                                                modifier = Modifier.size(40.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = queueItem.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCurrent) PrismEmerald else glassColors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = queueItem.displayArtist,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = glassColors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (isCurrent) {
                                                Icon(
                                                    imageVector = Icons.Filled.GraphicEq,
                                                    contentDescription = "Now playing",
                                                    tint = PrismEmerald,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            } else {
                                                Text(
                                                    text = queueItem.formattedDuration,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = glassColors.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.86f)
                                .aspectRatio(1f)
                                .graphicsLayer {
                                    scaleX = artworkScale
                                    scaleY = artworkScale
                                }
                                .shadow(
                                    elevation = 24.dp,
                                    shape = RoundedCornerShape(32.dp),
                                    ambientColor = PrismEmerald.copy(alpha = 0.35f),
                                    spotColor = Color.Black.copy(alpha = 0.50f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            MusicArtworkCard(
                                albumArtUri = track.albumArtUri,
                                contentDescription = track.title,
                                cornerRadius = 32.dp,
                                accentColor = PrismEmerald,
                                artworkSizePx = 720,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Track Metadata
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.displayArtist} • ${track.folderName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Liquid Glass Audio Scrubber & Live Timecodes
            LiquidAudioScrubber(
                progressState = progressState,
                accentColor = PrismCyan,
                onScrubStarted = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onSeekCommitted = onSeekTo,
                modifier = Modifier.fillMaxWidth()
            )

            AudioTimecodeRow(
                progressState = progressState,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Primary Liquid Glass Transport Controls Card
            GlassSurface(
                hazeState = null,
                shape = RoundedCornerShape(32.dp),
                cornerRadiusDp = 32.dp,
                accentGlowColor = null,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isCompactTransport = maxWidth < 276.dp
                        val transportBtnSize = if (isCompactTransport) 40.dp else 48.dp
                        val skipIconSize = if (isCompactTransport) 24.dp else 28.dp
                        val auxIconSize = if (isCompactTransport) 20.dp else 23.dp
                        val playOrbSize = if (isCompactTransport) 56.dp else 66.dp
                        val playIconSize = if (isCompactTransport) 30.dp else 34.dp

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MusicTransportIcon(
                                icon = Icons.Filled.Shuffle,
                                contentDescription = "Toggle shuffle",
                                isActive = isShuffleEnabled,
                                buttonSize = transportBtnSize,
                                iconSize = auxIconSize,
                                onClick = onToggleShuffle,
                                modifier = Modifier.testTag("music_shuffle_button")
                            )

                            MusicTransportIcon(
                                icon = Icons.Filled.SkipPrevious,
                                contentDescription = "Previous track",
                                buttonSize = transportBtnSize,
                                iconSize = skipIconSize,
                                onClick = onSkipPrevious,
                                modifier = Modifier.testTag("music_prev_button")
                            )

                            // Large Luminous Play / Pause Orb
                            val playInteraction = remember { MutableInteractionSource() }
                            val playPressed by playInteraction.collectIsPressedAsState()
                            val playScale by animateFloatAsState(
                                targetValue = if (playPressed) 0.92f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "music_play_orb_scale"
                            )

                            Box(
                                modifier = Modifier
                                    .size(playOrbSize)
                                    .graphicsLayer {
                                        scaleX = playScale
                                        scaleY = playScale
                                    }
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = if (glassColors.isDark) {
                                                listOf(
                                                    Color.White.copy(alpha = 0.34f),
                                                    PrismEmerald.copy(alpha = 0.52f)
                                                )
                                            } else {
                                                listOf(
                                                    Color.White.copy(alpha = 0.96f),
                                                    PrismEmerald.copy(alpha = 0.38f)
                                                )
                                            }
                                        )
                                    )
                                    .border(
                                        width = 1.2.dp,
                                        brush = Brush.linearGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = 0.85f),
                                                PrismEmerald.copy(alpha = 0.55f)
                                            )
                                        ),
                                        shape = CircleShape
                                    )
                                    .clickable(
                                        interactionSource = playInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = onTogglePlayPause
                                    )
                                    .testTag("music_sheet_play_pause_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = glassColors.textPrimary,
                                    modifier = Modifier.size(playIconSize)
                                )
                            }

                            MusicTransportIcon(
                                icon = Icons.Filled.SkipNext,
                                contentDescription = "Next track",
                                buttonSize = transportBtnSize,
                                iconSize = skipIconSize,
                                onClick = onSkipNext,
                                modifier = Modifier.testTag("music_next_button")
                            )

                            MusicTransportIcon(
                                icon = if (repeatMode == MusicRepeatMode.ONE) {
                                    Icons.Filled.RepeatOne
                                } else {
                                    Icons.Filled.Repeat
                                },
                                contentDescription = repeatMode.label,
                                isActive = repeatMode != MusicRepeatMode.OFF,
                                buttonSize = transportBtnSize,
                                iconSize = auxIconSize,
                                onClick = onCycleRepeat,
                                modifier = Modifier.testTag("music_repeat_button")
                            )
                        }
                    }

                    // Bottom utility row: Speed toggle pill + offline format badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isSpeedActive = isSpeedMenuOpen || kotlin.math.abs(playbackSpeed - 1.0f) > 0.05f
                        val speedLabel = "${formatPlaybackSpeedLabel(playbackSpeed)} Speed"
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isSpeedActive) {
                                        PrismEmerald.copy(alpha = if (glassColors.isDark) 0.28f else 0.20f)
                                    } else {
                                        Color.White.copy(alpha = if (glassColors.isDark) 0.10f else 0.45f)
                                    }
                                )
                                .border(
                                    width = 0.85.dp,
                                    color = if (isSpeedActive) {
                                        PrismEmerald.copy(alpha = 0.60f)
                                    } else {
                                        Color.White.copy(alpha = if (glassColors.isDark) 0.24f else 0.72f)
                                    },
                                    shape = CircleShape
                                )
                                .clickable { isSpeedMenuOpen = !isSpeedMenuOpen }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("music_speed_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Speed,
                                    contentDescription = "Toggle playback speed menu",
                                    tint = if (isSpeedActive) PrismEmerald else glassColors.textPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = speedLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSpeedActive) PrismEmerald else glassColors.textPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        val formatExt = remember(track.mimeType) {
                            track.mimeType.substringAfter('/').uppercase(Locale.US)
                                .replace("MPEG", "MP3")
                                .replace("X-WAV", "WAV")
                        }
                        Text(
                            text = "OFFLINE • $formatExt • ${track.formattedSize}",
                            style = MaterialTheme.typography.labelSmall,
                            color = glassColors.textSecondary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Transparent outside-tap dismiss scrim when audio speed toggle menu is open
        if (isSpeedMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { isSpeedMenuOpen = false }
                    )
            )
        }

        // Floating Apple Liquid Glass Audio Speed Selector Menu anchored above the Speed pill
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .padding(bottom = 76.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            PlaybackSpeedSelectorMenu(
                visible = isSpeedMenuOpen,
                currentSpeed = playbackSpeed,
                accentColor = PrismEmerald,
                hazeState = null,
                onSelectSpeed = { speed ->
                    onSelectSpeed(speed)
                    isSpeedMenuOpen = false
                },
                transformOrigin = TransformOrigin(0f, 1f),
                menuTestTag = "music_speed_menu"
            )
        }
    }
}

@Composable
private fun AudioTimecodeRow(
    progressState: AudioProgressState,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val safeDur = progressState.durationMs.coerceAtLeast(1_000L)
    val currentMs = if (progressState.isScrubbing) {
        (progressState.scrubFraction * safeDur).toLong()
    } else {
        progressState.positionMs
    }
    val remainingMs = (safeDur - currentMs).coerceAtLeast(0L)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = formatAudioDuration(currentMs),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = glassColors.textPrimary
        )
        Text(
            text = "-${formatAudioDuration(remainingMs)}",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = glassColors.textSecondary
        )
    }
}

@Composable
private fun LiquidAudioScrubber(
    progressState: AudioProgressState,
    accentColor: Color,
    onScrubStarted: () -> Unit,
    onSeekCommitted: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val latestOnScrubStarted by rememberUpdatedState(onScrubStarted)
    val latestOnSeekCommitted by rememberUpdatedState(onSeekCommitted)

    val trackHeight by animateDpAsState(
        targetValue = if (progressState.isScrubbing) 9.dp else 5.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "audio_scrubber_height"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (progressState.isScrubbing) 9.dp else 6.5.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "audio_scrubber_thumb"
    )

    val trackBg = if (glassColors.isDark) Color.White.copy(alpha = 0.22f) else Color(0x330F172A)

    Canvas(
        modifier = modifier
            .height(36.dp)
            .pointerInput(progressState) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    var frac = (down.position.x / widthPx).coerceIn(0f, 1f)
                    progressState.isScrubbing = true
                    progressState.scrubFraction = frac
                    latestOnScrubStarted()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        frac = (change.position.x / widthPx).coerceIn(0f, 1f)
                        progressState.scrubFraction = frac
                    }

                    val targetMs = (frac * progressState.durationMs.coerceAtLeast(1_000L)).toLong()
                    progressState.isScrubbing = false
                    latestOnSeekCommitted(targetMs)
                }
            }
            .testTag("music_audio_scrubber")
    ) {
        val safeDur = progressState.durationMs.coerceAtLeast(1_000L)
        val fraction = if (progressState.isScrubbing) {
            progressState.scrubFraction
        } else {
            (progressState.positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
        }

        val barH = trackHeight.toPx()
        val thumbR = thumbRadius.toPx()
        val centerY = size.height * 0.5f
        val barTop = centerY - barH * 0.5f
        val radius = CornerRadius(barH * 0.5f, barH * 0.5f)
        val usableWidth = (size.width - thumbR * 2f).coerceAtLeast(1f)
        val thumbX = thumbR + usableWidth * fraction

        drawRoundRect(
            color = trackBg,
            topLeft = Offset(0f, barTop),
            size = Size(size.width, barH),
            cornerRadius = radius
        )

        val playedWidth = thumbX.coerceIn(barH, size.width)
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(accentColor, PrismCyan.copy(alpha = 0.95f)),
                startX = 0f,
                endX = playedWidth
            ),
            topLeft = Offset(0f, barTop),
            size = Size(playedWidth, barH),
            cornerRadius = radius
        )

        if (progressState.isScrubbing) {
            drawCircle(
                color = accentColor.copy(alpha = 0.35f),
                radius = thumbR * 1.75f,
                center = Offset(thumbX, centerY)
            )
        }

        drawCircle(
            color = Color.White,
            radius = thumbR,
            center = Offset(thumbX, centerY)
        )
    }
}

@Composable
private fun MusicTransportIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    buttonSize: Dp = 48.dp,
    iconSize: Dp = 23.dp
) {
    val glassColors = LocalGlassColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "music_transport_scale"
    )

    Box(
        modifier = modifier
            .size(buttonSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .drawBehind {
                if (isActive || pressed) {
                    drawCircle(
                        color = if (isActive) {
                            PrismEmerald.copy(alpha = if (glassColors.isDark) 0.22f else 0.16f)
                        } else {
                            Color.White.copy(alpha = 0.14f)
                        }
                    )
                }
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isActive) PrismEmerald else glassColors.textPrimary,
            modifier = Modifier.size(iconSize)
        )
    }
}
