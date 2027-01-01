package com.rafa.audiodsp

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.max
import kotlin.math.roundToInt

private val EQ_SCALE_LABELS = listOf(15f, 12f, 9f, 6f, 3f, 0f, -3f, -6f, -9f, -12f, -15f)

/**
 * Fader analog presisi untuk konsol EQ 30-band.
 *
 * - Drag vertikal halus (resolusi 0.1 dB) dengan snap halus di 0 dB.
 * - Tidak merebut gesture horizontal scroll induk.
 * - Double-tap knob mereset ke nilai default (0 dB).
 * - Tampilan track/slot + cap metalik ala fader hardware.
 * - Strip LED kanan opsional (showMeter=true).
 */
@Composable
fun AnalogFader(
    valueDb: Float,
    frequencyLabel: String,
    accent: Color,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    minDb: Float = EQ_MIN_DB,
    maxDb: Float = EQ_MAX_DB,
    defaultDb: Float = 0f,
    stepDb: Float = 0.1f,
    width: Dp = 74.dp,
    showScale: Boolean = true,
    showMeter: Boolean = false,
    meterLevel: () -> Float = { 0f }
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnReset by rememberUpdatedState(onReset)
    var touched by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val topPadPx = with(density) { 12.dp.toPx() }
    val bottomPadPx = with(density) { 12.dp.toPx() }
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.LEFT
        }
    }
    val active = touched || abs(valueDb - defaultDb) > 0.05f
    val range = (maxDb - minDb).takeIf { it > 0f } ?: 1f
    val peakHolder = remember { FloatArray(1) }

    // Satu sumber kebenaran kondisi compact (berdasarkan width parameter).
    // Gunakan (width - 1.dp) < 52.dp konsisten di seluruh komponen.
    val compact = (width - 1.dp) < 52.dp
    val narrow = width < 52.dp

    // Warna segmen: dua varian per segmen (aktif alpha 0.9, nonaktif alpha 0.12)
    // dihitung sekali di remember agar draw menghindari Color.copy() per segmen per frame
    val segmentColorVariants = remember(compact) {
        val count = if (compact) 16 else 20
        (0 until count).map { i ->
            val v = (i + 1f) / count
            val baseColor = when {
                v <= 0.82f -> lerp(Color(0xFF1A7F8C), ConsolePalette.Cyan, v / 0.82f)
                else -> lerp(ConsolePalette.Gold, ConsolePalette.Red, (v - 0.82f) / 0.18f)
            }
            // Simpan pasangan alpha: 0.9 untuk segmen aktif, 0.12 untuk nonaktif
            pair(baseColor.copy(alpha = 0.9f), baseColor.copy(alpha = 0.12f))
        }
    }
    Column(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .padding(horizontal = 0.5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = formatDb(valueDb),
            color = if (active) accent else ConsolePalette.TextMuted,
            fontSize = if (narrow) 8.sp else 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 1.dp)
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF100D18), Color(0xFF07050D))),
                    RoundedCornerShape(5.dp)
                )
                .border(1.dp, if (active) accent.copy(alpha = 0.45f) else Color(0xFF2B2140), RoundedCornerShape(5.dp))
                .pointerInput(minDb, maxDb, stepDb, defaultDb) {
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
                            val normalized = ((position.y - trackTop) / (trackBottom - trackTop)).coerceIn(0f, 1f)
                            val raw = maxDb - normalized * range
                            val stepped = if (stepDb > 0f) (raw / stepDb).roundToInt() * stepDb else raw
                            // Detent halus di 0 dB agar mudah kembali ke flat.
                            val detent = if (abs(stepped - defaultDb) <= stepDb * 1.2f) defaultDb else stepped
                            currentOnValueChange(detent.coerceIn(minDb, maxDb))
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
                                if (horizontal > slop && horizontal >= vertical * 1.1f) {
                                    // Biarkan parent horizontalScroll mengambil alih gesture.
                                    break
                                }
                                if (vertical > slop && vertical > horizontal * 0.9f) {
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
            // --- Toko variabel geometri yang digunakan oleh strip dan fader ---
            val trackTop = topPadPx
            val trackBottom = (size.height - bottomPadPx).coerceAtLeast(trackTop + 1f)

            // ledLeft: posisi kanan strip (kiri strip adalah ledLeft, lebar strip = stripW)
            // saat showMeter=false, nilainya null (strip tidak ada).
            val ledLeft = if (showMeter) {
                val stripW = if (compact) 3.dp else 4.dp
                val ledRight = size.width - 1.5.dp.toPx()
                ledRight - stripW.toPx()
            } else {
                null
            }

            // --- GAMBAR STRI LED (hanya saat showMeter, paling pertama di Canvas) ---
            if (showMeter) {
                val stripW = if (compact) 3.dp else 4.dp
                val ledRight = size.width - 1.5.dp.toPx()
                val stripLeft: Float = ledRight - stripW.toPx()
                val level = meterLevel().coerceIn(0f, 1f)

                // Latar strip gelap 0xFF07050C dari trackTop..trackBottom
                drawRoundRect(
                    color = Color(0xFF07050C),
                    topLeft = Offset(stripLeft, trackTop),
                    size = Size(stripW.toPx(), trackBottom - trackTop),
                    cornerRadius = CornerRadius(stripW.toPx() * 0.2f, stripW.toPx() * 0.2f)
                )

                // Segmen strip: 16 bila compact else 20, gap 1.dp minimal, dari BAWAH
                val segmentCount = if (compact) 16 else 20
                val totalGap = (segmentCount - 1f) * 1.dp.toPx()
                val segmentHeight = (trackBottom - trackTop - totalGap) / segmentCount.toFloat()
                // Gambar segmen dari BAWAH (indeks 0 = bawah)
                for (i in 0 until segmentCount) {
                    // Posisi y segmen i (dari bawah): trackBottom minus (i+1)*segmentHeight minus i*gap
                    val segTop = trackBottom - (i + 1) * segmentHeight - i * 1.dp.toPx()
                    val activeSegment = level > i / segmentCount.toFloat()
                    // Pilih varian warna yang sudah di-remember (tanpa Color.copy per frame)
                    // Gunakan modulo untuk menghindari IndexOutOfBounds pada lebar berapa pun
                    val effectiveIndex = i % segmentColorVariants.size
                    val (colorActive, colorInactive) = segmentColorVariants[effectiveIndex]
                    val colorWithAlpha = if (activeSegment) colorActive else colorInactive
                    drawRoundRect(
                        color = colorWithAlpha,
                        topLeft = Offset(stripLeft, segTop),
                        size = Size(stripW.toPx(), segmentHeight),
                        cornerRadius = CornerRadius(stripW.toPx() * 0.2f, stripW.toPx() * 0.2f)
                    )
                }

                // Peak tick: holder lokal per fader via remember { FloatArray(1) }
                // di draw: bila level >= peak simpan level, selain itu peak *= 0.94f tiap tick gambar
                if (level >= peakHolder[0]) {
                    peakHolder[0] = level
                } else {
                    peakHolder[0] *= 0.94f
                }
                if (peakHolder[0] > 0.01f) {
                    val peakY = trackBottom - peakHolder[0] * (trackBottom - trackTop)
                    drawLine(
                        color = Color.White.copy(alpha = 0.9f),
                        start = Offset(stripLeft, peakY),
                        end = Offset(ledRight, peakY),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }

            // --- Geometri fader (gunakan layout baru yang mengakui showMeter) ---
            val normalized = ((valueDb.coerceIn(minDb, maxDb) - minDb) / range).coerceIn(0f, 1f)
            val knobY = trackBottom - normalized * (trackBottom - trackTop)
            val defaultNorm = ((defaultDb - minDb) / range).coerceIn(0f, 1f)
            val defaultY = trackBottom - defaultNorm * (trackBottom - trackTop)
            val layout = faderLayout(showMeter, compact)
            drawFaderScale(labelPaint, trackTop, trackBottom, minDb, maxDb, showScale, layout, ledLeft)
            drawFaderSlotAndKnob(
                trackTop = trackTop,
                trackBottom = trackBottom,
                knobY = knobY,
                defaultY = defaultY,
                accent = accent,
                active = active,
                layout = layout
            )
        }
        Text(
            text = frequencyLabel,
            color = if (active) ConsolePalette.TextPrimary else ConsolePalette.TextMuted,
            fontSize = if (narrow) 8.sp else 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun formatDb(value: Float): String {
    if (abs(value) < 0.05f) return "0.0"
    return String.format(Locale.US, "%+.1f", value)
}

/** Geometri fader diproposionalkan terhadap lebar aktual agar ramping tetap terbaca. */
private data class FaderLayout(
    val labelWidth: Float,
    val trackCenterX: Float,
    val slotWidth: Float,
    val knobWidth: Float,
    val knobHeight: Float,
    val compact: Boolean
)

private fun DrawScope.faderLayout(showMeter: Boolean = false, compact: Boolean): FaderLayout {
    val labelWidth = (if (compact) 14.dp else 16.dp).toPx().coerceAtMost(size.width * 0.36f)
    // When showMeter is active, compute strip geometry on the right side.
    if (showMeter) {
        val stripW = if (compact) 3.dp else 4.dp
        val ledRight = size.width - 1.5.dp.toPx()
        val ledLeft = ledRight - stripW.toPx()
        val rightInset = size.width - ledLeft
        val usableForTrack = (size.width - labelWidth - rightInset).coerceAtLeast(8.dp.toPx())
        val trackCenterX = labelWidth + usableForTrack * 0.52f
        val knobCapPx = (if (compact) 24.dp else 32.dp).toPx()
        var knobWidth = min(knobCapPx, usableForTrack * 0.74f)
        val required = (2f*(ledLeft - 1.dp.toPx() - trackCenterX)).coerceAtLeast(0f)
        knobWidth = min(knobWidth, required)
        if (required >= 10.dp.toPx()) {
            knobWidth = max(knobWidth, 10.dp.toPx())
        } else {
            knobWidth = required
        }
        val knobHeight = (if (compact) 20.dp else 26.dp).toPx()
        return FaderLayout(labelWidth, trackCenterX, (if (compact) 8.dp else 12.dp).toPx().coerceAtMost(usableForTrack * 0.35f), knobWidth, knobHeight, compact)
    }
    // showMeter = false: lama persis
    val usable = (size.width - labelWidth).coerceAtLeast(8.dp.toPx())
    val slotWidth = (if (compact) 8.dp else 12.dp).toPx().coerceAtMost(usable * 0.35f)
    val trackCenterX = labelWidth + usable * 0.56f
    val knobWidth = (if (compact) 24.dp else 32.dp).toPx().coerceAtMost(usable * 0.92f)
    val knobHeight = (if (compact) 20.dp else 26.dp).toPx()
    return FaderLayout(labelWidth, trackCenterX, slotWidth, knobWidth, knobHeight, compact)
}

private fun DrawScope.drawFaderScale(
    labelPaint: Paint,
    trackTop: Float,
    trackBottom: Float,
    minDb: Float,
    maxDb: Float,
    showScale: Boolean,
    layout: FaderLayout,
    ledLeft: Float? = null
) {
    val range = (maxDb - minDb).takeIf { it > 0f } ?: 1f
    labelPaint.textSize = (if (layout.compact) 6.sp else 7.sp).toPx()
    labelPaint.color = Color(0xFF9B8BBF).toArgb()
    val nativeCanvas = drawContext.canvas.nativeCanvas
    val labelX = 1.5.dp.toPx()
    val trackCenterX = layout.trackCenterX
    val labels = EQ_SCALE_LABELS.filter { it in minDb..maxDb }
    for (db in labels) {
        val normalized = ((db - minDb) / range).coerceIn(0f, 1f)
        val y = trackBottom - normalized * (trackBottom - trackTop)
        val isZero = abs(db) < 0.01f
        val major = isZero || abs(db % 6f) < 0.01f
        val tickColor = when {
            isZero -> Color(0xFF9AF2FF)
            major -> Color(0xFF6A5A8C)
            else -> Color(0xFF3A2E52)
        }
        val tickStart = layout.labelWidth + 0.5.dp.toPx()
        val tickEnd = trackCenterX - layout.slotWidth / 2f - 1.5.dp.toPx()
        if (tickEnd > tickStart) {
            drawLine(
                color = tickColor,
                start = Offset(tickStart, y),
                end = Offset(tickEnd, y),
                strokeWidth = if (isZero) 1.6.dp.toPx() else if (major) 1.dp.toPx() else 0.7.dp.toPx()
            )
        }
        val rightTickStart = trackCenterX + layout.slotWidth / 2f + 1.5.dp.toPx()
        // Saat showMeter, batasi ujung kanan tick kanan ke ledLeft - 1.5dp
        // (bila batas itu masih > titik awal tick).
        val rightTickEnd = if (ledLeft != null && ledLeft > 0f) {
            min(size.width - 1.5.dp.toPx(), ledLeft - 1.5.dp.toPx())
        } else {
            size.width - 1.5.dp.toPx()
        }
        if (rightTickEnd > rightTickStart) {
            drawLine(
                color = tickColor.copy(alpha = 0.8f),
                start = Offset(rightTickStart, y),
                end = Offset(rightTickEnd, y),
                strokeWidth = if (isZero) 1.2.dp.toPx() else 0.7.dp.toPx()
            )
        }
        if (showScale && major) {
            val text = if (db > 0f) "+${db.roundToInt()}" else db.roundToInt().toString()
            nativeCanvas.drawText(text, labelX, y + 2.dp.toPx(), labelPaint)
        }
    }
}

private fun DrawScope.drawFaderSlotAndKnob(
    trackTop: Float,
    trackBottom: Float,
    knobY: Float,
    defaultY: Float,
    accent: Color,
    active: Boolean,
    layout: FaderLayout
) {
    val trackCenterX = layout.trackCenterX
    val slotWidth = layout.slotWidth
    val slotLeft = trackCenterX - slotWidth / 2f
    val slotHeight = trackBottom - trackTop
    val slotRadius = slotWidth / 2f

    // Slot gelap vertikal.
    drawRoundRect(
        color = Color(0xFF07050C),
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
    // Lubang tengah.
    drawLine(
        color = Color(0xFF171120),
        start = Offset(trackCenterX, trackTop + 2.dp.toPx()),
        end = Offset(trackCenterX, trackBottom - 2.dp.toPx()),
        strokeWidth = 2.2.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Fill aktif dari knob ke posisi default (0 dB) agar arah boost/cut terasa.
    val fillTop = minOf(knobY, defaultY)
    val fillBottom = maxOf(knobY, defaultY)
    if (abs(fillBottom - fillTop) > 1f) {
        drawLine(
            color = accent.copy(alpha = if (active) 0.85f else 0.45f),
            start = Offset(trackCenterX, fillTop),
            end = Offset(trackCenterX, fillBottom),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Bayangan knob.
    val knobWidth = layout.knobWidth
    val knobHeight = layout.knobHeight
    val knobLeft = (trackCenterX - knobWidth / 2f).coerceIn(
        layout.labelWidth,
        (size.width - knobWidth).coerceAtLeast(layout.labelWidth)
    )
    val knobTop = (knobY - knobHeight / 2f).coerceIn(
        trackTop - knobHeight / 3f,
        (trackBottom - knobHeight * 2f / 3f).coerceAtLeast(trackTop - knobHeight / 3f)
    )
    drawRoundRect(
        color = Color(0xCC000000),
        topLeft = Offset(knobLeft + 1.5.dp.toPx(), knobTop + 2.5.dp.toPx()),
        size = Size(knobWidth, knobHeight),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    )
    // Body knob metalik.
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFE5DDF5),
                Color(0xFFB4A8D0),
                Color(0xFF73668F),
                Color(0xFF3F3658)
            ),
            startY = knobTop,
            endY = knobTop + knobHeight
        ),
        topLeft = Offset(knobLeft, knobTop),
        size = Size(knobWidth, knobHeight),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    )
    drawRoundRect(
        color = if (active) accent.copy(alpha = 0.9f) else Color(0xFF2A203F),
        topLeft = Offset(knobLeft, knobTop),
        size = Size(knobWidth, knobHeight),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = Stroke(1.dp.toPx())
    )
    // Alur grip horizontal.
    val gripTop = knobTop + 4.dp.toPx()
    val gripBottom = knobTop + knobHeight - 4.dp.toPx()
    val gripStep = 2.2.dp.toPx()
    var gy = gripTop
    while (gy < gripBottom) {
        drawLine(
            color = Color(0x33000000),
            start = Offset(knobLeft + 4.dp.toPx(), gy),
            end = Offset(knobLeft + knobWidth - 4.dp.toPx(), gy),
            strokeWidth = 0.8.dp.toPx()
        )
        gy += gripStep
    }
    // Highlight atas.
    drawLine(
        color = Color.White.copy(alpha = 0.6f),
        start = Offset(knobLeft + 4.dp.toPx(), knobTop + 2.dp.toPx()),
        end = Offset(knobLeft + knobWidth - 4.dp.toPx(), knobTop + 2.dp.toPx()),
        strokeWidth = 1.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Garis indikator tengah (notch).
    val notchY = knobTop + knobHeight / 2f
    drawLine(
        color = if (active) accent else Color(0xFF0FE2FF),
        start = Offset(knobLeft + 2.5.dp.toPx(), notchY),
        end = Offset(knobLeft + knobWidth - 2.5.dp.toPx(), notchY),
        strokeWidth = 2.2.dp.toPx(),
        cap = StrokeCap.Round
    )
    // LED status.
    val ledRadius = 1.8.dp.toPx()
    val ledCenter = Offset(knobLeft + knobWidth - 3.5.dp.toPx(), knobTop + 3.5.dp.toPx())
    if (active) {
        drawCircle(color = accent.copy(alpha = 0.35f), radius = ledRadius * 2.4f, center = ledCenter)
    }
    drawCircle(color = if (active) accent else Color(0xFF45385F), radius = ledRadius, center = ledCenter)
}