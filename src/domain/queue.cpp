#include "queue.h"
#include <QRandomGenerator>
#include <QSet>
#include <algorithm>
#include <utility>

namespace relaxer {
void Queue::rebuildPositions() {
    m_positions.clear();
    m_positions.reserve(items.size());
    for (int i = 0; i < items.size(); ++i)
        m_positions.insert(items.at(i), i);
}

void Queue::set(QVector<qint64> ids, qint64 id) {
    pendingEdited=false;
    items.clear();
    m_positions.clear();
    m_positions.reserve(ids.size());
    for (auto t : std::as_const(ids))
        if (t > 0 && !m_positions.contains(t)) {
            m_positions.insert(t, int(items.size()));
            items << t;
        }
    index = m_positions.value(id, -1);
    if (index < 0 && !items.isEmpty())
        index = 0;
    bag.clear();
    m_priority.clear();
    m_plannedBags.clear();m_generated.clear();
    history = {};
    historyIndex = -1;
    if (current()) {
        history << current();
        historyIndex = 0;
    }
    refill();
}
bool Queue::enqueue(const QVector<qint64> &ids, bool next) {
    const auto playing = current();
    QVector<qint64> selected;
    QSet<qint64> seen;
    for (auto id : ids) {
        if (id <= 0 || id == playing || seen.contains(id))
            continue;
        seen.insert(id);
        selected.append(id);
    }
    if (selected.isEmpty())
        return false;
    if (!playing) {
        set(std::move(selected));
        return true;
    }

    const auto moving = [&seen](qint64 id) { return seen.contains(id); };
    QVector<qint64> ordered;
    ordered.reserve(items.size() + selected.size());
    for (auto id : std::as_const(items)) {
        if (moving(id))
            continue;
        ordered.append(id);
        if (next && id == playing)
            ordered.append(selected);
    }
    if (!next)
        ordered.append(selected);
    items = std::move(ordered);
    rebuildPositions();
    index = m_positions.value(playing);
    bag.removeIf(moving);
    m_priority.removeIf(moving);
    if (next) {
        m_priority = selected + m_priority;
        if (historyIndex + 1 < history.size())
            history.resize(historyIndex + 1);
    } else {
        // Forward history is played before the bag after a Previous command.
        // A track explicitly moved to the tail must not play there as well.
        if (historyIndex + 1 < history.size()) {
            const auto first = history.begin() + historyIndex + 1;
            history.erase(std::remove_if(first, history.end(), moving), history.end());
        }
        // next() consumes the bag from its back.
        std::reverse(selected.begin(), selected.end());
        bag = selected + bag;
    }
    m_plannedBags.clear();
    m_generated.clear();
    return true;
}
bool Queue::editUpcoming(const QVector<qint64> &order) {
    const auto playing = current();
    if (!playing)
        return false;
    const auto pending = mode == Mode::Sequential ? upcoming() : items;
    QSet<qint64> eligible(pending.cbegin(), pending.cend()), seen;
    eligible.remove(playing);
    for (auto id : order) {
        if (!eligible.contains(id) || seen.contains(id))
            return false;
        seen.insert(id);
    }
    QVector<qint64> kept;
    kept.reserve(items.size());
    for (auto id : std::as_const(items)) {
        if (!eligible.contains(id))
            kept.append(id);
        if (id == playing)
            kept.append(order);
    }
    items = std::move(kept);
    rebuildPositions();
    index = m_positions.value(playing);
    m_priority = order;
    pendingEdited = true;
    m_plannedBags.clear();m_generated.clear();refill();
    QVector<qint64> keptHistory;int keptIndex=-1;
    for(int i=0;i<history.size();++i)if(m_positions.contains(history[i])){keptHistory.append(history[i]);if(i<=historyIndex)keptIndex=keptHistory.size()-1;}
    history=keptHistory;historyIndex=keptIndex;
    if(historyIndex+1<history.size())history.resize(historyIndex+1);
    if(historyIndex<0||history.value(historyIndex)!=playing){history.append(playing);historyIndex=history.size()-1;}
    return true;
}
void Queue::restoreUpcomingState(bool edited, const QVector<qint64> &priority) {
    pendingEdited = edited;
    m_priority.clear();
    QSet<qint64> seen;
    for (auto id : priority) {
        if (id == current() || !m_positions.contains(id) || seen.contains(id))
            continue;
        seen.insert(id);
        m_priority.append(id);
    }
    if (!seen.isEmpty())
        bag.removeIf([&seen](qint64 id) { return seen.contains(id); });
    m_plannedBags.clear();
    m_generated.clear();
}
void Queue::refill(bool full) {
    if(full&&!m_plannedBags.isEmpty()){bag=m_plannedBags.takeFirst();return;}
    bag = items;
    if (!full)
        bag.removeAll(current());
    if (!m_priority.isEmpty()) {
        const QSet<qint64> priority(m_priority.cbegin(), m_priority.cend());
        bag.removeIf([&priority](qint64 id) { return priority.contains(id); });
    }
    for (int i = bag.size() - 1; i > 0; --i)
        bag.swapItemsAt(i, int(QRandomGenerator::global()->bounded(i + 1)));
    if (full && bag.size() > 1 && bag.last() == current())
        bag.swapItemsAt(0, bag.size() - 1);
    if(full&&m_previewing)m_generated<<bag;
}
void Queue::setMode(Mode m) {
    mode = m;
    m_plannedBags.clear();m_generated.clear();
    refill();
    history = {};
    historyIndex = -1;
    if (current()) {
        history << current();
        historyIndex = 0;
    }
}
QVector<qint64> Queue::upcoming(int count){
    QVector<qint64> result;if(items.isEmpty())return result;
    if(pendingEdited){
        const int wanted=count<0?items.size()-1:qMin(count,int(items.size())-1);
        Queue copy=*this;copy.m_previewing=true;copy.m_generated.clear();QSet<qint64> seen;
        for(int i=0;i<items.size()*2&&result.size()<wanted;++i){const auto id=copy.next(true);if(!id)break;if(id!=current()&&!seen.contains(id)){seen.insert(id);result.append(id);}}
        m_plannedBags+=copy.m_generated;return result;
    }
    const int limit=count<0?int(items.size()):qMin(count,int(items.size()));
    Queue copy=*this;copy.m_previewing=true;copy.m_generated.clear();
    for(int i=0;i<limit;++i){const auto id=copy.next(true);if(!id)break;result<<id;}
    m_plannedBags+=copy.m_generated;return result;
}
qint64 Queue::next(bool manual) {
    if (items.isEmpty())
        return 0;
    if(mode==Mode::Shuffle&&historyIndex+1<history.size()){
        index = m_positions.value(history.at(++historyIndex), -1);
        return current();
    }
    if(!m_priority.isEmpty()){
        // The bag already excludes priority IDs at enqueue, refill and restore.
        const auto id = m_priority.takeFirst();
        index = m_positions.value(id, -1);
        if(historyIndex+1<history.size())history.resize(historyIndex+1);
        history.append(id);historyIndex=int(history.size())-1;return id;
    }
    if (mode == Mode::SingleLoop && !manual)
        return current();
    if (mode == Mode::Shuffle) {
        if (bag.isEmpty())
            refill(true);
        qint64 id = bag.isEmpty() ? current() : bag.takeLast();
        index = m_positions.value(id, -1);
        history << id;
        historyIndex = history.size() - 1;
        return id;
    }
    if (index + 1 < items.size()) {
        ++index;
        return current();
    }
    if (mode == Mode::Sequential)
        return 0;
    index = 0;
    return current();
}
qint64 Queue::previous() {
    if (items.isEmpty())
        return 0;
    if (mode == Mode::Shuffle && historyIndex > 0) {
        index = m_positions.value(history.at(--historyIndex), -1);
        return current();
    }
    if (mode == Mode::Sequential && index <= 0)
        return current();
    index = (index - 1 + items.size()) % items.size();
    return current();
}
} // namespace relaxer
