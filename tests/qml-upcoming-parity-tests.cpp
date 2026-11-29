#include "ui-bridge/playback-bridge.h"
#include "ui-bridge/upcoming-model.h"
#include "ui-bridge/library-bridge.h"
#include "importer.h"
#include <QAbstractItemModelTester>
#include <QDataStream>
#include <QFile>
#include <QGuiApplication>
#include <QImage>
#include <QSignalSpy>
#include <QTemporaryDir>
#include <QtTest>
#include <memory>

using namespace relaxer;
namespace {
QVector<qint64> seed(Library &library, int count) {
    QFile audio(library.absolute("Music/upcoming-fixture.wav"));
    if (!audio.open(QIODevice::WriteOnly)) return {};
    QDataStream out(&audio); out.setByteOrder(QDataStream::LittleEndian);
    out.writeRawData("RIFF", 4); out << quint32(160036); out.writeRawData("WAVEfmt ", 8);
    out << quint32(16) << quint16(1) << quint16(1) << quint32(8000) << quint32(16000) << quint16(2) << quint16(16);
    out.writeRawData("data", 4); out << quint32(160000);
    const QByteArray pcm(160000, '\0'); out.writeRawData(pcm.data(), pcm.size()); audio.close();
    QVector<qint64> ids;
    library.deferChanges(true);
    for (int row = 0; row < count; ++row) {
        Track track; track.hash = QString("upcoming-%1").arg(row); track.file = "Music/upcoming-fixture.wav";
        track.title = QString("歌曲 日本語 Song %1").arg(row); track.artist = QString("Artist %1").arg(row);
        track.album = "Forecast fixture"; track.duration = 10000;
        const auto id = library.insert(track);
        if (!id) { library.deferChanges(false); return {}; }
        ids.append(id);
    }
    library.deferChanges(false);
    return ids;
}
}
class UpcomingParityTests : public QObject {
    Q_OBJECT
  private slots:
    void originalManualNextModesAndTypedRows() {
        QTemporaryDir dir; Library library(dir.path()); QVERIFY(library.open());
        const auto ids = seed(library, 5); QCOMPARE(ids.size(), 5);
        PlaybackFacade facade(&library, nullptr, true);
        UpcomingModel model(&library, &facade);
        QAbstractItemModelTester tester(&model, QAbstractItemModelTester::FailureReportingMode::QtTest);
        QCOMPARE(model.count(), 0); QCOMPARE(model.firstTrackKey(), QString("0")); QVERIFY(!model.activate(0));
        for (const auto mode : {Mode::Sequential, Mode::ListLoop, Mode::SingleLoop}) {
            facade.play(ids, ids[2]); facade.setMode(mode);
            const auto expected = facade.upcoming();
            QTRY_COMPARE(model.ids(), expected);
            QCOMPARE(facade.current().id, ids[2]); QCOMPARE(facade.queue().items, ids);
            QCOMPARE(model.firstTrackKey(), QString::number(ids[3]));
            QCOMPARE(model.firstTitle(), library.track(ids[3]).title);
            QCOMPARE(model.firstArtist(), library.track(ids[3]).artist);
            for (int row = 0; row < model.count(); ++row) {
                const auto index = model.index(row);
                QCOMPARE(model.data(index, UpcomingModel::TrackId).toLongLong(), expected[row]);
                QCOMPARE(model.data(index, UpcomingModel::TrackKey).toString(), QString::number(expected[row]));
                QCOMPARE(model.data(index, UpcomingModel::UpcomingIndex).toInt(), row);
                QCOMPARE(model.data(index, UpcomingModel::Duration).toLongLong(), qint64(10000));
                QCOMPARE(model.data(index, UpcomingModel::Album).toString(), QString("Forecast fixture"));
                QVERIFY(model.data(index, UpcomingModel::CoverUrl).canConvert<QUrl>());
            }
            QSignalSpy activated(&model, &UpcomingModel::aboutToActivate);
            QVERIFY(model.activate(1)); QCOMPARE(activated.size(), 1);
            QCOMPARE(facade.current().id, expected[1]); QCOMPARE(facade.queue().items, ids);
        }
        QVERIFY(facade.shutdown()); QTRY_COMPARE(model.count(), 0);
    }
    void shuffleUsesAuthoritativeForecastAndRejectsStaleClick() {
        QTemporaryDir dir; Library library(dir.path()); QVERIFY(library.open());
        const auto ids = seed(library, 6); QCOMPARE(ids.size(), 6);
        PlaybackFacade facade(&library, nullptr, true); UpcomingModel model(&library, &facade);
        facade.play(ids, ids.first()); facade.setMode(Mode::Shuffle);
        QTRY_COMPARE(model.ids(), facade.upcoming());
        QSet<qint64> firstRound;
        for (int row = 0; row < 5; ++row) firstRound.insert(model.ids()[row]);
        QCOMPARE(firstRound.size(), 5); QVERIFY(!firstRound.contains(ids.first()));
        for (int step = 0; step < 8; ++step) {
            QTRY_COMPARE(model.ids(), facade.upcoming());
            const auto wanted = model.ids().first();
            QVERIFY(model.activate(0)); QCOMPARE(facade.current().id, wanted);
            QCOMPARE(facade.queue().items, ids);
        }
        facade.play(ids, ids.first()); facade.setMode(Mode::Sequential);
        QTRY_COMPARE(model.ids(), (QVector<qint64>{ids[1], ids[2], ids[3], ids[4], ids[5]}));
        facade.next();
        // The event-loop refresh has not run; this row still describes ids[1].
        QVERIFY(!model.activate(0)); QCOMPARE(facade.current().id, ids[1]);
        QTRY_COMPARE(model.firstTrackKey(), QString::number(ids[2]));
        QVERIFY(!model.activate(-1)); QVERIFY(!model.activate(model.count()));
        QVERIFY(facade.shutdown());
    }
    void realProgressAddsNoForecastMetadataReadOrReset() {
        QTemporaryDir dir; Library library(dir.path()); QVERIFY(library.open());
        const auto catalog = seed(library, 1000); QCOMPARE(catalog.size(), 1000);
        const QVector<qint64> queue{catalog[987], catalog[2], catalog[660]};
        PlaybackFacade facade(&library, nullptr, true); UpcomingModel model(&library, &facade);
        const auto connections = QSqlDatabase::connectionNames();
        facade.play(queue, queue.first());
        QTRY_VERIFY(facade.playing()); QTRY_VERIFY(facade.position() > 300);
        QTRY_COMPARE(model.ids(), facade.upcoming()); QTest::qWait(100);
        const auto metadataReads = model.metadataReadCount(), forecasts = model.forecastReadCount();
        QSignalSpy resets(&model, &QAbstractItemModel::modelReset);
        QSignalSpy changes(&model, &QAbstractItemModel::dataChanged);
        QSignalSpy progress(&facade, &PlaybackFacade::positionChanged);
        QTRY_VERIFY_WITH_TIMEOUT(facade.position() > 1400, 4000);
        QVERIFY(!progress.isEmpty()); QCOMPARE(resets.size(), 0); QCOMPARE(changes.size(), 0);
        QCOMPARE(model.metadataReadCount(), metadataReads); QCOMPARE(model.forecastReadCount(), forecasts);
        QCOMPARE(QSqlDatabase::connectionNames(), connections); QCOMPARE(facade.queue().items, queue);
        QVERIFY(facade.shutdown());
    }
    void metadataUpdatesPreserveForecastAndCurrentHeart() {
        QTemporaryDir dir; Library library(dir.path()); QVERIFY(library.open());
        const auto ids = seed(library, 3); QCOMPARE(ids.size(), 3);
        PlaybackFacade facade(&library, nullptr, true); UpcomingModel model(&library, &facade);
        PlaybackBridge bridge(&facade, nullptr, &library);
        facade.play(ids, ids.first()); QTRY_COMPARE(model.count(), 3);
        QTRY_COMPARE(bridge.trackId(), QString::number(ids.first()));
        QVERIFY(!bridge.currentFavorite()); QSignalSpy hearts(&bridge, &PlaybackBridge::currentFavoriteChanged);
        bridge.toggleFavorite(); QVERIFY(library.track(ids.first()).favorite); QVERIFY(bridge.currentFavorite());
        QCOMPARE(hearts.size(), 1);
        QVERIFY(library.favorite(ids.first(), false)); QVERIFY(!bridge.currentFavorite()); QCOMPARE(hearts.size(), 2);
        QTRY_COMPARE(model.ids(), facade.upcoming());
        const auto expected = model.ids();
        QSignalSpy resets(&model, &QAbstractItemModel::modelReset);
        QSignalSpy changed(&model, &QAbstractItemModel::dataChanged);
        QSignalSpy firstChanged(&model, &UpcomingModel::firstChanged);
        QVERIFY(library.favorite(expected.first(), true));
        QTRY_VERIFY(model.data(model.index(0), UpcomingModel::Favorite).toBool());
        QVERIFY(!changed.isEmpty()); QVERIFY(!firstChanged.isEmpty()); QCOMPARE(resets.size(), 0); QCOMPARE(model.ids(), expected);
        QImage image(32, 32, QImage::Format_RGB32); image.fill(Qt::magenta);
        const auto cover = dir.filePath("fixture-cover.png"); QVERIFY(image.save(cover));
        QVERIFY(library.updateArtwork(ids.first(), cover));
        QTRY_VERIFY(!bridge.coverUrl().isEmpty()); QVERIFY(bridge.coverUrl().isLocalFile());
        QVERIFY(QFile::exists(bridge.coverUrl().toLocalFile()));
        const auto firstRevision = bridge.artworkRevision(); QVERIFY(!firstRevision.isEmpty());
        QSignalSpy coverChanges(&bridge, &PlaybackBridge::artworkChanged);
        QTest::qWait(20); image.fill(Qt::cyan); QVERIFY(image.save(cover));
        QVERIFY(library.updateArtwork(ids.first(), cover));
        QTRY_VERIFY(bridge.artworkRevision() != firstRevision); QVERIFY(!coverChanges.isEmpty());
        QVERIFY(library.updateArtwork(expected.first(), cover));
        QTRY_VERIFY(!model.firstCoverUrl().isEmpty()); QVERIFY(model.firstCoverUrl().isLocalFile());
        QCOMPARE(model.data(model.index(0), UpcomingModel::CoverUrl).toUrl(), model.firstCoverUrl());
        const auto upcomingRevision = model.firstCoverRevision(); QVERIFY(!upcomingRevision.isEmpty());
        QTest::qWait(20); image.fill(Qt::yellow); QVERIFY(image.save(cover));
        QVERIFY(library.updateArtwork(expected.first(), cover));
        QTRY_VERIFY(model.firstCoverRevision() != upcomingRevision);
        QCOMPARE(model.data(model.index(0), UpcomingModel::CoverRevision).toString(), model.firstCoverRevision());
        QCOMPARE(resets.size(), 0); QCOMPARE(model.ids(), expected);
        QVERIFY(facade.shutdown());
    }
    void transitionNoticePrecedesTrackChangeAndLifetimesAreSafe() {
        QTemporaryDir dir; auto library = std::make_unique<Library>(dir.path()); QVERIFY(library->open());
        const auto ids = seed(*library, 4); QCOMPARE(ids.size(), 4);
        auto facade = std::make_unique<PlaybackFacade>(library.get(), nullptr, true);
        UpcomingModel model(library.get(), facade.get()); PlaybackBridge bridge(facade.get(), nullptr, library.get());
        facade->play(ids, ids.first()); QTRY_COMPARE(bridge.trackId(), QString::number(ids.first()));
        QVector<QPair<int, QString>> notices;
        connect(&bridge, &PlaybackBridge::transitionStarted, &bridge, [&](int direction) { notices.append(qMakePair(direction, bridge.trackId())); });
        bridge.next(); QCOMPARE(notices.last(), qMakePair(1, QString::number(ids.first())));
        QCOMPARE(bridge.trackId(), QString::number(ids[1])); QCOMPARE(bridge.transitionDirection(), 1);
        bridge.next(); QCOMPARE(notices.size(), 2); QCOMPARE(notices.last().first, 1);
        bridge.previous(); QCOMPARE(notices.last().first, -1); QCOMPARE(bridge.trackId(), QString::number(ids[1]));
        bridge.playUpcoming(0); QCOMPARE(notices.last().first, 0); QCOMPARE(bridge.trackId(), QString::number(ids[2]));
        QVERIFY(facade->shutdown()); QTRY_COMPARE(model.count(), 0);
        facade.reset(); QVERIFY(!bridge.available()); QVERIFY(!bridge.hasTrack());
        QVERIFY(!model.activate(0)); bridge.next(); bridge.previous(); bridge.playUpcoming(0); bridge.toggleFavorite();
        library.reset(); QCOMPARE(model.count(), 0); QVERIFY(bridge.coverUrl().isEmpty()); QVERIFY(!bridge.currentFavorite());
    }
    void editPendingKeepsAudioAndClearPausesAndRewinds() {
        QTemporaryDir dir;Library library(dir.path());QVERIFY(library.open());const auto ids=seed(library,4);QCOMPARE(ids.size(),4);
        QVERIFY(library.setSetting("playbackFade", true));
        {
            PlaybackFacade facade(&library,nullptr,true);UpcomingModel model(&library,&facade);
            facade.play(ids,ids[0]);QTRY_VERIFY(facade.playing());QTRY_VERIFY(facade.seekable());QTRY_COMPARE(model.count(),4);
            auto *media=facade.backend()->media();const auto source=media->source();const auto before=facade.position();
            QSignalSpy sources(media,&QMediaPlayer::sourceChanged),attempts(&facade,&PlaybackFacade::playbackAttemptStarted);
            QVERIFY(model.moveTrack(QString::number(ids[2]),-1));QCOMPARE(model.ids(),(QVector<qint64>{ids[2],ids[1],ids[3]}));
            QVERIFY(!model.moveTrack(QString::number(ids[2]),-1));
            QVERIFY(!model.removeTracks({QString::number(ids[0])}));
            QVERIFY(model.removeTracks({QString::number(ids[2]),QString::number(ids[3])}));QCOMPARE(model.ids(),(QVector<qint64>{ids[1]}));
            QCOMPARE(facade.current().id,ids[0]);QCOMPARE(facade.mode(),Mode::ListLoop);QVERIFY(facade.playing());
            QTRY_VERIFY(facade.position()>before+300);
            QSignalSpy cleared(&model, &UpcomingModel::pendingCleared);
            QVERIFY(model.clearPending());QCOMPARE(model.count(),0);QCOMPARE(facade.queue().items,(QVector<qint64>{ids[0]}));
            QCOMPARE(media->playbackState(),QMediaPlayer::PausedState);
            QTRY_COMPARE(facade.position(), qint64(0));
            for(auto mode:{Mode::Sequential,Mode::SingleLoop,Mode::Shuffle,Mode::ListLoop}){facade.setMode(mode);QTRY_COMPARE(model.count(),0);}
            QCOMPARE(facade.current().id,ids[0]);QVERIFY(!facade.playing());QCOMPARE(media->source(),source);QCOMPARE(sources.size(),0);QCOMPARE(attempts.size(),0);
            QCOMPARE(cleared.size(), 1);
            QVERIFY(!model.clearPending());QVERIFY(!facade.playing());
            QVERIFY(facade.save());QVERIFY(facade.shutdown());
        }
        PlaybackFacade restored(&library,nullptr,true);UpcomingModel projection(&library,&restored);restored.restore();
        QTRY_COMPARE(restored.current().id,ids[0]);QTRY_COMPARE(projection.count(),0);QVERIFY(!restored.playing());QCOMPARE(restored.position(),qint64(0));
        restored.toggle();
        QTRY_VERIFY(restored.playing() && restored.position() > 0);
        QVERIFY(restored.shutdown());
    }
    void editedMixedQueuePersistsAndKeepsOnlineAudioRunning() {
        QTemporaryDir dir;Library library(dir.path());QVERIFY(library.open());const auto ids=seed(library,3);QCOMPARE(ids.size(),3);
        Track online;online.id=5000000000432LL;online.hash="bilibili:BVeditedQueue";online.title="Online current";online.duration=10000;
        online.onlineMetadata["queueOrigin"]=QJsonObject{{"provider","bilibili"},{"kind","playlist"},{"id","432"}};
        const auto audio=QUrl::fromLocalFile(library.absolute(library.track(ids[0]).file));
        {
            PlaybackFacade facade(&library,nullptr,true);UpcomingModel model(&library,&facade);
            connect(&facade,&PlaybackFacade::onlineSourceRequested,&facade,[&](qint64 key){facade.setOnlineSource(key,audio);});
            facade.playOnline({online,library.track(ids[1]),library.track(ids[2])},online.id);QTRY_VERIFY(facade.playing());QTRY_COMPARE(model.count(),3);
            QMediaPlayer *player=nullptr;for(auto *p:facade.findChildren<QMediaPlayer *>())if(p!=facade.backend()->media())player=p;QVERIFY(player);
            QSignalSpy sources(player,&QMediaPlayer::sourceChanged),attempts(&facade,&PlaybackFacade::playbackAttemptStarted);
            const auto position=facade.position();QVERIFY(model.moveTrack(QString::number(ids[2]),-1));QCOMPARE(model.ids(),(QVector<qint64>{ids[2],ids[1]}));
            QCOMPARE(facade.current().id,online.id);QVERIFY(facade.playing());QCOMPARE(sources.size(),0);QCOMPARE(attempts.size(),0);QTRY_VERIFY(facade.position()>position+200);
            QVERIFY(facade.save());QVERIFY(facade.shutdown());
        }
        {
            PlaybackFacade restored(&library,nullptr,true);UpcomingModel model(&library,&restored);restored.restore(true);QTRY_COMPARE(model.ids(),(QVector<qint64>{ids[2],ids[1]}));
            QCOMPARE(restored.current().id,online.id);QVERIFY(!restored.playing());QCOMPARE(restored.queueOrigin(online.id).value("id").toString(),QString("432"));
            connect(&restored,&PlaybackFacade::onlineSourceRequested,&restored,[&](qint64 key){restored.setOnlineSource(key,audio);});restored.toggle();QTRY_VERIFY(restored.playing());
            QMediaPlayer *player=nullptr;for(auto *p:restored.findChildren<QMediaPlayer *>())if(p!=restored.backend()->media())player=p;QVERIFY(player);
            QSignalSpy sources(player,&QMediaPlayer::sourceChanged),attempts(&restored,&PlaybackFacade::playbackAttemptStarted);
            const auto start=restored.position();QTRY_VERIFY(restored.position()>start+200);
            QSignalSpy cleared(&model, &UpcomingModel::pendingCleared);
            QVERIFY(model.removeTracks(model.selectableKeys()));
            QCOMPARE(cleared.size(), 1);
            QCOMPARE(model.count(),0);QCOMPARE(restored.queue().items,(QVector<qint64>{online.id}));
            QCOMPARE(player->playbackState(),QMediaPlayer::PausedState);QVERIFY(!restored.playing());
            QCOMPARE(restored.current().id,online.id);QCOMPARE(sources.size(),0);QCOMPARE(attempts.size(),0);
            QTRY_COMPARE(restored.position(), qint64(0));
            QVERIFY(restored.save());QVERIFY(restored.shutdown());
        }
        PlaybackFacade empty(&library,nullptr,true);UpcomingModel model(&library,&empty);empty.restore(true);QTRY_COMPARE(empty.current().id,online.id);QTRY_COMPARE(model.count(),0);QVERIFY(!empty.playing());QCOMPARE(empty.position(),qint64(0));QVERIFY(empty.shutdown());
    }
    void clearingDuringLocalTranscodePreventsLateAutoplay() {
        if (toolPath("ffmpeg").isEmpty()) QSKIP("This case needs the FFmpeg CLI");
        QTemporaryDir dir;
        Library library(dir.path());
        QVERIFY(library.open());
        const auto ids = seed(library, 2);
        QCOMPARE(ids.size(), 2);
        // FFmpeg detects the input by content. The .ogg suffix exercises the
        // player's asynchronous conversion path with the existing PCM fixture.
        Track converted = library.track(ids.first());
        const auto original = library.absolute(converted.file);
        converted.file = "Music/pending.ogg";
        converted.hash = "upcoming-pending-transcode";
        QVERIFY(QFile::copy(original, library.absolute(converted.file)));
        const auto key = library.insert(converted);
        QVERIFY(key && key != ids.first());
        PlaybackFacade facade(&library, nullptr, true);
        UpcomingModel model(&library, &facade);
        facade.play({key, ids.last()}, key);
        model.refresh();
        QVERIFY(model.count() > 0);
        QVERIFY(!facade.playing());
        auto *media = facade.backend()->media();
        QSignalSpy states(media, &QMediaPlayer::playbackStateChanged);
        QVERIFY(model.clearPending());
        QTRY_VERIFY(media->isSeekable());
        QTest::qWait(350);
        for (const auto &state : states)
            QVERIFY(state.first().value<QMediaPlayer::PlaybackState>() != QMediaPlayer::PlayingState);
        QCOMPARE(facade.position(), qint64(0));
        QCOMPARE(model.count(), 0);
        facade.toggle();
        QTRY_VERIFY(facade.playing() && facade.position() > 0);
    }
    void clearingBeforeAnOnlineSourceArrivesPreventsLateAutoplay() {
        QTemporaryDir dir;
        Library library(dir.path());
        QVERIFY(library.open());
        const auto ids = seed(library, 2);
        QCOMPARE(ids.size(), 2);
        Track online;
        online.id = 5000000000832LL;
        online.hash = "netease:832";
        online.title = "Pending online source";
        online.duration = 10000;
        PlaybackFacade facade(&library, nullptr, true);
        UpcomingModel model(&library, &facade);
        const auto source = QUrl::fromLocalFile(library.absolute(library.track(ids.first()).file));
        facade.playOnline({online, library.track(ids.last())}, online.id);
        QTRY_VERIFY(model.count() > 0);
        QVERIFY(model.clearPending());
        facade.setOnlineSource(online.id, source);
        QTRY_VERIFY(facade.seekable());
        QTest::qWait(350);
        QVERIFY(!facade.playing());
        QCOMPARE(facade.position(), qint64(0));
        QCOMPARE(model.count(), 0);
        facade.toggle();
        QTRY_VERIFY(facade.playing() && facade.position() > 0);
    }
    void queueSourceChoosesPinnedThenDiscoveryAndDeletedLocalFallsBack() {
        QTemporaryDir dir;Library library(dir.path());QVERIFY(library.open());const auto ids=seed(library,3);
        PlaybackFacade facade(&library,nullptr,true);TrackListModel source(&library);TrackFilterModel view(&source);PlaylistListModel lists(&library);
        LibraryBridge bridge(&library,&facade,&source,&view,&lists);UpcomingModel model(&library,&facade);
        const auto local=library.createPlaylist("Source playlist");QVERIFY(library.addToPlaylist(local,ids));
        QVERIFY(bridge.openPlaylist(QString::number(local)));bridge.play(QString::number(ids[0]));
        QCOMPARE(bridge.queueLocation(QString::number(ids[1])).value("localKey").toString(),QString::number(local));
        Track remote;remote.id=5000000000009LL;remote.hash="bilibili:BVqueueOrigin";remote.title="Queued video";
        remote.onlineMetadata["queueOrigin"]=QJsonObject{{"provider","bilibili"},{"kind","playlist"},{"id","8123"},{"name","Source folder"}};
        QVERIFY(facade.enqueueTracks({remote},true));QTRY_COMPARE(model.firstTrackKey(),QString::number(remote.id));
        const auto pinned=bridge.pinCloudPlaylist({{"provider","bilibili"},{"id","8123"},{"name","Pinned folder"}});QVERIFY(pinned!="0");
        auto location=bridge.queueLocation(QString::number(remote.id));QCOMPARE(location.value("destination").toString(),QString("local"));QCOMPARE(location.value("localKey").toString(),pinned);
        QVERIFY(bridge.deletePlaylist(pinned));location=bridge.queueLocation(QString::number(remote.id));QCOMPARE(location.value("destination").toString(),QString("discover"));QCOMPARE(location.value("id").toString(),QString("8123"));
        QVERIFY(bridge.deletePlaylist(QString::number(local)));location=bridge.queueLocation(QString::number(ids[1]));QCOMPARE(location.value("localKey").toString(),QString("0"));QVERIFY(!location.value("notice").toString().isEmpty());
        const auto playing=facade.current().id;auto *media=facade.backend()->media();QSignalSpy changed(media,&QMediaPlayer::sourceChanged);
        QVERIFY(model.moveTrack(QString::number(remote.id),1));QCOMPARE(facade.current().id,playing);QCOMPARE(changed.size(),0);
        QVERIFY(facade.shutdown());
    }
    void editedShuffleActivationUsesDisplayedIdentityAndRejectsStaleCommands() {
        QTemporaryDir dir;Library library(dir.path());QVERIFY(library.open());const auto ids=seed(library,6);
        PlaybackFacade facade(&library,nullptr,true);UpcomingModel model(&library,&facade);facade.play(ids,ids[0]);facade.setMode(Mode::Shuffle);
        QTRY_COMPARE(model.ids(),facade.upcoming());const auto pending=facade.editableUpcoming();QCOMPARE(pending.size(),5);
        QVERIFY(model.moveTrack(QString::number(pending[2]),-1));auto expected=pending;expected.swapItemsAt(2,1);QCOMPARE(model.ids(),expected);
        QVERIFY(model.activate(1));QCOMPARE(facade.current().id,expected[1]);QCOMPARE(facade.mode(),Mode::Shuffle);
        // Deliberately act before the queued refresh; never edit an unrelated row.
        QVERIFY(!model.removeTracks({QString::number(expected[0])}));QCOMPARE(facade.current().id,expected[1]);
        QTRY_COMPARE(model.ids(),facade.upcoming());QVERIFY(facade.shutdown());
    }

};
int main(int argc, char **argv) {
    QGuiApplication app(argc, argv); app.setQuitOnLastWindowClosed(false);
    UpcomingParityTests tests; return QTest::qExec(&tests, argc, argv);
}
#include "qml-upcoming-parity-tests.moc"
