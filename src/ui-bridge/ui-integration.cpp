#include "ui-integration.h"
#include "shortcut-rules.h"
#include <QApplication>
#include <QQuickItem>
#include <QAction>
#include <QIcon>
#include <QKeyEvent>
#include <QPlatformSurfaceEvent>
#include <QScreen>
#include <QMouseEvent>
#include <QContextMenuEvent>
#include "client-frame-windows.h"
#ifdef Q_OS_WIN
#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <windows.h>
#include <dwmapi.h>
#endif
namespace relaxer {
namespace {
class DismissOnlyTrayMenu final:public QMenu {
protected:
    void mousePressEvent(QMouseEvent *event) override {
        // QWidget clears this attribute for each new mouse event.
        setAttribute(Qt::WA_NoMouseReplay);
        QMenu::mousePressEvent(event);
    }
};
}
UiIntegration::UiIntegration(Library *library,PlaybackBridge *playback,QObject *parent):QObject(parent),m_library(library),m_playback(playback){static int base=0x5300;m_base=base;base+=8;QCoreApplication::instance()->installNativeEventFilter(this);QCoreApplication::instance()->installEventFilter(this);
    connect(library,&Library::settingsUpdated,this,[this](const QStringList &keys){if(keys.contains("qml.reduceMotion"))updateWindowShadow();});
}
UiIntegration::~UiIntegration(){releaseGlobals();QCoreApplication::instance()->removeEventFilter(this);QCoreApplication::instance()->removeNativeEventFilter(this);}
bool UiIntegration::trayAvailable()const{return QSystemTrayIcon::isSystemTrayAvailable();}
void UiIntegration::attach(QQuickWindow *window){
    if(m_window==window)return;m_window=window;
    connect(window,&QWindow::activeChanged,this,&UiIntegration::updateWindowShadow);
    connect(window,&QWindow::visibilityChanged,this,&UiIntegration::updateWindowShadow);
#if QT_VERSION >= QT_VERSION_CHECK(6,10,0)
    connect(window,&QWindow::flagsChanged,this,&UiIntegration::updateWindowShadow);
#endif
    updateWindowShadow();
    if(qobject_cast<QApplication *>(QCoreApplication::instance())){
        m_menu=std::make_unique<DismissOnlyTrayMenu>();
        connect(m_menu->addAction("打开 Relaxer"),&QAction::triggered,this,[this]{if(m_window){m_window->show();m_window->raise();m_window->requestActivate();}});
        connect(m_menu->addAction("播放 / 暂停"),&QAction::triggered,this,[this]{dispatch(0);});
        connect(m_menu->addAction("上一首"),&QAction::triggered,this,[this]{dispatch(1);});
        connect(m_menu->addAction("下一首"),&QAction::triggered,this,[this]{dispatch(2);});
        m_menu->addSeparator();connect(m_menu->addAction("退出播放器"),&QAction::triggered,this,[this]{if(m_window)QMetaObject::invokeMethod(m_window,"requestQuit");});
        m_tray=std::make_unique<QSystemTrayIcon>(QIcon(":/icon.svg"));m_tray->setToolTip("Relaxer");m_tray->setContextMenu(m_menu.get());
        connect(m_tray.get(),&QSystemTrayIcon::activated,this,[this](auto reason){if(reason==QSystemTrayIcon::Trigger||reason==QSystemTrayIcon::DoubleClick){m_window->show();m_window->raise();m_window->requestActivate();}});
    }
    QString error;apply(m_library->setting("shortcuts",ShortcutRules::defaults()).toObject(),&error);if(!error.isEmpty()){m_status=error;emit changed();}
}
void UiIntegration::registerDismissOnlyPopup(QObject *popup){
    if(!popup)return;
    for(const auto &registered:m_dismissOnlyPopups)if(registered==popup)return;
    m_dismissOnlyPopups.append(popup);
}
bool UiIntegration::filterPopupDismissal(QObject *object,QEvent *event){
    auto *owner=qobject_cast<QWindow *>(object);
    while(owner&&owner!=m_window)owner=owner->transientParent();
    if(!owner)return false;
    if(event->type()==QEvent::ContextMenu){
        const auto *context=static_cast<QContextMenuEvent *>(event);
        if(m_suppressDismissContextMenu&&context->reason()==QContextMenuEvent::Mouse){
            m_suppressDismissContextMenu=false;event->accept();return true;
        }
        return false;
    }
    const bool press=event->type()==QEvent::MouseButtonPress||event->type()==QEvent::MouseButtonDblClick||
        event->type()==QEvent::NonClientAreaMouseButtonPress||event->type()==QEvent::NonClientAreaMouseButtonDblClick;
    const bool release=event->type()==QEvent::MouseButtonRelease||event->type()==QEvent::NonClientAreaMouseButtonRelease;
    if(!press&&!release)return false;
    auto *mouse=static_cast<QMouseEvent *>(event);
    const auto button=mouse->button();
    if(button!=Qt::LeftButton&&button!=Qt::RightButton)return false;
    if(release){
        if(!m_dismissedButtons.testFlag(button))return false;
        m_dismissedButtons.setFlag(button,false);event->accept();return true;
    }
    // A fresh physical press also clears a stale latch if its release happened
    // outside this application after a window deactivated.
    m_dismissedButtons.setFlag(button,false);
    m_suppressDismissContextMenu=false;
    QList<QPointer<QObject>> visible,outsideContainers;
    QPointer<QObject> togglePopup;
    bool inside=false,insideContainer=false;
    for(auto it=m_dismissOnlyPopups.begin();it!=m_dismissOnlyPopups.end();){
        if(it->isNull()){it=m_dismissOnlyPopups.erase(it);continue;}
        auto *popup=it->data();++it;
        if(!popup->property("visible").toBool())continue;
        if(auto *toggle=popup->property("dismissalButton").value<QQuickItem *>()){
            // A detached popup can receive the press that targets its opener.
            // Close it from the global hit before Qt can consume or replay it.
            if(button==Qt::LeftButton&&toggle->isVisible()&&toggle->isEnabled()&&
               toggle->contains(toggle->mapFromGlobal(mouse->globalPosition())))
                togglePopup=popup;
            continue;
        }
        auto *content=popup->property("contentItem").value<QQuickItem *>();
        if(!content||!content->window())continue;
        // The content's parent includes menu padding, borders and its animated
        // viewport. Use global coordinates for detached popup windows as well.
        auto *surface=content->parentItem()?content->parentItem():content;
        const bool hit=surface->contains(surface->mapFromGlobal(mouse->globalPosition()));
        if(popup->property("dismissalContainer").toBool()){
            insideContainer|=hit;if(!hit)outsideContainers.append(popup);
        }else{inside|=hit;visible.append(popup);}
    }
    // Menus keep their own dismissal boundary even inside a searchable popup.
    // Closing an input context menu must not activate a search result beneath it.
    if(inside||(visible.isEmpty()&&insideContainer))return false;
    // An open context menu takes precedence over its surrounding controls.
    if(visible.isEmpty()&&outsideContainers.isEmpty()&&togglePopup)
        visible.append(togglePopup);
    visible.append(outsideContainers);
    if(visible.isEmpty())return false;
    m_dismissedButtons.setFlag(button);
    m_suppressDismissContextMenu=button==Qt::RightButton;
    event->accept();
    for(const auto &popup:visible){
        if(!popup)continue;
        const char *method=popup->metaObject()->indexOfMethod("dismiss()")>=0?"dismiss":"close";
        QMetaObject::invokeMethod(popup,method,Qt::DirectConnection);
    }
    // Accept before Qt's popup-window delivery can replay the press underneath.
    // Swallow its release and mouse context event too, even after the exit ends.
    return true;
}
bool UiIntegration::eventFilter(QObject *object,QEvent *event){
    if(event->type()==QEvent::MouseMove||event->type()==QEvent::MouseButtonPress||event->type()==QEvent::MouseButtonRelease){
        auto *owner=qobject_cast<QWindow *>(object);
        while(owner&&owner!=m_window)owner=owner->transientParent();
        if(owner){m_pointerPosition=static_cast<QMouseEvent *>(event)->globalPosition();emit pointerMoved(m_pointerPosition);}
    }
    if(object==m_window&&event->type()==QEvent::PlatformSurface&&
       static_cast<QPlatformSurfaceEvent *>(event)->surfaceEventType()==QPlatformSurfaceEvent::SurfaceCreated)
        updateWindowShadow();
    const bool keyEvent=event->type()==QEvent::ShortcutOverride||event->type()==QEvent::KeyPress;
    if(keyEvent&&!m_recording){
        auto *owner=qobject_cast<QWindow *>(object);
        while(owner&&owner!=m_window)owner=owner->transientParent();
        auto *key=static_cast<QKeyEvent *>(event);
        if(owner&&!m_miniSequence.isEmpty()&&QKeySequence(key->keyCombination())==m_miniSequence&&
           (!editableFocus()||(key->modifiers()&(Qt::ControlModifier|Qt::AltModifier|Qt::MetaModifier)))){
            if(event->type()==QEvent::KeyPress&&!key->isAutoRepeat())emit miniPlayerToggleRequested();
            key->accept();return true;
        }
    }
    if(object!=m_window || m_recording || !keyEvent)
        return QObject::eventFilter(object,event);
    auto *key=static_cast<QKeyEvent *>(event);
    const auto sequence=QKeySequence(key->keyCombination());
    for(const auto &binding:m_bindings){
        if(binding.sequence!=sequence || (!binding.media&&editableFocus()))continue;
        if(event->type()==QEvent::KeyPress && (!key->isAutoRepeat()||binding.action>=3))dispatch(binding.action);
        key->accept();return true;
    }
    return QObject::eventFilter(object,event);
}
void UiIntegration::updateWindowShadow(){
#ifdef Q_OS_WIN
    if(!m_window||!m_window->handle()||QGuiApplication::platformName()!=QStringLiteral("windows"))return;
    const auto window=reinterpret_cast<HWND>(m_window->winId());
    // Keep Windows' real caption capability for compositor transitions. The
    // caption is removed from the client geometry in WM_NCCALCSIZE below.
    // No separate window, screenshot flight, or global Windows setting is used.
    const auto style=GetWindowLongPtrW(window,GWL_STYLE);
    const auto desired=style|WS_CAPTION|WS_SYSMENU|WS_MINIMIZEBOX|WS_MAXIMIZEBOX;
    if(style!=desired&&!m_applyingNativeFrame){
        m_applyingNativeFrame=true;SetWindowLongPtrW(window,GWL_STYLE,desired);
        SetWindowPos(window,nullptr,0,0,0,0,SWP_NOMOVE|SWP_NOSIZE|SWP_NOZORDER|SWP_NOACTIVATE|SWP_FRAMECHANGED);
        m_applyingNativeFrame=false;
    }
    const BOOL disableTransitions=m_library&&m_library->setting("qml.reduceMotion",false).toBool();
    DwmSetWindowAttribute(window,DWMWA_TRANSITIONS_FORCEDISABLED,&disableTransitions,sizeof(disableTransitions));
    const bool active=m_window->isActive()&&m_window->isVisible()&&m_window->visibility()==QWindow::Windowed;
    const DWMNCRENDERINGPOLICY policy=active?DWMNCRP_ENABLED:DWMNCRP_DISABLED;
    DwmSetWindowAttribute(window,DWMWA_NCRENDERING_POLICY,&policy,sizeof(policy));
    constexpr COLORREF noBorder=0xfffffffe;
    DwmSetWindowAttribute(window,34,&noBorder,sizeof(noBorder));
    // Extend only the compositor frame; QML keeps its full client area.
    const int edge=active?1:0;const MARGINS margins{edge,edge,edge,edge};
    DwmExtendFrameIntoClientArea(window,&margins);
#endif
}
void UiIntegration::showTray(){if(m_tray&&trayAvailable())m_tray->show();}
void UiIntegration::setWindowGeometry(qreal x,qreal y,qreal width,qreal height){
#ifdef Q_OS_WIN
    if(m_window&&m_window->handle()&&QGuiApplication::platformName()==QStringLiteral("windows")){
        const auto handle=reinterpret_cast<HWND>(m_window->winId());
        MONITORINFO monitor{};monitor.cbSize=sizeof(monitor);
        RECT current{};const auto *screen=m_window->screen();
        if(screen&&GetWindowRect(handle,&current)&&GetMonitorInfo(MonitorFromWindow(handle,MONITOR_DEFAULTTONEAREST),&monitor)){
            // Keep fractional animation coordinates until the final native-pixel
            // conversion. Rounding first in QML, then again for DPI made even a
            // keyboard transition's horizontal center oscillate by 1-1.5 pixels.
            const auto ratio=m_window->devicePixelRatio();
            const int w=qRound(qBound(qreal(m_window->minimumWidth()),width,qreal(m_window->maximumWidth()))*ratio);
            const int h=qRound(qBound(qreal(m_window->minimumHeight()),height,qreal(m_window->maximumHeight()))*ratio);
            const auto origin=screen->geometry().topLeft();
            int left=monitor.rcMonitor.left+qRound((x-origin.x())*ratio);
            int top=monitor.rcMonitor.top+qRound((y-origin.y())*ratio);
            // A fixed physical edge can lie between Qt's integer logical pixels.
            // Derive its moving origin from size in this same native transaction.
            if(m_resizeWindow==WId(handle)){
                left=m_resizeEdges&Qt::LeftEdge?m_nativeResizeAnchor.x()-w:m_resizeEdges&Qt::RightEdge?m_nativeResizeAnchor.x():m_nativeResizeAnchor.x()-w/2;
                top=m_resizeEdges&Qt::TopEdge?m_nativeResizeAnchor.y()-h:m_nativeResizeAnchor.y();
            }
            const bool widthSwitch = m_window->property("widthSwitchActive").toBool();
            // Retain the native resize notifications and invalidation. Qt's
            // scene-graph update alone can't refresh the DWM window edge.
            const auto flags = SWP_NOZORDER | SWP_NOACTIVATE | SWP_NOOWNERZORDER
                | (widthSwitch ? SWP_NOCOPYBITS : 0);
            if ((current.left == left && current.top == top && current.right - current.left == w && current.bottom - current.top == h)
                || SetWindowPos(handle, nullptr, left, top, w, h, flags)) {
                m_window->requestUpdate();
                return;
            }
        }
        endResizeAnchor();
    }
#endif
    const QRect bounds(qRound(x),qRound(y),qRound(width),qRound(height));
    if(m_window&&m_window->geometry()!=bounds)m_window->setGeometry(bounds);
}
void UiIntegration::beginResizeAnchor(int edges){
    m_resizeEdges=edges;
#ifdef Q_OS_WIN
    RECT r{};
    m_resizeWindow=m_window&&QGuiApplication::platformName()==QStringLiteral("windows")?m_window->winId():0;
    if(m_resizeWindow&&GetWindowRect(reinterpret_cast<HWND>(m_resizeWindow),&r)){
        // Maximized frameless HWNDs can retain an invisible system resize
        // border. QWindow geometry describes the client, not that border.
        if(m_window->visibility()==QWindow::Maximized||m_window->visibility()==QWindow::FullScreen){
            RECT client{};POINT origin{};const auto handle=reinterpret_cast<HWND>(m_resizeWindow);
            if(GetClientRect(handle,&client)&&ClientToScreen(handle,&origin))
                r={origin.x+client.left,origin.y+client.top,origin.x+client.right,origin.y+client.bottom};
        }
        m_nativeResizeAnchor={int(edges&Qt::LeftEdge?r.right:edges&Qt::RightEdge?r.left:(r.left+r.right)/2),int(edges&Qt::TopEdge?r.bottom:r.top)};
        m_nativeResizeHeight=r.bottom-r.top;
    }else m_resizeWindow=0;
#endif
}
void UiIntegration::endResizeAnchor(){m_resizeEdges=0;m_resizeWindow=0;m_nativeResizeHeight=0;}
QPoint UiIntegration::clampWindowPosition(int x,int y,int width,int height)const{
    auto *screen=QGuiApplication::screenAt(QPoint(x+width/2,y+height/2));
    if(!screen)screen=m_window?m_window->screen():QGuiApplication::primaryScreen();
    if(!screen)return {x,y};
    const auto bounds=screen->availableGeometry();
    return {qBound(bounds.left(),x,qMax(bounds.left(),bounds.right()+1-width)),qBound(bounds.top(),y,qMax(bounds.top(),bounds.bottom()+1-height))};
}
void UiIntegration::saveMiniWindowPlacement(){
    m_miniPlacement.clear();
#ifdef Q_OS_WIN
    if(!m_window||m_window->visibility()==QWindow::FullScreen)return;
    WINDOWPLACEMENT p{};p.length=sizeof(p);
    if(GetWindowPlacement(reinterpret_cast<HWND>(m_window->winId()),&p))
        m_miniPlacement={int(p.flags),int(p.showCmd),int(p.ptMinPosition.x),int(p.ptMinPosition.y),int(p.ptMaxPosition.x),int(p.ptMaxPosition.y),int(p.rcNormalPosition.left),int(p.rcNormalPosition.top),int(p.rcNormalPosition.right),int(p.rcNormalPosition.bottom)};
#endif
}
void UiIntegration::restoreMiniWindowPlacement(){
#ifdef Q_OS_WIN
    if(m_window&&m_miniPlacement.size()==10){
        WINDOWPLACEMENT p{};p.length=sizeof(p);p.flags=m_miniPlacement[0].toUInt();p.showCmd=m_miniPlacement[1].toUInt();
        p.ptMinPosition={m_miniPlacement[2].toInt(),m_miniPlacement[3].toInt()};p.ptMaxPosition={m_miniPlacement[4].toInt(),m_miniPlacement[5].toInt()};
        p.rcNormalPosition={m_miniPlacement[6].toInt(),m_miniPlacement[7].toInt(),m_miniPlacement[8].toInt(),m_miniPlacement[9].toInt()};
        SetWindowPlacement(reinterpret_cast<HWND>(m_window->winId()),&p);
    }
#endif
    m_miniPlacement.clear();
}
bool UiIntegration::editableFocus()const{
    for(auto *item=m_window?m_window->activeFocusItem():nullptr;item;item=item->parentItem()){
        for(auto *meta=item->metaObject();meta;meta=meta->superClass()){const QByteArray type=meta->className();if(type.contains("TextInput")||type.contains("TextEdit")||type.contains("TextField")||type.contains("SpinBox")||type.contains("ComboBox"))return true;}
    }return false;
}
void UiIntegration::dispatch(int action){if(!m_playback||m_recording)return;switch(action){case 0:m_playback->toggle();break;case 1:m_playback->previous();break;case 2:m_playback->next();break;case 3:m_playback->setVolume(qMin(100,m_playback->volume()+5));break;case 4:m_playback->setVolume(qMax(0,m_playback->volume()-5));break;case 5:emit miniPlayerToggleRequested();break;}}
void UiIntegration::releaseGlobals(){
#ifdef Q_OS_WIN
    for(auto id:m_registered)UnregisterHotKey(nullptr,id);
#endif
    m_registered.clear();
}
bool UiIntegration::registerGlobals(const QJsonObject &config,QString *error){
    if(!config["globalEnabled"].toBool()||m_recording)return true;
#ifdef Q_OS_WIN
    const auto keys=ShortcutRules::actionKeys()+QStringList{"miniPlayer"};for(int i=0;i<keys.size();++i){const auto sequence=QKeySequence::fromString(ShortcutRules::withMiniPlayerBinding(config)["global"].toObject()[keys[i]].toString(),QKeySequence::PortableText);if(sequence.isEmpty())continue;const auto key=ShortcutRules::nativeKey(sequence);
        if(!RegisterHotKey(nullptr,m_base+i,key.modifiers|((i==3||i==4)?0:MOD_NOREPEAT),key.key)){releaseGlobals();if(error)*error="全局快捷键被其他应用占用："+sequence.toString(QKeySequence::NativeText);return false;}m_registered.append(m_base+i);}
    return true;
#else
    if(error)*error="当前系统不支持 Windows 全局快捷键";return false;
#endif
}
bool UiIntegration::apply(const QJsonObject &config,QString *error){
    if(!m_window||!ShortcutRules::validate(config,error))return false;
    releaseGlobals();if(!registerGlobals(config,error)){QString ignored;registerGlobals(m_config,&ignored);return false;}
    m_bindings.clear();const auto keys=ShortcutRules::actionKeys();
    for(int i=0;i<keys.size();++i){
        const auto sequence=QKeySequence::fromString(config["app"].toObject()[keys[i]].toString(),QKeySequence::PortableText);
        if(!sequence.isEmpty())m_bindings.append({sequence,i,false});
    }
    const QList<Qt::Key> media{Qt::Key_MediaTogglePlayPause,Qt::Key_MediaPrevious,Qt::Key_MediaNext};
    for(int i=0;i<media.size();++i){
        const QKeySequence sequence(media[i]);bool assigned=false;
        for(const auto &binding:m_bindings)assigned|=binding.sequence==sequence;
        for(const auto &name:keys)assigned|=config["globalEnabled"].toBool()&&QKeySequence::fromString(config["global"].toObject()[name].toString(),QKeySequence::PortableText)==sequence;
        if(!assigned)m_bindings.append({sequence,i,true});
    }
    m_miniSequence=QKeySequence::fromString(ShortcutRules::withMiniPlayerBinding(config)["app"].toObject()["miniPlayer"].toString(),QKeySequence::PortableText);
    m_config=config;m_status=config["globalEnabled"].toBool()?"应用内与全局快捷键已生效":"应用内快捷键已生效；全局快捷键未启用";emit changed();return true;
}
bool UiIntegration::saveShortcuts(const QVariantMap &configuration){const auto next=QJsonObject::fromVariantMap(configuration);const auto old=m_config;QString error;if(!apply(next,&error)){m_status=error;emit changed();return false;}if(!m_library->setSetting("shortcuts",next)){QString ignored;apply(old,&ignored);m_status=m_library->lastError();emit changed();return false;}return true;}
void UiIntegration::setShortcutRecording(bool recording){if(m_recording==recording)return;m_recording=recording;releaseGlobals();if(!recording){QString error;if(!registerGlobals(m_config,&error)){m_status=error;emit changed();}}}
bool UiIntegration::nativeEventFilter(const QByteArray &,void *message,qintptr *result){
#ifdef Q_OS_WIN
    const auto *event=static_cast<MSG *>(message);
    if(event->message==WM_WINDOWPOSCHANGING&&m_resizeWindow==WId(event->hwnd)&&m_resizeEdges==Qt::LeftEdge&&m_window&&m_window->property("widthSwitchActive").toBool()){
        auto *position=reinterpret_cast<WINDOWPOS *>(event->lParam);RECT current{};
        if(GetWindowRect(event->hwnd,&current)){
            const auto width=position->flags&SWP_NOSIZE?current.right-current.left:position->cx;
            position->x=m_nativeResizeAnchor.x()-width;position->y=m_nativeResizeAnchor.y();
            if(!(position->flags&SWP_NOSIZE))position->cy=m_nativeResizeHeight;
            position->flags&=~SWP_NOMOVE;
        }
        // Let Qt receive the corrected transaction and update its geometry.
    }
    if(event->message==WM_NCCALCSIZE&&m_window&&m_window->handle()&&event->hwnd==reinterpret_cast<HWND>(m_window->winId())){
        auto *rect=event->wParam?&reinterpret_cast<NCCALCSIZE_PARAMS *>(event->lParam)->rgrc[0]:reinterpret_cast<RECT *>(event->lParam);
        if(IsZoomed(event->hwnd))client_frame::constrainMaximized(event->hwnd,*rect);
        if(result)*result=0;return true;
    }
    if(m_window&&m_window->handle()&&event->hwnd==reinterpret_cast<HWND>(m_window->winId())){
        // The whole window is a QML client area. Do not let GDI paint the
        // retained native caption/border during resize or activation.
        if(event->message==WM_NCPAINT){if(result)*result=0;return true;}
        if(event->message==WM_NCACTIVATE){if(result)*result=DefWindowProcW(event->hwnd,event->message,event->wParam,-1);return true;}
    }
    if(event->message==WM_ERASEBKGND&&m_window&&m_window->handle()&&event->hwnd==reinterpret_cast<HWND>(m_window->winId())&&(m_window->property("miniSwitching").toBool()||m_window->property("widthSwitchActive").toBool())){
        const auto color=m_window->color();const auto brush=CreateSolidBrush(RGB(color.red(),color.green(),color.blue()));
        RECT client{};GetClientRect(event->hwnd,&client);FillRect(reinterpret_cast<HDC>(event->wParam),&client,brush);DeleteObject(brush);
        if(result)*result=1;return true;
    }
    if(event->message==WM_HOTKEY&&m_registered.contains(int(event->wParam))&&!m_recording){dispatch(int(event->wParam)-m_base);if(result)*result=0;return true;}
#else
    Q_UNUSED(message);Q_UNUSED(result);
#endif
    return false;
}
}
