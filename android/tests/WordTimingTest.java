package io.github.queqian1961.relaxer;

import java.nio.charset.StandardCharsets;

public class WordTimingTest {
    static Lyrics parse(String text){return Lyrics.parse(text.getBytes(StandardCharsets.UTF_8));}
    public static void main(String[] args) {
        Lyrics yrc=parse("[offset:100]\n[1200,900](1200,350,0)风(1550,550,0)声");
        assert yrc.hasWords && yrc.lines.get(0).equals("风声");
        WordTiming t=yrc.timings.get(0);
        assert t.at(1649)==0 && t.at(1650)==1 && t.units[1].end==2200;
        Lyrics krc=parse("[1200,900]<0,350,0>风<350,550,0>声");
        assert krc.hasWords && krc.timings.get(0).units[1].start==1550;
        Lyrics qrc=parse("<Lyric_1 LyricContent=\"[1200,900]风(1200,350)声(1550,550)\"/>");
        assert qrc.hasWords && qrc.lines.get(0).equals("风声") && qrc.timings.get(0).units[1].to==2;
        Lyrics elrc=parse("[00:01]<00:01.00>Try <00:01.45>again\n[00:03]End");
        assert elrc.lines.get(0).equals("Try again") && elrc.timings.get(0).units[1].end==3000;
        Lyrics translated=elrc.translated(parse("[00:01.08]再试一次"));
        assert translated.bilingual && translated.timings.get(0)==elrc.timings.get(0);
        Lyrics ttml=parse("<tt xmlns=\"http://www.w3.org/ns/ttml\" xmlns:ttm=\"http://www.w3.org/ns/ttml#metadata\"><body><p begin=\"00:01.000\">"
                +"<span begin=\"1s\" end=\"1700ms\">Try</span> <span begin=\"1.7s\" end=\"2s\">again</span>"
                +"<span ttm:role=\"x-translation\">再试一次</span><span ttm:role=\"x-bg\">x</span></p></body></tt>");
        assert ttml.hasWords && ttml.bilingual && ttml.lines.get(0).equals("Try again\n再试一次");
        assert ttml.timings.get(0).units[1].from==4 && ttml.timings.get(0).units[1].end==2000;
        assert parse("<!DOCTYPE tt><tt></tt>").lines.isEmpty();
        Lyrics estimated=parse("[00:00]作词：名字\n[00:02]听，Hello world\n[00:06]小\n[00:07]last line");
        assert !estimated.hasWords && estimated.timings.get(0)==null && estimated.timings.get(2)==null
            && estimated.timings.get(3)==null;
        t=estimated.timings.get(1);
        assert t.estimated && t.units.length==3 && t.units[1].start>t.units[0].end && t.units[2].end<=6000;
        assert parse("untimed").timings.get(0)==null;
        assert parse("[00:00]Too short\n[00:00.1]Gap").timings.get(0)==null;
        assert !parse("[1200,900](1200,350,0)风(1150,550,0)声").hasWords;
        System.out.println("PASS WordTimingTest: YRC QRC KRC ELRC TTML, translation, offsets, estimates, invalid timing and line fallback");
    }
}
