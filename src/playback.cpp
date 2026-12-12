#include "playback.h"
#include "importer.h"
#include "lyric-text.h"
#include "disk-cache.h"
#include <QAudioDevice>
#include <QCryptographicHash>
#include <QDir>
#include <QFile>
#include <QFileInfo>
#include <QJsonArray>
#include <QJsonObject>
#include <QMediaDevices>
#include <QMediaMetaData>
#include <QSaveFile>
#include <QUrl>
#include <QDebug>
#include <algorithm>
#ifdef Q_OS_WIN
#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <windows.h>
#include <mmsystem.h>
#endif
namespace relaxer {
Playback::Playback(Library *l, QObject *p, bool decodeOnly)
    : QObject(p), m_library(l), m_fader([this](qreal gain){if(m_output)m_output->setVolume(m_volume*gain/100.);if(m_midi&&m_midiBackend)m_midiBackend->setVolume(qRound(m_volume*gain));}), m_player(this), m_decodeOnly(decodeOnly) {
    connect(l,&Library::changed,this,[this]{m_currentTrackValid=false;});
    connect(l,&Library::statsChanged,this,[this]{m_currentTrackValid=false;});
    m_midiBackend = std::make_unique<MidiTransport>(l->root(), MidiTransport::Sender{}, MidiTransport::PathResolver{}, decodeOnly, l->setting("midiSoundFont",QString()).toString(), l->setting("midiSynthesis",QJsonObject()).toObject());
    connect(l,&Library::settingsUpdated,this,[this](const QStringList &keys){if(keys.contains("playbackFade")&&!m_library->setting("playbackFade",false).toBool())m_fader.finish();});
    connect(l,&Library::settingsUpdated,this,[this](const QStringList &keys){if(keys.contains("localVideoMode"))applyLocalVideoMode();});
    connect(&m_player,&QMediaPlayer::tracksChanged,this,&Playback::applyLocalVideoMode);
    // Headless self-tests must not initialize an arbitrary physical audio driver.
    // Real application launches do not set this variable and keep normal audio.
    // QAudioOutput's constructor itself enumerates devices, so even an
    // unattached value member would violate decode-only/headless isolation.
    m_volume = decodeOnly ? 0 : qBound(0, l->setting("volume", 65).toInt(), 100);
    if (!decodeOnly && !qEnvironmentVariableIsSet("RELAXER_SKIP_AUDIO_DEVICE_TESTS") &&
        !QMediaDevices::defaultAudioOutput().isNull())
        {m_midiBackend->setOutputDevice(outputDevice());m_player.setAudioOutput(audioOutput());}
    m_player.setLoops(1);
    m_queue.mode = static_cast<Mode>(qBound(0, l->setting("mode", 1).toInt(), 3));
    m_elapsed.start();
    m_timer.setInterval(250);
    connect(&m_timer, &QTimer::timeout, this, [this] {
        sample();
        if (m_midi && m_midiPlaying) {
            const auto pos = position();
            const auto dur = duration();
            emit positionChanged(pos, dur);
            if (dur > 0 && pos + 120 >= dur) {
                m_midiPlaying = false;
                finish();
                if(m_externalQueue){emit advanceRequested(false);return;}
                auto id = m_queue.next(false);
                if (id)
                    load(id, true);
                else {
                    stopMidi();
                    emit stateChanged();
                    saveQueue();
                }
            }
            return;
        }
        const auto pos=position(),length=duration();
        if(pos!=m_emittedPosition||length!=m_emittedDuration){m_emittedPosition=pos;m_emittedDuration=length;emit positionChanged(pos,length);}
        m_timer.setInterval(playing()?250:1000);
    });
    m_timer.start();
    connect(&m_player, &QMediaPlayer::playbackStateChanged, this, [this](auto state) {
        if(state==QMediaPlayer::PlayingState&&!m_fader.pausing())m_fader.to(1,m_library->setting("playbackFade",false).toBool());
        if (m_wasPlaying && state != QMediaPlayer::PlayingState)
            sample(false, true);
        m_wasPlaying = state == QMediaPlayer::PlayingState;
        m_timer.setInterval(m_wasPlaying?250:1000);
        m_lastPosition = m_player.position();
        m_lastWall = m_elapsed.elapsed();
        emit stateChanged();
    });
    connect(&m_player, &QMediaPlayer::durationChanged, this, [this](qint64 d) {
        if (d > 0) {
            m_session.duration = d;
            m_library->saveSession(m_session, 0, m_threshold);
        }
        emit positionChanged(m_player.position(), d);
    });
    connect(&m_player, &QMediaPlayer::mediaStatusChanged, this, [this](auto s) {
        if (s == QMediaPlayer::LoadedMedia || s == QMediaPlayer::BufferedMedia) {
            applyLocalVideoMode();
            if (m_loading) {
                m_loading = false;
                if (m_restorePosition >= 0) {
                    auto pos = m_player.duration()>0?qBound<qint64>(0,m_restorePosition,m_player.duration()-1):qMax<qint64>(0,m_restorePosition);
                    m_player.setPosition(pos);
                    m_restorePosition = -1;
                }
                m_lastPosition = m_player.position();
                m_lastWall = m_elapsed.elapsed();
                if (m_autoStart)
                    m_player.play();
            }
        } else if (s == QMediaPlayer::EndOfMedia) {
            finish();
            if(m_externalQueue){emit advanceRequested(false);return;}
            auto id = m_queue.next(false);
            if (id)
                load(id, true);
            else {
                haltTransport();
                emit stateChanged();
                saveQueue();
            }
        }
    });
    connect(&m_player, &QMediaPlayer::errorOccurred, this, [this](auto, const QString &e) { onError(e); });
}
void Playback::applyLocalVideoMode(){
    if(m_shutdown||!isVideoTrack(current()))return;
    const int selected=m_library->setting("localVideoMode",0).toInt()==1?-1:0;
    if((selected<0||!m_player.videoTracks().isEmpty())&&m_player.activeVideoTrack()!=selected){
        m_player.setActiveVideoTrack(selected);
        // A paused FFmpeg player needs a seek to decode the newly enabled
        // picture track; keep the same position and playback intent.
        if(selected>=0&&m_player.playbackState()==QMediaPlayer::PausedState)
            m_player.setPosition(m_player.position());
    }
}
Playback::~Playback() { shutdown(true); }
QAudioOutput *Playback::audioOutput() {
    if (!m_output) {
        m_output = std::make_unique<QAudioOutput>(this);
        m_output->setDevice(outputDevice());
        m_output->setVolume(m_volume*m_fader.gain()/100.);
    }
    return m_output.get();
}
QAudioDevice Playback::outputDevice() const {
    if(m_decodeOnly||qEnvironmentVariableIsSet("RELAXER_SKIP_AUDIO_DEVICE_TESTS"))return {};
    const auto id=QByteArray::fromBase64(m_library->setting("audioOutputDevice",QString()).toString().toLatin1());
    if(!id.isEmpty())for(const auto &device:QMediaDevices::audioOutputs())if(device.id()==id)return device;
    return QMediaDevices::defaultAudioOutput();
}
bool Playback::applyOutputDevice(const QAudioDevice &device){
    if(m_decodeOnly||qEnvironmentVariableIsSet("RELAXER_SKIP_AUDIO_DEVICE_TESTS"))return false;
    if(!m_midiBackend->setOutputDevice(device)){emit error(m_midiBackend->error());return false;}
    if(m_output)m_output->setDevice(device);
    return true;
}
bool Playback::shutdown(bool force) {
    if (m_shutdown || m_shutdownInProgress) return m_shutdownSaved;
    m_shutdownInProgress = true;
    m_shutdownSaved = save();
    if(!m_shutdownSaved&&!force){m_shutdownInProgress=false;return false;}
    finishHistory();
    // The final snapshot and listening sample precede irreversible teardown.
    // A failed interactive attempt leaves the transport and timer available.
    m_timer.stop();
    m_shutdown = true;
    ++m_playGeneration;
    m_autoStart = false; m_loading = false; m_restorePosition = -1;
    m_player.disconnect(this);
    haltTransport();
    m_player.setSource({});
    m_player.setAudioOutput(nullptr);
    return m_shutdownSaved;
}
bool Playback::sample(bool finishing, bool flush) {
    if (m_shutdown) return true;
    return sampleAt(m_elapsed.elapsed(), position(), playing(), finishing, flush);
}
bool Playback::sampleAt(qint64 now, qint64 position, bool isPlaying, bool finishing, bool flush) {
    if (!m_session.id) return true;
    bool ok = true;
    auto elapsed = qMax<qint64>(0, now - m_lastWall);
    qint64 delta = position - m_lastPosition;
    // Account for advanced media samples only, bounded by elapsed wall time.
    // Explicit seeks reset the baseline and disqualify the complete round.
    if ((isPlaying || finishing || flush) && !m_loading && delta > 0)
        delta = qMin(delta, elapsed + 80);
    else
        delta = 0;
    if (delta > 0 || finishing)
        ok = m_library->saveSession(m_session, delta, m_threshold, finishing);
    if(ok&&delta>0)m_historyHeard+=delta;
    // Some backends publish position only every 500 ms. Keep the wall baseline
    // until media position advances, or real listening time would be lost.
    if (ok && position != m_lastPosition) {
        m_lastPosition = position;
        m_lastWall = now;
    }
    return ok;
}
void Playback::finishHistory(){
    if(m_historyHeard>0&&!m_library->recordPlaybackHistory(m_library->track(m_session.track)))emit saveFailed("播放历史未能保存");
    m_historyHeard=0;
}
void Playback::finish() {
    sample(true);finishHistory();
    m_session = {};
}
void Playback::load(qint64 id, bool autoplay, bool resume) {
    auto t = m_library->track(id);
    if (!t.id)
        return;
    if (autoplay && !m_decodeOnly && !qEnvironmentVariableIsSet("RELAXER_SKIP_AUDIO_DEVICE_TESTS") && QMediaDevices::defaultAudioOutput().isNull()) {
        autoplay = false;
        emit error("未检测到音频输出设备，请连接耳机或音箱后再播放。");
    }
    if (!m_decodeOnly && !qEnvironmentVariableIsSet("RELAXER_SKIP_AUDIO_DEVICE_TESTS") && !QMediaDevices::defaultAudioOutput().isNull()) {
        audioOutput()->setDevice(outputDevice());
        m_player.setAudioOutput(audioOutput());
    }
    m_loading = true;
    m_autoStart = autoplay;
    m_fader.reset(autoplay&&m_library->setting("playbackFade",false).toBool()?0:1);
    if (!resume) {
        m_threshold = qBound(70, m_library->setting("threshold", 80).toInt(), 100);
        m_session = m_library->startSession(id, t.duration);
        m_restorePosition = -1;
    }
    m_lastPosition = 0;
    m_lastWall = m_elapsed.elapsed();
    m_library->setSetting("activeSession", double(m_session.id));
    m_library->setSetting("activeThreshold", m_threshold);
    if (!QFileInfo::exists(m_library->absolute(t.file))) {
        m_loading = false;
        onError("音乐文件缺失：" + t.title);
        return;
    }
    emit audioSourceAboutToStart();
    if (!ensurePlayable(t, autoplay))
        return;
    emit trackChanged();
    saveQueue();
}
void Playback::play(const QVector<qint64> &ids, qint64 id) {
    if (m_shutdown) return;
    if (!m_decodeOnly && !qEnvironmentVariableIsSet("RELAXER_SKIP_AUDIO_DEVICE_TESTS") && QMediaDevices::defaultAudioOutput().isNull()) {
        emit error("未检测到音频输出设备，请连接耳机或音箱后再播放。");
        return;
    }
    if (!m_decodeOnly && !qEnvironmentVariableIsSet("RELAXER_SKIP_AUDIO_DEVICE_TESTS"))
        m_player.setAudioOutput(audioOutput());
    sample();
    finish();
    haltTransport();
    m_failed.clear();
    m_queue.set(ids, id);
    if (m_queue.current())
        load(m_queue.current(), true);
}
bool Playback::replacePlayingQueue(const QVector<qint64> &ids,qint64 start){
    if(m_shutdown||!playing()||start!=m_queue.current()||!ids.contains(start))return false;
    if(ids!=m_queue.items){
        m_queue.set(ids,start);
        emit stateChanged();
        saveQueue();
    }
    return true;
}
void Playback::toggle() {
    if (m_shutdown) return;
    if (!m_queue.current()) {
        auto tracks = m_library->tracks();
        QVector<qint64> ids;
        for (const auto &t : tracks)
            ids << t.id;
        play(ids);
        return;
    }
    if (playing()&&!m_fader.pausing()) {
        pause();
    } else {
        if(playing())m_fader.to(1,m_library->setting("playbackFade",false).toBool());
        else m_fader.reset(m_library->setting("playbackFade",false).toBool()?0:1);
        if (!m_decodeOnly && !qEnvironmentVariableIsSet("RELAXER_SKIP_AUDIO_DEVICE_TESTS") && QMediaDevices::defaultAudioOutput().isNull()) {
            emit error("未检测到音频输出设备，请连接耳机或音箱后再播放。");
            return;
        }
        if (!m_decodeOnly && !qEnvironmentVariableIsSet("RELAXER_SKIP_AUDIO_DEVICE_TESTS"))
            m_player.setAudioOutput(audioOutput());
        if (!m_session.id || (!m_midi && m_player.mediaStatus() == QMediaPlayer::EndOfMedia)) {
            m_restorePosition = -1;
            load(m_queue.current(), true);
        } else if (m_midi) {
            if (!m_midiBackend->play()) { onError(m_midiBackend->error()); return; }
            m_midiPlaying = true;
            m_fader.to(1,m_library->setting("playbackFade",false).toBool());
            m_lastPosition = position();
            m_lastWall = m_elapsed.elapsed();
            emit stateChanged();
        } else
            m_player.play();
    }
}
void Playback::pause() {
    if (m_shutdown || !playing() || m_fader.pausing()) return;
    sample();
    m_fader.to(0, m_library->setting("playbackFade", false).toBool(), [this] {
        if (m_midi) {
            if (!m_midiBackend->pause()) { onError(m_midiBackend->error()); return; }
            m_midiPlaying = false;
            emit stateChanged();
        } else {
            m_player.pause();
        }
        save();
    });
}
void Playback::pauseForQueue(){
    m_autoStart=false;
    sample();m_fader.reset(0);
    if(m_midi){if(m_midiPlaying)m_midiBackend->pause();m_midiPlaying=false;}
    else m_player.pause();
    sample(false,true);finishHistory();emit stateChanged();save();
}
void Playback::stopForQueue(){sample();finish();haltTransport();emit stateChanged();save();}
void Playback::rewindForQueueClear() {
    sample(false, true);
    finishHistory();
    m_session = {};
    m_autoStart = false;
    m_fader.reset(0);
    m_restorePosition = m_loading ? 0 : -1;
    if (m_midi) {
        if ((m_midiPlaying && !m_midiBackend->pause()) || !m_midiBackend->seek(0)) {
            stopMidi();
        }
        m_midiPlaying = false;
    } else if (m_loading || m_player.isSeekable()) {
        if (!m_transcode && !m_player.source().isEmpty()) m_player.pause();
        if (!m_loading) m_player.setPosition(0);
    } else {
        m_player.stop();
    }
    m_lastPosition = position();
    m_lastWall = m_elapsed.elapsed();
    emit positionChanged(position(), duration());
    emit stateChanged();
    saveQueue();
}
void Playback::restoreQueued(qint64 id,qint64 position){
    if(m_shutdown||!m_library->track(id).id)return;
    haltTransport();m_queue.set({id},id);
    if(m_session.track!=id||!m_session.id){m_session=m_library->startSession(id,m_library->track(id).duration);m_session.sought=position>0;}
    m_restorePosition=qMax<qint64>(0,position);load(id,false,true);
}
void Playback::next() {
    if (m_shutdown) return;
    sample();
    finish();
    haltTransport();
    m_failed.clear();
    auto id = m_queue.next(true);
    if (id)
        load(id, true);
    else
        saveQueue();
}
void Playback::playUpcoming(int index){
    if (m_shutdown) return;
    const auto future=m_queue.upcoming();if(index<0||index>=future.size())return;
    sample();finish();haltTransport();m_failed.clear();qint64 id=0;
    if(m_queue.pendingEdited){const auto wanted=future[index];for(int i=0;i<m_queue.items.size()*2;++i){id=m_queue.next(true);if(!id||id==wanted)break;}}
    else for(int i=0;i<=index;++i)id=m_queue.next(true);
    if(id)load(id,true);else saveQueue();
}
bool Playback::editUpcoming(const QVector<qint64> &order, bool rewind){
    if(m_shutdown||!m_queue.editUpcoming(order))return false;
    if (rewind) rewindForQueueClear();
    else { emit stateChanged(); saveQueue(); }
    return true;
}
void Playback::previous() {
    if (m_shutdown) return;
    sample();
    finish();
    haltTransport();
    m_failed.clear();
    auto id = m_queue.previous();
    if (id)
        load(id, true);
}
void Playback::seek(qint64 pos) {
    if (m_shutdown) return;
    if (m_midi) {
        if (!m_session.id)
            return;
        const bool resume = m_midiPlaying;
        sample();
        m_session.sought = true;
        m_library->saveSession(m_session, 0, m_threshold);
        pos = qBound<qint64>(0, pos, qMax<qint64>(0, m_midiDuration - 1));
        if (!m_midiBackend->seek(pos) || (resume && !m_midiBackend->play())) {
            onError(m_midiBackend->error()); return;
        }
        m_lastPosition = pos;
        m_lastWall = m_elapsed.elapsed();
        emit positionChanged(pos, m_midiDuration);
        emit stateChanged();
        saveQueue();
        return;
    }
    if (!m_session.id || !m_player.isSeekable())
        return;
    sample();
    m_session.sought = true;
    m_library->saveSession(m_session, 0, m_threshold);
    // QMediaPlayer seeks in either state. A pause/play round trip also stalls
    // the audio renderer and emits an unrelated transport state change.
    m_player.setPosition(qBound<qint64>(0, pos, m_player.duration()));
    m_lastPosition = m_player.position();
    m_lastWall = m_elapsed.elapsed();
    emit stateChanged();
    saveQueue();
}
void Playback::setMode(Mode m) {
    if (m_shutdown) return;
    m_queue.setMode(m);
    m_library->setSetting("mode", int(m));
    emit stateChanged();
    saveQueue();
}
void Playback::setVolume(int v) {
    if (m_shutdown) return;
    m_volume = qBound(0, v, 100);
    if (m_output) m_output->setVolume(m_volume*m_fader.gain()/100.);
    if (!m_midiBackend->setVolume(qRound(m_volume*m_fader.gain())) && m_midi) emit error(m_midiBackend->error());
    m_library->setSetting("volume", qBound(0, v, 100));
}
Track Playback::current() const {
    if(!m_currentTrackValid||m_currentTrack.id!=m_queue.current()){
        m_currentTrack=m_library->track(m_queue.current());m_currentTrackValid=true;
    }
    return m_currentTrack;
}
bool Playback::saveQueue() {
    if (m_shutdown) return m_shutdownSaved;
    m_lastSaveWrote=false;
    if(!m_haveSavedQueue||m_savedQueueIds!=m_queue.items){
        m_savedQueueIds=m_queue.items;m_savedQueueArray={};
        for(auto t:m_savedQueueIds)m_savedQueueArray.append(double(t));
    }
    const auto &ids=m_savedQueueArray;
    // Same keys and representation; one existing storage transaction prevents
    // a failed periodic/final snapshot from leaving a partially updated queue.
    QJsonArray priority;for(auto id:m_queue.pendingPriority())priority.append(QString::number(id));
    const QJsonObject snapshot{{"queueEdited",m_queue.pendingEdited},{"queuePriority",priority},{"queue", ids}, {"current", double(m_queue.current())},
        {"position", m_library->setting("rememberPosition",true).toBool()?double(position()):0}, {"activeSession", double(m_session.id)}};
    if(m_haveSavedQueue&&snapshot==m_lastSavedQueue)return true;
    QJsonObject changed;
    for(auto it=snapshot.begin();it!=snapshot.end();++it)
        if(!m_haveSavedQueue||m_lastSavedQueue.value(it.key())!=it.value())changed.insert(it.key(),it.value());
    const bool ok = m_library->setSettings(changed);
    if(ok){m_lastSavedQueue=snapshot;m_haveSavedQueue=true;m_lastSaveWrote=true;}
    else {m_saveError=m_library->lastError();emit saveFailed(m_saveError);}
    return ok;
}
bool Playback::save() {
    if (m_shutdown) return m_shutdownSaved;
    m_saveError.clear();
    const bool sampled = sample();
    if (!sampled){m_saveError=m_library->lastError();emit saveFailed(m_saveError);}
    const bool saved = saveQueue();
    return sampled && saved;
}
void Playback::restore() {
    if (m_shutdown) return;
    const auto stored = m_library->setting("queue").toArray();
    QVector<qint64> ids;
    ids.reserve(stored.size());
    for (const auto &v : stored)
        if (const auto id = v.toInteger(); id > 0)
            ids.append(id);
    // Preserve saved order. tracksByIds batches the SQLite lookups and Queue::set
    // removes duplicates, including those in snapshots from older releases.
    const auto available = m_library->tracksByIds(ids);
    ids.removeIf([&](qint64 id) { return !available.contains(id); });
    const auto id = m_library->setting("current").toInteger();
    m_queue.set(ids, id);
    QVector<qint64> priority;for(const auto &v:m_library->setting("queuePriority").toArray())priority.append(v.toString().toLongLong());
    m_queue.restoreUpcomingState(m_library->setting("queueEdited",false).toBool(),priority);
    if (!m_queue.current())
        return;
    // If the saved track disappeared, Queue::set falls back to the first song.
    // Its play statistics and resume point must start a new session.
    const bool sameTrack = id == m_queue.current();
    m_session = sameTrack ? m_library->session(m_library->setting("activeSession").toInteger()) : Session{};
    m_threshold = qBound(70, m_library->setting("activeThreshold", 80).toInt(), 100);
    m_restorePosition = sameTrack && m_library->setting("rememberPosition", true).toBool()
                            ? qMax<qint64>(0, m_library->setting("position", 0).toInteger()) : 0;
    if (m_session.track != m_queue.current() || !m_session.id) {
        m_session = m_library->startSession(m_queue.current(), available.value(m_queue.current()).duration);
        if (m_restorePosition > 0)
            m_session.sought = true;
    }
    load(m_queue.current(), false, true);
}
void Playback::forget(const QVector<qint64> &ids) {
    if (m_shutdown) return;
    if (ids.contains(m_queue.current())) {
        finish();
        haltTransport();
        m_player.setSource({});
    }
    QVector<qint64> remaining = m_queue.items;
    const QSet<qint64> removed(ids.cbegin(), ids.cend());
    remaining.removeIf([&](qint64 id) { return removed.contains(id); });
    auto current = m_queue.current();
    m_queue.set(remaining, remaining.contains(current) ? current : 0);
    if (m_queue.current() && ids.contains(current))
        load(m_queue.current(), false);
    saveQueue();
    emit trackChanged();
}
QString Playback::roundStatus() const {
    if (!m_session.id)
        return "每一段音乐，都值得慢慢听。";
    if (m_session.sought)
        return "本轮已跳转进度，不计入播放次数";
    if (m_session.counted)
        return "本轮已计入播放次数";
    return QString("正常播放达到 %1% 后计入一次").arg(m_threshold);
}
void Playback::onError(const QString &text) {
    if (m_shutdown) return;
    if (!m_queue.current())
        return;
    auto id = m_queue.current();
    if (m_failed.contains(id))
        return;
    m_failed.insert(id);
    emit error(text);
    finish();
    haltTransport();
    if(m_externalQueue){m_loading=false;QTimer::singleShot(150,this,[this,id]{if(!m_shutdown&&m_externalQueue&&m_queue.current()==id)emit advanceRequested(true);});return;}
    if (m_failed.size() >= m_queue.items.size()) {
        m_loading = false;
        emit stateChanged();
        return;
    }
    QTimer::singleShot(150, this, [this, id] {
        if (m_shutdown || m_queue.current() != id)
            return;
        for (int i = 0; i < m_queue.items.size(); ++i) {
            auto next = m_queue.next(true);
            if (!next)
                break;
            if (!m_failed.contains(next)) {
                load(next, true);
                return;
            }
        }
        emit stateChanged();
    });
}
qint64 Playback::position() const {
    if(m_restorePosition>=0)return m_restorePosition;
    if (!m_midi)
        return m_player.position();
    return m_midiBackend->position();
}
qint64 Playback::duration() const { return m_midi ? m_midiDuration : m_player.duration(); }
bool Playback::playing() const {
    if (m_shutdown) return false;
    if (m_midi)
        return m_midiPlaying;
    return m_player.playbackState() == QMediaPlayer::PlayingState;
}
QMediaPlayer::PlaybackState Playback::transportState() const {
    if (m_shutdown) return QMediaPlayer::StoppedState;
    return m_midi ? (m_midiPlaying ? QMediaPlayer::PlayingState : QMediaPlayer::PausedState) : m_player.playbackState();
}
bool Playback::seekable() const {
    if (m_midi)
        return m_midiDuration > 0;
    return m_player.isSeekable();
}
void Playback::haltTransport() {
    m_fader.reset();
    stopMidi();
    if (m_transcode) {
        auto *process = m_transcode.data();
        m_transcode.clear();
        process->kill();
        process->deleteLater();
    }
    m_player.stop();
    DiskCache::releaseActive(m_player.source().toLocalFile());
}
void Playback::stopMidi() {
    if(!m_midiBackend->close())qWarning().noquote()<<"Playback::stopMidi:"<<m_midiBackend->error();
    m_midi = false;
    m_midiPlaying = false;
}
bool Playback::startMidi(const QString &path, bool autoplay) {
    stopMidi();
    m_player.stop();
    m_player.setSource({});
#ifndef Q_OS_WIN
    Q_UNUSED(path);
    Q_UNUSED(autoplay);
    m_loading = false;
    onError("MIDI 播放需要 Windows FluidSynth 运行库。");
    return false;
#else
    if (!m_midiBackend->open(path)) {
        m_loading = false;
        onError(m_midiBackend->error());
        return false;
    }
    if(!m_midiBackend->soundFontWarning().isEmpty())emit midiSoundFontFallback(m_midiBackend->soundFontWarning());
    if (!m_midiBackend->setVolume(qRound(m_volume*m_fader.gain()))) { onError(m_midiBackend->error()); return false; }
    m_midiDuration = m_midiBackend->duration();
    m_session.duration = m_midiDuration;
    m_library->saveSession(m_session, 0, m_threshold);
    m_midi = true;
    m_loading = false;
    qint64 start = 0;
    if (m_restorePosition >= 0) {
        start = qBound<qint64>(0, m_restorePosition, qMax<qint64>(0, m_midiDuration - 1));
        m_restorePosition = -1;
        if (!m_midiBackend->seek(start)) { onError(m_midiBackend->error()); return false; }
    }
    m_lastPosition = start;
    m_lastWall = m_elapsed.elapsed();
    if (autoplay) {
        if (!m_midiBackend->play()) { onError(m_midiBackend->error()); return false; }
        m_midiPlaying = true;
        m_fader.to(1,m_library->setting("playbackFade",false).toBool());
    }
    emit positionChanged(start, m_midiDuration);
    emit stateChanged();
    return true;
#endif
}
bool Playback::ensurePlayable(const Track &track, bool autoplay) {
    const int generation = ++m_playGeneration;
    stopMidi();
    if (m_transcode) {
        auto *process = m_transcode.data();
        m_transcode.clear();
        process->kill();
        process->deleteLater();
    }
    const QString path = m_library->absolute(track.file);
    const QString suffix = QFileInfo(path).suffix();
    if (isMidiSuffix(suffix))
        return startMidi(path, autoplay);
    if (!needsTranscodedPlayback(suffix)) {
        m_player.setSource(QUrl::fromLocalFile(path));
        if (autoplay)
            m_player.play();
        return true;
    }
    QDir cache(m_library->root() + "/cache");
    cache.mkpath(".");
    const auto stamp = QFileInfo(path).lastModified().toMSecsSinceEpoch();
    const auto key = QCryptographicHash::hash((path + QString::number(stamp)).toUtf8(), QCryptographicHash::Sha1).toHex();
    const QString flac = cache.filePath(QString::fromLatin1(key) + ".flac");
    if (QFileInfo::exists(flac) && QFileInfo(flac).size() > 0) {
        DiskCache::markActive(flac);
        m_player.setSource(QUrl::fromLocalFile(flac));
        DiskCache::trim(m_library,{flac});
        if (autoplay)
            m_player.play();
        return true;
    }
    const auto exe = toolPath("ffmpeg");
    if (exe.isEmpty()) {
        m_loading = false;
        onError("这个格式需要精简 FFmpeg。请完成首次准备后再播放 " + suffix.toUpper() + "。");
        return false;
    }
    auto *process = new QProcess(this);
    m_transcode = process;
    process->setProgram(exe);
    process->setArguments({"-y", "-v", "error", "-i", path, "-map", "0:a:0", "-c:a", "flac", flac});
    connect(process, &QProcess::finished, this, [this, process, flac, generation, id = track.id](int code, QProcess::ExitStatus status) {
        if (m_transcode == process)
            m_transcode.clear();
        process->deleteLater();
        if (generation != m_playGeneration || m_queue.current() != id)
            return;
        if (code != 0 || status != QProcess::NormalExit || !QFileInfo::exists(flac) || QFileInfo(flac).size() <= 0) {
            QFile::remove(flac);
            m_loading = false;
            onError("转码失败，暂时无法播放这种格式。");
            return;
        }
        m_player.setSource(QUrl::fromLocalFile(flac));
        if (m_autoStart)
            m_player.play();
        DiskCache::markActive(flac);DiskCache::trim(m_library,{flac});
    });
    process->start();
    return true;
}
} // namespace relaxer
