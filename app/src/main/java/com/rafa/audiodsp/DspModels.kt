package com.rafa.audiodsp

import kotlin.math.roundToInt

internal const val EQ_MIN_DB = -15f
internal const val EQ_MAX_DB = 15f
internal const val PREAMP_MIN_DB = -15f
internal const val PREAMP_MAX_DB = 15f
internal const val MASTER_MIN_DB = -60f
internal const val MASTER_MAX_DB = 12f
internal const val ENGINE_MIN_GAIN_DB = -60f
internal const val ENGINE_MAX_GAIN_DB = 12f
internal const val MBC_THRESHOLD_MIN_DB = -60f
internal const val MBC_THRESHOLD_MAX_DB = 0f
internal const val MBC_RATIO_MIN = 1f
internal const val MBC_RATIO_MAX = 20f
internal const val MBC_ATTACK_MIN_MS = 0.1f
internal const val MBC_ATTACK_MAX_MS = 200f
internal const val MBC_RELEASE_MIN_MS = 5f
internal const val MBC_RELEASE_MAX_MS = 2000f
internal const val MBC_KNEE_MIN_DB = 0f
internal const val MBC_KNEE_MAX_DB = 30f
internal const val MBC_PREGAIN_MIN_DB = -15f
internal const val MBC_PREGAIN_MAX_DB = 15f
internal const val LIMITER_THRESHOLD_MIN_DB = -20f
internal const val LIMITER_THRESHOLD_MAX_DB = 0f
internal const val LIMITER_RATIO_MIN = 1f
internal const val LIMITER_RATIO_MAX = 20f
internal const val LIMITER_ATTACK_MIN_MS = 0.1f
internal const val LIMITER_ATTACK_MAX_MS = 100f
internal const val LIMITER_RELEASE_MIN_MS = 5f
internal const val LIMITER_RELEASE_MAX_MS = 1000f

enum class CurveMode(val label: String) {
    ANALOG_FADER("FADER ANALOG"),
    TOUCH_DRAW("TOUCH DRAW")
}

enum class RackId(val index: Int, val title: String, val subtitle: String) {
    EQ(1, "EQUALIZER", "30-BAND EQ & MASTER"),
    DYNAMICS(2, "DYNAMICS", "MBC & LIMITER"),
    FX(3, "FX", "BASS BOOST & STEREO"),
    PRESETS(4, "PRESETS", "LIBRARY & DEVICE PROFILE"),
    ANALYZER(5, "ANALYZER", "SPECTRUM & OUTPUT"),
    GUIDE(6, "PANDUAN", "BUKU PANDUAN PDF"),
    SETTINGS(7, "SETTINGS", "PENGATURAN APLIKASI")
}

enum class DeviceProfileType(val label: String, val shortLabel: String) {
    SPEAKER("Speaker", "SPK"),
    WIRED_HEADSET("Wired Headset", "WIRED"),
    BLUETOOTH("Bluetooth", "BT")
}

data class EqSettings(
    val gains: List<Float> = List(Frequencies.BAND_COUNT) { 0f },
    val preampDb: Float = 0f,
    val bypass: Boolean = false
) {
    fun sanitized(): EqSettings = copy(
        gains = normalizeGains(gains),
        preampDb = preampDb.takeIf { it.isFinite() }?.coerceIn(PREAMP_MIN_DB, PREAMP_MAX_DB) ?: 0f
    )

    companion object {
        fun normalizeGains(gains: List<Float>): List<Float> = List(Frequencies.BAND_COUNT) { index ->
            val value = gains.getOrElse(index) { 0f }
            if (value.isFinite()) value.coerceIn(EQ_MIN_DB, EQ_MAX_DB) else 0f
        }
    }
}

/** Parameter kompresi per-band untuk Multi-Band Compressor (MBC). */
data class MbcBandSettings(
    val thresholdDb: Float = -18f,
    val ratio: Float = 2.5f,
    val preGainDb: Float = 0f,
    val attackMs: Float = 10f,
    val releaseMs: Float = 120f,
    val kneeDb: Float = 6f
) {
    fun sanitized(
        thresholdRange: ClosedFloatingPointRange<Float> = MBC_THRESHOLD_MIN_DB..MBC_THRESHOLD_MAX_DB,
        ratioRange: ClosedFloatingPointRange<Float> = MBC_RATIO_MIN..MBC_RATIO_MAX,
        preGainRange: ClosedFloatingPointRange<Float> = MBC_PREGAIN_MIN_DB..MBC_PREGAIN_MAX_DB
    ): MbcBandSettings = copy(
        thresholdDb = thresholdDb.sanitizeIn(thresholdRange, -18f),
        ratio = ratio.sanitizeIn(ratioRange, 2.5f),
        preGainDb = preGainDb.sanitizeIn(preGainRange, 0f),
        attackMs = attackMs.sanitizeIn(MBC_ATTACK_MIN_MS..MBC_ATTACK_MAX_MS, 10f),
        releaseMs = releaseMs.sanitizeIn(MBC_RELEASE_MIN_MS..MBC_RELEASE_MAX_MS, 120f),
        kneeDb = kneeDb.sanitizeIn(MBC_KNEE_MIN_DB..MBC_KNEE_MAX_DB, 6f)
    )
}

/** Setingan Dynamics anti-clip global: MBC menenangkan puncak sebelum limiter cepat. */
data class MbcSettings(
    val enabled: Boolean = true,
    val thresholdDb: Float = -18f,
    val ratio: Float = 1.75f,
    val attackMs: Float = 15f,
    val releaseMs: Float = 180f,
    val kneeDb: Float = 6f,
    val preGainDb: Float = 0f,
    val band0: MbcBandSettings? = null,
    val midHigh: MbcBandSettings? = null
) {
    fun sanitized(): MbcSettings = copy(
        thresholdDb = thresholdDb.sanitizeIn(MBC_THRESHOLD_MIN_DB..MBC_THRESHOLD_MAX_DB, -18f),
        ratio = ratio.sanitizeIn(MBC_RATIO_MIN..MBC_RATIO_MAX, 1.75f),
        attackMs = attackMs.sanitizeIn(MBC_ATTACK_MIN_MS..MBC_ATTACK_MAX_MS, 15f),
        releaseMs = releaseMs.sanitizeIn(MBC_RELEASE_MIN_MS..MBC_RELEASE_MAX_MS, 180f),
        kneeDb = kneeDb.sanitizeIn(MBC_KNEE_MIN_DB..MBC_KNEE_MAX_DB, 6f),
        preGainDb = preGainDb.sanitizeIn(MBC_PREGAIN_MIN_DB..MBC_PREGAIN_MAX_DB, 0f),
        band0 = band0?.sanitized(),
        midHigh = midHigh?.sanitized()
    )
}

data class LimiterSettings(
    val enabled: Boolean = true,
    val thresholdDb: Float = -3f,
    val ratio: Float = 8f,
    val attackMs: Float = 5f,
    val releaseMs: Float = 100f
) {
    fun sanitized(): LimiterSettings = copy(
        thresholdDb = thresholdDb.sanitizeIn(LIMITER_THRESHOLD_MIN_DB..LIMITER_THRESHOLD_MAX_DB, -3f),
        ratio = ratio.sanitizeIn(LIMITER_RATIO_MIN..LIMITER_RATIO_MAX, 8f),
        attackMs = attackMs.sanitizeIn(LIMITER_ATTACK_MIN_MS..LIMITER_ATTACK_MAX_MS, 5f),
        releaseMs = releaseMs.sanitizeIn(LIMITER_RELEASE_MIN_MS..LIMITER_RELEASE_MAX_MS, 100f)
    )
}

/**
 * Skema tipe-aman untuk fitur Punchy Dynamics (MBC multi-band & Limiter ketat).
 * - Band 0 (low): threshold -18..-12 dB, ratio 1.5..2.0, preGain +2..+3 dB
 * - Mid/High: threshold -22..-18 dB, ratio 2.5..3.0
 * - Limiter: attack 1..3 ms, release 50..80 ms, ratio 8..10, threshold -2..-1 dB
 */
data class PunchyDynamicsSettings(
    val enabled: Boolean = false,
    val band0: MbcBandSettings = defaultBand0(),
    val midHigh: MbcBandSettings = defaultMidHigh(),
    val limiter: LimiterSettings = defaultLimiter()
) {
    fun sanitized(): PunchyDynamicsSettings = copy(
        band0 = band0.sanitized(
            thresholdRange = BAND0_THRESHOLD_RANGE,
            ratioRange = BAND0_RATIO_RANGE,
            preGainRange = BAND0_PREGAIN_RANGE
        ),
        midHigh = midHigh.sanitized(
            thresholdRange = MID_HIGH_THRESHOLD_RANGE,
            ratioRange = MID_HIGH_RATIO_RANGE
        ),
        limiter = limiter.copy(
            thresholdDb = limiter.thresholdDb.sanitizeIn(LIMITER_THRESHOLD_RANGE, DEFAULT_LIMITER_THRESHOLD_DB),
            ratio = limiter.ratio.sanitizeIn(LIMITER_RATIO_RANGE, DEFAULT_LIMITER_RATIO),
            attackMs = limiter.attackMs.sanitizeIn(LIMITER_ATTACK_RANGE, DEFAULT_LIMITER_ATTACK_MS),
            releaseMs = limiter.releaseMs.sanitizeIn(LIMITER_RELEASE_RANGE, DEFAULT_LIMITER_RELEASE_MS)
        )
    )

    fun toMbcSettings(): MbcSettings {
        val safe = sanitized()
        return MbcSettings(
            enabled = safe.enabled,
            thresholdDb = safe.midHigh.thresholdDb,
            ratio = safe.midHigh.ratio,
            attackMs = safe.midHigh.attackMs,
            releaseMs = safe.midHigh.releaseMs,
            kneeDb = safe.midHigh.kneeDb,
            preGainDb = safe.band0.preGainDb,
            band0 = safe.band0,
            midHigh = safe.midHigh
        )
    }

    fun toLimiterSettings(): LimiterSettings = sanitized().limiter

    companion object {
        val BAND0_THRESHOLD_RANGE: ClosedFloatingPointRange<Float> = -18f..-12f
        val BAND0_RATIO_RANGE: ClosedFloatingPointRange<Float> = 1.5f..2f
        val BAND0_PREGAIN_RANGE: ClosedFloatingPointRange<Float> = 2f..3f
        val MID_HIGH_THRESHOLD_RANGE: ClosedFloatingPointRange<Float> = -22f..-18f
        val MID_HIGH_RATIO_RANGE: ClosedFloatingPointRange<Float> = 2.5f..3f

        val LIMITER_ATTACK_RANGE: ClosedFloatingPointRange<Float> = 1f..3f
        val LIMITER_RELEASE_RANGE: ClosedFloatingPointRange<Float> = 50f..80f
        val LIMITER_RATIO_RANGE: ClosedFloatingPointRange<Float> = 8f..10f
        val LIMITER_THRESHOLD_RANGE: ClosedFloatingPointRange<Float> = -2f..-1f

        private const val DEFAULT_BAND0_THRESHOLD_DB = -15f
        private const val DEFAULT_BAND0_RATIO = 1.75f
        private const val DEFAULT_BAND0_PREGAIN_DB = 2.5f
        private const val DEFAULT_MID_HIGH_THRESHOLD_DB = -20f
        private const val DEFAULT_MID_HIGH_RATIO = 2.75f

        private const val DEFAULT_LIMITER_THRESHOLD_DB = -1.5f
        private const val DEFAULT_LIMITER_RATIO = 9f
        private const val DEFAULT_LIMITER_ATTACK_MS = 2f
        private const val DEFAULT_LIMITER_RELEASE_MS = 65f

        fun defaultBand0(): MbcBandSettings = MbcBandSettings(
            thresholdDb = DEFAULT_BAND0_THRESHOLD_DB,
            ratio = DEFAULT_BAND0_RATIO,
            preGainDb = DEFAULT_BAND0_PREGAIN_DB
        )

        fun defaultMidHigh(): MbcBandSettings = MbcBandSettings(
            thresholdDb = DEFAULT_MID_HIGH_THRESHOLD_DB,
            ratio = DEFAULT_MID_HIGH_RATIO,
            preGainDb = 0f
        )

        fun defaultLimiter(): LimiterSettings = LimiterSettings(
            enabled = true,
            thresholdDb = DEFAULT_LIMITER_THRESHOLD_DB,
            ratio = DEFAULT_LIMITER_RATIO,
            attackMs = DEFAULT_LIMITER_ATTACK_MS,
            releaseMs = DEFAULT_LIMITER_RELEASE_MS
        )
    }
}

enum class EngineMode {
    SYSTEM_GLOBAL,   // DynamicsProcessing(0) memproses semua audio sistem
    IIR_INTERNAL     // Native C++ 30-band IIR hanya untuk PCM internal RafaDSP
}

data class FxSettings(
    val bassBoost: Float = 0f,
    val virtualizer: Float = 0f,
    val balance: Float = 0f,
    val bypass: Boolean = false
) {
    fun sanitized(): FxSettings = copy(
        bassBoost = bassBoost.coerceIn(0f, 1000f),
        virtualizer = virtualizer.coerceIn(0f, 1000f),
        balance = balance.coerceIn(-100f, 100f)
    )
}

data class DspSettings(
    val eq: EqSettings = EqSettings(),
    val mbc: MbcSettings = MbcSettings(),
    val limiter: LimiterSettings = LimiterSettings(),
    val fx: FxSettings = FxSettings(),
    val masterVolumeDb: Float = -1.5f,
    val punchyDynamics: PunchyDynamicsSettings = PunchyDynamicsSettings(),
    val engineMode: EngineMode = EngineMode.SYSTEM_GLOBAL
) {
    fun sanitized(): DspSettings = copy(
        eq = eq.sanitized(),
        mbc = mbc.sanitized(),
        limiter = limiter.sanitized(),
        fx = fx.sanitized(),
        masterVolumeDb = masterVolumeDb.sanitizeIn(MASTER_MIN_DB..MASTER_MAX_DB, -1.5f),
        punchyDynamics = punchyDynamics.sanitized(),
        engineMode = engineMode
    )
}

data class DeviceProfile(
    val type: DeviceProfileType,
    val gains: List<Float> = List(Frequencies.BAND_COUNT) { 0f },
    val preampDb: Float = 0f,
    val bassBoost: Float = 0f,
    val virtualizer: Float = 0f,
    val balance: Float = 0f,
    val masterVolumeDb: Float = 0f
)

data class OutputInfo(
    val sampleRate: Int = 48000,
    val bitDepth: Int = 16,
    val framesPerBuffer: Int = 256,
    val deviceName: String = "Default Output",
    val deviceType: DeviceProfileType = DeviceProfileType.SPEAKER,
    val eqBandsAvailable: Int = 0,
    val eqBandsRequested: Int = Frequencies.BAND_COUNT,
    val mbcAvailable: Boolean = false,
    val limiterAvailable: Boolean = false,
    val bassBoostAvailable: Boolean = false,
    val virtualizerAvailable: Boolean = false
)

data class EngineState(
    val isEnabled: Boolean = false,
    val initialized: Boolean = false,
    val error: String? = null,
    val output: OutputInfo = OutputInfo()
)

/** Snapshot lengkap parameter DSP untuk perbandingan A/B dan morph halus. */
data class DspSnapshot(
    val eqGains: List<Float> = List(Frequencies.BAND_COUNT) { 0f },
    val preampDb: Float = 0f,
    val masterVolumeDb: Float = 0f,
    val eqBypass: Boolean = false,
    val mbc: MbcSettings = MbcSettings(),
    val limiter: LimiterSettings = LimiterSettings(),
    val punchyDynamics: PunchyDynamicsSettings = PunchyDynamicsSettings(),
    val fx: FxSettings = FxSettings()
) {
    /** Interpolasi bertahap: parameter kontinu di-morph, mode diskrit berganti di tengah. */
    fun lerpTo(target: DspSnapshot, t: Float): DspSnapshot = copy(
        eqGains = eqGains.mapIndexed { i, value ->
            value + (target.eqGains.getOrElse(i) { value } - value) * t
        },
        preampDb = preampDb + (target.preampDb - preampDb) * t,
        masterVolumeDb = masterVolumeDb + (target.masterVolumeDb - masterVolumeDb) * t,
        eqBypass = if (t >= 0.5f) target.eqBypass else eqBypass,
        mbc = if (t >= 0.5f) target.mbc else mbc,
        limiter = if (t >= 0.5f) target.limiter else limiter,
        punchyDynamics = if (t >= 0.5f) target.punchyDynamics else punchyDynamics,
        fx = fx.copy(
            bassBoost = fx.bassBoost + (target.fx.bassBoost - fx.bassBoost) * t,
            virtualizer = fx.virtualizer + (target.fx.virtualizer - fx.virtualizer) * t,
            balance = fx.balance + (target.fx.balance - fx.balance) * t,
            bypass = if (t >= 0.5f) target.fx.bypass else fx.bypass
        ).sanitized()
    )
}

data class SpectrumState(
    val bands: List<Float> = List(Frequencies.BAND_COUNT) { 0f },
    val level: Float = 0f,
    val peak: Float = 0f,
    val instantPeak: Float = 0f,
    val isActive: Boolean = false,
    val permissionRequired: Boolean = false,
    val error: String? = null
)

private fun Float.sanitizeIn(range: ClosedFloatingPointRange<Float>, fallback: Float): Float =
    (takeIf { it.isFinite() } ?: fallback).coerceIn(range.start, range.endInclusive)

/** Posisi pan L/R (-100..+100) dari LFO rotasi 8D pada waktu tertentu. */
internal fun spatialLfoPan(elapsedSec: Float, speedHz: Float): Float =
    (kotlin.math.sin(elapsedSec * speedHz * 2f * kotlin.math.PI.toFloat()) * 100f)
        .coerceIn(-100f, 100f)

/** Rounding helper untuk nilai dB UI. */
internal fun roundDb(value: Float, step: Float = 0.5f): Float =
    ((value / step).roundToInt() * step).coerceIn(EQ_MIN_DB, EQ_MAX_DB)
