package com.reviewhub.app

import android.os.Bundle
import dagger.hilt.android.AndroidEntryPoint
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.reviewhub.designsystem.gallery.DesignGalleryScreen
import com.reviewhub.designsystem.theme.ReviewHubTheme

private const val EXTRA_SHOW_DESIGN_GALLERY = "show_design_gallery"

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ReviewHubTheme {
                if (BuildConfig.DEBUG && intent.getBooleanExtra(EXTRA_SHOW_DESIGN_GALLERY, false)) {
                    DesignGalleryScreen()
                } else {
                    ReviewHubApp()
                }
            }
        }
    }
}
