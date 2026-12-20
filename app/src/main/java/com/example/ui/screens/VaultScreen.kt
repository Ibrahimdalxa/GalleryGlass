package com.example.ui.screens

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.local.VaultItemEntity
import com.example.data.repository.VaultPreviewResult
import com.example.ui.theme.PrismRose
import kotlinx.coroutines.delay
import java.io.File

/**
 * Private Locked Vault screen protected by [BiometricPrompt] (compatible with biometric:1.1.0)
 * or an in-app 4+ digit PIN fallback whenever biometrics/device credentials are unavailable.
 * Enables [WindowManager.LayoutParams.FLAG_SECURE] while mounted and clears it on dispose.
 */
@Composable
fun VaultScreen(
    vaultItems: List<VaultItemEntity>,
    vaultError: String? = null,
    hasVaultPin: Boolean,
    onClearVaultError: () -> Unit = {},
    onSaveVaultPin: (String) -> Unit,
    onVerifyVaultPin: (String) -> Boolean,
    preparePreviewResult: suspend (VaultItemEntity) -> VaultPreviewResult,
    onClearPreviewCache: () -> Unit,
    onUnlockItem: (VaultItemEntity) -> Unit,
    onDeleteItem: (VaultItemEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colorScheme = MaterialTheme.colorScheme
    val accent = colorScheme.primary

    var isUnlocked by remember { mutableStateOf(false) }
    var useInAppPin by remember { mutableStateOf(false) }
    var biometricAvailable by remember { mutableStateOf(true) }
    var hasAutoPrompted by remember { mutableStateOf(false) }
    var authStatusMessage by remember { mutableStateOf<String?>(null) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var previewEntity by remember { mutableStateOf<VaultItemEntity?>(null) }
    var previewFile by remember { mutableStateOf<File?>(null) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var isPreviewLoading by remember { mutableStateOf(false) }

    // Block screenshots & recents thumbnails while VaultScreen is mounted,
    // and always clear FLAG_SECURE when exiting Vault so other tabs stay visible.
    DisposableEffect(context) {
        val window = context.findFragmentActivity()?.window
        runCatching { window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        onDispose {
            runCatching { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
            onClearPreviewCache()
        }
    }

    fun triggerBiometricAuth() {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            biometricAvailable = false
            useInAppPin = true
            authStatusMessage = "Biometric prompt is unavailable in this window context. Use your Vault PIN or go back."
            return
        }

        if (activity.isFinishing || activity.isDestroyed) {
            authStatusMessage = "Screen is not ready for biometric unlock. Tap Unlock to try again."
            return
        }

        val isApi30Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val authenticators = if (isApi30Plus) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            // Avoid mixing DEVICE_CREDENTIAL with setNegativeButtonText in biometric:1.1.0 on API <= 29.
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        }

        val biometricManager = BiometricManager.from(context)
        val canAuth = runCatching { biometricManager.canAuthenticate(authenticators) }
            .getOrElse { err ->
                biometricAvailable = false
                useInAppPin = true
                authStatusMessage = "Biometric check failed: ${err.localizedMessage ?: "Use your Vault PIN."}"
                return
            }

        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            biometricAvailable = false
            useInAppPin = true
            authStatusMessage = when (canAuth) {
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    if (hasVaultPin) {
                        "No biometrics or device lock enrolled. Enter your Vault PIN."
                    } else {
                        "No biometrics or device lock enrolled. Set a 4+ digit Vault PIN."
                    }
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                    "No biometric hardware detected on this device. Use your Vault PIN."
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                    "Biometric hardware is currently unavailable. Use your Vault PIN."
                BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
                    "Security update required for biometrics. Use your Vault PIN."
                else ->
                    "Biometric authentication is unavailable. Use your Vault PIN."
            }
            return
        }

        biometricAvailable = true
        authStatusMessage = null

        val executor = ContextCompat.getMainExecutor(context)
        val prompt = runCatching {
            BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        isUnlocked = true
                        useInAppPin = false
                        pinError = null
                        authStatusMessage = null
                    }

                    override fun onAuthenticationFailed() {
                        authStatusMessage = "Authentication failed. Try again or use your Vault PIN."
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        val message = errString.toString().trim()
                        when (errorCode) {
                            BiometricPrompt.ERROR_NEGATIVE_BUTTON -> {
                                useInAppPin = true
                                authStatusMessage = if (hasVaultPin) {
                                    "Enter your Vault PIN to continue."
                                } else {
                                    "Set a 4+ digit Vault PIN to continue."
                                }
                            }
                            BiometricPrompt.ERROR_NO_BIOMETRICS,
                            BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL,
                            BiometricPrompt.ERROR_HW_NOT_PRESENT,
                            BiometricPrompt.ERROR_HW_UNAVAILABLE,
                            BiometricPrompt.ERROR_SECURITY_UPDATE_REQUIRED -> {
                                biometricAvailable = false
                                useInAppPin = true
                                authStatusMessage = message.ifBlank {
                                    "Biometric unlock unavailable. Use your Vault PIN."
                                }
                            }
                            BiometricPrompt.ERROR_LOCKOUT,
                            BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> {
                                useInAppPin = true
                                authStatusMessage = message.ifBlank {
                                    "Too many attempts. Use your Vault PIN to unlock."
                                }
                            }
                            BiometricPrompt.ERROR_USER_CANCELED,
                            BiometricPrompt.ERROR_CANCELED -> {
                                authStatusMessage = "Authentication canceled. Tap Unlock to try again or use your Vault PIN."
                            }
                            else -> {
                                authStatusMessage = message.ifBlank {
                                    "Authentication error ($errorCode). Tap Unlock to retry or use PIN."
                                }
                            }
                        }
                    }
                }
            )
        }.getOrElse { err ->
            useInAppPin = true
            authStatusMessage = "Could not initialize BiometricPrompt: ${err.localizedMessage ?: "Use your Vault PIN."}"
            return
        }

        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Vault")
            .setSubtitle("Verify your identity to view private photos & videos")
            .setAllowedAuthenticators(authenticators)

        if (!isApi30Plus) {
            // Only attach negative button text when DEVICE_CREDENTIAL is NOT in allowedAuthenticators.
            infoBuilder.setNegativeButtonText("Use PIN")
        }

        val promptInfo = runCatching { infoBuilder.build() }.getOrElse { err ->
            useInAppPin = true
            authStatusMessage = "Could not configure unlock prompt: ${err.localizedMessage ?: "Use your Vault PIN."}"
            return
        }

        runCatching { prompt.authenticate(promptInfo) }.onFailure { err ->
            useInAppPin = true
            authStatusMessage = "Unable to start authentication: ${err.localizedMessage ?: "Use your Vault PIN."}"
        }
    }

    // Wait until composed & resumed plus a brief delay so transitions don't swallow the system prompt.
    LaunchedEffect(lifecycleOwner) {
        if (hasAutoPrompted || isUnlocked) return@LaunchedEffect
        lifecycleOwner.lifecycle.withResumed {
            // Marker to ensure lifecycle reached RESUMED before proceeding.
        }
        delay(250L)
        if (!hasAutoPrompted && !isUnlocked &&
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            hasAutoPrompted = true
            triggerBiometricAuth()
        }
    }

    LaunchedEffect(previewEntity) {
        val ent = previewEntity
        if (ent == null) {
            previewFile = null
            previewError = null
            isPreviewLoading = false
        } else {
            isPreviewLoading = true
            previewFile = null
            previewError = null
            val result = runCatching { preparePreviewResult(ent) }
                .getOrElse { err ->
                    VaultPreviewResult(
                        file = null,
                        errorMessage = "Preview error: ${err.localizedMessage ?: err::class.java.simpleName}"
                    )
                }
            previewFile = result.file
            previewError = result.errorMessage ?: if (result.file == null) {
                "Unable to decrypt preview for ${ent.title}."
            } else {
                null
            }
            isPreviewLoading = false
        }
    }

    BackHandler {
        if (previewEntity != null) {
            previewEntity = null
        } else {
            onBack()
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {}
            .testTag("vault_screen"),
        color = colorScheme.background,
        contentColor = colorScheme.onBackground
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!isUnlocked) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Vault Locked",
                            tint = accent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = "Vault Locked",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onBackground
                    )
                    Text(
                        text = when {
                            useInAppPin && !hasVaultPin ->
                                "Set a 4+ digit Vault PIN to protect your private photos & videos."
                            useInAppPin ->
                                "Enter your Vault PIN to continue."
                            else ->
                                "Authenticate with biometrics or your device screen lock to access private items."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    val visibleError = vaultError ?: authStatusMessage
                    if (!visibleError.isNullOrBlank()) {
                        VaultMessageBanner(
                            message = visibleError,
                            onDismiss = if (vaultError != null) onClearVaultError else null
                        )
                    }

                    if (useInAppPin) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 260.dp)
                                .height(50.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colorScheme.surfaceVariant)
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (pinInput.isEmpty()) {
                                Text(
                                    text = if (!hasVaultPin) "New PIN (4-8 digits)" else "Enter PIN",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    textAlign = TextAlign.Center
                                )
                            }
                            BasicTextField(
                                value = pinInput,
                                onValueChange = { value ->
                                    if (value.length <= 8 && value.all { it.isDigit() }) {
                                        pinInput = value
                                        pinError = null
                                    }
                                },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    color = colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vault_pin_input")
                            )
                        }
                        if (pinError != null) {
                            Text(
                                text = pinError!!,
                                color = PrismRose,
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent)
                                    .clickable {
                                        if (!hasVaultPin) {
                                            if (pinInput.length < 4) {
                                                pinError = "PIN must be at least 4 digits."
                                            } else {
                                                onSaveVaultPin(pinInput)
                                                pinInput = ""
                                                pinError = null
                                                authStatusMessage = null
                                                isUnlocked = true
                                            }
                                        } else {
                                            if (onVerifyVaultPin(pinInput)) {
                                                pinInput = ""
                                                pinError = null
                                                authStatusMessage = null
                                                isUnlocked = true
                                            } else {
                                                pinError = "Incorrect PIN. Please try again."
                                            }
                                        }
                                    }
                                    .padding(horizontal = 24.dp)
                                    .testTag("vault_pin_submit"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (!hasVaultPin) "Set PIN & Unlock" else "Unlock",
                                    color = colorScheme.onPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            if (biometricAvailable) {
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colorScheme.surfaceVariant)
                                        .clickable {
                                            useInAppPin = false
                                            pinError = null
                                            triggerBiometricAuth()
                                        }
                                        .padding(horizontal = 16.dp)
                                        .testTag("vault_switch_biometric_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Biometrics",
                                        color = colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent)
                                    .clickable { triggerBiometricAuth() }
                                    .padding(horizontal = 24.dp)
                                    .testTag("vault_biometric_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Unlock",
                                    color = colorScheme.onPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colorScheme.surfaceVariant)
                                    .clickable {
                                        useInAppPin = true
                                        authStatusMessage = null
                                    }
                                    .padding(horizontal = 16.dp)
                                    .testTag("vault_use_pin_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Use PIN",
                                    color = colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onBack)
                            .padding(horizontal = 20.dp)
                            .testTag("vault_locked_back_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Back",
                            color = colorScheme.onBackground,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colorScheme.surface)
                            .statusBarsPadding()
                            .height(56.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("vault_back_button")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Vault",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Protected",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(end = 16.dp)
                        )
                    }

                    if (!vaultError.isNullOrBlank()) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            VaultMessageBanner(
                                message = vaultError,
                                onDismiss = onClearVaultError
                            )
                        }
                    }

                    if (vaultItems.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "Your Vault is empty",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onBackground
                            )
                            Text(
                                text = "Lock photos or videos from the viewer or multi-select bar to store them privately inside app-only storage.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(items = vaultItems, key = { it.vaultId }) { entity ->
                                VaultGridTile(
                                    entity = entity,
                                    preparePreviewResult = preparePreviewResult,
                                    onClick = { previewEntity = entity }
                                )
                            }
                        }
                    }
                }
            }

            val activePreview = previewEntity
            if (activePreview != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    when {
                        isPreviewLoading -> {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        previewFile != null -> {
                            val req = remember(previewFile?.absolutePath) {
                                ImageRequest.Builder(context)
                                    .data(previewFile)
                                    .crossfade(false)
                                    .build()
                            }
                            AsyncImage(
                                model = req,
                                contentDescription = activePreview.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = PrismRose,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = previewError ?: "Could not open this Vault item.",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(Color(0x99000000))
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { previewEntity = null }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close preview",
                                tint = Color.White
                            )
                        }
                        Text(
                            text = activePreview.title,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color(0xCC121212))
                            .height(64.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable {
                                    previewEntity = null
                                    onUnlockItem(activePreview)
                                }
                                .testTag("vault_unlock_item_button"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LockOpen,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("Unlock to Gallery", color = Color.White, fontWeight = FontWeight.Medium)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable {
                                    previewEntity = null
                                    onDeleteItem(activePreview)
                                }
                                .testTag("vault_delete_item_button"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = PrismRose,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("Delete", color = PrismRose, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultMessageBanner(
    message: String,
    onDismiss: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(PrismRose.copy(alpha = 0.14f))
            .padding(start = 12.dp, end = if (onDismiss != null) 4.dp else 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = PrismRose,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = message,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        if (onDismiss != null) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss error",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun VaultGridTile(
    entity: VaultItemEntity,
    preparePreviewResult: suspend (VaultItemEntity) -> VaultPreviewResult,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var thumbFile by remember(entity.vaultId) { mutableStateOf<File?>(null) }
    var thumbError by remember(entity.vaultId) { mutableStateOf(false) }

    LaunchedEffect(entity.vaultId) {
        val result = runCatching { preparePreviewResult(entity) }
            .getOrElse { VaultPreviewResult(file = null, errorMessage = it.localizedMessage) }
        thumbFile = result.file
        thumbError = result.file == null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(Color(0xFF1A1A1A))
            .clickable(onClick = onClick)
    ) {
        val file = thumbFile
        if (file != null) {
            val req = remember(file.absolutePath) {
                ImageRequest.Builder(context)
                    .data(file)
                    .size(256, 256)
                    .precision(Precision.INEXACT)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = entity.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = if (thumbError) Icons.Outlined.ErrorOutline else Icons.Outlined.Lock,
                contentDescription = if (thumbError) "Failed to decrypt ${entity.title}" else null,
                tint = if (thumbError) PrismRose else Color.White.copy(alpha = 0.4f),
                modifier = Modifier
                    .size(22.dp)
                    .align(Alignment.Center)
            )
        }
        if (entity.mediaType == "VIDEO") {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Video",
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> {
        val next = baseContext
        if (next === this || next == null) null else next.findFragmentActivity()
    }
    else -> null
}
