package io.github.queqian1961.relaxer;

public final class AudioProfileTest {
    public static void main(String[] args){
        for(MusicPlatform p:MusicPlatform.values()){
            AudioProfile q=AudioProfile.valueOf(p.name());
            assert q.highest()<q.titles.length;
            for(int old:q.legacy)assert old>=0 && old<q.titles.length;
            for(int b=1;b<=9999;b++){
                int i=q.match(b);
                assert i>=0 && i<q.titles.length;
                if(q.rates.length>0){
                    assert q.rates[i]<=b || i==0;
                    assert i+1==q.rates.length || q.rates[i+1]>b;
                }
            }
        }
        assert AudioProfile.qqLevel("/a/M800a.mp3")==3;
        assert AudioProfile.qqLevel("/a/AI00b.flac")==6;
        assert AudioProfile.qqLevel("/M500file.mp3")==1;
        assert AudioProfile.qqLevel("/unknown")==-1;
        assert AudioProfile.kbps(1411)==1411 && AudioProfile.kbps(192001)==192;
        assert AudioProfile.netLevel("jymaster",0)==5;
        assert AudioProfile.netLevel("lossless",910)==3;
        assert AudioProfile.netLevel("standard",128)==0;
        assert AudioProfile.netLevel("",0)==-1;
        System.out.println("PASS AudioProfileTest: 6 profiles, 1..9999 kbps, response tiers");
    }
}
