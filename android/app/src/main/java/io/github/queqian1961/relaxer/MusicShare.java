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
    static MusicShare parse(String text){
        if(text==null || !text.contains("://"))return null;
        Matcher m=KG.matcher(text);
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
