#pragma once
#include <QHash>
#include <QVector>
#include <QtGlobal>

namespace relaxer {
enum class Mode { Sequential, ListLoop, SingleLoop, Shuffle };
// A shuffle bag visits every available track once before opening a new round.
class Queue {
  public:
    QVector<qint64> items;
    int index = -1;
    Mode mode = Mode::ListLoop;
    void set(QVector<qint64> ids, qint64 current = 0);
    bool enqueue(const QVector<qint64> &ids,bool next);
    qint64 current() const { return index >= 0 && index < items.size() ? items[index] : 0; }
    qint64 next(bool manual = false);
    qint64 previous();
    void setMode(Mode m);
    QVector<qint64> upcoming(int count=-1);
    // Edits pending entries only. The playing item and playback mode survive.
    bool editUpcoming(const QVector<qint64> &order);
    bool pendingEdited = false;
    QVector<qint64> pendingPriority() const { return m_priority; }
    void restoreUpcomingState(bool edited, const QVector<qint64> &priority);

  private:
    // Shared by queue snapshots. Rebuild only when the item order changes.
    QHash<qint64, int> m_positions;
    void rebuildPositions();
    QVector<qint64> bag, history;
    QVector<qint64> m_priority;
    int historyIndex = -1;
    QVector<QVector<qint64>> m_plannedBags,m_generated;
    bool m_previewing=false;
    void refill(bool full = false);
};
} // namespace relaxer
