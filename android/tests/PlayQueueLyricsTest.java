package io.github.queqian1961.relaxer;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Host regression checks ported from queue-tests.cpp and lyrics-document-baseline-tests.cpp. */
public final class PlayQueueLyricsTest {
    private static int checks;

    private static void expect(Object actual, Object expected) {
        if (!Objects.equals(actual, expected))
            throw new AssertionError("expected " + expected + ", got " + actual);
        ++checks;
    }

    private static List<Long> ids(Long... values) { return Arrays.asList(values); }

    private static void readOnly(List<?> list) {
        try {
            list.clear();
            throw new AssertionError("Expected a read-only list");
        } catch (UnsupportedOperationException expected) {
            ++checks;
        }
    }

    private static void playModes() {
        PlayQueue q = new PlayQueue();
        expect(q.mode(), 1);
        for (int mode = 0; mode < 4; ++mode) {
            q.setMode(mode);
            q.set(ids(0L, -2L), 0);
            expect(q.current(), 0L);
            expect(q.next(false), 0L);
            expect(q.previous(), 0L);
            expect(q.upcoming(-1), Collections.emptyList());
            q.set(ids(42L), 42);
            expect(q.mode(), mode);
            expect(q.next(false), mode == 0 ? 0L : 42L);
            expect(q.current(), 42L);
        }
        q.setMode(PlayQueue.SEQUENTIAL);
        q.set(ids(0L, 7L, -8L, 2L, 7L, Long.MAX_VALUE), 99);
        expect(q.items(), ids(7L, 2L, Long.MAX_VALUE));
        readOnly(q.items());
        expect(q.previous(), 7L);
        expect(q.upcoming(-1), ids(2L, Long.MAX_VALUE));
        expect(q.next(false), 2L);
        expect(q.next(true), Long.MAX_VALUE);
        expect(q.next(true), 0L);
        expect(q.current(), Long.MAX_VALUE);
        q.setMode(PlayQueue.LIST_LOOP);
        expect(q.upcoming(99), ids(7L, 2L, Long.MAX_VALUE));
        expect(q.next(false), 7L);
        expect(q.previous(), Long.MAX_VALUE);
        q.setMode(PlayQueue.SINGLE_LOOP);
        expect(q.next(false), Long.MAX_VALUE);
        expect(q.next(true), 7L);
        expect(q.next(false), 7L);
    }

    private static void batches() {
        PlayQueue q = new PlayQueue();
        for (int mode = 0; mode < 4; ++mode) {
            q.set(ids(1L, 2L, 3L, 4L), 1);
            q.setMode(mode);
            q.upcoming(-1);
            expect(q.enqueue(ids(4L, 6L, 7L, 6L, 1L), true), true);
            expect(q.items(), ids(1L, 4L, 6L, 7L, 2L, 3L));
            expect(q.upcoming(3), ids(4L, 6L, 7L));
            expect(q.current(), 1L);
            for (long id : ids(4L, 6L, 7L)) expect(q.next(false), id);
            expect(q.enqueue(ids(2L, 9L, 2L), false), true);
            expect(q.upcoming(3), ids(3L, 2L, 9L));
            expect(q.enqueue(ids(-5L, 0L, 7L), true), false);
        }
        q.setMode(PlayQueue.SHUFFLE);
        q.set(ids(1L, 2L), 1);
        q.enqueue(ids(3L, 4L, 5L), false);
        expect(q.upcoming(4), ids(2L, 3L, 4L, 5L));
        expect(q.next(false), 2L);
        expect(q.next(false), 3L);
        expect(q.previous(), 2L);
        expect(q.enqueue(ids(3L, 6L), false), true);
        expect(q.upcoming(4), ids(4L, 5L, 3L, 6L));
        q.enqueue(ids(6L, 5L), true);
        PlayQueue restored = new PlayQueue();
        restored.setMode(q.mode());
        restored.set(q.items(), q.current());
        restored.restorePriority(q.pendingPriority());
        expect(restored.next(false), 6L);
        expect(restored.next(false), 5L);
        expect(new HashSet<>(restored.upcoming(3)), new HashSet<>(ids(1L, 3L, 4L)));
        restored.restorePriority(ids(5L, 999L, 4L, 4L, -1L));
        expect(restored.pendingPriority(), ids(4L));
    }

    private static void queueEditing() {
        PlayQueue q = new PlayQueue();
        for (int mode = 0; mode < 4; ++mode) {
            q.setMode(mode);
            q.set(ids(1L,2L,3L,4L,5L),2);
            q.enqueue(ids(4L,5L),true);
            expect(q.pendingIds().contains(2L),false);
            expect(q.removeUpcoming(ids(4L,4L,2L,3L,99L)),2);
            expect(q.current(),2L);
            expect(q.items(),ids(1L,2L,5L));
            expect(q.pendingPriority(),ids(5L));
            expect(q.jumpTo(3),false);
            expect(q.jumpTo(2),false);
            expect(q.jumpTo(5),true);
            expect(q.current(),5L);
            expect(q.removeUpcoming(q.pendingIds()),mode==0?0:2);
            expect(q.pendingIds().isEmpty(),true);
            expect(q.next(true),mode==0?0L:5L);
            expect(q.current(),5L);
        }
        q.setMode(PlayQueue.SHUFFLE);
        q.set(ids(1L,2L,3L,4L,5L,6L),1);
        List<Long> order=q.upcoming(5);
        for(long id:order)expect(q.next(true),id);
        expect(q.previous(),order.get(3));
        expect(q.previous(),order.get(2));
        expect(q.removeUpcoming(ids(order.get(1),order.get(3))),2);
        expect(q.previous(),order.get(0));
        expect(q.next(true),order.get(2));
        expect(q.next(true),order.get(4));
        expect(q.pendingIds().size(),3);
        for(int i=0;i<25;i++){
            List<Long> pending=new ArrayList<>(q.pendingIds());
            expect(pending.size(),3);
            expect(q.jumpTo(pending.get(2)),true);
            expect(q.current(),pending.get(2));
        }
        expect(q.removeUpcoming(q.pendingIds()),3);
        long last=q.current();
        expect(q.previous(),last);
        expect(q.items().size(),1);
        q.set(ids(1L,2L,3L),1);
        expect(q.previous(),3L);
        expect(q.removeUpcoming(ids(1L)),1);
        expect(q.current(),3L);
        expect(q.jumpTo(2L),true);
        expect(q.previous(),3L);
    }

    private static void shuffle() {
        for (int size : new int[] {2, 3, 12, 31}) {
            PlayQueue q = new PlayQueue();
            List<Long> all = new ArrayList<>();
            for (long id = 1; id <= size; ++id) all.add(id);
            q.set(all, 1);
            q.setMode(PlayQueue.SHUFFLE);
            List<Long> initial = q.upcoming(size - 1);
            expect(initial.contains(1L), false);
            for (long id : initial) expect(q.next(false), id);
            for (int round = 0; round < 48; ++round) {
                long before = q.current();
                List<Long> preview = q.upcoming(-1);
                expect(new HashSet<>(preview), new HashSet<>(all));
                expect(preview.get(0) == before, false);
                expect(q.upcoming(1), preview.subList(0, 1));
                expect(q.upcoming(-1), preview);
                expect(q.current(), before);
                for (long id : preview) expect(q.next(true), id);
                List<Long> future = q.upcoming(-1);
                for (int i = size - 2; i >= 0; --i) expect(q.previous(), preview.get(i));
                for (int i = 1; i < size; ++i) expect(q.next(false), preview.get(i));
                expect(q.upcoming(-1), future);
            }
        }
    }

    private static Lyrics parse(String source) {
        return Lyrics.parse(source.getBytes(StandardCharsets.UTF_8));
    }

    private static void lyrics() {
        Lyrics original=parse("[00:00.50]first\n[00:01.00]second\n[00:02.00]third");
        Lyrics merged=original.translated(parse("[00:00.48]第一句\n[00:01.1]第二句\n[00:02.00]third\n[00:09]other"));
        expect(merged.bilingual,true);
        expect(merged.times,original.times);
        expect(merged.lines,Arrays.asList("first\n第一句","second\n第二句","third"));
        expect(original.translated(parse("")),original);
        expect(original.translated(parse("[00:01]//")),original);
        Lyrics lrc = parse("[ar:artist]\r\n[offset:120]\r\n[00:01.00][00:01.00][00:03.250]same\r\n"
                + "[00:02.00]next\r\n\r\n");
        expect(lrc.timed, true);
        expect(lrc.times, ids(1120L, 1120L, 2120L, 3370L));
        expect(lrc.lines, Arrays.asList("same", "same", "next", "same"));
        expect(lrc.indexAt(1119), -1);
        expect(lrc.indexAt(1120), 1);
        expect(lrc.indexAt(3369), 2);
        expect(lrc.indexAt(Long.MAX_VALUE), 3);
        readOnly(lrc.times);
        readOnly(lrc.lines);
        Lyrics bilingual = parse("\ufeff[re:relaxer-bilingual]\nplain line\n[00:01.00]原文\n"
                + "[00:01.00]translation\n[00:02.00]こんにちは\n[00:03.00]English\n");
        expect(bilingual.bilingual, true);
        expect(bilingual.lines, Arrays.asList("原文", "translation", "こんにちは", "English"));
        expect(bilingual.indexAt(1000), 1);
        Lyrics plain = parse("\n  first line  \r\n\r\n 第二行 \n");
        expect(plain.timed, false);
        expect(plain.lines, Arrays.asList("first line", "第二行"));
        expect(plain.times, ids(-1L, -1L));
        expect(plain.indexAt(1), -1);
        expect(parse("[999999:99.999]late").times, ids(60000039999L));
        expect(parse("[offset:-500]\n[00:00.1][00:01:25]文").times, ids(0L, 750L));
        expect(parse("[ar:artist]\n[ab:cd]literal").lines, Arrays.asList("[ab:cd]literal"));
        expect(parse("[999999999999999999999:01][00:02]ok").times, ids(2000L));
        expect(Lyrics.parse(null).lines, Collections.emptyList());
        expect(Lyrics.parse("\ufeff[00:02]日本語".getBytes(StandardCharsets.UTF_16LE)).lines,
                Arrays.asList("日本語"));
        expect(Lyrics.parse("\ufeff[00:03]廣東話".getBytes(StandardCharsets.UTF_16BE)).times, ids(3000L));
        expect(Lyrics.parse("[00:04]中文歌词".getBytes(Charset.forName("GBK"))).lines,
                Arrays.asList("中文歌词"));
        Lyrics instrumental = parse("[00:00]此歌曲为没有填词的纯音乐，请您欣赏。");
        expect(instrumental.instrumental, true);
        expect(instrumental.timed, false);
        expect(instrumental.lines, Arrays.asList("纯音乐，请欣赏"));
    }

    private static void neighbors(){
        for(int mode=0;mode<4;mode++){
            PlayQueue q=new PlayQueue();q.set(ids(1L,2L,3L,4L),1);q.setMode(mode);
            if(mode==PlayQueue.SEQUENTIAL)expect(q.neighbor(false),0L);
            q.enqueue(ids(4L),true);
            expect(q.neighbor(true),4L);
            for(int i=0;i<24;i++){
                long here=q.current(),next=q.neighbor(true);
                expect(q.neighbor(true),next);expect(q.current(),here);
                expect(q.next(true),next);
                if(next==0)break;
                long back=q.neighbor(false);
                if(back!=0){expect(q.previous(),back);expect(q.next(true),next);}
            }
        }
    }

    public static void main(String[] args) {
        neighbors();
        playModes();
        batches();
        queueEditing();
        shuffle();
        lyrics();
        System.out.println("PASS PlayQueueLyricsTest: " + checks + " checks");
    }
}
