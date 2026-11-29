#include "audio/vst3-preview.h"

#include <algorithm>
#include <atomic>
#include <cmath>
#include <limits>
#include <mutex>
#include <new>
#include <type_traits>
#include <vector>

namespace relaxer::audio {

struct Vst3PreviewNode {
    const Vst3HostV2 *host;
    void *effect;
    std::mutex use;
    std::atomic<bool> bypassed{false};
    std::atomic<bool> dry{true};
    std::atomic<bool> failed{false};
    std::atomic<int> preparedRate{0};
    int attemptedRate = 0;
    std::uint64_t epoch = 0;
    bool needsReset = true;
    float mix = 0;

    void resetMix()
    {
        mix = 0;
        needsReset = true;
        dry.store(true);
    }

    bool wantsAudio(int rate) const
    {
        return preparedRate.load() == rate && !failed.load() && (!bypassed.load() || !dry.load());
    }
};

namespace {

constexpr int MaxFrames = 512;

struct Preview {
    std::mutex mutex;
    std::atomic<const void *> selectedOutput{nullptr};
    std::atomic<bool> hasPlugin{false};
    std::atomic<int> requestedRate{0}; // -1 is an unsupported PCM format.
    std::vector<Vst3PreviewNode *> nodes;
    std::uint64_t generation = 0;
    std::uint64_t epoch = 1;
    float pcm[2][MaxFrames]{};
    float wet[2][MaxFrames]{};
};

Preview preview;

template<class T>
float readSample(T value)
{
    if constexpr (std::is_same_v<T, float>)
        return std::isfinite(value) ? value : 0;
    else if constexpr (std::is_same_v<T, std::uint8_t>)
        return (int(value) - 128) / 128.0f;
    else
        return float(double(value) / -double(std::numeric_limits<T>::min()));
}

template<class T>
T writeSample(double value)
{
    if constexpr (std::is_same_v<T, float>)
        return float(std::clamp(value, -double(std::numeric_limits<float>::max()),
                                      double(std::numeric_limits<float>::max())));
    else if constexpr (std::is_same_v<T, std::uint8_t>)
        return T(std::clamp(std::round(value * 128 + 128), 0.0, 255.0));
    else
        return T(std::clamp(std::round(value * -double(std::numeric_limits<T>::min())),
                            double(std::numeric_limits<T>::min()),
                            double(std::numeric_limits<T>::max())));
}

void processEffect(Vst3PreviewNode &node, float **pcm, float **wet, int count,
                   int rate, std::int64_t position)
{
    if (!node.wantsAudio(rate))
        return;
    std::unique_lock lock(node.use, std::try_to_lock);
    if (!lock || !node.wantsAudio(rate))
        return;

    if (node.epoch != preview.epoch) {
        node.epoch = preview.epoch;
        node.resetMix();
    }
    const bool bypassed = node.bypassed.load();
    if (bypassed && node.mix == 0) {
        node.needsReset = true;
        return;
    }

    const bool ready = !node.needsReset || node.host->reset(node.effect);
    node.needsReset = false;
    if (!ready || !node.host->process(node.effect, pcm, wet, count, position) ||
        !std::all_of(wet[0], wet[0] + count, [](float value) { return std::isfinite(value); }) ||
        !std::all_of(wet[1], wet[1] + count, [](float value) { return std::isfinite(value); })) {
        node.failed.store(true);
        node.resetMix();
        return;
    }

    const float step = 1.0f / std::max(1, rate / 100); // 10 ms crossfade.
    for (int frame = 0; frame < count; ++frame) {
        node.mix = bypassed ? std::max(0.0f, node.mix - step) : std::min(1.0f, node.mix + step);
        for (int channel = 0; channel < 2; ++channel) {
            const double dry = pcm[channel][frame];
            pcm[channel][frame] = writeSample<float>(dry + (double(wet[channel][frame]) - dry) * node.mix);
        }
    }
    node.dry.store(node.mix == 0);
    if (node.mix == 0)
        node.needsReset = true;
}

template<class T>
void renderChain(void *peq, T *samples, int frames, int rate, int format, std::int64_t position)
{
    float *pcm[] = {preview.pcm[0], preview.pcm[1]};
    float *wet[] = {preview.wet[0], preview.wet[1]};
    for (int offset = 0; offset < frames;) {
        const bool active = std::any_of(preview.nodes.begin(), preview.nodes.end(),
            [rate](const auto *node) { return node && node->wantsAudio(rate); });
        if (!active) {
            relaxer_peq_process(peq, samples + 2 * offset, frames - offset, 2, rate, format);
            break;
        }

        const int count = std::min(MaxFrames, frames - offset);
        for (int frame = 0; frame < count; ++frame)
            for (int channel = 0; channel < 2; ++channel)
                pcm[channel][frame] = readSample(samples[2 * (offset + frame) + channel]);

        for (auto *node : preview.nodes) {
            if (node)
                processEffect(*node, pcm, wet, count, rate, position + offset);
            else
                processPeqStereoPlanar(peq, pcm, count, rate, format);
        }

        for (int frame = 0; frame < count; ++frame)
            for (int channel = 0; channel < 2; ++channel)
                samples[2 * (offset + frame) + channel] = writeSample<T>(pcm[channel][frame]);
        offset += count;
    }
}

} // namespace

extern "C" Vst3PreviewNode *relaxer_vst3_create_node(const Vst3HostV2 *host, void *effect)
{
    return new (std::nothrow) Vst3PreviewNode{host, effect};
}

extern "C" void relaxer_vst3_destroy_node(Vst3PreviewNode *node)
{
    delete node;
}

extern "C" void relaxer_vst3_set_chain(Vst3PreviewNode *const *nodes, int count)
{
    std::vector<Vst3PreviewNode *> replacement;
    if (count > 0)
        replacement.assign(nodes, nodes + count);
    std::lock_guard lock(preview.mutex);
    preview.nodes.swap(replacement);
    preview.hasPlugin.store(std::any_of(preview.nodes.begin(), preview.nodes.end(),
                                       [](const auto *node) { return node != nullptr; }));
    ++preview.epoch;
}

extern "C" void relaxer_vst3_select_output(const void *output)
{
    if (preview.selectedOutput.load() == output)
        return;
    std::lock_guard lock(preview.mutex);
    preview.selectedOutput.store(output);
    preview.requestedRate.store(0);
    ++preview.epoch;
}

extern "C" void relaxer_vst3_set_bypass(Vst3PreviewNode *node, bool bypassed)
{
    node->bypassed.store(bypassed);
}

extern "C" bool relaxer_vst3_is_dry(const Vst3PreviewNode *node)
{
    return node->dry.load() || node->preparedRate.load() != preview.requestedRate.load();
}

extern "C" Vst3PreviewStatus relaxer_vst3_service(Vst3PreviewNode *node)
{
    using Status = Vst3PreviewStatus;
    const int rate = preview.requestedRate.load();
    if (rate < 0)
        return Status::UnsupportedFormat;
    if (rate == 0)
        return Status::WaitingForAudio;
    if (node->attemptedRate != rate) {
        std::lock_guard lock(node->use);
        node->attemptedRate = rate;
        node->preparedRate.store(node->host->prepare(node->effect, rate, MaxFrames) ? rate : 0);
        node->failed.store(false);
        node->resetMix();
    }
    if (node->preparedRate.load() != rate)
        return Status::UnsupportedEffect;
    return node->failed.load() ? Status::ProcessingError : Status::Ready;
}

extern "C" bool relaxer_vst3_capture_state(Vst3PreviewNode *node, Vst3StateView *state)
{
    std::lock_guard lock(node->use);
    return node->host->captureState(node->effect, state) != 0;
}

extern "C" void relaxer_vst3_render(void *peq, const void *output, std::uint64_t generation,
                                   void *samples, int frames, int channels, int rate, int format,
                                   bool stereo, std::int64_t position)
{
    const auto peqOnly = [&] { relaxer_peq_process(peq, samples, frames, channels, rate, format); };
    if (!output || !preview.hasPlugin.load() || preview.selectedOutput.load() != output) {
        peqOnly();
        return;
    }

    std::unique_lock lock(preview.mutex, std::try_to_lock);
    if (!lock || preview.selectedOutput.load() != output || generation < preview.generation ||
        !samples || frames <= 0) {
        peqOnly();
        return;
    }
    if (generation != preview.generation) {
        preview.generation = generation;
        ++preview.epoch;
    }
    if (!stereo || channels != 2 || rate < 8000 || rate > 384000 || format < 1 || format > 4) {
        if (preview.requestedRate.exchange(-1) != -1)
            ++preview.epoch;
        peqOnly();
        return;
    }
    preview.requestedRate.store(rate);

    switch (format) {
    case 1: renderChain(peq, static_cast<std::uint8_t *>(samples), frames, rate, format, position); break;
    case 2: renderChain(peq, static_cast<std::int16_t *>(samples), frames, rate, format, position); break;
    case 3: renderChain(peq, static_cast<std::int32_t *>(samples), frames, rate, format, position); break;
    case 4: renderChain(peq, static_cast<float *>(samples), frames, rate, format, position); break;
    }
}

} // namespace relaxer::audio
