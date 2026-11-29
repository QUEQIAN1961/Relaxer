#pragma once
#include "library.h"
#include <QAbstractListModel>
#include <QPointer>
#include <QSortFilterProxyModel>
#include <QTimer>
#include <QUrl>
#include <QThreadPool>
#include <atomic>
#include <memory>

namespace relaxer {
// One read-only snapshot, refreshed once per coalesced Library::changed burst.
// No database connection, persistence or playback authority is owned here.
class TrackListModel final : public QAbstractListModel {
    Q_OBJECT
  public:
    enum Role { TrackId = Qt::UserRole + 1, Title, Artist, Album, Duration, Favorite, File, TrackKey,
                Cover, Plays, Heard, ImportedAt, LyricsAvailable, FileSize, RequiresSubscription, VideoTrack };
    explicit TrackListModel(Library *library, QObject *parent = nullptr);
    ~TrackListModel()override;
    int rowCount(const QModelIndex &parent = {}) const override;
    QVariant data(const QModelIndex &index, int role) const override;
    QHash<int, QByteArray> roleNames() const override;
    qint64 idAt(int row) const;
    int rowForId(qint64 id) const;
    QVector<qint64> ids() const;
    bool hasOnlineEntries() const { return m_onlineCount>0; }
    bool onlineFavorite(const QString &key) const { return m_onlineFavoriteKeys.contains(key); }
    Track trackAt(int row)const{return row>=0&&row<m_tracks.size()?m_tracks[row]:Track{};}
    bool matches(int row, const QString &text) const;
    qint64 playlist() const { return m_playlist; }
    void setPlaylist(qint64 playlist);
    void setCloudTracks(qint64 playlist,const QVector<Track> &tracks);
    void updateCloudTrack(const Track &track);
    void refresh();
    void refreshStatistics(qint64 trackId = 0);
    void refreshStatistics(const Track &current);
  private:
    QPointer<Library> m_library;
    QVector<Track> m_tracks;
    QVector<Track> m_cloudTracks;
    QSet<QString> m_onlineFavoriteKeys;
    qsizetype m_onlineCount=0;
    bool m_cloud=false;
    QHash<qint64, int> m_rows;
    QTimer m_refresh;
    QHash<QString,qint64> m_fileSizes;
    QThreadPool m_sizePool;QTimer m_sizeTimer;
    quint64 m_sizeRevision=0;
    std::shared_ptr<std::atomic_bool> m_sizeCancel;
    void readFileSizes();
    qint64 m_playlist = 0;
};

class TrackFilterModel final : public QSortFilterProxyModel {
    Q_OBJECT
    Q_PROPERTY(QString filterText READ filterText WRITE setFilterText NOTIFY filterTextChanged)
    Q_PROPERTY(int sortKey READ sortKey WRITE setSortKey NOTIFY sortChanged)
    Q_PROPERTY(bool descending READ descending WRITE setDescending NOTIFY sortChanged)
    Q_PROPERTY(QString selectedId READ selectedId WRITE setSelectedId NOTIFY selectionChanged)
    Q_PROPERTY(int selectedRow READ selectedRow NOTIFY selectionChanged)
    Q_PROPERTY(int count READ count NOTIFY countChanged)
    Q_PROPERTY(QString artistFilter READ artistFilter WRITE setArtistFilter NOTIFY filtersChanged)
    Q_PROPERTY(QString albumFilter READ albumFilter WRITE setAlbumFilter NOTIFY filtersChanged)
    Q_PROPERTY(QStringList artists READ artists NOTIFY optionsChanged)
    Q_PROPERTY(QStringList albums READ albums NOTIFY optionsChanged)
    Q_PROPERTY(qint64 totalDuration READ totalDuration NOTIFY totalsChanged)
    Q_PROPERTY(qint64 totalFileSize READ totalFileSize NOTIFY totalsChanged)
  public:
    explicit TrackFilterModel(TrackListModel *source, QObject *parent = nullptr);
    QString filterText() const { return m_filter; }
    void setFilterText(const QString &text);
    int sortKey() const { return m_sortKey; }
    void setSortKey(int key);
    bool descending() const { return m_descending; }
    void setDescending(bool value);
    void setSorting(int key,bool descending);
    Q_INVOKABLE void cycleSort(int key);
    QString selectedId() const { return QString::number(m_selected); }
    void setSelectedId(const QString &id);
    int selectedRow() const;
    int count() const { return rowCount(); }
    QString artistFilter() const { return m_artist; }
    void setArtistFilter(const QString &artist);
    QString albumFilter() const { return m_album; }
    void setAlbumFilter(const QString &album);
    QStringList artists() const;
    QStringList albums() const;
    qint64 totalDuration() const;
    qint64 totalFileSize() const;
    QVector<qint64> ids() const;
    Q_INVOKABLE QString idAt(int row) const;
    Q_INVOKABLE void clearFilters();
  signals:
    void filterTextChanged();
    void sortChanged();
    void selectionChanged();
    void countChanged();
    void totalsChanged();
    void filtersChanged();
    void optionsChanged();
  protected:
    bool filterAcceptsRow(int row, const QModelIndex &parent) const override;
    bool lessThan(const QModelIndex &left, const QModelIndex &right) const override;
  private:
    QPointer<TrackListModel> m_source;
    QString m_filter;
    QString m_artist, m_album;
    qint64 m_selected = 0;
    int m_sortKey = 0;
    bool m_descending = false;
    QTimer m_notifications;
    mutable bool m_totalsDirty=true;
    mutable qint64 m_totalDuration=0,m_totalFileSize=0;
    void updateTotals()const;
    void changed();
};

class PlaylistListModel final : public QAbstractListModel {
    Q_OBJECT
    Q_PROPERTY(int count READ count NOTIFY countChanged)
  public:
    explicit PlaylistListModel(Library *library, QObject *parent = nullptr);
    int count() const { return m_playlists.size(); }
    int rowCount(const QModelIndex &parent = {}) const override;
    QVariant data(const QModelIndex &index, int role) const override;
    QHash<int, QByteArray> roleNames() const override;
    bool contains(qint64 id) const;
    Q_INVOKABLE QVariantMap get(int row) const;
    void refresh();
  signals:
    void countChanged();
  private:
    QPointer<Library> m_library;
    QVector<Playlist> m_playlists;
    QTimer m_refresh;
};
}
