package io.github.queqian1961.relaxer;

import android.net.Uri;
import android.util.Base64;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import static io.github.queqian1961.relaxer.MusicPlatform.QQ;

/** QQ Music public discovery and account-authorized playback. */
final class QQMusic {
    private static final int[] CHARTS={27,26,4};
    static int hash(String text,int seed){
        for(int i=0;i<text.length();i++)seed=33*seed+text.charAt(i);
        return seed&0x7fffffff;
    }
    static JSONObject call(String module,String method,JSONObject params,MusicAccount account) throws IOException,JSONException {
        if(account!=null && account.platform!=QQ)throw new IOException();
        int token=account==null?5381:hash(account.token,5381);
        JSONObject comm=new JSONObject().put("ct",24).put("cv",4747474).put("platform","yqq.json")
                .put("uin",account==null?"0":account.uid).put("format","json").put("g_tk",token)
                .put("g_tk_new_20200303",token).put("inCharset","utf-8").put("outCharset","utf-8")
                .put("notice",0).put("need_new_code",1);
        if(account!=null)comm.put("authst",account.token).put("tmeLoginType",account.type);
        boolean qqLogin=method.equals("QQLogin");
        boolean wxLogin=module.equals("music.login.LoginServer") && method.equals("Login");
        if(qqLogin || wxLogin)comm.put("tmeLoginType",wxLogin?1:2);
        JSONObject body=new JSONObject().put("comm",comm).put("req_0",new JSONObject()
                .put("module",module).put("method",method).put("param",params));
        JSONObject root=MusicHttp.fetch(MusicHttp.CGI,body.toString(),account==null?null:account.cookies(),
                MusicHttp.MAX_JSON).json();
        if(root.optInt("code",-1)!=0){
            if(qqLogin || wxLogin)throw new ScanLogin.Failure("QQ音乐登录未完成（"+root.optInt("code",-1)+"），请稍后重试");
            throw new IOException();
        }
        return root.getJSONObject("req_0");
    }
    static JSONObject data(String module,String method,JSONObject params,MusicAccount account)
            throws IOException,JSONException {
        JSONObject response=call(module,method,params,account);
        if(response.optInt("code",-1)!=0)throw new IOException();
        return response.getJSONObject("data");
    }
    static List<CloudMusic.Playlist> featured()throws IOException,JSONException {
        JSONArray feed=data("music.playlist.PlaylistSquare","GetRecommendFeed",
                new JSONObject().put("From",0).put("Size",12),MusicAccount.current(QQ)).getJSONArray("List");
        List<CloudMusic.Playlist> lists=new ArrayList<>();
        for(int i=0;i<feed.length();i++){
            JSONObject item=feed.getJSONObject(i).optJSONObject("Playlist");
            JSONObject p=item==null?null:item.optJSONObject("basic");
            if(p==null || p.optLong("tid")<=0)continue;
            JSONObject cover=p.optJSONObject("cover");
            lists.add(new CloudMusic.Playlist(QQ,p.getLong("tid"),p.optString("title"),cover==null?"":
                    cover.optString("default_url",cover.optString("medium_url"))));
        }
        return lists;
    }
    static List<CloudMusic.Playlist> mine(MusicAccount account)throws IOException,JSONException {
        JSONArray all=data("music.musicasset.PlaylistBaseRead","GetPlaylistByUin",
                new JSONObject().put("uin",account.uid),account).getJSONArray("v_playlist");
        List<CloudMusic.Playlist> lists=new ArrayList<>();
        for(int i=0;i<all.length();i++){
            JSONObject p=all.getJSONObject(i);
            if(p.optLong("tid")>0){
                CloudMusic.Playlist item=new CloudMusic.Playlist(QQ,p.getLong("tid"),p.optString("dirName"),p.optString("picUrl"));
                item.count=p.optInt("songNum",p.optInt("song_cnt",-1));
                item.subscribed=p.optBoolean("subscribed") || !account.uid.equals(p.optString("uin",account.uid));
                lists.add(item);
            }
        }
        return lists;
    }
    static List<Track> songs(int feed,long playlist,String query)throws IOException,JSONException {
        return songs(feed,playlist,query,0);
    }
    static List<Track> songs(int feed,long playlist,String query,int pageIndex)throws IOException,JSONException {
        JSONArray rows;
        if(!query.isEmpty()){
            String url="https://c.y.qq.com/soso/fcgi-bin/client_search_cp?p="+(pageIndex+1)+"&n=20&format=json"
                    +"&inCharset=utf-8&outCharset=utf-8&w="+Uri.encode(query);
            JSONObject root=MusicHttp.fetch(url,null,null,MusicHttp.MAX_JSON).json();
            if(root.optInt("code",-1)!=0)throw new IOException();
            rows=root.getJSONObject("data").getJSONObject("song").getJSONArray("list");
        }else if(playlist>0){
            rows=new JSONArray();
            for(int begin=0;begin<10000;){
                JSONObject page=data("music.srfDissInfo.DissInfo","CgiGetDiss",new JSONObject().put("disstid",playlist)
                        .put("dirid",0).put("tag",true).put("song_begin",begin).put("song_num",100)
                        .put("userinfo",true).put("orderlist",true),MusicAccount.current(QQ));
                JSONArray part=page.getJSONArray("songlist");
                if(part.length()==0)break;
                for(int i=0;i<part.length();i++)rows.put(part.get(i));
                begin+=part.length();
                if(begin>=page.optInt("total_song_num",begin))break;
            }
        }else{
            rows=data("musicToplist.ToplistInfoServer","GetDetail",new JSONObject().put("topid",CHARTS[feed])
                    .put("offset",0).put("num",40),MusicAccount.current(QQ)).getJSONArray("songInfoList");
        }
        return parseSongs(rows);
    }
    static List<Track> parseSongs(JSONArray rows)throws JSONException {
        Set<Long> seen=new HashSet<>();
        List<Track> songs=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i),track=row.optJSONObject("track");
            if(track==null)track=row.optJSONObject("songInfo");
            if(track==null)track=row;
            long id=track.optLong("id",track.optLong("songid"));
            String mid=track.optString("mid",track.optString("songmid"));
            if(id<=0 || id>=1_000_000_000_000L || !mid.matches("[a-zA-Z0-9]{1,48}") || !seen.add(id))continue;
            JSONObject file=track.optJSONObject("file"),album=track.optJSONObject("album");
            String media=(file==null?track:file).optString("media_mid");
            String albumMid=album==null?track.optString("albummid"):album.optString("mid");
            String cover=albumMid.matches("[a-zA-Z0-9]{1,48}")?
                    "https://y.gtimg.cn/music/photo_new/T002R300x300M000"+albumMid+".jpg":"";
            StringJoiner artist=new StringJoiner(" / ");
            JSONArray names=track.optJSONArray("singer");
            if(names!=null)for(int j=0;j<names.length();j++)artist.add(names.getJSONObject(j).optString("name"));
            JSONObject pay=track.optJSONObject("pay");
            Track song=new Track(QQ,id,track.optString("name",track.optString("songname","未知歌曲")),
                    artist.length()==0?"未知歌手":artist.toString(),album==null?track.optString("albumname"):album.optString("name"),
                    track.optLong("interval")*1000,cover,mid,media.matches("[a-zA-Z0-9]{1,48}")?media:mid+mid,track.optInt("type"))
                    .membership(pay!=null && (pay.optInt("pay_play")!=0 || pay.optInt("payplay")!=0));
            song.credits(new CatalogItem(CatalogItem.ALBUM,album==null?track.optLong("albumid"):album.optLong("id"),albumMid,
                    song.album,cover,song.artist),CatalogItem.performers(names,QQ),track.optString("time_public"));
            song.previewStartMs=tryStart(file==null?track:file,song);
            songs.add(song);
        }
        return songs;
    }
    // QQ's file.try_begin is already in milliseconds. Keep it separate from the media ID.
    private static long tryStart(JSONObject info,Track song){
        long start=info.optLong("try_begin");
        return start>0 && start<=Integer.MAX_VALUE && (song.duration<=0 || start<song.duration)
                ?start:song.previewStartMs;
    }
    static long dailyId(Object node,int depth){
        if(depth>16)return 0;
        if(node instanceof JSONObject){
            JSONObject o=(JSONObject)node;
            if(o.optInt("subtype")==510)for(String key:new String[]{"id","tid","disstid"})
                if(o.optLong(key)>0)return o.optLong(key);
            for(Iterator<String> keys=o.keys();keys.hasNext();){
                long id=dailyId(o.opt(keys.next()),depth+1);if(id>0)return id;
            }
        }else if(node instanceof JSONArray){
            JSONArray rows=(JSONArray)node;
            for(int i=0;i<rows.length();i++){long id=dailyId(rows.opt(i),depth+1);if(id>0)return id;}
        }
        return 0;
    }
    static List<Track> daily(MusicAccount account)throws IOException,JSONException{
        JSONObject feed=data("music.recommend.RecommendFeed","get_recommend_feed",
                new JSONObject().put("direction",0).put("page",1).put("s_num",0).put("v_cache",new JSONArray()),account);
        long id=dailyId(feed,0);
        if(id<=0)throw new IOException();
        return songs(0,id,"");
    }
    static Map<Long,Quality.Source> streams(List<Track> songs,int quality)throws IOException,JSONException {
        Map<Long,Quality.Source> found=requestSources(songs,quality,false);
        // A recording may have a second authorized encoding at the same rate.
        if(quality==2 || quality==3){
            List<Track> missing=new ArrayList<>();
            for(Track t:songs){
                Quality.Source offered=found.get(t.cloudId);
                if(offered==null || offered.preview || offered.level<quality)missing.add(t);
            }
            if(!missing.isEmpty() && !Thread.currentThread().isInterrupted())try{
                for(Map.Entry<Long,Quality.Source> e:requestSources(missing,quality,false,true).entrySet())
                    CloudMusic.offer(found,e.getKey(),e.getValue());
            }catch(IOException | JSONException unavailable){
                if(found.isEmpty())throw unavailable;
            }
        }
        return found;
    }
    static Map<Long,Quality.Source> requestSources(List<Track> songs,int quality,boolean trial)throws IOException,JSONException{
        return requestSources(songs,quality,trial,false);
    }
    private static Map<Long,Quality.Source> requestSources(List<Track> songs,int quality,boolean trial,boolean alternate)throws IOException,JSONException{
        MusicAccount account=MusicAccount.current(QQ);
        JSONArray mids=new JSONArray(),types=new JSONArray(),files=new JSONArray();
        Map<String,Track> byMid=new HashMap<>();
        for(Track song:songs){
            mids.put(song.mid);types.put(song.songType);
            String prefix=trial?"RS02":AudioProfile.QQ_FILES[quality];
            String extension=trial?".mp3":AudioProfile.QQ_EXT[quality];
            if(alternate){prefix=quality==2?"C600":"O800";extension=quality==2?".m4a":".ogg";}
            files.put(prefix+(song.mediaMid.isEmpty()?song.mid+song.mid:song.mediaMid)+extension);
            byMid.put(song.mid,song);
        }
        JSONObject reply=data("music.vkey.GetVkey","UrlGetVkey",new JSONObject().put("guid",String.valueOf(new Random().nextInt()&0xffffffffL))
                .put("uin",account==null?"0":account.uid).put("songmid",mids).put("songtype",types).put("filename",files)
                .put("ctx",0).put("loginflag",1).put("platform","20").put("xcdn",1),account);
        return parseSources(reply,byMid,quality,trial);
    }
    static Map<Long,Quality.Source> parseSources(JSONObject reply,Map<String,Track> byMid,int quality,boolean trial)throws JSONException{
        JSONArray servers=reply.optJSONArray("sip"),entries=reply.getJSONArray("midurlinfo");
        Map<Long,Quality.Source> found=new HashMap<>();
        for(int i=0;i<entries.length();i++){
            JSONObject item=entries.getJSONObject(i);
            String path=item.isNull("purl")?"":item.optString("purl");
            Track song=byMid.get(item.optString("songmid"));
            if(song==null || path.isEmpty() || item.optInt("result")!=0)continue;
            String url=QQ.media(path,true);
            if(servers!=null && path.matches("^/?[a-zA-Z0-9][a-zA-Z0-9_./?=&%+~-]*")){
                java.net.URI relative;
                try{relative=java.net.URI.create(path);}catch(IllegalArgumentException invalid){continue;}
                for(int j=0;j<servers.length() && url.isEmpty();j++){
                    String base=QQ.media(servers.optString(j),true);
                    if(!base.isEmpty())url=QQ.media(java.net.URI.create(base).resolve(relative).toString(),true);
                }
            }
            if(url.isEmpty())continue;
            String mediaPath=java.net.URI.create(url).getPath().toLowerCase(Locale.ROOT);
            boolean preview=trial || item.optBoolean("is_try") || item.optBoolean("is_preview") ||
                    item.optInt("is_try")!=0 || item.optInt("is_preview")!=0 ||
                    mediaPath.contains("/rs02") || mediaPath.contains("/trial/");
            int delivered=AudioProfile.qqLevel(mediaPath);
            if(delivered>quality && !preview)continue;
            CloudMusic.offer(found,song.cloudId,new Quality.Source(url,delivered<0?quality:delivered,
                    preview,!preview,tryStart(item,song),0).reported(delivered,0));
        }
        return found;
    }
    static Lyrics lyrics(Track song)throws IOException,JSONException {
        try{
            Lyrics words=lyrics(song,1);
            if(words.timed || words.instrumental)return words;
        }catch(IOException | JSONException unavailable){
            if(Thread.currentThread().isInterrupted())throw unavailable;
        }
        return lyrics(song,0);
    }
    private static Lyrics lyrics(Track song,int qrc)throws IOException,JSONException{
        JSONObject result=data("music.musichallSong.PlayLyricInfo","GetPlayLyricInfo",
                new JSONObject().put("songID",song.cloudId).put("songMID",song.mid).put("qrc",qrc)
                        .put("trans",1).put("roma",0).put("crypt",0).put("lrc",1).put("type",0),MusicAccount.current(QQ));
        Lyrics words=decodeLyrics(result.optString("qrc"));
        if(!words.hasWords)words=decodeLyrics(result.optString("lyric"));
        return words.translated(decodeLyrics(result.optString("trans")));
    }
    private static Lyrics decodeLyrics(String lyric){
        try{return Lyrics.parse(lyric.trim().startsWith("[")||lyric.trim().startsWith("<")||lyric.contains("\n")?lyric.getBytes(StandardCharsets.UTF_8):
                Base64.decode(lyric,Base64.DEFAULT));}
        catch(IllegalArgumentException bad){return Lyrics.parse(null);}
    }
}
