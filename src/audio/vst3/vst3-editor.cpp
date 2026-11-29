#include "vst3-editor.h"

#include "pluginterfaces/gui/iplugviewcontentscalesupport.h"

namespace relaxer::audio {
namespace {

using namespace Steinberg;
constexpr auto WindowClass = L"RelaxerVst3EditorWindow";
constexpr DWORD WindowExStyle = WS_EX_TOOLWINDOW;

RECT outerSize(HWND window, int width, int height)
{
    RECT rect{0, 0, width, height};
    AdjustWindowRectExForDpi(&rect, DWORD(GetWindowLongPtrW(window, GWL_STYLE)),
                             FALSE, WindowExStyle, GetDpiForWindow(window));
    return rect;
}

} // namespace

Vst3Editor::~Vst3Editor()
{
    close();
}

bool Vst3Editor::raise() const
{
    if (!m_window)
        return false;
    ShowWindow(m_window, SW_SHOWNORMAL);
    SetForegroundWindow(m_window);
    return true;
}

int Vst3Editor::show(IPtr<IPlugView> view, const std::wstring &name, HWND owner)
{
    if (!view || view->isPlatformTypeSupported(kPlatformTypeHWND) != kResultTrue)
        return -1;

    ViewRect size{};
    if (view->getSize(&size) != kResultOk || size.getWidth() <= 0 || size.getHeight() <= 0)
        return 0;

    WNDCLASSW klass{};
    klass.style = CS_DBLCLKS;
    klass.lpfnWndProc = dispatch;
    klass.hInstance = GetModuleHandleW(nullptr);
    klass.hCursor = LoadCursorW(nullptr, MAKEINTRESOURCEW(32512)); // IDC_ARROW
    klass.hbrBackground = reinterpret_cast<HBRUSH>(COLOR_WINDOW + 1);
    klass.lpszClassName = WindowClass;
    if (!RegisterClassW(&klass) && GetLastError() != ERROR_CLASS_ALREADY_EXISTS)
        return 0;

    DWORD style = WS_CAPTION | WS_SYSMENU | WS_CLIPCHILDREN | WS_CLIPSIBLINGS;
    if (view->canResize() == kResultTrue)
        style |= WS_THICKFRAME;
    m_view = std::move(view);
    m_window = CreateWindowExW(WindowExStyle, WindowClass, name.c_str(), style,
                              CW_USEDEFAULT, CW_USEDEFAULT, size.getWidth(), size.getHeight(),
                              owner, nullptr, klass.hInstance, this);
    if (!m_window) {
        m_view.reset();
        return 0;
    }

    sizeClient(size.getWidth(), size.getHeight());
    m_view->setFrame(this);
    applyScale();
    if (m_view->attached(m_window, kPlatformTypeHWND) != kResultOk) {
        close();
        return 0;
    }
    m_attached = true;
    raise();
    return 1;
}

void Vst3Editor::applyScale()
{
    if (const FUnknownPtr<IPlugViewContentScaleSupport> scale(m_view.get()); scale)
        scale->setContentScaleFactor(float(GetDpiForWindow(m_window)) / 96.0f);
}

void Vst3Editor::detach()
{
    if (!m_view)
        return;
    if (m_attached) {
        m_attached = false;
        m_view->removed();
    }
    m_view->setFrame(nullptr);
    m_view.reset();
}

void Vst3Editor::close()
{
    if (m_window) {
        detach();
        DestroyWindow(m_window);
    }
}

void Vst3Editor::sizeClient(int width, int height)
{
    const auto rect = outerSize(m_window, width, height);
    SetWindowPos(m_window, nullptr, 0, 0, rect.right - rect.left, rect.bottom - rect.top,
                 SWP_NOMOVE | SWP_NOZORDER | SWP_NOACTIVATE);
}

tresult PLUGIN_API Vst3Editor::resizeView(IPlugView *view, ViewRect *size)
{
    if (!m_window || view != m_view.get() || !size ||
        size->getWidth() <= 0 || size->getHeight() <= 0)
        return kInvalidArgument;
    if (m_resizing)
        return kResultOk;

    m_resizing = true;
    sizeClient(size->getWidth(), size->getHeight());
    const auto result = view->onSize(size);
    m_resizing = false;
    return result;
}

LRESULT CALLBACK Vst3Editor::dispatch(HWND window, UINT message, WPARAM wparam, LPARAM lparam)
{
    if (message == WM_NCCREATE) {
        const auto *create = reinterpret_cast<const CREATESTRUCTW *>(lparam);
        SetWindowLongPtrW(window, GWLP_USERDATA, reinterpret_cast<LONG_PTR>(create->lpCreateParams));
    }
    auto *editor = reinterpret_cast<Vst3Editor *>(GetWindowLongPtrW(window, GWLP_USERDATA));
    if (!editor)
        return DefWindowProcW(window, message, wparam, lparam);

    switch (message) {
    case WM_CLOSE:
        editor->close();
        return 0;
    case WM_DESTROY:
        editor->detach();
        break;
    case WM_NCDESTROY:
        editor->m_window = nullptr;
        SetWindowLongPtrW(window, GWLP_USERDATA, 0);
        break;
    case WM_ACTIVATE:
        if (editor->m_attached)
            editor->m_view->onFocus(LOWORD(wparam) != WA_INACTIVE);
        break;
    case WM_SIZE:
        if (editor->m_attached && !editor->m_resizing && wparam != SIZE_MINIMIZED) {
            ViewRect size{0, 0, LOWORD(lparam), HIWORD(lparam)};
            editor->m_view->onSize(&size);
        }
        break;
    case WM_SIZING:
        if (editor->m_attached) {
            auto &rect = *reinterpret_cast<RECT *>(lparam);
            const auto chrome = outerSize(window, 0, 0);
            const int width = rect.right - rect.left - (chrome.right - chrome.left);
            const int height = rect.bottom - rect.top - (chrome.bottom - chrome.top);
            ViewRect client{0, 0, width, height};
            if (editor->m_view->checkSizeConstraint(&client) != kResultOk)
                break;
            const int dw = client.getWidth() - width;
            const int dh = client.getHeight() - height;
            if (wparam == WMSZ_LEFT || wparam == WMSZ_TOPLEFT || wparam == WMSZ_BOTTOMLEFT)
                rect.left -= dw;
            else
                rect.right += dw;
            if (wparam == WMSZ_TOP || wparam == WMSZ_TOPLEFT || wparam == WMSZ_TOPRIGHT)
                rect.top -= dh;
            else
                rect.bottom += dh;
            return TRUE;
        }
        break;
    case WM_DPICHANGED:
        if (editor->m_attached) {
            const auto &rect = *reinterpret_cast<const RECT *>(lparam);
            SetWindowPos(window, nullptr, rect.left, rect.top,
                         rect.right - rect.left, rect.bottom - rect.top, SWP_NOZORDER | SWP_NOACTIVATE);
            editor->applyScale();
            return 0;
        }
        break;
    }
    return DefWindowProcW(window, message, wparam, lparam);
}

} // namespace relaxer::audio
