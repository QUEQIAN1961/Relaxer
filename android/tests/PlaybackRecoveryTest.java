package io.github.queqian1961.relaxer;

import java.util.Arrays;

public final class PlaybackRecoveryTest {
    public static void main(String[] args) {
        PlayQueue q = new PlayQueue();
        PlaybackRecovery r = new PlaybackRecovery();
        q.set(Arrays.asList(1L, 2L, 3L, 4L, 5L), 2L);
        r.begin(false);
        assert r.allowRefresh() && !r.allowRefresh();
        assert r.nextAfterFailure(q, 2L) == 0 && q.current() == 2L;
        r.begin(true);
        assert r.allowRefresh() && !r.allowRefresh();
        assert r.nextAfterFailure(q, 2L) == 3L && r.allowRefresh();
        assert r.nextAfterFailure(q, 3L) == 4L;
        assert r.nextAfterFailure(q, 4L) == 5L;
        assert r.nextAfterFailure(q, 5L) == 0 && q.current() == 5L;
        q.set(Arrays.asList(1L, 2L), 1L);
        q.setMode(PlayQueue.LIST_LOOP);
        r.begin(true);
        assert r.nextAfterFailure(q, 1L) == 2L;
        assert r.nextAfterFailure(q, 2L) == 0 && q.current() == 2L;
        q.setMode(PlayQueue.SEQUENTIAL);
        r.begin(true);
        assert r.nextAfterFailure(q, 2L) == 0;
        q.setMode(PlayQueue.SINGLE_LOOP);
        r.begin(true);
        assert r.nextAfterFailure(q, 2L) == 0 && q.current() == 2L;
        for (int i = 0; i < 100; i++) {
            q.set(Arrays.asList(1L, 2L, 3L), 1L);
            q.setMode(PlayQueue.SHUFFLE);
            r.begin(true);
            long next = r.nextAfterFailure(q, 1L);
            assert next == 2L || next == 3L;
            long last = r.nextAfterFailure(q, next);
            assert last != 0 && last != 1L && last != next;
            assert r.nextAfterFailure(q, last) == 0;
        }
        System.out.println("PlaybackRecovery: retry, auto skip, sequential end, repeat-one and 100 shuffle runs passed");
    }
}
