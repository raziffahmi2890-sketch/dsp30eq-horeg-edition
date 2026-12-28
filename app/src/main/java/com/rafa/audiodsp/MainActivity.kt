package com.rafa.audiodsp

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Landscape: window memenuhi layar penuh, cutout ditangani via safe insets
        // agar konten kanan tidak terpotong oleh notch di perangkat tertentu.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        DspForegroundService.start(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = ConsolePalette.Cyan,
                    background = ConsolePalette.Background,
                    surface = ConsolePalette.PanelTop,
                    onPrimary = ConsolePalette.Background,
                    onBackground = ConsolePalette.TextPrimary,
                    onSurface = ConsolePalette.TextPrimary,
                    secondary = ConsolePalette.Gold,
                    error = ConsolePalette.Red
                )
            ) {
                val audioViewModel: DspViewModel = viewModel()
                DspHomeScreen(audioViewModel)
            }
        }
    }
}
