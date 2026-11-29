#pragma once

#include <QDir>
#include <QFileInfo>
#include <QStringList>

namespace relaxer {

struct MusicStorage {
    QString directory;
    QStringList customDirectories;
};

inline bool sameMusicPath(const QString &first,const QString &second)
{
#ifdef Q_OS_WIN
    return first.compare(second,Qt::CaseInsensitive)==0;
#else
    return first==second;
#endif
}

inline bool isManagedMusicFile(const QString &root,const QString &file,const QStringList &customDirectories,
                               bool allowMissing=false)
{
    const auto stored=QDir::fromNativeSeparators(file);
    if(stored.isEmpty()||QDir::cleanPath(stored)!=stored)return false;
    const QFileInfo info(QDir(root).filePath(stored));
    if(info.isSymLink()||(info.exists()&&!info.isFile())||(!info.exists()&&!allowMissing))return false;
    const bool custom=QDir::isAbsolutePath(stored);
    if(!custom){
        if(!stored.startsWith("Music/"))return false;
        const auto data=QFileInfo(root).canonicalFilePath();
        const auto music=QFileInfo(QDir(root).filePath("Music")).canonicalFilePath();
        return !data.isEmpty()&&sameMusicPath(music,QDir(data).filePath("Music"))
            &&(!info.exists()||sameMusicPath(info.canonicalFilePath(),QDir(data).filePath(stored)));
    }
    for(const auto &directory:customDirectories)
        if(sameMusicPath(info.absolutePath(),directory))
            return !info.exists()||sameMusicPath(info.canonicalFilePath(),stored);
    return false;
}

}
