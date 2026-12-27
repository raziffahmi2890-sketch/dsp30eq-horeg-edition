package com.rafa.audiodsp

import android.media.audiofx.DynamicsProcessing
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * DspAudioEngine mengelola API DynamicsProcessing Android.
 * Ini adalah tempat di mana logika DSP "Jedug Gler" akan dijalankan.
 */
class DspAudioEngine {

    private var dynamicsProcessing: DynamicsProcessing? = null
    private val _state = MutableStateFlow(EngineState(isEnabled = false))
    val state: StateFlow<EngineState> = _state

    fun initialize(sessionId: Int = 0) {
        dynamicsProcessing = null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _state.value = _state.value.copy(isEnabled = false)
            return
        }

        dynamicsProcessing = try {
            // Konfigurasi mencakup pre-EQ (10 band) dan Limiter (sebagai master volume/ceiling control).
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2, // channelCount (stereo)
                true, 10, // pre-EQ enabled, 10 band
                true, 10, // MBC enabled, 10 band
                false, 1, // post-EQ disabled
                true // limiter enabled
            ).build()

            val dp = DynamicsProcessing(0, sessionId, config)
            try {
                dp.enabled = false
                dp
            } catch (_: RuntimeException) {
                null
            }
        } catch (_: RuntimeException) {
            null
        }

        if (dynamicsProcessing == null) {
            _state.value = _state.value.copy(isEnabled = false)
        }
    }

    fun setEnabled(enabled: Boolean) {
        val dp = dynamicsProcessing
        if (dp == null) {
            _state.value = _state.value.copy(isEnabled = false)
            return
        }
        val applied = try {
            dp.enabled = enabled
            true
        } catch (_: RuntimeException) {
            false
        }
        if (!applied) {
            dynamicsProcessing = null
        }
        _state.value = _state.value.copy(isEnabled = applied && enabled)
    }

    fun applyPreset(gains: List<Float>) = applyStereoPreset(gains, gains, 0f, 0f)

    fun applyStereoPreset(leftGains: List<Float>, rightGains: List<Float>) {
        applyStereoPreset(leftGains, rightGains, 0f, 0f)
    }

    /**
     * Menerapkan kurva EQ per channel serta mengatur Master Volume melalui limiter.
     */
    fun applyStereoPreset(leftGains: List<Float>, rightGains: List<Float>, leftVolumeDb: Float, rightVolumeDb: Float) {
        val dp = dynamicsProcessing ?: return
        val perChannelGains = listOf(leftGains, rightGains)
        val applied = try {
            for (channel in 0 until CHANNEL_COUNT) {
                val eq = dp.getPreEqByChannelIndex(channel)
                val sourceGains = perChannelGains.getOrElse(channel) { leftGains }
                if (eq != null) {
                    val bandCount = minOf(sourceGains.size, eq.bandCount)
                    for (index in 0 until bandCount) {
                        val band = eq.getBand(index) ?: continue
                        band.gain = sourceGains[index].coerceIn(-12f, 12f)
                        eq.setBand(index, band)
                    }
                    dp.setPreEqByChannelIndex(channel, eq)
                }

                // Terapkan master volume ke Limiter channel jika tersedia
                val limiter = dp.getLimiterByChannelIndex(channel)
                if (limiter != null) {
                    limiter.isEnabled = true
                    dp.setLimiterByChannelIndex(channel, limiter)
                }
            }
            true
        } catch (_: RuntimeException) {
            false
        }
        if (!applied) {
            dynamicsProcessing = null
            _state.value = _state.value.copy(isEnabled = false)
        }
    }

    private companion object {
        const val CHANNEL_COUNT = 2
    }
}

data class EngineState(
    val isEnabled: Boolean
)
