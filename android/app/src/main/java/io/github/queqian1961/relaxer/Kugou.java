package io.github.queqian1961.relaxer;

import android.net.Uri;
import org.json.*;
import java.io.*;
import java.net.URL;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import static io.github.queqian1961.relaxer.MusicPlatform.KUGOU;

/** KuGou's public catalogue and platform-issued mobile player resources. */
final class Kugou {
    private Kugou(){}
    private static final String MOBILE="https://m.kugou.com", WEB="https://www.kugou.com";
    private static final int[] CHARTS={74534,8888,6666};
    private static final String HASH="[0-9A-Fa-f]{32}";

    private static MusicHttp.Reply get(String url)throws IOException{
        return MusicHttp.fetch(url,null,null,MusicHttp.MAX_JSON);
    }
    static String text(JSONObject o,String... keys){
        if(o!=null)for(String key:keys){
            if(o.isNull(key))continue;
            String value=o.optString(key).trim();
            if(!value.isEmpty() && !"null".equals(value))return value;
        }
        return "";
    }
    private static String hash(JSONObject o,String... keys){
        String value=text(o,keys);
        return value.matches(HASH)?value.toUpperCase(Locale.ROOT):"";
    }
    static String cover(String raw){
        return KUGOU.media(raw.replace("{size}","400")
                .replace("http://imge.kugou.com/","https://imgessl.kugou.com/"),false);
    }
    private static boolean yes(JSONObject o,String key){
        return o.optBoolean(key) || o.optInt(key)==1;
    }
    private static String clean(String s){
        return s.replaceAll("(?i)</?em>","").replace("&amp;","&").replace("&nbsp;"," ").trim();
    }
    private static String slug(JSONObject o){
        String id=text(o,"encode_album_audio_id");
        if(id.matches("[a-zA-Z0-9]{1,40}"))return id;
        String url=text(o,"song_url");
        if(!url.matches("https?://(?:www|m)\\.kugou\\.com/mixsong/[a-zA-Z0-9]{1,40}\\.html"))return "";
        return url.substring(url.lastIndexOf('/')+1,url.length()-5);
    }
    private static String variant(JSONObject row,JSONObject audio,int level,String... keys){
        for(JSONObject source:audio==row?new JSONObject[]{row}:new JSONObject[]{audio,row}){
            String direct=hash(source,keys);
            if(!direct.isEmpty())return direct;
            JSONArray alternatives=source.optJSONArray("relate_goods");
            for(int i=0;alternatives!=null && i<alternatives.length();i++){
                JSONObject choice=alternatives.optJSONObject(i);
                if(choice!=null && choice.optInt("level")==level)return hash(choice,"hash","FileHash","filehash");
            }
        }
        return "";
    }
    private static String artistNames(JSONObject row){
        for(String key:new String[]{"singerinfo","singer_info","singers","authors","artists","author_info"}){
            JSONObject single=row.optJSONObject(key);
            if(single!=null)return text(single,"name","author_name","singer_name");
            JSONArray singers=row.optJSONArray(key);
            if(singers==null)continue;
            Set<String> names=new LinkedHashSet<>();
            for(int i=0;i<singers.length();i++){
                String name=singers.optJSONObject(i)==null?singers.optString(i,""):
                        text(singers.optJSONObject(i),"name","author_name","singer_name");
                if(!name.isEmpty())names.add(name);
            }
            if(!names.isEmpty())return String.join(" / ",names);
        }
        return "";
    }
    static Track track(JSONObject o){
        if(o==null)return null;
        JSONObject audio=o.optJSONObject("audio_info"),albumInfo=o.optJSONObject("album_info");
        if(audio==null)audio=o;
        String id=hash(audio,"FileHash","hash","Hash","HASH","hash_128","audio_hash","filehash");
        if(id.isEmpty())id=hash(o,"hash","FileHash","filehash","fileHash","audio_hash","hash_128");
        if(id.isEmpty())return null;
        String title=clean(text(o,"SongName","songname","song_name","audio_name"));
        String artist=clean(text(o,"SingerName","singername","singer_name","author_name","h5_author_name"));
        String file=clean(text(o,"FileName","filename","name"));
        if(file.isEmpty())file=clean(text(audio,"audio_name","songname","name"));
        if(title.contains(" - ") && artist.isEmpty() && o.has("audio_name")){file=title;title="";}
        if(artist.isEmpty())artist=artistNames(o);
        int divider=file.indexOf(" - ");
        if(artist.isEmpty() && divider>0)artist=file.substring(0,divider).trim();
        if(title.isEmpty()){
            title=divider>0?file.substring(divider+3).trim():file;
            title=title.replaceFirst("(?i)\\.(mp3|flac|ogg|m4a|wav|aac|ape)$","").trim();
        }
        if(title.isEmpty())return null;
        JSONObject meta=o.optJSONObject("trans_param");
        String art=text(meta,"union_cover");
        if(art.isEmpty())art=text(o,"album_sizable_cover","AlbumImage","Image","imgurl");
        if(art.isEmpty())art=text(albumInfo,"cover","sizable_cover","album_sizable_cover");
        if(art.isEmpty())art=text(o,"cover","pic","album_img","sizable_cover");
        String album=text(o,"AlbumID","album_id"),name=text(o,"AlbumName","album_name","remark");
        if(name.isEmpty())name=text(albumInfo,"album_name","name");
        if(name.isEmpty())name=text(o.optJSONObject("albuminfo"),"name");
        long singer=o.optLong("author_id");
        JSONArray performers=o.optJSONArray("Singers");
        if(performers!=null && performers.optJSONObject(0)!=null)singer=performers.optJSONObject(0).optLong("id");
        String slug=slug(o);
        String recording=text(o,"album_audio_id","MixSongID","mixsongid","add_mixsongid");
        // Public hashes are stable media identifiers. Never store the expiring CDN address.
        String variants=(album.matches("[0-9]{1,20}")?album:"")+"|"+
                variant(o,audio,4,"HQFileHash","320hash","hash_320")+"|"+variant(o,audio,5,"SQFileHash","sqhash","hash_flac")+
                "|"+variant(o,audio,6,"ResFileHash","hash_high","hash_hires","reshash")+"|"+slug+"|"+singer+
                (recording.matches("[1-9][0-9]{0,19}")?"|"+recording:"");
        long ms=audio==o?o.optLong("timelength",o.optLong("TimeLength")):audio.optLong("duration");
        if(ms<=0)ms=o.optLong("timelen",o.optLong("duration_ms",o.optLong("durationMs")));
        if(ms<=0)ms=o.optLong("Duration",o.optLong("duration",o.optLong("time_length")))*1000L;
        if(ms<0 || ms>Integer.MAX_VALUE)ms=0;
        int privilege=o.optInt("Privilege",o.optInt("privilege"));
        JSONObject goods=o.optJSONObject("goods_info");
        boolean vip=goods!=null && goods.optInt("audio_pay_type")>0 || privilege==8 || o.optInt("feetype")!=0 || privilege==10 || privilege==11 || o.optInt("PayType",o.optInt("pay_type"))>0;
        return new Track(KUGOU,MusicPlatform.stableId(id),title,artist,name,
                ms,cover(art),id,variants,0).credits(album.matches("[1-9][0-9]{0,17}")?
                        new CatalogItem(CatalogItem.ALBUM,Long.parseLong(album),"",name,cover(art),artist):null,
                        Collections.emptyList(),text(o,"PublishTime","publish_time")).membership(vip).preview(yes(o,"is_preview") || yes(o,"is_free_part"));
    }
    static final class Imported {
        final String name;
        final List<Track> tracks;
        Imported(String name,List<Track> tracks){this.name=name;this.tracks=tracks;}
    }
    // Desktop OnlinePageCache saves normalized metadata. Only import the fields used to
    // rebuild a Track. Expiring media URLs and desktop account state do not belong here.
    static Imported readDesktop(InputStream source)throws IOException,JSONException{
        if(source==null)throw new IOException();
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        byte[] buffer=new byte[8192];
        for(int n;(n=source.read(buffer))!=-1;){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            if(bytes.size()+n>16*1024*1024)throw new IOException("Playlist too large");
            bytes.write(buffer,0,n);
        }
        JSONObject snapshot=new JSONObject(bytes.toString("UTF-8"));
        JSONObject list=snapshot.getJSONObject("playlist");
        if(!"kugou".equalsIgnoreCase(list.optString("provider")))throw new IOException();
        String name=text(list,"name");
        if(name.isEmpty() || Playlist.LIKED.equals(name))name="酷狗 · "+(name.isEmpty()?"桌面歌单":name);
        JSONArray rows=snapshot.getJSONArray("songs");
        LinkedHashMap<Long,Track> tracks=new LinkedHashMap<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);
            if(row==null || !"kugou".equalsIgnoreCase(row.optString("provider","kugou")))continue;
            JSONObject hashes=row.optJSONObject("kugouHashes");
            String id=hash(row,"id");
            if(id.isEmpty())id=hash(hashes,"standard");
            String title=text(row,"title");
            if(id.isEmpty() || title.isEmpty())continue;
            JSONObject normalized=new JSONObject().put("hash",id).put("song_name",title)
                    .put("singer_name",text(row,"artist")).put("album_name",text(row,"album"))
                    .put("timelength",row.optLong("duration")).put("album_id",text(row,"albumId")).put("album_audio_id",text(row,"audioId"))
                    .put("imgurl",text(row,"cover","thumbnail")).put("HQFileHash",hash(hashes,"exhigh"))
                    .put("SQFileHash",hash(hashes,"lossless")).put("ResFileHash",hash(hashes,"hires"));
            Track t=track(normalized);
            if(t!=null)tracks.putIfAbsent(t.id,t.membership(yes(row,"requiresSubscription")));
        }
        if(tracks.isEmpty())throw new IOException("No Kugou recordings");
        return new Imported(name,new ArrayList<>(tracks.values()));
    }
    // One recording can arrive without a share slug or HQ hash on some catalogue pages.
    static String mergeMedia(String known,String incoming){
        String[] old=known.split("\\|",-1),next=incoming.split("\\|",-1);
        if(next.length<6 || next.length>7)return known;
        if(old.length<6 || old.length>7)return incoming;
        for(int n=0;n<Math.min(next.length,old.length);n++)
            if(next[n].isEmpty() || "0".equals(next[n]))next[n]=old[n];
        if(next.length==6 && old.length==7)return String.join("|",next)+"|"+old[6];
        return String.join("|",next);
    }
    static List<Track> parse(JSONArray data){
        Map<Long,Track> rows=new LinkedHashMap<>();
        for(int i=0;data!=null && i<data.length();i++){
            Track t=track(data.optJSONObject(i));
            if(t!=null)rows.putIfAbsent(t.id,t);
        }
        return new ArrayList<>(rows.values());
    }
    private static JSONArray find(String kind,String query)throws IOException,JSONException{
        return find(kind,query,0);
    }
    static JSONArray find(String kind,String query,int pageIndex)throws IOException,JSONException{
        JSONObject reply=get("https://songsearch.kugou.com/"+kind+"?keyword="+Uri.encode(query)+
                "&page="+(pageIndex+1)+"&pagesize=50").json();
        if(reply.optInt("status")!=1)throw new CloudMusic.StreamError("酷狗搜索暂时不可用，请稍后重试");
        return reply.getJSONObject("data").getJSONArray("lists");
    }
    static List<Track> songs(int feed,long collection,String query)throws IOException,JSONException{
        return songs(feed,collection,query,0);
    }
    static List<Track> songs(int feed,long collection,String query,int pageIndex)throws IOException,JSONException{
        if(!query.isEmpty()){
            MusicShare ref=MusicShare.parse(query);
            String link=ref!=null && ref.provider==KUGOU && !ref.playlist?ref.key:"";
            if(link.isEmpty())return ref==null?parse(find("song_search_v2",query,pageIndex)):Collections.emptyList();
            JSONObject page=publicPlayer(link),info=page.getJSONObject("song_info").getJSONObject("data");
            JSONObject item=new JSONObject().put("hash",page.optString("hash")).put("filename",text(info,"fileName"))
                    .put("songname",text(info,"songName")).put("singername",text(info,"singerName","author_name"))
                    .put("album_id",page.optLong("album_id")).put("album_sizable_cover",text(info,"album_img"))
                    .put("duration",info.optLong("timeLength")).put("encode_album_audio_id",link)
                    .put("is_preview",yes(info,"audition_status")).put("privilege",info.optInt("privilege"));
            Track song=track(item);
            return song==null?Collections.emptyList():Collections.singletonList(song);
        }
        if(collection>0){
            // The public page embeds a JSON track list. Parse only that array, without running scripts.
            String html=get(WEB+"/yy/special/single/"+collection+".html").text();
            int marker=html.indexOf("var data=");
            if(marker<0)throw new CloudMusic.StreamError("酷狗未公开这张歌单，请在酷狗音乐中查看");
            Object rows=new JSONTokener(html.substring(marker+9)).nextValue();
            if(!(rows instanceof JSONArray))throw new IOException("Invalid public playlist");
            return parse((JSONArray)rows);
        }
        int chart=CHARTS[Math.max(0,Math.min(feed,CHARTS.length-1))];
        return parse(get(MOBILE+"/rank/info/"+chart+"&json=true").json().getJSONObject("songs").getJSONArray("list"));
    }
    static List<Track> daily()throws IOException,JSONException{
        return parse(get(MOBILE+"/?json=true").json().getJSONArray("data"));
    }
    private static CloudMusic.Playlist playlist(JSONObject o){
        if(o==null || o.optLong("specialid")<=0 || text(o,"specialname").isEmpty())return null;
        CloudMusic.Playlist p=new CloudMusic.Playlist(KUGOU,o.optLong("specialid"),clean(o.optString("specialname")),
                cover(text(o,"imgurl","img")));
        p.count=o.optInt("songcount",o.optInt("song_count",-1));
        return p;
    }
    static List<CloudMusic.Playlist> featured()throws IOException,JSONException{
        JSONArray rows=get(MOBILE+"/plist/index&json=true").json().getJSONObject("plist")
                .getJSONObject("list").getJSONArray("info");
        List<CloudMusic.Playlist> lists=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            CloudMusic.Playlist p=playlist(rows.optJSONObject(i));
            if(p!=null)lists.add(p);
        }
        return lists;
    }
    static List<CatalogItem> search(int type,String query,int pageIndex)throws IOException,JSONException{
        MusicShare shared=MusicShare.parse(query);
        if(shared!=null){
            if(type!=CatalogItem.LIST || !shared.playlist || shared.provider!=KUGOU)return Collections.emptyList();
            CloudMusic.Playlist list;
            if(shared.link.startsWith(MOBILE+"/plist/list/")){
                JSONObject data=get(shared.link+"?json=true").json().getJSONObject("info");
                list=playlist(data.optJSONObject("list"));
            }else{
                String html=get(shared.link).text(), marker="var specialInfo = ";
                int at=html.indexOf(marker);
                if(at<0)throw new CloudMusic.StreamError("酷狗未公开这张歌单");
                Object data=new JSONTokener(html.substring(at+marker.length())).nextValue();
                if(!(data instanceof JSONObject))throw new IOException();
                JSONObject info=(JSONObject)data;
                list=playlist(new JSONObject().put("specialid",info.optLong("id"))
                        .put("specialname",text(info,"name")).put("imgurl",text(info,"image")));
            }
            if(list==null)throw new CloudMusic.StreamError("酷狗未公开这张歌单");
            CatalogItem item=new CatalogItem(type,list.id,"",list.name,list.cover,list.count>=0?list.count+" 首":"酷狗公开歌单");
            item.count=list.count;
            return Collections.singletonList(item);
        }
        JSONArray rows=find(type==CatalogItem.LIST?"special_search":type==CatalogItem.ALBUM?
                "album_search":"song_search_v2",query,pageIndex);
        Map<Long,CatalogItem> found=new LinkedHashMap<>();
        for(int n=0;n<rows.length();n++){
            JSONObject o=rows.optJSONObject(n);
            if(o==null)continue;
            if(type==CatalogItem.LIST){
                CloudMusic.Playlist p=playlist(o);
                if(p==null)continue;
                String caption=(p.count>=0?p.count+" 首  ":"")+text(o,"nickname","username");
                CatalogItem item=new CatalogItem(type,p.id,"",p.name,p.cover,caption);
                item.count=p.count;
                found.putIfAbsent(item.id,item);
            }else if(type==CatalogItem.ALBUM){
                long id=o.optLong("albumid");
                if(id>0 && !text(o,"albumname").isEmpty())found.putIfAbsent(id,new CatalogItem(type,id,"",
                        clean(text(o,"albumname")),cover(text(o,"img")),clean(text(o,"singer"))).tracks(o.optInt("songcount",-1)).released(o.optString("publish_time")));
            }else{
                // The public song search identifies each credited performer, including duets.
                JSONArray credits=o.optJSONArray("Singers");
                for(int i=0;credits!=null && i<credits.length();i++){
                    JSONObject artist=credits.optJSONObject(i);
                    if(artist==null)continue;
                    long id=artist.optLong("id");
                    String name=clean(text(artist,"name"));
                    if(id<=0 || name.isEmpty())continue;
                    found.putIfAbsent(id,new CatalogItem(type,id,"",name,cover(text(artist,"img","avatar")),"酷狗音乐 · 歌手"));
                }
            }
        }
        List<CatalogItem> items=new ArrayList<>(found.values());
        if(type==CatalogItem.ARTIST)items.sort(Comparator.comparingInt(o->o.title.equalsIgnoreCase(query)?0:
                o.title.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))?1:2));
        return items;
    }
    private static JSONObject artist(long id)throws IOException,JSONException{
        // The mobile site redirects numeric artist IDs to a canonical slug on the same host.
        String prefix=MOBILE+"/singer/info/";
        URL url=new URL(prefix+id+"/?json=true");
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
        String location;
        try{
            c.setConnectTimeout(5000);c.setReadTimeout(6500);c.setUseCaches(false);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent","Relaxer/0.2.7 Android");
            int code=c.getResponseCode();
            if(code==200)return get(url.toString()).json();
            if(code!=301 && code!=302)throw new MusicHttp.HttpError(code);
            location=c.getHeaderField("Location");
        }finally{c.disconnect();}
        if(location==null || !location.startsWith(prefix) ||
                !location.substring(prefix.length()).matches("[0-9a-zA-Z]{1,40}/\\?json=true"))throw new IOException();
        return get(location).json();
    }
    static CatalogItem.Detail detail(CatalogItem item)throws IOException,JSONException{
        if(item.type==CatalogItem.ARTIST){
            JSONObject data=artist(item.id);
            return new CatalogItem.Detail(parse(data.getJSONObject("songs").getJSONArray("list")),
                    text(data.optJSONObject("info"),"intro","mix_intro"));
        }
        JSONArray rows=find("song_search_v2",item.title),matched=new JSONArray();
        for(int i=0;i<rows.length();i++){
            JSONObject o=rows.optJSONObject(i);
            if(o==null)continue;
            if(o.optLong("AlbumID")==item.id)matched.put(o);
            JSONArray group=o.optJSONArray("Grp");
            for(int j=0;group!=null && j<group.length();j++){
                JSONObject song=group.optJSONObject(j);
                if(song!=null && song.optLong("AlbumID")==item.id)matched.put(song);
            }
        }
        List<Track> tracks=parse(matched);
        if(tracks.isEmpty())throw new CloudMusic.StreamError("酷狗未公开这张专辑的曲目，请在酷狗音乐中查看");
        return new CatalogItem.Detail(tracks,item.subtitle+" · 公开曲目");
    }
    // OpenAPI identifies a recording by song_id. Resolve public media only for an exact
    // match and never substitute another recording with the same title.
    static Track publicRecording(Track t)throws IOException,JSONException{
        if(!t.mid.startsWith("kg:"))return t;
        JSONArray hits=find("song_search_v2",t.title+" "+t.artist);
        String id=t.mid.substring(3);
        for(int i=0;i<hits.length();i++){
            JSONObject row=hits.getJSONObject(i);
            boolean sameAlbum=!t.mediaMid.isEmpty() && !"0".equals(t.mediaMid) &&
                    t.mediaMid.equals(text(row,"AlbumID","album_id"));
            // SongID can be shared by studio and live versions. It needs an album match.
            if(!id.equals(text(row,"Audioid","AudioID","audio_id")) &&
                    !id.equals(text(row,"MixSongID")) &&
                    !(sameAlbum && id.equals(text(row,"SongID","song_id"))))continue;
            Track match=track(row);
            if(match!=null && t.title.equalsIgnoreCase(match.title) &&
                    (t.artist.isEmpty() || t.artist.equalsIgnoreCase(match.artist)) &&
                    (sameAlbum || t.album.isEmpty() || t.album.equalsIgnoreCase(match.album)) &&
                    (t.duration<=0 || match.duration<=0 || Math.abs(t.duration-match.duration)<=2500))return match;
        }
        throw new CloudMusic.StreamError("酷狗未提供这条录音的可用播放资源");
    }
    static Lyrics lyrics(Track t)throws IOException{
        if(t.mid.startsWith("kg:"))try{t=publicRecording(t);}catch(JSONException ignored){return Lyrics.parse(null);}
        if(!t.mid.matches(HASH))return Lyrics.parse(null);
        byte[] data=MusicHttp.fetch(MOBILE+"/app/i/krc.php?cmd=100&keyword="+Uri.encode(t.artist+" - "+t.title)+
                "&hash="+t.mid+"&timelength="+t.duration+"&d=0",null,null,512*1024).bytes;
        Lyrics parsed=Lyrics.parse(data);
        return parsed.timed?parsed:Lyrics.parse(null);
    }
    private static JSONObject publicPlayer(String slug)throws IOException,JSONException{
        if(!slug.matches("[a-zA-Z0-9]{1,40}"))throw new IOException("Invalid KuGou song link");
        String page=get(MOBILE+"/mixsong/"+slug+".html").text();
        String marker="var phpParam = ";
        int at=page.indexOf(marker);
        if(at<0)throw new CloudMusic.StreamError("此歌曲暂未提供公开试听");
        Object data=new JSONTokener(page.substring(at+marker.length())).nextValue();
        if(!(data instanceof JSONObject))throw new IOException("Invalid song information");
        return (JSONObject)data;
    }
    private static String songPage(Track t,long singer)throws IOException,JSONException{
        // Only associate a public track URL with the exact recording, never a similarly named cover.
        JSONArray list=artist(singer).getJSONObject("songs").getJSONArray("list");
        for(int i=0;i<list.length();i++){
            JSONObject item=list.optJSONObject(i);
            if(item!=null && hash(item.optJSONObject("audio_info"),"hash").equalsIgnoreCase(t.mid))return slug(item);
        }
        return "";
    }
    static Quality.Source source(Track song,JSONObject reply,boolean download){
        boolean trial=reply.optInt("status")==2 || yes(reply,"audition_status") || yes(reply,"is_free_part")
                || yes(reply,"is_preview") || yes(reply,"is_try");
        String url=KUGOU.media(text(reply,"url","play_url"),true);
        String downloadUrl=KUGOU.media(text(reply,"download_url"),true);
        boolean explicit=yes(reply,"can_download") || yes(reply,"allow_download") || !downloadUrl.isEmpty();
        boolean denied=reply.has("can_download") && !yes(reply,"can_download")
                || reply.has("allow_download") && !yes(reply,"allow_download");
        long ms=reply.optLong("timeLength")*1000L;
        boolean shortFile=ms>0 && song.duration-ms>Math.max(3000,song.duration/10);
        JSONObject meta=reply.optJSONObject("trans_param");
        JSONObject offset=reply.optJSONObject("hash_offset");
        if(offset==null && meta!=null)offset=meta.optJSONObject("hash_offset");
        trial|=shortFile || !yes(reply,"is_full_audio") && !text(offset,"clip_hash").isEmpty();
        boolean export=download && !trial && !denied && !downloadUrl.isEmpty();
        if(export)url=downloadUrl;
        else if(url.isEmpty() || reply.optInt("status",1)==0){
            url=KUGOU.media(text(reply,"preview_url","trial_url","free_part_url"),true);
            if(url.isEmpty())return null;
            trial=true;
        }
        String format=text(reply,"extName","extname").toLowerCase(Locale.ROOT);
        if(!format.isEmpty() && !format.matches("mp3|aac|m4a|flac|ogg|opus|wav"))return null;
        int rate=reply.optInt("bitRate",reply.optInt("bitrate"));
        if(rate>10000)rate/=1000;
        int level="flac".equals(format)?(yes(reply,"is_hires")?3:2):rate>=256?1:0;
        // hash_offset can also be present on a full track. Apply its window to auditions only.
        long start=offset==null?0:Math.max(0,offset.optLong("start_ms"));
        long end=offset==null?0:offset.optLong("end_ms");
        long length=end>start?end-start:shortFile?ms:0;
        boolean allowed=!trial && explicit && !denied;
        return new Quality.Source(url,level,trial,allowed,start,length).reported(level,rate);
    }
    private static Quality.Source forPurpose(Quality.Source result,boolean download)throws IOException{
        if(download && (result==null || !result.downloadable)){
            if(result!=null && result.preview)throw new CloudMusic.StreamError("酷狗只提供试听片段，无法下载完整歌曲");
            throw new CloudMusic.StreamError("酷狗未授权此曲下载，请在酷狗音乐中查看下载权限");
        }
        if(result==null)throw new CloudMusic.StreamError("酷狗未提供可播放的完整或试听音源，请在酷狗音乐中查看");
        return result;
    }
    static Quality.Source resolve(Track t,int ceiling,boolean download)throws IOException,JSONException{
        if(t.mid.startsWith("kg:"))t=publicRecording(t);
        if(t.platform!=KUGOU || !t.mid.matches(HASH))throw new CloudMusic.StreamError("缺少酷狗歌曲标识");
        String[] fields=t.mediaMid.split("\\|",-1);
        String album=fields[0].matches("[0-9]{1,20}")?"&album_id="+fields[0]:"";
        String slug=fields.length>4?fields[4]:"";
        Quality.Source fallback=null;
        IOException last=null;
        MusicAccount account=KugouApi.desktop()?MusicAccount.current(KUGOU):null;
        if(account!=null){
            for(int q=Math.min(3,ceiling);q>=0;q--){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                String h=q>0 && fields.length>q && fields[q].matches(HASH)?fields[q]:t.mid;
                try{
                    Quality.Source src=KugouDesktop.audio(account,t,h,fields,q,download);
                    if(src==null || src.level>ceiling)continue;
                    if(!src.preview && (!download || src.downloadable))return src;
                    if(fallback==null || fallback.preview && !src.preview)fallback=src;
                }catch(IOException|JSONException unavailable){
                    if(Thread.currentThread().isInterrupted() || account!=MusicAccount.current(KUGOU))throw new InterruptedIOException();
                    break;
                }
            }
        }
        Set<String> tried=new HashSet<>();
        for(int q=Math.min(3,ceiling);q>=0;q--){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            String h=q==0?t.mid:fields.length>q?fields[q]:"";
            if(!h.matches(HASH) || !tried.add(h))continue;
            Quality.Source src;
            try{
                JSONObject info=get(MOBILE+"/app/i/getSongInfo.php?cmd=playInfo&hash="+h+album).json();
                src=source(t,info,download);
            }catch(IOException|JSONException unavailable){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                last=new IOException("酷狗音源请求失败",unavailable);
                continue;
            }
            if(src==null || src.level>ceiling)continue;
            if(!src.preview && (!download || src.downloadable))return src;
            if(fallback==null || fallback.preview && !src.preview)fallback=src;
        }
        if(fallback==null || download && !fallback.downloadable || fallback.preview && !slug.isEmpty())try{
            if(slug.isEmpty() && fields.length>5 && fields[5].matches("[1-9][0-9]{0,15}"))
                slug=songPage(t,Long.parseLong(fields[5]));
            if(!slug.isEmpty()){
                JSONObject page=publicPlayer(slug);
                if(t.mid.equalsIgnoreCase(page.optString("hash"))){
                    JSONObject info=page.getJSONObject("song_info").getJSONObject("data");
                    Quality.Source src=source(t,info,download);
                    if(src!=null && src.level<=ceiling && (fallback==null || src.downloadable ||
                            fallback.preview && !src.preview))fallback=src;
                }
            }
        }catch(IOException|JSONException unavailable){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            if(fallback==null && !(unavailable instanceof CloudMusic.StreamError))throw unavailable;
        }
        if(fallback==null && last!=null)throw last;
        return forPurpose(fallback,download);
    }
    static void fixtures()throws Exception{
        String id="0123456789ABCDEF0123456789ABCDEF";
        Track t=track(new JSONObject().put("FileHash",id).put("FileName","甲 - 乙")
                .put("Duration",258).put("AlbumID",456).put("Image","http://imge.kugou.com/art/{size}/img.jpg"));
        if(t==null || !t.title.equals("乙") || !t.artist.equals("甲") || t.duration!=258000 ||
                !t.artworkUrl.equals("https://imgessl.kugou.com/art/400/img.jpg"))throw new AssertionError("KG metadata");
        JSONObject nested=new JSONObject().put("audio_name","乙").put("author_name","甲")
                .put("audio_info",new JSONObject().put("hash",id.toLowerCase(Locale.ROOT)).put("duration",258025));
        Track same=track(nested);
        if(same==null || same.id!=t.id || same.duration!=258025)throw new AssertionError("KG stable ID");
        JSONObject clip=new JSONObject().put("start_ms",61200).put("end_ms",121200);
        JSONObject reply=new JSONObject().put("status",1).put("url","https://sharefs.kugou.com/song.mp3")
                .put("timeLength",258).put("trans_param",new JSONObject().put("hash_offset",clip));
        Quality.Source full=source(t,reply,false);
        if(full==null || full.preview || full.downloadable || full.previewStartMs!=0)throw new AssertionError("KG playback rights");
        reply.put("audition_status",1).put("can_download",true);
        Quality.Source sample=source(t,reply,false);
        if(!sample.preview || sample.downloadable || sample.previewStartMs!=61200 ||
                sample.previewDurationMs!=60000)throw new AssertionError("KG audition");
        try{forPurpose(sample,true);throw new AssertionError("KG trial download");}
        catch(CloudMusic.StreamError expected){ /* Preview remains playback-only. */ }
        reply.put("audition_status",0).put("timeLength",60);
        if(!source(t,reply,false).preview)throw new AssertionError("KG implicit preview");
        reply.put("timeLength",258);
        if(!source(t,reply,true).downloadable)throw new AssertionError("KG authorized download");
        reply.put("url","https://invalid.example/song.mp3");
        if(source(t,reply,false)!=null)throw new AssertionError("KG invalid media");
        reply.put("download_url","https://sharefs.kugou.com/export.mp3").remove("url");
        if(!source(t,reply,true).downloadable || source(t,reply,false)!=null)throw new AssertionError("KG export only");
        reply.put("allow_download",false);
        if(source(t,reply,true)!=null)throw new AssertionError("KG denied export");
        clip.put("clip_hash",id);
        reply.put("url","https://sharefs.kugou.com/play.mp3");
        if(!source(t,reply,false).preview || source(t,reply.put("is_full_audio",true),false).preview)
            throw new AssertionError("KG clip flag");
        if(!mergeMedia("123|hash|||slug|14","0||flac|||0").equals("123|hash|flac||slug|14"))
            throw new AssertionError("KG merged recording");
    }
}
