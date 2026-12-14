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
        check(QQ.other()==BILIBILI && BILIBILI.other()==NETEASE && NETEASE.other()==QQ);
        check(QQ.trackId(5)!=NETEASE.trackId(5));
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
