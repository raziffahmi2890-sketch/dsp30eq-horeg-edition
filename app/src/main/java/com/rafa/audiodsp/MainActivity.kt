package com.rafa.audiodsp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {

    private lateinit var engine: DspAudioEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        engine = DspAudioEngine()
        engine.initialize()
        DspForegroundService.start(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF00F3FF),
                    background = Color(0xFF08090E),
                    surface = Color(0xFF161622),
                    onPrimary = Color(0xFF08090E),
                    onBackground = Color(0xFFE6E8F0),
                    onSurface = Color(0xFFE6E8F0)
                )
            ) {
                DspHomeScreen(engine)
            }
        }
    }

    override fun onDestroy() {
        DspForegroundService.stop(this)
        engine.setEnabled(false)
        super.onDestroy()
    }
}
