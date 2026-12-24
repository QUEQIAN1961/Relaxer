package io.github.queqian1961.relaxer;

import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import java.io.*;
import java.util.*;
import org.json.*;

/** Stores display metadata and local files, not remote links, tickets, or cookies. */
final class DownloadLedger {
    enum State { QUEUED, RUNNING, COMPLETE, FAILED, CANCELED }
    static final class Entry {
        final Track track;
        volatile State state;
        volatile String detail;
        volatile Uri uri;
        volatile boolean committing;
        private String art,thumb;
        static final class Progress {
            final long received,total;
            final boolean verifying;
            Progress(long received,long total,boolean verifying){this.received=received;this.total=total;this.verifying=verifying;}
        }
        volatile Progress progress=new Progress(0,-1,false);
        int percent(){
            Progress value=progress;
            return state==State.COMPLETE?100:state!=State.RUNNING||value.verifying||value.total<=0?-1:
                    (int)Math.min(100,100d*value.received/value.total);
        }
        Thread runner;
        Entry(Track track,State state,String detail,Uri uri){
            this.track=track;this.state=state;this.detail=detail;this.uri=uri;
            artwork(track.artworkUrl);
        }
        private void artwork(String url){
            art=PinnedCache.publicArtwork(url,track.platform);
            thumb=!art.isEmpty()?"":url.isEmpty()?track.cachedThumbnail:CoverStore.thumbnailKey(url);
        }
        String title(){
            switch(state){
                case QUEUED:return "等待下载";
                case RUNNING:return committing?"正在保存":progress.verifying?"正在验证文件":progress.total>0||progress.received>0?"正在下载":"正在准备下载";
                case COMPLETE:return "下载完成";
                case FAILED:return "下载失败";
                case CANCELED:return "已取消";
                default:return "";
            }
        }
    }
    private final SharedPreferences prefs;
    private final LinkedHashMap<Long,Entry> entries=new LinkedHashMap<>();
    DownloadLedger(Context context){
        prefs=context.getSharedPreferences("download_history",0);
        boolean dirty=false;
        try{
            JSONArray rows=new JSONArray(prefs.getString("items","[]"));
            for(int n=0;n<Math.min(200,rows.length());n++){
                try{
                    JSONObject o=rows.getJSONObject(n);
                    MusicPlatform p=MusicPlatform.valueOf(o.getString("source"));
                    Track t=new Track(p,o.getLong("song"),o.getString("title"),o.getString("artist"),o.getString("album"),
                            o.getLong("duration"),PinnedCache.publicArtwork(o.optString("art"),p),o.getString("mid"),o.optString("part"),o.optInt("kind"));
                    t.cachedThumbnail=o.optString("thumb");
                    t.video=o.optBoolean("video");
                    State state=State.valueOf(o.getString("state"));
                    String detail=o.optString("detail");
                    Uri uri=o.isNull("uri")?null:Uri.parse(o.getString("uri"));
                    if(state==State.RUNNING||state==State.QUEUED){
                        dirty=true;state=State.FAILED;detail="应用退出，下载已中断";
                    }
                    entries.put(t.id,new Entry(t,state,detail,uri));
                }catch(IllegalArgumentException|JSONException invalid){dirty=true;}
            }
        }catch(JSONException invalid){dirty=true;}
        if(dirty)save();
    }
    synchronized List<Entry> all(){
        List<Entry> result=new ArrayList<>(entries.values());
        Collections.reverse(result);return result;
    }
    synchronized void repairArtwork(long id,String url){
        Entry e=entries.get(id);
        if(e==null || url.isEmpty())return;
        e.artwork(url);save();
    }
    synchronized Entry find(long id){return entries.get(id);}
    synchronized List<Entry> queueBatch(List<Track> tracks){
        List<Entry> added=new ArrayList<>();
        Set<Long> skip=new HashSet<>();
        for(Entry e:entries.values())if(e.state==State.COMPLETE)skip.add(e.track.id);
        for(Track t:tracks){
            if(t.cloudId<=0 || t.platform==MusicPlatform.QISHUI || t.platform==MusicPlatform.APPLE || !skip.add(t.id))continue;
            Entry e=insert(t);
            if(e!=null)added.add(e);
        }
        if(!added.isEmpty())save();
        return added;
    }
    synchronized Entry queue(Track t){
        Entry e=insert(t);
        if(e!=null)save();
        return e;
    }
    private Entry insert(Track t){
        Entry old=find(t.id);
        if(old!=null&&(old.state==State.QUEUED||old.state==State.RUNNING||old.state==State.COMPLETE))return null;
        if(entries.size()>=200){
            Iterator<Entry> all=entries.values().iterator();
            while(all.hasNext()){
                State state=all.next().state;
                if(state!=State.QUEUED&&state!=State.RUNNING){all.remove();break;}
            }
        }
        if(entries.size()>=200 && old==null)return null;
        entries.remove(t.id);
        Entry e=new Entry(t,State.QUEUED,"",null);
        entries.put(t.id,e);return e;
    }
    /** Backfill only registered download provenance, not arbitrary imported files. */
    boolean restoreExisting(Context c,Track source,Track local){
        if(source==null||source.cloudId<=0||local==null||local.sourceId!=source.id)return false;
        Entry old=find(source.id);
        if(old!=null && old.state!=State.FAILED && old.state!=State.CANCELED)return false;
        if(!exists(c,local.uri))return false;
        synchronized(this){
            if(find(source.id)!=old || old==null && entries.size()>=200)return false;
            entries.put(source.id,new Entry(source,State.COMPLETE,"已有本地文件",local.uri));
            save();return true;
        }
    }
    // MediaStore may assign a new row ID after a rescan. Only repair a unique,
    // readable file in our own publication directory with the original duration.
    static Uri locate(Context c,Track t,boolean video){
        if(android.os.Build.VERSION.SDK_INT<29 || t.duration<=0)return null;
        Uri base=video?android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI:
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String folder=video?"Movies/Relaxer/":"Music/Relaxer/";
        String stem=MusicFiles.downloadName(t);
        Uri match=null;
        try(android.database.Cursor rows=c.getContentResolver().query(base,
                new String[]{"_id","_display_name","duration","_size"},
                "owner_package_name=? AND relative_path=? AND is_pending=0",
                new String[]{c.getPackageName(),folder},null)){
            while(rows!=null&&rows.moveToNext()){
                String name=rows.getString(1);
                if(name==null || name.lastIndexOf('.')!=stem.length() || !name.startsWith(stem)
                        || rows.getLong(3)<=0 || Math.abs(rows.getLong(2)-t.duration)>Math.max(4000,t.duration/20))continue;
                Uri candidate=ContentUris.withAppendedId(base,rows.getLong(0));
                if(!exists(c,candidate))continue;
                if(match!=null)return null;
                match=candidate;
            }
        }catch(RuntimeException unavailable){return null;}
        return match;
    }
    boolean repairMissing(Context c,MusicLibrary db,List<Track> locals){
        Map<Long,Track> bySource=new HashMap<>();
        for(Track t:locals)if(t.sourceId>0)bySource.put(t.sourceId,t);
        boolean changed=false;
        for(Entry e:all()){
            if(e.state!=State.FAILED || !"文件已移除或目录已不可访问".equals(e.detail))continue;
            Track local=bySource.get(e.track.id);
            Uri old=local!=null?local.uri:e.uri;
            if(old!=null&&!"media".equals(old.getAuthority()))continue;
            boolean video=local!=null?local.video:old!=null&&old.getPath().contains("/video/");
            Uri file=locate(c,e.track,video);
            if(file==null)continue;
            if(local!=null&&!local.uri.equals(file)){
                if(!db.relinkDownload(local,file))continue;
                changed=true;
            }
            synchronized(this){
                if(find(e.track.id)!=e || e.state!=State.FAILED)continue;
                e.uri=file;e.detail="已重新关联本地文件";e.state=State.COMPLETE;save();
            }
        }
        return changed;
    }
    void verify(Context c){
        boolean dirty=false;
        for(Entry e:all()){
            Uri candidate=e.uri;
            if(candidate==null || e.state!=State.COMPLETE && e.state!=State.FAILED)continue;
            boolean readable=exists(c,candidate);
            synchronized(this){
                if(find(e.track.id)!=e || e.uri!=candidate)continue;
                if(readable && e.state==State.FAILED){
                    e.state=State.COMPLETE;e.detail="已有本地文件";dirty=true;
                }else if(!readable && e.state==State.COMPLETE){
                    e.state=State.FAILED;e.detail="文件已移除或目录已不可访问";dirty=true;
                }
            }
        }
        if(dirty)synchronized(this){save();}
    }
    synchronized boolean start(Entry e){
        if(e.state!=State.QUEUED)return false;
        e.state=State.RUNNING;e.runner=Thread.currentThread();save();return true;
    }
    synchronized void commit(Entry e)throws InterruptedIOException{
        if(e.state==State.CANCELED||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        e.committing=true;
    }
    synchronized boolean cancel(Entry e){
        if(e.committing || e.state!=State.RUNNING && e.state!=State.QUEUED)return false;
        e.state=State.CANCELED;e.detail="";
        if(e.runner!=null)e.runner.interrupt();
        save();return true;
    }
    synchronized void finish(Entry e,Uri uri,String failure){
        e.runner=null;e.committing=false;
        if(e.state!=State.CANCELED){
            e.state=uri!=null?State.COMPLETE:State.FAILED;
            e.uri=uri;e.detail=failure==null?"":failure;
        }
        save();
    }
    synchronized void missing(Entry e){
        if(e.state==State.COMPLETE){
            e.state=State.FAILED;e.detail="文件已移除或目录已不可访问";save();
        }
    }
    static boolean exists(Context c,Uri uri){
        if(uri==null||!("content".equals(uri.getScheme())||"file".equals(uri.getScheme())))return false;
        try(AssetFileDescriptor fd=c.getContentResolver().openAssetFileDescriptor(uri,"r")){
            return fd!=null&&fd.getLength()!=0;
        }catch(IOException|SecurityException|IllegalArgumentException unavailable){return false;}
    }
    private void save(){
        try{
            JSONArray rows=new JSONArray();
            for(Entry e:entries.values()){
                Track t=e.track;
                rows.put(new JSONObject().put("source",t.platform.name()).put("song",t.cloudId)
                        .put("title",t.title).put("artist",t.artist).put("album",t.album).put("duration",t.duration)
                        .put("mid",t.mid).put("part",t.mediaMid).put("kind",t.songType).put("video",t.video)
                        .put("art",e.art).put("thumb",e.thumb)
                        .put("state",e.state.name()).put("detail",e.detail)
                        .put("uri",e.uri==null?JSONObject.NULL:e.uri.toString()));
            }
            prefs.edit().putString("items",rows.toString()).apply();
        }catch(JSONException invalid){ /* No external data in the ledger. */ }
    }
}
