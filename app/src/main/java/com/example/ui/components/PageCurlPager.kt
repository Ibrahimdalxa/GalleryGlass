package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import com.example.domain.model.PhotoItem
import com.example.domain.model.ViewerTransitionStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Pre-allocated reusable drawing primitives and unit-space Shaders for 120fps `PageCurlPager`
 * rendering with zero per-frame object allocations and zero HWUI shader churn.
 */
private class PageCurlRenderState {
    val flatPageClipPath = Path()
    val backOfPagePath = Path()
    val shadowPolygonPath = Path()
    val cylinderBandPath = Path()

    val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val backTintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(66, 242, 239, 230)
        style = Paint.Style.FILL
    }
    val paperGrainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(22, 15, 23, 42)
        strokeWidth = 1.5f
        style = Paint.Style.STROKE
    }
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    val frontCylinderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    val backCylinderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    val spineCreasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = android.graphics.Color.argb(95, 255, 255, 255)
    }

    // Unit-space [0..1] LinearGradients positioned every frame via setLocalMatrix (0 allocations/frame)
    val shadowShader = LinearGradient(
        0f, 0f, 1f, 0f,
        intArrayOf(
            android.graphics.Color.argb(180, 2, 6, 18),
            android.graphics.Color.argb(76, 2, 6, 18),
            android.graphics.Color.TRANSPARENT
        ),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP
    )

    val frontCylinderShader = LinearGradient(
        0f, 0f, 1f, 0f,
        intArrayOf(
            android.graphics.Color.TRANSPARENT,
            android.graphics.Color.argb(34, 255, 255, 255),
            android.graphics.Color.argb(92, 0, 0, 0)
        ),
        floatArrayOf(0f, 0.62f, 1f),
        Shader.TileMode.CLAMP
    )

    val backCylinderShader = LinearGradient(
        0f, 0f, 1f, 0f,
        intArrayOf(
            android.graphics.Color.argb(96, 10, 15, 30),
            android.graphics.Color.argb(115, 255, 255, 255),
            android.graphics.Color.argb(30, 255, 255, 255),
            android.graphics.Color.argb(120, 10, 15, 30)
        ),
        floatArrayOf(0f, 0.28f, 0.72f, 1f),
        Shader.TileMode.CLAMP
    )

    val shaderMatrix = Matrix()
    val reflectMatrix = Matrix()
    val dstRect = RectF()

    // Lightweight 14x4 cylindrical bend mesh (112 triangles vs 576, no slow vertex-color path)
    val meshCols = 14
    val meshRows = 4
    val meshVerts = FloatArray((meshCols + 1) * (meshRows + 1) * 2)

    init {
        shadowPaint.shader = shadowShader
        frontCylinderPaint.shader = frontCylinderShader
        backCylinderPaint.shader = backCylinderShader
    }
}

/**
 * High-performance Reusable Book Page-Turn Pager (`PageCurlPager`).
 *
 * Engineered for 120fps fluid swiping and zero previous-photo flash:
 * - Synchronous LruCache hydration on frame 0 + parallel neighbor prefetching (`±1`, `±2`).
 * - Atomic in-memory bitmap promotion (`next -> current`, `current -> prev`) BEFORE resetting
 *   curl progress to `0f` so the previous photo can never flash back after a slide completes.
 * - Persistent `pointerInput(Unit)` gesture pipeline (never torn down across page turns) with
 *   direct zero-allocation drag tracking during touch moves.
 * - Pre-allocated unit-space shaders transformed with `Matrix` and a fast `14×4` cylindrical mesh
 *   (no per-frame `LinearGradient` allocations or slow vertex-color shader pipelines).
 */
@Composable
fun PageCurlPager(
    photos: List<PhotoItem>,
    currentIndex: Int,
    transitionStyle: ViewerTransitionStyle,
    hapticEnabled: Boolean,
    loadBitmapForPhoto: suspend (PhotoItem) -> Bitmap,
    onIndexChanged: (Int) -> Unit,
    onSingleTapCenter: () -> Unit,
    modifier: Modifier = Modifier,
    getCachedBitmapForPhoto: (PhotoItem) -> Bitmap? = { null },
    enableZoom: Boolean = true,
    enablePageTurn: Boolean = true,
    onTurnActiveChanged: (Boolean) -> Unit = {},
    onVerticalDismissOffsetChanged: (Float) -> Unit = {},
    onSwipeDismiss: () -> Unit = {}
) {
    if (photos.isEmpty()) return

    val safeIndex = currentIndex.coerceIn(0, photos.lastIndex)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val renderState = remember { PageCurlRenderState() }

    val currentIndexState by rememberUpdatedState(safeIndex)
    val photosState by rememberUpdatedState(photos)
    val onIndexChangedState by rememberUpdatedState(onIndexChanged)
    val onSingleTapCenterState by rememberUpdatedState(onSingleTapCenter)
    val loadBitmapState by rememberUpdatedState(loadBitmapForPhoto)
    val getCachedBitmapState by rememberUpdatedState(getCachedBitmapForPhoto)
    val enableZoomState by rememberUpdatedState(enableZoom)
    val enablePageTurnState by rememberUpdatedState(enablePageTurn)
    val hapticEnabledState by rememberUpdatedState(hapticEnabled)
    val onVerticalDismissOffsetState by rememberUpdatedState(onVerticalDismissOffsetChanged)
    val onSwipeDismissState by rememberUpdatedState(onSwipeDismiss)

    val currPhoto = photos.getOrNull(safeIndex)
    val nextPhoto = photos.getOrNull(safeIndex + 1)
    val prevPhoto = photos.getOrNull(safeIndex - 1)
    val twoAheadPhoto = photos.getOrNull(safeIndex + 2)
    val twoBehindPhoto = photos.getOrNull(safeIndex - 2)

    // Key-paired bitmaps hydrated synchronously from LruCache so the very first frame never blanks
    var currentBitmapKey by remember { mutableStateOf(currPhoto?.stableKey) }
    var currentBitmap by remember { mutableStateOf(currPhoto?.let { getCachedBitmapForPhoto(it) }) }

    var nextBitmapKey by remember { mutableStateOf(nextPhoto?.stableKey) }
    var nextBitmap by remember { mutableStateOf(nextPhoto?.let { getCachedBitmapForPhoto(it) }) }

    var prevBitmapKey by remember { mutableStateOf(prevPhoto?.stableKey) }
    var prevBitmap by remember { mutableStateOf(prevPhoto?.let { getCachedBitmapForPhoto(it) }) }

    // Synchronize missing slots in parallel without ever overwriting an atomically-promoted bitmap
    LaunchedEffect(
        currPhoto?.stableKey,
        nextPhoto?.stableKey,
        prevPhoto?.stableKey,
        twoAheadPhoto?.stableKey,
        twoBehindPhoto?.stableKey
    ) {
        if (currPhoto == null) {
            currentBitmap = null
            currentBitmapKey = null
        } else if (currentBitmapKey != currPhoto.stableKey || currentBitmap == null || currentBitmap?.isRecycled == true) {
            val cached = getCachedBitmapState(currPhoto)
            if (cached != null) {
                currentBitmap = cached
                currentBitmapKey = currPhoto.stableKey
            } else {
                val targetKey = currPhoto.stableKey
                val loaded = loadBitmapState(currPhoto)
                if (photosState.getOrNull(currentIndexState)?.stableKey == targetKey) {
                    currentBitmap = loaded
                    currentBitmapKey = targetKey
                }
            }
        }

        if (nextPhoto == null) {
            nextBitmap = null
            nextBitmapKey = null
        } else if (nextBitmapKey != nextPhoto.stableKey || nextBitmap == null || nextBitmap?.isRecycled == true) {
            val cached = getCachedBitmapState(nextPhoto)
            if (cached != null) {
                nextBitmap = cached
                nextBitmapKey = nextPhoto.stableKey
            } else {
                val targetKey = nextPhoto.stableKey
                nextBitmap = null
                nextBitmapKey = null
                launch {
                    val loaded = runCatching { loadBitmapState(nextPhoto) }.getOrNull() ?: return@launch
                    if (photosState.getOrNull(currentIndexState + 1)?.stableKey == targetKey) {
                        nextBitmap = loaded
                        nextBitmapKey = targetKey
                    }
                }
            }
        }

        if (prevPhoto == null) {
            prevBitmap = null
            prevBitmapKey = null
        } else if (prevBitmapKey != prevPhoto.stableKey || prevBitmap == null || prevBitmap?.isRecycled == true) {
            val cached = getCachedBitmapState(prevPhoto)
            if (cached != null) {
                prevBitmap = cached
                prevBitmapKey = prevPhoto.stableKey
            } else {
                val targetKey = prevPhoto.stableKey
                prevBitmap = null
                prevBitmapKey = null
                launch {
                    val loaded = runCatching { loadBitmapState(prevPhoto) }.getOrNull() ?: return@launch
                    if (photosState.getOrNull(currentIndexState - 1)?.stableKey == targetKey) {
                        prevBitmap = loaded
                        prevBitmapKey = targetKey
                    }
                }
            }
        }

        // Pre-warm ±2 pages in background concurrently (non-blocking)
        if (twoAheadPhoto != null && getCachedBitmapState(twoAheadPhoto) == null) {
            launch { runCatching { loadBitmapState(twoAheadPhoto) } }
        }
        if (twoBehindPhoto != null && getCachedBitmapState(twoBehindPhoto) == null) {
            launch { runCatching { loadBitmapState(twoBehindPhoto) } }
        }
    }

    // Zoom & pan state (pinch-to-zoom and double-tap zoom)
    val zoomScale = remember { Animatable(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val isZoomed = zoomScale.value > 1.04f

    LaunchedEffect(safeIndex) {
        if (zoomScale.value != 1f) zoomScale.snapTo(1f)
        if (panOffset != Offset.Zero) panOffset = Offset.Zero
    }

    // Dual-mode turn progress:
    // - While finger is dragging (`isFingerDragging == true`), `liveDragProgress` updates
    //   synchronously inside pointerInput with zero coroutine spawns (locked 1:1 to 120Hz touch).
    // - After lift, `settleAnimatable` smoothly animates to 1f (commit) or 0f (snap-back).
    var isFingerDragging by remember { mutableStateOf(false) }
    var liveDragProgress by remember { mutableFloatStateOf(0f) }
    val settleAnimatable = remember { Animatable(0f) }
    var turnDirection by remember { mutableIntStateOf(0) }
    var activeSettleJob by remember { mutableStateOf<Job?>(null) }

    // Effective index tracked locally so rapid consecutive swipes never race ViewModel roundtrips
    var localLogicalIndex by remember { mutableIntStateOf(safeIndex) }
    LaunchedEffect(safeIndex) {
        if (turnDirection == 0 && activeSettleJob?.isActive != true) {
            localLogicalIndex = safeIndex
        }
    }

    LaunchedEffect(turnDirection != 0) {
        onTurnActiveChanged(turnDirection != 0)
    }

    var curlTouchYRatio by remember { mutableFloatStateOf(0.55f) }
    var canvasWidth by remember { mutableFloatStateOf(1080f) }
    var canvasHeight by remember { mutableFloatStateOf(1920f) }

    fun triggerTurnCompleteHaptic() {
        if (hapticEnabledState) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    /**
     * Atomically shifts already-decoded neighbor bitmaps into `currentBitmap` BEFORE resetting
     * turn progress to `0f`, guaranteeing the previous photo can NEVER flash back on screen.
     */
    suspend fun commitTurnAtomically(fromIndex: Int, direction: Int) {
        val list = photosState
        val newIndex = (fromIndex + direction).coerceIn(0, list.lastIndex)
        val newPhoto = list.getOrNull(newIndex) ?: return

        val promoted = when (direction) {
            +1 -> nextBitmap?.takeIf { nextBitmapKey == newPhoto.stableKey && !it.isRecycled }
            -1 -> prevBitmap?.takeIf { prevBitmapKey == newPhoto.stableKey && !it.isRecycled }
            else -> null
        } ?: getCachedBitmapState(newPhoto) ?: runCatching { loadBitmapState(newPhoto) }.getOrNull()

        val oldCurrBmp = currentBitmap
        val oldCurrKey = currentBitmapKey

        if (direction == +1) {
            prevBitmap = oldCurrBmp
            prevBitmapKey = oldCurrKey
            if (promoted != null) {
                currentBitmap = promoted
                currentBitmapKey = newPhoto.stableKey
            }
            val upcomingNext = list.getOrNull(newIndex + 1)
            nextBitmap = upcomingNext?.let { getCachedBitmapState(it) }
            nextBitmapKey = if (nextBitmap != null) upcomingNext?.stableKey else null
        } else {
            nextBitmap = oldCurrBmp
            nextBitmapKey = oldCurrKey
            if (promoted != null) {
                currentBitmap = promoted
                currentBitmapKey = newPhoto.stableKey
            }
            val upcomingPrev = list.getOrNull(newIndex - 1)
            prevBitmap = upcomingPrev?.let { getCachedBitmapState(it) }
            prevBitmapKey = if (prevBitmap != null) upcomingPrev?.stableKey else null
        }

        localLogicalIndex = newIndex
        onIndexChangedState(newIndex)

        // Reset curl state ONLY AFTER currentBitmap already displays newPhoto!
        liveDragProgress = 0f
        settleAnimatable.snapTo(0f)
        turnDirection = 0
        triggerTurnCompleteHaptic()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("page_curl_pager")
            // Persistent tap detector (keyed on Unit so page changes never cancel touch handling)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        if (!enableZoomState) return@detectTapGestures
                        scope.launch {
                            if (zoomScale.value > 1.05f) {
                                zoomScale.animateTo(
                                    1f,
                                    spring(stiffness = Spring.StiffnessMediumLow)
                                )
                                panOffset = Offset.Zero
                            } else {
                                val targetScale = 2.6f
                                val center = Offset(size.width / 2f, size.height / 2f)
                                panOffset = (center - tapOffset) * (targetScale - 1f) * 0.5f
                                zoomScale.animateTo(
                                    targetScale,
                                    spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    },
                    onTap = {
                        onSingleTapCenterState()
                    }
                )
            }
            // Persistent unified gesture pipeline (keyed on Unit so rapid consecutive swipes never drop)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)

                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(firstDown.uptimeMillis, firstDown.position)

                    var isDraggingCurl = false
                    var isDraggingDismiss = false
                    var accumulatedDx = 0f
                    var accumulatedDy = 0f
                    val touchSlop = viewConfiguration.touchSlop
                    var dragBaseIndex = localLogicalIndex

                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }

                        if (enableZoomState && (pointerCount >= 2 || zoomScale.value > 1.04f)) {
                            if (isDraggingCurl) {
                                isDraggingCurl = false
                                isFingerDragging = false
                                val startP = liveDragProgress
                                activeSettleJob = scope.launch {
                                    settleAnimatable.snapTo(startP)
                                    settleAnimatable.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                    liveDragProgress = 0f
                                    turnDirection = 0
                                }
                            }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()

                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                val newScale = (zoomScale.value * zoomChange).coerceIn(1f, 4.2f)
                                scope.launch { zoomScale.snapTo(newScale) }

                                if (newScale > 1.02f) {
                                    val maxPanX = (size.width * (newScale - 1f)) / 2f
                                    val maxPanY = (size.height * (newScale - 1f)) / 2f
                                    panOffset = Offset(
                                        x = (panOffset.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                                        y = (panOffset.y + panChange.y).coerceIn(-maxPanY, maxPanY)
                                    )
                                } else {
                                    panOffset = Offset.Zero
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } else if (pointerCount == 1) {
                            val change: PointerInputChange = event.changes.first()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val deltaX = change.position.x - change.previousPosition.x
                            val deltaY = change.position.y - change.previousPosition.y
                            accumulatedDx += deltaX
                            accumulatedDy += deltaY

                            if (!isDraggingCurl && !isDraggingDismiss && enablePageTurnState && activeSettleJob?.isActive != true) {
                                if (abs(accumulatedDx) > touchSlop && abs(accumulatedDx) > abs(accumulatedDy) * 1.1f) {
                                    dragBaseIndex = localLogicalIndex
                                    val desiredDir = if (accumulatedDx < 0f) +1 else -1
                                    val canTurn = (desiredDir == +1 && dragBaseIndex < photosState.lastIndex) ||
                                        (desiredDir == -1 && dragBaseIndex > 0)
                                    if (canTurn) {
                                        isDraggingCurl = true
                                        isFingerDragging = true
                                        turnDirection = desiredDir
                                        curlTouchYRatio = (change.position.y / size.height.toFloat()).coerceIn(0.14f, 0.86f)
                                    }
                                } else if (
                                    zoomScale.value <= 1.04f &&
                                    abs(accumulatedDy) > touchSlop &&
                                    abs(accumulatedDy) > abs(accumulatedDx) * 1.35f
                                ) {
                                    isDraggingDismiss = true
                                }
                            }

                            if (isDraggingDismiss) {
                                change.consume()
                                onVerticalDismissOffsetState(accumulatedDy)
                            } else if (isDraggingCurl) {
                                change.consume()
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                curlTouchYRatio = (change.position.y / size.height.toFloat()).coerceIn(0.14f, 0.86f)

                                // Zero-allocation synchronous state write (no coroutine spawned per move!)
                                liveDragProgress = if (turnDirection == +1) {
                                    (-accumulatedDx / (width * 0.78f)).coerceIn(0.005f, 0.995f)
                                } else {
                                    (accumulatedDx / (width * 0.78f)).coerceIn(0.005f, 0.995f)
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (isDraggingDismiss) {
                        val velocityY = velocityTracker.calculateVelocity().y
                        val thresholdPx = size.height * 0.16f
                        if (abs(accumulatedDy) > thresholdPx || abs(velocityY) > 950f) {
                            if (hapticEnabledState) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onVerticalDismissOffsetState(0f)
                            onSwipeDismissState()
                        } else {
                            onVerticalDismissOffsetState(0f)
                        }
                    }

                    if (zoomScale.value < 1.04f && zoomScale.value != 1f) {
                        scope.launch {
                            zoomScale.animateTo(1f, spring())
                            panOffset = Offset.Zero
                        }
                    }

                    if (isDraggingCurl && turnDirection != 0) {
                        val velocityX = velocityTracker.calculateVelocity().x
                        val currentProg = liveDragProgress
                        val shouldComplete = when (turnDirection) {
                            +1 -> currentProg > 0.26f || velocityX < -520f
                            -1 -> currentProg > 0.26f || velocityX > 520f
                            else -> false
                        }
                        val committedDirection = turnDirection
                        val initialVel = (abs(velocityX) / canvasWidth.coerceAtLeast(1f)).coerceIn(0f, 8f)

                        activeSettleJob = scope.launch {
                            settleAnimatable.snapTo(currentProg)
                            isFingerDragging = false

                            if (shouldComplete) {
                                settleAnimatable.animateTo(
                                    targetValue = 1f,
                                    initialVelocity = initialVel,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                                commitTurnAtomically(dragBaseIndex, committedDirection)
                            } else {
                                settleAnimatable.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                                liveDragProgress = 0f
                                turnDirection = 0
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            canvasWidth = size.width
            canvasHeight = size.height

            val currBmp = currentBitmap?.takeIf { !it.isRecycled } ?: return@Canvas
            val progress = (if (isFingerDragging) liveDragProgress else settleAnimatable.value)
                .coerceIn(0f, 1f)
            val dir = turnDirection

            drawIntoCanvas { composeCanvas ->
                val nativeCanvas = composeCanvas.nativeCanvas

                if (isZoomed || dir == 0 || progress <= 0.001f) {
                    nativeCanvas.save()
                    if (isZoomed) {
                        nativeCanvas.translate(panOffset.x, panOffset.y)
                        nativeCanvas.scale(
                            zoomScale.value,
                            zoomScale.value,
                            size.width / 2f,
                            size.height / 2f
                        )
                    }
                    drawPageBitmapFitCenter(
                        canvas = nativeCanvas,
                        bitmap = currBmp,
                        canvasWidth = size.width,
                        canvasHeight = size.height,
                        state = renderState,
                        alpha = 255
                    )
                    nativeCanvas.restore()
                    return@drawIntoCanvas
                }

                val targetBmp = if (dir == +1) {
                    nextBitmap?.takeIf { !it.isRecycled }
                } else {
                    prevBitmap?.takeIf { !it.isRecycled }
                }

                when (transitionStyle) {
                    ViewerTransitionStyle.FADE -> {
                        if (targetBmp != null) {
                            drawPageBitmapFitCenter(
                                canvas = nativeCanvas,
                                bitmap = targetBmp,
                                canvasWidth = size.width,
                                canvasHeight = size.height,
                                state = renderState,
                                alpha = (progress * 255).toInt().coerceIn(0, 255)
                            )
                        }
                        drawPageBitmapFitCenter(
                            canvas = nativeCanvas,
                            bitmap = currBmp,
                            canvasWidth = size.width,
                            canvasHeight = size.height,
                            state = renderState,
                            alpha = ((1f - progress) * 255).toInt().coerceIn(0, 255)
                        )
                    }

                    ViewerTransitionStyle.SLIDE -> {
                        val slideOffset = if (dir == +1) {
                            -progress * size.width
                        } else {
                            progress * size.width
                        }
                        if (targetBmp != null) {
                            nativeCanvas.save()
                            val incomingOffset = if (dir == +1) {
                                size.width * (1f - progress) * 0.88f
                            } else {
                                -size.width * (1f - progress) * 0.88f
                            }
                            nativeCanvas.translate(incomingOffset, 0f)
                            drawPageBitmapFitCenter(
                                canvas = nativeCanvas,
                                bitmap = targetBmp,
                                canvasWidth = size.width,
                                canvasHeight = size.height,
                                state = renderState,
                                alpha = 255
                            )
                            nativeCanvas.restore()
                        }
                        nativeCanvas.save()
                        nativeCanvas.translate(slideOffset, 0f)
                        drawPageBitmapFitCenter(
                            canvas = nativeCanvas,
                            bitmap = currBmp,
                            canvasWidth = size.width,
                            canvasHeight = size.height,
                            state = renderState,
                            alpha = 255
                        )
                        nativeCanvas.restore()
                    }

                    ViewerTransitionStyle.BOOK_PAGE -> {
                        if (dir == +1) {
                            // Forward turn (right-to-left curl): underneath is Next photo; turning is Current
                            if (targetBmp != null) {
                                drawPageBitmapFitCenter(
                                    canvas = nativeCanvas,
                                    bitmap = targetBmp,
                                    canvasWidth = size.width,
                                    canvasHeight = size.height,
                                    state = renderState,
                                    alpha = 255
                                )
                            }
                            drawRealisticBookPageCurl(
                                canvas = nativeCanvas,
                                turningBitmap = currBmp,
                                canvasWidth = size.width,
                                canvasHeight = size.height,
                                curlProgress = progress,
                                touchYRatio = curlTouchYRatio,
                                state = renderState
                            )
                        } else {
                            // Backward turn (left-to-right uncurl): underneath is Current; Previous uncurls on top
                            drawPageBitmapFitCenter(
                                canvas = nativeCanvas,
                                bitmap = currBmp,
                                canvasWidth = size.width,
                                canvasHeight = size.height,
                                state = renderState,
                                alpha = 255
                            )
                            if (targetBmp != null) {
                                drawRealisticBookPageCurl(
                                    canvas = nativeCanvas,
                                    turningBitmap = targetBmp,
                                    canvasWidth = size.width,
                                    canvasHeight = size.height,
                                    curlProgress = (1f - progress).coerceIn(0.01f, 0.99f),
                                    touchYRatio = curlTouchYRatio,
                                    state = renderState
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Zero-allocation 120fps 3D book page curl renderer:
 * - Reuses unit-space `LinearGradient` shaders transformed by `Matrix` (no per-frame allocations).
 * - Uses a fast `14×4` cylindrical bend mesh with `colors = null` (avoids slow HWUI vertex-color path).
 * - Confines cylinder shading to a tight band polygon along the fold (no full-screen overdraw).
 */
private fun drawRealisticBookPageCurl(
    canvas: android.graphics.Canvas,
    turningBitmap: Bitmap,
    canvasWidth: Float,
    canvasHeight: Float,
    curlProgress: Float,
    touchYRatio: Float,
    state: PageCurlRenderState
) {
    val w = canvasWidth
    val h = canvasHeight

    val p = curlProgress.coerceIn(0.005f, 0.995f)
    val foldCenterX = w * (1f - p)

    val yDeviation = (touchYRatio - 0.5f) * 2f
    val envelope = sin(p * PI.toFloat())
    val tiltAngle = -yDeviation * 0.22f * envelope
    val tiltDegrees = Math.toDegrees(tiltAngle.toDouble()).toFloat()
    val tanTilt = kotlin.math.tan(tiltAngle)

    val halfH = h * 0.5f
    val foldTopX = (foldCenterX - halfH * tanTilt).coerceIn(-w * 0.25f, w * 1.25f)
    val foldBottomX = (foldCenterX + halfH * tanTilt).coerceIn(-w * 0.25f, w * 1.25f)

    val cylinderRadius = (w * 0.15f * envelope + w * 0.038f).coerceAtLeast(22f)

    // 1. Cast Shadow onto the underneath page (zero-allocation shader matrix)
    val shadowWidth = (cylinderRadius * 1.5f * (1f - p * 0.3f)).coerceAtLeast(18f)
    state.shadowPolygonPath.reset()
    state.shadowPolygonPath.moveTo(foldTopX, 0f)
    state.shadowPolygonPath.lineTo(foldTopX + shadowWidth, 0f)
    state.shadowPolygonPath.lineTo(foldBottomX + shadowWidth, h)
    state.shadowPolygonPath.lineTo(foldBottomX, h)
    state.shadowPolygonPath.close()

    state.shaderMatrix.reset()
    state.shaderMatrix.setScale(shadowWidth, 1f)
    state.shaderMatrix.postRotate(tiltDegrees)
    state.shaderMatrix.postTranslate(foldCenterX, halfH)
    state.shadowShader.setLocalMatrix(state.shaderMatrix)
    state.shadowPaint.alpha = (255f * envelope.coerceIn(0.18f, 1f)).toInt()
    canvas.drawPath(state.shadowPolygonPath, state.shadowPaint)

    // 2. Clipped front page with fast 14x4 cylindrical bend near the fold line
    state.flatPageClipPath.reset()
    state.flatPageClipPath.moveTo(0f, 0f)
    state.flatPageClipPath.lineTo(foldTopX, 0f)
    state.flatPageClipPath.lineTo(foldBottomX, h)
    state.flatPageClipPath.lineTo(0f, h)
    state.flatPageClipPath.close()

    canvas.save()
    canvas.clipPath(state.flatPageClipPath)
    drawCylindricalCurledBitmapMesh(
        canvas = canvas,
        bitmap = turningBitmap,
        canvasWidth = w,
        canvasHeight = h,
        foldTopX = foldTopX,
        foldBottomX = foldBottomX,
        cylinderRadius = cylinderRadius,
        state = state
    )

    // Tight band polygon for cylindrical shading right before the fold (avoids full-screen drawRect overdraw)
    val shadeBandW = cylinderRadius * 1.15f
    state.cylinderBandPath.reset()
    state.cylinderBandPath.moveTo(foldTopX - shadeBandW, 0f)
    state.cylinderBandPath.lineTo(foldTopX, 0f)
    state.cylinderBandPath.lineTo(foldBottomX, h)
    state.cylinderBandPath.lineTo(foldBottomX - shadeBandW, h)
    state.cylinderBandPath.close()

    state.shaderMatrix.reset()
    state.shaderMatrix.setScale(shadeBandW, 1f)
    state.shaderMatrix.postTranslate(-shadeBandW, 0f)
    state.shaderMatrix.postRotate(tiltDegrees)
    state.shaderMatrix.postTranslate(foldCenterX, halfH)
    state.frontCylinderShader.setLocalMatrix(state.shaderMatrix)
    canvas.drawPath(state.cylinderBandPath, state.frontCylinderPaint)
    canvas.restore()

    // 3. Curled back side of the lifted page
    val peeledDistance = (w - foldCenterX).coerceAtLeast(1f)
    val backFlapWidth = min(peeledDistance * 0.92f, cylinderRadius * 2.2f).coerceAtLeast(1f)
    val cos2Tilt = cos(tiltAngle * 2f)
    val flapTopRightX = foldTopX - backFlapWidth * cos2Tilt
    val flapBottomRightX = foldBottomX - backFlapWidth * cos2Tilt

    state.backOfPagePath.reset()
    state.backOfPagePath.moveTo(foldTopX, 0f)
    state.backOfPagePath.lineTo(foldBottomX, h)
    state.backOfPagePath.lineTo(flapBottomRightX, h)
    state.backOfPagePath.lineTo(flapTopRightX, 0f)
    state.backOfPagePath.close()

    canvas.save()
    canvas.clipPath(state.backOfPagePath)

    val dx = foldBottomX - foldTopX
    val lineAngleDeg = Math.toDegrees(atan2(h.toDouble(), dx.toDouble())).toFloat()

    canvas.save()
    state.reflectMatrix.reset()
    state.reflectMatrix.postTranslate(-foldTopX, 0f)
    state.reflectMatrix.postRotate(-lineAngleDeg)
    state.reflectMatrix.postScale(1f, -1f)
    state.reflectMatrix.postRotate(lineAngleDeg)
    state.reflectMatrix.postTranslate(foldTopX, 0f)
    canvas.concat(state.reflectMatrix)

    drawPageBitmapFitCenter(
        canvas = canvas,
        bitmap = turningBitmap,
        canvasWidth = w,
        canvasHeight = h,
        state = state,
        alpha = 185
    )
    canvas.restore()

    // Frosted paper tint on back of page
    canvas.drawPath(state.backOfPagePath, state.backTintPaint)

    // Subtle paper fiber lines (5 lightweight strokes)
    val steps = 5
    for (i in 1..steps) {
        val frac = i.toFloat() / (steps + 1)
        val lxTop = foldTopX + (flapTopRightX - foldTopX) * frac
        val lxBot = foldBottomX + (flapBottomRightX - foldBottomX) * frac
        canvas.drawLine(lxTop, 0f, lxBot, h, state.paperGrainPaint)
    }

    // 3D Cylindrical specular roll highlight across curled back (zero-allocation shader matrix)
    state.shaderMatrix.reset()
    state.shaderMatrix.setScale(-backFlapWidth, 1f)
    state.shaderMatrix.postRotate(tiltDegrees)
    state.shaderMatrix.postTranslate(foldCenterX, halfH)
    state.backCylinderShader.setLocalMatrix(state.shaderMatrix)
    canvas.drawPath(state.backOfPagePath, state.backCylinderPaint)
    canvas.restore()

    // 4. Crisp specular highlight along the fold crease
    canvas.drawLine(foldTopX, 0f, foldBottomX, h, state.spineCreasePaint)
}

/**
 * Lightweight 14×4 cylindrical vertex bend mesh (`colors = null`) for smooth 120fps HWUI rendering.
 */
private fun drawCylindricalCurledBitmapMesh(
    canvas: android.graphics.Canvas,
    bitmap: Bitmap,
    canvasWidth: Float,
    canvasHeight: Float,
    foldTopX: Float,
    foldBottomX: Float,
    cylinderRadius: Float,
    state: PageCurlRenderState
) {
    computeFitCenterBounds(
        bitmapWidth = bitmap.width,
        bitmapHeight = bitmap.height,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
        outRect = state.dstRect
    )

    val cols = state.meshCols
    val rows = state.meshRows
    val verts = state.meshVerts

    val left = state.dstRect.left
    val top = state.dstRect.top
    val width = state.dstRect.width()
    val height = state.dstRect.height()
    val invCanvasH = 1f / canvasHeight.coerceAtLeast(1f)
    val invCylinderR = 1f / cylinderRadius.coerceAtLeast(1f)
    val halfPiFactor = PI.toFloat() * 0.42f
    val foldDeltaX = foldBottomX - foldTopX

    var vertIdx = 0
    for (r in 0..rows) {
        val vRatio = r.toFloat() / rows
        val y = top + height * vRatio
        val screenYRatio = (y * invCanvasH).coerceIn(0f, 1f)
        val foldXAtRow = foldTopX + foldDeltaX * screenYRatio
        val centerBias = (0.5f - screenYRatio) * 1.5f

        for (c in 0..cols) {
            val uRatio = c.toFloat() / cols
            val origX = left + width * uRatio
            var warpedX = origX
            var warpedY = y

            val distToFold = foldXAtRow - origX
            if (distToFold in 0f..cylinderRadius) {
                val bendRatio = 1f - (distToFold * invCylinderR)
                val theta = bendRatio * halfPiFactor
                val compressedDist = cylinderRadius * (1f - sin(theta))
                warpedX = foldXAtRow - compressedDist
                val liftAmount = (1f - cos(theta)) * (cylinderRadius * 0.13f)
                warpedY = y + liftAmount * centerBias
            }

            verts[vertIdx++] = warpedX
            verts[vertIdx++] = warpedY
        }
    }

    state.bitmapPaint.alpha = 255
    canvas.drawBitmapMesh(
        bitmap,
        cols,
        rows,
        verts,
        0,
        null,
        0,
        state.bitmapPaint
    )
}

/**
 * Draws a bitmap aspect-fit centered in the canvas without allocations.
 */
private fun drawPageBitmapFitCenter(
    canvas: android.graphics.Canvas,
    bitmap: Bitmap,
    canvasWidth: Float,
    canvasHeight: Float,
    state: PageCurlRenderState,
    alpha: Int
) {
    computeFitCenterBounds(
        bitmapWidth = bitmap.width,
        bitmapHeight = bitmap.height,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
        outRect = state.dstRect
    )
    state.bitmapPaint.alpha = alpha
    canvas.drawBitmap(bitmap, null, state.dstRect, state.bitmapPaint)
}

private fun computeFitCenterBounds(
    bitmapWidth: Int,
    bitmapHeight: Int,
    canvasWidth: Float,
    canvasHeight: Float,
    outRect: RectF
) {
    if (bitmapWidth <= 0 || bitmapHeight <= 0 || canvasWidth <= 0f || canvasHeight <= 0f) {
        outRect.set(0f, 0f, canvasWidth, canvasHeight)
        return
    }
    val bmpAspect = bitmapWidth.toFloat() / bitmapHeight.toFloat()
    val canvasAspect = canvasWidth / canvasHeight

    val drawW: Float
    val drawH: Float
    if (bmpAspect > canvasAspect) {
        drawW = canvasWidth
        drawH = canvasWidth / bmpAspect
    } else {
        drawH = canvasHeight
        drawW = canvasHeight * bmpAspect
    }
    val left = (canvasWidth - drawW) * 0.5f
    val top = (canvasHeight - drawH) * 0.5f
    outRect.set(left, top, left + drawW, top + drawH)
}
