package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.domain.model.AlbumItem
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassPopupReveal
import com.example.ui.components.GlassSectionHeaderBar
import com.example.ui.components.GlassSurface
import com.example.ui.components.ZMenuBookPageSettingsSection
import com.example.ui.components.hazeClean
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismViolet
import dev.chrisbanes.haze.HazeState

private val AlbumCardShape = RoundedCornerShape(28.dp)
private val AlbumFooterShape = RoundedCornerShape(22.dp)

@Composable
fun AlbumsScreen(
    albums: List<AlbumItem>,
    hazeState: HazeState,
    onAlbumClick: (AlbumItem) -> Unit,
    isBookPageView: Boolean = true,
    onToggleBookPageView: (Boolean) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenAboutDeveloper: () -> Unit = {},
    suppressMenus: Boolean = false,
    gridState: LazyGridState = rememberLazyGridState(),
    modifier: Modifier = Modifier
) {
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var isZMenuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(suppressMenus) {
        if (suppressMenus) {
            isZMenuOpen = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { isZMenuOpen = false }
    }

    val effectiveZMenuOpen = isZMenuOpen && !suppressMenus

    BackHandler(enabled = effectiveZMenuOpen) {
        isZMenuOpen = false
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 168.dp),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .hazeClean(state = hazeState)
                .testTag("albums_grid"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTopPadding + 86.dp,
                bottom = 132.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(
                items = albums,
                key = { album -> album.id },
                contentType = { "album_card" }
            ) { album ->
                AlbumGlassCard(
                    album = album,
                    onClick = { onAlbumClick(album) },
                    modifier = Modifier.animateItem()
                )
            }
        }

        if (effectiveZMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { isZMenuOpen = false }
                    )
                    .testTag("albums_z_dismiss_scrim")
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            GlassSectionHeaderBar(
                title = stringResource(R.string.nav_albums),
                accentColor = PrismViolet,
                hazeState = hazeState,
                onActionClick = { isZMenuOpen = !isZMenuOpen },
                actionContentDescription = stringResource(R.string.action_settings),
                isActionActive = effectiveZMenuOpen,
                headerTestTag = "section_header_albums",
                actionTestTag = "albums_settings_button",
                modifier = Modifier.zIndex(1f)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 60.dp)
                    .zIndex(2f),
                contentAlignment = Alignment.TopEnd
            ) {
                GlassPopupReveal(
                    visible = effectiveZMenuOpen,
                    initialScale = 0.92f,
                    transformOrigin = TransformOrigin(1f, 0f)
                ) {
                    GlassSurface(
                        hazeState = hazeState,
                        shape = RoundedCornerShape(24.dp),
                        cornerRadiusDp = 24.dp,
                        blurRadius = 24.dp,
                        tintOverride = if (LocalGlassColors.current.isDark) Color(0xD112141A) else null,
                        shadowElevation = 18.dp,
                        borderWidth = 0.5.dp,
                        accentGlowColor = PrismViolet,
                        modifier = Modifier
                            .widthIn(min = 256.dp, max = 282.dp)
                            .testTag("albums_z_dropdown")
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)) {
                            ZMenuBookPageSettingsSection(
                                isBookPageView = isBookPageView,
                                accentColor = PrismViolet,
                                onToggleBookPageView = onToggleBookPageView,
                                onOpenFullSettings = {
                                    isZMenuOpen = false
                                    onOpenSettings()
                                },
                                onOpenAboutDeveloper = {
                                    isZMenuOpen = false
                                    onOpenAboutDeveloper()
                                },
                                showDividerBelow = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumGlassCard(
    album: AlbumItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glassColors = LocalGlassColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "album_card_scale"
    )

    val borderBrush = remember(glassColors.borderTopLeft, glassColors.borderBottomRight) {
        Brush.linearGradient(
            colors = listOf(
                glassColors.borderTopLeft,
                glassColors.borderBottomRight
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.86f)
            .then(
                if (isPressed) {
                    Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                } else Modifier
            )
            .clip(AlbumCardShape)
            .border(
                width = 1.dp,
                brush = borderBrush,
                shape = AlbumCardShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .testTag("album_card_${album.id}")
    ) {
        val cover = album.coverPhoto
        val imageRequest = remember(cover.uriString, cover.sampleDrawableRes) {
            ImageRequest.Builder(context)
                .data(cover.sampleDrawableRes ?: android.net.Uri.parse(cover.uriString))
                .size(480)
                .bitmapConfig(Bitmap.Config.RGB_565)
                .crossfade(false)
                .allowHardware(true)
                .memoryCacheKey(cover.stableKey)
                .build()
        }

        AsyncImage(
            model = imageRequest,
            contentDescription = album.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        GlassSurface(
            hazeState = null,
            shape = AlbumFooterShape,
            cornerRadiusDp = 22.dp,
            accentGlowColor = if (album.id == "FAVORITES") PrismViolet else PrismCyan,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = glassColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = album.countSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = glassColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                GlassPillBadge(
                    text = album.count.toString(),
                    accentColor = PrismCyan
                )
            }
        }
    }
}
