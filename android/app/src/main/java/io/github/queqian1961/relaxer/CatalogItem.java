package io.github.queqian1961.relaxer;

import android.net.Uri;
import android.os.Bundle;
import org.json.*;
import java.io.*;
import java.util.*;

/** Search and account results carry only the public description and provider identifiers. */
final class CatalogItem {
    static final int LIST=1,ALBUM=2,ARTIST=3;
    static final String[] NAMES={"歌曲","歌单","专辑","歌手"};
    final int type;
    boolean subscribed,vip;
    int count=-1;
    CatalogItem member(boolean value){vip=value;return this;}
    final long id;
    final String mid,title,cover,subtitle;
    CatalogItem(int type,long id,String mid,String title,String cover,String subtitle){
        this.type=type;this.id=id;this.mid=mid;this.title=title;this.cover=cover;this.subtitle=subtitle;
    }
    Bundle save(){
        Bundle b=new Bundle();
        b.putInt("type",type);b.putLong("id",id);b.putString("mid",mid);
        b.putString("title",title);b.putString("cover",cover);b.putString("subtitle",subtitle);return b;
    }
    static CatalogItem restore(Bundle b){
        return b==null?null:new CatalogItem(b.getInt("type"),b.getLong("id"),b.getString("mid"),
                b.getString("title"),b.getString("cover"),b.getString("subtitle"));
    }
    static List<CatalogItem> search(MusicPlatform platform,int type,String query)throws IOException,JSONException{
        if(platform==MusicPlatform.BILIBILI)return Bilibili.users(query);
        if(platform==MusicPlatform.KUGOU)return Kugou.search(type,query);
        if(platform==MusicPlatform.QISHUI)return Qishui.search(type,query);
        if(platform==MusicPlatform.QQ)return qqSearch(type,query);
        String field=type==LIST?"playlists":type==ALBUM?"albums":"artists";
        String params="s="+Uri.encode(query)+"&type="+(type==LIST?1000:type==ALBUM?10:100)+"&limit=40&offset=0";
        JSONObject result;
        try{result=CloudMusic.json("cloudsearch/pc",params).getJSONObject("result");}
        catch(IOException|JSONException unavailable){result=CloudMusic.json("search/get",params).getJSONObject("result");}
        JSONArray rows=result.optJSONArray(field);
        List<CatalogItem> items=new ArrayList<>();
        for(int i=0;rows!=null && i<rows.length();i++){
            JSONObject o=rows.getJSONObject(i);
            if(o.optLong("id")<=0)continue;
            JSONObject author=o.optJSONObject(type==LIST?"creator":"artist");
            String by=author==null?"":author.optString(type==LIST?"nickname":"name");
            String caption=type==LIST?o.optInt("trackCount")+" 首 · "+by:type==ARTIST?o.optInt("albumSize")+" 张专辑":by;
            items.add(new CatalogItem(type,o.getLong("id"),"",o.optString("name"),
                    platform.media(o.optString(type==LIST?"coverImgUrl":"picUrl"),false),caption));
        }
        return items;
    }
    private static List<CatalogItem> qqSearch(int type,String query)throws IOException,JSONException{
        String base="https://c.y.qq.com/soso/fcgi-bin/client_";
        String path=type==LIST?"music_search_songlist?page_no=0&num_per_page=20&remoteplace=txt.yqq.playlist&flag_qc=0&query=":
                "search_cp?p=1&n=30&t="+(type==ALBUM?8:9)+"&w=";
        JSONObject root=MusicHttp.fetch(base+path+Uri.encode(query)+
                "&format=json&platform=yqq.json&inCharset=utf-8&outCharset=utf-8&g_tk=5381",null,null,MusicHttp.MAX_JSON).json();
        if(root.optInt("code",-1)!=0)throw new IOException();
        JSONObject data=root.getJSONObject("data");
        String prefix=type==ARTIST?"singer":"album";
        JSONArray rows=(type==LIST?data:data.getJSONObject(prefix)).getJSONArray("list");
        List<CatalogItem> items=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject o=rows.getJSONObject(i);
            long id=o.optLong(type==LIST?"dissid":prefix+"ID");
            String mid=o.optString(prefix+"MID");
            if(id<=0 || (type!=LIST && !mid.matches("[a-zA-Z0-9]{1,48}")))continue;
            String sub=type==LIST?o.optInt("song_count",o.optInt("songnum",o.optInt("song_cnt")))+" 首":
                    type==ARTIST?o.optInt("songNum")+" 首 · "+o.optInt("albumNum")+" 张专辑":o.optString("singerName");
            items.add(new CatalogItem(type,id,mid,o.optString(type==LIST?"dissname":prefix+"Name"),
                    MusicPlatform.QQ.media(o.optString(type==LIST?"imgurl":prefix+"Pic"),false),sub));
        }
        return items;
    }
    static final class Detail {
        final List<Track> songs;
        final String description;
        Detail(List<Track> songs,String description){this.songs=songs;this.description=description;}
    }
    Detail load(MusicPlatform p)throws IOException,JSONException{
        if(p==MusicPlatform.KUGOU)return Kugou.detail(this);
        if(p==MusicPlatform.QISHUI)return Qishui.detail(this);
        if(p==MusicPlatform.BILIBILI)return new Detail(Bilibili.uploads(id),subtitle);
        boolean artist=type==ARTIST;
        if(p==MusicPlatform.QQ){
            JSONObject result=QQMusic.data(artist?"musichall.song_list_server":"music.musichallAlbum.AlbumSongList",
                    artist?"GetSingerSongList":"GetAlbumSongList",new JSONObject().put(artist?"singerMid":"albumMid",mid)
                    .put("begin",0).put("order",1).put(artist?"number":"num",100),MusicAccount.current(p));
            return new Detail(QQMusic.parseSongs(result.getJSONArray("songList")),subtitle);
        }
        JSONObject result=CloudMusic.json("v1/"+(artist?"artist/":"album/")+id,null);
        JSONObject info=result.optJSONObject(artist?"artist":"album");
        String description=info==null?"":info.optString("briefDesc","");
        return new Detail(CloudMusic.parseSongs(result.getJSONArray(artist?"hotSongs":"songs"),null,Integer.MAX_VALUE),
                description.isEmpty()?subtitle:description);
    }
    static boolean qqMember(JSONObject data){
        JSONObject identity=data.optJSONObject("identity");
        return data.optInt("svip")>0 || identity!=null &&
                (identity.optInt("vip")>0 || identity.optInt("svip")>0);
    }
    static CatalogItem profile(MusicAccount account)throws IOException,JSONException{
        if(account.platform==MusicPlatform.KUGOU)return KugouApi.profile(account);
        if(account.platform==MusicPlatform.QISHUI)return Qishui.profile(account);
        MusicPlatform p=account.platform;
        JSONObject info;
        if(p==MusicPlatform.BILIBILI){
            info=Bilibili.nav(account);
            if(!info.optBoolean("isLogin"))throw new IOException();
            return new CatalogItem(0,0,"",info.optString("uname"),p.media(info.optString("face"),false),"哔哩哔哩 · 我的收藏夹").member(info.optInt("vipStatus")==1);
        }
        if(p==MusicPlatform.QQ){
            info=QQMusic.data("music.UserInfo.userInfoServer","GetLoginUserInfo",new JSONObject(),account).getJSONObject("info");
        }else{
            try{info=CloudMusic.json("user/detail/"+account.uid,null).getJSONObject("profile");}
            catch(IOException|JSONException unavailable){info=CloudMusic.json("w/nuser/account/get","").getJSONObject("profile");}
        }
        String signature=info.optString("signature",info.optString("sign","")).trim();
        String avatar=info.optString("avatarUrl",info.optString("logo",""));
        String name=info.optString("nickname",info.optString("nick",account.name));
        boolean member=info.optInt("vipType")>0;
        if(p==MusicPlatform.QQ){
            member=info.optInt("isVip")==1 || info.optInt("is_vip")==1 || info.optInt("green_vip")==1 || info.optBoolean("isVip");
            try{member=qqMember(QQMusic.data("VipLogin.VipLoginInter","vip_login_base",new JSONObject(),account));}
            catch(IOException|JSONException unavailable){ /* Keep profile data when membership is unavailable. */ }
        }
        return new CatalogItem(0,0,"",name,p.media(avatar,false),signature.isEmpty()||signature.equals("null")?"还没有个性签名":signature).member(member);
    }
    static List<CatalogItem> mine(MusicPlatform p)throws IOException,JSONException{
        MusicAccount account=MusicAccount.current(p);
        if(account==null)throw new IOException();
        List<CatalogItem> result=new ArrayList<>();
        for(CloudMusic.Playlist list:CloudMusic.mine(account)){
            String kind=p==MusicPlatform.BILIBILI?"收藏夹":list.subscribed?"收藏歌单":"自建歌单";
            CatalogItem item=new CatalogItem(LIST,list.id,"",list.name,list.cover,kind+
                    (list.count<0?"":"  ·  "+list.count+(p==MusicPlatform.BILIBILI?" 个视频":" 首")));
            item.subscribed=list.subscribed;item.count=list.count;result.add(item);
        }
        return result;
    }
}
