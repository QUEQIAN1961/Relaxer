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
    private final LruCache<CoverKey,Bitmap> thumbnails=new LruCache<CoverKey,Bitmap>(12*1024*1024){
        @Override protected int sizeOf(CoverKey key,Bitmap b){return b.getAllocationByteCount();}
    };
    private final Map<CoverKey,Request> pending=new HashMap<>();
    private final Map<ImageView,CoverKey> bindings=new WeakHashMap<>();

    /** Include the actual source and both local fallbacks, not only the row ID. */
    private static final class CoverKey {
        private final List<Object> parts;
        CoverKey(Track item,Track source,DownloadLedger.Entry download){
            parts=Arrays.asList(item.id,item.platform,item.uri,item.midi,source.id,source.platform,
                    source.cloudId,source.uri,source.artworkUrl,source.cachedThumbnail,
                    source.isBili()?source.album:"",
                    download!=null && download.state==DownloadLedger.State.COMPLETE?download.uri:null);
        }
        @Override public boolean equals(Object other){
            return other instanceof CoverKey && parts.equals(((CoverKey)other).parts);
        }
        @Override public int hashCode(){return parts.hashCode();}
    }
    SongCovers(MainActivity activity){a=activity;}
    int size(){return thumbnails.size();}
    void clear(){
        for(Request task:pending.values())task.cancelled=true;
        pending.clear();bindings.clear();thumbnails.evictAll();main.removeCallbacksAndMessages(null);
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
                    if(t.midi)continue;
                    Track cover=source(t);
                    CoverKey key=new CoverKey(t,cover,null);
                    if(thumbnails.get(key)==null&&!pending.containsKey(key))request(t,cover,key,null);
                }
            }
        });
    }

    void unbind(ImageView view){
        Request old=pending.get(bindings.remove(view));
        if(old!=null && old.targets.remove(view) && old.targets.isEmpty()){
            old.cancelled=true;pending.remove(old.key);
        }
        view.animate().cancel();view.setAlpha(1f);
    }
    void bind(ImageView view,Track t){bind(view,t,null);}
    /** Detached paint only: no disk, fetch, subscriptions or view animations. */
    void bindFrostPreview(ImageView view,Track t){
        Track cover=source(t);
        Bitmap ready=thumbnails.get(new CoverKey(t,cover,null));
        if(ready==null&&!t.isBili())ready=CoverStore.peek(cover);
        if(ready!=null)view.setImageBitmap(ready);
        else view.setImageDrawable(new MusicArtwork(MusicArtwork.COVER,t.title.hashCode()));
    }
    void download(ImageView view,DownloadLedger.Entry entry){bind(view,entry.track,entry);}
    private void bind(ImageView view,Track t,DownloadLedger.Entry entry){
        Track cover=source(t);
        CoverKey key=new CoverKey(t,cover,entry);
        CoverKey previous=bindings.get(view);
        boolean rebound=!key.equals(previous);
        if(rebound){
            unbind(view);
            view.setTag(t.id);
            bindings.put(view,key);
        }else if(view.getDrawable() instanceof BitmapDrawable)return;
        Bitmap ready=thumbnails.get(key);
        if(ready==null&&!t.isBili())ready=CoverStore.peek(cover);
        if(ready!=null){
            view.setImageBitmap(ready);
            a.refreshFrostedArtwork(view);
            return;
        }
        if(rebound||view.getDrawable()==null){
            view.setImageDrawable(new MusicArtwork(MusicArtwork.COVER,t.title.hashCode()));
            a.refreshFrostedArtwork(view);
        }
        if(t.midi||disk.isShutdown())return;
        Request job=pending.get(key);
        if(job==null)job=request(t,cover,key,entry);
        else if(entry!=null)job.download=entry;
        job.targets.add(view);
    }
    private Track source(Track t){return a.player()==null?t:a.player().coverSource(t);}
    private Request request(Track item,Track source,CoverKey key,DownloadLedger.Entry entry){
        Request job=new Request(item,source,key,entry);
        pending.put(key,job);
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
        final CoverKey key;
        final Set<ImageView> targets=new HashSet<>();
        volatile boolean cancelled;
        volatile DownloadLedger.Entry download;
        Request(Track item,Track source,CoverKey key,DownloadLedger.Entry entry){
            this.item=item;this.source=source;this.key=key;download=entry;
        }
        boolean current(){return !cancelled&&pending.get(key)==this;}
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
            pending.remove(key);
            if(image==null)return; // Keep the placeholder already displayed at bind time.
            thumbnails.put(key,image);
            for(ImageView view:targets){
                if(!key.equals(bindings.get(view)))continue;
                view.setImageBitmap(image);
                if(fade&&a.motion()&&view.isShown()&&!a.frostedArtworkCrossesToolbar(view)){
                    view.setAlpha(0f);
                    view.animate().alpha(1f).setDuration(130).withEndAction(()->{
                        if(key.equals(bindings.get(view)))a.refreshFrostedArtwork(view);
                    }).start();
                }
                a.refreshFrostedArtwork(view);
            }
        }
    }
}
