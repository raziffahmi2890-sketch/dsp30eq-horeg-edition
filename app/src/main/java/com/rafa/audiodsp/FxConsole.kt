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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    modifier: Modifier = Modifier
) {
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
                BassBoostVisual(fx.bassBoost, active)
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
                StereoStageVisual(fx.virtualizer, active)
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
                BalanceVisual(fx.balance, active)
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

/** Kurva shelf bass yang naik sesuai strength (20 Hz – 20 kHz). */
@Composable
private fun BassBoostVisual(strength: Float, active: Boolean) {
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

/** Panggung stereo L/R yang melebar sesuai width. */
@Composable
private fun StereoStageVisual(width: Float, active: Boolean) {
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

/** Indikator balance L/C/R. */
@Composable
private fun BalanceVisual(balance: Float, active: Boolean) {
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
            val cy = h * 0.58f
            val pad = 10.dp.toPx()
            val barW = (w - pad * 2).coerceAtLeast(1f)
            val cx = pad + barW / 2f
            val barH = 8.dp.toPx()

            // Skala tick
            for (i in -4..4) {
                val x = cx + (barW / 2f) * (i / 4f)
                drawLine(
                    color = Color(0xFF33293A),
                    start = Offset(x, cy + barH / 2f + 2.dp.toPx()),
                    end = Offset(x, cy + barH / 2f + (if (i == 0) 7.dp else 4.dp).toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            // Track
            drawRoundRect(
                color = Color(0xFF0A0810),
                topLeft = Offset(pad, cy - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barH / 2f, barH / 2f)
            )
            val markerX = cx + (barW / 2f) * (balance / 100f)
            val startX = minOf(cx, markerX)
            val fillW = abs(markerX - cx).coerceAtLeast(1f)
            drawRoundRect(
                color = color.copy(alpha = 0.85f),
                topLeft = Offset(startX, cy - barH / 2f),
                size = Size(fillW, barH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barH / 2f, barH / 2f)
            )
            // Center + marker
            drawLine(Color(0xFF6B5A75), Offset(cx, cy - 11.dp.toPx()), Offset(cx, cy + 11.dp.toPx()), 1.dp.toPx())
            drawLine(color, Offset(markerX, cy - 12.dp.toPx()), Offset(markerX, cy + 12.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
        }
        FxVisualLabels(
            left = "L",
            center = balanceLabel(balance),
            right = "R",
            color = color
        )
    }
}
