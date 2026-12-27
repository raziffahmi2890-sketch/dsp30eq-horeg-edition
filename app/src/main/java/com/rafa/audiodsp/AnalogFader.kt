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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val FADER_SCALE_LABELS = listOf(15f, 12f, 6f, 0f, -6f, -12f, -15f)

/**
 * Fader analog custom untuk 30 band EQ.
 *
 * - Skala dB di sisi kiri track
 * - Fader cap 3D dengan indikator horizontal dan LED aktif
 * - Drag vertikal presisi tanpa mengganggu horizontal scroll induk
 * - Double-tap pada knob mereset band ke 0.0 dB
 */
@Composable
fun AnalogFader(
    valueDb: Float,
    frequencyLabel: String,
    accent: Color,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnReset by rememberUpdatedState(onReset)
    var touched by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val topPadPx = with(density) { 10.dp.toPx() }
    val bottomPadPx = with(density) { 10.dp.toPx() }
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.LEFT
        }
    }
    val active = touched || abs(valueDb) > 0.05f

    Column(
        modifier = modifier
            .width(58.dp)
            .fillMaxHeight()
            .padding(horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = String.format(Locale.US, "%+.1f", valueDb),
            color = if (active) accent else ConsolePalette.TextMuted,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF0D0A15), Color(0xFF07050D))),
                    RoundedCornerShape(4.dp)
                )
                .border(1.dp, Color(0xFF2B2140), RoundedCornerShape(4.dp))
                .pointerInput(Unit) {
                    val pointerScope = this
                    var lastTapUptime = 0L
                    var lastTapPosition = Offset.Zero
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val slop = viewConfiguration.touchSlop
                        var dragging = false
                        var totalDx = 0f
                        var totalDy = 0f
                        var lastUptime = down.uptimeMillis
                        var lastPosition = down.position
                        fun applyPosition(position: Offset) {
                            val trackTop = topPadPx
                            val trackBottom = (pointerScope.size.height - bottomPadPx).coerceAtLeast(trackTop + 1f)
                            val normalized = ((position.y - trackTop) / (trackBottom - trackTop))
                                .coerceIn(0f, 1f)
                            val raw = EQ_MAX_DB - normalized * (EQ_MAX_DB - EQ_MIN_DB)
                            val snapped = (raw / 0.5f).roundToInt() * 0.5f
                            currentOnValueChange(snapped.coerceIn(EQ_MIN_DB, EQ_MAX_DB))
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            lastUptime = change.uptimeMillis
                            lastPosition = change.position
                            if (!change.pressed) break
                            val delta = change.position - change.previousPosition
                            totalDx += delta.x
                            totalDy += delta.y
                            if (!dragging) {
                                val vertical = abs(totalDy)
                                val horizontal = abs(totalDx)
                                if (horizontal > slop && horizontal >= vertical) {
                                    // Biarkan parent horizontalScroll mengambil alih gesture.
                                    break
                                }
                                if (vertical > slop && vertical > horizontal) {
                                    dragging = true
                                    touched = true
                                    applyPosition(change.position)
                                    change.consume()
                                }
                            } else {
                                applyPosition(change.position)
                                change.consume()
                            }
                        }
                        if (dragging) {
                            touched = false
                        } else {
                            val isTap = abs(totalDx) <= slop && abs(totalDy) <= slop
                            if (isTap) {
                                val elapsed = lastUptime - lastTapUptime
                                val distance = (lastPosition - lastTapPosition).getDistance()
                                if (elapsed <= 320L && distance < 28.dp.toPx()) {
                                    currentOnReset()
                                    lastTapUptime = 0L
                                } else {
                                    lastTapUptime = lastUptime
                                    lastTapPosition = lastPosition
                                }
                            }
                        }
                    }
                }
        ) {
            val trackTop = topPadPx
            val trackBottom = (size.height - bottomPadPx).coerceAtLeast(trackTop + 1f)
            val normalized = ((valueDb - EQ_MIN_DB) / (EQ_MAX_DB - EQ_MIN_DB)).coerceIn(0f, 1f)
            val knobY = trackBottom - normalized * (trackBottom - trackTop)
            drawFaderScale(labelPaint, trackTop, trackBottom)
            drawFaderSlotAndKnob(
                trackTop = trackTop,
                trackBottom = trackBottom,
                knobY = knobY,
                accent = accent,
                active = active
            )
        }
        Text(
            text = if (abs(valueDb) < 0.05f) "0.0" else String.format(Locale.US, "%.1f", valueDb),
            color = accent.copy(alpha = if (active) 0.95f else 0.55f),
            fontSize = 7.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
        Text(
            text = frequencyLabel,
            color = ConsolePalette.TextPrimary,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

private fun DrawScope.drawFaderScale(labelPaint: Paint, trackTop: Float, trackBottom: Float) {
    labelPaint.textSize = 6.5.sp.toPx()
    labelPaint.color = Color(0xFF9B8BBF).toArgb()
    val nativeCanvas = drawContext.canvas.nativeCanvas
    val labelX = 2.dp.toPx()
    val trackCenterX = size.width * 0.62f
    for (db in FADER_SCALE_LABELS) {
        val normalized = ((db - EQ_MIN_DB) / (EQ_MAX_DB - EQ_MIN_DB)).coerceIn(0f, 1f)
        val y = trackBottom - normalized * (trackBottom - trackTop)
        val text = if (db > 0f) "+${db.roundToInt()}" else db.roundToInt().toString()
        nativeCanvas.drawText(text, labelX, y + 2.dp.toPx(), labelPaint)
        val tickColor = if (abs(db) < 0.01f) Color(0xFF9AF2FF) else Color(0xFF53416F)
        val tickStart = 17.dp.toPx()
        val tickEnd = trackCenterX - 8.dp.toPx()
        if (tickEnd > tickStart) {
            drawLine(
                color = tickColor,
                start = Offset(tickStart, y),
                end = Offset(tickEnd, y),
                strokeWidth = if (abs(db) < 0.01f) 1.4.dp.toPx() else 1f
            )
        }
        val rightTickStart = trackCenterX + 6.dp.toPx() + 1.dp.toPx()
        val rightTickEnd = size.width - 2.dp.toPx()
        if (rightTickEnd > rightTickStart) {
            drawLine(
                color = tickColor,
                start = Offset(rightTickStart, y),
                end = Offset(rightTickEnd, y),
                strokeWidth = if (abs(db) < 0.01f) 1.4.dp.toPx() else 1f
            )
        }
    }
}

private fun DrawScope.drawFaderSlotAndKnob(
    trackTop: Float,
    trackBottom: Float,
    knobY: Float,
    accent: Color,
    active: Boolean
) {
    val trackCenterX = size.width * 0.62f
    val slotWidth = 12.dp.toPx()
    val slotLeft = trackCenterX - slotWidth / 2f
    val slotHeight = trackBottom - trackTop
    val slotRadius = slotWidth / 2f

    // Slot gelap vertikal.
    drawRoundRect(
        color = Color(0xFF0A0710),
        topLeft = Offset(slotLeft, trackTop),
        size = Size(slotWidth, slotHeight),
        cornerRadius = CornerRadius(slotRadius, slotRadius)
    )
    drawRoundRect(
        color = Color(0xFF4B3A6B),
        topLeft = Offset(slotLeft, trackTop),
        size = Size(slotWidth, slotHeight),
        cornerRadius = CornerRadius(slotRadius, slotRadius),
        style = Stroke(1.dp.toPx())
    )

    // Garis tengah/lubang track.
    drawLine(
        color = Color(0xFF1C152B),
        start = Offset(trackCenterX, trackTop + 2.dp.toPx()),
        end = Offset(trackCenterX, trackBottom - 2.dp.toPx()),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Isi aktif dari knob ke bawah.
    drawLine(
        color = accent.copy(alpha = if (active) 0.75f else 0.35f),
        start = Offset(trackCenterX, knobY),
        end = Offset(trackCenterX, trackBottom),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Bayangan knob.
    val knobWidth = 24.dp.toPx().coerceAtMost(size.width * 0.48f)
    val knobHeight = 18.dp.toPx()
    val knobLeft = (trackCenterX - knobWidth / 2f).coerceIn(0f, (size.width - knobWidth).coerceAtLeast(0f))
    val knobTop = (knobY - knobHeight / 2f).coerceIn(
        trackTop - knobHeight / 3f,
        (trackBottom - knobHeight * 2f / 3f).coerceAtLeast(trackTop - knobHeight / 3f)
    )
    drawRoundRect(
        color = Color(0xAA000000),
        topLeft = Offset(knobLeft + 1.5.dp.toPx(), knobTop + 2.5.dp.toPx()),
        size = Size(knobWidth, knobHeight),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    )
    // Body knob metalik dengan bevel 3D.
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFDCD4EF),
                Color(0xFFA59AC4),
                Color(0xFF6E628F),
                Color(0xFF3C3357)
            ),
            startY = knobTop,
            endY = knobTop + knobHeight
        ),
        topLeft = Offset(knobLeft, knobTop),
        size = Size(knobWidth, knobHeight),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    )
    drawRoundRect(
        color = Color(0xFF2A203F),
        topLeft = Offset(knobLeft, knobTop),
        size = Size(knobWidth, knobHeight),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = Stroke(1.dp.toPx())
    )
    // Highlight bevel atas.
    drawLine(
        color = Color.White.copy(alpha = 0.55f),
        start = Offset(knobLeft + 4.dp.toPx(), knobTop + 2.dp.toPx()),
        end = Offset(knobLeft + knobWidth - 4.dp.toPx(), knobTop + 2.dp.toPx()),
        strokeWidth = 1.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Garis indikator horizontal di tengah knob.
    drawLine(
        color = if (active) accent else Color(0xFF00C8E0),
        start = Offset(knobLeft + 3.dp.toPx(), knobTop + knobHeight / 2f),
        end = Offset(knobLeft + knobWidth - 3.dp.toPx(), knobTop + knobHeight / 2f),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Aksen LED menyala saat disentuh/aktif.
    val ledRadius = 2.dp.toPx()
    val ledCenter = Offset(knobLeft + knobWidth - 3.dp.toPx(), knobTop + 3.dp.toPx())
    if (active) {
        drawCircle(color = accent.copy(alpha = 0.35f), radius = ledRadius * 2.2f, center = ledCenter)
    }
    drawCircle(
        color = if (active) accent else Color(0xFF45385F),
        radius = ledRadius,
        center = ledCenter
    )
}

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
        // Kurva.
        val path = androidx.compose.ui.graphics.Path()
        for (index in 0 until Frequencies.BAND_COUNT) {
            val x = xFor(index.toFloat())
            val y = yFor(gains.getOrElse(index) { 0f }.coerceIn(EQ_MIN_DB, EQ_MAX_DB))
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.85f),
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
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
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = if (enabled) ConsolePalette.TextMuted else ConsolePalette.TextDim,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = valueText,
                color = if (enabled) accent else ConsolePalette.TextDim,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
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
