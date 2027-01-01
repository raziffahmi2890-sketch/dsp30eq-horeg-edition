package com.rafa.audiodsp

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Rack Settings: konfigurasi tambahan aplikasi seperti Floating Controller. */
@Composable
fun Rack7SettingsScreen(
    state: UiState,
    viewModel: DspViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Status strip
        ConsolePanelCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ConsolePalette.Gold.copy(alpha = 0.45f),
            topColor = Color(0xFF171510),
            bottomColor = Color(0xFF0A0907),
            contentPadding = 5.dp
        ) {
            Text(
                "SETTINGS  •  PENGATURAN APLIKASI",
                color = ConsolePalette.Gold,
                fontSize = 7.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }

        ConsolePanelCard(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            borderColor = ConsolePalette.Cyan.copy(alpha = 0.65f),
            topColor = Color(0xFF101A24),
            bottomColor = Color(0xFF080D14),
            contentPadding = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "FITUR EKSPERIMENTAL",
                    color = ConsolePalette.Cyan,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )

                // Toggle untuk Floating Overlay (akan dihubungkan ke service nanti)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Floating Controller", color = ConsolePalette.TextPrimary, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                        Text("Tombol melayang untuk kontrol cepat", color = ConsolePalette.TextDim, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                    }
                    TogglePill(
                        text = if (state.floatingControllerEnabled) "ON" else "OFF",
                        active = state.floatingControllerEnabled,
                        accent = ConsolePalette.Cyan,
                        onClick = { 
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                context.startActivity(intent)
                                viewModel.reportStatus("Izinkan aplikasi tampil di atas aplikasi lain", true)
                            } else {
                                viewModel.toggleFloatingController(context)
                            }
                        }
                    )
                }

                // Mode pemrosesan audio
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Engine Mode", color = ConsolePalette.TextPrimary, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                        Text("Sistem Global / IIR Internal", color = ConsolePalette.TextDim, fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                    }
                    TogglePill(
                        text = if (state.engineMode == EngineMode.IIR_INTERNAL) "IIR" else "SISTEM",
                        active = state.engineMode == EngineMode.IIR_INTERNAL,
                        accent = ConsolePalette.Cyan,
                        onClick = {
                            val next = if (state.engineMode == EngineMode.SYSTEM_GLOBAL) EngineMode.IIR_INTERNAL else EngineMode.SYSTEM_GLOBAL
                            viewModel.setEngineMode(next)
                        }
                    )
                }
            }
        }
    }
}
