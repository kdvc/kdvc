package com.kdvc.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.kdvc.mobile.ui.KdvcApp
import com.kdvc.mobile.ui.theme.KdvcTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    // Bluetooth permissions are requested in context (start a class / look for one),
    // not all at once on launch.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KdvcTheme {
                KdvcApp()
            }
        }
    }
}
