package io.github.queqian1961.relaxer;

import java.time.LocalDate;
import java.util.*;
import static io.github.queqian1961.relaxer.MusicPlatform.*;

public final class DailyPlatformTest {
    private static int checks;
    private static void check(boolean ok){
        if(!ok)throw new AssertionError("check "+(checks+1));
        checks++;
    }
    public static void main(String[] args){
        MusicShare appleSong=MusicShare.parse("https://music.apple.com/jp/album/example/12345?i=56789&ref=test");
        check(appleSong!=null && appleSong.provider==APPLE && appleSong.link.equals("https://music.apple.com/jp/song/56789"));
        check(MusicShare.parse("https://music.apple.com.fake.example/us/song/999")==null);
        check(MusicShare.parse("https://music.apple.com/us/artist/tobu/611180136").key.equals("611180136"));
        MusicShare appleList=MusicShare.parse("https://music.apple.com/us/playlist/test/pl.u-MX123?ref=1");
        check(appleList!=null && appleList.playlist && appleList.key.equals("pl.u-MX123") && !appleList.link.contains("?"));
        for(boolean opening:new boolean[]{true,false}){
            float prev=0;
            for(int i=0;i<=100;i++){
                float f=CoverMotion.spring(i/100f,opening);
                check(f>=prev && f<=1 && CoverMotion.across(f)>=f && CoverMotion.size(f)<=f);
                prev=f;
            }
            check(prev==1 && CoverMotion.spring(0,opening)==0);
        }

        LocalDate date=LocalDate.of(2026,12,13);
        Set<String> seen=new HashSet<>();
        for(int d=0;d<31;d++){
            String[] line=DailyMusic.line(date.plusDays(d));
            check(line.length==2 && line[0].matches(".*[\\p{IsHan}].*") && line[1].matches(".*[a-z].*"));
            check(seen.add(line[0]) && seen.add(line[1]));
        }
        check(!DailyMusic.line(LocalDate.of(2024,2,29))[0].equals(DailyMusic.line(LocalDate.of(2024,3,1))[0]));
        List<Integer> pool=Arrays.asList(1,2,3,4,5,6);
        check(DailyMusic.sample(pool,date,0,3).equals(DailyMusic.sample(pool,date,0,3)));
        check(Collections.disjoint(DailyMusic.sample(pool,date,0,3),DailyMusic.sample(pool,date,1,3)));
        check(DailyMusic.sample(Collections.emptyList(),date,0,3).isEmpty());
        check(new HashSet<>(DailyMusic.sample(pool,date,3,8)).size()==6);
        check(Playlist.clean("  早安\t  音乐　").equals("早安 音乐"));
        for(String bad:new String[]{"　"," 我喜欢 ","01234567890123456789012345678901234567890"}){
            try{Playlist.clean(bad);check(false);}catch(IllegalArgumentException expected){check(true);}
        }
        check(read("")==NETEASE && read("QQ")==QQ && read("NETEASE")==NETEASE);
        check(QQ.other()==BILIBILI && BILIBILI.other()==KUGOU && KUGOU.other()==QISHUI && QISHUI.other()==APPLE && APPLE.other()==NETEASE && NETEASE.other()==QQ);
        check(QQ.trackId(5)!=NETEASE.trackId(5));
        check(read("KUGOU")==KUGOU && read("QISHUI")==QISHUI);
        check(APPLE.trackId(1)>QISHUI.trackId(999_999_999_999L));
        check(APPLE.media("https://audio-ssl.itunes.apple.com/file.m4a",true).length()>0);
        check(KUGOU.trackId(999_999_999_999L)<QISHUI.trackId(1));
        check(stableId("7340020000471009167")!=stableId("7340020000471009168"));
        check(!KUGOU.media("https://sharefs.kugou.com/a",true).isEmpty());
        check(!QISHUI.media("https://v3.douyinvod.com/a",true).isEmpty());
        MusicShare kg=MusicShare.parse("分享 https://m.kugou.com/plist/list/3tdppbc/?from=abc 给你");
        check(kg.provider==KUGOU && kg.playlist && kg.key.equals("3tdppbc") && !kg.link.contains("?"));
        check(MusicShare.parse("https://www.kugou.com/yy/special/single/collection_3_2132029040_287_0.html").playlist);
        check(MusicShare.parse("https://m.kugou.com/mixsong/j75pvef.html?share=1").key.equals("j75pvef"));
        MusicShare official=MusicShare.parse("https://www.qishui.com/share/track?track_id=7714189045069498420&from=app");
        check(official.provider==QISHUI && !official.playlist && official.key.equals("7714189045069498420") && !official.link.contains("?"));
        check(MusicShare.parse("https://www.qishui.com.example.org/share/track?track_id=7714189045069498420")==null);
        MusicShare qs=MusicShare.parse("https://music.douyin.com/qishui/share/playlist?from=app&playlist_id=7031084035897870344&x=abc");
        check(qs.provider==QISHUI && qs.playlist && qs.key.equals("7031084035897870344") && !qs.link.contains("?"));
        check(MusicShare.parse("https://qishui.douyin.com/s/iQrXfpep/").shortLink);
        check(!MusicShare.parse("https://music.douyin.com/qishui/share/track?track_id=7714189045069498420").playlist);
        check(MusicShare.parse("https://music.douyin.com.evil.test/qishui/share/playlist/7031084035897870344")==null);
        check(QQ.link(5,"abc").endsWith("/abc") && NETEASE.link(5,"").endsWith("id=5"));
        check(QQ.media("http://aqqmusic.tc.qq.com/a",true).equals("https://aqqmusic.tc.qq.com/a"));
        check(NETEASE.media("https://p3.music.126.net/a",false).length()>0);
        check(QQ.media("https://y.gtimg.cn/a",false).length()>0);
        check(QQ.media("https://y.gtimg.cn/a",true).isEmpty());
        check(NETEASE.media("https://y.gtimg.cn/a",false).isEmpty());
        check(QQ.media("https://p3.music.126.net/a",false).isEmpty());
        for(String host:new String[]{"y.gtimg.cn.invalid","x@y.gtimg.cn","y.gtimg.cn:80","aqqmusic.tc.qq.com.invalid",
                "music.126.net","256.0.0.1","p3.music.126.net\\@invalid","invalid@p1.music.126.net"}){
            for(MusicPlatform p:values())for(boolean audio:new boolean[]{true,false})
                check(p.media("https://"+host+"/a",audio).isEmpty());
        }
        System.out.println("PASS DailyPlatformTest: "+checks+" checks");
    }
}
