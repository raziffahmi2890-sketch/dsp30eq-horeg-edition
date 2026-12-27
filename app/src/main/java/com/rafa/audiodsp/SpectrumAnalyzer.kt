package com.rafa.audiodsp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Real-time spectrum analyzer memakai [Visualizer] pada global output.
 * Semua kegagalan (izin belum diberikan / perangkat tidak mendukung) ditangani
 * dengan aman tanpa membuat aplikasi crash.
 */
class SpectrumAnalyzer {

    private var visualizer: Visualizer? = null
    private val _state = MutableStateFlow(SpectrumState())
    val state: StateFlow<SpectrumState> = _state

    private var smoothed = FloatArray(Frequencies.BAND_COUNT)

    @Synchronized
    fun start(context: Context): Boolean {
        if (visualizer != null) return true

        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            _state.value = SpectrumState(permissionRequired = true)
            return false
        }

        return try {
            val viz = Visualizer(0)
            val range = Visualizer.getCaptureSizeRange()
            val minSize = range.getOrNull(0) ?: 128
            val maxSize = range.getOrNull(1) ?: 512
            val captureSize = 512.coerceIn(minSize, maxSize)
            runCatching { viz.setCaptureSize(captureSize) }
            runCatching { viz.setScalingMode(Visualizer.SCALING_MODE_NORMALIZED) }
            runCatching { viz.setMeasurementMode(Visualizer.MEASUREMENT_MODE_PEAK_RMS) }

            val listener = object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(
                    visualizer: Visualizer?,
                    waveform: ByteArray?,
                    samplingRate: Int
                ) {
                    if (waveform == null || waveform.isEmpty()) return
                    var sum = 0.0
                    for (sample in waveform) {
                        val normalized = (((sample.toInt() and 0xFF) - 128) / 128f).toDouble()
                        sum += normalized * normalized
                    }
                    val rms = sqrt(sum / waveform.size).toFloat().coerceIn(0f, 1f)
                    val level = rms
                    val current = _state.value
                    val newPeak = max(level, current.peak * 0.94f)
                    _state.value = current.copy(level = level, peak = newPeak)
                }

                override fun onFftDataCapture(
                    visualizer: Visualizer?,
                    fft: ByteArray?,
                    samplingRate: Int
                ) {
                    if (fft == null || fft.size < 4) return
                    val rate = (samplingRate.takeIf { it > 0 }
                        ?: runCatching { visualizer?.samplingRate }.getOrNull()
                        ?: 44100).toFloat()
                    val binCount = fft.size / 2
                    val maxFrequency = rate / 2f
                    val ratio = MAX_FREQ / MIN_FREQ
                    val bands = FloatArray(Frequencies.BAND_COUNT)

                    for (band in 0 until Frequencies.BAND_COUNT) {
                        val lowFreq = MIN_FREQ * ratio.pow(band.toFloat() / Frequencies.BAND_COUNT)
                        val highFreq = MIN_FREQ * ratio.pow((band + 1).toFloat() / Frequencies.BAND_COUNT)
                        val binLow = ((lowFreq / maxFrequency) * binCount).toInt()
                            .coerceIn(1, (binCount - 1).coerceAtLeast(1))
                        val binHigh = ((highFreq / maxFrequency) * binCount).toInt()
                            .coerceIn(binLow, (binCount - 1).coerceAtLeast(binLow))
                        var magnitude = 0
                        for (bin in binLow..binHigh) {
                            if (bin < fft.size) {
                                magnitude = max(magnitude, fft[bin].toInt() and 0xFF)
                            }
                        }
                        val raw = (magnitude / 255f).coerceIn(0f, 1f)
                        val previous = smoothed[band]
                        val next = max(raw, previous * 0.74f)
                        smoothed[band] = next
                        bands[band] = next
                    }

                    val current = _state.value
                    _state.value = current.copy(bands = bands.toList())
                }
            }

            val rate = (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(1)
            val attached = viz.setDataCaptureListener(listener, rate, true, true)
            if (attached != Visualizer.SUCCESS) {
                runCatching { viz.release() }
                _state.value = SpectrumState(error = "Visualizer tidak dapat diinisialisasi (kode $attached)")
                return false
            }
            val enabledResult = runCatching { viz.setEnabled(true) }.getOrDefault(Visualizer.ERROR)
            if (enabledResult != Visualizer.SUCCESS) {
                runCatching { viz.setDataCaptureListener(null, 0, false, false) }
                runCatching { viz.release() }
                _state.value = SpectrumState(error = "Visualizer gagal diaktifkan (kode $enabledResult)")
                return false
            }

            visualizer = viz
            smoothed = FloatArray(Frequencies.BAND_COUNT)
            _state.value = SpectrumState(
                bands = List(Frequencies.BAND_COUNT) { 0f },
                isActive = true
            )
            true
        } catch (e: RuntimeException) {
            _state.value = SpectrumState(error = e.message ?: "Visualizer tidak didukung perangkat")
            false
        }
    }

    @Synchronized
    fun stop() {
        val viz = visualizer
        visualizer = null
        if (viz != null) {
            runCatching { viz.setDataCaptureListener(null, 0, false, false) }
            runCatching { viz.setEnabled(false) }
            runCatching { viz.release() }
        }
        smoothed = FloatArray(Frequencies.BAND_COUNT)
        _state.value = SpectrumState()
    }

    private companion object {
        const val MIN_FREQ = 25f
        const val MAX_FREQ = 20000f
    }
}
