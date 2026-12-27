package com.rafa.audiodsp

/**
 * Immutable configuration, modes, engine status, and band models for TaGunner EQ Premium.
 */
internal const val EQ_MIN_DB = -15f
internal const val EQ_MAX_DB = 15f
internal const val PREAMP_MIN_DB = -15f
internal const val PREAMP_MAX_DB = 15f

enum class EngineStatus {
    ACTIVE,
    BYPASSED,
    UNSUPPORTED,
    ERROR
}

enum class EqChannel { LEFT, RIGHT }

enum class CurveMode(val label: String) {
    ANALOG_FADER("FADER ANALOG"),
    TOUCH_DRAW("TOUCH DRAW")
}

data class EqSettings(
    val gains: List<Float> = List(Frequencies.BAND_COUNT) { 0f },
    val preampDb: Float = 0f,
    val bypass: Boolean = false,
    val linkLR: Boolean = true,
    val bandCount: Int = 30
) {
    fun sanitized(): EqSettings = copy(
        gains = gains.map { if (it.isFinite()) it.coerceIn(EQ_MIN_DB, EQ_MAX_DB) else 0f },
        preampDb = preampDb.takeIf { it.isFinite() }?.coerceIn(PREAMP_MIN_DB, PREAMP_MAX_DB) ?: 0f,
        bandCount = bandCount.coerceIn(5, 45)
    )
}

data class MbcSettings(
    val enabled: Boolean = false,
    val thresholdDb: Float = -18f,
    val ratio: Float = 2.5f,
    val attackMs: Float = 10f,
    val releaseMs: Float = 120f,
    val kneeDb: Float = 6f
) {
    fun sanitized(): MbcSettings = copy(
        thresholdDb = thresholdDb.coerceIn(-60f, 0f),
        ratio = ratio.coerceIn(1f, 20f),
        attackMs = attackMs.coerceIn(0.1f, 200f),
        releaseMs = releaseMs.coerceIn(5f, 2000f),
        kneeDb = kneeDb.coerceIn(0f, 30f)
    )
}

data class LimiterSettings(
    val enabled: Boolean = true,
    val ceilingDb: Float = -1f,
    val releaseMs: Float = 60f
) {
    fun sanitized(): LimiterSettings = copy(
        ceilingDb = ceilingDb.coerceIn(-20f, 0f),
        releaseMs = releaseMs.coerceIn(5f, 1000f)
    )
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
    val fx: FxSettings = FxSettings()
) {
    fun sanitized(): DspSettings = copy(
        eq = eq.sanitized(),
        mbc = mbc.sanitized(),
        limiter = limiter.sanitized(),
        fx = fx.sanitized()
    )
}

data class OutputInfo(
    val sampleRate: Int = 48000,
    val deviceName: String = "Global Audio Output (Session 0)",
    val eqBandsAvailable: Int = 0,
    val mbcAvailable: Boolean = false,
    val limiterAvailable: Boolean = false,
    val status: EngineStatus = EngineStatus.UNSUPPORTED,
    val errorMessage: String? = null
)

data class EngineState(
    val status: EngineStatus = EngineStatus.UNSUPPORTED,
    val isEnabled: Boolean = false,
    val initialized: Boolean = false,
    val error: String? = null,
    val output: OutputInfo = OutputInfo()
)
