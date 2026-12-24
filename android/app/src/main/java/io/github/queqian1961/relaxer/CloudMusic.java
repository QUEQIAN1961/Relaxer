package io.github.queqian1961.relaxer;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Platform-aware catalog. No credentials or playback URLs in track or playlist metadata. */
final class CloudMusic {
    private static final String API = "https://music.163.com/api/";
    private static final int LIMIT = 40;
    static final long HOT = 3778678, RISING = 19723756;

    static final class Playlist {
        final long id;
        final String name, cover;
        String remark="";
        String displayName(){return remark.isEmpty()?name:remark;}
        final MusicPlatform platform;
        boolean subscribed;
        int count=-1;
        Playlist(MusicPlatform platform,long id,String name,String cover){
            this.platform=platform;this.id=id;this.name=name;this.cover=platform.media(cover,false);
        }
        Playlist(JSONObject p){
            this(MusicPlatform.read(p.optString("platform")),p.optLong("id"),p.optString("name"),p.optString("picUrl"));
            count=p.optInt("count",-1);
        }
    }
    private static String cdn(String value){return MusicPlatform.NETEASE.media(value,false);}
    static JSONObject json(String endpoint, String form) throws IOException, JSONException {
        MusicAccount account=MusicAccount.current(MusicPlatform.NETEASE);
        JSONObject data=MusicHttp.fetch(API+endpoint,form,account==null?null:account.cookies(),MusicHttp.MAX_JSON).json();
        if (data.optInt("code") != 200) throw new IOException("Catalog unavailable");
        return data;
    }

    static List<Playlist> featured(MusicPlatform platform,boolean refresh) throws IOException,JSONException{
        return platform==MusicPlatform.QISHUI?Qishui.featured(refresh):featured(platform);
    }
    static List<Playlist> featured(MusicPlatform platform) throws IOException, JSONException {
        if(platform==MusicPlatform.BILIBILI){
            MusicAccount user=MusicAccount.current(platform);
            if(user==null && MusicAccount.saved(platform))throw new IOException("Account not ready");
            return user==null?Collections.emptyList():Bilibili.folders(user);
        }
        if(platform==MusicPlatform.KUGOU)return KugouApi.personal()?
                KugouApi.playlists(MusicAccount.current(platform),true):Kugou.featured();
        if(platform==MusicPlatform.APPLE)return AppleMusic.featured();
        if(platform==MusicPlatform.QISHUI)return Qishui.featured();
        if(platform==MusicPlatform.QQ)return QQMusic.featured();
        if(MusicAccount.current(platform)!=null)try{
            JSONArray rows=json("discovery/recommend/resource","").getJSONArray("recommend");
            List<Playlist> personal=new ArrayList<>();
            for(int i=0;i<rows.length();i++){
                Playlist list=new Playlist(rows.getJSONObject(i));
                if(list.id>0 && !list.name.isEmpty())personal.add(list);
            }
            if(!personal.isEmpty())return personal;
        }catch(IOException | JSONException unavailable){ /* Public recommendations below. */ }
        JSONArray result=json("personalized/playlist?limit=10",null).getJSONArray("result");
        List<Playlist> albums=new ArrayList<>();
        for (int i=0;i<Math.min(10,result.length());i++) {
            Playlist p=new Playlist(result.getJSONObject(i));
            if (p.id>0 && !p.name.isEmpty()) albums.add(p);
        }
        return albums;
    }

    static List<Playlist> mine(MusicAccount account)throws IOException,JSONException {
        if(account.platform==MusicPlatform.BILIBILI)return Bilibili.folders(account);
        if(account.platform==MusicPlatform.KUGOU)return KugouApi.playlists(account,false);
        if(account.platform==MusicPlatform.QISHUI)return Qishui.mine(account);
        if(account.platform==MusicPlatform.QQ)return QQMusic.mine(account);
        List<Playlist> lists=new ArrayList<>();
        Set<Long> seen=new HashSet<>();
        for(int offset=0;;){
            JSONObject page=MusicHttp.fetch(API+"user/playlist?uid="+account.uid+"&limit=100&offset="+offset,null,
                    account.cookies(),MusicHttp.MAX_JSON).json();
            JSONArray result=page.getJSONArray("playlist");
            int before=lists.size();
            for(int i=0;i<result.length();i++){
                JSONObject p=result.getJSONObject(i);
                if(p.optLong("id")<=0 || !seen.add(p.getLong("id")))continue;
                Playlist list=new Playlist(account.platform,p.getLong("id"),p.optString("name"),p.optString("coverImgUrl"));
                list.count=p.optInt("trackCount",-1);
                list.subscribed=p.optBoolean("subscribed") || !account.uid.equals(p.optString("userId",account.uid));
                lists.add(list);
            }
            offset+=result.length();
            if(!page.optBoolean("more") || lists.size()==before)break;
        }
        return lists;
    }
    static int playlistSize(Playlist p)throws IOException,JSONException{
        if(p.platform.additional())return p.count;
        if(p.platform==MusicPlatform.APPLE)return AppleMusic.songs(0,p.id,"").size();
        if(p.platform==MusicPlatform.BILIBILI)return Bilibili.size(p.id);
        if(p.platform==MusicPlatform.QQ)return QQMusic.data("music.srfDissInfo.DissInfo","CgiGetDiss",
                new JSONObject().put("disstid",p.id).put("dirid",0).put("song_begin",0).put("song_num",1),
                MusicAccount.current(p.platform)).optInt("total_song_num",-1);
        return json("v6/playlist/detail?id="+p.id+"&n=1&s=0",null).getJSONObject("playlist").optInt("trackCount",-1);
    }
    static List<Track> daily(android.content.Context context,MusicPlatform platform)throws IOException,JSONException{
        if(platform==MusicPlatform.KUGOU)return KugouApi.personal()?KugouApi.daily():Kugou.daily();
        if(platform==MusicPlatform.APPLE)return AppleMusic.songs(0,0,"");
        if(platform==MusicPlatform.QISHUI)return Qishui.daily();
        MusicAccount account=MusicAccount.current(platform);
        if(account==null || platform==MusicPlatform.BILIBILI)throw new IOException();
        if(platform==MusicPlatform.QQ)return QQMusic.daily(account);
        JSONObject root=new NeteaseApi(context).daily(account);
        if(root.optInt("code")!=200)throw new IOException();
        return parseSongs(root.getJSONObject("data").getJSONArray("dailySongs"),null,Integer.MAX_VALUE);
    }
    static List<Track> songs(MusicPlatform platform,int feed,long collection,String query) throws IOException, JSONException {
        return songs(platform,feed,collection,query,0);
    }
    static List<Track> songs(MusicPlatform platform,int feed,long collection,String query,int pageIndex) throws IOException, JSONException {
        if(platform==MusicPlatform.BILIBILI)return Bilibili.songs(feed,collection,query,pageIndex);
        if(collection==-1)throw new IOException();
        if(platform==MusicPlatform.KUGOU)return collection>=KugouApi.LIST_BASE?
                KugouApi.tracks(collection):Kugou.songs(feed,collection,query,pageIndex);
        if(platform==MusicPlatform.APPLE)return AppleMusic.songs(feed,collection,query,pageIndex);
        if(platform==MusicPlatform.QISHUI)return Qishui.songs(feed,collection,query,pageIndex);
        if(platform==MusicPlatform.QQ)return QQMusic.songs(feed,collection,query,pageIndex);
        long playlist=collection!=0?collection:feed==1?HOT:feed==2?RISING:0;
        if (query.isEmpty()) return fetch(playlist, query, null,0);
        try {
            List<Track> results=fetch(playlist,query,"cloudsearch/pc",pageIndex);
            if (!results.isEmpty()) return results;
        } catch (JSONException | IOException unavailable) { /* Try the other public song search. */ }
        List<Track> results=fetch(playlist,query,"search/get",pageIndex);
        if(!results.isEmpty())fillArtwork(results);
        return results;
    }

    private static List<Track> fetch(long playlist, String query, String endpoint,int pageIndex) throws IOException, JSONException {
        JSONArray data;
        SongQuery filter=query.isEmpty()?null:new SongQuery(query);
        if (!query.isEmpty()) {
            JSONObject result=json(endpoint,"s="+Uri.encode(query)+"&type=1&limit="+LIMIT+"&offset="+(pageIndex*LIMIT))
                    .getJSONObject("result");
            data=result.optJSONArray("songs");
            if (data==null && result.optInt("songCount",-1)==0) return Collections.emptyList();
        } else if (playlist>0) {
            JSONObject detail=json("v6/playlist/detail?id="+playlist+"&n="+LIMIT+"&s=0",null).getJSONObject("playlist");
            data=detail.getJSONArray("tracks");
            JSONArray ids=detail.optJSONArray("trackIds");
            if(playlist!=HOT && playlist!=RISING && ids!=null && ids.length()>data.length()){
                Map<Long,JSONObject> known=new HashMap<>();
                for(int i=0;i<data.length();i++){
                    JSONObject t=data.getJSONObject(i);known.put(t.getLong("id"),t);
                }
                JSONArray ordered=new JSONArray();
                for(int start=0;start<ids.length();start+=100){
                    JSONArray need=new JSONArray();
                    int end=Math.min(start+100,ids.length());
                    for(int i=start;i<end;i++){
                        long id=ids.getJSONObject(i).getLong("id");
                        if(!known.containsKey(id))need.put(new JSONObject().put("id",id));
                    }
                    if(need.length()>0){
                        JSONArray details=json("v3/song/detail","c="+Uri.encode(need.toString())).getJSONArray("songs");
                        for(int i=0;i<details.length();i++){
                            JSONObject t=details.getJSONObject(i);known.put(t.getLong("id"),t);
                        }
                    }
                    for(int i=start;i<end;i++){
                        JSONObject t=known.get(ids.getJSONObject(i).getLong("id"));
                        if(t!=null)ordered.put(t);
                    }
                }
                data=ordered;
            }
        } else data=json("personalized/newsong?limit=20",null).getJSONArray("result");
        return parseSongs(data,filter,playlist!=HOT && playlist!=RISING?Integer.MAX_VALUE:LIMIT);
    }
    static List<Track> parseSongs(JSONArray data,SongQuery filter,int limit) throws JSONException {
        if (data==null) throw new JSONException("Invalid response");
        List<Track> tracks=new ArrayList<>();
        Set<Long> seen=new HashSet<>();
        for(int i=0;i<Math.min(data.length(),limit);i++){
            JSONObject s=data.optJSONObject(i);
            if(s==null) continue;
            if(s.optJSONObject("song")!=null) s=s.optJSONObject("song");
            long id=s.optLong("id");
            if(id<=0 || id>=1_000_000_000_000L || !seen.add(id)) continue;
            JSONObject album=s.optJSONObject("al");
            if(album==null) album=s.optJSONObject("album");
            JSONArray artists=s.optJSONArray("ar");
            if(artists==null) artists=s.optJSONArray("artists");
            StringJoiner names=new StringJoiner(" / ");
            if(artists!=null) for(int j=0;j<artists.length();j++){
                JSONObject artist=artists.optJSONObject(j);
                if(artist!=null) names.add(artist.optString("name"));
            }
            if(filter!=null && !filter.matches(s.optString("name"),names.toString(),
                    album==null?"":album.optString("name"),s.optString("alias"),s.optString("alia"),
                    s.optString("tns"))) continue;
            tracks.add(new Track(id, s.optString("name","未知歌曲"),
                    names.length()==0 ? "未知歌手" : names.toString(),album==null?"":album.optString("name"),
                    s.optLong("dt",s.optLong("duration")), album==null?"":cdn(album.optString("picUrl"))).membership(s.optInt("fee")==1 || s.optInt("fee")==4 ||
                            s.optJSONObject("privilege")!=null && s.optJSONObject("privilege").optInt("fee")==1)
                    .credits(album==null?null:new CatalogItem(CatalogItem.ALBUM,album.optLong("id"),"",album.optString("name"),
                            cdn(album.optString("picUrl")),names.toString()),CatalogItem.performers(artists,MusicPlatform.NETEASE),s.optString("publishTime")));
        }
        return tracks;
    }

    // The search result omits artwork. Match details by song ID, not response order.
    private static void fillArtwork(List<Track> songs) {
        try {
            JSONArray request=new JSONArray();
            for(Track t:songs) if(t.artworkUrl.isEmpty()) request.put(new JSONObject().put("id",t.cloudId));
            if(request.length()==0)return;
            JSONArray details=json("v3/song/detail","c="+Uri.encode(request.toString())).getJSONArray("songs");
            Map<Long,String> covers=new HashMap<>();
            for(int i=0;i<details.length();i++){
                JSONObject s=details.getJSONObject(i);
                if(s.optJSONObject("al")!=null) covers.put(s.optLong("id"),cdn(s.getJSONObject("al").optString("picUrl")));
            }
            for(int i=0;i<songs.size();i++){
                Track t=songs.get(i);
                String cover=covers.get(t.cloudId);
                if(cover!=null) songs.set(i,new Track(t.cloudId,t.title,t.artist,t.album,t.duration,cover).membership(t.vip).credits(t.release,t.performers,""+t.year));
            }
        } catch(IOException | JSONException ignored) { /* Keep the search results without covers. */ }
    }

    // A full stream at a lower bitrate takes precedence over any preview.
    static void offer(Map<Long,Quality.Source> found,long id,Quality.Source next){
        Quality.Source old=found.get(id);
        if(old==null || old.preview && !next.preview || old.preview==next.preview && next.level>old.level)
            found.put(id,next);
    }
    static Quality.Source additional(Track t,int ceiling,boolean download)throws IOException,JSONException{
        Quality.Source source=t.platform==MusicPlatform.KUGOU?Kugou.resolve(t,ceiling,download):
                Qishui.resolve(t,ceiling,download);
        if(source!=null && (source.level<0 || source.level>ceiling || !validSource(t,source.url)))
            throw new StreamError(t.platform.title+"未提供可用音频");
        return source;
    }
    // Authorize just the visible collection, not arbitrary tracks or downloaded audio.
    static Map<Long,Quality.Source> streams(android.content.Context context,List<Track> tracks,int ceiling) throws IOException, JSONException {
        if(tracks.isEmpty())return Collections.emptyMap();
        MusicPlatform platform=tracks.get(0).platform;
        for(Track t:tracks)if(t.platform!=platform || t.cloudId<=0)throw new IOException("Mixed providers");
        if(platform==MusicPlatform.APPLE)return Collections.singletonMap(tracks.get(0).cloudId,AppleMusic.preview(tracks.get(0)));
        if(platform==MusicPlatform.BILIBILI || platform.additional()){
            Track t=tracks.get(0);
            Quality.Source url=platform==MusicPlatform.QISHUI?
                    Qishui.resolve(t,ceiling,false,Quality.rate(context.getSharedPreferences("sound",0),platform)):
                    platform.additional()?additional(t,ceiling,false):Bilibili.resolve(context,t,false,ceiling);
            if(url!=null && platform==MusicPlatform.QISHUI && !validSource(t,url.url))throw new IOException();
            return url==null?Collections.emptyMap():Collections.singletonMap(t.cloudId,url);
        }
        Map<Long,Quality.Source> result=new HashMap<>();
        for(int quality=ceiling;quality>=0;quality--){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            List<Track> missing=new ArrayList<>();
            for(Track t:tracks){
                Quality.Source old=result.get(t.cloudId);
                if(old==null || old.preview || old.level<quality)missing.add(t);
            }
            if(missing.isEmpty())break;
            try{
                Map<Long,Quality.Source> found=platform==MusicPlatform.QQ?QQMusic.streams(missing,quality):
                        neteaseStreams(context,missing,quality);
                for(Map.Entry<Long,Quality.Source> e:found.entrySet())offer(result,e.getKey(),e.getValue());
            }catch(IOException | JSONException e){if(quality==0 && result.isEmpty())throw e;}
        }
        if(platform==MusicPlatform.QQ){
            List<Track> pending=new ArrayList<>();
            for(Track t:tracks)if(!result.containsKey(t.cloudId))pending.add(t);
            if(!pending.isEmpty())try{result.putAll(QQMusic.requestSources(pending,0,true));}
            catch(IOException | JSONException failure){if(result.isEmpty())throw failure;}
        }
        return result;
    }
    private static Map<Long,Quality.Source> neteaseStreams(android.content.Context context,List<Track> tracks,int quality)throws IOException,JSONException{
        String level=Quality.LEVEL[quality];
        MusicPlatform platform=MusicPlatform.NETEASE;
        MusicAccount account=MusicAccount.current(platform);
        StringJoiner ids=new StringJoiner(",","[","]");
        for(Track t:tracks) if(t.cloudId>0) ids.add(String.valueOf(t.cloudId));
        // Legacy player URLs can return HTTP 403 with an EAPI login, even for a successful metadata response.
        JSONObject response=account!=null?new NeteaseApi(context).playback(ids.toString(),account,level):
                MusicHttp.fetch(API+"song/enhance/player/url/v1","ids="+Uri.encode(ids.toString())+
                        "&level="+level+"&encodeType="+Quality.netCodec(level),null,MusicHttp.MAX_JSON).json();
        return neteaseUrls(response,quality);
    }
    static Map<Long,Quality.Source> neteaseUrls(JSONObject response,int quality) throws IOException,JSONException {
        if(response.optInt("code")!=200)throw new IOException();
        JSONArray data=response.getJSONArray("data");
        Map<Long,Quality.Source> found=new HashMap<>();
        for(int i=0;i<data.length();i++){
            JSONObject entry=data.getJSONObject(i);
            if(entry.optInt("code")!=200)continue;
            String url=MusicPlatform.NETEASE.media(entry.optString("url"),true);
            JSONObject clip=entry.optJSONObject("freeTrialInfo");
            boolean preview=!entry.isNull("freeTrialInfo");
            long start=clip==null?0:Math.max(0,clip.optLong("start"))*1000L;
            long stop=clip==null?0:clip.optLong("end")*1000L;
            int rate=AudioProfile.kbps(entry.optLong("br"));
            int actual=AudioProfile.netLevel(entry.optString("level"),rate);
            if(!url.isEmpty() && actual<=quality)offer(found,entry.optLong("id"),
                    new Quality.Source(url,actual<0?quality:actual,preview,false,start,stop-start).reported(actual,rate));
        }
        return found;
    }

    static class StreamError extends IOException {
        StreamError(String message){super(message);}
    }
    static Map<String,String> audioHeaders(){
        Map<String,String> headers=new HashMap<>();
        headers.put("Referer",MusicHttp.NET+"/");
        headers.put("User-Agent","Relaxer/0.2.7 Android");
        return headers;
    }
    // Detect rejected addresses before Android's player retries the same response for 30 seconds.
    static Map<String,String> headers(Track song){
        if(song.isBili())return Bilibili.headers();
        Map<String,String> out=audioHeaders();
        if(song.platform==MusicPlatform.KUGOU)out.put("Referer","https://www.kugou.com/");
        if(song.platform==MusicPlatform.QISHUI)out.put("Referer","https://www.douyin.com/");
        if(song.platform==MusicPlatform.APPLE)out.put("Referer","https://music.apple.com/");
        if(song.platform==MusicPlatform.QQ)out.put("Referer",MusicHttp.QQ+"/");
        return out;
    }
    private static int checkAudio(Track song,String url) throws IOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        if(song.platform.media(url,true).isEmpty())throw new IOException("Invalid audio host");
        javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)new java.net.URL(url).openConnection();
        try{
            c.setConnectTimeout(4500);c.setReadTimeout(4500);
            c.setUseCaches(false);c.setInstanceFollowRedirects(false);
            for(Map.Entry<String,String> h:headers(song).entrySet())c.setRequestProperty(h.getKey(),h.getValue());
            c.setRequestProperty("Range","bytes=0-0");
            int code=c.getResponseCode();
            if(code==200 || code==206){
                String mime=c.getContentType();
                if(mime!=null && (mime.startsWith("text/") || mime.startsWith("application/json")))
                    throw new StreamError(song.platform.title+"未返回音频，请稍后重试");
                try(InputStream in=c.getInputStream()){
                    if(in.read()==-1)throw new EOFException();
                }
            }
            return code;
        }finally{c.disconnect();}
    }
    static boolean validSource(Track t,String url){
        return t.isBili()?Bilibili.resolvedMedia(url):!t.platform.media(url,true).isEmpty();
    }
    static Quality.Source playable(android.content.Context context,Track song,Quality.Source prefetched,int ceiling)
            throws IOException,JSONException {
        if(song.platform==MusicPlatform.APPLE)return AppleMusic.preview(song);
        if(song.isBili())return Bilibili.resolve(context,song,false,ceiling);
        Set<String> attempted=new HashSet<>();
        IOException last=null;
        while(ceiling>=0){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            boolean reuse=prefetched!=null && prefetched.level<=ceiling;
            Quality.Source source=reuse?prefetched:streams(context,Collections.singletonList(song),ceiling).get(song.cloudId);
            prefetched=null;
            if(source==null)break;
            if(attempted.add(source.url))try{
                int code=checkAudio(song,source.url);
                if(code==200 || code==206)return source;
                last=new StreamError(song.platform.title+"音频请求失败（HTTP "+code+"）");
            }catch(IOException failure){last=failure;}
            // Refresh an expired prefetched URL once before descending.
            ceiling=source.level-(reuse?0:1);
        }
        if(last!=null)throw last;
        return null;
    }

    private static Lyrics lyricField(JSONObject data,String name){
        JSONObject value=data.optJSONObject(name);
        return Lyrics.parse(value==null?null:value.optString("lyric").getBytes(StandardCharsets.UTF_8));
    }
    static Lyrics neteaseLyrics(JSONObject data){
        Lyrics original=lyricField(data,"yrc");
        if(!original.hasWords)original=lyricField(data,"lrc");
        // NetEase can return a timed placeholder for tracks without lyrics.
        if(original.lines.size()==1 && "暂无歌词".equals(original.lines.get(0).trim()))return Lyrics.parse(null);
        Lyrics translation=lyricField(data,"ytlrc");
        if(!translation.timed)translation=lyricField(data,"tlyric");
        return original.translated(translation);
    }
    static Lyrics community(Track track,Lyrics base){
        if(track.cloudId<=0 || base.hasWords || base.instrumental || Thread.currentThread().isInterrupted())return base;
        String key=track.platform==MusicPlatform.NETEASE?"ncm":track.platform==MusicPlatform.QQ?"qq":null;
        if(key==null)return base;
        try{
            String path="https://raw.githubusercontent.com/amll-dev/amll-ttml-db/main/"+key+"-lyrics/"+track.cloudId+".ttml";
            Lyrics parsed=Lyrics.parse(MusicHttp.fetch(path,null,null,1024*1024).bytes);
            if(parsed.hasWords && (!base.bilingual || parsed.bilingual))return parsed;
            if(parsed.hasWords){
                Lyrics merged=parsed.translated(base.translationLines());
                if(merged.bilingual)return merged;
            }
        }catch(IOException | RuntimeException ignored){ /* Keep provider lyrics on a miss. */ }
        return base;
    }
    static Lyrics lyrics(Track track) {
        long id=track.cloudId;
        try {
            if(track.isBili() || track.platform==MusicPlatform.APPLE)return Lyrics.parse(null);
            if(track.platform==MusicPlatform.KUGOU)return Kugou.lyrics(track);
            if(track.platform==MusicPlatform.QISHUI)return Qishui.lyrics(track);
            if(track.platform==MusicPlatform.QQ)return QQMusic.lyrics(track);
            try{
                JSONObject data=json("song/lyric/v1?id="+id+"&lv=-1&tv=-1&yv=-1&ytv=-1&rv=-1&yrv=-1",null);
                Lyrics result=neteaseLyrics(data);
                if(result.timed || result.instrumental)return result;
            }catch(IOException | JSONException unavailable){
                if(Thread.currentThread().isInterrupted())return Lyrics.parse(null);
            }
            return neteaseLyrics(json("song/lyric?id="+id+"&lv=-1&tv=-1",null));
        } catch (IOException | JSONException | RuntimeException ignored) {}
        return Lyrics.parse(new byte[0]);
    }

    // Repair old history records using the original provider ID, never a title match.
    static String historyArtwork(Track t){
        try{
            if(t.platform==MusicPlatform.NETEASE){
                JSONObject songs=json("v3/song/detail","c="+Uri.encode("[{\"id\":"+t.cloudId+"}]"));
                JSONObject song=songs.getJSONArray("songs").getJSONObject(0);
                if(song.optLong("id")==t.cloudId)return cdn(song.getJSONObject("al").optString("picUrl"));
            }else if(t.platform==MusicPlatform.BILIBILI)return Bilibili.historyArtwork(t);
            else if(t.platform==MusicPlatform.QQ&&!t.mid.isEmpty()){
                JSONObject song=QQMusic.data("music.pf_song_detail_svr","get_song_detail_yqq",
                        new JSONObject().put("song_mid",t.mid),MusicAccount.current(t.platform)).getJSONObject("track_info");
                if(t.mid.equals(song.optString("mid"))){
                    String album=song.getJSONObject("album").optString("mid");
                    if(album.matches("[a-zA-Z0-9]{1,48}"))return "https://y.gtimg.cn/music/photo_new/T002R300x300M000"+album+".jpg";
                }
            }else if(t.platform==MusicPlatform.KUGOU&&t.mid.startsWith("kg:")){
                Track match=Kugou.publicRecording(t);
                if(match!=null)return match.artworkUrl;
            }
        }catch(IOException|JSONException unavailable){/* Retry on a future visit. */}
        return "";
    }
    static Bitmap image(String path,int size) {
        boolean qq=!MusicPlatform.QQ.media(path,false).isEmpty();
        boolean bili=!MusicPlatform.BILIBILI.media(path,false).isEmpty();
        boolean extra=!MusicPlatform.APPLE.media(path,false).isEmpty() || !MusicPlatform.KUGOU.media(path,false).isEmpty() || !MusicPlatform.QISHUI.media(path,false).isEmpty();
        if(!qq && !bili && !extra && cdn(path).isEmpty())return null;
        if(qq && size>300)path=path.replace("T002R300x300","T002R800x800");
        try {
            // Full-size Bilibili covers can exceed the old 2 MiB ceiling. Keep the
            // native aspect ratio; the image view crops videos and avatars differently.
            String original=qq || bili || extra?path:path+(path.contains("?")?"&":"?")+"param="+size+"y"+size;
            byte[] bytes=null;
            if(bili&&!path.contains("@")&&!path.contains("?")){
                String variant=path+(size<=256?"@480w.webp":"@1280w.webp");
                try{bytes=MusicHttp.fetch(variant,null,null,2*1024*1024).bytes;}
                catch(IOException unavailable){if(Thread.currentThread().isInterrupted())return null;}
            }
            if(bytes==null)bytes=MusicHttp.fetch(original,null,null,6*1024*1024).bytes;
            BitmapFactory.Options opt=new BitmapFactory.Options();
            opt.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);
            if(opt.outWidth<=0 || opt.outHeight<=0) return null;
            opt.inSampleSize=1;
            while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>=size*2) opt.inSampleSize*=2;
            opt.inJustDecodeBounds=false;
            return BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);
        } catch(IOException | RuntimeException ignored) { return null; }
    }
}
