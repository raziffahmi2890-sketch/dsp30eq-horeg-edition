package com.rafa.audiodsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal data class PcmSpectrumResult(
    val bands: List<Float>,
    val level: Float,
    val instantPeak: Float
)

/**
 * Analyzer spectrum murni Kotlin untuk PCM hasil AudioPlaybackCapture.
 * Tidak mengeluarkan suara; hanya menghitung 30 band ISO + level untuk visualizer.
 */
internal object PcmSpectrum {
    const val FFT_SIZE = 2048
    private const val MIN_FREQ = 25f
    private const val MAX_FREQ = 20000f

    fun analyze(samples: FloatArray, sampleRate: Int, smoothed: FloatArray): PcmSpectrumResult {
        val n = samples.size
        val rate = sampleRate.coerceAtLeast(8_000)
        val re = FloatArray(n)
        val im = FloatArray(n)
        var sumSq = 0.0
        var timePeak = 0f
        for (i in 0 until n) {
            val s = samples[i].let { if (it.isFinite()) it.coerceIn(-1f, 1f) else 0f }
            sumSq += s.toDouble() * s.toDouble()
            val a = abs(s)
            if (a > timePeak) timePeak = a
            val window = 0.5f - 0.5f * cos((2.0 * PI * i / (n - 1)).toFloat())
            re[i] = s * window
        }
        val rms = sqrt(sumSq / n).toFloat().coerceIn(0f, 1f)

        fft(re, im)

        val binCount = n / 2
        val maxFreq = rate / 2f
        val maxBin = (MAX_FREQ / maxFreq * binCount).toInt().coerceIn(1, binCount - 1)
        val ratio = MAX_FREQ / MIN_FREQ

        fun binAmplitude(bin: Int): Float {
            if (bin !in 0 until binCount) return 0f
            // Kompensasi window Hann (coherent gain 0.5) agar sinus full-scale ~ 1.
            return (4f * hypot(re[bin], im[bin]) / n).coerceIn(0f, 2f)
        }

        val bands = FloatArray(Frequencies.BAND_COUNT)
        synchronized(smoothed) {
            for (band in 0 until Frequencies.BAND_COUNT) {
                val lowFreq = MIN_FREQ * ratio.toFloat().pow(band.toFloat() / Frequencies.BAND_COUNT)
                val highFreq = MIN_FREQ * ratio.toFloat().pow((band + 1).toFloat() / Frequencies.BAND_COUNT)
                val centerFreq = sqrt(lowFreq * highFreq)
                val binLow = ((lowFreq / maxFreq) * binCount).toInt().coerceIn(1, maxBin)
                val binHigh = ((highFreq / maxFreq) * binCount).toInt().coerceIn(binLow, maxBin)
                var magnitude = 0f
                for (bin in binLow..binHigh) {
                    magnitude = max(magnitude, binAmplitude(bin))
                }
                val centerPos = ((centerFreq / maxFreq) * binCount).coerceIn(0f, maxBin.toFloat())
                val posFloor = centerPos.toInt()
                val b0 = posFloor.coerceIn(1, maxBin)
                val b1 = (b0 + 1).coerceIn(1, maxBin)
                val frac = (centerPos - posFloor).coerceIn(0f, 1f)
                val centerMag = binAmplitude(b0) * (1f - frac) + binAmplitude(b1) * frac
                val lowWeight = (1f - 2f * band.toFloat() / Frequencies.BAND_COUNT).coerceIn(0f, 1f)
                val combined = magnitude * (1f - lowWeight) + centerMag * lowWeight
                val raw = (combined * 0.85f).coerceIn(0f, 1f)
                val previous = smoothed.getOrElse(band) { 0f }
                val gatedRaw = if (raw < 0.015f) 0f else ((raw - 0.015f) / 0.985f).coerceIn(0f, 1f)
                val next = max(gatedRaw, previous * 0.58f)
                smoothed[band] = next
                bands[band] = next
            }
        }

        val gatedPeak = if (rms < 0.025f) 0f else ((timePeak - 0.08f) / 0.92f).coerceIn(0f, 1f)
        return PcmSpectrumResult(bands = bands.toList(), level = rms, instantPeak = gatedPeak)
    }

    private fun fft(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val angle = -2.0 * PI / len
            val wRe = cos(angle).toFloat()
            val wIm = sin(angle).toFloat()
            var start = 0
            while (start < n) {
                var curRe = 1f
                var curIm = 0f
                val half = len shr 1
                for (k in 0 until half) {
                    val a = start + k
                    val b = a + half
                    val vRe = re[b] * curRe - im[b] * curIm
                    val vIm = re[b] * curIm + im[b] * curRe
                    re[b] = re[a] - vRe
                    im[b] = im[a] - vIm
                    re[a] += vRe
                    im[a] += vIm
                    val nextRe = curRe * wRe - curIm * wIm
                    curIm = curRe * wIm + curIm * wRe
                    curRe = nextRe
                }
                start += len
            }
            len = len shl 1
        }
    }
}
