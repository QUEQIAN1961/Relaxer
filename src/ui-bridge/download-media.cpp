#include "download-media.h"

#include <QBuffer>
#include <QFile>
#include <QTemporaryFile>
#include <QThread>
#include <cstring>
#include <memory>

extern "C" {
#include <libavcodec/avcodec.h>
#include <libavformat/avformat.h>
#include <libavutil/mathematics.h>
}

namespace relaxer {
namespace {

struct Input {
    AVFormatContext *format = nullptr;
    AVPacket *packet = av_packet_alloc();
    AVStream *stream = nullptr;
    AVStream *output = nullptr;
    ~Input() { av_packet_free(&packet); avformat_close_input(&format); }

    bool open(const QString &path, const QByteArray &key)
    {
        format = avformat_alloc_context();
        if (!format || !packet) return false;
        format->interrupt_callback.callback = [](void *) {
            return int(QThread::currentThread()->isInterruptionRequested());
        };
        AVDictionary *options = nullptr;
        av_dict_set(&options, "protocol_whitelist", "file", 0);
        if (!key.isEmpty()) av_dict_set(&options, "decryption_key", key.toHex().constData(), 0);
        const auto *demuxer = key.isEmpty() ? nullptr : av_find_input_format("mov");
        const auto status = avformat_open_input(&format, path.toUtf8().constData(), demuxer, &options);
        av_dict_free(&options);
        return status >= 0;
    }

    bool select(AVMediaType type)
    {
        if (avformat_find_stream_info(format, nullptr) < 0) return false;
        for (unsigned index = 0; index < format->nb_streams; ++index) {
            auto *candidate = format->streams[index];
            if (candidate->codecpar->codec_type == type && !(candidate->disposition & AV_DISPOSITION_ATTACHED_PIC)) {
                stream = candidate;
                return true;
            }
        }
        return false;
    }

    int read()
    {
        av_packet_unref(packet);
        int result;
        while ((result = av_read_frame(format, packet)) >= 0) {
            if (packet->stream_index == stream->index) break;
            av_packet_unref(packet);
        }
        return result;
    }
};

struct Output {
    AVFormatContext *format = nullptr;
    ~Output()
    {
        if (!format) return;
        avio_closep(&format->pb);
        avformat_free_context(format);
    }
};

bool addStream(AVFormatContext *output, Input &input)
{
    input.output = avformat_new_stream(output, nullptr);
    if (!input.output || avcodec_parameters_copy(input.output->codecpar, input.stream->codecpar) < 0)
        return false;
    input.output->codecpar->codec_tag = 0;
    input.output->time_base = input.stream->time_base;
    input.output->disposition = input.stream->disposition;
    av_dict_copy(&input.output->metadata, input.stream->metadata, 0);
    return true;
}

bool canDecodeAudio(Input &input)
{
    const auto *decoder = avcodec_find_decoder(input.stream->codecpar->codec_id);
    if (!decoder) return false;
    auto closeCodec = [](AVCodecContext *context) { avcodec_free_context(&context); };
    auto closeFrame = [](AVFrame *frame) { av_frame_free(&frame); };
    std::unique_ptr<AVCodecContext, decltype(closeCodec)> codec(avcodec_alloc_context3(decoder), closeCodec);
    std::unique_ptr<AVFrame, decltype(closeFrame)> frame(av_frame_alloc(), closeFrame);
    if (!codec || !frame || avcodec_parameters_to_context(codec.get(), input.stream->codecpar) < 0
        || avcodec_open2(codec.get(), decoder, nullptr) < 0) return false;
    for (int packet = 0; packet < 8 && input.read() >= 0; ++packet) {
        if (avcodec_send_packet(codec.get(), input.packet) < 0) return false;
        if (avcodec_receive_frame(codec.get(), frame.get()) >= 0 && frame->nb_samples > 0) return true;
    }
    return false;
}

}

bool isEncryptedDownload(const QString &path)
{
    Input input;
    if (!input.open(path, {})) return false;
    // Read packet side data from the container, before decoding any samples.
    for (int packet = 0; packet < 32 && av_read_frame(input.format, input.packet) >= 0; ++packet) {
        if (av_packet_get_side_data(input.packet, AV_PKT_DATA_ENCRYPTION_INFO, nullptr)) return true;
        av_packet_unref(input.packet);
    }
    return false;
}

QString validateDownloadedAudio(const QString &path, qint64 expectedDuration, bool lossless,
                                bool *tryLowerQuality, qint64 *mp3BitRate)
{
    Input input;
    if (!input.open(path, {}) || !input.select(AVMEDIA_TYPE_AUDIO) || !canDecodeAudio(input))
        return "下载内容没有可播放的音轨";
    const auto codec = input.stream->codecpar->codec_id;
    if (lossless && codec != AV_CODEC_ID_FLAC && codec != AV_CODEC_ID_ALAC && codec != AV_CODEC_ID_APE){
        if(tryLowerQuality)*tryLowerQuality=true;
        return "平台只返回了较低音质，请切换下载音质后重试";
    }
    const auto duration = input.stream->duration > 0
        ? av_rescale_q(input.stream->duration, input.stream->time_base, AVRational{1, 1000})
        : input.format->duration / 1000;
    if (expectedDuration > 15000 && duration > 0 && duration < expectedDuration - qMax<qint64>(3000, expectedDuration / 10)){
        if(tryLowerQuality)*tryLowerQuality=true;
        return "下载时长短于完整曲目，平台可能只提供了试听片段";
    }
    if(mp3BitRate&&codec==AV_CODEC_ID_MP3)*mp3BitRate=input.stream->codecpar->bit_rate;
    return {};
}

NcmRestoreResult remuxDownloadedMedia(const QString &audioPath, const QString &videoPath,
                                     const QString &base, bool withVideo, const QImage &cover,
                                     const QVariantMap &tags, const QByteArray &key)
{
    Input audio, video;
    if (!audio.open(audioPath, key) || !audio.select(AVMEDIA_TYPE_AUDIO))
        return {{}, "下载文件没有可读取的音轨"};
    if (!key.isEmpty()) {
        Input verification;
        if (!verification.open(audioPath, key) || !verification.select(AVMEDIA_TYPE_AUDIO) || !canDecodeAudio(verification))
            return {{}, "无法还原音轨，请核对文件密钥"};
    }
    if (withVideo && (!video.open(videoPath.isEmpty() ? audioPath : videoPath, {}) || !video.select(AVMEDIA_TYPE_VIDEO)))
        return {{}, "下载文件没有可读取的视频轨"};

    QString suffix = "m4a";
    const char *muxer = "ipod";
    if (withVideo) { suffix = "mp4"; muxer = "mp4"; }
    else {
        switch (audio.stream->codecpar->codec_id) {
        case AV_CODEC_ID_AAC: case AV_CODEC_ID_ALAC: break;
        case AV_CODEC_ID_FLAC: suffix = "flac"; muxer = "flac"; break;
        case AV_CODEC_ID_MP3: suffix = "mp3"; muxer = "mp3"; break;
        case AV_CODEC_ID_OPUS: suffix = "opus"; muxer = "opus"; break;
        case AV_CODEC_ID_VORBIS: suffix = "ogg"; muxer = "ogg"; break;
        default: return {{}, "当前音轨编码无法无损封装为标准文件"};
        }
    }
    const auto target = base + "." + suffix;
    QTemporaryFile pending(base + ".relaxer-XXXXXX");
    if (!pending.open()) return {{}, "无法创建媒体输出文件"};
    pending.close();

    Output output;
    if (avformat_alloc_output_context2(&output.format, nullptr, muxer, nullptr) < 0 || !output.format
        || !addStream(output.format, audio) || (withVideo && !addStream(output.format, video)))
        return {{}, "无法创建标准媒体容器"};
    av_dict_copy(&output.format->metadata, audio.format->metadata, 0);
    for (const auto *field : {"title", "artist", "album"}) {
        const auto value = tags.value(QString::fromLatin1(field)).toString().toUtf8();
        if (!value.isEmpty()) av_dict_set(&output.format->metadata, field, value.constData(), 0);
    }

    AVStream *pictureStream = nullptr;
    QByteArray jpeg;
    if (!withVideo && !cover.isNull() && suffix != "opus" && suffix != "ogg") {
        const int side = qMin(cover.width(), cover.height());
        const auto square = cover.copy((cover.width() - side) / 2, (cover.height() - side) / 2, side, side);
        const auto image = side > 600 ? square.scaled(600, 600, Qt::KeepAspectRatio, Qt::SmoothTransformation) : square;
        QBuffer encoded(&jpeg);
        if (!encoded.open(QIODevice::WriteOnly) || !image.save(&encoded, "JPEG", 90))
            return {{}, "无法生成方形封面"};
        pictureStream = avformat_new_stream(output.format, nullptr);
        if (!pictureStream) return {{}, "无法添加封面"};
        pictureStream->disposition = AV_DISPOSITION_ATTACHED_PIC;
        pictureStream->codecpar->codec_type = AVMEDIA_TYPE_VIDEO;
        pictureStream->codecpar->codec_id = AV_CODEC_ID_MJPEG;
        pictureStream->codecpar->width = image.width();
        pictureStream->codecpar->height = image.height();
        pictureStream->time_base = AVRational{1, 1000};
    }

    int result = avio_open(&output.format->pb, pending.fileName().toUtf8().constData(), AVIO_FLAG_WRITE);
    if (result < 0 || avformat_write_header(output.format, nullptr) < 0)
        return {{}, "无法写入标准媒体文件头"};
    if (pictureStream) {
        auto release = [](AVPacket *packet) { av_packet_free(&packet); };
        std::unique_ptr<AVPacket, decltype(release)> picture(av_packet_alloc(), release);
        if (!picture || av_new_packet(picture.get(), int(jpeg.size())) < 0) return {{}, "无法写入封面"};
        std::memcpy(picture->data, jpeg.constData(), size_t(jpeg.size()));
        picture->stream_index = pictureStream->index;
        picture->pts = picture->dts = 0;
        picture->flags |= AV_PKT_FLAG_KEY;
        if (av_interleaved_write_frame(output.format, picture.get()) < 0) return {{}, "无法写入封面"};
    }

    auto nextAudio = audio.read(), nextVideo = withVideo ? video.read() : AVERROR_EOF;
    if (nextAudio < 0 || (withVideo && nextVideo < 0)) return {{}, "下载的媒体轨道为空"};
    while (nextAudio >= 0 || nextVideo >= 0) {
        if (QThread::currentThread()->isInterruptionRequested()) return {{}, "已取消转换"};
        const bool useAudio = nextVideo < 0 || (nextAudio >= 0
            && av_compare_ts(audio.packet->dts, audio.stream->time_base, video.packet->dts, video.stream->time_base) <= 0);
        auto &input = useAudio ? audio : video;
        if (av_packet_get_side_data(input.packet, AV_PKT_DATA_ENCRYPTION_INFO, nullptr))
            return {{}, "媒体仍为加密格式，缺少可用的文件密钥"};
        av_packet_rescale_ts(input.packet, input.stream->time_base, input.output->time_base);
        input.packet->stream_index = input.output->index;
        input.packet->pos = -1;
        result = av_interleaved_write_frame(output.format, input.packet);
        if (result < 0) return {{}, "媒体封装失败，请检查音视频轨道"};
        (useAudio ? nextAudio : nextVideo) = input.read();
    }
    if (nextAudio != AVERROR_EOF || nextVideo != AVERROR_EOF
        || av_write_trailer(output.format) < 0 || avio_closep(&output.format->pb) < 0)
        return {{}, "无法完整保存媒体文件"};
    if (!pending.rename(target)) return {{}, "成品文件已存在或无法写入"};
    pending.setAutoRemove(false);
    return {target, {}};
}

}
