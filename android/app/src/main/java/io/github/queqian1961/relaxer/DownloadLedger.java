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
                            o.getLong("duration"),"",o.getString("mid"),o.optString("part"),o.optInt("kind"));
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
    synchronized Entry find(long id){return entries.get(id);}
    synchronized Entry queue(Track t){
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
        entries.put(t.id,e);save();return e;
    }
    /** Backfill only registered download provenance, not arbitrary imported files. */
    synchronized boolean restoreExisting(Context c,Track source,Track local){
        if(source==null||source.cloudId<=0||local==null||local.sourceId!=source.id
                ||entries.size()>=200||entries.containsKey(source.id)||!exists(c,local.uri))return false;
        entries.put(source.id,new Entry(source,State.COMPLETE,"已有本地文件",local.uri));
        save();return true;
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
            e.state=State.FAILED;e.uri=null;e.detail="文件已移除或目录已不可访问";save();
        }
    }
    static boolean exists(Context c,Uri uri){
        if(uri==null||!("content".equals(uri.getScheme())||"file".equals(uri.getScheme())))return false;
        try(AssetFileDescriptor fd=c.getContentResolver().openAssetFileDescriptor(uri,"r")){
            return fd!=null&&fd.getLength()!=0;
        }catch(IOException|SecurityException unavailable){return false;}
    }
    private void save(){
        try{
            JSONArray rows=new JSONArray();
            for(Entry e:entries.values()){
                Track t=e.track;
                rows.put(new JSONObject().put("source",t.platform.name()).put("song",t.cloudId)
                        .put("title",t.title).put("artist",t.artist).put("album",t.album).put("duration",t.duration)
                        .put("mid",t.mid).put("part",t.mediaMid).put("kind",t.songType).put("video",t.video)
                        .put("state",e.state.name()).put("detail",e.detail)
                        .put("uri",e.uri==null?JSONObject.NULL:e.uri.toString()));
            }
            prefs.edit().putString("items",rows.toString()).apply();
        }catch(JSONException invalid){ /* No external data in the ledger. */ }
    }
}
