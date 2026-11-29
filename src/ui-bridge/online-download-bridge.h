#pragma once
#include "library.h"
#include <QNetworkAccessManager>
#include <QPointer>
#include <QSaveFile>
#include <QThread>
#include <QVariantMap>
#include <QJsonObject>
#include <QAbstractListModel>
#include <memory>
#include <QCache>
#include <QTimer>
#include <QThreadPool>
#include <QQueue>
#include "online-track-matcher.h"
namespace relaxer {
class ImportCoordinator;
class OnlineDownloadBridge final:public QAbstractListModel {
    Q_OBJECT
    Q_PROPERTY(bool busy READ busy NOTIFY changed)
    Q_PROPERTY(QString status READ status NOTIFY changed)
    Q_PROPERTY(double progress READ progress NOTIFY changed)
    Q_PROPERTY(int revision READ revision NOTIFY downloadsChanged)
    Q_PROPERTY(int taskRevision READ taskRevision NOTIFY tasksChanged)
    Q_PROPERTY(int count READ rowCount NOTIFY tasksChanged)
    Q_PROPERTY(QString musicDirectory READ musicDirectory NOTIFY musicDirectoryChanged)
    Q_PROPERTY(QString downloadDirectory READ downloadDirectory NOTIFY downloadDirectoryChanged)
    Q_PROPERTY(bool downloadDirectoryLocked READ downloadDirectoryLocked NOTIFY downloadDirectoryChanged)
    Q_PROPERTY(bool conversionBusy READ conversionBusy NOTIFY conversionsChanged)
    Q_PROPERTY(QVariantList pendingConversions READ pendingConversions NOTIFY conversionsChanged)
    Q_PROPERTY(QVariantList conversionResults READ conversionResults NOTIFY conversionsChanged)
public:
    explicit OnlineDownloadBridge(Library *library,QObject *parent=nullptr);
    ~OnlineDownloadBridge() override;
    bool busy() const{return m_busy;}
    QString status() const{return m_status;}
    double progress() const{return m_progress;}
    int revision() const{return m_revision;}
    int taskRevision() const{return m_taskRevision;}
    QString downloadDirectory() const;
    QString musicDirectory() const;
    bool downloadDirectoryLocked() const;
    bool conversionBusy() const{return m_conversionBusy;}
    QVariantList pendingConversions() const;
    QVariantList conversionResults() const{return m_conversionResults;}
    Q_INVOKABLE bool openDownloadDirectory();
    Q_INVOKABLE bool openMusicDirectory();
    Q_INVOKABLE QUrl directoryUrl(bool music) const;
    Q_INVOKABLE bool setMusicDirectory(const QUrl &folder);
    Q_INVOKABLE bool setDownloadDirectory(const QUrl &folder);
    Q_INVOKABLE QVariantMap conversionFileInfo(const QUrl &file) const;
    Q_INVOKABLE void convertFiles(const QList<QUrl> &files, const QUrl &outputFolder,
                                  const QString &key, bool importOutput);
    int rowCount(const QModelIndex &parent={}) const override{return parent.isValid()?0:m_tasks.size();}
    QVariant data(const QModelIndex &index,int role) const override;
    QHash<int,QByteArray> roleNames() const override;
    Q_INVOKABLE QString taskKey(const QString &provider,const QVariantMap &song)const{return songKey(provider,song);}
    Q_INVOKABLE QVariantMap task(const QString &provider,const QVariantMap &song) const;
    Q_INVOKABLE void enqueue(const QString &provider,const QVariantMap &song,const QString &quality);
    bool enqueueTo(const QVariantMap &song,const QString &path,const QString &quality={},const QUrl &url={},const QString &extension={});
    Q_INVOKABLE void cancelTask(int taskId);
    Q_INVOKABLE bool isDownloaded(const QString &provider,const QVariantMap &song);
    Q_INVOKABLE void cancel();
    void chooseDestination(const QVariantMap &song,const QUrl &url,const QString &extension);
    bool downloadTo(const QVariantMap &song,const QUrl &url,const QString &extension,const QString &path);
    void resolutionFailed(const QVariantMap &song,const QString &error);
    void attachFavoriteImporter(ImportCoordinator *coordinator);
signals:
    void changed();
    void downloadsChanged();
    void tasksChanged();
    void taskAdded();
    void taskUpdated(const QString &key,const QVariantMap &task);
    void resolveRequested(const QVariantMap &song,const QString &quality);
    void downloaded(const QString &path);
    void downloadFailed(const QString &title,const QString &error);
    void downloadDirectoryChanged();
    void musicDirectoryChanged();
    void favoriteImportFailed(const QString &message);
    void conversionsChanged();
private:
    Library *m_library;QNetworkAccessManager m_network;QPointer<QNetworkReply> m_reply;QPointer<QThread> m_worker;
    std::unique_ptr<QSaveFile> m_file;
    QString m_partial,m_videoPartial,m_requested,m_status,m_key,m_extension;
    QByteArray m_prefix;
    bool m_autoConvert=true;
    QJsonObject m_pendingConversions;
    QPointer<QThread> m_conversionWorker;
    bool m_conversionBusy=false;
    QVariantList m_conversionResults;
    bool m_busy=false;double m_progress=0;int m_revision=0;QJsonObject m_downloads;QVariantMap m_song;struct Known {QString path;qint64 checked=0;};QCache<QString,Known> m_known{2048};
    struct Task {int id=0;QVariantMap song;QString key,path,quality,extension,state="queued",error,importState,qualityNote;QUrl url;qint64 received=0,total=0;double progress=0;};
    QVector<Task> m_tasks;int m_nextId=0,m_activeId=0,m_taskRevision=0;bool m_cancelled=false;
    QString songKey(const QString &provider,const QVariantMap &song) const;
    QString destinationPath(const QVariantMap &song,const QString &extension);
    Task *activeTask();
    QVariantMap taskData(const Task &task) const;
    QHash<QString,int> m_taskRows;QHash<int,int> m_taskIds;
    QTimer m_progressTimer,m_detectTimer;QThreadPool m_detectPool;bool m_detecting=false;quint64 m_detectRevision=0;
    QHash<QString,QVariantMap> m_detectQueue;std::shared_ptr<const OnlineTrackIndex> m_downloadIndex;
    QPointer<ImportCoordinator> m_favoriteImporter;
    QTimer m_favoriteImportTimer;
    QHash<QString,QString> m_favoriteImportAttempts;
    quint64 m_favoriteImportTask=0;
    qint64 m_favoriteImportTrack=0;
    QString m_favoriteImportKey;
    QQueue<QString> m_importQueue;
    void importNextFavoriteDownload();
    void detectPending();void rebuildTaskIndex();void pruneTasks();void publishTask(bool structural);
    bool downloadedNow(const QString &provider,const QVariantMap &song);
    std::shared_ptr<const OnlineTrackIndex> downloadIndex();
    void updateTask(bool immediate=true);
    void startNext();
    bool startTransfer(const QVariantMap &song,const QUrl &url,const QString &extension,const QString &path);
    void transferStream(const QList<QUrl> &urls, bool video);
    void fetchCover();
    void finishDownload(const QByteArray &cover={});
    void setDownloadImportState(const QString &key,const QString &state,const QString &error={});
    void registerDownload(const QString &key, const QString &path, const QVariantMap &song, bool importPending=false);
    bool retryLowerQuality(bool video=false);
    void complete(const QString &path,const QString &error={},const QString &privateFormat={},qint64 mp3BitRate=0);
};
}
