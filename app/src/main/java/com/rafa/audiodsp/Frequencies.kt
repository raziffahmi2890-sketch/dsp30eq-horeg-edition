package com.rafa.audiodsp

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Frekuensi standar ISO 1/3-oktaf untuk 30 band EQ global (25 Hz - 20 kHz).
 */
object Frequencies {
    const val BAND_COUNT = 30

    /** Frekuensi pusat ISO 1/3-oktaf dalam Hz, terurut rendah ke tinggi. */
    val iso30: List<Float> = listOf(
        25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f, 200f,
        250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f, 2000f,
        2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 20000f
    )

    val labels30: List<String> = iso30.map(::formatFrequency)

    /** 30 band frekuensi; dipertahankan sebagai alias untuk kompatibilitas. */
    val eq30: List<Float> get() = iso30

    val all: List<String> get() = labels30

    operator fun get(index: Int): String = labels30[index]

    fun getOrElse(index: Int, defaultValue: () -> String): String =
        labels30.getOrNull(index) ?: defaultValue()

    fun frequency(index: Int): Float = iso30.getOrElse(index) { 1000f }

    fun label(index: Int): String = labels30.getOrElse(index) { "" }

    fun eq30Label(index: Int): String = label(index)

    private fun formatFrequency(freq: Float): String = when {
        freq >= 1000f -> {
            val k = freq / 1000f
            if (k >= 10f || kotlin.math.abs(k - k.roundToInt()) < 0.05f) {
                "${k.roundToInt()}K"
            } else {
                String.format(Locale.US, "%.1fK", k)
            }
        }
        kotlin.math.abs(freq - freq.roundToInt()) < 0.05f -> freq.roundToInt().toString()
        else -> String.format(Locale.US, "%.1f", freq)
    }
}
