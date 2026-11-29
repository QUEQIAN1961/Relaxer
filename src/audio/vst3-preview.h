#pragma once

#include "audio/peq-api.h"
#include "audio/vst3/host-api.h"

namespace relaxer::audio {

enum class Vst3PreviewStatus : std::int32_t {
    WaitingForAudio,
    Ready,
    UnsupportedFormat,
    UnsupportedEffect,
    ProcessingError,
};

struct Vst3PreviewNode;

extern "C" {
// The UI owns each plugin instance and may destroy a node once it has been
// removed from the chain. A null entry is the PEQ position.
RELAXER_DSP_API Vst3PreviewNode *relaxer_vst3_create_node(const Vst3HostV2 *host, void *effect);
RELAXER_DSP_API void relaxer_vst3_destroy_node(Vst3PreviewNode *node);
RELAXER_DSP_API void relaxer_vst3_set_chain(Vst3PreviewNode *const *nodes, int count);
RELAXER_DSP_API void relaxer_vst3_select_output(const void *output);
RELAXER_DSP_API void relaxer_vst3_set_bypass(Vst3PreviewNode *node, bool bypassed);
RELAXER_DSP_API bool relaxer_vst3_is_dry(const Vst3PreviewNode *node);
RELAXER_DSP_API Vst3PreviewStatus relaxer_vst3_service(Vst3PreviewNode *node);
RELAXER_DSP_API bool relaxer_vst3_capture_state(Vst3PreviewNode *node, Vst3StateView *state);

// Processes one converted Qt PCM buffer, including its existing PEQ.
RELAXER_DSP_API void relaxer_vst3_render(void *peq, const void *output, std::uint64_t generation,
                                       void *samples, int frames, int channels, int rate, int format,
                                       bool stereo, std::int64_t positionSamples);
}

} // namespace relaxer::audio
