package com.example.ui.screens

import android.app.Activity
import android.app.WallpaperManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.domain.model.ExifMetadata
import com.example.domain.model.PhotoItem
import com.example.domain.model.PhotoPalette
import com.example.domain.model.ViewerTransitionStyle
import com.example.ui.components.BatchDeleteConfirmDialog
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassPopupReveal
import com.example.ui.components.GlassSurface
import com.example.ui.components.GlassVideoControlsOverlay
import com.example.ui.components.GlassVideoPlayerSurface
import com.example.ui.components.OverflowMenuItemRow
import com.example.ui.components.PageCurlPager
import com.example.ui.components.RenameInputDialog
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
    loadExifMetadata: suspend (PhotoItem) -> ExifMetadata = { ExifMetadata() },
    onIndexChanged: (Int) -> Unit,
    onBack: () -> Unit,
    onToggleFavorite: (PhotoItem) -> Unit,
    onDeletePhoto: (PhotoItem, moveToTrash: Boolean) -> Unit,
    onToggleInfoSheet: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onEditPhoto: (PhotoItem) -> Unit = {},
    onRenamePhoto: (PhotoItem, newBaseName: String) -> Unit = { _, _ -> },
    onLockToVault: (PhotoItem) -> Unit = {},
    isInPictureInPictureMode: Boolean = false,
    onEnterVideoPip: (width: Int, height: Int) -> Boolean = { _, _ -> false },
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
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var isPageTurnActive by remember { mutableStateOf(false) }
    var isVideoMuted by remember { mutableStateOf(false) }
    var verticalDismissOffsetPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }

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
            showRenameDialog -> showRenameDialog = false
            showOverflowMenu -> showOverflowMenu = false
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
            !showDeleteConfirm &&
            !showOverflowMenu &&
            !showRenameDialog
        ) {
            delay(3_200L)
            controlsVisible = false
        }
    }

    val dismissFraction = (kotlin.math.abs(verticalDismissOffsetPx) / 600f).coerceIn(0f, 1f)
    val baseViewerBg = if (isVideoFullscreen || glassColors.isDark) Color.Black else Color.White
    val viewerBackgroundColor = baseViewerBg.copy(alpha = 1f - dismissFraction * 0.65f)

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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = verticalDismissOffsetPx
                        val scale = (1f - dismissFraction * 0.14f).coerceIn(0.86f, 1f)
                        scaleX = scale
                        scaleY = scale
                    }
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
                    onVerticalDismissOffsetChanged = { offsetY ->
                        if (!isVideoFullscreen && !isInfoSheetVisible && !showDeleteConfirm) {
                            verticalDismissOffsetPx = offsetY
                        }
                    },
                    onSwipeDismiss = {
                        if (!isVideoFullscreen && !isInfoSheetVisible && !showDeleteConfirm) {
                            onBack()
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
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

                if (currentPhoto.isGif && !currentPhoto.isVideo && !isPageTurnActive) {
                    val gifRequest = remember(currentPhoto.uriString, currentPhoto.sampleDrawableRes) {
                        ImageRequest.Builder(context)
                            .data(currentPhoto.sampleDrawableRes ?: Uri.parse(currentPhoto.uriString))
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = gifRequest,
                        contentDescription = currentPhoto.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("viewer_animated_gif")
                    )
                }

                if (currentPhoto.isVideo) {
                    GlassVideoPlayerSurface(
                        video = currentPhoto,
                        playbackState = videoPlaybackState,
                        isPageTurnActive = isPageTurnActive,
                        isMuted = isVideoMuted,
                        isInPictureInPictureMode = isInPictureInPictureMode,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Floating Apple Liquid Glass Video Transport, Aspect Ratio & Fullscreen Controls
            if (currentPhoto.isVideo && !isPageTurnActive && !isInfoSheetVisible && !showDeleteConfirm && !isInPictureInPictureMode) {
                GlassVideoControlsOverlay(
                    videoTitle = currentPhoto.title,
                    playbackState = videoPlaybackState,
                    isMuted = isVideoMuted,
                    controlsVisible = controlsVisible,
                    accentColor = currentPalette.dominant,
                    hazeState = viewerHazeState,
                    isInPictureInPictureMode = isInPictureInPictureMode,
                    onEnterPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !currentPhoto.isSample) {
                        {
                            onEnterVideoPip(videoPlaybackState.videoWidth, videoPlaybackState.videoHeight)
                        }
                    } else null,
                    onToggleMute = { isVideoMuted = !isVideoMuted },
                    onDismissControlsAfterRatioPick = {
                        if (videoPlaybackState.isPlaying) {
                            controlsVisible = false
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Bottom Floating Action Toolbar — hidden in Fullscreen video mode, PiP, or while Aspect Ratio menu is open
            val showBottomToolbar = controlsVisible &&
                !isInfoSheetVisible &&
                !isInPictureInPictureMode &&
                !videoPlaybackState.isScrubbing &&
                !videoPlaybackState.isAspectMenuOpen &&
                !isVideoFullscreen

            if (showBottomToolbar) {
                GlassSurface(
                    hazeState = null,
                    shape = RoundedCornerShape(12.dp),
                    cornerRadiusDp = 12.dp,
                    tintOverride = if (glassColors.isDark) Color(0xE6141414) else Color(0xF2FFFFFF),
                    accentGlowColor = null,
                    shadowElevation = 0.dp,
                    borderWidth = 0.5.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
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

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassIconButton(
                                    icon = Icons.Filled.MoreVert,
                                    contentDescription = "More actions",
                                    hazeState = null,
                                    isActive = showOverflowMenu,
                                    buttonSize = buttonSize,
                                    iconSize = iconSize,
                                    onClick = {
                                        videoPlaybackState.notifyInteraction()
                                        showOverflowMenu = true
                                    },
                                    modifier = Modifier.testTag("viewer_overflow_button")
                                )

                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                    modifier = Modifier.background(
                                        if (glassColors.isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(min = 210.dp)
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        if (!currentPhoto.isSample) {
                                            OverflowMenuItemRow(
                                                icon = Icons.Outlined.Edit,
                                                label = if (currentPhoto.isVideo) "Trim video" else "Edit",
                                                testTag = "viewer_menu_edit",
                                                onClick = {
                                                    showOverflowMenu = false
                                                    onEditPhoto(currentPhoto)
                                                }
                                            )
                                            OverflowMenuItemRow(
                                                icon = Icons.Outlined.OpenInNew,
                                                label = "Open with",
                                                testTag = "viewer_menu_open_with",
                                                onClick = {
                                                    showOverflowMenu = false
                                                    runCatching {
                                                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                                            setDataAndType(
                                                                Uri.parse(currentPhoto.uriString),
                                                                currentPhoto.mimeType
                                                            )
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                        context.startActivity(
                                                            Intent.createChooser(viewIntent, "Open with")
                                                        )
                                                    }
                                                }
                                            )
                                            if (!currentPhoto.isVideo) {
                                                OverflowMenuItemRow(
                                                    icon = Icons.Outlined.Wallpaper,
                                                    label = "Set as wallpaper",
                                                    testTag = "viewer_menu_wallpaper",
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        val mediaUri = Uri.parse(currentPhoto.uriString)
                                                        runCatching {
                                                            val wm = WallpaperManager.getInstance(context)
                                                            val cropIntent = wm.getCropAndSetWallpaperIntent(mediaUri)
                                                            cropIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                            context.startActivity(cropIntent)
                                                        }.onFailure {
                                                            runCatching {
                                                                val attach = Intent(Intent.ACTION_ATTACH_DATA).apply {
                                                                    setDataAndType(mediaUri, currentPhoto.mimeType)
                                                                    putExtra("mimeType", currentPhoto.mimeType)
                                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                                }
                                                                context.startActivity(
                                                                    Intent.createChooser(attach, "Set as wallpaper")
                                                                )
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                            OverflowMenuItemRow(
                                                icon = Icons.Outlined.DriveFileRenameOutline,
                                                label = "Rename",
                                                testTag = "viewer_menu_rename",
                                                onClick = {
                                                    showOverflowMenu = false
                                                    showRenameDialog = true
                                                }
                                            )
                                            OverflowMenuItemRow(
                                                icon = Icons.Outlined.Lock,
                                                label = "Lock to Vault",
                                                testTag = "viewer_menu_lock_vault",
                                                onClick = {
                                                    showOverflowMenu = false
                                                    onLockToVault(currentPhoto)
                                                }
                                            )
                                            if (currentPhoto.isVideo && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                OverflowMenuItemRow(
                                                    icon = Icons.Outlined.PictureInPictureAlt,
                                                    label = "Picture-in-Picture",
                                                    testTag = "viewer_menu_pip",
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        onEnterVideoPip(
                                                            videoPlaybackState.videoWidth,
                                                            videoPlaybackState.videoHeight
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                        OverflowMenuItemRow(
                                            icon = Icons.Outlined.Info,
                                            label = "Details",
                                            testTag = "viewer_menu_details",
                                            onClick = {
                                                showOverflowMenu = false
                                                onToggleInfoSheet(true)
                                            }
                                        )
                                        OverflowMenuItemRow(
                                            icon = Icons.Outlined.Tune,
                                            label = "Settings",
                                            testTag = "viewer_menu_settings",
                                            onClick = {
                                                showOverflowMenu = false
                                                onOpenSettings()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isInfoSheetVisible && !isInPictureInPictureMode) {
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
                            loadExifMetadata = loadExifMetadata,
                            hazeState = viewerHazeState,
                            onClose = { onToggleInfoSheet(false) }
                        )
                    }
                }
            }

            if (showDeleteConfirm && !isInPictureInPictureMode) {
                BatchDeleteConfirmDialog(
                    selectedCount = 1,
                    onMoveToTrash = {
                        showDeleteConfirm = false
                        onDeletePhoto(currentPhoto, true)
                    },
                    onDeletePermanently = {
                        showDeleteConfirm = false
                        onDeletePhoto(currentPhoto, false)
                    },
                    onDismiss = { showDeleteConfirm = false }
                )
            }

            if (showRenameDialog && !isInPictureInPictureMode) {
                val dotIdx = currentPhoto.title.lastIndexOf('.')
                val baseName = if (dotIdx > 0) currentPhoto.title.substring(0, dotIdx) else currentPhoto.title
                val ext = if (dotIdx > 0) currentPhoto.title.substring(dotIdx) else ""
                RenameInputDialog(
                    title = "Rename file",
                    initialValue = baseName,
                    extensionHint = ext,
                    confirmLabel = "Rename",
                    onConfirm = { newBase ->
                        showRenameDialog = false
                        onRenamePhoto(currentPhoto, newBase)
                    },
                    onDismiss = { showRenameDialog = false }
                )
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
    loadExifMetadata: suspend (PhotoItem) -> ExifMetadata,
    hazeState: HazeState,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val glassColors = LocalGlassColors.current
    val formattedDate = remember(photo.dateTakenMillis) {
        SimpleDateFormat("EEE, MMM d, yyyy • h:mm a", Locale.US)
            .format(Date(photo.dateTakenMillis))
    }
    var exif by remember(photo.stableKey) { mutableStateOf<ExifMetadata?>(null) }
    LaunchedEffect(photo.stableKey) {
        exif = loadExifMetadata(photo)
    }

    GlassSurface(
        hazeState = null,
        shape = RoundedCornerShape(12.dp),
        cornerRadiusDp = 12.dp,
        tintOverride = if (glassColors.isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF),
        accentGlowColor = null,
        shadowElevation = 2.dp,
        borderWidth = 0.5.dp,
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
                if (photo.hasValidResolution) {
                    MetadataRow(
                        label = stringResource(R.string.info_resolution),
                        value = "${photo.resolutionText} (${photo.mimeType.uppercase(Locale.US)})"
                    )
                } else {
                    MetadataRow(
                        label = "Format",
                        value = photo.mimeType.uppercase(Locale.US)
                    )
                }
                if (photo.isVideo && photo.durationMs > 0L) {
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

                val loadedExif = exif
                if (loadedExif != null && (loadedExif.hasAnyCameraInfo || loadedExif.hasLocation)) {
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = glassColors.textSecondary.copy(alpha = 0.22f),
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                    loadedExif.cameraMakeModel?.let {
                        MetadataRow(label = "Camera", value = it)
                    }
                    val lensLine = listOfNotNull(
                        loadedExif.focalLength,
                        loadedExif.aperture,
                        loadedExif.shutterSpeed,
                        loadedExif.iso
                    ).joinToString(" • ")
                    if (lensLine.isNotEmpty()) {
                        MetadataRow(label = "Exposure", value = lensLine)
                    }
                    loadedExif.flashStatus?.let {
                        MetadataRow(label = "Flash", value = it)
                    }
                    if (loadedExif.hasLocation) {
                        val lat = loadedExif.latitude!!
                        val lng = loadedExif.longitude!!
                        val coords = String.format(Locale.US, "%.5f, %.5f", lat, lng)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    runCatching {
                                        val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng")
                                        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                    }
                                }
                                .padding(vertical = 2.dp)
                                .testTag("info_gps_row"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "Location",
                                style = MaterialTheme.typography.bodySmall,
                                color = glassColors.textSecondary,
                                modifier = Modifier.width(108.dp)
                            )
                            Text(
                                text = coords,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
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
