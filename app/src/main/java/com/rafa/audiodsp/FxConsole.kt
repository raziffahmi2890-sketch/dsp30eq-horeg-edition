package com.rafa.audiodsp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

/**
 * Rack FX ala plugin DAW: tiga modul berdampingan (Bass Boost, Stereo Widener,
 * L/R Balance) dengan visualisasi langsung dan kontrol padat.
 */
@Composable
fun Rack3FxScreen(
    state: UiState,
    onUpdateFx: ((FxSettings) -> FxSettings) -> Unit,
    onBypassToggle: () -> Unit,
    spatial8dEnabled: Boolean = false,
    spatial8dSpeedHz: Float = 0.18f,
    onToggleSpatial8d: () -> Unit = {},
    onSpatial8dSpeedChange: (Float) -> Unit = {},
    spectrumState: StateFlow<SpectrumState>? = null,
    hasRecordAudioPermission: Boolean = false,
    onRequestRecordAudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val fallbackSpectrumFlow = remember { MutableStateFlow(SpectrumState()) }
    val spectrum by (spectrumState ?: fallbackSpectrumFlow).collectAsStateWithLifecycle()
    val fx = state.fx
    val active = !fx.bypass

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        ConsolePanelCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ConsolePalette.Gold.copy(alpha = 0.45f),
            topColor = Color(0xFF181612),
            bottomColor = Color(0xFF0B0A08),
            contentPadding = 5.dp,
            verticalSpacing = 0.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "FX  •  BASS BOOST + STEREO WIDENER + L/R BALANCE",
                    color = ConsolePalette.Gold,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.weight(1f))
                if (!hasRecordAudioPermission) {
                    ConsoleActionButton(
                        text = "IZINKAN MIC",
                        accent = ConsolePalette.Pink,
                        onClick = onRequestRecordAudio,
                        modifier = Modifier.height(22.dp)
                    )
                }
                TogglePill(
                    text = "8D SPATIAL",
                    active = spatial8dEnabled,
                    accent = ConsolePalette.Cyan,
                    onClick = onToggleSpatial8d,
                    showDot = true
                )
                if (spatial8dEnabled) {
                    listOf(0.10f to "SLOW", 0.18f to "NORM", 0.30f to "FAST").forEach { (hz, label) ->
                        TogglePill(
                            text = label,
                            active = kotlin.math.abs(spatial8dSpeedHz - hz) < 0.001f,
                            accent = ConsolePalette.Gold,
                            onClick = { onSpatial8dSpeedChange(hz) }
                        )
                    }
                }
                ConsoleStatusChip("BASS ${if (state.output.bassBoostAvailable) "HW" else "N/A"}", state.output.bassBoostAvailable, ConsolePalette.Gold)
                ConsoleStatusChip("WIDE ${if (state.output.virtualizerAvailable) "HW" else "N/A"}", state.output.virtualizerAvailable, ConsolePalette.Cyan)
                ConsoleToggleChip(enabled = active, accent = ConsolePalette.Gold, onClick = onBypassToggle)
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Modul 1: Bass Boost
            FxModule(
                title = "BASS BOOST",
                accent = ConsolePalette.Gold,
                enabled = active,
                modifier = Modifier.weight(1f)
            ) {
                BassBoostVisual(
                    strength = fx.bassBoost,
                    active = active,
                    spectrumBands = spectrum.bands,
                    ecoMode = state.batterySaverEnabled
                )
                RotaryKnob(
                    label = "SUB",
                    value = fx.bassBoost,
                    valueRange = 0f..1000f,
                    step = 10f,
                    accent = ConsolePalette.Gold,
                    valueText = "${fx.bassBoost.toInt()} / 1000",
                    enabled = active,
                    onValueChange = { value -> onUpdateFx { s -> s.copy(bassBoost = value) } },
                    onReset = { onUpdateFx { s -> s.copy(bassBoost = 0f) } },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    diameter = 104.dp,
                    scaleUnit = RotaryKnobUnit.PERCENT
                )
                FxFootnote(
                    text = if (state.output.bassBoostAvailable) {
                        "BassBoost global (session 0) • aktif saat > 0"
                    } else {
                        "Hardware N/A • gunakan fader bass di EQ"
                    },
                    ok = state.output.bassBoostAvailable
                )
            }

            // Modul 2: Stereo Widener
            FxModule(
                title = "STEREO WIDENER",
                accent = ConsolePalette.Cyan,
                enabled = active,
                modifier = Modifier.weight(1f)
            ) {
                StereoStageVisual(
                    width = fx.virtualizer,
                    active = active,
                    spectrumBands = spectrum.bands,
                    ecoMode = state.batterySaverEnabled
                )
                RotaryKnob(
                    label = "WIDTH",
                    value = fx.virtualizer,
                    valueRange = 0f..1000f,
                    step = 10f,
                    accent = ConsolePalette.Cyan,
                    valueText = "${fx.virtualizer.toInt()} / 1000",
                    enabled = active,
                    onValueChange = { value -> onUpdateFx { s -> s.copy(virtualizer = value) } },
                    onReset = { onUpdateFx { s -> s.copy(virtualizer = 0f) } },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    diameter = 104.dp,
                    scaleUnit = RotaryKnobUnit.PERCENT
                )
                FxFootnote(
                    text = if (state.output.virtualizerAvailable) {
                        "Virtualizer global • panggung stereo"
                    } else {
                        "Hardware N/A pada perangkat ini"
                    },
                    ok = state.output.virtualizerAvailable
                )
            }

            // Modul 3: L/R Balance
            FxModule(
                title = "L / R BALANCE",
                accent = ConsolePalette.Pink,
                enabled = active,
                modifier = Modifier.weight(1f)
            ) {
                BalanceVisual(
                    balance = fx.balance,
                    active = active,
                    spectrumBands = spectrum.bands,
                    ecoMode = state.batterySaverEnabled
                )
                RotaryKnob(
                    label = "PAN",
                    value = fx.balance,
                    valueRange = -100f..100f,
                    step = 1f,
                    accent = ConsolePalette.Pink,
                    valueText = balanceLabel(fx.balance),
                    enabled = active,
                    onValueChange = { value -> onUpdateFx { s -> s.copy(balance = value) } },
                    onReset = { onUpdateFx { s -> s.copy(balance = 0f) } },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    diameter = 104.dp,
                    centerZero = true,
                    scaleUnit = RotaryKnobUnit.PLAIN
                )
                val trimDb = abs(fx.balance) / 100f * 6f
                FxFootnote(
                    text = "Input trim L/R ±6 dB • ${String.format(java.util.Locale.US, "%.1f dB", trimDb)}",
                    ok = true
                )
            }
        }
    }
}

@Composable
private fun FxModule(
    title: String,
    accent: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScopeContent.() -> Unit
) {
    ConsolePanelCard(
        modifier = modifier.fillMaxHeight(),
        borderColor = accent.copy(alpha = if (enabled) 0.7f else 0.28f),
        topColor = Color(0xFF141824),
        bottomColor = Color(0xFF090B11),
        contentPadding = 6.dp,
        verticalSpacing = 3.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                title,
                color = if (enabled) accent else ConsolePalette.TextDim,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        content()
    }
}

// Alias untuk scope Column (menghindari import tambahan di file ini)
private typealias ColumnScopeContent = androidx.compose.foundation.layout.ColumnScope

@Composable
private fun FxFootnote(text: String, ok: Boolean) {
    Text(
        text = text,
        color = if (ok) ConsolePalette.TextDim else ConsolePalette.Gold,
        fontSize = 5.8.sp,
        fontFamily = FontFamily.Monospace,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun FxVisualLabels(left: String, center: String, right: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 5.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            left,
            color = if (left.length == 1) color else ConsolePalette.TextDim,
            fontSize = 5.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.width(if (left.length == 1) 12.dp else 38.dp)
        )
        Text(
            center,
            color = color,
            fontSize = 5.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        Text(
            right,
            color = if (right.length == 1) color else ConsolePalette.TextDim,
            fontSize = 5.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.width(if (right.length == 1) 12.dp else 38.dp)
        )
    }
}

private fun balanceLabel(balance: Float): String = when {
    abs(balance) < 0.5f -> "CENTER"
    balance > 0f -> "R ${balance.toInt()}"
    else -> "L ${(-balance).toInt()}"
}

/** Kurva shelf bass + spectrum LED kolom (model segmented column). */
@Composable
private fun BassBoostVisual(
    strength: Float,
    active: Boolean,
    spectrumBands: List<Float> = emptyList(),
    ecoMode: Boolean = false
) {
    val color = if (active) ConsolePalette.Gold else ConsolePalette.TextDim
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF0F0D0B), Color(0xFF060608))))
            .border(1.dp, Color(0xFF2A2620), RoundedCornerShape(5.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val padY = 6.dp.toPx()
            val usableH = (h - padY * 2).coerceAtLeast(1f)
            val midY = padY + usableH * 0.62f
            val grid = Color(0xFF221E1A)
            for (i in 1..5) {
                val x = w * i / 6f
                drawLine(grid, Offset(x, 0f), Offset(x, h), 1f)
            }
            drawLine(grid, Offset(0f, midY), Offset(w, midY), 1f)

            // Spectrum model: kolom LED bersegmen, hangat di bass
            if (spectrumBands.isNotEmpty()) {
                val count = if (ecoMode) 15 else 30
                val baseY = h - 1.dp.toPx()
                val maxH = usableH * 0.56f
                val segments = 7
                val segH = (maxH / segments).coerceAtLeast(1f)
                val gapX = 0.7.dp.toPx()
                val barW = (w / count - gapX).coerceAtLeast(1f)
                for (i in 0 until count) {
                    val raw = if (ecoMode) {
                        (spectrumBands.getOrElse(i * 2) { 0f } + spectrumBands.getOrElse(i * 2 + 1) { 0f }) * 0.5f
                    } else {
                        spectrumBands.getOrElse(i) { 0f }
                    }.coerceIn(0f, 1f)
                    if (raw <= 0.012f) continue
                    val lit = (raw * segments).toInt().coerceIn(1, segments)
                    val x = i * (w / count) + gapX * 0.5f
                    for (s in 0 until lit) {
                        val intensity = s / (segments - 1f)
                        val segColor = if (active) {
                            lerp(Color(0xFF6A4418), ConsolePalette.GoldBright, intensity)
                        } else {
                            ConsolePalette.TextDim
                        }
                        val y = baseY - (s + 1) * segH
                        drawRect(
                            color = segColor.copy(alpha = (0.18f + intensity * 0.42f) * (0.35f + raw * 0.65f)),
                            topLeft = Offset(x, y + 0.5.dp.toPx()),
                            size = Size(barW, (segH - 1.dp.toPx()).coerceAtLeast(1f))
                        )
                    }
                }
            }

            val boost = (strength / 1000f) * usableH * 0.48f
            val path = Path()
            val steps = 40
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                // Shelf miring: kuat di bass, turun ke 0 di ~400 Hz (t ≈ 0.55)
                val shape = (1f - (t / 0.55f).coerceIn(0f, 1f)).let { v -> v * v * (3f - 2f * v) }
                val y = midY - boost * shape
                val x = w * t
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(color.copy(alpha = 0.25f), radius = 10.dp.toPx(), center = Offset(w * 0.08f, midY - boost))
        }
        FxVisualLabels(
            left = "20 Hz",
            center = "SUB +${(strength / 1000f * 12f).toInt()} dB",
            right = "20 kHz",
            color = color
        )
    }
}

/** Panggung stereo L/R + spectrum cermin (model mirrored bars). */
@Composable
private fun StereoStageVisual(
    width: Float,
    active: Boolean,
    spectrumBands: List<Float> = emptyList(),
    ecoMode: Boolean = false
) {
    val color = if (active) ConsolePalette.Cyan else ConsolePalette.TextDim
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF09121A), Color(0xFF05080D))))
            .border(1.dp, Color(0xFF1E2A36), RoundedCornerShape(5.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cy = h * 0.56f
            val cx = w / 2f
            val spread = (0.10f + 0.32f * (width / 1000f)) * w
            val grid = Color(0xFF16232E)
            for (i in 1..5) {
                val x = w * i / 6f
                drawLine(grid, Offset(x, 0f), Offset(x, h), 1f)
            }
            drawLine(grid, Offset(cx, 0f), Offset(cx, h), 1f)

            // Spectrum model: wave cermin atas-bawah (stereo spectrum wave)
            if (spectrumBands.isNotEmpty()) {
                val samples = if (ecoMode) 32 else 64
                val maxAmp = (minOf(cy - 8.dp.toPx(), h - cy - 2.dp.toPx())).coerceAtLeast(4.dp.toPx())
                val widthScale = 0.78f + 0.22f * (width / 1000f).coerceIn(0f, 1f)
                val topPoints = ArrayList<Offset>(samples)
                val bottomPoints = ArrayList<Offset>(samples)
                for (i in 0 until samples) {
                    val t = i.toFloat() / (samples - 1)
                    val raw = interpolateBand(spectrumBands, t, smooth = true).coerceIn(0f, 1f)
                    val amp = raw * maxAmp * widthScale
                    val x = w * t
                    topPoints.add(Offset(x, cy - amp))
                    bottomPoints.add(Offset(x, cy + amp))
                }
                val area = Path()
                topPoints.forEachIndexed { index, point ->
                    if (index == 0) area.moveTo(point.x, point.y) else area.lineTo(point.x, point.y)
                }
                for (i in bottomPoints.indices.reversed()) {
                    area.lineTo(bottomPoints[i].x, bottomPoints[i].y)
                }
                area.close()
                val waveColor = if (active) ConsolePalette.Cyan else ConsolePalette.TextDim
                drawPath(area, color = waveColor.copy(alpha = if (active) 0.10f else 0.04f))

                val upper = Path()
                topPoints.forEachIndexed { index, point ->
                    if (index == 0) upper.moveTo(point.x, point.y) else upper.lineTo(point.x, point.y)
                }
                val lower = Path()
                bottomPoints.forEachIndexed { index, point ->
                    if (index == 0) lower.moveTo(point.x, point.y) else lower.lineTo(point.x, point.y)
                }
                val glow = if (active) 0.18f else 0.06f
                val strokeMain = if (active) 0.9f else 0.32f
                drawPath(upper, waveColor.copy(alpha = glow), style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
                drawPath(lower, waveColor.copy(alpha = glow), style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
                drawPath(upper, waveColor.copy(alpha = strokeMain), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
                drawPath(lower, waveColor.copy(alpha = strokeMain), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
            }

            val left = Offset(cx - spread, cy)
            val right = Offset(cx + spread, cy)
            // Pancaran / panggung
            drawLine(color.copy(alpha = 0.35f), left, right, strokeWidth = 1.5.dp.toPx())
            drawCircle(color.copy(alpha = 0.14f), radius = 14.dp.toPx(), center = left)
            drawCircle(color.copy(alpha = 0.14f), radius = 14.dp.toPx(), center = right)
            drawCircle(color, radius = 5.dp.toPx(), center = left)
            drawCircle(color, radius = 5.dp.toPx(), center = right)
            drawLine(
                color = color.copy(alpha = 0.5f),
                start = Offset(cx, cy - 16.dp.toPx()),
                end = Offset(cx, cy + 16.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }
        FxVisualLabels(
            left = "L",
            center = "STAGE ${(width / 1000f * 100f).toInt()}%",
            right = "R",
            color = color
        )
    }
}

/** Indikator balance L/C/R + spectrum ribbon (model smooth waveform). */
@Composable
private fun BalanceVisual(
    balance: Float,
    active: Boolean,
    spectrumBands: List<Float> = emptyList(),
    ecoMode: Boolean = false
) {
    val color = if (active) ConsolePalette.Pink else ConsolePalette.TextDim
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF130F16), Color(0xFF07060A))))
            .border(1.dp, Color(0xFF2B2230), RoundedCornerShape(5.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pad = 10.dp.toPx()
            val barW = (w - pad * 2).coerceAtLeast(1f)
            val cx = pad + barW / 2f
            val trayY = h * 0.80f
            val barH = 6.dp.toPx()
            val waveBaseY = h * 0.44f

            // Spectrum model: spectrum wave, bobot L/R mengikuti balance
            if (spectrumBands.isNotEmpty()) {
                val pan = (balance / 100f).coerceIn(-1f, 1f)
                val leftGain = if (pan > 0f) 1f - pan * 0.78f else 1f
                val rightGain = if (pan < 0f) 1f + pan * 0.78f else 1f
                val maxAmp = (h * 0.27f).coerceAtLeast(4.dp.toPx())
                val samples = if (ecoMode) 32 else 64
                val points = ArrayList<Offset>(samples)
                for (i in 0 until samples) {
                    val t = i.toFloat() / (samples - 1)
                    val raw = interpolateBand(spectrumBands, t, smooth = true).coerceIn(0f, 1f)
                    val sideMix = smoothStep(((t - 0.32f) / 0.36f).coerceIn(0f, 1f))
                    val gain = leftGain * (1f - sideMix) + rightGain * sideMix
                    val amp = raw * gain * maxAmp
                    points.add(Offset(pad + barW * t, waveBaseY - amp))
                }
                val waveColor = if (active) ConsolePalette.Pink else ConsolePalette.TextDim
                val fill = Path()
                fill.moveTo(pad, waveBaseY)
                points.forEach { point -> fill.lineTo(point.x, point.y) }
                fill.lineTo(pad + barW, waveBaseY)
                fill.close()
                drawPath(fill, color = waveColor.copy(alpha = if (active) 0.14f else 0.05f))

                val wave = Path()
                points.forEachIndexed { index, point ->
                    if (index == 0) wave.moveTo(point.x, point.y) else wave.lineTo(point.x, point.y)
                }
                drawPath(
                    wave,
                    color = waveColor.copy(alpha = if (active) 0.18f else 0.06f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    wave,
                    color = waveColor.copy(alpha = if (active) 0.9f else 0.32f),
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Skala tick
            for (i in -4..4) {
                val x = cx + (barW / 2f) * (i / 4f)
                drawLine(
                    color = Color(0xFF33293A),
                    start = Offset(x, trayY + barH / 2f + 1.5.dp.toPx()),
                    end = Offset(x, trayY + barH / 2f + (if (i == 0) 6.dp else 3.5.dp).toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            // Track
            drawRoundRect(
                color = Color(0xFF0A0810),
                topLeft = Offset(pad, trayY - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barH / 2f, barH / 2f)
            )
            val markerX = cx + (barW / 2f) * (balance / 100f)
            val startX = minOf(cx, markerX)
            val fillW = abs(markerX - cx).coerceAtLeast(1f)
            drawRoundRect(
                color = color.copy(alpha = 0.85f),
                topLeft = Offset(startX, trayY - barH / 2f),
                size = Size(fillW, barH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barH / 2f, barH / 2f)
            )
            // Center + marker
            drawLine(Color(0xFF6B5A75), Offset(cx, trayY - 8.dp.toPx()), Offset(cx, trayY + 8.dp.toPx()), 1.dp.toPx())
            drawLine(color, Offset(markerX, trayY - 9.dp.toPx()), Offset(markerX, trayY + 9.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
        }
        FxVisualLabels(
            left = "L",
            center = balanceLabel(balance),
            right = "R",
            color = color
        )
    }
}

private fun smoothStep(v: Float): Float {
    val c = v.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

private fun interpolateBand(bands: List<Float>, t: Float, smooth: Boolean = false): Float {
    if (bands.isEmpty()) return 0f
    val last = bands.size - 1
    val pos = t.coerceIn(0f, 1f) * last
    val idx = pos.toInt().coerceIn(0, last)
    val next = (idx + 1).coerceIn(0, last)
    val frac = pos - idx
    val blend = if (smooth) smoothStep(frac) else frac
    return (bands.getOrElse(idx) { 0f } * (1f - blend) + bands.getOrElse(next) { 0f } * blend)
        .coerceIn(0f, 1f)
}
