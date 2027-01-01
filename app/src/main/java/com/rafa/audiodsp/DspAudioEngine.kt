package com.rafa.audiodsp

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Virtualizer
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

/**
 * Engine DSP global berbasis DynamicsProcessing (Audio Session 0).
 *
 * Satu instance saja untuk seluruh aplikasi (singleton) agar tidak terjadi
 * duplikasi effect chain / audio doubling. Semua konfigurasi DSP diterapkan
 * dari [DspSettings] melalui [apply].
 */
class DspAudioEngine private constructor() {

    private var appContext: Context? = null
    private var deviceProfiles: AudioDeviceProfileManager? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var currentSettings = DspSettings()
    private var sessionId = 0
    private var eqBandsAvailable = 0
    private var mbcAvailable = false
    private var limiterAvailable = false
    private var bassBoostAvailable = false
    private var virtualizerAvailable = false

    private val _state = MutableStateFlow(EngineState())
    val state: StateFlow<EngineState> = _state
    private val _externalApplyEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val externalApplyEvents: SharedFlow<Unit> = _externalApplyEvents

    /** Dipanggil layanan saat preset diterapkan dari notifikasi agar UiState tersinkron. */
    fun notifyExternalApply() {
        _externalApplyEvents.tryEmit(Unit)
    }

    /**
     * Inisialisasi global output DSP pada audio session 0.
     * Aman dipanggil berulang kali; instance yang sudah ada akan dipakai ulang.
     */
    @Synchronized
    fun initialize(context: Context, requestedSessionId: Int = 0) {
        appContext = context.applicationContext
        deviceProfiles = AudioDeviceProfileManager(context)
        sessionId = requestedSessionId

        if (dynamicsProcessing != null) {
            refreshOutputInfo()
            return
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _state.value = EngineState(
                isEnabled = false,
                initialized = false,
                error = "DynamicsProcessing membutuhkan Android 9 (API 28) ke atas",
                output = buildOutputInfo()
            )
            return
        }

        // Coba 30 band penuh terlebih dahulu, lalu turun bertahap ke jumlah
        // band yang didukung hardware perangkat tanpa membuat aplikasi crash.
        val attempts = listOf(
            BandAttempt(preEq = 30, mbc = 5),
            BandAttempt(preEq = 20, mbc = 5),
            BandAttempt(preEq = 12, mbc = 5),
            BandAttempt(preEq = 10, mbc = 5),
            BandAttempt(preEq = 8, mbc = 5),
            BandAttempt(preEq = 6, mbc = 5),
            BandAttempt(preEq = 5, mbc = 5),
            BandAttempt(preEq = 5, mbc = 1),
            BandAttempt(preEq = 4, mbc = 1),
            BandAttempt(preEq = 2, mbc = 1),
            BandAttempt(preEq = 1, mbc = 1),
            BandAttempt(preEq = 30, mbc = 0),
            BandAttempt(preEq = 10, mbc = 0),
            BandAttempt(preEq = 5, mbc = 0)
        )

        var created: DynamicsProcessing? = null
        var lastError: String? = null
        for (attempt in attempts) {
            try {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    CHANNEL_COUNT,
                    true,
                    attempt.preEq,
                    attempt.mbc > 0,
                    attempt.mbc.coerceAtLeast(1),
                    false,
                    1,
                    true
                ).build()
                val dp = DynamicsProcessing(0, sessionId, config)
                try {
                    dp.enabled = false
                } catch (e: RuntimeException) {
                    lastError = e.message
                    dp.release()
                    continue
                }
                created = dp
                break
            } catch (e: RuntimeException) {
                lastError = e.message
            }
        }

        if (created == null) {
            dynamicsProcessing = null
            _state.value = EngineState(
                isEnabled = false,
                initialized = false,
                error = lastError ?: "DynamicsProcessing tidak tersedia pada perangkat ini",
                output = buildOutputInfo()
            )
            return
        }

        dynamicsProcessing = created
        initializeAuxEffects(sessionId)

        val eq = runCatching { created.getPreEqByChannelIndex(0) }.getOrNull()
        eqBandsAvailable = eq?.bandCount ?: 0
        mbcAvailable = runCatching {
            val mbc = created.getMbcByChannelIndex(0)
            mbc != null && mbc.isInUse && mbc.bandCount > 0
        }.getOrDefault(false)
        limiterAvailable = runCatching {
            val limiter = created.getLimiterByChannelIndex(0)
            limiter != null && limiter.isInUse
        }.getOrDefault(false)

        _state.value = _state.value.copy(error = null)
        applyInternal(currentSettings)
        _state.value = _state.value.copy(
            initialized = true,
            output = buildOutputInfo()
        )
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        val dp = dynamicsProcessing
        if (dp == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _state.value = _state.value.copy(isEnabled = false)
            return
        }
        val applied = try {
            if (enabled) {
                applyInternal(currentSettings)
            }
            dp.enabled = enabled
            updateAuxEnabled(enabled, currentSettings)
            true
        } catch (_: RuntimeException) {
            false
        }
        _state.value = _state.value.copy(
            isEnabled = applied && enabled,
            error = if (applied) _state.value.error else "Gagal mengubah status DSP"
        )
    }

    @Synchronized
    fun apply(settings: DspSettings) {
        currentSettings = settings.sanitized()
        if (dynamicsProcessing == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        applyInternal(currentSettings)
        updateAuxEnabled(_state.value.isEnabled, currentSettings)
    }

    fun applyPreset(gains: List<Float>) {
        apply(currentSettings.copy(eq = currentSettings.eq.copy(gains = gains)))
    }

    /** Modulasi cepat input gain L/R untuk efek rotasi 8D tanpa menulis ulang seluruh band. */
    @Synchronized
    fun setSpatialPan(pan: Float) {
        val dp = dynamicsProcessing ?: return
        val s = currentSettings
        val balance = pan.coerceIn(-100f, 100f) / 100f
        val leftTrim = if (balance > 0f) -SPATIAL_MAX_DB * balance else 0f
        val rightTrim = if (balance < 0f) SPATIAL_MAX_DB * balance else 0f
        val preampBase = if (s.eq.bypass) 0f else s.eq.preampDb
        val leftInput = (preampBase + leftTrim).coerceIn(ENGINE_MIN_GAIN_DB, ENGINE_MAX_GAIN_DB)
        val rightInput = (preampBase + rightTrim).coerceIn(ENGINE_MIN_GAIN_DB, ENGINE_MAX_GAIN_DB)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dp.setInputGainbyChannel(0, leftInput) }
            runCatching { dp.setInputGainbyChannel(1, rightInput) }
        }
    }

    /** Snapshot pengaturan aktif untuk sinkronisasi UI setelah perubahan dari notifikasi. */
    @Synchronized
    fun settingsSnapshot(): DspSettings = currentSettings

    /** Memperbarui informasi format output & perangkat aktif. */
    @Synchronized
    fun refreshOutputInfo() {
        _state.value = _state.value.copy(output = buildOutputInfo())
    }

    @Synchronized
    fun release() {
        try {
            dynamicsProcessing?.enabled = false
        } catch (_: RuntimeException) {
        }
        runCatching { dynamicsProcessing?.release() }
        runCatching { bassBoost?.enabled = false }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.enabled = false }
        runCatching { virtualizer?.release() }

        dynamicsProcessing = null
        bassBoost = null
        virtualizer = null
        eqBandsAvailable = 0
        mbcAvailable = false
        limiterAvailable = false
        bassBoostAvailable = false
        virtualizerAvailable = false
        _state.value = EngineState(
            isEnabled = false,
            initialized = false,
            output = buildOutputInfo()
        )
    }

    private fun initializeAuxEffects(session: Int) {
        bassBoost = try {
            BassBoost(0, session).also {
                it.enabled = false
                bassBoostAvailable = it.strengthSupported
            }
        } catch (_: RuntimeException) {
            bassBoostAvailable = false
            null
        }
        virtualizer = try {
            Virtualizer(0, session).also {
                it.enabled = false
                virtualizerAvailable = it.strengthSupported
            }
        } catch (_: RuntimeException) {
            virtualizerAvailable = false
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyInternal(settings: DspSettings) {
        val dp = dynamicsProcessing ?: return
        var hadError = false

        // Studio chain: input staging (preamp/balance) → EQ 30-band → MBC → limiter → master output.
        // Master Output adalah fader terpisah yang benar-benar mengontrol output (post-gain limiter).
        val balance = if (settings.fx.bypass) 0f else settings.fx.balance / 100f
        val leftTrim = if (balance > 0f) -BALANCE_MAX_DB * balance else 0f
        val rightTrim = if (balance < 0f) BALANCE_MAX_DB * balance else 0f
        val preampBase = if (settings.eq.bypass) 0f else settings.eq.preampDb
        val leftInput = (preampBase + leftTrim).coerceIn(ENGINE_MIN_GAIN_DB, ENGINE_MAX_GAIN_DB)
        val rightInput = (preampBase + rightTrim).coerceIn(ENGINE_MIN_GAIN_DB, ENGINE_MAX_GAIN_DB)
        val masterVolumeDb = settings.masterVolumeDb.coerceIn(MASTER_MIN_DB, MASTER_MAX_DB)

        val gains = EqSettings.normalizeGains(settings.eq.gains)
        runCatching {
            NativePeakingIir.updateGains(gains.toFloatArray(), 48000f)
        }
        for (channel in 0 until CHANNEL_COUNT) {
            val channelInput = if (channel == 0) leftInput else rightInput
            try {
                dp.setInputGainbyChannel(channel, channelInput)
            } catch (_: RuntimeException) {
                hadError = true
            }

            try {
                val eq = dp.getPreEqByChannelIndex(channel)
                if (eq != null) {
                    // Jika mode IIR Internal aktif, jangan pakai EQ hardware
                    // untuk menghindari EQ ganda pada audio yang sama.
                    val eqEnabled = settings.engineMode == EngineMode.SYSTEM_GLOBAL && !settings.eq.bypass
                    eq.isEnabled = eqEnabled
                    val hardwareBands = eq.bandCount
                    if (hardwareBands > 0) {
                        val mapped = mapCurveToHardware(gains, hardwareBands)
                        for (index in 0 until hardwareBands) {
                            val band = eq.getBand(index) ?: continue
                            val (frequency, gain) = mapped.getOrElse(index) {
                                Frequencies.frequency(Frequencies.BAND_COUNT - 1) to 0f
                            }
                            band.cutoffFrequency = frequency
                            band.gain = gain.coerceIn(EQ_MIN_DB, EQ_MAX_DB)
                            band.isEnabled = true
                            eq.setBand(index, band)
                        }
                        dp.setPreEqByChannelIndex(channel, eq)
                    }
                }
            } catch (_: RuntimeException) {
                hadError = true
            }

            val punchy = settings.punchyDynamics.sanitized()
            val mbcBand0 = if (punchy.enabled) punchy.band0 else settings.mbc.band0
            val mbcMidHigh = if (punchy.enabled) punchy.midHigh else settings.mbc.midHigh
            val mbcEnabled = if (punchy.enabled) true else settings.mbc.enabled
            val limiterActive = if (punchy.enabled) punchy.limiter else settings.limiter

            try {
                val mbc = dp.getMbcByChannelIndex(channel)
                if (mbc != null && mbc.isInUse) {
                    mbc.isEnabled = mbcEnabled
                    val bands = mbc.bandCount
                    if (bands > 0) {
                        for (index in 0 until bands) {
                            val band = mbc.getBand(index) ?: continue
                            val freq = mbcFrequency(index, bands)
                            val bandSettings = if (index == 0) mbcBand0 else mbcMidHigh
                            band.cutoffFrequency = freq
                            if (bandSettings != null) {
                                band.attackTime = bandSettings.attackMs
                                band.releaseTime = bandSettings.releaseMs
                                band.ratio = bandSettings.ratio
                                band.threshold = bandSettings.thresholdDb
                                band.kneeWidth = bandSettings.kneeDb
                                band.preGain = bandSettings.preGainDb
                            } else {
                                band.attackTime = settings.mbc.attackMs
                                band.releaseTime = settings.mbc.releaseMs
                                band.ratio = settings.mbc.ratio
                                band.threshold = settings.mbc.thresholdDb
                                band.kneeWidth = settings.mbc.kneeDb
                                band.preGain = settings.mbc.preGainDb
                            }
                            band.isEnabled = true
                            mbc.setBand(index, band)
                        }
                        dp.setMbcByChannelIndex(channel, mbc)
                    }
                }
            } catch (_: RuntimeException) {
                hadError = true
            }

            try {
                val limiter = dp.getLimiterByChannelIndex(channel)
                if (limiter != null && limiter.isInUse) {
                    limiter.isEnabled = true
                    limiter.attackTime = limiterActive.attackMs
                    limiter.releaseTime = limiterActive.releaseMs
                    limiter.ratio = if (limiterActive.enabled) limiterActive.ratio else 1f
                    // Saat limiter dimatikan user, naikkan threshold agar tidak menekan sinyal,
                    // tapi postGain tetap dipakai sebagai Master Output nyata.
                    limiter.threshold = if (limiterActive.enabled) {
                        limiterActive.thresholdDb
                    } else {
                        LIMITER_BYPASS_THRESHOLD_DB
                    }
                    limiter.postGain = masterVolumeDb
                    dp.setLimiterByChannelIndex(channel, limiter)
                } else {
                    // Tidak ada limiter hardware: jangan mengubah output secara diam-diam.
                    if (kotlin.math.abs(masterVolumeDb) > 0.01f) {
                        hadError = true
                    }
                }
            } catch (_: RuntimeException) {
                hadError = true
            }
        }

        val state = _state.value
        val warning = if (hadError) "Sebagian parameter DSP tidak didukung perangkat" else null
        _state.value = state.copy(error = warning ?: if (state.error == "Sebagian parameter DSP tidak didukung perangkat") null else state.error)
    }

    private fun updateAuxEnabled(masterEnabled: Boolean, settings: DspSettings) {
        val fxActive = masterEnabled && !settings.fx.bypass
        try {
            bassBoost?.let { effect ->
                if (effect.strengthSupported) {
                    effect.setStrength(
                        if (fxActive) settings.fx.bassBoost.roundToInt().coerceIn(0, 1000).toShort() else 0
                    )
                }
                effect.enabled = fxActive && settings.fx.bassBoost > 0f
            }
        } catch (_: RuntimeException) {
        }
        try {
            virtualizer?.let { effect ->
                if (effect.strengthSupported) {
                    effect.setStrength(
                        if (fxActive) settings.fx.virtualizer.roundToInt().coerceIn(0, 1000).toShort() else 0
                    )
                }
                effect.enabled = fxActive && settings.fx.virtualizer > 0f
            }
        } catch (_: RuntimeException) {
        }
    }

    /**
     * Memetakan kurva 30 band ke jumlah band EQ hardware.
     * Jika hardware hanya mendukung N < 30 band, dipilih N frekuensi ISO
     * yang tersebar merata dengan rata-rata tertimbang tetangga (±1 band)
     * agar respons EQ tidak melompat tajam antar band.
     */
    private fun mapCurveToHardware(gains: List<Float>, hardwareBands: Int): List<Pair<Float, Float>> {
        val count = minOf(hardwareBands, Frequencies.BAND_COUNT)
        if (count >= Frequencies.BAND_COUNT) {
            return List(Frequencies.BAND_COUNT) { index ->
                Frequencies.iso30[index] to gains.getOrElse(index) { 0f }.coerceIn(EQ_MIN_DB, EQ_MAX_DB)
            }
        }
        val last = Frequencies.BAND_COUNT - 1
        return List(count) { band ->
            val sourceIndex = if (count == 1) {
                Frequencies.BAND_COUNT / 2
            } else {
                (band * last.toFloat() / (count - 1)).roundToInt().coerceIn(0, last)
            }
            // Kernel [0.25, 0.5, 0.25] melembutkan puncak/lembah saat downsampling (< 30 band).
            var weightedGain = 0f
            var weightSum = 0f
            for (offset in -1..1) {
                val i = (sourceIndex + offset).coerceIn(0, last)
                val weight = if (offset == 0) 2f else 1f
                weightedGain += gains.getOrElse(i) { 0f } * weight
                weightSum += weight
            }
            Frequencies.iso30[sourceIndex] to (weightedGain / weightSum.coerceAtLeast(1f))
                .coerceIn(EQ_MIN_DB, EQ_MAX_DB)
        }
    }

    private fun mbcFrequency(index: Int, bandCount: Int): Float {
        val frequencies = listOf(80f, 250f, 600f, 1500f, 4000f, 20000f)
        if (bandCount >= frequencies.size) {
            return frequencies.getOrElse(index) { frequencies.last() }
        }
        val pos = if (bandCount <= 1) 0f else index.toFloat() / (bandCount - 1)
        val source = (pos * (frequencies.size - 1)).roundToInt().coerceIn(0, frequencies.size - 1)
        return frequencies[source]
    }

    private fun buildOutputInfo(): OutputInfo {
        val manager = deviceProfiles
        return OutputInfo(
            sampleRate = manager?.outputSampleRate() ?: 48000,
            bitDepth = 24,
            framesPerBuffer = manager?.outputFramesPerBuffer() ?: 256,
            deviceName = manager?.activeDeviceName ?: "Default Output",
            deviceType = manager?.activeDeviceType ?: DeviceProfileType.SPEAKER,
            eqBandsAvailable = eqBandsAvailable,
            eqBandsRequested = Frequencies.BAND_COUNT,
            mbcAvailable = mbcAvailable,
            limiterAvailable = limiterAvailable,
            bassBoostAvailable = bassBoostAvailable,
            virtualizerAvailable = virtualizerAvailable
        )
    }

    private data class BandAttempt(val preEq: Int, val mbc: Int)

    companion object {
        private const val CHANNEL_COUNT = 2
        private const val BALANCE_MAX_DB = 6f
        private const val SPATIAL_MAX_DB = 10f
        private const val LIMITER_BYPASS_THRESHOLD_DB = 0f

        @Volatile
        private var instance: DspAudioEngine? = null

        fun getInstance(): DspAudioEngine =
            instance ?: synchronized(this) {
                instance ?: DspAudioEngine().also { instance = it }
            }
    }
}
