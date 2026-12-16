package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.GlassbookApp
import com.example.ui.theme.GlassbookTheme
import com.example.ui.viewmodel.GalleryViewModel
import com.example.ui.viewmodel.MusicViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GlassbookTheme {
                val galleryViewModel: GalleryViewModel = viewModel(
                    factory = GalleryViewModel.provideFactory(application)
                )
                val musicViewModel: MusicViewModel = viewModel(
                    factory = MusicViewModel.provideFactory(application)
                )
                GlassbookApp(
                    viewModel = galleryViewModel,
                    musicViewModel = musicViewModel
                )
            }
        }
    }
}
