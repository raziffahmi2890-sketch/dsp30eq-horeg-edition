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
            // DynamicsProcessing tersedia mulai API 28 (Android P).
            _state.value = _state.value.copy(isEnabled = false)
            return
        }

        // Beberapa perangkat/emulator tidak menyediakan efek DynamicsProcessing.
        // Jangan sampai kegagalan audio effect membuat aplikasi crash saat dibuka.
        dynamicsProcessing = try {
            // Konfigurasi dasar: 10-band pre-EQ, Multi-Band Compression (MBC), dan Limiter.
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

    // Fungsi untuk menerapkan preset yang sama ke kanan dan kiri.
    fun applyPreset(gains: List<Float>) = applyStereoPreset(gains, gains)

    // Menerapkan kurva EQ per channel (kiri & kanan) ke pre-EQ DynamicsProcessing.
    fun applyStereoPreset(leftGains: List<Float>, rightGains: List<Float>) {
        val dp = dynamicsProcessing ?: return
        val perChannel = listOf(leftGains, rightGains)
        val applied = try {
            for (channel in 0 until CHANNEL_COUNT) {
                val eq = dp.getPreEqByChannelIndex(channel) ?: continue
                val source = perChannel.getOrElse(channel) { leftGains }
                val bandCount = minOf(source.size, eq.bandCount)
                for (index in 0 until bandCount) {
                    val band = eq.getBand(index) ?: continue
                    band.gain = source[index].coerceIn(-12f, 12f)
                    eq.setBand(index, band)
                }
                dp.setPreEqByChannelIndex(channel, eq)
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
