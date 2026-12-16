package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import com.example.domain.model.PhotoItem
import com.example.domain.model.PhotoPalette
import com.example.domain.model.ViewerTransitionStyle
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassPopupReveal
import com.example.ui.components.GlassSurface
import com.example.ui.components.GlassVideoControlsOverlay
import com.example.ui.components.GlassVideoPlayerSurface
import com.example.ui.components.PageCurlPager
import com.example.ui.components.VideoPlaybackState
import com.example.ui.components.hazeClean
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismRose
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PhotoViewerScreen(
    photos: List<PhotoItem>,
    currentIndex: Int,
    currentPalette: PhotoPalette,
    transitionStyle: ViewerTransitionStyle,
    hapticEnabled: Boolean,
    isInfoSheetVisible: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    loadBitmapForPhoto: suspend (PhotoItem) -> Bitmap,
    onIndexChanged: (Int) -> Unit,
    onBack: () -> Unit,
    onToggleFavorite: (PhotoItem) -> Unit,
    onDeletePhoto: (PhotoItem) -> Unit,
    onToggleInfoSheet: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    getCachedBitmapForPhoto: (PhotoItem) -> Bitmap? = { null },
    modifier: Modifier = Modifier
) {
    if (photos.isEmpty()) return
    val safeIndex = currentIndex.coerceIn(0, photos.lastIndex)
    val currentPhoto = photos[safeIndex]
    val context = LocalContext.current
    val view = LocalView.current
    val glassColors = LocalGlassColors.current
    val viewerHazeState = remember { HazeState() }

    var controlsVisible by remember { mutableStateOf(true) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isPageTurnActive by remember { mutableStateOf(false) }
    var isVideoMuted by remember { mutableStateOf(false) }

    // Isolated @Stable playback state holder per media item so 15Hz progress updates NEVER
    // recompose PhotoViewerScreen, PageCurlPager, AndroidView, or Haze blur containers.
    val videoPlaybackState = remember(currentPhoto.stableKey) {
        VideoPlaybackState(
            initialIsPlaying = currentPhoto.isVideo,
            initialIsBuffering = currentPhoto.isVideo && !currentPhoto.isSample,
            initialDurationMs = currentPhoto.durationMs,
            initialVideoWidth = currentPhoto.width,
            initialVideoHeight = currentPhoto.height
        )
    }

    val isVideoFullscreen = currentPhoto.isVideo && videoPlaybackState.isFullscreen

    BackHandler {
        when {
            showDeleteConfirm -> showDeleteConfirm = false
            isInfoSheetVisible -> onToggleInfoSheet(false)
            videoPlaybackState.isAspectMenuOpen -> {
                videoPlaybackState.closeAspectMenu()
                if (videoPlaybackState.isPlaying) {
                    controlsVisible = false
                }
            }
            videoPlaybackState.isSpeedMenuOpen -> {
                videoPlaybackState.closeSpeedMenu()
            }
            isVideoFullscreen -> videoPlaybackState.exitFullscreen()
            else -> onBack()
        }
    }

    // Manage true Android immersive system bars & smart orientation for Fullscreen video playback
    DisposableEffect(
        isVideoFullscreen,
        videoPlaybackState.shouldUseLandscapeInFullscreen,
        context,
        view
    ) {
        val activity = context.findActivity()
        val window = activity?.window
        val controller = if (window != null) {
            WindowCompat.getInsetsController(window, view)
        } else {
            null
        }

        if (isVideoFullscreen) {
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())

            activity?.requestedOrientation = if (videoPlaybackState.shouldUseLandscapeInFullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
            }
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }

        onDispose {
            // Always guarantee system bars & orientation are restored when leaving fullscreen or viewer
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Pause video playback while actively curling the book page or opening the delete dialog
    LaunchedEffect(isPageTurnActive, showDeleteConfirm) {
        if ((isPageTurnActive || showDeleteConfirm) && videoPlaybackState.isPlaying) {
            videoPlaybackState.isPlaying = false
        }
    }

    // Smooth auto-hide of floating controls during active video playback (paused while ratio menu or scrubbing is open)
    LaunchedEffect(
        currentPhoto.stableKey,
        controlsVisible,
        videoPlaybackState.isPlaying,
        videoPlaybackState.isScrubbing,
        videoPlaybackState.isAspectMenuOpen,
        videoPlaybackState.isSpeedMenuOpen,
        videoPlaybackState.lastInteractionToken,
        isInfoSheetVisible,
        showDeleteConfirm
    ) {
        if (
            currentPhoto.isVideo &&
            controlsVisible &&
            videoPlaybackState.isPlaying &&
            !videoPlaybackState.isScrubbing &&
            !videoPlaybackState.isAspectMenuOpen &&
            !videoPlaybackState.isSpeedMenuOpen &&
            !isInfoSheetVisible &&
            !showDeleteConfirm
        ) {
            delay(3_200L)
            controlsVisible = false
        }
    }

    val viewerBackgroundColor by animateColorAsState(
        targetValue = if (isVideoFullscreen) Color.Black else MaterialTheme.colorScheme.background,
        animationSpec = tween(220),
        label = "viewer_cinema_background"
    )

    with(sharedTransitionScope) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .sharedBounds(
                    sharedContentState = rememberSharedContentState(key = "media_${currentPhoto.stableKey}"),
                    animatedVisibilityScope = animatedVisibilityScope
                )
                .background(viewerBackgroundColor)
                .testTag("photo_viewer_screen")
        ) {
            if (!isVideoFullscreen) {
                ViewerAmbientBackdrop(
                    dominant = currentPalette.dominant,
                    vibrant = currentPalette.vibrant,
                    isDark = glassColors.isDark,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // Haze source container wrapping both the PageCurlPager and the hardware TextureView video player
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeClean(state = viewerHazeState)
            ) {
                PageCurlPager(
                    photos = photos,
                    currentIndex = safeIndex,
                    transitionStyle = transitionStyle,
                    hapticEnabled = hapticEnabled,
                    enableZoom = !currentPhoto.isVideo,
                    enablePageTurn = !isVideoFullscreen,
                    getCachedBitmapForPhoto = getCachedBitmapForPhoto,
                    loadBitmapForPhoto = loadBitmapForPhoto,
                    onIndexChanged = onIndexChanged,
                    onSingleTapCenter = {
                        when {
                            isInfoSheetVisible -> onToggleInfoSheet(false)
                            videoPlaybackState.isAspectMenuOpen -> {
                                videoPlaybackState.closeAspectMenu()
                                if (videoPlaybackState.isPlaying) {
                                    controlsVisible = false
                                }
                            }
                            videoPlaybackState.isSpeedMenuOpen -> {
                                videoPlaybackState.closeSpeedMenu()
                            }
                            else -> {
                                controlsVisible = !controlsVisible
                                if (controlsVisible) {
                                    videoPlaybackState.notifyInteraction()
                                }
                            }
                        }
                    },
                    onTurnActiveChanged = { active ->
                        isPageTurnActive = active
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            // Keep static PageCurlPager frame visible during 3D page-curl drags or
                            // until the video's first hardware frame is rendered (prevents black flash).
                            alpha = if (
                                currentPhoto.isVideo &&
                                !isPageTurnActive &&
                                videoPlaybackState.isFirstFrameRendered
                            ) {
                                0f
                            } else {
                                1f
                            }
                        }
                )

                if (currentPhoto.isVideo) {
                    GlassVideoPlayerSurface(
                        video = currentPhoto,
                        playbackState = videoPlaybackState,
                        isPageTurnActive = isPageTurnActive,
                        isMuted = isVideoMuted,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Floating Apple Liquid Glass Video Transport, Aspect Ratio & Fullscreen Controls
            if (currentPhoto.isVideo && !isPageTurnActive && !isInfoSheetVisible && !showDeleteConfirm) {
                GlassVideoControlsOverlay(
                    videoTitle = currentPhoto.title,
                    playbackState = videoPlaybackState,
                    isMuted = isVideoMuted,
                    controlsVisible = controlsVisible,
                    accentColor = currentPalette.dominant,
                    hazeState = viewerHazeState,
                    onToggleMute = { isVideoMuted = !isVideoMuted },
                    onDismissControlsAfterRatioPick = {
                        if (videoPlaybackState.isPlaying) {
                            controlsVisible = false
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Bottom Floating Action Toolbar — hidden in Fullscreen video mode or while Aspect Ratio menu is open
            val showBottomToolbar = controlsVisible &&
                !isInfoSheetVisible &&
                !videoPlaybackState.isScrubbing &&
                !videoPlaybackState.isAspectMenuOpen &&
                !isVideoFullscreen

            AnimatedVisibility(
                visible = showBottomToolbar,
                enter = fadeIn(tween(180)) + slideInVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                    initialOffsetY = { it }
                ),
                exit = fadeOut(tween(180)) + slideOutVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    targetOffsetY = { it }
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 18.dp)
            ) {
                GlassSurface(
                    hazeState = if (showBottomToolbar) viewerHazeState else null,
                    shape = CircleShape,
                    cornerRadiusDp = 36.dp,
                    blurRadius = 20.dp,
                    accentGlowColor = currentPalette.dominant,
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .testTag("viewer_bottom_toolbar")
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        // Dynamically fit all 5 circular buttons cleanly on any phone width or display scale
                        val slotWidth = maxWidth / 5f
                        val buttonSize = (slotWidth - 4.dp).coerceIn(40.dp, 48.dp)
                        val iconSize = if (buttonSize < 44.dp) 19.dp else 22.dp

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassIconButton(
                                    icon = Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.action_share),
                                    hazeState = null,
                                    buttonSize = buttonSize,
                                    iconSize = iconSize,
                                    onClick = {
                                        videoPlaybackState.notifyInteraction()
                                        runCatching {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = currentPhoto.mimeType
                                                putExtra(Intent.EXTRA_STREAM, Uri.parse(currentPhoto.uriString))
                                                putExtra(Intent.EXTRA_TEXT, currentPhoto.title)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Share Media")
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("viewer_share_button")
                                )
                            }

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassIconButton(
                                    icon = if (currentPhoto.isFavorite) {
                                        Icons.Filled.Favorite
                                    } else {
                                        Icons.Outlined.FavoriteBorder
                                    },
                                    contentDescription = stringResource(R.string.action_favorite),
                                    hazeState = null,
                                    isActive = currentPhoto.isFavorite,
                                    activeColor = PrismRose,
                                    iconTint = if (currentPhoto.isFavorite) PrismRose else null,
                                    buttonSize = buttonSize,
                                    iconSize = iconSize,
                                    onClick = {
                                        videoPlaybackState.notifyInteraction()
                                        onToggleFavorite(currentPhoto)
                                    },
                                    modifier = Modifier.testTag("viewer_favorite_button")
                                )
                            }

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassIconButton(
                                    icon = Icons.Outlined.Info,
                                    contentDescription = stringResource(R.string.action_info),
                                    hazeState = null,
                                    isActive = isInfoSheetVisible,
                                    activeColor = PrismCyan,
                                    buttonSize = buttonSize,
                                    iconSize = iconSize,
                                    onClick = {
                                        videoPlaybackState.notifyInteraction()
                                        onToggleInfoSheet(!isInfoSheetVisible)
                                    },
                                    modifier = Modifier.testTag("viewer_info_button")
                                )
                            }

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassIconButton(
                                    icon = Icons.Outlined.Tune,
                                    contentDescription = stringResource(R.string.action_settings),
                                    hazeState = null,
                                    buttonSize = buttonSize,
                                    iconSize = iconSize,
                                    onClick = {
                                        videoPlaybackState.notifyInteraction()
                                        onOpenSettings()
                                    },
                                    modifier = Modifier.testTag("viewer_settings_button")
                                )
                            }

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassIconButton(
                                    icon = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    hazeState = null,
                                    activeColor = PrismRose,
                                    iconTint = PrismRose,
                                    buttonSize = buttonSize,
                                    iconSize = iconSize,
                                    onClick = {
                                        videoPlaybackState.notifyInteraction()
                                        showDeleteConfirm = true
                                    },
                                    modifier = Modifier.testTag("viewer_delete_button")
                                )
                            }
                        }
                    }
                }
            }

            if (isInfoSheetVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.36f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onToggleInfoSheet(false) }
                        )
                        .testTag("photo_info_dismiss_scrim"),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    GlassPopupReveal(
                        visible = true,
                        initialScale = 0.95f,
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .widthIn(max = 520.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    ) {
                        PhotoInfoGlassSheet(
                            photo = currentPhoto,
                            palette = currentPalette,
                            hazeState = viewerHazeState,
                            onClose = { onToggleInfoSheet(false) }
                        )
                    }
                }
            }

            if (showDeleteConfirm) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.50f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showDeleteConfirm = false }
                        )
                        .testTag("delete_confirm_scrim"),
                    contentAlignment = Alignment.Center
                ) {
                    GlassPopupReveal(
                        visible = true,
                        initialScale = 0.94f
                    ) {
                        GlassSurface(
                            hazeState = viewerHazeState,
                            shape = RoundedCornerShape(30.dp),
                            cornerRadiusDp = 30.dp,
                            blurRadius = 24.dp,
                            tintOverride = if (glassColors.isDark) Color(0xD112141A) else null,
                            accentGlowColor = PrismRose,
                            borderWidth = 0.5.dp,
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .fillMaxWidth()
                            .widthIn(max = 400.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .testTag("delete_confirm_dialog")
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.delete_confirm_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = glassColors.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.delete_confirm_message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glassColors.textSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                            ) {
                                GlassButton(
                                    onClick = { showDeleteConfirm = false },
                                    hazeState = null,
                                    modifier = Modifier.testTag("delete_cancel_button")
                                ) {
                                    Text(text = stringResource(R.string.cancel_button))
                                }
                                GlassButton(
                                    onClick = {
                                        showDeleteConfirm = false
                                        onDeletePhoto(currentPhoto)
                                    },
                                    isSelected = true,
                                    accentColor = PrismRose,
                                    hazeState = null,
                                    modifier = Modifier.testTag("delete_confirm_button")
                                ) {
                                    Text(text = stringResource(R.string.delete_confirm_button))
                                }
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
 * Isolated leaf composable for the viewer's soft ambient radial aura so spring color transitions
 * never recompose PageCurlPager, GlassVideoPlayerSurface, or Haze blur overlays.
 */
@Composable
private fun ViewerAmbientBackdrop(
    dominant: Color,
    vibrant: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val ambientDominant by animateColorAsState(
        targetValue = dominant,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "viewer_ambient_dominant"
    )
    val ambientVibrant by animateColorAsState(
        targetValue = vibrant,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "viewer_ambient_vibrant"
    )
    Box(
        modifier = modifier.drawWithCache {
            val topGlow = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to ambientDominant.copy(alpha = if (isDark) 0.36f else 0.22f),
                    0.5f to ambientDominant.copy(alpha = if (isDark) 0.14f else 0.08f),
                    1.0f to Color.Transparent
                ),
                center = Offset(size.width * 0.25f, size.height * 0.22f),
                radius = size.width * 1.6f
            )
            val bottomGlow = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to ambientVibrant.copy(alpha = if (isDark) 0.30f else 0.18f),
                    0.5f to ambientVibrant.copy(alpha = if (isDark) 0.12f else 0.06f),
                    1.0f to Color.Transparent
                ),
                center = Offset(size.width * 0.78f, size.height * 0.78f),
                radius = size.width * 1.6f
            )
            onDrawBehind {
                drawCircle(brush = topGlow)
                drawCircle(brush = bottomGlow)
            }
        }
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun PhotoInfoGlassSheet(
    photo: PhotoItem,
    palette: PhotoPalette,
    hazeState: HazeState,
    onClose: () -> Unit
) {
    val glassColors = LocalGlassColors.current
    val formattedDate = remember(photo.dateTakenMillis) {
        SimpleDateFormat("EEE, MMM d, yyyy • h:mm a", Locale.US)
            .format(Date(photo.dateTakenMillis))
    }

    GlassSurface(
        hazeState = hazeState,
        shape = RoundedCornerShape(32.dp),
        cornerRadiusDp = 32.dp,
        blurRadius = 20.dp,
        accentGlowColor = palette.dominant,
        shadowElevation = 24.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("photo_info_glass_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(glassColors.textSecondary.copy(alpha = 0.45f))
                    .align(Alignment.CenterHorizontally)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.info_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = glassColors.textPrimary
                    )
                    Text(
                        text = photo.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.dominant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                GlassButton(
                    onClick = onClose,
                    hazeState = null,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MetadataRow(
                    label = stringResource(R.string.info_date),
                    value = formattedDate
                )
                MetadataRow(
                    label = stringResource(R.string.info_resolution),
                    value = "${photo.resolutionText} (${photo.mimeType.uppercase(Locale.US)})"
                )
                if (photo.isVideo) {
                    MetadataRow(
                        label = "Duration",
                        value = photo.formattedDuration
                    )
                }
                MetadataRow(
                    label = stringResource(R.string.info_size),
                    value = photo.formattedSize
                )
                MetadataRow(
                    label = stringResource(R.string.info_album),
                    value = photo.bucketName
                )
                MetadataRow(
                    label = stringResource(R.string.info_path),
                    value = photo.relativePath + photo.title
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.info_palette),
                    style = MaterialTheme.typography.labelLarge,
                    color = glassColors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    palette.swatches.forEach { swatchColor ->
                        val hexCode = remember(swatchColor) {
                            val r = (swatchColor.red * 255).toInt()
                            val g = (swatchColor.green * 255).toInt()
                            val b = (swatchColor.blue * 255).toInt()
                            String.format(Locale.US, "#%02X%02X%02X", r, g, b)
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = 1.5.dp,
                                        color = Color.White.copy(alpha = 0.65f),
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = hexCode,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = glassColors.textSecondary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataRow(
    label: String,
    value: String
) {
    val glassColors = LocalGlassColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = glassColors.textSecondary,
            modifier = Modifier.width(108.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = glassColors.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}
