#pragma once

#include "pluginterfaces/base/funknownimpl.h"
#include "pluginterfaces/gui/iplugview.h"

#include <string>
#include <windows.h>

namespace relaxer::audio {

class Vst3Editor final : public Steinberg::U::Implements<Steinberg::U::Directly<Steinberg::IPlugFrame>>
{
public:
    ~Vst3Editor() override;
    int show(Steinberg::IPtr<Steinberg::IPlugView> view, const std::wstring &name, HWND owner);
    bool raise() const;
    void close();
    Steinberg::tresult PLUGIN_API resizeView(Steinberg::IPlugView *view,
                                            Steinberg::ViewRect *size) override;

private:
    static LRESULT CALLBACK dispatch(HWND window, UINT message, WPARAM wparam, LPARAM lparam);
    void applyScale();
    void detach();
    void sizeClient(int width, int height);

    Steinberg::IPtr<Steinberg::IPlugView> m_view;
    HWND m_window = nullptr;
    bool m_attached = false;
    bool m_resizing = false;
};

} // namespace relaxer::audio
