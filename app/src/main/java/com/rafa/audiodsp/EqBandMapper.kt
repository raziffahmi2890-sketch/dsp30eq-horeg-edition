package com.rafa.audiodsp

import kotlin.math.roundToInt

/**
 * Mapped and interpolates UI frequency bands (5, 10, 15, 30, 35, 45 or Frequencies.BAND_COUNT)
 * to hardware DynamicsProcessing pre/post-EQ bands (up to 128 bands per channel).
 */
object EqBandMapper {

    fun mapToHardwareBands(sourceGains: List<Float>, targetBandCount: Int): List<Float> {
        if (sourceGains.isEmpty() || targetBandCount <= 0) return emptyList()
        if (sourceGains.size == targetBandCount) {
            return sourceGains.map { it.coerceIn(EQ_MIN_DB, EQ_MAX_DB) }
        }

        return List(targetBandCount) { targetIndex ->
            val sourcePos = targetIndex.toFloat() * (sourceGains.size - 1) / (targetBandCount - 1).coerceAtLeast(1)
            val lowerIndex = sourcePos.toInt().coerceIn(0, sourceGains.size - 1)
            val upperIndex = (lowerIndex + 1).coerceAtMost(sourceGains.size - 1)
            val fraction = sourcePos - lowerIndex

            val lowerGain = sourceGains[lowerIndex]
            val upperGain = sourceGains[upperIndex]
            val interpolated = lowerGain + (upperGain - lowerGain) * fraction
            interpolated.coerceIn(EQ_MIN_DB, EQ_MAX_DB)
        }
    }
}
