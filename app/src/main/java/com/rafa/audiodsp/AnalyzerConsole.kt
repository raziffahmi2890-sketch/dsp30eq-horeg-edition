package com.rafa.audiodsp

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.log10
import kotlin.math.max

/** Rack Analyzer ala DAW: spektrum + VU di kiri, info output & kapabilitas hardware di kanan. */
@Composable
fun Rack5AnalyzerScreen(
    state: UiState,
    viewModel: DspViewModel,
    @Suppress("UNUSED_PARAMETER") compact: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) {
            viewModel.syncSpectrumLifecycle(
                eqVisible = state.selectedRack == RackId.EQ,
                dynamicsVisible = state.selectedRack == RackId.DYNAMICS,
                analyzerVisible = state.selectedRack == RackId.ANALYZER,
                foreground = true,
                fxVisible = state.selectedRack == RackId.FX
            )
        } else {
            viewModel.reportStatus("Izin RECORD_AUDIO ditolak; spectrum analyzer tidak aktif", isError = true)
        }
    }
    val spectrumState by viewModel.spectrumState.collectAsStateWithLifecycle()
    val spectrum = spectrumState
    val dominantIndex = spectrum.bands.indices.maxByOrNull { spectrum.bands[it] } ?: 0
    val dominantText = if (spectrum.bands.getOrElse(dominantIndex) { 0f } > 0.02f) {
        "PEAK ${Frequencies.label(dominantIndex)}"
    } else {
        "PEAK —"
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Status strip
        ConsolePanelCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ConsolePalette.Cyan.copy(alpha = 0.45f),
            topColor = Color(0xFF0F1922),
            bottomColor = Color(0xFF070C11),
            contentPadding = 5.dp,
            verticalSpacing = 0.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "ANALYZER  •  SPECTRUM + VU + OUTPUT INFO",
                    color = ConsolePalette.Cyan,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.weight(1f))
                if (!hasPermission) {
                    ConsoleActionButton(
                        text = "IZINKAN MIC",
                        accent = ConsolePalette.Gold,
                        onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        modifier = Modifier.height(22.dp)
                    )
                } else {
                    ConsoleStatusChip(if (spectrum.isActive) "LIVE" else "IDLE", spectrum.isActive, ConsolePalette.Green)
                }
                ConsoleStatusChip("${state.output.sampleRate} Hz", true, ConsolePalette.Gold)
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Modul 1: Spectrum + VU
            ConsolePanelCard(
                modifier = Modifier.weight(1.4f).fillMaxHeight(),
                borderColor = ConsolePalette.Cyan.copy(alpha = 0.65f),
                topColor = Color(0xFF0D1A22),
                bottomColor = Color(0xFF070C12),
                contentPadding = 6.dp,
                verticalSpacing = 4.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "REAL-TIME SPECTRUM",
                        color = ConsolePalette.Cyan,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp,
                        maxLines = 1
                    )
                    Text(
                        if (spectrum.error != null) spectrum.error.orEmpty() else "$dominantText • 30-BAND ISO",
                        color = if (spectrum.error != null) ConsolePalette.Red else ConsolePalette.TextDim,
                        fontSize = 6.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SpectrumGraph(
                    bands = spectrum.bands,
                    eqGains = state.eqGains,
                    eqBypass = state.eqBypass,
                    ecoMode = state.batterySaverEnabled,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                VuMeter(
                    level = spectrum.level,
                    peak = spectrum.peak,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Modul 2: Output Info
            ConsolePanelCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                borderColor = ConsolePalette.Gold.copy(alpha = 0.6f),
                topColor = Color(0xFF1A1814),
                bottomColor = Color(0xFF0B0A08),
                contentPadding = 6.dp,
                verticalSpacing = 3.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "OUTPUT INFO",
                        color = ConsolePalette.Gold,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp,
                        maxLines = 1
                    )
                    val info = state.output
                    ConsoleStatusChip("${info.eqBandsAvailable}/${info.eqBandsRequested} EQ", info.eqBandsAvailable > 0, ConsolePalette.Gold)
                }
                val info = state.output
                val rows = listOf(
                    "SAMPLE RATE" to "${info.sampleRate} Hz",
                    "BIT DEPTH" to "${info.bitDepth}-bit PCM",
                    "BUFFER" to "${info.framesPerBuffer} frames",
                    "DEVICE" to "${info.deviceName} (${info.deviceType.shortLabel})"
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    rows.forEach { (label, value) -> InfoRow(label, value) }
                }
                Text(
                    "HARDWARE STAGES",
                    color = ConsolePalette.TextDim,
                    fontSize = 6.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val caps = listOf(
                        "EQ" to (info.eqBandsAvailable > 0),
                        "MBC" to info.mbcAvailable,
                        "LIMITER" to info.limiterAvailable,
                        "BASS BOOST" to info.bassBoostAvailable,
                        "VIRTUALIZER" to info.virtualizerAvailable
                    )
                    caps.forEach { (name, ok) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (ok) Color(0xFF0E1A16) else Color(0xFF161116))
                                .border(1.dp, (if (ok) ConsolePalette.Green else ConsolePalette.Red).copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 7.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                name,
                                color = ConsolePalette.TextMuted,
                                fontSize = 7.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                            Text(
                                if (ok) "READY" else "N/A",
                                color = if (ok) ConsolePalette.Green else ConsolePalette.Red,
                                fontSize = 6.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                        }
                    }
                }
                val engineError = state.engineError
                if (engineError != null) {
                    Text(
                        text = engineError,
                        color = ConsolePalette.Red,
                        fontSize = 6.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SpectrumGraph(
    bands: List<Float>,
    eqGains: List<Float>,
    eqBypass: Boolean,
    ecoMode: Boolean,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
    }
    // Menggunakan 180 bar (densitas tinggi ala DAW) dengan interpolasi mulus dari 30 band asli.
    // 16 bucket warna dialokasikan tidak merata: 10 untuk teal->cyan (0..0.82)
    // dan 6 untuk emas->merah (0.82..1.0) agar gradasi puncak 2x lebih halus
    // tanpa menambah jumlah perintah drawPath per frame.
    val renderBarCount = if (ecoMode) 90 else 180
    val colorBucketCount = LOW_COLOR_BUCKETS + HIGH_COLOR_BUCKETS
    val peakHeights = remember { FloatArray(renderBarCount) }
    val barPaths = remember { Array(colorBucketCount) { Path() } }
    val peakPath = remember { Path() }
    val bucketPaints = remember {
        Array(colorBucketCount) { i ->
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = spectrumMagnitudeColor(bucketMagnitude(i)).toArgb()
            }
        }
    }
    val peakPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.White.copy(alpha = 0.9f).toArgb() }
    }
    val curvePath = remember { Path() }
    val curvePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    var selectedBand by remember { mutableStateOf(-1) }
    val zeroLinePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color(0xFF3A5166).copy(alpha = 0.65f).toArgb()
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF070B12), Color(0xFF04070C))))
            .border(1.dp, Color(0xFF223142), RoundedCornerShape(6.dp))
            .pointerInput(bands.size) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val up = waitForUpOrCancellation()
                    if (up != null && (up.position - down.position).getDistance() < 24.dp.toPx() && size.width > 0f) {
                        val ratio = (up.position.x / size.width).coerceIn(0f, 1f)
                        val band = (ratio * (bands.size - 1).coerceAtLeast(1)).roundToInt().coerceIn(0, bands.size - 1)
                        selectedBand = if (selectedBand == band) -1 else band
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val w = size.width
            val h = size.height
            val labelHeight = 10.dp.toPx()
            val plotBottom = (h - labelHeight).coerceAtLeast(1f)
            val gap = 0.35.dp.toPx() // Gap sangat rapat ala DAW
            val barWidth = ((w - gap * (renderBarCount - 1)) / renderBarCount).coerceAtLeast(1f)
            val minBarHeight = 1.5.dp.toPx()
            val capHeight = 1.5.dp.toPx()
            val srcStep = (bands.size - 1f) / (renderBarCount - 1).coerceAtLeast(1)
            val nativeCanvas = drawContext.canvas.nativeCanvas

            for (i in 0 until colorBucketCount) barPaths[i].rewind()
            peakPath.rewind()

            for (index in 0 until renderBarCount) {
                // Interpolasi smoothstep dari 30 band asli ke 180 render bar
                // agar tidak ada bar rendah yang "bersamaan" membentuk blok datar.
                val srcPos = index * srcStep
                val srcIdx = srcPos.toInt().coerceIn(0, bands.size - 1)
                val nextIdx = (srcIdx + 1).coerceIn(0, bands.size - 1)
                val rawFraction = srcPos - srcIdx
                val fraction = rawFraction * rawFraction * (3f - 2f * rawFraction)
                val magnitude = (bands.getOrElse(srcIdx) { 0f } * (1f - fraction) +
                                 bands.getOrElse(nextIdx) { 0f } * fraction).coerceIn(0f, 1f)

                val barHeight = max(magnitude * plotBottom, if (magnitude > 0.01f) minBarHeight else 0f)

                // Peak hold & decay logic
                val currentPeak = peakHeights[index]
                peakHeights[index] = if (barHeight >= currentPeak) barHeight else max(currentPeak - 2f, barHeight)
                val peakTop = plotBottom - peakHeights[index]

                val left = index * (barWidth + gap)
                val bucket = magnitudeBucket(magnitude)
                if (barHeight > 0f) {
                    barPaths[bucket].addRect(left, plotBottom - barHeight, left + barWidth, plotBottom, Path.Direction.CW)
                }
                if (peakHeights[index] > minBarHeight) {
                    peakPath.addRect(left, peakTop, left + barWidth, peakTop + capHeight, Path.Direction.CW)
                }
            }

            for (i in 0 until colorBucketCount) {
                nativeCanvas.drawPath(barPaths[i], bucketPaints[i])
            }
            nativeCanvas.drawPath(peakPath, peakPaint)

            // Grid dB horizontal ala DAW (-6dB, -12dB, -24dB)
            for (i in 0..3) {
                val y = plotBottom * i / 3f
                drawLine(Color(0xFF14202B), Offset(0f, y), Offset(w, y), 1f)
            }

            // Overlay kurva EQ 30-band di atas spectrum + garis referensi 0 dB.
            if (eqGains.isNotEmpty()) {
                val dbRange = EQ_MAX_DB - EQ_MIN_DB
                curvePath.rewind()
                for (i in eqGains.indices) {
                    val x = (i + 0.5f) / eqGains.size * w
                    val norm = ((eqGains[i].coerceIn(EQ_MIN_DB, EQ_MAX_DB) - EQ_MIN_DB) / dbRange).coerceIn(0f, 1f)
                    val y = plotBottom - norm * plotBottom
                    if (i == 0) curvePath.moveTo(x, y) else curvePath.lineTo(x, y)
                }
                zeroLinePaint.strokeWidth = 1.dp.toPx()
                nativeCanvas.drawLine(0f, plotBottom / 2f, w, plotBottom / 2f, zeroLinePaint)
                curvePaint.color = (if (eqBypass) ConsolePalette.TextDim else ConsolePalette.CurveGreen).toArgb()
                curvePaint.strokeWidth = (if (eqBypass) 1.2f else 2.2f).dp.toPx()
                nativeCanvas.drawPath(curvePath, curvePaint)
            }

            labelPaint.textSize = 6.sp.toPx()
            labelPaint.color = Color(0xFF8EA2B8).toArgb()
            // Label frekuensi utama, proporsional terhadap jumlah bar aktif
            val labelNames = listOf("20Hz", "80Hz", "250Hz", "1kHz", "4kHz", "10kHz", "20kHz")
            for (slot in labelNames.indices) {
                val fraction = slot.toFloat() / (labelNames.size - 1)
                val freqIndex = (fraction * (renderBarCount - 1)).toInt()
                val center = (freqIndex + 0.5f) / renderBarCount * w
                nativeCanvas.drawText(labelNames[slot], center, h - 1.dp.toPx(), labelPaint)
            }

            // Readout band terpilih (tap pada grafik): frekuensi, level dB, dan gain EQ
            if (selectedBand in bands.indices) {
                val ratio = selectedBand.toFloat() / (bands.size - 1).coerceAtLeast(1)
                val cursorX = (ratio * w).coerceIn(0f, w)
                drawLine(Color.White.copy(alpha = 0.55f), Offset(cursorX, 0f), Offset(cursorX, plotBottom), 1.dp.toPx())
                val magnitude = bands[selectedBand].coerceIn(0f, 1f)
                val eqGain = eqGains.getOrElse(selectedBand) { 0f }
                val readout = "${Frequencies.label(selectedBand)}  ${toDbString(magnitude)}  EQ ${String.format(Locale.US, "%+.1f", eqGain)} dB"
                labelPaint.textSize = 7.sp.toPx()
                labelPaint.color = Color.White.toArgb()
                val textX = cursorX.coerceIn(90.dp.toPx(), (w - 90.dp.toPx()).coerceAtLeast(90.dp.toPx()))
                nativeCanvas.drawText(readout, textX, 11.dp.toPx(), labelPaint)
            }
        }
    }
}

private const val LOW_COLOR_BUCKETS = 10
private const val HIGH_COLOR_BUCKETS = 6
private const val SPECTRUM_WARM_THRESHOLD = 0.82f

private fun magnitudeBucket(v: Float): Int =
    if (v <= SPECTRUM_WARM_THRESHOLD) {
        ((v / SPECTRUM_WARM_THRESHOLD) * LOW_COLOR_BUCKETS).toInt().coerceIn(0, LOW_COLOR_BUCKETS - 1)
    } else {
        LOW_COLOR_BUCKETS + (((v - SPECTRUM_WARM_THRESHOLD) / (1f - SPECTRUM_WARM_THRESHOLD)) * HIGH_COLOR_BUCKETS)
            .toInt().coerceIn(0, HIGH_COLOR_BUCKETS - 1)
    }

private fun bucketMagnitude(index: Int): Float =
    if (index < LOW_COLOR_BUCKETS) {
        (index + 0.5f) / LOW_COLOR_BUCKETS * SPECTRUM_WARM_THRESHOLD
    } else {
        SPECTRUM_WARM_THRESHOLD + (index - LOW_COLOR_BUCKETS + 0.5f) / HIGH_COLOR_BUCKETS * (1f - SPECTRUM_WARM_THRESHOLD)
    }

internal fun spectrumMagnitudeColor(v: Float): Color =
    if (v > SPECTRUM_WARM_THRESHOLD) {
        lerp(ConsolePalette.Gold, ConsolePalette.Red, (v - SPECTRUM_WARM_THRESHOLD) / (1f - SPECTRUM_WARM_THRESHOLD))
    } else {
        lerp(Color(0xFF1A7F8C), ConsolePalette.Cyan, v / SPECTRUM_WARM_THRESHOLD)
    }

@Composable
private fun VuMeter(level: Float, peak: Float, modifier: Modifier = Modifier) {
    val safeLevel = level.coerceIn(0f, 1f)
    val safePeak = peak.coerceIn(0f, 1f)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("VU METER", color = ConsolePalette.TextMuted, fontSize = 7.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                "LEVEL ${toDbString(safeLevel)}  •  PEAK ${toDbString(safePeak)}",
                color = ConsolePalette.CyanSoft,
                fontSize = 6.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF0A0E15))
                .border(1.dp, Color(0xFF263242), RoundedCornerShape(4.dp))
        ) {
            val w = size.width
            val h = size.height
            val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            if (safeLevel > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF2EE879), Color(0xFFB8F36A), ConsolePalette.Gold, ConsolePalette.Red)
                    ),
                    topLeft = Offset(0f, 0f),
                    size = Size(w * safeLevel, h),
                    cornerRadius = radius
                )
            }
            val peakX = (w * safePeak).coerceIn(2.dp.toPx(), (w - 2.dp.toPx()).coerceAtLeast(2.dp.toPx()))
            drawLine(Color.White, Offset(peakX, 0f), Offset(peakX, h), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

private fun toDbString(linear: Float): String {
    if (linear <= 0.0001f) return "-∞ dB"
    val db = 20f * log10(linear)
    return String.format(Locale.US, "%.1f dB", db)
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = ConsolePalette.TextDim, fontSize = 7.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
        Text(
            value,
            color = ConsolePalette.TextPrimary,
            fontSize = 7.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}
