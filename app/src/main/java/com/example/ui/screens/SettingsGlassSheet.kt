package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.domain.model.ViewerTransitionStyle
import com.example.ui.theme.SpaceGroteskFontFamily
import dev.chrisbanes.haze.HazeState

/**
 * Plain solid-color Settings & About/Credits Pop-Up Sheet (no glass blur or translucent effects)
 * allowing the user to switch between Book Page, Slide, and Fade viewer transitions,
 * toggle page-turn haptics, toggle the Curated GalleryGlass Showcase photos, and view the
 * dedicated About & Management Credits showcase.
 */
@Composable
fun SettingsGlassSheet(
    currentTransitionStyle: ViewerTransitionStyle,
    includeCuratedShowcase: Boolean,
    hapticFeedbackEnabled: Boolean,
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState,
    onSelectTransitionStyle: (ViewerTransitionStyle) -> Unit,
    onToggleShowcase: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAboutCredits by remember { mutableStateOf(false) }

    BackHandler {
        if (showAboutCredits) {
            showAboutCredits = false
        } else {
            onDismiss()
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val sheetBg = colorScheme.surface
    val cardUnselectedBg = lerp(sheetBg, colorScheme.onSurface, 0.07f)
    val cardSelectedBg = lerp(sheetBg, colorScheme.primary, 0.18f)
    val closeButtonBg = lerp(sheetBg, colorScheme.onSurface, 0.11f)
    val subtleBorderColor = lerp(sheetBg, colorScheme.onSurface, 0.14f)
    val creditAccentBg = lerp(sheetBg, colorScheme.primary, 0.13f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("settings_sheet_scrim"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = sheetBg,
            contentColor = colorScheme.onSurface,
            shape = RoundedCornerShape(28.dp),
            shadowElevation = 18.dp,
            border = BorderStroke(1.dp, subtleBorderColor),
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("settings_glass_sheet")
        ) {
            AnimatedContent(
                targetState = showAboutCredits,
                transitionSpec = {
                    if (targetState) {
                        (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 5 }) togetherWith
                            (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -it / 5 })
                    } else {
                        (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { -it / 5 }) togetherWith
                            (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it / 5 })
                    }
                },
                label = "settings_vs_about_credits"
            ) { viewingAbout ->
                if (viewingAbout) {
                    AboutCreditsContent(
                        cardBg = cardUnselectedBg,
                        creditAccentBg = creditAccentBg,
                        closeButtonBg = closeButtonBg,
                        subtleBorderColor = subtleBorderColor,
                        onBack = { showAboutCredits = false },
                        onDismiss = onDismiss
                    )
                } else {
                    MainSettingsContent(
                        currentTransitionStyle = currentTransitionStyle,
                        includeCuratedShowcase = includeCuratedShowcase,
                        hapticFeedbackEnabled = hapticFeedbackEnabled,
                        cardUnselectedBg = cardUnselectedBg,
                        cardSelectedBg = cardSelectedBg,
                        closeButtonBg = closeButtonBg,
                        subtleBorderColor = subtleBorderColor,
                        onSelectTransitionStyle = onSelectTransitionStyle,
                        onToggleShowcase = onToggleShowcase,
                        onToggleHaptics = onToggleHaptics,
                        onOpenAboutCredits = { showAboutCredits = true },
                        onDismiss = onDismiss
                    )
                }
            }
        }
    }
}

@Composable
private fun MainSettingsContent(
    currentTransitionStyle: ViewerTransitionStyle,
    includeCuratedShowcase: Boolean,
    hapticFeedbackEnabled: Boolean,
    cardUnselectedBg: Color,
    cardSelectedBg: Color,
    closeButtonBg: Color,
    subtleBorderColor: Color,
    onSelectTransitionStyle: (ViewerTransitionStyle) -> Unit,
    onToggleShowcase: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onOpenAboutCredits: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Plain solid grab handle
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                .align(Alignment.CenterHorizontally)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = onDismiss,
                shape = CircleShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = closeButtonBg,
                    contentColor = colorScheme.onSurface
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("settings_close_button")
            ) {
                Text(
                    text = "Close",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Text(
            text = stringResource(R.string.settings_transition_style),
            style = MaterialTheme.typography.labelLarge,
            color = colorScheme.primary
        )

        // Plain solid transition style radio cards: Book Page, Slide, Fade
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ViewerTransitionStyle.entries.forEach { style ->
                val selected = style == currentTransitionStyle
                val icon = when (style) {
                    ViewerTransitionStyle.BOOK_PAGE -> Icons.Outlined.AutoStories
                    ViewerTransitionStyle.SLIDE -> Icons.Outlined.SwapHoriz
                    ViewerTransitionStyle.FADE -> Icons.Outlined.BlurOn
                }
                Surface(
                    color = if (selected) cardSelectedBg else cardUnselectedBg,
                    contentColor = colorScheme.onSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) colorScheme.primary else subtleBorderColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onSelectTransitionStyle(style) }
                        .testTag("transition_option_${style.name}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = style.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = style.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = subtleBorderColor
        )

        // Haptic feedback toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = "Page-Turn Haptics",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface
                )
                Text(
                    text = "Subtle tactile pulse when a book page finishes turning",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = hapticFeedbackEnabled,
                onCheckedChange = onToggleHaptics,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = colorScheme.secondary,
                    uncheckedThumbColor = colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = cardUnselectedBg
                )
            )
        }

        // Curated GalleryGlass Showcase toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_include_samples),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface
                )
                Text(
                    text = "Include 8 high-resolution showcase photos alongside device MediaStore",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = includeCuratedShowcase,
                onCheckedChange = onToggleShowcase,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = colorScheme.primary,
                    uncheckedThumbColor = colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = cardUnselectedBg
                )
            )
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = subtleBorderColor
        )

        // About & Developer Management Credits entry card (inspired by Telegram, Niagara, and M3 About screens)
        Surface(
            color = cardUnselectedBg,
            contentColor = colorScheme.onSurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, subtleBorderColor),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenAboutCredits)
                .testTag("settings_about_credits_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_launcher_icon_fg_1794908637871),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .border(1.dp, subtleBorderColor, RoundedCornerShape(13.dp))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.about_section_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = colorScheme.primary.copy(alpha = 0.16f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.about_card_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open About and Credits",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Dedicated plain-color About & Management Credits showcase following modern Material 3
 * design patterns from flagship apps (app emblem hero, version pill, featured leadership
 * credit card, structured attribution rows, and copyright signature).
 */
@Composable
private fun AboutCreditsContent(
    cardBg: Color,
    creditAccentBg: Color,
    closeButtonBg: Color,
    subtleBorderColor: Color,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var versionTapCount by remember { mutableIntStateOf(0) }
    val showEasterEgg = versionTapCount >= 5

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
            .testTag("about_credits_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Grab handle
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                .align(Alignment.CenterHorizontally)
        )

        // Header bar: Back to Settings + Title + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("about_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = colorScheme.onSurface
                    )
                }
                Text(
                    text = stringResource(R.string.about_section_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledTonalButton(
                onClick = onDismiss,
                shape = CircleShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = closeButtonBg,
                    contentColor = colorScheme.onSurface
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("about_close_button")
            ) {
                Text(
                    text = "Close",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        // 1. Centered App Emblem Hero (Apple / Telegram / Niagara style)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_launcher_icon_fg_1794908637871),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.5.dp, colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            )

            Text(
                text = stringResource(R.string.app_name),
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface
            )

            Text(
                text = stringResource(R.string.about_tagline),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            // Interactive version pill (classic Android/Discord About Easter egg on 5 taps)
            Surface(
                color = cardBg,
                shape = CircleShape,
                border = BorderStroke(1.dp, subtleBorderColor),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { versionTapCount++ }
                    .testTag("about_version_pill")
            ) {
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            AnimatedVisibility(visible = showEasterEgg) {
                Surface(
                    color = creditAccentBg,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.credit_easter_egg),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.primary
                        )
                    }
                }
            }
        }

        // 2. Featured Creator & Management Credit Hero Card
        Surface(
            color = creditAccentBg,
            contentColor = colorScheme.onSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.2.dp, colorScheme.primary.copy(alpha = 0.42f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("about_creator_credit_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primary.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WorkspacePremium,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.credit_eyebrow),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.credit_manager_name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Official creator credit",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.credit_role_summary),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = colorScheme.primary.copy(alpha = 0.20f)
                )

                Text(
                    text = stringResource(R.string.credit_statement),
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                    color = colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. Structured Build & Stewardship Highlights Card (VLC / M3 grouped list style)
        Surface(
            color = cardBg,
            contentColor = colorScheme.onSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, subtleBorderColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CreditDetailRow(
                    icon = Icons.Outlined.WorkspacePremium,
                    title = stringResource(R.string.credit_oversight_title),
                    subtitle = stringResource(R.string.credit_oversight_subtitle)
                )
                HorizontalDivider(thickness = 1.dp, color = subtleBorderColor)
                CreditDetailRow(
                    icon = Icons.Outlined.Code,
                    title = stringResource(R.string.credit_engineering_title),
                    subtitle = stringResource(R.string.credit_engineering_subtitle)
                )
                HorizontalDivider(thickness = 1.dp, color = subtleBorderColor)
                CreditDetailRow(
                    icon = Icons.Outlined.Lock,
                    title = stringResource(R.string.credit_privacy_title),
                    subtitle = stringResource(R.string.credit_privacy_subtitle)
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 4. Clean Copyright Footer Signature
        Text(
            text = stringResource(R.string.credit_footer_copyright),
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CreditDetailRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}
