#pragma once
#include <QQuickImageProvider>
#include <QQuickPaintedItem>
#include <QCache>
#include <QMutex>
#include <QMutexLocker>
namespace relaxer {
class UiImages final : public QQuickImageProvider {
public:
    UiImages():QQuickImageProvider(Image){}
    QImage requestImage(const QString &id,QSize *size,const QSize &requested) override;
    QImage decodedArtwork(const QUrl &url,const QSize &requested);
    void clearCache() { QMutexLocker lock(&m_mutex); m_cache.clear(); }
    void setBackgrounded(bool backgrounded) { QMutexLocker lock(&m_mutex); m_cache.setMaxCost(backgrounded?0:32768); }
private:
    QCache<QString,QImage> m_cache{32768}; QMutex m_mutex;
};

// A synchronous, memory-only display path for already decoded static covers.
class CachedArtworkItem : public QQuickPaintedItem {
    Q_OBJECT
    Q_PROPERTY(qreal radius MEMBER m_radius NOTIFY geometryStyleChanged)
    Q_PROPERTY(bool crop MEMBER m_crop NOTIFY geometryStyleChanged)
public:
    explicit CachedArtworkItem(QQuickItem *parent=nullptr);
    Q_INVOKABLE bool reuse(const QUrl &url,const QSize &size,QObject *onlineCache);
    Q_INVOKABLE void release();
    void paint(QPainter *painter) override;
signals:
    void geometryStyleChanged();
private:
    QImage m_image;
    qreal m_radius=0;
    bool m_crop=false;
};
}
