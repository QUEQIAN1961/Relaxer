package io.github.queqian1961.relaxer;

import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.SystemClock;
import android.view.*;
import android.widget.FrameLayout;
import java.util.concurrent.*;

/** The silent video decoder follows the service's audio clock.
 * No audio focus, transport changes or queue mutations are allowed here. */
final class PlayerVideo extends FrameLayout {
    private final MainActivity a;
    private final FrameLayout stage;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Future<?> request;
    private MediaPlayer decoder;
    private LocalVideoDecoder localDecoder;
    private int localFrameMs=-1;
    private boolean nativeFallback;
    private TextureView texture;
    private long id,adjusted,started,lastFrame,lastMotion,lastStamp,retryAt;
    private int frames,restarts;
    private boolean stalledRetry,primed;
    private int revision,ceiling;
    private int seekCost=250;
    private boolean prepared,aligned,seeking,frame,failed,rateSupported;
    private float rate=1;
    private double aspect=16.0/9;

    PlayerVideo(MainActivity owner,FrameLayout stage){
        super(owner);a=owner;this.stage=stage;
        setVisibility(GONE);setBackground(a.rounded(Tone.SOFT,18));setClipToOutline(true);
        stage.addView(this,new LayoutParams(-1,-1,Gravity.CENTER));
        stage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->resize());
    }
    private void resize(){
        int w=Math.max(1,stage.getWidth()-a.dp(28));
        int h=Math.max(1,Math.min((int)(w/aspect),stage.getHeight()-a.dp(16)));
        w=Math.max(1,Math.min(w,(int)Math.round(h*aspect)));
        if(w!=getLayoutParams().width || h!=getLayoutParams().height)
            setLayoutParams(new LayoutParams(w,h,Gravity.CENTER));
    }
    void update(boolean visible,boolean forceVideo){
        PlayerService audio=a.player();
        Track t=audio==null?null:audio.current();
        if(!visible || t==null || !t.hasPicture()
                || !forceVideo && a.sound().getInt(t.isBili()?"cloudVideo":"localVideo",0)!=0
                || t.isBili() && t.mediaMid.isEmpty()){
            clear();return;
        }
        boolean retry=t.id==id;
        if(retry && (!failed || !audio.running() || SystemClock.elapsedRealtime()<retryAt || restarts>=2))return;
        int attempt=retry?restarts+1:0;
        if(retry && !audio.pictureReady())return;
        clear();
        if(!audio.pictureReady())return;
        restarts=attempt;
        id=t.id;ceiling=Quality.video(a);
        load(t,audio.match(t));
        post(sync);
    }
    private void load(Track t,Track local){
        int generation=++revision;
        started=lastFrame=lastMotion=SystemClock.elapsedRealtime();aspect=16.0/9;primed=false;
        lastStamp=Long.MIN_VALUE;frames=0;localFrameMs=-1;seekCost=250;
        if(local!=null && local.video){ceiling=0;attach(local.uri,false);return;}
        if(!t.isBili()){fail();return;}
        int quality=ceiling;
        request=worker.submit(()->{
            Quality.Source link=null;
            try{link=Bilibili.resolve(a,t,true,quality);}catch(Exception ignored){}
            if(Thread.currentThread().isInterrupted())return;
            Quality.Source source=link;
            a.runOnUiThread(()->{
                if(generation!=revision)return;
                if(source==null){ceiling=0;fail();}
                else {ceiling=source.level;attach(Uri.parse(source.url),true);}
            });
        });
    }
    private void showPicture(boolean show){
        if(aligned==show)return;
        aligned=show;
        // Keep the surface alive but do not reveal a stale frame or a zero-position flash.
        setAlpha(show?1:.02f);
        a.videoVisible(show);
    }
    private void attach(Uri uri,boolean online){
        TextureView view=texture=new TextureView(a);
        view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
            public void onSurfaceTextureAvailable(SurfaceTexture surface,int w,int h){
                if(view!=texture)return;
                Surface output=new Surface(surface);
                if(!online && !nativeFallback){
                    int generation=revision;
                    PlayerService audio=a.player();
                    if(audio==null){output.release();return;}
                    LocalVideoDecoder local=new LocalVideoDecoder(audio.position(),new LocalVideoDecoder.Listener(){
                        public void size(double ratio){
                            a.runOnUiThread(()->{if(generation==revision){aspect=ratio;resize();}});
                        }
                        public void unavailable(){
                            a.runOnUiThread(()->{if(generation==revision)fallbackLocal();});
                        }
                    });
                    localDecoder=local;
                    lastMotion=lastFrame=SystemClock.elapsedRealtime();
                    worker.execute(()->local.run(a,uri,output));
                    return;
                }
                MediaPlayer mp=decoder=new MediaPlayer();
                try{
                    mp.setSurface(output);
                    mp.setVolume(0,0);
                    mp.setOnVideoSizeChangedListener((p,width,height)->{
                        if(p==decoder && width>0 && height>0){aspect=(double)width/height;resize();}
                    });
                    mp.setOnPreparedListener(p->{
                        if(p!=decoder)return;
                        prepared=true;rateSupported=true;rate=1;adjusted=0;
                        started=lastMotion=lastFrame=SystemClock.elapsedRealtime();
                        removeCallbacks(sync);post(sync);
                    });
                    mp.setOnSeekCompleteListener(p->{
                        if(p!=decoder)return;
                        seeking=false;
                        int cost=(int)Math.min(850,SystemClock.elapsedRealtime()-adjusted);
                        seekCost=(seekCost+cost)/2;
                    });
                    mp.setOnErrorListener((p,what,extra)->{
                        if(p==decoder)post(()->{if(p==decoder)fail();});
                        return true;
                    });
                    if(online)mp.setDataSource(a,uri,Bilibili.headers());
                    else mp.setDataSource(a,uri);
                    mp.prepareAsync();
                }catch(Exception invalid){post(()->{if(mp==decoder)fail();});}
                finally{output.release();}
            }
            public void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h){}
            public boolean onSurfaceTextureDestroyed(SurfaceTexture s){
                // Android is detaching the TextureView. Removing it reentrantly would release
                // the same SurfaceTexture twice during a layout transition.
                if(view==texture){
                    a.getWindow().getDecorView().post(()->{
                        if(view==texture)clear();
                        releaseSurface(s);
                    });
                }else releaseSurface(s);
                return false;
            }
            public void onSurfaceTextureUpdated(SurfaceTexture s){
                // Some decoders leave timestamps at zero on every SurfaceTexture update.
                if(view!=texture || s.getTimestamp()!=0 && s.getTimestamp()==lastStamp)return;
                lastStamp=s.getTimestamp();lastFrame=SystemClock.elapsedRealtime();
                // A seek can produce a single still even when decoding has stalled.
                // Count only sustained output toward the playback watchdog.
                if(localDecoder!=null)localFrameMs=localDecoder.output();
                if(frame)lastMotion=lastFrame;
                frame=true;frames++;
            }
        });
        addView(view,new LayoutParams(-1,-1,Gravity.CENTER));
        setAlpha(.02f);resize();setVisibility(VISIBLE);
    }
    private void releaseSurface(SurfaceTexture surface){
        // The release task for this decoder is queued first, on the same worker.
        if(worker.isShutdown())surface.release();else worker.execute(surface::release);
    }
    private void speed(float value){
        if(!rateSupported || rate==value || !decoder.isPlaying())return;
        try{decoder.setPlaybackParams(decoder.getPlaybackParams().setSpeed(value));rate=value;}
        catch(RuntimeException unsupported){rateSupported=false;}
    }
    private void follow(PlayerService audio,long now){
        MediaPlayer video=decoder;
        if(!audio.pictureReady()){
            lastMotion=lastFrame=now;
            if(video.isPlaying())video.pause();
            return;
        }
        int target=audio.position();
        int drift=video.getCurrentPosition()-target;
        int error=Math.abs(drift);
        // Decode time is significant on mobile. Aim slightly ahead of a moving clock,
        // then catch up offscreen instead of repeatedly seeking to an obsolete position.
        boolean moving=audio.running();
        if(!moving)lastMotion=lastFrame=now;
        if(moving && !primed){
            // Seeking a just-prepared muxed file can leave its silent audio sink
            // uninitialized. Start the output first, then synchronize to the master.
            if(!video.isPlaying())video.start();
            primed=true;
            return;
        }
        // The playhead can advance with a stuck TextureView. Only expose moving frames.
        // A slow codec may deliver frames before (or without) its seek callback.
        // Require actual fresh output rather than hiding the picture behind a lost callback.
        if(frame && (!moving || frames>=2) && error<=150){
            seeking=false;
            showPicture(true);
        }
        if(moving && now-Math.min(lastMotion,lastFrame)>3200 && (audio.duration()<=0 || audio.duration()-target>600)){
            if(!stalledRetry){stalledRetry=true;restartPicture(audio);}
            else fail();
            return;
        }
        boolean chasing=moving && !aligned && !seeking && frame && error<=800;
        if(chasing && drift>150){
            if(video.isPlaying())video.pause();
            return;
        }
        boolean retry=adjusted==0 || now-adjusted>(aligned?750:2000);
        // For a small initial gap, catch up without repeatedly flushing the decoder.
        boolean warmup=moving && !aligned && adjusted==0 && target<1200 && now-started<850;
        if(warmup && !frame)return;
        // Give software decoding a chance to catch up. Repeated long seeks can
        // starve the first frames of high-resolution streams indefinitely.
        if(aligned && moving && video.isPlaying() && drift< -180 && error<500 && rateSupported && frame){
            speed(1.15f);
            return;
        }
        if(error>(aligned?180:150) && retry && (!chasing || !rateSupported || now-(adjusted==0?started:adjusted)>4500)){
            showPicture(false);speed(1);
            adjusted=now;frame=false;frames=0;seeking=true;
            int lead=moving?seekCost:0;
            video.seekTo(audio.duration()>0?Math.min(target+lead,audio.duration()-1):target+lead,MediaPlayer.SEEK_CLOSEST);
        }
        if(moving){
            if(!video.isPlaying())video.start();
            if(aligned)speed(drift>50?.97f:drift< -50?1.03f:1f);
            else if(chasing && !seeking)speed(1.25f);
        }else if(video.isPlaying())video.pause();
    }
    private final Runnable sync=new Runnable(){
        @Override public void run(){
            PlayerService audio=a.player();
            if(audio==null || audio.current()==null || audio.current().id!=id || !isAttachedToWindow()){
                clear();return;
            }
            // Pausing the decoder alone may leave its HTTP reader competing with audio.
            if(audio.yieldVideo()){clear();return;}
            if(failed)return;
            long now=SystemClock.elapsedRealtime();
            try{
                if(localDecoder!=null){
                    int clock=audio.position();
                    localDecoder.move(clock);
                    boolean moving=audio.running() && audio.pictureReady();
                    if(!moving)lastMotion=now;
                    int error=Math.abs(clock-localFrameMs);
                    if(localFrameMs>=0 && (!moving || frames>=2) && error<=150)showPicture(true);
                    else if(error>500)showPicture(false);
                    if(moving && now-lastMotion>6000 && audio.duration()-clock>600)fallbackLocal();
                }else if(prepared)follow(audio,now);
                if(aligned)started=now;
                else if(now-started>(prepared && ceiling>0?8500:20000))fail();
            }catch(RuntimeException invalid){fail();}
            if(!failed && id!=0)postDelayed(this,localDecoder!=null?32:100);
        }
    };
    private void fallbackLocal(){
        PlayerService audio=a.player();
        if(audio==null || audio.current()==null || audio.current().id!=id){clear();return;}
        nativeFallback=true;
        restartPicture(audio);
    }
    private void restartPicture(PlayerService audio){
        releasePicture();
        load(audio.current(),audio.match(audio.current()));
    }
    private void fail(){
        PlayerService audio=a.player();
        releasePicture();
        int lower=Quality.lowerVideo(ceiling);
        if(lower>0 && audio!=null && audio.current()!=null && audio.current().id==id &&
                audio.current().isBili() && audio.pictureReady()){
            ceiling=lower;load(audio.current(),null);return;
        }
        failed=true;retryAt=SystemClock.elapsedRealtime()+3000L*(1+restarts);
        if(restarts==0)a.notice("画面暂时不可用，继续播放音频");
    }
    private void releasePicture(){
        ++revision;
        if(request!=null){request.cancel(true);request=null;}
        prepared=seeking=frame=false;
        showPicture(false);
        if(localDecoder!=null){localDecoder.stop();localDecoder=null;}
        MediaPlayer old=decoder;decoder=null;
        TextureView view=texture;texture=null;
        if(old!=null){
            old.setOnErrorListener(null);old.setOnPreparedListener(null);
            // Releasing a network decoder can wait for I/O. Keep the UI and audio callbacks free.
            worker.execute(old::release);
        }
        if(view!=null)removeView(view);
        setVisibility(GONE);
    }
    void clear(){
        if(id==0)return;
        id=0;failed=stalledRetry=nativeFallback=false;restarts=0;removeCallbacks(sync);releasePicture();
    }
    void close(){clear();worker.shutdown();}
}
