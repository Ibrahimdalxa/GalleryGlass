package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.model.MediaItem
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismCyan
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Supported aspect ratio display modes for the GalleryGlass video player.
 */
enum class VideoAspectRatioMode(
    val shortLabel: String,
    val displayName: String,
    val description: String
) {
    FIT("Fit", "Original Fit", "Preserves native ratio with no crop"),
    FILL("Fill", "Fill Screen", "Zooms to fill screen edge-to-edge"),
    RATIO_16_9("16:9", "Widescreen 16:9", "Cinema widescreen frame"),
    RATIO_4_3("4:3", "Classic 4:3", "Standard classic ratio"),
    STRETCH("Stretch", "Stretch", "Stretches to exact screen bounds")
}

/**
 * Isolated `@Stable` state holder for video playback, fullscreen mode, and aspect ratio.
 *
 * Keeping rapidly changing values like [positionMs] and [scrubFraction] inside this state holder
 * ensures that 15Hz playback progress ticks ONLY redraw the tiny scrubber canvas and elapsed
 * timecode text — NEVER recomposing `PhotoViewerScreen`, `PageCurlPager`, `AndroidView`, or
 * `hazeChild` backdrop-blur surfaces.
 */
@Stable
class VideoPlaybackState(
    initialIsPlaying: Boolean,
    initialIsBuffering: Boolean,
    initialDurationMs: Long,
    initialVideoWidth: Int = 16,
    initialVideoHeight: Int = 9
) {
    var isPlaying by mutableStateOf(initialIsPlaying)
    var isCompleted by mutableStateOf(false)
    var isBuffering by mutableStateOf(initialIsBuffering)
    var isFirstFrameRendered by mutableStateOf(!initialIsBuffering)
    var isScrubbing by mutableStateOf(false)
    var scrubFraction by mutableFloatStateOf(0f)

    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(initialDurationMs.coerceAtLeast(1_000L))
    var playbackSpeed by mutableFloatStateOf(1.0f)

    var videoWidth by mutableIntStateOf(initialVideoWidth.coerceAtLeast(1))
    var videoHeight by mutableIntStateOf(initialVideoHeight.coerceAtLeast(1))
    var aspectRatioMode by mutableStateOf(VideoAspectRatioMode.FIT)
    var isAspectMenuOpen by mutableStateOf(false)
    var isSpeedMenuOpen by mutableStateOf(false)

    var isFullscreen by mutableStateOf(false)
    // Null = auto orientation based on video aspect ratio; true = force landscape; false = force portrait
    var fullscreenLandscapeOverride by mutableStateOf<Boolean?>(null)

    var pendingSeekMs by mutableStateOf<Long?>(null)
    var seekRequestToken by mutableIntStateOf(0)

    var statusFeedbackLabel by mutableStateOf<String?>(null)
    var statusFeedbackToken by mutableIntStateOf(0)

    var lastInteractionToken by mutableIntStateOf(0)

    val isLandscapeVideo: Boolean
        get() = videoWidth > videoHeight

    val shouldUseLandscapeInFullscreen: Boolean
        get() = fullscreenLandscapeOverride ?: isLandscapeVideo

    fun notifyInteraction() {
        lastInteractionToken++
    }

    fun showFeedback(label: String) {
        statusFeedbackLabel = label
        statusFeedbackToken++
    }

    fun onPlaybackControlUsed() {
        isAspectMenuOpen = false
        isSpeedMenuOpen = false
        notifyInteraction()
    }

    fun toggleAspectMenu() {
        notifyInteraction()
        isSpeedMenuOpen = false
        isAspectMenuOpen = !isAspectMenuOpen
    }

    fun closeAspectMenu() {
        if (isAspectMenuOpen) {
            isAspectMenuOpen = false
        }
    }

    fun toggleSpeedMenu() {
        notifyInteraction()
        isAspectMenuOpen = false
        isSpeedMenuOpen = !isSpeedMenuOpen
    }

    fun closeSpeedMenu() {
        if (isSpeedMenuOpen) {
            isSpeedMenuOpen = false
        }
    }

    fun togglePlayPause() {
        onPlaybackControlUsed()
        if (isCompleted) {
            isCompleted = false
            positionMs = 0L
            pendingSeekMs = 0L
            seekRequestToken++
            isPlaying = true
        } else {
            isPlaying = !isPlaying
        }
    }

    fun seekTo(targetMs: Long) {
        onPlaybackControlUsed()
        val clamped = targetMs.coerceIn(0L, durationMs.coerceAtLeast(1_000L))
        isCompleted = false
        positionMs = clamped
        pendingSeekMs = clamped
        seekRequestToken++
    }

    fun skipBy(deltaMs: Long) {
        val target = (positionMs + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(1_000L))
        seekTo(target)
        val seconds = (deltaMs / 1000L)
        showFeedback(if (seconds > 0) "+${seconds}s" else "${seconds}s")
    }

    fun selectSpeed(speed: Float) {
        notifyInteraction()
        playbackSpeed = speed.coerceIn(0.5f, 2.0f)
        isSpeedMenuOpen = false
        showFeedback("Speed ${formatPlaybackSpeedLabel(playbackSpeed)}")
    }

    fun selectAspectRatio(mode: VideoAspectRatioMode) {
        notifyInteraction()
        aspectRatioMode = mode
        isAspectMenuOpen = false
        showFeedback("Aspect: ${mode.shortLabel}")
    }

    fun toggleFullscreen() {
        onPlaybackControlUsed()
        val next = !isFullscreen
        isFullscreen = next
        if (!next) {
            fullscreenLandscapeOverride = null
        }
    }

    fun exitFullscreen() {
        if (isFullscreen) {
            onPlaybackControlUsed()
            isFullscreen = false
            fullscreenLandscapeOverride = null
        }
    }

    fun toggleFullscreenOrientation() {
        notifyInteraction()
        val currentlyLandscape = shouldUseLandscapeInFullscreen
        fullscreenLandscapeOverride = !currentlyLandscape
        showFeedback(if (!currentlyLandscape) "Landscape" else "Portrait")
    }
}

/**
 * Pure scale computation for transforming a `TextureView` (whose identity transform fills the view
 * bounds) into the requested [VideoAspectRatioMode].
 */
internal fun computeVideoTransformScale(
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
    mode: VideoAspectRatioMode
): Pair<Float, Float> {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) {
        return 1f to 1f
    }

    val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()
    val videoAspect = videoWidth.toFloat() / videoHeight.toFloat()

    return when (mode) {
        VideoAspectRatioMode.STRETCH -> 1f to 1f

        VideoAspectRatioMode.FILL -> {
            if (videoAspect > viewAspect) {
                (videoAspect / viewAspect) to 1f
            } else {
                1f to (viewAspect / videoAspect)
            }
        }

        VideoAspectRatioMode.FIT -> computeFitScale(viewAspect, videoAspect)

        VideoAspectRatioMode.RATIO_16_9 -> computeFitScale(viewAspect, 16f / 9f)

        VideoAspectRatioMode.RATIO_4_3 -> computeFitScale(viewAspect, 4f / 3f)
    }
}

private fun computeFitScale(viewAspect: Float, targetAspect: Float): Pair<Float, Float> {
    return if (targetAspect > viewAspect) {
        1f to (viewAspect / targetAspect)
    } else {
        (targetAspect / viewAspect) to 1f
    }
}

/**
 * Hardware-accelerated video player surface for real device MediaStore videos (via [TextureView] +
 * [MediaPlayer]) and smooth animated playback for built-in showcase sample videos.
 *
 * Touch events on the video frame itself are never consumed so horizontal book page-turn drags and
 * instant single-tap controls toggling in [PageCurlPager] work seamlessly.
 */
@Composable
fun GlassVideoPlayerSurface(
    video: MediaItem,
    playbackState: VideoPlaybackState,
    isPageTurnActive: Boolean,
    isMuted: Boolean,
    isInPictureInPictureMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (video.isSample && video.sampleDrawableRes != null) {
        SampleShowcaseVideoPlayer(
            video = video,
            drawableRes = video.sampleDrawableRes,
            playbackState = playbackState,
            isPageTurnActive = isPageTurnActive,
            modifier = modifier
        )
        return
    }

    // Use key(video.stableKey) so each video gets a clean TextureView & SurfaceTexture buffer queue
    key(video.stableKey) {
        DeviceMediaPlayerSurface(
            video = video,
            playbackState = playbackState,
            isPageTurnActive = isPageTurnActive,
            isMuted = isMuted,
            isInPictureInPictureMode = isInPictureInPictureMode,
            modifier = modifier
        )
    }
}

@Composable
private fun DeviceMediaPlayerSurface(
    video: MediaItem,
    playbackState: VideoPlaybackState,
    isPageTurnActive: Boolean,
    isMuted: Boolean,
    isInPictureInPictureMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val effectiveIsPlaying = playbackState.isPlaying && !isPageTurnActive
    val latestEffectiveIsPlaying by rememberUpdatedState(effectiveIsPlaying)
    val latestIsMuted by rememberUpdatedState(isMuted)
    val latestSpeed by rememberUpdatedState(playbackState.playbackSpeed)
    val aspectMode = playbackState.aspectRatioMode
    val latestAspectMode by rememberUpdatedState(aspectMode)

    var availableSurfaceTexture by remember { mutableStateOf<SurfaceTexture?>(null) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember { mutableStateOf(false) }
    var videoWidth by remember { mutableIntStateOf(video.width.coerceAtLeast(1)) }
    var videoHeight by remember { mutableIntStateOf(video.height.coerceAtLeast(1)) }

    // Cache last applied transform params [viewW, viewH, videoW, videoH, modeOrdinal] to avoid TextureView thrashing
    val lastTransformParams = remember { IntArray(5) { -1 } }

    fun applyTransformIfChanged(
        tv: TextureView,
        viewW: Int,
        viewH: Int,
        vidW: Int,
        vidH: Int,
        mode: VideoAspectRatioMode
    ) {
        if (viewW <= 0 || viewH <= 0 || vidW <= 0 || vidH <= 0) return
        val modeOrd = mode.ordinal
        if (
            lastTransformParams[0] == viewW &&
            lastTransformParams[1] == viewH &&
            lastTransformParams[2] == vidW &&
            lastTransformParams[3] == vidH &&
            lastTransformParams[4] == modeOrd
        ) {
            return
        }
        lastTransformParams[0] = viewW
        lastTransformParams[1] = viewH
        lastTransformParams[2] = vidW
        lastTransformParams[3] = vidH
        lastTransformParams[4] = modeOrd
        applyVideoAspectTransform(tv, viewW, viewH, vidW, vidH, mode)
    }

    // Re-apply TextureView transform immediately when the user switches aspect ratio mode
    LaunchedEffect(aspectMode, videoWidth, videoHeight, textureViewRef) {
        val tv = textureViewRef ?: return@LaunchedEffect
        if (tv.width > 0 && tv.height > 0) {
            applyTransformIfChanged(tv, tv.width, tv.height, videoWidth, videoHeight, aspectMode)
        }
    }

    // Fallback so devices that don't emit MEDIA_INFO_VIDEO_RENDERING_START still fade in cleanly
    LaunchedEffect(isPrepared) {
        if (isPrepared && !playbackState.isFirstFrameRendered) {
            delay(160L)
            playbackState.isFirstFrameRendered = true
        }
    }

    // Respond to play/pause state changes
    LaunchedEffect(effectiveIsPlaying, isPrepared, mediaPlayer) {
        val player = mediaPlayer ?: return@LaunchedEffect
        if (isPrepared) {
            runCatching {
                if (effectiveIsPlaying && !player.isPlaying) {
                    applyPlaybackSpeedSafely(player, latestSpeed, shouldStayPlaying = true)
                    if (!player.isPlaying) player.start()
                } else if (!effectiveIsPlaying && player.isPlaying) {
                    player.pause()
                }
            }
        }
    }

    // Respond to mute/unmute state changes
    LaunchedEffect(isMuted, isPrepared, mediaPlayer) {
        val player = mediaPlayer ?: return@LaunchedEffect
        if (isPrepared) {
            runCatching {
                val vol = if (isMuted) 0f else 1f
                player.setVolume(vol, vol)
            }
        }
    }

    // Respond to playback speed changes (API 23+)
    LaunchedEffect(playbackState.playbackSpeed, isPrepared, mediaPlayer) {
        val player = mediaPlayer ?: return@LaunchedEffect
        if (isPrepared) {
            applyPlaybackSpeedSafely(
                player = player,
                speed = playbackState.playbackSpeed,
                shouldStayPlaying = latestEffectiveIsPlaying
            )
        }
    }

    // Respond to user scrubbing / skip seek requests
    LaunchedEffect(playbackState.seekRequestToken, isPrepared, mediaPlayer) {
        val targetMs = playbackState.pendingSeekMs ?: return@LaunchedEffect
        val player = mediaPlayer ?: return@LaunchedEffect
        if (isPrepared) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    player.seekTo(targetMs, MediaPlayer.SEEK_CLOSEST_SYNC)
                } else {
                    player.seekTo(targetMs.toInt())
                }
                if (latestEffectiveIsPlaying && !player.isPlaying) {
                    player.start()
                }
                playbackState.positionMs = targetMs
            }
            playbackState.pendingSeekMs = null
        }
    }

    // Smooth low-overhead position polling (updates only playbackState.positionMs)
    LaunchedEffect(effectiveIsPlaying, isPrepared, mediaPlayer) {
        val player = mediaPlayer ?: return@LaunchedEffect
        while (isPrepared && effectiveIsPlaying) {
            if (!playbackState.isScrubbing) {
                val pos = runCatching { player.currentPosition.toLong() }.getOrDefault(playbackState.positionMs)
                playbackState.positionMs = pos.coerceAtLeast(0L)
            }
            delay(64L)
        }
    }

    // Pause automatically when app goes to background (unless active in Picture-in-Picture mode)
    val latestInPipMode by rememberUpdatedState(isInPictureInPictureMode)
    DisposableEffect(lifecycleOwner, mediaPlayer, isPrepared) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && !latestInPipMode) {
                runCatching {
                    if (isPrepared && mediaPlayer?.isPlaying == true) {
                        mediaPlayer?.pause()
                    }
                }
                playbackState.isPlaying = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Create, prepare, and release MediaPlayer + Surface when SurfaceTexture is available
    DisposableEffect(video.uriString, availableSurfaceTexture) {
        val st = availableSurfaceTexture
        if (st == null) {
            playbackState.isBuffering = true
            return@DisposableEffect onDispose { }
        }

        playbackState.isBuffering = true
        playbackState.isFirstFrameRendered = false
        isPrepared = false
        val surface = Surface(st)
        val player = MediaPlayer()
        mediaPlayer = player

        runCatching {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            player.setDataSource(context, Uri.parse(video.uriString))
            player.setSurface(surface)
            player.setScreenOnWhilePlaying(true)
            player.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT)
            player.setOnVideoSizeChangedListener { _, w, h ->
                if (w > 0 && h > 0) {
                    videoWidth = w
                    videoHeight = h
                    playbackState.videoWidth = w
                    playbackState.videoHeight = h
                    textureViewRef?.let { tv ->
                        applyTransformIfChanged(tv, tv.width, tv.height, w, h, latestAspectMode)
                    }
                }
            }
            player.setOnInfoListener { _, what, _ ->
                when (what) {
                    MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> {
                        playbackState.isFirstFrameRendered = true
                        playbackState.isBuffering = false
                    }
                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                        playbackState.isBuffering = true
                    }
                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                        playbackState.isBuffering = false
                    }
                }
                false
            }
            player.setOnPreparedListener { mp ->
                isPrepared = true
                playbackState.isBuffering = false
                val dur = mp.duration.toLong().coerceAtLeast(video.durationMs.coerceAtLeast(1_000L))
                playbackState.durationMs = dur
                val vol = if (latestIsMuted) 0f else 1f
                mp.setVolume(vol, vol)
                val mpW = mp.videoWidth
                val mpH = mp.videoHeight
                if (mpW > 0 && mpH > 0) {
                    videoWidth = mpW
                    videoHeight = mpH
                    playbackState.videoWidth = mpW
                    playbackState.videoHeight = mpH
                }
                textureViewRef?.let { tv ->
                    applyTransformIfChanged(
                        tv,
                        tv.width,
                        tv.height,
                        videoWidth,
                        videoHeight,
                        latestAspectMode
                    )
                }
                if (latestEffectiveIsPlaying) {
                    applyPlaybackSpeedSafely(mp, latestSpeed, shouldStayPlaying = true)
                    if (!mp.isPlaying) mp.start()
                }
            }
            player.setOnCompletionListener { mp ->
                runCatching {
                    playbackState.positionMs = mp.duration.toLong().coerceAtLeast(playbackState.durationMs)
                }
                playbackState.isPlaying = false
                playbackState.isCompleted = true
            }
            player.setOnErrorListener { _, _, _ ->
                playbackState.isBuffering = false
                true
            }
            player.prepareAsync()
        }.onFailure {
            playbackState.isBuffering = false
        }

        onDispose {
            isPrepared = false
            if (mediaPlayer === player) {
                mediaPlayer = null
            }
            runCatching {
                player.setOnPreparedListener(null)
                player.setOnCompletionListener(null)
                player.setOnVideoSizeChangedListener(null)
                player.setOnInfoListener(null)
                player.setOnErrorListener(null)
                player.setSurface(null)
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
            runCatching {
                surface.release()
            }
        }
    }

    val videoSurfaceAlpha by animateFloatAsState(
        targetValue = if (!isPageTurnActive && playbackState.isFirstFrameRendered) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "video_first_frame_alpha"
    )

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isClickable = false
                isFocusable = false
                isOpaque = false
                textureViewRef = this

                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        applyTransformIfChanged(
                            this@apply,
                            width,
                            height,
                            videoWidth,
                            videoHeight,
                            latestAspectMode
                        )
                        availableSurfaceTexture = surface
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        applyTransformIfChanged(
                            this@apply,
                            width,
                            height,
                            videoWidth,
                            videoHeight,
                            latestAspectMode
                        )
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        if (availableSurfaceTexture === surface) {
                            availableSurfaceTexture = null
                        }
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        },
        update = { tv ->
            textureViewRef = tv
            if (tv.isAvailable && availableSurfaceTexture == null) {
                availableSurfaceTexture = tv.surfaceTexture
            }
            if (tv.width > 0 && tv.height > 0) {
                applyTransformIfChanged(
                    tv,
                    tv.width,
                    tv.height,
                    videoWidth,
                    videoHeight,
                    aspectMode
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .graphicsLayer { alpha = videoSurfaceAlpha }
            .testTag("video_player_texture_view")
    )
}

private fun applyPlaybackSpeedSafely(
    player: MediaPlayer,
    speed: Float,
    shouldStayPlaying: Boolean
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
    runCatching {
        if (!shouldStayPlaying && kotlin.math.abs(speed - 1f) < 0.01f) return
        val params = player.playbackParams
        if (kotlin.math.abs(params.speed - speed) > 0.01f) {
            player.playbackParams = params.setSpeed(speed)
            // Some Android OEM implementations auto-start playback on setPlaybackParams
            if (!shouldStayPlaying && player.isPlaying) {
                player.pause()
            }
        }
    }
}

private fun applyVideoAspectTransform(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
    mode: VideoAspectRatioMode
) {
    val (scaleX, scaleY) = computeVideoTransformScale(
        viewWidth = viewWidth,
        viewHeight = viewHeight,
        videoWidth = videoWidth,
        videoHeight = videoHeight,
        mode = mode
    )
    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    textureView.setTransform(matrix)
}

/**
 * Smooth animated playback for built-in showcase sample videos (updates only [playbackState.positionMs]
 * and supports all 5 [VideoAspectRatioMode] display modes cleanly).
 */
@Composable
private fun SampleShowcaseVideoPlayer(
    video: MediaItem,
    drawableRes: Int,
    playbackState: VideoPlaybackState,
    isPageTurnActive: Boolean,
    modifier: Modifier = Modifier
) {
    val totalDurationMs = video.durationMs.coerceAtLeast(15_000L)
    val effectiveIsPlaying = playbackState.isPlaying && !isPageTurnActive

    LaunchedEffect(video.stableKey) {
        playbackState.isBuffering = false
        playbackState.isFirstFrameRendered = true
        playbackState.durationMs = totalDurationMs
        playbackState.videoWidth = video.width.coerceAtLeast(16)
        playbackState.videoHeight = video.height.coerceAtLeast(9)
    }

    LaunchedEffect(playbackState.seekRequestToken) {
        val target = playbackState.pendingSeekMs ?: return@LaunchedEffect
        playbackState.positionMs = target.coerceIn(0L, totalDurationMs)
        playbackState.pendingSeekMs = null
    }

    LaunchedEffect(effectiveIsPlaying, video.stableKey) {
        var lastTickNanos = System.nanoTime()
        while (effectiveIsPlaying) {
            delay(32L)
            val now = System.nanoTime()
            val elapsedMs = ((now - lastTickNanos) / 1_000_000L).coerceIn(1L, 120L)
            lastTickNanos = now
            if (!playbackState.isScrubbing) {
                val delta = (elapsedMs * playbackState.playbackSpeed).toLong().coerceAtLeast(1L)
                val next = playbackState.positionMs + delta
                if (next >= totalDurationMs) {
                    playbackState.positionMs = totalDurationMs
                    playbackState.isPlaying = false
                    playbackState.isCompleted = true
                    break
                } else {
                    playbackState.positionMs = next
                }
            }
        }
    }

    val aspectMode = playbackState.aspectRatioMode
    val contentScale = when (aspectMode) {
        VideoAspectRatioMode.FIT -> ContentScale.Fit
        VideoAspectRatioMode.FILL -> ContentScale.Crop
        VideoAspectRatioMode.STRETCH -> ContentScale.FillBounds
        VideoAspectRatioMode.RATIO_16_9 -> ContentScale.FillBounds
        VideoAspectRatioMode.RATIO_4_3 -> ContentScale.FillBounds
    }

    val frameModifier = when (aspectMode) {
        VideoAspectRatioMode.RATIO_16_9 -> Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clipToBounds()
        VideoAspectRatioMode.RATIO_4_3 -> Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clipToBounds()
        else -> Modifier
            .fillMaxSize()
            .clipToBounds()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .graphicsLayer { alpha = if (isPageTurnActive) 0f else 1f },
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = frameModifier, contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = video.title,
                contentScale = contentScale,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val progressFraction = (playbackState.positionMs.toFloat() / totalDurationMs.toFloat())
                            .coerceIn(0f, 1f)
                        val zoom = 1.0f + 0.12f * kotlin.math.sin(progressFraction * Math.PI.toFloat())
                        val panX = 24f * kotlin.math.sin(progressFraction * Math.PI.toFloat() * 2f)
                        scaleX = zoom
                        scaleY = zoom
                        translationX = panX
                    }
            )
        }
    }
}

/**
 * Apple Liquid Glass Video Controls Overlay with Fullscreen Playback & Aspect Ratio Selector.
 *
 * Performance & Visual Architecture:
 * - Zero nested `hazeChild` calls: only ONE outer `GlassSurface(hazeState)` per floating pill/dock.
 * - Zero full-overlay recomposition on playback ticks: only the leaf [LiquidGlassScrubber] and
 *   [LiveElapsedTimecode] read `playbackState.positionMs`.
 * - Top Liquid Glass bar: Exit Fullscreen + video title (when fullscreen), Aspect Ratio picker
 *   (`Fit`, `Fill`, `16:9`, `4:3`, `Stretch`), and Orientation Rotate button (in fullscreen).
 * - Bottom Liquid Glass dock: Custom tactile scrubber, Speed pill, `-10s`, Play/Pause/Replay,
 *   `+10s`, Mute/Unmute, and Fullscreen / Exit Fullscreen toggle.
 */
@Composable
fun GlassVideoControlsOverlay(
    videoTitle: String,
    playbackState: VideoPlaybackState,
    isMuted: Boolean,
    controlsVisible: Boolean,
    accentColor: Color,
    hazeState: HazeState,
    onToggleMute: () -> Unit,
    onDismissControlsAfterRatioPick: () -> Unit = {},
    isInPictureInPictureMode: Boolean = false,
    onEnterPip: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (isInPictureInPictureMode) return

    val glassColors = LocalGlassColors.current
    val haptic = LocalHapticFeedback.current

    val isAspectMenuOpen = playbackState.isAspectMenuOpen
    val isSpeedMenuOpen = playbackState.isSpeedMenuOpen

    // Close dropdown menus automatically whenever controls hide
    LaunchedEffect(controlsVisible) {
        if (!controlsVisible) {
            playbackState.closeAspectMenu()
            playbackState.closeSpeedMenu()
        }
    }

    // Auto-clear brief status feedback pill (-10s / +10s / Aspect: Fill / Speed 1.5x) after 750ms
    var showFeedbackBadge by remember { mutableStateOf(false) }
    LaunchedEffect(playbackState.statusFeedbackToken) {
        if (playbackState.statusFeedbackToken > 0 && playbackState.statusFeedbackLabel != null) {
            showFeedbackBadge = true
            delay(750L)
            showFeedbackBadge = false
        }
    }

    val isFullscreen = playbackState.isFullscreen
    val showTopBar = isAspectMenuOpen ||
        ((controlsVisible || !playbackState.isPlaying || playbackState.isCompleted) && !playbackState.isScrubbing)
    // Mutually exclusive: when Aspect Ratio menu is open, playback controls must NOT appear
    val showPlaybackDock = !isAspectMenuOpen &&
        (isSpeedMenuOpen || controlsVisible || !playbackState.isPlaying || playbackState.isCompleted || playbackState.isScrubbing)

    Box(modifier = modifier.fillMaxSize()) {
        // Transparent outside-tap dismiss scrim when Aspect Ratio or Speed menu is open
        if (isAspectMenuOpen || isSpeedMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (isAspectMenuOpen) {
                                playbackState.closeAspectMenu()
                                onDismissControlsAfterRatioPick()
                            }
                            if (isSpeedMenuOpen) {
                                playbackState.closeSpeedMenu()
                            }
                        }
                    )
                    .testTag("viewer_video_menu_dismiss_scrim")
            )
        }

        // Top Floating Liquid Glass Bar (Exit Fullscreen + Title + Minimized/Maximized Aspect Ratio + Rotate)
        AnimatedVisibility(
            visible = showTopBar,
            enter = fadeIn(tween(180)) + slideInVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { -it / 2 }
            ),
            exit = fadeOut(tween(160)) + slideOutVertically(
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                targetOffsetY = { -it / 2 }
            ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .then(
                    if (isFullscreen) {
                        Modifier.windowInsetsPadding(WindowInsets.displayCutout)
                    } else {
                        Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    }
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left: Exit Fullscreen pill + video title (shown in Fullscreen mode)
                    if (isFullscreen) {
                        GlassSurface(
                            hazeState = if (showTopBar) hazeState else null,
                            shape = CircleShape,
                            cornerRadiusDp = 24.dp,
                            blurRadius = 20.dp,
                            accentGlowColor = accentColor,
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(end = 10.dp)
                                .height(46.dp)
                                .clip(CircleShape)
                                .clickable {
                                    playbackState.exitFullscreen()
                                }
                                .testTag("viewer_video_fullscreen_back_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Exit fullscreen",
                                    tint = glassColors.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = videoTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = glassColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    // Right: Aspect Ratio Liquid Glass Pill (minimized icon-only when controlling playback;
                    // maximized with label & menu only when actively changing aspect ratio)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val ratioButtonHorizontalPadding by animateDpAsState(
                            targetValue = if (isAspectMenuOpen) 14.dp else 11.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "ratio_button_padding"
                        )

                        GlassSurface(
                            hazeState = if (showTopBar) hazeState else null,
                            shape = CircleShape,
                            cornerRadiusDp = 24.dp,
                            blurRadius = 20.dp,
                            accentGlowColor = if (isAspectMenuOpen || playbackState.aspectRatioMode != VideoAspectRatioMode.FIT) {
                                accentColor
                            } else {
                                null
                            },
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .height(48.dp)
                                .widthIn(min = 48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val wasOpen = playbackState.isAspectMenuOpen
                                    playbackState.toggleAspectMenu()
                                    if (wasOpen) {
                                        onDismissControlsAfterRatioPick()
                                    }
                                }
                                .testTag("viewer_video_aspect_ratio_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = ratioButtonHorizontalPadding,
                                    vertical = 12.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isAspectMenuOpen) 6.dp else 0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AspectRatio,
                                    contentDescription = "Change aspect ratio (${playbackState.aspectRatioMode.displayName})",
                                    tint = if (playbackState.aspectRatioMode != VideoAspectRatioMode.FIT || isAspectMenuOpen) {
                                        accentColor
                                    } else {
                                        glassColors.textPrimary
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                // Minimized (icon-only) while controlling playback; maximized with label when open
                                AnimatedVisibility(
                                    visible = isAspectMenuOpen,
                                    enter = fadeIn(tween(140)),
                                    exit = fadeOut(tween(120))
                                ) {
                                    Text(
                                        text = playbackState.aspectRatioMode.shortLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = glassColors.textPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && onEnterPip != null && !isAspectMenuOpen) {
                            GlassSurface(
                                hazeState = if (showTopBar) hazeState else null,
                                shape = CircleShape,
                                cornerRadiusDp = 24.dp,
                                blurRadius = 20.dp,
                                accentGlowColor = null,
                                shadowElevation = 12.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        playbackState.closeAspectMenu()
                                        playbackState.closeSpeedMenu()
                                        onEnterPip()
                                    }
                                    .testTag("viewer_video_pip_button")
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PictureInPictureAlt,
                                        contentDescription = "Picture-in-Picture",
                                        tint = glassColors.textPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (isFullscreen && !isAspectMenuOpen) {
                            GlassSurface(
                                hazeState = if (showTopBar) hazeState else null,
                                shape = CircleShape,
                                cornerRadiusDp = 24.dp,
                                blurRadius = 20.dp,
                                accentGlowColor = accentColor,
                                shadowElevation = 12.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        playbackState.closeAspectMenu()
                                        playbackState.toggleFullscreenOrientation()
                                    }
                                    .testTag("viewer_video_rotate_button")
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ScreenRotation,
                                        contentDescription = "Rotate fullscreen video",
                                        tint = glassColors.textPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating Apple Liquid Glass Aspect Ratio Selector Dropdown
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 54.dp),
                    contentAlignment = Alignment.TopEnd
                ) {
                    GlassPopupReveal(
                        visible = isAspectMenuOpen,
                        initialScale = 0.92f,
                        transformOrigin = TransformOrigin(1f, 0f)
                    ) {
                        GlassSurface(
                            hazeState = hazeState,
                            shape = RoundedCornerShape(24.dp),
                            cornerRadiusDp = 24.dp,
                            blurRadius = 24.dp,
                            tintOverride = if (glassColors.isDark) Color(0xD112141A) else null,
                            accentGlowColor = accentColor,
                            shadowElevation = 18.dp,
                            borderWidth = 0.5.dp,
                            modifier = Modifier
                                .width(228.dp)
                                .testTag("viewer_video_aspect_ratio_menu")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                VideoAspectRatioMode.entries.forEach { mode ->
                                    val isSelected = mode == playbackState.aspectRatioMode
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                if (isSelected) {
                                                    accentColor.copy(alpha = if (glassColors.isDark) 0.28f else 0.20f)
                                                } else {
                                                    Color.Transparent
                                                }
                                            )
                                            .clickable {
                                                playbackState.selectAspectRatio(mode)
                                                onDismissControlsAfterRatioPick()
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag("aspect_ratio_option_${mode.name.lowercase()}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = mode.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (isSelected) accentColor else glassColors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = mode.description,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                                color = glassColors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Selected",
                                                tint = accentColor,
                                                modifier = Modifier
                                                    .padding(start = 8.dp)
                                                    .size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Center Glass Orb — shown ONLY while buffering, paused, or completed, and hidden while aspect ratio or speed menu is open
        val showCenterOrb = playbackState.isBuffering || !playbackState.isPlaying || playbackState.isCompleted
        val centerOrbVisible = showCenterOrb && !playbackState.isScrubbing && !isAspectMenuOpen && !isSpeedMenuOpen
        AnimatedVisibility(
            visible = centerOrbVisible,
            enter = fadeIn(tween(180)) + scaleIn(
                initialScale = 0.86f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
            ),
            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.88f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val orbInteraction = remember { MutableInteractionSource() }
            val orbPressed by orbInteraction.collectIsPressedAsState()
            val orbScale by animateFloatAsState(
                targetValue = if (orbPressed) 0.92f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                label = "video_center_orb_scale"
            )

            GlassSurface(
                hazeState = if (centerOrbVisible) hazeState else null,
                shape = CircleShape,
                cornerRadiusDp = 38.dp,
                blurRadius = 20.dp,
                accentGlowColor = accentColor,
                shadowElevation = 18.dp,
                modifier = Modifier
                    .size(74.dp)
                    .graphicsLayer {
                        scaleX = orbScale
                        scaleY = orbScale
                    }
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = orbInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = { playbackState.togglePlayPause() }
                    )
                    .testTag("viewer_video_center_play_button")
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (playbackState.isBuffering) {
                        CircularProgressIndicator(
                            color = PrismCyan,
                            strokeWidth = 2.6.dp,
                            modifier = Modifier.size(30.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (playbackState.isCompleted) {
                                Icons.Filled.Replay
                            } else {
                                Icons.Filled.PlayArrow
                            },
                            contentDescription = if (playbackState.isCompleted) "Replay video" else "Play video",
                            tint = glassColors.textPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
        }

        // Brief translucent status feedback pill (-10s / +10s / Aspect: Fill / Speed 1.5x)
        AnimatedVisibility(
            visible = showFeedbackBadge,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 126.dp)
        ) {
            GlassSurface(
                hazeState = null,
                shape = CircleShape,
                cornerRadiusDp = 20.dp,
                accentGlowColor = accentColor,
                shadowElevation = 10.dp
            ) {
                Text(
                    text = playbackState.statusFeedbackLabel.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        // Floating Apple Liquid Glass Video Control Dock
        val dockBottomPadding by animateDpAsState(
            targetValue = if (isFullscreen) 18.dp else 96.dp,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "video_dock_bottom_padding"
        )

        AnimatedVisibility(
            visible = showPlaybackDock,
            enter = fadeIn(tween(200)) + slideInVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { it / 3 }
            ),
            exit = fadeOut(tween(200)) + slideOutVertically(
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                targetOffsetY = { it / 3 }
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(
                    if (isFullscreen) {
                        Modifier.windowInsetsPadding(WindowInsets.displayCutout)
                    } else {
                        Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    }
                )
                .padding(horizontal = 14.dp)
                .padding(bottom = dockBottomPadding)
                .widthIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Floating Apple Liquid Glass Playback Speed Selector Popup (toggled from speed pill)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.BottomStart
                ) {
                    PlaybackSpeedSelectorMenu(
                        visible = isSpeedMenuOpen,
                        currentSpeed = playbackState.playbackSpeed,
                        accentColor = accentColor,
                        hazeState = hazeState,
                        onSelectSpeed = { speed -> playbackState.selectSpeed(speed) },
                        transformOrigin = TransformOrigin(0f, 1f),
                        menuTestTag = "viewer_video_speed_menu"
                    )
                }

                GlassSurface(
                    hazeState = if (showPlaybackDock) hazeState else null,
                    shape = RoundedCornerShape(30.dp),
                    cornerRadiusDp = 30.dp,
                    blurRadius = 20.dp,
                    accentGlowColor = accentColor,
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("viewer_video_scrubber_bar")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Row 1: Elapsed Time • Liquid Glass Optical Scrubber • Total Duration
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiveElapsedTimecode(playbackState = playbackState)

                            LiquidGlassScrubber(
                                playbackState = playbackState,
                                accentColor = accentColor,
                                onScrubStarted = {
                                    playbackState.onPlaybackControlUsed()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                modifier = Modifier.weight(1f)
                            )

                            Text(
                                text = formatVideoTime(playbackState.durationMs.coerceAtLeast(1_000L)),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = glassColors.textSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // Row 2: Responsive Speed Toggle Pill • (-10s • Play/Pause • +10s) • Mute & Fullscreen
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val isCompactDock = maxWidth < 296.dp
                            val dockBtnSize = if (isCompactDock) 35.dp else 40.dp
                            val playBtnSize = if (isCompactDock) 42.dp else 46.dp
                            val centerGap = if (isCompactDock) 4.dp else 8.dp
                            val rightGap = if (isCompactDock) 4.dp else 6.dp

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Left: Speed menu toggle pill
                                LiquidDockTextPill(
                                    text = formatPlaybackSpeedLabel(playbackState.playbackSpeed),
                                    isHighlighted = isSpeedMenuOpen || kotlin.math.abs(playbackState.playbackSpeed - 1.0f) > 0.05f,
                                    accentColor = accentColor,
                                    contentDescription = "Toggle playback speed menu (${formatPlaybackSpeedLabel(playbackState.playbackSpeed)})",
                                    onClick = { playbackState.toggleSpeedMenu() },
                                    modifier = Modifier.testTag("viewer_video_speed_button")
                                )

                                // Center transport cluster (-10s, Play/Pause, +10s)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(centerGap)
                                ) {
                                    LiquidDockIconButton(
                                        icon = Icons.Filled.Replay10,
                                        contentDescription = "Rewind 10 seconds",
                                        buttonSize = dockBtnSize,
                                        onClick = { playbackState.skipBy(-10_000L) },
                                        modifier = Modifier.testTag("viewer_video_rewind_button")
                                    )

                                    LiquidDockPrimaryPlayButton(
                                        isPlaying = playbackState.isPlaying,
                                        isCompleted = playbackState.isCompleted,
                                        accentColor = accentColor,
                                        buttonSize = playBtnSize,
                                        onClick = { playbackState.togglePlayPause() },
                                        modifier = Modifier.testTag("viewer_video_bar_play_pause")
                                    )

                                    LiquidDockIconButton(
                                        icon = Icons.Filled.Forward10,
                                        contentDescription = "Forward 10 seconds",
                                        buttonSize = dockBtnSize,
                                        onClick = { playbackState.skipBy(+10_000L) },
                                        modifier = Modifier.testTag("viewer_video_forward_button")
                                    )
                                }

                                // Right: Mute/Unmute + Fullscreen toggle
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(rightGap)
                                ) {
                                    LiquidDockIconButton(
                                        icon = if (isMuted) {
                                            Icons.AutoMirrored.Outlined.VolumeOff
                                        } else {
                                            Icons.AutoMirrored.Outlined.VolumeUp
                                        },
                                        contentDescription = if (isMuted) "Unmute video" else "Mute video",
                                        tint = if (isMuted) glassColors.textSecondary else glassColors.textPrimary,
                                        isHighlighted = isMuted,
                                        accentColor = accentColor,
                                        buttonSize = dockBtnSize,
                                        onClick = {
                                            playbackState.onPlaybackControlUsed()
                                            onToggleMute()
                                        },
                                        modifier = Modifier.testTag("viewer_video_mute_button")
                                    )

                                    LiquidDockIconButton(
                                        icon = if (isFullscreen) {
                                            Icons.Filled.FullscreenExit
                                        } else {
                                            Icons.Filled.Fullscreen
                                        },
                                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                                        tint = if (isFullscreen) accentColor else glassColors.textPrimary,
                                        isHighlighted = isFullscreen,
                                        accentColor = accentColor,
                                        buttonSize = dockBtnSize,
                                        onClick = {
                                            playbackState.toggleFullscreen()
                                        },
                                        modifier = Modifier.testTag("viewer_video_fullscreen_button")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Isolated leaf composable so 15Hz elapsed timecode updates never recompose parent containers.
 */
@Composable
private fun LiveElapsedTimecode(
    playbackState: VideoPlaybackState
) {
    val glassColors = LocalGlassColors.current
    val safeDuration = playbackState.durationMs.coerceAtLeast(1_000L)
    val displayMs = if (playbackState.isScrubbing) {
        (playbackState.scrubFraction * safeDuration).toLong()
    } else {
        playbackState.positionMs
    }

    Text(
        text = formatVideoTime(displayMs),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.5.sp,
            fontFeatureSettings = "tnum"
        ),
        fontWeight = FontWeight.SemiBold,
        color = glassColors.textPrimary,
        maxLines = 1,
        softWrap = false
    )
}

/**
 * Tactile Apple Liquid Glass Optical Scrubber:
 * - Zero parent recomposition: draws directly in `Canvas` reading `playbackState.positionMs`.
 * - Track smoothly thickens from 5dp to 9dp with spring physics on press/drag.
 * - Luminous specular progress bar + glowing glass orb thumb + floating drag timecode bubble.
 */
@Composable
private fun LiquidGlassScrubber(
    playbackState: VideoPlaybackState,
    accentColor: Color,
    onScrubStarted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val density = LocalDensity.current
    val latestOnScrubStarted by rememberUpdatedState(onScrubStarted)

    val trackHeight by animateDpAsState(
        targetValue = if (playbackState.isScrubbing) 9.dp else 5.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "scrubber_track_height"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (playbackState.isScrubbing) 9.dp else 6.5.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "scrubber_thumb_radius"
    )

    BoxWithConstraints(
        modifier = modifier
            .height(38.dp)
            .semantics { contentDescription = "Video playback scrubber" }
            .pointerInput(playbackState) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    val initialFraction = (down.position.x / widthPx).coerceIn(0f, 1f)
                    playbackState.isScrubbing = true
                    playbackState.scrubFraction = initialFraction
                    playbackState.notifyInteraction()
                    latestOnScrubStarted()

                    var latestFraction = initialFraction
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        latestFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        playbackState.scrubFraction = latestFraction
                    }

                    val targetMs = (latestFraction * playbackState.durationMs.coerceAtLeast(1_000L)).toLong()
                    playbackState.isScrubbing = false
                    playbackState.seekTo(targetMs)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)

        // Floating Liquid Glass timecode bubble while actively scrubbing
        if (playbackState.isScrubbing) {
            val bubbleWidthPx = with(density) { 58.dp.toPx() }
            val rawX = playbackState.scrubFraction * totalWidthPx - bubbleWidthPx * 0.5f
            val clampedX = rawX.coerceIn(0f, (totalWidthPx - bubbleWidthPx).coerceAtLeast(0f))
            val previewMs = (playbackState.scrubFraction * playbackState.durationMs.coerceAtLeast(1_000L)).toLong()

            GlassSurface(
                hazeState = null,
                shape = CircleShape,
                cornerRadiusDp = 16.dp,
                accentGlowColor = accentColor,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(clampedX.roundToInt(), with(density) { (-34).dp.roundToPx() }) }
            ) {
                Text(
                    text = formatVideoTime(previewMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = glassColors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        val trackBgColor = if (glassColors.isDark) {
            Color.White.copy(alpha = 0.22f)
        } else {
            Color(0x330F172A)
        }
        val trackHighlightColor = if (glassColors.isDark) {
            Color.White.copy(alpha = 0.18f)
        } else {
            Color.White.copy(alpha = 0.55f)
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val safeDuration = playbackState.durationMs.coerceAtLeast(1_000L)
            val fraction = if (playbackState.isScrubbing) {
                playbackState.scrubFraction
            } else {
                (playbackState.positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            }

            val barH = trackHeight.toPx()
            val thumbR = thumbRadius.toPx()
            val centerY = size.height * 0.5f
            val barTop = centerY - barH * 0.5f
            val trackRadius = CornerRadius(barH * 0.5f, barH * 0.5f)
            val usableWidth = (size.width - thumbR * 2f).coerceAtLeast(1f)
            val thumbX = thumbR + usableWidth * fraction

            // 1. Recessed translucent glass track
            drawRoundRect(
                color = trackBgColor,
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barH),
                cornerRadius = trackRadius
            )

            // 2. Played luminous optical progress fill with top specular gleam
            val playedWidth = thumbX.coerceIn(barH, size.width)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.85f),
                        Color.White.copy(alpha = 0.96f)
                    ),
                    startX = 0f,
                    endX = playedWidth
                ),
                topLeft = Offset(0f, barTop),
                size = Size(playedWidth, barH),
                cornerRadius = trackRadius
            )

            // Crisp specular line along top edge of played bar
            drawRoundRect(
                color = trackHighlightColor,
                topLeft = Offset(1f, barTop),
                size = Size((playedWidth - 2f).coerceAtLeast(0f), barH * 0.42f),
                cornerRadius = trackRadius
            )

            // 3. Soft halo glow behind thumb when scrubbing
            if (playbackState.isScrubbing) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.35f),
                    radius = thumbR * 1.75f,
                    center = Offset(thumbX, centerY)
                )
            }

            // 4. Luminous Liquid Glass thumb orb
            drawCircle(
                color = Color.White,
                radius = thumbR,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.28f),
                radius = thumbR * 0.55f,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

@Composable
private fun LiquidDockPrimaryPlayButton(
    isPlaying: Boolean,
    isCompleted: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 46.dp
) {
    val glassColors = LocalGlassColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "dock_play_scale"
    )

    Box(
        modifier = modifier
            .size(buttonSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                brush = Brush.linearGradient(
                    colors = if (glassColors.isDark) {
                        listOf(
                            Color.White.copy(alpha = 0.30f),
                            accentColor.copy(alpha = 0.42f)
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = 0.95f),
                            accentColor.copy(alpha = 0.32f)
                        )
                    }
                ),
                shape = CircleShape
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (glassColors.isDark) 0.78f else 0.98f),
                        accentColor.copy(alpha = 0.45f)
                    )
                ),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = when {
                isCompleted -> Icons.Filled.Replay
                isPlaying -> Icons.Filled.Pause
                else -> Icons.Filled.PlayArrow
            },
            contentDescription = when {
                isCompleted -> "Replay"
                isPlaying -> "Pause"
                else -> "Play"
            },
            tint = glassColors.textPrimary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun LiquidDockIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalGlassColors.current.textPrimary,
    isHighlighted: Boolean = false,
    accentColor: Color = PrismCyan,
    buttonSize: Dp = 40.dp
) {
    val glassColors = LocalGlassColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "dock_icon_scale"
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
                val fillAlpha = when {
                    isPressed -> if (glassColors.isDark) 0.24f else 0.55f
                    isHighlighted -> if (glassColors.isDark) 0.20f else 0.22f
                    else -> if (glassColors.isDark) 0.10f else 0.36f
                }
                val baseColor = if (isHighlighted) accentColor else Color.White
                drawCircle(color = baseColor.copy(alpha = fillAlpha))
            }
            .border(
                width = 0.75.dp,
                color = Color.White.copy(alpha = if (glassColors.isDark) 0.24f else 0.65f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun LiquidDockTextPill(
    text: String,
    isHighlighted: Boolean,
    accentColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "dock_speed_scale"
    )

    Box(
        modifier = modifier
            .height(36.dp)
            .widthIn(min = 44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                color = if (isHighlighted) {
                    accentColor.copy(alpha = if (glassColors.isDark) 0.28f else 0.22f)
                } else {
                    Color.White.copy(alpha = if (glassColors.isDark) 0.11f else 0.42f)
                },
                shape = CircleShape
            )
            .border(
                width = 0.85.dp,
                color = if (isHighlighted) {
                    accentColor.copy(alpha = 0.6f)
                } else {
                    Color.White.copy(alpha = if (glassColors.isDark) 0.26f else 0.72f)
                },
                shape = CircleShape
            )
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = if (isHighlighted) accentColor else glassColors.textPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun formatVideoTime(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
