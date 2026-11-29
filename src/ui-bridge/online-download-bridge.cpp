#include "online-download-bridge.h"
#include "online-track-matcher.h"
#include "private-audio.h"
#include "download-media.h"
#include "online-download-quality.h"
#include "import-coordinator.h"
#include "online-music-bridge.h"
#include <QBuffer>
#include <QDir>
#include <QDesktopServices>
#include <QFileInfo>
#include <QImageReader>
#include <QNetworkReply>
#include <QRegularExpression>
#include <QUuid>
#include <QTimer>
#include <QRunnable>
#include <QDateTime>
#include <utility>
namespace relaxer {
namespace {
QList<QUrl> mediaUrls(const QVariant &candidates)
{
    QList<QUrl> urls;
    for (const auto &candidate : candidates.toList()) {
        const auto url = candidate.toUrl();
        if ((url.scheme() == "https" || url.scheme() == "http") && !url.host().isEmpty()
            && url.userInfo().isEmpty() && !urls.contains(url)) urls.append(url);
    }
    return urls;
}

bool isVideoDownload(const QString &provider,const QVariantMap &song)
{
    return provider=="bilibili"||(provider=="netease"&&neteaseVideoTrackId(song.value("id").toString()));
}
QJsonObject fileRecord(const QString &path, const QVariantMap &song)
{
    return {{"path",path},{"title",song.value("title").toString()},
            {"artist",song.value("artist").toString()},{"duration",song.value("duration").toLongLong()}};
}

QString outputBase(const QString &path)
{
    const QFileInfo info(path);
    auto name = info.completeBaseName();
    if (name.endsWith(".kgm", Qt::CaseInsensitive) || name.endsWith(".vpr", Qt::CaseInsensitive))
        name.chop(4);
    return QDir(info.absolutePath()).filePath(name);
}
}

OnlineDownloadBridge::OnlineDownloadBridge(Library *library,QObject *parent):QAbstractListModel(parent),m_library(library),m_network(this){
    m_detectPool.setMaxThreadCount(1);m_detectPool.setExpiryTimeout(10000);
    m_detectTimer.setSingleShot(true);connect(&m_detectTimer,&QTimer::timeout,this,&OnlineDownloadBridge::detectPending);
    m_favoriteImportTimer.setSingleShot(true);
    connect(&m_favoriteImportTimer,&QTimer::timeout,this,&OnlineDownloadBridge::importNextFavoriteDownload);
    m_progressTimer.setSingleShot(true);m_progressTimer.setInterval(75);connect(&m_progressTimer,&QTimer::timeout,this,[this]{publishTask(false);});
    m_downloads=library->setting("online.downloads").toObject();connect(library,&Library::changed,this,[this]{++m_detectRevision;m_detectQueue.clear();m_known.clear();m_downloadIndex.reset();++m_revision;emit downloadsChanged();emit changed();});
    m_pendingConversions=library->setting("online.pendingConversions").toObject();
    connect(library,&Library::settingsUpdated,this,[this](const QStringList &keys){
        if(keys.contains("library.musicStorage")){
            emit musicDirectoryChanged();
            if(downloadDirectoryLocked())emit downloadDirectoryChanged();
        }
        if(keys.contains("automaticDownloadImport")||keys.contains("online.downloadDirectory")){
            emit downloadDirectoryChanged();
            m_favoriteImportTimer.start(0);
        }
    });
}
OnlineDownloadBridge::~OnlineDownloadBridge(){
    m_detectPool.clear();m_detectPool.waitForDone();
    if(m_reply){m_reply->disconnect(this);m_reply->abort();}
    if(m_worker){m_worker->requestInterruption();m_worker->wait();}
    if(m_conversionWorker){m_conversionWorker->requestInterruption();m_conversionWorker->wait();}
    m_file.reset();
    if(!m_partial.isEmpty())QFile::remove(m_partial);
    if(!m_videoPartial.isEmpty())QFile::remove(m_videoPartial);
}
QString OnlineDownloadBridge::musicDirectory() const {return m_library->musicStorage().directory;}
bool OnlineDownloadBridge::downloadDirectoryLocked() const
{
    return m_library->setting("automaticDownloadImport",true).toBool(true);
}
QString OnlineDownloadBridge::downloadDirectory() const
{
    if(downloadDirectoryLocked())return musicDirectory();
    const auto custom=m_library->setting("online.downloadDirectory").toString();
    return custom.isEmpty()?QDir(m_library->root()).filePath("Downloads"):custom;
}
bool OnlineDownloadBridge::setDownloadDirectory(const QUrl &folder)
{
    if(downloadDirectoryLocked())return false;
    const QFileInfo info(folder.toLocalFile());
    if(!folder.isLocalFile()||!info.isDir()||!m_library->setSetting("online.downloadDirectory",info.absoluteFilePath())){
        emit downloadFailed({},"无法保存下载目录，请检查目录可访问后重试");
        return false;
    }
    return true;
}
bool OnlineDownloadBridge::openDownloadDirectory()
{
    const auto folder=downloadDirectory();
    if(QDir().mkpath(folder)&&QDesktopServices::openUrl(QUrl::fromLocalFile(folder)))return true;
    emit downloadFailed({},"无法打开下载目录");
    return false;
}
bool OnlineDownloadBridge::openMusicDirectory()
{
    const auto folder=musicDirectory();
    if(QDir().mkpath(folder)&&QDesktopServices::openUrl(QUrl::fromLocalFile(folder)))return true;
    emit downloadFailed({},"无法打开本地音乐目录");
    return false;
}
QUrl OnlineDownloadBridge::directoryUrl(bool music) const
{
    return QUrl::fromLocalFile(music?musicDirectory():downloadDirectory());
}
bool OnlineDownloadBridge::setMusicDirectory(const QUrl &folder)
{
    if(!folder.isLocalFile()){
        emit downloadFailed({},"请选择本地音乐目录");
        return false;
    }
    if(m_library->setMusicDirectory(folder.toLocalFile()))return true;
    emit downloadFailed({},m_library->lastError());
    return false;
}

QVariantMap OnlineDownloadBridge::conversionFileInfo(const QUrl &url) const
{
    if (!url.isLocalFile()) return {};
    const QFileInfo info(url.toLocalFile());
    QFile file(info.absoluteFilePath());
    const auto prefix = file.open(QIODevice::ReadOnly) ? file.read(32) : QByteArray{};
    auto format = privateAudioFormat(prefix, info.fileName());
    if (format.isEmpty()) format = info.suffix();
    return {{"name",info.fileName()},{"format",format.toUpper()},
            {"fileUrl",QUrl::fromLocalFile(info.absoluteFilePath())}};
}

QVariantList OnlineDownloadBridge::pendingConversions() const
{
    QVariantList rows;
    for (const auto &entry : m_pendingConversions) {
        const auto record = entry.toObject();
        const QFileInfo file(record.value("path").toString());
        if (!file.isFile()) continue;
        rows.append(QVariantMap{{"title",record.value("title").toString(file.fileName())},
                                {"name",file.fileName()},{"format",record.value("format").toString(file.suffix()).toUpper()},
                                {"fileUrl",QUrl::fromLocalFile(file.absoluteFilePath())}});
    }
    return rows;
}

void OnlineDownloadBridge::convertFiles(const QList<QUrl> &files, const QUrl &outputFolder,
                                       const QString &key, bool importOutput)
{
    if(m_conversionBusy||files.isEmpty())return;
    m_conversionResults.clear();
    const auto directory=outputFolder.isEmpty()?downloadDirectory():outputFolder.toLocalFile();
    if(directory.isEmpty()||!QDir().mkpath(directory)){
        m_conversionResults.append(QVariantMap{{"name","导出目录"},{"error","无法创建或打开导出目录"}});
        emit conversionsChanged();
        return;
    }
    struct Job {QString source,base,receipt,key;QJsonObject record;};
    QList<Job> jobs;
    QSet<QString> seen;
    for(const auto &url:files){
        if(!url.isLocalFile())continue;
        const QFileInfo info(url.toLocalFile());
        const auto input=info.absoluteFilePath();
        if(seen.contains(input))continue;
        seen.insert(input);
        Job job{input,QDir(directory).filePath(QFileInfo(outputBase(input)).fileName()),{},key,{}};
        for(auto it=m_pendingConversions.constBegin();it!=m_pendingConversions.constEnd();++it){
            const auto record=it.value().toObject();
            if(record.value("path").toString()!=input)continue;
            job.receipt=it.key();
            job.record=record;
#ifdef Q_OS_WIN
            if(job.key.isEmpty()){
                const auto stored=QByteArray::fromBase64(record.value("key").toString().toLatin1());
                if(!stored.isEmpty())job.key=QString::fromUtf8(MusicCookieJar::protect(stored,true));
            }
#endif
            break;
        }
        auto entry=conversionFileInfo(url);
        if(!job.receipt.isEmpty())
            entry["format"]=job.record.value("format").toString(entry.value("format").toString()).toUpper();
        entry["state"]="queued";
        m_conversionResults.append(entry);
        jobs.append(std::move(job));
    }
    if(jobs.isEmpty()){emit conversionsChanged();return;}
    m_conversionBusy=true;
    emit conversionsChanged();
    m_conversionWorker=QThread::create([this,jobs,importOutput]{
        for(int row=0;row<jobs.size();++row){
            if(QThread::currentThread()->isInterruptionRequested())break;
            const auto &job=jobs[row];
            QMetaObject::invokeMethod(this,[this,row]{
                auto entry=m_conversionResults.at(row).toMap();
                entry["state"]="converting";
                m_conversionResults[row]=entry;
                emit conversionsChanged();
            },Qt::QueuedConnection);
            QFile input(job.source);
            NcmRestoreResult result;
            QString format;
            if(!input.open(QIODevice::ReadOnly))result.error="无法读取源文件";
            else{
                const auto prefix=input.read(32);
                input.close();
                format=job.record.value("format").toString(privateAudioFormat(prefix,job.source));
                if(format.isEmpty()&&publicAudioFormat(prefix)=="m4a"&&isEncryptedDownload(job.source))format="qishui";
                result=restorePrivateAudio(job.source,job.base,format,job.key);
            }
            QMetaObject::invokeMethod(this,[this,row,result,format,receipt=job.receipt,record=job.record,importOutput]{
                auto entry=m_conversionResults.at(row).toMap();
                if(!format.isEmpty())entry["format"]=format.toUpper();
                entry["state"]=result.path.isEmpty()?"failed":"completed";
                entry["outputName"]=QFileInfo(result.path).fileName();
                entry["error"]=result.error;
                m_conversionResults[row]=entry;
                if(!result.path.isEmpty()){
                    if(importOutput){m_importQueue.enqueue(result.path);m_favoriteImportTimer.start(0);}
                    if(!receipt.isEmpty()){
                        registerDownload(receipt,result.path,record.toVariantMap());
                        const auto row=m_taskRows.value(receipt,-1);
                        if(row>=0){
                            auto &task=m_tasks[row];
                            task.state="completed";task.error.clear();
                            task.received=task.total=QFileInfo(result.path).size();
                            emit dataChanged(index(row),index(row));
                            emit taskUpdated(receipt,taskData(task));
                        }
                    }
                }
                emit conversionsChanged();
            },Qt::QueuedConnection);
        }
    });
    connect(m_conversionWorker,&QThread::finished,this,[this]{
        m_conversionBusy=false;
        emit conversionsChanged();
    });
    connect(m_conversionWorker,&QThread::finished,m_conversionWorker,&QObject::deleteLater);
    m_conversionWorker->start();
}

QString OnlineDownloadBridge::destinationPath(const QVariantMap &song,const QString &extension){
    auto name=song.value("artist").toString()+" - "+song.value("title").toString();name.replace(QRegularExpression(R"([<>:"/\\|?*\x00-\x1f])"),"_");
    const auto folder=downloadDirectory();
    if(!QDir().mkpath(folder)){
        m_status="无法创建下载目录，请检查目录与访问权限";
        emit changed();
        emit downloadFailed(song.value("title").toString(),m_status);
        return {};
    }
    const auto format=QStringList{"flac","m4a","ogg","wav","mp4"}.contains(extension)?extension:QString("mp3");
    return QDir(folder).filePath(name+"."+format);
}
QString OnlineDownloadBridge::songKey(const QString &provider,const QVariantMap &song) const {
    const auto remoteId=song.value(provider=="qq"?"mid":"id").toString();
    if(isVideoDownload(provider,song)){
        const bool video=song.value("_downloadVideo",m_library->setting("videoDownloadMode",0).toInt()==1).toBool();
        return provider+":"+remoteId+(video?":video":":audio");
    }
    const auto keyProvider=provider=="qq"?QString("qqmusic"):provider.isEmpty()?QString("netease"):provider;
    return song.value("key",keyProvider+":"+remoteId).toString();
}
void OnlineDownloadBridge::attachFavoriteImporter(ImportCoordinator *coordinator){
    if(m_favoriteImporter||!coordinator)return;
    m_favoriteImporter=coordinator;
    connect(m_library,&Library::onlineFavoritesChanged,this,[this]{m_favoriteImportTimer.start(0);});
    connect(this,&OnlineDownloadBridge::downloaded,this,[this]{m_favoriteImportTimer.start(0);});
    connect(coordinator,&ImportCoordinator::trackCommitted,this,[this](quint64 task,qint64 track,bool){
        if(task==m_favoriteImportTask)m_favoriteImportTrack=track;
    });
    connect(coordinator,&ImportCoordinator::finished,this,[this](const ImportSummary &summary){
        if(summary.taskId==m_favoriteImportTask){
            const auto key=std::exchange(m_favoriteImportKey,QString());
            const auto track=std::exchange(m_favoriteImportTrack,qint64(0));
            m_favoriteImportTask=0;
            if(track){
                if(!key.isEmpty()){
                    auto record=m_downloads.value(key).toObject();
                    if(!record.isEmpty()&&record.value("path").toString()==m_favoriteImportAttempts.value(key)){
                        record["importPending"]=false;
                        record["localTrackId"]=QString::number(track);
                        m_downloads.insert(key,record);
                        m_library->setSetting("online.downloads",m_downloads);
                    }
                    if(m_library->onlineFavoriteKeys(false).contains(key)&&!m_library->linkFavoriteDownload(key,track))
                        emit favoriteImportFailed(m_library->lastError());
                    setDownloadImportState(key,"imported");
                }
                // ImportCoordinator batches its library signals. Background downloads
                // do not have a matching manual ImportBridge task to refresh the list.
                emit m_library->changed();
            }else if(!summary.cancelled){
                const auto error=summary.errors.value(0,summary.fatalError).trimmed();
                const auto reason=error.isEmpty()?QString("无法读取可导入的本地媒体"):error;
                if(!key.isEmpty())setDownloadImportState(key,"failed",reason);
                emit favoriteImportFailed(reason);
            }else if(!key.isEmpty()){
                setDownloadImportState(key,"pending");
            }
        }
        if(!m_favoriteImporter->isShuttingDown())m_favoriteImportTimer.start(0);
    });
    m_favoriteImportTimer.start(0);
}
void OnlineDownloadBridge::importNextFavoriteDownload(){
    if(!m_favoriteImporter||m_favoriteImporter->isBusy()||m_favoriteImporter->isShuttingDown()||
       m_favoriteImportTask)return;
    if(!m_importQueue.isEmpty()){
        ImportRequest request;
        request.sources={m_importQueue.dequeue()};
        request.maximumWorkers=1;
        request.useManagedSource=true;
        m_favoriteImportTask=m_favoriteImporter->start(request);
        if(!m_favoriteImportTask){
            emit favoriteImportFailed("无法开始导入下载文件");
            if(!m_importQueue.isEmpty())m_favoriteImportTimer.start(0);
        }
        return;
    }
    if(m_downloads.isEmpty())return;
    const auto automaticImport=downloadDirectoryLocked();
    const auto favorites=automaticImport?m_library->onlineFavoriteKeys(false):QSet<QString>{};
    for(auto it=m_downloads.constBegin();it!=m_downloads.constEnd();++it){
        const auto key=it.key();
        const auto value=it.value();
        const auto record=value.toObject();
        const bool legacyVideo=key.startsWith("bilibili:")&&key.endsWith(":video")
            &&!record.contains("importPending")&&!record.contains("localTrackId");
        const bool favorite=favorites.contains(key);
        if(!favorite&&!record.value("importPending").toBool()&&!(automaticImport&&legacyVideo))continue;
        const auto path=value.isObject()?record.value("path").toString():value.toString();
        if(path.isEmpty()||m_favoriteImportAttempts.value(key)==path)continue;
        const QFileInfo file(path);
        const auto canonical=file.canonicalFilePath();
        if(!file.isFile()||file.isSymLink()||file.size()<=0||canonical.isEmpty())continue;
        if(favorite&&record.contains("localTrackId")){
            const auto track=record.value("localTrackId").toString().toLongLong();
            if(m_library->track(track).id){
                m_favoriteImportAttempts.insert(key,path);
                if(!m_library->linkFavoriteDownload(key,track))emit favoriteImportFailed(m_library->lastError());
                continue;
            }
        }
        m_favoriteImportAttempts.insert(key,path);
        ImportRequest request;
        request.sources={canonical};
        request.maximumWorkers=1;
        request.useManagedSource=true;
        const auto id=m_favoriteImporter->start(request);
        if(id){
            m_favoriteImportTask=id;
            m_favoriteImportKey=key;
            setDownloadImportState(key,"importing");
            return;
        }
    }
}
std::shared_ptr<const OnlineTrackIndex> OnlineDownloadBridge::downloadIndex(){
    if(!m_downloadIndex){QVector<Track> rows;qint64 id=1;for(const auto &value:m_downloads){const auto row=value.toObject();if(row.isEmpty())continue;Track t;t.id=id++;t.file=row.value("path").toString();t.title=row.value("title").toString();t.artist=row.value("artist").toString();t.duration=row.value("duration").toVariant().toLongLong();rows.append(t);}m_downloadIndex=std::make_shared<OnlineTrackIndex>(rows);}
    return m_downloadIndex;
}
bool OnlineDownloadBridge::downloadedNow(const QString &provider,const QVariantMap &song){
    const auto key=songKey(provider,song);const auto record=m_downloads.value(key);const auto path=record.isObject()?record.toObject().value("path").toString():record.toString();
    if(!path.isEmpty()&&QFileInfo(path).isFile()){m_known.insert(key,new Known{path,QDateTime::currentMSecsSinceEpoch()});return true;}
    if(QFileInfo(m_pendingConversions.value(key).toObject().value("path").toString()).isFile())return true;
    if(isVideoDownload(provider,song))return false;
    if(const auto *known=m_known.object(key);known&&!known->path.isEmpty()&&QFileInfo(known->path).isFile())return true;
    Track query;query.title=song.value("title").toString();query.artist=song.value("artist").toString();query.duration=song.value("duration").toLongLong();
    auto index=sharedOnlineTrackIndex(m_library);auto id=index?index->match(query,false,true):0;QString found=id?index->path(id):QString();
    if(found.isEmpty()){index=downloadIndex();id=index->match(query,false,true);if(id)found=index->path(id);}
    m_known.insert(key,new Known{found,QDateTime::currentMSecsSinceEpoch()});return !found.isEmpty();
}
bool OnlineDownloadBridge::isDownloaded(const QString &provider,const QVariantMap &song){
    const auto key=songKey(provider,song);const auto *known=m_known.object(key);
    if(isVideoDownload(provider,song)||m_pendingConversions.contains(key)||m_downloads.contains(key))
        return downloadedNow(provider,song);
    if(known&&!known->path.isEmpty()&&!QFileInfo(known->path).isFile()) {
        m_known.remove(key);
        known=nullptr;
    }
    if(known&&QDateTime::currentMSecsSinceEpoch()-known->checked<15000)return !known->path.isEmpty();
    auto row=song;row["provider"]=provider;m_detectQueue.insert(key,row);
    while(m_detectQueue.size()>128)m_detectQueue.erase(m_detectQueue.begin());
    if(!m_detecting&&!m_detectTimer.isActive())m_detectTimer.start(0);return known&&!known->path.isEmpty();
}
void OnlineDownloadBridge::detectPending(){
    if(m_detecting||m_detectQueue.isEmpty())return;m_detecting=true;
    QHash<QString,QVariantMap> batch;while(!m_detectQueue.isEmpty()&&batch.size()<32){auto it=m_detectQueue.begin();batch.insert(it.key(),it.value());m_detectQueue.erase(it);}
    const auto local=sharedOnlineTrackIndex(m_library),downloads=downloadIndex();const auto records=m_downloads;const auto revision=m_detectRevision;
    m_detectPool.start(QRunnable::create([this,batch,local,downloads,records,revision]{
        QHash<QString,QString> results;
        for(auto it=batch.cbegin();it!=batch.cend();++it){const auto record=records.value(it.key());QString found=record.isObject()?record.toObject().value("path").toString():record.toString();
            if(found.isEmpty()||!QFileInfo(found).isFile()){Track t;t.title=it->value("title").toString();t.artist=it->value("artist").toString();t.duration=it->value("duration").toLongLong();const auto id=local?local->match(t,false,true):0;found=id?local->path(id):QString();if(found.isEmpty()){const auto saved=downloads->match(t,false,true);if(saved)found=downloads->path(saved);}}
            results.insert(it.key(),found);
        }
        QMetaObject::invokeMethod(this,[this,results,revision]{m_detecting=false;if(revision==m_detectRevision){for(auto it=results.cbegin();it!=results.cend();++it)m_known.insert(it.key(),new Known{it.value(),QDateTime::currentMSecsSinceEpoch()});++m_revision;emit downloadsChanged();}if(!m_detectQueue.isEmpty())m_detectTimer.start(0);},Qt::QueuedConnection);
    }));
}
QHash<int,QByteArray> OnlineDownloadBridge::roleNames() const {
    return {{Qt::UserRole,"taskId"},{Qt::UserRole+1,"title"},{Qt::UserRole+2,"artist"},{Qt::UserRole+3,"cover"},{Qt::UserRole+4,"state"},{Qt::UserRole+5,"received"},{Qt::UserRole+6,"total"},{Qt::UserRole+7,"fraction"},{Qt::UserRole+8,"error"},{Qt::UserRole+9,"importState"},{Qt::UserRole+10,"qualityNote"}};
}
QVariant OnlineDownloadBridge::data(const QModelIndex &index,int role) const {
    if(!index.isValid()||index.row()<0||index.row()>=m_tasks.size())return {};
    const auto &t=m_tasks[index.row()];switch(role){
    case Qt::UserRole:return t.id;case Qt::UserRole+1:return t.song.value("title");case Qt::UserRole+2:return t.song.value("artist");
    case Qt::UserRole+3:return t.song.value("thumbnail",t.song.value("cover"));case Qt::UserRole+4:return t.state;
    case Qt::UserRole+5:return t.received;case Qt::UserRole+6:return t.total;case Qt::UserRole+7:return t.progress;case Qt::UserRole+8:return t.error;
    case Qt::UserRole+9:return t.importState;case Qt::UserRole+10:return t.qualityNote;default:return {};}
}
QVariantMap OnlineDownloadBridge::taskData(const Task &t) const {return {{"taskId",t.id},{"state",t.state},{"received",t.received},{"total",t.total},{"progress",t.progress},{"error",t.error},{"importState",t.importState},{"qualityNote",t.qualityNote}};}
QVariantMap OnlineDownloadBridge::task(const QString &provider,const QVariantMap &song) const {
    const auto key=songKey(provider,song);
    const auto row=m_taskRows.value(key,-1);
    if(row>=0)return taskData(m_tasks[row]);
    if(QFileInfo(m_pendingConversions.value(key).toObject().value("path").toString()).isFile())
        return {{"state","needsConversion"}};
    return {};
}
OnlineDownloadBridge::Task *OnlineDownloadBridge::activeTask(){const int row=m_taskIds.value(m_activeId,-1);return row>=0?&m_tasks[row]:nullptr;}
void OnlineDownloadBridge::rebuildTaskIndex(){m_taskRows.clear();m_taskIds.clear();for(int i=0;i<m_tasks.size();++i){m_taskIds[m_tasks[i].id]=i;if(!m_taskRows.contains(m_tasks[i].key))m_taskRows[m_tasks[i].key]=i;}}
void OnlineDownloadBridge::pruneTasks(){
    int terminal=0;for(int i=0;i<m_tasks.size();){const auto &t=m_tasks[i];const bool live=t.id==m_activeId||t.state=="queued"||t.state=="resolving"||t.state=="downloading"||t.state=="converting";
        if(!live&&++terminal>200){beginRemoveRows({},i,i);m_tasks.removeAt(i);endRemoveRows();}else ++i;}
    rebuildTaskIndex();
}
void OnlineDownloadBridge::publishTask(bool structural){
    const auto row=m_taskIds.value(m_activeId,-1);if(row>=0){emit dataChanged(index(row),index(row));emit taskUpdated(m_tasks[row].key,taskData(m_tasks[row]));}
    if(structural){++m_taskRevision;emit tasksChanged();}emit changed();
}
void OnlineDownloadBridge::updateTask(bool immediate){if(immediate){m_progressTimer.stop();publishTask(true);}else if(!m_progressTimer.isActive())m_progressTimer.start();}
void OnlineDownloadBridge::enqueue(const QString &provider,const QVariantMap &song,const QString &quality){
    auto row=song;row["provider"]=provider;if(downloadedNow(provider,row))return;
    const auto previous=task(provider,row).value("state").toString();if(previous=="queued"||previous=="resolving"||previous=="downloading"||previous=="converting")return;
    const bool videoSource=isVideoDownload(provider,row);
    const bool video=videoSource&&m_library->setting("videoDownloadMode",0).toInt()==1;
    if(videoSource)row["_downloadVideo"]=video;
    if(provider=="bilibili")row["_downloadAudioQuality"]=m_library->setting("bilibili.audioQuality","high").toString();
    const auto path=destinationPath(row,video?"mp4":videoSource?"m4a":
        quality=="hires"||quality=="lossless"?"flac":"mp3");
    if(!path.isEmpty())enqueueTo(row,path,quality);
}
bool OnlineDownloadBridge::enqueueTo(const QVariantMap &song,const QString &path,const QString &quality,const QUrl &url,const QString &extension){
    const auto provider=song.value("provider").toString(),key=songKey(provider,song);
    if(downloadedNow(provider,song)||QFileInfo::exists(path)){m_status="已下载，已阻止重复下载";emit changed();return false;}
    for(const auto &t:m_tasks)if((t.key==key||t.path==QFileInfo(path).absoluteFilePath())&&(t.state=="queued"||t.id==m_activeId))return false;
    Task t;t.id=++m_nextId;t.song=song;t.song["_downloadTask"]=t.id;t.key=key;t.path=QFileInfo(path).absoluteFilePath();t.quality=quality;t.url=url;t.extension=extension;
    if(!t.song.contains("_requestedDownloadQuality"))t.song["_requestedDownloadQuality"]=quality;
    t.song["_autoConvert"]=m_library->setting("automaticDownloadConversion",true).toBool(true);
    t.song["_autoImport"]=downloadDirectoryLocked();
    beginInsertRows({},0,0);m_tasks.prepend(t);endInsertRows();pruneTasks();m_busy=true;++m_taskRevision;emit tasksChanged();emit changed();emit taskAdded();QTimer::singleShot(0,this,&OnlineDownloadBridge::startNext);return true;
}
void OnlineDownloadBridge::startNext(){
    if(m_activeId)return;
    for(int i=m_tasks.size()-1;i>=0;--i){
        if(m_tasks[i].state!="queued")continue;m_activeId=m_tasks[i].id;m_busy=true;m_cancelled=false;m_progress=0;
        const auto t=m_tasks[i];
        if(downloadedNow(t.song.value("provider").toString(),t.song)){complete({},"本地已有这首歌曲");return;}
        if(t.url.isEmpty()){m_tasks[i].state="resolving";m_status="正在获取下载资源…";updateTask();emit resolveRequested(t.song,t.quality);}
        else if(!startTransfer(t.song,t.url,t.extension,t.path))complete({},"无法开始下载");
        return;
    }
    m_busy=false;emit changed();
}
void OnlineDownloadBridge::chooseDestination(const QVariantMap &song,const QUrl &url,const QString &extension){
    const auto token=song.value("_downloadTask").toInt();
    if(token){if(token!=m_activeId)return;const auto t=activeTask();if(!t||t->state!="resolving")return;const auto path=t->path;if(!startTransfer(song,url,extension,path))complete({},"无法开始下载");return;}
    if(downloadedNow(song.value("provider").toString(),song))return;
    const auto path=destinationPath(song,extension);
    if(!path.isEmpty())downloadTo(song,url,extension,path);
}
void OnlineDownloadBridge::resolutionFailed(const QVariantMap &song,const QString &error){
    const auto id=song.value("_downloadTask").toInt();
    if(id&&id==m_activeId)complete({},error);
    else if(!id)emit downloadFailed(song.value("title").toString(),error);
}
bool OnlineDownloadBridge::downloadTo(const QVariantMap &song,const QUrl &url,const QString &extension,const QString &path){
    if(url.scheme()!="https"&&url.scheme()!="http")return false;return enqueueTo(song,path,{},url,extension);
}
bool OnlineDownloadBridge::startTransfer(const QVariantMap &song,const QUrl &url,const QString &extension,const QString &path){
    auto urls=mediaUrls(QVariantList{url});
    if(urls.isEmpty()||downloadedNow(song.value("provider").toString(),song)||QFileInfo::exists(path))return false;
    for(const auto &backup:mediaUrls(song.value("_downloadBackups")))if(!urls.contains(backup))urls.append(backup);
    m_song=song;
    m_autoConvert=song.value("_autoConvert",true).toBool();
    m_requested=QFileInfo(path).absoluteFilePath();
    m_key=songKey(song.value("provider").toString(),song);
    m_extension=extension;
    m_partial=m_requested+".relaxer-"+QUuid::createUuid().toString(QUuid::WithoutBraces)+".part";
    m_videoPartial.clear();
    if(auto *t=activeTask())t->state="downloading";
    m_busy=true;m_progress=0;m_status="正在下载…";updateTask();
    transferStream(urls,false);
    return true;
}

void OnlineDownloadBridge::transferStream(const QList<QUrl> &urls,bool video){
    if(urls.isEmpty()||m_cancelled){complete({},"没有可用的下载地址");return;}
    m_file=std::make_unique<QSaveFile>(video?m_videoPartial:m_partial);
    if(!m_file->open(QIODevice::WriteOnly)){complete({},"无法创建下载文件");return;}
    if(!video)m_prefix.clear();
    const auto provider=m_song.value("provider").toString();
    const auto referer=m_song.value("_downloadReferer").toByteArray();
    QNetworkRequest request(urls.first());
    request.setTransferTimeout(30000);
    request.setRawHeader("User-Agent","Mozilla/5.0");
    const QByteArray platformReferer=provider=="qq"?"https://y.qq.com/":provider=="kugou"?"https://www.kugou.com/":
        provider=="qishui"?"https://music.douyin.com/":"https://music.163.com/";
    request.setRawHeader("Referer",referer.isEmpty()?platformReferer:referer);
    auto *reply=m_network.get(request);
    m_reply=reply;
    const qint64 firstSize=video?QFileInfo(m_partial).size():0;
    const bool twoStreams=!m_song.value("_downloadVideoUrls").toList().isEmpty();
    if(auto *t=activeTask()){t->received=firstSize;t->total=0;}
    auto read=[this,reply,video,firstSize,twoStreams]{
        const auto bytes=reply->readAll();
        if(!video&&m_prefix.size()<32)m_prefix.append(bytes.left(32-m_prefix.size()));
        if(!m_file||m_file->write(bytes)!=bytes.size())return false;
        if(auto *t=activeTask()){
            t->received=firstSize+m_file->pos();
            const auto length=reply->header(QNetworkRequest::ContentLengthHeader).toLongLong();
            if(length>0)t->total=firstSize+length;
            auto progress=t->total>0?qMin(1.,double(t->received)/t->total):0;
            if(twoStreams)progress=video?.5+.5*progress:.5*progress;
            t->progress=m_progress=progress;
            updateTask(false);
        }
        return true;
    };
    connect(reply,&QNetworkReply::readyRead,this,[read,reply]{if(!read())reply->abort();});
    connect(reply,&QNetworkReply::finished,this,[this,reply,urls,video,read]{
        m_reply.clear();
        reply->deleteLater();
        const int status=reply->attribute(QNetworkRequest::HttpStatusCodeAttribute).toInt();
        if(m_cancelled){complete({},"已取消");return;}
        const auto expected=reply->header(QNetworkRequest::ContentLengthHeader).toLongLong();
        const auto range=reply->rawHeader("Content-Range").split('/');
        const bool entireRange=status==206&&expected>0&&range.size()==2&&range.last().toLongLong()==expected
            &&range.first()=="bytes 0-"+QByteArray::number(expected-1);
        const bool ok=reply->error()==QNetworkReply::NoError&&(status==200||entireRange)
            &&read()&&m_file->pos()>0&&(expected<=0||m_file->pos()==expected)&&m_file->commit();
        m_file.reset();
        if(!ok){
            if(urls.size()>1){transferStream(urls.mid(1),video);return;}
            if((status==401||status==403||status==404||status==206)&&retryLowerQuality(video))return;
            const auto error=status==401||status==403?"下载地址已失效或当前账号没有下载权限":
                status==206?"平台只返回了部分文件，无法保存完整资源":"下载未完成，请重试";
            complete({},error);
            return;
        }
        const auto videoUrls=mediaUrls(m_song.value("_downloadVideoUrls"));
        if(!video&&!videoUrls.isEmpty()){
            m_videoPartial=m_partial+".video";
            transferStream(videoUrls,true);
        }else if(isVideoDownload(m_song.value("provider").toString(),m_song)&&!m_song.value("_downloadVideo").toBool()){
            fetchCover();
        }else finishDownload();
    });
}

void OnlineDownloadBridge::fetchCover(){
    const auto cover=mediaUrls(QVariantList{m_song.value("cover",m_song.value("thumbnail"))});
    if(cover.isEmpty()){finishDownload();return;}
    m_status="正在获取封面…";
    if(auto *t=activeTask())t->state="converting";
    updateTask();
    QNetworkRequest request(cover.first());
    request.setTransferTimeout(10000);
    request.setRawHeader("Referer",m_song.value("_downloadReferer").toByteArray());
    auto *reply=m_network.get(request);
    m_reply=reply;
    constexpr qint64 maximumCoverSize=8*1024*1024;
    reply->setReadBufferSize(maximumCoverSize+1);
    connect(reply,&QNetworkReply::readyRead,this,[reply]{
        if(reply->bytesAvailable()>maximumCoverSize)reply->abort();
    });
    connect(reply,&QNetworkReply::finished,this,[this,reply]{
        m_reply.clear();
        reply->deleteLater();
        if(m_cancelled){complete({},"已取消");return;}
        finishDownload(reply->error()==QNetworkReply::NoError?reply->readAll():QByteArray{});
    });
}

void OnlineDownloadBridge::finishDownload(const QByteArray &cover){
    if(auto *t=activeTask())t->state="converting";
    m_status="正在处理下载文件…";
    updateTask();
    const auto source=m_partial, video=m_videoPartial, base=outputBase(m_requested);
    const auto prefix=m_prefix;
    const auto song=m_song;
    const auto provider=song.value("provider").toString();
    const auto extension=m_extension;
    const auto autoConvert=m_autoConvert;
    m_worker=QThread::create([this,source,video,prefix,base,song,provider,extension,autoConvert,cover]{
        auto privateFormat=privateAudioFormat(prefix,"file."+extension);
        const auto format=publicAudioFormat(prefix);
        const auto key=song.value("_downloadKey").toString();
        NcmRestoreResult result;
        bool tryLowerQuality=false;
        qint64 mp3BitRate=0;
        const auto validate=[&](const QString &path){
            if(!song.value("_downloadCheckDuration").toBool())return QString{};
            return validateDownloadedAudio(path,song.value("duration").toLongLong(),
                song.value("_downloadLossless").toBool(),&tryLowerQuality,&mp3BitRate);
        };
        if(isVideoDownload(provider,song)){
            QImage image;
            QBuffer data;
            data.setData(cover);
            if(data.open(QIODevice::ReadOnly)){
                QImageReader reader(&data);
                const auto size=reader.size();
                if(size.isValid()&&qint64(size.width())*size.height()<=16000000)image=reader.read();
            }
            result.error=validate(source);
            if(result.error.isEmpty())
                result=remuxDownloadedMedia(source,video,base,song.value("_downloadVideo").toBool(),image,song);
            privateFormat.clear();
        }else{
            if(format=="m4a"&&(!key.isEmpty()||isEncryptedDownload(source)))
                privateFormat=provider=="qishui"?QString("qishui"):QString("protected");
            else if(!format.isEmpty())privateFormat.clear();
            if(!privateFormat.isEmpty()){
                if(privateFormat=="protected")result.error="此下载返回了暂不支持的加密媒体";
                else if(autoConvert)result=restorePrivateAudio(source,base,privateFormat,key);
                if(result.path.isEmpty()&&privateFormat!="protected"&&!QThread::currentThread()->isInterruptionRequested()){
                    const auto target=base+"."+privateFormat;
                    if(QFile::rename(source,target))result.path=target;
                    else result.error="无法保存私有文件，输出路径可能已存在";
                }else if(!result.path.isEmpty()){
                    privateFormat.clear();
                    result.error=validate(result.path);
                    if(!result.error.isEmpty()){
                        QFile::remove(result.path);
                        result.path.clear();
                    }
                }
            }else if(format.isEmpty())result.error="下载内容不是支持的音频格式";
            else{
                result.error=validate(source);
                if(result.error.isEmpty()){
                    if(QFile::rename(source,base+"."+format))result.path=base+"."+format;
                    else result.error="无法保存下载文件，输出路径可能已存在";
                }
            }
        }
        QMetaObject::invokeMethod(this,[this,result,privateFormat,tryLowerQuality,mp3BitRate]{
            if(tryLowerQuality&&retryLowerQuality())return;
            complete(result.path,result.error,result.path.isEmpty()?QString():privateFormat,mp3BitRate);
        },Qt::QueuedConnection);
    });
    connect(m_worker,&QThread::finished,m_worker,&QObject::deleteLater);
    m_worker->start();
}

bool OnlineDownloadBridge::retryLowerQuality(bool video)
{
    auto *task=activeTask();
    if(!task||m_cancelled||!task->url.isEmpty())return false;
    const auto provider=task->song.value("provider").toString();
    QString lower;
    if(provider=="bilibili"){
        const auto audio=m_song.value("_nextDownloadAudioQuality").toString();
        if(!video&&!audio.isEmpty()){
            task->song["_downloadAudioQuality"]=audio;
            lower=m_song.value("_downloadQuality").toString();
        }else lower=m_song.value("_nextDownloadVideoQuality").toString();
    }else if(isVideoDownload(provider,task->song))lower=m_song.value("_nextDownloadVideoQuality").toString();
    else lower=lowerOnlineQuality(m_song.value("_downloadQuality").toString());
    if(lower.isEmpty())return false;
    if(!m_partial.isEmpty())QFile::remove(m_partial);
    if(!m_videoPartial.isEmpty())QFile::remove(m_videoPartial);
    m_partial.clear();
    m_videoPartial.clear();
    task->quality=lower;
    task->state="resolving";
    task->received=task->total=0;
    task->progress=m_progress=0;
    m_status="正在获取其他可用音质的完整资源…";
    const auto song=task->song;
    updateTask();
    emit resolveRequested(song,lower);
    return true;
}

void OnlineDownloadBridge::setDownloadImportState(const QString &key,const QString &state,const QString &error)
{
    const auto row=m_taskRows.value(key,-1);
    if(row<0||m_tasks[row].state!="completed")return;
    auto &task=m_tasks[row];
    task.importState=state;
    task.error=error;
    emit dataChanged(index(row),index(row));
    emit taskUpdated(key,taskData(task));
}

void OnlineDownloadBridge::registerDownload(const QString &key,const QString &path,const QVariantMap &song,bool importPending){
    auto record=fileRecord(path,song);
    record["importPending"]=importPending;
    m_downloads.insert(key,record);
    if(!m_pendingConversions.take(key).isUndefined())
        m_library->setSettings({{"online.downloads",m_downloads},{"online.pendingConversions",m_pendingConversions}});
    else m_library->setSetting("online.downloads",m_downloads);
    m_favoriteImportAttempts.remove(key);
    m_known.clear();
    m_downloadIndex.reset();
    ++m_detectRevision;
    ++m_revision;
    emit downloadsChanged();
    emit downloaded(path);
}

void OnlineDownloadBridge::complete(const QString &savedPath,const QString &error,const QString &privateFormat,qint64 mp3BitRate){
    const auto path=m_cancelled?QString():savedPath;
    const auto *task=activeTask();
    const bool autoImport=task&&task->song.value("_autoImport").toBool();
    if(m_cancelled&&!savedPath.isEmpty())QFile::remove(savedPath);
    m_file.reset();
    if(!m_partial.isEmpty())QFile::remove(m_partial);
    if(!m_videoPartial.isEmpty())QFile::remove(m_videoPartial);
    m_partial.clear();m_videoPartial.clear();
    m_busy=false;m_progress=path.isEmpty()?0:1;
    if(!path.isEmpty()&&!privateFormat.isEmpty()){
        auto record=fileRecord(path,m_song);
        record["format"]=privateFormat;
#ifdef Q_OS_WIN
        const auto key=m_song.value("_downloadKey").toString().toUtf8();
        if(!key.isEmpty())record["key"]=QString::fromLatin1(MusicCookieJar::protect(key,false).toBase64());
#endif
        m_pendingConversions.insert(m_key,record);
        m_library->setSetting("online.pendingConversions",m_pendingConversions);
        m_status=error.isEmpty()?"已下载，待转换":error;
        ++m_revision;
        emit downloadsChanged();
        emit conversionsChanged();
    }else if(!path.isEmpty()){
        m_status="已下载："+QFileInfo(path).fileName();
        registerDownload(m_key,path,m_song,autoImport);
    }else m_status=m_cancelled?"已取消":error.isEmpty()?"下载未完成":error;
    if(auto *t=activeTask()){
        t->state=m_cancelled?"cancelled":path.isEmpty()?"failed":privateFormat.isEmpty()?"completed":"needsConversion";
        t->error=path.isEmpty()?m_status:error;
        if(t->state=="completed"&&autoImport)t->importState="pending";
        const auto actual=m_song.value("_downloadQuality").toString();
        const auto requested=t->song.value("_requestedDownloadQuality").toString();
        const auto provider=t->song.value("provider").toString();
        if(t->state=="completed"&&provider=="netease"&&isVideoDownload(provider,t->song)){
            if(t->song.value("_downloadVideo").toBool()&&!actual.isEmpty())t->qualityNote=actual+"P";
        }else if(t->state=="completed"&&provider!="bilibili"){
            if(mp3BitRate>0)t->qualityNote=QString("MP3 %1 kbps").arg((mp3BitRate+500)/1000);
            else if(QFileInfo(path).suffix()=="mp3")t->qualityNote="MP3";
            else if(!requested.isEmpty()&&!actual.isEmpty()&&actual!=requested)
                t->qualityNote="已切换至"+downloadQualityLabel(actual)+"档";
        }
        t->progress=m_progress;
        if(!path.isEmpty()){t->received=QFileInfo(path).size();t->total=t->received;}
    }
    if(!m_cancelled&&(path.isEmpty()||!error.isEmpty())){
        const auto *failedTask=activeTask();
        emit downloadFailed(failedTask?failedTask->song.value("title").toString():m_song.value("title").toString(),m_status);
    }
    m_song.clear();
    m_busy=false;
    for(const auto &t:m_tasks)if(t.state=="queued"){m_busy=true;break;}
    updateTask();m_activeId=0;pruneTasks();QTimer::singleShot(0,this,&OnlineDownloadBridge::startNext);
}

void OnlineDownloadBridge::cancelTask(int id){
    if(id==m_activeId){cancel();return;}for(int i=0;i<m_tasks.size();++i)if(m_tasks[i].id==id&&m_tasks[i].state=="queued"){m_tasks[i].state="cancelled";emit dataChanged(index(i),index(i));++m_taskRevision;pruneTasks();emit tasksChanged();return;}
}
void OnlineDownloadBridge::cancel(){m_cancelled=true;if(m_reply)m_reply->abort();else if(auto *t=activeTask();t&&t->state=="resolving")complete({},"已取消");else if(m_worker&&m_worker->isRunning())m_worker->requestInterruption();}
}
