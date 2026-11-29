#pragma once
#include "app-bridge.h"
#include "equalizer-bridge.h"
#include "vst3-preview-bridge.h"
#include "feedback-bridge.h"
#include "playback-bridge.h"
#include "library-bridge.h"
#include "queue-model.h"
#include "upcoming-model.h"
#include "ui-integration.h"
#include "lyrics-model.h"
#include "settings-bridge.h"
#include "import-bridge.h"
#include "ai-bridge.h"
#include "translation-bridge.h"
#include "lyrics-search-bridge.h"
#include "online-music-bridge.h"
#include "qq-music-bridge.h"
#include "additional-music-bridge.h"
#include "bilibili-bridge.h"
#include "online-artwork-cache.h"
#include "online-download-bridge.h"
#include <QQmlApplicationEngine>
#include <QQuickWindow>
#include <QTranslator>
#include <memory>

namespace relaxer {
// Library outlives this owner. Engine is explicitly destroyed before its borrowed bridges.
class QmlShell final : public QObject {
    Q_OBJECT
  public:
    explicit QmlShell(Library *library, QObject *parent = nullptr, bool decodeOnly = false,
                      ai::AiRuntime *runtime = nullptr, std::unique_ptr<TranslationBrowserBackend> browser = {},
                      SettingsBridge::SystemThemeReader systemTheme = {},
                      QNetworkAccessManager *searchTransport = nullptr, QVector<LyricsSearchSource> searchSources = {});
    ~QmlShell() override;
    bool load(int initialPage = -1);
    bool shutdown();
    QQuickWindow *window() const;
    AppBridge *appBridge() { return &m_appBridge; }
    PlaybackBridge *playbackBridge() { return &m_playbackBridge; }
    BilibiliBridge *bilibiliBridge() { return &m_bilibili; }
    FeedbackBridge *feedbackBridge() { return &m_feedback; }
    PlaybackFacade *facade() { return &m_facade; }
    EqualizerBridge *equalizerBridge() { return &m_equalizer; }
    TrackFilterModel *libraryModel() { return &m_trackView; }
    LibraryBridge *libraryBridge() { return &m_libraryBridge; }
    PlaylistListModel *playlistModel() { return &m_playlists; }
    QueueListModel *queueModel() { return &m_queue; }
    UpcomingModel *upcomingModel() { return &m_upcoming; }
    LyricsModel *lyricsModel() { return &m_lyrics; }
    SettingsBridge *settingsBridge() { return &m_settings; }
    ImportBridge *importBridge() { return &m_importBridge; }
    ImportCoordinator *importCoordinator() { return &m_import; }
    AiBridge *aiBridge() { return &m_aiBridge; }
    TranslationBridge *translationBridge() { return &m_translationBridge; }
    TranslationCoordinator *translationCoordinator() { return &m_translation; }
    LyricsSearchBridge *lyricsSearchBridge() { return &m_searchBridge; }
    OnlineMusicBridge *onlineMusicBridge() { return &m_onlineMusic; }
    QqMusicBridge *qqMusicBridge() { return &m_qqMusic; }
    OnlineArtworkCache *onlineArtworkCache() { return &m_onlineArtwork; }
    OnlineDownloadBridge *onlineDownloadBridge() { return &m_onlineDownloads; }
    QStringList warnings() const { return m_warnings; }
  protected:
    bool eventFilter(QObject *object,QEvent *event) override;
  private:
    bool saveNavigation();
    void fallbackMissingPlaylist(const QString &provider,const QString &id);
    QString m_restoredCloudKey;
    QPointer<Library> m_navigationLibrary;
    bool m_rememberNavigation=false, m_navigationSaved=false, m_navigationSaveOk=true;
    FeedbackBridge m_feedback;
    PlaybackFacade m_facade;
    AppBridge m_appBridge;
    EqualizerBridge m_equalizer;
    Vst3PreviewBridge m_vst3Preview;
    PlaybackBridge m_playbackBridge;
    TrackListModel m_tracks;
    TrackFilterModel m_trackView;
    PlaylistListModel m_playlists;
    LibraryBridge m_libraryBridge;
    QueueListModel m_queue;
    UpcomingModel m_upcoming;
    UiIntegration m_uiIntegration;
    std::unique_ptr<ai::AiRuntime> m_ownedAi;
    ai::AiRuntime *m_ai;
    ImportCoordinator m_import;
    LyricsModel m_lyrics;
    SettingsBridge m_settings;
    AiBridge m_aiBridge;
    TranslationCoordinator m_translation;
    TranslationBridge m_translationBridge;
    ImportBridge m_importBridge;
    LyricsSearchCoordinator m_search;
    LyricsSearchBridge m_searchBridge;
    OnlineArtworkCache m_onlineArtwork;
    OnlineDownloadBridge m_onlineDownloads;
    OnlineMusicBridge m_onlineMusic;
    QqMusicBridge m_qqMusic;
    AdditionalMusicBridge m_kugouMusic,m_sodaMusic;
    BilibiliBridge m_bilibili;
    QTranslator m_controlsTranslator;
    std::unique_ptr<QQmlApplicationEngine> m_engine;
    QStringList m_warnings;
    bool m_artworkRecoveryScheduled=false;
};
}
