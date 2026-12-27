package com.rafa.audiodsp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun StatusBanner(message: String?, isError: Boolean, modifier: Modifier = Modifier) {
    if (message == null) return
    val accent = if (isError) ConsolePalette.Red else ConsolePalette.Green
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = message,
            color = accent,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PresetManagerPanel(
    state: UiState,
    onApplyPreset: (EqPreset) -> Unit,
    onPresetNameChange: (String) -> Unit,
    onSavePreset: () -> Unit,
    onDeleteSelected: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = state.presets.firstOrNull { it.id == state.selectedPresetId }
    ConsolePanelCard(
        modifier = modifier,
        borderColor = ConsolePalette.Cyan.copy(alpha = 0.8f),
        topColor = Color(0xFF121C28),
        bottomColor = Color(0xFF0A1018)
    ) {
        PanelHeading(number = "01", title = "PRESET MANAGER", accent = ConsolePalette.Cyan)
        Text(
            text = "Klik preset untuk langsung menerapkan. Preset USER dapat dihapus.",
            color = ConsolePalette.TextMuted,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            state.presets.forEach { preset ->
                val isSelected = preset.id == state.selectedPresetId
                val accent = if (preset.builtIn) ConsolePalette.Cyan else ConsolePalette.Gold
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (isSelected) accent.copy(alpha = 0.16f) else Color(0xFF0D1118),
                            RoundedCornerShape(6.dp)
                        )
                        .border(
                            1.dp,
                            if (isSelected) accent else Color(0xFF263040),
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { onApplyPreset(preset) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = preset.name,
                        color = if (isSelected) ConsolePalette.TextPrimary else ConsolePalette.TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (preset.builtIn) "BUILT-IN" else "USER",
                        color = accent,
                        fontSize = 7.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Simpan tuning saat ini sebagai preset kustom",
            color = ConsolePalette.TextMuted,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ConsoleTextField(
                value = state.presetName,
                onValueChange = onPresetNameChange,
                placeholder = "Nama preset",
                accent = ConsolePalette.Gold,
                modifier = Modifier.weight(1f)
            )
            ConsoleActionButton(
                text = "SIMPAN",
                accent = ConsolePalette.Gold,
                onClick = onSavePreset,
                modifier = Modifier.height(34.dp).width(78.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ConsoleActionButton(
                text = "HAPUS PRESET",
                accent = ConsolePalette.Pink,
                onClick = onDeleteSelected,
                enabled = selected != null && !selected.builtIn,
                modifier = Modifier.weight(1f).height(32.dp)
            )
            ConsoleActionButton(
                text = "EKSPOR JSON",
                accent = ConsolePalette.Cyan,
                onClick = onExportJson,
                modifier = Modifier.weight(1f).height(32.dp)
            )
            ConsoleActionButton(
                text = "IMPOR JSON",
                accent = ConsolePalette.Green,
                onClick = onImportJson,
                modifier = Modifier.weight(1f).height(32.dp)
            )
        }
        Text(
            text = "Ekspor/impor memakai Storage Access Framework (file .json).",
            color = ConsolePalette.TextDim,
            fontSize = 7.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun DeviceProfilePanel(
    state: UiState,
    onSaveCurrent: () -> Unit,
    onLoadProfile: (DeviceProfileType) -> Unit,
    onToggleAutoSwitch: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    ConsolePanelCard(
        modifier = modifier,
        borderColor = ConsolePalette.Gold.copy(alpha = 0.8f),
        topColor = Color(0xFF1E1A16),
        bottomColor = Color(0xFF100E0B)
    ) {
        PanelHeading(number = "02", title = "PROFIL PERANGKAT", accent = ConsolePalette.Gold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Perangkat aktif",
                    color = ConsolePalette.TextDim,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "${state.output.deviceName} · ${state.activeDeviceType.label}",
                    color = ConsolePalette.TextPrimary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TogglePill(
                text = "AUTO SWITCH",
                active = state.autoSwitchDeviceProfiles,
                accent = ConsolePalette.Gold,
                onClick = { onToggleAutoSwitch(!state.autoSwitchDeviceProfiles) },
                showDot = true
            )
        }
        ConsoleActionButton(
            text = "SIMPAN KONFIGURASI KE PERANGKAT INI",
            accent = ConsolePalette.Gold,
            onClick = onSaveCurrent,
            modifier = Modifier.fillMaxWidth().height(34.dp)
        )
        DeviceProfileType.entries.forEach { type ->
            val isActive = type == state.activeDeviceType
            val hasProfile = type in state.savedProfiles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (isActive) ConsolePalette.Gold.copy(alpha = 0.12f) else Color(0xFF0E1016),
                        RoundedCornerShape(6.dp)
                    )
                    .border(
                        1.dp,
                        if (isActive) ConsolePalette.Gold else Color(0xFF283240),
                        RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = type.label,
                        color = if (isActive) ConsolePalette.GoldBright else ConsolePalette.TextPrimary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = if (hasProfile) "Profil tersimpan" else "Belum ada profil",
                        color = if (hasProfile) ConsolePalette.Green else ConsolePalette.TextDim,
                        fontSize = 7.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                if (isActive) {
                    Text(
                        text = "AKTIF",
                        color = ConsolePalette.Gold,
                        fontSize = 7.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
                ConsoleActionButton(
                    text = "MUAT",
                    accent = ConsolePalette.Cyan,
                    onClick = { onLoadProfile(type) },
                    enabled = hasProfile,
                    modifier = Modifier.height(28.dp).width(62.dp)
                )
            }
        }
        Text(
            text = if (state.autoSwitchDeviceProfiles) {
                "Profil otomatis dimuat saat perangkat output berubah."
            } else {
                "Auto switch nonaktif: muat profil secara manual."
            },
            color = ConsolePalette.TextDim,
            fontSize = 7.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}
