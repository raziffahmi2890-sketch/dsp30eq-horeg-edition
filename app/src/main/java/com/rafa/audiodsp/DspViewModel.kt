package com.rafa.audiodsp

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UiState tunggal untuk seluruh layar (Unidirectional Data Flow).
 */
data class UiState(
    val masterOn: Boolean = false,
    val selectedRack: RackId = RackId.EQ,
    val curveMode: CurveMode = CurveMode.ANALOG_FADER,
    val eqGains: List<Float> = List(Frequencies.BAND_COUNT) { 0f },
    val preampDb: Float = 0f,
    val masterVolumeDb: Float = -1.5f,
    val eqBypass: Boolean = false,
    val mbc: MbcSettings = MbcSettings(),
    val limiter: LimiterSettings = LimiterSettings(),
    val punchyDynamics: PunchyDynamicsSettings = PunchyDynamicsSettings(),
    val fx: FxSettings = FxSettings(),
    val engineMode: EngineMode = EngineMode.SYSTEM_GLOBAL,
    val presets: List<EqPreset> = EqPresets.builtIn,
    val selectedPresetId: String = EqPresets.SET_RAFA_ID,
    val presetName: String = "",
    val statusMessage: String? = null,
    val statusIsError: Boolean = false,
    val output: OutputInfo = OutputInfo(),
    val activeDeviceType: DeviceProfileType = DeviceProfileType.SPEAKER,
    val autoSwitchDeviceProfiles: Boolean = true,
    val savedProfiles: Set<DeviceProfileType> = emptySet(),
    val spectrum: SpectrumState = SpectrumState(),
    val engineInitialized: Boolean = false,
    val engineError: String? = null,
    val license: LicenseState = LicenseState(),
    val licenseError: String? = null,
    val showEqSpectrumMeter: Boolean = true,
    val clipGuardEnabled: Boolean = true,
    val clipGuardTrims: Int = 0,
    val abSlotA: DspSnapshot? = null,
    val abSlotB: DspSnapshot? = null,
    val abActive: Char? = null,
    val abMorph: Boolean = true,
    val batterySaverEnabled: Boolean = false,
    val spatial8dEnabled: Boolean = false,
    val spatial8dSpeedHz: Float = 0.18f,
    val floatingControllerEnabled: Boolean = false,
    val analyzerCaptureActive: Boolean = false
)

private data class SpectrumVisibility(
    val eqVisible: Boolean = false,
    val dynamicsVisible: Boolean = false,
    val analyzerVisible: Boolean = false,
    val foreground: Boolean = true,
    val fxVisible: Boolean = false
)

class DspViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = DspAudioEngine.getInstance()
    private val repository = PresetRepository(application)
    private val deviceManager = AudioDeviceProfileManager(application)
    private val analyzer = SpectrumAnalyzer.shared
    private val licenseManager = LicenseManager.getInstance(application)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState
    val spectrumState: StateFlow<SpectrumState> = analyzer.state

    private var applyJob: Job? = null
    private var morphJob: Job? = null
    private var spatialJob: Job? = null
    private var virtualizerBefore8d: Float? = null
    private var clipGuardTrimDb = 0f
    private var lastSpectrumVisibility = SpectrumVisibility()

    init {
        val userPresets = repository.loadUserPresets()
        val allPresets = EqPresets.builtIn + userPresets
        val savedId = repository.lastSelectedPresetId
        val initialPreset = allPresets.firstOrNull { it.id == savedId } ?: EqPresets.setRafa
        val activeType = deviceManager.activeDeviceType
        _uiState.update {
            it.copy(
                presets = allPresets,
                selectedPresetId = if (savedId != null && allPresets.any { p -> p.id == savedId }) {
                    savedId
                } else {
                    EqPresets.SET_RAFA_ID
                },
                eqGains = initialPreset.gains,
                preampDb = initialPreset.preampDb,
                masterVolumeDb = initialPreset.masterVolumeDb ?: it.masterVolumeDb,
                mbc = initialPreset.mbc ?: it.mbc,
                limiter = initialPreset.limiter ?: it.limiter,
                punchyDynamics = initialPreset.punchyDynamics ?: it.punchyDynamics,
                fx = it.fx.copy(
                    bassBoost = initialPreset.bassBoost,
                    virtualizer = initialPreset.virtualizer,
                    balance = initialPreset.balance
                ),
                activeDeviceType = activeType,
                autoSwitchDeviceProfiles = deviceManager.autoSwitchEnabled,
                savedProfiles = DeviceProfileType.entries
                    .filter { deviceManager.hasProfile(it) }
                    .toSet(),
                presetName = initialPreset.name
            )
        }

        viewModelScope.launch {
            engine.state.collect { engineState ->
                _uiState.update {
                    it.copy(
                        masterOn = engineState.isEnabled,
                        output = engineState.output,
                        engineInitialized = engineState.initialized,
                        engineError = engineState.error
                    )
                }
            }
        }
        engine.initialize(application)
        engine.apply(collectSettings(_uiState.value))
        val initialLicense = licenseManager.refresh()
        if (!initialLicense.dspAllowed) engine.setEnabled(false)
        _uiState.update {
            it.copy(
                masterOn = initialLicense.dspAllowed && engine.state.value.isEnabled,
                license = initialLicense
            )
        }

        if (deviceManager.autoSwitchEnabled && deviceManager.hasProfile(activeType)) {
            loadProfileForDevice(activeType, announce = false)
        }

        viewModelScope.launch {
            var lastTrimAt = 0L
            analyzer.state.collect { spec ->
                if (!_uiState.value.clipGuardEnabled || spec.instantPeak < 0.98f) return@collect
                if (clipGuardTrimDb >= 3f) return@collect
                val now = System.currentTimeMillis()
                if (now - lastTrimAt < 3_000L) return@collect
                val current = _uiState.value.masterVolumeDb
                val trimmed = (current - 0.5f).coerceAtLeast(MASTER_MIN_DB)
                if (trimmed >= current) return@collect
                lastTrimAt = now
                clipGuardTrimDb += current - trimmed
                _uiState.update {
                    it.copy(
                        masterVolumeDb = trimmed,
                        clipGuardTrims = it.clipGuardTrims + 1,
                        statusMessage = "Clip Guard: master diturunkan ke ${String.format(java.util.Locale.US, "%+.1f", trimmed)} dB",
                        statusIsError = false
                    )
                }
                scheduleApply()
            }
        }

        viewModelScope.launch {
            engine.externalApplyEvents.collect { refreshFromEngine() }
        }

        viewModelScope.launch {
            PlaybackCaptureService.state.collect { capture ->
                val wasActive = _uiState.value.analyzerCaptureActive
                _uiState.update { it.copy(analyzerCaptureActive = capture.active) }
                capture.error?.let { message ->
                    reportStatus(message, isError = true)
                }
                if (capture.active && !wasActive) {
                    reportStatus("Analyzer capture aktif (visualizer saja, tanpa output suara)", isError = false)
                } else if (!capture.active && wasActive && capture.error == null) {
                    reportStatus("Analyzer capture dihentikan", isError = false)
                }
                resyncSpectrumLifecycle()
            }
        }

        deviceManager.startListening { onAudioDeviceChanged() }
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                checkLicenseExpiry()
            }
        }
    }

    // ---------- Lisensi & trial ----------

    fun refreshLicenseState() {
        _uiState.update { it.copy(license = licenseManager.refresh()) }
    }

    /** Menyelaraskan UiState dengan pengaturan engine setelah aksi notifikasi. */
    fun refreshFromEngine() {
        val s = engine.settingsSnapshot()
        android.util.Log.i("RafaDSP", "refreshFromEngine bass=${s.fx.bassBoost} wide=${s.fx.virtualizer} master=${s.masterVolumeDb}")
        _uiState.update {
            it.copy(
                eqGains = s.eq.gains,
                preampDb = s.eq.preampDb,
                eqBypass = s.eq.bypass,
                masterVolumeDb = s.masterVolumeDb,
                mbc = s.mbc,
                limiter = s.limiter,
                punchyDynamics = s.punchyDynamics,
                fx = s.fx
            )
        }
    }

    fun dismissLicenseError() {
        _uiState.update { it.copy(licenseError = null) }
    }

    fun activateLicense(code: String) {
        when (val result = licenseManager.activate(code)) {
            is LicenseActivationResult.Success -> {
                _uiState.update {
                    it.copy(
                        license = licenseManager.currentState(),
                        licenseError = null,
                        statusMessage = "Lisensi aktif hingga ${result.expiresOn}",
                        statusIsError = false
                    )
                }
                DspForegroundService.updateNotification(getApplication())
            }
            is LicenseActivationResult.Failure -> {
                _uiState.update {
                    it.copy(license = licenseManager.currentState(), licenseError = result.reason)
                }
            }
        }
    }

    private fun checkLicenseExpiry() {
        val previous = _uiState.value.license
        val current = licenseManager.refresh()
        if (previous.dspAllowed && !current.dspAllowed) {
            engine.setEnabled(false)
            resyncSpectrumLifecycle()
            _uiState.update {
                it.copy(
                    license = current,
                    masterOn = false,
                    statusMessage = "Trial habis • DSP dikunci, masukkan kode aktivasi",
                    statusIsError = true
                )
            }
            DspForegroundService.updateNotification(getApplication())
        } else if (previous != current) {
            _uiState.update { it.copy(license = current) }
        }
    }

    // ---------- Master & transport ----------

    fun setMasterEnabled(enabled: Boolean) {
        if (enabled && licenseManager.isExpired()) {
            _uiState.update {
                it.copy(
                    license = licenseManager.currentState(),
                    licenseError = "Trial ${BuildConfig.TRIAL_DAYS} hari habis • masukkan kode aktivasi"
                )
            }
            return
        }
        engine.setEnabled(enabled)
        val engineState = engine.state.value
        val actual = engineState.isEnabled
        _uiState.update {
            it.copy(masterOn = actual, engineError = engineState.error)
        }
        DspForegroundService.updateNotification(getApplication())
        if (enabled && !actual) {
            reportStatus("DSP tidak dapat diaktifkan pada perangkat ini", isError = true)
        } else if (!enabled) {
            reportStatus("DSP dinonaktifkan", isError = false)
        }
    }

    fun toggleMaster() {
        setMasterEnabled(!_uiState.value.masterOn)
    }

    fun selectRack(rack: RackId) {
        _uiState.update { it.copy(selectedRack = rack) }
        if (rack == RackId.PRESETS) {
            engine.refreshOutputInfo()
        }
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun setShowEqSpectrumMeter(show: Boolean) {
        _uiState.update { it.copy(showEqSpectrumMeter = show) }
    }

    fun setClipGuardEnabled(enabled: Boolean) {
        clipGuardTrimDb = 0f
        _uiState.update { it.copy(clipGuardEnabled = enabled) }
    }

    fun setEngineMode(mode: EngineMode) {
        _uiState.update { it.copy(engineMode = mode) }
        scheduleApply(immediate = true)
        reportStatus("Mode engine: ${mode.name}", isError = false)
    }

    /** Terapkan setingan Dynamics anti-clip global (berlaku untuk semua preset). */
    fun resetDynamicsAntiClip() {
        _uiState.update {
            it.copy(
                mbc = MbcSettings(),
                limiter = LimiterSettings(),
                punchyDynamics = it.punchyDynamics.copy(
                    limiter = PunchyDynamicsSettings.defaultLimiter()
                ).sanitized()
            )
        }
        scheduleApply(immediate = true)
        reportStatus("Dynamics anti-clip diterapkan ke semua preset", isError = false)
    }

    fun setBatterySaverEnabled(enabled: Boolean) {
        _uiState.update { it.copy(batterySaverEnabled = enabled) }
        resyncSpectrumLifecycle()
    }

    // ---------- 8D Spatial ----------

    fun setSpatial8dSpeed(speedHz: Float) {
        _uiState.update { it.copy(spatial8dSpeedHz = speedHz.coerceIn(0.05f, 0.5f)) }
    }

    fun setSpatial8dEnabled(enabled: Boolean) {
        val alreadyOn = _uiState.value.spatial8dEnabled
        if (alreadyOn == enabled) return
        spatialJob?.cancel()
        spatialJob = null
        _uiState.update { it.copy(spatial8dEnabled = enabled) }
        if (enabled) {
            virtualizerBefore8d = _uiState.value.fx.virtualizer
            if (_uiState.value.fx.virtualizer < 300f) {
                updateFx { it.copy(virtualizer = 300f) }
            }
            spatialJob = viewModelScope.launch {
                val start = System.currentTimeMillis()
                while (isActive) {
                    val elapsedSec = (System.currentTimeMillis() - start) / 1000f
                    engine.setSpatialPan(spatialLfoPan(elapsedSec, _uiState.value.spatial8dSpeedHz))
                    delay(33L)
                }
            }
        } else {
            virtualizerBefore8d?.let { prev -> updateFx { it.copy(virtualizer = prev) } }
            virtualizerBefore8d = null
            engine.apply(collectSettings(_uiState.value))
        }
    }

    // ---------- A/B Compare & Morph ----------

    private fun currentSnapshot(): DspSnapshot = _uiState.value.let { s ->
        DspSnapshot(
            eqGains = s.eqGains,
            preampDb = s.preampDb,
            masterVolumeDb = s.masterVolumeDb,
            eqBypass = s.eqBypass,
            mbc = s.mbc,
            limiter = s.limiter,
            punchyDynamics = s.punchyDynamics,
            fx = s.fx
        )
    }

    fun storeAbSlot(slot: Char) {
        val snapshot = currentSnapshot()
        _uiState.update {
            if (slot == 'A') it.copy(abSlotA = snapshot) else it.copy(abSlotB = snapshot)
        }
        reportStatus("A/B: slot $slot disimpan", isError = false)
    }

    fun setAbMorph(enabled: Boolean) {
        _uiState.update { it.copy(abMorph = enabled) }
    }

    fun recallAbSlot(slot: Char) {
        val target = if (slot == 'A') _uiState.value.abSlotA else _uiState.value.abSlotB
        if (target == null) {
            reportStatus("A/B: slot $slot belum disimpan", isError = true)
            return
        }
        morphJob?.cancel()
        _uiState.update { it.copy(abActive = slot) }
        if (!_uiState.value.abMorph) {
            applySnapshot(target)
            reportStatus("A/B: slot $slot diterapkan instan", isError = false)
            return
        }
        val from = currentSnapshot()
        morphJob = viewModelScope.launch {
            val steps = 18
            for (step in 1..steps) {
                applySnapshot(from.lerpTo(target, step.toFloat() / steps))
                delay(16L)
            }
            reportStatus("A/B: morph ke slot $slot selesai", isError = false)
        }
    }

    private fun applySnapshot(snapshot: DspSnapshot) {
        _uiState.update {
            it.copy(
                eqGains = snapshot.eqGains,
                preampDb = snapshot.preampDb,
                masterVolumeDb = snapshot.masterVolumeDb,
                eqBypass = snapshot.eqBypass,
                mbc = snapshot.mbc,
                limiter = snapshot.limiter,
                punchyDynamics = snapshot.punchyDynamics,
                fx = snapshot.fx
            )
        }
        scheduleApply(immediate = true)
    }

    fun syncSpectrumLifecycle(
        eqVisible: Boolean,
        analyzerVisible: Boolean,
        foreground: Boolean = true,
        dynamicsVisible: Boolean = false,
        fxVisible: Boolean = false
    ) {
        lastSpectrumVisibility = SpectrumVisibility(
            eqVisible = eqVisible,
            dynamicsVisible = dynamicsVisible,
            analyzerVisible = analyzerVisible,
            foreground = foreground,
            fxVisible = fxVisible
        )
        val permissionGranted = hasRecordAudioPermission()
        val state = _uiState.value
        val spectrumRequested = analyzerVisible || dynamicsVisible || fxVisible ||
            (eqVisible && state.showEqSpectrumMeter && !state.batterySaverEnabled)
        val shouldRun = foreground && permissionGranted && licenseManager.refresh().dspAllowed && spectrumRequested
        val captureActive = PlaybackCaptureService.state.value.active

        if (shouldRun) {
            if (captureActive) {
                // Jangan jalankan Visualizer bersamaan dengan feed PCM capture.
                stopSpectrum()
            } else {
                startSpectrum()
            }
        } else {
            stopSpectrum()
        }
    }

    private fun resyncSpectrumLifecycle() {
        val visibility = lastSpectrumVisibility
        syncSpectrumLifecycle(
            eqVisible = visibility.eqVisible,
            dynamicsVisible = visibility.dynamicsVisible,
            analyzerVisible = visibility.analyzerVisible,
            foreground = visibility.foreground,
            fxVisible = visibility.fxVisible
        )
    }

    // ---------- Rack 1: EQ & Pre-Amp ----------

    fun setBandGain(index: Int, gain: Float) {
        if (index !in 0 until Frequencies.BAND_COUNT) return
        val clamped = if (gain.isFinite()) gain.coerceIn(EQ_MIN_DB, EQ_MAX_DB) else 0f
        _uiState.update { state ->
            val updated = state.eqGains.toMutableList()
            updated[index] = clamped
            state.copy(eqGains = updated)
        }
        scheduleApply()
    }

    fun resetBand(index: Int) {
        setBandGain(index, 0f)
    }

    fun paintCurve(fromIndex: Int, fromGain: Float, toIndex: Int, toGain: Float) {
        val start = fromIndex.coerceIn(0, Frequencies.BAND_COUNT - 1)
        val end = toIndex.coerceIn(0, Frequencies.BAND_COUNT - 1)
        val low = minOf(start, end)
        val high = maxOf(start, end)
        _uiState.update { state ->
            val updated = state.eqGains.toMutableList()
            for (index in low..high) {
                val t = if (high == low) 1f else (index - start).toFloat() / (end - start).toFloat()
                val value = fromGain + (toGain - fromGain) * t
                updated[index] = value.coerceIn(EQ_MIN_DB, EQ_MAX_DB)
            }
            state.copy(eqGains = updated)
        }
        scheduleApply()
    }

    fun setPreampDb(value: Float) {
        val clamped = value.takeIf { it.isFinite() }?.coerceIn(PREAMP_MIN_DB, PREAMP_MAX_DB) ?: 0f
        _uiState.update { it.copy(preampDb = clamped) }
        scheduleApply()
    }

    fun setEqBypass(bypass: Boolean) {
        _uiState.update { it.copy(eqBypass = bypass) }
        scheduleApply(immediate = true)
    }

    fun setCurveMode(mode: CurveMode) {
        _uiState.update { it.copy(curveMode = mode) }
    }

    fun resetFlat() {
        _uiState.update {
            it.copy(
                eqGains = EqPresets.flatGains(),
                preampDb = 0f,
                eqBypass = false,
                selectedPresetId = "",
                statusMessage = "EQ direset ke Flat (0.0 dB)",
                statusIsError = false
            )
        }
        repository.lastSelectedPresetId = ""
        scheduleApply()
    }

    // ---------- Rack 2: Dynamics ----------

    fun updateMbc(transform: (MbcSettings) -> MbcSettings) {
        _uiState.update { it.copy(mbc = transform(it.mbc).sanitized()) }
        scheduleApply()
    }

    fun updateLimiter(transform: (LimiterSettings) -> LimiterSettings) {
        _uiState.update { it.copy(limiter = transform(it.limiter).sanitized()) }
        scheduleApply()
    }

    fun updatePunchyDynamics(transform: (PunchyDynamicsSettings) -> PunchyDynamicsSettings) {
        _uiState.update { it.copy(punchyDynamics = transform(it.punchyDynamics).sanitized()) }
        scheduleApply()
    }

    fun togglePunchyDynamics() {
        val next = !_uiState.value.punchyDynamics.enabled
        _uiState.update {
            it.copy(
                punchyDynamics = it.punchyDynamics.copy(enabled = next).sanitized(),
                statusMessage = if (next) "Punchy Dynamics aktif" else "Punchy Dynamics nonaktif",
                statusIsError = false
            )
        }
        scheduleApply(immediate = true)
    }

    // ---------- Rack 3: FX ----------

    fun updateFx(transform: (FxSettings) -> FxSettings) {
        _uiState.update { it.copy(fx = transform(it.fx).sanitized()) }
        scheduleApply()
    }

    fun setFxBypass(bypass: Boolean) {
        updateFx { it.copy(bypass = bypass) }
        scheduleApply(immediate = true)
    }

    // ---------- Rack 4: Presets, JSON, Device Profiles ----------

    fun setPresetName(value: String) {
        _uiState.update { it.copy(presetName = value.take(40)) }
    }

    fun applyPreset(preset: EqPreset) {
        val safe = preset.sanitized()
        _uiState.update { state ->
            state.copy(
                eqGains = safe.gains,
                preampDb = safe.preampDb,
                masterVolumeDb = safe.masterVolumeDb ?: state.masterVolumeDb,
                mbc = safe.mbc ?: state.mbc,
                limiter = safe.limiter ?: state.limiter,
                punchyDynamics = safe.punchyDynamics ?: state.punchyDynamics,
                fx = state.fx.copy(
                    bassBoost = safe.bassBoost,
                    virtualizer = safe.virtualizer,
                    balance = safe.balance
                ),
                selectedPresetId = safe.id,
                presetName = safe.name,
                eqBypass = false,
                statusMessage = "Preset ${safe.name} diterapkan",
                statusIsError = false
            )
        }
        repository.lastSelectedPresetId = safe.id
        scheduleApply()
    }

    fun saveCurrentPreset() {
        val state = _uiState.value
        val name = state.presetName.trim()
        if (name.isEmpty()) {
            reportStatus("Nama preset tidak boleh kosong", isError = true)
            return
        }
        val preset = EqPreset(
            id = PresetRepository.presetIdForName(name),
            name = name,
            gains = state.eqGains,
            preampDb = state.preampDb,
            bassBoost = state.fx.bassBoost,
            virtualizer = state.fx.virtualizer,
            balance = state.fx.balance,
            masterVolumeDb = state.masterVolumeDb,
            mbc = state.mbc,
            limiter = state.limiter,
            punchyDynamics = state.punchyDynamics,
            builtIn = false
        ).sanitized()
        val updatedUser = repository.saveUserPreset(preset)
        val all = EqPresets.builtIn + updatedUser
        _uiState.update {
            it.copy(
                presets = all,
                selectedPresetId = preset.id,
                statusMessage = "Preset ${preset.name} disimpan",
                statusIsError = false
            )
        }
        repository.lastSelectedPresetId = preset.id
    }

    fun deleteSelectedPreset() {
        val state = _uiState.value
        val selected = state.presets.firstOrNull { it.id == state.selectedPresetId }
        if (selected == null || selected.builtIn) {
            reportStatus("Preset bawaan tidak dapat dihapus", isError = true)
            return
        }
        val updatedUser = repository.deleteUserPreset(selected.id)
        val all = EqPresets.builtIn + updatedUser
        _uiState.update {
            it.copy(
                presets = all,
                selectedPresetId = EqPresets.SET_RAFA_ID,
                statusMessage = "Preset ${selected.name} dihapus",
                statusIsError = false
            )
        }
        repository.lastSelectedPresetId = EqPresets.SET_RAFA_ID
    }

    fun exportConfigJson(): String {
        val state = _uiState.value
        val selectedName = state.presets.firstOrNull { it.id == state.selectedPresetId }?.name
        val name = state.presetName.trim().ifEmpty { selectedName ?: "RafaDSP Config" }
        return ConfigJson.encode(name, collectSettings(state))
    }

    fun importConfigJson(raw: String): Boolean {
        val config = ConfigJson.decode(raw) ?: return false
        val settings = config.settings
        val preset = EqPreset(
            id = PresetRepository.presetIdForName(config.name),
            name = config.name,
            gains = settings.eq.gains,
            preampDb = settings.eq.preampDb,
            bassBoost = settings.fx.bassBoost,
            virtualizer = settings.fx.virtualizer,
            balance = settings.fx.balance,
            masterVolumeDb = settings.masterVolumeDb,
            mbc = settings.mbc,
            limiter = settings.limiter,
            punchyDynamics = settings.punchyDynamics,
            builtIn = false
        ).sanitized()
        val updatedUser = repository.saveUserPreset(preset)
        val all = EqPresets.builtIn + updatedUser
        _uiState.update {
            it.copy(
                eqGains = settings.eq.gains,
                preampDb = settings.eq.preampDb,
                masterVolumeDb = settings.masterVolumeDb,
                eqBypass = settings.eq.bypass,
                mbc = settings.mbc,
                limiter = settings.limiter,
                punchyDynamics = settings.punchyDynamics,
                fx = settings.fx,
                presets = all,
                selectedPresetId = preset.id,
                presetName = preset.name,
                statusMessage = "Konfigurasi JSON diimpor",
                statusIsError = false
            )
        }
        repository.lastSelectedPresetId = preset.id
        scheduleApply(immediate = true)
        return true
    }

    fun toggleFloatingController(context: Context) {
        val newState = !_uiState.value.floatingControllerEnabled
        if (newState) {
            context.startService(Intent(context, FloatingOverlayService::class.java))
        } else {
            context.stopService(Intent(context, FloatingOverlayService::class.java))
        }
        _uiState.update { it.copy(floatingControllerEnabled = newState) }
    }

    fun reportStatus(message: String, isError: Boolean) {
        _uiState.update { it.copy(statusMessage = message, statusIsError = isError) }
    }

    fun saveCurrentToActiveDevice() {
        val state = _uiState.value
        val profile = DeviceProfile(
            type = state.activeDeviceType,
            gains = state.eqGains,
            preampDb = state.preampDb,
            bassBoost = state.fx.bassBoost,
            virtualizer = state.fx.virtualizer,
            balance = state.fx.balance,
            masterVolumeDb = state.masterVolumeDb
        )
        deviceManager.saveProfile(profile)
        _uiState.update {
            it.copy(savedProfiles = it.savedProfiles + state.activeDeviceType)
        }
        reportStatus("Profil ${state.activeDeviceType.label} disimpan", isError = false)
    }

    fun loadProfileForDevice(type: DeviceProfileType, announce: Boolean = true) {
        if (!deviceManager.hasProfile(type)) {
            if (announce) reportStatus("Belum ada profil untuk ${type.label}", isError = true)
            return
        }
        val profile = deviceManager.loadProfile(type)
        _uiState.update {
            it.copy(
                eqGains = profile.gains,
                preampDb = profile.preampDb,
                masterVolumeDb = profile.masterVolumeDb,
                fx = it.fx.copy(
                    bassBoost = profile.bassBoost,
                    virtualizer = profile.virtualizer,
                    balance = profile.balance
                ),
                selectedPresetId = "",
                statusMessage = if (announce) "Profil ${type.label} dimuat" else it.statusMessage,
                statusIsError = if (announce) false else it.statusIsError
            )
        }
        scheduleApply()
    }

    fun setAutoSwitchProfiles(enabled: Boolean) {
        deviceManager.autoSwitchEnabled = enabled
        _uiState.update { it.copy(autoSwitchDeviceProfiles = enabled) }
        if (enabled) {
            loadProfileForDevice(deviceManager.activeDeviceType, announce = false)
        }
        reportStatus(
            if (enabled) "Profil otomatis per perangkat aktif" else "Profil otomatis dimatikan",
            isError = false
        )
    }

    private fun onAudioDeviceChanged() {
        val newType = deviceManager.activeDeviceType
        val previousType = _uiState.value.activeDeviceType
        engine.refreshOutputInfo()
        _uiState.update {
            it.copy(
                activeDeviceType = newType,
                output = engine.state.value.output
            )
        }
        if (newType != previousType) {
            if (deviceManager.autoSwitchEnabled) {
                if (deviceManager.hasProfile(newType)) {
                    loadProfileForDevice(newType, announce = true)
                } else {
                    reportStatus("Perangkat output: ${newType.label}", isError = false)
                }
            } else {
                reportStatus("Perangkat output berubah: ${newType.label}", isError = false)
            }
        }
    }

    // ---------- Rack 5: Spectrum ----------

    fun startSpectrum() {
        analyzer.start(getApplication())
    }

    fun stopSpectrum() {
        analyzer.stop()
    }

    // ---------- Internal ----------

    fun setMasterVolumeDb(value: Float) {
        clipGuardTrimDb = 0f
        val clamped = value.takeIf { it.isFinite() }?.coerceIn(MASTER_MIN_DB, MASTER_MAX_DB) ?: 0f
        _uiState.update { it.copy(masterVolumeDb = clamped) }
        scheduleApply()
    }

    private fun collectSettings(state: UiState): DspSettings = DspSettings(
        eq = EqSettings(
            gains = state.eqGains,
            preampDb = state.preampDb,
            bypass = state.eqBypass
        ),
        mbc = state.mbc,
        limiter = state.limiter,
        fx = state.fx,
        masterVolumeDb = state.masterVolumeDb,
        punchyDynamics = state.punchyDynamics,
        engineMode = state.engineMode
    ).sanitized()

    private fun scheduleApply(immediate: Boolean = false) {
        applyJob?.cancel()
        val settings = collectSettings(_uiState.value)
        if (immediate) {
            engine.apply(settings)
        } else {
            applyJob = viewModelScope.launch {
                delay(APPLY_DEBOUNCE_MS)
                engine.apply(settings)
            }
        }
    }

    override fun onCleared() {
        applyJob?.cancel()
        morphJob?.cancel()
        spatialJob?.cancel()
        deviceManager.stopListening()
        analyzer.stop()
        super.onCleared()
    }

    private companion object {
        const val APPLY_DEBOUNCE_MS = 16L
    }
}
