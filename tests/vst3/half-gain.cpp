#include "pluginterfaces/base/ibstream.h"
#include "pluginterfaces/vst/ivstparameterchanges.h"
#include "public.sdk/source/common/pluginview.h"
#include "public.sdk/source/main/pluginfactory.h"
#include "public.sdk/source/vst/vstaudioeffect.h"
#include "public.sdk/source/vst/vsteditcontroller.h"

#include <algorithm>
#include <cstring>
#include <string>
#include <windows.h>

using namespace Steinberg;
using namespace Steinberg::Vst;

namespace {

#ifdef RELAXER_TEST_CLIPPER
const FUID GainId(0xAA362E14, 0x1D3048CF, 0xA6F5DB7A, 0x0D17E6CC);
const FUID ControllerId(0xE569171A, 0x1EF7470F, 0xBA74961C, 0x54332A8B);
constexpr auto EffectName = "Relaxer Clipper";
#else
const FUID GainId(0xAA362E14, 0x1D3048CF, 0xA6F5DB7A, 0x0D17E6CB);
const FUID ControllerId(0xE569171A, 0x1EF7470F, 0xBA74961C, 0x54332A8A);
constexpr auto EffectName = "Relaxer Half Gain";
#endif
constexpr ParamID Amount = 100;
const ViewRect EditorRect{0, 0, 310, 112};

bool readAmount(IBStream *stream, double &value)
{
    int32 bytes{};
    return stream->read(&value, sizeof(value), &bytes) == kResultOk && bytes == sizeof(value)
        && value >= 0 && value <= 1;
}

class TestEditor final : public CPluginView
{
public:
    explicit TestEditor(EditController &controller) : CPluginView(&EditorRect), m_controller(controller) {}

    tresult PLUGIN_API isPlatformTypeSupported(FIDString type) override
    {
        return std::strcmp(type, kPlatformTypeHWND) == 0 ? kResultTrue : kResultFalse;
    }

    tresult PLUGIN_API attached(void *parent, FIDString type) override
    {
        if (isPlatformTypeSupported(type) != kResultTrue)
            return kResultFalse;
        m_panel = CreateWindowExW(0, L"STATIC", L"", WS_CHILD | WS_VISIBLE,
                                   0, 0, EditorRect.getWidth(), EditorRect.getHeight(),
                                   static_cast<HWND>(parent), nullptr, GetModuleHandleW(nullptr), nullptr);
        if (!m_panel)
            return kResultFalse;
        SetWindowLongPtrW(m_panel, GWLP_USERDATA, reinterpret_cast<LONG_PTR>(this));
        m_original = reinterpret_cast<WNDPROC>(SetWindowLongPtrW(
            m_panel, GWLP_WNDPROC, reinterpret_cast<LONG_PTR>(events)));
        m_label = CreateWindowExW(0, L"STATIC", L"", WS_CHILD | WS_VISIBLE,
                                   15, 15, 280, 22, m_panel, nullptr, GetModuleHandleW(nullptr), nullptr);
        addButton(L"50%", 15, 1);
        addButton(L"25%", 140, 2);
        refreshLabel();
        return CPluginView::attached(parent, type);
    }

    tresult PLUGIN_API removed() override
    {
        if (m_panel)
            DestroyWindow(m_panel);
        m_panel = nullptr;
        m_label = nullptr;
        return CPluginView::removed();
    }

private:
    static LRESULT CALLBACK events(HWND window, UINT message, WPARAM wp, LPARAM lp)
    {
        auto *editor = reinterpret_cast<TestEditor *>(GetWindowLongPtrW(window, GWLP_USERDATA));
        if (message == WM_COMMAND && HIWORD(wp) == BN_CLICKED && LOWORD(wp) >= 1 && LOWORD(wp) <= 2) {
            const double value = LOWORD(wp) == 1 ? 0.5 : 0.25;
            auto &controller = editor->m_controller;
            controller.beginEdit(Amount);
            controller.setParamNormalized(Amount, value);
            controller.performEdit(Amount, value);
            controller.endEdit(Amount);
            editor->refreshLabel();
            return 0;
        }
        return CallWindowProcW(editor->m_original, window, message, wp, lp);
    }

    void addButton(const wchar_t *text, int x, int id)
    {
        CreateWindowExW(0, L"BUTTON", text, WS_CHILD | WS_VISIBLE | BS_PUSHBUTTON,
                        x, 46, 100, 33, m_panel, reinterpret_cast<HMENU>(INT_PTR(id)),
                        GetModuleHandleW(nullptr), nullptr);
    }

    void refreshLabel()
    {
        const auto text = L"Amount: " + std::to_wstring(int(m_controller.getParamNormalized(Amount) * 100)) + L"%";
        SetWindowTextW(m_label, text.c_str());
    }

    EditController &m_controller;
    HWND m_panel = nullptr;
    HWND m_label = nullptr;
    WNDPROC m_original = nullptr;
};

class TestController final : public EditController
{
public:
    static FUnknown *create(void *) { return static_cast<IEditController *>(new TestController); }

    tresult PLUGIN_API initialize(FUnknown *context) override
    {
        const auto result = EditController::initialize(context);
        if (result == kResultOk)
            parameters.addParameter(STR16("Amount"), nullptr, 0, 0.5, ParameterInfo::kCanAutomate, Amount);
        return result;
    }

    tresult PLUGIN_API setComponentState(IBStream *stream) override
    {
        double value{};
        return readAmount(stream, value) ? setParamNormalized(Amount, value) : kResultFalse;
    }

    IPlugView *PLUGIN_API createView(FIDString name) override
    {
        return std::strcmp(name, ViewType::kEditor) == 0 ? new TestEditor(*this) : nullptr;
    }
};

class HalfGain final : public AudioEffect
{
public:
    HalfGain() { setControllerClass(ControllerId); }
    static FUnknown *create(void *) { return static_cast<IComponent *>(new HalfGain); }

    tresult PLUGIN_API initialize(FUnknown *context) override
    {
        const auto result = AudioEffect::initialize(context);
        if (result == kResultOk) {
            addAudioInput(STR16("Stereo input"), SpeakerArr::kStereo);
            addAudioOutput(STR16("Stereo output"), SpeakerArr::kStereo);
        }
        return result;
    }

    tresult PLUGIN_API getState(IBStream *stream) override
    {
        return stream->write(&m_amount, sizeof(m_amount), nullptr);
    }

    tresult PLUGIN_API setState(IBStream *stream) override
    {
        return readAmount(stream, m_amount) ? kResultOk : kResultFalse;
    }

    tresult PLUGIN_API process(ProcessData &data) override
    {
        if (data.symbolicSampleSize != kSample32 || data.numInputs != 1 || data.numOutputs != 1 ||
            data.inputs[0].numChannels != 2 || data.outputs[0].numChannels != 2)
            return kResultFalse;
        if (auto *changes = data.inputParameterChanges) {
            for (int32 i = 0; i < changes->getParameterCount(); ++i) {
                auto *queue = changes->getParameterData(i);
                int32 offset{};
                if (queue && queue->getParameterId() == Amount && queue->getPointCount() > 0)
                    queue->getPoint(queue->getPointCount() - 1, offset, m_amount);
            }
        }
        for (int channel = 0; channel < 2; ++channel) {
            const float *in = data.inputs[0].channelBuffers32[channel];
            float *out = data.outputs[0].channelBuffers32[channel];
            for (int frame = 0; frame < data.numSamples; ++frame) {
#ifdef RELAXER_TEST_CLIPPER
                const float limit = float(0.1 + 0.2 * m_amount);
                out[frame] = std::clamp(in[frame], -limit, limit);
#else
                out[frame] = float(m_amount) * in[frame];
#endif
            }
        }
        data.outputs[0].silenceFlags = data.inputs[0].silenceFlags;
        return kResultOk;
    }
private:
    double m_amount = 0.5;
};

} // namespace

BEGIN_FACTORY_DEF("Relaxer Tests", "", "")
DEF_CLASS2(INLINE_UID_FROM_FUID(GainId), PClassInfo::kManyInstances, kVstAudioEffectClass,
           EffectName, kDistributable, PlugType::kFx, "1.1.0", kVstVersionString, HalfGain::create)
DEF_CLASS2(INLINE_UID_FROM_FUID(ControllerId), PClassInfo::kManyInstances, kVstComponentControllerClass,
           "Relaxer Fixture Controller", 0, "", "1.1.0", kVstVersionString, TestController::create)
END_FACTORY
