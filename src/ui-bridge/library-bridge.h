#pragma once
#include "library-model.h"
#include "playback-facade.h"
#include <QVariantMap>

namespace relaxer {
class LibraryBridge final : public QObject {
    Q_OBJECT
    Q_PROPERTY(QString playlistId READ playlistId NOTIFY playlistChanged)
    Q_PROPERTY(QString playlistName READ playlistName NOTIFY playlistChanged)
    Q_PROPERTY(QString error READ error NOTIFY errorChanged)
    Q_PROPERTY(QVariantMap statistics READ statistics NOTIFY statisticsChanged)
    Q_PROPERTY(QVariantMap profile READ profile NOTIFY profileChanged)
    Q_PROPERTY(QVariantMap playlistDetails READ playlistDetails NOTIFY playlistChanged)
    Q_PROPERTY(QStringList playlistTags READ playlistTags CONSTANT)
    Q_PROPERTY(QVariantMap playlistMarkers READ playlistMarkers NOTIFY playlistMarkersChanged)
    Q_PROPERTY(QStringList playlistMarkerIcons READ playlistMarkerIcons CONSTANT)
    Q_PROPERTY(int onlineFavoritesRevision READ onlineFavoritesRevision NOTIFY onlineFavoritesChanged)
  public:
    LibraryBridge(Library *library, PlaybackFacade *facade, TrackListModel *source,
                  TrackFilterModel *view, PlaylistListModel *playlists, QObject *parent = nullptr);
    QString playlistId() const { return QString::number(m_source->playlist()); }
    QString playlistName() const;
    QString error() const { return m_error; }
    QVariantMap statistics() const { return m_statistics; }
    QVariantMap profile() const;
    QVariantMap playlistDetails() const;
    Q_INVOKABLE QVariantMap playlistDetailsFor(const QString &id) const;
    QStringList playlistTags() const { return playlistTagOptions(); }
    QVariantMap playlistMarkers() const;
    QStringList playlistMarkerIcons() const;
    Q_INVOKABLE bool setPlaylistMarker(const QString &id, const QString &marker);
    Q_INVOKABLE bool setPlaylistOrder(const QStringList &ids);
    Q_INVOKABLE bool openPlaylist(const QString &id);
    Q_INVOKABLE void play(const QString &id,bool keepPlaying=false);
    Q_INVOKABLE void playAll();
    Q_INVOKABLE void shuffleAll();
    Q_INVOKABLE bool enqueueNext(const QStringList &keys);
    Q_INVOKABLE bool appendQueue(const QStringList &keys);
    Q_INVOKABLE QStringList visibleTrackKeys() const;
    Q_INVOKABLE QVariantMap trackDetails(const QString &id) const;
    Q_INVOKABLE QVariantMap queueLocation(const QString &id);
    Q_INVOKABLE bool saveProfile(const QString &nickname, const QString &description);
    Q_INVOKABLE bool setProfileAvatar(const QUrl &source);
    Q_INVOKABLE bool setTrackCover(const QString &id, const QUrl &source);
    Q_INVOKABLE bool openTrackFolder(const QString &id);
    Q_INVOKABLE bool toggleFavorite(const QString &id);
    Q_INVOKABLE bool discoveryFavorite(const QString &provider,const QVariantMap &song) const;
    Q_INVOKABLE bool toggleDiscoveryFavorite(const QString &provider,const QVariantMap &song,const QVariantMap &origin);
    int onlineFavoritesRevision() const { return m_onlineFavoritesRevision; }
    Q_INVOKABLE bool removeTrack(const QString &id);
    Q_INVOKABLE QString createPlaylist(const QString &name);
    Q_INVOKABLE QString pinCloudPlaylist(const QVariantMap &playlist);
    Q_INVOKABLE QVariantMap cloudPlaylist(const QString &key) const;
    Q_INVOKABLE bool setCloudPlaylistRemark(const QString &key,const QString &remark);
    void setCloudSongs(const QString &provider,const QVariantMap &playlist,const QVariantList &songs);
    Q_INVOKABLE bool renamePlaylist(const QString &id, const QString &name);
    Q_INVOKABLE bool deletePlaylist(const QString &id);
    Q_INVOKABLE bool addToPlaylist(const QString &playlist, const QString &track);
    Q_INVOKABLE bool removeFromPlaylist(const QString &track);
    Q_INVOKABLE bool moveInPlaylist(const QString &track, int direction);
    Q_INVOKABLE bool applyFavorite(const QStringList &tracks, bool favorite);
    Q_INVOKABLE bool addTracksToPlaylist(const QString &playlist, const QStringList &tracks);
    Q_INVOKABLE bool createPlaylistWithTracks(const QString &name,const QStringList &tracks);
    Q_INVOKABLE bool addDiscoveryTracks(const QString &playlist,const QString &provider,
                                       const QVariantList &songs,const QVariantMap &origin);
    Q_INVOKABLE bool createPlaylistWithDiscoveryTracks(const QString &name,const QString &provider,
                                                      const QVariantList &songs,const QVariantMap &origin);
    Q_INVOKABLE QVariantMap neteaseVideoEntry(const QString &key) const;
    Q_INVOKABLE QString trackSourceLabel(const QString &key) const;
    Q_INVOKABLE bool hasOnlineSelection(const QStringList &keys) const;
    Q_INVOKABLE bool removeTracksFromPlaylist(const QStringList &tracks);
    Q_INVOKABLE bool removeTracks(const QStringList &tracks, bool managed = false);
    Q_INVOKABLE bool moveTracksInPlaylist(const QStringList &tracks, int direction);
    Q_INVOKABLE bool setPlaylistCover(const QString &id, const QUrl &source);
    Q_INVOKABLE bool setPlaylistTags(const QString &id, const QStringList &tags);
    Q_INVOKABLE bool setPlaylistDescription(const QString &id, const QString &description);
    void refreshStatistics();
    void forgetMissing(const QVector<qint64> &ids);
  signals:
    void cloudPlaylistRequested(const QString &provider,const QString &id);
    void cloudPlaylistPinned(const QString &provider,const QString &id);
    void cloudPlayRequested(const QString &provider,const QStringList &ids,const QString &start,bool keepPlaying);
    void playlistChanged();
    void playlistMarkersChanged();
    void errorChanged();
    void operationFailed(const QString &message);
    void operationSucceeded();
    void statisticsChanged();
    void profileChanged();
    void onlineFavoritesChanged();
  private:
    QPointer<Library> m_library;
    QPointer<PlaybackFacade> m_facade;
    TrackListModel *m_source;
    TrackFilterModel *m_view;
    PlaylistListModel *m_playlists;
    QString m_error;
    QHash<QString, quint64> m_queryRevisions;
    QHash<QString, QString> m_queryErrors;
    quint64 m_queryRevision = 0;
    QVariantMap m_statistics;
    QTimer m_statisticsTimer;
    bool m_restoringSort=false;
    int m_onlineFavoritesRevision=0;
    void restoreSorting();
    void saveSorting();
    bool result(bool ok, const QString &fallback = {});
    bool hasPlaylist(qint64 id) const;
    QVector<qint64> checkedIds(const QStringList &keys) const;
    QVector<Track> selectedPlaylistEntries(const QStringList &keys) const;
    QString createPlaylistFromEntries(const QString &name,const QVector<Track> &entries);
    bool enqueuePlaylistEntries(const QStringList &keys,bool next);
};
}
