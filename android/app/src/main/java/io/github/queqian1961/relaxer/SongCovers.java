package io.github.queqian1961.relaxer;

import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

/** One subscription per row. Only disk work runs ahead of the visible window. */
final class SongCovers {
    private final MainActivity a;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService disk=Executors.newSingleThreadExecutor();
    private final LruCache<Long,Bitmap> thumbnails=new LruCache<Long,Bitmap>(12*1024*1024){
        @Override protected int sizeOf(Long id,Bitmap b){return b.getAllocationByteCount();}
    };
    private final Map<Long,Request> pending=new HashMap<>();
    SongCovers(MainActivity activity){a=activity;}
    int size(){return thumbnails.size();}
    void clear(){
        for(Request task:pending.values())task.cancelled=true;
        pending.clear();thumbnails.evictAll();main.removeCallbacksAndMessages(null);
    }
    void close(){clear();disk.shutdownNow();}

    void watch(ListView list,SwipeRow.Group actions){
        list.setOnScrollListener(new AbsListView.OnScrollListener(){
            int last=-1;
            public void onScrollStateChanged(AbsListView parent,int state){
                if(actions!=null&&state!=SCROLL_STATE_IDLE)actions.close();
            }
            public void onScroll(AbsListView parent,int first,int count,int total){
                if(count<=0||first==last||disk.isShutdown())return;
                int step=first<last?-1:1;
                last=first;
                int index=step>0?first+count:first-1;
                for(int n=0;n<6&&index>=0&&index<total;n++,index+=step){
                    Object item=parent.getItemAtPosition(index);
                    if(!(item instanceof Track))continue;
                    Track t=(Track)item;
                    if(!t.midi&&thumbnails.get(t.id)==null&&!pending.containsKey(t.id))request(t);
                }
            }
        });
    }

    void bind(ImageView view,Track t){
        Object previous=view.getTag();
        if(!Objects.equals(previous,t.id)){
            Request old=previous instanceof Long?pending.get((Long)previous):null;
            if(old!=null && old.targets.remove(view) && old.targets.isEmpty()){
                old.cancelled=true;pending.remove(old.item.id);
            }
            view.animate().cancel();view.setAlpha(1f);
            view.setTag(t.id);
            view.setImageDrawable(null);
        }else if(view.getDrawable() instanceof BitmapDrawable)return;
        Bitmap ready=thumbnails.get(t.id);
        if(ready==null&&!t.isBili())ready=CoverStore.peek(source(t));
        if(ready!=null){view.setImageBitmap(ready);return;}
        if(t.midi){fallback(view,t);return;}
        Request job=pending.get(t.id);
        if(job!=null && job.source.artworkUrl.isEmpty()&&!source(t).artworkUrl.isEmpty()){
            job.cancelled=true;
            Request newer=request(t);
            newer.targets.addAll(job.targets);job=newer;
        }
        if(job==null)job=request(t);
        job.targets.add(view);
    }
    void download(ImageView view,DownloadLedger.Entry entry){
        bind(view,entry.track);
        Request job=pending.get(entry.track.id);
        if(job!=null)job.download=entry;
    }
    private Track source(Track t){return a.player()==null?t:a.player().coverSource(t);}
    private void fallback(ImageView view,Track t){
        view.setImageDrawable(new MusicArtwork(MusicArtwork.COVER,t.title.hashCode()));
    }
    private Request request(Track item){
        Request job=new Request(item);
        pending.put(item.id,job);
        disk.execute(()->{
            if(job.cancelled)return;
            Bitmap hit=small(CoverStore.cached(a,job.source));
            boolean blank=blankFrame(job.source,hit);
            main.post(()->{
                if(!job.current())return;
                if(blank&&job.targets.isEmpty())job.finish(null,false);
                else if(!blank&&(hit!=null||job.targets.isEmpty()))job.finish(hit,false);
                else main.postDelayed(job::fetch,55);
            });
        });
        return job;
    }
    // Some multipart videos start on a blank slate. Only replace a nearly
    // uniform frame if the parent video actually has a usable cover.
    private static boolean blankFrame(Track t,Bitmap b){
        if(b==null||!t.isBili()||t.album.isEmpty())return false;
        int ref=b.getPixel(0,0);
        for(int y=0;y<12;y++)for(int x=0;x<12;x++){
            int px=b.getPixel(x*b.getWidth()/12,y*b.getHeight()/12);
            for(int channel=0;channel<24;channel+=8)
                if(Math.abs((px>>channel&255)-(ref>>channel&255))>10)return false;
        }
        return true;
    }
    private static Bitmap small(Bitmap image){
        if(image==null)return null;
        int w=image.getWidth(),h=image.getHeight();
        float scale=160f/Math.max(w,h);
        return scale>=1?image:Bitmap.createScaledBitmap(image,Math.max(1,Math.round(w*scale)),
                Math.max(1,Math.round(h*scale)),true);
    }
    private final class Request {
        final Track item,source;
        final Set<ImageView> targets=new HashSet<>();
        volatile boolean cancelled;
        volatile DownloadLedger.Entry download;
        Request(Track t){item=t;source=source(t);}
        boolean current(){return !cancelled&&pending.get(item.id)==this;}
        void fetch(){
            if(!current())return;
            a.catalog().fetchCover(()->{
                if(cancelled)return;
                Bitmap loaded=CoverStore.load(a,source,256);
                if(loaded==null && !cancelled && item!=source && item.cloudId==0)
                    loaded=CoverStore.load(a,item,256);
                DownloadLedger.Entry record=download;
                if(!cancelled && loaded==null && record!=null && record.uri!=null
                        && record.state==DownloadLedger.State.COMPLETE)
                    loaded=MusicLibrary.cover(a,record.uri,256);
                if(!cancelled && source.cloudId>0 && (loaded==null&&(item.lastPlayed>0||record!=null)||blankFrame(source,loaded))){
                    String url=CloudMusic.historyArtwork(source);
                    if(!url.isEmpty()&&!url.equals(source.artworkUrl)&&!cancelled){
                        Bitmap replacement=CoverStore.load(a,url,256);
                        if(replacement!=null){
                            loaded=replacement;
                            main.post(()->{
                                if(current()&&a.player()!=null)a.player().rememberArtwork(source,url);
                            });
                        }
                    }
                }
                Bitmap image=small(loaded);
                main.post(()->finish(image,true));
            });
        }
        void finish(Bitmap image,boolean fade){
            if(!current())return;
            pending.remove(item.id);
            if(image!=null)thumbnails.put(item.id,image);
            for(ImageView view:targets){
                if(!Objects.equals(view.getTag(),item.id))continue;
                if(image==null){fallback(view,item);continue;}
                view.setImageBitmap(image);
                if(fade&&a.motion()&&view.isShown()){
                    view.setAlpha(0f);
                    view.animate().alpha(1f).setDuration(130).start();
                }
            }
        }
    }
}
