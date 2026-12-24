package io.github.queqian1961.relaxer;

import java.net.URI;
import java.util.Locale;

/** Stable names are persisted with bookmarks. Never interpret a QQ id as a NetEase id. */
enum MusicPlatform {
    NETEASE("网易云音乐",1_000_000_000_000L), QQ("QQ音乐",2_000_000_000_000L),
    BILIBILI("哔哩哔哩",3_000_000_000_000L),
    KUGOU("酷狗音乐",9_000_000_000_000_000_000L), QISHUI("汽水音乐",9_000_001_000_000_000_000L),
    APPLE("Apple Music",9_000_002_000_000_000_000L);
    final String title;
    final long base;
    MusicPlatform(String title,long base){this.title=title;this.base=base;}
    static MusicPlatform read(String key){
        for(MusicPlatform p:values())if(p.name().equals(key))return p;
        return NETEASE;
    }
    boolean additional(){return this==KUGOU || this==QISHUI;}
    // Keep native hashes / 19-digit IDs in Track.mid. SQLite and the queue need a stable positive long.
    static long stableId(String raw){
        long hash=0xcbf29ce484222325L;
        for(int i=0;i<raw.length();i++)hash=(hash^raw.charAt(i))*0x100000001b3L;
        return 1+Math.floorMod(hash,999_999_999_999L);
    }
    MusicPlatform other(){return values()[(ordinal()+1)%values().length];}
    long trackId(long id){
        if(id<=0 || id>=(this==BILIBILI?KUGOU.base-base:1_000_000_000_000L))throw new IllegalArgumentException();
        return base+id;
    }
    String link(long id,String mid){
        if(this==NETEASE && mid!=null && mid.matches("program:[0-9]+"))return "https://music.163.com/program?id="+mid.substring(8);
        if(this==APPLE)return "https://music.apple.com/"+(mid!=null && mid.matches("[a-z]{2}")?mid:"us")+"/song/"+id;
        if(this==KUGOU)return "https://www.kugou.com/song/#hash="+mid;
        if(this==QISHUI)return "https://www.douyin.com/qishui/song/"+mid;
        if(this==BILIBILI)return "https://www.bilibili.com/video/"+mid+"?p="+(id%1024+1);
        return this==QQ?"https://y.qq.com/n/ryqq/songDetail/"+mid:"https://music.163.com/song?id="+id;
    }
    String media(String raw,boolean audio){
        if(raw==null || raw.isEmpty())return "";
        if(raw.startsWith("http://"))raw="https://"+raw.substring(7);
        if(raw.startsWith("//"))raw="https:"+raw;
        try{
            URI url=URI.create(raw);
            if(!"https".equals(url.getScheme()) || url.getPort()!=-1 || url.getUserInfo()!=null
                    || url.getHost()==null || url.getFragment()!=null)return "";
            String host=url.getHost().toLowerCase(Locale.ROOT);
            if(this==APPLE)return host.endsWith(".mzstatic.com") || audio && host.endsWith(".itunes.apple.com")?raw:"";
            if(this==KUGOU)return host.endsWith(".kugou.com") || !audio && host.endsWith(".kgimg.com")?raw:"";
            if(this==QISHUI){
                if(!audio && (host.endsWith(".douyinpic.com") || host.endsWith(".byteimg.com") ||
                        host.endsWith(".pstatp.com") || host.endsWith(".bytetos.com")))return raw;
                return audio && (host.endsWith(".douyinvod.com") || host.endsWith(".douyinscdn.com") ||
                        host.endsWith(".qishui.com") || host.endsWith(".douyin.com") ||
                        host.endsWith(".volcvideo.com") || host.endsWith(".bytefcdn.com"))?raw:"";
            }
            if(this==BILIBILI)return (audio?host.endsWith(".bilivideo.com") || host.endsWith(".bilivideo.cn")
                    || host.endsWith(".biliapi.net"):host.endsWith(".hdslb.com"))?raw:"";
            boolean ok=this==NETEASE?host.matches("[a-z0-9-]+\\.music\\.126\\.net"):
                    audio?(host.equals("aqqmusic.tc.qq.com") || host.endsWith(".stream.qqmusic.qq.com")
                            || host.endsWith(".stream.qqmusic.tc.qq.com")):
                    (host.equals("y.gtimg.cn") || host.equals("music-file.y.qq.com")
                            || host.equals("qpic.y.qq.com") || host.endsWith(".qpic.cn")
                            || host.equals("thirdqq.qlogo.cn") || host.equals("q1.qlogo.cn"));
            return ok?raw:"";
        }catch(IllegalArgumentException invalid){return "";}
    }
}
