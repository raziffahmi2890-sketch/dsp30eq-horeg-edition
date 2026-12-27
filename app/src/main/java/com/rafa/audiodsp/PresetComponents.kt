package com.rafa.audiodsp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Dua panel preset bergaya "LOAD BANK" dan "SAVE & TRANSFER":
 * pilih profil lalu terapkan, atau simpan/bagikan/impor tuning saat ini.
 */
@Composable
fun PresetBankPanels(
    presets: List<EqPreset>,
    selectedPresetId: String,
    onSelectPreset: (EqPreset) -> Unit,
    onApplyPreset: () -> Unit,
    onResetEq: () -> Unit,
    onDeleteSelected: () -> Unit,
    presetName: String,
    onPresetNameChange: (String) -> Unit,
    onSavePreset: () -> Unit,
    onShareFormula: () -> Unit,
    onImportFormula: (String) -> Boolean,
    statusMessage: String?,
    statusIsError: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    var showImportDialog by remember { mutableStateOf(false) }
    val selected = presets.firstOrNull { it.id == selectedPresetId }

    if (compact) {
        Column(
            modifier = modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LoadBankPanel(
                presets = presets,
                selectedPresetId = selectedPresetId,
                canDelete = selected != null && !selected.builtIn,
                onSelectPreset = onSelectPreset,
                onApplyPreset = onApplyPreset,
                onResetEq = onResetEq,
                onDeleteSelected = onDeleteSelected,
                statusMessage = statusMessage,
                statusIsError = statusIsError,
                modifier = Modifier.fillMaxWidth()
            )
            SaveTransferPanel(
                presetName = presetName,
                onPresetNameChange = onPresetNameChange,
                onSavePreset = onSavePreset,
                onShareFormula = onShareFormula,
                onImportClick = { showImportDialog = true },
                modifier = Modifier.fillMaxWidth()
            )
        }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LoadBankPanel(
                presets = presets,
                selectedPresetId = selectedPresetId,
                canDelete = selected != null && !selected.builtIn,
                onSelectPreset = onSelectPreset,
                onApplyPreset = onApplyPreset,
                onResetEq = onResetEq,
                onDeleteSelected = onDeleteSelected,
                statusMessage = statusMessage,
                statusIsError = statusIsError,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            SaveTransferPanel(
                presetName = presetName,
                onPresetNameChange = onPresetNameChange,
                onSavePreset = onSavePreset,
                onShareFormula = onShareFormula,
                onImportClick = { showImportDialog = true },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }

    if (showImportDialog) {
        ImportFormulaDialog(
            onDismiss = { showImportDialog = false },
            onImport = { raw ->
                val applied = onImportFormula(raw)
                if (applied) showImportDialog = false
                applied
            }
        )
    }
}

@Composable
private fun LoadBankPanel(
    presets: List<EqPreset>,
    selectedPresetId: String,
    canDelete: Boolean,
    onSelectPreset: (EqPreset) -> Unit,
    onApplyPreset: () -> Unit,
    onResetEq: () -> Unit,
    onDeleteSelected: () -> Unit,
    statusMessage: String?,
    statusIsError: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .consolePanel(
                shape = RoundedCornerShape(10.dp),
                borderColor = ConsolePalette.Cyan.copy(alpha = 0.85f),
                topColor = Color(0xFF121C28),
                bottomColor = Color(0xFF0A1018)
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PanelHeading(number = "01", title = "LOAD BANK", accent = ConsolePalette.Cyan)
        Text(
            text = "Choose a profile",
            color = ConsolePalette.TextMuted,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.4.sp
        )
        ProfileDropdown(
            presets = presets,
            selectedPresetId = selectedPresetId,
            accent = ConsolePalette.Cyan,
            onSelect = onSelectPreset
        )
        ConsoleActionButton(
            text = "Apply preset",
            accent = ConsolePalette.Cyan,
            onClick = onApplyPreset,
            modifier = Modifier.fillMaxWidth().height(34.dp)
        )
        Text(
            text = "EQ 3D · PARAM · FX · DYNAMICS · MIX",
            color = ConsolePalette.TextDim,
            fontSize = 7.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.3.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ConsoleActionButton(
                text = "Reset 30-band EQ",
                accent = ConsolePalette.Cyan,
                onClick = onResetEq,
                modifier = Modifier.weight(1f).height(32.dp)
            )
            ConsoleActionButton(
                text = "Delete selected preset",
                accent = ConsolePalette.Pink,
                onClick = onDeleteSelected,
                enabled = canDelete,
                modifier = Modifier.weight(1f).height(32.dp)
            )
        }
        if (statusMessage != null) {
            Text(
                text = statusMessage,
                color = if (statusIsError) ConsolePalette.Red else ConsolePalette.Green,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SaveTransferPanel(
    presetName: String,
    onPresetNameChange: (String) -> Unit,
    onSavePreset: () -> Unit,
    onShareFormula: () -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .consolePanel(
                shape = RoundedCornerShape(10.dp),
                borderColor = ConsolePalette.Gold.copy(alpha = 0.85f),
                topColor = Color(0xFF1B1826),
                bottomColor = Color(0xFF0D0B14)
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PanelHeading(number = "02", title = "SAVE & TRANSFER", accent = ConsolePalette.Gold)
        Text(
            text = "Save current tuning",
            color = ConsolePalette.TextMuted,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.4.sp
        )
        ConsoleTextField(
            value = presetName,
            onValueChange = onPresetNameChange,
            placeholder = "Your preset name",
            accent = ConsolePalette.Gold,
            modifier = Modifier.fillMaxWidth()
        )
        ConsoleActionButton(
            text = "Save preset",
            accent = ConsolePalette.Gold,
            onClick = onSavePreset,
            modifier = Modifier.fillMaxWidth().height(34.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ConsoleActionButton(
                text = "Share formula",
                accent = ConsolePalette.Gold,
                onClick = onShareFormula,
                modifier = Modifier.weight(1f).height(32.dp)
            )
            ConsoleActionButton(
                text = "Import formula",
                accent = ConsolePalette.Cyan,
                onClick = onImportClick,
                modifier = Modifier.weight(1f).height(32.dp)
            )
        }
        Text(
            text = "Share formula menyalin kode preset ke clipboard.",
            color = ConsolePalette.TextDim,
            fontSize = 7.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 2
        )
    }
}

@Composable
private fun PanelHeading(number: String, title: String, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = number,
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "  /  ",
                color = accent.copy(alpha = 0.6f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = title,
                color = accent,
                fontSize = 13.sp,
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
private fun ProfileDropdown(
    presets: List<EqPreset>,
    selectedPresetId: String,
    accent: Color,
    onSelect: (EqPreset) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = presets.firstOrNull { it.id == selectedPresetId }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF15111F), Color(0xFF0B0912))))
                .border(1.dp, Color(0xFF3B2C56), RoundedCornerShape(6.dp))
                .clickable { expanded = true }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected?.builtIn == false) ConsolePalette.Gold else ConsolePalette.Red
                    )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "- ${selected?.name ?: "Flat"} -",
                color = ConsolePalette.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (expanded) "▲" else "▼",
                color = ConsolePalette.TextMuted,
                fontSize = 8.sp
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(Color(0xFF14101F))
                .heightIn(max = 300.dp)
        ) {
            presets.forEach { preset ->
                val isSelected = preset.id == selectedPresetId
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (preset.builtIn) ConsolePalette.Red else ConsolePalette.Gold
                                    )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "- ${preset.name} -",
                                color = if (isSelected) accent else ConsolePalette.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (!preset.builtIn) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "USER",
                                    color = ConsolePalette.Gold,
                                    fontSize = 6.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(preset)
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                )
            }
        }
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
    val borderColor = if (enabled) accent.copy(alpha = 0.85f) else Color(0xFF3B2C56)
    val background = if (enabled) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), Color(0xFF120E1C)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF171322), Color(0xFF0E0B15)))
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(background, shape)
            .border(1.dp, borderColor, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp),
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
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF15111F), Color(0xFF0B0912))), shape)
                    .border(1.dp, Color(0xFF3B2C56), shape)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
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

@Composable
private fun ImportFormulaDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Boolean
) {
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ConsolePalette.PanelTop,
        titleContentColor = ConsolePalette.TextPrimary,
        textContentColor = ConsolePalette.TextMuted,
        title = {
            Text(
                text = "IMPORT FORMULA",
                color = ConsolePalette.Cyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tempel kode formula preset (RAFAEQ1:...).",
                    color = ConsolePalette.TextMuted,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
                ConsoleTextField(
                    value = importText,
                    onValueChange = {
                        importText = it
                        importError = null
                    },
                    placeholder = "RAFAEQ1:...",
                    accent = ConsolePalette.Cyan,
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp)
                )
                if (importError != null) {
                    Text(
                        text = importError ?: "",
                        color = ConsolePalette.Red,
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        },
        confirmButton = {
            ConsoleActionButton(
                text = "IMPORT",
                accent = ConsolePalette.Cyan,
                onClick = {
                    if (!onImport(importText)) {
                        importError = "Formula tidak valid."
                    }
                },
                modifier = Modifier.height(30.dp).width(84.dp)
            )
        },
        dismissButton = {
            ConsoleActionButton(
                text = "CANCEL",
                accent = ConsolePalette.TextMuted,
                onClick = onDismiss,
                modifier = Modifier.height(30.dp).width(84.dp)
            )
        }
    )
}
