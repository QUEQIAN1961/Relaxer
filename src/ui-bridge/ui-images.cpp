#include "continuous-corner.h"
#include "ui-images.h"
#include "settings-symbol.h"
#include "online-artwork-cache.h"
#include <QQmlEngine>
#include "artwork-recovery.h"
#include "appearance-image.h"
#include <QPainter>
#include <QPainterPath>
#include <QCryptographicHash>
#include <QImageReader>
#include <QUrlQuery>
#include <QMutexLocker>
#include <QFileInfo>
#include <QFile>
#include <QSvgRenderer>
namespace relaxer {
static QImage iconImage(const QString &name, const QColor &c) {
    QImage pm(64, 64, QImage::Format_ARGB32_Premultiplied);
    pm.fill(Qt::transparent);
    QPainter p(&pm);
    p.setRenderHint(QPainter::Antialiasing);
    if (name.startsWith("mark-")) {
        QFile file(":/qml/marks/" + name.mid(5) + ".svg");
        if (file.open(QIODevice::ReadOnly)) {
            auto svg = file.readAll();
            svg.replace("currentColor", c.name().toUtf8());
            QSvgRenderer renderer(svg);
            p.setOpacity(c.alphaF());
            renderer.render(&p, QRectF(0, 0, 64, 64));
        }
        return pm;
    }
    p.scale(2, 2);
    p.setPen(QPen(c, 1.8, Qt::SolidLine, Qt::RoundCap, Qt::RoundJoin));
    p.setBrush(Qt::NoBrush);
    if (name == "play") {
        p.setPen(Qt::NoPen);
        p.setBrush(c);
        p.drawPolygon(QPolygonF{{11, 7}, {11, 25}, {25, 16}});
    } else if (name == "pause") {
        p.setPen(Qt::NoPen);
        p.setBrush(c);
        p.drawRoundedRect(QRectF(9, 7, 5, 18), 1, 1);
        p.drawRoundedRect(QRectF(19, 7, 5, 18), 1, 1);
    } else if (name == "next" || name == "previous") {
        if (name == "previous") {
            p.translate(32, 0);
            p.scale(-1, 1);
        }
        p.setPen(Qt::NoPen);
        p.setBrush(c);
        p.drawPolygon(QPolygonF{{8, 8}, {8, 24}, {21, 16}});
        p.drawRoundedRect(QRectF(22, 8, 3, 16), 1, 1);
    } else if (name == "music") {
        p.drawLine(13, 23, 13, 8);
        p.drawLine(13, 8, 25, 5);
        p.drawLine(25, 5, 25, 20);
        p.setBrush(c);
        p.drawEllipse(QRectF(6, 21, 7, 5));
        p.drawEllipse(QRectF(18, 18, 7, 5));
    } else if (name == "video") {
        p.drawRoundedRect(QRectF(4,7,24,19),3,3);p.drawLine(10,3,14,7);p.drawLine(22,3,18,7);p.drawLine(11,13,11,19);p.drawLine(21,13,21,19);
    } else if (name == "playlist") {
        for (int y : {9, 16, 23})
            p.drawLine(6, y, 19, y);
        p.drawLine(25, 18, 25, 26);
        p.drawLine(21, 22, 29, 22);
    } else if (name == "heart" || name == "liked") {
        QPainterPath path;
        path.moveTo(16, 27);
        path.cubicTo(4, 19, 2, 12, 7, 7);
        path.cubicTo(11, 3, 15, 6, 16, 9);
        path.cubicTo(18, 4, 23, 4, 26, 8);
        path.cubicTo(31, 14, 24, 21, 16, 27);
        if (name == "liked")
            p.setBrush(c);
        p.drawPath(path);
    } else if (name == "person") {
        p.drawEllipse(QRectF(11, 5, 10, 10));
        p.drawArc(QRectF(5, 17, 22, 18), 0, 180 * 16);
    } else if (name == "settings") {
        paintSettingsSymbol(p, QRectF(0, 0, 32, 32), c);
    } else if (name=="sort-default"||name=="sort-ascending"||name=="sort-descending") {
        p.setPen(QPen(c,1.6,Qt::SolidLine,Qt::RoundCap,Qt::RoundJoin));
        p.setBrush(name=="sort-ascending"?QBrush(c):Qt::NoBrush);p.drawPolygon(QPolygonF{{16,3},{7,13},{25,13}});
        p.setBrush(name=="sort-descending"?QBrush(c):Qt::NoBrush);p.drawPolygon(QPolygonF{{7,19},{25,19},{16,29}});
    } else if (name == "refresh") {
        p.setPen(QPen(c, 2.4, Qt::SolidLine, Qt::RoundCap, Qt::RoundJoin));
        p.drawArc(QRectF(6,6,20,20),45*16,300*16);
        p.drawPolyline(QPolygonF{{18,7},{24,7},{24,13}});
    } else if (name == "search") {
        p.setPen(QPen(c, 2.4, Qt::SolidLine, Qt::RoundCap, Qt::RoundJoin));
        p.drawEllipse(QRectF(6, 6, 15, 15));
        p.drawLine(QPointF(19,19),QPointF(26.5,26.5));
    } else if (name == "close") {
        p.drawLine(9,9,23,23);p.drawLine(23,9,9,23);
    } else if (name == "pin") {
        QPainterPath pin;
        pin.moveTo(11,6);pin.lineTo(21,6);
        pin.moveTo(13,6);pin.lineTo(13,15);pin.lineTo(9,20);
        pin.lineTo(23,20);pin.lineTo(19,15);pin.lineTo(19,6);
        p.drawPath(pin);
        p.drawLine(16,20,16,28);
    } else if (name == "check") {
        p.drawPolyline(QPolygonF{{8,16},{14,22},{25,10}});
    } else if (name == "more") {
        p.setPen(Qt::NoPen);p.setBrush(c);
        for(int index=0;index<3;++index)p.drawEllipse(QPointF(8+index*8,16),1.6,1.6);
    } else if (name == "plus") {
        p.drawLine(16, 7, 16, 25);
        p.drawLine(7, 16, 25, 16);
    } else if (name == "repeat" || name == "single") {
        p.drawLine(7, 10, 25, 10);
        p.drawLine(25, 10, 21, 6);
        p.drawLine(25, 10, 21, 14);
        p.drawLine(25, 22, 7, 22);
        p.drawLine(7, 22, 11, 18);
        p.drawLine(7, 22, 11, 26);
        p.drawLine(6, 10, 6, 17);
        p.drawLine(26, 15, 26, 22);
        if (name == "single") {
            p.setFont(QFont("Segoe UI", 9, QFont::Bold));
            p.drawText(QRectF(10, 10, 12, 12), Qt::AlignCenter, "1");
        }
    } else if (name == "shuffle") {
        p.drawLine(6, 8, 10, 8);
        p.drawLine(10, 8, 22, 24);
        p.drawLine(22, 24, 28, 24);
        p.drawLine(24, 20, 28, 24);
        p.drawLine(24, 28, 28, 24);
        p.drawLine(6, 24, 10, 24);
        p.drawLine(10, 24, 22, 8);
        p.drawLine(22, 8, 28, 8);
        p.drawLine(24, 4, 28, 8);
        p.drawLine(24, 12, 28, 8);
    } else if (name == "volume" || name == "volumeMuted" || name == "volumeZero" || name == "volumeLow" ||
               name == "volumeMedium" || name == "volumeHigh") {
        p.drawPolygon(QPolygonF{{4, 12}, {9, 12}, {14, 7}, {14, 25}, {9, 20}, {4, 20}});
        if(name=="volumeMuted"){
            p.drawLine(19,12,26,20);p.drawLine(19,20,26,12);
        }else if(name!="volumeZero"){
            const int waves=name=="volumeLow"?1:name=="volumeMedium"?2:3;
            for(int i=0;i<waves;++i){
                const qreal x=18+4*i,reach=3+2*i,half=3+3*i;
                QPainterPath wave;wave.moveTo(x,16-half);wave.quadTo(x+reach,16,x,16+half);p.drawPath(wave);
            }
        }
    } else if (name == "expand") {
        p.drawLine(7, 13, 7, 7);
        p.drawLine(7, 7, 13, 7);
        p.drawLine(19, 7, 25, 7);
        p.drawLine(25, 7, 25, 13);
        p.drawLine(25, 19, 25, 25);
        p.drawLine(25, 25, 19, 25);
        p.drawLine(13, 25, 7, 25);
        p.drawLine(7, 25, 7, 19);
    } else if (name == "contract") {
        p.drawLine(7,13,13,13);p.drawLine(13,13,13,7);
        p.drawLine(19,7,19,13);p.drawLine(19,13,25,13);
        p.drawLine(25,19,19,19);p.drawLine(19,19,19,25);
        p.drawLine(13,25,13,19);p.drawLine(13,19,7,19);
    } else if (name == "collapse") {
        p.drawLine(7, 11, 16, 20);
        p.drawLine(16, 20, 25, 11);
    } else if (name == "parts") {
        // Lucide arrow-up-down, as shown in the Morphicons playground (ISC).
        p.save();p.scale(4.0/3,4.0/3);p.setPen(QPen(c,2,Qt::SolidLine,Qt::RoundCap,Qt::RoundJoin));
        p.drawPolyline(QPolygonF{{21,16},{17,20},{13,16}});p.drawLine(17,20,17,4);
        p.drawPolyline(QPolygonF{{3,8},{7,4},{11,8}});p.drawLine(7,4,7,20);p.restore();
    } else if (name == "log-out") {
        // Lucide log-out as used by Morphicons; original 24-unit geometry.
        p.save();p.scale(4.0/3,4.0/3);
        p.setPen(QPen(c,2,Qt::SolidLine,Qt::RoundCap,Qt::RoundJoin));
        p.drawPolyline(QPolygonF{{16,17},{21,12},{16,7}});p.drawLine(21,12,9,12);
        QPainterPath door;door.moveTo(9,21);door.lineTo(5,21);
        door.cubicTo(3.8954,21,3,20.1046,3,19);door.lineTo(3,5);
        door.cubicTo(3,3.8954,3.8954,3,5,3);door.lineTo(9,3);p.drawPath(door);p.restore();
    } else if (name == "arrow-left") {
        // Lucide arrow-left, also used by the Morphicons demo.
        p.setPen(QPen(c,2.4,Qt::SolidLine,Qt::RoundCap,Qt::RoundJoin));
        p.drawPolyline(QPolygonF{{16,25},{7,16},{16,7}});p.drawLine(7,16,25,16);
    } else if (name == "back") {
        p.drawLine(20, 7, 11, 16);
        p.drawLine(11, 16, 20, 25);
    } else if (name == "folder") {
        p.drawPath([] {
            QPainterPath f;
            f.moveTo(5, 9);
            f.lineTo(13, 9);
            f.lineTo(16, 12);
            f.lineTo(27, 12);
            f.lineTo(27, 26);
            f.lineTo(5, 26);
            f.closeSubpath();
            return f;
        }());
    } else if (name == "up" || name == "down") {
        if (name == "down") {
            p.translate(0, 32);
            p.scale(1, -1);
        }
        p.drawLine(16, 25, 16, 7);
        p.drawLine(9, 14, 16, 7);
        p.drawLine(16, 7, 23, 14);
    } else if (name == "cloud") {
        QPainterPath cloud;cloud.moveTo(9,24);cloud.cubicTo(1,24,1,13,8,13);cloud.cubicTo(9,3,24,3,25,14);cloud.cubicTo(33,15,31,24,25,24);cloud.closeSubpath();p.drawPath(cloud);
    } else if (name == "history") {
        // Lucide clock from Morphicons; original 24-unit geometry (ISC).
        p.save();p.scale(4.0/3,4.0/3);p.setPen(QPen(c,2,Qt::SolidLine,Qt::RoundCap,Qt::RoundJoin));
        p.drawEllipse(QPointF(12,12),10,10);p.drawPolyline(QPolygonF{{12,6},{12,12},{16,14}});p.restore();
    } else if (name == "clock") {
        p.drawEllipse(QRectF(5, 5, 22, 22));
        p.drawLine(16, 10, 16, 16);
        p.drawLine(16, 16, 21, 19);
    } else {
        p.setFont(QFont("Segoe UI", 18, QFont::Bold));
        p.drawText(QRectF(0, 0, 32, 32), Qt::AlignCenter, "…");
    }
    return pm;
}

namespace {
int artworkDecodeSize(const QUrlQuery &query,const QSize &requested) {
    const int preferred=query.queryItemValue("resolution").toInt();
    const int explicitSize=qMax(query.queryItemValue("w").toInt(),query.queryItemValue("h").toInt());
    return qBound(64,explicitSize>0?explicitSize:requested.isValid()?qMax(requested.width(),requested.height()):(preferred>0?preferred:640),960);
}
QString artworkCacheKey(const QUrl &url,int size) {
    const QUrlQuery query(url);
    const auto path=QUrl(query.queryItemValue("file",QUrl::FullyDecoded)).toLocalFile();
    return url.toString(QUrl::FullyEncoded)+'\n'+QString::number(size)+'\n'+artworkVersionKey(artworkFileVersion(path));
}
}

QImage UiImages::decodedArtwork(const QUrl &url,const QSize &requested) {
    if(url.scheme()!="image"||url.host()!="relaxer"||url.path()!="/artwork")return {};
    const auto key=artworkCacheKey(url,artworkDecodeSize(QUrlQuery(url),requested));
    QMutexLocker lock(&m_mutex);
    if(const auto *image=m_cache.object(key))return *image;
    return {};
}

CachedArtworkItem::CachedArtworkItem(QQuickItem *parent):QQuickPaintedItem(parent){
    connect(this,&CachedArtworkItem::geometryStyleChanged,this,[this]{update();});
}
bool CachedArtworkItem::reuse(const QUrl &url,const QSize &size,QObject *onlineCache){
    m_image={};
    if(url.host()=="online-cover") {
        if(auto *cache=qobject_cast<OnlineArtworkCache *>(onlineCache))m_image=cache->decodedCover(url,size);
    } else if(auto *engine=qmlEngine(this)) {
        if(auto *images=dynamic_cast<UiImages *>(engine->imageProvider("relaxer")))m_image=images->decodedArtwork(url,size);
    }
    update();
    return !m_image.isNull();
}
void CachedArtworkItem::release(){
    if(m_image.isNull())return;
    m_image={};
    update();
}
void CachedArtworkItem::paint(QPainter *painter){
    if(m_image.isNull()||width()<=0||height()<=0)return;
    const auto bounds=boundingRect();
    painter->setRenderHint(QPainter::Antialiasing);
    painter->setRenderHint(QPainter::SmoothPixmapTransform);
    if(m_radius>0)painter->setClipPath(continuousCornerPath(bounds,m_radius));
    QRectF source(m_image.rect());
    if(m_crop){
        const auto scale=qMax(bounds.width()/source.width(),bounds.height()/source.height());
        const QSizeF size=bounds.size()/scale;
        source=QRectF((source.width()-size.width())/2,(source.height()-size.height())/2,size.width(),size.height());
    }
    painter->drawImage(bounds,m_image,source);
}

QImage UiImages::requestImage(const QString &id,QSize *resultSize,const QSize &requested) {
    const QUrl url("image://relaxer/"+id);const QUrlQuery query(url);
    if(url.path().startsWith("/icon/")) {
        auto image=iconImage(url.path().mid(6),QColor(query.queryItemValue("color",QUrl::FullyDecoded)));
        if(resultSize)*resultSize=image.size();return image;
    }
    const bool blur=url.path()=="/blur";
    const int preferred=query.queryItemValue("resolution").toInt();
    const int size=artworkDecodeSize(query,requested);
    const int backgroundSize=requested.isValid()?qBound(64,qMax(requested.width(),requested.height()),1600):preferred>0?qBound(64,preferred,1600):1600;
    const auto cacheKey=artworkCacheKey(url,url.path()=="/background"?backgroundSize:size);
    {QMutexLocker lock(&m_mutex);if(auto *cached=m_cache.object(cacheKey)){if(resultSize)*resultSize=cached->size();return *cached;}}
    const auto seed=query.queryItemValue("seed",QUrl::FullyDecoded);const auto file=QUrl(query.queryItemValue("file",QUrl::FullyDecoded));QImage out;
    if(url.path()=="/background"){
        auto background=file.isLocalFile()?backgroundImage(file.toLocalFile(),backgroundSize):QImage();
        if(!background.isNull())background=gaussianBlur(background,qBound(0.,query.queryItemValue("blur").toDouble(),50.));
        if(resultSize)*resultSize=background.size();
        if(!background.isNull()){QMutexLocker lock(&m_mutex);m_cache.insert(cacheKey,new QImage(background),qMax(1,int(background.sizeInBytes()/1024)));}
        return background;
    }

    if(file.isLocalFile()) {
        const auto aspect=qBound(1.,query.queryItemValue("aspect").toDouble(),4.);
        const int height=qMax(1,qRound(size/aspect));
        const QSize target(size,height);
        out=readArtworkImage(file.toLocalFile(),target,Qt::KeepAspectRatioByExpanding);
        if(!out.isNull()&&out.size()!=target){
            out=out.scaled(target,Qt::KeepAspectRatioByExpanding,Qt::SmoothTransformation);
            if(out.size()!=target)
                out=out.copy((out.width()-size)/2,(out.height()-height)/2,size,height);
        }
    }
    if (out.isNull()) {
        auto h = QCryptographicHash::hash(seed.toUtf8(), QCryptographicHash::Sha256);
        int hue = (uchar(h[0]) * 360) / 256;
        out = QImage(size, size, QImage::Format_ARGB32_Premultiplied);
        QPainter p(&out);
        p.setRenderHint(QPainter::Antialiasing);
        QLinearGradient g(0, 0, size, size);
        g.setColorAt(0, QColor::fromHsl(hue, 90, 170));
        g.setColorAt(1, QColor::fromHsl((hue + 38) % 360, 105, 85));
        p.fillRect(out.rect(), g);
        p.setPen(Qt::NoPen);
        p.setBrush(QColor(255, 255, 255, 22));
        p.drawEllipse(QRectF(size * .15, -size * .25, size * 1.3, size * 1.3));
        p.setBrush(QColor(255, 255, 255, 25));
        p.drawEllipse(QRectF(-size * .3, size * .3, size, size));
        p.setPen(QPen(QColor(255, 255, 255, 180), size * .025, Qt::SolidLine, Qt::RoundCap));
        p.drawLine(QPointF(size * .46, size * .62), QPointF(size * .46, size * .30));
        p.drawLine(QPointF(size * .46, size * .30), QPointF(size * .68, size * .25));
        p.drawLine(QPointF(size * .68, size * .25), QPointF(size * .68, size * .55));
        p.setBrush(QColor(255, 255, 255, 180));
        p.setPen(Qt::NoPen);
        p.drawEllipse(QRectF(size * .32, size * .59, size * .14, size * .10));
        p.drawEllipse(QRectF(size * .54, size * .52, size * .14, size * .10));
        p.setPen(QColor(255, 255, 255, 165));
        QFont f("Segoe UI");
        f.setPixelSize(qMax(10, size / 28));
        f.setLetterSpacing(QFont::AbsoluteSpacing, size / 100.);
        p.setFont(f);
        p.drawText(QRectF(size * .1, size * .86, size * .8, size * .06), Qt::AlignCenter, "RELAXER");
    }

    if(blur)out=gaussianBlur(out,query.hasQueryItem("blur") ? qBound(0.,query.queryItemValue("blur").toDouble(),50.) : 50.);
    else {
        const auto ratio=qBound(.0,query.queryItemValue("radiusRatio").isEmpty()?ArtworkCornerRatio:query.queryItemValue("radiusRatio").toDouble(),.5);
        if(ratio>0){
            QImage mask(out.size(),QImage::Format_ARGB32_Premultiplied);mask.fill(Qt::transparent);
            {QPainter painter(&mask);painter.setRenderHint(QPainter::Antialiasing);painter.fillPath(continuousCornerPath(QRectF(mask.rect()),qMin(out.width(),out.height())*ratio),Qt::white);}
            QPainter painter(&out);painter.setCompositionMode(QPainter::CompositionMode_DestinationIn);painter.drawImage(0,0,mask);
        }
    }
    if(resultSize)*resultSize=out.size();
    {QMutexLocker lock(&m_mutex);m_cache.insert(cacheKey,new QImage(out),qMax(1,int(out.sizeInBytes()/1024)));}
    return out;
}
}
