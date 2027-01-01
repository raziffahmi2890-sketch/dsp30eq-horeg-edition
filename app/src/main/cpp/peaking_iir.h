#pragma once
#include <array>
#include <cmath>
#include <cstdint>

class PeakingBiquad {
public:
    float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
    float a1 = 0.0f, a2 = 0.0f;
    float x1 = 0.0f, x2 = 0.0f, y1 = 0.0f, y2 = 0.0f;

    void configure(float sampleRate, float frequency, float gainDb, float q);
    float process(float input);
    void reset();
};

class CascadedPeakingIir {
public:
    static constexpr int kBandCount = 30;
    static constexpr float kQ = 4.318473757f;

    void configure(float sampleRate, const float* gains);
    void reset();
    float process(float input);

private:
    std::array<PeakingBiquad, kBandCount> filters_;
};
