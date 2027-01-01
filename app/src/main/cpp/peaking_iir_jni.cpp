#include <jni.h>
#include <cstdint>
#include "peaking_iir.h"

namespace {
CascadedPeakingIir left;
CascadedPeakingIir right;
}

extern "C" JNIEXPORT void JNICALL
Java_com_rafa_audiodsp_NativePeakingIir_updateGains(JNIEnv* env, jclass, jfloatArray gains, jfloat sampleRate) {
    jfloat* values = env->GetFloatArrayElements(gains, nullptr);
    if (!values) return;
    left.configure(sampleRate, values);
    right.configure(sampleRate, values);
    env->ReleaseFloatArrayElements(gains, values, JNI_ABORT);
}

extern "C" JNIEXPORT void JNICALL
Java_com_rafa_audiodsp_NativePeakingIir_reset(JNIEnv*, jclass) {
    left.reset();
    right.reset();
}

extern "C" JNIEXPORT void JNICALL
Java_com_rafa_audiodsp_NativePeakingIir_processInterleaved(JNIEnv* env, jclass, jfloatArray interleaved, jint frameCount) {
    jfloat* samples = env->GetFloatArrayElements(interleaved, nullptr);
    if (!samples) return;
    for (jint frame = 0; frame < frameCount; ++frame) {
        const jint leftIndex = frame * 2;
        samples[leftIndex] = left.process(samples[leftIndex]);
        samples[leftIndex + 1] = right.process(samples[leftIndex + 1]);
    }
    env->ReleaseFloatArrayElements(interleaved, samples, 0);
}
