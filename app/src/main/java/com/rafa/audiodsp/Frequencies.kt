package com.rafa.audiodsp

/**
 * Label frekuensi untuk 10 band EQ DynamicsProcessing.
 * 30 fader pada UI dipetakan ke 10 band ini (3 fader per band).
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
}
