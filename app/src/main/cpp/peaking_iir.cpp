#include "peaking_iir.h"
#include <algorithm>

void PeakingBiquad::configure(float sampleRate, float frequency, float gainDb, float q) {
    const float w0 = std::clamp(2.0f * 3.14159265358979323846f * frequency / sampleRate, 1e-6f, 3.14159265358979323846f - 1e-6f);
    const float cosW0 = std::cos(w0);
    const float sinW0 = std::sin(w0);
    const float alpha = sinW0 / (2.0f * q);
    const float aGain = std::pow(10.0f, gainDb / 40.0f);
    const float a0 = 1.0f + alpha / aGain;

    b0 = (1.0f + alpha * aGain) / a0;
    b1 = (-2.0f * cosW0) / a0;
    b2 = (1.0f - alpha * aGain) / a0;
    a1 = (-2.0f * cosW0) / a0;
    a2 = (1.0f - alpha / aGain) / a0;
}

float PeakingBiquad::process(float input) {
    const float output = b0 * input + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
    x2 = x1;
    x1 = input;
    y2 = y1;
    y1 = output;
    return std::clamp(output, -1.0f, 1.0f);
}

void PeakingBiquad::reset() {
    x1 = x2 = y1 = y2 = 0.0f;
}

void CascadedPeakingIir::configure(float sampleRate, const float* gains) {
    static const float frequencies[kBandCount] = {
        25.0f,31.5f,40.0f,50.0f,63.0f,80.0f,100.0f,125.0f,160.0f,200.0f,
        250.0f,315.0f,400.0f,500.0f,630.0f,800.0f,1000.0f,1250.0f,1600.0f,2000.0f,
        2500.0f,3150.0f,4000.0f,5000.0f,6300.0f,8000.0f,10000.0f,12500.0f,16000.0f,20000.0f
    };
    for (int i = 0; i < kBandCount; ++i) {
        float gain = std::clamp(gains[i], -15.0f, 15.0f);
        filters_[i].configure(sampleRate, frequencies[i], gain, kQ);
    }
}

void CascadedPeakingIir::reset() {
    for (auto& filter : filters_) filter.reset();
}

float CascadedPeakingIir::process(float input) {
    float output = input;
    for (auto& filter : filters_) output = filter.process(output);
    return output;
}
