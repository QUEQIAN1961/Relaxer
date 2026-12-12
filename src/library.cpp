#include "library.h"
#include "artwork-recovery.h"
#include "kugou-track-metadata.h"
#include "lyrics-replacement-policy.h"
#include "lyric-text.h"
#include "lyrics.h"
#include "lyrics.h"
#include "lyrics-document-reader.h"
#include <QBuffer>
#include <QCryptographicHash>
#include <QDateTime>
#include <QCollator>
#include <algorithm>
#include <utility>
#include <QDir>
#include <QFile>
#include <QFileInfo>
#include <QImageReader>
#include <QJsonArray>
#include <QJsonDocument>
#include <QSaveFile>
#include <QSet>
#include <QSqlError>
#include <QSqlQuery>
#include <QUuid>
#include <QUrl>
#include <QThread>
namespace relaxer {
namespace {
QVariantList onlineEntryValues(const Track &track) {
    QJsonObject metadata;
    for(const auto &key:QStringList{"id","mid","mediaMid","songType","albumId","audioId","kugouHashes","bvid"})
        if(track.onlineMetadata.contains(key))metadata[key]=track.onlineMetadata.value(key);
    const auto origin=track.onlineMetadata.value("queueOrigin").toObject();
    if(!origin.isEmpty())metadata["queueOrigin"]=QJsonObject{
        {"provider",origin.value("provider").toString()},{"kind",origin.value("kind").toString()},
        {"id",origin.value("id").toString()},{"name",origin.value("name").toString()}};
    auto cover=QUrl(track.onlineMetadata.value("thumbnail").toString());
    if(cover.isEmpty())cover=QUrl(track.onlineMetadata.value("cover").toString());
    if(cover.isEmpty())cover=QUrl(track.cover);
    if((cover.scheme()!="https"&&cover.scheme()!="http")||cover.host().isEmpty()||!cover.userInfo().isEmpty())
        cover=QUrl();
    cover.setQuery(QString());
    cover.setFragment(QString());
    const auto title=track.onlineMetadata.value("videoTitle").toString(track.title);
    const auto duration=track.onlineMetadata.value("fullDurationMs").toInteger(track.duration);
    return {title,track.artist,track.album,cover.toString(),duration,track.requiresSubscription,
            QString::fromUtf8(QJsonDocument(metadata).toJson(QJsonDocument::Compact))};
}
}
Library::Library(QString root, QObject *p)
    : QObject(p), m_root(QDir(root).absolutePath()), m_connection(QUuid::createUuid().toString()) {}
Library::~Library() {
    m_db.close();
    m_db = QSqlDatabase();
    QSqlDatabase::removeDatabase(m_connection);
}
void Library::deferChanges(bool on) {
    if (on) {
        ++m_deferChanges;
        return;
    }
    if (m_deferChanges <= 0)
        return;
    --m_deferChanges;
    if (m_deferChanges == 0 && m_changePending) {
        m_changePending = false;
        emit changed();
    }
}
void Library::notifyChanged() {
    m_sessionCache.clear();m_onlineSessionCache.clear();m_totalsValid=false;
    if (m_deferChanges > 0) {
        m_changePending = true;
        return;
    }
    emit changed();
}
QString Library::absolute(const QString &r) const {
    return r.isEmpty() ? QString() : QDir(m_root).filePath(r);
}
MusicStorage Library::musicStorage() const {
    const auto saved=setting("library.musicStorage").toObject();
    auto directory=saved.value("directory").toString();
    if(directory.isEmpty())directory=absolute("Music");
    MusicStorage storage{directory,{}};
    for(const auto &value:saved.value("customDirectories").toArray())
        if(value.isString())storage.customDirectories.append(value.toString());
    return storage;
}
bool Library::setMusicDirectory(const QString &directory) {
    const QFileInfo selected(directory);
    if(!selected.isDir()||!selected.isWritable()){
        m_error="无法写入所选本地音乐目录";
        return false;
    }
    const auto canonical=selected.canonicalFilePath();
    if(canonical.isEmpty()){
        m_error="无法访问所选本地音乐目录";
        return false;
    }
    auto storage=musicStorage();
    const auto defaultDirectory=QFileInfo(absolute("Music")).canonicalFilePath();
    if(!sameMusicPath(canonical,defaultDirectory)&&
        std::none_of(storage.customDirectories.cbegin(),storage.customDirectories.cend(),
            [&](const auto &path){return sameMusicPath(path,canonical);}))
        storage.customDirectories.append(canonical);
    const auto active=sameMusicPath(canonical,defaultDirectory)?QString{}:canonical;
    return setSetting("library.musicStorage",QJsonObject{{"directory",active},
        {"customDirectories",QJsonArray::fromStringList(storage.customDirectories)}});
}
bool Library::exec(const QString &s, const QVariantList &a) const {
    QSqlQuery q(m_db);
    q.prepare(s);
    for (const auto &v : a)
        q.addBindValue(v);
    if (!q.exec()) {
        m_error = q.lastError().text();
        return false;
    }
    return true;
}
bool Library::open(QString *error) {
    for (const auto &d : QStringList{"Music", "Artwork", "Lyrics", "Profile"})
        if (!QDir().mkpath(absolute(d))) {
            if (error)
                *error = "无法创建音乐资料目录：" + m_root;
            m_error = "无法创建音乐资料目录：" + m_root;
            return false;
        }
    m_db = QSqlDatabase::addDatabase("QSQLITE", m_connection);
    m_db.setDatabaseName(absolute("relaxer.sqlite"));
    if (!m_db.open()) {
        m_error = m_db.lastError().text();
        if (error)
            *error = m_error;
        return false;
    }
    QStringList sql = {"PRAGMA foreign_keys=ON",
                       "PRAGMA journal_mode=WAL",
                       "PRAGMA busy_timeout=5000",
                       "CREATE TABLE IF NOT EXISTS tracks(id INTEGER PRIMARY KEY,hash TEXT NOT NULL "
                       "UNIQUE,file TEXT NOT NULL,title TEXT,artist TEXT,album TEXT,cover TEXT,lyrics "
                       "TEXT,duration INTEGER DEFAULT 0,plays INTEGER DEFAULT 0,heard INTEGER DEFAULT "
                       "0,favorite INTEGER DEFAULT 0,added TEXT DEFAULT CURRENT_TIMESTAMP)",
                       "CREATE TABLE IF NOT EXISTS playlists(id INTEGER PRIMARY KEY,name TEXT NOT NULL,cover "
                       "TEXT DEFAULT '')",
                       "CREATE TABLE IF NOT EXISTS playlist_tracks(playlist INTEGER REFERENCES playlists(id) "
                       "ON DELETE CASCADE,track INTEGER REFERENCES tracks(id) ON DELETE CASCADE,position "
                       "INTEGER NOT NULL,PRIMARY KEY(playlist,track))",
                       "CREATE TABLE IF NOT EXISTS settings(key TEXT PRIMARY KEY,value TEXT NOT NULL)",
                       "INSERT OR IGNORE INTO settings(key,value) VALUES('theme','[2]')",
                       "CREATE TABLE IF NOT EXISTS lyrics_lookup(track INTEGER PRIMARY KEY REFERENCES tracks(id) ON DELETE CASCADE,payload TEXT NOT NULL,fetched TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,no_result INTEGER DEFAULT 0)",
                       "CREATE TABLE IF NOT EXISTS lyrics_playback(track INTEGER PRIMARY KEY REFERENCES tracks(id) ON DELETE CASCADE,offset_ms INTEGER NOT NULL DEFAULT 0,instrumental INTEGER NOT NULL DEFAULT 0)",
                       "CREATE TABLE IF NOT EXISTS sessions(id INTEGER PRIMARY KEY,track INTEGER REFERENCES "
                       "tracks(id) ON DELETE CASCADE,heard INTEGER DEFAULT 0,duration INTEGER DEFAULT "
                       "0,sought INTEGER DEFAULT 0,counted INTEGER DEFAULT 0,finished INTEGER DEFAULT "
                       "0,started TEXT DEFAULT CURRENT_TIMESTAMP,updated TEXT DEFAULT CURRENT_TIMESTAMP)",
                       "CREATE INDEX IF NOT EXISTS session_track ON sessions(track)",
                       "CREATE TABLE IF NOT EXISTS playback_history(id INTEGER PRIMARY KEY,payload TEXT NOT NULL,ended TEXT NOT NULL)",
                       "CREATE INDEX IF NOT EXISTS playback_history_ended ON playback_history(ended DESC,id DESC)"};
    for (const auto &s : sql)
        if (!exec(s)) {
            if (error)
                *error = m_error;
            return false;
        }
    QSqlQuery columns(m_db);
    columns.exec("PRAGMA table_info(tracks)");
    bool hasOrigin = false;
    while (columns.next())
        hasOrigin |= columns.value(1).toString() == "cover_origin";
    columns.finish();
    if ((!hasOrigin && !exec("ALTER TABLE tracks ADD COLUMN cover_origin TEXT NOT NULL DEFAULT ''")) ||
        !exec("UPDATE tracks SET cover_origin='manual' WHERE cover_origin='' AND "
              "COALESCE(cover,'')<>'' AND cover<>'Artwork/'||hash||'.png'") ||
        !exec("UPDATE tracks SET cover_origin='none' WHERE cover_origin='' AND COALESCE(cover,'')=''")) {
        if (error)
            *error = m_error;
        return false;
    }
    columns.exec("PRAGMA table_info(playlists)");
    QSet<QString> playlistColumns;
    while (columns.next()) playlistColumns.insert(columns.value(1).toString());
    columns.finish();
    if (!m_db.transaction()) {
        m_error = m_db.lastError().text();
        if (error) *error = m_error;
        return false;
    }
    if ((!playlistColumns.contains("tags") &&
         !exec("ALTER TABLE playlists ADD COLUMN tags TEXT NOT NULL DEFAULT '[]'")) ||
        (!playlistColumns.contains("description") &&
         !exec("ALTER TABLE playlists ADD COLUMN description TEXT NOT NULL DEFAULT ''")) ||
        (!playlistColumns.contains("provider")&&!exec("ALTER TABLE playlists ADD COLUMN provider TEXT NOT NULL DEFAULT ''")) ||
        (!playlistColumns.contains("remote_id")&&!exec("ALTER TABLE playlists ADD COLUMN remote_id TEXT NOT NULL DEFAULT ''")) ||
        (!playlistColumns.contains("remote_count")&&!exec("ALTER TABLE playlists ADD COLUMN remote_count INTEGER NOT NULL DEFAULT 0")) ||
        !exec("CREATE UNIQUE INDEX IF NOT EXISTS cloud_playlist_source ON playlists(provider,remote_id) WHERE provider<>''") ||
        !exec("CREATE TABLE IF NOT EXISTS online_tracks(id INTEGER PRIMARY KEY,provider_key TEXT UNIQUE NOT NULL,title TEXT,artist TEXT,album TEXT,duration INTEGER DEFAULT 0,plays INTEGER DEFAULT 0,heard INTEGER DEFAULT 0,replay TEXT NOT NULL DEFAULT '')") ||
        !exec("CREATE TABLE IF NOT EXISTS playlist_online_entries("
              "playlist INTEGER NOT NULL REFERENCES playlists(id) ON DELETE CASCADE,"
              "track INTEGER NOT NULL,provider_key TEXT NOT NULL,position INTEGER NOT NULL,"
              "title TEXT,artist TEXT,album TEXT,cover TEXT,duration INTEGER NOT NULL,"
              "subscription INTEGER NOT NULL,metadata TEXT NOT NULL,"
              "PRIMARY KEY(playlist,track),UNIQUE(playlist,provider_key))") ||
        !exec("CREATE TABLE IF NOT EXISTS online_favorites("
              "provider_key TEXT NOT NULL PRIMARY KEY,track INTEGER NOT NULL UNIQUE,"
              "title TEXT,artist TEXT,album TEXT,cover TEXT,duration INTEGER NOT NULL,"
              "subscription INTEGER NOT NULL,metadata TEXT NOT NULL,added TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)") ||
        !exec("CREATE TABLE IF NOT EXISTS favorite_download_links("
              "provider_key TEXT NOT NULL PRIMARY KEY,track INTEGER NOT NULL REFERENCES tracks(id) ON DELETE CASCADE)") ||
        !exec("CREATE TABLE IF NOT EXISTS online_sessions(id INTEGER PRIMARY KEY,track INTEGER REFERENCES online_tracks(id) ON DELETE CASCADE,heard INTEGER DEFAULT 0,duration INTEGER DEFAULT 0,sought INTEGER DEFAULT 0,counted INTEGER DEFAULT 0,finished INTEGER DEFAULT 0,updated TEXT DEFAULT CURRENT_TIMESTAMP)")) {
        m_db.rollback();
        if (error) *error = m_error;
        return false;
    }
    bool hasReplay = false;
    if (columns.exec("PRAGMA table_info(online_tracks)"))
        while (columns.next()) hasReplay |= columns.value(1).toString() == "replay";
    columns.finish();
    if ((!hasReplay && !exec("ALTER TABLE online_tracks ADD COLUMN replay TEXT NOT NULL DEFAULT ''")) || !m_db.commit()) {
        if (m_error.isEmpty()) m_error = m_db.lastError().text();
        m_db.rollback();
        if (error) *error = m_error;
        return false;
    }
    return true;
}
Track Library::fromQuery(const QSqlQuery &q) const {
    Track t;
    t.id = q.value(0).toLongLong();
    t.hash = q.value(1).toString();
    t.file = q.value(2).toString();
    t.title = q.value(3).toString();
    t.artist = q.value(4).toString();
    t.album = q.value(5).toString();
    t.cover = q.value(6).toString();
    t.lyrics = q.value(7).toString();
    t.duration = q.value(8).toLongLong();
    t.plays = q.value(9).toLongLong();
    t.heard = q.value(10).toLongLong();
    t.favorite = q.value(11).toBool();
    t.coverOrigin = q.value(12).toString();
    t.importedAt = q.value(13).toString();
    return t;
}
qint64 Library::trackCount() const {
    // Count in the existing owning connection; never materialize Track rows.
    if (QThread::currentThread() != thread()) {
        m_error = "曲库计数必须在资料库所属线程执行";
        return 0;
    }
    QSqlQuery query(m_db);
    if (query.exec("SELECT COUNT(*) FROM tracks") && query.next()) { emit querySucceeded("trackCount"); return query.value(0).toLongLong(); }
    m_error = query.lastError().text();emit queryFailed("trackCount",m_error);
    return 0;
}
QVector<Track> Library::tracks(qint64 list, const QString &f) const {
    QString sql = "SELECT "
                  "t.id,t.hash,t.file,t.title,t.artist,t.album,t.cover,t.lyrics,t.duration,t.plays,t.heard,t."
                  "favorite,t.cover_origin,t.added FROM tracks t ";
    if (list > 0)
        sql += "JOIN playlist_tracks p ON p.track=t.id AND p.playlist=? ";
    sql += "WHERE 1=1 ";
    if (list == -1)
        sql += "AND t.favorite=1 ";
    if (!f.isEmpty())
        sql +=
            "AND (t.title LIKE ? ESCAPE '\\' OR t.artist LIKE ? ESCAPE '\\' OR t.album LIKE ? ESCAPE '\\') ";
    sql += list > 0 ? "ORDER BY p.position,t.id" : "ORDER BY t.added DESC,t.id DESC";
    QSqlQuery q(m_db);
    if (!q.prepare(sql)) { m_error=q.lastError().text();emit queryFailed("tracks",m_error);return {}; }
    if (list > 0)
        q.addBindValue(list);
    if (!f.isEmpty()) {
        QString escaped = f;
        escaped.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        for (int i = 0; i < 3; ++i)
            q.addBindValue("%" + escaped + "%");
    }
    QVector<Track> r;
    if (q.exec()) {
        while (q.next()) r.push_back(fromQuery(q));
        emit querySucceeded("tracks");
    }
    else { m_error = q.lastError().text(); emit queryFailed("tracks",m_error); }
    return r;
}
QVector<Track> Library::playlistEntries(qint64 playlist) const {
    const bool favorites=playlist==-1;
    QSqlQuery query(m_db);
    const QString localColumns=
        "SELECT t.id AS id,t.hash,t.file,t.title,t.artist,t.album,t.cover,t.lyrics,t.duration,t.plays,t.heard,"
        "t.favorite,t.cover_origin,t.added AS added,";
    const QString onlineColumns=
        "SELECT e.track,e.provider_key,'',e.title,e.artist,e.album,e.cover,'',e.duration,"
        "COALESCE(s.plays,0),COALESCE(s.heard,0),";
    if(favorites){
        query.prepare(localColumns+"0,NULL,NULL FROM tracks t WHERE t.favorite=1 UNION ALL "+
            onlineColumns+"1,'',e.added,0,e.subscription,e.metadata "
            "FROM online_favorites e LEFT JOIN online_tracks s ON s.provider_key=e.provider_key "
            "ORDER BY added DESC,id DESC");
    }else{
        query.prepare(localColumns+"p.position AS position,NULL,NULL "
            "FROM playlist_tracks p JOIN tracks t ON t.id=p.track WHERE p.playlist=? UNION ALL "+
            onlineColumns+"0,'','',e.position,e.subscription,e.metadata "
            "FROM playlist_online_entries e LEFT JOIN online_tracks s ON s.provider_key=e.provider_key "
            "WHERE e.playlist=? ORDER BY position,id");
        query.addBindValue(playlist);
        query.addBindValue(playlist);
    }
    if(!query.exec()){
        m_error=query.lastError().text();
        emit queryFailed("playlistEntries",m_error);
        return {};
    }
    QVector<Track> result;
    while(query.next()){
        auto track=fromQuery(query);
        track.requiresSubscription=query.value(15).toBool();
        track.onlineMetadata=QJsonDocument::fromJson(query.value(16).toByteArray()).object();
        if(track.hash.startsWith("kugou:")&&!track.onlineMetadata.contains("kugouHashes"))
            splitKugouFileName(track.title,track.artist,true);
        result.append(std::move(track));
    }
    emit querySucceeded("playlistEntries");
    return result;
}
bool Library::containsPlaylistEntry(qint64 playlist,qint64 track) const {
    QSqlQuery query(m_db);
    if(playlist==-1){
        query.prepare("SELECT 1 FROM tracks WHERE id=? AND favorite=1 "
                      "UNION ALL SELECT 1 FROM online_favorites WHERE track=?");
        query.addBindValue(track);
        query.addBindValue(track);
    }else{
        query.prepare("SELECT 1 FROM playlist_tracks WHERE playlist=? AND track=? "
                      "UNION ALL SELECT 1 FROM playlist_online_entries WHERE playlist=? AND track=?");
        for(int i=0;i<2;++i){query.addBindValue(playlist);query.addBindValue(track);}
    }
    return query.exec()&&query.next();
}
QVector<Track> Library::searchEqualizerSongs(const QString &text,int limit,QString *error)const{
    if(error)error->clear();
    const auto terms=text.left(120).simplified().split(' ',Qt::SkipEmptyParts);if(terms.isEmpty())return {};
    QString sql="SELECT id,hash,title,artist,album FROM tracks WHERE 1=1";
    for(const auto &term:terms){Q_UNUSED(term);sql+=" AND (title LIKE ? ESCAPE '!' OR artist LIKE ? ESCAPE '!' OR album LIKE ? ESCAPE '!')";}
    sql+=" ORDER BY title COLLATE NOCASE,id LIMIT ?";QSqlQuery query(m_db);
    if(!query.prepare(sql)){m_error=query.lastError().text();if(error)*error=m_error;emit queryFailed("equalizer-song-search",m_error);return {};}
    for(auto term:terms){term.replace("!","!!").replace("%","!%").replace("_","!_");for(int i=0;i<3;++i)query.addBindValue("%"+term+"%");}
    query.addBindValue(qBound(1,limit,101));QVector<Track> rows;
    if(!query.exec()){m_error=query.lastError().text();if(error)*error=m_error;emit queryFailed("equalizer-song-search",m_error);return {};}
    while(query.next()){Track t;t.id=query.value(0).toLongLong();t.hash=query.value(1).toString();t.title=query.value(2).toString();t.artist=query.value(3).toString();t.album=query.value(4).toString();rows.append(std::move(t));}
    emit querySucceeded("equalizer-song-search");return rows;
}
QVector<Track> Library::matchingTracks()const{
    QVector<Track> rows;QSqlQuery query(m_db);
    if(!query.exec("SELECT id,title,artist,duration,file,hash FROM tracks ORDER BY added DESC,id DESC"))return rows;
    while(query.next()){Track track;track.id=query.value(0).toLongLong();track.title=query.value(1).toString();track.artist=query.value(2).toString();track.duration=query.value(3).toLongLong();track.file=query.value(4).toString();track.hash=query.value(5).toString();rows.append(std::move(track));}
    return rows;
}
Track Library::track(qint64 id) const {
    QSqlQuery q(m_db);
    q.prepare(
        "SELECT id,hash,file,title,artist,album,cover,lyrics,duration,plays,heard,favorite,cover_origin,added FROM "
        "tracks "
        "WHERE id=?");
    q.addBindValue(id);
    if (!q.exec()) { m_error=q.lastError().text();emit queryFailed("track",m_error);return {}; }
    emit querySucceeded("track");
    if (q.next())
        return fromQuery(q);
    return {};
}
QHash<qint64,LyricsFilterState> Library::lyricsFilterStates(const QVector<qint64> &ids) const {
    QHash<qint64,LyricsFilterState> result;
    if(QThread::currentThread()!=thread()){
        m_error=QStringLiteral("歌词筛选必须在资料库所属线程执行");return result;
    }
    QSet<qint64> seen;QVector<qint64> unique;
    for(const auto id:ids)if(id>0&&!seen.contains(id)){seen.insert(id);unique.append(id);}
    constexpr int batchSize=256;
    for(qsizetype start=0;start<unique.size();start+=batchSize){
        const int count=int(qMin<qsizetype>(batchSize,unique.size()-start));QStringList binds;
        for(int i=0;i<count;++i)binds<<"?";
        QSqlQuery q(m_db);
        q.prepare("SELECT t.id,t.hash,t.file,t.title,t.artist,t.album,t.cover,t.lyrics,t.duration,t.plays,t.heard,"
                  "t.favorite,t.cover_origin,t.added,lp.instrumental,s.value FROM tracks t "
                  "LEFT JOIN lyrics_playback lp ON lp.track=t.id "
                  "LEFT JOIN settings s ON s.key='lyrics.translationJudgment.v1.'||t.id "
                  "WHERE t.id IN ("+binds.join(',')+")");
        for(int i=0;i<count;++i)q.addBindValue(unique[start+i]);
        if(!q.exec()){m_error=q.lastError().text();emit queryFailed("lyricsFilterStates",m_error);return {};}
        while(q.next()){
            LyricsFilterState state;state.track=fromQuery(q);state.instrumental=q.value(14).toBool();
            const auto doc=QJsonDocument::fromJson(q.value(15).toByteArray());
            const auto record=doc.isArray()&&!doc.array().isEmpty()?doc.array().first().toObject():QJsonObject{};
            if(record["trackHash"].toString()==state.track.hash){
                if(record["state"].toString()=="needs")state.judgment=TranslationJudgment::NeedsTranslation;
                else if(record["state"].toString()=="not-needed")state.judgment=TranslationJudgment::NoTranslationNeeded;
            }
            result.insert(state.track.id,state);
        }
    }
    emit querySucceeded("lyricsFilterStates");
    return result;
}
QHash<qint64, Track> Library::tracksByIds(const QVector<qint64> &ids) const {
    QHash<qint64, Track> result;
    if (QThread::currentThread() != thread()) {
        m_error = "曲目查询必须在资料库所属线程执行";
        return result;
    }
    QSet<qint64> seen;
    QVector<qint64> unique;
    unique.reserve(ids.size());
    for (auto id : ids) if (id > 0 && !seen.contains(id)) { seen.insert(id); unique.append(id); }
    // Bounded bind count supports existing SQLite builds and large queues.
    constexpr int batchSize = 256;
    for (qsizetype start = 0; start < unique.size(); start += batchSize) {
        const int count = int(qMin<qsizetype>(batchSize, unique.size() - start));
        QStringList placeholders;
        for (int i = 0; i < count; ++i) placeholders.append("?");
        QSqlQuery query(m_db);
        query.prepare("SELECT id,hash,file,title,artist,album,cover,lyrics,duration,plays,heard,favorite,cover_origin,added FROM tracks WHERE id IN (" + placeholders.join(',') + ')');
        for (int i = 0; i < count; ++i) query.addBindValue(unique[start + i]);
        if (!query.exec()) { m_error = query.lastError().text(); emit queryFailed("tracksByIds",m_error); return {}; }
        while (query.next()) { auto row = fromQuery(query); result.insert(row.id, std::move(row)); }
    }
    emit querySucceeded("tracksByIds");
    return result;
}
QVector<Track> Library::recent() const {
    QSqlQuery q(m_db);
    if (!q.exec("SELECT "
           "t.id,t.hash,t.file,t.title,t.artist,t.album,t.cover,t.lyrics,t.duration,t.plays,t.heard,t."
           "favorite,t.cover_origin,t.added FROM tracks t JOIN (SELECT track,MAX(id) latest FROM sessions GROUP BY "
           "track) s ON "
           "s.track=t.id ORDER BY s.latest DESC LIMIT 200")) { m_error=q.lastError().text();emit queryFailed("recent",m_error);return {}; }
    QVector<Track> r;
    while (q.next())
        r.push_back(fromQuery(q));
    emit querySucceeded("recent");
    return r;
}
QVector<Track> Library::profileTracks(bool recent) const {
    const QString local =
        "SELECT t.id AS id,t.hash,t.file,t.title,t.artist,t.album,t.cover,t.lyrics,t.duration,t.plays,t.heard,"
        "t.favorite,t.cover_origin,t.added,";
    const QString online =
        "SELECT t.id,t.provider_key,'',t.title,t.artist,t.album,'','',t.duration,t.plays,t.heard,0,'','',";
    const QString played = " WHERE t.heard > 0 OR t.plays > 0";
    const auto sql = recent
        ? local + "s.latest AS recentAt,'' AS replay,s.sessionId AS sessionOrder FROM tracks t JOIN "
                  "(SELECT track,MAX(updated) AS latest,MAX(id) AS sessionId FROM sessions WHERE heard>0 GROUP BY track) s ON s.track=t.id "
          "UNION ALL " + online + "s.latest,t.replay,s.sessionId FROM online_tracks t JOIN "
                  "(SELECT track,MAX(updated) AS latest,MAX(id) AS sessionId FROM online_sessions WHERE heard>0 GROUP BY track) s ON s.track=t.id"
          + played + " ORDER BY recentAt DESC,sessionOrder DESC,id DESC"
        : local + "'' AS recentAt,'' AS replay FROM tracks t UNION ALL " +
          online + "'',t.replay FROM online_tracks t" + played + " ORDER BY plays DESC,added DESC,id DESC";
    QSqlQuery query(m_db);
    if (!query.exec(sql)) {
        m_error = query.lastError().text();
        emit queryFailed("profileTracks", m_error);
        return {};
    }

    const auto applyReplay = [](Track &track, const QJsonObject &replay) {
        track.id = replay.value("trackId").toString().toLongLong();
        if (track.id <= 0) { track.id = 0; return; }
        track.cover = replay.value("cover").toString();
        track.onlineMetadata = replay.value("metadata").toObject();
        track.requiresSubscription = replay.value("subscription").toBool();
        if (track.hash.startsWith("qqmusic:") && !track.onlineMetadata.contains("mid"))
            track.onlineMetadata["mid"] = track.hash.mid(8);
        if (track.hash.startsWith("kugou:") && !track.onlineMetadata.contains("kugouHashes"))
            splitKugouFileName(track.title, track.artist, true);
    };
    QVector<Track> result;
    QHash<QString, qsizetype> legacy;
    int playable = 0;
    while (query.next()) {
        auto track = fromQuery(query);
        if (isOnlineTrack(track)) {
            const auto replay = QJsonDocument::fromJson(query.value(15).toByteArray()).object();
            applyReplay(track, replay);
            if (!track.id) legacy.insert(track.hash, result.size());
        }
        if (track.id) ++playable;
        result.append(std::move(track));
        if (recent && playable >= 200) break;
    }
    query.finish();
    if (!legacy.isEmpty() && query.exec("SELECT payload FROM playback_history ORDER BY id DESC")) {
        // Older listening statistics predate stored replay identifiers. Recover
        // the most recent playable snapshot per provider key from existing history.
        while (!legacy.isEmpty() && query.next()) {
            const auto replay = QJsonDocument::fromJson(query.value(0).toByteArray()).object();
            const auto index = legacy.find(replay.value("hash").toString());
            if (index == legacy.end()) continue;
            auto &track = result[*index];
            applyReplay(track, replay);
            if (track.id) legacy.erase(index);
        }
    }
    query.finish();
    if (!legacy.isEmpty() && query.exec(
        "SELECT provider_key,track,cover,subscription,metadata FROM online_favorites UNION ALL "
        "SELECT provider_key,track,cover,subscription,metadata FROM playlist_online_entries")) {
        while (!legacy.isEmpty() && query.next()) {
            const auto index = legacy.find(query.value(0).toString());
            if (index == legacy.end()) continue;
            auto &track = result[*index];
            applyReplay(track, {{"trackId", query.value(1).toString()}, {"cover", query.value(2).toString()},
                                {"subscription", query.value(3).toBool()},
                                {"metadata", QJsonDocument::fromJson(query.value(4).toByteArray()).object()}});
            if (track.id) legacy.erase(index);
        }
    }
    result.removeIf([](const Track &track) { return !track.id; });
    if (recent && result.size() > 200) result.resize(200);
    emit querySucceeded("profileTracks");
    return result;
}
qint64 Library::insert(const Track &t) {return insertImportedTrack(t,nullptr);}
qint64 Library::insertImportedTrack(const Track &t,bool *added) {
    m_error.clear();if(added)*added=false;
    QSqlQuery q(m_db);
    q.prepare("SELECT id FROM tracks WHERE hash=?");
    q.addBindValue(t.hash);
    if (q.exec() && q.next()) {
        const auto id = q.value(0).toLongLong();
        const auto existing = track(id);
        // Re-import can correct automatic artwork while retaining all user edits and statistics.
        if (!t.coverOrigin.isEmpty() && existing.coverOrigin != "manual" &&
            !(t.coverOrigin == "none" &&
              (existing.coverOrigin == "embedded" || existing.coverOrigin == "sidecar" || existing.coverOrigin == "video-frame")) &&
            (existing.cover != t.cover || existing.coverOrigin != t.coverOrigin)) {
            if (!exec("UPDATE tracks SET cover=?,cover_origin=? WHERE id=?", {t.cover, t.coverOrigin, id}))
                return 0;
            notifyChanged();
        }
        if (existing.file != t.file && QFileInfo(t.file).suffix().compare("flac", Qt::CaseInsensitive) == 0 &&
            needsTranscodedPlayback(QFileInfo(existing.file).suffix()) &&
            QFileInfo::exists(absolute(t.file)) && QFileInfo(absolute(t.file)).size() > 0) {
            const auto previous = existing.file;
            if (!exec("UPDATE tracks SET file=? WHERE id=?", {t.file, id}))
                return 0;
            if (previous.startsWith("Music/") && previous != t.file)
                QFile::remove(absolute(previous));
            notifyChanged();
        }
        return id;
    }
    if (!exec("INSERT INTO tracks(hash,file,title,artist,album,cover,lyrics,duration,cover_origin) "
              "VALUES(?,?,?,?,?,?,?,?,?)",
              {t.hash, t.file, t.title, t.artist, t.album, t.cover, t.lyrics, t.duration,
               t.coverOrigin.isEmpty() ? (t.cover.isEmpty() ? QString("none") : QStringLiteral(""))
                                       : t.coverOrigin}))
        return 0;
    QSqlQuery last(m_db);
    last.exec("SELECT last_insert_rowid()");
    last.next();
    auto id = last.value(0).toLongLong();
    if(added)*added=true;
    notifyChanged();
    return id;
}
QVector<Playlist> Library::playlists() const {
    QSqlQuery q(m_db);
    if (!q.exec("SELECT p.id,p.name,p.cover,CASE WHEN p.provider<>'' THEN p.remote_count ELSE COUNT(pt.track)+"
           "(SELECT COUNT(*) FROM playlist_online_entries e WHERE e.playlist=p.id) END,"
           "COALESCE(SUM(t.plays),0)+COALESCE((SELECT SUM(s.plays) FROM playlist_online_entries e "
           "JOIN online_tracks s ON s.provider_key=e.provider_key WHERE e.playlist=p.id),0),"
           "p.tags,p.description,p.provider,p.remote_id "
           "FROM playlists p LEFT JOIN playlist_tracks pt ON pt.playlist=p.id "
           "LEFT JOIN tracks t ON t.id=pt.track GROUP BY p.id ORDER BY p.id")) { m_error=q.lastError().text();emit queryFailed("playlists",m_error);return {}; }
    QVector<Playlist> r;
    while (q.next()) {
        Playlist p;
        p.id=q.value(0).toLongLong();p.name=q.value(1).toString();p.cover=q.value(2).toString();
        p.count=q.value(3).toInt();p.plays=q.value(4).toLongLong();p.description=q.value(6).toString();
        p.provider=q.value(7).toString();p.remoteId=q.value(8).toString();
        const auto saved=QJsonDocument::fromJson(q.value(5).toByteArray()).array();
        for (const auto &tag : playlistTagOptions())
            if (saved.contains(tag)) p.tags << tag;
        r.push_back(p);
    }
    emit querySucceeded("playlists");
    return r;
}
bool Library::playlistExists(qint64 id) const {
    QSqlQuery q(m_db);q.prepare("SELECT 1 FROM playlists WHERE id=?");q.addBindValue(id);
    if (q.exec() && q.next()) return true;
    m_error="歌单不存在";
    return false;
}
bool Library::writablePlaylist(qint64 id) const {
    QSqlQuery query(m_db);query.prepare("SELECT provider FROM playlists WHERE id=?");query.addBindValue(id);if(!query.exec()||!query.next()){m_error="歌单不存在";return false;}if(!query.value(0).toString().isEmpty()){m_error="云端歌单保留平台名称、封面及歌曲顺序";return false;}return true;
}
qint64 Library::pinCloudPlaylist(const QString &provider,const QString &remoteId,const QString &name,const QString &cover,int count){
    if((provider!="netease"&&provider!="qq"&&provider!="kugou"&&provider!="qishui"&&provider!="bilibili")||remoteId.trimmed().isEmpty()||name.trimmed().isEmpty())return 0;
    QSqlQuery query(m_db);query.prepare("SELECT id FROM playlists WHERE provider=? AND remote_id=?");query.addBindValue(provider);query.addBindValue(remoteId);
    if(!query.exec())return 0;qint64 id=0;if(query.next())id=query.value(0).toLongLong();query.finish();
    if(id){if(!exec("UPDATE playlists SET name=?,cover=?,remote_count=? WHERE id=?",{name,cover,qMax(0,count),id}))return 0;}
    else{if(!exec("INSERT INTO playlists(name,cover,provider,remote_id,remote_count) VALUES(?,?,?,?,?)",{name,cover,provider,remoteId,qMax(0,count)}))return 0;QSqlQuery inserted(m_db);inserted.exec("SELECT last_insert_rowid()");inserted.next();id=inserted.value(0).toLongLong();}
    notifyChanged();return id;
}
bool Library::playlistTags(qint64 id, const QStringList &tags) {
    const auto options=playlistTagOptions();
    if (tags.isEmpty()) { m_error="请至少选择一个标签";return false; }
    for (const auto &tag : tags)
        if (!options.contains(tag)) { m_error="标签不在可选范围内";return false; }
    if (!playlistExists(id)) return false;
    QJsonArray saved;
    for (const auto &tag : options) if (tags.contains(tag)) saved.append(tag);
    if (!exec("UPDATE playlists SET tags=? WHERE id=?",
              {QString::fromUtf8(QJsonDocument(saved).toJson(QJsonDocument::Compact)),id})) return false;
    notifyChanged();return true;
}
bool Library::playlistDescription(qint64 id, const QString &description) {
    if (characterCount(description)>1000) { m_error="简介不能超过 1000 字";return false; }
    const QString stored=description.isNull()?QStringLiteral(""):description;
    if (!playlistExists(id) || !exec("UPDATE playlists SET description=? WHERE id=?",{stored,id}))
        return false;
    notifyChanged();return true;
}
qint64 Library::createPlaylist(const QString &name,const QVector<Track> &entries) {
    const auto title=name.trimmed();
    if(title.isEmpty()||characterCount(title)>120){m_error="请输入 1 至 120 字的歌单名称";return 0;}
    if(!m_db.transaction()){m_error=m_db.lastError().text();return 0;}
    QSqlQuery q(m_db);
    q.prepare("INSERT INTO playlists(name) VALUES(?)");
    q.addBindValue(title);
    if(!q.exec()){m_error=q.lastError().text();finishPlaylistEdit(false);return 0;}
    const auto id=q.lastInsertId().toLongLong();
    return finishPlaylistEdit(id>0&&(entries.isEmpty()||appendPlaylistEntries(id,entries)))?id:0;
}
bool Library::renamePlaylist(qint64 id, const QString &n) {
    if(!writablePlaylist(id))return false;
    if (n.trimmed().isEmpty())
        return false;
    bool ok = exec("UPDATE playlists SET name=? WHERE id=?", {n.trimmed(), id});
    if (ok)
        notifyChanged();
    return ok;
}
bool Library::deletePlaylist(qint64 id) {
    bool ok = exec("DELETE FROM playlists WHERE id=?", {id});
    if (ok)
        notifyChanged();
    return ok;
}
bool Library::copyImage(const QString &source, const QString &relative) {
    QImageReader r(source);
    r.setAutoTransform(true);
    auto sz = r.size();
    if (sz.width() > 20000 || sz.height() > 20000 || qint64(sz.width()) * sz.height() > 120000000) {
        m_error = "图片尺寸过大";
        return false;
    }
    if (sz.width() > 1600 || sz.height() > 1600)
        r.setScaledSize(sz.scaled(1600, 1600, Qt::KeepAspectRatio));
    QImage img = r.read();
    if (img.isNull()) {
        m_error = "无法读取图片";
        return false;
    }
    QSaveFile f(absolute(relative));
    if (!f.open(QIODevice::WriteOnly) || !img.save(&f, "PNG") || !f.commit()) {
        m_error = "无法保存图片";
        return false;
    }
    return true;
}
bool Library::playlistCover(qint64 id, const QString &path) {
    if(!writablePlaylist(id))return false;
    auto r = QString("Artwork/playlist-%1.png").arg(id);
    if (!copyImage(path, r))
        return false;
    bool ok = exec("UPDATE playlists SET cover=? WHERE id=?", {r, id});
    if (ok)
        notifyChanged();
    return ok;
}
bool Library::addToPlaylist(qint64 p, const QVector<qint64> &ids) {
    QVector<Track> entries;
    entries.reserve(ids.size());
    for(auto id:ids){Track track;track.id=id;entries.append(track);}
    return addPlaylistEntries(p,entries);
}
bool Library::finishPlaylistEdit(bool success) {
    if(success&&m_db.commit()){notifyChanged();return true;}
    if(success)m_error=m_db.lastError().text();
    m_db.rollback();
    return false;
}
bool Library::fillOnlineVideoTags(const QString &key,const QString &artist,const QString &album){
    if(artist.isEmpty()&&album.isEmpty())return true;
    if(!m_db.transaction()){m_error=m_db.lastError().text();return false;}
    bool changed=false;
    for(const auto &table:{"playlist_online_entries","online_favorites","online_tracks"}){
        QSqlQuery query(m_db);
        query.prepare(QString("UPDATE %1 SET artist=CASE WHEN COALESCE(artist,'')='' AND ?<>'' THEN ? ELSE artist END, "
            "album=CASE WHEN COALESCE(album,'')='' AND ?<>'' THEN ? ELSE album END WHERE provider_key=? "
            "AND ((COALESCE(artist,'')='' AND ?<>'') OR (COALESCE(album,'')='' AND ?<>''))").arg(table));
        for(const auto &value:{artist,artist,album,album,key,artist,album})query.addBindValue(value);
        if(!query.exec()){m_error=query.lastError().text();m_db.rollback();return false;}
        changed|=query.numRowsAffected()>0;
    }
    if(!m_db.commit()){m_error=m_db.lastError().text();m_db.rollback();return false;}
    if(changed)notifyChanged();
    return true;
}
bool Library::addPlaylistEntries(qint64 p,const QVector<Track> &entries) {
    if(!writablePlaylist(p))return false;
    if(!m_db.transaction()){m_error=m_db.lastError().text();return false;}
    return finishPlaylistEdit(appendPlaylistEntries(p,entries));
}
bool Library::appendPlaylistEntries(qint64 p,const QVector<Track> &entries) {
    QSqlQuery max(m_db);
    max.prepare("SELECT COALESCE(MAX(position),-1)+1 FROM ("
                "SELECT MAX(position) AS position FROM playlist_tracks WHERE playlist=? UNION ALL "
                "SELECT MAX(position) FROM playlist_online_entries WHERE playlist=?)");
    max.addBindValue(p);
    max.addBindValue(p);
    if(!max.exec()||!max.next()){m_error=max.lastError().text();return false;}
    auto position=max.value(0).toLongLong();
    max.finish();
    for(const auto &track:entries){
        if(!isOnlineTrack(track)){
            if(!exec("INSERT OR IGNORE INTO playlist_tracks(playlist,track,position) VALUES(?,?,?)",
                     {p,track.id,position++}))return false;
            continue;
        }
        const QVariantList values=QVariantList{p,track.id,track.hash,position++}+onlineEntryValues(track);
        if(!exec("INSERT INTO playlist_online_entries(playlist,track,provider_key,position,title,artist,album,cover,duration,subscription,metadata) "
                 "VALUES(?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT(playlist,provider_key) DO UPDATE SET "
                 "title=excluded.title,artist=excluded.artist,album=excluded.album,"
                 "cover=COALESCE(NULLIF(excluded.cover,''),cover),duration=excluded.duration,"
                 "subscription=excluded.subscription,metadata=excluded.metadata",
                 values))
            return false;
    }
    return true;
}
bool Library::removeFromPlaylist(qint64 p, const QVector<qint64> &ids) {
    if(!writablePlaylist(p))return false;
    if (!m_db.transaction())
        return false;
    for(auto id:ids)
        if(!exec("DELETE FROM playlist_tracks WHERE playlist=? AND track=?",{p,id})||
           !exec("DELETE FROM playlist_online_entries WHERE playlist=? AND track=?",{p,id}))
            return finishPlaylistEdit(false);
    return finishPlaylistEdit(true);
}
bool Library::reorder(qint64 p,const QVector<qint64> &ids,bool includeOnline) {
    if(!writablePlaylist(p))return false;
    if(!m_db.transaction()){m_error=m_db.lastError().text();return false;}
    QSqlQuery query(m_db);
    QString sql="SELECT track,position,0 AS remote FROM playlist_tracks WHERE playlist=?";
    if(includeOnline)sql+=" UNION ALL SELECT track,position,1 FROM playlist_online_entries WHERE playlist=?";
    query.prepare(sql+" ORDER BY position,track");
    query.addBindValue(p);
    if(includeOnline)query.addBindValue(p);
    if(!query.exec()){m_error=query.lastError().text();return finishPlaylistEdit(false);}
    QSet<qint64> expected,remote;
    QVector<qint64> positions;
    while(query.next()){
        const auto id=query.value(0).toLongLong();
        expected.insert(id);positions.append(query.value(1).toLongLong());
        if(query.value(2).toBool())remote.insert(id);
    }
    query.finish();
    if(positions.size()!=ids.size()||expected!=QSet<qint64>(ids.begin(),ids.end())){
        m_error="歌单内容已改变，请刷新后重试";
        return finishPlaylistEdit(false);
    }
    for(qsizetype i=0;i<ids.size();++i){
        const auto statement=remote.contains(ids[i])?
            "UPDATE playlist_online_entries SET position=? WHERE playlist=? AND track=?":
            "UPDATE playlist_tracks SET position=? WHERE playlist=? AND track=?";
        // The compatibility UI reorders its local projection in the same slots.
        if(!exec(statement,{includeOnline?qint64(i):positions[i],p,ids[i]}))return finishPlaylistEdit(false);
    }
    return finishPlaylistEdit(true);
}
bool Library::favorite(qint64 id, bool v) {
    bool ok = exec("UPDATE tracks SET favorite=? WHERE id=?", {v, id});
    if(ok){
        emit onlineFavoritesChanged();
        notifyChanged();
    }
    return ok;
}
bool Library::onlineFavorite(const QString &key) const {
    QSqlQuery query(m_db);
    query.prepare("SELECT 1 FROM online_favorites WHERE provider_key=? UNION ALL "
                  "SELECT 1 FROM favorite_download_links d JOIN tracks t ON t.id=d.track "
                  "WHERE d.provider_key=? AND t.favorite=1");
    query.addBindValue(key);
    query.addBindValue(key);
    return query.exec()&&query.next();
}
QSet<QString> Library::onlineFavoriteKeys(bool includeLocalDownloads) const {
    QSet<QString> keys;
    QSqlQuery query(m_db);
    QString statement="SELECT provider_key FROM online_favorites";
    if(includeLocalDownloads)statement+=" UNION SELECT d.provider_key FROM favorite_download_links d "
                                       "JOIN tracks t ON t.id=d.track WHERE t.favorite=1";
    if(query.exec(statement))
        while(query.next())keys.insert(query.value(0).toString());
    return keys;
}
qint64 Library::downloadedFavoriteTrackId(const QString &key) const {
    QSqlQuery query(m_db);
    query.prepare("SELECT track FROM favorite_download_links WHERE provider_key=?");
    query.addBindValue(key);
    return query.exec()&&query.next()?query.value(0).toLongLong():0;
}
bool Library::linkFavoriteDownload(const QString &key,qint64 localId){
    const auto local=track(localId);
    const QFileInfo file(absolute(local.file));
    if(!local.id||!file.isFile()||file.size()<=0){
        m_error="找不到已导入的本地音频";
        return false;
    }
    if(!m_db.transaction()){m_error=m_db.lastError().text();return false;}
    const bool stored=exec("INSERT INTO favorite_download_links(provider_key,track) VALUES(?,?) "
                           "ON CONFLICT(provider_key) DO UPDATE SET track=excluded.track",{key,localId})&&
        exec("UPDATE tracks SET favorite=1 WHERE id=? AND EXISTS("
             "SELECT 1 FROM online_favorites WHERE provider_key=?)",{localId,key})&&
        exec("DELETE FROM online_favorites WHERE provider_key=?",{key});
    if(!stored){m_db.rollback();return false;}
    if(!m_db.commit()){m_error=m_db.lastError().text();m_db.rollback();return false;}
    emit onlineFavoritesChanged();
    notifyChanged();
    return true;
}
bool Library::setTrackFavorites(const QVector<Track> &entries,bool value){
    if(entries.isEmpty())return false;
    if(!m_db.transaction()){m_error=m_db.lastError().text();return false;}
    bool local=false,online=false;
    for(const auto &entry:entries){
        bool ok;
        if(isOnlineTrack(entry)){
            const auto key=entry.hash.section(':',1);
            if(entry.id<=0||key.trimmed().isEmpty()){
                m_error="缺少平台曲目标识";
                m_db.rollback();
                return false;
            }
            if(const auto localId=downloadedFavoriteTrackId(entry.hash);localId){
                ok=exec("UPDATE tracks SET favorite=? WHERE id=?",{value,localId});
                local=true;
            }else{
                const auto stable=stableAdditionalTrackId(entry.hash);
                ok=value?exec("INSERT INTO online_favorites(provider_key,track,title,artist,album,cover,duration,subscription,metadata) "
                              "VALUES(?,?,?,?,?,?,?,?,?) ON CONFLICT(provider_key) DO NOTHING",
                              QVariantList{entry.hash,stable?stable:entry.id}+onlineEntryValues(entry)):
                         exec("DELETE FROM online_favorites WHERE provider_key=?",{entry.hash});
            }
            online=true;
        }else{
            if(!track(entry.id).id){
                m_error="歌曲不存在";
                m_db.rollback();
                return false;
            }
            ok=exec("UPDATE tracks SET favorite=? WHERE id=?",{value,entry.id});
            local=true;
        }
        if(!ok){m_db.rollback();return false;}
    }
    if(!m_db.commit()){m_error=m_db.lastError().text();m_db.rollback();return false;}
    if(online||local)emit onlineFavoritesChanged();
    if(local)notifyChanged();
    return true;
}
bool Library::remove(const QVector<qint64> &ids) {
    if (!m_db.transaction())
        return false;
    for (auto id : ids)
        if (!exec("DELETE FROM tracks WHERE id=?", {id}) ||
            !exec("DELETE FROM settings WHERE key=?", {QString("lyrics.translationJudgment.v1.%1").arg(id)})) {
            m_db.rollback();
            return false;
        }
    bool ok = m_db.commit();
    if(ok){
        emit onlineFavoritesChanged();
        notifyChanged();
    }
    return ok;
}
bool Library::favorites(const QVector<qint64> &ids,bool value){
    if(!m_db.transaction())return false;
    for(auto id:ids)if(!track(id).id||!exec("UPDATE tracks SET favorite=? WHERE id=?",{value,id})){m_db.rollback();return false;}
    const bool ok=m_db.commit();if(ok){emit onlineFavoritesChanged();notifyChanged();}return ok;
}
bool Library::removeManaged(const QVector<qint64> &ids){
    m_error.clear();if(ids.isEmpty())return true;
    const QSet<qint64> selected(ids.begin(),ids.end());
    const auto directories=musicStorage().customDirectories;
    const auto fileKey=[](QString path){
        path=QDir::cleanPath(QDir::fromNativeSeparators(path));
#ifdef Q_OS_WIN
        path=path.toCaseFolded();
#endif
        return path;
    };
    QHash<QString,QString> files;
    for(auto id:selected){
        const auto t=track(id);
        if(!t.id){m_error="歌曲记录不存在";return false;}
        if(!isManagedMusicFile(m_root,t.file,directories,true)){
            m_error="歌曲文件不在播放器管理的音乐目录中，未删除文件";
            return false;
        }
        const QFileInfo info(absolute(QDir::fromNativeSeparators(t.file)));
        if(info.exists())files.insert(fileKey(info.absoluteFilePath()),info.absoluteFilePath());
    }
    if(!files.isEmpty()){
        QSqlQuery refs(m_db);
        if(!refs.exec("SELECT id,file FROM tracks")){m_error=refs.lastError().text();return false;}
        while(!files.isEmpty()&&refs.next())
            if(!selected.contains(refs.value(0).toLongLong()))files.remove(fileKey(absolute(refs.value(1).toString())));
        if(refs.lastError().isValid()){m_error=refs.lastError().text();return false;}
    }
    if(!m_db.transaction())return false;
    QVector<QPair<QString,QString>> staged;
    auto undo=[&]{for(auto it=staged.rbegin();it!=staged.rend();++it)QFile::rename(it->second,it->first);m_db.rollback();};
    for(const auto &file:files){const QString staging=QFileInfo(file).absolutePath()+"/.relaxer-delete-"+QUuid::createUuid().toString(QUuid::WithoutBraces);
        if(!QFile::rename(file,staging)){m_error="无法删除音乐副本，文件可能正在被其他程序使用";undo();return false;}staged<<qMakePair(file,staging);
    }
    for(auto id:selected)if(!exec("DELETE FROM tracks WHERE id=?",{id})||!exec("DELETE FROM settings WHERE key=?",{QString("lyrics.translationJudgment.v1.%1").arg(id)})){undo();return false;}
    if(!m_db.commit()){m_error=m_db.lastError().text();undo();return false;}
    for(const auto &pair:staged)if(!QFile::remove(pair.second))m_error="歌曲已从资料库删除，但部分副本暂时未能清理";
    emit onlineFavoritesChanged();
    notifyChanged();return true;
}
namespace {
bool snapshotFile(const QString &path,LyricFileSnapshot &snapshot,QString &error,LyricsSaveMetrics &work) {
    snapshot.path=path;
    if(path.isEmpty())return true;
    const QFileInfo info(path);snapshot.exists=info.exists();
    if(!snapshot.exists)return true;
    QFile file(path);
    if(!info.isFile()||!file.open(QIODevice::ReadOnly)){
        error=QStringLiteral("歌词无法读取，请刷新判断后重新选择。");return false;
    }
    ++work.fileReads;
    const auto bytes=file.read(LyricsDocumentReader::MaximumBytes+1);
    if(file.error()!=QFileDevice::NoError||!file.atEnd()||bytes.size()>LyricsDocumentReader::MaximumBytes){
        error=QStringLiteral("歌词无法完整读取，请刷新判断后重新选择。");return false;
    }
    snapshot.digest=QCryptographicHash::hash(bytes,QCryptographicHash::Sha256);++work.digestComputations;return true;
}
}
LyricsSaveSnapshot Library::lyricsSaveSnapshot(qint64 id) const {
    LyricsSaveSnapshot result;const auto current=track(id);result.id=id;result.hash=current.hash;result.lyrics=current.lyrics;result.trackFile=current.file;
    if(!current.id){result.error=QStringLiteral("歌曲已不存在，请刷新判断。");return result;}
    const auto destination=absolute(QString("Lyrics/track-%1.lrc").arg(id));
    result.valid=snapshotFile(absolute(current.lyrics),result.source,result.error,m_lyricsSaveMetrics);
    if(result.valid){
        if(result.source.path==destination)result.target=result.source;
        else result.valid=snapshotFile(destination,result.target,result.error,m_lyricsSaveMetrics);
    }
    return result;
}
bool Library::lyricsSnapshotMatches(const LyricsSaveSnapshot &snapshot,QString *error) const {
    const auto current=lyricsSaveSnapshot(snapshot.id);
    const bool same=snapshot.valid&&current.valid&&snapshot.id==current.id&&snapshot.hash==current.hash&&
        snapshot.lyrics==current.lyrics&&snapshot.trackFile==current.trackFile&&snapshot.source==current.source&&snapshot.target==current.target;
    if(error)*error=same?QString():QStringLiteral("歌词已由外部修改、移除或无法读取，请点击刷新判断后重新选择；本次未保存。");
    return same;
}
bool Library::saveLyrics(qint64 id,const QByteArray &data){return writeLyrics(id,simplifyTraditionalLyrics(data));}
bool Library::saveLyricsPreservingText(qint64 id,const QByteArray &data){return writeLyrics(id,data);}
bool Library::saveLyricsChecked(qint64 id,const QByteArray &data,const LyricsSaveSnapshot &snapshot,bool preserveText){
    if(id!=snapshot.id){m_error=QStringLiteral("歌曲身份已变化，请刷新判断。");return false;}
    return writeLyrics(id,preserveText?data:simplifyTraditionalLyrics(data),&snapshot);
}
bool Library::writeLyrics(qint64 id,const QByteArray &data,const LyricsSaveSnapshot *snapshot){
    m_error.clear();
    if(!track(id).id||data.isEmpty()||data.size()>4*1024*1024||Lyrics::parse(data).lines.isEmpty()){
        m_error=QStringLiteral("歌词内容无效或歌曲已不存在");return false;
    }
    if(snapshot&&!lyricsSnapshotMatches(*snapshot,&m_error))return false;
    const auto relative=QString("Lyrics/track-%1.lrc").arg(id),path=absolute(relative);
    QByteArray previous;const bool hadPrevious=QFileInfo::exists(path);
    if(hadPrevious){
        QFile file(path);
        if(!QFileInfo(path).isFile()||!file.open(QIODevice::ReadOnly)){m_error=QStringLiteral("无法读取待替换的歌词文件");return false;}
        ++m_lyricsSaveMetrics.fileReads;
        previous=file.read(LyricsDocumentReader::MaximumBytes+1);
        if(file.error()!=QFileDevice::NoError||!file.atEnd()||previous.size()>LyricsDocumentReader::MaximumBytes){m_error=QStringLiteral("无法备份待替换的歌词文件");return false;}
    }
    if(!m_db.transaction()){m_error=m_db.lastError().text();return false;}
    auto rollback=[&]{
        if(m_db.rollback())return QString();
        const auto error=m_db.lastError().text();
        // SQLite can already have rolled back a rejected COMMIT itself.
        return error.contains("no transaction is active",Qt::CaseInsensitive)?QString():error;
    };
    QSaveFile out(path);
    if(!out.open(QIODevice::WriteOnly)||out.write(data)!=data.size()){
        const auto rollbackError=rollback();m_error=QStringLiteral("无法保存歌词文件");
        if(!rollbackError.isEmpty())m_error+=QStringLiteral("；数据库回滚失败：")+rollbackError;
        return false;
    }
    // Recheck after writing the temporary file, immediately before the atomic rename.
    if(snapshot&&!lyricsSnapshotMatches(*snapshot,&m_error)){const auto reason=m_error;rollback();m_error=reason;return false;}
    if(!out.commit()){
        const auto rollbackError=rollback();m_error=QStringLiteral("无法保存歌词文件");
        if(!rollbackError.isEmpty())m_error+=QStringLiteral("；数据库回滚失败：")+rollbackError;
        return false;
    }
    const bool updated=exec("UPDATE tracks SET lyrics=? WHERE id=?",{relative,id})&&
        exec("INSERT INTO lyrics_playback(track,instrumental) VALUES(?,?) ON CONFLICT(track) DO UPDATE SET instrumental=excluded.instrumental",{id,Lyrics::parse(data).instrumental?1:0});
    const bool committed=updated&&m_db.commit();
    if(!committed){
        const auto databaseError=updated?m_db.lastError().text():m_error;
        const auto rollbackError=rollback();bool restored=true;
        if(hadPrevious){QSaveFile restore(path);restored=restore.open(QIODevice::WriteOnly)&&restore.write(previous)==previous.size()&&restore.commit();}
        else if(QFileInfo::exists(path))restored=QFile::remove(path);
        m_error=databaseError.isEmpty()?QStringLiteral("无法提交歌词保存"):databaseError;
        if(!restored)m_error+=QStringLiteral("；无法恢复原歌词文件，请检查本地文件");
        if(!rollbackError.isEmpty())m_error+=QStringLiteral("；数据库回滚失败：")+rollbackError;
        return false;
    }
    notifyChanged();return true;
}
bool Library::updateArtwork(qint64 id, const QString &source) {
    auto r = QString("Artwork/track-%1.png").arg(id);
    if (!copyImage(source, r))
        return false;
    bool ok = exec("UPDATE tracks SET cover=?,cover_origin='manual' WHERE id=?", {r, id});
    if (ok)
        notifyChanged();
    return ok;
}
bool Library::artworkMetadataMatches(const ArtworkResult &r) const {
    if(QThread::currentThread()!=thread())return false;
    const auto current=track(r.id);
    return isLegacyArtwork(current) && current.hash==r.hash && current.file==r.trackFile && current.cover==r.previousCover &&
        r.sourceVersion==artworkFileVersion(absolute(current.file)) && r.previousVersion==artworkFileVersion(absolute(current.cover));
}
bool Library::artworkSnapshotMatches(const ArtworkResult &r) const {
    if(!artworkMetadataMatches(r))return false;
    if(r.outcome!=ArtworkOutcome::Recovered)return true;
    ArtworkSourceGuard guard(absolute(r.trackFile));
    return r.sourceSha256.size()==32&&!r.sourceObjectIdentity.isEmpty()&&
        guard.objectIdentity()==r.sourceObjectIdentity&&guard.sha256()==r.sourceSha256&&artworkMetadataMatches(r);
}
bool Library::applyArtworkRepair(const ArtworkResult &result) {
    m_error.clear();
    if(!artworkMetadataMatches(result)) {m_error="封面目标或来源已变化，本次未保存";return false;}
    const auto previousOrigin=track(result.id).coverOrigin;
    // No source/invalid image is never permission to discard a valid old cover.
    if(result.outcome!=ArtworkOutcome::Recovered||!(result.origin=="embedded"||(isVideoFile(track(result.id).file)&&(result.origin=="video-frame"||result.origin=="sidecar")))||!result.error.isEmpty()||
       decodeRecoveredArtwork(result.png).isNull()||
       !isManagedMusicFile(m_root,track(result.id).file,musicStorage().customDirectories)) {
        m_error="没有可安全提交的内嵌封面";return false;
    }
    // Keep the same guarded source open from the final streaming digest through
    // QSaveFile::commit and the conditional SQL update. A digest alone leaves a
    // check-to-use race; ordinary Windows writers/deleters cannot enter here.
    ArtworkSourceGuard sourceGuard(absolute(result.trackFile));
    if(result.sourceSha256.size()!=32||result.sourceObjectIdentity.isEmpty()||
       sourceGuard.objectIdentity()!=result.sourceObjectIdentity||sourceGuard.sha256()!=result.sourceSha256||
       !artworkMetadataMatches(result)) {m_error="原音乐内容或文件对象已变化，封面未保存";return false;}
    const auto digest=QString::fromLatin1(QCryptographicHash::hash(result.png,QCryptographicHash::Sha256).toHex());
    const auto relative="Artwork/"+result.hash+"-v2-"+digest+".png",path=absolute(relative);
    const bool existed=QFileInfo::exists(path);
    if(existed) {
        QFile existing(path);
        if(!existing.open(QIODevice::ReadOnly)||existing.size()!=result.png.size()||existing.read(maximumArtworkBytes+1)!=result.png) {
            m_error="目标封面缓存已存在但内容不符，未覆盖原文件";return false;
        }
    } else {
        QSaveFile out(path);
        if(!out.open(QIODevice::WriteOnly)||out.write(result.png)!=result.png.size()||
           !artworkMetadataMatches(result)||!out.commit()) {m_error="无法原子保存封面缓存，原封面已保留";return false;}
    }
    QSqlQuery q(m_db);
    q.prepare("UPDATE tracks SET cover=?,cover_origin=? WHERE id=? AND hash=? AND file=? AND COALESCE(cover,'')=COALESCE(?,'') AND cover_origin=?");
    for(const auto &v:QVariantList{relative,result.origin,result.id,result.hash,result.trackFile,result.previousCover,previousOrigin})q.addBindValue(v);
    if(!artworkMetadataMatches(result)||!q.exec()||q.numRowsAffected()!=1) {
        m_error=q.lastError().text();if(m_error.isEmpty())m_error="封面目标已变化或资料库拒绝保存";
        if(!existed)QFile::remove(path);
        return false;
    }
    notifyChanged();return true;
}
bool Library::updateLyrics(qint64 id, const QString &source) {
    const auto snapshot=lyricsSaveSnapshot(id);
    const auto sourceDocument = LyricsDocumentReader::readFile(source);
    if (!sourceDocument.opened || !sourceDocument.complete || sourceDocument.tooLarge) {
        m_error = "歌词文件无法读取或超过 4 MB";
        return false;
    }
    const auto old=LyricsDocumentReader::readFile(snapshot.source.exists?snapshot.source.path:snapshot.target.path);
    const auto decision=LyricsReplacementPolicy::analyze(old.bytes,simplifyTraditionalLyrics(sourceDocument.bytes));
    if(snapshot.source.exists&&snapshot.target.exists&&snapshot.source.path!=snapshot.target.path&&snapshot.source.digest!=snapshot.target.digest){m_error="保存位置另有歌词，请在歌词工作区确认替换";return false;}
    if(!decision.valid||decision.confirmationRequired){m_error=decision.reason;return false;}
    return saveLyricsChecked(id,decision.content,snapshot,true);
}
LookupCache Library::lookupCache(qint64 id) const {
    LookupCache out;QSqlQuery q(m_db);
    q.prepare("SELECT payload,no_result FROM lyrics_lookup WHERE track=? AND julianday('now')-julianday(fetched) BETWEEN 0 AND CASE WHEN no_result=1 THEN 7 ELSE 30 END");q.addBindValue(id);
    if(!q.exec()||!q.next())return out;
    const auto doc=QJsonDocument::fromJson(q.value(0).toByteArray());if(!doc.isArray())return out;
    out.fresh=true;out.noResult=q.value(1).toBool();out.records=doc.array();return out;
}
bool Library::saveLookupCache(qint64 id,const QJsonArray &records,bool noResult){
    const auto bytes=QJsonDocument(noResult?QJsonArray():records).toJson(QJsonDocument::Compact);
    if(bytes.size()>4*1024*1024||!track(id).id)return false;
    return exec("INSERT INTO lyrics_lookup(track,payload,no_result) VALUES(?,?,?) ON CONFLICT(track) DO UPDATE SET payload=excluded.payload,no_result=excluded.no_result,fetched=CURRENT_TIMESTAMP",{id,QString::fromUtf8(bytes),noResult?1:0});
}
bool Library::clearLookupCache(qint64 id){return exec("DELETE FROM lyrics_lookup WHERE track=?",{id});}
int Library::lyricOffset(qint64 id) const {QSqlQuery q(m_db);q.prepare("SELECT offset_ms FROM lyrics_playback WHERE track=?");q.addBindValue(id);return q.exec()&&q.next()?qBound(-5000,q.value(0).toInt(),5000):0;}
bool Library::setLyricOffset(qint64 id,int ms){if(!track(id).id)return false;const bool ok=exec("INSERT INTO lyrics_playback(track,offset_ms) VALUES(?,?) ON CONFLICT(track) DO UPDATE SET offset_ms=excluded.offset_ms",{id,qBound(-5000,ms,5000)});if(ok)notifyChanged();return ok;}
bool Library::isInstrumental(qint64 id) const {QSqlQuery q(m_db);q.prepare("SELECT instrumental FROM lyrics_playback WHERE track=?");q.addBindValue(id);return q.exec()&&q.next()&&q.value(0).toBool();}
bool Library::markInstrumental(qint64 id){
    const auto snapshot=lyricsSaveSnapshot(id);
    const auto old=LyricsDocumentReader::readFile(snapshot.source.exists?snapshot.source.path:snapshot.target.path);
    const auto decision=LyricsReplacementPolicy::analyze(old.bytes,QStringLiteral("纯音乐，请欣赏").toUtf8());
    if(snapshot.source.exists&&snapshot.target.exists&&snapshot.source.path!=snapshot.target.path&&snapshot.source.digest!=snapshot.target.digest){m_error="保存位置另有歌词，请在歌词工作区确认替换";return false;}
    if(!decision.valid||decision.confirmationRequired){m_error=decision.reason;return false;}
    return saveLyricsChecked(id,decision.content,snapshot,true);
}
QJsonValue Library::setting(const QString &k, const QJsonValue &def) const {
    QSqlQuery q(m_db);
    q.prepare("SELECT value FROM settings WHERE key=?");
    q.addBindValue(k);
    if (!q.exec() || !q.next())
        return def;
    auto doc = QJsonDocument::fromJson(q.value(0).toByteArray());
    return doc.isArray() && !doc.array().isEmpty() ? doc.array()[0] : def;
}
TranslationJudgment Library::translationJudgment(qint64 id) const {
    if(QThread::currentThread()!=thread() || id<=0)return TranslationJudgment::Unknown;
    const auto current=track(id);if(!current.id)return TranslationJudgment::Unknown;
    const auto record=setting(QString("lyrics.translationJudgment.v1.%1").arg(id)).toObject();
    if(record.value("trackHash").toString()!=current.hash)return TranslationJudgment::Unknown;
    const auto state=record.value("state").toString();
    if(state=="needs")return TranslationJudgment::NeedsTranslation;
    if(state=="not-needed")return TranslationJudgment::NoTranslationNeeded;
    return TranslationJudgment::Unknown;
}
bool Library::setTranslationJudgment(qint64 id,TranslationJudgment judgment) {
    if(QThread::currentThread()!=thread() || id<=0){m_error="翻译分类所属歌曲无效或存储线程错误";return false;}
    const auto current=track(id);
    if(!current.id || current.hash.isEmpty()){m_error="翻译分类所属歌曲不存在";return false;}
    if(judgment!=TranslationJudgment::Unknown && judgment!=TranslationJudgment::NeedsTranslation && judgment!=TranslationJudgment::NoTranslationNeeded){m_error="未知的翻译分类";return false;}
    const auto key=QString("lyrics.translationJudgment.v1.%1").arg(id);
    const bool ok=judgment==TranslationJudgment::Unknown?exec("DELETE FROM settings WHERE key=?",{key}):
        setSetting(key,QJsonObject{{"trackHash",current.hash},{"state",judgment==TranslationJudgment::NeedsTranslation?"needs":"not-needed"}});
    if(ok)notifyChanged();return ok;
}
bool Library::setSetting(const QString &k, const QJsonValue &v) {
    const bool ok = exec(
        "INSERT INTO settings(key,value) VALUES(?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value",
        {k, QString::fromUtf8(QJsonDocument(QJsonArray{v}).toJson(QJsonDocument::Compact))});
    if (ok) emit settingsUpdated({k});
    return ok;
}
bool Library::setSettings(const QJsonObject &values) {
    if (!m_db.transaction()) {
        m_error = m_db.lastError().text();
        return false;
    }
    for (auto it = values.begin(); it != values.end(); ++it)
        if (!exec("INSERT INTO settings(key,value) VALUES(?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value",
                  {it.key(), QString::fromUtf8(QJsonDocument(QJsonArray{it.value()}).toJson(QJsonDocument::Compact))})) {
            m_db.rollback();
            return false;
        }
    if (!m_db.commit()) {
        m_error = m_db.lastError().text();
        m_db.rollback();
        return false;
    }
    emit settingsUpdated(values.keys());
    return true;
}
Session Library::startSession(qint64 id, qint64 duration) {
    Session s;
    if (!exec("INSERT INTO sessions(track,duration) VALUES(?,?)", {id, duration}))
        return s;
    QSqlQuery q(m_db);
    q.exec("SELECT last_insert_rowid()");
    q.next();
    s.id = q.value(0).toLongLong();
    s.track = id;
    s.duration = duration;
    return s;
}
Session Library::session(qint64 id) const {
    if(const auto *cached=m_sessionCache.object(id))return *cached;
    QSqlQuery q(m_db);
    q.prepare("SELECT id,track,heard,duration,sought,counted FROM sessions WHERE id=?");
    q.addBindValue(id);
    if (q.exec() && q.next()) {
        Session value{q.value(0).toLongLong(),q.value(1).toLongLong(),q.value(2).toLongLong(),q.value(3).toLongLong(),q.value(4).toBool(),q.value(5).toBool()};
        m_sessionCache.insert(id,new Session(value));return value;
    }
    return {};
}
QVector<Track> Library::onlineTracks() const {
    QVector<Track> tracks;QSqlQuery query(m_db);if(!query.exec("SELECT provider_key,plays,heard FROM online_tracks"))return tracks;while(query.next()){Track track;track.hash=query.value(0).toString();track.plays=query.value(1).toLongLong();track.heard=query.value(2).toLongLong();tracks.append(track);}return tracks;
}
Track Library::onlineTrack(const QString &key) const {
    Track track;QSqlQuery query(m_db);query.prepare("SELECT plays,heard FROM online_tracks WHERE provider_key=?");query.addBindValue(key);if(query.exec()&&query.next()){track.plays=query.value(0).toLongLong();track.heard=query.value(1).toLongLong();}return track;
}
static QJsonObject playbackReplay(const Track &track) {
    QJsonObject metadata;
    for (const auto *key : {"id", "mid", "mediaMid", "songType", "albumId", "audioId",
                            "kugouHashes", "bvid", "cid", "page", "videoTitle", "provider"})
        if (track.onlineMetadata.contains(key)) metadata[key] = track.onlineMetadata.value(key);
    return {{"trackId", QString::number(track.id)}, {"hash", track.hash}, {"cover", track.cover},
            {"metadata", metadata}, {"subscription", track.requiresSubscription}};
}
Session Library::startOnlineSession(const Track &track){
    if(track.hash.isEmpty())return {};
    const auto replay = QString::fromUtf8(QJsonDocument(playbackReplay(track)).toJson(QJsonDocument::Compact));
    if (!exec("INSERT INTO online_tracks(provider_key,title,artist,album,duration,replay) VALUES(?,?,?,?,?,?) "
              "ON CONFLICT(provider_key) DO UPDATE SET title=excluded.title,artist=excluded.artist,"
              "album=excluded.album,duration=excluded.duration,replay=CASE WHEN ? THEN excluded.replay ELSE online_tracks.replay END",
              {track.hash,track.title,track.artist,track.album,track.duration,replay,track.id>0})) return {};
    QSqlQuery query(m_db);
    query.prepare("SELECT id FROM online_tracks WHERE provider_key=?");
    query.addBindValue(track.hash);
    if (!query.exec() || !query.next()) return {};
    const auto id = query.value(0).toLongLong();
    query.finish();
    if (!exec("INSERT INTO online_sessions(track,duration) VALUES(?,?)", {id, track.duration}) ||
        !query.exec("SELECT last_insert_rowid()") || !query.next()) return {};
    return {query.value(0).toLongLong(), id, 0, track.duration, false, false};
}
bool Library::saveOnlineSession(Session &session,qint64 delta,int threshold,bool finished){
    if(!session.id)return false;threshold=qBound(70,threshold,100);delta=qMax<qint64>(0,delta);
    Session stored;
    if(const auto *cached=m_onlineSessionCache.object(session.id))stored=*cached;
    else{QSqlQuery query(m_db);query.prepare("SELECT heard,sought,counted,duration FROM online_sessions WHERE id=?");query.addBindValue(session.id);if(!query.exec()||!query.next())return false;
        stored=session;stored.heard=query.value(0).toLongLong();stored.sought=query.value(1).toBool();stored.counted=query.value(2).toBool();stored.duration=query.value(3).toLongLong();}
    const auto heard=stored.heard+delta;const bool sought=session.sought||stored.sought,previous=stored.counted;
    const bool counted=!sought&&session.duration>0&&(heard>=(session.duration*threshold+99)/100||(finished&&threshold==100&&heard>=session.duration-250));
    if(!finished&&!delta&&session.duration==stored.duration&&sought==stored.sought&&counted==previous){session.heard=heard;session.sought=sought;session.counted=counted;m_onlineSessionCache.insert(session.id,new Session(session));return true;}
    if(!m_db.transaction())return false;
    if(!exec("UPDATE online_sessions SET heard=?,duration=?,sought=?,counted=?,finished=?,updated=STRFTIME('%Y-%m-%d %H:%M:%f','now') WHERE id=?",{heard,session.duration,sought,counted,finished,session.id})||!exec("UPDATE online_tracks SET heard=heard+?,plays=MAX(0,plays+?) WHERE id=?",{delta,int(counted)-int(previous),session.track})||!m_db.commit()){m_db.rollback();return false;}
    session.heard=heard;session.sought=sought;session.counted=counted;m_onlineSessionCache.insert(session.id,new Session(session));if(delta||counted!=previous){m_totalsValid=false;emit statsChanged();}return true;
}
bool Library::saveSession(Session &s, qint64 delta, int threshold, bool finished) {
    if (!s.id || !s.track)
        return false;
    threshold = qBound(70, threshold, 100);
    delta = qMax<qint64>(0, delta);
    Session stored = session(s.id);
    if (!stored.id)
        return false;
    s.heard = stored.heard + delta;
    s.sought = s.sought || stored.sought;
    // Media clocks can round the last sample. Full completion admits 100% only
    // for a continuous, unseeked round that actually reached end-of-media.
    bool counted = !s.sought && s.duration > 0 &&
                   (s.heard >= ((s.duration * threshold + 99) / 100) ||
                    (finished && threshold == 100 && s.heard >= s.duration - 250));
    qint64 change = int(counted) - int(stored.counted);
    if(!finished&&!delta&&!change&&s.duration==stored.duration&&s.sought==stored.sought){s.counted=counted;return true;}
    if (!m_db.transaction())
        return false;
    if (!exec("UPDATE sessions SET "
              "heard=?,duration=?,sought=?,counted=?,finished=?,updated=STRFTIME('%Y-%m-%d %H:%M:%f','now') WHERE id=?",
              {s.heard, s.duration, s.sought, counted, finished, s.id}) ||
        !exec("UPDATE tracks SET heard=heard+?,plays=MAX(0,plays+?) WHERE id=?", {delta, change, s.track})) {
        m_db.rollback();
        return false;
    }
    if (!m_db.commit())
        return false;
    s.counted = counted;
    m_sessionCache.insert(s.id,new Session(s));
    if (delta || change){m_totalsValid=false;emit statsChanged();}
    return true;
}
bool Library::recordPlaybackHistory(const Track &track){
    if(!track.id)return true;
    QString source=QStringLiteral("本地");
    const QStringList prefixes{"netease:","qqmusic:","qishui:","kugou:","bilibili:"};
    const QStringList platforms{QStringLiteral("网易云音乐"),QStringLiteral("QQ 音乐"),QStringLiteral("汽水音乐"),QStringLiteral("酷狗音乐"),QStringLiteral("哔哩哔哩")};
    for(int i=0;i<prefixes.size();++i)if(track.hash.startsWith(prefixes[i])){source=QStringLiteral("云端 · ")+platforms[i];break;}
    auto row = playbackReplay(track);
    row["title"] = track.title;
    row["artist"] = track.artist;
    row["album"] = track.album;
    row["duration"] = double(track.duration);
    row["source"] = source;
    row["cloud"] = source != QStringLiteral("本地");
    row["video"] = isVideoTrack(track);
    if(!exec("INSERT INTO playback_history(payload,ended) VALUES(?,?)",{QString::fromUtf8(QJsonDocument(row).toJson(QJsonDocument::Compact)),QDateTime::currentDateTimeUtc().toString(Qt::ISODateWithMs)}))return false;
    emit playbackHistoryChanged();return true;
}
QVariantList Library::playbackHistory(const QString &text,int offset,const QString &sortKey,bool descending)const{
    constexpr int pageSize=100;
    const auto needle=text.trimmed();
    const bool byTime=sortKey!="title"&&sortKey!="artist"&&sortKey!="platform";
    offset=qMax(0,offset);
    // Retain descending IDs for equal timestamps, including oldest-first and text sorts.
    QString sql="SELECT id,payload,ended FROM playback_history ORDER BY ";
    sql+=byTime&&!descending?"ended ASC,id DESC":"ended DESC,id DESC";
    QSqlQuery query(m_db);
    query.setForwardOnly(true);
    if(byTime&&needle.isEmpty()){
        if(!query.prepare(sql+" LIMIT ? OFFSET ?"))return {};
        query.addBindValue(pageSize);
        query.addBindValue(offset);
        if(!query.exec())return {};
        offset=0;
    }else if(!query.exec(sql))return {};

    // Filter decoded display fields, never raw JSON escapes or playback URLs.
    QList<QVariantMap> rows;
    while(query.next()){
        auto row=QJsonDocument::fromJson(query.value(1).toByteArray()).object().toVariantMap();
        const auto ended=QDateTime::fromString(query.value(2).toString(),Qt::ISODateWithMs).toLocalTime();
        if(row.value("hash").toString().startsWith("kugou:")&&!row.value("metadata").toMap().contains("kugouHashes")){
            auto title=row.value("title").toString(),artist=row.value("artist").toString();
            splitKugouFileName(title,artist,true);
            row["title"]=title;row["artist"]=artist;
        }
        row["endedAt"]=ended.toString("yyyy-MM-dd HH:mm");
        if(!needle.isEmpty()&&!(row.value("title").toString()+" "+row.value("artist").toString()+" "+row.value("album").toString()+" "+row.value("source").toString()+" "+row.value("endedAt").toString()).contains(needle,Qt::CaseInsensitive))continue;
        if(byTime&&offset>0){--offset;continue;}
        row["historyId"]=query.value(0).toString();
        row["endedUtc"]=query.value(2).toString();
        row["platform"]=row.value("source").toString().remove(QStringLiteral("云端 · "));
        rows.append(std::move(row));
        if(byTime&&rows.size()==pageSize)break;
    }
    query.finish();
    if(!byTime){
        QCollator collator;
        collator.setNumericMode(true);
        collator.setCaseSensitivity(Qt::CaseInsensitive);
        std::stable_sort(rows.begin(),rows.end(),[&](const QVariantMap &a,const QVariantMap &b){
            const int comparison=collator.compare(a.value(sortKey).toString(),b.value(sortKey).toString());
            return descending?comparison>0:comparison<0;
        });
        rows=rows.mid(offset,pageSize);
    }
    // Batch only this page. SQLite can reuse a deleted song's integer ID.
    QVector<qint64> ids;
    for(const auto &row:std::as_const(rows))
        if(!row.value("cloud").toBool())ids.append(row.value("trackId").toLongLong());
    const auto local=ids.isEmpty()?QHash<qint64,Track>{}:tracksByIds(ids);
    QVariantList result;
    result.reserve(rows.size());
    for(auto &row:rows){
        const auto cover=row.value("cover").toString();
        row["coverUrl"]=cover.isEmpty()?QString():QUrl(cover).scheme().startsWith("http")?cover:QUrl::fromLocalFile(absolute(cover)).toString();
        const auto track=local.constFind(row.value("trackId").toLongLong());
        row["available"]=row.value("cloud").toBool()||
                         (track!=local.cend()&&track->hash==row.value("hash").toString());
        result.append(std::move(row));
    }
    return result;
}
void Library::refreshTotals()const{
    if(m_totalsValid)return;
    QSqlQuery q(m_db);
    if(q.exec("SELECT (SELECT COALESCE(SUM(heard),0) FROM tracks)+(SELECT COALESCE(SUM(heard),0) FROM online_tracks),(SELECT COALESCE(SUM(plays),0) FROM tracks)+(SELECT COALESCE(SUM(plays),0) FROM online_tracks)")&&q.next()){
        m_totalHeard=q.value(0).toLongLong();m_totalPlays=q.value(1).toLongLong();m_totalsValid=true;
    }
}
qint64 Library::totalHeard() const {refreshTotals();return m_totalHeard;}
qint64 Library::totalPlays() const {refreshTotals();return m_totalPlays;}
} // namespace relaxer
