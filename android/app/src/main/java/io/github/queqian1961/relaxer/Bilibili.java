package io.github.queqian1961.relaxer;

import android.net.Uri;
import android.content.Context;
import org.json.*;
import java.io.*;
import java.util.*;
import static io.github.queqian1961.relaxer.MusicPlatform.BILIBILI;

/** As on desktop, BV identifies a video, cid selects its stream, page controls ordering. */
final class Bilibili {
    static final String API="https://api.bilibili.com/x/";
    static final String QR="https://passport.bilibili.com/x/passport-login/web/qrcode/";
    static final String SITE="https://www.bilibili.com/";
    static Map<String,String> headers(){
        Map<String,String> h=new HashMap<>();
        h.put("Referer",SITE);h.put("User-Agent","Mozilla/5.0");return h;
    }
    private static MusicHttp.Reply request(String path,MusicAccount account)throws IOException{
        return MusicHttp.fetch(API+path,null,account==null?null:account.cookies(),MusicHttp.MAX_JSON);
    }
    static JSONObject nav(MusicAccount account)throws IOException,JSONException{
        JSONObject root=request("web-interface/nav",account).json();
        if(root.optInt("code")==-101)return new JSONObject();
        return data(root);
    }
    static String bv(String input){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?<![a-zA-Z0-9])BV[a-zA-Z0-9]{10}(?![a-zA-Z0-9])").matcher(input);
        return m.find()?m.group():"";
    }
    static String searchPage(String text,boolean users){
        return "https://search.bilibili.com/"+(users?"upuser":"video")+"?keyword="+Uri.encode(text);
    }
    private static JSONObject get(String path)throws IOException,JSONException{
        return data(request(path,MusicAccount.current(BILIBILI)).json());
    }
    private static final String VERIFY="哔哩哔哩要求验证";
    static boolean needsVerification(IOException error){
        return error instanceof MusicHttp.HttpError && ((MusicHttp.HttpError)error).status==412
                || error instanceof CloudMusic.StreamError && VERIFY.equals(error.getMessage());
    }
    static boolean signatureRejected(JSONObject root){
        int code=root.optInt("code",-1);
        if(code==-3)return true;
        if(code!=-403 && code!=-400)return false;
        String message=root.optString("message",root.optString("msg")).toLowerCase(Locale.ROOT);
        return message.contains("签名") || message.contains("signature") || message.contains("wbi sign");
    }
    private static JSONObject data(JSONObject root)throws IOException,JSONException{
        int code=root.optInt("code",-1);
        if(signatureRejected(root))throw new CloudMusic.StreamError("哔哩哔哩未通过请求签名校验，请稍后重试");
        if(code==-352 || code==-412)throw new CloudMusic.StreamError(VERIFY);
        if(code!=0)throw new CloudMusic.StreamError(code==-101?"请先登录哔哩哔哩":"哔哩哔哩暂时无法提供内容（"+code+"）");
        JSONObject data=root.getJSONObject("data");
        if(data.has("v_voucher"))throw new CloudMusic.StreamError(VERIFY);
        return data;
    }
    private static String imageName(String url){
        String file=Uri.parse(url).getLastPathSegment();
        if(file==null)return "";
        int extension=file.lastIndexOf('.');
        return extension<0?file:file.substring(0,extension);
    }
    // Public WBI query format, shared with BilibiliBridge::signedUrl.
    private static final int[] ORDER={46,47,18,2,53,8,23,32,15,50,10,31,58,3,45,35,27,43,5,49,33,9,42,19,29,28,14,39,12,38,41,13};
    static String signedQuery(String names,long seconds,String... pairs)throws IOException{
        if(names.length()!=64 || pairs.length%2!=0)throw new IOException("Invalid WBI inputs");
        StringBuilder mix=new StringBuilder(32);
        for(int index:ORDER)mix.append(names.charAt(index));
        TreeMap<String,String> fields=new TreeMap<>();
        for(int i=0;i<pairs.length;i+=2)fields.put(pairs[i],pairs[i+1]);
        fields.put("wts",Long.toString(seconds));
        StringJoiner args=new StringJoiner("&");
        for(Map.Entry<String,String> e:fields.entrySet())
            args.add(Uri.encode(e.getKey())+"="+Uri.encode(e.getValue().replaceAll("[!'()*]","")));
        String encoded=args.toString();
        try{
            byte[] digest=java.security.MessageDigest.getInstance("MD5").digest(
                    (encoded+mix).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder value=new StringBuilder(32);
            for(byte b:digest)value.append(Character.forDigit((b>>>4)&15,16)).append(Character.forDigit(b&15,16));
            return encoded+"&w_rid="+value;
        }catch(java.security.NoSuchAlgorithmException invalid){throw new IOException(invalid);}
    }

    interface Transport { MusicHttp.Reply load(String path)throws IOException; }
    static final class Signer {
        private static final class Key {
            final String names,uid;
            final long received,date;
            Key(String names,String uid,long date){
                this.names=names;this.uid=uid;
                received=android.os.SystemClock.elapsedRealtime();
                this.date=date>0?date:System.currentTimeMillis();
            }
            long age(){return android.os.SystemClock.elapsedRealtime()-received;}
        }
        private Key cached;
        private synchronized Key key(Transport transport,String uid)throws IOException,JSONException{
            if(cached!=null && cached.uid.equals(uid) && cached.age()<3600000)return cached;
            MusicHttp.Reply nav=transport.load("web-interface/nav");
            JSONObject root=nav.json();
            // Guest nav returns -101 with public image keys. It cannot verify a login.
            JSONObject info=root.optInt("code")==-101?root.getJSONObject("data"):data(root);
            JSONObject img=info.getJSONObject("wbi_img");
            String names=imageName(img.getString("img_url"))+imageName(img.getString("sub_url"));
            if(names.length()!=64)throw new IOException("Invalid WBI key length");
            return cached=new Key(names,uid,nav.serverDateMs);
        }
        JSONObject query(Transport transport,String uid,String path,String... pairs)throws IOException,JSONException{
            for(int attempt=0;;attempt++){
                Key current=key(transport,uid);
                // Sign after fetching nav, using its HTTPS Date and monotonic elapsed time.
                String args=signedQuery(current.names,(current.date+current.age())/1000,pairs);
                JSONObject root=transport.load(path+"?"+args).json();
                if(!signatureRejected(root))return data(root);
                // A concurrent request may already have replaced this exact key.
                synchronized(this){if(cached==current)cached=null;}
                if(attempt>0)return data(root);
            }
        }
    }
    private static final Signer SIGNER=new Signer();
    private static JSONObject query(String path,String... pairs)throws IOException,JSONException{
        MusicAccount account=MusicAccount.current(BILIBILI);
        return SIGNER.query(url->request(url,account),account==null?"":account.uid,path,pairs);
    }
    static String folderCover(JSONObject data){
        JSONObject info=data.optJSONObject("info");
        String cover=info==null?"":BILIBILI.media(info.optString("cover"),false);
        JSONArray videos=data.optJSONArray("medias");
        for(int i=0;cover.isEmpty() && videos!=null && i<videos.length();i++){
            JSONObject item=videos.optJSONObject(i);
            if(item!=null)cover=BILIBILI.media(item.optString("cover"),false);
        }
        return cover;
    }
    static String folderCover(long id)throws IOException,JSONException{
        return folderCover(get("v3/fav/resource/list?media_id="+id+"&pn=1&ps=1&order=mtime&platform=web"));
    }
    static int size(long id)throws IOException,JSONException{
        return get("v3/fav/resource/list?media_id="+id+"&pn=1&ps=1&platform=web").getJSONObject("info").optInt("media_count",-1);
    }
    static List<CloudMusic.Playlist> folders(MusicAccount account)throws IOException,JSONException{
        List<CloudMusic.Playlist> result=new ArrayList<>();
        // Bind the folder owner and the request session to the same account snapshot.
        JSONArray rows=data(request("v3/fav/folder/created/list-all?up_mid="+account.uid,account).json()).optJSONArray("list");
        for(int i=0;rows!=null && i<rows.length();i++){
            JSONObject item=rows.getJSONObject(i);
            if(item.optLong("id")<=0)continue;
            CloudMusic.Playlist list=new CloudMusic.Playlist(BILIBILI,item.getLong("id"),item.optString("title"),item.optString("cover"));
            list.count=item.optInt("media_count",-1);
            result.add(list);
        }
        return result;
    }
    private static JSONObject search(String kind,String text,int pageIndex)throws IOException,JSONException{
        return query("web-interface/wbi/search/type","search_type",kind,"keyword",text,"page",""+(pageIndex+1),"page_size","20",
                "order","totalrank","platform","pc","device","mac","highlight","1","single_column","0","from_spmid","333.337","__refresh__","true");
    }
    private static String plain(String text){
        return android.text.Html.fromHtml(text,android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim();
    }
    static List<CatalogItem> users(String text)throws IOException,JSONException{
        return users(text,0);
    }
    static List<CatalogItem> users(String text,int pageIndex)throws IOException,JSONException{
        if(text.matches("(?i)(UID\\s*)?[1-9][0-9]{0,16}")){
            String id=text.replaceAll("[^0-9]","");
            return Collections.singletonList(new CatalogItem(CatalogItem.ARTIST,Long.parseLong(id),"","UID "+id,"","查看投稿"));
        }
        JSONArray rows=search("bili_user",text,pageIndex).optJSONArray("result");
        List<CatalogItem> items=new ArrayList<>();
        for(int i=0;rows!=null && i<rows.length();i++){
            JSONObject o=rows.getJSONObject(i);
            if(o.optLong("mid")>0)items.add(new CatalogItem(CatalogItem.ARTIST,o.getLong("mid"),"",plain(o.optString("uname")),
                    BILIBILI.media(o.optString("upic",o.optString("uface")),false),o.optInt("videos")+" 个视频 · "+o.optLong("fans")+" 粉丝"));
        }
        return items;
    }
    static List<Track> uploads(long mid)throws IOException,JSONException{
        return videos(query("space/wbi/arc/search","mid",""+mid,"pn","1","ps","20","order","pubdate")
                .getJSONObject("list").optJSONArray("vlist"));
    }
    static List<Track> homeVideos(Transport publicFeed)throws IOException,JSONException{
        // The public charts need no account. Only the favorites rail needs a login.
        try{
            List<Track> items=videos(data(publicFeed.load("web-interface/popular?pn=1&ps=30").json()).optJSONArray("list"));
            if(!items.isEmpty())return items;
        }catch(IOException | JSONException unavailable){
            if(!MusicHttp.transientHomeFailure(unavailable) || Thread.currentThread().isInterrupted())throw unavailable;
        }
        return videos(data(publicFeed.load("web-interface/ranking/v2?rid=3&type=all").json()).optJSONArray("list"));
    }
    // Only public metadata is shared across sign-in transitions. Private lists never enter this snapshot.
    private static List<Track> publicVideos=Collections.emptyList();
    private static long refreshedAt;
    static synchronized List<Track> recentVideos(){
        return android.os.SystemClock.elapsedRealtime()-refreshedAt<3600000?publicVideos:Collections.emptyList();
    }
    static List<Track> homeVideos()throws IOException,JSONException{
        List<Track> videos=homeVideos(path->request(path,null));
        if(!videos.isEmpty())synchronized(Bilibili.class){
            publicVideos=Collections.unmodifiableList(new ArrayList<>(videos));
            refreshedAt=android.os.SystemClock.elapsedRealtime();
        }
        return videos;
    }
    static List<Track> songs(int feed,long folder,String text)throws IOException,JSONException{
        return songs(feed,folder,text,0);
    }
    static List<Track> songs(int feed,long folder,String text,int pageIndex)throws IOException,JSONException{
        if(!text.isEmpty()){
            String id=bv(text);
            if(!id.isEmpty())return videos(new JSONArray().put(get("web-interface/view?bvid="+id)));
            return videos(search("video",text,pageIndex).optJSONArray("result"));
        }
        if(folder>0){
            Map<Long,Track> all=new LinkedHashMap<>();
            for(int page=1;page<=500;page++){
                JSONObject data=get("v3/fav/resource/list?media_id="+folder+"&pn="+page+"&ps=20&platform=web");
                JSONArray media=data.optJSONArray("medias");
                if(media==null || media.length()==0)break;
                for(Track t:videos(media))all.put(t.id,t);
                if(!data.optBoolean("has_more"))break;
            }
            return new ArrayList<>(all.values());
        }
        if(feed==0)return videos(get("web-interface/popular?pn=1&ps=30").optJSONArray("list"));
        return videos(get("web-interface/ranking/v2?rid="+(feed==1?3:0)+"&type=all").optJSONArray("list"));
    }
    private static long seconds(String s){
        try{
            long total=0;
            for(String n:s.split(":"))total=total*60+Integer.parseInt(n);
            return Math.max(0,total);
        }catch(NumberFormatException invalid){return 0;}
    }
    static List<Track> videos(JSONArray rows)throws JSONException{
        List<Track> items=new ArrayList<>();
        Set<Long> seen=new HashSet<>();
        for(int i=0;rows!=null && i<rows.length();i++){
            JSONObject o=rows.optJSONObject(i);if(o==null)continue;
            long aid=o.optLong("aid",o.optLong("id"));
            String bv=o.optString("bvid",o.optString("bv_id"));
            if(aid<=0 || aid>=(MusicPlatform.KUGOU.base-BILIBILI.base)/1024 || !bv.matches("BV[a-zA-Z0-9]{10}") || !seen.add(aid))continue;
            JSONObject author=o.optJSONObject("upper");if(author==null)author=o.optJSONObject("owner");
            String artist=author==null?o.optString("author"):author.optString("name");
            String art=BILIBILI.media(o.optString("pic",o.optString("cover")),false);
            items.add(new Track(BILIBILI,aid*1024,plain(o.optString("title")),artist,"",1000*seconds(o.optString("duration",o.optString("length"))),
                    art,bv,"",1));
        }
        return items;
    }
    static String historyArtwork(Track video)throws IOException,JSONException{
        if(!video.mid.matches("BV[a-zA-Z0-9]{10}"))return "";
        JSONObject data=get("web-interface/view?bvid="+video.mid);
        if(data.optLong("aid")!=video.cloudId/1024||!video.mid.equals(data.optString("bvid")))return "";
        return BILIBILI.media(data.optString("pic"),false);
    }
    static List<Track> parts(Track video)throws IOException,JSONException{
        if(!video.isBili() || !video.mid.matches("BV[a-zA-Z0-9]{10}"))throw new IOException();
        return parts(video,get("web-interface/view?bvid="+video.mid));
    }
    static List<Track> parts(Track video,JSONObject data)throws JSONException,IOException{
        long aid=video.cloudId/1024;
        if(data.optLong("aid")!=aid || !data.optString("bvid").equals(video.mid))throw new IOException();
        List<Track> result=new ArrayList<>();
        String title=data.optString("title",video.title);
        JSONArray pages=data.getJSONArray("pages");
        for(int i=0;i<pages.length();i++){
            JSONObject page=pages.getJSONObject(i);
            int n=page.optInt("page",i+1);
            if(n<=0 || n>1024 || page.optLong("cid")<=0)continue;
            String art=pages.length()>1?BILIBILI.media(page.optString("first_frame"),false):"";
            String name=pages.length()>1?"P"+n+" · "+page.optString("part",title):title;
            result.add(new Track(BILIBILI,aid*1024+n-1,name,video.artist,pages.length()>1?title:"",
                    1000*page.optLong("duration"),art.isEmpty()?video.artworkUrl:art,
                    video.mid,page.getString("cid"),n));
        }
        if(result.isEmpty())throw new IOException();
        return result;
    }
    static List<Track> filterParts(List<Track> parts,String input){
        String query=input.trim().toLowerCase(Locale.ROOT);
        if(query.isEmpty())return parts;
        boolean page=query.matches("p\\s*[0-9]+");
        String number=page?query.substring(1).trim().replaceFirst("^0+(?!$)",""):query;
        List<Track> result=new ArrayList<>();
        for(Track item:parts){
            if(page?Integer.toString(item.songType).equals(number):
                    item.title.toLowerCase(Locale.ROOT).contains(query))result.add(item);
        }
        return result;
    }
    private static List<String> mirrors(JSONObject stream){
        List<String> urls=new ArrayList<>();
        if(stream==null)return urls;
        String primary=BILIBILI.media(stream.optString("baseUrl",stream.optString("base_url",stream.optString("url"))),true);
        if(!primary.isEmpty())urls.add(primary);
        JSONArray alternatives=stream.optJSONArray("backupUrl");
        if(alternatives==null)alternatives=stream.optJSONArray("backup_url");
        for(int i=0;alternatives!=null && i<alternatives.length();i++){
            String u=BILIBILI.media(alternatives.optString(i),true);
            if(!u.isEmpty() && !urls.contains(u))urls.add(u);
        }
        urls.sort(Comparator.comparingInt(u->Uri.parse(u).getHost().startsWith("upos-")?0:1));
        return urls;
    }
    // Accept a regional CDN only as the destination of a provider media redirect.
    // Never forward account headers, and return the verified final URL to range readers.
    static boolean resolvedMedia(String url){
        if(url==null || !url.startsWith("https://"))return false;
        if(!BILIBILI.media(url,true).isEmpty())return true;
        try{
            java.net.URI target=java.net.URI.create(url);
            String host=target.getHost();
            return target.getUserInfo()==null && target.getPort()==-1 && target.getFragment()==null
                    && host!=null && host.matches("zz[0-9]+[.]yirujs[.]com");
        }catch(IllegalArgumentException malformed){return false;}
    }
    private static String available(String address)throws IOException{
        for(int redirects=0;redirects<=2 && resolvedMedia(address);redirects++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            javax.net.ssl.HttpsURLConnection conn=(javax.net.ssl.HttpsURLConnection)new java.net.URL(address).openConnection();
            try{
                conn.setUseCaches(false);conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(2600);conn.setReadTimeout(2600);
                for(Map.Entry<String,String> h:headers().entrySet())conn.setRequestProperty(h.getKey(),h.getValue());
                conn.setRequestProperty("Range","bytes=0-63");
                int code=conn.getResponseCode();
                if(code==301 || code==302 || code==303 || code==307 || code==308){
                    String location=conn.getHeaderField("Location");
                    if(location==null)return null;
                    address=new java.net.URL(conn.getURL(),location).toExternalForm();
                    continue;
                }
                if(code!=206 && code!=200)return null;
                try(InputStream in=conn.getInputStream()){return in.read()!=-1?address:null;}
            }finally{conn.disconnect();}
        }
        return null;
    }
    // DASH may omit tiers or offer multiple codecs and CDNs for the same tier.
    private static int audioTier(JSONObject stream){
        int id=stream.optInt("id");
        if(id==30251)return 3;
        if(id==30280)return 2;
        if(id==30232)return 1;
        if(id==30216)return 0;
        long bits=stream.optLong("bandwidth");
        if(bits<1000)bits*=1000;
        return bits<=96000?0:bits<=160000?1:2;
    }
    static List<Quality.Source> candidates(JSONObject dash,int ceiling,boolean video){
        TreeMap<Integer,List<String>> byLevel=new TreeMap<>(Collections.reverseOrder());
        Map<String,Integer> bandwidth=new HashMap<>();
        JSONArray streams=dash.optJSONArray(video?"video":"audio");
        for(int i=0;streams!=null && i<streams.length();i++){
            JSONObject s=streams.optJSONObject(i);if(s==null)continue;
            int level=video?s.optInt("id"):audioTier(s);
            if(level>ceiling || video && level<16)continue;
            List<String> urls=byLevel.computeIfAbsent(level,k->new ArrayList<>());
            List<String> addresses=mirrors(s);
            if(!video)for(String url:addresses)bandwidth.put(url,AudioProfile.kbps(s.optLong("bandwidth")));
            // Prefer AVC at equal resolution, retain HEVC/AV1 as alternatives.
            if(video && s.optInt("codecid")==7)urls.addAll(0,addresses);else urls.addAll(addresses);
        }
        if(!video && ceiling>=4 && dash.optJSONObject("dolby")!=null){
            JSONArray dolby=dash.optJSONObject("dolby").optJSONArray("audio");
            for(int i=0;dolby!=null && i<dolby.length();i++){
                JSONObject audio=dolby.optJSONObject(i);if(audio==null)continue;
                for(String url:mirrors(audio)){
                    bandwidth.put(url,AudioProfile.kbps(audio.optLong("bandwidth")));
                    byLevel.computeIfAbsent(4,k->new ArrayList<>()).add(url);
                }
            }
        }
        if(!video && ceiling>=3 && dash.optJSONObject("flac")!=null){
            JSONObject flac=dash.optJSONObject("flac").optJSONObject("audio");
            if(flac!=null){
                List<String> lossless=mirrors(flac);
                for(String url:lossless)bandwidth.put(url,AudioProfile.kbps(flac.optLong("bandwidth")));
                byLevel.computeIfAbsent(3,k->new ArrayList<>()).addAll(0,lossless);
            }
        }
        List<Quality.Source> out=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        for(Map.Entry<Integer,List<String>> group:byLevel.entrySet())
            for(String url:group.getValue())if(seen.add(url))out.add(new Quality.Source(url,group.getKey()).reported(group.getKey(),bandwidth.getOrDefault(url,0)));
        return out;
    }
    static String choose(JSONObject dash,int quality,int ceiling,boolean video){
        List<Quality.Source> options=candidates(dash,video?ceiling:quality,video);
        return options.isEmpty()?"":options.get(0).url;
    }
    static String stream(Context c,Track song,boolean video)throws IOException,JSONException{
        Quality.Source source=resolve(c,song,video,video?Quality.video(c):Quality.videoAudio(c));
        return source==null?null:source.url;
    }
    static Quality.Source resolve(Context c,Track song,boolean video,int ceiling)throws IOException,JSONException{
        if(song.mediaMid.isEmpty()){
            List<Track> pages=parts(song);
            Track selected=null;
            for(Track part:pages)if(part.id==song.id)selected=part;
            if(selected==null)throw new IOException();
            song=selected;
        }

        JSONObject data=query("player/wbi/playurl","bvid",song.mid,"cid",song.mediaMid,"qn",""+(video?ceiling:Quality.video(c)),
                "fnval","4048","fnver","0","fourk","1");
        boolean preview=data.optBoolean("is_preview") || data.optInt("is_preview")!=0;
        JSONObject dash=data.optJSONObject("dash");
        if(dash==null)return null;
        List<Quality.Source> urls=candidates(dash,ceiling,video);
        if(urls.isEmpty())return null;
        for(Quality.Source candidate:urls){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            try{
                String playable=available(candidate.url);
                if(playable!=null)return new Quality.Source(playable,candidate.level,preview,!preview).reported(candidate.level,candidate.kbps);
            }catch(IOException offline){ /* Try another CDN from the same response. */ }
        }
        throw new CloudMusic.StreamError("哔哩哔哩媒体线路暂不可用，请稍后重试");
    }
}
