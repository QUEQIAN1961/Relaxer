package io.github.queqian1961.relaxer;

import android.net.Uri;
import android.util.Base64;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import static io.github.queqian1961.relaxer.MusicPlatform.QQ;

/** QQ Music public discovery and account-authorized standard-quality playback. */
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
        if(method.equals("QQLogin"))comm.put("tmeLoginType",2);
        JSONObject body=new JSONObject().put("comm",comm).put("req_0",new JSONObject()
                .put("module",module).put("method",method).put("param",params));
        JSONObject root=MusicHttp.fetch(MusicHttp.CGI,body.toString(),account==null?null:account.cookies(),
                MusicHttp.MAX_JSON).json();
        if(root.optInt("code",-1)!=0)throw new IOException();
        return root.getJSONObject("req_0");
    }
    private static JSONObject data(String module,String method,JSONObject params,MusicAccount account)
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
            if(p.optLong("tid")>0)lists.add(new CloudMusic.Playlist(QQ,p.getLong("tid"),p.optString("dirName"),p.optString("picUrl")));
        }
        return lists;
    }
    static List<Track> songs(int feed,long playlist,String query)throws IOException,JSONException {
        JSONArray rows;
        if(!query.isEmpty()){
            String url="https://c.y.qq.com/soso/fcgi-bin/client_search_cp?p=1&n=20&format=json"
                    +"&inCharset=utf-8&outCharset=utf-8&w="+Uri.encode(query);
            JSONObject root=MusicHttp.fetch(url,null,null,MusicHttp.MAX_JSON).json();
            if(root.optInt("code",-1)!=0)throw new IOException();
            rows=root.getJSONObject("data").getJSONObject("song").getJSONArray("list");
        }else if(playlist>0){
            rows=data("music.srfDissInfo.DissInfo","CgiGetDiss",new JSONObject().put("disstid",playlist)
                    .put("dirid",0).put("tag",true).put("song_begin",0).put("song_num",40)
                    .put("userinfo",true).put("orderlist",true),MusicAccount.current(QQ)).getJSONArray("songlist");
        }else{
            rows=data("musicToplist.ToplistInfoServer","GetDetail",new JSONObject().put("topid",CHARTS[feed])
                    .put("offset",0).put("num",40),MusicAccount.current(QQ)).getJSONArray("songInfoList");
        }
        Set<Long> seen=new HashSet<>();
        List<Track> songs=new ArrayList<>();
        for(int i=0;i<Math.min(40,rows.length());i++){
            JSONObject row=rows.getJSONObject(i),track=row.optJSONObject("track");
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
            songs.add(new Track(QQ,id,track.optString("name",track.optString("songname","未知歌曲")),
                    artist.length()==0?"未知歌手":artist.toString(),album==null?track.optString("albumname"):album.optString("name"),
                    track.optLong("interval")*1000,cover,mid,media.matches("[a-zA-Z0-9]{1,48}")?media:mid+mid,track.optInt("type")));
        }
        return songs;
    }
    static Map<Long,String> streams(List<Track> songs)throws IOException,JSONException {
        MusicAccount account=MusicAccount.current(QQ);
        JSONArray mids=new JSONArray(),types=new JSONArray(),files=new JSONArray();
        Map<String,Long> ids=new HashMap<>();
        for(Track song:songs){
            mids.put(song.mid);types.put(song.songType);files.put("M500"+song.mediaMid+".mp3");
            ids.put(song.mid,song.cloudId);
        }
        JSONObject reply=data("music.vkey.GetVkey","UrlGetVkey",new JSONObject().put("guid",String.valueOf(new Random().nextInt()&0xffffffffL))
                .put("uin",account==null?"0":account.uid).put("songmid",mids).put("songtype",types).put("filename",files)
                .put("ctx",0).put("loginflag",1).put("platform","20").put("xcdn",1),account);
        JSONArray servers=reply.optJSONArray("sip"),entries=reply.getJSONArray("midurlinfo");
        Map<Long,String> found=new HashMap<>();
        for(int i=0;i<entries.length();i++){
            JSONObject item=entries.getJSONObject(i);
            String path=item.optString("purl");
            Long id=ids.get(item.optString("songmid"));
            if(id==null || path.isEmpty() || item.optInt("result")!=0 || item.optBoolean("is_try") ||
                    item.optBoolean("is_preview") || item.optInt("is_try")!=0 || item.optInt("is_preview")!=0)continue;
            String url=QQ.media(path,true);
            if(servers!=null && path.startsWith("M500")){
                for(int j=0;j<servers.length() && url.isEmpty();j++)url=QQ.media(servers.optString(j)+path,true);
            }
            if(!url.isEmpty())found.put(id,url);
        }
        return found;
    }
    static Lyrics lyrics(Track song)throws IOException,JSONException {
        JSONObject result=data("music.musichallSong.PlayLyricInfo","GetPlayLyricInfo",
                new JSONObject().put("songID",song.cloudId).put("songMID",song.mid).put("qrc",0)
                        .put("trans",0).put("roma",0).put("crypt",0).put("lrc",1).put("type",0),MusicAccount.current(QQ));
        String lyric=result.optString("lyric");
        return Lyrics.parse(lyric.startsWith("[")||lyric.contains("\n")?lyric.getBytes(StandardCharsets.UTF_8):
                Base64.decode(lyric,Base64.DEFAULT));
    }
}
