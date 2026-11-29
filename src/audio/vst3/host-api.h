#pragma once

#include <cstdint>

namespace relaxer::audio {

// All instances are created and destroyed by the MSVC host. Buffers belong
// to the caller. No compiler-specific C++ types cross this DLL boundary.
struct Vst3PluginInfo {
    char classId[33];
    char name[128];
    std::int32_t hasController;
};

struct Vst3ParameterValue {
    std::uint32_t id;
    double value;
};

struct Vst3StateView {
    const std::uint8_t *component;
    const std::uint8_t *controller;
    const Vst3ParameterValue *pendingEdits;
    std::uint32_t componentSize;
    std::uint32_t controllerSize;
    std::uint32_t pendingCount;
};

struct Vst3HostV2 {
    std::uint32_t size;
    void *(*open)(const wchar_t *path, const char *classId, Vst3PluginInfo *info,
                  char *error, std::uint32_t capacity) noexcept;
    void (*close)(void *) noexcept;
    std::int32_t (*prepare)(void *, std::int32_t rate, std::int32_t maxFrames) noexcept;
    std::int32_t (*reset)(void *) noexcept;
    std::int32_t (*process)(void *, float **input, float **output, std::int32_t frames,
                            std::int64_t positionSamples) noexcept;
    // Captured buffers remain valid until the next capture on that instance or close.
    std::int32_t (*captureState)(void *, Vst3StateView *state) noexcept;
    std::int32_t (*restoreState)(void *, const Vst3StateView *state) noexcept;
    // The owner is the Relaxer window's HWND. An unsupported view returns -1.
    std::int32_t (*showEditor)(void *, void *owner) noexcept;
};

using GetVst3HostV2 = const Vst3HostV2 *(*)() noexcept;

} // namespace relaxer::audio
