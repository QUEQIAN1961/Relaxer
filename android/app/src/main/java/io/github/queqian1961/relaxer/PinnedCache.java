package io.github.queqian1961.relaxer;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Seven-day catalog cache with separate namespaces for anonymous and verified provider accounts. */
final class PinnedCache {
    static final long TTL=7*24*60*60*1000L;
    private static final int MAX_TRACKS=3000,MAX_BYTES=3*1024*1024,MAX_FILES=30;
    private final File dir,privateDir;
    private final Map<String,Snapshot> memory=new LinkedHashMap<>();
    private final Map<String,Integer> epochs=new HashMap<>();
    PinnedCache(Context c){
        dir=new File(c.getCacheDir(),"pinned-catalog-v1");
        privateDir=new File(c.getNoBackupFilesDir(),"pinned-catalog-v1");
    }
    private static String digest(String input){
        try{
            byte[] bytes=java.security.MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            return android.util.Base64.encodeToString(bytes,android.util.Base64.URL_SAFE|android.util.Base64.NO_PADDING|android.util.Base64.NO_WRAP);
        }catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private File storage(Scope scope){
        if(scope.anonymous)return new File(dir,scope.key()+".json");
        if(scope.account==null||"0".equals(scope.account.uid))return null;
        return new File(privateDir,scope.key()+"."+digest("pinned-v1:"+scope.platform.name()+":"+scope.account.uid)+".json");
    }
    static String publicArtwork(String input,MusicPlatform platform){
        String url=platform.media(input,false);
        if(url.isEmpty())return "";
        try{
            java.net.URI uri=new java.net.URI(url);
            return uri.getRawQuery()==null&&uri.getRawUserInfo()==null&&uri.getRawFragment()==null?url:"";
        }catch(java.net.URISyntaxException invalid){return "";}
    }
    static final class Scope{
        final MusicPlatform platform;
        final long id;
        final MusicAccount account;
        final boolean anonymous;
        Scope(MusicPlatform p,long id){
            platform=p;this.id=id;account=MusicAccount.current(p);
            anonymous=account==null&&!MusicAccount.saved(p)&&p!=MusicPlatform.BILIBILI&&
                    (p!=MusicPlatform.KUGOU||id<KugouApi.LIST_BASE);
        }
        boolean current(){
            return account==MusicAccount.current(platform)&&(!anonymous||!MusicAccount.saved(platform));
        }
        String key(){return platform.name()+"-"+id;}
        String coverKey(){return "pin:"+key()+":"+System.identityHashCode(account);}
    }
    private static final class Snapshot{
        final MusicAccount account;
        final boolean anonymous;
        final long written;
        final List<Track> tracks;
        Snapshot(Scope scope,long written,List<Track> tracks){
            account=scope.account;anonymous=scope.anonymous;this.written=written;this.tracks=tracks;
        }
        boolean matches(Scope scope){
            return scope.account==account&&scope.anonymous==anonymous&&fresh(written,System.currentTimeMillis());
        }
    }
    static boolean fresh(long saved,long now){return saved>0&&now>=saved&&now-saved<TTL;}
    synchronized int epoch(Scope scope){return epochs.getOrDefault(scope.key(),0);}
    static boolean sameRows(List<Track> before,List<Track> after){
        if(before.size()!=after.size())return false;
        for(int i=0;i<before.size();i++){
            Track x=before.get(i),y=after.get(i);
            if(x.id!=y.id||x.duration!=y.duration||x.songType!=y.songType||x.vip!=y.vip||x.video!=y.video
                    ||x.preview!=y.preview||x.previewStartMs!=y.previewStartMs||!x.title.equals(y.title)
                    ||!x.artist.equals(y.artist)||!x.album.equals(y.album)||!x.artworkUrl.equals(y.artworkUrl)
                    ||!x.mid.equals(y.mid)||!x.mediaMid.equals(y.mediaMid))return false;
        }
        return true;
    }
    synchronized void remove(MusicPlatform platform,long id){
        String key=platform.name()+"-"+id;
        epochs.put(key,epochs.getOrDefault(key,0)+1);
        memory.remove(key);
        new AtomicFile(new File(dir,key+".json")).delete();
        purge(privateDir,key+".");
    }
    synchronized void dropPrivate(MusicPlatform platform){
        memory.entrySet().removeIf(e->e.getKey().startsWith(platform.name()+"-")&&!e.getValue().anonymous);
        purge(privateDir,platform.name()+"-");
    }
    private static void purge(File dir,String prefix){
        File[] files=dir.listFiles((d,name)->name.startsWith(prefix)&&name.endsWith(".json"));
        if(files!=null)for(File file:files)new AtomicFile(file).delete();
    }
    synchronized List<Track> read(Scope scope){
        if(!scope.current())return null;
        Snapshot known=memory.get(scope.key());
        if(known!=null&&known.matches(scope))return new ArrayList<>(known.tracks);
        File stored=storage(scope);
        if(stored==null)return null;
        AtomicFile file=new AtomicFile(stored);
        if(!file.getBaseFile().isFile()||file.getBaseFile().length()>MAX_BYTES)return null;
        try{
            JSONObject card=new JSONObject(new String(file.readFully(),StandardCharsets.UTF_8));
            long saved=card.getLong("saved");
            if(!fresh(saved,System.currentTimeMillis())){file.delete();return null;}
            JSONArray rows=card.getJSONArray("tracks");
            if(rows.length()>MAX_TRACKS)return null;
            List<Track> tracks=new ArrayList<>();
            for(int i=0;i<rows.length();i++){
                JSONObject t=rows.getJSONObject(i);
                Track track=new Track(scope.platform,t.getLong("song"),t.getString("title"),t.optString("artist"),
                        t.optString("album"),t.optLong("duration"),publicArtwork(t.optString("art"),scope.platform),
                        t.optString("mid"),t.optString("part"),t.optInt("kind"));
                track.video=t.optBoolean("video");track.vip=t.optBoolean("vip");
                track.preview=t.optBoolean("preview");track.previewStartMs=t.optLong("start");
                if(track.artworkUrl.isEmpty())track.cachedThumbnail=t.optString("thumb");
                tracks.add(track);
            }
            if(!scope.current())return null;
            keep(scope,saved,tracks);return tracks;
        }catch(IOException|JSONException|IllegalArgumentException invalid){return null;}
    }
    private void keep(Scope scope,long written,List<Track> tracks){
        memory.put(scope.key(),new Snapshot(scope,written,new ArrayList<>(tracks)));
        while(memory.size()>MAX_FILES)memory.remove(memory.keySet().iterator().next());
    }
    synchronized boolean write(Scope scope,int generation,List<Track> tracks){
        if(!scope.current()||generation!=epoch(scope))return false;
        List<Track> copy=new ArrayList<>();
        for(Track t:tracks){
            if(t==null||t.platform!=scope.platform||t.cloudId<=0)return false;
            copy.add(t);
            if(copy.size()>MAX_TRACKS)return false;
        }
        long now=System.currentTimeMillis();
        keep(scope,now,copy);
        File stored=storage(scope);if(stored==null)return true;
        JSONObject data=new JSONObject();
        try{
            JSONArray rows=new JSONArray();
            for(Track t:copy){
                // Signed addresses expire. Keep only the local image key for offline rows.
                String art=publicArtwork(t.artworkUrl,scope.platform);
                String thumb=!art.isEmpty()?null:t.artworkUrl.isEmpty()?t.cachedThumbnail:CoverStore.thumbnailKey(t.artworkUrl);
                rows.put(new JSONObject().put("thumb",thumb).put("preview",t.preview).put("start",t.previewStartMs)
                        .put("song",t.cloudId).put("title",t.title).put("artist",t.artist)
                        .put("album",t.album).put("duration",t.duration).put("art",art)
                        .put("mid",t.mid).put("part",t.mediaMid).put("kind",t.songType).put("video",t.video).put("vip",t.vip));
            }
            data.put("saved",now).put("tracks",rows);
            byte[] bytes=data.toString().getBytes(StandardCharsets.UTF_8);
            if(bytes.length>MAX_BYTES)return true;
            File target=stored.getParentFile();
            if(!target.isDirectory()&&!target.mkdirs())return true;
            AtomicFile file=new AtomicFile(stored);
            FileOutputStream out=null;
            try{out=file.startWrite();out.write(bytes);file.finishWrite(out);out=null;}
            catch(IOException error){if(out!=null)file.failWrite(out);}
            File[] files=target.listFiles((d,n)->n.endsWith(".json"));
            if(files!=null){
                Arrays.sort(files,Comparator.comparingLong(File::lastModified).reversed());
                for(int i=0;i<files.length;i++)if(i>=MAX_FILES||!fresh(files[i].lastModified(),System.currentTimeMillis()))
                    new AtomicFile(files[i]).delete();
            }
        }catch(JSONException ignored){/* Retain process cache if disk is unavailable. */}
        return true;
    }
}
