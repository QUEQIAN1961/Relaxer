#pragma once

#include <QString>
#include <QStringList>

namespace relaxer {

inline QString lowerOnlineQuality(const QString &quality)
{
    if(quality=="hires")return "lossless";
    if(quality=="lossless")return "exhigh";
    if(quality=="exhigh")return "standard";
    return {};
}

inline QStringList neteaseVideoQualities()
{
    return {"240","360","480","720","1080"};
}

inline QString lowerNeteaseVideoQuality(const QString &quality)
{
    const auto levels=neteaseVideoQualities();
    const auto index=levels.indexOf(quality);
    return index>0?levels.at(index-1):QString{};
}

inline QString lowerBilibiliVideoQuality(const QString &quality)
{
    static const QStringList levels{"16","32","64","74","80","112","116","120","125","126","127"};
    const auto index=levels.indexOf(quality);
    return index>0?levels.at(index-1):QString{};
}

inline QString lowerBilibiliAudioQuality(const QString &quality)
{
    if(quality=="hires")return "high";
    if(quality=="high")return "standard";
    return {};
}

inline QString downloadQualityLabel(const QString &quality)
{
    if(quality=="hires")return "Hi-Res";
    if(quality=="lossless")return "无损";
    if(quality=="exhigh")return "极高";
    if(quality=="standard")return "标准";
    return {};
}

}
