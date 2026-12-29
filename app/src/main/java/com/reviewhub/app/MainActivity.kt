package com.reviewhub.app

import android.os.Bundle
import dagger.hilt.android.AndroidEntryPoint
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.reviewhub.designsystem.gallery.DesignGalleryScreen
import com.reviewhub.designsystem.theme.ReviewHubTheme
import javax.inject.Inject

private const val EXTRA_SHOW_DESIGN_GALLERY = "show_design_gallery"

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var idTokenProvider: ActivityGoogleIdTokenProvider

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        idTokenProvider.attach(this)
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

    override fun onDestroy() {
        idTokenProvider.detach(this)
        super.onDestroy()
    }
}
