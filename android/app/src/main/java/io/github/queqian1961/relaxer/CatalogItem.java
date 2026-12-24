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
    MusicPlatform owner;
    boolean subscribed,vip;
    int count=-1,year;
    CatalogItem released(String value){year=year(value);return this;}
    static int year(String value){
        if(value==null || value.isEmpty())return 0;
        try{
            if(value.matches("-?[0-9]{9,13}")){
                long epoch=Long.parseLong(value);
                if(epoch==0)return 0;
                return java.time.Instant.ofEpochMilli(Math.abs(epoch)<100000000000L?epoch*1000:epoch)
                        .atZone(java.time.ZoneOffset.UTC).getYear();
            }
            if(value.matches("[12][0-9]{3}([-/.].*)?"))return Integer.parseInt(value.substring(0,4));
        }catch(NumberFormatException ignored){}
        return 0;
    }
    static List<CatalogItem> performers(JSONArray credits,MusicPlatform provider){
        List<CatalogItem> result=new ArrayList<>();
        for(int i=0;credits!=null && i<credits.length();i++){
            JSONObject person=credits.optJSONObject(i);
            if(person==null || person.optString("name").isEmpty())continue;
            String mid=person.optString("mid");
            String art=provider==MusicPlatform.QQ && mid.matches("[a-zA-Z0-9]{1,48}")?
                    "https://y.gtimg.cn/music/photo_new/T001R300x300M000"+mid+".jpg":provider.media(person.optString("picUrl"),false);
            result.add(new CatalogItem(ARTIST,person.optLong("id"),mid,person.optString("name"),art,provider.title));
        }
        return result;
    }
    CatalogItem member(boolean value){vip=value;return this;}
    final long id;
    final String mid,title,cover,subtitle;
    CatalogItem(int type,long id,String mid,String title,String cover,String subtitle){
        this.type=type;this.id=id;this.mid=mid;this.title=title;this.cover=cover;this.subtitle=subtitle;
    }
    CatalogItem tracks(int n){count=n;return this;}
    Bundle save(){
        Bundle b=new Bundle();b.putInt("count",count);b.putInt("year",year);
        if(owner!=null)b.putString("owner",owner.name());b.putInt("type",type);b.putLong("id",id);b.putString("mid",mid);
        b.putString("title",title);b.putString("cover",cover);b.putString("subtitle",subtitle);return b;
    }
    static CatalogItem restore(Bundle b){
        if(b==null)return null;
        CatalogItem item=new CatalogItem(b.getInt("type"),b.getLong("id"),b.getString("mid"),
                b.getString("title"),b.getString("cover"),b.getString("subtitle"));
        item.count=b.getInt("count",-1);item.year=b.getInt("year");
        if(b.containsKey("owner"))item.owner=MusicPlatform.read(b.getString("owner"));return item;
    }
    static List<CatalogItem> search(MusicPlatform platform,int type,String query)throws IOException,JSONException{
        return search(platform,type,query,0);
    }
    static List<CatalogItem> search(MusicPlatform platform,int type,String query,int pageIndex)throws IOException,JSONException{
        if(platform==MusicPlatform.APPLE)return AppleMusic.search(type,query,pageIndex);
        if(platform==MusicPlatform.BILIBILI)return Collections.emptyList();
        if(platform==MusicPlatform.KUGOU)return Kugou.search(type,query,pageIndex);
        if(platform==MusicPlatform.QISHUI)return Qishui.search(type,query,pageIndex);
        if(platform==MusicPlatform.QQ)return qqSearch(type,query,pageIndex);
        String field=type==LIST?"playlists":type==ALBUM?"albums":"artists";
        String params="s="+Uri.encode(query)+"&type="+(type==LIST?1000:type==ALBUM?10:100)+"&limit=40&offset="+(40*pageIndex);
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
                    platform.media(o.optString(type==LIST?"coverImgUrl":"picUrl"),false),caption).tracks(type==ALBUM?o.optInt("size",-1):-1).released(o.optString("publishTime")));
        }
        return items;
    }
    private static List<CatalogItem> qqSearch(int type,String query,int pageIndex)throws IOException,JSONException{
        String base="https://c.y.qq.com/soso/fcgi-bin/client_";
        String path=type==LIST?"music_search_songlist?page_no="+pageIndex+"&num_per_page=20&remoteplace=txt.yqq.playlist&flag_qc=0&query=":
                "search_cp?p="+(pageIndex+1)+"&n=30&t="+(type==ALBUM?8:9)+"&w=";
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
                    MusicPlatform.QQ.media(o.optString(type==LIST?"imgurl":prefix+"Pic"),false),sub).tracks(type==ALBUM?o.optInt("song_count",o.optInt("songNum",-1)):-1).released(o.optString("publicTime")));
        }
        return items;
    }
    List<Track> findSongs(MusicPlatform p,String term)throws IOException,JSONException{
        String text=title+" "+term;
        if(p==MusicPlatform.NETEASE){
            JSONArray rows=CloudMusic.json("cloudsearch/pc","s="+Uri.encode(text)+"&type=1&limit=60&offset=0")
                    .getJSONObject("result").optJSONArray("songs");
            JSONArray matched=new JSONArray();
            for(int i=0;rows!=null && i<rows.length();i++){
                JSONObject row=rows.getJSONObject(i);
                JSONArray credits=row.optJSONArray("ar");
                for(int n=0;credits!=null && n<credits.length();n++){
                    if(credits.getJSONObject(n).optLong("id")==id){matched.put(row);break;}
                }
            }
            return CloudMusic.parseSongs(matched,null,60);
        }
        if(p==MusicPlatform.APPLE)return AppleMusic.artistSongs(this,text);
        List<Track> hits=new ArrayList<>();
        String artist=FusionSearch.clean(title);
        for(Track song:CloudMusic.songs(p,0,0,text)){
            if(FusionSearch.clean(song.artist).equals(artist) ||
                    Arrays.asList(FusionSearch.artist(song.artist).split("[|]")).contains(artist))hits.add(song);
        }
        return hits;
    }
    List<Track> artistCatalog(MusicPlatform p,List<Track> hot){
        Map<Long,Track> rows=new LinkedHashMap<>();
        for(Track t:hot)rows.put(t.id,t);
        try{
            if(p==MusicPlatform.APPLE){
                // Replacing an existing key preserves the hot ordering while
                // filling in iTunes album IDs, track counts and performer links.
                for(Track t:AppleMusic.artistCatalog(this))rows.put(t.id,t);
            }else if(p==MusicPlatform.NETEASE || p==MusicPlatform.QQ){
                boolean qq=p==MusicPlatform.QQ;
                int offset=qq?hot.size():0;
                while(!Thread.currentThread().isInterrupted()){
                    JSONObject response=qq?QQMusic.data("musichall.song_list_server","GetSingerSongList",
                            new JSONObject().put("singerMid",mid).put("begin",offset).put("order",1).put("number",100),MusicAccount.current(p)):
                            CloudMusic.json("v1/artist/songs","id="+id+"&order=hot&limit=100&offset="+offset);
                    JSONArray batch=response.getJSONArray(qq?"songList":"songs");
                    int before=rows.size();
                    for(Track t:qq?QQMusic.parseSongs(batch):CloudMusic.parseSongs(batch,null,100))rows.putIfAbsent(t.id,t);
                    offset+=batch.length();
                    if(rows.size()==before || batch.length()==0 || !response.optBoolean("more",batch.length()>=100))break;
                }
            }
        }catch(IOException|JSONException unavailable){/* Keep the last complete page, including the hot preview. */}
        return new ArrayList<>(rows.values());
    }
    List<CatalogItem> albums(MusicPlatform p,Set<String> knownTitles)throws IOException,JSONException{
        List<CatalogItem> out=new ArrayList<>();
        if(p==MusicPlatform.NETEASE){
            Set<Long> ids=new HashSet<>();
            int offset=0;
            while(!Thread.currentThread().isInterrupted()){
                JSONObject result;
                try{result=CloudMusic.json("artist/albums/"+id,"limit=200&offset="+offset);}
                catch(IOException|JSONException failed){if(offset==0)throw failed;break;}
                JSONArray rows=result.getJSONArray("hotAlbums");
                int before=out.size();
                for(int i=0;i<rows.length();i++){
                    JSONObject row=rows.getJSONObject(i);
                    if(ids.add(row.getLong("id")))out.add(new CatalogItem(ALBUM,row.getLong("id"),"",row.getString("name"),
                            p.media(row.optString("picUrl"),false),title).tracks(row.optInt("size",-1)).released(row.optString("publishTime")));
                }
                if(!result.optBoolean("more") || before==out.size())break;
                offset+=rows.length();
            }
        }else if(p==MusicPlatform.APPLE)return AppleMusic.artistAlbums(this);
        else{
            String artist=FusionSearch.clean(title);
            for(CatalogItem album:search(p,ALBUM,title)){
                String credit=FusionSearch.clean(album.subtitle);
                if(credit.equals(artist) || knownTitles.contains(FusionSearch.clean(album.title)) &&
                        (credit.isEmpty() || credit.contains(artist)))out.add(album);
            }
        }
        return out;
    }
    static final class Detail {
        final List<Track> songs;
        final String description;
        final int nextOffset;
        Detail(List<Track> songs,String description){this(songs,description,0);}
        Detail(List<Track> songs,String description,int nextOffset){
            this.songs=songs;this.description=description;this.nextOffset=nextOffset;
        }
    }
    Detail load(MusicPlatform p)throws IOException,JSONException{
        if(type==SearchMedia.PODCAST && p==MusicPlatform.NETEASE)return SearchMedia.programs(this,0);
        if(p==MusicPlatform.KUGOU)return Kugou.detail(this);
        if(p==MusicPlatform.QISHUI)return Qishui.detail(this);
        if(p==MusicPlatform.APPLE)return AppleMusic.detail(this);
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
                description.isEmpty() || "null".equals(description)?subtitle:description);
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
