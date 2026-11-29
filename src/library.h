#pragma once
#include <QCache>
#include "model.h"
#include "music-storage.h"
#include <QJsonValue>
#include <QJsonArray>
#include <QObject>
#include <QSqlDatabase>
#include <QSqlQuery>
#include <QHash>
#include <QSet>
namespace relaxer {
enum class TranslationJudgment { Unknown, NeedsTranslation, NoTranslationNeeded };
struct LyricsFilterState {
    Track track;
    bool instrumental=false;
    TranslationJudgment judgment=TranslationJudgment::Unknown;
};
struct LookupCache { bool fresh=false, noResult=false; QJsonArray records; };
// Snapshot only the lyric files about to be replaced, never the music library.
struct LyricFileSnapshot {
    QString path;
    bool exists=false;
    QByteArray digest;
    bool operator==(const LyricFileSnapshot &other) const {
        return path==other.path&&exists==other.exists&&digest==other.digest;
    }
};
struct LyricsSaveSnapshot {
    qint64 id=0;
    QString hash,lyrics,error,trackFile;
    LyricFileSnapshot source,target;
    bool valid=false;
};
struct LyricsSaveMetrics { quint64 fileReads=0,digestComputations=0; };
class Library : public QObject {
    Q_OBJECT
  public:
    explicit Library(QString root, QObject *parent = nullptr);
    ~Library() override;
    QString root() const { return m_root; }
    QString absolute(const QString &relative) const;
    MusicStorage musicStorage() const;
    bool setMusicDirectory(const QString &directory);
    bool open(QString *error = nullptr);
    qint64 trackCount() const;
    QVector<Track> tracks(qint64 playlist = 0, const QString &filter = {}) const;
    QVector<Track> playlistEntries(qint64 playlist) const;
    bool containsPlaylistEntry(qint64 playlist,qint64 track) const;
    QVector<Track> searchEqualizerSongs(const QString &query,int limit=41,QString *error=nullptr) const;
    QVector<Track> recent() const;
    QVector<Track> profileTracks(bool recent) const;
    Track track(qint64 id) const;
    QVector<Track> matchingTracks() const;
    // Unique existing rows only; callers retain their own order/duplicates.
    QHash<qint64, Track> tracksByIds(const QVector<qint64> &ids) const;
    // One synchronous operation snapshot, bounded to 256 IDs per SELECT.
    QHash<qint64,LyricsFilterState> lyricsFilterStates(const QVector<qint64> &ids) const;
    qint64 insert(const Track &t);
    qint64 insertImportedTrack(const Track &t,bool *added);
    QVector<Playlist> playlists() const;
    qint64 createPlaylist(const QString &name,const QVector<Track> &entries = {});
    qint64 pinCloudPlaylist(const QString &provider,const QString &remoteId,const QString &name,const QString &cover,int count);
    bool renamePlaylist(qint64 id, const QString &name);
    bool deletePlaylist(qint64 id);
    bool playlistCover(qint64 id, const QString &source);
    bool playlistTags(qint64 id, const QStringList &tags);
    bool playlistDescription(qint64 id, const QString &description);
    bool addToPlaylist(qint64 playlist, const QVector<qint64> &ids);
    bool fillOnlineVideoTags(const QString &key,const QString &artist,const QString &album);
    bool addPlaylistEntries(qint64 playlist,const QVector<Track> &entries);
    bool removeFromPlaylist(qint64 playlist, const QVector<qint64> &ids);
    bool reorder(qint64 playlist,const QVector<qint64> &ids,bool includeOnline=false);
    bool favorite(qint64 id, bool value);
    bool onlineFavorite(const QString &providerKey) const;
    QSet<QString> onlineFavoriteKeys(bool includeLocalDownloads=true) const;
    bool setTrackFavorites(const QVector<Track> &tracks,bool value);
    bool linkFavoriteDownload(const QString &providerKey,qint64 localTrack);
    bool remove(const QVector<qint64> &ids); // Remove references; retain managed files.
    bool removeManaged(const QVector<qint64> &ids);
    bool favorites(const QVector<qint64> &ids,bool value);
    bool saveLyrics(qint64 id,const QByteArray &data);
    bool saveLyricsPreservingText(qint64 id,const QByteArray &data);
    LyricsSaveSnapshot lyricsSaveSnapshot(qint64 id) const;
    bool lyricsSnapshotMatches(const LyricsSaveSnapshot &snapshot,QString *error=nullptr) const;
    bool saveLyricsChecked(qint64 id,const QByteArray &data,const LyricsSaveSnapshot &snapshot,bool preserveText=false);
    bool updateArtwork(qint64 id, const QString &source);
    bool artworkSnapshotMatches(const ArtworkResult &result) const;
    bool applyArtworkRepair(const ArtworkResult &result);
    bool updateLyrics(qint64 id, const QString &source);
    LookupCache lookupCache(qint64 id) const;
    bool saveLookupCache(qint64 id,const QJsonArray &records,bool noResult);
    bool clearLookupCache(qint64 id);
    int lyricOffset(qint64 id) const;
    bool setLyricOffset(qint64 id,int milliseconds);
    bool isInstrumental(qint64 id) const;
    bool markInstrumental(qint64 id);
    TranslationJudgment translationJudgment(qint64 id) const;
    bool setTranslationJudgment(qint64 id, TranslationJudgment judgment);
    QJsonValue setting(const QString &key, const QJsonValue &fallback = {}) const;
    bool setSetting(const QString &key, const QJsonValue &value);
    bool setSettings(const QJsonObject &values);
    Session startSession(qint64 track, qint64 duration);
    Session startOnlineSession(const Track &track);
    QVector<Track> onlineTracks() const;
    Track onlineTrack(const QString &key) const;
    bool saveOnlineSession(Session &session,qint64 delta,int threshold,bool finished=false);
    Session session(qint64 id) const;
    bool saveSession(Session &s, qint64 delta, int threshold, bool finished = false);
    bool recordPlaybackHistory(const Track &track);
    QVariantList playbackHistory(const QString &query={},int offset=0,const QString &sortKey="endedAt",bool descending=true) const;
    qint64 totalHeard() const;
    qint64 totalPlays() const;
    QString lastError() const { return m_error; }
    void deferChanges(bool on);
  signals:
    void queryFailed(const QString &query, const QString &message) const;
    void querySucceeded(const QString &query) const;
    void changed();
    void statsChanged();
    void onlineFavoritesChanged();
    void playbackHistoryChanged();
    void settingsUpdated(const QStringList &keys);

  private:
    bool appendPlaylistEntries(qint64 playlist,const QVector<Track> &entries);
    qint64 downloadedFavoriteTrackId(const QString &providerKey) const;
    bool finishPlaylistEdit(bool success);
    bool artworkMetadataMatches(const ArtworkResult &result) const;
    friend class LibraryDiagnostics;
    mutable LyricsSaveMetrics m_lyricsSaveMetrics;
    mutable QCache<qint64,Session> m_sessionCache{8},m_onlineSessionCache{8};
    mutable bool m_totalsValid=false;
    mutable qint64 m_totalHeard=0,m_totalPlays=0;
    void refreshTotals()const;
    QString m_root, m_connection;
    bool writeLyrics(qint64 id,const QByteArray &data,const LyricsSaveSnapshot *snapshot=nullptr);
    mutable QString m_error;
    int m_deferChanges = 0;
    bool m_changePending = false;
    QSqlDatabase m_db;
    bool exec(const QString &sql, const QVariantList &args = {}) const;
    void notifyChanged();
    Track fromQuery(const QSqlQuery &q) const;
    bool copyImage(const QString &source, const QString &relative);
    bool playlistExists(qint64 id) const;
    bool writablePlaylist(qint64 id) const;
};
} // namespace relaxer
