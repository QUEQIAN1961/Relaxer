package io.github.queqian1961.relaxer;

import java.util.regex.*;
import static io.github.queqian1961.relaxer.MusicPlatform.*;

/** Decode only public catalogue references. Discard referral and user parameters before storage. */
final class MusicShare {
    final MusicPlatform provider;
    final String link,key;
    final boolean playlist,shortLink;
    private MusicShare(MusicPlatform p,String link,String key,boolean playlist,boolean shortLink){
        provider=p;this.link=link;this.key=key;this.playlist=playlist;this.shortLink=shortLink;
    }
    private static final String NUMBER="([1-9][0-9]{14,18})(?![0-9])";
    private static final Pattern KG=Pattern.compile("https?://(?:www|m|m3ws)\\.kugou\\.com/(?:(?:kg)?mixsong/([a-zA-Z0-9]{1,40})\\.html|yy/special/single/([1-9][0-9]{0,17}|collection_[0-9_]{3,64})\\.html|plist/list/([0-9A-Za-z]{1,40})(?![a-zA-Z0-9]))");
    private static final Pattern QS=Pattern.compile("https?://music\\.douyin\\.com/qishui/share/(track|playlist)/"+NUMBER);
    private static final Pattern PARAM=Pattern.compile("(?:https?://music\\.douyin\\.com/qishui/share/|https?://www\\.qishui\\.com/share/|luna://luna\\.com/)(track|playlist)/?\\?(?:[^\\s#?]*&)?\\1_id="+NUMBER);
    private static final Pattern SONG=Pattern.compile("https?://(?:www\\.|m\\.)?douyin\\.com/qishui/song/"+NUMBER);
    private static final Pattern SHORT=Pattern.compile("https://qishui\\.douyin\\.com/s/([A-Za-z0-9_-]{4,40})(?:/|$|\\?|\\s)");
    private static final Pattern APPLE_LIST=Pattern.compile("https://music\\.apple\\.com/([a-z]{2})/playlist/(?:[^/?#\\s]+/)?(pl[.][a-zA-Z0-9_-]{1,100})(?=$|[?#\\s/])");
    private static final Pattern APPLE_URL=Pattern.compile("https://music\\.apple\\.com/([a-z]{2})/(song|album|artist)/(?:[^/?#\\s]+/)?([1-9][0-9]{0,11})(?=$|[?#\\s/])(?:\\?([^#\\s]*))?");
    private static final Pattern SONG_ID=Pattern.compile("(?:^|&)i=([1-9][0-9]{0,11})(?:&|$)");
    static MusicShare parse(String text){
        if(text==null || !text.contains("://"))return null;
        Matcher m=APPLE_LIST.matcher(text);
        if(m.find())return new MusicShare(APPLE,"https://music.apple.com/"+m.group(1)+"/playlist/"+m.group(2),m.group(2),true,false);
        m=APPLE_URL.matcher(text);
        if(m.find()){
            String type=m.group(2),id=m.group(3);
            Matcher song=SONG_ID.matcher(m.group(4)==null?"":m.group(4));
            if(type.equals("album") && song.find()){id=song.group(1);type="song";}
            return new MusicShare(APPLE,"https://music.apple.com/"+m.group(1)+"/"+type+"/"+id,id,false,false);
        }
        m=KG.matcher(text);
        if(m.find()){
            String id=m.group(1);
            if(id!=null)return new MusicShare(KUGOU,"https://m.kugou.com/mixsong/"+id+".html",id,false,false);
            id=m.group(2);
            if(id!=null)return new MusicShare(KUGOU,"https://www.kugou.com/yy/special/single/"+id+".html",id,true,false);
            id=m.group(3);
            return new MusicShare(KUGOU,"https://m.kugou.com/plist/list/"+id+"/",id,true,false);
        }
        m=QS.matcher(text);
        if(m.find() || (m=PARAM.matcher(text)).find())
            return new MusicShare(QISHUI,"https://music.douyin.com/qishui/share/"+m.group(1)+"/"+m.group(2),
                    m.group(2),"playlist".equals(m.group(1)),false);
        m=SONG.matcher(text);
        if(m.find())return new MusicShare(QISHUI,"https://www.douyin.com/qishui/song/"+m.group(1),m.group(1),false,false);
        m=SHORT.matcher(text);
        if(m.find())return new MusicShare(QISHUI,"https://qishui.douyin.com/s/"+m.group(1)+"/",m.group(1),false,true);
        return null;
    }
}
