package io.github.queqian1961.relaxer;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;

/** Public Qishui catalog and the audio variant published on the song's official share page.
 *  No account credentials are sent to public endpoints. Account operations are isolated in
 *  QishuiClient. Track.mid keeps the original 19-digit ID without double rounding.
 */
final class Qishui {
    private static final MusicPlatform PLATFORM=MusicPlatform.QISHUI;
    private static final String LUNA="https://beta-luna.douyin.com/luna/";
    private static final String SHARE="https://www.qishui.com/share/";
    private static final String SEARCH="https://api.qishui.com/luna/pc/search/";
    private static final Pattern ID=Pattern.compile("[1-9][0-9]{14,18}");
    private static final Object INDEX=new Object();
    private static final Map<String,Song> recent=bounded(600);
    private static final Map<Long,CloudMusic.Playlist> lists=bounded(120);
    private static final Map<Long,List<Track>> collections=bounded(5);
    private static final Map<String,Page> pages=bounded(5);
    private static final Object[] locks={new Object(),new Object(),new Object(),new Object()};
    private static final List<CloudMusic.Playlist> featured=new ArrayList<>();
    private static long refreshed;
    private static <K,V> Map<K,V> bounded(int size){
        return new LinkedHashMap<K,V>(16,.75f,true){
            protected boolean removeEldestEntry(Map.Entry<K,V> first){return size()>size;}
        };
    }
    private static CloudMusic.StreamError error(String text){return new CloudMusic.StreamError(text);}
    private static JSONObject request(String path,JSONObject body)throws IOException,JSONException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        URL u=new URL(path);
        if(!path.startsWith(LUNA) && !path.startsWith(SEARCH) && !path.startsWith(SHARE))throw new IOException();
        HttpsURLConnection conn=(HttpsURLConnection)u.openConnection();
        conn.setInstanceFollowRedirects(false);conn.setUseCaches(false);
        conn.setReadTimeout(8500);conn.setConnectTimeout(6500);
        conn.setRequestProperty("User-Agent","Relaxer/0.2.7 Android");
        conn.setRequestProperty("Referer","https://music.douyin.com/");
        try{
            if(body!=null){
                conn.setRequestProperty("Content-Type","application/json");
                conn.setDoOutput(true);
                try(OutputStream out=conn.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            }
            int code=conn.getResponseCode();
            if(code==429)throw error("汽水请求过于频繁，请稍后重试");
            if(code==401 || code==403)throw error("汽水要求验证，请在官方应用中查看");
            if(code!=200)throw new MusicHttp.HttpError(code);
            if(conn.getContentLengthLong()>MusicHttp.MAX_JSON)throw new IOException("Response too large");
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] bytes=new byte[8192];int n;
                while((n=in.read(bytes))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    if(out.size()+n>MusicHttp.MAX_JSON)throw new IOException("Response too large");
                    out.write(bytes,0,n);
                }
                if(out.size()==0 && path.startsWith(SEARCH))return new JSONObject();
                String content=out.toString("UTF-8");
                if(path.startsWith(SHARE))return shareData(content);
                JSONObject response=new JSONObject(content);
                if(response.optInt("status_code")!=0 || response.optInt("err_no")!=0)
                    throw error("汽水暂未开放此内容，请在官方应用中查看");
                return response;
            }
        }finally{conn.disconnect();}
    }
    static String text(JSONObject o,String field){
        return o==null || o.isNull(field)?"":o.optString(field,"").trim();
    }
    static String cover(JSONObject o){
        if(o==null)return "";
        JSONArray bases=o.optJSONArray("urls");
        String uri=text(o,"uri");
        for(int i=0;bases!=null && i<bases.length();i++){
            String url=bases.optString(i,"");
            if(url.endsWith("/") && !uri.isEmpty())url+=uri+"~c5_375x375.jpg";
            url=PLATFORM.media(url,false);
            if(!url.isEmpty())return url;
        }
        return "";
    }
    private static long number(String id){
        try{return Long.parseLong(id);}catch(NumberFormatException bad){return 0;}
    }
    private static String trackId(String q){
        String value=q.trim();
        if(ID.matcher(value).matches())return value;
        MusicShare ref=MusicShare.parse(value);
        return ref!=null && ref.provider==PLATFORM && !ref.playlist && !ref.shortLink?ref.key:"";
    }
    private static String sharedId(String query)throws IOException{
        MusicShare share=MusicShare.parse(query);
        if(share==null || !share.shortLink)return trackId(query);
        MusicShare target=expand(share);
        return target.playlist?"":target.key;
    }
    static MusicShare expand(MusicShare share)throws IOException{
        if(share.provider!=PLATFORM || !share.shortLink)throw new IOException();
        // Only read the canonical redirect. Never fetch a caller-supplied or redirected host.
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        URL url=new URL(share.link);
        HttpsURLConnection connection=(HttpsURLConnection)url.openConnection();
        try{
            connection.setInstanceFollowRedirects(false);connection.setUseCaches(false);
            connection.setConnectTimeout(6000);connection.setReadTimeout(6500);
            connection.setRequestProperty("User-Agent","Relaxer/0.2.7 Android");
            int code=connection.getResponseCode();
            String location=connection.getHeaderField("Location");
            MusicShare target=code>=300 && code<400?MusicShare.parse(location):null;
            if(target==null || target.shortLink || target.provider!=PLATFORM)
                throw error("无法识别汽水短链，请粘贴完整分享链接或编号");
            return target;
        }finally{connection.disconnect();}
    }
    private static final class Song {
        final Track track;
        final long release;
        final CatalogItem album;
        final List<CatalogItem> artists=new ArrayList<>();
        Song(JSONObject row){
            String id=text(row,"id");
            JSONObject info=row.optJSONObject("album");
            release=info==null?0:info.optLong("release_date");
            String albumId=text(info,"id"),name=text(info,"name");
            String art=info==null?"":cover(info.optJSONObject("url_cover"));
            JSONArray credits=row.optJSONArray("artists");
            StringJoiner by=new StringJoiner(" / ");
            for(int i=0;credits!=null && i<credits.length();i++){
                JSONObject person=credits.optJSONObject(i);
                String singer=text(person,"name");
                if(singer.isEmpty())singer=text(person,"simple_display_name");
                if(singer.isEmpty())continue;
                by.add(singer);
                long artist=number(text(person,"id"));
                if(artist>0)artists.add(new CatalogItem(CatalogItem.ARTIST,artist,id,singer,
                        cover(person.optJSONObject("url_avatar")),"汽水音乐 · 歌手"));
            }
            album=number(albumId)>0 && !name.isEmpty()?new CatalogItem(CatalogItem.ALBUM,number(albumId),id,name,art,by.toString()):null;
            JSONObject label=row.optJSONObject("label_info");
            boolean vip=row.optBoolean("is_vip") || label!=null && label.optBoolean("only_vip_playable");
            long duration=Math.max(0,row.optLong("duration_ms",row.optLong("duration")));
            track=new Track(PLATFORM,MusicPlatform.stableId(id),text(row,"name"),by.toString(),name,duration,art,
                    id,albumId,0).membership(vip).credits(album,artists,Long.toString(release));
        }
        boolean belongs(CatalogItem item){
            if(item.type==CatalogItem.ALBUM)return album!=null && item.id==album.id;
            for(CatalogItem artist:artists)if(artist.id==item.id)return true;
            return false;
        }
    }
    private static Song song(JSONObject row){
        if(row==null || !ID.matcher(text(row,"id")).matches() || text(row,"name").isEmpty())return null;
        return new Song(row);
    }
    private static JSONObject unwrap(JSONObject row,String name){
        if(row==null)return null;
        if(row.has("entity"))row=row.optJSONObject("entity");
        if(row!=null && row.has("track_wrapper"))row=row.optJSONObject("track_wrapper");
        return row==null?null:row.optJSONObject(name);
    }
    private static List<Song> rows(JSONArray data){
        List<Song> result=new ArrayList<>();
        for(int i=0;data!=null && i<data.length();i++){
            Song parsed=song(unwrap(data.optJSONObject(i),"track"));
            if(parsed!=null)result.add(parsed);
        }
        return result;
    }
    private static List<Track> remember(Collection<Song> batch){
        Map<String,Track> tracks=new LinkedHashMap<>();
        synchronized(INDEX){
            for(Song s:batch){
                recent.put(s.track.mid,s);
                tracks.put(s.track.mid,s.track);
            }
        }
        return new ArrayList<>(tracks.values());
    }
    static CloudMusic.Playlist list(JSONObject data){
        long id=number(text(data,"id"));
        String title=text(data,"title");
        if(title.isEmpty())title=text(data,"public_title");
        if(title.isEmpty())title=text(data,"name");
        if(id<=0 || title.isEmpty())return null;
        CloudMusic.Playlist result=new CloudMusic.Playlist(PLATFORM,id,title,cover(data.optJSONObject("url_cover")));
        result.count=data.optInt("count_tracks",-1);
        JSONObject counts=data.optJSONObject("resource_cnt");
        if(result.count<0 && counts!=null)result.count=counts.optInt("track_cnt",-1);
        return result;
    }
    private static void gatherLists(JSONArray items,Map<Long,CloudMusic.Playlist> out){
        for(int n=0;items!=null && n<items.length();n++){
            CloudMusic.Playlist p=list(unwrap(items.optJSONObject(n),"playlist"));
            if(p!=null)out.put(p.id,p);
        }
    }
    static synchronized List<CloudMusic.Playlist> featured(boolean refresh)throws IOException,JSONException{
        if(refresh)synchronized(INDEX){refreshed=0;}
        return featured();
    }
    static synchronized List<CloudMusic.Playlist> featured()throws IOException,JSONException{
        synchronized(INDEX){
            if(!featured.isEmpty() && System.nanoTime()-refreshed<180_000_000_000L)return new ArrayList<>(featured);
        }
        JSONObject response=request(LUNA+"discover/mix",new JSONObject().put("count",20));
        JSONArray blocks=response.optJSONArray("inner_block");
        Map<Long,CloudMusic.Playlist> result=new LinkedHashMap<>();
        for(int i=0;blocks!=null && i<blocks.length();i++){
            JSONObject block=blocks.optJSONObject(i);
            if(block!=null)gatherLists(block.optJSONArray("resources"),result);
        }
        synchronized(INDEX){
            if(!result.isEmpty()){
                lists.putAll(result);
                featured.clear();featured.addAll(result.values());
                refreshed=System.nanoTime();
            }
            return new ArrayList<>(featured);
        }
    }
    private static JSONObject playlist(long id,String cursor)throws IOException,JSONException{
        JSONObject data=request(LUNA+"playlist/detail",new JSONObject().put("playlist_id",String.valueOf(id))
                .put("count",80).put("cursor",cursor));
        CloudMusic.Playlist info=list(data.optJSONObject("playlist"));
        if(info!=null){
            if(info.id!=id)throw error("汽水返回的歌单编号不匹配");
            synchronized(INDEX){lists.put(info.id,info);}
        }
        return data;
    }
    private static List<Track> collection(long id)throws IOException,JSONException{
        List<Song> all=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        String cursor="0";
        while(!cursor.isEmpty() && seen.size()<20 && seen.add(cursor)){
            JSONObject data=playlist(id,cursor);
            List<Song> batch=rows(data.optJSONArray("media_resources"));
            all.addAll(batch);
            if(!data.optBoolean("has_more"))break;
            cursor=text(data,"next_cursor");
        }
        List<Track> result=remember(all);
        if(!result.isEmpty())synchronized(INDEX){collections.put(id,result);}
        return result;
    }
    // Reuse a single public response across simultaneous lyric, playback and search requests.
    // Signed media URLs expire and must never enter saved playlists or database records.
    private static final class Page {
        final Song song;
        final JSONObject player,lyric,row;
        final List<Song> album,artists,chart;
        final long at=System.nanoTime();
        Page(JSONObject data,String id)throws IOException{
            row=unwrap(data.optJSONObject("seo_track"),"track");
            song=Qishui.song(row);
            if(song==null || !id.equals(song.track.mid))throw error("汽水没有返回这首歌的公开资料");
            player=data.optJSONObject("track_player");lyric=data.optJSONObject("lyric");
            String media=text(player,"media_id");
            if(!media.isEmpty() && (media.equals(text(row.optJSONObject("preview"),"vid"))
                    || media.equals(text(row.optJSONObject("audition_info"),"vid"))))song.track.preview(true);
            album=rows(data.optJSONArray("album_tracks"));
            artists=rows(data.optJSONArray("artist_tracks"));
            chart=rows(data.optJSONArray("chart_tracks"));
            List<Song> related=new ArrayList<>(album);
            related.addAll(artists);related.addAll(chart);related.add(song);
            remember(related);
        }
    }
    private static Page page(String id)throws IOException,JSONException{
        if(!ID.matcher(id).matches())throw error("缺少汽水原始歌曲编号，请重新选择");
        synchronized(locks[Math.floorMod(id.hashCode(),locks.length)]){
            synchronized(INDEX){
                Page found=pages.get(id);
                if(found!=null && System.nanoTime()-found.at<30_000_000_000L)return found;
            }
            Page data=new Page(request(LUNA+"h5/seo_track?track_id="+id,null),id);
            synchronized(INDEX){pages.put(id,data);}
            return data;
        }
    }
    static List<Track> daily()throws IOException,JSONException{
        List<CloudMusic.Playlist> picks=featured();
        for(int n=0;n<Math.min(picks.size(),2);n++){
            long id=picks.get(n).id;
            synchronized(INDEX){
                List<Track> cached=collections.get(id);
                if(cached!=null)return new ArrayList<>(cached);
            }
            List<Track> songs=collection(id);
            if(!songs.isEmpty())return songs;
        }
        return Collections.emptyList();
    }
    private static List<Song> charts()throws IOException,JSONException{
        JSONObject data=request(LUNA+"discover",new JSONObject().put("first_request",true));
        JSONArray blocks=data.optJSONArray("blocks");
        List<Song> result=new ArrayList<>();
        for(int i=0;blocks!=null && i<blocks.length();i++){
            JSONObject block=blocks.optJSONObject(i);
            JSONArray entries=block==null?null:block.optJSONArray("inner_block");
            for(int j=0;entries!=null && j<entries.length();j++){
                JSONObject entry=entries.optJSONObject(j);
                JSONArray resources=entry==null?null:entry.optJSONArray("resources");
                for(int k=0;resources!=null && k<resources.length();k++){
                    JSONObject chart=unwrap(resources.optJSONObject(k),"brief_chart");
                    if(chart!=null && text(chart,"title").contains("新歌"))
                        result.addAll(rows(chart.optJSONArray("track_ranks")));
                }
            }
        }
        remember(result);
        return result;
    }
    static void expireCollection(long id){synchronized(INDEX){collections.remove(id);}}
    static List<Track> songs(int feed,long collection,String query)throws IOException,JSONException{
        return songs(feed,collection,query,0);
    }
    static List<Track> songs(int feed,long collection,String query,int pageIndex)throws IOException,JSONException{
        if(!query.isEmpty()){
            String id=sharedId(query);
            if(!id.isEmpty())return Collections.singletonList(page(id).song.track);
            return searchSongs(query,pageIndex);
        }
        if(collection>0)return collection(collection);
        List<Song> pool=snapshot();
        if(feed==0){
            List<Song> fresh=charts();
            if(!fresh.isEmpty())return remember(fresh);
        }
        if(pool.isEmpty()){daily();pool=snapshot();}
        if(pool.isEmpty())return Collections.emptyList();
        if(feed==1){
            List<Song> hot=page(pool.get(0).track.mid).chart;
            if(!hot.isEmpty())return remember(hot);
        }
        // Some discover responses contain only radio tiles. Never label a random playlist
        // as a chart: use album release dates for new music and shuffle for the free mix.
        if(feed==0)pool.sort(Comparator.comparingLong((Song s)->s.release).reversed());
        else Collections.shuffle(pool);
        return remember(pool.subList(0,Math.min(pool.size(),40)));
    }
    private static List<Song> snapshot(){
        synchronized(INDEX){return new ArrayList<>(recent.values());}
    }
    // Read data, never scripts, from the public share page. No session is sent.
    private static JSONObject shareData(String html)throws IOException,JSONException{
        int marker=html.indexOf("_ROUTER_DATA = ");
        if(marker<0)throw error("汽水分享页暂未提供曲目");
        Object object=new JSONTokener(html.substring(marker+"_ROUTER_DATA = ".length())).nextValue();
        if(!(object instanceof JSONObject))throw error("汽水分享页格式已变更");
        return ((JSONObject)object).getJSONObject("loaderData");
    }
    static JSONArray results(JSONObject data)throws JSONException{
        JSONArray out=new JSONArray(),groups=data.optJSONArray("result_groups");
        for(int i=-1;i<(groups==null?0:groups.length());i++){
            JSONObject group=i<0?data:groups.optJSONObject(i);
            JSONArray batch=group==null?null:group.optJSONArray(i<0?"results":"data");
            for(int n=0;batch!=null && n<batch.length() && out.length()<150;n++){
                JSONObject row=batch.optJSONObject(n);
                if(row!=null)out.put(row);
            }
        }
        return out;
    }
    private static JSONArray lookup(String kind,String query,int pageIndex)throws IOException,JSONException{
        if(query.trim().isEmpty() || query.contains("://"))return new JSONArray();
        return results(request(SEARCH+kind+"?q="+URLEncoder.encode(query,"UTF-8")
                +"&cursor="+(pageIndex*30)+"&count=30&search_method=input&aid=386088&device_platform=web&channel=pc_web",null));
    }
    private static CatalogItem albumOrArtist(int type,JSONObject data){
        boolean artist=type==CatalogItem.ARTIST;
        long id=number(text(data,"id"));
        String name=text(data,"name");
        if(name.isEmpty())name=text(data,"simple_display_name");
        if(id<=0 || name.isEmpty())return null;
        StringJoiner by=new StringJoiner(" / ");
        JSONArray people=data.optJSONArray("artists");
        for(int i=0;people!=null && i<people.length();i++){
            String who=text(people.optJSONObject(i),"name");
            if(!who.isEmpty())by.add(who);
        }
        String cover=cover(data.optJSONObject(artist?"url_avatar":"url_cover"));
        int count=data.optInt("count_tracks",-1);
        CatalogItem item=new CatalogItem(type,id,"",name,cover,by.length()>0?by.toString():
                count>0?count+" 首":artist?"汽水音乐 · 歌手":"汽水音乐 · 专辑");
        item.count=count;return item.released(data.optString("release_date"));
    }
    private static List<Song> publicDetail(CatalogItem item)throws IOException,JSONException{
        String kind=item.type==CatalogItem.ARTIST?"artist":"album";
        JSONObject loader=request(SHARE+kind+"?"+kind+"_id="+item.id,null);
        JSONObject data=loader.getJSONObject(kind+"_page");
        if(!Long.toString(item.id).equals(text(data.optJSONObject(kind+"Info"),"id")))
            throw error("汽水返回的专辑或歌手编号不匹配");
        JSONArray tracks=data.optJSONArray("trackList");
        List<Song> batch=new ArrayList<>();
        for(int i=0;tracks!=null && i<tracks.length();i++){
            Song parsed=song(tracks.optJSONObject(i));
            if(parsed!=null && parsed.belongs(item))batch.add(parsed);
        }
        return batch;
    }
    private static void matched(Map<String,Track> out,List<Song> batch,SongQuery filter){
        for(Song s:batch){
            Track t=s.track;
            if(filter.matches(t.title,t.artist,t.album))out.putIfAbsent(t.mid,t);
        }
    }
    private static List<Track> searchSongs(String query,int pageIndex)throws IOException,JSONException{
        SongQuery filter=new SongQuery(query);
        Map<String,Track> out=new LinkedHashMap<>();
        try{
            List<Song> direct=rows(lookup("track",query,pageIndex));
            remember(direct);matched(out,direct,filter);
            // Some anonymous song searches return an empty body. A public artist or
            // album page can still supply matching songs; never synthesize a stream.
            if(pageIndex==0 && direct.isEmpty() && !query.contains("://")){
                for(String kind:new String[]{"artist","album"}){
                    JSONArray options=lookup(kind,query,pageIndex);
                    for(int i=0;i<options.length();i++){
                        CatalogItem hit=albumOrArtist(kind.equals("artist")?CatalogItem.ARTIST:CatalogItem.ALBUM,
                                unwrap(options.optJSONObject(i),kind));
                        if(hit==null || !filter.matches(hit.title))continue;
                        List<Song> batch=publicDetail(hit);
                        remember(batch);matched(out,batch,filter);break;
                    }
                    if(!out.isEmpty())break;
                }
            }
        }catch(InterruptedIOException stop){throw stop;}
        catch(IOException|JSONException unavailable){
            if(pageIndex>0)throw unavailable;
            matched(out,snapshot(),filter);
            if(out.isEmpty())throw unavailable;
        }
        if(pageIndex==0)matched(out,snapshot(),filter);
        return new ArrayList<>(out.values());
    }
    static List<CatalogItem> search(int type,String query,int pageIndex)throws IOException,JSONException{
        SongQuery filter=new SongQuery(query);
        Map<Long,CatalogItem> out=new LinkedHashMap<>();
        if(type==CatalogItem.LIST){
            MusicShare ref=MusicShare.parse(query);
            if(ref!=null && ref.shortLink)ref=expand(ref);
            long id=ref!=null && ref.provider==PLATFORM && ref.playlist?number(ref.key):ID.matcher(query).matches()?number(query):0;
            Map<Long,CloudMusic.Playlist> found=new LinkedHashMap<>();
            if(id>0)playlist(id,"0");else gatherLists(lookup("playlist",query,pageIndex),found);
            synchronized(INDEX){
                lists.putAll(found);
                if(pageIndex==0)for(CloudMusic.Playlist p:lists.values())found.putIfAbsent(p.id,p);
            }
            for(CloudMusic.Playlist p:found.values()){
                if(id>0?p.id!=id:!filter.matches(p.name))continue;
                CatalogItem item=new CatalogItem(type,p.id,"",p.name,p.cover,p.count<0?"汽水歌单":p.count+" 首");
                item.count=p.count;out.put(p.id,item);
            }
        }else{
            String id=sharedId(query);
            if(!id.isEmpty())page(id);
            else{
                String kind=type==CatalogItem.ARTIST?"artist":"album";
                JSONArray data=lookup(kind,query,pageIndex);
                for(int i=0;i<data.length();i++){
                    CatalogItem item=albumOrArtist(type,unwrap(data.optJSONObject(i),kind));
                    if(item!=null)out.putIfAbsent(item.id,item);
                }
            }
            if(pageIndex==0)for(Song song:snapshot()){
                if(!id.isEmpty() && !id.equals(song.track.mid))continue;
                List<CatalogItem> group=type==CatalogItem.ARTIST?song.artists:Collections.singletonList(song.album);
                for(CatalogItem item:group)
                    if(item!=null && (!id.isEmpty() || filter.matches(item.title,item.subtitle)))out.putIfAbsent(item.id,item);
            }
        }
        return new ArrayList<>(out.values());
    }
    static CatalogItem.Detail detail(CatalogItem item)throws IOException,JSONException{
        Map<String,Track> songs=new LinkedHashMap<>();
        try{for(Track t:remember(publicDetail(item)))songs.put(t.mid,t);}
        catch(InterruptedIOException stop){throw stop;}
        catch(IOException|JSONException unavailable){
            if(!item.mid.isEmpty())page(item.mid);
            for(Song s:snapshot())if(s.belongs(item))songs.put(s.track.mid,s.track);
            if(songs.isEmpty())throw unavailable;
        }
        return new CatalogItem.Detail(new ArrayList<>(songs.values()),"汽水音乐 · 公开曲目");
    }
    // Never place private playlist contents in the shared public index.
    static List<Track> accountTracks(MusicAccount user,long id)throws IOException,JSONException{
        if(user==null || id<=0)throw error("请在汽水音乐 App 内查看私人歌单");
        Map<String,Track> songs=new LinkedHashMap<>();
        Set<String> seen=new HashSet<>();
        String cursor="0";
        while(seen.size()<20 && seen.add(cursor)){
            QishuiClient.current(user);
            JSONObject data=QishuiClient.call(user,"playlist","playlist_id",Long.toString(id),
                    "cursor",cursor,"count","80");
            QishuiClient.current(user);
            String returned=text(data.optJSONObject("playlist"),"id");
            if(!Long.toString(id).equals(returned))throw error("汽水未返回对应账号歌单");
            for(Song row:rows(data.getJSONArray("media_resources")))songs.put(row.track.mid,row.track);
            if(!data.optBoolean("has_more"))break;
            cursor=text(data,"next_cursor");
            if(cursor.isEmpty() || seen.contains(cursor) || seen.size()>=20)throw error("汽水歌单分页异常，请重试");
        }
        return new ArrayList<>(songs.values());
    }
    static CatalogItem profile(MusicAccount account)throws IOException,JSONException{
        MusicAccount current=QishuiClient.profile(account);
        if(current==null)throw error("请在汽水音乐 App 内确认账号状态");
        return new CatalogItem(0,0,"",current.name,current.avatar,"汽水音乐").member(current.type==1);
    }
    static List<CloudMusic.Playlist> mine(MusicAccount account)throws IOException,JSONException{
        return QishuiClient.playlists(account);
    }
    private static Lyrics parseLyrics(JSONObject lyric){
        String original=text(lyric,"content");
        if(original.isEmpty())return Lyrics.parse(null);
        Lyrics result=Lyrics.parse(original.getBytes(StandardCharsets.UTF_8));
        String cn=text(lyric.optJSONObject("translations"),"cn");
        return cn.isEmpty()?result:result.translated(Lyrics.parse(cn.getBytes(StandardCharsets.UTF_8)));
    }
    static Lyrics lyrics(Track t)throws IOException,JSONException{return parseLyrics(page(t.mid).lyric);}
    private static int level(String name){
        switch(name){
            case "hi_res":case "hires":return 3;
            case "lossless":return 2;
            case "highest":return 1;
            case "higher":case "medium":case "standard":case "lowest":case "low":return 0;
            default:return -1;
        }
    }
    private static boolean protectedMedia(JSONObject item){
        if(item==null)return false;
        JSONObject encryption=item.optJSONObject("encrypt_info");
        return item.optBoolean("encrypt") || item.optInt("encrypt")!=0 || item.optBoolean("Encrypt")
                || item.optBoolean("encrypted") || !text(item,"spade_a").isEmpty() || !text(item,"PlayAuth").isEmpty()
                || !text(item,"play_auth").isEmpty() || !text(item,"SpadeA").isEmpty()
                || encryption!=null && (encryption.optBoolean("encrypt") || encryption.optInt("encrypt")!=0
                || !text(encryption,"spade_a").isEmpty());
    }
    private static Quality.Source select(JSONObject track,JSONObject player,int ceiling,boolean download)
            throws IOException,JSONException{
        return select(track,player,ceiling,download,0);
    }
    private static Quality.Source select(JSONObject track,JSONObject player,int ceiling,boolean download,int limit)
            throws IOException,JSONException{
        if(player==null)throw error("汽水没有提供可用的公开音频");
        JSONObject model=player.optJSONObject("video_model");
        if(model==null && !text(player,"video_model").isEmpty())model=new JSONObject(text(player,"video_model"));
        if(model==null)throw error("汽水暂未提供播放资源");
        if(protectedMedia(player) || protectedMedia(model))throw error("此汽水音轨受保护，请在官方应用中播放");
        JSONObject audition=track.optJSONObject("audition_info"),preview=track.optJSONObject("preview");
        String selected=text(player,"media_id");
        if(selected.isEmpty())selected=text(model,"video_id");
        long full=track.optLong("duration",track.optLong("duration_ms"));
        long actual=Math.round(model.optDouble("video_duration",0)*1000);
        if(!selected.isEmpty() && selected.equals(text(preview,"vid")) &&
                !selected.equals(text(audition,"vid")))audition=null;
        long start=audition==null?0:audition.optLong("start_time_ms");
        long length=audition==null?0:audition.optLong("duration_ms");
        if(preview!=null){
            if(start<=0)start=preview.optLong("start");
            if(length<=0)length=preview.optLong("duration");
        }
        boolean match=!selected.isEmpty() && selected.equals(text(track,"vid"));
        boolean clip=player.optBoolean("is_preview") || model.optBoolean("is_preview")
                || player.optInt("is_preview")!=0 || model.optInt("is_preview")!=0
                || !selected.isEmpty() && (selected.equals(text(preview,"vid")) || selected.equals(text(audition,"vid")))
                || actual>0 && full-actual>Math.max(4000,full/20)
                || !match && (actual<=0 || full<=0 || length>0 && actual<=length+1000);
        // The official share endpoint only grants listening. It never grants an export right.
        if(download)throw error(clip?"汽水仅提供试听，不能下载为完整歌曲":"汽水公开播放页未授予下载权限");
        List<JSONObject> variants=new ArrayList<>();
        JSONArray array=model.optJSONArray("video_list");
        if(array!=null)for(int n=0;n<array.length();n++)variants.add(array.optJSONObject(n));
        JSONObject object=model.optJSONObject("video_list");
        if(object!=null)for(Iterator<?> keys=object.keys();keys.hasNext();)variants.add(object.optJSONObject(keys.next().toString()));
        Quality.Source chosen=null;int bitrate=-1;boolean protectedOnly=false;
        for(JSONObject entry:variants){
            if(entry==null)continue;
            JSONObject meta=entry.optJSONObject("video_meta");
            if(protectedMedia(entry) || protectedMedia(meta)){protectedOnly=true;continue;}
            int quality=level(text(meta==null?entry:meta,"quality"));
            int rate=AudioProfile.kbps(meta==null?entry.optLong("bitrate"):meta.optLong("bitrate",entry.optLong("bitrate")));
            if(quality>=0 && quality<2 && rate>0)quality=rate>=256?1:0;
            if(quality<0 || quality>ceiling)continue;
            if(chosen!=null){
                if(limit>0 && rate>0 && bitrate>0){
                    if(rate>limit?bitrate<=rate:bitrate<=limit && bitrate>=rate)continue;
                }else if(quality<chosen.level || quality==chosen.level && rate<=bitrate)continue;
            }
            String address=PLATFORM.media(text(entry,"main_url"),true);
            if(address.isEmpty())address=PLATFORM.media(text(entry,"backup_url"),true);
            if(address.isEmpty())continue;
            // An explicit audition window limits playback even if the file includes a prefix.
            chosen=new Quality.Source(address,quality,clip,false,start,length>0?length:actual).reported(quality,rate);
            bitrate=rate;
        }
        if(chosen==null)throw error(protectedOnly?"汽水音轨受保护，请在官方应用中播放":"汽水没有提供目标音质范围内的可播放资源");
        return chosen;
    }
    static Quality.Source resolve(Track t,int ceiling,boolean download)throws IOException,JSONException{
        return resolve(t,ceiling,download,0);
    }
    static Quality.Source resolve(Track t,int ceiling,boolean download,int limit)throws IOException,JSONException{
        Page p=page(t.mid);
        return select(p.row,p.player,ceiling,download,limit);
    }
    static void fixtures()throws Exception{
        String id="7714189045069498420";
        if(!trackId("汽水音乐 https://www.douyin.com/qishui/song/"+id+"?from=share").equals(id)
                || !trackId("https://example.org/song/"+id).isEmpty())throw new AssertionError("Qishui share id");
        JSONObject track=new JSONObject().put("id",id).put("name","样例").put("vid","full").put("duration",210000)
                .put("preview",new JSONObject().put("vid","clip").put("duration",30000).put("start",81000));
        if(!song(track).track.mid.equals(id))throw new AssertionError("Qishui ID precision");
        JSONObject clip=new JSONObject().put("main_url","https://example.org/invalid")
                .put("backup_url","https://v5-luna.douyinvod.com/example.m4a")
                .put("video_meta",new JSONObject().put("quality","higher"));
        JSONObject model=new JSONObject().put("video_list",new JSONArray().put(clip)).put("video_duration",30);
        JSONObject player=new JSONObject().put("media_id","clip").put("video_model",model.toString());
        Quality.Source source=select(track,player,3,false);
        if(!source.preview || source.downloadable || source.previewStartMs!=81000 || source.previewDurationMs!=30000
                || source.level!=0 || !source.url.equals(clip.getString("backup_url")))throw new AssertionError("Qishui preview");
        try{select(track,player,3,true);throw new AssertionError("Qishui preview download");}
        catch(CloudMusic.StreamError expected){}
        player.put("media_id","full").put("video_model",model);
        if(!select(track,player,3,false).preview)throw new AssertionError("Qishui clipped duration");
        model.put("video_duration",210);
        if(select(track,player,3,false).preview || select(track,player,3,false).downloadable)throw new AssertionError("Qishui full stream");
        try{select(track,player,3,true);throw new AssertionError("Qishui listening does not grant export");}
        catch(CloudMusic.StreamError expected){}
        player.put("is_preview",1);
        Quality.Source window=select(track,player,3,false);
        if(!window.preview || window.mediaStart(210000)!=81000 || window.mediaLength(210000)!=30000 ||
                Quality.resumePosition(93000,81000,30000)!=12000 || Quality.resumePosition(12000,81000,30000)!=0 ||
                Quality.resumePosition(111000,81000,30000)!=0)throw new AssertionError("Qishui bounded resume");
        player.remove("is_preview");
        JSONArray ladder=new JSONArray();
        for(int bits:new int[]{320000,96000,192000,128000})
            ladder.put(new JSONObject(clip.toString()).put("video_meta",new JSONObject().put("quality","higher").put("bitrate",bits)));
        model.put("video_list",ladder);
        if(select(track,player,1,false,220).kbps!=192 || select(track,player,1,false,90).kbps!=96)
            throw new AssertionError("Qishui bitrate selection");
        model.put("video_list",new JSONArray().put(clip));
        clip.put("encrypt",true);
        try{select(track,player,3,false);throw new AssertionError("Qishui protected");}
        catch(CloudMusic.StreamError expected){}
        Lyrics words=parseLyrics(new JSONObject().put("content","[81000,2000]<0,100,0>Hello")
                .put("translations",new JSONObject().put("cn","[01:21.00]你好")));
        if(!words.bilingual || words.indexAt(81000)!=0 || !words.lines.get(0).equals("Hello\n你好"))
            throw new AssertionError("Qishui lyrics");
    }
}
