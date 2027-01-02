package com.rafa.audiodsp

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    val Background = Color(0xFF090B12)
    val PanelTop = Color(0xCC1C2030)
    val PanelBottom = Color(0xCC10131F)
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
    val Red = Color(0xFFFF4D5A)
    val ActiveRed = Color(0xFFFF334D)
    val Green = Color(0xFF4DF58B)
    val CurveGreen = Color(0xFF37F58C)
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
    onLicenseClick: (() -> Unit)? = null,
    onSettingsClick: (() -> Unit)? = null,
    settingsActive: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxHeight()
                .consolePanel(shape = RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                    Image(
                        painter = painterResource(id = R.drawable.header_logo),
                        contentDescription = "RafaDSP 2.0",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(23.dp),
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val statusColor = when { masterOn -> ConsolePalette.Green; engineReady -> ConsolePalette.Gold; else -> ConsolePalette.Red }
                        val statusText = when { masterOn -> "ACTIVE"; engineReady -> "STANDBY"; else -> "OFFLINE" }
                        Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(statusColor))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(statusText, color = statusColor, fontSize = 4.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false)
                        if (!compact) Text("  •  $deviceLabel", color = ConsolePalette.TextMuted, fontSize = 4.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .weight(2.8f)
                .fillMaxHeight()
                .horizontalScroll(rememberScrollState())
                .consolePanel(shape = RoundedCornerShape(6.dp))
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(RackId.EQ, RackId.DYNAMICS, RackId.FX, RackId.PRESETS, RackId.ANALYZER, RackId.GUIDE).forEach { rack ->
                val active = rack == selectedRack
                val label = when (rack) {
                    RackId.EQ -> "Equalizer"
                    RackId.DYNAMICS -> "Dynamics"
                    RackId.FX -> "Effects"
                    RackId.PRESETS -> "Presets"
                    RackId.ANALYZER -> "Analyzer"
                    RackId.GUIDE -> "Panduan"
                    else -> ""
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) Color(0xCC55151F) else Color.Transparent)
                        .clickable { onSelectRack(rack) }
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center
                ) {
                    RackNavIcon(
                        rack = rack,
                        color = if (active) ConsolePalette.ActiveRed else ConsolePalette.TextMuted,
                        size = if (compact) 12.dp else 15.dp
                    )
                }
            }
        }

        if (onSettingsClick != null) {
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .fillMaxHeight()
                    .consolePanel(
                        shape = RoundedCornerShape(6.dp),
                        borderColor = if (settingsActive) ConsolePalette.ActiveRed else ConsolePalette.Border,
                        topColor = if (settingsActive) Color(0xCC55151F) else Color(0xCC1C2030),
                        bottomColor = Color(0xCC10131F)
                    )
                    .clickable(onClick = onSettingsClick)
                    .semantics { contentDescription = "Pengaturan" },
                contentAlignment = Alignment.Center
            ) {
                SettingsNavIcon(
                    color = if (settingsActive) ConsolePalette.ActiveRed else ConsolePalette.TextMuted,
                    size = if (compact) 12.dp else 15.dp
                )
            }
        }

        if (licenseLabel != null) {
            Box(
                modifier = Modifier
                    .width(44.dp)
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
                        fontSize = 5.sp,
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
                        fontSize = 7.sp,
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

/** Ikon navigasi rack (tanpa teks) untuk header konsol. */
@Composable
private fun RackNavIcon(rack: RackId, color: Color, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.5.dp.toPx()
        when (rack) {
            RackId.EQ -> {
                // Tiga fader vertikal dengan knob
                val xs = listOf(0.22f, 0.5f, 0.78f).map { it * w }
                val knobs = listOf(0.36f, 0.64f, 0.44f).map { it * h }
                xs.forEachIndexed { index, x ->
                    drawLine(
                        color = color.copy(alpha = 0.55f),
                        start = androidx.compose.ui.geometry.Offset(x, 0.12f * h),
                        end = androidx.compose.ui.geometry.Offset(x, 0.88f * h),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = color, radius = 1.9.dp.toPx(), center = androidx.compose.ui.geometry.Offset(x, knobs[index]))
                }
            }
            RackId.DYNAMICS -> {
                // Kurva kompresi (transfer curve)
                val path = Path().apply {
                    moveTo(0.14f * w, 0.84f * h)
                    lineTo(0.52f * w, 0.48f * h)
                    lineTo(0.86f * w, 0.40f * h)
                }
                drawPath(path, color = color.copy(alpha = 0.55f), style = Stroke(stroke * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, color = color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(
                    color = color.copy(alpha = 0.45f),
                    start = androidx.compose.ui.geometry.Offset(0.14f * w, 0.16f * h),
                    end = androidx.compose.ui.geometry.Offset(0.14f * w, 0.84f * h),
                    strokeWidth = stroke * 0.7f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = color, radius = 1.8.dp.toPx(), center = androidx.compose.ui.geometry.Offset(0.52f * w, 0.48f * h))
            }
            RackId.FX -> {
                // Sparkle utama + sparkle kecil
                fun star(cx: Float, cy: Float, r: Float, inner: Float): Path = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + inner, cy - inner)
                    lineTo(cx + r, cy)
                    lineTo(cx + inner, cy + inner)
                    lineTo(cx, cy + r)
                    lineTo(cx - inner, cy + inner)
                    lineTo(cx - r, cy)
                    lineTo(cx - inner, cy - inner)
                    close()
                }
                drawPath(star(0.52f * w, 0.50f * h, 0.36f * w, 0.12f * w), color = color)
                drawPath(star(0.84f * w, 0.20f * h, 0.17f * w, 0.06f * w), color = color.copy(alpha = 0.8f))
            }
            RackId.PRESETS -> {
                // Bookmark / preset slot
                val path = Path().apply {
                    moveTo(0.24f * w, 0.14f * h)
                    lineTo(0.76f * w, 0.14f * h)
                    lineTo(0.76f * w, 0.88f * h)
                    lineTo(0.50f * w, 0.68f * h)
                    lineTo(0.24f * w, 0.88f * h)
                    close()
                }
                drawPath(path, color = color.copy(alpha = 0.18f))
                drawPath(path, color = color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            RackId.ANALYZER -> {
                // Bar spectrum
                val heights = listOf(0.48f, 0.72f, 0.36f, 0.60f, 0.30f)
                val baseY = 0.86f * h
                heights.forEachIndexed { index, frac ->
                    val x = (0.16f + index * 0.17f) * w
                    drawLine(
                        color = color,
                        start = androidx.compose.ui.geometry.Offset(x, baseY),
                        end = androidx.compose.ui.geometry.Offset(x, (0.12f + (1f - frac) * 0.74f) * h),
                        strokeWidth = 1.9.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            RackId.GUIDE -> {
                // Buku panduan terbuka
                val left = Path().apply {
                    moveTo(0.50f * w, 0.28f * h)
                    cubicTo(0.40f * w, 0.18f * h, 0.28f * w, 0.18f * h, 0.14f * w, 0.24f * h)
                    lineTo(0.14f * w, 0.78f * h)
                    cubicTo(0.28f * w, 0.72f * h, 0.40f * w, 0.74f * h, 0.50f * w, 0.84f * h)
                    close()
                }
                val right = Path().apply {
                    moveTo(0.50f * w, 0.28f * h)
                    cubicTo(0.60f * w, 0.18f * h, 0.72f * w, 0.18f * h, 0.86f * w, 0.24f * h)
                    lineTo(0.86f * w, 0.78f * h)
                    cubicTo(0.72f * w, 0.72f * h, 0.60f * w, 0.74f * h, 0.50f * w, 0.84f * h)
                    close()
                }
                drawPath(left, color = color.copy(alpha = 0.16f))
                drawPath(right, color = color.copy(alpha = 0.16f))
                val bookStroke = Stroke(stroke * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(left, color = color, style = bookStroke)
                drawPath(right, color = color, style = bookStroke)
                drawLine(
                    color = color,
                    start = androidx.compose.ui.geometry.Offset(0.50f * w, 0.28f * h),
                    end = androidx.compose.ui.geometry.Offset(0.50f * w, 0.84f * h),
                    strokeWidth = stroke * 0.8f,
                    cap = StrokeCap.Round
                )
            }
            else -> Unit
        }
    }
}

/** Ikon gerigi untuk tombol pengaturan. */
@Composable
private fun SettingsNavIcon(color: Color, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val stroke = 1.4.dp.toPx()
        val outer = 0.27f * w
        val inner = 0.11f * w
        drawCircle(color = color, radius = outer, center = androidx.compose.ui.geometry.Offset(cx, cy), style = Stroke(stroke))
        drawCircle(color = color, radius = inner, center = androidx.compose.ui.geometry.Offset(cx, cy), style = Stroke(stroke))
        val teeth = 8
        for (i in 0 until teeth) {
            val angle = (Math.PI * 2.0 * i / teeth).toFloat()
            val cos = kotlin.math.cos(angle)
            val sin = kotlin.math.sin(angle)
            drawLine(
                color = color,
                start = androidx.compose.ui.geometry.Offset(cx + cos * outer, cy + sin * outer),
                end = androidx.compose.ui.geometry.Offset(cx + cos * (outer + 0.12f * w), cy + sin * (outer + 0.12f * w)),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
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
