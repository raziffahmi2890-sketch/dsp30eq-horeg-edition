package com.rafa.audiodsp

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

/** Palet warna konsol gelap pro-audio. */
object ConsolePalette {
    val Background = Color(0xFF07070C)
    val PanelTop = Color(0xFF1A1A24)
    val PanelBottom = Color(0xFF12121A)
    val PanelDeep = Color(0xFF161622)
    val Border = Color(0xFF2D3A4A)
    val BorderBright = Color(0xFF00F3FF)
    val BorderSoft = Color(0xFF232C38)
    val TextPrimary = Color(0xFFF3F5FA)
    val TextMuted = Color(0xFFAAB6C8)
    val TextDim = Color(0xFF718096)
    val Gold = Color(0xFFE7B45A)
    val GoldBright = Color(0xFFFFD27A)
    val Cyan = Color(0xFF00F3FF)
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

/** Panel konsol dengan gradasi gelap dan garis tepi neon. */
fun Modifier.consolePanel(
    shape: RoundedCornerShape = RoundedCornerShape(10.dp),
    borderColor: Color = ConsolePalette.Border,
    borderWidth: Dp = 1.dp,
    topColor: Color = ConsolePalette.PanelTop,
    bottomColor: Color = ConsolePalette.PanelBottom
): Modifier {
    val background = Brush.verticalGradient(listOf(topColor, bottomColor))
    val borderBrush = Brush.verticalGradient(
        listOf(borderColor.copy(alpha = 0.95f), borderColor.copy(alpha = 0.45f))
    )
    return this
        .clip(shape)
        .background(background, shape)
        .border(borderWidth, borderBrush, shape)
}

/**
 * Animasi denyutan gelombang sinus (sine wave ripple) di area header RafaDSP 2.0.
 * Menggambar beberapa gelombang sinus dengan fase yang berputar sehingga terlihat "denyutan".
 */
@Composable
fun SineRippleEffect(
    modifier: Modifier = Modifier,
    waveCount: Int = 3,
    color: Color = ConsolePalette.Cyan.copy(alpha = 0.5f),
    strokeWidth: Dp = 1.5.dp,
) {
    val transition = rememberInfiniteTransition(label = "sineRippleEffect")
    val phaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6000), RepeatMode.Restart)
    )
    val phase by phaseState
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val amp = h * 0.15f
        val twoPi = 2f * PI.toFloat()
        val steps = 200
        repeat(waveCount) { i ->
            val wavePhase = phase * twoPi + i * (twoPi / waveCount)
            val path = Path()
            var first = true
            if (w > 0f) {
                for (j in 0..steps) {
                    val x = w * j / steps
                    val y = midY + amp * sin(((x / w) * twoPi) * 2f + wavePhase)
                    if (first) {
                        path.moveTo(x, y)
                        first = false
                    } else {
                        path.lineTo(x, y)
                    }
                }
            }
            drawPath(
                path,
                color,
                style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun ConsoleHeader(
    masterOn: Boolean,
    deviceLabel: String,
    engineReady: Boolean,
    onMasterToggle: () -> Unit,
    selectedRack: RackId,
    onSelectRack: (RackId) -> Unit,
    @Suppress("UNUSED_PARAMETER") compact: Boolean,
    modifier: Modifier = Modifier,
    licenseLabel: String? = null,
    licenseAccent: Color = ConsolePalette.Gold,
    onLicenseClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxHeight()
                .consolePanel(shape = RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                    Text(
                        text = "RafaDSP 2.0",
                        color = ConsolePalette.TextPrimary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val statusColor = when { masterOn -> ConsolePalette.Green; engineReady -> ConsolePalette.Gold; else -> ConsolePalette.Red }
                        val statusText = when { masterOn -> "ACTIVE"; engineReady -> "STANDBY"; else -> "OFFLINE" }
                        Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(statusColor))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(statusText, color = statusColor, fontSize = 6.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false)
                        Text("  •  $deviceLabel", color = ConsolePalette.TextMuted, fontSize = 6.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    }
                }
                SineRippleEffect(modifier = Modifier.matchParentSize())
            }
        }

        // Menu fitur (gabung header, 1 baris)
        Row(
            modifier = Modifier
                .weight(1.7f)
                .fillMaxHeight()
                .consolePanel(shape = RoundedCornerShape(8.dp))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 3.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RackId.entries.forEach { rack ->
                val active = rack == selectedRack
                val shape = RoundedCornerShape(6.dp)
                val borderColor = if (active) ConsolePalette.Cyan else Color(0xFF2A3442)
                val bg = if (active) Brush.verticalGradient(listOf(Color(0xFF0B3A44), Color(0xFF0A1C24))) else Brush.verticalGradient(listOf(Color(0xFF1A1A24), Color(0xFF101018)))
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(shape)
                        .background(bg, shape)
                        .border(1.dp, borderColor, shape)
                        .clickable { onSelectRack(rack) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = rack.title,
                        color = if (active) ConsolePalette.Cyan else ConsolePalette.TextPrimary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (licenseLabel != null) {
            Box(
                modifier = Modifier
                    .width(54.dp)
                    .fillMaxHeight()
                    .consolePanel(
                        shape = RoundedCornerShape(8.dp),
                        borderColor = licenseAccent.copy(alpha = 0.55f),
                        topColor = Color(0xFF1A1711),
                        bottomColor = Color(0xFF0E0D0A)
                    )
                    .then(if (onLicenseClick != null) Modifier.clickable(onClick = onLicenseClick) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(licenseAccent)
                    )
                    Text(
                        licenseLabel,
                        color = licenseAccent,
                        fontSize = 7.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        val masterTop by animateColorAsState(
            targetValue = if (masterOn) Color(0xFF0B3A44) else Color(0xFF1A1A24),
            animationSpec = tween(240),
            label = "masterTop"
        )
        val masterBorder by animateColorAsState(
            targetValue = if (masterOn) ConsolePalette.Cyan else ConsolePalette.Border,
            animationSpec = tween(240),
            label = "masterBorder"
        )
        val masterIndicator by animateColorAsState(
            targetValue = if (masterOn) ConsolePalette.Cyan else Color(0xFF453B5C),
            animationSpec = tween(240),
            label = "masterIndicator"
        )
        val masterDotX by animateDpAsState(
            targetValue = if (masterOn) 6.dp else 0.dp,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 420f),
            label = "masterDotX"
        )
        val masterDotSize by animateDpAsState(
            targetValue = if (masterOn) 8.dp else 7.dp,
            animationSpec = tween(240),
            label = "masterDotSize"
        )
        val masterGlow by animateFloatAsState(
            targetValue = if (masterOn) 0.35f else 0f,
            animationSpec = tween(240),
            label = "masterGlow"
        )
        Box(
            modifier = Modifier
                .width(66.dp)
                .fillMaxHeight()
                .consolePanel(
                    shape = RoundedCornerShape(8.dp),
                    borderColor = masterBorder,
                    topColor = masterTop,
                    bottomColor = Color(0xFF0E1018)
                )
                .clickable(onClick = onMasterToggle),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.width(20.dp).height(15.dp), contentAlignment = Alignment.CenterStart) {
                    Box(
                        modifier = Modifier
                            .offset(x = masterDotX)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(masterIndicator.copy(alpha = masterGlow))
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = masterDotX + (12.dp - masterDotSize) / 2)
                            .size(masterDotSize)
                            .clip(CircleShape)
                            .background(masterIndicator)
                    )
                }
                Crossfade(targetState = masterOn, animationSpec = tween(180), label = "masterLabel") { on ->
                    Text(
                        if (on) "ON" else "OFF",
                        color = if (on) ConsolePalette.Cyan else ConsolePalette.TextPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                    )
                }
            }
        }
    }
}

@Composable
fun RackTabBar(
    selected: RackId,
    onSelect: (RackId) -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 44.dp else 42.dp)
            .consolePanel(shape = RoundedCornerShape(9.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 5.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RackId.entries.forEach { rack ->
            val active = rack == selected
            val shape = RoundedCornerShape(6.dp)
            val borderColor = if (active) ConsolePalette.Cyan else Color(0xFF2A3442)
            val background = if (active) {
                Brush.verticalGradient(listOf(Color(0xFF0B3A44), Color(0xFF0A1C24)))
            } else {
                Brush.verticalGradient(listOf(Color(0xFF1A1A24), Color(0xFF101018)))
            }
            Column(
                modifier = Modifier
                    .height(if (compact) 36.dp else 32.dp)
                    .clip(shape)
                    .background(background, shape)
                    .border(1.dp, borderColor, shape)
                    .clickable { onSelect(rack) }
                    .padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = rack.title,
                    color = if (active) ConsolePalette.Cyan else ConsolePalette.TextMuted,
                    fontSize = 7.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    maxLines = 1
                )
                Text(
                    text = rack.subtitle,
                    color = if (active) ConsolePalette.TextPrimary else Color(0xFFB0B8C8),
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TogglePill(
    text: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDot: Boolean = false
) {
    val shape = RoundedCornerShape(6.dp)
    val topColor by animateColorAsState(
        targetValue = if (active) accent.copy(alpha = 0.28f) else Color(0xFF1A1A24),
        animationSpec = tween(220),
        label = "pillTop"
    )
    val bottomColor by animateColorAsState(
        targetValue = if (active) Color(0xFF101820) else Color(0xFF101018),
        animationSpec = tween(220),
        label = "pillBottom"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) accent else Color(0xFF303B4A),
        animationSpec = tween(220),
        label = "pillBorder"
    )
    val dotColor by animateColorAsState(
        targetValue = if (active) accent else Color(0xFF4B5563),
        animationSpec = tween(220),
        label = "pillDot"
    )
    val dotScale by animateFloatAsState(
        targetValue = if (active) 1.15f else 0.85f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 420f),
        label = "pillDotScale"
    )
    val glow by animateFloatAsState(
        targetValue = if (active) 0.35f else 0f,
        animationSpec = tween(220),
        label = "pillGlow"
    )
    Row(
        modifier = modifier
            .height(28.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)), shape)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Crossfade(targetState = active, animationSpec = tween(160), label = "pillText") { on ->
            Text(
                text = text,
                color = if (on) ConsolePalette.TextPrimary else ConsolePalette.TextMuted,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.3.sp,
                maxLines = 1
            )
        }
        if (showDot) {
            Box(modifier = Modifier.size(11.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(dotColor.copy(alpha = glow))
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .scale(dotScale)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}

@Composable
fun PanelHeading(
    number: String,
    title: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = number,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "  /  ",
                color = accent.copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = title,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.8f), accent.copy(alpha = 0.08f))
                    )
                )
        )
    }
}

@Composable
fun ConsoleActionButton(
    text: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(6.dp)
    val borderColor = if (enabled) accent.copy(alpha = 0.85f) else Color(0xFF2E3644)
    val background = if (enabled) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0.25f), Color(0xFF10131C)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF171B24), Color(0xFF0E1118)))
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(background, shape)
            .border(1.dp, borderColor, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) ConsolePalette.TextPrimary else ConsolePalette.TextDim,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.3.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ConsoleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    accent: Color = ConsolePalette.Gold,
    singleLine: Boolean = true
) {
    val shape = RoundedCornerShape(6.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        textStyle = TextStyle(
            color = ConsolePalette.TextPrimary,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium
        ),
        cursorBrush = SolidColor(accent),
        modifier = modifier,
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 34.dp)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF151A24), Color(0xFF0A0D14))), shape)
                    .border(1.dp, Color(0xFF2F3A4C), shape)
                    .padding(horizontal = 10.dp, vertical = if (singleLine) 8.dp else 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = ConsolePalette.TextDim,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                innerTextField()
            }
        }
    )
}

/** Kartu panel standar dengan scroll vertikal opsional. */
@Composable
fun ConsolePanelCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ConsolePalette.Border,
    topColor: Color = ConsolePalette.PanelTop,
    bottomColor: Color = ConsolePalette.PanelBottom,
    scrollable: Boolean = false,
    contentPadding: Dp = 10.dp,
    verticalSpacing: Dp = 7.dp,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    var columnModifier = modifier
        .consolePanel(
            shape = RoundedCornerShape(8.dp),
            borderColor = borderColor,
            topColor = topColor,
            bottomColor = bottomColor
        )
    if (scrollable) {
        columnModifier = columnModifier.verticalScroll(rememberScrollState())
    }
    Column(
        modifier = columnModifier.padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        content = content
    )
}
