#pragma once

#include <QRegularExpression>
#include <QString>

namespace relaxer {

inline void splitKugouFileName(QString &title,QString &artist,bool combined){
    title=title.trimmed();
    artist=artist.trimmed();
    if(combined){
        static const QRegularExpression extension(R"(\.(?:mp3|flac|ape|wav|aac|m4a|ogg|opus|wma|kgm|kgg|vpr)$)",
                                                  QRegularExpression::CaseInsensitiveOption);
        title.remove(extension);
        title=title.trimmed();
    }
    const auto separator=title.indexOf(" - ");
    if(separator<=0)return;
    const auto prefix=title.left(separator).trimmed();
    const auto track=title.mid(separator+3).trimmed();
    if(track.isEmpty()||prefix.isEmpty())return;
    static const QRegularExpression separatorBetweenArtists(R"(\s*[/、，,]\s*)");
    const auto sameArtists=[&]{return prefix.split(separatorBetweenArtists,Qt::SkipEmptyParts).join(" / ")
        .compare(artist.split(separatorBetweenArtists,Qt::SkipEmptyParts).join(" / "),Qt::CaseInsensitive)==0;};
    if(artist.isEmpty()&&combined)artist=prefix;
    else if(artist.isEmpty()||!sameArtists())return;
    title=track;
}

}
