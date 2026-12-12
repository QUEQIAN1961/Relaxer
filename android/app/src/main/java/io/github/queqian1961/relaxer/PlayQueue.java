package io.github.queqian1961.relaxer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Android port of src/domain/queue.cpp. Zero denotes no track or sequential end. */
public final class PlayQueue {
    public static final int SEQUENTIAL = 0;
    public static final int LIST_LOOP = 1;
    public static final int SINGLE_LOOP = 2;
    public static final int SHUFFLE = 3;

    private int mode = LIST_LOOP;
    private int index = -1;
    private List<Long> tracks = Collections.emptyList();
    private final Map<Long, Integer> positions = new HashMap<>();
    private final ArrayDeque<Long> priority = new ArrayDeque<>();
    private final List<Long> history = new ArrayList<>();
    private int historyIndex = -1;
    // Unlike the desktop vector, these deques are read from the front.
    private ArrayDeque<Long> bag = new ArrayDeque<>();
    private ArrayDeque<Long> planned;

    public List<Long> items() { return tracks; }
    public long current() { return index < 0 ? 0 : tracks.get(index); }
    public int mode() { return mode; }
    List<Long> pendingPriority() { return new ArrayList<>(priority); }

    void restorePriority(List<Long> ids) {
        priority.clear();
        for (long id : unique(ids, current())) {
            if (positions.containsKey(id)) priority.addLast(id);
        }
        setMode(mode);
    }

    private static Set<Long> unique(List<Long> ids, long exclude) {
        Set<Long> result = new LinkedHashSet<>();
        for (Long id : ids)
            if (id != null && id > 0 && id != exclude) result.add(id);
        return result;
    }

    private void replace(List<Long> ordered, long playing) {
        tracks = Collections.unmodifiableList(ordered);
        positions.clear();
        for (int i = 0; i < tracks.size(); ++i) positions.put(tracks.get(i), i);
        Integer at = positions.get(playing);
        index = at != null ? at : (tracks.isEmpty() ? -1 : 0);
    }

    public void set(List<Long> ids, long current) {
        replace(new ArrayList<>(unique(ids, 0)), current);
        priority.clear();
        setMode(mode);
    }

    public void setMode(int value) {
        mode = value >= SEQUENTIAL && value <= SHUFFLE ? value : LIST_LOOP;
        history.clear();
        historyIndex = -1;
        bag.clear();
        planned = null;
        if (mode == SHUFFLE && !tracks.isEmpty()) {
            history.add(current());
            historyIndex = 0;
            Set<Long> excluded = new HashSet<>(priority);
            excluded.add(current());
            List<Long> remaining = new ArrayList<>(tracks);
            remaining.removeAll(excluded);
            Collections.shuffle(remaining);
            bag.addAll(remaining);
        }
    }

    public boolean enqueue(List<Long> ids, boolean next) {
        long playing = current();
        Set<Long> selected = unique(ids, playing);
        if (selected.isEmpty()) return false;
        if (playing == 0) {
            set(new ArrayList<>(selected), 0);
            return true;
        }
        List<Long> ordered = new ArrayList<>(tracks.size() + selected.size());
        for (long id : tracks) {
            if (!selected.contains(id)) ordered.add(id);
            if (next && id == playing) ordered.addAll(selected);
        }
        if (!next) ordered.addAll(selected);
        replace(ordered, playing);

        List<Long> pending = new ArrayList<>(priority);
        pending.removeAll(selected);
        priority.clear();
        if (next) priority.addAll(selected);
        priority.addAll(pending);
        if (mode == SHUFFLE) {
            List<Long> remaining = new ArrayList<>(bag);
            remaining.removeAll(selected);
            bag = new ArrayDeque<>(remaining);
            List<Long> forward = history.subList(historyIndex + 1, history.size());
            if (next) {
                forward.clear();
            } else {
                forward.removeAll(selected);
                bag.addAll(selected);
            }
            planned = null;
        }
        return true;
    }

    private ArrayDeque<Long> nextRound(long previous) {
        if (planned == null) {
            List<Long> round = new ArrayList<>(tracks);
            Collections.shuffle(round);
            if (round.size() > 1 && round.get(0) == previous)
                Collections.swap(round, 0, round.size() - 1);
            planned = new ArrayDeque<>(round);
        }
        return planned;
    }

    public long next(boolean manual) {
        if (tracks.isEmpty()) return 0;
        if (mode == SHUFFLE && historyIndex + 1 < history.size()) {
            index = positions.get(history.get(++historyIndex));
            return current();
        }
        if (!priority.isEmpty()) {
            index = positions.get(priority.removeFirst());
        } else if (mode == SHUFFLE) {
            if (bag.isEmpty()) {
                bag = nextRound(current());
                planned = null;
            }
            index = positions.get(bag.removeFirst());
        } else {
            if (!manual && mode == SINGLE_LOOP) return current();
            if (mode == SEQUENTIAL && index == tracks.size() - 1) return 0;
            index = (index + 1) % tracks.size();
        }
        if (mode == SHUFFLE) {
            history.add(current());
            ++historyIndex;
        }
        return current();
    }

    public long previous() {
        if (tracks.isEmpty()) return 0;
        if (mode == SHUFFLE && historyIndex > 0) {
            index = positions.get(history.get(--historyIndex));
        } else if (mode != SEQUENTIAL || index > 0) {
            index = index == 0 ? tracks.size() - 1 : index - 1;
        }
        return current();
    }

    /** Forecast manual next commands. A preview can cross at most one round boundary. */
    public List<Long> upcoming(int count) {
        int limit = count < 0 ? tracks.size() : Math.min(count, tracks.size());
        List<Long> result = new ArrayList<>(limit);
        if (limit == 0) return result;
        if (mode == SHUFFLE) {
            for (int i = historyIndex + 1; i < history.size(); ++i) {
                result.add(history.get(i));
                if (result.size() == limit) return result;
            }
        }
        for (long id : priority) {
            result.add(id);
            if (result.size() == limit) return result;
        }
        if (mode == SHUFFLE) {
            for (long id : bag) {
                result.add(id);
                if (result.size() == limit) return result;
            }
            long last = result.isEmpty() ? current() : result.get(result.size() - 1);
            for (long id : nextRound(last)) {
                result.add(id);
                if (result.size() == limit) break;
            }
        } else {
            int at = result.isEmpty() ? index : positions.get(result.get(result.size() - 1));
            while (result.size() < limit) {
                if (mode == SEQUENTIAL && at == tracks.size() - 1) break;
                at = (at + 1) % tracks.size();
                result.add(tracks.get(at));
            }
        }
        return result;
    }
}
