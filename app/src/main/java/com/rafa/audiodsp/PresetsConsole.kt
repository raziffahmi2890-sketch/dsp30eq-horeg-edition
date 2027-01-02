package com.rafa.audiodsp

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Rack Presets ala DAW: library preset & profil perangkat berdampingan, padat. */
@Composable
fun Rack4PresetScreen(
    state: UiState,
    viewModel: DspViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingExportJson by remember { mutableStateOf<String?>(null) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/*")
    ) { uri ->
        if (uri != null) {
            val json = pendingExportJson ?: viewModel.exportConfigJson()
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Output stream tidak tersedia")
            }.isSuccess
            viewModel.reportStatus(
                if (ok) "Konfigurasi berhasil diekspor ke JSON" else "Gagal mengekspor JSON",
                isError = !ok
            )
        }
        pendingExportJson = null
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text == null || !viewModel.importConfigJson(text)) {
                viewModel.reportStatus("File JSON tidak valid atau tidak dapat dibaca", isError = true)
            }
        }
    }

    val selected = state.presets.firstOrNull { it.id == state.selectedPresetId }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Status strip
        ConsolePanelCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ConsolePalette.Gold.copy(alpha = 0.45f),
            topColor = Color(0xFF171510),
            bottomColor = Color(0xFF0A0907),
            contentPadding = 5.dp,
            verticalSpacing = 0.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "PRESETS  •  LIBRARY + DEVICE PROFILE",
                    color = ConsolePalette.Gold,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.weight(1f))
                val status = state.statusMessage
                if (status != null) {
                    Text(
                        status,
                        color = if (state.statusIsError) ConsolePalette.Red else ConsolePalette.Green,
                        fontSize = 6.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1.2f)
                    )
                }
                ConsoleToggleChip(
                    enabled = state.autoSwitchDeviceProfiles,
                    accent = ConsolePalette.Gold,
                    onClick = { viewModel.setAutoSwitchProfiles(!state.autoSwitchDeviceProfiles) }
                )
            }
        }

        // Strip A/B Compare + Morph
        ConsolePanelCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ConsolePalette.Cyan.copy(alpha = 0.4f),
            topColor = Color(0xFF101820),
            bottomColor = Color(0xFF080C12),
            contentPadding = 5.dp,
            verticalSpacing = 0.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "A/B COMPARE",
                    color = ConsolePalette.Cyan,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                ConsoleActionButton(text = "SET A", accent = ConsolePalette.Cyan, onClick = { viewModel.storeAbSlot('A') })
                ConsoleActionButton(
                    text = "REC A",
                    accent = if (state.abActive == 'A') ConsolePalette.Green else ConsolePalette.TextDim,
                    onClick = { viewModel.recallAbSlot('A') },
                    enabled = state.abSlotA != null
                )
                ConsoleActionButton(text = "SET B", accent = ConsolePalette.Gold, onClick = { viewModel.storeAbSlot('B') })
                ConsoleActionButton(
                    text = "REC B",
                    accent = if (state.abActive == 'B') ConsolePalette.Green else ConsolePalette.TextDim,
                    onClick = { viewModel.recallAbSlot('B') },
                    enabled = state.abSlotB != null
                )
                Spacer(modifier = Modifier.weight(1f))
                TogglePill(
                    text = if (state.abMorph) "MORPH 300ms" else "INSTANT",
                    active = state.abMorph,
                    accent = ConsolePalette.Cyan,
                    onClick = { viewModel.setAbMorph(!state.abMorph) }
                )
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Modul 1: Preset Library
            ConsolePanelCard(
                modifier = Modifier.weight(1.15f).fillMaxHeight(),
                borderColor = ConsolePalette.Cyan.copy(alpha = 0.65f),
                topColor = Color(0xFF101A24),
                bottomColor = Color(0xFF080D14),
                contentPadding = 6.dp,
                verticalSpacing = 4.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "PRESET LIBRARY",
                        color = ConsolePalette.Cyan,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp,
                        maxLines = 1
                    )
                    ConsoleStatusChip("${state.presets.size} SLOT", true, ConsolePalette.Cyan)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    state.presets.forEach { preset ->
                        val isSelected = preset.id == state.selectedPresetId
                        val accent = if (preset.builtIn) ConsolePalette.Cyan else ConsolePalette.Gold
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    if (isSelected) accent.copy(alpha = 0.16f) else Color(0xFF0C1118),
                                    RoundedCornerShape(5.dp)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) accent else Color(0xFF232D3B),
                                    RoundedCornerShape(5.dp)
                                )
                                .clickable { viewModel.applyPreset(preset) }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                preset.name,
                                color = if (isSelected) ConsolePalette.TextPrimary else ConsolePalette.TextMuted,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                if (preset.builtIn) "FACTORY" else "USER",
                                color = accent,
                                fontSize = 6.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ConsoleTextField(
                        value = state.presetName,
                        onValueChange = { viewModel.setPresetName(it) },
                        placeholder = "Nama preset",
                        accent = ConsolePalette.Gold,
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleActionButton(
                        text = "SAVE",
                        accent = ConsolePalette.Gold,
                        onClick = { viewModel.saveCurrentPreset() },
                        modifier = Modifier.height(34.dp).width(62.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ConsoleActionButton(
                        text = "DELETE",
                        accent = ConsolePalette.Pink,
                        onClick = { viewModel.deleteSelectedPreset() },
                        enabled = selected != null && !selected.builtIn,
                        modifier = Modifier.weight(1f).height(24.dp)
                    )
                    ConsoleActionButton(
                        text = "EXPORT",
                        accent = ConsolePalette.Cyan,
                        onClick = {
                            val name = state.presetName.trim()
                                .ifEmpty { "rafadsp-config" }
                                .replace(Regex("[^A-Za-z0-9._-]+"), "_")
                            pendingExportJson = viewModel.exportConfigJson()
                            createDocumentLauncher.launch("$name.rafadsp")
                        },
                        modifier = Modifier.weight(1f).height(24.dp)
                    )
                    ConsoleActionButton(
                        text = "IMPORT",
                        accent = ConsolePalette.Green,
                        onClick = { openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.weight(1f).height(24.dp)
                    )
                }
            }

            // Modul 2: Device Profile
            ConsolePanelCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                borderColor = ConsolePalette.Gold.copy(alpha = 0.65f),
                topColor = Color(0xFF1D1913),
                bottomColor = Color(0xFF0D0B08),
                contentPadding = 6.dp,
                verticalSpacing = 4.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "DEVICE PROFILE",
                        color = ConsolePalette.Gold,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp,
                        maxLines = 1
                    )
                    ConsoleStatusChip(if (state.autoSwitchDeviceProfiles) "AUTO ON" else "MANUAL", true, ConsolePalette.Gold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF0F0D0A))
                        .border(1.dp, Color(0xFF2D261C), RoundedCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ACTIVE", color = ConsolePalette.TextDim, fontSize = 6.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                    Spacer(modifier = Modifier.width(5.dp))
                    DeviceTypeIcon(
                        type = state.activeDeviceType,
                        color = ConsolePalette.GoldBright,
                        size = 14.dp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "${state.output.deviceName} • ${state.activeDeviceType.label}",
                        color = ConsolePalette.TextPrimary,
                        fontSize = 7.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                ConsoleActionButton(
                    text = "SAVE TO THIS DEVICE",
                    accent = ConsolePalette.Gold,
                    onClick = { viewModel.saveCurrentToActiveDevice() },
                    modifier = Modifier.fillMaxWidth().height(26.dp)
                )
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DeviceProfileType.entries.forEach { type ->
                        val isActive = type == state.activeDeviceType
                        val hasProfile = type in state.savedProfiles
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    if (isActive) ConsolePalette.Gold.copy(alpha = 0.12f) else Color(0xFF100F0D),
                                    RoundedCornerShape(5.dp)
                                )
                                .border(
                                    1.dp,
                                    if (isActive) ConsolePalette.Gold else Color(0xFF2A261E),
                                    RoundedCornerShape(5.dp)
                                )
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DeviceTypeIcon(
                                type = type,
                                color = if (isActive) ConsolePalette.GoldBright else ConsolePalette.TextMuted,
                                size = 18.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    type.label,
                                    color = if (isActive) ConsolePalette.GoldBright else ConsolePalette.TextPrimary,
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    if (hasProfile) "Profil tersimpan" else "Belum ada profil",
                                    color = if (hasProfile) ConsolePalette.Green else ConsolePalette.TextDim,
                                    fontSize = 6.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1
                                )
                            }
                            if (isActive) {
                                Text("ACTIVE", color = ConsolePalette.Gold, fontSize = 6.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            ConsoleActionButton(
                                text = "LOAD",
                                accent = ConsolePalette.Cyan,
                                onClick = { viewModel.loadProfileForDevice(type) },
                                enabled = hasProfile,
                                modifier = Modifier.height(24.dp).width(52.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Ikon jenis perangkat output pada kartu Device Profile. */
@Composable
private fun DeviceTypeIcon(type: DeviceProfileType, color: Color, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.4.dp.toPx()
        when (type) {
            DeviceProfileType.BLUETOOTH -> {
                // Simbol Bluetooth
                val path = Path().apply {
                    moveTo(0.50f * w, 0.08f * h)
                    lineTo(0.78f * w, 0.32f * h)
                    lineTo(0.22f * w, 0.68f * h)
                    moveTo(0.50f * w, 0.92f * h)
                    lineTo(0.78f * w, 0.68f * h)
                    lineTo(0.22f * w, 0.32f * h)
                    moveTo(0.50f * w, 0.08f * h)
                    lineTo(0.50f * w, 0.92f * h)
                }
                drawPath(
                    path,
                    color = color,
                    style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            DeviceProfileType.SPEAKER -> {
                // Speaker + gelombang suara
                val body = Path().apply {
                    moveTo(0.10f * w, 0.38f * h)
                    lineTo(0.32f * w, 0.38f * h)
                    lineTo(0.56f * w, 0.16f * h)
                    lineTo(0.56f * w, 0.84f * h)
                    lineTo(0.32f * w, 0.62f * h)
                    lineTo(0.10f * w, 0.62f * h)
                    close()
                }
                drawPath(body, color = color.copy(alpha = 0.18f))
                drawPath(body, color = color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                val waveStroke = Stroke(stroke * 0.9f, cap = StrokeCap.Round)
                drawArc(
                    color = color,
                    startAngle = -42f,
                    sweepAngle = 84f,
                    useCenter = false,
                    topLeft = Offset(0.34f * w, 0.24f * h),
                    size = Size(0.36f * w, 0.52f * h),
                    style = waveStroke
                )
                drawArc(
                    color = color.copy(alpha = 0.75f),
                    startAngle = -40f,
                    sweepAngle = 80f,
                    useCenter = false,
                    topLeft = Offset(0.30f * w, 0.10f * h),
                    size = Size(0.62f * w, 0.80f * h),
                    style = waveStroke
                )
            }
            DeviceProfileType.WIRED_HEADSET -> {
                // Headset wired: busur kepala + earcup
                drawArc(
                    color = color,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(0.16f * w, 0.14f * h),
                    size = Size(0.68f * w, 0.68f * h),
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
                val cupStroke = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawRoundRect(
                    color = color.copy(alpha = 0.22f),
                    topLeft = Offset(0.10f * w, 0.52f * h),
                    size = Size(0.22f * w, 0.38f * h),
                    cornerRadius = CornerRadius(0.10f * w, 0.10f * w)
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(0.10f * w, 0.52f * h),
                    size = Size(0.22f * w, 0.38f * h),
                    cornerRadius = CornerRadius(0.10f * w, 0.10f * w),
                    style = cupStroke
                )
                drawRoundRect(
                    color = color.copy(alpha = 0.22f),
                    topLeft = Offset(0.68f * w, 0.52f * h),
                    size = Size(0.22f * w, 0.38f * h),
                    cornerRadius = CornerRadius(0.10f * w, 0.10f * w)
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(0.68f * w, 0.52f * h),
                    size = Size(0.22f * w, 0.38f * h),
                    cornerRadius = CornerRadius(0.10f * w, 0.10f * w),
                    style = cupStroke
                )
            }
        }
    }
}
