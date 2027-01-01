package com.rafa.audiodsp

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Editor kurva "Touch Draw": tarik jari di atas kanvas 30 band untuk menggambar
 * kurva EQ secara langsung.
 */
@Composable
fun TouchCurveEditor(
    gains: List<Float>,
    accent: Color,
    onPaintRange: (fromIndex: Int, fromGain: Float, toIndex: Int, toGain: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnPaint by rememberUpdatedState(onPaintRange)
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
    }
    Canvas(
        modifier = modifier
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0E0B18), Color(0xFF08060F))),
                RoundedCornerShape(8.dp)
            )
            .border(1.dp, Color(0xFF3B2C58), RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .pointerInput(Unit) {
                val pointerScope = this
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun toBandGain(position: Offset): Pair<Int, Float> {
                        val w = pointerScope.size.width.toFloat().coerceAtLeast(1f)
                        val h = pointerScope.size.height.toFloat().coerceAtLeast(1f)
                        val plotBottom = (h - 14.dp.toPx()).coerceAtLeast(1f)
                        val index = ((position.x / w) * Frequencies.BAND_COUNT)
                            .toInt().coerceIn(0, Frequencies.BAND_COUNT - 1)
                        val normalized = (position.y / plotBottom).coerceIn(0f, 1f)
                        val raw = EQ_MAX_DB - normalized * (EQ_MAX_DB - EQ_MIN_DB)
                        val snapped = ((raw / 0.5f).roundToInt() * 0.5f).coerceIn(EQ_MIN_DB, EQ_MAX_DB)
                        return index to snapped
                    }
                    var last = toBandGain(down.position)
                    currentOnPaint(last.first, last.second, last.first, last.second)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val next = toBandGain(change.position)
                        currentOnPaint(last.first, last.second, next.first, next.second)
                        last = next
                        change.consume()
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val plotBottom = (h - 14.dp.toPx()).coerceAtLeast(1f)
        fun xFor(index: Float): Float = (index + 0.5f) / Frequencies.BAND_COUNT * w
        fun yFor(gain: Float): Float {
            val normalized = ((EQ_MAX_DB - gain) / (EQ_MAX_DB - EQ_MIN_DB)).coerceIn(0f, 1f)
            return normalized * plotBottom
        }
        val zeroY = yFor(0f)

        // Grid dB.
        for (db in listOf(15f, 12f, 6f, 0f, -6f, -12f, -15f)) {
            val y = yFor(db)
            drawLine(
                color = if (abs(db) < 0.01f) Color(0xFF4A3A6C) else Color(0xFF241A38),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (abs(db) < 0.01f) 1.5f else 1f
            )
        }
        // Kolom 30 band.
        for (index in 0 until Frequencies.BAND_COUNT) {
            val x = xFor(index.toFloat())
            val gain = gains.getOrElse(index) { 0f }.coerceIn(EQ_MIN_DB, EQ_MAX_DB)
            drawLine(
                color = Color(0xFF1D1530),
                start = Offset(x, 0f),
                end = Offset(x, plotBottom),
                strokeWidth = 1f
            )
            val y = yFor(gain)
            drawLine(
                color = accent.copy(alpha = 0.65f),
                start = Offset(x, zeroY),
                end = Offset(x, y),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = accent, radius = 2.dp.toPx(), center = Offset(x, y))
        }
        // Kurva halus (Catmull-Rom → cubic Bezier) dengan area fill & glow.
        val points = List(Frequencies.BAND_COUNT) { index ->
            xFor(index.toFloat()) to yFor(gains.getOrElse(index) { 0f }.coerceIn(EQ_MIN_DB, EQ_MAX_DB))
        }
        val curve = Path().apply {
            moveTo(points.first().first, points.first().second)
            for (i in 0 until points.lastIndex) {
                val p0 = points[(i - 1).coerceAtLeast(0)]
                val p1 = points[i]
                val p2 = points[i + 1]
                val p3 = points[(i + 2).coerceAtMost(points.lastIndex)]
                val c1x = p1.first + (p2.first - p0.first) / 6f
                val c1y = (p1.second + (p2.second - p0.second) / 6f).coerceIn(0f, plotBottom)
                val c2x = p2.first - (p3.first - p1.first) / 6f
                val c2y = (p2.second - (p3.second - p1.second) / 6f).coerceIn(0f, plotBottom)
                cubicTo(c1x, c1y, c2x, c2y, p2.first, p2.second)
            }
        }
        val fill = Path().apply {
            addPath(curve)
            lineTo(points.last().first, zeroY)
            lineTo(points.first().first, zeroY)
            close()
        }
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.02f)),
                startY = 0f,
                endY = plotBottom
            )
        )
        drawPath(
            path = curve,
            color = accent.copy(alpha = 0.28f),
            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = curve,
            color = ConsolePalette.CurveGreen.copy(alpha = 0.98f),
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Label frekuensi (subset agar tidak bertumpuk).
        labelPaint.textSize = 7.sp.toPx()
        labelPaint.color = Color(0xFFB9A9D9).toArgb()
        val nativeCanvas = drawContext.canvas.nativeCanvas
        val step = if (w < 700.dp.toPx()) 5 else 3
        for (index in 0 until Frequencies.BAND_COUNT step step) {
            nativeCanvas.drawText(
                Frequencies.label(index),
                xFor(index.toFloat()),
                h - 2.dp.toPx(),
                labelPaint
            )
        }
    }
}

/**
 * Slider horizontal custom bergaya konsol untuk parameter rack.
 */
@Composable
fun ConsoleSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    accent: Color,
    valueText: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var dragging by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = if (enabled) ConsolePalette.TextMuted else ConsolePalette.TextDim,
                fontSize = 6.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = valueText,
                color = if (enabled) accent else ConsolePalette.TextDim,
                fontSize = 6.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(1.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .pointerInput(enabled, valueRange.start, valueRange.endInclusive, step) {
                    if (!enabled) return@pointerInput
                    val pointerScope = this
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun update(position: Offset) {
                            val width = pointerScope.size.width.toFloat().coerceAtLeast(1f)
                            val fraction = (position.x / width).coerceIn(0f, 1f)
                            val raw = valueRange.start + fraction * (valueRange.endInclusive - valueRange.start)
                            val snapped = if (step > 0f) {
                                (raw / step).roundToInt() * step
                            } else {
                                raw
                            }
                            currentOnValueChange(snapped.coerceIn(valueRange.start, valueRange.endInclusive))
                        }
                        dragging = true
                        update(down.position)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            update(change.position)
                            change.consume()
                        }
                        dragging = false
                    }
                }
        ) {
            val w = size.width
            val centerY = size.height / 2f
            val fraction = if (valueRange.endInclusive > valueRange.start) {
                ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
            } else {
                0f
            }
            val trackHeight = 8.dp.toPx()
            drawRoundRect(
                color = Color(0xFF090710),
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(w, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            )
            drawRoundRect(
                color = Color(0xFF3B2C58),
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(w, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
                style = Stroke(1.dp.toPx())
            )
            drawRoundRect(
                color = accent.copy(alpha = if (enabled) 0.85f else 0.25f),
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(w * fraction, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            )
            val thumbX = (w * fraction).coerceIn(8.dp.toPx(), (w - 8.dp.toPx()).coerceAtLeast(8.dp.toPx()))
            if (dragging) {
                drawCircle(
                    color = accent.copy(alpha = 0.28f),
                    radius = 12.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFF0ECFA), Color(0xFFA89CC6), Color(0xFF51446F))
                ),
                topLeft = Offset(thumbX - 6.dp.toPx(), centerY - 9.dp.toPx()),
                size = Size(12.dp.toPx(), 18.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            drawLine(
                color = accent,
                start = Offset(thumbX - 3.dp.toPx(), centerY),
                end = Offset(thumbX + 3.dp.toPx(), centerY),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
