#include "ui-bridge/qml-shell.h"
#include "ui-bridge/additional-music-bridge.h"
#include <QFile>
#include <QJsonDocument>
#include <QQuickItem>
#include <QQmlEngine>
#include <QQmlContext>
#include <QNetworkReply>
#include <QTemporaryDir>
#include <QScopeGuard>
#include <QTest>
#include <cstring>
#include <functional>

using namespace relaxer;
class TransferTests final : public QObject {
    Q_OBJECT
private slots:
    void qishuiPlaylistTransferFromDesktopUi();
};
namespace {
class Reply final:public QNetworkReply {
    QByteArray m_bytes;qsizetype m_offset=0;bool m_done=false;
public:
    Reply(const QNetworkRequest &r,const QByteArray &data,QObject *parent,int delay=0):QNetworkReply(parent),m_bytes(data){
        setRequest(r);setUrl(r.url());setAttribute(QNetworkRequest::HttpStatusCodeAttribute,200);open(QIODevice::ReadOnly);
        QTimer::singleShot(delay,this,[this]{if(m_done)return;m_done=true;setFinished(true);emit readyRead();emit finished();});
    }
    void abort()override{if(m_done)return;m_done=true;setError(OperationCanceledError,"mock cancelled");setFinished(true);emit finished();}
    qint64 bytesAvailable()const override{return m_bytes.size()-m_offset+QNetworkReply::bytesAvailable();}
    qint64 readData(char *data,qint64 max)override{const auto size=qMin(max,qint64(m_bytes.size()-m_offset));if(size<=0)return -1;memcpy(data,m_bytes.constData()+m_offset,size);m_offset+=size;return size;}
};
class Transport final:public QNetworkAccessManager {
public:
    QList<QByteArray> responses;QStringList paths;QList<QUrl> urls;QList<bool> http2;
    QList<QByteArray> forms;
    std::function<QByteArray(const QNetworkRequest &)> respond;std::function<int(const QNetworkRequest &)> delay;
    QNetworkReply *createRequest(Operation,const QNetworkRequest &r,QIODevice *outgoing)override{
        forms.append(outgoing?outgoing->peek(outgoing->bytesAvailable()):QByteArray{});
        paths.append(r.url().path());urls.append(r.url());http2.append(r.attribute(QNetworkRequest::Http2AllowedAttribute,true).toBool());return new Reply(r,respond?respond(r):responses.isEmpty()?QByteArray("{}"):responses.takeFirst(),this,delay?delay(r):0);
    }
};
QQuickItem *visual(QQuickItem *root,const QString &name){if(root->objectName()==name)return root;for(auto *child:root->childItems())if(auto *item=visual(child,name))return item;return nullptr;}
}
void TransferTests::qishuiPlaylistTransferFromDesktopUi(){
    QVariantMap hidden{{"provider","qishui"},{"id","7714189045069498420"},{"title","First"},
        {"stream","SENSITIVE-STREAM"},{"requiresSubscription",true},{"session","SENSITIVE-SESSION"}};
    auto first=AdditionalMusicBridge::playlistTransfer("Test",QVariantList{hidden,hidden});
    QVERIFY(!first.contains("SENSITIVE")&&!first.contains("requiresSubscription"));
    const auto rows=QJsonDocument::fromJson(first).object().value("tracks").toArray();
    QCOMPARE(rows.size(),1);
    QCOMPARE(rows.first().toObject().size(),4);
    auto invalid=hidden;invalid["provider"]="kugou";
    QVERIFY(AdditionalMusicBridge::playlistTransfer("Test",QVariantList{hidden,invalid}).isEmpty());
    invalid=hidden;invalid["id"]="7714189045069498420x";
    QVERIFY(AdditionalMusicBridge::playlistTransfer("Test",QVariantList{invalid}).isEmpty());
    invalid=hidden;invalid["title"]=QString(239,QChar('a'))+QString::fromUtf8("🎵");
    const auto safeTitle=QJsonDocument::fromJson(AdditionalMusicBridge::playlistTransfer("Test",QVariantList{invalid}))
        .object().value("tracks").toArray().first().toObject().value("title").toString();
    QCOMPARE(safeTitle.size(),239);

    QTemporaryDir dir;Library library(dir.filePath("data"));QVERIFY(library.open());
    QmlShell shell(&library,nullptr,true);QVERIFY(shell.load());
    Transport transport;
    transport.respond=[](const QNetworkRequest &r)->QByteArray{
        if(r.url().path().endsWith("/client/token/get/"))return R"({"err_no":0,"client_token":"synthetic-guest"})";
        if(r.url().path().contains("playlist"))return R"JSON({"status_code":0,"playlist":{"id":"7111111111111111111","name":"汽水传输验收","count_tracks":2},"tracks":[{"id":"6716961204960512001","name":"Like That","duration_ms":196192,"artists":[{"name":"Rytmeklubben"}],"album":{"name":"Like That"},"token":"SENSITIVE-CREDENTIAL"},{"id":"7714189045069498420","name":"LET GO","duration_ms":200168,"artists":[{"name":"王一博"}],"album":{"name":"LET GO"}},{"id":"6716961204960512001","name":"Duplicate","duration_ms":196192} ]})JSON";
        return "{}";
    };
    AdditionalMusicBridge soda(AdditionalMusicBridge::Qishui,&library,shell.facade(),shell.lyricsModel(),
                                shell.onlineArtworkCache(),nullptr,&transport);
    auto *context=QQmlEngine::contextForObject(shell.window())->engine()->rootContext();
    auto *original=context->contextProperty("sodaMusic").value<QObject *>();
    context->setContextProperty("sodaMusic",&soda);
    const auto restore=qScopeGuard([&]{context->setContextProperty("sodaMusic",original);});
    QVERIFY(shell.appBridge()->navigate(4));
    auto *root=shell.window()->contentItem();
    QTRY_VERIFY(visual(root,"discoverPage"));
    auto *page=visual(root,"discoverPage");
    QVERIFY(QMetaObject::invokeMethod(page,"chooseSource",Q_ARG(QVariant,2)));
    const QString id="7111111111111111111";
    QVERIFY(QMetaObject::invokeMethod(page,"showPage",Q_ARG(QVariant,QStringLiteral("playlist")),Q_ARG(QVariant,id),Q_ARG(QVariant,false)));
    QVERIFY2(QTest::qWaitFor([&]{return soda.songs().size()==2;},7000),qPrintable(soda.status()+": "+transport.paths.join(", ")));
    QTRY_VERIFY(visual(root,"qishuiExportPlaylist")&&visual(root,"qishuiExportPlaylist")->isVisible());
    const auto count=transport.paths.size();
    QVERIFY(!soda.exportPlaylistTransfer("stale",QUrl::fromLocalFile(dir.filePath("stale.json"))).isEmpty());
    QVERIFY(!soda.exportPlaylistTransfer(id,QUrl("https://example.test/out.json")).isEmpty());
    auto *button=visual(root,"qishuiExportPlaylist");
    auto *dialog=shell.window()->findChild<QObject *>("qishuiExportDialog");
    if(!dialog)dialog=page->findChild<QObject *>("qishuiExportDialog");
    QVERIFY(dialog);
    // The offscreen fixture uses Qt Quick's dialog instead of the Windows modal prompt.
    QVERIFY(dialog->setProperty("options",8));
    QVERIFY(QMetaObject::invokeMethod(button,"clicked"));
    QCOMPARE(dialog->property("playlistId").toString(),id);
    QTRY_VERIFY(dialog->property("visible").toBool());
    const auto target=dir.filePath("transfer.json");
    QVERIFY(dialog->setProperty("selectedFile",QUrl::fromLocalFile(target)));
    // Supply the selected path at the native dialog boundary; the application's
    // actual button and accepted handler perform the rest of the export.
    QVERIFY(QMetaObject::invokeMethod(dialog,"accepted"));
    QTRY_VERIFY(QFile::exists(target));
    QCOMPARE(transport.paths.size(),count);
    QFile file(target);QVERIFY(file.open(QIODevice::ReadOnly));
    const auto bytes=file.readAll();
    QVERIFY(!bytes.contains("SENSITIVE")&&!bytes.contains(id.toUtf8()));
    const auto object=QJsonDocument::fromJson(bytes).object();
    QCOMPARE(object.value("name").toString(),QStringLiteral("汽水传输验收"));
    const auto tracks=object.value("tracks").toArray();
    QCOMPARE(tracks.size(),2);
    QCOMPARE(tracks.at(0).toObject().value("id").toString(),QString("6716961204960512001"));
    QCOMPARE(tracks.at(1).toObject().value("id").toString(),QString("7714189045069498420"));
    const auto evidence=qEnvironmentVariable("RELAXER_TRANSFER_TEST_OUTPUT");
    if(!evidence.isEmpty()){
        QFile out(evidence);QVERIFY(out.open(QIODevice::WriteOnly|QIODevice::NewOnly));
        QCOMPARE(out.write(bytes),bytes.size());
    }
    QVERIFY(QMetaObject::invokeMethod(dialog,"close"));
    QVERIFY(shell.shutdown());
}


QTEST_MAIN(TransferTests)
#include "qishui-transfer-tests.moc"
