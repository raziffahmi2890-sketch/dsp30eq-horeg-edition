package com.rafa.audiodsp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.math.hypot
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

    private val smoothedLock = Any()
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
            val captureApplied = runCatching { viz.setCaptureSize(captureSize) }.getOrDefault(Visualizer.ERROR)
            android.util.Log.i("RafaDSP", "Visualizer captureSize=$captureSize range=$minSize..$maxSize applied=$captureApplied")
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
                    var samplePeak = 0f
                    for (sample in waveform) {
                        val normalized = (((sample.toInt() and 0xFF) - 128) / 128f).toFloat()
                        sum += normalized.toDouble() * normalized.toDouble()
                        val absSample = abs(normalized)
                        if (absSample > samplePeak) samplePeak = absSample
                    }
                    val rms = sqrt(sum / waveform.size).toFloat().coerceIn(0f, 1f)
                    val gatedPeak = if (rms < 0.025f) 0f else ((samplePeak - 0.08f) / 0.92f).coerceIn(0f, 1f)
                    val peakSample = gatedPeak
                    _state.update { current ->
                        val newPeak = max(rms * 0.75f, current.peak * 0.82f)
                        current.copy(level = rms, peak = newPeak, instantPeak = peakSample)
                    }
                }

                override fun onFftDataCapture(
                    visualizer: Visualizer?,
                    fft: ByteArray?,
                    samplingRate: Int
                ) {
                    if (fft == null || fft.size < 4) return
                    // Android Visualizer melaporkan samplingRate dalam milliHertz (mis. 48_000_000).
                    val rawRate = samplingRate.takeIf { it > 0 }
                        ?: runCatching { visualizer?.samplingRate }.getOrNull()?.takeIf { it > 0 }
                        ?: DEFAULT_SAMPLE_RATE_MHZ
                    val rateHz = (rawRate / 1000f).coerceAtLeast(1000f)
                    val binCount = fft.size / 2
                    val maxFrequency = rateHz / 2f
                    val ratio = MAX_FREQ / MIN_FREQ
                    val maxBin = (binCount - 1).coerceAtLeast(1)
                    val bands = FloatArray(Frequencies.BAND_COUNT)

                    synchronized(smoothedLock) {
                        fun binMagnitude(bin: Int): Float {
                            val reIndex = bin * 2
                            val imIndex = reIndex + 1
                            return if (imIndex < fft.size) {
                                hypot(fft[reIndex].toFloat(), fft[imIndex].toFloat())
                            } else 0f
                        }

                        for (band in 0 until Frequencies.BAND_COUNT) {
                            val lowFreq = MIN_FREQ * ratio.pow(band.toFloat() / Frequencies.BAND_COUNT)
                            val highFreq = MIN_FREQ * ratio.pow((band + 1).toFloat() / Frequencies.BAND_COUNT)
                            val centerFreq = sqrt(lowFreq * highFreq)
                            val binLow = ((lowFreq / maxFrequency) * binCount).toInt()
                                .coerceIn(1, maxBin)
                            val binHigh = ((highFreq / maxFrequency) * binCount).toInt()
                                .coerceIn(binLow, maxBin)
                            var magnitude = 0f
                            // Format FFT Visualizer: pasangan signed byte interleaved [Re_k, Im_k].
                            // Indeks 0 berisi DC (fft[0]) & Nyquist (fft[1]); bin 1..binCount-1 ada di 2*k dan 2*k+1.
                            for (bin in binLow..binHigh) {
                                magnitude = max(magnitude, binMagnitude(bin))
                            }
                            // Interpolasi fraksional pada frekuensi tengah: band bawah yang
                            // lebar pitanya lebih sempit dari satu bin tetap mendapat nilai
                            // berbeda satu sama lain, tidak "bersamaan" / datar berbarengan.
                            val centerPos = ((centerFreq / maxFrequency) * binCount).coerceIn(0f, maxBin.toFloat())
                            val posFloor = centerPos.toInt()
                            val b0 = posFloor.coerceIn(1, maxBin)
                            val b1 = (b0 + 1).coerceIn(1, maxBin)
                            // Fraksi dihitung terhadap floor asli (bisa 0 untuk band di bawah
                            // bin pertama ~94 Hz) agar band bawah tidak semua jatuh pada
                            // nilai bin yang sama dan membentuk dataran rata.
                            val frac = (centerPos - posFloor).coerceIn(0f, 1f)
                            val centerMag = binMagnitude(b0) * (1f - frac) + binMagnitude(b1) * frac
                            val lowWeight = (1f - 2f * band.toFloat() / Frequencies.BAND_COUNT).coerceIn(0f, 1f)
                            val combined = magnitude * (1f - lowWeight) + centerMag * lowWeight
                            val raw = (combined / FFT_MAGNITUDE_SCALE).coerceIn(0f, 1f)
                            val previous = smoothed[band]
                            val gatedRaw = if (raw < 0.015f) 0f else ((raw - 0.015f) / 0.985f).coerceIn(0f, 1f)
                            val next = max(gatedRaw, previous * 0.58f)
                            smoothed[band] = next
                            bands[band] = next
                        }
                    }

                    _state.update { current -> current.copy(bands = bands.toList()) }
                }
            }

            val rate = (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(1)
            android.util.Log.i("RafaDSP", "Visualizer captureRate=$rate mHz")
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
            synchronized(smoothedLock) {
                smoothed = FloatArray(Frequencies.BAND_COUNT)
            }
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
        synchronized(smoothedLock) {
            smoothed = FloatArray(Frequencies.BAND_COUNT)
        }
        _state.value = SpectrumState()
    }

    /** Feed PCM mono dari AudioPlaybackCapture (tanpa output suara). */
    fun pushPcm(samples: FloatArray, sampleRate: Int) {
        val result = synchronized(smoothedLock) {
            PcmSpectrum.analyze(samples, sampleRate, smoothed)
        }
        _state.update { current ->
            current.copy(
                bands = result.bands,
                level = result.level,
                peak = max(result.level * 0.75f, current.peak * 0.82f),
                instantPeak = result.instantPeak,
                isActive = true,
                permissionRequired = false,
                error = null
            )
        }
    }

    /** Dipanggil service saat capture analyzer berhenti. */
    @Synchronized
    fun onCaptureStopped() {
        if (visualizer == null) {
            synchronized(smoothedLock) {
                smoothed = FloatArray(Frequencies.BAND_COUNT)
            }
            _state.value = SpectrumState()
        }
    }

    companion object {
        val shared: SpectrumAnalyzer by lazy { SpectrumAnalyzer() }
        private const val MIN_FREQ = 25f
        private const val MAX_FREQ = 20000f
        private const val DEFAULT_SAMPLE_RATE_MHZ = 44_100_000
        private const val FFT_MAGNITUDE_SCALE = 170f
    }
}
