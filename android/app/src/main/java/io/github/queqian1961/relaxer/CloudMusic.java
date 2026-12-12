package io.github.queqian1961.relaxer;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Public NetEase catalog. No user cookies, persistent media URLs or local library data. */
final class CloudMusic {
    private static final String API = "https://music.163.com/api/";
    private static final int LIMIT = 40;
    static final long HOT = 3778678, RISING = 19723756;

    static final class Playlist {
        final long id;
        final String name, cover;
        Playlist(JSONObject p) {
            id = p.optLong("id");
            name = p.optString("name");
            cover = cdn(p.optString("picUrl"));
        }
    }

    // Only accept the provider's HTTPS media hosts, even for legacy HTTP artwork fields.
    private static String cdn(String value) {
        if (value.startsWith("http://")) value = "https://" + value.substring(7);
        try {
            URL url = new URL(value);
            if ("https".equals(url.getProtocol()) && url.getPort() == -1 && url.getUserInfo() == null
                    && url.getHost().matches("[A-Za-z0-9-]+\\.music\\.126\\.net")
                    && value.indexOf('\\') == -1) return value;
        } catch (IOException ignored) {}
        return "";
    }

    private static byte[] request(String url, String form, int max) throws IOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        HttpsURLConnection conn = (HttpsURLConnection)new URL(url).openConnection();
        conn.setConnectTimeout(6500);
        conn.setReadTimeout(8500);
        conn.setUseCaches(false);
        conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("Referer", "https://music.163.com/");
        conn.setRequestProperty("User-Agent", "Relaxer/0.2.7 Android");
        try {
            if (form != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
                try (OutputStream out = conn.getOutputStream()) {
                    out.write(form.getBytes(StandardCharsets.UTF_8));
                }
            }
            if (conn.getResponseCode() != 200 || conn.getContentLengthLong() > max)
                throw new IOException("Provider unavailable");
            try (InputStream in = conn.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n=in.read(buf)) != -1) {
                    if (Thread.currentThread().isInterrupted() || out.size()+n>max)
                        throw new IOException("Request stopped");
                    out.write(buf,0,n);
                }
                return out.toByteArray();
            }
        } finally { conn.disconnect(); }
    }
    private static JSONObject json(String endpoint, String form) throws IOException, JSONException {
        JSONObject data = new JSONObject(new String(request(API+endpoint,form,4*1024*1024),StandardCharsets.UTF_8));
        if (data.optInt("code") != 200) throw new IOException("Catalog unavailable");
        return data;
    }

    static List<Playlist> featured() throws IOException, JSONException {
        JSONArray result=json("personalized/playlist?limit=10",null).getJSONArray("result");
        List<Playlist> albums=new ArrayList<>();
        for (int i=0;i<Math.min(10,result.length());i++) {
            Playlist p=new Playlist(result.getJSONObject(i));
            if (p.id>0 && !p.name.isEmpty()) albums.add(p);
        }
        return albums;
    }

    static List<Track> songs(long playlist, String query) throws IOException, JSONException {
        if (query.isEmpty()) return fetch(playlist, query, null);
        try {
            List<Track> results=fetch(playlist,query,"cloudsearch/pc");
            if (!results.isEmpty()) return results;
        } catch (JSONException | IOException unavailable) { /* Try the other public song search. */ }
        List<Track> results=fetch(playlist,query,"search/get");
        if(!results.isEmpty())fillArtwork(results);
        return results;
    }

    private static List<Track> fetch(long playlist, String query, String endpoint) throws IOException, JSONException {
        JSONArray data;
        SongQuery filter=query.isEmpty()?null:new SongQuery(query);
        if (!query.isEmpty()) {
            JSONObject result=json(endpoint,"s="+Uri.encode(query)+"&type=1&limit="+LIMIT+"&offset=0")
                    .getJSONObject("result");
            data=result.optJSONArray("songs");
            if (data==null && result.optInt("songCount",-1)==0) return Collections.emptyList();
        } else if (playlist>0) {
            data=json("v6/playlist/detail?id="+playlist+"&n="+LIMIT+"&s=0",null)
                    .getJSONObject("playlist").getJSONArray("tracks");
        } else data=json("personalized/newsong?limit=20",null).getJSONArray("result");
        if (data==null) throw new JSONException("Invalid response");
        List<Track> tracks=new ArrayList<>();
        Set<Long> seen=new HashSet<>();
        for(int i=0;i<Math.min(data.length(),LIMIT);i++){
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
                    s.optLong("dt",s.optLong("duration")), album==null?"":cdn(album.optString("picUrl"))));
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
                if(cover!=null) songs.set(i,new Track(t.cloudId,t.title,t.artist,t.album,t.duration,cover));
            }
        } catch(IOException | JSONException ignored) { /* Keep the search results without covers. */ }
    }

    // Authorize just the visible collection, not arbitrary tracks or downloaded audio.
    static Map<Long,String> streams(List<Track> tracks) throws IOException, JSONException {
        StringJoiner ids=new StringJoiner(",","[","]");
        for(Track t:tracks) if(t.cloudId>0) ids.add(String.valueOf(t.cloudId));
        JSONArray data=json("song/enhance/player/url/v1","ids="+Uri.encode(ids.toString())+
                "&level=standard&encodeType=aac").getJSONArray("data");
        Map<Long,String> found=new HashMap<>();
        for(int i=0;i<data.length();i++){
            JSONObject entry=data.getJSONObject(i);
            if(entry.optInt("code")!=200 || !entry.isNull("freeTrialInfo")) continue;
            String url=cdn(entry.optString("url"));
            if(!url.isEmpty()) found.put(entry.optLong("id"),url);
        }
        return found;
    }

    static Lyrics lyrics(long id) {
        try {
            JSONObject lrc=json("song/lyric?id="+id+"&lv=-1&tv=-1",null).optJSONObject("lrc");
            if(lrc!=null) return Lyrics.parse(lrc.optString("lyric").getBytes(StandardCharsets.UTF_8));
        } catch (IOException | JSONException | RuntimeException ignored) {}
        return Lyrics.parse(new byte[0]);
    }

    static Bitmap image(String path,int size) {
        if(cdn(path).isEmpty()) return null;
        try {
            byte[] bytes=request(path+(path.contains("?")?"&":"?")+"param="+size+"y"+size,null,2*1024*1024);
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
