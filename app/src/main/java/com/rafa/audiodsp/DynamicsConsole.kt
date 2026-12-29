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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Rack Dynamics ala plugin DAW: dua modul berdampingan (Multi-Band Compressor &
 * Master Limiter) dengan kurva transfer langsung dan kontrol parameter padat.
 */
@Composable
fun Rack2DynamicsScreen(
    state: UiState,
    onUpdateMbc: ((MbcSettings) -> MbcSettings) -> Unit,
    onUpdateLimiter: ((LimiterSettings) -> LimiterSettings) -> Unit,
    onTogglePunchy: () -> Unit,
    onUpdatePunchy: ((PunchyDynamicsSettings) -> PunchyDynamicsSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val mbc = state.mbc
    val limiter = state.limiter
    val punchy = state.punchyDynamics
    val headerAccent = if (punchy.enabled) ConsolePalette.Gold else ConsolePalette.Cyan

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
                PunchyModeChip(enabled = punchy.enabled, onClick = onTogglePunchy)
                ConsoleStatusChip("MBC ${if (state.output.mbcAvailable) "HW" else "N/A"}", state.output.mbcAvailable, ConsolePalette.Cyan)
                ConsoleStatusChip("LIM ${if (state.output.limiterAvailable) "HW" else "N/A"}", state.output.limiterAvailable, ConsolePalette.Pink)
                Text(
                    "SESSION 0 • L/R",
                    color = ConsolePalette.TextDim,
                    fontSize = 6.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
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
                        )
                    )
                    ConsoleParamRow(
                        label = "B0 THR",
                        value = punchy.band0.thresholdDb,
                        valueRange = PunchyDynamicsSettings.BAND0_THRESHOLD_RANGE,
                        step = 0.5f,
                        accent = ConsolePalette.Gold,
                        valueText = String.format(Locale.US, "%.1f dB", punchy.band0.thresholdDb),
                        enabled = true,
                        onValueChange = { value ->
                            onUpdatePunchy { s -> s.copy(band0 = s.band0.copy(thresholdDb = value)) }
                        }
                    )
                    ConsoleParamRow(
                        label = "B0 RAT",
                        value = punchy.band0.ratio,
                        valueRange = PunchyDynamicsSettings.BAND0_RATIO_RANGE,
                        step = 0.05f,
                        accent = ConsolePalette.Gold,
                        valueText = String.format(Locale.US, "%.2f:1", punchy.band0.ratio),
                        enabled = true,
                        onValueChange = { value ->
                            onUpdatePunchy { s -> s.copy(band0 = s.band0.copy(ratio = value)) }
                        }
                    )
                    ConsoleParamRow(
                        label = "B0 PRE",
                        value = punchy.band0.preGainDb,
                        valueRange = PunchyDynamicsSettings.BAND0_PREGAIN_RANGE,
                        step = 0.1f,
                        accent = ConsolePalette.Gold,
                        valueText = String.format(Locale.US, "%+.1f dB", punchy.band0.preGainDb),
                        enabled = true,
                        onValueChange = { value ->
                            onUpdatePunchy { s -> s.copy(band0 = s.band0.copy(preGainDb = value)) }
                        }
                    )
                    ConsoleParamRow(
                        label = "MH THR",
                        value = punchy.midHigh.thresholdDb,
                        valueRange = PunchyDynamicsSettings.MID_HIGH_THRESHOLD_RANGE,
                        step = 0.5f,
                        accent = ConsolePalette.Cyan,
                        valueText = String.format(Locale.US, "%.1f dB", punchy.midHigh.thresholdDb),
                        enabled = true,
                        onValueChange = { value ->
                            onUpdatePunchy { s -> s.copy(midHigh = s.midHigh.copy(thresholdDb = value)) }
                        }
                    )
                    ConsoleParamRow(
                        label = "MH RAT",
                        value = punchy.midHigh.ratio,
                        valueRange = PunchyDynamicsSettings.MID_HIGH_RATIO_RANGE,
                        step = 0.05f,
                        accent = ConsolePalette.Cyan,
                        valueText = String.format(Locale.US, "%.2f:1", punchy.midHigh.ratio),
                        enabled = true,
                        onValueChange = { value ->
                            onUpdatePunchy { s -> s.copy(midHigh = s.midHigh.copy(ratio = value)) }
                        }
                    )
                }

                DynamicsModule(
                    title = "PUNCHY LIMITER",
                    accent = ConsolePalette.Pink,
                    enabled = punchy.limiter.enabled,
                    onToggle = {
                        onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(enabled = !s.limiter.enabled)) }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    TransferCurve(
                        thresholdDb = punchy.limiter.thresholdDb,
                        ratio = punchy.limiter.ratio,
                        kneeDb = 0f,
                        accent = ConsolePalette.Pink,
                        enabled = punchy.limiter.enabled,
                        infoText = String.format(Locale.US, "CEIL %.1f dB  •  %.1f:1", punchy.limiter.thresholdDb, punchy.limiter.ratio)
                    )
                    ConsoleParamRow(
                        label = "CEILING",
                        value = punchy.limiter.thresholdDb,
                        valueRange = PunchyDynamicsSettings.LIMITER_THRESHOLD_RANGE,
                        step = 0.1f,
                        accent = ConsolePalette.Pink,
                        valueText = String.format(Locale.US, "%.1f dB", punchy.limiter.thresholdDb),
                        enabled = punchy.limiter.enabled,
                        onValueChange = { value ->
                            onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(thresholdDb = value)) }
                        }
                    )
                    ConsoleParamRow(
                        label = "RATIO",
                        value = punchy.limiter.ratio,
                        valueRange = PunchyDynamicsSettings.LIMITER_RATIO_RANGE,
                        step = 0.5f,
                        accent = ConsolePalette.Pink,
                        valueText = String.format(Locale.US, "%.1f:1", punchy.limiter.ratio),
                        enabled = punchy.limiter.enabled,
                        onValueChange = { value ->
                            onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(ratio = value)) }
                        }
                    )
                    ConsoleParamRow(
                        label = "ATTACK",
                        value = punchy.limiter.attackMs,
                        valueRange = PunchyDynamicsSettings.LIMITER_ATTACK_RANGE,
                        step = 0.2f,
                        accent = ConsolePalette.Pink,
                        valueText = String.format(Locale.US, "%.1f ms", punchy.limiter.attackMs),
                        enabled = punchy.limiter.enabled,
                        onValueChange = { value ->
                            onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(attackMs = value)) }
                        }
                    )
                    ConsoleParamRow(
                        label = "RELEASE",
                        value = punchy.limiter.releaseMs,
                        valueRange = PunchyDynamicsSettings.LIMITER_RELEASE_RANGE,
                        step = 2f,
                        accent = ConsolePalette.Pink,
                        valueText = String.format(Locale.US, "%.0f ms", punchy.limiter.releaseMs),
                        enabled = punchy.limiter.enabled,
                        onValueChange = { value ->
                            onUpdatePunchy { s -> s.copy(limiter = s.limiter.copy(releaseMs = value)) }
                        }
                    )
                    DynamicsReadoutRow(
                        label = "MASTER OUT",
                        valueText = String.format(Locale.US, "%+.1f dB", state.masterVolumeDb),
                        accent = ConsolePalette.Green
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
                        infoText = String.format(Locale.US, "THR %.0f dB  •  %.1f:1", mbc.thresholdDb, mbc.ratio)
                    )
                    ConsoleParamRow(
                        label = "THRESH",
                        value = mbc.thresholdDb,
                        valueRange = -60f..0f,
                        step = 1f,
                        accent = ConsolePalette.Cyan,
                        valueText = String.format(Locale.US, "%.0f dB", mbc.thresholdDb),
                        enabled = mbc.enabled,
                        onValueChange = { value -> onUpdateMbc { s -> s.copy(thresholdDb = value) } }
                    )
                    ConsoleParamRow(
                        label = "RATIO",
                        value = mbc.ratio,
                        valueRange = 1f..20f,
                        step = 0.5f,
                        accent = ConsolePalette.Cyan,
                        valueText = String.format(Locale.US, "%.1f:1", mbc.ratio),
                        enabled = mbc.enabled,
                        onValueChange = { value -> onUpdateMbc { s -> s.copy(ratio = value) } }
                    )
                    ConsoleParamRow(
                        label = "ATTACK",
                        value = mbc.attackMs,
                        valueRange = 0.1f..200f,
                        step = 1f,
                        accent = ConsolePalette.Cyan,
                        valueText = String.format(Locale.US, "%.0f ms", mbc.attackMs),
                        enabled = mbc.enabled,
                        onValueChange = { value -> onUpdateMbc { s -> s.copy(attackMs = value) } }
                    )
                    ConsoleParamRow(
                        label = "RELEASE",
                        value = mbc.releaseMs,
                        valueRange = 5f..2000f,
                        step = 5f,
                        accent = ConsolePalette.Cyan,
                        valueText = String.format(Locale.US, "%.0f ms", mbc.releaseMs),
                        enabled = mbc.enabled,
                        onValueChange = { value -> onUpdateMbc { s -> s.copy(releaseMs = value) } }
                    )
                    ConsoleParamRow(
                        label = "KNEE",
                        value = mbc.kneeDb,
                        valueRange = 0f..30f,
                        step = 1f,
                        accent = ConsolePalette.Cyan,
                        valueText = String.format(Locale.US, "%.0f dB", mbc.kneeDb),
                        enabled = mbc.enabled,
                        onValueChange = { value -> onUpdateMbc { s -> s.copy(kneeDb = value) } }
                    )
                }

                DynamicsModule(
                    title = "MASTER LIMITER",
                    accent = ConsolePalette.Pink,
                    enabled = limiter.enabled,
                    onToggle = { onUpdateLimiter { s -> s.copy(enabled = !s.enabled) } },
                    modifier = Modifier.weight(1f)
                ) {
                    TransferCurve(
                        thresholdDb = limiter.thresholdDb,
                        ratio = limiter.ratio,
                        kneeDb = 0f,
                        accent = ConsolePalette.Pink,
                        enabled = limiter.enabled,
                        infoText = String.format(Locale.US, "CEIL %.1f dB  •  %.1f:1", limiter.thresholdDb, limiter.ratio)
                    )
                    ConsoleParamRow(
                        label = "CEILING",
                        value = limiter.thresholdDb,
                        valueRange = -20f..0f,
                        step = 0.5f,
                        accent = ConsolePalette.Pink,
                        valueText = String.format(Locale.US, "%.1f dB", limiter.thresholdDb),
                        enabled = limiter.enabled,
                        onValueChange = { value -> onUpdateLimiter { s -> s.copy(thresholdDb = value) } }
                    )
                    ConsoleParamRow(
                        label = "RATIO",
                        value = limiter.ratio,
                        valueRange = 1f..20f,
                        step = 0.5f,
                        accent = ConsolePalette.Pink,
                        valueText = String.format(Locale.US, "%.1f:1", limiter.ratio),
                        enabled = limiter.enabled,
                        onValueChange = { value -> onUpdateLimiter { s -> s.copy(ratio = value) } }
                    )
                    ConsoleParamRow(
                        label = "ATTACK",
                        value = limiter.attackMs,
                        valueRange = 0.1f..100f,
                        step = 0.5f,
                        accent = ConsolePalette.Pink,
                        valueText = String.format(Locale.US, "%.1f ms", limiter.attackMs),
                        enabled = limiter.enabled,
                        onValueChange = { value -> onUpdateLimiter { s -> s.copy(attackMs = value) } }
                    )
                    ConsoleParamRow(
                        label = "RELEASE",
                        value = limiter.releaseMs,
                        valueRange = 5f..1000f,
                        step = 5f,
                        accent = ConsolePalette.Pink,
                        valueText = String.format(Locale.US, "%.0f ms", limiter.releaseMs),
                        enabled = limiter.enabled,
                        onValueChange = { value -> onUpdateLimiter { s -> s.copy(releaseMs = value) } }
                    )
                    DynamicsReadoutRow(
                        label = "MASTER OUT",
                        valueText = String.format(Locale.US, "%+.1f dB", state.masterVolumeDb),
                        accent = ConsolePalette.Green
                    )
                }
            }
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
    content: @Composable ColumnScope.() -> Unit
) {
    val accentAlpha = if (enabled) 0.7f else 0.28f
    ConsolePanelCard(
        modifier = modifier.fillMaxHeight(),
        borderColor = accent.copy(alpha = accentAlpha),
        topColor = if (accent == ConsolePalette.Pink) Color(0xFF20131B) else Color(0xFF0F1C26),
        bottomColor = if (accent == ConsolePalette.Pink) Color(0xFF10090E) else Color(0xFF080E14),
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

/** Kurva transfer kompresi/limiting (input -60..0 dB → output -60..0 dB). */
@Composable
private fun TransferCurve(
    thresholdDb: Float,
    ratio: Float,
    kneeDb: Float,
    accent: Color,
    enabled: Boolean,
    infoText: String
) {
    val lineColor = if (enabled) accent else ConsolePalette.TextDim
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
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

/** Baris parameter padat ala plugin DAW: label | track | nilai. */
@Composable
internal fun ConsoleParamRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    accent: Color,
    valueText: String,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var dragging by remember { mutableStateOf(false) }
    val rowColor = if (enabled) ConsolePalette.TextMuted else ConsolePalette.TextDim

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            label,
            color = rowColor,
            fontSize = 6.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.width(48.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(enabled, valueRange.start, valueRange.endInclusive, step) {
                    if (!enabled) return@pointerInput
                    val pointerScope = this
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun update(position: Offset) {
                            val width = pointerScope.size.width.toFloat().coerceAtLeast(1f)
                            val fraction = (position.x / width).coerceIn(0f, 1f)
                            val raw = valueRange.start + fraction * (valueRange.endInclusive - valueRange.start)
                            val snapped = if (step > 0f) (raw / step).roundToInt() * step else raw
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
            val cy = size.height / 2f
            val fraction = if (valueRange.endInclusive > valueRange.start) {
                ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
            } else 0f
            val trackH = 6.dp.toPx()
            drawRoundRect(
                color = Color(0xFF090710),
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(w, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
            )
            drawRoundRect(
                color = accent.copy(alpha = if (enabled) 0.85f else 0.2f),
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(w * fraction, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
            )
            val thumbX = (w * fraction).coerceIn(5.dp.toPx(), (w - 5.dp.toPx()).coerceAtLeast(5.dp.toPx()))
            if (dragging) {
                drawCircle(accent.copy(alpha = 0.25f), radius = 9.dp.toPx(), center = Offset(thumbX, cy))
            }
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFF0ECFA), Color(0xFFA89CC6), Color(0xFF51446F))),
                topLeft = Offset(thumbX - 4.dp.toPx(), cy - 8.dp.toPx()),
                size = Size(8.dp.toPx(), 16.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            drawLine(
                color = accent,
                start = Offset(thumbX - 2.dp.toPx(), cy),
                end = Offset(thumbX + 2.dp.toPx(), cy),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        Text(
            valueText,
            color = if (enabled) accent else ConsolePalette.TextDim,
            fontSize = 6.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.width(48.dp)
        )
    }
}

@Composable
private fun DynamicsReadoutRow(label: String, valueText: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF0B1316))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = ConsolePalette.TextDim, fontSize = 6.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(valueText, color = accent, fontSize = 7.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
