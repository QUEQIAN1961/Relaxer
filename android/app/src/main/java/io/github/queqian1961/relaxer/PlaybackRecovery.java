package io.github.queqian1961.relaxer;

import java.util.HashSet;
import java.util.Set;

/** Main-thread retry budget for a selection or automatic transition. */
final class PlaybackRecovery {
    private static final int MAX_SKIPPED = 3;
    private final Set<Long> failed = new HashSet<>();
    private boolean automatic;
    private boolean refreshed;

    void begin(boolean automaticTransition) {
        automatic = automaticTransition;
        refreshed = false;
        failed.clear();
    }

    boolean allowRefresh() {
        if (refreshed) return false;
        refreshed = true;
        return true;
    }

    long nextAfterFailure(PlayQueue queue, long id) {
        if (!automatic || queue.mode() == PlayQueue.SINGLE_LOOP) return 0;
        failed.add(id);
        if (failed.size() > MAX_SKIPPED || failed.size() >= queue.items().size()) return 0;
        // Shuffle may repeat across a round boundary; never retry a failed item in this transition.
        for (int i = 0, limit = queue.items().size() + MAX_SKIPPED; i < limit; i++) {
            long next = queue.next(true);
            if (next == 0) return 0;
            if (!failed.contains(next)) {
                refreshed = false;
                return next;
            }
        }
        return 0;
    }
}
