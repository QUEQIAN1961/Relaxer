#include "vst3-preview-bridge.h"

#include "playback.h"

#include <QCoreApplication>
#include <QDir>
#include <QFileInfo>
#include <QJsonArray>
#include <QMediaMetaData>

#include <limits>

namespace relaxer {
namespace {

using namespace audio;
const auto SettingKey = QStringLiteral("audio.vst3Chains.v1");

enum Role {
    Name = Qt::UserRole + 1, Description, IsPeq, Loaded, Bypassed, CanEdit, Unloading,
};

QByteArray encodeState(const std::uint8_t *data, std::uint32_t size)
{
    return QByteArray(reinterpret_cast<const char *>(data), size).toBase64();
}

} // namespace

Vst3PreviewBridge::Vst3PreviewBridge(Playback *playback, Library *library, QObject *parent)
    : QAbstractListModel(parent), m_playback(playback), m_library(library)
{
#if defined(Q_OS_WIN) && (defined(__x86_64__) || defined(_M_X64))
    m_available = QCoreApplication::arguments().contains(QStringLiteral("--experimental-vst3"));
#endif
    if (!m_available)
        return;

    m_effects.push_back(peqEffect());
    const auto saved = m_library->setting(SettingKey).toObject();
    m_presets = saved.value("presets").toObject();
    m_activePreset = saved.value("active").toString();
    if (m_presets.contains(m_activePreset)) {
        QTimer::singleShot(0, this, [this] {
            restore(m_presets.value(m_activePreset).toArray());
        });
    }

    auto *player = m_playback->media();
    connect(m_playback, &Playback::audioSourceAboutToStart, this,
            [] { relaxer_vst3_select_output(nullptr); });
    connect(player, &QMediaPlayer::sourceChanged, this,
            [] { relaxer_vst3_select_output(nullptr); });
    connect(player, &QMediaPlayer::mediaStatusChanged, this, &Vst3PreviewBridge::refreshOutput);
    connect(player, &QMediaPlayer::tracksChanged, this, &Vst3PreviewBridge::refreshOutput);
    connect(player, &QMediaPlayer::audioOutputChanged, this, &Vst3PreviewBridge::refreshOutput);
    m_timer.setInterval(50);
    connect(&m_timer, &QTimer::timeout, this, &Vst3PreviewBridge::service);
}

Vst3PreviewBridge::~Vst3PreviewBridge()
{
    if (!m_available)
        return;
    m_timer.stop();
    relaxer_vst3_set_chain(nullptr, 0);
    relaxer_vst3_select_output(nullptr);
    for (auto &effect : m_effects)
        closeEffect(effect);
}

int Vst3PreviewBridge::rowCount(const QModelIndex &parent) const
{
    return parent.isValid() ? 0 : effectCount();
}

QVariant Vst3PreviewBridge::data(const QModelIndex &idx, int role) const
{
    if (!idx.isValid() || !validRow(idx.row()))
        return {};
    const auto &effect = m_effects[idx.row()];
    switch (role) {
    case Name: return effect.name;
    case Description: return effect.description;
    case IsPeq: return effect.peq;
    case Loaded: return effect.node != nullptr;
    case Bypassed: return effect.bypassed;
    case CanEdit: return effect.canEdit;
    case Unloading: return effect.unloading.isValid();
    default: return {};
    }
}

QHash<int, QByteArray> Vst3PreviewBridge::roleNames() const
{
    return {{Name, "effectName"}, {Description, "effectDescription"}, {IsPeq, "isPeq"},
            {Loaded, "effectLoaded"}, {Bypassed, "effectBypassed"}, {CanEdit, "canEdit"},
            {Unloading, "effectUnloading"}};
}

Vst3PreviewBridge::Effect Vst3PreviewBridge::peqEffect() const
{
    Effect effect;
    effect.peq = true;
    effect.name = tr("参数均衡器（PEQ）");
    effect.record = {{"kind", "peq"}};
    return effect;
}

bool Vst3PreviewBridge::ensureHost()
{
    if (m_host)
        return true;
    m_hostLibrary.setFileName(QCoreApplication::applicationDirPath() + "/RelaxerVst3Host.dll");
    const auto getter = reinterpret_cast<GetVst3HostV2>(m_hostLibrary.resolve("relaxer_vst3_host_v2"));
    m_host = getter ? getter() : nullptr;
    if (m_host && m_host->size == sizeof(Vst3HostV2))
        return true;
    m_host = nullptr;
    if (m_hostLibrary.isLoaded())
        m_hostLibrary.unload();
    return false;
}

Vst3PreviewBridge::Effect Vst3PreviewBridge::createEffect(const QJsonObject &record)
{
    Effect effect;
    effect.record = record;
    const QFileInfo file(QDir::cleanPath(record.value("path").toString()));
    effect.name = record.value("name").toString(file.completeBaseName());
    effect.bypassed = record.value("bypassed").toBool();
    if (!file.exists() || file.suffix().compare(QStringLiteral("vst3"), Qt::CaseInsensitive) != 0) {
        effect.description = tr("找不到 .vst3 文件或插件目录。");
        return effect;
    }
    if (!ensureHost()) {
        effect.description = tr("无法加载 VST3 宿主组件。");
        return effect;
    }

    const auto path = file.absoluteFilePath();
    const auto nativePath = QDir::toNativeSeparators(path).toStdWString();
    const auto id = record.value("classId").toString().toUtf8();
    char error[256]{};
    Vst3PluginInfo info{};
    effect.instance = m_host->open(nativePath.c_str(), id.constData(), &info, error, sizeof(error));
    if (!effect.instance) {
        effect.description = tr("加载失败：%1").arg(QString::fromUtf8(error));
        return effect;
    }

    const auto component = QByteArray::fromBase64(record.value("component").toString().toLatin1());
    const auto controller = QByteArray::fromBase64(record.value("controller").toString().toLatin1());
    std::vector<Vst3ParameterValue> edits;
    const auto savedEdits = record.value("pendingEdits").toArray();
    for (const auto &entry : savedEdits) {
        const auto edit = entry.toObject();
        const auto paramId = edit.value("id").toInteger(-1);
        if (paramId >= 0 && paramId <= std::numeric_limits<std::uint32_t>::max() &&
            edit.value("value").isDouble())
            edits.push_back({std::uint32_t(paramId), edit.value("value").toDouble()});
    }
    const Vst3StateView state{
        reinterpret_cast<const std::uint8_t *>(component.constData()),
        reinterpret_cast<const std::uint8_t *>(controller.constData()), edits.data(),
        std::uint32_t(component.size()), std::uint32_t(controller.size()), std::uint32_t(edits.size())
    };
    if (!m_host->restoreState(effect.instance, &state)) {
        closeEffect(effect);
        effect.description = tr("插件状态恢复失败，该槽位已旁路。");
        return effect;
    }
    effect.node = relaxer_vst3_create_node(m_host, effect.instance);
    if (!effect.node) {
        closeEffect(effect);
        effect.description = tr("无法创建插件处理节点。");
        return effect;
    }
    relaxer_vst3_set_bypass(effect.node, effect.bypassed || m_chainBypassed);
    if (info.name[0])
        effect.name = QString::fromUtf8(info.name);
    effect.description = tr("等待本地立体声音乐。");
    effect.canEdit = info.hasController != 0;
    effect.record["kind"] = "vst3";
    effect.record["path"] = path;
    effect.record["name"] = effect.name;
    effect.record["classId"] = QString::fromUtf8(info.classId);
    return effect;
}

void Vst3PreviewBridge::load(const QUrl &path)
{
    if (!m_available)
        return;
    auto effect = createEffect({{"path", path.toLocalFile()}});
    if (!effect.node) {
        report(effect.description);
        return;
    }

    const int row = effectCount();
    beginInsertRows({}, row, row);
    m_effects.push_back(std::move(effect));
    endInsertRows();
    publishChain();
    emit effectCountChanged();
    report(tr("已添加 %1。").arg(m_effects.back().name));
}

void Vst3PreviewBridge::publishChain()
{
    std::vector<Vst3PreviewNode *> nodes;
    const bool previouslyHadPlugin = m_hasPlugin;
    m_hasPlugin = false;
    for (const auto &effect : m_effects) {
        if (effect.peq || effect.node)
            nodes.push_back(effect.node);
        m_hasPlugin |= effect.node != nullptr;
    }
    relaxer_vst3_set_chain(nodes.data(), int(nodes.size()));
    refreshOutput();
    if (m_hasPlugin && !m_timer.isActive())
        m_timer.start();
    if (!m_hasPlugin)
        m_timer.stop();
    if (m_hasPlugin != previouslyHadPlugin)
        emit hasPluginsChanged();
}

bool Vst3PreviewBridge::validRow(int row) const
{
    return row >= 0 && row < effectCount();
}

void Vst3PreviewBridge::moveEffect(int row, int direction)
{
    if ((direction != -1 && direction != 1) || !validRow(row))
        return;
    const int target = row + direction;
    if (!validRow(target) || m_effects[row].unloading.isValid() ||
        m_effects[target].unloading.isValid())
        return;

    beginMoveRows({}, row, row, {}, target > row ? target + 1 : target);
    std::swap(m_effects[row], m_effects[target]);
    endMoveRows();
    publishChain();
    report(tr("处理顺序已调整。"));
}

void Vst3PreviewBridge::setBypassed(int row, bool bypassed)
{
    if (!validRow(row))
        return;
    auto &effect = m_effects[row];
    if (!effect.node || effect.unloading.isValid() || effect.bypassed == bypassed)
        return;
    effect.bypassed = bypassed;
    relaxer_vst3_set_bypass(effect.node, bypassed || m_chainBypassed);
    emit dataChanged(index(row), index(row), {Bypassed});
    service();
}

void Vst3PreviewBridge::setChainBypassed(bool bypassed)
{
    if (!m_available || m_chainBypassed == bypassed)
        return;
    m_chainBypassed = bypassed;
    for (auto &effect : m_effects) {
        if (effect.node && !effect.unloading.isValid())
            relaxer_vst3_set_bypass(effect.node, effect.bypassed || bypassed);
    }
    emit chainBypassedChanged();
    service();
}

void Vst3PreviewBridge::unload(int row)
{
    if (!validRow(row))
        return;
    auto &effect = m_effects[row];
    if (effect.peq || effect.unloading.isValid())
        return;
    if (!effect.node || relaxer_vst3_is_dry(effect.node)) {
        removeEffect(row);
        return;
    }
    relaxer_vst3_set_bypass(effect.node, true);
    effect.unloading.start();
    effect.description = tr("正在卸载。");
    emit dataChanged(index(row), index(row), {Description, Unloading});
}

void Vst3PreviewBridge::openEditor(int row, QWindow *owner)
{
    if (!validRow(row))
        return;
    auto &effect = m_effects[row];
    if (!effect.instance || !effect.canEdit || effect.unloading.isValid())
        return;
    const auto result = m_host->showEditor(effect.instance,
        owner ? reinterpret_cast<void *>(owner->winId()) : nullptr);
    if (result < 0) {
        effect.canEdit = false;
        emit dataChanged(index(row), index(row), {CanEdit});
        report(tr("该插件没有可用的原生编辑器。"));
    } else if (result == 0) {
        report(tr("打开插件编辑器失败。"));
    }
}

void Vst3PreviewBridge::saveChain(const QString &name)
{
    if (!m_available)
        return;
    const auto title = name.trimmed().isEmpty() ? tr("默认") : name.trimmed();

    QJsonArray nodes;
    for (auto &effect : m_effects) {
        if (effect.unloading.isValid()) {
            report(tr("请在卸载完成后保存。"));
            return;
        }
        auto record = effect.record;
        if (effect.node) {
            Vst3StateView state{};
            if (!relaxer_vst3_capture_state(effect.node, &state)) {
                report(tr("无法保存 %1 的插件状态。").arg(effect.name));
                return;
            }
            QJsonArray edits;
            for (std::uint32_t i = 0; i < state.pendingCount; ++i) {
                const auto &edit = state.pendingEdits[i];
                edits.append(QJsonObject{{"id", qint64(edit.id)}, {"value", edit.value}});
            }
            record["component"] = QString::fromLatin1(encodeState(state.component, state.componentSize));
            record["controller"] = QString::fromLatin1(encodeState(state.controller, state.controllerSize));
            record["pendingEdits"] = edits;
            record["bypassed"] = effect.bypassed;
        }
        nodes.append(record);
    }

    auto presets = m_presets;
    presets[title] = nodes;
    if (!m_library->setSetting(SettingKey, QJsonObject{{"active", title}, {"presets", presets}})) {
        report(tr("保存效果链失败。"));
        return;
    }
    m_presets = std::move(presets);
    m_activePreset = title;
    emit presetsChanged();
    report(tr("已保存方案「%1」。").arg(title));
}

void Vst3PreviewBridge::restore(const QJsonArray &nodes)
{
    std::vector<Effect> restored;
    bool hasPeq = false;
    int missing = 0;
    for (const auto &value : nodes) {
        const auto record = value.toObject();
        const auto kind = record.value("kind").toString();
        if (kind == "peq" && !hasPeq) {
            restored.push_back(peqEffect());
            hasPeq = true;
        } else if (kind == "vst3") {
            auto effect = createEffect(record);
            if (!effect.node)
                ++missing;
            restored.push_back(std::move(effect));
        }
    }
    if (!hasPeq)
        restored.insert(restored.begin(), peqEffect());

    beginResetModel();
    m_effects.swap(restored);
    endResetModel();
    publishChain();
    for (auto &effect : restored)
        closeEffect(effect);
    emit effectCountChanged();
    if (missing)
        report(tr("已恢复方案「%1」，%2 个插件不可用。").arg(m_activePreset).arg(missing));
    else
        report(tr("已恢复方案「%1」。").arg(m_activePreset));
}

void Vst3PreviewBridge::restoreChain(const QString &name)
{
    if (!m_available || !m_presets.contains(name))
        return;
    m_activePreset = name;
    restore(m_presets.value(name).toArray());
    emit presetsChanged();
    if (!m_library->setSetting(SettingKey, QJsonObject{{"active", name}, {"presets", m_presets}}))
        report(tr("方案已加载，保存启动时的方案选择失败。"));
}

void Vst3PreviewBridge::refreshOutput()
{
    auto *player = m_playback->media();
    const auto status = player->mediaStatus();
    const bool prepared = status == QMediaPlayer::LoadedMedia || status == QMediaPlayer::BufferedMedia
        || status == QMediaPlayer::BufferingMedia || status == QMediaPlayer::StalledMedia;
    const bool localMusic = m_hasPlugin && prepared && player->source().isLocalFile() &&
        !player->audioTracks().isEmpty() && player->videoTracks().isEmpty() &&
        !isVideoTrack(m_playback->current());
    relaxer_vst3_select_output(localMusic ? player->audioOutput() : nullptr);
}

void Vst3PreviewBridge::service()
{
    using Status = Vst3PreviewStatus;
    for (int row = effectCount() - 1; row >= 0; --row) {
        auto &effect = m_effects[row];
        if (!effect.node)
            continue;
        if (effect.unloading.isValid()) {
            if (relaxer_vst3_is_dry(effect.node) || effect.unloading.elapsed() >= 200)
                removeEffect(row);
            continue;
        }

        QString description;
        switch (relaxer_vst3_service(effect.node)) {
        case Status::WaitingForAudio: description = tr("等待本地立体声音乐。"); break;
        case Status::Ready:
            description = effect.bypassed ? tr("已旁路。")
                : m_chainBypassed ? tr("VST3 已整体旁路。") : tr("正在处理本地音乐。");
            break;
        case Status::UnsupportedFormat: description = tr("当前输出格式不受支持，已旁路。"); break;
        case Status::UnsupportedEffect: description = tr("插件不支持当前格式或具有延迟，已旁路。"); break;
        case Status::ProcessingError: description = tr("插件处理出错，已旁路。"); break;
        }
        if (description != effect.description) {
            effect.description = description;
            emit dataChanged(index(row), index(row), {Description});
        }
    }
}

void Vst3PreviewBridge::removeEffect(int row)
{
    beginRemoveRows({}, row, row);
    auto effect = std::move(m_effects[row]);
    m_effects.erase(m_effects.begin() + row);
    endRemoveRows();
    publishChain();
    closeEffect(effect);
    emit effectCountChanged();
    report(tr("已卸载 %1。").arg(effect.name));
}

void Vst3PreviewBridge::closeEffect(Effect &effect)
{
    if (effect.node)
        relaxer_vst3_destroy_node(effect.node);
    if (effect.instance)
        m_host->close(effect.instance);
    effect.node = nullptr;
    effect.instance = nullptr;
}

void Vst3PreviewBridge::report(const QString &message)
{
    if (message != m_status) {
        m_status = message;
        emit statusChanged();
    }
}

} // namespace relaxer
