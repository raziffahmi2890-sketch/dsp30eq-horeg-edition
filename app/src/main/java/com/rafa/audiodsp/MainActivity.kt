package com.rafa.audiodsp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
