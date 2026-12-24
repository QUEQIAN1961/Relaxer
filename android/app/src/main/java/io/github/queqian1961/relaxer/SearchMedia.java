package io.github.queqian1961.relaxer;

import android.net.Uri;
import java.io.*;
import java.util.*;
import org.json.*;
import static io.github.queqian1961.relaxer.MusicPlatform.*;

/** Result kinds are independent of platform IDs and playback queue IDs. */
final class SearchMedia {
    static final int SONG=0,ALL=4,VIDEO=5,MV=6,PODCAST=7,VOICE=8,LYRIC=9,EPISODE=10;
    static final int[] CORE={ALL,SONG,CatalogItem.LIST,CatalogItem.ALBUM,CatalogItem.ARTIST};
    static final int[] FILTERS={ALL,SONG,CatalogItem.LIST,CatalogItem.ALBUM,CatalogItem.ARTIST,VIDEO,MV,PODCAST,VOICE,LYRIC,EPISODE};
    static final int[] GROUPS={CatalogItem.ARTIST,SONG,CatalogItem.LIST,CatalogItem.ALBUM};
    static final int[] LIMITS={2,10,5,2};
    static final String[] NAMES={"歌曲","歌单","专辑","歌手","综合","视频","MV","播客","声音","歌词","播客单集"};
    static boolean supports(MusicPlatform p,int type){
        if(p==BILIBILI)return type==VIDEO;
        switch(type){
            case VIDEO:return false;
            case MV:return p==NETEASE || p==QQ || p==KUGOU || p==APPLE;
            case PODCAST:return p==NETEASE || p==APPLE;
            case EPISODE:return p==APPLE;
            case VOICE:return p==NETEASE;
            case LYRIC:return p==NETEASE || p==QQ || p==KUGOU;
            default:return type>=0 && type<=ALL;
        }
    }
    static boolean tracks(int type){return type==SONG || type==VIDEO || type==LYRIC || type==VOICE;}
    static boolean external(CatalogItem item){
        return item.type==MV || item.type==EPISODE || item.type==PODCAST && item.owner==APPLE;
    }
    static String link(CatalogItem item){
        if(item.owner==APPLE)return item.mid;
        if(item.owner==KUGOU)return "https://www.kugou.com/mvweb/html/mv_"+item.id+".html";
        if(item.owner==QQ)return "https://y.qq.com/n/ryqq/mv/"+item.mid;
        return "https://music.163.com/mv?id="+item.id;
    }
    private static JSONArray qq(String text,int page,int type,String field)throws IOException,JSONException{
        String url="https://c.y.qq.com/soso/fcgi-bin/client_search_cp?p="+(page+1)+"&n=20&t="+type+"&w="+Uri.encode(text)
                +"&format=json&platform=yqq.json&inCharset=utf-8&outCharset=utf-8&g_tk=5381";
        JSONObject data=MusicHttp.fetch(url,null,null,MusicHttp.MAX_JSON).json();
        if(data.optInt("code",-1)!=0)throw new IOException();
        JSONObject result=data.getJSONObject("data").optJSONObject(field);
        return result==null?new JSONArray():result.getJSONArray("list");
    }
    private static JSONArray net(String text,int page,int type,String field)throws IOException,JSONException{
        int count=type==1009?10:30;
        JSONArray rows=CloudMusic.json("cloudsearch/pc","s="+Uri.encode(text)+"&type="+type+"&limit="+count+
                "&offset="+(page*count)).getJSONObject("result").optJSONArray(field);
        return rows==null?new JSONArray():rows;
    }
    static List<Track> searchTracks(MusicPlatform p,int type,String text,int page)throws IOException,JSONException{
        if(type==LYRIC){
            if(p==QQ)return QQMusic.parseSongs(qq(text,page,7,"lyric"));
            if(p==KUGOU)return Kugou.parse(Kugou.find("lyric_search",text,page));
            return CloudMusic.parseSongs(net(text,page,1006,"songs"),null,30);
        }
        if(type==VOICE){
            JSONObject data=CloudMusic.json("search/voice/get","keyword="+Uri.encode(text)+"&scene=normal&limit=20&offset="+(page*20))
                    .getJSONObject("data");
            return voices(data.optJSONArray("resources"));
        }
        return CloudMusic.songs(p,0,0,text,page);
    }
    private static List<Track> voices(JSONArray rows){
        List<Track> songs=new ArrayList<>();
        for(int i=0;rows!=null && i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);
            if(row==null)continue;
            if(row.optJSONObject("baseInfo")!=null)row=row.optJSONObject("baseInfo");
            JSONObject song=row.optJSONObject("mainSong"),dj=row.optJSONObject("dj"),radio=row.optJSONObject("radio");
            long id=row.optLong("mainTrackId",song==null?0:song.optLong("id"));
            if(id<=0 || id>=1_000_000_000_000L)continue;
            songs.add(new Track(NETEASE,id,row.optString("name"),dj==null?"":dj.optString("nickname"),
                    radio==null?"":radio.optString("name"),row.optLong("duration"),NETEASE.media(row.optString("coverUrl"),false),
                    "program:"+row.optLong("id"),"",0).membership(song!=null && song.optInt("fee")==1));
        }
        return songs;
    }
    static CatalogItem.Detail programs(CatalogItem item,int offset)throws IOException,JSONException{
        JSONObject data=CloudMusic.json("dj/program/byradio","radioId="+item.id+"&limit=50&offset="+offset+"&asc=false");
        JSONArray rows=data.getJSONArray("programs");
        return new CatalogItem.Detail(voices(rows),item.subtitle,
                data.optBoolean("more") && rows.length()>0?offset+rows.length():0);
    }
    static List<CatalogItem> searchItems(MusicPlatform p,int type,String text,int page)throws IOException,JSONException{
        if(type<=CatalogItem.ARTIST)return CatalogItem.search(p,type,text,page);
        if(p==APPLE)return apple(type,text,page);
        boolean podcast=type==PODCAST;
        JSONArray rows=p==QQ?qq(text,page,12,"mv"):p==KUGOU?Kugou.find("mv_search",text,page):
                net(text,page,podcast?1009:1004,podcast?"djRadios":"mvs");
        List<CatalogItem> result=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            long id=row.optLong(p==QQ?"mv_id":p==KUGOU?"MvID":"id");
            String mid=row.optString("v_id");
            if(id<=0 || p==QQ && !mid.matches("[a-zA-Z0-9]{1,40}"))continue;
            String title=row.optString(p==QQ?"mv_name":p==KUGOU?"MvName":"name");
            String cover=row.optString(p==QQ?"mv_pic_url":p==KUGOU?"Pic":podcast?"picUrl":"cover");
            if(p==KUGOU && cover.matches("[0-9]+[.]jpg") && cover.length()>8)
                cover="https://imge.kugou.com/mvpic/400/"+cover.substring(0,8)+"/"+cover;
            JSONObject dj=row.optJSONObject("dj");
            String sub=podcast?(dj==null?"":dj.optString("nickname"))+" · "+row.optInt("programCount")+" 期":
                    row.optString(p==QQ?"singer_name":p==KUGOU?"SingerName":"artistName");
            result.add(new CatalogItem(type,id,mid,title,p.media(cover,false),sub));
        }
        return result;
    }
    private static List<CatalogItem> apple(int type,String text,int page)throws IOException,JSONException{
        if(page>=8)return Collections.emptyList();
        String kind=type==MV?"musicVideo":type==PODCAST?"podcast":"podcastEpisode";
        String url="https://itunes.apple.com/search?country="+AppleMusic.region+"&term="+Uri.encode(text)
                +"&entity="+kind+"&limit="+((page+1)*25);
        JSONArray rows=MusicHttp.fetch(url,null,null,MusicHttp.MAX_JSON).json().getJSONArray("results");
        List<CatalogItem> result=new ArrayList<>();
        for(int i=page*25;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            String link=row.optString("trackViewUrl",row.optString("collectionViewUrl"));
            if(!link.startsWith(type==MV?"https://music.apple.com/":"https://podcasts.apple.com/"))continue;
            long id=row.optLong("trackId");
            if(id<=0)continue;
            String art=row.optString("artworkUrl100").replace("100x100bb","300x300bb");
            result.add(new CatalogItem(type,id,link,row.optString("trackName"),APPLE.media(art,false),
                    type==EPISODE?row.optString("collectionName"):row.optString("artistName")));
        }
        return result;
    }
}
