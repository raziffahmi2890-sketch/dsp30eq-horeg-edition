package com.rafa.audiodsp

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

@Composable
fun ConsoleHeader(
    masterOn: Boolean,
    deviceLabel: String,
    engineReady: Boolean,
    onMasterToggle: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val height = if (compact) 74.dp else 56.dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1.6f)
                .fillMaxHeight()
                .consolePanel(shape = RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    text = "GLOBAL OUTPUT DSP CONSOLE",
                    color = ConsolePalette.CyanSoft,
                    fontSize = 7.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                    maxLines = 1
                )
                Text(
                    text = "RafaDSP 2.0",
                    color = ConsolePalette.TextPrimary,
                    fontSize = if (compact) 16.sp else 18.sp,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                if (compact) {
                    Text(
                        text = "30-BAND ISO · SESSION 0",
                        color = ConsolePalette.TextDim,
                        fontSize = 6.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
            }
            if (!compact) {
                Text(
                    text = "30-BAND ISO 1/3 OCT",
                    color = ConsolePalette.Gold,
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight()
                .consolePanel(shape = RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "DSP STATUS",
                color = ConsolePalette.Gold,
                fontSize = 6.5.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.8.sp,
                maxLines = 1
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                masterOn -> ConsolePalette.Green
                                engineReady -> ConsolePalette.Gold
                                else -> ConsolePalette.Red
                            }
                        )
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = when {
                        masterOn -> "AKTIF"
                        engineReady -> "STANDBY"
                        else -> "OFFLINE"
                    },
                    color = when {
                        masterOn -> ConsolePalette.Green
                        engineReady -> ConsolePalette.Gold
                        else -> ConsolePalette.Red
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
            Text(
                text = deviceLabel,
                color = ConsolePalette.TextMuted,
                fontSize = 7.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .width(if (compact) 86.dp else 108.dp)
                .fillMaxHeight()
                .consolePanel(
                    shape = RoundedCornerShape(10.dp),
                    borderColor = if (masterOn) ConsolePalette.Cyan else ConsolePalette.Border
                )
                .clickable(onClick = onMasterToggle),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (masterOn) ConsolePalette.Cyan else Color(0xFF453B5C))
                )
                Spacer(modifier = Modifier.height(4.dp))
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
    val background = if (active) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), Color(0xFF101820)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF1A1A24), Color(0xFF101018)))
    }
    Row(
        modifier = modifier
            .height(28.dp)
            .clip(shape)
            .background(background, shape)
            .border(1.dp, if (active) accent else Color(0xFF303B4A), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = text,
            color = if (active) ConsolePalette.TextPrimary else ConsolePalette.TextMuted,
            fontSize = 8.5.sp,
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
                    .background(if (active) accent else Color(0xFF4B5563))
            )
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
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    var columnModifier = modifier
        .consolePanel(
            shape = RoundedCornerShape(10.dp),
            borderColor = borderColor,
            topColor = topColor,
            bottomColor = bottomColor
        )
    if (scrollable) {
        columnModifier = columnModifier.verticalScroll(rememberScrollState())
    }
    Column(
        modifier = columnModifier.padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        content = content
    )
}
