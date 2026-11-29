#include "library-model.h"
#include <QThread>
#include <QFileInfo>
#include <QDateTime>
#include <QUrlQuery>
#include <QJsonArray>
#include <QJsonObject>
#include <algorithm>
#include <climits>
#include <QRunnable>

namespace relaxer {
namespace {
QUrl artworkUrl(const QString &path) {
    if(path.isEmpty())return {};
    const QFileInfo info(path);auto url=QUrl::fromLocalFile(path);QUrlQuery query;
    query.addQueryItem("revision",QString::number(info.lastModified().toMSecsSinceEpoch())+":"+QString::number(info.size()));
    url.setQuery(query);return url;
}
}

TrackListModel::TrackListModel(Library *library, QObject *parent) : QAbstractListModel(parent), m_library(library) {
    Q_ASSERT(library && library->thread() == thread());
    m_sizePool.setMaxThreadCount(1);m_sizePool.setExpiryTimeout(5000);m_sizeTimer.setSingleShot(true);
    connect(&m_sizeTimer,&QTimer::timeout,this,&TrackListModel::readFileSizes);
    m_refresh.setSingleShot(true);
    connect(&m_refresh, &QTimer::timeout, this, &TrackListModel::refresh);
    connect(library, &Library::changed, this, [this] { if (!m_refresh.isActive()) m_refresh.start(0); });
    connect(library, &Library::playbackHistoryChanged, this, [this] {
        if (m_playlist <= -2 && !m_refresh.isActive()) m_refresh.start(0);
    });
    m_onlineFavoriteKeys=library->onlineFavoriteKeys();
    connect(library,&Library::onlineFavoritesChanged,this,[this]{
        m_onlineFavoriteKeys=m_library->onlineFavoriteKeys();
        if(m_playlist==-1){if(!m_refresh.isActive())m_refresh.start(0);}
        else if(m_onlineCount>0)emit dataChanged(index(0),index(m_tracks.size()-1),{Favorite});
    });
    connect(library, &QObject::destroyed, this, [this] { m_library = nullptr; m_refresh.stop(); refresh(); });
    refresh();
}
int TrackListModel::rowCount(const QModelIndex &parent) const { return parent.isValid() ? 0 : m_tracks.size(); }
QHash<int, QByteArray> TrackListModel::roleNames() const {
    return {{TrackId, "trackId"}, {Title, "title"}, {Artist, "artist"}, {Album, "album"},
            {Duration, "duration"}, {Favorite, "favorite"}, {File, "file"}, {TrackKey, "trackKey"},
            {Cover, "cover"}, {Plays, "plays"}, {Heard, "heard"}, {ImportedAt, "importedAt"},
            {LyricsAvailable, "lyricsAvailable"}, {FileSize, "fileSize"}, {RequiresSubscription,"requiresSubscription"},{VideoTrack,"videoTrack"}};
}
QVariant TrackListModel::data(const QModelIndex &index, int role) const {
    if (!index.isValid() || index.column() != 0 || index.row() < 0 || index.row() >= m_tracks.size()) return {};
    const auto &t = m_tracks[index.row()];
    switch (role) {
    case TrackId: return t.id;
    case TrackKey: return QString::number(t.id); // Lossless command key across QML/JS.
    case Title: case Qt::DisplayRole: return t.title;
    case Artist: return t.artist;
    case RequiresSubscription: return t.requiresSubscription;
    case VideoTrack: return isVideoTrack(t);
    case Album: return t.album;
    case Duration: return t.duration;
    case Favorite: return isOnlineTrack(t)?onlineFavorite(t.hash):t.favorite;
    case File: return t.file;
    case Cover:
        if(m_cloud||isOnlineTrack(t))return t.cover.isEmpty()?QUrl{}:t.cover.startsWith("http")?QUrl(t.cover):QUrl::fromLocalFile(t.cover);
        return m_library&&!t.cover.isEmpty()?artworkUrl(m_library->absolute(t.cover)):QUrl{};
    case Plays: return t.plays;
    case Heard: return t.heard;
    case ImportedAt: return t.importedAt;
    case LyricsAvailable: return !t.lyrics.isEmpty();
    case FileSize: {
        if (!m_library||m_cloud||isOnlineTrack(t)) return qint64(-1);
        const auto path = m_library->absolute(t.file);
        return m_fileSizes.value(path,-1);
    }
    default: return {};
    }
}
qint64 TrackListModel::idAt(int row) const { return row >= 0 && row < m_tracks.size() ? m_tracks[row].id : 0; }
int TrackListModel::rowForId(qint64 id) const { return m_rows.value(id, -1); }
QVector<qint64> TrackListModel::ids() const {
    QVector<qint64> result; result.reserve(m_tracks.size());
    for (const auto &track : m_tracks) result.append(track.id);
    return result;
}
bool TrackListModel::matches(int row, const QString &text) const {
    if (row < 0 || row >= m_tracks.size()) return false;
    const auto &track = m_tracks[row];
    return track.title.contains(text,Qt::CaseInsensitive) || track.artist.contains(text,Qt::CaseInsensitive) ||
           track.album.contains(text,Qt::CaseInsensitive);
}
void TrackListModel::setPlaylist(qint64 playlist) {
    if (m_playlist == playlist) return;
    m_playlist = playlist;m_cloud=false;m_cloudTracks.clear();
    if(m_library)for(const auto &list:m_library->playlists())if(list.id==playlist){m_cloud=!list.provider.isEmpty();break;}
    m_refresh.stop(); refresh();
}
void TrackListModel::setCloudTracks(qint64 playlist,const QVector<Track> &tracks){
    if(!m_cloud||m_playlist!=playlist)return;
    const int before=m_tracks.size();bool append=tracks.size()>before;
    for(int i=0;append&&i<before;++i)append=tracks[i].id==m_tracks[i].id;
    if(append&&before>0){beginInsertRows({},before,tracks.size()-1);m_cloudTracks=tracks;m_tracks=tracks;m_onlineCount=tracks.size();for(int i=before;i<tracks.size();++i)m_rows.insert(tracks[i].id,i);endInsertRows();return;}
    m_cloudTracks=tracks;refresh();
}
void TrackListModel::updateCloudTrack(const Track &track){
    if(!m_cloud)return;const auto row=rowForId(track.id);if(row<0)return;auto updated=track;updated.plays=m_tracks[row].plays;updated.heard=m_tracks[row].heard;if(!updated.matchedLocalId)updated.matchedLocalId=m_tracks[row].matchedLocalId;m_tracks[row]=updated;m_cloudTracks[row]=updated;emit dataChanged(index(row),index(row),{Cover,Favorite});
}
void TrackListModel::refresh() {
    Q_ASSERT(QThread::currentThread() == thread());
    QVector<Track> next;
    if (m_library) {
        if (m_cloud) next = m_cloudTracks;
        else if (m_playlist <= -2) next = m_library->profileTracks(m_playlist == -2);
        else if (m_playlist != 0) next = m_library->playlistEntries(m_playlist);
        else next = m_library->tracks();
    }
    beginResetModel();
    m_tracks = next; m_rows.clear(); m_rows.reserve(m_tracks.size());
    m_onlineCount=std::count_if(m_tracks.cbegin(),m_tracks.cend(),isOnlineTrack);
    for (int row = 0; row < m_tracks.size(); ++row) m_rows.insert(m_tracks[row].id, row);
    endResetModel();
    if(m_sizeCancel)m_sizeCancel->store(true);++m_sizeRevision;m_sizeTimer.start(0);
}
TrackListModel::~TrackListModel(){m_sizeTimer.stop();if(m_sizeCancel)m_sizeCancel->store(true);m_sizePool.clear();m_sizePool.waitForDone();}
void TrackListModel::readFileSizes(){
    if(m_sizeCancel)m_sizeCancel->store(true);m_sizePool.clear();const auto revision=++m_sizeRevision;
    if(!m_library||m_cloud){m_fileSizes.clear();return;}
    QStringList paths;paths.reserve(m_tracks.size());QSet<QString> current;
    for(const auto &track:m_tracks){if(isOnlineTrack(track))continue;const auto path=m_library->absolute(track.file);if(!current.contains(path)){paths.append(path);current.insert(path);}}
    for(auto it=m_fileSizes.begin();it!=m_fileSizes.end();)if(!current.contains(it.key()))it=m_fileSizes.erase(it);else ++it;
    const auto cancelled=std::make_shared<std::atomic_bool>(false);m_sizeCancel=cancelled;
    m_sizePool.start(QRunnable::create([this,paths,revision,cancelled]{
        QHash<QString,qint64> sizes;sizes.reserve(paths.size());
        for(const auto &path:paths){if(cancelled->load())return;const QFileInfo file(path);sizes.insert(path,file.isFile()?file.size():-1);}
        if(cancelled->load())return;
        QMetaObject::invokeMethod(this,[this,sizes,revision]{
            if(revision!=m_sizeRevision)return;m_fileSizes=sizes;
            if(!m_tracks.isEmpty())emit dataChanged(index(0),index(m_tracks.size()-1),{FileSize});
        },Qt::QueuedConnection);
    }));
}
void TrackListModel::refreshStatistics(qint64 trackId) {
    Track track;
    track.id = trackId;
    refreshStatistics(track);
}

void TrackListModel::refreshStatistics(const Track &current) {
    if (!m_library || current.id <= 0) return;
    const auto trackId = current.matchedLocalId && m_playlist <= -2 ? current.matchedLocalId : current.id;
    const auto row = rowForId(trackId);
    if (row < 0) {
        if (m_playlist <= -2 && isOnlineTrack(current) && !current.matchedLocalId &&
            m_library->onlineTrack(current.hash).heard > 0 && !m_refresh.isActive())
            m_refresh.start(0);
        return;
    }
    // The facade identifies the one track that accumulated listening time;
    // keep ordinary progress independent of total library size.
    auto &track=m_tracks[row];
    const auto updated=isOnlineTrack(track)?(track.matchedLocalId?m_library->track(track.matchedLocalId):m_library->onlineTrack(track.hash)):m_library->track(trackId);
    if ((!isOnlineTrack(track)&&!updated.id) || (track.plays == updated.plays && track.heard == updated.heard)) return;
    if (m_playlist == -3 && track.plays != updated.plays) {
        if (!m_refresh.isActive()) m_refresh.start(0);
        return;
    }
    track.plays = updated.plays; track.heard = updated.heard;
    if(m_cloud)m_cloudTracks[row]=track;
    emit dataChanged(index(row), index(row), {Plays, Heard});
}

namespace {
QStringList artistNames(const QString &artist) {
    if (artist.contains("AC/DC", Qt::CaseInsensitive)) return {artist};
    QStringList names;
    for (const auto &part : artist.split('/', Qt::SkipEmptyParts))
        if (!part.trimmed().isEmpty()) names.append(part.trimmed());
    return names;
}
bool matchesArtist(const QString &value, const QString &filter) {
    if (filter.isEmpty() || value.compare(filter, Qt::CaseInsensitive) == 0) return true;
    for (const auto &name : artistNames(value)) if (name.compare(filter, Qt::CaseInsensitive) == 0) return true;
    return false;
}
void normalizeOptions(QStringList &options) {
    options.removeAll(QString()); options.removeDuplicates(); options.sort(Qt::CaseInsensitive);
}
}

TrackFilterModel::TrackFilterModel(TrackListModel *source, QObject *parent)
    : QSortFilterProxyModel(parent), m_source(source) {
    setSourceModel(source); setDynamicSortFilter(true); sort(0);
    m_notifications.setSingleShot(true);
    connect(&m_notifications,&QTimer::timeout,this,&TrackFilterModel::changed);
    connect(this, &QAbstractItemModel::modelReset, this, &TrackFilterModel::changed);
    connect(source, &QAbstractItemModel::modelReset, this, [this] { emit optionsChanged(); });
    connect(source,&QAbstractItemModel::dataChanged,this,[this](const QModelIndex &,const QModelIndex &,const QList<int> &roles){
        if(roles.isEmpty()||roles.contains(TrackListModel::Duration)||roles.contains(TrackListModel::FileSize)){m_totalsDirty=true;emit totalsChanged();}
    });
    connect(this, &QAbstractItemModel::layoutChanged, this, &TrackFilterModel::changed);
    const auto notify = [this] { if (!m_notifications.isActive()) m_notifications.start(0); };
    connect(this, &QAbstractItemModel::rowsInserted, this, notify);
    connect(this, &QAbstractItemModel::rowsRemoved, this, notify);
}
void TrackFilterModel::changed() {
    m_notifications.stop();
    m_totalsDirty=true;emit totalsChanged();
    if (m_selected && (!m_source || m_source->rowForId(m_selected) < 0)) m_selected = 0;
    emit countChanged(); emit selectionChanged();
}
void TrackFilterModel::setFilterText(const QString &text) {
    if (m_filter == text) return;
    m_filter = text; invalidateFilter(); emit filterTextChanged(); changed();
}
void TrackFilterModel::setSortKey(int key) { setSorting(key,m_descending); }
void TrackFilterModel::setDescending(bool value) { setSorting(m_sortKey,value); }
void TrackFilterModel::setSorting(int key, bool descending) {
    if (m_source && m_source->playlist() <= -2) {
        key = 0;
        descending = false;
    }
    if (key < 0 || key > 8 || (m_sortKey == key && m_descending == descending)) return;
    static const int roles[]{Qt::DisplayRole, TrackListModel::Title, TrackListModel::Artist, TrackListModel::Album,
        TrackListModel::Duration, TrackListModel::Plays, TrackListModel::ImportedAt, TrackListModel::Heard, TrackListModel::FileSize};
    m_sortKey=key; m_descending=descending;
    setSortRole(roles[key]); invalidate(); sort(0,descending ? Qt::DescendingOrder : Qt::AscendingOrder);
    emit sortChanged(); emit selectionChanged();
}
void TrackFilterModel::cycleSort(int key) {
    if (key < 1 || key > 8) return;
    if (m_sortKey != key) setSorting(key,false);
    else if (!m_descending) setSorting(key,true);
    else setSorting(0,false);
}
void TrackFilterModel::setSelectedId(const QString &id) {
    const auto value = id.toLongLong();
    if (value && (!m_source || m_source->rowForId(value) < 0)) return;
    if (m_selected != value) { m_selected = value; emit selectionChanged(); }
}
int TrackFilterModel::selectedRow() const {
    if (!m_source) return -1;
    const auto source = m_source->index(m_source->rowForId(m_selected), 0);
    const auto mapped = mapFromSource(source);
    return mapped.isValid() ? mapped.row() : -1;
}
QVector<qint64> TrackFilterModel::ids() const {
    QVector<qint64> result; result.reserve(rowCount());
    for (int row = 0; row < rowCount(); ++row) result.append(idAt(row).toLongLong());
    return result;
}
QString TrackFilterModel::idAt(int row) const { return data(index(row, 0), TrackListModel::TrackId).toString(); }
void TrackFilterModel::setArtistFilter(const QString &artist) {
    if (m_artist == artist) return;
    m_artist = artist;
    // Album choices follow the selected artist, as in the stable filter menu.
    if (!m_album.isEmpty() && !albums().contains(m_album, Qt::CaseInsensitive)) m_album.clear();
    invalidateFilter(); emit filtersChanged(); emit optionsChanged(); changed();
}
void TrackFilterModel::setAlbumFilter(const QString &album) {
    if (m_album == album) return;
    m_album = album; invalidateFilter(); emit filtersChanged(); changed();
}
QStringList TrackFilterModel::artists() const {
    QStringList options;
    if (m_source) for (int row = 0; row < m_source->rowCount(); ++row) {
        const auto artist = m_source->data(m_source->index(row), TrackListModel::Artist).toString();
        options.append(artist); options.append(artistNames(artist));
    }
    normalizeOptions(options); return options;
}
QStringList TrackFilterModel::albums() const {
    QStringList options;
    if (m_source) for (int row = 0; row < m_source->rowCount(); ++row) {
        const auto index = m_source->index(row);
        if (matchesArtist(m_source->data(index, TrackListModel::Artist).toString(), m_artist))
            options.append(m_source->data(index, TrackListModel::Album).toString());
    }
    normalizeOptions(options); return options;
}
void TrackFilterModel::updateTotals()const{
    if(!m_totalsDirty)return;m_totalDuration=0;m_totalFileSize=0;
    for(int row=0;row<rowCount();++row){const auto item=index(row,0);m_totalDuration+=data(item,TrackListModel::Duration).toLongLong();m_totalFileSize+=qMax<qint64>(0,data(item,TrackListModel::FileSize).toLongLong());}
    m_totalsDirty=false;
}
qint64 TrackFilterModel::totalDuration()const{updateTotals();return m_totalDuration;}
qint64 TrackFilterModel::totalFileSize()const{updateTotals();return m_totalFileSize;}
void TrackFilterModel::clearFilters() {
    const bool textChanged = !m_filter.isEmpty(), selectorsChanged = !m_artist.isEmpty() || !m_album.isEmpty();
    m_filter.clear(); m_artist.clear(); m_album.clear(); invalidateFilter();
    if (textChanged) emit filterTextChanged();
    if (selectorsChanged) { emit filtersChanged(); emit optionsChanged(); }
    changed();
}
bool TrackFilterModel::filterAcceptsRow(int row, const QModelIndex &parent) const {
    Q_UNUSED(parent)
    if (!m_source || (!m_filter.isEmpty() && !m_source->matches(row,m_filter))) return false;
    if (m_artist.isEmpty() && m_album.isEmpty()) return true;
    const auto index = m_source->index(row);
    return matchesArtist(m_source->data(index, TrackListModel::Artist).toString(), m_artist) &&
           (m_album.isEmpty() || m_source->data(index, TrackListModel::Album).toString().compare(m_album, Qt::CaseInsensitive) == 0);
}
bool TrackFilterModel::lessThan(const QModelIndex &left, const QModelIndex &right) const {
    if (m_sortKey == 0) return left.row() < right.row();
    const int role = m_sortKey == 1 ? TrackListModel::Title : m_sortKey == 2 ? TrackListModel::Artist :
                     m_sortKey == 3 ? TrackListModel::Album : m_sortKey == 4 ? TrackListModel::Duration :
                     m_sortKey == 5 ? TrackListModel::Plays : m_sortKey == 6 ? TrackListModel::ImportedAt :
                     m_sortKey == 7 ? TrackListModel::Heard : TrackListModel::FileSize;
    const auto a = m_source->data(left, role), b = m_source->data(right, role);
    const bool numeric = role == TrackListModel::Duration || role == TrackListModel::Plays ||
                         role == TrackListModel::Heard || role == TrackListModel::FileSize;
    const int comparison = numeric ? (a.toLongLong() < b.toLongLong() ? -1 : a == b ? 0 : 1)
        : QString::localeAwareCompare(a.toString(), b.toString());
    return comparison == 0 ? m_source->idAt(left.row()) < m_source->idAt(right.row()) : comparison < 0;
}

PlaylistListModel::PlaylistListModel(Library *library, QObject *parent) : QAbstractListModel(parent), m_library(library) {
    Q_ASSERT(library && library->thread() == thread());
    m_refresh.setSingleShot(true);
    const auto schedule = [this] { if (!m_refresh.isActive()) m_refresh.start(0); };
    connect(library, &Library::changed, this, schedule);
    // Playlist metadata is refreshed only on content changes. Progress samples
    // must not trigger full playlist aggregate queries.
    connect(&m_refresh, &QTimer::timeout, this, &PlaylistListModel::refresh);
    connect(library,&Library::settingsUpdated,this,[schedule](const QStringList &keys) {
        if(keys.contains("qml.playlistOrder")||keys.contains("qml.cloudPlaylistRemarks"))schedule();
    });
    connect(library, &QObject::destroyed, this, [this] { m_library = nullptr; m_refresh.stop(); refresh(); });
    refresh();
}
int PlaylistListModel::rowCount(const QModelIndex &parent) const { return parent.isValid() ? 0 : m_playlists.size(); }
QHash<int, QByteArray> PlaylistListModel::roleNames() const {
    return {{Qt::UserRole + 1, "playlistId"}, {Qt::UserRole + 2, "name"}, {Qt::UserRole + 3, "trackCount"},
            {Qt::UserRole + 4, "playlistKey"}, {Qt::UserRole + 5, "cover"}, {Qt::UserRole + 6, "tags"},
            {Qt::UserRole + 7, "description"}, {Qt::UserRole + 8, "plays"},{Qt::UserRole+9,"cloud"},{Qt::UserRole+10,"provider"},{Qt::UserRole+11,"remoteId"}};
}
QVariant PlaylistListModel::data(const QModelIndex &index, int role) const {
    if (!index.isValid() || index.row() < 0 || index.row() >= m_playlists.size()) return {};
    const auto &p = m_playlists[index.row()];
    switch (role) {
    case Qt::UserRole + 1: return p.id;
    case Qt::UserRole + 4: return QString::number(p.id);
    case Qt::UserRole + 2: case Qt::DisplayRole: {const auto remark=!p.provider.isEmpty()&&m_library?m_library->setting("qml.cloudPlaylistRemarks").toObject().value(QString::number(p.id)).toString():QString();return remark.isEmpty()?p.name:remark;}
    case Qt::UserRole + 3: return p.count;
    case Qt::UserRole + 5: return !p.provider.isEmpty()?QUrl(p.cover):m_library && !p.cover.isEmpty() ? artworkUrl(m_library->absolute(p.cover)) : QUrl{};
    case Qt::UserRole + 6: return p.tags;
    case Qt::UserRole + 7: return p.description;
    case Qt::UserRole + 8: return p.plays;
    case Qt::UserRole+9:return !p.provider.isEmpty();
    case Qt::UserRole+10:return p.provider;
    case Qt::UserRole+11:return p.remoteId;
    default: return {};
    }
}
bool PlaylistListModel::contains(qint64 id) const {
    for (const auto &p : m_playlists) if (p.id == id) return true;
    return false;
}
void PlaylistListModel::refresh() {
    auto lists=m_library?m_library->playlists():QVector<Playlist>{};
    QHash<QString,int> positions;
    if(m_library)for(const auto &id:m_library->setting("qml.playlistOrder").toArray())
        if(!positions.contains(id.toString()))positions.insert(id.toString(),positions.size());
    std::stable_sort(lists.begin(),lists.end(),[&](const Playlist &a,const Playlist &b) {
        return positions.value(QString::number(a.id),INT_MAX)<positions.value(QString::number(b.id),INT_MAX);
    });
    beginResetModel();m_playlists=std::move(lists);endResetModel();
    emit countChanged();
}
QVariantMap PlaylistListModel::get(int row) const {
    if(row<0||row>=m_playlists.size())return {};
    const auto &playlist=m_playlists[row];
    return {{"playlistKey",QString::number(playlist.id)},{"name",data(index(row),Qt::DisplayRole)},{"cloud",!playlist.provider.isEmpty()},{"provider",playlist.provider},{"remoteId",playlist.remoteId}};
}
}
