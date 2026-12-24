package io.github.queqian1961.relaxer;

/** Entries are in fallback order. Only fixed-rate choices participate in kbps
 * matching. Lossless, spatial and master mixes are not fixed bit rates. */
enum AudioProfile {
    NETEASE(new String[]{"标准","较高","极高","无损","Hi-Res","超清母带"},
            new int[]{128,192,320},new int[]{0,2,3,4}),
    QQ(new String[]{"AAC","MP3","HQ","HQ","SQ 无损","臻品音质","臻品母带"},
            new int[]{96,128,192,320},new int[]{1,3,4,5}),
    BILIBILI(new String[]{"标准","高品质","极高","Hi-Res FLAC","Dolby"},
            new int[]{64,132,192},new int[]{0,1,2,3}),
    KUGOU(new String[]{"标准","HQ","SQ 无损","Hi-Res"},
            new int[]{128,320},new int[]{0,1,2,3}),
    QISHUI(new String[]{"标准","极高","无损","Hi-Res"},
            new int[]{128,320},new int[]{0,1,2,3}),
    APPLE(new String[]{"MusicKit / 公开试听"},new int[]{},new int[]{0,0,0,0});

    final String[] titles;
    final int[] rates,legacy;
    static final String[] NET_LEVELS={"standard","higher","exhigh","lossless","hires","jymaster"};
    static final String[] QQ_FILES={"C400","M500","O600","M800","F000","Q000","AI00"};
    static final String[] QQ_EXT={".m4a",".mp3",".ogg",".mp3",".flac",".flac",".flac"};
    AudioProfile(String[] titles,int[] rates,int[] legacy){
        this.titles=titles;this.rates=rates;this.legacy=legacy;
    }
    int match(int kbps){
        for(int i=rates.length-1;i>0;i--)if(rates[i]<=kbps)return i;
        return 0;
    }
    int highest(){return this==BILIBILI?3:titles.length-1;}
    static int kbps(long rate){return (int)(rate>=10000?(rate+500)/1000:Math.max(0,rate));}
    static int qqLevel(String path){
        int offset=path.lastIndexOf('/')+1;
        for(int i=0;i<QQ_FILES.length;i++)
            if(path.regionMatches(true,offset,QQ_FILES[i],0,4))return i;
        if(path.regionMatches(true,offset,"O800",0,4))return 3;
        if(path.regionMatches(true,offset,"C600",0,4))return 2;
        return -1;
    }
    static int netLevel(String level,int rate){
        for(int i=0;i<NET_LEVELS.length;i++)if(NET_LEVELS[i].equals(level))return i;
        return rate>0 && rate<=330?NETEASE.match(rate):-1;
    }
}
