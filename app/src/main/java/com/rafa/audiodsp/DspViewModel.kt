package com.rafa.audiodsp

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val eqBypass: Boolean = false,
    val mbc: MbcSettings = MbcSettings(),
    val limiter: LimiterSettings = LimiterSettings(),
    val fx: FxSettings = FxSettings(),
    val presets: List<EqPreset> = EqPresets.builtIn,
    val selectedPresetId: String = EqPresets.FLAT_ID,
    val presetName: String = "",
    val statusMessage: String? = null,
    val statusIsError: Boolean = false,
    val output: OutputInfo = OutputInfo(),
    val activeDeviceType: DeviceProfileType = DeviceProfileType.SPEAKER,
    val autoSwitchDeviceProfiles: Boolean = true,
    val savedProfiles: Set<DeviceProfileType> = emptySet(),
    val spectrum: SpectrumState = SpectrumState(),
    val engineInitialized: Boolean = false,
    val engineError: String? = null
)

class DspViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = DspAudioEngine.getInstance()
    private val repository = PresetRepository(application)
    private val deviceManager = AudioDeviceProfileManager(application)
    private val analyzer = SpectrumAnalyzer()

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    private var applyJob: Job? = null

    init {
        val userPresets = repository.loadUserPresets()
        val allPresets = EqPresets.builtIn + userPresets
        val savedId = repository.lastSelectedPresetId
        val initialPreset = allPresets.firstOrNull { it.id == savedId } ?: EqPresets.flat
        val activeType = deviceManager.activeDeviceType
        _uiState.update {
            it.copy(
                presets = allPresets,
                selectedPresetId = if (savedId != null && allPresets.any { p -> p.id == savedId }) {
                    savedId
                } else {
                    EqPresets.FLAT_ID
                },
                eqGains = initialPreset.gains,
                preampDb = initialPreset.preampDb,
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
                        output = engineState.output,
                        engineInitialized = engineState.initialized,
                        engineError = engineState.error
                    )
                }
            }
        }
        viewModelScope.launch {
            analyzer.state.collect { spectrum ->
                _uiState.update { it.copy(spectrum = spectrum) }
            }
        }

        engine.initialize(application)
        engine.apply(collectSettings(_uiState.value))
        _uiState.update {
            it.copy(masterOn = engine.state.value.isEnabled)
        }

        if (deviceManager.autoSwitchEnabled && deviceManager.hasProfile(activeType)) {
            loadProfileForDevice(activeType, announce = false)
        }

        deviceManager.startListening { onAudioDeviceChanged() }
    }

    // ---------- Master & transport ----------

    fun setMasterEnabled(enabled: Boolean) {
        engine.setEnabled(enabled)
        val engineState = engine.state.value
        val actual = engineState.isEnabled
        _uiState.update {
            it.copy(masterOn = actual, engineError = engineState.error)
        }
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
        if (rack == RackId.ANALYZER) {
            startSpectrum()
        } else {
            analyzer.stop()
        }
        if (rack == RackId.PRESETS) {
            engine.refreshOutputInfo()
        }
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
                selectedPresetId = EqPresets.FLAT_ID,
                statusMessage = "EQ direset ke Flat (0.0 dB)",
                statusIsError = false
            )
        }
        repository.lastSelectedPresetId = EqPresets.FLAT_ID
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
        _uiState.update {
            it.copy(
                eqGains = safe.gains,
                preampDb = safe.preampDb,
                fx = it.fx.copy(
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
                selectedPresetId = EqPresets.FLAT_ID,
                statusMessage = "Preset ${selected.name} dihapus",
                statusIsError = false
            )
        }
        if (state.selectedPresetId == selected.id) {
            repository.lastSelectedPresetId = EqPresets.FLAT_ID
        }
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
            builtIn = false
        ).sanitized()
        val updatedUser = repository.saveUserPreset(preset)
        val all = EqPresets.builtIn + updatedUser
        _uiState.update {
            it.copy(
                eqGains = settings.eq.gains,
                preampDb = settings.eq.preampDb,
                eqBypass = settings.eq.bypass,
                mbc = settings.mbc,
                limiter = settings.limiter,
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
            balance = state.fx.balance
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

    private fun collectSettings(state: UiState): DspSettings = DspSettings(
        eq = EqSettings(
            gains = state.eqGains,
            preampDb = state.preampDb,
            bypass = state.eqBypass
        ),
        mbc = state.mbc,
        limiter = state.limiter,
        fx = state.fx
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
        deviceManager.stopListening()
        analyzer.stop()
        super.onCleared()
    }

    private companion object {
        const val APPLY_DEBOUNCE_MS = 16L
    }
}
