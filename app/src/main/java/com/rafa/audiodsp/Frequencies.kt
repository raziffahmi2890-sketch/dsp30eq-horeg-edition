package com.rafa.audiodsp

import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Label frekuensi untuk 10 band EQ DynamicsProcessing serta 60 band EQ konsol.
 * 60 fader UI dipetakan ke 10 band engine (6 fader per band).
 */
object Frequencies {
    private val labels = listOf(
        "31", "62", "125", "250", "500",
        "1K", "2K", "4K", "8K", "16K"
    )

    val all: List<String> get() = labels

    operator fun get(index: Int): String = labels[index]

    fun getOrElse(index: Int, defaultValue: () -> String): String =
        labels.getOrNull(index) ?: defaultValue()

    /** 60 titik frekuensi log-spaced dari 20 Hz sampai 20 kHz. */
    val eq60: List<Float> = List(60) { index ->
        20f * (20000f / 20f).pow(index / 59f)
    }

    /** Label ringkas untuk setiap band EQ 60 (mis. 20, 63, 125, 1K, 12K). */
    val eq60Labels: List<String> = eq60.map(::formatFrequency)

    fun eq60Label(index: Int): String = eq60Labels.getOrElse(index) { "" }

    private fun formatFrequency(freq: Float): String = when {
        freq >= 1000f -> {
            val k = freq / 1000f
            if (k >= 10f || abs(k - k.roundToInt()) < 0.05f) {
                "${k.roundToInt()}K"
            } else {
                String.format(Locale.US, "%.1fK", k)
            }
        }
        else -> freq.roundToInt().toString()
    }
}
