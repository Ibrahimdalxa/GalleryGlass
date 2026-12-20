package com.example

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.ThemeMode
import com.example.ui.GlassbookApp
import com.example.ui.theme.GlassbookTheme
import com.example.ui.viewmodel.GalleryViewModel
import com.example.ui.viewmodel.MusicViewModel

class MainActivity : FragmentActivity() {

    private var isInPipMode by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val galleryViewModel: GalleryViewModel = viewModel(
                factory = GalleryViewModel.provideFactory(application)
            )
            val musicViewModel: MusicViewModel = viewModel(
                factory = MusicViewModel.provideFactory(application)
            )
            val uiState by galleryViewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            GlassbookTheme(darkTheme = darkTheme) {
                GlassbookApp(
                    viewModel = galleryViewModel,
                    musicViewModel = musicViewModel,
                    isInPictureInPictureMode = isInPipMode,
                    onEnterVideoPip = { width, height ->
                        enterVideoPictureInPicture(width, height)
                    }
                )
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    private fun enterVideoPictureInPicture(videoWidth: Int, videoHeight: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val safeW = videoWidth.coerceAtLeast(1)
            val safeH = videoHeight.coerceAtLeast(1)
            val rawRatio = safeW.toFloat() / safeH.toFloat()
            val clampedRatio = rawRatio.coerceIn(0.45f, 2.35f)
            val rational = if (clampedRatio >= 1f) {
                Rational((clampedRatio * 1000).toInt(), 1000)
            } else {
                Rational(1000, (1000 / clampedRatio).toInt().coerceAtLeast(1))
            }
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(rational)
                .build()
            enterPictureInPictureMode(params)
        }.getOrDefault(false)
    }
}
