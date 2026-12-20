package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.MediaItem
import com.example.ui.theme.LocalGlassColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Lightweight vertical fast-scroll thumb + floating translucent month/year pill for [LazyGridState].
 * Active only when [totalMediaItems] exceeds [minItemsThreshold] (default 100).
 * Jumps immediately via [LazyGridState.scrollToItem] while dragging and hides ~1.2s after idle.
 */
@Composable
fun FastScrollThumbOverlay(
    gridState: LazyGridState,
    flatItems: List<MediaItem>,
    topInsetPadding: Dp,
    bottomInsetPadding: Dp,
    modifier: Modifier = Modifier,
    minItemsThreshold: Int = 100
) {
    if (flatItems.size <= minItemsThreshold) return

    val glassColors = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var isDragging by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val scrollInProgress by remember { derivedStateOf { gridState.isScrollInProgress } }
    val scrollFraction by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val visible = gridState.layoutInfo.visibleItemsInfo.size
            if (total <= visible) 0f
            else (gridState.firstVisibleItemIndex.toFloat() / (total - visible).coerceAtLeast(1)).coerceIn(0f, 1f)
        }
    }

    LaunchedEffect(scrollInProgress, isDragging) {
        if (scrollInProgress || isDragging) {
            isVisible = true
        } else if (isVisible) {
            delay(1_200L)
            isVisible = false
        }
    }

    val activeFraction = if (isDragging) dragFraction else scrollFraction
    val monthFormatter = remember { SimpleDateFormat("MMM yyyy", Locale.US) }
    val currentDatePillText by remember(flatItems) {
        derivedStateOf {
            val idx = (activeFraction * flatItems.lastIndex).roundToInt().coerceIn(0, flatItems.lastIndex)
            val ts = flatItems[idx].dateTakenMillis
            if (ts > 0L) monthFormatter.format(Date(ts)) else flatItems[idx].dateGroupLabel
        }
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topInsetPadding + 8.dp, bottom = bottomInsetPadding + 8.dp)
        ) {
            val trackHeightPx = with(density) { (maxHeight - 48.dp).toPx().coerceAtLeast(1f) }
            val thumbOffsetY = (activeFraction * trackHeightPx).roundToInt()

            if (isDragging) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(x = 0, y = thumbOffsetY) }
                        .padding(end = 52.dp)
                        .clip(CircleShape)
                        .background(if (glassColors.isDark) Color(0xE61E1E1E) else Color(0xEBFFFFFF))
                        .border(
                            0.5.dp,
                            if (glassColors.isDark) Color(0x33FFFFFF) else Color(0x22000000),
                            CircleShape
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("fast_scroll_date_pill")
                ) {
                    Text(
                        text = currentDatePillText,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = glassColors.textPrimary,
                        maxLines = 1
                    )
                }
            }

            // Draggable touch hit target (48.dp wide for accessibility)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .fillMaxHeight()
                    .width(40.dp)
                    .pointerInput(flatItems.size, trackHeightPx) {
                        detectVerticalDragGestures(
                            onDragStart = { offset ->
                                isDragging = true
                                val f = ((offset.y - 24.dp.toPx()) / trackHeightPx).coerceIn(0f, 1f)
                                dragFraction = f
                                val target = (f * (gridState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)).roundToInt()
                                scope.launch { gridState.scrollToItem(target) }
                            },
                            onVerticalDrag = { change, _ ->
                                change.consume()
                                val f = ((change.position.y - 24.dp.toPx()) / trackHeightPx).coerceIn(0f, 1f)
                                dragFraction = f
                                val target = (f * (gridState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)).roundToInt()
                                scope.launch { gridState.scrollToItem(target) }
                            },
                            onDragEnd = { isDragging = false },
                            onDragCancel = { isDragging = false }
                        )
                    }
                    .testTag("fast_scroll_handle_track")
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(x = 0, y = thumbOffsetY) }
                        .padding(end = 3.dp)
                        .width(if (isDragging) 10.dp else 6.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (isDragging) {
                                MaterialTheme.colorScheme.primary
                            } else if (glassColors.isDark) {
                                Color.White.copy(alpha = 0.55f)
                            } else {
                                Color.Black.copy(alpha = 0.35f)
                            }
                        )
                )
            }
        }
    }
}
