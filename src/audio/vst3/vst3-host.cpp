#include "host-api.h"
#include "vst3-editor.h"

#include "pluginterfaces/base/funknownimpl.h"
#include "pluginterfaces/vst/ivsteditcontroller.h"
#include "pluginterfaces/vst/ivstprocesscontext.h"
#include "public.sdk/source/common/memorystream.h"
#include "public.sdk/source/vst/hosting/connectionproxy.h"
#include "public.sdk/source/vst/hosting/hostclasses.h"
#include "public.sdk/source/vst/hosting/module.h"
#include "public.sdk/source/vst/hosting/parameterchanges.h"
#include "public.sdk/source/vst/hosting/processdata.h"
#include "public.sdk/source/vst/utility/stringconvert.h"

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdio>
#include <filesystem>
#include <map>
#include <memory>
#include <vector>

namespace {

using namespace Steinberg;
using namespace Steinberg::Vst;
using VST3::Hosting::Module;
using relaxer::audio::Vst3ParameterValue;
using relaxer::audio::Vst3PluginInfo;
using relaxer::audio::Vst3StateView;
constexpr std::uint32_t MaxStateBytes = 32 * 1024 * 1024;

class ComponentHandler final : public U::Implements<U::Directly<IComponentHandler>>
{
public:
    void setParameters(IEditController &controller)
    {
        std::vector<ParamID> ids;
        const int32 count = controller.getParameterCount();
        for (int32 i = 0; i < count; ++i) {
            ParameterInfo info{};
            if (controller.getParameterInfo(i, info) == kResultOk)
                ids.push_back(info.id);
        }
        std::sort(ids.begin(), ids.end());
        ids.erase(std::unique(ids.begin(), ids.end()), ids.end());
        m_count = ids.size();
        m_slots = std::make_unique<Slot[]>(m_count);
        for (std::size_t i = 0; i < m_count; ++i)
            m_slots[i].id = ids[i];
        m_changes.setMaxParameters(int32(m_count));
    }

    tresult PLUGIN_API beginEdit(ParamID) override { return kResultOk; }
    tresult PLUGIN_API performEdit(ParamID id, ParamValue value) override
    {
        if (!m_count || !std::isfinite(value))
            return kInvalidArgument;
        auto *end = m_slots.get() + m_count;
        auto *slot = std::lower_bound(m_slots.get(), end, id,
            [](const Slot &entry, ParamID target) { return entry.id < target; });
        if (slot == end || slot->id != id)
            return kInvalidArgument;
        slot->value.store(std::clamp(value, 0.0, 1.0), std::memory_order_relaxed);
        slot->pending.store(true, std::memory_order_release);
        return kResultOk;
    }

    tresult PLUGIN_API endEdit(ParamID) override { return kResultOk; }
    tresult PLUGIN_API restartComponent(int32 flags) override
    {
        // An active preview cannot renegotiate its buses or acquire latency.
        if (flags & (kReloadComponent | kIoChanged | kLatencyChanged))
            needsReconfigure.store(true);
        return kResultOk;
    }

    IParameterChanges *takeChanges()
    {
        m_changes.clearQueue();
        for (std::size_t i = 0; i < m_count; ++i) {
            auto &slot = m_slots[i];
            if (!slot.pending.exchange(false, std::memory_order_acquire))
                continue;
            int32 index{};
            // The SDK queues reserve points when constructed. Each changed
            // parameter gets one value at the start of this block.
            if (auto *queue = m_changes.addParameterData(slot.id, index))
                queue->addPoint(0, slot.value.load(std::memory_order_relaxed), index);
        }
        return m_changes.getParameterCount() ? &m_changes : nullptr;
    }

    void pendingEdits(std::vector<Vst3ParameterValue> &values) const
    {
        values.clear();
        for (std::size_t i = 0; i < m_count; ++i) {
            const auto &slot = m_slots[i];
            if (slot.pending.load(std::memory_order_acquire))
                values.push_back({slot.id, slot.value.load(std::memory_order_relaxed)});
        }
    }

    std::atomic<bool> needsReconfigure{false};

private:
    struct Slot {
        ParamID id = 0;
        std::atomic<ParamValue> value{0};
        std::atomic<bool> pending{false};
    };
    std::size_t m_count = 0;
    std::unique_ptr<Slot[]> m_slots;
    ParameterChanges m_changes;
};

// A full module lifetime spans every instance of its factory, including
// instances temporarily held while switching between saved chains.
struct LoadedModule {
    explicit LoadedModule(Module::Ptr resolved) : module(std::move(resolved))
    {
        module->getFactory().setHostContext(application.get());
    }
    ~LoadedModule() { module->getFactory().setHostContext(nullptr); }

    IPtr<HostApplication> application = owned(new HostApplication);
    Module::Ptr module;
};

std::shared_ptr<LoadedModule> loadModule(const std::filesystem::path &path, std::string &error)
{
    // All module opens and closes belong to the player UI thread.
    static std::map<std::wstring, std::weak_ptr<LoadedModule>> modules;
    const auto key = path.native();
    for (auto it = modules.begin(); it != modules.end();) {
        if (it->second.expired())
            it = modules.erase(it);
        else
            ++it;
    }
    if (const auto it = modules.find(key); it != modules.end()) {
        if (auto loaded = it->second.lock())
            return loaded;
    }
    auto module = Module::create(path.generic_u8string(), error);
    if (!module)
        return {};
    auto loaded = std::make_shared<LoadedModule>(std::move(module));
    modules.emplace(key, loaded);
    return loaded;
}

class PreviewEffect
{
public:
    explicit PreviewEffect(std::shared_ptr<LoadedModule> loadedModule) : module(std::move(loadedModule)) {}

    ~PreviewEffect()
    {
        if (editor)
            editor->close();
        deactivate();
        if (controller && (controllerInitialized || singleComponent))
            controller->setComponentHandler(nullptr);
        if (componentConnection)
            componentConnection->disconnect();
        if (controllerConnection)
            controllerConnection->disconnect();
        if (controllerInitialized)
            controller->terminate();
        if (componentInitialized)
            component->terminate();
    }

    bool initialize(const VST3::Hosting::ClassInfo &info)
    {
        name = info.name();
        const auto &factory = module->module->getFactory();
        component = factory.createInstance<IComponent>(info.ID());
        if (!component || component->initialize(module->application.get()) != kResultOk)
            return false;
        componentInitialized = true;
        processor = FUnknownPtr<IAudioProcessor>(component.get());
        if (!processor || processor->canProcessSampleSize(kSample32) != kResultTrue ||
            component->getBusCount(kAudio, kInput) < 1 ||
            component->getBusCount(kAudio, kOutput) < 1)
            return false;

        controller = FUnknownPtr<IEditController>(component.get());
        singleComponent = bool(controller);
        if (!singleComponent) {
            TUID id{};
            if (component->getControllerClassId(id) == kResultTrue) {
                controller = factory.createInstance<IEditController>(VST3::UID(id));
                if (!controller || controller->initialize(module->application.get()) != kResultOk)
                    return false;
                controllerInitialized = true;
            }
        }
        if (controller) {
            if (controllerInitialized) {
                auto initial = owned(new MemoryStream);
                if (component->getState(initial) == kResultOk && initial->getSize() > 0) {
                    initial->seek(0, IBStream::kIBSeekSet, nullptr);
                    controller->setComponentState(initial);
                }
            }
            handler->setParameters(*controller);
            controller->setComponentHandler(handler.get());
        }

        if (controllerInitialized) {
            const FUnknownPtr<IConnectionPoint> source(component.get());
            const FUnknownPtr<IConnectionPoint> destination(controller.get());
            if (source && destination) {
                componentConnection = owned(new ConnectionProxy(source));
                controllerConnection = owned(new ConnectionProxy(destination));
                if (componentConnection->connect(destination) != kResultOk ||
                    controllerConnection->connect(source) != kResultOk)
                    return false;
            }
        }
        return true;
    }

    bool hasController() const { return controller.get() != nullptr; }

    int showEditor(HWND owner)
    {
        if (!controller)
            return -1;
        if (editor && editor->raise())
            return 1;
        auto view = owned(controller->createView(ViewType::kEditor));
        if (!view)
            return -1;
        const auto wideName = Steinberg::Vst::StringConvert::convert(name);
        if (!editor)
            editor = owned(new relaxer::audio::Vst3Editor);
        return editor->show(std::move(view), std::wstring(wideName.begin(), wideName.end()), owner);
    }

    bool captureState(Vst3StateView &state)
    {
        auto componentStream = owned(new MemoryStream);
        auto controllerStream = owned(new MemoryStream);
        const auto componentResult = component->getState(componentStream);
        const auto controllerResult = controller ? controller->getState(controllerStream) : kNotImplemented;
        if (!validState(componentResult, *componentStream) ||
            !validState(controllerResult, *controllerStream))
            return false;
        capturedComponent = std::move(componentStream);
        capturedController = std::move(controllerStream);
        handler->pendingEdits(capturedEdits);
        state = {
            reinterpret_cast<const std::uint8_t *>(capturedComponent->getData()),
            reinterpret_cast<const std::uint8_t *>(capturedController->getData()),
            capturedEdits.data(),
            std::uint32_t(capturedComponent->getSize()), std::uint32_t(capturedController->getSize()),
            std::uint32_t(capturedEdits.size())
        };
        return true;
    }

    bool restoreState(const Vst3StateView &state)
    {
        if (state.componentSize > MaxStateBytes || state.controllerSize > MaxStateBytes)
            return false;
        if (state.componentSize) {
            auto stream = owned(new MemoryStream(const_cast<std::uint8_t *>(state.component), state.componentSize));
            if (component->setState(stream) != kResultOk)
                return false;
            if (controller) {
                stream->seek(0, IBStream::kIBSeekSet, nullptr);
                const auto result = controller->setComponentState(stream);
                if (result != kResultOk && result != kNotImplemented)
                    return false;
            }
        }
        if (state.controllerSize && controller) {
            auto stream = owned(new MemoryStream(const_cast<std::uint8_t *>(state.controller), state.controllerSize));
            if (controller->setState(stream) != kResultOk)
                return false;
        }
        if (controller) {
            for (std::uint32_t i = 0; i < state.pendingCount; ++i) {
                const auto &edit = state.pendingEdits[i];
                if (handler->performEdit(edit.id, edit.value) == kResultOk)
                    controller->setParamNormalized(edit.id, std::clamp(edit.value, 0.0, 1.0));
            }
        }
        return true;
    }

    bool prepare(int rate, int maxFrames)
    {
        deactivate();
        handler->needsReconfigure.store(false);
        auto inputs = stereoArrangement(kInput);
        auto outputs = stereoArrangement(kOutput);
        if (inputs.empty() || outputs.empty())
            return false;
        processor->setBusArrangements(inputs.data(), int32(inputs.size()),
                                      outputs.data(), int32(outputs.size()));
        if (!activateMainStereo(kInput) || !activateMainStereo(kOutput))
            return false;

        ProcessSetup setup{kRealtime, kSample32, maxFrames, double(rate)};
        if (processor->setupProcessing(setup) != kResultOk)
            return false;
        data.prepare(*component, 0, kSample32);
        if (component->setActive(true) != kResultOk)
            return false;
        active = true;

        if (processor->getLatencySamples() != 0 || !startProcessing()) {
            deactivate();
            return false;
        }
        sampleRate = rate;
        maxBlock = maxFrames;
        return true;
    }

    bool reset()
    {
        if (!active || handler->needsReconfigure.load())
            return false;
        stopProcessing();
        return startProcessing();
    }

    bool process(float **input, float **output, int frames, std::int64_t position)
    {
        if (!processing || frames <= 0 || frames > maxBlock || handler->needsReconfigure.load())
            return false;

        data.setChannelBuffers(kInput, 0, input, 2);
        data.setChannelBuffers(kOutput, 0, output, 2);
        data.inputs[0].silenceFlags = 0;
        data.outputs[0].silenceFlags = 0;
        std::fill_n(output[0], frames, 0.0f);
        std::fill_n(output[1], frames, 0.0f);

        context.state = ProcessContext::kPlaying;
        context.sampleRate = sampleRate;
        context.projectTimeSamples = position;
        data.processContext = &context;
        data.processMode = kRealtime;
        data.numSamples = frames;
        data.inputParameterChanges = handler->takeChanges();
        return processor->process(data) == kResultOk && !handler->needsReconfigure.load();
    }

private:
    static bool validState(tresult result, const MemoryStream &state)
    {
        return (result == kResultOk || (result == kNotImplemented && state.getSize() == 0)) &&
            state.getSize() >= 0 && state.getSize() <= MaxStateBytes;
    }

    std::vector<SpeakerArrangement> stereoArrangement(BusDirection direction)
    {
        const int count = component->getBusCount(kAudio, direction);
        if (count < 1)
            return {};
        std::vector<SpeakerArrangement> arrangements(count);
        arrangements[0] = SpeakerArr::kStereo;
        for (int i = 1; i < count; ++i)
            processor->getBusArrangement(direction, i, arrangements[i]);
        return arrangements;
    }

    bool activateMainStereo(BusDirection direction)
    {
        SpeakerArrangement arrangement{};
        BusInfo bus{};
        if (processor->getBusArrangement(direction, 0, arrangement) != kResultOk ||
            arrangement != SpeakerArr::kStereo ||
            component->getBusInfo(kAudio, direction, 0, bus) != kResultOk ||
            bus.busType != kMain || bus.channelCount != 2 ||
            component->activateBus(kAudio, direction, 0, true) != kResultOk)
            return false;

        for (int i = 1; i < component->getBusCount(kAudio, direction); ++i) {
            if (component->getBusInfo(kAudio, direction, i, bus) != kResultOk || bus.busType == kMain)
                return false;
            const auto result = component->activateBus(kAudio, direction, i, false);
            if (result != kResultOk && (bus.flags & BusInfo::kDefaultActive))
                return false;
        }
        for (int i = 0; i < component->getBusCount(kEvent, direction); ++i)
            component->activateBus(kEvent, direction, i, false);
        return true;
    }

    bool startProcessing()
    {
        const auto result = processor->setProcessing(true);
        processing = result == kResultOk || result == kNotImplemented;
        return processing;
    }

    void stopProcessing()
    {
        if (processing) {
            processing = false;
            processor->setProcessing(false);
        }
    }

    void deactivate()
    {
        stopProcessing();
        if (active) {
            active = false;
            component->setActive(false);
        }
    }

    IPtr<ComponentHandler> handler = owned(new ComponentHandler);
    std::shared_ptr<LoadedModule> module;
    IPtr<IComponent> component;
    IPtr<IAudioProcessor> processor;
    IPtr<IEditController> controller;
    IPtr<ConnectionProxy> componentConnection;
    IPtr<ConnectionProxy> controllerConnection;
    IPtr<relaxer::audio::Vst3Editor> editor;
    IPtr<MemoryStream> capturedComponent;
    IPtr<MemoryStream> capturedController;
    std::vector<Vst3ParameterValue> capturedEdits;
    std::string name;
    HostProcessData data;
    ProcessContext context{};
    int sampleRate = 0;
    int maxBlock = 0;
    bool componentInitialized = false;
    bool controllerInitialized = false;
    bool singleComponent = false;
    bool active = false;
    bool processing = false;
};

void *openEffect(const wchar_t *path, const char *classId, Vst3PluginInfo *result,
                 char *error, std::uint32_t capacity) noexcept
{
    const auto fail = [=](const char *message) -> void * {
        if (error && capacity)
            std::snprintf(error, capacity, "%s", message);
        return nullptr;
    };
    try {
        // Resolve bundles as UTF-16 paths before passing the module to the SDK.
        // The SDK's Windows bundle loader uses the system code page for this step.
        auto modulePath = std::filesystem::path(path);
        if (std::filesystem::is_directory(modulePath))
            modulePath = modulePath / L"Contents" / L"x86_64-win" / modulePath.filename();
        std::string description;
        const auto module = loadModule(std::filesystem::weakly_canonical(modulePath), description);
        if (!module)
            return fail(description.empty() ? "Could not load the VST3 module." : description.c_str());
        for (const auto &info : module->module->getFactory().classInfos()) {
            const auto id = info.ID().toString();
            if (classId && *classId && id != classId)
                continue;
            const auto &sub = info.subCategories();
            if (info.category() != kVstAudioEffectClass ||
                std::find(sub.begin(), sub.end(), PlugType::kFx) == sub.end() ||
                std::find(sub.begin(), sub.end(), PlugType::kInstrument) != sub.end())
                continue;
            auto effect = std::make_unique<PreviewEffect>(module);
            if (effect->initialize(info)) {
                if (result) {
                    std::snprintf(result->classId, sizeof(result->classId), "%s", id.c_str());
                    std::snprintf(result->name, sizeof(result->name), "%s", info.name().c_str());
                    result->hasController = effect->hasController();
                }
                return effect.release();
            }
        }
        return fail("No supported VST3 audio effect in this module.");
    } catch (...) {
        return fail("The VST3 effect failed during initialization.");
    }
}

void closeEffect(void *effect) noexcept
{
    delete static_cast<PreviewEffect *>(effect);
}

std::int32_t prepareEffect(void *effect, std::int32_t rate, std::int32_t maxFrames) noexcept
{
    try {
        return static_cast<PreviewEffect *>(effect)->prepare(rate, maxFrames);
    } catch (...) {
        return 0;
    }
}

std::int32_t resetEffect(void *effect) noexcept
{
    try {
        return static_cast<PreviewEffect *>(effect)->reset();
    } catch (...) {
        return 0;
    }
}

std::int32_t processEffect(void *effect, float **input, float **output, std::int32_t frames,
                           std::int64_t position) noexcept
{
    try {
        return static_cast<PreviewEffect *>(effect)->process(input, output, frames, position);
    } catch (...) {
        return 0;
    }
}

} // namespace

extern "C" __declspec(dllexport) const relaxer::audio::Vst3HostV2 *relaxer_vst3_host_v2() noexcept
{
    static const relaxer::audio::Vst3HostV2 api = {
        sizeof(api), openEffect, closeEffect, prepareEffect, resetEffect, processEffect,
        [](void *effect, Vst3StateView *state) noexcept -> std::int32_t {
            try { return static_cast<PreviewEffect *>(effect)->captureState(*state); }
            catch (...) { return 0; }
        },
        [](void *effect, const Vst3StateView *state) noexcept -> std::int32_t {
            try { return static_cast<PreviewEffect *>(effect)->restoreState(*state); }
            catch (...) { return 0; }
        },
        [](void *effect, void *owner) noexcept -> std::int32_t {
            try { return static_cast<PreviewEffect *>(effect)->showEditor(static_cast<HWND>(owner)); }
            catch (...) { return 0; }
        }
    };
    return &api;
}
