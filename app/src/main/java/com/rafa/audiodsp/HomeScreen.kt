package com.rafa.audiodsp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun DspHomeScreen(viewModel: DspViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showActivationDialog by remember { mutableStateOf(false) }
    var hasRecordAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasRecordAudioPermission = granted
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            DspForegroundService.updateNotification(context)
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var foreground by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    viewModel.refreshFromEngine()
                    foreground = true
                    hasRecordAudioPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                }
                Lifecycle.Event.ON_STOP -> foreground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.selectedRack, hasRecordAudioPermission, state.showEqSpectrumMeter, foreground) {
        viewModel.syncSpectrumLifecycle(
            eqVisible = state.selectedRack == RackId.EQ,
            dynamicsVisible = state.selectedRack == RackId.DYNAMICS,
            analyzerVisible = state.selectedRack == RackId.ANALYZER,
            foreground = foreground,
            fxVisible = state.selectedRack == RackId.FX
        )
    }

    Scaffold(containerColor = ConsolePalette.Background) { insets ->
        // Padding diterapkan di Box luar agar BoxWithConstraints menerima
        // constraints yang sudah dikurangi safe insets (cutout + nav bar).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .background(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF172A38),
                            0.38f to Color(0xFF111A27),
                            0.72f to Color(0xFF0B0E18),
                            1.0f to ConsolePalette.Background
                        ),
                        center = Offset(0.72f, 0.12f),
                        radius = 1100f
                    )
                )
        ) {
            if (!state.license.dspAllowed) {
                LicenseGateScreen(
                    state = state.license,
                    activationError = state.licenseError,
                    onActivate = { viewModel.activateLicense(it) },
                    onCopyDeviceCode = { viewModel.reportStatus("Kode perangkat disalin", false) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 4.dp, end = 20.dp, top = 2.dp, bottom = 2.dp)
                )
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val compact = maxWidth < 720.dp
                    val licenseLabel = when (state.license.status) {
                        LicenseStatus.ACTIVE -> "AKTIF"
                        LicenseStatus.TRIAL, LicenseStatus.EXPIRED -> "AKTIVASI"
                    }
                    val licenseAccent = when (state.license.status) {
                        LicenseStatus.ACTIVE -> ConsolePalette.Green
                        LicenseStatus.TRIAL -> ConsolePalette.Gold
                        LicenseStatus.EXPIRED -> ConsolePalette.Red
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 4.dp, end = 20.dp, top = 2.dp, bottom = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        ConsoleHeader(
                            masterOn = state.masterOn,
                            deviceLabel = "${state.output.deviceName} • ${state.activeDeviceType.shortLabel}",
                            engineReady = state.engineInitialized,
                            onMasterToggle = { viewModel.toggleMaster() },
                            selectedRack = state.selectedRack,
                            onSelectRack = { viewModel.selectRack(it) },
                            compact = compact,
                            licenseLabel = licenseLabel,
                            licenseAccent = licenseAccent,
                            onLicenseClick = {
                                viewModel.dismissLicenseError()
                                viewModel.refreshLicenseState()
                                showActivationDialog = true
                            },
                            onSettingsClick = { viewModel.selectRack(RackId.SETTINGS) },
                            settingsActive = state.selectedRack == RackId.SETTINGS
                        )
                        val engineError = state.engineError
                        if (engineError != null && state.selectedRack != RackId.ANALYZER) {
                            Text(
                                text = "DSP: $engineError",
                                color = ConsolePalette.Red,
                                fontSize = 7.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                            )
                        }
                        when (state.selectedRack) {
                            RackId.EQ -> Rack1EqScreen(
                                state = state,
                                onPreampChange = { viewModel.setPreampDb(it) },
                                onMasterVolumeChange = { viewModel.setMasterVolumeDb(it) },
                                onBandChange = { index, gain -> viewModel.setBandGain(index, gain) },
                                onBandReset = { viewModel.resetBand(it) },
                                onPaintRange = { fi, fg, ti, tg -> viewModel.paintCurve(fi, fg, ti, tg) },
                                onResetFlat = { viewModel.resetFlat() },
                                onBypassToggle = { viewModel.setEqBypass(!state.eqBypass) },
                                onCurveModeChange = { viewModel.setCurveMode(it) },
                                showSpectrumMeter = state.showEqSpectrumMeter,
                                hasRecordAudioPermission = hasRecordAudioPermission,
                                spectrumState = viewModel.spectrumState,
                                onShowSpectrumMeterChange = { viewModel.setShowEqSpectrumMeter(it) },
                                onRequestRecordAudio = { audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                compact = compact,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )

                            RackId.DYNAMICS -> Rack2DynamicsScreen(
                                state = state,
                                onUpdateMbc = { transform -> viewModel.updateMbc(transform) },
                                onUpdateLimiter = { transform -> viewModel.updateLimiter(transform) },
                                onTogglePunchy = { viewModel.togglePunchyDynamics() },
                                onUpdatePunchy = { transform -> viewModel.updatePunchyDynamics(transform) },
                                onToggleClipGuard = { viewModel.setClipGuardEnabled(!state.clipGuardEnabled) },
                                onToggleBatterySaver = { viewModel.setBatterySaverEnabled(!state.batterySaverEnabled) },
                                onResetDynamicsAntiClip = { viewModel.resetDynamicsAntiClip() },
                                spectrumState = viewModel.spectrumState,
                                hasRecordAudioPermission = hasRecordAudioPermission,
                                onRequestRecordAudio = { audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )

                            RackId.FX -> Rack3FxScreen(
                                state = state,
                                onUpdateFx = { transform -> viewModel.updateFx(transform) },
                                onBypassToggle = { viewModel.setFxBypass(!state.fx.bypass) },
                                spatial8dEnabled = state.spatial8dEnabled,
                                spatial8dSpeedHz = state.spatial8dSpeedHz,
                                onToggleSpatial8d = { viewModel.setSpatial8dEnabled(!state.spatial8dEnabled) },
                                onSpatial8dSpeedChange = { viewModel.setSpatial8dSpeed(it) },
                                spectrumState = viewModel.spectrumState,
                                hasRecordAudioPermission = hasRecordAudioPermission,
                                onRequestRecordAudio = { audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )

                            RackId.PRESETS -> Rack4PresetScreen(
                                state = state,
                                viewModel = viewModel,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )

                            RackId.ANALYZER -> Rack5AnalyzerScreen(
                                state = state,
                                viewModel = viewModel,
                                compact = compact,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )

                            RackId.GUIDE -> Rack6PanduanScreen(
                                state = state,
                                viewModel = viewModel,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )

                            RackId.SETTINGS -> Rack7SettingsScreen(
                                state = state,
                                viewModel = viewModel,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    }
                }

                if (showActivationDialog) {
                    ActivationDialog(
                        state = state.license,
                        activationError = state.licenseError,
                        onDismiss = {
                            viewModel.dismissLicenseError()
                            showActivationDialog = false
                        },
                        onActivate = { viewModel.activateLicense(it) },
                        onCopyDeviceCode = { viewModel.reportStatus("Kode perangkat disalin", false) }
                    )
                }
            }
        }
    }
}
