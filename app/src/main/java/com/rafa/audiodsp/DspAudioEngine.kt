package com.rafa.audiodsp

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.DynamicsProcessing.Config
import android.media.audiofx.DynamicsProcessing.Eq
import android.media.audiofx.DynamicsProcessing.Mbc
import android.media.audiofx.DynamicsProcessing.Limiter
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
        // Konfigurasi dasar: 10-band EQ, Multi-Band Compression (MBC), dan Limiter
        val config = Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            10, // 10-Band EQ
            true, 10, // MBC enabled, 10 bands
            true, 1 // Limiter enabled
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
        dynamicsProcessing?.let { dp ->
            val eq = dp.getEqByChannelIndex(0)
            gains.forEachIndexed { index, gain ->
                val band = eq.getBand(index)
                band.gain = gain
                eq.setBand(index, band)
            }
            dp.setEqByChannelIndex(0, eq)
        }
    }
}

data class EngineState(
    val isEnabled: Boolean
)
