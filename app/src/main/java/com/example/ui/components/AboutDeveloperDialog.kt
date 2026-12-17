package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.SpaceGroteskFontFamily
import dev.chrisbanes.haze.HazeState

/**
 * Darker frosted glass surface tint matching `rgba(18, 20, 26, 0.82)` for crisp text legibility
 * over bright gallery thumbnails.
 */
private val DarkFrostedModalTint = Color(0xD112141A)

/**
 * Professional About Developer Modal matching GalleryGlass's dark frosted iOS / visionOS glassmorphism aesthetic.
 * Unmounts synchronously when closed so no dimmed backdrop or `hazeChild` blur layer lingers on screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutDeveloperDialog(
    visible: Boolean,
    hazeState: HazeState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return

    val context = LocalContext.current
    val glassColors = LocalGlassColors.current
    val sendEmailTitle = stringResource(R.string.about_dev_send_email)

    BackHandler(onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyUp && keyEvent.key == Key.Escape) {
                    onDismiss()
                    true
                } else {
                    false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp)
            .testTag("about_developer_scrim"),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            hazeState = hazeState,
            shape = RoundedCornerShape(28.dp),
            cornerRadiusDp = 28.dp,
            blurRadius = 24.dp,
            tintOverride = if (glassColors.isDark) DarkFrostedModalTint else null,
            accentGlowColor = null,
            shadowElevation = 24.dp,
            borderWidth = 0.5.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("about_developer_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Top subtle handle indicator
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (glassColors.isDark) Color.White.copy(alpha = 0.22f)
                            else glassColors.textSecondary.copy(alpha = 0.25f)
                        )
                )

                // Header: Circular developer avatar (56px x 56px, rounded-full object-cover, 1px solid rgba(255, 255, 255, 0.15))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.15f),
                                shape = CircleShape
                            )
                            .background(
                                if (glassColors.isDark) Color(0x1AFFFFFF) else Color(0x1F0F172A)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.dev_profile_photo),
                            contentDescription = stringResource(R.string.about_dev_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.about_dev_name),
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = glassColors.textPrimary,
                            letterSpacing = 0.4.sp
                        )
                        Text(
                            text = stringResource(R.string.about_dev_role),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (glassColors.isDark) {
                                Color.White.copy(alpha = 0.70f)
                            } else {
                                glassColors.textSecondary
                            }
                        )
                    }
                }

                // Bio: Concise personal bio wrapping naturally without truncation
                Text(
                    text = stringResource(R.string.about_dev_bio),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = if (glassColors.isDark) {
                        Color.White.copy(alpha = 0.76f)
                    } else {
                        glassColors.textSecondary
                    }
                )

                // Interactive Contact Pills: FlowRow wraps naturally on compact screens with full labels
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ContactGlassPill(
                        icon = Icons.Outlined.Code,
                        label = stringResource(R.string.about_dev_github),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://github.com/ibrahimdalxa")
                                    ).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        },
                        modifier = Modifier.testTag("about_dev_pill_github")
                    )
                    ContactGlassPill(
                        icon = Icons.Outlined.Language,
                        label = stringResource(R.string.about_dev_portfolio),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://portfolio.dev"))
                                )
                            }
                        },
                        modifier = Modifier.testTag("about_dev_pill_portfolio")
                    )
                    ContactGlassPill(
                        icon = Icons.Outlined.Email,
                        label = stringResource(R.string.about_dev_email),
                        onClick = {
                            runCatching {
                                val emailIntent = Intent(
                                    Intent.ACTION_SENDTO,
                                    Uri.parse("mailto:busloverhino80@gmail.com")
                                )
                                context.startActivity(
                                    Intent.createChooser(emailIntent, sendEmailTitle)
                                )
                            }
                        },
                        modifier = Modifier.testTag("about_dev_pill_email")
                    )
                }

                // Footer: Muted app version badge & single-line close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = if (glassColors.isDark) {
                            Color.White.copy(alpha = 0.08f)
                        } else {
                            glassColors.textSecondary.copy(alpha = 0.08f)
                        },
                        shape = CircleShape,
                        border = BorderStroke(
                            0.5.dp,
                            if (glassColors.isDark) Color.White.copy(alpha = 0.16f)
                            else glassColors.textSecondary.copy(alpha = 0.18f)
                        ),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.about_dev_version),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            color = if (glassColors.isDark) {
                                Color.White.copy(alpha = 0.65f)
                            } else {
                                glassColors.textSecondary
                            },
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }

                    FilledTonalButton(
                        onClick = onDismiss,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (glassColors.isDark) {
                                Color.White.copy(alpha = 0.14f)
                            } else {
                                glassColors.textSecondary.copy(alpha = 0.12f)
                            },
                            contentColor = glassColors.textPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 72.dp, minHeight = 48.dp)
                            .testTag("about_developer_close")
                    ) {
                        Text(
                            text = stringResource(R.string.about_dev_close),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactGlassPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = LocalGlassColors.current

    GlassButton(
        onClick = onClick,
        modifier = modifier,
        hazeState = null,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        enforceMinTouchTarget = true
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (glassColors.isDark) {
                    Color.White.copy(alpha = 0.88f)
                } else {
                    glassColors.textPrimary
                },
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = glassColors.textPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
