package com.rafa.audiodsp

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin

/** Palet warna konsol gelap ala TaGunner EQ Premium. */
object ConsolePalette {
    val Background = Color(0xFF07060D)
    val PanelTop = Color(0xFF1C162B)
    val PanelBottom = Color(0xFF0F0C17)
    val PanelDeep = Color(0xFF0B0912)
    val Border = Color(0xFF4A346B)
    val BorderBright = Color(0xFF8A56C8)
    val BorderSoft = Color(0xFF2D2244)
    val TextPrimary = Color(0xFFF4F0FF)
    val TextMuted = Color(0xFFB9A9D9)
    val TextDim = Color(0xFF7D6F9C)
    val Gold = Color(0xFFE7B45A)
    val GoldBright = Color(0xFFFFD27A)
    val Cyan = Color(0xFF4FE8FF)
    val CyanSoft = Color(0xFF9AF2FF)
    val Pink = Color(0xFFFF5C86)
    val PinkSoft = Color(0xFFFFA0B8)
    val PinkFill = Color(0xFF3A1326)
    val Red = Color(0xFFFF6B5A)
    val Green = Color(0xFF4DF58B)
    val MeterOff = Color(0xFF15291E)
    val PurpleLine = Color(0xFF211833)
    val PurpleDot = Color(0xFF43315F)
    val Curve = Color(0xFFF7F4FF)
}

internal const val EQ_MIN_DB = -12f
internal const val EQ_MAX_DB = 12f

enum class EqChannel { LEFT, RIGHT }

enum class ToolId(val label: String) {
    MID("MID"),
    EQ_60("EQ 60"),
    AMP("AMP"),
    FX("FX"),
    DYN("DYN"),
    MAT("MAT"),
    FAT("FAT"),
    FILTER("FILTER"),
    LIM("LIM"),
    HFE("HFE"),
    LINE("LINE"),
    BAL("BAL"),
    PHASE("PHASE"),
    LOUD("LOUD")
}

/** Panel konsol dengan gradasi gelap dan garis tepi ungu neon. */
fun Modifier.consolePanel(
    shape: Shape = RoundedCornerShape(10.dp),
    borderColor: Color = ConsolePalette.Border,
    borderWidth: Dp = 1.dp,
    topColor: Color = ConsolePalette.PanelTop,
    bottomColor: Color = ConsolePalette.PanelBottom
): Modifier {
    val background = Brush.verticalGradient(listOf(topColor, bottomColor))
    val borderBrush = Brush.verticalGradient(
        listOf(borderColor.copy(alpha = 0.95f), borderColor.copy(alpha = 0.55f))
    )
    return this
        .clip(shape)
        .background(background, shape)
        .border(borderWidth, borderBrush, shape)
}

@Composable
fun ConsoleHeader(
    masterOn: Boolean,
    onMasterToggle: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    if (compact) {
        Column(
            modifier = modifier.fillMaxWidth().height(84.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HeaderTitlePanel(modifier = Modifier.weight(1.7f).fillMaxHeight())
                HeaderStatusPanel(masterOn = masterOn, modifier = Modifier.weight(1f).fillMaxHeight())
            }
            Row(
                modifier = Modifier.weight(0.62f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HeaderDspButton(
                    masterOn = masterOn,
                    onMasterToggle = onMasterToggle,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                HeaderSuperPanel(modifier = Modifier.weight(1.3f).fillMaxHeight())
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth().height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeaderTitlePanel(modifier = Modifier.weight(1.9f).fillMaxHeight())
            HeaderStatusPanel(masterOn = masterOn, modifier = Modifier.weight(1.05f).fillMaxHeight())
            HeaderDspButton(
                masterOn = masterOn,
                onMasterToggle = onMasterToggle,
                modifier = Modifier.weight(0.72f).fillMaxHeight()
            )
            HeaderSuperPanel(modifier = Modifier.weight(0.95f).fillMaxHeight())
        }
    }
}

@Composable
private fun HeaderTitlePanel(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.consolePanel(shape = RoundedCornerShape(9.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(start = 10.dp, end = 2.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "DIGITAL SOUND CONSOLE",
                color = ConsolePalette.CyanSoft,
                fontSize = 7.5.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp,
                maxLines = 1
            )
            Text(
                text = "RafaDSP EQ Premium",
                color = ConsolePalette.TextPrimary,
                fontSize = 16.sp,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        EqualizerBars(
            modifier = Modifier
                .width(46.dp)
                .height(28.dp)
                .padding(end = 8.dp)
        )
    }
}

@Composable
private fun HeaderStatusPanel(masterOn: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.consolePanel(shape = RoundedCornerShape(9.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Column {
            Text(
                text = "DSP STATUS",
                color = ConsolePalette.Gold,
                fontSize = 7.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.8.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (masterOn) ConsolePalette.Green else ConsolePalette.Red)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (masterOn) "Aktif" else "Mati",
                    color = if (masterOn) ConsolePalette.Green else ConsolePalette.Red,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun HeaderDspButton(
    masterOn: Boolean,
    onMasterToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .consolePanel(
                shape = RoundedCornerShape(9.dp),
                borderColor = if (masterOn) ConsolePalette.Cyan else ConsolePalette.Border
            )
            .clickable(onClick = onMasterToggle),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PowerIcon(
                color = if (masterOn) ConsolePalette.Cyan else ConsolePalette.TextMuted,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (masterOn) "DSP ON" else "DSP OFF",
                color = if (masterOn) ConsolePalette.Cyan else ConsolePalette.TextPrimary,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HeaderSuperPanel(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.consolePanel(shape = RoundedCornerShape(9.dp), borderColor = ConsolePalette.BorderSoft),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(ConsolePalette.Gold)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = "SUPER DSP READY",
            color = ConsolePalette.TextPrimary,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    }
}

@Composable
private fun EqualizerBars(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "headerEq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "headerEqPhase"
    )
    Canvas(modifier = modifier) {
        val barCount = 5
        val gap = size.width * 0.055f
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val baseHeights = listOf(0.35f, 0.72f, 0.48f, 0.96f, 0.62f)
        for (i in 0 until barCount) {
            val wave = 0.16f * sin(phase * 2f * PI.toFloat() + i * 0.9f)
            val heightFraction = (baseHeights[i] + wave).coerceIn(0.2f, 1f)
            val barHeight = size.height * heightFraction
            val top = size.height - barHeight
            val brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFB9FF6A), ConsolePalette.Cyan),
                startY = top,
                endY = size.height
            )
            drawRoundRect(
                brush = brush,
                topLeft = Offset(i * (barWidth + gap), top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth * 0.3f, barWidth * 0.3f)
            )
        }
    }
}

@Composable
private fun PowerIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.12f
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(stroke, stroke),
            size = Size(size.width - stroke * 2, size.height - stroke * 2),
            style = Stroke(stroke, cap = StrokeCap.Round)
        )
        drawLine(
            color = color,
            start = Offset(size.width / 2f, 0f),
            end = Offset(size.width / 2f, size.height * 0.52f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun ToolTabBar(
    selected: ToolId,
    onSelect: (ToolId) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .consolePanel(shape = RoundedCornerShape(9.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 5.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToolId.entries.forEach { tool ->
            val isSelected = tool == selected
            val shape = RoundedCornerShape(6.dp)
            val borderColor = if (isSelected) ConsolePalette.Pink else Color(0xFF3A2B55)
            val background = if (isSelected) {
                Brush.verticalGradient(listOf(Color(0xFF45172B), Color(0xFF24101D)))
            } else {
                Brush.verticalGradient(listOf(Color(0xFF171222), Color(0xFF100C19)))
            }
            Column(
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(background, shape)
                    .border(1.dp, borderColor, shape)
                    .clickable { onSelect(tool) }
                    .padding(horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ToolGlyph(
                    tool = tool,
                    color = if (isSelected) ConsolePalette.PinkSoft else ConsolePalette.Gold,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = tool.label,
                    color = if (isSelected) ConsolePalette.PinkSoft else Color(0xFFC7B9A4),
                    fontSize = 6.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun ToolGlyph(tool: ToolId, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = (w * 0.11f).coerceAtLeast(1.2f)
        val cap = StrokeCap.Round
        when (tool) {
            ToolId.MID -> {
                drawLine(color, Offset(w * 0.25f, h * 0.78f), Offset(w * 0.25f, h * 0.42f), stroke, cap)
                drawLine(color, Offset(w * 0.50f, h * 0.78f), Offset(w * 0.50f, h * 0.20f), stroke, cap)
                drawLine(color, Offset(w * 0.75f, h * 0.78f), Offset(w * 0.75f, h * 0.55f), stroke, cap)
                drawLine(color, Offset(w * 0.15f, h * 0.86f), Offset(w * 0.85f, h * 0.86f), stroke * 0.8f, cap)
            }
            ToolId.EQ_60 -> {
                val xs = listOf(0.22f, 0.42f, 0.62f, 0.82f)
                val tops = listOf(0.55f, 0.30f, 0.62f, 0.22f)
                for (i in xs.indices) {
                    drawLine(color, Offset(w * xs[i], h * 0.88f), Offset(w * xs[i], h * tops[i]), stroke, cap)
                    drawCircle(color, stroke * 0.75f, Offset(w * xs[i], h * tops[i]))
                }
            }
            ToolId.AMP -> {
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.16f)
                    lineTo(w * 0.86f, h * 0.82f)
                    lineTo(w * 0.14f, h * 0.82f)
                    close()
                }
                drawPath(path, color, style = Stroke(stroke, join = StrokeJoin.Round))
                drawLine(color, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.7f), stroke * 0.8f, cap)
            }
            ToolId.FX -> {
                drawLine(color, Offset(w * 0.5f, h * 0.12f), Offset(w * 0.5f, h * 0.88f), stroke, cap)
                drawLine(color, Offset(w * 0.12f, h * 0.5f), Offset(w * 0.88f, h * 0.5f), stroke, cap)
                drawLine(color, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), stroke * 0.7f, cap)
                drawLine(color, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), stroke * 0.7f, cap)
                drawCircle(color, stroke * 0.7f, Offset(w * 0.5f, h * 0.5f))
            }
            ToolId.DYN -> {
                val path = Path()
                val steps = 20
                for (i in 0..steps) {
                    val x = w * i / steps
                    val y = h * (0.5f + 0.34f * sin(i * 0.8f))
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color, style = Stroke(stroke, cap = cap, join = StrokeJoin.Round))
            }
            ToolId.MAT -> {
                for (row in 0..1) {
                    for (col in 0..1) {
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(w * (0.16f + col * 0.38f), h * (0.16f + row * 0.38f)),
                            size = Size(w * 0.28f, h * 0.28f),
                            cornerRadius = CornerRadius(stroke * 0.6f, stroke * 0.6f)
                        )
                    }
                }
            }
            ToolId.FAT -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.22f, h * 0.30f),
                    size = Size(w * 0.56f, h * 0.48f),
                    cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                    style = Stroke(stroke)
                )
                drawLine(color, Offset(w * 0.35f, h * 0.54f), Offset(w * 0.65f, h * 0.54f), stroke * 0.8f, cap)
                drawLine(color, Offset(w * 0.5f, h * 0.10f), Offset(w * 0.5f, h * 0.30f), stroke * 0.8f, cap)
            }
            ToolId.FILTER -> {
                val path = Path().apply {
                    moveTo(w * 0.14f, h * 0.18f)
                    lineTo(w * 0.86f, h * 0.18f)
                    lineTo(w * 0.58f, h * 0.52f)
                    lineTo(w * 0.58f, h * 0.84f)
                    lineTo(w * 0.42f, h * 0.84f)
                    lineTo(w * 0.42f, h * 0.52f)
                    close()
                }
                drawPath(path, color, style = Stroke(stroke, join = StrokeJoin.Round))
            }
            ToolId.LIM -> {
                drawLine(color, Offset(w * 0.12f, h * 0.5f), Offset(w * 0.88f, h * 0.5f), stroke, cap)
                drawLine(color, Offset(w * 0.2f, h * 0.78f), Offset(w * 0.8f, h * 0.78f), stroke, cap)
                drawLine(color, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.16f), stroke, cap)
                drawLine(color, Offset(w * 0.32f, h * 0.32f), Offset(w * 0.5f, h * 0.14f), stroke, cap)
                drawLine(color, Offset(w * 0.68f, h * 0.32f), Offset(w * 0.5f, h * 0.14f), stroke, cap)
            }
            ToolId.HFE -> {
                drawArc(
                    color = color,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.12f, h * 0.32f),
                    size = Size(w * 0.76f, h * 0.56f),
                    style = Stroke(stroke, cap = cap)
                )
                drawLine(color, Offset(w * 0.44f, h * 0.82f), Offset(w * 0.6f, h * 0.6f), stroke * 0.8f, cap)
                drawLine(color, Offset(w * 0.6f, h * 0.6f), Offset(w * 0.78f, h * 0.82f), stroke * 0.8f, cap)
            }
            ToolId.LINE -> {
                drawLine(color, Offset(w * 0.2f, h * 0.78f), Offset(w * 0.8f, h * 0.22f), stroke, cap)
                drawCircle(color, w * 0.11f, Offset(w * 0.2f, h * 0.78f), style = Stroke(stroke))
                drawCircle(color, w * 0.11f, Offset(w * 0.8f, h * 0.22f), style = Stroke(stroke))
            }
            ToolId.BAL -> {
                drawLine(color, Offset(w * 0.35f, h * 0.84f), Offset(w * 0.35f, h * 0.16f), stroke, cap)
                drawLine(color, Offset(w * 0.65f, h * 0.84f), Offset(w * 0.65f, h * 0.16f), stroke, cap)
                drawCircle(color, stroke * 1.1f, Offset(w * 0.35f, h * 0.4f))
                drawCircle(color, stroke * 1.1f, Offset(w * 0.65f, h * 0.6f))
            }
            ToolId.PHASE -> {
                drawCircle(color, w * 0.27f, Offset(w * 0.36f, h * 0.5f), style = Stroke(stroke))
                drawCircle(color, w * 0.27f, Offset(w * 0.64f, h * 0.5f), style = Stroke(stroke))
            }
            ToolId.LOUD -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.12f, h * 0.38f),
                    size = Size(w * 0.22f, h * 0.24f),
                    cornerRadius = CornerRadius(stroke * 0.5f, stroke * 0.5f)
                )
                val path = Path().apply {
                    moveTo(w * 0.34f, h * 0.38f)
                    lineTo(w * 0.62f, h * 0.18f)
                    lineTo(w * 0.62f, h * 0.82f)
                    lineTo(w * 0.34f, h * 0.62f)
                    close()
                }
                drawPath(path, color, style = Stroke(stroke, join = StrokeJoin.Round))
                drawArc(
                    color = color,
                    startAngle = -50f,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = Offset(w * 0.52f, h * 0.28f),
                    size = Size(w * 0.34f, h * 0.44f),
                    style = Stroke(stroke * 0.85f, cap = cap)
                )
            }
        }
    }
}

@Composable
fun FilterTabBar(
    bandCount: Int,
    fineTune: Boolean,
    sweep: Boolean,
    linkLR: Boolean,
    onBandCountChange: (Int) -> Unit,
    onFineTuneToggle: () -> Unit,
    onSweepToggle: () -> Unit,
    onLinkToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().height(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "EQ 60 L/R",
            color = ConsolePalette.TextPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            modifier = Modifier.padding(start = 2.dp)
        )
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(5, 10, 15, 30, 35, 45, 60).forEach { count ->
                FilterPill(
                    text = "EQ $count",
                    active = bandCount == count,
                    accent = ConsolePalette.Pink,
                    activeFill = ConsolePalette.PinkFill,
                    onClick = { onBandCountChange(count) }
                )
            }
            FilterPill(
                text = "FINE TUNE",
                active = fineTune,
                accent = ConsolePalette.Cyan,
                activeFill = Color(0xFF0E2C35),
                onClick = onFineTuneToggle
            )
            FilterPill(
                text = "SWEEP",
                active = sweep,
                accent = ConsolePalette.Cyan,
                activeFill = Color(0xFF0E2C35),
                onClick = onSweepToggle
            )
            FilterPill(
                text = "LINK L/R",
                active = linkLR,
                accent = ConsolePalette.Green,
                activeFill = Color(0xFF103020),
                showDot = true,
                onClick = onLinkToggle
            )
        }
    }
}

@Composable
private fun FilterPill(
    text: String,
    active: Boolean,
    accent: Color,
    activeFill: Color,
    showDot: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(5.dp)
    val background = if (active) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), activeFill))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF171322), Color(0xFF0E0B15)))
    }
    val borderColor = if (active) accent else Color(0xFF3B2C56)
    Row(
        modifier = Modifier
            .height(21.dp)
            .clip(shape)
            .background(background, shape)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = text,
            color = if (active) ConsolePalette.TextPrimary else Color(0xFFD5C8B8),
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.3.sp,
            maxLines = 1
        )
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (active) ConsolePalette.Green else Color(0xFF5B5268))
            )
        }
    }
}

@Composable
fun MasterVolumeStrip(
    channel: EqChannel,
    volumeDb: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLeft = channel == EqChannel.LEFT
    val accent = if (isLeft) ConsolePalette.Cyan else ConsolePalette.Pink
    val currentOnVolumeChange by rememberUpdatedState(onVolumeChange)
    val meterPhase = rememberMeterPhase()
    Column(
        modifier = modifier
            .fillMaxHeight()
            .consolePanel(shape = RoundedCornerShape(9.dp), borderColor = Color(0xFF5A3D82))
            .padding(horizontal = 3.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isLeft) "L VOL" else "R VOL",
            color = ConsolePalette.TextPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
        Text(
            text = if (isLeft) "LEFT" else "RIGHT",
            color = accent,
            fontSize = 6.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "SET",
                color = ConsolePalette.Gold,
                fontSize = 5.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(channel) {
                    val pointerScope = this
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun update(position: Offset) {
                            val height = pointerScope.size.height.toFloat().coerceAtLeast(1f)
                            val normalized = (position.y / height).coerceIn(0f, 1f)
                            val db = -60f + normalized * 60f
                            val rounded = (db / 0.5f).roundToInt() * 0.5f
                            currentOnVolumeChange(rounded)
                        }
                        update(down.position)
                        down.consume()
                        drag(down.id) { change ->
                            update(change.position)
                            change.consume()
                        }
                    }
                }
        ) {
            drawMasterFader(volumeDb = volumeDb, meterPhase = meterPhase, accent = accent)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "${volumeDb.roundToInt()} dB",
            color = ConsolePalette.TextPrimary,
            fontSize = 9.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun rememberMeterPhase(): Float {
    val transition = rememberInfiniteTransition(label = "meter")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)),
        label = "meterPhase"
    )
    return phase
}

private fun DrawScope.drawMasterFader(volumeDb: Float, meterPhase: Float, accent: Color) {
    val w = size.width
    val h = size.height
    val trackWidth = 10.dp.toPx().coerceAtMost(w * 0.34f)
    val trackX = w * 0.36f
    val trackTop = 3.dp.toPx()
    val trackBottom = (h - 3.dp.toPx()).coerceAtLeast(trackTop + 1f)
    val trackHeight = trackBottom - trackTop
    val trackLeft = trackX - trackWidth / 2f
    val radius = trackWidth / 2f

    drawRoundRect(
        color = Color(0xFF0A0811),
        topLeft = Offset(trackLeft, trackTop),
        size = Size(trackWidth, trackHeight),
        cornerRadius = CornerRadius(radius, radius)
    )
    drawRoundRect(
        color = Color(0xFF5B3F86),
        topLeft = Offset(trackLeft, trackTop),
        size = Size(trackWidth, trackHeight),
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(1.dp.toPx())
    )

    val tickCount = 10
    for (i in 0..tickCount) {
        val y = trackTop + trackHeight * i / tickCount
        val tickLen = 3.dp.toPx()
        drawLine(
            color = Color(0xFF4A3A68),
            start = Offset(trackLeft - tickLen, y),
            end = Offset(trackLeft - 1.dp.toPx(), y),
            strokeWidth = 1f
        )
        drawLine(
            color = Color(0xFF3B2D56),
            start = Offset(trackLeft + trackWidth + 1.dp.toPx(), y),
            end = Offset(trackLeft + trackWidth + tickLen, y),
            strokeWidth = 1f
        )
    }

    val normalized = ((volumeDb + 60f) / 60f).coerceIn(0f, 1f)
    val handleY = trackTop + (1f - normalized) * trackHeight

    // Garis aktif dari handle ke bawah track.
    drawLine(
        color = accent.copy(alpha = 0.5f),
        start = Offset(trackX, handleY),
        end = Offset(trackX, trackBottom),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Handle fader metalik.
    val handleWidth = (20.dp.toPx()).coerceAtMost(w * 0.72f)
    val handleHeight = 11.dp.toPx()
    val handleLeft = (trackX - handleWidth / 2f).coerceIn(0f, (w - handleWidth).coerceAtLeast(0f))
    val handleMinTop = trackTop - 2.dp.toPx()
    val handleMaxTop = trackBottom - handleHeight + 2.dp.toPx()
    val rawHandleTop = handleY - handleHeight / 2f
    val handleTop = if (handleMaxTop >= handleMinTop) {
        rawHandleTop.coerceIn(handleMinTop, handleMaxTop)
    } else {
        handleMinTop
    }
    val handleBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFFFFFFFF), Color(0xFFC5BADF), Color(0xFF8D82AB)),
        startY = handleTop,
        endY = handleTop + handleHeight
    )
    drawRoundRect(
        brush = handleBrush,
        topLeft = Offset(handleLeft, handleTop),
        size = Size(handleWidth, handleHeight),
        cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
    )
    drawRoundRect(
        color = Color(0xFF30264A),
        topLeft = Offset(handleLeft, handleTop),
        size = Size(handleWidth, handleHeight),
        cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
        style = Stroke(1.dp.toPx())
    )
    val gripInset = handleWidth * 0.22f
    drawLine(
        color = Color(0xFF4A3C65),
        start = Offset(handleLeft + gripInset, handleTop + handleHeight * 0.42f),
        end = Offset(handleLeft + handleWidth - gripInset, handleTop + handleHeight * 0.42f),
        strokeWidth = 1f
    )
    drawLine(
        color = Color(0xFF4A3C65),
        start = Offset(handleLeft + gripInset, handleTop + handleHeight * 0.62f),
        end = Offset(handleLeft + handleWidth - gripInset, handleTop + handleHeight * 0.62f),
        strokeWidth = 1f
    )

    // LED level meter di kanan track.
    val segments = 14
    val meterWidth = 6.dp.toPx().coerceAtMost(w * 0.24f)
    val meterLeft = (w * 0.82f - meterWidth / 2f).coerceIn(0f, (w - meterWidth).coerceAtLeast(0f))
    val segmentGap = 1.5.dp.toPx()
    val segmentHeight = ((trackHeight - segmentGap * (segments - 1)) / segments).coerceAtLeast(1f)
    val wobble = 0.11f * sin(meterPhase * 2f * PI.toFloat()) + 0.04f * sin(meterPhase * 4f * PI.toFloat() + 1.3f)
    val level = (0.30f + 0.55f * normalized + wobble).coerceIn(0.08f, 1f)
    val litSegments = (level * segments).roundToInt().coerceIn(1, segments)
    for (segment in 0 until segments) {
        val segmentBottom = trackBottom - segment * (segmentHeight + segmentGap)
        val segmentTop = segmentBottom - segmentHeight
        val lit = segment < litSegments
        val color = if (lit) {
            lerp(Color(0xFF2EE879), Color(0xFFC2FF7A), segment / (segments - 1f))
        } else {
            ConsolePalette.MeterOff
        }
        drawRoundRect(
            color = color,
            topLeft = Offset(meterLeft, segmentTop),
            size = Size(meterWidth, segmentHeight),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        )
    }
}

@Composable
fun EqChannelPanel(
    channel: EqChannel,
    gains: List<Float>,
    bandCount: Int,
    fineTune: Boolean,
    sweep: Boolean,
    onGainRangeChange: (EqChannel, Int, Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLeft = channel == EqChannel.LEFT
    val accent = if (isLeft) ConsolePalette.CyanSoft else ConsolePalette.PinkSoft
    val currentOnGainRangeChange by rememberUpdatedState(onGainRangeChange)
    val density = LocalDensity.current
    val labelHeightPx = with(density) { 11.dp.toPx() }
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
    }
    val dbPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.LEFT
        }
    }
    val sweepPhase = if (sweep) {
        val transition = rememberInfiniteTransition(label = "sweep")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)),
            label = "sweepPhase"
        )
        phase
    } else {
        0f
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .consolePanel(shape = RoundedCornerShape(8.dp), borderColor = Color(0xFF5A3D82))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .width(40.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(5.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF181224), Color(0xFF0D0A16))))
                .border(1.dp, Color(0xFF3B2C58), RoundedCornerShape(5.dp))
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (isLeft) "L" else "R",
                color = accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "$bandCount BAND",
                color = ConsolePalette.Gold,
                fontSize = 5.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
            Text(
                text = "dB",
                color = ConsolePalette.Gold,
                fontSize = 5.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Spacer(modifier = Modifier.width(3.dp))
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(4.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF0E0B18), Color(0xFF090711))))
                .pointerInput(channel, bandCount, fineTune) {
                    val pointerScope = this
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun updatePosition(position: Offset) {
                            val currentSize = pointerScope.size
                            val width = currentSize.width.toFloat().coerceAtLeast(1f)
                            val height = currentSize.height.toFloat().coerceAtLeast(1f)
                            val plotBottom = (height - labelHeightPx).coerceAtLeast(1f)
                            val yNorm = (position.y / plotBottom).coerceIn(0f, 1f)
                            val rawGain = EQ_MAX_DB - yNorm * (EQ_MAX_DB - EQ_MIN_DB)
                            val step = if (fineTune) 0.25f else 0.5f
                            val gain = ((rawGain / step).roundToInt() * step).coerceIn(EQ_MIN_DB, EQ_MAX_DB)
                            val band = ((position.x / width) * bandCount).toInt().coerceIn(0, bandCount - 1)
                            val start = band * 60 / bandCount
                            val end = (((band + 1) * 60) / bandCount).coerceAtLeast(start + 1).coerceAtMost(60)
                            currentOnGainRangeChange(channel, start, end, gain)
                        }
                        updatePosition(down.position)
                        down.consume()
                        drag(down.id) { change ->
                            updatePosition(change.position)
                            change.consume()
                        }
                    }
                }
        ) {
            drawEqGraph(
                gains = gains,
                bandCount = bandCount,
                sweepPhase = if (sweep) sweepPhase else null,
                labelHeightPx = labelHeightPx,
                labelPaint = labelPaint,
                dbPaint = dbPaint,
                accent = accent
            )
        }
    }
}

private fun DrawScope.drawEqGraph(
    gains: List<Float>,
    bandCount: Int,
    sweepPhase: Float?,
    labelHeightPx: Float,
    labelPaint: Paint,
    dbPaint: Paint,
    accent: Color
) {
    val w = size.width
    val h = size.height
    val plotBottom = (h - labelHeightPx).coerceAtLeast(1f)
    val safeGains = List(60) { index ->
        gains.getOrElse(index * gains.size / 60) { 0f }.coerceIn(EQ_MIN_DB, EQ_MAX_DB)
    }
    fun xForIndex(index: Float): Float = (index + 0.5f) / 60f * w
    fun yForGain(gain: Float): Float {
        val norm = ((EQ_MAX_DB - gain) / (EQ_MAX_DB - EQ_MIN_DB)).coerceIn(0f, 1f)
        return norm * plotBottom
    }

    val zeroY = yForGain(0f)

    // Garis bantu horizontal.
    for (i in 0..4) {
        val y = plotBottom * i / 4f
        drawLine(
            color = Color(0xFF261C3C),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = 1f
        )
    }
    drawLine(
        color = Color(0xFF3B2C5B),
        start = Offset(0f, zeroY),
        end = Offset(w, zeroY),
        strokeWidth = 1.5f
    )

    // Kolom vertikal bergaya LED untuk 60 band.
    val columnSpacing = w / 60f
    val dotRadius = 0.7.dp.toPx()
    for (i in 0 until 60) {
        val x = xForIndex(i.toFloat())
        drawLine(
            color = ConsolePalette.PurpleLine,
            start = Offset(x, 0f),
            end = Offset(x, plotBottom),
            strokeWidth = 0.7.dp.toPx().coerceAtLeast(1f)
        )
        if (columnSpacing > 4.dp.toPx()) {
            for (dot in 1 until 8) {
                val dotY = plotBottom * dot / 8f
                drawCircle(
                    color = ConsolePalette.PurpleDot,
                    radius = dotRadius,
                    center = Offset(x, dotY),
                    alpha = 0.65f
                )
            }
        }
    }

    // Segmen aktif dari garis 0 dB menuju gain tiap band.
    for (i in 0 until 60) {
        val x = xForIndex(i.toFloat())
        val y = yForGain(safeGains[i])
        drawLine(
            color = accent.copy(alpha = 0.35f),
            start = Offset(x, minOf(zeroY, y)),
            end = Offset(x, maxOf(zeroY, y)),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Kurva putih bertitik yang menghubungkan 60 band.
    val curvePath = Path()
    for (i in 0 until 60) {
        val x = xForIndex(i.toFloat())
        val y = yForGain(safeGains[i])
        if (i == 0) curvePath.moveTo(x, y) else curvePath.lineTo(x, y)
    }
    drawPath(
        path = curvePath,
        color = accent.copy(alpha = 0.22f),
        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = curvePath,
        color = ConsolePalette.Curve.copy(alpha = 0.85f),
        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    for (i in 0 until 60) {
        val point = Offset(xForIndex(i.toFloat()), yForGain(safeGains[i]))
        drawCircle(color = accent.copy(alpha = 0.35f), radius = 2.6.dp.toPx(), center = point)
        drawCircle(color = ConsolePalette.Curve.copy(alpha = 0.95f), radius = 1.1.dp.toPx(), center = point)
    }

    // Label dB tipis di sisi kiri.
    val nativeCanvas = drawContext.canvas.nativeCanvas
    dbPaint.textSize = 4.2.sp.toPx()
    dbPaint.color = Color(0xFF8E7DB3).toArgb()
    nativeCanvas.drawText("+12", 2.dp.toPx(), 5.dp.toPx(), dbPaint)
    nativeCanvas.drawText("0", 2.dp.toPx(), zeroY - 1.dp.toPx(), dbPaint)
    nativeCanvas.drawText("-12", 2.dp.toPx(), plotBottom - 1.dp.toPx(), dbPaint)

    // Label frekuensi di bawah grafik. Pada layar sempit, label ditipiskan
    // otomatis agar tidak saling bertumpuk.
    labelPaint.textSize = if (bandCount >= 30) 4.2.sp.toPx() else 6.sp.toPx()
    labelPaint.color = Color(0xFFC4B4E4).toArgb()
    val labelBaseline = h - 1.5.dp.toPx()
    val labelSpacing = w / bandCount
    val labelReferenceWidth = labelPaint.measureText("88.8K") * 1.08f
    val labelStep = if (bandCount > 15 && labelSpacing < labelReferenceWidth) {
        ceil(labelReferenceWidth / labelSpacing).toInt().coerceAtLeast(2)
    } else {
        1
    }
    for (band in 0 until bandCount step labelStep) {
        val start = band * 60 / bandCount
        val end = (((band + 1) * 60) / bandCount).coerceAtLeast(start + 1).coerceAtMost(60)
        val center = (start + end - 1) / 2f
        val x = ((start + end) / 2f) / 60f * w
        val label = Frequencies.eq60Label(center.roundToInt().coerceIn(0, 59))
        nativeCanvas.drawText(label, x, labelBaseline, labelPaint)
    }

    // Efek sapuan SWEEP.
    if (sweepPhase != null) {
        val sweepX = sweepPhase * w
        val halfWidth = 12.dp.toPx()
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, accent.copy(alpha = 0.14f), Color.Transparent),
                startX = sweepX - halfWidth,
                endX = sweepX + halfWidth
            ),
            topLeft = Offset(sweepX - halfWidth, 0f),
            size = Size(halfWidth * 2f, plotBottom)
        )
        drawLine(
            color = accent.copy(alpha = 0.7f),
            start = Offset(sweepX, 0f),
            end = Offset(sweepX, plotBottom),
            strokeWidth = 1.2.dp.toPx()
        )
    }
}
