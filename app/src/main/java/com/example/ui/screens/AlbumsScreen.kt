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
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.domain.model.AlbumItem
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassPopupReveal
import com.example.ui.components.GlassSectionHeaderBar
import com.example.ui.components.GlassSurface
import com.example.ui.components.ZMenuBookPageSettingsSection
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismViolet
import dev.chrisbanes.haze.HazeState

private val AlbumCardShape = RoundedCornerShape(10.dp)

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
                .testTag("albums_grid"),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = statusBarTopPadding + 68.dp,
                bottom = 84.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(
                items = albums,
                key = { album -> album.id },
                contentType = { "album_card" }
            ) { album ->
                AlbumGlassCard(
                    album = album,
                    onClick = { onAlbumClick(album) }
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
        ) {
            GlassSectionHeaderBar(
                title = stringResource(R.string.nav_albums),
                accentColor = MaterialTheme.colorScheme.primary,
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
                    .padding(top = 56.dp, end = 8.dp)
                    .zIndex(2f),
                contentAlignment = Alignment.TopEnd
            ) {
                GlassPopupReveal(
                    visible = effectiveZMenuOpen,
                    initialScale = 0.96f,
                    transformOrigin = TransformOrigin(1f, 0f)
                ) {
                    GlassSurface(
                        hazeState = null,
                        shape = RoundedCornerShape(12.dp),
                        cornerRadiusDp = 12.dp,
                        tintOverride = if (LocalGlassColors.current.isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF),
                        shadowElevation = 2.dp,
                        borderWidth = 0.5.dp,
                        accentGlowColor = null,
                        modifier = Modifier
                            .widthIn(min = 232.dp, max = 264.dp)
                            .testTag("albums_z_dropdown")
                    ) {
                        Box(modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)) {
                            ZMenuBookPageSettingsSection(
                                isBookPageView = isBookPageView,
                                accentColor = PrismCyan,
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
    val cover = album.coverPhoto
    val imageRequest = remember(cover.uriString, cover.sampleDrawableRes, cover.stableKey) {
        ImageRequest.Builder(context)
            .data(cover.sampleDrawableRes ?: android.net.Uri.parse(cover.uriString))
            .size(300, 300)
            .precision(Precision.INEXACT)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .crossfade(false)
            .allowHardware(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCacheKey(cover.stableKey)
            .diskCacheKey(cover.stableKey)
            .build()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AlbumCardShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = LocalIndication.current,
                onClick = onClick
            )
            .testTag("album_card_${album.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(AlbumCardShape)
        ) {
            AsyncImage(
                model = imageRequest,
                contentDescription = album.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Text(
            text = album.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            color = glassColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.count.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = glassColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
