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
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            // DynamicsProcessing tersedia mulai API 28 (Android P).
            _state.value = _state.value.copy(isEnabled = false)
            return
        }

        // Konfigurasi dasar: 10-band pre-EQ, Multi-Band Compression (MBC), dan Limiter.
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2, // channelCount (stereo)
            true, 10, // pre-EQ enabled, 10 band
            true, 10, // MBC enabled, 10 band
            false, 1, // post-EQ disabled
            true // limiter enabled
        ).build()

        dynamicsProcessing = DynamicsProcessing(0, sessionId, config)
        dynamicsProcessing?.enabled = false
    }

    fun setEnabled(enabled: Boolean) {
        dynamicsProcessing?.enabled = enabled
        _state.value = _state.value.copy(isEnabled = enabled)
    }

    // Fungsi untuk menerapkan preset "Jedug Gler"
    fun applyPreset(gains: List<Float>) {
        val dp = dynamicsProcessing ?: return
        for (channel in 0 until CHANNEL_COUNT) {
            val eq = dp.getPreEqByChannelIndex(channel) ?: continue
            val bandCount = minOf(gains.size, eq.bandCount)
            for (index in 0 until bandCount) {
                val band = eq.getBand(index) ?: continue
                band.gain = gains[index].coerceIn(-12f, 12f)
                eq.setBand(index, band)
            }
            dp.setPreEqByChannelIndex(channel, eq)
        }
    }

    private companion object {
        const val CHANNEL_COUNT = 2
    }
}

data class EngineState(
    val isEnabled: Boolean
)
