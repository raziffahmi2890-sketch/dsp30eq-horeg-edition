package com.rafa.audiodsp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@Composable
fun Rack1EqScreen(
    state: UiState,
    onPreampChange: (Float) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onBandReset: (Int) -> Unit,
    onPaintRange: (Int, Float, Int, Float) -> Unit,
    onResetFlat: () -> Unit,
    onBypassToggle: () -> Unit,
    onCurveModeChange: (CurveMode) -> Unit,
    showSpectrumMeter: Boolean = false,
    hasRecordAudioPermission: Boolean = false,
    spectrumState: StateFlow<SpectrumState>? = null,
    onShowSpectrumMeterChange: (Boolean) -> Unit = {},
    onRequestRecordAudio: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") compact: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = if (state.eqBypass) ConsolePalette.TextDim else ConsolePalette.Cyan
    val status = when {
        state.eqBypass -> "BYPASS"
        state.eqGains.any { kotlin.math.abs(it) > 0.05f } -> "ACTIVE"
        else -> "FLAT"
    }
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Strip kontrol padat 1-baris agar fader EQ mendapat tinggi maksimal
        ConsolePanelCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = accent.copy(alpha = 0.5f),
            topColor = Color(0xFF111824),
            bottomColor = Color(0xFF090D14),
            contentPadding = 5.dp,
            verticalSpacing = 0.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConsoleSlider(
                    label = "PRE-AMP",
                    value = state.preampDb,
                    valueRange = PREAMP_MIN_DB..PREAMP_MAX_DB,
                    step = 0.5f,
                    accent = ConsolePalette.Gold,
                    valueText = String.format(Locale.US, "%+.1f dB", state.preampDb),
                    onValueChange = onPreampChange,
                    enabled = !state.eqBypass,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(2.dp))
                ConsoleSlider(
                    label = "MASTER",
                    value = state.masterVolumeDb,
                    valueRange = MASTER_MIN_DB..MASTER_MAX_DB,
                    step = 0.5f,
                    accent = if (state.masterVolumeDb <= -24f) ConsolePalette.Gold else ConsolePalette.Green,
                    valueText = String.format(Locale.US, "%+.1f dB", state.masterVolumeDb),
                    onValueChange = onMasterVolumeChange,
                    enabled = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                TogglePill(text = if (state.eqBypass) "BYPASS" else "EQ ON", active = !state.eqBypass, accent = ConsolePalette.Cyan, onClick = onBypassToggle, showDot = true)
                TogglePill(
                    text = "RESPON VISUAL",
                    active = showSpectrumMeter,
                    accent = if (hasRecordAudioPermission) ConsolePalette.Cyan else ConsolePalette.TextDim,
                    onClick = { onShowSpectrumMeterChange(!showSpectrumMeter) }
                )
                if (!hasRecordAudioPermission) {
                    ConsoleActionButton(text = "IZINKAN MIC", accent = ConsolePalette.Pink, onClick = onRequestRecordAudio, modifier = Modifier.height(22.dp))
                }
                ConsoleActionButton(text = "FLAT", accent = ConsolePalette.Pink, onClick = onResetFlat, modifier = Modifier.height(22.dp))
                CurveMode.entries.forEach { mode ->
                    TogglePill(text = if (mode == CurveMode.ANALOG_FADER) "FADER" else "DRAW", active = state.curveMode == mode, accent = ConsolePalette.Gold, onClick = { onCurveModeChange(mode) })
                }
            }
        }

        ConsolePanelCard(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            borderColor = accent.copy(alpha = 0.65f),
            topColor = Color(0xFF0F1820),
            bottomColor = Color(0xFF080C12),
            contentPadding = 6.dp,
            verticalSpacing = 3.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("EQ RACK  •  30-BAND ISO 1/3-OCT  (25 Hz – 20 kHz)", color = accent, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(status, color = if (state.eqBypass) ConsolePalette.Red else ConsolePalette.Green, fontSize = 7.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Text(
                    text = if (state.curveMode == CurveMode.ANALOG_FADER) "0.1 dB/step • ±15 dB • double-tap fader = 0 dB • drag vertikal (scroll horizontal utk pindah band)" else "Tarik untuk gambar kurva 30 band (snap 0.5 dB)",
                    color = ConsolePalette.TextDim,
                    fontSize = 7.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
            if (state.curveMode == CurveMode.ANALOG_FADER) {
                val scrollState = rememberScrollState()
                val fallbackSpectrumFlow = remember { MutableStateFlow(SpectrumState()) }
                val spectrumData by (spectrumState ?: fallbackSpectrumFlow).collectAsStateWithLifecycle()
                val meterEnabled = showSpectrumMeter && hasRecordAudioPermission && !state.batterySaverEnabled
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val gap = 2.dp
                    val padding = 12.dp
                    val idealWidth = if (meterEnabled) 54.dp else 48.dp
                    val minWidth = if (meterEnabled) 48.dp else 42.dp
                    val maxWidthVal = if (meterEnabled) 68.dp else 64.dp
                    val targetVisible = ((maxWidth - padding + gap) / (idealWidth + gap))
                        .toInt()
                        .coerceIn(6, Frequencies.BAND_COUNT)
                    val faderWidth = ((maxWidth - padding - gap * (targetVisible - 1)) / targetVisible.toFloat())
                        .coerceIn(minWidth, maxWidthVal)
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(scrollState)
                            .background(Color(0xFF09070F), RoundedCornerShape(6.dp))
                            .border(1.dp, Color(0xFF2D2342), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (index in 0 until Frequencies.BAND_COUNT) {
                            val gain = state.eqGains.getOrElse(index) { 0f }
                            AnalogFader(
                                valueDb = gain,
                                frequencyLabel = Frequencies.label(index),
                                accent = accent,
                                onValueChange = { onBandChange(index, it) },
                                onReset = { onBandReset(index) },
                                modifier = Modifier.fillMaxHeight(),
                                width = faderWidth,
                                showMeter = meterEnabled,
                                meterLevel = {
                                    val raw = if (meterEnabled) spectrumData.bands.getOrElse(index) { 0f } else 0f
                                    if (state.eqBypass) raw * 0.35f else raw
                                }
                            )
                        }
                    }
                }
            } else {
                TouchCurveEditor(
                    gains = state.eqGains,
                    accent = accent,
                    onPaintRange = onPaintRange,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }
    }
}
