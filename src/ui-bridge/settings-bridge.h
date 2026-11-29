#pragma once

#include "library.h"
#include "storage/settings-store.h"
#include "storage/appearance-store.h"
#include <QObject>
#include <QVariantMap>
#include <QVariantList>
#include <QUrl>
#include <QPointer>
#include <QThreadPool>
#include <functional>
#include <optional>

class QColorDialog;

namespace relaxer {
class SettingsBridge final : public QObject {
    Q_OBJECT
    Q_PROPERTY(QVariantList changelog READ changelog CONSTANT)
    Q_PROPERTY(QVariantMap values READ values NOTIFY settingsChanged)
    Q_PROPERTY(bool gpuAccelerationRestartRequired READ gpuAccelerationRestartRequired NOTIFY settingsChanged)
    Q_PROPERTY(bool gpuAccelerationAtStartup READ gpuAccelerationAtStartup CONSTANT)
    Q_PROPERTY(QVariantList midiSoundFonts READ midiSoundFonts NOTIFY settingsChanged)
    Q_PROPERTY(QVariantMap midiSynthesis READ midiSynthesis NOTIFY settingsChanged)
    Q_PROPERTY(bool midiSynthesisRestartRequired READ midiSynthesisRestartRequired NOTIFY settingsChanged)
    Q_PROPERTY(bool midiSoundFontBusy READ midiSoundFontBusy NOTIFY midiSoundFontChanged)
    Q_PROPERTY(QString midiSoundFontStatus READ midiSoundFontStatus NOTIFY midiSoundFontChanged)
    Q_PROPERTY(bool midiSoundFontRestartRequired READ midiSoundFontRestartRequired NOTIFY settingsChanged)
    Q_PROPERTY(QVariantMap draft READ draft NOTIFY draftChanged)
    Q_PROPERTY(QVariantMap palette READ palette NOTIFY settingsChanged)
    Q_PROPERTY(QVariantList appearances READ appearances NOTIFY settingsChanged)
    Q_PROPERTY(QVariantMap appearanceDraft READ appearanceDraft NOTIFY appearanceChanged)
    Q_PROPERTY(int appearanceMode READ appearanceMode NOTIFY appearanceChanged)
    Q_PROPERTY(bool appearanceDirty READ appearanceDirty NOTIFY appearanceChanged)
    Q_PROPERTY(QString activeAppearanceId READ activeAppearanceId NOTIFY appearanceChanged)
    Q_PROPERTY(QString fontFamily READ fontFamily NOTIFY settingsChanged)
    Q_PROPERTY(QVariantMap fontFiles READ fontFiles NOTIFY settingsChanged)
    Q_PROPERTY(QVariantMap windowBounds READ windowBounds NOTIFY settingsChanged)
    Q_PROPERTY(QVariantList shortcutActions READ shortcutActions CONSTANT)
    Q_PROPERTY(QString dataRoot READ dataRoot CONSTANT)
    Q_PROPERTY(QString cacheRoot READ cacheRoot CONSTANT)
    Q_PROPERTY(QString legacyCacheRoot READ legacyCacheRoot NOTIFY settingsChanged)
    Q_PROPERTY(double cacheUsageMB READ cacheUsageMB NOTIFY settingsChanged)
    Q_PROPERTY(QString status READ status NOTIFY statusChanged)
public:
    // Explicit C++ instance injection, never a QML or environment override.
    // An empty reader preserves the native system preference in production.
    using SystemThemeReader = std::function<bool()>;
    explicit SettingsBridge(Library *library, QObject *parent = nullptr, SystemThemeReader systemTheme = {});
    ~SettingsBridge() override;
    QVariantList changelog() const;
    QVariantMap values() const;
    bool gpuAccelerationRestartRequired() const { return values().value("uiGpuAcceleration").toBool()!=m_gpuAccelerationAtStartup; }
    bool gpuAccelerationAtStartup() const { return m_gpuAccelerationAtStartup; }
    bool midiSoundFontBusy() const { return m_midiSoundFontBusy; }
    QString midiSoundFontStatus() const { return m_midiSoundFontStatus; }
    bool midiSoundFontRestartRequired() const { return values().value("midiSoundFont").toString()!=m_midiSoundFontAtStartup; }
    QVariantList midiSoundFonts() const;
    QVariantMap midiSynthesis() const;
    bool midiSynthesisRestartRequired() const;
    Q_INVOKABLE bool setMidiSynthesis(const QString &key,const QVariant &value);
    Q_INVOKABLE bool resetMidiSynthesis();
    Q_INVOKABLE bool useMidiSoundFont(const QString &id);
    Q_INVOKABLE bool removeMidiSoundFont(const QString &id);
    Q_INVOKABLE bool selectMidiSoundFont(const QUrl &source);
    Q_INVOKABLE bool resetMidiSoundFont();
    QVariantMap windowBounds() const { return values().value("windowBounds").toMap(); }
    QVariantMap draft() const { return m_draft.toVariantMap(); }
    QVariantMap palette() const;
    QVariantList appearances() const;
    QVariantMap appearanceDraft() const;
    int appearanceMode() const { return m_appearanceMode; }
    bool appearanceDirty() const { return m_appearanceDirty; }
    QString activeAppearanceId() const { return m_activeAppearanceId; }
    QString fontFamily() const { return m_fontFamily; }
    QVariantMap fontFiles() const;
    QVariantList shortcutActions() const;
    QString dataRoot() const { return m_library->root(); }
    QString cacheRoot()const;
    QString legacyCacheRoot()const;
    Q_INVOKABLE QString clearLegacyCache();
    double cacheUsageMB()const;
    Q_INVOKABLE bool openCacheRoot();
    QString status() const { return m_status; }
    Q_INVOKABLE void resetDraft();
    Q_INVOKABLE bool edit(const QString &key, const QVariant &value);
    Q_INVOKABLE bool save();
    Q_INVOKABLE bool setPreference(const QString &key, const QVariant &value);
    Q_INVOKABLE bool saveSidebarSections(const QVariantList &sections) { return setPreference("sidebarSections", sections); }
    Q_INVOKABLE bool saveDiscoveryActionLayout(const QVariantList &rows);
    Q_INVOKABLE QVariantMap miniWindowPosition() const;
    Q_INVOKABLE bool saveMiniWindowPosition(int x,int y);
    Q_INVOKABLE bool setTheme(int theme);
    Q_INVOKABLE bool saveWindowState(int width, int height, bool maximized);
    Q_INVOKABLE bool openDataRoot();
    Q_INVOKABLE QString fontFamilyFor(const QString &region) const;
    Q_INVOKABLE bool saveFont(const QUrl &source, const QVariantMap &regions);
    Q_INVOKABLE bool saveFonts(const QVariantMap &files,int fontSize=-1);
    Q_INVOKABLE bool resetFont();
    Q_INVOKABLE bool chooseLyricColor(QObject *ownerWindow);
    Q_INVOKABLE bool chooseLyricColorDraft(const QString &color,QObject *ownerWindow);
    Q_INVOKABLE QString shortcutText(int key, int modifiers) const;
    Q_INVOKABLE QVariantMap defaultShortcuts() const;
    Q_INVOKABLE bool saveShortcuts(const QVariantMap &configuration);
    Q_INVOKABLE void beginAppearance(const QString &id = {});
    Q_INVOKABLE bool editAppearance(const QString &key, const QVariant &value);
    Q_INVOKABLE bool chooseAppearanceColor(const QString &key, QObject *ownerWindow);
    Q_INVOKABLE bool setAppearanceMode(int mode);
    Q_INVOKABLE void setAppearanceFollowsSystem(bool enabled);
    Q_INVOKABLE void selectAppearanceScheme(bool dark);
    Q_INVOKABLE void resetAppearance();
    Q_INVOKABLE void discardAppearance();
    Q_INVOKABLE bool saveAppearance(bool overwrite = false);
    Q_INVOKABLE bool useAppearance(const QString &id);
    Q_INVOKABLE bool renameAppearance(const QString &id, const QString &name);
    Q_INVOKABLE bool removeAppearance(const QString &id);
    Q_INVOKABLE bool savePalette(const QString &name, const QString &background, const QString &panel, const QString &accent);
signals:
    void midiSoundFontChanged();
    void lyricColorChosen(const QString &color);
    void settingsChanged();
    void draftChanged();
    void statusChanged();
    void appearanceChanged();
private:
    QVariantList discoveryActionLayout()const;
    Library *m_library;
    SettingsStore m_store;
    AppearanceStore m_appearance;
    const SystemThemeReader m_systemTheme;
    const bool m_gpuAccelerationAtStartup;
    const QString m_midiSoundFontAtStartup;
    const QJsonObject m_midiSynthesisAtStartup;
    QThreadPool m_midiSoundFontPool;
    bool m_midiSoundFontBusy=false;
    QString m_midiSoundFontStatus;
    QJsonObject m_draft;
    QJsonObject m_appearanceDraft;
    bool m_editDarkAppearance = false;
    QJsonObject m_preview;
    int m_appearanceMode = 0;
    bool m_appearanceDirty = false;
    QString m_activeAppearanceId;
    QString m_status;
    QHash<QString,int> m_fontIds;
    QHash<QString,QString> m_fontFamilies;
    QString m_fontFamily;
    QPointer<QColorDialog> m_colorDialog;
    quint64 m_appearanceSession = 0;
    mutable std::optional<QVariantMap> m_valuesCache, m_paletteCache;
    mutable std::optional<QVariantList> m_appearancesCache;
    void invalidateCaches();
    void message(const QString &value);
    QString validatePreference(const QString &key, const QJsonValue &value) const;
    QString validate(const QJsonObject &value) const;
    void updateFont();
    bool importFont(const QUrl &source,QString &relative,bool uniqueName);
    QColorDialog *createColorDialog(const QString &color,QObject *ownerWindow,const QString &name);
    void previewAppearance();
    void notifySettingsChanged();
    QJsonObject editableAppearance() const;
    void setEditableAppearance(const QJsonObject &variant);
    bool isSystemDark() const;
};
} // namespace relaxer
