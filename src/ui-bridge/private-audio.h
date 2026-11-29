#pragma once

#include "ncm-restore.h"
#include <QByteArray>

namespace relaxer {

// The returned suffix is the verified private container, or a platform hint
// for QMC variants that have no identifying header.
QString privateAudioFormat(const QByteArray &prefix, const QString &name);
QString publicAudioFormat(const QByteArray &prefix);
QByteArray cencKey(const QString &value);
NcmRestoreResult restorePrivateAudio(const QString &input, const QString &base,
                                     const QString &format, const QString &key = {});

}
