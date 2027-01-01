package com.rafa.audiodsp

import android.graphics.Paint
import android.graphics.Typeface

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val KNOB_START_ANGLE = 135f
private const val KNOB_SWEEP_ANGLE = 270f

enum class RotaryKnobUnit {
    DECIBEL,
    MILLISECOND,
    RATIO,
    PERCENT,
    PLAIN
}

/**
 * Rotary knob ala plugin DAW: drag vertikal (naik = naik), 270° sweep,
 * tick marks, arc aktif + penunjuk metalik, double-tap = reset ke nilai awal.
 */
@Composable
internal fun RotaryKnob(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    accent: Color,
    valueText: String,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: androidx.compose.ui.unit.Dp = 88.dp,
    centerZero: Boolean = false,
    scaleUnit: RotaryKnobUnit = RotaryKnobUnit.PLAIN
) {
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnReset by rememberUpdatedState(onReset)
    var dragging by remember { mutableStateOf(false) }
    var continuousFraction by remember { mutableStateOf<Float?>(null) }
    val targetFraction = if (valueRange.endInclusive > valueRange.start) {
        ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
    } else 0f
    // Saat di-drag gunakan fraksi kontinu agar putaran jarum halus tanpa patah-patah antar step;
    // saat dilepas atau di-reset, spring meredam gerakan menuju nilai akhir.
    val fraction by animateFloatAsState(
        targetValue = if (dragging) (continuousFraction ?: targetFraction) else targetFraction,
        animationSpec = if (dragging) {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1400f)
        } else {
            spring(dampingRatio = 0.86f, stiffness = 520f)
        },
        label = "knobFraction"
    )
    val dragGlow by animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 600f),
        label = "knobDragGlow"
    )
    val zeroFraction = if (centerZero && valueRange.start < 0f && valueRange.endInclusive > 0f) {
        -valueRange.start / (valueRange.endInclusive - valueRange.start)
    } else 0f
    val lineColor = if (enabled) accent else ConsolePalette.TextDim

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(diameter),
            contentAlignment = Alignment.Center
        ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(enabled, valueRange.start, valueRange.endInclusive, step) {
                    if (!enabled) return@pointerInput
                    val range = valueRange.endInclusive - valueRange.start
                    val fullDragPx = 190.dp.toPx().coerceAtLeast(1f)
                    var lastTap = 0L

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var lastY = down.position.y
                        var lastUptime = down.uptimeMillis
                        var moved = 0f
                        var accumulator = currentValue
                        continuousFraction = if (range > 0f) {
                            ((accumulator - valueRange.start) / range).coerceIn(0f, 1f)
                        } else 0f
                        dragging = true

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val dy = lastY - change.position.y
                            moved += kotlin.math.abs(dy)
                            lastY = change.position.y
                            lastUptime = change.uptimeMillis
                            if (kotlin.math.abs(dy) > 0.05f && range > 0f) {
                                accumulator = (accumulator + (dy / fullDragPx) * range)
                                    .coerceIn(valueRange.start, valueRange.endInclusive)
                                continuousFraction = ((accumulator - valueRange.start) / range).coerceIn(0f, 1f)
                                val snapped = if (step > 0f) {
                                    (accumulator / step).roundToInt() * step
                                } else accumulator
                                currentOnValueChange(snapped.coerceIn(valueRange.start, valueRange.endInclusive))
                            }
                            change.consume()
                            if (!change.pressed) break
                        }
                        dragging = false
                        continuousFraction = null

                        if (moved < 6.dp.toPx()) {
                            if (lastUptime - lastTap < 320L) {
                                currentOnReset()
                                lastTap = 0L
                            } else {
                                lastTap = lastUptime
                            }
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val radius = (minOf(w, h) / 2f) * 0.88f
            val arcRadius = radius * 0.96f

            fun pointAt(frac: Float, r: Float): Offset {
                val angleDeg = KNOB_START_ANGLE + KNOB_SWEEP_ANGLE * frac.coerceIn(0f, 1f)
                val rad = Math.toRadians(angleDeg.toDouble())
                return Offset(cx + r * cos(rad).toFloat(), cy + r * sin(rad).toFloat())
            }

            fun formatScaleValue(fraction: Float): String {
                val raw = valueRange.start + fraction * (valueRange.endInclusive - valueRange.start)
                val range = valueRange.endInclusive - valueRange.start
                val snap = when (scaleUnit) {
                    RotaryKnobUnit.RATIO -> if (range >= 10f) 2f else 0.5f
                    RotaryKnobUnit.MILLISECOND -> when {
                        valueRange.endInclusive >= 1000f -> 500f
                        valueRange.endInclusive >= 100f -> 50f
                        valueRange.endInclusive >= 20f -> 5f
                        else -> 1f
                    }
                    RotaryKnobUnit.DECIBEL -> 1f
                    RotaryKnobUnit.PERCENT -> if (range >= 100f) 25f else 10f
                    RotaryKnobUnit.PLAIN -> if (range >= 100f) 50f else 1f
                }
                val rounded = ((raw / snap).roundToInt() * snap).coerceIn(valueRange.start, valueRange.endInclusive)
                return when (scaleUnit) {
                    RotaryKnobUnit.RATIO -> if (kotlin.math.abs(rounded - rounded.roundToInt()) < 0.001f) {
                        "${rounded.roundToInt()}"
                    } else String.format(java.util.Locale.US, "%.1f", rounded)
                    RotaryKnobUnit.MILLISECOND -> if (rounded < 10f) String.format(java.util.Locale.US, "%.1f", rounded)
                        else String.format(java.util.Locale.US, "%.0f", rounded)
                    RotaryKnobUnit.DECIBEL -> if (kotlin.math.abs(rounded) < 0.001f) "0"
                        else String.format(java.util.Locale.US, "%+.0f", rounded)
                    RotaryKnobUnit.PERCENT -> "${rounded.roundToInt()}%"
                    RotaryKnobUnit.PLAIN -> if (kotlin.math.abs(rounded - rounded.roundToInt()) < 0.001f) {
                        "${rounded.roundToInt()}"
                    } else String.format(java.util.Locale.US, "%.1f", rounded)
                }
            }

            val scalePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.CENTER
                textSize = (if (diameter.value < 58f) 4f else 5f).dp.toPx()
                color = lineColor.copy(alpha = 0.92f).toArgb()
            }

            val scaleSteps = if (diameter.value < 58f) intArrayOf(0, 2, 4) else intArrayOf(0, 1, 2, 3, 4)
            for (i in scaleSteps) {
                val t = i / 4f
                val labelPoint = pointAt(t, arcRadius + 14.dp.toPx())
                val nativeCanvas = drawContext.canvas.nativeCanvas
                nativeCanvas.drawText(
                    formatScaleValue(t),
                    labelPoint.x,
                    labelPoint.y + (scalePaint.textSize * 0.75f),
                    scalePaint
                )
            }

            // Tick marks (21 titik)
            val tickLow = if (centerZero) minOf(zeroFraction, fraction) else 0f
            val tickHigh = if (centerZero) maxOf(zeroFraction, fraction) else fraction
            for (i in 0..20) {
                val t = i / 20f
                val isMajor = i % 5 == 0
                val inner = arcRadius - (if (isMajor) 7.dp else 4.dp).toPx()
                val outer = arcRadius + (if (isMajor) 2.dp else 0.dp).toPx()
                val p1 = pointAt(t, inner)
                val p2 = pointAt(t, outer)
                val tickLit = if (centerZero) {
                    kotlin.math.abs(fraction - zeroFraction) > 0.001f && t in tickLow..tickHigh
                } else {
                    t <= fraction
                }
                drawLine(
                    color = if (tickLit) lineColor.copy(alpha = 0.7f) else Color(0xFF3A4152),
                    start = p1,
                    end = p2,
                    strokeWidth = (if (isMajor) 1.4 else 0.9).dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Track arc (270°)
            drawArc(
                color = Color(0xFF191E2A),
                startAngle = KNOB_START_ANGLE,
                sweepAngle = KNOB_SWEEP_ANGLE,
                useCenter = false,
                topLeft = Offset(cx - arcRadius, cy - arcRadius),
                size = androidx.compose.ui.geometry.Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // Arc aktif + halo halus saat di-drag
            val arcStart = if (centerZero) minOf(zeroFraction, fraction) else 0f
            val arcSweep = if (centerZero) kotlin.math.abs(fraction - zeroFraction) else fraction
            if (arcSweep > 0.001f) {
                if (dragGlow > 0.01f) {
                    drawArc(
                        color = lineColor.copy(alpha = 0.24f * dragGlow),
                        startAngle = KNOB_START_ANGLE + KNOB_SWEEP_ANGLE * arcStart,
                        sweepAngle = KNOB_SWEEP_ANGLE * arcSweep,
                        useCenter = false,
                        topLeft = Offset(cx - arcRadius, cy - arcRadius),
                        size = androidx.compose.ui.geometry.Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                drawArc(
                    color = lineColor,
                    startAngle = KNOB_START_ANGLE + KNOB_SWEEP_ANGLE * arcStart,
                    sweepAngle = KNOB_SWEEP_ANGLE * arcSweep,
                    useCenter = false,
                    topLeft = Offset(cx - arcRadius, cy - arcRadius),
                    size = androidx.compose.ui.geometry.Size(arcRadius * 2f, arcRadius * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Body knob metalik
            val bodyRadius = radius * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF4A4E63), Color(0xFF242736), Color(0xFF10121B)),
                    center = Offset(cx - bodyRadius * 0.25f, cy - bodyRadius * 0.30f),
                    radius = bodyRadius * 1.35f
                ),
                radius = bodyRadius,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = if (enabled) lineColor.copy(alpha = 0.55f + 0.35f * dragGlow) else Color(0xFF3A4152),
                radius = bodyRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawCircle(
                color = Color(0xFF0C0E15),
                radius = bodyRadius * 0.62f,
                center = Offset(cx, cy)
            )

            // Penunjuk
            val ptrInner = bodyRadius * 0.28f
            val ptrOuter = bodyRadius * 0.88f
            drawLine(
                color = lineColor,
                start = pointAt(fraction, ptrInner),
                end = pointAt(fraction, ptrOuter),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(color = lineColor, radius = 2.2.dp.toPx(), center = Offset(cx, cy))
            if (dragGlow > 0.01f) {
                drawCircle(
                    color = lineColor.copy(alpha = 0.16f * dragGlow),
                    radius = bodyRadius * 1.12f,
                    center = Offset(cx, cy)
                )
            }
        }
        }
        Text(
            label,
            color = if (enabled) ConsolePalette.TextMuted else ConsolePalette.TextDim,
            fontSize = 6.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                valueText,
                color = lineColor,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
        }
    }
}
