#pragma once

#include "audio/vst3-preview.h"

#include <QAbstractListModel>
#include <QElapsedTimer>
#include <QJsonObject>
#include <QLibrary>
#include <QStringList>
#include <QTimer>
#include <QUrl>
#include <QWindow>

#include <vector>

namespace relaxer {

class Library;
class Playback;

class Vst3PreviewBridge final : public QAbstractListModel
{
    Q_OBJECT
    Q_PROPERTY(bool available READ available CONSTANT)
    Q_PROPERTY(bool hasPlugins READ hasPlugins NOTIFY hasPluginsChanged)
    Q_PROPERTY(bool chainBypassed READ chainBypassed NOTIFY chainBypassedChanged)
    Q_PROPERTY(int effectCount READ effectCount NOTIFY effectCountChanged)
    Q_PROPERTY(QString status READ status NOTIFY statusChanged)
    Q_PROPERTY(QStringList presetNames READ presetNames NOTIFY presetsChanged)
    Q_PROPERTY(QString activePreset READ activePreset NOTIFY presetsChanged)

public:
    explicit Vst3PreviewBridge(Playback *playback, Library *library, QObject *parent = nullptr);
    ~Vst3PreviewBridge() override;

    bool available() const { return m_available; }
    bool hasPlugins() const { return m_hasPlugin; }
    bool chainBypassed() const { return m_chainBypassed; }
    int effectCount() const { return int(m_effects.size()); }
    QString status() const { return m_status; }
    QStringList presetNames() const { return m_presets.keys(); }
    QString activePreset() const { return m_activePreset; }
    int rowCount(const QModelIndex &parent = {}) const override;
    QVariant data(const QModelIndex &index, int role) const override;
    QHash<int, QByteArray> roleNames() const override;

    Q_INVOKABLE void load(const QUrl &path);
    Q_INVOKABLE void moveEffect(int row, int direction);
    Q_INVOKABLE void setChainBypassed(bool bypassed);
    Q_INVOKABLE void setBypassed(int row, bool bypassed);
    Q_INVOKABLE void unload(int row);
    Q_INVOKABLE void openEditor(int row, QWindow *owner);
    Q_INVOKABLE void saveChain(const QString &name);
    Q_INVOKABLE void restoreChain(const QString &name);

signals:
    void hasPluginsChanged();
    void chainBypassedChanged();
    void effectCountChanged();
    void statusChanged();
    void presetsChanged();

private:
    struct Effect {
        QString name, description;
        QJsonObject record;
        QElapsedTimer unloading;
        audio::Vst3PreviewNode *node = nullptr;
        void *instance = nullptr;
        bool peq = false;
        bool bypassed = false;
        bool canEdit = false;
    };

    Effect peqEffect() const;
    Effect createEffect(const QJsonObject &record);
    bool ensureHost();
    bool validRow(int row) const;
    void refreshOutput();
    void publishChain();
    void restore(const QJsonArray &nodes);
    void service();
    void removeEffect(int row);
    void closeEffect(Effect &effect);
    void report(const QString &message);

    Playback *m_playback;
    Library *m_library;
    QLibrary m_hostLibrary;
    const audio::Vst3HostV2 *m_host = nullptr;
    std::vector<Effect> m_effects;
    QTimer m_timer;
    QJsonObject m_presets;
    QString m_activePreset;
    QString m_status;
    bool m_available = false;
    bool m_hasPlugin = false;
    bool m_chainBypassed = false;
};

} // namespace relaxer
