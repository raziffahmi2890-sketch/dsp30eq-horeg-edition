package com.rafa.audiodsp

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

private data class DynamicsKnobSpec(
    val label: String,
    val value: Float,
    val valueRange: ClosedFloatingPointRange<Float>,
    val step: Float,
    val accent: Color,
    val valueText: String,
    val enabled: Boolean,
    val onValueChange: (Float) -> Unit,
    val onReset: () -> Unit
)

/**
 * Rack Dynamics ala plugin DAW: dua modul berdampingan (Multi-Band Compressor &
 * Master Limiter) dengan kurva transfer langsung dan kontrol rotary knob yang halus.
 */
@Composable
fun Rack2DynamicsScreen(
    state: UiState,
    onUpdateMbc: ((MbcSettings) -> MbcSettings) -> Unit,
    onUpdateLimiter: ((LimiterSettings) -> LimiterSettings) -> Unit,
    onTogglePunchy: () -> Unit,
    onUpdatePunchy: ((PunchyDynamicsSettings) -> PunchyDynamicsSettings) -> Unit,
    onToggleClipGuard: () -> Unit = {},
    onToggleBatterySaver: () -> Unit = {},
    onResetDynamicsAntiClip: () -> Unit = {},
    spectrumState: StateFlow<SpectrumState>? = null,
    hasRecordAudioPermission: Boolean = false,
    onRequestRecordAudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val fallbackSpectrumFlow = remember { MutableStateFlow(SpectrumState()) }
    val spectrum by (spectrumState ?: fallbackSpectrumFlow).collectAsStateWithLifecycle()
    val mbc = state.mbc
    val limiter = state.limiter
    val punchy = state.punchyDynamics
    val mbcDefaults = MbcSettings()
    val limiterDefaults = LimiterSettings()
    val punchyBand0Defaults = PunchyDynamicsSettings.defaultBand0()
    val punchyMidHighDefaults = PunchyDynamicsSettings.defaultMidHigh()
    val punchyLimiterDefaults = PunchyDynamicsSettings.defaultLimiter()
    val headerAccent = if (punchy.enabled) ConsolePalette.Gold else ConsolePalette.Cyan
    val masterOutText = String.format(Locale.US, "OUT %+.1f dB", state.masterVolumeDb)

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        ConsolePanelCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = headerAccent.copy(alpha = 0.45f),
            topColor = if (punchy.enabled) Color(0xFF1F1910) else Color(0xFF101824),
            bottomColor = if (punchy.enabled) Color(0xFF100C07) else Color(0xFF080D14),
            contentPadding = 5.dp,
            verticalSpacing = 0.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (punchy.enabled) "DYNAMICS  •  PUNCHY MBC + LIMITER" else "DYNAMICS  •  MULTI-BAND COMP + MASTER LIMITER",
                    color = headerAccent,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!hasRecordAudioPermission) {
                    ConsoleActionButton(
                        text = "IZINKAN MIC",
                        accent = ConsolePalette.Pink,
                        onClick = onRequestRecordAudio,
                        modifier = Modifier.height(22.dp)
                    )
                }
                PunchyModeChip(enabled = punchy.enabled, onClick = onTogglePunchy)
                TogglePill(
                    text = if (state.clipGuardEnabled) "CLIP GUARD" else "CLIP OFF",
                    active = state.clipGuardEnabled,
                    accent = ConsolePalette.Green,
                    onClick = onToggleClipGuard
                )
                TogglePill(
                    text = "ECO",
                    active = state.batterySaverEnabled,
                    accent = ConsolePalette.Gold,
                    onClick = onToggleBatterySaver
                )
                ConsoleStatusChip("MBC ${if (state.output.mbcAvailable) "HW" else "N/A"}", state.output.mbcAvailable, ConsolePalette.Cyan)
                ConsoleStatusChip("LIM ${if (state.output.limiterAvailable) "HW" else "N/A"}", state.output.limiterAvailable, ConsolePalette.Pink)
                ConsoleActionButton(
                    text = "ANTI-CLIP",
                    accent = ConsolePalette.Green,
                    onClick = onResetDynamicsAntiClip,
                    modifier = Modifier.height(22.dp)
                )
            }
        }

        if (punchy.enabled) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DynamicsModule(
                    title = "PUNCHY MBC",
                    accent = ConsolePalette.Gold,
                    enabled = punchy.enabled,
                    onToggle = onTogglePunchy,
                    modifier = Modifier.weight(1.08f)
                ) {
                    TransferCurve(
                        thresholdDb = punchy.band0.thresholdDb,
                        ratio = punchy.band0.ratio,
                        kneeDb = punchy.band0.kneeDb,
                        accent = ConsolePalette.Gold,
                        enabled = punchy.enabled,
                        infoText = String.format(
                            Locale.US,
                            "B0 %.1f dB %.2f:1  •  MH %.1f dB %.2f:1",
                            punchy.band0.thresholdDb,
                            punchy.band0.ratio,
                            punchy.midHigh.thresholdDb,
                            punchy.midHigh.ratio
                        ),
                        spectrumBands = spectrum.bands,
                        ecoMode = state.batterySaverEnabled
                    )
                    DynamicsKnobGrid(
                        topRow = listOf(
                            DynamicsKnobSpec(
                                label = "B0 THR",
                                value = punchy.band0.thresholdDb,
                                valueRange = PunchyDynamicsSettings.BAND0_THRESHOLD_RANGE,
                                step = 0.5f,
                                accent = ConsolePalette.Gold,
                                valueText = String.format(Locale.US, "%.1f dB", punchy.band0.thresholdDb),
                                enabled = true,
                                onValueChange = { value ->
                                    onUpdatePunchy { s -> s.copy(band0 = s.band0.copy(thresholdDb = value)) }
                                },
                                onReset = {
                                    onUpdatePunchy { s -> s.copy(band0 = s.band0.copy(thresholdDb = punchyBand0Defaults.thresholdDb)) }
                                }
                            ),
                            DynamicsKnobSpec(
                                label = "B0 RAT",
                                value = punchy.band0.ratio,
                                valueRange = PunchyDynamicsSettings.BAND0_RATIO_RANGE,
                                step = 0.05f,
                                accent = ConsolePalette.Gold,
                                valueText = String.format(Locale.US, "%.2f:1", punchy.band0.ratio),
                                enabled = true,
                                onValueChange = { value ->
                                    onUpdatePunchy { s -> s.copy(band0 = s.band0.copy(ratio = value)) }
                                },
                                onReset = {
                                    onUpdatePunchy { s -> s.copy(band0 = s.band0.copy(ratio = punchyBand0Defaults.ratio)) }
                                }
                            ),
                            DynamicsKnobSpec(
                                label = "B0 PRE",
                                value = punchy.band0.preGainDb,
                                valueRange = PunchyDynamicsSettings.BAND0_PREGAIN_RANGE,
                                step = 0.1f,
                                accent = ConsolePalette.Gold,
                                valueText = String.format(Locale.US, "%+.1f dB", punchy.band0.preGainDb),
                                enabled = true,
                                onValueChange = { value ->
                                    onUpdatePunchy { s -> s.copy(band0 = s.band0.copy(preGainDb = value)) }
                                },
                                onReset = {
                                    onUpdatePunchy { s -> s.copy(band0 = s.band0.copy(preGainDb = punchyBand0Defaults.preGainDb)) }
                                }
                            )
                        ),
                        bottomRow = listOf(
                            DynamicsKnobSpec(
                                label = "MH THR",
                                value = punchy.midHigh.thresholdDb,
                                valueRange = PunchyDynamicsSettings.MID_HIGH_THRESHOLD_RANGE,
                                step = 0.5f,
                                accent = ConsolePalette.Cyan,
                                valueText = String.format(Locale.US, "%.1f dB", punchy.midHigh.thresholdDb),
                                enabled = true,
                                onValueChange = { value ->
                                    onUpdatePunchy { s -> s.copy(midHigh = s.midHigh.copy(thresholdDb = value)) }
                                },
                                onReset = {
                                    onUpdatePunchy { s -> s.copy(midHigh = s.midHigh.copy(thresholdDb = punchyMidHighDefaults.thresholdDb)) }
                                }
                            ),
                            DynamicsKnobSpec(
                                label = "MH RAT",
                                value = punchy.midHigh.ratio,
                                valueRange = PunchyDynamicsSettings.MID_HIGH_RATIO_RANGE,
                                step = 0.05f,
                                accent = ConsolePalette.Cyan,
                                valueText = String.format(Locale.US, "%.2f:1", punchy.midHigh.ratio),
                                enabled = true,
                                onValueChange = { value ->
                                    onUpdatePunchy { s -> s.copy(midHigh = s.midHigh.copy(ratio = value)) }
                                },
                                onReset = {
                                    onUpdatePunchy { s -> s.copy(midHigh = s.midHigh.copy(ratio = punchyMidHighDefaults.ratio)) }
                                }
                            )
                        ),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }

                DynamicsModule(
                    title = "PUNCHY LIMITER",
                    accent = ConsolePalette.Pink,
                    enabled = punchy.limiter.enabled,
                    onToggle = {
                        onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(enabled = !s.limiter.enabled)) }
                    },
                    badgeText = masterOutText,
                    badgeAccent = ConsolePalette.Green,
                    modifier = Modifier.weight(1f)
                ) {
                    TransferCurve(
                        thresholdDb = punchy.limiter.thresholdDb,
                        ratio = punchy.limiter.ratio,
                        kneeDb = 0f,
                        accent = ConsolePalette.Pink,
                        enabled = punchy.limiter.enabled,
                        infoText = String.format(Locale.US, "CEIL %.1f dB  •  %.1f:1", punchy.limiter.thresholdDb, punchy.limiter.ratio),
                        spectrumBands = spectrum.bands,
                        ecoMode = state.batterySaverEnabled
                    )
                    DynamicsKnobGrid(
                        topRow = listOf(
                            DynamicsKnobSpec(
                                label = "CEILING",
                                value = punchy.limiter.thresholdDb,
                                valueRange = PunchyDynamicsSettings.LIMITER_THRESHOLD_RANGE,
                                step = 0.1f,
                                accent = ConsolePalette.Pink,
                                valueText = String.format(Locale.US, "%.1f dB", punchy.limiter.thresholdDb),
                                enabled = punchy.limiter.enabled,
                                onValueChange = { value ->
                                    onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(thresholdDb = value)) }
                                },
                                onReset = {
                                    onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(thresholdDb = punchyLimiterDefaults.thresholdDb)) }
                                }
                            ),
                            DynamicsKnobSpec(
                                label = "RATIO",
                                value = punchy.limiter.ratio,
                                valueRange = PunchyDynamicsSettings.LIMITER_RATIO_RANGE,
                                step = 0.5f,
                                accent = ConsolePalette.Pink,
                                valueText = String.format(Locale.US, "%.1f:1", punchy.limiter.ratio),
                                enabled = punchy.limiter.enabled,
                                onValueChange = { value ->
                                    onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(ratio = value)) }
                                },
                                onReset = {
                                    onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(ratio = punchyLimiterDefaults.ratio)) }
                                }
                            )
                        ),
                        bottomRow = listOf(
                            DynamicsKnobSpec(
                                label = "ATTACK",
                                value = punchy.limiter.attackMs,
                                valueRange = PunchyDynamicsSettings.LIMITER_ATTACK_RANGE,
                                step = 0.2f,
                                accent = ConsolePalette.Pink,
                                valueText = String.format(Locale.US, "%.1f ms", punchy.limiter.attackMs),
                                enabled = punchy.limiter.enabled,
                                onValueChange = { value ->
                                    onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(attackMs = value)) }
                                },
                                onReset = {
                                    onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(attackMs = punchyLimiterDefaults.attackMs)) }
                                }
                            ),
                            DynamicsKnobSpec(
                                label = "RELEASE",
                                value = punchy.limiter.releaseMs,
                                valueRange = PunchyDynamicsSettings.LIMITER_RELEASE_RANGE,
                                step = 2f,
                                accent = ConsolePalette.Pink,
                                valueText = String.format(Locale.US, "%.0f ms", punchy.limiter.releaseMs),
                                enabled = punchy.limiter.enabled,
                                onValueChange = { value ->
                                    onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(releaseMs = value)) }
                                },
                                onReset = {
                                    onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(releaseMs = punchyLimiterDefaults.releaseMs)) }
                                }
                            )
                        ),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DynamicsModule(
                    title = "MULTI-BAND COMP",
                    accent = ConsolePalette.Cyan,
                    enabled = mbc.enabled,
                    onToggle = { onUpdateMbc { s -> s.copy(enabled = !s.enabled) } },
                    modifier = Modifier.weight(1.08f)
                ) {
                    TransferCurve(
                        thresholdDb = mbc.thresholdDb,
                        ratio = mbc.ratio,
                        kneeDb = mbc.kneeDb,
                        accent = ConsolePalette.Cyan,
                        enabled = mbc.enabled,
                        infoText = String.format(Locale.US, "THR %.0f dB  •  %.1f:1", mbc.thresholdDb, mbc.ratio),
                        spectrumBands = spectrum.bands,
                        ecoMode = state.batterySaverEnabled
                    )
                    DynamicsKnobGrid(
                        topRow = listOf(
                            DynamicsKnobSpec(
                                label = "THRESH",
                                value = mbc.thresholdDb,
                                valueRange = -60f..0f,
                                step = 1f,
                                accent = ConsolePalette.Cyan,
                                valueText = String.format(Locale.US, "%.0f dB", mbc.thresholdDb),
                                enabled = mbc.enabled,
                                onValueChange = { value -> onUpdateMbc { s -> s.copy(thresholdDb = value) } },
                                onReset = { onUpdateMbc { s -> s.copy(thresholdDb = mbcDefaults.thresholdDb) } }
                            ),
                            DynamicsKnobSpec(
                                label = "RATIO",
                                value = mbc.ratio,
                                valueRange = 1f..20f,
                                step = 0.5f,
                                accent = ConsolePalette.Cyan,
                                valueText = String.format(Locale.US, "%.1f:1", mbc.ratio),
                                enabled = mbc.enabled,
                                onValueChange = { value -> onUpdateMbc { s -> s.copy(ratio = value) } },
                                onReset = { onUpdateMbc { s -> s.copy(ratio = mbcDefaults.ratio) } }
                            ),
                            DynamicsKnobSpec(
                                label = "ATTACK",
                                value = mbc.attackMs,
                                valueRange = 0.1f..200f,
                                step = 1f,
                                accent = ConsolePalette.Cyan,
                                valueText = String.format(Locale.US, "%.0f ms", mbc.attackMs),
                                enabled = mbc.enabled,
                                onValueChange = { value -> onUpdateMbc { s -> s.copy(attackMs = value) } },
                                onReset = { onUpdateMbc { s -> s.copy(attackMs = mbcDefaults.attackMs) } }
                            )
                        ),
                        bottomRow = listOf(
                            DynamicsKnobSpec(
                                label = "RELEASE",
                                value = mbc.releaseMs,
                                valueRange = 5f..2000f,
                                step = 5f,
                                accent = ConsolePalette.Cyan,
                                valueText = String.format(Locale.US, "%.0f ms", mbc.releaseMs),
                                enabled = mbc.enabled,
                                onValueChange = { value -> onUpdateMbc { s -> s.copy(releaseMs = value) } },
                                onReset = { onUpdateMbc { s -> s.copy(releaseMs = mbcDefaults.releaseMs) } }
                            ),
                            DynamicsKnobSpec(
                                label = "KNEE",
                                value = mbc.kneeDb,
                                valueRange = 0f..30f,
                                step = 1f,
                                accent = ConsolePalette.Cyan,
                                valueText = String.format(Locale.US, "%.0f dB", mbc.kneeDb),
                                enabled = mbc.enabled,
                                onValueChange = { value -> onUpdateMbc { s -> s.copy(kneeDb = value) } },
                                onReset = { onUpdateMbc { s -> s.copy(kneeDb = mbcDefaults.kneeDb) } }
                            )
                        ),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }

                DynamicsModule(
                    title = "MASTER LIMITER",
                    accent = ConsolePalette.Pink,
                    enabled = limiter.enabled,
                    onToggle = { onUpdateLimiter { s -> s.copy(enabled = !s.enabled) } },
                    badgeText = masterOutText,
                    badgeAccent = ConsolePalette.Green,
                    modifier = Modifier.weight(1f)
                ) {
                    TransferCurve(
                        thresholdDb = limiter.thresholdDb,
                        ratio = limiter.ratio,
                        kneeDb = 0f,
                        accent = ConsolePalette.Pink,
                        enabled = limiter.enabled,
                        infoText = String.format(Locale.US, "CEIL %.1f dB  •  %.1f:1", limiter.thresholdDb, limiter.ratio),
                        spectrumBands = spectrum.bands,
                        ecoMode = state.batterySaverEnabled
                    )
                    DynamicsKnobGrid(
                        topRow = listOf(
                            DynamicsKnobSpec(
                                label = "CEILING",
                                value = limiter.thresholdDb,
                                valueRange = -20f..0f,
                                step = 0.5f,
                                accent = ConsolePalette.Pink,
                                valueText = String.format(Locale.US, "%.1f dB", limiter.thresholdDb),
                                enabled = limiter.enabled,
                                onValueChange = { value -> onUpdateLimiter { s -> s.copy(thresholdDb = value) } },
                                onReset = { onUpdateLimiter { s -> s.copy(thresholdDb = limiterDefaults.thresholdDb) } }
                            ),
                            DynamicsKnobSpec(
                                label = "RATIO",
                                value = limiter.ratio,
                                valueRange = 1f..20f,
                                step = 0.5f,
                                accent = ConsolePalette.Pink,
                                valueText = String.format(Locale.US, "%.1f:1", limiter.ratio),
                                enabled = limiter.enabled,
                                onValueChange = { value -> onUpdateLimiter { s -> s.copy(ratio = value) } },
                                onReset = { onUpdateLimiter { s -> s.copy(ratio = limiterDefaults.ratio) } }
                            )
                        ),
                        bottomRow = listOf(
                            DynamicsKnobSpec(
                                label = "ATTACK",
                                value = limiter.attackMs,
                                valueRange = 0.1f..100f,
                                step = 0.5f,
                                accent = ConsolePalette.Pink,
                                valueText = String.format(Locale.US, "%.1f ms", limiter.attackMs),
                                enabled = limiter.enabled,
                                onValueChange = { value -> onUpdateLimiter { s -> s.copy(attackMs = value) } },
                                onReset = { onUpdateLimiter { s -> s.copy(attackMs = limiterDefaults.attackMs) } }
                            ),
                            DynamicsKnobSpec(
                                label = "RELEASE",
                                value = limiter.releaseMs,
                                valueRange = 5f..1000f,
                                step = 5f,
                                accent = ConsolePalette.Pink,
                                valueText = String.format(Locale.US, "%.0f ms", limiter.releaseMs),
                                enabled = limiter.enabled,
                                onValueChange = { value -> onUpdateLimiter { s -> s.copy(releaseMs = value) } },
                                onReset = { onUpdateLimiter { s -> s.copy(releaseMs = limiterDefaults.releaseMs) } }
                            )
                        ),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun DynamicsKnobGrid(
    topRow: List<DynamicsKnobSpec>,
    bottomRow: List<DynamicsKnobSpec>,
    modifier: Modifier = Modifier
) {
    val maxCols = maxOf(topRow.size, bottomRow.size).coerceAtLeast(1)
    BoxWithConstraints(modifier = modifier) {
        val rowSpacing = 2.dp
        val rowHeight = ((maxHeight - rowSpacing) / 2f).coerceAtLeast(48.dp)
        // Sisakan ~24 dp per baris untuk label & nilai di bawah knob.
        val diameterByHeight = rowHeight - 30.dp
        val diameterByWidth = (maxWidth / maxCols) - 10.dp
        val diameter = minOf(diameterByHeight, diameterByWidth).coerceIn(38.dp, 68.dp)

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(rowSpacing, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DynamicsKnobRow(items = topRow, diameter = diameter, modifier = Modifier.weight(1f).fillMaxWidth())
            DynamicsKnobRow(items = bottomRow, diameter = diameter, modifier = Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun DynamicsKnobRow(
    items: List<DynamicsKnobSpec>,
    diameter: Dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { spec ->
            RotaryKnob(
                label = spec.label,
                value = spec.value,
                valueRange = spec.valueRange,
                step = spec.step,
                accent = spec.accent,
                valueText = spec.valueText,
                enabled = spec.enabled,
                onValueChange = spec.onValueChange,
                onReset = spec.onReset,
                diameter = diameter,
                scaleUnit = when {
                    spec.label.uppercase(Locale.US).contains("RAT") -> RotaryKnobUnit.RATIO
                    spec.valueText.contains(" dB") -> RotaryKnobUnit.DECIBEL
                    spec.valueText.contains(" ms") -> RotaryKnobUnit.MILLISECOND
                    else -> RotaryKnobUnit.PLAIN
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PunchyModeChip(enabled: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (enabled) ConsolePalette.Gold.copy(alpha = 0.24f) else Color(0xFF181B24),
        animationSpec = tween(220),
        label = "punchyBg"
    )
    val border by animateColorAsState(
        targetValue = if (enabled) ConsolePalette.Gold else Color(0xFF303A48),
        animationSpec = tween(220),
        label = "punchyBorder"
    )
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .heightIn(min = 18.dp)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (enabled) "PUNCHY ON" else "PUNCHY",
            color = if (enabled) ConsolePalette.GoldBright else ConsolePalette.TextMuted,
            fontSize = 6.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
        )
    }
}

@Composable
private fun DynamicsModule(
    title: String,
    accent: Color,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    badgeAccent: Color = ConsolePalette.Green,
    content: @Composable ColumnScope.() -> Unit
) {
    val accentAlpha = if (enabled) 0.7f else 0.28f
    ConsolePanelCard(
        modifier = modifier.fillMaxHeight(),
        borderColor = accent.copy(alpha = accentAlpha),
        topColor = when (accent) {
            ConsolePalette.Pink -> Color(0xFF20131B)
            ConsolePalette.Gold -> Color(0xFF1F1A11)
            else -> Color(0xFF0F1C26)
        },
        bottomColor = when (accent) {
            ConsolePalette.Pink -> Color(0xFF10090E)
            ConsolePalette.Gold -> Color(0xFF100D08)
            else -> Color(0xFF080E14)
        },
        contentPadding = 6.dp,
        verticalSpacing = 3.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                color = if (enabled) accent else ConsolePalette.TextDim,
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (badgeText != null) {
                ConsoleStatusChip(badgeText, ok = true, accent = badgeAccent)
            }
            ConsoleToggleChip(enabled = enabled, accent = accent, onClick = onToggle)
        }
        content()
    }
}

@Composable
internal fun ConsoleToggleChip(enabled: Boolean, accent: Color, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (enabled) accent.copy(alpha = 0.22f) else Color(0xFF181B24),
        animationSpec = tween(220),
        label = "toggleBg"
    )
    val border by animateColorAsState(
        targetValue = if (enabled) accent else Color(0xFF303A48),
        animationSpec = tween(220),
        label = "toggleBorder"
    )
    val dotColor by animateColorAsState(
        targetValue = if (enabled) accent else Color(0xFF4B5563),
        animationSpec = tween(220),
        label = "toggleDot"
    )
    val dotX by animateDpAsState(
        targetValue = if (enabled) 5.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 420f),
        label = "toggleDotX"
    )
    val glow by animateFloatAsState(
        targetValue = if (enabled) 0.32f else 0f,
        animationSpec = tween(220),
        label = "toggleGlow"
    )
    val shape = RoundedCornerShape(5.dp)
    Row(
        modifier = Modifier
            .width(56.dp)
            .height(20.dp)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.width(15.dp).height(11.dp), contentAlignment = Alignment.CenterStart) {
            Box(
                modifier = Modifier
                    .offset(x = dotX)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = glow))
            )
            Box(
                modifier = Modifier
                    .offset(x = dotX + 2.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Crossfade(targetState = enabled, animationSpec = tween(160), label = "toggleLabel") { on ->
                Text(
                    if (on) "ON" else "OFF",
                    color = if (on) ConsolePalette.TextPrimary else ConsolePalette.TextMuted,
                    fontSize = 7.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                )
            }
        }
    }
}

@Composable
internal fun ConsoleStatusChip(text: String, ok: Boolean, accent: Color) {
    val color = if (ok) accent else ConsolePalette.Red
    Box(
        modifier = Modifier
            .heightIn(min = 18.dp)
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = color,
            fontSize = 6.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
        )
    }
}

/** Kurva transfer kompresi/limiting (input -60..0 dB → output -60..0 dB) + spectrum live. */
@Composable
private fun TransferCurve(
    thresholdDb: Float,
    ratio: Float,
    kneeDb: Float,
    accent: Color,
    enabled: Boolean,
    infoText: String,
    spectrumBands: List<Float> = emptyList(),
    ecoMode: Boolean = false
) {
    val lineColor = if (enabled) accent else ConsolePalette.TextDim
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF0A0B14), Color(0xFF05060B))))
            .border(1.dp, Color(0xFF252C3C), RoundedCornerShape(5.dp))
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "IN → OUT",
                color = ConsolePalette.TextDim,
                fontSize = 5.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
            Text(
                infoText,
                color = lineColor,
                fontSize = 5.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
        }
        Canvas(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val w = size.width
            val h = size.height
            val padLeft = 2.dp.toPx()
            val padRight = 2.dp.toPx()
            val padTop = 2.dp.toPx()
            val padBottom = 3.dp.toPx()
            val plotW = (w - padLeft - padRight).coerceAtLeast(1f)
            val plotH = (h - padTop - padBottom).coerceAtLeast(1f)
            fun xFor(db: Float) = padLeft + ((db + 60f) / 60f) * plotW
            fun yFor(db: Float) = padTop + (1f - (db + 60f) / 60f) * plotH

            // Spectrum live di belakang kurva transfer
            if (spectrumBands.isNotEmpty()) {
                val barCount = if (ecoMode) 30 else 60
                val gap = 0.5.dp.toPx()
                val barWidth = ((plotW - gap * (barCount - 1)) / barCount).coerceAtLeast(1f)
                val minBarHeight = 1.2.dp.toPx()
                val lastIndex = spectrumBands.size - 1
                val srcStep = lastIndex.toFloat() / (barCount - 1).coerceAtLeast(1)
                for (i in 0 until barCount) {
                    val srcPos = i * srcStep
                    val srcIdx = srcPos.toInt().coerceIn(0, lastIndex)
                    val nextIdx = (srcIdx + 1).coerceIn(0, lastIndex)
                    val frac = srcPos - srcIdx
                    val smooth = frac * frac * (3f - 2f * frac)
                    val raw = (spectrumBands.getOrElse(srcIdx) { 0f } * (1f - smooth) +
                        spectrumBands.getOrElse(nextIdx) { 0f } * smooth).coerceIn(0f, 1f)
                    if (raw > 0.01f) {
                        val barHeight = maxOf(raw * plotH, minBarHeight)
                        val x = padLeft + i * (barWidth + gap)
                        drawRect(
                            color = spectrumMagnitudeColor(raw).copy(alpha = 0.36f),
                            topLeft = Offset(x, padTop + plotH - barHeight),
                            size = Size(barWidth, barHeight)
                        )
                    }
                }
            }

            // Grid
            val gridColor = Color(0xFF1B2230)
            for (db in listOf(-60f, -45f, -30f, -15f, 0f)) {
                val x = xFor(db)
                drawLine(gridColor, Offset(x, padTop), Offset(x, padTop + plotH), 1f)
                val y = yFor(db)
                drawLine(gridColor, Offset(padLeft, y), Offset(padLeft + plotW, y), 1f)
            }
            // Diagonal 1:1 (unity)
            drawLine(
                color = Color(0xFF2E3748),
                start = Offset(xFor(-60f), yFor(-60f)),
                end = Offset(xFor(0f), yFor(0f)),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))
            )
            // Threshold guide
            val thrX = xFor(thresholdDb)
            drawLine(
                color = lineColor.copy(alpha = 0.45f),
                start = Offset(thrX, padTop),
                end = Offset(thrX, padTop + plotH),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 3f))
            )

            // Kurva transfer aktual
            val safeRatio = ratio.coerceAtLeast(1f)
            val halfKnee = kneeDb / 2f
            val path = Path()
            val steps = 48
            for (i in 0..steps) {
                val inputDb = -60f + 60f * (i.toFloat() / steps)
                val outputDb = when {
                    halfKnee <= 0.01f || inputDb <= thresholdDb - halfKnee -> inputDb
                    inputDb >= thresholdDb + halfKnee ->
                        thresholdDb + (inputDb - thresholdDb) / safeRatio
                    else -> {
                        val x = inputDb - thresholdDb
                        val linear = x + (1f / safeRatio - 1f) * (x + halfKnee) * (x + halfKnee) / (4f * halfKnee)
                        thresholdDb + linear
                    }
                }.coerceIn(-60f, 0f)
                val point = Offset(xFor(inputDb), yFor(outputDb))
                if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            // Titik threshold
            drawCircle(
                color = lineColor,
                radius = 2.5.dp.toPx(),
                center = Offset(thrX, yFor(thresholdDb))
            )
        }
    }
}
