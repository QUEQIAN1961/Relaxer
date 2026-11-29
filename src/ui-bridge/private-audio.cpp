// QMC and KGM format code and tables adapted from MusicKey (MIT),
// commit 5ee0d19c28021348f89a78933c99c7567c135cf5.
// The packet key parser follows qishui-decrypt (MIT),
// commit d360c20a697f9988c6b567c924af5b9784d18390.
#include "private-audio.h"
#include "download-media.h"

#include <QFile>
#include <QFileInfo>
#include <QRegularExpression>
#include <QTemporaryFile>
#include <QThread>
#include <QtEndian>
#include <cmath>
#include <functional>
#include <lzma.h>
#include <utility>

namespace relaxer {
namespace {

const auto kgmMagic = QByteArray::fromHex("7cd532eb86027f4ba8afa68e0fff9914");
const auto vprMagic = QByteArray::fromHex("0528bc96e9e45a4391aabdd07af53631");
const auto staticQmc = QByteArray::fromHex(
    "c34ad6ca9067f752d8a166629f5b0900c35e95239f13117ed8923fbc90bb740e"
    "c347743d90aa3f51d8f411849fde951dc3c609d59ffa66f9d8f0f7a090a1d6f3"
    "c3f3d6a190a0f7f0d8f966fa9fd509c6c31d95de9f8411f4d8513faa903d7447"
    "c30e74bb90bc3f92d87e11139f23955ec300095b9f6266a1d852f76790cad64a");
const auto kgmMask = QByteArray::fromHex(
    "b8d53db2e9af788c8333715176a0cd372f3e358da9be98b7e78c22ce5a61df68"
    "6989fea5b6dea977fcc8bdbde56d3e5a36ef694ebee1e9661cf3d902b6f2129b"
    "44d06fb93589b6466d73820669c1edd785c230dfa262be792d62623d0d7ebe48"
    "892302a0e4d57551320253fd163a213b160fc3b2bbb3e2ba3a3d13ecf6014584"
    "a5700f93490c64cd31d5cc4c07019e001a2390bf881e3baba63ec47347107e3b"
    "5ebce30084ff09d4e0890f5b58704ffb65d85c531bd3c8c6bfef98b0504f0fea"
    "e583588c282c8467cdd09e47db2750caf46363e8977f1b4b0cc2c1214ccc58f5"
    "9452a3f3d3e068f40023f35e0a7b93ddab12b213e884d7a79f0f324c551d0436"
    "52dc03f3f94e42e93d61ef7cb6b39350");

QByteArray base64(const QByteArray &value)
{
    return QByteArray::fromBase64(value, QByteArray::AbortOnBase64DecodingErrors);
}

quint64 teaBlock(quint64 block, const QByteArray &key)
{
    quint32 left = block >> 32, right = block;
    constexpr quint32 delta = 0x9e3779b9;
    quint32 sum = delta * 16;
    const auto *bytes = key.constData();
    const auto a = qFromBigEndian<quint32>(bytes), b = qFromBigEndian<quint32>(bytes + 4);
    const auto c = qFromBigEndian<quint32>(bytes + 8), d = qFromBigEndian<quint32>(bytes + 12);
    for (int round = 0; round < 16; ++round) {
        right -= ((left << 4) + c) ^ (left + sum) ^ ((left >> 5) + d);
        left -= ((right << 4) + a) ^ (right + sum) ^ ((right >> 5) + b);
        sum -= delta;
    }
    return (quint64(left) << 32) | right;
}

QByteArray teaDecrypt(const QByteArray &cipher, const QByteArray &key)
{
    if (cipher.size() < 16 || cipher.size() % 8 || key.size() != 16) return {};
    QByteArray clear(cipher.size(), Qt::Uninitialized);
    quint64 previous = 0, mixed = 0;
    for (qsizetype offset = 0; offset < cipher.size(); offset += 8) {
        const auto block = qFromBigEndian<quint64>(cipher.constData() + offset);
        mixed = teaBlock(block ^ mixed, key);
        qToBigEndian(mixed ^ previous, clear.data() + offset);
        previous = block;
    }
    const int start = 3 + (quint8(clear[0]) & 7);
    if (start >= clear.size() - 7 || clear.right(7) != QByteArray(7, '\0')) return {};
    return clear.mid(start, clear.size() - start - 7);
}

QByteArray qmcMasterKey(QByteArray encoded)
{
    const auto v2 = QByteArray("QQMusic EncV2,Key:").toBase64();
    if (encoded.startsWith(v2)) {
        encoded = teaDecrypt(base64(encoded.mid(v2.size())), "386ZJY!@#*$%^&)(");
        encoded = teaDecrypt(encoded, "**#!(#$%&^a1cZ,T");
        if (const auto zero = encoded.indexOf('\0'); zero >= 0) encoded.truncate(zero);
    }
    const auto bytes = base64(encoded);
    if (bytes.size() < 24 || bytes.size() > 2048) return {};
    QByteArray teaKey;
    for (int i = 0; i < 8; ++i) {
        const auto angle = float(106.0f + float(i * 0.1f));
        teaKey += char(qBound(0, int(float(std::abs(std::tan(double(angle)))) * 100.0f), 255));
        teaKey += bytes[i];
    }
    const auto payload = teaDecrypt(bytes.mid(8), teaKey);
    return payload.isEmpty() ? QByteArray{} : bytes.left(8) + payload;
}

struct QmcFooter {
    qint64 size = 0;
    QByteArray key;
    bool externalKey = false;
};

QmcFooter readQmcFooter(QFile &input)
{
    const auto sampleSize = qMin<qint64>(4096, input.size());
    if (sampleSize < 12 || !input.seek(input.size() - sampleSize)) return {};
    const auto tail = input.read(sampleSize);
    if (tail.endsWith("QTag") || tail.endsWith("STag")) {
        const auto size = qFromBigEndian<quint32>(tail.constData() + tail.size() - 8);
        const bool external = tail.endsWith("STag");
        if (size == 0 || size > tail.size() - 8) return {0, {}, true};
        const auto fields = tail.mid(tail.size() - size - 8, size).split(',');
        const auto key = !external && fields.size() == 3 ? fields.first() : QByteArray{};
        return {qint64(size) + 8, key, external};
    }
    if (tail.endsWith(QByteArray("musicex\0", 8)))
        return {tail.size() >= 204 ? 204 : 0, {}, true};
    const auto size = qFromLittleEndian<quint32>(tail.constData() + tail.size() - 4);
    if (size == 0 || size > 0x500 || size > tail.size() - 4) return {};
    auto key = tail.mid(tail.size() - size - 4, size);
    if (const auto end = key.indexOf('\0'); end >= 0) key.truncate(end);
    return base64(key).isEmpty() ? QmcFooter{} : QmcFooter{qint64(size) + 4, key, false};
}

using AudioTransform = std::function<void(QByteArray &, qint64)>;

AudioTransform qmcTransform(const QByteArray &master)
{
    if (master.size() <= 300) {
        auto mask = staticQmc;
        if (!master.isEmpty()) {
            for (int i = 0; i < mask.size(); ++i) {
                const auto index = (i * i + 71214) % master.size();
                const auto shift = (index + 4) % 8;
                const auto byte = quint8(master[index]);
                mask[i] = char((byte << shift) | (byte >> shift));
            }
        }
        return [mask](QByteArray &buffer, qint64 offset) {
            for (auto &byte : buffer) {
                const auto index = offset <= 0x7fff ? offset : offset % 0x7fff;
                byte ^= mask[index % mask.size()];
                ++offset;
            }
        };
    }

    QByteArray state(master.size(), Qt::Uninitialized);
    quint32 hash = 1;
    for (qsizetype i = 0; i < master.size(); ++i) state[i] = char(i);
    for (const auto byte : master) {
        if (!byte) continue;
        const quint32 next = hash * quint8(byte);
        if (!next || next <= hash) break;
        hash = next;
    }
    qsizetype i = 0, j = 0;
    for (; i < state.size(); ++i) {
        j = (j + quint8(state[i]) + quint8(master[i])) % state.size();
        std::swap(state[i], state[j]);
    }
    constexpr int block = 0x1400;
    QByteArray stream(block + 512, Qt::Uninitialized);
    i = j = 0;
    for (auto &byte : stream) {
        i = (i + 1) % state.size();
        j = (j + quint8(state[i])) % state.size();
        std::swap(state[i], state[j]);
        byte = state[(quint8(state[i]) + quint8(state[j])) % state.size()];
    }
    return [master, hash, stream](QByteArray &data, qint64 offset) {
        const auto segmentKey = [hash](qint64 index, quint8 seed) -> quint64 {
            return seed ? quint64(double(hash) / double(quint64(index + 1) * seed) * 100.0) : 0;
        };
        qsizetype cursor = 0;
        for (; cursor < data.size() && offset < 128; ++cursor, ++offset)
            data[cursor] ^= master[segmentKey(offset, quint8(master[offset % master.size()])) % master.size()];
        while (cursor < data.size()) {
            const auto segment = offset / block;
            const auto inBlock = offset % block;
            const auto skip = segmentKey(segment, quint8(master[segment % master.size()])) & 511;
            const auto count = qMin<qint64>(block - inBlock, data.size() - cursor);
            for (qsizetype n = 0; n < count; ++n) data[cursor + n] ^= stream[skip + inBlock + n];
            cursor += count;
            offset += count;
        }
    };
}

const QByteArray &kgmPublicKey()
{
    static const auto key = [] {
        QFile resource(":/qml/private-audio/kugou-key.xz");
        if (!resource.open(QIODevice::ReadOnly)) return QByteArray{};
        const auto packed = resource.readAll();
        QByteArray output(73155904, Qt::Uninitialized);
        uint64_t memoryLimit = 96 * 1024 * 1024;
        size_t in = 0, out = 0;
        const auto status = lzma_stream_buffer_decode(&memoryLimit, 0, nullptr,
            reinterpret_cast<const uint8_t *>(packed.constData()), &in, packed.size(),
            reinterpret_cast<uint8_t *>(output.data()), &out, output.size());
        return status == LZMA_OK && out == size_t(output.size()) ? output : QByteArray{};
    }();
    return key;
}

NcmRestoreResult transformAudio(QFile &input, qint64 start, qint64 length, const QString &base,
                                const AudioTransform &transform)
{
    if (length <= 0 || !input.seek(start)) return {{}, "私有音频数据不完整"};
    QTemporaryFile output(base + ".relaxer-XXXXXX");
    if (!output.open()) return {{}, "无法创建转换文件"};
    QString format;
    for (qint64 offset = 0; offset < length;) {
        if (QThread::currentThread()->isInterruptionRequested()) return {{}, "已取消转换"};
        auto bytes = input.read(qMin<qint64>(length - offset, 256 * 1024));
        if (bytes.isEmpty()) return {{}, "无法完整读取源文件"};
        transform(bytes, offset);
        if (!offset) {
            format = publicAudioFormat(bytes);
            if (format.isEmpty()) return {{}, "无法识别还原后的音频，请核对格式版本或密钥"};
        }
        if (output.write(bytes) != bytes.size()) return {{}, "无法写入转换文件"};
        offset += bytes.size();
    }
    if (!output.flush()) return {{}, "无法保存转换文件"};
    if (const auto error = validateDownloadedAudio(output.fileName()); !error.isEmpty()) return {{}, error};
    const auto target = base + "." + format;
    output.close();
    if (!output.rename(target)) return {{}, "无法保存转换文件，输出路径可能已存在"};
    output.setAutoRemove(false);
    return {target, {}};
}

}

QString publicAudioFormat(const QByteArray &prefix)
{
    if (prefix.startsWith("fLaC")) return "flac";
    if (prefix.startsWith("OggS")) return "ogg";
    if (prefix.startsWith("MAC ")) return "ape";
    if (prefix.startsWith("RIFF") && prefix.mid(8, 4) == "WAVE") return "wav";
    if (prefix.mid(4, 4) == "ftyp") return "m4a";
    if (prefix.startsWith("ID3")) return "mp3";
    if (prefix.size() >= 2 && quint8(prefix[0]) == 255 && (quint8(prefix[1]) & 0xf6) == 0xf0) return "aac";
    if (prefix.size() >= 2 && quint8(prefix[0]) == 255 && (quint8(prefix[1]) & 0xe0) == 0xe0) return "mp3";
    return {};
}

QString privateAudioFormat(const QByteArray &prefix, const QString &name)
{
    if (prefix.startsWith("CTENFDAM")) return "ncm";
    if (prefix.startsWith(kgmMagic) || prefix.startsWith(vprMagic)) {
        if (prefix.size() >= 24 && qFromLittleEndian<quint32>(prefix.constData() + 20) == 5) return "kgg";
        return prefix.startsWith(vprMagic) ? "vpr" : "kgm";
    }
    const auto lower = name.toLower();
    static const QRegularExpression suffix(
        R"(\.(ncm|qishui|qmc(?:flac|ogg|[0-9]+)?|mflac\d*|mgg[0-9l]*|tkm|bkc(?:mp3|m4a|flac|wav|ape|ogg|wma)|mmp4|kgm[a]?|vpr|kgg)(?:\.flac)?$)");
    return suffix.match(lower).captured(1);
}

QByteArray cencKey(const QString &value)
{
    const auto text = value.trimmed().toLatin1();
    static const QRegularExpression hex("^[a-fA-F0-9]{32}$");
    if (hex.match(QString::fromLatin1(text)).hasMatch()) return QByteArray::fromHex(text);
    const auto packed = base64(text);
    if (packed.size() < 4 || packed.size() > 4096) return {};
    const int padding = (quint8(packed[0]) ^ quint8(packed[1]) ^ quint8(packed[2])) - 48;
    if (padding < 0 || padding > packed.size() - 3) return {};
    const auto body = packed.mid(1, packed.size() - padding - 1);
    QByteArray clear(body.size(), Qt::Uninitialized);
    for (qsizetype i = 0; i < body.size(); ++i) {
        const int previous = i < 2 ? (i == 0 ? 0xfa : 0x55) : quint8(body[i - 2]);
        int ones = 0;
        for (auto bits = i; bits; bits &= bits - 1) ++ones;
        auto byte = (quint8(body[i]) ^ previous) - ones - 21;
        while (byte < 0) byte += 255;
        clear[i] = char(byte);
    }
    const char digit = clear[0];
    const int skip = digit >= '0' && digit <= '9' ? digit - '0'
        : digit >= 'a' && digit <= 'z' ? digit - 'a' + 10
        : digit >= 'A' && digit <= 'Z' ? digit - 'A' + 10 : -1;
    if (skip < 0 || clear.size() - 1 - skip != 32) return {};
    const auto candidate = clear.mid(1, 32);
    return hex.match(QString::fromLatin1(candidate)).hasMatch() ? QByteArray::fromHex(candidate) : QByteArray{};
}

NcmRestoreResult restorePrivateAudio(const QString &path, const QString &base,
                                     const QString &format, const QString &key)
{
    if (format == "ncm") return restoreNcm(path, base);
    if (format == "qishui") {
        const auto decoded = cencKey(key);
        if (decoded.isEmpty()) return {{}, "该汽水音频需要与文件对应的密钥"};
        return remuxDownloadedMedia(path, {}, base, false, {}, {}, decoded);
    }
    if (format == "kgg") return {{}, "酷狗 KGG v5 需要客户端文件密钥，当前版本暂不支持"};
    QFile input(path);
    if (!input.open(QIODevice::ReadOnly)) return {{}, "无法读取源文件"};
    if (format == "kgm" || format == "kgma" || format == "vpr") {
        const auto header = input.read(44);
        if (header.size() != 44 || (!header.startsWith(kgmMagic) && !header.startsWith(vprMagic)))
            return {{}, "酷狗音频文件头无效"};
        const auto start = qFromLittleEndian<quint32>(header.constData() + 16);
        const auto version = qFromLittleEndian<quint32>(header.constData() + 20);
        if (version != 3 && version != 4) return {{}, "当前版本暂不支持此酷狗私有音频版本"};
        const auto &publicKey = kgmPublicKey();
        const qint64 length = input.size() - start;
        if (start < 44 || length <= 0 || (length + 15) / 16 > publicKey.size())
            return {{}, "酷狗音频数据越界或缺少格式资源"};
        const auto ownKey = header.mid(28, 16) + '\0';
        return transformAudio(input, start, length, base, [ownKey, &publicKey](QByteArray &data, qint64 position) {
            for (auto &byte : data) {
                const auto value = quint8(byte) ^ quint8(ownKey[position % 17])
                    ^ quint8(publicKey[position / 16]) ^ quint8(kgmMask[position % kgmMask.size()]);
                byte = char(value ^ ((value & 15) << 4));
                ++position;
            }
        });
    }
    if (!privateAudioFormat({}, "file." + format).isEmpty()) {
        const auto footer = readQmcFooter(input);
        const auto supplied = key.trimmed().toLatin1();
        const auto master = qmcMasterKey(supplied.isEmpty() ? footer.key : supplied);
        if (master.isEmpty() && (footer.externalKey || !footer.key.isEmpty() || !supplied.isEmpty()))
            return {{}, "该 QQ 音频需要与文件对应的有效 EKey"};
        return transformAudio(input, 0, input.size() - footer.size, base, qmcTransform(master));
    }
    return {{}, "未识别到支持的私有音频格式"};
}

}
