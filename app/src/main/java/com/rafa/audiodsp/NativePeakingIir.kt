package com.rafa.audiodsp

object NativePeakingIir {
    init {
        System.loadLibrary("rafadsp_native")
    }

    @JvmStatic
    external fun updateGains(gains: FloatArray, sampleRate: Float)

    @JvmStatic
    external fun reset()

    @JvmStatic
    external fun processInterleaved(interleaved: FloatArray, frameCount: Int)
}
