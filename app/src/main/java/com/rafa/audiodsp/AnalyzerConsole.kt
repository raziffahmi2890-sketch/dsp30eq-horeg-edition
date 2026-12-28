package com.rafa.audiodsp

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale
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
            viewModel.startSpectrum()
        } else {
            viewModel.reportStatus("Izin RECORD_AUDIO ditolak; spectrum analyzer tidak aktif", isError = true)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, hasPermission) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (hasPermission) viewModel.startSpectrum()
                Lifecycle.Event.ON_STOP -> viewModel.stopSpectrum()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopSpectrum()
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            viewModel.startSpectrum()
        }
    }

    val spectrum = state.spectrum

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
                        if (spectrum.error != null) spectrum.error.orEmpty() else "30-BAND ISO 1/3 OCT",
                        color = if (spectrum.error != null) ConsolePalette.Red else ConsolePalette.TextDim,
                        fontSize = 6.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SpectrumGraph(
                    bands = spectrum.bands,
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
private fun SpectrumGraph(bands: List<Float>, modifier: Modifier = Modifier) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
    }
    // Menggunakan 60 bar (densitas tinggi ala DAW) dengan interpolasi linear dari 30 band asli
    val renderBarCount = 60
    val peakHeights = remember { FloatArray(renderBarCount) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF070B12), Color(0xFF04070C))))
            .border(1.dp, Color(0xFF223142), RoundedCornerShape(6.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val w = size.width
            val h = size.height
            val labelHeight = 10.dp.toPx()
            val plotBottom = (h - labelHeight).coerceAtLeast(1f)
            val gap = 0.8.dp.toPx() // Gap lebih rapat ala DAW
            val barWidth = ((w - gap * (renderBarCount - 1)) / renderBarCount).coerceAtLeast(1f)

            // Grid dB horizontal ala DAW (-6dB, -12dB, -24dB)
            for (i in 0..3) {
                val y = plotBottom * i / 3f
                drawLine(Color(0xFF14202B), Offset(0f, y), Offset(w, y), 1f)
            }

            for (index in 0 until renderBarCount) {
                // Interpolasi mulus dari 30 band asli ke 60 render bar
                val srcPos = index.toFloat() / (renderBarCount - 1) * (bands.size - 1)
                val srcIdx = srcPos.toInt().coerceIn(0, bands.size - 1)
                val nextIdx = (srcIdx + 1).coerceIn(0, bands.size - 1)
                val fraction = srcPos - srcIdx
                val magnitude = (bands.getOrElse(srcIdx) { 0f } * (1f - fraction) + 
                                 bands.getOrElse(nextIdx) { 0f } * fraction).coerceIn(0f, 1f)

                val barHeight = max(magnitude * plotBottom, if (magnitude > 0.01f) 1.5.dp.toPx() else 0f)

                // Peak hold & decay logic
                val currentPeak = peakHeights[index]
                if (barHeight >= currentPeak) {
                    peakHeights[index] = barHeight
                } else {
                    peakHeights[index] = max(currentPeak - 2f, barHeight)
                }
                val peakTop = plotBottom - peakHeights[index]

                val left = index * (barWidth + gap)
                val top = plotBottom - barHeight
                val color = if (magnitude > 0.82f) {
                    lerp(ConsolePalette.Gold, ConsolePalette.Red, (magnitude - 0.82f) / 0.18f)
                } else {
                    lerp(Color(0xFF1A7F8C), ConsolePalette.Cyan, magnitude / 0.82f)
                }

                // Background glow / transparan bar tipis
                drawRoundRect(
                    color = color.copy(alpha = 0.12f),
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, plotBottom),
                    cornerRadius = CornerRadius(barWidth * 0.2f, barWidth * 0.2f)
                )

                // Bar utama
                if (barHeight > 0f) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth * 0.2f, barWidth * 0.2f)
                    )
                }

                // Peak cap (garis puncak tipis ala DAW)
                if (peakHeights[index] > 1.5.dp.toPx()) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.9f),
                        topLeft = Offset(left, peakTop),
                        size = Size(barWidth, 1.5.dp.toPx())
                    )
                }
            }

            labelPaint.textSize = 6.sp.toPx()
            labelPaint.color = Color(0xFF8EA2B8).toArgb()
            val nativeCanvas = drawContext.canvas.nativeCanvas
            // Label frekuensi utama di sepanjang sumbu 60 bar
            for (freqIndex in listOf(0, 10, 20, 30, 40, 50, 59)) {
                val center = (freqIndex + 0.5f) / renderBarCount * w
                // Mapping label frekuensi perkiraan
                val labelText = when(freqIndex) {
                    0 -> "20Hz"
                    10 -> "80Hz"
                    20 -> "250Hz"
                    30 -> "1kHz"
                    40 -> "4kHz"
                    50 -> "10kHz"
                    else -> "20kHz"
                }
                nativeCanvas.drawText(labelText, center, h - 1.dp.toPx(), labelPaint)
            }
        }
    }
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
