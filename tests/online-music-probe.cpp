#include "c4c5-ui-fixture.h"
#include <QSignalSpy>
#include <QJsonArray>
#include <QBuffer>
#include <QImageReader>
#include <QPainter>
#include <QProcess>
#include <QQmlComponent>
#include <QQmlContext>
#include "online-track-matcher.h"
#include "ncm-restore.h"
#include "importer.h"
#include "ui-bridge/private-audio.h"
#include "ui-bridge/online-recommendation.h"
using namespace c4c5_fixture;
static bool chooseOnlineSource(QQuickWindow *window,int index){auto *page=visual(window->contentItem(),"discoverPage");return page&&QMetaObject::invokeMethod(page,"chooseSource",Q_ARG(QVariant,index));}

class OnlineMusicProbe final:public QObject {
    Q_OBJECT
private slots:
    void savedAiConfigurationRestoresSilentlyAndReportsOnlyProblems(){
        Fixture f;QVERIFY(f.ok);
        const auto makeRuntime=[&]{auto credentials=std::make_unique<FakeCredentialStore>();credentials->store("deepseek","test-only-fake-key",nullptr);return std::make_unique<AiRuntime>(&f.library,DeepSeekProvider::MockEndpoint{f.http.baseUrl()},std::move(credentials));};
        auto restored=makeRuntime();QVERIFY(!restored->validateConfiguration(restored->configuration().defaults).isEmpty());
        QSignalSpy problems(restored.get(),&AiRuntime::startupConfigurationFailed),catalog(restored.get(),&AiRuntime::modelCatalogFinished);
        f.http.enqueue(R"({"object":"list","data":[{"id":"deepseek-flash","context_window":32768,"max_output_tokens":8192,"input_modalities":["text"],"output_modalities":["text"],"effort":{"supported_levels":["low","high","max"],"default_level":"low"}}]})");
        restored->restoreSavedConfiguration();QTRY_COMPARE(catalog.count(),1);QVERIFY2(problems.isEmpty(),qPrintable(problems.isEmpty()?QString():problems.first().first().toString()));QVERIFY(restored->validateConfiguration(restored->configuration().defaults).isEmpty());
        QCOMPARE(restored->configuration().defaults.modelId,QString("deepseek-flash"));restored->restoreSavedConfiguration();QTest::qWait(30);QCOMPARE(f.http.requestCount(),1);
        auto failed=makeRuntime();QSignalSpy failedProblems(failed.get(),&AiRuntime::startupConfigurationFailed);f.http.enqueue(R"({"error":{"message":"Test credential rejected"}})",401);
        failed->restoreSavedConfiguration();QTRY_COMPARE(failedProblems.count(),1);QCOMPARE(f.http.requestCount(),2);
        AiRuntime missing(&f.library,DeepSeekProvider::MockEndpoint{f.http.baseUrl()},std::make_unique<FakeCredentialStore>());QSignalSpy missingProblems(&missing,&AiRuntime::startupConfigurationFailed);missing.restoreSavedConfiguration();QCOMPARE(missingProblems.count(),1);QCOMPARE(f.http.requestCount(),2);
    }
    void recommendationInputAndOutputFitTheSelectedModel(){
        QVector<Track> tracks;QVariantList songs;
        for(int i=0;i<300;++i){Track t;t.title=QString(300,QChar(0x6b4c));t.artist=QString(300,QChar(0x624b));t.album=t.title;t.favorite=i%2;t.heard=i*10000;tracks.append(t);songs.append(QVariantMap{{"id",QString::number(i+1)},{"title",t.title},{"artist",t.artist},{"album",t.album}});}
        for(const qint64 context:{4096,8192,32768}){
            auto model=confirmedFlash(context);model.capabilities.maxOutputTokens=1024;
            const auto request=recommendationRequest({"deepseek","deepseek-flash",true,"max"},model,tracks,songs);QVERIFY(!request.messages.isEmpty());QVERIFY(request.maxTokens<=1024);QVERIFY(!request.thinkingEnabled);
            qint64 bytes=128;for(const auto &message:request.messages)bytes+=message.toObject().value("content").toString().toUtf8().size();QVERIFY(bytes+request.maxTokens+256<=context);
            const auto data=QJsonDocument::fromJson(request.messages[1].toObject().value("content").toString().toUtf8()).object();QVERIFY(data.value("candidates").toArray().size()>=10);QVERIFY(data.value("candidates").toArray().size()<=80);QVERIFY(request.messages[0].toObject().value("content").toString().contains("10首"));
        }
    }
    void publicSearchCategoriesAndCollectionTracks(){
        if(!qEnvironmentVariableIsSet("RELAXER_SEARCH_CATEGORIES_PROBE"))QSKIP("Focused public search check is opt-in");
        Fixture f;QVERIFY(f.ok);
        const QStringList kinds{"search","search-artists","search-albums","search-playlists"};
        for(auto *service:{static_cast<QObject *>(f.shell->onlineMusicBridge()),static_cast<QObject *>(f.shell->qqMusicBridge())}){
            for(int category=0;category<4;++category){
                QVERIFY(QMetaObject::invokeMethod(service,"showPage",Q_ARG(QString,kinds[category]),Q_ARG(QString,QString("周杰伦")),Q_ARG(bool,false)));
                QVERIFY2(QTest::qWaitFor([&]{return !service->property("catalogLoading").toBool()&&!service->property("busy").toBool();},25000),qPrintable(service->property("status").toString()));
                const auto results=service->property(category?"searchResults":"songs").toList();qInfo()<<service->metaObject()->className()<<kinds[category]<<results.size()<<service->property("status").toString();QVERIFY(!results.isEmpty());
                if(category==1||category==2){const auto row=results.first().toMap();QVERIFY(!row.value("id").toString().isEmpty());QVERIFY(!row.value("name").toString().isEmpty());QVERIFY(!row.value("cover").toString().isEmpty());
                    QVERIFY(QMetaObject::invokeMethod(service,"showPage",Q_ARG(QString,row.value("kind").toString()),Q_ARG(QString,row.value("id").toString()),Q_ARG(bool,false)));
                    QVERIFY2(QTest::qWaitFor([&]{return !service->property("catalogLoading").toBool()&&!service->property("busy").toBool();},25000),qPrintable(service->property("status").toString()));
                    qInfo()<<"collection tracks"<<service->property("songs").toList().size()<<service->property("status").toString();QVERIFY(!service->property("songs").toList().isEmpty());
                }
            }
        }
    }
    void downloadsUseTheDefaultFolderWithoutChoosingAFile(){
        Fixture f;QVERIFY(f.ok);QVERIFY(f.shell->settingsBridge()->setPreference("automaticDownloadImport",false));auto *downloads=f.shell->onlineDownloadBridge();QCOMPARE(downloads->downloadDirectory(),QDir(f.library.root()).filePath("Downloads"));
        QObject::disconnect(downloads,&OnlineDownloadBridge::resolveRequested,nullptr,nullptr);TranslationHttpMock server;QVERIFY(server.listen());QSignalSpy completed(downloads,&OnlineDownloadBridge::downloaded);
        connect(downloads,&OnlineDownloadBridge::resolveRequested,downloads,[&](const QVariantMap &song,const QString &){downloads->chooseDestination(song,server.baseUrl().resolved(QUrl("/audio")),"flac");});
        const QByteArray flac("fLaCfixture"),mp3("ID3fixture");server.enqueue(flac);QVariantMap first{{"id","8101"},{"title","Default FLAC"},{"artist","Fixture"}};downloads->enqueue("netease",first,"hires");QVERIFY(downloads->busy());QTRY_COMPARE(completed.count(),1);
        auto saved=completed.first().first().toString();QCOMPARE(QFileInfo(saved).absolutePath(),downloads->downloadDirectory());QCOMPARE(QFileInfo(saved).suffix(),QString("flac"));QFile file(saved);QVERIFY(file.open(QIODevice::ReadOnly));QCOMPARE(file.readAll(),flac);file.close();
        server.enqueue(mp3);QVariantMap second{{"provider","qq"},{"id","8102"},{"mid","default-mp3"},{"title","Default MP3"},{"artist","Fixture"}};downloads->chooseDestination(second,server.baseUrl().resolved(QUrl("/audio")),"mp3");QTRY_COMPARE(completed.count(),2);saved=completed.last().first().toString();QCOMPARE(QFileInfo(saved).absolutePath(),downloads->downloadDirectory());QFile secondFile(saved);QVERIFY(secondFile.open(QIODevice::ReadOnly));QCOMPARE(secondFile.readAll(),mp3);secondFile.close();
        const auto count=downloads->rowCount();downloads->enqueue("netease",first,"hires");QCOMPARE(downloads->rowCount(),count);QCOMPARE(server.requestCount(),2);
        auto *w=f.shell->window();w->showNormal();QVERIFY(f.shell->appBridge()->navigate(3));const auto folder=qEnvironmentVariable("RELAXER_HEADER_SCREENSHOTS");if(!folder.isEmpty())QDir().mkpath(folder);
        for(const auto size:{QSize(1240,790),QSize(414,790)}){
            w->resize(size);QTest::qWait(400);auto *root=w->contentItem();auto *path=visual(root,"downloadDirectoryText"),*open=visual(root,"openDownloadDirectory"),*local=visual(root,"openDataRoot");
            auto *change=visual(root,"changeDownloadDirectory"),*changeLocal=visual(root,"changeMusicDirectory");
            QVERIFY(path&&open&&local&&change&&changeLocal);
            QCOMPARE(path->property("text").toString(),downloads->downloadDirectory());
            QCOMPARE(open->property("text").toString(),QString("打开"));
            QCOMPARE(local->property("text").toString(),QString("打开"));
            QCOMPARE(change->property("text").toString(),QString("更改"));
            QCOMPARE(changeLocal->property("text").toString(),QString("更改"));
            const auto p=path->mapRectToScene(path->boundingRect()),b=open->mapRectToScene(open->boundingRect()),l=local->mapRectToScene(local->boundingRect());
            const auto c=change->mapRectToScene(change->boundingRect()),lc=changeLocal->mapRectToScene(changeLocal->boundingRect());
            QVERIFY(b.right()<c.left()&&l.right()<lc.left());
            QCOMPARE(b.center().y(),c.center().y());
            QCOMPARE(l.center().y(),lc.center().y());
            if(path->parentItem()->width()>=420){
                QVERIFY(qAbs(p.center().y()-b.center().y())<1);
                QVERIFY(p.right()<b.left());
            }else QVERIFY(p.bottom()<=b.top()+1);
            QVERIFY(qAbs(b.right()-l.right())<1);
            QVERIFY(b.top()>l.bottom());QVERIFY(p.width()>0);
            if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath(size.width()>500?"default-download-directory-wide.png":"default-download-directory-narrow.png"));
        }
        const auto custom=f.dir.filePath("custom-downloads");
        QVERIFY(QDir().mkpath(custom));
        QVERIFY(downloads->setDownloadDirectory(QUrl::fromLocalFile(custom)));
        QCOMPARE(downloads->downloadDirectory(),custom);
        auto *change=visual(w->contentItem(),"changeDownloadDirectory");
        auto *directoryText=visual(w->contentItem(),"downloadDirectoryText");
        QVERIFY(change&&directoryText);
        QVERIFY(change->isEnabled());
        QVERIFY(f.shell->settingsBridge()->setPreference("automaticDownloadImport",true));
        QTRY_VERIFY(!change->isEnabled());
        QTRY_COMPARE(directoryText->property("text").toString(),downloads->musicDirectory());
        const auto customMusic=f.dir.filePath("custom-music");
        QVERIFY(QDir().mkpath(customMusic));
        QVERIFY(downloads->setMusicDirectory(QUrl::fromLocalFile(customMusic)));
        QTRY_COMPARE(directoryText->property("text").toString(),customMusic);
        QTRY_COMPARE(visual(w->contentItem(),"dataRootText")->property("text").toString(),customMusic);
        QVERIFY(!downloads->setDownloadDirectory(QUrl::fromLocalFile(f.dir.path())));
        QVERIFY(f.shell->settingsBridge()->setPreference("automaticDownloadImport",false));
        QTRY_VERIFY(change->isEnabled());
        QCOMPARE(downloads->downloadDirectory(),custom);
        QTRY_COMPARE(directoryText->property("text").toString(),custom);
        QVERIFY(f.shell->appBridge()->navigate(4));
        for(const auto size:{QSize(1240,790),QSize(414,540)}){
            w->resize(size);QTest::qWait(400);auto *root=w->contentItem();auto *heading=visual(root,"discoverHeading"),*download=visual(root,"onlineDownloadsButton"),*account=visual(root,"onlineAccountButton");QVERIFY(heading&&download&&account);const auto h=heading->mapRectToScene(heading->boundingRect()),d=download->mapRectToScene(download->boundingRect()),a=account->mapRectToScene(account->boundingRect());QVERIFY(qAbs(h.center().y()-d.center().y())<1);QVERIFY(h.right()<d.left());QVERIFY(a.right()<=w->width());if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath(size.width()>500?"discovery-header-wide.png":"discovery-header-narrow.png"));
        }
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }
    void localTrackMenuDeletesOnlyTheManagedFile(){
        Fixture f;QVERIFY(f.ok);
        auto *downloads=f.shell->onlineDownloadBridge();
        const auto defaultMusic=downloads->musicDirectory();
        const auto custom=f.dir.filePath("managed music");
        const auto original=f.dir.filePath("original.wav");
        QVERIFY(QDir().mkpath(custom));
        QVERIFY(wave(original));
        QVERIFY(downloads->setMusicDirectory(QUrl::fromLocalFile(custom)));
        const auto initialCount=f.library.trackCount();
        QVERIFY(f.shell->importBridge()->start({QUrl::fromLocalFile(original)}));
        QTRY_COMPARE_WITH_TIMEOUT(f.shell->libraryModel()->count(),initialCount+1,10000);
        const auto tracks=f.library.tracks();
        const auto imported=std::find_if(tracks.cbegin(),tracks.cend(),[](const Track &t){return t.title=="original";});
        QVERIFY(imported!=tracks.cend());
        const auto stored=f.library.absolute(imported->file);
        QCOMPARE(QFileInfo(stored).absolutePath(),custom);
        QVERIFY(QFileInfo::exists(stored));
        QVERIFY(downloads->setMusicDirectory(QUrl::fromLocalFile(defaultMusic)));
        QCOMPARE(f.library.absolute(f.library.track(imported->id).file),stored);

        auto *window=f.shell->window();
        window->showNormal();
        window->resize(1240,790);
        QVERIFY(f.shell->appBridge()->navigate(0));
        const auto titleName="trackTitle-"+QString::number(imported->id);
        QTRY_VERIFY(visual(window->contentItem(),titleName));
        auto *title=visual(window->contentItem(),titleName);
        const auto position=title->mapToScene(title->boundingRect().center()).toPoint();
        auto *confirm=window->findChild<QObject *>("trackRemoveAndDeleteConfirmation");
        auto *menu=window->findChild<QObject *>("trackContextMenu");
        QVERIFY(confirm&&menu);
        for(bool accept:{false,true}){
            QTest::mouseClick(window,Qt::RightButton,Qt::NoModifier,position);
            QTRY_VERIFY(menu->property("opened").toBool());
            QTRY_VERIFY(visual(window->contentItem(),"trackRemoveAndDeleteFile"));
            auto *entry=visual(window->contentItem(),"trackRemoveAndDeleteFile");
            QVERIFY(entry->isVisible());
            QVERIFY(entry->property("destructive").toBool());
            QCOMPARE(entry->property("text").toString(),QString("移出并删除文件"));
            const auto clickPosition=entry->mapToScene(entry->boundingRect().center()).toPoint();
            QVERIFY(QRect(QPoint(),window->size()).contains(clickPosition));
            QTest::mouseClick(window,Qt::LeftButton,Qt::NoModifier,clickPosition);
            QTRY_VERIFY(confirm->property("opened").toBool());
            QVERIFY(QFileInfo::exists(stored));
            QVERIFY(QMetaObject::invokeMethod(confirm,accept?"accept":"reject"));
            QTRY_VERIFY(!confirm->property("visible").toBool());
        }
        QTRY_COMPARE(f.library.trackCount(),initialCount);
        QTRY_COMPARE(f.shell->libraryModel()->count(),initialCount);
        QVERIFY(!QFileInfo::exists(stored));
        QVERIFY(QFileInfo::exists(original));
    }
    void downloadQueueIsSerialReportsBytesAndKeepsNewestFirst(){
        Fixture f;
        QVERIFY(f.ok);
        QVERIFY(f.shell->settingsBridge()->setPreference("automaticDownloadImport", false));
        QVERIFY(f.shell->settingsBridge()->setPreference("reduceMotion", true));
        auto *downloads = f.shell->onlineDownloadBridge();
        QObject::disconnect(downloads,&OnlineDownloadBridge::resolveRequested,nullptr,nullptr);
        QTcpServer server;QVERIFY(server.listen(QHostAddress::LocalHost));QList<QPointer<QTcpSocket>> held;int requests=0;
        connect(&server,&QTcpServer::newConnection,&server,[&]{while(server.hasPendingConnections()){
            auto *socket=server.nextPendingConnection();connect(socket,&QTcpSocket::disconnected,socket,&QObject::deleteLater);
            connect(socket,&QTcpSocket::readyRead,&server,[&,socket]{const auto input=socket->readAll();if(!input.contains("GET ")||socket->property("sent").toBool())return;socket->setProperty("sent",true);++requests;held.append(socket);
                socket->write("HTTP/1.1 200 OK\r\nContent-Length: 12000000\r\nConnection: close\r\n\r\n");socket->write("ID3"+QByteArray(10499997,'a'));socket->flush();});
        }});
        QSignalSpy resolved(downloads,&OnlineDownloadBridge::resolveRequested),finished(downloads,&OnlineDownloadBridge::downloaded),resets(downloads,&QAbstractItemModel::modelReset);
        connect(downloads,&OnlineDownloadBridge::resolveRequested,downloads,[&](const QVariantMap &song,const QString &quality){QCOMPARE(quality,QString("hires"));downloads->chooseDestination(song,QUrl(QString("http://127.0.0.1:%1/audio").arg(server.serverPort())),"mp3");});
        const QVariantMap first{{"provider","netease"},{"id","7101"},{"title","Queue first"},{"artist","Fixture"},{"duration",180000}},second{{"provider","qq"},{"id","7102"},{"mid","queue-second"},{"title","Queue second"},{"artist","Fixture"},{"duration",180000}},third{{"provider","netease"},{"id","7103"},{"title","Queue cancelled"},{"artist","Fixture"}};
        QVERIFY(downloads->enqueueTo(first,f.dir.filePath("first.mp3"),"hires"));QTRY_COMPARE(requests,1);QVERIFY(downloads->enqueueTo(second,f.dir.filePath("second.mp3"),"hires"));QVERIFY(downloads->enqueueTo(third,f.dir.filePath("third.mp3"),"hires"));
        QCOMPARE(downloads->rowCount(),3);QCOMPARE(downloads->data(downloads->index(0),Qt::UserRole+1).toString(),QString("Queue cancelled"));QCOMPARE(resolved.count(),1);QVERIFY(!downloads->enqueueTo(first,f.dir.filePath("duplicate.mp3"),"hires"));
        downloads->cancelTask(downloads->task("netease",third).value("taskId").toInt());QCOMPARE(downloads->task("netease",third).value("state").toString(),QString("cancelled"));
        QTRY_COMPARE(downloads->task("netease",first).value("received").toLongLong(),qint64(10500000));QCOMPARE(downloads->task("netease",first).value("total").toLongLong(),qint64(12000000));QCOMPARE(requests,1);QCOMPARE(resets.count(),0);
        auto *w = f.shell->window();
        w->showNormal();
        w->resize(1240, 790);
        QVERIFY(QTest::qWaitForWindowExposed(w));
        QVERIFY(f.shell->appBridge()->navigate(4));
        QTRY_VERIFY(visual(w->contentItem(), "onlineDownloadsButton"));
        auto *button = visual(w->contentItem(), "onlineDownloadsButton");
        QTRY_VERIFY(button->isVisible() && !button->boundingRect().isEmpty());
        QTest::mouseClick(w, Qt::LeftButton, Qt::NoModifier, button->mapToScene(button->boundingRect().center()).toPoint());
        auto *popup=w->findChild<QObject *>("onlineDownloadList");QVERIFY(popup);QTRY_VERIFY(popup->property("opened").toBool());
        auto *content = popup->property("contentItem").value<QQuickItem *>();
        QVERIFY(content);
        auto *list = visual(content, "onlineDownloadTasks");
        QVERIFY(list);
        const auto progressName = "downloadBytes-" + downloads->task("netease", first).value("taskId").toString();
        const auto progressShown = [&] {
            auto *bytes = visual(list, progressName);
            if (!bytes || !bytes->isVisible() || bytes->width() < bytes->implicitWidth()) return false;
            const auto bounds = bytes->mapRectToItem(list, bytes->boundingRect());
            return list->boundingRect().contains(bounds) && bytes->property("text").toString() == "10.5MB/12MB";
        };
        const auto folder=qEnvironmentVariable("RELAXER_DOWNLOAD_UI_SCREENSHOTS");
        if(!folder.isEmpty())QDir().mkpath(folder);
        for (const auto width : {1240, 414, 1240}) {
            w->resize(width, 790);
            QVERIFY(QTest::qWaitFor([&] { w->grabWindow(); return progressShown(); }, 3000));
            if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath(QString("download-queue-%1.png").arg(width)));
        }
        QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,button->mapToScene(button->boundingRect().center()).toPoint());QTRY_VERIFY(!popup->property("visible").toBool());
        QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,button->mapToScene(button->boundingRect().center()).toPoint());QTRY_VERIFY(popup->property("opened").toBool());
        auto *heading=visual(w->contentItem(),"discoverHeading");QVERIFY(heading);QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,heading->mapToScene(heading->boundingRect().center()).toPoint());QTRY_VERIFY(!popup->property("visible").toBool());held.first()->write(QByteArray(1500000,'b'));held.first()->disconnectFromHost();QTRY_COMPARE(finished.count(),1);QTRY_COMPARE(requests,2);QCOMPARE(resolved.count(),2);QVERIFY(downloads->isDownloaded("netease",first));
        downloads->cancel();QTRY_VERIFY(!downloads->busy());QCOMPARE(downloads->task("qq",second).value("state").toString(),QString("cancelled"));QVERIFY(!QFileInfo::exists(f.dir.filePath("second.mp3")));QCOMPARE(requests,2);
        // A failed resolver advances the queue; a cancelled resolver's late answer is ignored.
        QObject::disconnect(downloads,&OnlineDownloadBridge::resolveRequested,nullptr,nullptr);QSignalSpy lateResolved(downloads,&OnlineDownloadBridge::resolveRequested);
        auto retry=third;retry["id"]="7104";QVERIFY(downloads->enqueueTo(retry,f.dir.filePath("retry.mp3"),"hires"));QTRY_COMPARE(lateResolved.count(),1);const auto cancelled=lateResolved.first().first().toMap();downloads->cancel();
        QVERIFY(downloads->enqueueTo(third,f.dir.filePath("third.mp3"),"hires"));QTRY_COMPARE(lateResolved.count(),2);downloads->chooseDestination(cancelled,QUrl(QString("http://127.0.0.1:%1/late").arg(server.serverPort())),"mp3");QTest::qWait(100);QCOMPARE(requests,2);
        downloads->resolutionFailed(lateResolved.last().first().toMap(),"Fixture permission denied");QVERIFY(!downloads->busy());QCOMPARE(downloads->task("netease",third).value("state").toString(),QString("failed"));QCOMPARE(resets.count(),0);
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }
    void downloadToolbarRemainsVisibleBeforeAndAfterItsArrowAnimation(){
        Fixture f;
        QVERIFY(f.ok);
        QVERIFY(f.shell->settingsBridge()->setPreference("theme", 1));
        auto *w = f.shell->window();
        w->showNormal();
        QVERIFY(QTest::qWaitForWindowExposed(w));
        QVERIFY(f.shell->appBridge()->navigate(4));
        auto *root = w->contentItem();
        QTRY_VERIFY(visual(root, "onlineDownloadsButton"));
        auto *button = visual(root, "onlineDownloadsButton");
        auto *refresh = visual(root, "onlineRefresh");
        auto *search = visual(root, "onlineSearchButton");
        auto *glyph = button->property("contentItem").value<QQuickItem *>();
        QVERIFY(glyph && refresh && search);
        const auto check = [&](const QString &name) {
            const auto frame = w->grabWindow();
            QVERIFY(!frame.isNull());
            const auto centerY = [](QQuickItem *item) {
                return item->mapToScene(item->boundingRect().center()).y();
            };
            QVERIFY(qAbs(centerY(button) - centerY(refresh)) < 1);
            QVERIFY(qAbs(centerY(button) - centerY(search)) < 1);
            const qreal side = qMin(glyph->width(), glyph->height());
            const auto rect = glyph->mapRectToScene(QRectF(
                (glyph->width() - side) / 2, (glyph->height() - side) / 2, side, side));
            const double sx = double(frame.width()) / w->width();
            const double sy = double(frame.height()) / w->height();
            const auto crop = frame.copy(QRectF(rect.x() * sx, rect.y() * sy,
                rect.width() * sx, rect.height() * sy).toAlignedRect());
            int shaft = 0;
            int tray = 0;
            for (int y = 0; y < crop.height(); ++y) {
                for (int x = 0; x < crop.width(); ++x) {
                    if (crop.pixelColor(x, y).lightness() < 150) continue;
                    shaft += y < crop.height() * .32 && qAbs(x - crop.width() / 2.) < crop.width() * .15;
                    tray += y > crop.height() * .73;
                }
            }
            const auto folder = qEnvironmentVariable("RELAXER_DOWNLOAD_UI_SCREENSHOTS");
            if (!folder.isEmpty()) {
                QDir().mkpath(folder);
                crop.save(QDir(folder).filePath(name + ".png"));
            }
            qInfo() << name << "arrow shaft pixels" << shaft << "bottom tray pixels" << tray;
            QVERIFY(shaft > 2);
            QVERIFY(tray > 4);
        };
        for (const int width : {1000, 414}) {
            w->resize(width, 650);
            QTest::qWait(400);
            check(QString("toolbar-idle-%1").arg(width));
            QVERIFY(QMetaObject::invokeMethod(glyph, "added"));
            QVERIFY(glyph->property("animating").toBool());
            QVERIFY(QTest::qWaitFor([&] {
                w->grabWindow();
                return !glyph->property("animating").toBool();
            }));
            check(QString("toolbar-after-arrow-%1").arg(width));
        }
        w->hide();
        w->show();
        QTest::qWait(200);
        check("toolbar-after-show");
        QVERIFY2(f.shell->warnings().isEmpty(), qPrintable(f.shell->warnings().join('\n')));
    }
    void downloadGlyphMorphsAndCatalogStatusOmitsPlaybackNoise(){
        Fixture f;QVERIFY(f.ok);auto *w=f.shell->window();w->showNormal();w->resize(840,650);
        QVERIFY(QTest::qWaitForWindowExposed(w));
        QQmlComponent component(qmlEngine(w),QUrl("qrc:/qml/components/DownloadGlyph.qml"));QVERIFY2(component.isReady(),qPrintable(component.errorString()));std::unique_ptr<QObject> object(component.create(qmlContext(w)));auto *glyph=qobject_cast<QQuickItem *>(object.get());QVERIFY(glyph);glyph->setParentItem(w->contentItem());glyph->setPosition({400,240});glyph->setSize({48,48});QTest::qWait(50);
        QCOMPARE(glyph->property("circleAmount").toReal(),0.);QVERIFY(QMetaObject::invokeMethod(glyph,"added"));QTRY_VERIFY(glyph->property("arrowOffset").toReal()>0);QTRY_VERIFY(glyph->property("arrowOffset").toReal()<0);QTRY_VERIFY(!glyph->property("animating").toBool());QCOMPARE(glyph->property("arrowOffset").toReal(),0.);
        const auto folder=qEnvironmentVariable("RELAXER_DOWNLOAD_UI_SCREENSHOTS");if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath("icon-download.png"));
        glyph->setProperty("active",true);glyph->setProperty("progress",.65);QTest::qWait(90);const auto amount=glyph->property("circleAmount").toReal();QVERIFY(amount>0&&amount<1);QTRY_COMPARE(glyph->property("circleAmount").toReal(),1.);QTest::qWait(100);if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath("icon-progress.png"));
        glyph->setProperty("complete",true);QTest::qWait(70);QVERIFY(glyph->property("checkAmount").toReal()>0&&glyph->property("checkAmount").toReal()<1);QTRY_COMPARE(glyph->property("checkAmount").toReal(),1.);if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath("icon-completed.png"));
        QQmlComponent fakeComponent(qmlEngine(w));fakeComponent.setData(R"(import QtQml
QtObject {
    signal changed()
    signal played(string id)
    signal loginCompleted()
    signal pageRequested(string kind,string argument,bool refresh)
    property bool loggedIn:false;property bool vip:false;property string membership:"";property bool busy:false;property bool catalogLoading:false
    property string nickname:"";property string avatarUrl:"";property string qrImage:"";property string quality:"hires"
    property string status:"歌单 · 199 首歌曲"
    property var playlists:[];property var songs:[];property var searchResults:[];property var currentPlaylist:({id:"123",name:"Test playlist",count:199,cover:""})
    function activate(){} function showPage(kind,argument,refresh){pageRequested(kind,argument,refresh)} function cancelRecommendation(){}
    function playSong(id){played(String(id))}
})",QUrl());QVERIFY2(fakeComponent.isReady(),qPrintable(fakeComponent.errorString()));std::unique_ptr<QObject> fake(fakeComponent.create(qmlContext(w)));QVERIFY(fake);
        fake->setProperty("songs",QVariantList{QVariantMap{{"id","7101"},{"title","Stable row"},{"artist","Fixture"},{"album","Album"},{"reason",""}},QVariantMap{{"id","7102"},{"title","Second row"},{"artist","Fixture"},{"album","Album"},{"reason",""}}});
        fake->setProperty("playlists",QVariantList{QVariantMap{{"id","123"},{"name","First playlist"}},QVariantMap{{"id","456"},{"name","Second playlist"}}});
        QQmlContext context(qmlContext(w));context.setContextProperty("onlineMusic",fake.get());context.setContextProperty("qqMusic",fake.get());
        auto *localPage=visual(w->contentItem(),"localPage"),*pageHost=visual(w->contentItem(),"pageSurface");QVERIFY(localPage&&pageHost);localPage->setVisible(false);glyph->setVisible(false);
        QQmlComponent pageComponent(qmlEngine(w),QUrl("qrc:/qml/pages/DiscoverPage.qml"));std::unique_ptr<QObject> pageObject(pageComponent.createWithInitialProperties({{"parent",QVariant::fromValue(pageHost)}},&context));auto *page=qobject_cast<QQuickItem *>(pageObject.get());QVERIFY2(page,qPrintable(pageComponent.errorString()));page->setParentItem(pageHost);page->setPosition(localPage->mapToItem(pageHost,QPointF()));
        QVERIFY(QMetaObject::invokeMethod(page,"showPage",Q_ARG(QVariant,"playlist"),Q_ARG(QVariant,"123"),Q_ARG(QVariant,false)));
        for(const auto size:{QSize(840,650),QSize(414,540)}){
            w->resize(size);
            QVERIFY(QTest::qWaitFor([&] {
                w->grabWindow();
                page->setSize(localPage->size());
                auto *play = visual(page, "onlinePlay-7101");
                return play && play->isVisible() && qFuzzyCompare(play->width(), 30.);
            }));
            auto *songs = visual(page, "onlineSongs");
            auto *spinner = visual(page, "onlineCatalogSpinner");
            QVERIFY(songs && spinner);
            const auto top = songs->y();
            for(int repeat=0;repeat<3;++repeat)for(const auto text:{QString("歌单 · 199 首歌曲"),QString("正在获取网易云播放地址…"),QString("正在播放 · 网易云音乐"),QString("正在获取 QQ 音乐播放地址…"),QString("正在播放 · QQ 音乐")}){fake->setProperty("busy",text.startsWith("正在获取"));fake->setProperty("status",text);QTest::qWait(25);QCOMPARE(songs->y(),top);QVERIFY(!spinner->isVisible());}
            // Silent validation is pending internally while its catalog is already on screen.
            for(int repeat=0;repeat<3;++repeat){fake->setProperty("status","歌单 · 199 首歌曲");fake->setProperty("busy",false);fake->setProperty("catalogLoading",true);QTest::qWait(25);QCOMPARE(songs->y(),top);QVERIFY(!visual(page,"onlineCatalogStatus")->isVisible());fake->setProperty("catalogLoading",false);QTest::qWait(25);QCOMPARE(songs->y(),top);}
        }
        for(const auto &text:{QString("歌单 · 199 首歌曲"),QString("QQ 音乐歌单 · 199 首歌曲"),QString("正在获取网易云播放地址…"),QString("正在获取 QQ 音乐播放地址…"),QString("正在播放 · 网易云音乐"),QString("正在播放 · QQ 音乐")}){QVariant result;QVERIFY(QMetaObject::invokeMethod(page,"visibleStatus",Q_RETURN_ARG(QVariant,result),Q_ARG(QVariant,text)));QVERIFY(result.toString().isEmpty());}
        for(const auto &text:{QString("当前账号暂不能播放这首歌，请检查登录状态或歌曲权限"),QString("找到 20 首歌曲"),QString("AI 正在结合本地收听记录挑选歌曲…"),QString("已读取 10 首，后续歌曲读取失败，请重新打开歌单重试")}){QVariant result;QVERIFY(QMetaObject::invokeMethod(page,"visibleStatus",Q_RETURN_ARG(QVariant,result),Q_ARG(QVariant,text)));QCOMPARE(result.toString(),text);}
        QVariant result;QVERIFY(QMetaObject::invokeMethod(page,"visibleStatus",Q_RETURN_ARG(QVariant,result),Q_ARG(QVariant,"歌单 · 199 首歌曲 · 2 首暂不可用")));QCOMPARE(result.toString(),QString("2 首暂不可用"));
        w->resize(840, 650);
        QVERIFY(QTest::qWaitFor([&] {
            w->grabWindow();
            page->setSize(localPage->size());
            auto *row = visual(page, "onlineSong-7102");
            return w->width() == 840 && row && row->isVisible();
        }));
        const auto center=[](QQuickItem *item){return item->mapToScene(item->boundingRect().center()).toPoint();};
        const auto moveAway=[&]{QTest::mouseMove(w,{835,5});QTest::qWait(30);};
        auto *firstRow=visual(page,"onlineSong-7101"),*secondRow=visual(page,"onlineSong-7102");QVERIFY(firstRow&&secondRow);
        QSignalSpy played(fake.get(),SIGNAL(played(QString))),pages(fake.get(),SIGNAL(pageRequested(QString,QString,bool)));
        QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,center(firstRow));moveAway();QVERIFY(firstRow->property("selected").toBool());QCOMPARE(played.count(),0);
        const auto selectedColor=firstRow->property("color").value<QColor>();QVERIFY(selectedColor.alpha()>0);QVERIFY(!secondRow->property("selected").toBool());
        QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,center(secondRow));moveAway();QVERIFY(secondRow->property("selected").toBool());QVERIFY(!firstRow->property("selected").toBool());QCOMPARE(secondRow->property("color").value<QColor>(),selectedColor);
        QTest::mouseDClick(w,Qt::LeftButton,Qt::NoModifier,center(secondRow));QCOMPARE(played.count(),1);QCOMPARE(played.first().first().toString(),QString("7102"));
        auto *download=visual(page,"downloadOnline-7102"),*play=visual(page,"onlinePlay-7102");QVERIFY(download&&play);
        auto *downloadBackground=download->property("background").value<QQuickItem *>(),*playBackground=play->property("background").value<QQuickItem *>();QVERIFY(downloadBackground&&playBackground);
        QTest::mouseMove(w,center(download));QTRY_VERIFY(download->property("hovered").toBool());const auto hoverColor=downloadBackground->property("color").value<QColor>();QVERIFY(hoverColor.alpha()>0);
        if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath("discovery-song-selected-download-hover.png"));
        QTest::mouseMove(w,center(play));QTRY_VERIFY(play->property("hovered").toBool());QCOMPARE(playBackground->property("color").value<QColor>(),hoverColor);
        auto *downloads=f.shell->onlineDownloadBridge();QObject::disconnect(downloads,&OnlineDownloadBridge::resolveRequested,nullptr,nullptr);QSignalSpy resolved(downloads,&OnlineDownloadBridge::resolveRequested);
        QTest::mouseMove(w,center(download));QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,center(download));
        QTRY_COMPARE(resolved.count(),1);
        QTRY_VERIFY(download->property("pending").toBool());
        moveAway();
        QTest::mouseMove(w, center(download));
        QTRY_COMPARE(downloadBackground->property("color").value<QColor>(), hoverColor);
        QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,center(download));QCOMPARE(downloads->rowCount(),1);
        f.http.enqueue("ID3fixture");downloads->chooseDestination(resolved.first().first().toMap(),f.http.baseUrl().resolved(QUrl("/audio")),"mp3");QTRY_VERIFY(download->property("downloaded").toBool());
        moveAway();
        QTest::mouseMove(w, center(download));
        QTRY_COMPARE(downloadBackground->property("color").value<QColor>(), hoverColor);
        QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,center(download));QCOMPARE(downloads->rowCount(),1);
        QVERIFY(QMetaObject::invokeMethod(page,"showHome"));QTest::qWait(100);auto *firstCard=visual(page,"onlinePlaylist-123"),*secondCard=visual(page,"onlinePlaylist-456");QVERIFY(firstCard&&secondCard);auto *cardBackground=visual(firstCard,"onlinePlaylistBackground");QVERIFY(cardBackground);
        const auto requests=pages.count();QTest::mouseMove(w,center(firstCard));QTRY_VERIFY(cardBackground->property("color").value<QColor>().alpha()>0);
        if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath("discovery-playlist-hover.png"));
        moveAway();QCOMPARE(cardBackground->property("color").value<QColor>().alpha(),0);
        QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,center(firstCard));QCOMPARE(pages.count(),requests+1);QCOMPARE(pages.last().at(0).toString(),QString("playlist"));QCOMPARE(pages.last().at(1).toString(),QString("123"));QVERIFY(!page->property("showPlaylists").toBool());
        QVERIFY(QMetaObject::invokeMethod(page,"showHome"));QTest::qWait(80);secondCard=visual(page,"onlinePlaylist-456");QVERIFY(secondCard);QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,center(secondCard));QCOMPARE(pages.count(),requests+3);QCOMPARE(pages.last().at(1).toString(),QString("456"));
        QVERIFY(QMetaObject::invokeMethod(page,"chooseSource",Q_ARG(QVariant,1)));QTest::qWait(50);QVERIFY(!visual(page,"onlineSong-7102")->property("selected").toBool());
        auto *actions=visual(page,"onlinePlaylistActions"),*back=visual(page,"onlinePlaylistBack"),*pin=visual(page,"pinOnlinePlaylist");QVERIFY(actions&&back&&pin);QCOMPARE(actions->height(),32.);auto *scopeSearch=visual(page,"onlineCollectionSearchControl");QVERIFY(scopeSearch);QVERIFY(scopeSearch->x()<pin->x()&&pin->x()<back->x());QCOMPARE(back->height(),pin->height());QVERIFY(pin->property("text").toString().isEmpty());
        QVERIFY(QMetaObject::invokeMethod(page,"submitSearch",Q_ARG(QVariant,"Saved search")));QTest::qWait(30);QVERIFY(visual(page,"onlineSearchTabs")->isVisible());QVERIFY(!visual(page,"onlineDiscoveryTabs")->isVisible());
        if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath("discovery-search-categories.png"));
        for(int category=0;category<4;++category){auto *button=visual(page,"onlineSearchCategory-"+QString::number(category));QVERIFY(button);QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,center(button));QCOMPARE(pages.last().at(0).toString(),QStringList({"search","search-artists","search-albums","search-playlists"})[category]);QCOMPARE(pages.last().at(1).toString(),QString("Saved search"));}
        page->setVisible(false);page->setVisible(true);QTest::qWait(30);QVERIFY(!page->property("searchMode").toBool());QCOMPARE(page->property("searchQuery").toString(),QString("Saved search"));QCOMPARE(pages.last().at(0).toString(),QString("featured"));
        QVERIFY(QMetaObject::invokeMethod(page,"submitSearch",Q_ARG(QVariant,"Clear me")));QVERIFY(QMetaObject::invokeMethod(page,"editSearch",Q_ARG(QVariant,"")));QVERIFY(!page->property("searchMode").toBool());
        QVERIFY(QMetaObject::invokeMethod(page,"showPage",Q_ARG(QVariant,"playlist"),Q_ARG(QVariant,"123"),Q_ARG(QVariant,false)));
        for(const int width:{840,414}){
            w->resize(width,650);QTest::qWait(420);page->setSize(localPage->size());QTest::qWait(60);
            auto *heading=visual(page,"onlinePlaylistHeading");QVERIFY(heading&&heading->isVisible());QVERIFY(qAbs(actions->mapToScene(QPointF(0,actions->height()/2)).y()-heading->mapToScene(QPointF(0,heading->height()/2)).y())<1);QVERIFY(qAbs(actions->mapToScene(QPointF(actions->width(),0)).x()-heading->mapToScene(QPointF(heading->width(),0)).x())<1);
            QTest::mouseMove(w,center(back));QTRY_VERIFY(back->property("hovered").toBool());QVERIFY(back->property("background").value<QQuickItem *>()->property("color").value<QColor>().alpha()>0);
            QTest::mouseMove(w,center(pin));QTRY_VERIFY(pin->property("hovered").toBool());QVERIFY(pin->property("background").value<QQuickItem *>()->property("color").value<QColor>().alpha()>0);
            if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath(QString("discovery-playlist-actions-%1.png").arg(width)));
        }
        auto *songList=visual(page,"onlineSongs");QVERIFY(songList);QVERIFY(QMetaObject::invokeMethod(page,"filterCollection",Q_ARG(QVariant,"Second")));QTRY_COMPARE(songList->property("count").toInt(),1);QCOMPARE(fake->property("songs").toList().size(),2);QVERIFY(QMetaObject::invokeMethod(page,"selectAll",Q_ARG(QVariant,false)));QCOMPARE(page->property("selectedIds").value<QJSValue>().toVariant().toList(),QVariantList{"7102"});QVERIFY(QMetaObject::invokeMethod(page,"filterCollection",Q_ARG(QVariant,"Fixture")));QTRY_COMPARE(songList->property("count").toInt(),2);QVERIFY(QMetaObject::invokeMethod(page,"filterCollection",Q_ARG(QVariant,"")));QTRY_COMPARE(songList->property("count").toInt(),2);
        QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,center(back));QCOMPARE(pages.last().at(0).toString(),QString("featured"));
        pageObject.reset();localPage->setVisible(true);w->resize(840,650);QTest::qWait(420);moveAway();auto *metadata=visual(w->contentItem(),"playerMetadata"),*metadataBackground=visual(w->contentItem(),"playerMetadataHover");QVERIFY(metadata&&metadataBackground);QCOMPARE(metadataBackground->property("color").value<QColor>().alpha(),0);
        QTest::mouseMove(w,center(metadata));QTRY_VERIFY(metadataBackground->property("color").value<QColor>().alpha()>0);if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath("player-metadata-hover.png"));
        QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,center(metadata));QVERIFY(w->property("lyricsOpen").toBool());QTRY_VERIFY(!w->property("coverTravelling").toBool());QCOMPARE(metadata->opacity(),0.);
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }
    void pinningDailyResultsAlsoSavesTheirPlaylistCache(){
        QTemporaryDir folder;Library library(folder.filePath("data"));QVERIFY(library.open());const QVariantMap snapshot{{"songs",QVariantList{QVariantMap{{"id","1"},{"title","Saved track"}}}},{"playlist",QVariantMap{{"id","123"},{"provider","qq"},{"name","Daily list"}}},{"status","ready"}};
        {OnlinePageCache cache(&library,"qq");QVariantMap restored;QCOMPARE(cache.begin("daily",false,restored),OnlinePageCache::Fetch);cache.finish(snapshot);QVERIFY(library.pinCloudPlaylist("qq","123","Daily list","",1)>0);cache.savePinned("playlist:123");QCOMPARE(cache.begin("playlist:123",false,restored),OnlinePageCache::Cached);QCOMPARE(restored,snapshot);}
        {OnlinePageCache cache(&library,"qq");QVariantMap restored;QCOMPARE(cache.begin("playlist:123",false,restored),OnlinePageCache::Validate);QCOMPARE(restored,snapshot);QVERIFY(cache.quiet());cache.finish(restored);QVERIFY(!cache.quiet());}
    }
    void discoveryPagesReuseResultsUntilExplicitRefresh(){
        if(!qEnvironmentVariableIsSet("RELAXER_DISCOVERY_CACHE_PROBE"))QSKIP("Focused public catalog cache check is opt-in");
        Fixture f;QVERIFY(f.ok);const auto qqSession=qEnvironmentVariable("RELAXER_QQ_SAVED_SESSION");if(!qqSession.isEmpty()){QDir().mkpath(QDir(f.library.root()).filePath("Online"));QVERIFY(QFile::copy(qqSession,QDir(f.library.root()).filePath("Online/qq-session.bin")));}auto *w=f.shell->window();w->showNormal();w->resize(1240,790);QVERIFY(f.shell->appBridge()->navigate(4));
        auto *page=visual(w->contentItem(),"discoverPage");QVERIFY(page);auto *ne=f.shell->onlineMusicBridge();auto *qq=f.shell->qqMusicBridge();
        for(auto *service:{static_cast<QObject *>(ne),static_cast<QObject *>(qq)}){
            const bool isQq=service==qq;QVERIFY(chooseOnlineSource(w,isQq?1:0));auto *network=service->findChild<QNetworkAccessManager *>();QVERIFY(network);QSignalSpy requests(network,&QNetworkAccessManager::finished);
            QVERIFY(QTest::qWaitFor([&]{return !service->property("catalogLoading").toBool()&&!service->property("playlists").toList().isEmpty();},20000));const auto featured=service->property("playlists").toList();const int initial=requests.count();
            for(int i=0;i<4;++i)QVERIFY(QMetaObject::invokeMethod(page,"showHome"));QTest::qWait(200);QCOMPARE(requests.count(),initial);QCOMPARE(service->property("playlists").toList(),featured);
            QVERIFY(QMetaObject::invokeMethod(page,"showPage",Q_ARG(QVariant,"search"),Q_ARG(QVariant,QStringLiteral("莫扎特")),Q_ARG(QVariant,false)));QVERIFY(QTest::qWaitFor([&]{return !service->property("catalogLoading").toBool();},20000));QVERIFY2(!service->property("songs").toList().isEmpty(),qPrintable(service->property("status").toString()));const auto searchRows=service->property("songs").toList();const int searchRequests=requests.count();
            QVERIFY(QMetaObject::invokeMethod(page,"showHome"));QVERIFY(QMetaObject::invokeMethod(page,"showPage",Q_ARG(QVariant,"search"),Q_ARG(QVariant,QStringLiteral("莫扎特")),Q_ARG(QVariant,false)));QTest::qWait(200);QCOMPARE(requests.count(),searchRequests);QCOMPARE(service->property("songs").toList(),searchRows);
            auto *refresh=visual(w->contentItem(),"onlineRefresh");QVERIFY(refresh);QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,refresh->mapToScene(refresh->boundingRect().center()).toPoint());QVERIFY(QTest::qWaitFor([&]{return !service->property("catalogLoading").toBool()&&requests.count()>searchRequests;},20000));
            f.http.setHold(true);QVERIFY(QMetaObject::invokeMethod(page,"showPage",Q_ARG(QVariant,"ai"),Q_ARG(QVariant,""),Q_ARG(QVariant,false)));QVERIFY(QTest::qWaitFor([&]{return f.http.heldCount()>0;},20000));const auto candidate=service->property("songs").toList().first().toMap();
            f.http.enqueue(completion(QString::fromUtf8(QJsonDocument(QJsonObject{{"recommendations",QJsonArray{QJsonObject{{"id",candidate.value("id").toString()},{"reason","缓存验证"}}}}}).toJson(QJsonDocument::Compact))));QVERIFY(f.http.releaseHeld());QVERIFY(QTest::qWaitFor([&]{return !service->property("catalogLoading").toBool();},10000));const auto aiRows=service->property("songs").toList();QCOMPARE(aiRows.size(),1);const auto apiCount=requests.count();const auto aiCount=f.http.requestCount();
            QVERIFY(QMetaObject::invokeMethod(page,"showHome"));QVERIFY(QMetaObject::invokeMethod(page,"showPage",Q_ARG(QVariant,"ai"),Q_ARG(QVariant,""),Q_ARG(QVariant,false)));QTest::qWait(200);QCOMPARE(requests.count(),apiCount);QCOMPARE(f.http.requestCount(),aiCount);QCOMPARE(service->property("songs").toList(),aiRows);f.http.setHold(false);
        }
        auto *bar=visual(w->contentItem(),"playerBar"),*cover=visual(w->contentItem(),"bottomCover"),*play=visual(w->contentItem(),"playPauseButton");QVERIFY(bar&&cover&&play);QVERIFY(qAbs(bar->height()-98*.9)<.01);QVERIFY(qAbs(play->width()-42*.9)<.01);const auto coverRect=cover->mapRectToItem(bar,cover->boundingRect());QVERIFY(qAbs(coverRect.left()-coverRect.top())<.01);QVERIFY(qAbs(coverRect.top()-(bar->height()-coverRect.bottom()))<.01);QCOMPARE(w->property("miniWidth").toInt(),340);QCOMPARE(w->property("miniHeight").toInt(),58);
        const auto folder=qEnvironmentVariable("RELAXER_DISCOVERY_CACHE_SCREENSHOTS");if(!folder.isEmpty()){QDir().mkpath(folder);w->grabWindow().save(QDir(folder).filePath("discovery-cached-ai-wide.png"));w->resize(414,540);QTest::qWait(450);w->grabWindow().save(QDir(folder).filePath("discovery-cached-ai-narrow.png"));}
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));qInfo()<<"Both providers reuse featured/search/AI results; only the refresh button adds catalog requests; footer and play button are 90%, mini dimensions unchanged";
    }
    void pinnedCatalogRestoresImmediatelyAndIdenticalValidationDoesNotReset(){
        if(!qEnvironmentVariableIsSet("RELAXER_DISCOVERY_CACHE_PROBE"))QSKIP("Focused pinned catalog persistence check is opt-in");
        Fixture f;QVERIFY(f.ok);QStringList keys;QList<QVariantList> snapshots;
        for(const auto &provider:{QString("netease"),QString("qq")}){
            const auto id=provider=="qq"?QString("8044204090"):QString("3778678");const auto key=f.shell->libraryBridge()->pinCloudPlaylist({{"id",id},{"provider",provider},{"name",provider+" cached playlist"},{"cover",""},{"count",0}});QVERIFY(key!="0");keys.append(key);
            QVERIFY(f.shell->libraryBridge()->openPlaylist(key));QObject *service=provider=="qq"?static_cast<QObject *>(f.shell->qqMusicBridge()):static_cast<QObject *>(f.shell->onlineMusicBridge());QVERIFY(QTest::qWaitFor([&]{return !service->property("catalogLoading").toBool()&&f.shell->libraryModel()->count()>100;},25000));snapshots.append(service->property("songs").toList());
        }
        QTest::qWait(150);f.shell.reset();f.shell=std::make_unique<QmlShell>(&f.library,nullptr,true,f.runtime.get());QVERIFY(f.shell->load());auto *w=f.shell->window();w->showNormal();w->resize(1240,790);
        for(int i=0;i<keys.size();++i){
            QObject *service=i?static_cast<QObject *>(f.shell->qqMusicBridge()):static_cast<QObject *>(f.shell->onlineMusicBridge());auto *network=service->findChild<QNetworkAccessManager *>();QVERIFY(network);QSignalSpy requests(network,&QNetworkAccessManager::finished);
            QVERIFY(f.shell->libraryBridge()->openPlaylist(keys[i]));QCOMPARE(f.shell->libraryModel()->count(),snapshots[i].size());QVERIFY(service->property("catalogLoading").toBool());QVERIFY(!service->property("busy").toBool());QSignalSpy resets(f.shell->libraryModel(),&QAbstractItemModel::modelReset);
            QVERIFY(QTest::qWaitFor([&]{return !service->property("catalogLoading").toBool();},25000));const auto updated=service->property("songs").toList();const bool same=updated==snapshots[i];if(same)QCOMPARE(resets.count(),0);else{QVERIFY(resets.count()<=1);for(int row=0;row<qMin(updated.size(),snapshots[i].size());++row)if(updated[row]!=snapshots[i][row]){QStringList fields;const auto a=updated[row].toMap(),b=snapshots[i][row].toMap();for(auto it=a.begin();it!=a.end();++it)if(it.value()!=b.value(it.key()))fields.append(it.key());qInfo()<<"Changed catalog row"<<row<<"fields"<<fields;break;}}const auto validationResets=resets.count();QVERIFY(requests.count()>0);const auto count=requests.count();
            QVERIFY(f.shell->libraryBridge()->openPlaylist("0"));QVERIFY(f.shell->libraryBridge()->openPlaylist(keys[i]));QCOMPARE(f.shell->libraryModel()->count(),service->property("songs").toList().size());QTest::qWait(250);QCOMPARE(requests.count(),count);
            auto *source=visual(w->contentItem(),"cloudPlaylistSource"),*heading=visual(w->contentItem(),"libraryHeading");QVERIFY(source&&heading);QCOMPARE(source->property("text").toString(),i?QString("QQ 音乐"):QString("网易云音乐"));const auto sr=source->mapRectToScene(source->boundingRect()),hr=heading->mapRectToScene(heading->boundingRect());QVERIFY(sr.left()>=hr.right());QVERIFY(qAbs(sr.center().y()-hr.center().y())<3);
            qInfo()<<"Pinned cache provider"<<(i?"QQ":"Netease")<<"restored rows"<<snapshots[i].size()<<"validation unchanged"<<same<<"validation model resets"<<validationResets;
        }
        const auto folder=qEnvironmentVariable("RELAXER_DISCOVERY_CACHE_SCREENSHOTS");if(!folder.isEmpty()){w->grabWindow().save(QDir(folder).filePath("cached-cloud-source-wide.png"));w->resize(414,540);QTest::qWait(450);w->grabWindow().save(QDir(folder).filePath("cached-cloud-source-narrow.png"));}
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }
    void pinnedCloudPlaylistsUseLocalLayoutAndKeepPlatformMetadata(){
        if(!qEnvironmentVariableIsSet("RELAXER_CLOUD_LAYOUT_PROBE"))QSKIP("Cloud playlist layout check is opt-in");
        Fixture f;QVERIFY(f.ok);auto *w=f.shell->window();w->showNormal();w->resize(1240,790);auto *bridge=f.shell->libraryBridge();auto *model=f.shell->libraryModel();auto *facade=f.shell->facade();
        auto *netease=f.shell->onlineMusicBridge();auto *qq=f.shell->qqMusicBridge();QObject::disconnect(facade,nullptr,netease,nullptr);QObject::disconnect(facade,nullptr,qq,nullptr);
        connect(facade,&PlaybackFacade::onlineSourceRequested,facade,[&](qint64 id){facade->setOnlineSource(id,QUrl::fromLocalFile(f.library.absolute(f.a.file)));});
        const auto folder=qEnvironmentVariable("RELAXER_CLOUD_LAYOUT_SCREENSHOTS");if(!folder.isEmpty())QDir().mkpath(folder);
        for(const auto &provider:{QString("netease"),QString("qq")}){
            const bool isQq=provider=="qq";const auto remote=isQq?QString("8044204090"):QString("3778678");const int expected=isQq?633:200;
            if(isQq){qq->activate();qq->openPlaylist(remote);QVERIFY2(QTest::qWaitFor([&]{return !qq->busy()&&qq->songs().size()==expected;},25000),qPrintable(qq->status()));}
            else{netease->activate();netease->openPlaylist(remote);QVERIFY2(QTest::qWaitFor([&]{return !netease->busy()&&netease->songs().size()==expected;},25000),qPrintable(netease->status()));}
            const auto metadata=isQq?qq->currentPlaylist():netease->currentPlaylist();const auto key=bridge->pinCloudPlaylist(metadata);QVERIFY(key!="0");
            QVERIFY(QMetaObject::invokeMethod(w,"openPlaylist",Q_ARG(QVariant,key)));QTRY_COMPARE(f.shell->appBridge()->page(),0);QTRY_COMPARE(bridge->playlistId(),key);QTRY_COMPARE_WITH_TIMEOUT(model->count(),expected,25000);QTest::qWait(400);
            auto *page=visual(w->contentItem(),"localPage");QVERIFY(page&&page->isVisible());QVERIFY(page->property("isCloud").toBool());QVERIFY(!visual(w->contentItem(),"discoverMusic"));auto *discover=visual(w->contentItem(),"discoverPage");QVERIFY(!discover||!discover->isVisible());
            QVERIFY(bridge->playlistDetails().value("cover").toUrl().scheme().startsWith("http"));QVERIFY(!visual(w->contentItem(),"playlistUp")->isEnabled());QVERIFY(!visual(w->contentItem(),"playlistDown")->isEnabled());
            QVERIFY(!f.library.renamePlaylist(key.toLongLong(),"Should not rename"));QVERIFY(!f.library.playlistCover(key.toLongLong(),f.dir.filePath("cover.png")));QVERIFY(!f.library.reorder(key.toLongLong(),{}));
            QCOMPARE(bridge->cloudPlaylist(key).value("name"),metadata.value("name"));QCOMPARE(bridge->cloudPlaylist(key).value("cover"),metadata.value("cover"));
            QVERIFY(QMetaObject::invokeMethod(w,"ensurePlaylistEditor"));auto *editor=w->findChild<QObject *>("playlistEditor");QVERIFY(editor);QVERIFY(QMetaObject::invokeMethod(editor,"edit",Q_ARG(QVariant,key),Q_ARG(QVariant,bridge->playlistName())));QTRY_VERIFY(editor->property("opened").toBool());QVERIFY(editor->property("cloud").toBool());QVERIFY(!visual(w->contentItem(),"playlistChooseCover")->isEnabled());
            auto *input=visual(w->contentItem(),"playlistNameInput");QVERIFY(input);const auto remark=provider+QStringLiteral(" 私人备注");input->setProperty("text",remark);editor->setProperty("iconMark","star");input->forceActiveFocus();QTest::keyClick(w,Qt::Key_Return);QTRY_VERIFY(!editor->property("visible").toBool());QTRY_COMPARE(bridge->playlistName(),remark);QCOMPARE(bridge->playlistMarkers().value(key).toString(),QString("icon:star"));QCOMPARE(bridge->cloudPlaylist(key).value("name"),metadata.value("name"));QCOMPARE(bridge->cloudPlaylist(key).value("cover"),metadata.value("cover"));
            {Library reopened(f.library.root());QVERIFY(reopened.open());QCOMPARE(reopened.setting("qml.cloudPlaylistRemarks").toObject().value(key).toString(),remark);}
            QTest::qWait(300);if(!folder.isEmpty()){w->grabWindow().save(QDir(folder).filePath(provider+"-local-wide.png"));w->resize(414,540);QTest::qWait(450);w->grabWindow().save(QDir(folder).filePath(provider+"-local-narrow.png"));w->resize(1240,790);QTest::qWait(300);}
            const auto title=model->data(model->index(0,0),TrackListModel::Title).toString();model->setFilterText(title);QVERIFY(model->count()>0);const auto first=model->idAt(0);bridge->playAll();QTRY_COMPARE(facade->current().id,first.toLongLong());QCOMPARE(facade->queue().items.size(),model->count());QVERIFY(facade->onlineActive());model->clearFilters();QTRY_COMPARE(model->count(),expected);facade->stopOnline();
        }
        QVERIFY(bridge->openPlaylist("0"));QTRY_COMPARE(model->count(),2);QVERIFY(!bridge->playlistDetails().value("cloud").toBool());QCOMPARE(f.library.trackCount(),qint64(2));QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }
    void discoveryQualitySurvivesReopeningAndHeaderMenusFit(){
        Fixture f;QVERIFY(f.ok);auto *netease=f.shell->onlineMusicBridge();auto *qq=f.shell->qqMusicBridge();
        QCOMPARE(netease->quality(),QString("hires"));QCOMPARE(qq->quality(),QString("hires"));netease->setQuality("lossless");QCOMPARE(qq->quality(),QString("lossless"));
        {Library reopened(f.library.root());QVERIFY(reopened.open());QmlShell shell(&reopened,nullptr,true,f.runtime.get());QCOMPARE(shell.onlineMusicBridge()->quality(),QString("lossless"));QCOMPARE(shell.qqMusicBridge()->quality(),QString("lossless"));}
        qq->setQuality("hires");QCOMPARE(netease->quality(),QString("hires"));
        if(qEnvironmentVariableIsSet("RELAXER_HEADER_LIVE_PROBE")){
            QDir().mkpath(QDir(f.library.root()).filePath("Online"));
            for(const auto &provider:{QString("netease"),QString("qq")}){const auto source=qEnvironmentVariable(provider=="qq"?"RELAXER_QQ_SAVED_SESSION":"RELAXER_NETEASE_SAVED_SESSION");QVERIFY(!source.isEmpty());QVERIFY(QFile::copy(source,QDir(f.library.root()).filePath("Online/"+provider+"-session.bin")));}
            netease->activate();qq->activate();QVERIFY(QTest::qWaitFor([&]{return netease->loggedIn()&&qq->loggedIn()&&!netease->busy()&&!qq->busy();},20000));
            QVERIFY(netease->avatarUrl().scheme().startsWith("http"));QVERIFY(qq->avatarUrl().scheme().startsWith("http"));
        }
        auto *w = f.shell->window();
        w->showNormal();
        w->resize(1240, 790);
        QVERIFY(QTest::qWaitForWindowExposed(w));
        QVERIFY(f.shell->appBridge()->navigate(4));
        QTRY_VERIFY(visual(w->contentItem(), "onlineAccountButton"));
        auto *account=visual(w->contentItem(),"onlineAccountButton");auto *refresh=visual(w->contentItem(),"onlineRefresh");auto *search=visual(w->contentItem(),"onlineSearchButton");QVERIFY(account&&refresh&&search);
        auto *menu=w->findChild<QObject *>("onlineAccountMenu");auto *quality=w->findChild<QObject *>("onlineQualityMenu");
        auto *neteaseQuality=w->findChild<QObject *>("neteaseVideoQualityMenu");QVERIFY(menu&&quality&&neteaseQuality);
        const auto opened = [w](QObject *popup) {
            return QTest::qWaitFor([&] {
                w->grabWindow();
                return popup->property("opened").toBool();
            });
        };
        const auto folder=qEnvironmentVariable("RELAXER_HEADER_SCREENSHOTS");if(!folder.isEmpty())QDir().mkpath(folder);
        for(const auto size:{QSize(1240,790),QSize(414,540)}){
            w->resize(size);QTest::qWait(400);const auto accountRect=account->mapRectToScene(account->boundingRect()),refreshRect=refresh->mapRectToScene(refresh->boundingRect()),searchRect=search->mapRectToScene(search->boundingRect());
            QVERIFY(refreshRect.right()<=searchRect.left());QVERIFY(searchRect.right()<=accountRect.left());QVERIFY(accountRect.right()<=w->width());
            auto *heading=visual(w->contentItem(),"discoverHeading");QVERIFY(heading);const auto headingRect=heading->mapRectToScene(heading->boundingRect());QVERIFY(qAbs(headingRect.center().y()-refreshRect.center().y())<1);QVERIFY(headingRect.right()<visual(w->contentItem(),"onlineDownloadsButton")->mapRectToScene(visual(w->contentItem(),"onlineDownloadsButton")->boundingRect()).left());
            const auto accountButton=netease->loggedIn()?Qt::LeftButton:Qt::RightButton;
            const auto accountCenter=account->mapToScene(account->boundingRect().center()).toPoint();
            QVERIFY(f.shell->settingsBridge()->setPreference("reduceMotion",false));
            QTest::mouseClick(w,accountButton,Qt::NoModifier,accountCenter);
            QVERIFY(menu->property("visible").toBool());
            QVERIFY(menu->property("expansion").toReal()<1.);
            QVERIFY(opened(menu));
            QCOMPARE(menu->property("expansion").toReal(),1.);
            auto *content=menu->property("contentItem").value<QQuickItem *>();QVERIFY(content);auto *entry=visual(content,"onlineQualityEntry");QVERIFY(entry);
            const auto menuBounds=content->mapRectToScene(content->boundingRect());QVERIFY(menuBounds.left()>=0&&menuBounds.right()<=w->width());
            const auto entryCenter=entry->mapToScene(entry->boundingRect().center()).toPoint();
            QTest::mouseMove(w,entryCenter);
            QTest::qWait(360);
            QVERIFY(!quality->property("visible").toBool());
            QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,entryCenter);
            QVERIFY(quality->property("visible").toBool());
            QVERIFY(quality->property("expansion").toReal()<1.);
            QVERIFY(opened(quality));
            QTest::mouseMove(w,heading->mapToScene(heading->boundingRect().center()).toPoint());
            QTest::qWait(360);
            QVERIFY(menu->property("visible").toBool()&&quality->property("visible").toBool());
            QTest::qWait(280);
            auto *qualityContent=quality->property("contentItem").value<QQuickItem *>();QVERIFY(qualityContent);const auto qualityBounds=qualityContent->mapRectToScene(qualityContent->boundingRect());QVERIFY(qualityBounds.left()>=0&&qualityBounds.right()<=w->width());
            QVERIFY(qualityBounds.intersected(menuBounds).width()<16);
            QVERIFY(menu->property("width").toReal()<140);QVERIFY(quality->property("width").toReal()<120);QVERIFY(qualityBounds.right()<=menuBounds.left()+4);
            QVERIFY(qAbs(menuBounds.right()+4-accountRect.right())<2);QVERIFY(menuBounds.top()>accountRect.bottom());
            auto *arrow=visual(content,"onlineQualityArrow");QVERIFY(arrow);QCOMPARE(arrow->rotation(),0.);
            if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath(size.width()<500?"account-quality-narrow.png":"account-quality-wide.png"));
            for(const auto *key:{"standard","exhigh","lossless","hires"}){
                auto *row=visual(qualityContent,QString("onlineQuality-")+key);
                QVERIFY2(row&&row->isVisible()&&row->height()>0,key);
                auto *label=row->property("contentItem").value<QQuickItem *>();
                QVERIFY2(label&&label->isVisible()&&!label->property("text").toString().isEmpty(),key);
                QVERIFY2(qualityBounds.contains(label->mapRectToScene(label->boundingRect()).center()),key);
            }
            auto *lossless=visual(qualityContent,"onlineQuality-lossless");QVERIFY(lossless);QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,lossless->mapToScene(lossless->boundingRect().center()).toPoint());QTRY_VERIFY(!menu->property("visible").toBool()&&!quality->property("visible").toBool());QCOMPARE(netease->quality(),QString("lossless"));
            QTest::mouseClick(w,accountButton,Qt::NoModifier,accountCenter);
            QVERIFY(opened(menu));
            auto *videoEntry=visual(content,"neteaseAccountVideoQualityEntry");
            QVERIFY(videoEntry&&videoEntry->isVisible());
            QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,videoEntry->mapToScene(videoEntry->boundingRect().center()).toPoint());
            QVERIFY(opened(neteaseQuality));
            w->grabWindow();
            auto *videoContent=neteaseQuality->property("contentItem").value<QQuickItem *>();
            QVERIFY(videoContent);
            const auto videoBounds=videoContent->mapRectToScene(videoContent->boundingRect());
            QVERIFY(videoBounds.left()>=0&&videoBounds.right()<=w->width());
            const auto nextQuality=size.width()>500?QString("720"):QString("480");
            auto *videoChoice=visual(videoContent,"neteaseVideoQuality-"+nextQuality);
            QVERIFY(videoChoice&&videoChoice->isVisible());
            const auto videoPoint=videoChoice->mapToScene(videoChoice->boundingRect().center()).toPoint();
            QVERIFY2(videoBounds.contains(videoPoint),qPrintable(QString("video option at (%1, %2)").arg(videoPoint.x()).arg(videoPoint.y())));
            QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,videoPoint);
            QTRY_VERIFY(!menu->property("visible").toBool()&&!neteaseQuality->property("visible").toBool());
            QCOMPARE(netease->videoQuality(),nextQuality);
            QCOMPARE(netease->quality(),QString("lossless"));

            const auto openMenus=[&]{
                QTest::mouseClick(w,accountButton,Qt::NoModifier,accountCenter);
                if(!QTest::qWaitFor([&]{return menu->property("opened").toBool();}))return false;
                QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,entry->mapToScene(entry->boundingRect().center()).toPoint());
                return QTest::qWaitFor([&]{return quality->property("opened").toBool();});
            };
            QVERIFY(openMenus());QVERIFY(lossless->property("checked").toBool());
            QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,heading->mapToScene(heading->boundingRect().center()).toPoint());QTRY_VERIFY(!menu->property("visible").toBool()&&!quality->property("visible").toBool());
            QVERIFY(openMenus());
            QTest::qWait(280);
            QTest::mouseMove(w,lossless->mapToScene(lossless->boundingRect().center()).toPoint());
            QTest::keyClick(w,Qt::Key_Escape);
            QTRY_VERIFY(!quality->property("visible").toBool());
            QVERIFY(menu->property("visible").toBool());
            QTest::qWait(300);
            QVERIFY(!quality->property("visible").toBool());
            QTest::keyClick(w,Qt::Key_Escape);
            QTRY_VERIFY(!menu->property("visible").toBool());
            QVERIFY(openMenus());QTest::mouseClick(w,accountButton,Qt::NoModifier,accountCenter);QTRY_VERIFY(!menu->property("visible").toBool()&&!quality->property("visible").toBool());
            QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,search->mapToScene(search->boundingRect().center()).toPoint());auto *popup=w->findChild<QObject *>("onlineSearchPopup");QVERIFY(popup);QVERIFY(opened(popup));QTest::qWait(250);
            auto *input=visual(w->contentItem(),"onlineSearch");QVERIFY(input);const auto inputBounds=input->mapRectToScene(input->boundingRect());QVERIFY(inputBounds.left()>=0&&inputBounds.right()<=w->width());
            if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath(size.width()<500?"account-search-narrow.png":"account-search-wide.png"));QVERIFY(QMetaObject::invokeMethod(popup,"close"));QTest::qWait(150);
        }
        if(netease->loggedIn()){QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,account->mapToScene(account->boundingRect().center()).toPoint());QVERIFY(opened(menu));QVERIFY(QMetaObject::invokeMethod(menu,"close"));QTest::qWait(200);}
        QTest::mouseClick(w,Qt::RightButton,Qt::NoModifier,account->mapToScene(QPointF(12,18)).toPoint());QVERIFY(opened(menu));auto *menuContent=menu->property("contentItem").value<QQuickItem *>();auto *sourceEntry=visual(menuContent,"onlineSourceEntry");QVERIFY(sourceEntry);QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,sourceEntry->mapToScene(sourceEntry->boundingRect().center()).toPoint());auto *sources=w->findChild<QObject *>("onlineSourceMenu");QVERIFY(sources);QVERIFY(opened(sources));w->grabWindow();auto *sourceContent=sources->property("contentItem").value<QQuickItem *>();QVERIFY(sourceContent);const auto sourceBounds=sourceContent->mapRectToScene(sourceContent->boundingRect());QVERIFY(sourceBounds.right()<=w->width());if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath("account-source-menu.png"));auto *qqChoice=visual(sourceContent,"onlineSource-qq");QVERIFY(qqChoice);QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,qqChoice->mapToScene(qqChoice->boundingRect().center()).toPoint());QTRY_VERIFY(visual(w->contentItem(),"discoverPage")->property("qqSelected").toBool());QTRY_VERIFY(!menu->property("visible").toBool());
        QVERIFY(chooseOnlineSource(w,1));w->resize(1240,790);QTest::qWait(500);if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath("qq-header-wide.png"));
        for(const auto source:{4,2,3,1,0}){
            QVERIFY(chooseOnlineSource(w,source));
            QTest::mouseClick(w,Qt::RightButton,Qt::NoModifier,account->mapToScene(QPointF(12,18)).toPoint());
            QVERIFY(opened(menu));
            auto *entry=visual(menuContent,"onlineQualityEntry");
            QVERIFY(entry);
            auto *videoEntry=visual(menuContent,source==4?"bilibiliAccountVideoQualityEntry":"neteaseAccountVideoQualityEntry");
            QVERIFY(videoEntry);
            QCOMPARE(videoEntry->isVisible(),source==0||source==4);
            QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,entry->mapToScene(entry->boundingRect().center()).toPoint());
            QVERIFY(opened(quality));
            auto *rows=quality->property("contentItem").value<QQuickItem *>();
            QVERIFY(rows);
            const QStringList keys=source==4?QStringList{"bilibiliAudio-standard","bilibiliAudio-high","bilibiliAudio-hires"}
                :source==2?QStringList{"onlineQuality-standard"}
                          :QStringList{"onlineQuality-standard","onlineQuality-exhigh","onlineQuality-lossless","onlineQuality-hires"};
            for(const auto &key:keys){
                auto *row=visual(rows,key);
                QVERIFY2(row&&row->isVisible()&&row->height()>0,qPrintable(key));
                QVERIFY2(rows->boundingRect().contains(row->mapToItem(rows,row->boundingRect().center())),qPrintable(key));
            }
            const auto name=QString("quality-platform-%1.png").arg(source);
            if(!folder.isEmpty())w->grabWindow().save(QDir(folder).filePath(name));
            if(source==4){
                QVERIFY(!visual(rows,"bilibiliVideoQuality-16"));
                QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,videoEntry->mapToScene(videoEntry->boundingRect().center()).toPoint());
                auto *videoMenu=w->findChild<QObject *>("bilibiliVideoQualityMenu");
                QVERIFY(videoMenu);
                QVERIFY(opened(videoMenu));
                w->grabWindow();
                QVERIFY(!quality->property("visible").toBool());
                auto *videoRows=videoMenu->property("contentItem").value<QQuickItem *>();
                QVERIFY(videoRows);
                QVERIFY(visual(videoRows,"bilibiliVideoQuality-16"));
                QVERIFY(visual(videoRows,"bilibiliVideoQuality-127"));
                QVERIFY(!visual(videoRows,"bilibiliAudio-hires"));
                auto *qualityChoice=visual(videoRows,"bilibiliVideoQuality-64");
                QVERIFY(qualityChoice);
                QTest::mouseClick(w,Qt::LeftButton,Qt::NoModifier,qualityChoice->mapToScene(qualityChoice->boundingRect().center()).toPoint());
                QTRY_VERIFY(!videoMenu->property("visible").toBool()&&!menu->property("visible").toBool());
                QCOMPARE(f.shell->bilibiliBridge()->quality(),QString("64"));
            }
            QVERIFY(QMetaObject::invokeMethod(menu,"close"));
            QTRY_VERIFY(!menu->property("visible").toBool()&&!quality->property("visible").toBool());
        }
        auto warnings = f.shell->warnings();
        // Platform artwork can be unavailable while exercising the public catalogs.
        warnings.removeIf([](const QString &warning) {
            return warning.startsWith("qrc:/qml/components/Artwork.qml:")
                && warning.endsWith(": QML QQuickImage: Online cover is unavailable");
        });
        QVERIFY2(warnings.isEmpty(), qPrintable(warnings.join('\n')));
    }
    void cloudSubscriptionsAndLocalMatchingStatistics(){
        Fixture f;QVERIFY(f.ok);
        QVariantMap playlist{{"provider","netease"},{"id","3778678"},{"name","Cloud fixture"},{"cover","https://example.invalid/cover.jpg"},{"count",200}};
        const auto key=f.shell->libraryBridge()->pinCloudPlaylist(playlist);QVERIFY(key!="0");QCOMPARE(f.shell->libraryBridge()->pinCloudPlaylist(playlist),key);
        QCOMPARE(f.library.playlists().size(),1);QCOMPARE(f.library.playlists().first().provider,QString("netease"));QCOMPARE(f.library.playlists().first().count,200);
        f.shell->playlistModel()->refresh();QVERIFY(f.shell->playlistModel()->get(0).value("cloud").toBool());QCOMPARE(f.shell->libraryBridge()->cloudPlaylist(key).value("id").toString(),QString("3778678"));
        Track local;local.id=123;local.title="A Beautiful Song";local.artist="Artist Name";local.duration=180000;Track remote=local;remote.title="A beautiful-song";
        QCOMPARE(matchOnlineTrack(remote,{local}),qint64(123));remote.title+=" (Live)";QCOMPARE(matchOnlineTrack(remote,{local}),qint64(0));remote=local;remote.artist="Another Artist";QCOMPARE(matchOnlineTrack(remote,{local}),qint64(0));remote=local;remote.duration+=30000;QCOMPARE(matchOnlineTrack(remote,{local}),qint64(0));remote=local;auto duplicate=local;duplicate.id=456;QCOMPARE(matchOnlineTrack(remote,{local,duplicate}),qint64(0));
        QCOMPARE(matchOnlineTrack(remote,{local,duplicate},false),local.id);remote.duration=0;QCOMPARE(matchOnlineTrack(remote,{local}),local.id);remote.title="A Beautiful Songs";QCOMPARE(matchOnlineTrack(remote,{local}),qint64(0));remote=local;
        remote.hash="netease:statistics-fixture";remote.duration=1000;const auto heard=f.library.totalHeard(),plays=f.library.totalPlays();auto session=f.library.startOnlineSession(remote);QVERIFY(session.id);
        QVERIFY(f.library.saveOnlineSession(session,800,80));QCOMPARE(f.library.totalHeard(),heard+800);QCOMPARE(f.library.totalPlays(),plays+1);
        session.sought=true;QVERIFY(f.library.saveOnlineSession(session,0,80));QCOMPARE(f.library.totalPlays(),plays);QCOMPARE(f.library.trackCount(),qint64(2));
        QVERIFY(f.shell->libraryBridge()->deletePlaylist(key));QCOMPARE(f.library.playlists().size(),0);
    }
    void matchedOnlinePlaybackAccumulatesOnTheLocalSong(){
        Fixture f;QVERIFY(f.ok);Track local=f.a;local.id=0;local.hash="matched-listening-fixture";local.title="Association Fixture";local.artist="Fixture Artist";local.duration=60000;
        const auto localId=f.library.insert(local);QVERIFY(localId>0);auto *facade=f.shell->facade();QObject::disconnect(facade,nullptr,f.shell->onlineMusicBridge(),nullptr);
        connect(facade,&PlaybackFacade::onlineSourceRequested,facade,[&](qint64 id){facade->setOnlineSource(id,QUrl::fromLocalFile(f.library.absolute(f.a.file)));});
        Track remote=local;remote.id=OnlineMusicBridge::TrackBase+991;remote.hash="netease:991";remote.title="association fixture";
        facade->playOnline({remote},remote.id);QCOMPARE(facade->current().matchedLocalId,localId);QCOMPARE(f.shell->playbackBridge()->matchedLocalTrackId(),QString::number(localId));
        QVERIFY(QTest::qWaitFor([&]{return facade->playing()&&f.library.track(localId).heard>500;},5000));facade->stopOnline();QVERIFY(f.library.track(localId).heard>500);QCOMPARE(f.library.trackCount(),qint64(3));
    }
    void automaticNcmDownloadRestoresBothCodecsAndBlocksDuplicates(){
        const auto fixtures=qEnvironmentVariable("RELAXER_NCM_FIXTURES");if(fixtures.isEmpty())QSKIP("Owned audio fixtures are opt-in");
        Fixture f;QVERIFY(f.ok);QVERIFY(f.shell->settingsBridge()->setPreference("automaticDownloadImport",false));TranslationHttpMock server;QVERIFY(server.listen());auto *downloads=f.shell->onlineDownloadBridge();QSignalSpy completed(downloads,&OnlineDownloadBridge::downloaded);
        int index=0;for(const auto &format:{QString("mp3"),QString("flac")}){
            QFile input(QDir(fixtures).filePath("fixture-"+format+".ncm")),original(QDir(fixtures).filePath("fixture."+format));QVERIFY(input.open(QIODevice::ReadOnly));QVERIFY(original.open(QIODevice::ReadOnly));const auto expected=original.readAll();
            server.enqueue(input.readAll());QVariantMap row{{"provider","netease"},{"id",QString::number(++index)},{"title","NCM fixture "+format},{"artist","Test Artist"},{"duration",1200}};
            const auto base=f.dir.filePath("restored-"+format);QVERIFY(downloads->downloadTo(row,server.baseUrl().resolved(QUrl("/fixture.ncm")),"ncm",base+".mp3"));
            QVERIFY2(QTest::qWaitFor([&]{return !downloads->busy();},10000),qPrintable(downloads->status()));QVERIFY2(completed.count()==index,qPrintable(downloads->status()));
            QFile output(base+"."+format);QVERIFY2(output.open(QIODevice::ReadOnly),qPrintable(downloads->status()));QCOMPARE(output.readAll(),expected);
            QVERIFY(downloads->isDownloaded("netease",row));const auto requests=server.requestCount();QVERIFY(!downloads->downloadTo(row,server.baseUrl(),"ncm",f.dir.filePath("duplicate.mp3")));QTest::qWait(30);QCOMPARE(server.requestCount(),requests);
            auto otherPlatform=row;otherPlatform["provider"]="qq";otherPlatform["mid"]="cross-provider-"+format;QTRY_VERIFY(downloads->isDownloaded("qq",otherPlatform));QVERIFY(!downloads->downloadTo(otherPlatform,server.baseUrl(),"mp3",f.dir.filePath("cross-provider.mp3")));QCOMPARE(server.requestCount(),requests);
            OnlineDownloadBridge reopened(&f.library);QVERIFY(reopened.isDownloaded("netease",row));QTRY_VERIFY(reopened.isDownloaded("qq",otherPlatform));
            QVERIFY(output.remove());QVERIFY(!downloads->isDownloaded("netease",row));QVERIFY(!downloads->isDownloaded("qq",otherPlatform));
        }
        const auto local=f.library.track(f.a.id);QVariantMap existing{{"provider","netease"},{"id","existing-local"},{"title",local.title},{"artist",local.artist},{"duration",local.duration}};
        QTRY_VERIFY(downloads->isDownloaded("netease",existing));QVERIFY(!downloads->downloadTo(existing,server.baseUrl(),"mp3",f.dir.filePath("blocked.mp3")));QCOMPARE(server.requestCount(),2);
        qInfo()<<"NCM MP3/FLAC restored byte-for-byte; repeated downloads and existing local tracks blocked before media request";
    }
    void bilibiliDownloadSupportsAudioAndVideoModes(){
        Fixture f;
        QVERIFY(f.ok);
        const auto generate=[&](const QStringList &options,const QString &path){
            QProcess ffmpeg;
            ffmpeg.start(toolPath("ffmpeg"),QStringList{"-v","error"}+options+QStringList{"-t","2","-y",path});
            if(!ffmpeg.waitForFinished(12000)||ffmpeg.exitCode()!=0)return QByteArray{};
            QFile file(path);
            return file.open(QIODevice::ReadOnly)?file.readAll():QByteArray{};
        };
        const auto audio=generate({"-f","lavfi","-i","sine=frequency=440","-c:a","aac","-movflags","+dash"},
                                  f.dir.filePath("audio.m4a"));
        const auto video=generate({"-f","lavfi","-i","color=blue:s=160x90:r=10","-c:v","mpeg4","-movflags","+dash"},
                                  f.dir.filePath("video.mp4"));
        QVERIFY(!audio.isEmpty()&&!video.isEmpty());
        QImage artwork(160,90,QImage::Format_RGB32);
        artwork.fill(Qt::red);
        QPainter painter(&artwork);painter.fillRect(35,0,90,90,Qt::blue);painter.end();
        QByteArray cover;
        QBuffer coverBuffer(&cover);QVERIFY(coverBuffer.open(QIODevice::WriteOnly));QVERIFY(artwork.save(&coverBuffer,"PNG"));
        TranslationHttpMock cdn;
        QVERIFY(cdn.listen());
        auto *downloads=f.shell->onlineDownloadBridge();
        const auto customMusic=f.dir.filePath("downloaded music");
        QVERIFY(QDir().mkpath(customMusic));
        QVERIFY(downloads->setMusicDirectory(QUrl::fromLocalFile(customMusic)));
        auto *w=f.shell->window();QVERIFY(f.shell->appBridge()->navigate(3));
        QTRY_VERIFY(visual(w->contentItem(),"openPrivateFormatConversion"));
        auto *storageCard=visual(w->contentItem(),"settingsStorageCard");
        auto *directoryGroup=visual(w->contentItem(),"dataRootRow");
        auto *cacheGroup=visual(w->contentItem(),"settingsCacheGroup");
        auto *downloadGroup=visual(w->contentItem(),"settingsDownloadGroup");
        auto *formatGroup=visual(w->contentItem(),"settingsFormatGroup");
        auto *conversionEntry=visual(w->contentItem(),"openPrivateFormatConversion");
        QVERIFY(storageCard&&directoryGroup&&cacheGroup&&downloadGroup&&formatGroup);
        QCOMPARE(storageCard->property("title").toString(),QString("下载与缓存"));
        QCOMPARE(downloadGroup->property("title").toString(),QString("下载"));
        QCOMPARE(formatGroup->property("title").toString(),QString("格式"));
        QVERIFY(visual(formatGroup,"openPrivateFormatConversion")==conversionEntry);
        QVERIFY(visual(downloadGroup,"automaticDownloadConversion"));
        QVERIFY(visual(downloadGroup,"automaticDownloadImport"));
        QCOMPARE(f.shell->settingsBridge()->values().value("videoDownloadMode").toInt(),0);
        for(const auto width:{1240,414}){
            w->resize(width,790);
            QTRY_VERIFY(directoryGroup->y()<cacheGroup->y()&&cacheGroup->y()<downloadGroup->y()&&downloadGroup->y()<formatGroup->y());
            auto *audioOnly=visual(downloadGroup,"videoDownloadModeOption-0");
            auto *audioAndVideo=visual(downloadGroup,"videoDownloadModeOption-1");
            QVERIFY(audioOnly&&audioAndVideo);
            QTRY_VERIFY(audioOnly->isVisible()&&audioAndVideo->isVisible());
            QVERIFY(audioOnly->property("primary").toBool());
            QVERIFY(!audioAndVideo->property("primary").toBool());
            QVERIFY(QMetaObject::invokeMethod(audioAndVideo,"clicked"));
            QTRY_VERIFY(audioAndVideo->property("primary").toBool());
            QVERIFY(!audioOnly->property("primary").toBool());
            QCOMPARE(f.library.setting("videoDownloadMode").toInt(),1);
            QVERIFY(QMetaObject::invokeMethod(audioOnly,"clicked"));
            QTRY_VERIFY(audioOnly->property("primary").toBool());
        }
        QVERIFY(f.shell->settingsBridge()->values().value("automaticDownloadConversion").toBool());
        QVERIFY(f.shell->settingsBridge()->values().value("automaticDownloadImport").toBool());
        QVERIFY(QMetaObject::invokeMethod(visual(w->contentItem(),"openPrivateFormatConversion"),"clicked"));
        QTRY_VERIFY(visual(w->contentItem(),"choosePrivateAudioFiles"));
        auto *keyInput=visual(w->contentItem(),"privateAudioKey");
        QVERIFY(keyInput);
        QCOMPARE(keyInput->property("background").value<QObject *>()->property("radius").toInt(),8);
        QCOMPARE(keyInput->property("echoMode").toInt(),2);
        QVERIFY(QMetaObject::invokeMethod(visual(w->contentItem(),"privateFormatConversionPageBack"),"clicked"));
        QTRY_VERIFY(visual(w->contentItem(),"openPrivateFormatConversion")->isVisible());
        QSignalSpy completed(downloads,&OnlineDownloadBridge::downloaded);
        QObject::disconnect(downloads,&OnlineDownloadBridge::resolveRequested,nullptr,nullptr);
        const QVariantMap row{{"id","BVfixture"},{"provider","bilibili"},{"title","Bili fixture"},{"artist","Test author"},
            {"duration",2000},{"cover",cdn.baseUrl().resolved(QUrl("/cover"))}};
        connect(downloads,&OnlineDownloadBridge::resolveRequested,downloads,
                [&](QVariantMap song,const QString &){
            if(song.value("_downloadVideo").toBool())song["_downloadVideoUrls"]=QVariantList{cdn.baseUrl().resolved(QUrl("/video"))};
            song["_downloadBackups"]=QVariantList{cdn.baseUrl().resolved(QUrl("/audio-backup"))};
            downloads->chooseDestination(song,cdn.baseUrl().resolved(QUrl("/audio")),"m4a");
        });
        cdn.enqueue({},403);cdn.enqueue(audio);cdn.enqueue(cover);
        const auto originalTrackCount=f.library.trackCount();
        downloads->enqueue("bilibili",row,"80");
        QTRY_VERIFY_WITH_TIMEOUT(!downloads->busy(),15000);
        QVERIFY2(completed.size()==1,qPrintable(downloads->status()));
        QCOMPARE(cdn.requestCount(),3);
        const auto audioPath=completed.first().first().toString();
        QVERIFY(audioPath.endsWith(".m4a"));
        QCOMPARE(QFileInfo(audioPath).absolutePath(),downloads->musicDirectory());
        QTRY_COMPARE_WITH_TIMEOUT(f.library.trackCount(),originalTrackCount+1,12000);
        QTRY_COMPARE(f.shell->libraryModel()->count(),originalTrackCount+1);
        const auto tracks=f.library.tracks();
        const auto found=std::find_if(tracks.cbegin(),tracks.cend(),[](const auto &track){return track.title=="Bili fixture";});
        QVERIFY(found!=tracks.cend());
        QVERIFY(!isVideoTrack(*found));
        QCOMPARE(f.library.absolute(found->file),audioPath);
        const QImage importedCover(f.library.absolute(found->cover));
        QVERIFY(!importedCover.isNull());
        QCOMPARE(importedCover.width(),importedCover.height());
        QVERIFY(importedCover.pixelColor(1,importedCover.height()/2).blue()>220);
        QVERIFY(f.shell->settingsBridge()->setPreference("videoDownloadMode",1));
        QVERIFY(!downloads->isDownloaded("bilibili",row));
        cdn.enqueue(audio);cdn.enqueue(video);
        downloads->enqueue("bilibili",row,"80");
        QVERIFY(f.shell->settingsBridge()->setPreference("automaticDownloadImport",false));
        QCOMPARE(downloads->downloadDirectory(),QDir(f.library.root()).filePath("Downloads"));
        QTRY_VERIFY_WITH_TIMEOUT(!downloads->busy(),15000);
        QVERIFY2(completed.size()==2,qPrintable(downloads->status()));
        const auto videoPath=completed.at(1).first().toString();
        QVERIFY(videoPath.endsWith(".mp4"));
        QProcess probe;
        probe.start(toolPath("ffprobe"),{"-v","error","-show_entries","stream=codec_type","-of","csv=p=0",videoPath});
        QVERIFY(probe.waitForFinished(10000));QCOMPARE(probe.exitCode(),0);
        const auto tracksFound=probe.readAllStandardOutput();
        QVERIFY(tracksFound.contains("audio")&&tracksFound.contains("video"));
        QCOMPARE(QFileInfo(videoPath).absolutePath(),downloads->musicDirectory());
        QTRY_COMPARE_WITH_TIMEOUT(f.library.trackCount(),originalTrackCount+2,12000);
        QTRY_COMPARE(f.shell->libraryModel()->count(),originalTrackCount+2);
        const auto imported=f.library.tracks();
        QVERIFY(std::any_of(imported.cbegin(),imported.cend(),[&](const Track &track){
            return isVideoTrack(track)&&f.library.absolute(track.file)==videoPath;
        }));
        QTRY_COMPARE(downloads->task("bilibili",row).value("importState").toString(),QString("imported"));
        QVERIFY(QFileInfo::exists(audioPath));
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }

    void privateDownloadRetainsOriginalUntilExplicitConversion(){
        const auto fixtures=qEnvironmentVariable("RELAXER_PRIVATE_AUDIO_FIXTURES");
        if(fixtures.isEmpty())QSKIP("Synthetic private format fixtures are opt-in");
        Fixture f;QVERIFY(f.ok);
        auto *downloads=f.shell->onlineDownloadBridge();
        const auto path=QDir(fixtures).filePath("fixture.qmc0");
        QFile file(path);QVERIFY(file.open(QIODevice::ReadOnly));
        const auto raw=file.readAll();
        QVERIFY(f.shell->settingsBridge()->setPreference("automaticDownloadConversion",false));
        TranslationHttpMock cdn;QVERIFY(cdn.listen());
        cdn.enqueue(raw);
        QSignalSpy completed(downloads,&OnlineDownloadBridge::downloaded);
        const QVariantMap row{{"provider","qq"},{"id","private-test"},{"mid","private-test"},{"title","Private fixture"}};
        const auto target=f.dir.filePath("QQ-private.mp3");
        QVERIFY(downloads->downloadTo(row,cdn.baseUrl(),"qmc0",target));
        QTRY_VERIFY(!downloads->busy());
        QCOMPARE(downloads->task("qq",row).value("state").toString(),QString("needsConversion"));
        QCOMPARE(completed.size(),0);
        const auto pending=downloads->pendingConversions();
        QCOMPARE(pending.size(),1);
        const auto input=pending.first().toMap().value("fileUrl").toUrl();
        QCOMPARE(pending.first().toMap().value("format").toString(),QString("QMC0"));
        auto *w=f.shell->window();
        w->resize(414,790);
        QVERIFY(f.shell->appBridge()->navigate(3));
        QTRY_VERIFY(visual(w->contentItem(),"openPrivateFormatConversion"));
        QVERIFY(QMetaObject::invokeMethod(visual(w->contentItem(),"openPrivateFormatConversion"),"clicked"));
        QTRY_VERIFY(visual(w->contentItem(),"privateAudioQueueList"));
        auto *list=visual(w->contentItem(),"privateAudioQueueList");
        auto *form=visual(w->contentItem(),"privateAudioConversionForm");
        QVERIFY(form);
        QVERIFY(visual(w->contentItem(),"privateAudioFormatList"));
        QTRY_COMPARE(list->property("count").toInt(),1);
        const QVariant originalUrl=QUrl::fromLocalFile(path);
        const QVariant duplicatedFiles=QVariantList{originalUrl,originalUrl,input};
        QVERIFY(QMetaObject::invokeMethod(form,"addFiles",Q_ARG(QVariant,duplicatedFiles)));
        QTRY_COMPARE(list->property("count").toInt(),2);
        QVERIFY(QMetaObject::invokeMethod(form,"removeFile",Q_ARG(QVariant,originalUrl)));
        QTRY_COMPARE(list->property("count").toInt(),1);
        const auto output=QUrl::fromLocalFile(f.dir.filePath("converted"));
        {
            OnlineDownloadBridge reopened(&f.library);
            QCOMPARE(reopened.pendingConversions().size(),1);
            QCOMPARE(reopened.task("qq",row).value("state").toString(),QString("needsConversion"));
        }
        downloads->convertFiles({input},output,{},false);
        QTRY_VERIFY(!downloads->conversionBusy());
        QCOMPARE(downloads->conversionResults().size(),1);
        const auto result=downloads->conversionResults().first().toMap();
        QVERIFY2(result.value("error").toString().isEmpty(),qPrintable(result.value("error").toString()));
        QCOMPARE(result.value("state").toString(),QString("completed"));
        QCOMPARE(result.value("fileUrl").toUrl(),input);
        QTRY_COMPARE(list->property("count").toInt(),0);
        auto *resultList=visual(w->contentItem(),"privateAudioResultList");
        QVERIFY(resultList);
        QTRY_COMPARE(resultList->property("count").toInt(),1);
        QCOMPARE(downloads->pendingConversions().size(),0);
        QCOMPARE(downloads->task("qq",row).value("state").toString(),QString("completed"));
        QFile original(input.toLocalFile());QVERIFY(original.open(QIODevice::ReadOnly));QCOMPARE(original.readAll(),raw);
        QFile converted(QDir(output.toLocalFile()).filePath(result.value("outputName").toString()));
        QFile reference(QDir(fixtures).filePath("fixture.flac"));
        QVERIFY(converted.open(QIODevice::ReadOnly)&&reference.open(QIODevice::ReadOnly));
        QCOMPARE(converted.readAll(),reference.readAll());
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }

    void restoresSupportedPrivateAudioWithoutChangingTheCodec(){
        const auto fixtures=qEnvironmentVariable("RELAXER_PRIVATE_AUDIO_FIXTURES");
        if(fixtures.isEmpty())QSKIP("Synthetic private format fixtures are opt-in");
        Fixture f;QVERIFY(f.ok);
        const QDir input(fixtures);
        auto *downloads=f.shell->onlineDownloadBridge();
        QFile baseline(input.filePath("fixture.flac"));
        QVERIFY(baseline.open(QIODevice::ReadOnly));
        const auto expected=baseline.readAll();
        for(const auto &extension:QStringList{"qmc0","mflac","mgg","kgm","vpr","qishui"}){
            const auto source=input.filePath("fixture."+extension);
            const auto output=f.dir.filePath("converted-"+extension);
            QVERIFY(QFileInfo::exists(source));
            const auto key=extension=="qishui"?QString("0123456789abcdef0123456789abcdef"):QString();
            if(extension=="qishui"){
                downloads->convertFiles({QUrl::fromLocalFile(source)},QUrl::fromLocalFile(output),"bad-key",false);
                QTRY_VERIFY(!downloads->conversionBusy());
                QVERIFY(!downloads->conversionResults().first().toMap().value("error").toString().isEmpty());
            }
            downloads->convertFiles({QUrl::fromLocalFile(source)},QUrl::fromLocalFile(output),key,false);
            QTRY_VERIFY(!downloads->conversionBusy());
            const auto result=downloads->conversionResults().first().toMap();
            QVERIFY2(result.value("error").toString().isEmpty(),qPrintable(extension+": "+result.value("error").toString()));
            const auto path=QDir(output).filePath(result.value("outputName").toString());
            if(extension=="qishui"){
                const auto packets=[&](const QString &file){
                    QProcess ffmpeg;
                    ffmpeg.start(toolPath("ffmpeg"),{"-v","error","-i",file,"-map","0:a:0","-c","copy","-f","adts","pipe:1"});
                    if(!ffmpeg.waitForFinished(10000)||ffmpeg.exitCode()!=0)return QByteArray{};
                    return ffmpeg.readAllStandardOutput();
                };
                const auto restored=packets(path);
                QVERIFY(!restored.isEmpty());
                QCOMPARE(restored,packets(input.filePath("fixture.m4a")));
            }else{
                QFile restored(path);QVERIFY(restored.open(QIODevice::ReadOnly));QCOMPARE(restored.readAll(),expected);
            }
        }
    }

    void downloadRejectsAnUnannouncedPreviewAndRestoresAuthorizedCenc(){
        const auto fixtures=qEnvironmentVariable("RELAXER_PRIVATE_AUDIO_FIXTURES");
        if(fixtures.isEmpty())QSKIP("Synthetic private format fixtures are opt-in");
        Fixture f;QVERIFY(f.ok);
        QVERIFY(f.shell->settingsBridge()->setPreference("automaticDownloadImport",false));
        auto *downloads=f.shell->onlineDownloadBridge();
        TranslationHttpMock cdn;QVERIFY(cdn.listen());
        QSignalSpy completed(downloads,&OnlineDownloadBridge::downloaded);
        QFile shortAudio(QDir(fixtures).filePath("fixture.mp3"));QVERIFY(shortAudio.open(QIODevice::ReadOnly));
        cdn.enqueue(shortAudio.readAll());
        const QVariantMap preview{{"provider","qq"},{"id","preview"},{"mid","preview"},{"duration",180000},
            {"title","Hidden preview"},{"_downloadCheckDuration",true}};
        QVERIFY(downloads->downloadTo(preview,cdn.baseUrl(),"mp3",f.dir.filePath("preview.mp3")));
        QTRY_VERIFY(!downloads->busy());
        QCOMPARE(downloads->task("qq",preview).value("state").toString(),QString("failed"));
        QVERIFY(downloads->status().contains("试听"));
        QVERIFY(!QFileInfo::exists(f.dir.filePath("preview.mp3")));
        QCOMPARE(completed.size(),0);
        auto *feedback=f.shell->feedbackBridge();
        QTRY_VERIFY(feedback->visible());
        QCOMPARE(feedback->current().value("source").toString(),QString("Download"));
        auto *message=visual(f.shell->window()->contentItem(),"feedbackMessage");
        QVERIFY(message);
        QTRY_VERIFY(message->isVisible()&&message->property("text").toString().contains("试听"));

        QFile source(QDir(fixtures).filePath("fixture.qishui"));QVERIFY(source.open(QIODevice::ReadOnly));
        cdn.enqueue(source.readAll());
        const QString key="0123456789abcdef0123456789abcdef";
        QByteArray spade(1,'\0');
        QByteArray clear="0"+key.toLatin1();
        for(qsizetype n=0;n<clear.size();++n){
            int ones=0;for(auto bits=n;bits;bits&=bits-1)++ones;
            const auto prev=n==0?0xfa:n==1?0x55:quint8(spade[n-1]);
            spade.append(char((quint8(clear[n])+ones+21)^prev));
        }
        spade[0]=char(quint8(spade[1])^quint8(spade[2])^48);
        QCOMPARE(cencKey(QString::fromLatin1(spade.toBase64())).toHex(),key.toLatin1());
        const QVariantMap protectedAudio{{"provider","qishui"},{"id","protected-fixture"},
            {"title","Protected fixture"},{"_downloadKey",QString::fromLatin1(spade.toBase64())}};
        QVERIFY(downloads->downloadTo(protectedAudio,cdn.baseUrl(),"qishui",f.dir.filePath("protected.mp3")));
        QTRY_VERIFY(!downloads->busy());
        QVERIFY2(completed.size()==1,qPrintable(downloads->status()));
        QVERIFY(completed.first().first().toString().endsWith(".m4a"));
        QCOMPARE(downloads->pendingConversions().size(),0);
    }

    void liveDownloadPlatform_data(){
        QTest::addColumn<QString>("provider");
        QTest::addColumn<bool>("video");
        for(const auto *name:{"netease","qq","qishui","kugou","bilibili"})QTest::newRow(name)<<QString(name)<<false;
        QTest::newRow("bilibili-video")<<QString("bilibili")<<true;
    }
    void liveDownloadPlatform(){
        if(!qEnvironmentVariableIsSet("RELAXER_DOWNLOAD_PLATFORM_SESSIONS"))QSKIP("Live platform export is opt-in");
        QFETCH(QString,provider);
        QFETCH(bool,video);
        Fixture f;QVERIFY(f.ok);
        QVERIFY(f.shell->settingsBridge()->setPreference("videoDownloadMode",video?1:0));
        const QDir sessions(qEnvironmentVariable("RELAXER_DOWNLOAD_PLATFORM_SESSIONS"));
        const auto filename=provider+"-session.bin";
        if(QFileInfo::exists(sessions.filePath(filename))){
            const auto folder=QDir(f.library.root()).filePath("Online");
            QVERIFY(QDir().mkpath(folder));
            QVERIFY(QFile::copy(sessions.filePath(filename),QDir(folder).filePath(filename)));
        }
        QVariantList rows;
        AdditionalMusicBridge *additionalSource=nullptr;
        if(provider=="bilibili"){
            rows.append(QVariantMap{{"id","BV1GJ411x7h7"},{"title","Bilibili download test"},{"provider","bilibili"}});
        }else if(provider=="netease"){
            auto *source=f.shell->onlineMusicBridge();
            source->activate();
            QVERIFY(QTest::qWaitFor([&]{return !source->busy();},20000));
            source->search("莫扎特");
            QVERIFY(QTest::qWaitFor([&]{return !source->busy()&&!source->songs().isEmpty();},20000));
            rows=source->songs();
        }else if(provider=="qq"){
            auto *source=f.shell->qqMusicBridge();
            source->activate();
            QVERIFY(QTest::qWaitFor([&]{return !source->busy();},20000));
            source->search("莫扎特");
            QVERIFY(QTest::qWaitFor([&]{return !source->busy()&&!source->songs().isEmpty();},20000));
            rows=source->songs();
        }else{
            auto *context=qmlEngine(f.shell->window())->rootContext();
            const auto key=provider=="qishui"?"sodaMusic":"kugouMusic";
            auto *source=qobject_cast<AdditionalMusicBridge *>(context->contextProperty(key).value<QObject *>());
            QVERIFY(source);
            additionalSource=source;
            source->activate();
            QVERIFY(QTest::qWaitFor([&]{return !source->busy();},20000));
            source->search("莫扎特");
            QVERIFY2(QTest::qWaitFor([&]{return !source->busy()&&!source->songs().isEmpty();},20000),qPrintable(source->status()));
            rows=source->songs();
        }
        auto *downloads=f.shell->onlineDownloadBridge();
        QSignalSpy completed(downloads,&OnlineDownloadBridge::downloaded);
        const auto originalTrackCount=f.library.trackCount();
        const auto requested=qEnvironmentVariable("RELAXER_DOWNLOAD_PLATFORM_QUALITY","standard");
        QStringList errors;
        QString downloadedId;
        int tried=0;
        for(const auto &item:rows){
            const auto row=item.toMap();
            if(row.value("requiresSubscription").toBool()||row.value("id").toString().isEmpty())continue;
            downloads->enqueue(provider,row,provider=="bilibili"?"64":requested);
            QVERIFY(QTest::qWaitFor([&]{return !downloads->busy();},50000));
            if(!completed.isEmpty()){
                const auto task=downloads->task(provider,row);
                QCOMPARE(task.value("state").toString(),QString("completed"));
                const auto note=task.value("qualityNote").toString();
                QProcess probe;
                probe.start(toolPath("ffprobe"),{"-v","error","-select_streams","a:0","-show_entries",
                    "stream=codec_name,bit_rate,sample_rate","-of","csv=p=0",completed.first().first().toString()});
                QVERIFY(probe.waitForFinished(10000));QCOMPARE(probe.exitCode(),0);
                qInfo().noquote()<<provider<<"audio stream (codec, sample rate, bitrate):"<<probe.readAllStandardOutput().trimmed();
                if((provider=="qq"||provider=="kugou")&&(requested=="hires"||requested=="lossless")
                    &&QFileInfo(completed.first().first().toString()).suffix()=="mp3")
                    QVERIFY2(note.startsWith("MP3 ")&&note.endsWith(" kbps"),qPrintable(note));
                if(!note.isEmpty())qInfo().noquote()<<provider<<note;
                downloadedId=row.value("id").toString();
                break;
            }
            errors<<downloads->status();
            if(++tried==5)break;
        }
        QVERIFY2(!completed.isEmpty(),qPrintable(provider+": "+errors.join(" / ")));
        const QFileInfo saved(completed.first().first().toString());
        QVERIFY(saved.isFile()&&saved.size()>0);
        if(video){
            QCOMPARE(saved.suffix(),QString("mp4"));
            QCOMPARE(saved.absolutePath(),downloads->musicDirectory());
            QTRY_COMPARE_WITH_TIMEOUT(f.library.trackCount(),originalTrackCount+1,12000);
            QTRY_COMPARE(f.shell->libraryModel()->count(),originalTrackCount+1);
            const auto tracks=f.library.tracks();
            QVERIFY(std::any_of(tracks.cbegin(),tracks.cend(),[&](const Track &track){
                return isVideoTrack(track)&&f.library.absolute(track.file)==saved.absoluteFilePath();
            }));
        }
        qInfo().noquote()<<provider<<"exported"<<saved.suffix()<<"and passed the download queue";
        if(additionalSource&&qEnvironmentVariableIsSet("RELAXER_VERIFY_PLATFORM_PLAYBACK")){
            additionalSource->setQuality(requested);
            auto *facade=f.shell->facade();
            QSignalSpy failures(facade,&PlaybackFacade::playbackFailure);
            additionalSource->playSong(downloadedId);
            QVERIFY(QTest::qWaitFor([&]{return (facade->playing()&&facade->position()>1000)||!failures.isEmpty();},25000));
            QVERIFY2(failures.isEmpty()&&facade->playing(),qPrintable(additionalSource->status()));
            QCOMPARE(facade->current().hash,provider+":"+downloadedId);
            QVERIFY(!facade->current().onlineMetadata.value("preview").toBool());
            qInfo().noquote()<<provider<<"played the selected full song";
        }
    }
    void liveKugouPreviewPlayback(){
        if(!qEnvironmentVariableIsSet("RELAXER_KUGOU_PREVIEW"))QSKIP("Live Kugou preview check is opt-in");
        const QDir sessions(qEnvironmentVariable("RELAXER_DOWNLOAD_PLATFORM_SESSIONS"));
        Fixture f;QVERIFY(f.ok);
        const auto online=QDir(f.library.root()).filePath("Online");
        QVERIFY(QDir().mkpath(online));
        QVERIFY(QFile::copy(sessions.filePath("kugou-session.bin"),QDir(online).filePath("kugou-session.bin")));
        auto *context=qmlEngine(f.shell->window())->rootContext();
        auto *kugou=qobject_cast<AdditionalMusicBridge *>(context->contextProperty("kugouMusic").value<QObject *>());
        QVERIFY(kugou);
        kugou->activate();
        QVERIFY(QTest::qWaitFor([&]{return kugou->loggedIn()&&!kugou->busy();},20000));
        kugou->setQuality("hires");
        kugou->search("红尘误此生 宋晓峰");
        QVERIFY(QTest::qWaitFor([&]{return !kugou->catalogLoading()&&!kugou->songs().isEmpty();},20000));
        const auto rows=kugou->songs();
        const auto song=std::find_if(rows.cbegin(),rows.cend(),[](const auto &item){
            const auto row=item.toMap();
            return row.value("title").toString()=="红尘误此生"&&row.value("artist").toString()=="宋晓峰";
        });
        QVERIFY(song!=rows.cend());
        const auto row=song->toMap();
        auto *facade=f.shell->facade();
        QSignalSpy failures(facade,&PlaybackFacade::playbackFailure);
        QSignalSpy requests(facade,&PlaybackFacade::onlineSourceRequested);
        kugou->playSong(row.value("id").toString());
        QVERIFY2(QTest::qWaitFor([&]{return (facade->playing()&&facade->position()>1000)||!failures.isEmpty();},25000),
                 qPrintable(kugou->status()));
        QVERIFY2(failures.isEmpty(),qPrintable(kugou->status()));
        QCOMPARE(requests.size(),1);
        QCOMPARE(facade->current().id,row.value("internalId").toLongLong());
        QVERIFY(f.shell->playbackBridge()->audioPreview());
        QVERIFY(facade->duration()>59000&&facade->duration()<61000);
        facade->pause();
        QTRY_VERIFY(facade->seekable()&&!facade->playing());
        facade->seek(30000);
        QTRY_VERIFY(qAbs(facade->position()-30000)<500);
        facade->toggle();
        QTRY_VERIFY(facade->playing()&&facade->position()>30500);
        qInfo()<<"Kugou preview played; duration ms:"<<facade->duration();
    }
    void liveKugouPlaylistPlayback(){
        const auto sessions=qEnvironmentVariable("RELAXER_DOWNLOAD_PLATFORM_SESSIONS");
        const auto playlist=qEnvironmentVariable("RELAXER_KUGOU_PLAYLIST");
        if(sessions.isEmpty()||playlist.isEmpty())QSKIP("Live Kugou playlist check is opt-in");
        Fixture f;QVERIFY(f.ok);
        const auto online=QDir(f.library.root()).filePath("Online");
        QVERIFY(QDir().mkpath(online));
        QVERIFY(QFile::copy(QDir(sessions).filePath("kugou-session.bin"),QDir(online).filePath("kugou-session.bin")));
        auto *context=qmlEngine(f.shell->window())->rootContext();
        auto *kugou=qobject_cast<AdditionalMusicBridge *>(context->contextProperty("kugouMusic").value<QObject *>());
        QVERIFY(kugou);
        kugou->activate();
        QVERIFY2(QTest::qWaitFor([&]{return kugou->loggedIn()&&!kugou->busy();},20000),qPrintable(kugou->status()));
        kugou->setQuality("hires");
        kugou->openPlaylist(playlist);
        QVERIFY2(QTest::qWaitFor([&]{return !kugou->catalogLoading()&&!kugou->songs().isEmpty();},20000),qPrintable(kugou->status()));
        auto *facade=f.shell->facade();
        const auto rows=kugou->songs();
        QCOMPARE(rows.first().toMap().value("title").toString(),QString("白鸽与黑玫瑰"));
        QCOMPARE(rows.first().toMap().value("artist").toString(),QString("洛尘鞅_"));
        QVERIFY(rows.first().toMap().value("duration").toLongLong()>200000);
        int played=0,unavailable=0;
        for(const auto &item:rows.mid(0,8)){
            const auto row=item.toMap();
            QVERIFY(!row.value("artist").toString().isEmpty());
            const auto selected=row.value("internalId").toLongLong();
            QSignalSpy failures(facade,&PlaybackFacade::playbackFailure),requests(facade,&PlaybackFacade::onlineSourceRequested);
            kugou->playSong(row.value("id").toString());
            QVERIFY2(QTest::qWaitFor([&]{return (facade->playing()&&facade->position()>550)||!failures.isEmpty();},25000),
                     qPrintable(kugou->status()));
            QCOMPARE(facade->current().id,selected);
            QCOMPARE(requests.size(),1);
            if(failures.isEmpty()){
                QCOMPARE(facade->current().title,row.value("title").toString());
                QCOMPARE(facade->current().artist,row.value("artist").toString());
                QVERIFY(facade->duration()>1000);
                ++played;
            }else{
                ++unavailable;
                qInfo().noquote()<<"Kugou unavailable sample"<<row.value("title").toString()<<kugou->status();
            }
        }
        qInfo()<<"Kugou playlist total"<<rows.size()<<"played"<<played<<"unavailable"<<unavailable;
        QVERIFY(played>=4);
    }
    void liveDiscoveryCardsAndCloudSidebar(){
        if(!qEnvironmentVariableIsSet("RELAXER_DISCOVERY_LIVE_PROBE"))QSKIP("Public discovery catalog is opt-in");
        Fixture f;QVERIFY(f.ok);auto *w=f.shell->window();w->showNormal();w->resize(1240,790);
        QVERIFY(QMetaObject::invokeMethod(w,"navigateOriginal",Q_ARG(QVariant,1)));QTRY_COMPARE(f.shell->appBridge()->page(),4);
        auto *netease=f.shell->onlineMusicBridge();QVERIFY2(QTest::qWaitFor([&]{return !netease->busy()&&!netease->playlists().isEmpty();},20000),qPrintable(netease->status()));
        const auto folder=qEnvironmentVariable("RELAXER_DISCOVERY_SCREENSHOTS");if(!folder.isEmpty()){QDir().mkpath(folder);QTest::qWait(500);w->grabWindow().save(QDir(folder).filePath("discovery-netease-cards.png"));}
        netease->openPlaylist("3778678");QVERIFY2(QTest::qWaitFor([&]{return !netease->busy()&&netease->songs().size()==200;},20000),qPrintable(netease->status()));
        const auto key=f.shell->libraryBridge()->pinCloudPlaylist(netease->currentPlaylist());QVERIFY(key!="0");
        QTRY_VERIFY(visual(w->contentItem(),"sidebarPlaylist-"+key));auto *row=visual(w->contentItem(),"sidebarPlaylist-"+key);QVERIFY(row->property("cloud").toBool());
        QVERIFY(QMetaObject::invokeMethod(w,"openPlaylist",Q_ARG(QVariant,key)));QTRY_COMPARE(f.shell->appBridge()->page(),0);QTRY_COMPARE(f.shell->libraryBridge()->playlistId(),key);QTRY_COMPARE(f.shell->libraryModel()->count(),200);
        if(!folder.isEmpty()){QTest::qWait(600);w->grabWindow().save(QDir(folder).filePath("discovery-pinned-cloud.png"));}
        QVERIFY(QMetaObject::invokeMethod(w,"navigateOriginal",Q_ARG(QVariant,1)));QTRY_COMPARE(f.shell->appBridge()->page(),4);
        auto *qq=f.shell->qqMusicBridge();QVERIFY(chooseOnlineSource(w,1));
        QVERIFY2(QTest::qWaitFor([&]{return !qq->busy()&&!qq->playlists().isEmpty();},20000),qPrintable(qq->status()));
        QVERIFY(!qq->playlists().first().toMap().value("cover").toString().isEmpty());
        QVERIFY(visual(w->contentItem(),"onlinePlaylistCards")->isVisible());
        if(!folder.isEmpty()){QTest::qWait(500);w->grabWindow().save(QDir(folder).filePath("discovery-qq-cards.png"));w->resize(414,540);QTest::qWait(500);w->grabWindow().save(QDir(folder).filePath("discovery-narrow.png"));}
        qInfo()<<"Discovery cards Netease"<<netease->playlists().size()<<"QQ"<<qq->playlists().size()<<"cloud sidebar route verified";
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }
    void authorizedProviderDownloadResources(){
        if(!qEnvironmentVariableIsSet("RELAXER_DOWNLOAD_LIVE_PROBE"))QSKIP("Authorized download resource check is opt-in");
        Fixture f;QVERIFY(f.ok);QDir().mkpath(QDir(f.library.root()).filePath("Online"));
        for(const auto &provider:{QString("netease"),QString("qq")}){const auto source=qEnvironmentVariable(provider=="qq"?"RELAXER_QQ_SAVED_SESSION":"RELAXER_NETEASE_SAVED_SESSION");QVERIFY(!source.isEmpty());QVERIFY(QFile::copy(source,QDir(f.library.root()).filePath("Online/"+provider+"-session.bin")));}
        auto *netease=f.shell->onlineMusicBridge();auto *qq=f.shell->qqMusicBridge();auto *downloads=f.shell->onlineDownloadBridge();
        QObject::disconnect(netease,&OnlineMusicBridge::downloadReady,downloads,&OnlineDownloadBridge::chooseDestination);QObject::disconnect(qq,&QqMusicBridge::downloadReady,downloads,&OnlineDownloadBridge::chooseDestination);
        QSignalSpy neReady(netease,&OnlineMusicBridge::downloadReady),qqReady(qq,&QqMusicBridge::downloadReady);
        netease->activate();qq->activate();QVERIFY2(QTest::qWaitFor([&]{return netease->loggedIn()&&!netease->busy();},20000),qPrintable(netease->status()));QVERIFY2(QTest::qWaitFor([&]{return qq->loggedIn()&&!qq->busy();},20000),qPrintable(qq->status()));
        netease->search(QStringLiteral("莫扎特"));qq->search(QStringLiteral("莫扎特"));QVERIFY(QTest::qWaitFor([&]{return !netease->busy()&&!qq->busy()&&!netease->songs().isEmpty()&&!qq->songs().isEmpty();},20000));
        for(const auto &v:netease->songs()){netease->downloadSong(v.toMap().value("id").toString());QVERIFY(QTest::qWaitFor([&]{return !netease->busy();},20000));if(!neReady.isEmpty())break;}
        QVERIFY2(!neReady.isEmpty(),qPrintable(netease->status()));
        for(const auto &v:qq->songs()){const auto row=v.toMap();if(row.value("requiresSubscription").toBool())continue;qq->downloadSong(row.value("id").toString());QVERIFY(QTest::qWaitFor([&]{return !qq->busy();},20000));if(!qqReady.isEmpty())break;}
        QVERIFY2(!qqReady.isEmpty(),qPrintable(qq->status()));
        for(const auto *spy:{&neReady,&qqReady}){const auto arguments=spy->first();const auto row=arguments[0].toMap();const auto target=f.dir.filePath(row.value("provider").toString()+"-authorized.mp3");QVERIFY(downloads->downloadTo(row,arguments[1].toUrl(),arguments[2].toString(),target));QVERIFY2(QTest::qWaitFor([&]{return !downloads->busy();},45000),qPrintable(downloads->status()));QVERIFY2(downloads->isDownloaded(row.value("provider").toString(),row),qPrintable(downloads->status()));}
        qInfo()<<"Both authenticated providers resolved and saved an authorized audio resource to isolated temporary data";
    }
    void thumbnailIsImmediateAndDelayedOriginalCannotReplaceTheNextTrack(){
        Fixture f;QVERIFY(f.ok);auto *facade=f.shell->facade();auto *bridge=f.shell->playbackBridge();auto *cache=f.shell->onlineArtworkCache();
        QObject::disconnect(facade,nullptr,f.shell->onlineMusicBridge(),nullptr);
        TranslationHttpMock low,high;QVERIFY(low.listen());QVERIFY(high.listen());high.setHold(true);
        auto png=[](int edge,const QColor &color){QImage image(edge,edge,QImage::Format_RGB32);image.fill(color);QByteArray bytes;QBuffer buffer(&bytes);buffer.open(QIODevice::WriteOnly);image.save(&buffer,"PNG");return bytes;};
        for(int i=0;i<16;++i)low.enqueue(png(128,Qt::gray));
        Track a;a.id=OnlineMusicBridge::TrackBase+11;a.title="Progressive A";a.hash="netease:11";
        Track b=a;b.id++;b.title="Progressive B";b.hash="netease:12";
        const auto aPath=f.dir.filePath("original-a.png"),bPath=f.dir.filePath("original-b.png");
        cache->prepare(a,low.baseUrl().resolved(QUrl("/a.png")),high.baseUrl().resolved(QUrl("/a.png")),aPath);
        cache->prepare(b,low.baseUrl().resolved(QUrl("/b.png")),high.baseUrl().resolved(QUrl("/b.png")),bPath);
        connect(facade,&PlaybackFacade::onlineSourceRequested,facade,[&](qint64 id){facade->setOnlineSource(id,QUrl::fromLocalFile(f.library.absolute(f.a.file)));});
        int emptyChanges=0;connect(bridge,&PlaybackBridge::artworkChanged,bridge,[&]{if(bridge->coverUrl().isEmpty())++emptyChanges;});
        facade->playOnline({a,b},a.id);QCOMPARE(bridge->coverUrl(),QUrl(a.cover));
        auto *upcoming=f.shell->upcomingModel();upcoming->refresh();QCOMPARE(upcoming->firstCoverUrl(),QUrl(b.cover));
        QSignalSpy resets(upcoming,&QAbstractItemModel::modelReset);
        QTRY_VERIFY(bridge->coverUrl().isLocalFile());QTRY_VERIFY(upcoming->firstCoverUrl().isLocalFile());
        QCOMPARE(QImageReader(bridge->coverUrl().toLocalFile()).size(),QSize(128,128));QCOMPARE(high.requestCount(),0);QCOMPARE(resets.count(),0);
        auto *w=f.shell->window();w->showNormal();w->resize(1240,790);QVERIFY(QMetaObject::invokeMethod(w,"showLyrics"));
        QTRY_COMPARE(high.heldCount(),1);const auto firstLow=bridge->coverUrl();QVERIFY(firstLow.isLocalFile());QVERIFY(!QFileInfo::exists(aPath));
        auto *art=visual(w->contentItem(),"currentArtwork");QVERIFY(art);
        auto *canvas=art->property("imageItem").value<QObject *>();QVERIFY(canvas);
        auto loaded=[&]{bool ready=false;QMetaObject::invokeMethod(canvas,"isImageLoaded",Q_RETURN_ARG(bool,ready),Q_ARG(QUrl,art->property("displayedUrl").toUrl()));return ready;};
        QTRY_VERIFY(loaded());
        const auto folder=qEnvironmentVariable("RELAXER_PROGRESSIVE_ARTWORK_SCREENSHOTS");if(!folder.isEmpty()){QDir().mkpath(folder);w->grabWindow().save(QDir(folder).filePath("held-original-shows-thumbnail.png"));}
        bridge->next();QCOMPARE(facade->current().id,b.id);QVERIFY(bridge->coverUrl().isLocalFile());const auto secondLow=bridge->coverUrl();
        QTRY_COMPARE(high.heldCount(),2);high.enqueue(png(1024,Qt::red));QVERIFY(high.releaseHeld());QTRY_VERIFY(QFileInfo::exists(aPath));
        QCOMPARE(bridge->coverUrl(),secondLow);high.enqueue(png(1024,Qt::blue));QVERIFY(high.releaseHeld());
        QTRY_COMPARE(bridge->coverUrl(),QUrl::fromLocalFile(bPath));QTRY_VERIFY(loaded());
        QCOMPARE(art->property("activeDirection").toInt(),0);
        QCOMPARE(QImage(bPath).pixelColor(512,512),QColor(Qt::blue));QCOMPARE(emptyChanges,0);QVERIFY(facade->playing());
        if(!folder.isEmpty()){QTest::qWait(220);w->grabWindow().save(QDir(folder).filePath("original-replaces-thumbnail.png"));}
        qInfo()<<"Progressive artwork: immediate current/next URLs, five-row prefetch, held original keeps thumbnail, late previous original ignored";
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }
    void liveCompletePlaylistsAndHighResolutionCovers(){
        if(!qEnvironmentVariableIsSet("RELAXER_ONLINE_PLAYLIST_FIX_PROBE"))QSKIP("Targeted live playlist/artwork check is opt-in");
        Fixture f;QVERIFY(f.ok);auto *w=f.shell->window();w->showNormal();w->resize(1240,790);
        QVERIFY(f.shell->appBridge()->navigate(4));w->grabWindow();const auto localId=f.shell->facade()->current().id;
        auto *netease=f.shell->onlineMusicBridge();netease->openPlaylist("3778678");
        QVERIFY2(QTest::qWaitFor([&]{return !netease->busy()&&netease->songs().size()>=200;},30000),qPrintable(netease->status()));
        QCOMPARE(netease->songs().size(),200);QCOMPARE(f.shell->facade()->current().id,localId);QVERIFY(f.shell->facade()->playing());
        const auto neteaseFirst=netease->songs().first().toMap();QVERIFY(!neteaseFirst.value("thumbnail").toString().isEmpty());
        qInfo()<<"Complete Netease playlist rows"<<netease->songs().size();
        const auto folder=qEnvironmentVariable("RELAXER_ONLINE_PLAYLIST_FIX_SCREENSHOTS");
        auto *list=visual(w->contentItem(),"onlineSongs");QVERIFY(list);
        QTRY_VERIFY(visual(w->contentItem(),"onlineCover-"+neteaseFirst.value("id").toString()));
        if(!folder.isEmpty()){QDir().mkpath(folder);QTest::qWait(600);w->grabWindow().save(QDir(folder).filePath("netease-playlist-top.png"));QMetaObject::invokeMethod(list,"positionViewAtEnd");QTest::qWait(600);w->grabWindow().save(QDir(folder).filePath("netease-playlist-end.png"));}
        // Switching lists while a batch is in flight must discard that batch.
        netease->openPlaylist("3778678");netease->search(QStringLiteral("莫扎特"));
        QVERIFY2(QTest::qWaitFor([&]{return !netease->busy()&&!netease->songs().isEmpty();},20000),qPrintable(netease->status()));QVERIFY(netease->songs().size()<=50);
        const auto session=qEnvironmentVariable("RELAXER_QQ_SAVED_SESSION");QVERIFY(!session.isEmpty());QDir().mkpath(QDir(f.library.root()).filePath("Online"));
        QVERIFY(QFile::copy(session,QDir(f.library.root()).filePath("Online/qq-session.bin")));auto *qq=f.shell->qqMusicBridge();qq->activate();
        QVERIFY2(QTest::qWaitFor([&]{return qq->loggedIn()&&!qq->busy();},20000),qPrintable(qq->status()));
        QVERIFY(chooseOnlineSource(w,1));
        qq->openPlaylist("8044204090");
        QVERIFY2(QTest::qWaitFor([&]{return !qq->busy()&&qq->songs().size()>=633;},30000),qPrintable(qq->status()));
        QCOMPARE(qq->songs().size(),633);QCOMPARE(f.shell->facade()->current().id,localId);QVERIFY(f.shell->facade()->playing());
        qInfo()<<"Complete QQ playlist rows"<<qq->songs().size();
        if(!folder.isEmpty()){QMetaObject::invokeMethod(list,"positionViewAtBeginning");QTest::qWait(600);w->grabWindow().save(QDir(folder).filePath("qq-playlist-top.png"));QMetaObject::invokeMethod(list,"positionViewAtEnd");QTest::qWait(600);w->grabWindow().save(QDir(folder).filePath("qq-playlist-end.png"));w->resize(414,540);QTest::qWait(600);w->grabWindow().save(QDir(folder).filePath("qq-playlist-narrow.png"));w->resize(1240,790);}
        auto *facade=f.shell->facade();qq->search(QStringLiteral("莫扎特"));
        QVERIFY2(QTest::qWaitFor([&]{return !qq->busy()&&!qq->songs().isEmpty();},20000),qPrintable(qq->status()));
        QVariantMap freeSong;for(const auto &value:qq->songs()){const auto row=value.toMap();if(!row.value("requiresSubscription").toBool()&&row.value("duration").toLongLong()>60000){freeSong=row;break;}}
        QVERIFY(!freeSong.isEmpty());qq->playSong(freeSong.value("id").toString());
        auto *bridge=f.shell->playbackBridge();
        QVERIFY(!bridge->coverUrl().isEmpty());f.shell->upcomingModel()->refresh();QVERIFY(!f.shell->upcomingModel()->firstCoverUrl().isEmpty());
        QVERIFY(QMetaObject::invokeMethod(w,"showLyrics"));
        QVERIFY2(QTest::qWaitFor([&]{return facade->playing()&&bridge->coverUrl().isLocalFile()&&QImageReader(bridge->coverUrl().toLocalFile()).size().width()>=800;},30000),qPrintable(qq->status()));
        auto cover=QImage(bridge->coverUrl().toLocalFile());QVERIFY(cover.width()>=800);qInfo()<<"QQ playback cover pixels"<<cover.size();
        QVERIFY(chooseOnlineSource(w,0));netease->playSong("33894312");
        QVERIFY2(QTest::qWaitFor([&]{return facade->current().id==OnlineMusicBridge::TrackBase+33894312&&facade->playing()&&bridge->coverUrl().isLocalFile()&&QImageReader(bridge->coverUrl().toLocalFile()).size().width()>=600;},30000),qPrintable(netease->status()));
        cover=QImage(bridge->coverUrl().toLocalFile());QVERIFY(cover.width()>=600);qInfo()<<"Netease playback cover pixels"<<cover.size();
        QCOMPARE(f.library.trackCount(),qint64(2));QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }
    void providerQueuesAndLogoutStaySeparate(){
        Fixture f;QVERIFY(f.ok);auto *facade=f.shell->facade();
        Track qq;qq.id=QqMusicBridge::TrackBase+123;qq.title="QQ online";qq.hash="qqmusic:test";qq.duration=60000;
        connect(facade,&PlaybackFacade::onlineSourceRequested,facade,[&](qint64 id){facade->setOnlineSource(id,QUrl::fromLocalFile(f.library.absolute(f.a.file)));});
        facade->playOnline({qq},qq.id);QTRY_VERIFY(facade->playing());
        QVERIFY(!f.shell->onlineMusicBridge()->busy());QVERIFY(!f.shell->qqMusicBridge()->busy());
        f.shell->onlineMusicBridge()->logout();QVERIFY(facade->onlineActive());QCOMPARE(facade->current().id,qq.id);
        f.shell->qqMusicBridge()->logout();QVERIFY(!facade->onlineActive());
        QCOMPARE(f.library.trackCount(),qint64(2));
    }
    void liveQqSearchBothQrAndAiCandidates(){
        if(!qEnvironmentVariableIsSet("RELAXER_QQ_LIVE_PROBE"))QSKIP("QQ live checks are opt-in");
        Fixture f;QVERIFY(f.ok);auto *w=f.shell->window();w->showNormal();w->resize(1240,790);QVERIFY(f.shell->appBridge()->navigate(4));w->grabWindow();
        QVERIFY(chooseOnlineSource(w,1));
        auto *qq=f.shell->qqMusicBridge();qq->activate();qq->search(QStringLiteral("莫扎特"));
        QVERIFY2(QTest::qWaitFor([&]{return !qq->songs().isEmpty()&&!qq->busy();},20000),qPrintable(qq->status()));
        QVERIFY(!f.shell->onlineMusicBridge()->busy());qInfo()<<"Native QQ search results"<<qq->songs().size();
        for(const auto &channel:{QString("qq"),QString("wx")}){
            qq->setLoginChannel(channel);qq->startLogin();
            QVERIFY2(QTest::qWaitFor([&]{return !qq->qrImage().isEmpty();},20000),qPrintable(qq->status()));
            const auto image=QImage::fromData(QByteArray::fromBase64(qq->qrImage().section(',',1).toLatin1()));QVERIFY(!image.isNull());
            qInfo()<<"Native QQ login channel"<<channel<<"QR dimensions"<<image.size();QTest::qWait(2100);qq->stopLogin();
        }
        f.http.setHold(true);qq->recommend();QVERIFY2(QTest::qWaitFor([&]{return f.http.heldCount()>0;},20000),qPrintable(qq->status()));
        const auto candidate=qq->songs().first().toMap();const QJsonArray choices{QJsonObject{{"id",candidate.value("id").toString()},{"reason","本地偏好与新歌探索"}},QJsonObject{{"id","invented"}}};
        f.http.enqueue(completion(QString::fromUtf8(QJsonDocument(QJsonObject{{"recommendations",choices}}).toJson(QJsonDocument::Compact))));QVERIFY(f.http.releaseHeld());
        QVERIFY(QTest::qWaitFor([&]{return !qq->busy();},10000));QCOMPARE(qq->songs().size(),1);QCOMPARE(qq->songs().first().toMap().value("id"),candidate.value("id"));
        QVERIFY(!f.http.requestBody(0).contains("musickey"));
        const auto folder=qEnvironmentVariable("RELAXER_QQ_SCREENSHOTS");if(!folder.isEmpty()){QDir().mkpath(folder);w->grabWindow().save(QDir(folder).filePath("discover-qq-wide.png"));w->resize(414,540);QTest::qWait(400);w->grabWindow().save(QDir(folder).filePath("discover-qq-narrow.png"));}
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }
    void liveQqSavedSessionPlayback(){
        const auto session=qEnvironmentVariable("RELAXER_QQ_SAVED_SESSION");
        if(!qEnvironmentVariableIsSet("RELAXER_QQ_LIVE_PROBE")||session.isEmpty())QSKIP("Authorized preview session is opt-in");
        Fixture f;QVERIFY(f.ok);QDir().mkpath(QDir(f.library.root()).filePath("Online"));
        QVERIFY(QFile::copy(session,QDir(f.library.root()).filePath("Online/qq-session.bin")));
        auto *qq=f.shell->qqMusicBridge();qq->activate();
        QVERIFY2(QTest::qWaitFor([&]{return qq->loggedIn()&&!qq->busy();},20000),qPrintable(qq->status()));
        qq->setQuality("hires");
        const auto expected=qEnvironmentVariable("RELAXER_QQ_PLAYBACK_ID");
        qq->search(qEnvironmentVariable("RELAXER_QQ_PLAYBACK_SEARCH",QStringLiteral("莫扎特")));
        QVERIFY2(QTest::qWaitFor([&]{return !qq->songs().isEmpty()&&!qq->busy();},20000),qPrintable(qq->status()));
        QVariantMap row;
        for(const auto &value:qq->songs()){
            const auto candidate=value.toMap();
            if(expected.isEmpty()?(!candidate.value("requiresSubscription").toBool()&&candidate.value("duration").toLongLong()>60000)
                                 :candidate.value("id").toString()==expected){row=candidate;break;}
        }
        QVERIFY2(!row.isEmpty(),"Requested track did not appear in the live search results");
        auto *facade=f.shell->facade();
        const auto selected=QqMusicBridge::TrackBase+row.value("id").toLongLong();
        QSignalSpy failures(facade,&PlaybackFacade::playbackFailure);
        QSignalSpy sources(facade,&PlaybackFacade::onlineSourceRequested);
        qq->playSong(row.value("id").toString());
        QVERIFY(QTest::qWaitFor([&]{return (facade->playing()&&facade->position()>2000)||!failures.isEmpty();},25000));
        QCOMPARE(facade->current().id,selected);
        QCOMPARE(sources.size(),1);
        if(qEnvironmentVariableIsSet("RELAXER_QQ_PLAYBACK_EXPECT_UNAVAILABLE")){
            QCOMPARE(failures.size(),1);
            QCOMPARE(failures.first().at(1).toLongLong(),selected);
            QVERIFY(!facade->playing());
            qInfo()<<"Unavailable QQ track stayed selected after quality fallback";
            return;
        }
        QVERIFY2(failures.isEmpty()&&facade->playing(),qPrintable(qq->status()));
        const bool preview=qEnvironmentVariableIsSet("RELAXER_QQ_PLAYBACK_EXPECT_PREVIEW");
        QCOMPARE(f.shell->playbackBridge()->audioPreview(),preview);
        QVERIFY(facade->duration()>0);QVERIFY(facade->seekable());
        if(preview){
            QVERIFY(facade->duration()<row.value("duration").toLongLong());
            QCOMPARE(facade->current().onlineMetadata.value("previewDurationMs").toInteger(),facade->duration());
        }else QVERIFY(facade->duration()>60000);
        qInfo()<<"Native QQ preview"<<preview<<"duration"<<facade->duration()<<"position"<<facade->position();
        f.shell->playbackBridge()->pause();const auto target=facade->duration()/2;f.shell->playbackBridge()->seek(target);
        QVERIFY(QTest::qWaitFor([&]{return qAbs(facade->position()-target)<500;},5000));f.shell->playbackBridge()->play();
        QVERIFY(QTest::qWaitFor([&]{return facade->position()>target+300;},10000));
        QCOMPARE(f.library.trackCount(),qint64(2));QVERIFY(!f.shell->onlineMusicBridge()->busy());
    }
    void onlineQueueKeepsLocalPersistenceAndUsesExistingControls(){
        Fixture f;QVERIFY(f.ok);auto *facade=f.shell->facade();auto *bridge=f.shell->playbackBridge();
        QVERIFY(QTest::qWaitFor([&]{return facade->seekable();}));
        bridge->pause();facade->seek(4000);QVERIFY(facade->save());
        const auto localQueue=f.library.setting("queue");const auto localCurrent=f.library.setting("current");
        Track one;one.id=OnlineMusicBridge::TrackBase+1;one.title="Online one";one.artist="Online artist";one.hash="netease:1";one.duration=60000;
        Track two=one;two.id++;two.title="Online two";two.hash="netease:2";
        QSignalSpy sources(facade,&PlaybackFacade::onlineSourceRequested);
        connect(facade,&PlaybackFacade::onlineSourceRequested,facade,[&](qint64 id){facade->setOnlineSource(id,QUrl::fromLocalFile(f.library.absolute(f.a.file)));});
        facade->playOnline({one,two},one.id);
        QTRY_COMPARE(bridge->title(),QString("Online one"));QTRY_VERIFY(bridge->playing());
        QTRY_COMPARE(f.shell->queueModel()->count(),2);QTRY_COMPARE(f.shell->upcomingModel()->firstTitle(),QString("Online two"));
        QTRY_VERIFY(bridge->seekable());bridge->pause();facade->seek(12000);QTRY_VERIFY(facade->position()>=11900);
        QCOMPARE(f.library.setting("queue"),localQueue);QCOMPARE(f.library.setting("current"),localCurrent);
        bridge->next();QTRY_COMPARE(bridge->title(),QString("Online two"));QVERIFY(sources.count()>=2);
        bridge->previous();QTRY_COMPARE(bridge->title(),QString("Online one"));
        facade->stopOnline();QTRY_COMPARE(bridge->trackId(),QString::number(f.a.id));
        QCOMPARE(facade->queue().items,(QVector<qint64>{f.a.id,f.b.id}));QVERIFY(!facade->playing());
        QCOMPARE(f.library.trackCount(),qint64(2));
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }
    void liveNeteaseVideoPlaysFromCustomPlaylist(){
        if(!qEnvironmentVariableIsSet("RELAXER_NETEASE_VIDEO_LIVE"))QSKIP("Live NetEase video playback is opt-in");
        Fixture f;QVERIFY(f.ok);
        auto *netease=f.shell->onlineMusicBridge();
        netease->activate();
        netease->setVideoQuality("480");
        netease->search("The Nights Avicii",4);
        QVERIFY(QTest::qWaitFor([&]{return !netease->busy()&&!netease->songs().isEmpty();},20000));
        QVariantMap selected;
        for(const auto &value:netease->songs()){
            const auto row=value.toMap();
            if(row.value("id").toString()=="mv:372801"){selected=row;break;}
        }
        QVERIFY2(!selected.isEmpty(),"The public MV did not appear in video search");
        auto *bridge=f.shell->libraryBridge();
        const auto playlist=f.library.createPlaylist("Live video");
        QVERIFY(bridge->addDiscoveryTracks(QString::number(playlist),"netease",{selected},{}));
        QVERIFY(bridge->openPlaylist(QString::number(playlist)));
        QVERIFY(f.shell->settingsBridge()->setPreference("autoExpandVideo",true));
        auto *facade=f.shell->facade();
        QSignalSpy failures(facade,&PlaybackFacade::playbackFailure);
        bridge->play(selected.value("internalId").toString());
        QVERIFY(QTest::qWaitFor([&]{return (facade->playing()&&facade->position()>1000)||!failures.isEmpty();},30000));
        QVERIFY2(failures.isEmpty(),qPrintable(netease->status()));
        QCOMPARE(facade->current().hash,QString("netease:mv:372801"));
        QVERIFY(QTest::qWaitFor([&]{return facade->snapshot().videoFrameReady;},8000));
        QCOMPARE(netease->actualVideoQuality(),QString("480"));
        QTRY_VERIFY_WITH_TIMEOUT(!f.library.playlistEntries(playlist).first().album.isEmpty(),12000);
        const auto saved=f.library.playlistEntries(playlist).first();
        QCOMPARE(saved.artist,QString("Avicii"));
        QVERIFY(!facade->current().album.isEmpty());
        qInfo()<<"NetEase MV played from a custom playlist, duration ms:"<<facade->duration()
               <<"resolution:"<<netease->actualVideoQuality()<<"artist/album verified";
        auto *window=f.shell->window();
        QVERIFY(QMetaObject::invokeMethod(window,"closeLyrics"));
        const auto collapsed=facade->position();
        QTRY_VERIFY(!facade->snapshot().videoFrameReady);
        QTRY_VERIFY(facade->playing()&&facade->position()>collapsed+250);
        QVERIFY(QMetaObject::invokeMethod(window,"showLyrics"));
        QTRY_VERIFY_WITH_TIMEOUT(facade->snapshot().videoFrameReady,10000);
        QVERIFY(facade->position()>collapsed);
        QCOMPARE(failures.size(),0);

        auto *settings=f.shell->settingsBridge();
        auto *downloads=f.shell->onlineDownloadBridge();
        QVERIFY(settings->setPreference("automaticDownloadImport",false));
        const auto song=bridge->neteaseVideoEntry(selected.value("internalId").toString());
        QCOMPARE(song.value("artist").toString(),saved.artist);
        QCOMPARE(song.value("album").toString(),saved.album);
        QSignalSpy completed(downloads,&OnlineDownloadBridge::downloaded);
        QString firstKey;
        for(const int mode:{0,1}){
            QVERIFY(settings->setPreference("videoDownloadMode",mode));
            const auto key=downloads->taskKey("netease",song);
            if(mode==0)firstKey=key;else QVERIFY(key!=firstKey);
            QVERIFY(!downloads->isDownloaded("netease",song));
            downloads->enqueue("netease",song,"480");
            QTRY_VERIFY_WITH_TIMEOUT(!downloads->busy(),60000);
            QVERIFY2(completed.size()==mode+1,qPrintable(downloads->status()));
            const auto path=completed.last().first().toString();
            QCOMPARE(QFileInfo(path).suffix(),mode==0?QString("m4a"):QString("mp4"));
            QProcess probe;
            probe.start(toolPath("ffprobe"),{"-v","error","-show_entries",
                "stream=codec_type:stream_disposition=attached_pic","-of","json",path});
            QVERIFY(probe.waitForFinished(10000));QCOMPARE(probe.exitCode(),0);
            const auto tracks=QJsonDocument::fromJson(probe.readAllStandardOutput()).object().value("streams").toArray();
            bool audio=false,motionVideo=false,cover=false;
            for(const auto &value:tracks){
                const auto track=value.toObject();
                const auto type=track.value("codec_type").toString();
                const auto attached=track.value("disposition").toObject().value("attached_pic").toInt();
                audio|=type=="audio";motionVideo|=type=="video"&&!attached;cover|=type=="video"&&attached;
            }
            QVERIFY(audio);QCOMPARE(motionVideo,mode==1);
            if(mode==0)QVERIFY(cover);
            qInfo()<<"NetEase authorized MV exported"<<QFileInfo(path).suffix()<<"with expected streams";
        }
    }
    void liveNeteaseSearchQrAndFullPlayback(){
        if(!qEnvironmentVariableIsSet("RELAXER_NETEASE_LIVE_PROBE"))QSKIP("Live probe is opt-in; no network in the default contract check");
        Fixture f;QVERIFY(f.ok);auto *w=f.shell->window();w->showNormal();w->resize(1240,790);
        QVERIFY(f.shell->appBridge()->navigate(4));w->grabWindow();QVERIFY(visual(w->contentItem(),"discoverPage"));
        auto *online=f.shell->onlineMusicBridge();online->startLogin();
        QVERIFY2(QTest::qWaitFor([&]{return !online->qrImage().isEmpty();},20000),qPrintable(online->status()));
        const auto qr=QImage::fromData(QByteArray::fromBase64(online->qrImage().section(',',1).toLatin1()));QVERIFY(qr.width()>100);online->stopLogin();
        online->search(QStringLiteral("莫扎特"));
        QVERIFY2(QTest::qWaitFor([&]{return !online->songs().isEmpty()&&!online->busy();},20000),qPrintable(online->status()));
        qInfo()<<"Native Netease search results"<<online->songs().size()<<"QR dimensions"<<qr.size();
        // Publicly playable song; stream URLs and cookies are never printed.
        online->playSong("33894312");
        QVERIFY2(QTest::qWaitFor([&]{return f.shell->facade()->onlineActive()&&f.shell->facade()->playing()&&f.shell->facade()->position()>2000;},30000),qPrintable(online->status()));
        QVERIFY(f.shell->facade()->duration()>60000);QVERIFY(f.shell->facade()->seekable());
        qInfo()<<"Native full-stream duration"<<f.shell->facade()->duration()<<"position"<<f.shell->facade()->position();
        f.shell->playbackBridge()->pause();const auto target=f.shell->facade()->duration()/2;f.shell->playbackBridge()->seek(target);
        QVERIFY(QTest::qWaitFor([&]{return qAbs(f.shell->facade()->position()-target)<500;},5000));
        f.shell->playbackBridge()->play();QVERIFY(QTest::qWaitFor([&]{return f.shell->facade()->position()>target+300;},10000));
        const auto folder=qEnvironmentVariable("RELAXER_NETEASE_SCREENSHOTS");
        if(!folder.isEmpty()){QDir().mkpath(folder);QTest::qWait(300);w->grabWindow().save(QDir(folder).filePath("discover-wide.png"));
            w->resize(414,540);QTest::qWait(400);w->grabWindow().save(QDir(folder).filePath("discover-narrow.png"));}
        QCOMPARE(f.library.trackCount(),qint64(2));
        QVERIFY2(f.shell->warnings().isEmpty(),qPrintable(f.shell->warnings().join('\n')));
    }
    void aiUsesConfiguredRuntimeAndOnlyReturnsRealCandidates(){
        if(!qEnvironmentVariableIsSet("RELAXER_NETEASE_LIVE_PROBE"))QSKIP("Online candidates are opt-in");
        Fixture f;QVERIFY(f.ok);auto *online=f.shell->onlineMusicBridge();f.http.setHold(true);online->recommend();
        QVERIFY2(QTest::qWaitFor([&]{return f.http.heldCount()>0;},20000),qPrintable(online->status()));
        QVERIFY(!online->songs().isEmpty());const auto candidate=online->songs().first().toMap();
        const QJsonArray choices{QJsonObject{{"id","invalid-candidate"},{"reason","ignore"}},QJsonObject{{"id",candidate.value("id").toString()},{"reason","偏好相近的探索歌曲"}}};
        f.http.enqueue(completion(QString::fromUtf8(QJsonDocument(QJsonObject{{"recommendations",choices}}).toJson(QJsonDocument::Compact))));QVERIFY(f.http.releaseHeld());
        QVERIFY(QTest::qWaitFor([&]{return !online->busy();},10000));QCOMPARE(online->songs().size(),1);
        QCOMPARE(online->songs().first().toMap().value("id"),candidate.value("id"));
        const auto request=QJsonDocument::fromJson(f.http.requestBody(0)).object();QCOMPARE(request.value("model").toString(),f.runtime->configuration().defaults.modelId);
        QVERIFY(!f.http.requestBody(0).contains("MUSIC_U"));
    }
};
QTEST_MAIN(OnlineMusicProbe)
#include "online-music-probe.moc"
