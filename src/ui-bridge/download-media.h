#pragma once

#include "ncm-restore.h"
#include <QImage>
#include <QVariantMap>

namespace relaxer {

bool isEncryptedDownload(const QString &path);
QString validateDownloadedAudio(const QString &path, qint64 expectedDuration = 0,
                                bool lossless = false, bool *tryLowerQuality = nullptr,
                                qint64 *mp3BitRate = nullptr);
NcmRestoreResult remuxDownloadedMedia(const QString &audioPath, const QString &videoPath,
                                     const QString &base, bool withVideo, const QImage &cover,
                                     const QVariantMap &tags, const QByteArray &key = {});

}
