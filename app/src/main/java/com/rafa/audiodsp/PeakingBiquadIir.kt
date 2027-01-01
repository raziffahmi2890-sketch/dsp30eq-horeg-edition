package com.rafa.audiodsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * 30-filter cascaded peaking EQ using the RBJ biquad formula.
 * Q fixed at 4.31847 (1/3 octave).
 */
class PeakingBiquadIir {
    data class Coefficients(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    )

    data class State(
        var x1: Double = 0.0,
        var x2: Double = 0.0,
        var y1: Double = 0.0,
        var y2: Double = 0.0
    )

    companion object {
        const val Q = 4.318473757f

        fun rbjPeaking(
            sampleRate: Float,
            frequency: Float,
            gainDb: Float,
            q: Float = Q
        ): Coefficients {
            val w0 = (2.0 * PI * frequency / sampleRate).coerceIn(1e-6, PI - 1e-6)
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / (2.0 * q)
            val aGain = 10.0.pow(gainDb.toDouble() / 40.0)

            val a0 = 1.0 + alpha / aGain
            val b0 = 1.0 + alpha * aGain
            val b1 = -2.0 * cosW0
            val b2 = 1.0 - alpha * aGain
            val a1 = -2.0 * cosW0
            val a2 = 1.0 - alpha / aGain

            return Coefficients(
                b0 = b0 / a0,
                b1 = b1 / a0,
                b2 = b2 / a0,
                a1 = a1 / a0,
                a2 = a2 / a0
            )
        }
    }

    private var coefficients = Array(Frequencies.BAND_COUNT) { index ->
        rbjPeaking(48000f, Frequencies.iso30[index], 0f)
    }

    private val states = Array(Frequencies.BAND_COUNT) { State() }

    fun update(sampleRate: Float, gains: List<Float>) {
        for (index in 0 until Frequencies.BAND_COUNT) {
            coefficients[index] = rbjPeaking(
                sampleRate,
                Frequencies.iso30[index],
                gains.getOrElse(index) { 0f }.coerceIn(-15f, 15f)
            )
        }
    }

    fun reset() {
        for (state in states) {
            state.x1 = 0.0
            state.x2 = 0.0
            state.y1 = 0.0
            state.y2 = 0.0
        }
    }

    fun process(input: Float): Float {
        var output = input.toDouble()
        for (index in 0 until Frequencies.BAND_COUNT) {
            val c = coefficients[index]
            val s = states[index]
            val y = c.b0 * output + c.b1 * s.x1 + c.b2 * s.x2 - c.a1 * s.y1 - c.a2 * s.y2
            s.x2 = s.x1
            s.x1 = output
            s.y2 = s.y1
            s.y1 = y
            output = y
        }
        return output.coerceIn(-1.0, 1.0).toFloat()
    }
}
