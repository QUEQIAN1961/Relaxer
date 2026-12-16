package io.github.queqian1961.relaxer.qaprobe;

import android.app.Instrumentation;
import android.content.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;

public final class PlaybackProbe extends Instrumentation {
    private Object service;
    private ClassLoader loader;
    private Context context;
    private android.app.Activity activity;
    private final CountDownLatch blockStreams = new CountDownLatch(1);
    private ServiceConnection conn;

    @Override public void onCreate(Bundle args) { super.onCreate(args); arguments=args; start(); }
    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            String phase = arguments == null ? "" : arguments.getString("phase", "");
            if ("mixWrite".equals(phase)) mixWrite();
            else if ("mixRestore".equals(phase)) mixRestore();
            else if ("localPriority".equals(phase)) localPriority();
            else if ("mixCleanup".equals(phase)) mixCleanup();
            else if ("onlineWrite".equals(phase)) onlineWrite();
            else if ("onlineRestore".equals(phase)) onlineRestore();
            else if ("pins".equals(phase)) pinnedSources(result);
            else if ("playlistBackdrop".equals(phase)) playlistBackdrop(result);
            else if ("interaction".equals(phase)) interaction(result);
            else if (phase.startsWith("launchTab")) checkLaunch(Integer.parseInt(phase.substring(9)),result);
            else if ("partRestore".equals(phase)) partRestore(result);
            else if ("lyricStress".equals(phase)) lyricStress(result);
            else if ("uiPolish".equals(phase)) uiPolish();
            else if ("localVideo".equals(phase)) localVideo(result);
            else if ("excerptRestore".equals(phase)) excerptRestore(result);
            else if ("kgProfileFixture".equals(phase)) kugouProfileFixture();
            else if (phase.startsWith("kg") || phase.startsWith("qs")) publicTrack(phase,result);
            else if ("cacheWrite".equals(phase)) cacheWrite(result);
            else if ("cacheOffline".equals(phase)) cacheOffline(result);
            else if ("portrait".equals(phase) || "videoSync".equals(phase)) videoSync(result);
            else exercise();
            result.putString("result", "PASS actual PlayerService " + (phase.isEmpty()
                    ? "local completion, mixed auto skip, stale callback rejection, manual failure and one refresh" : phase));
            finish(-1, result);
        } catch (Throwable e) {
            Throwable root = e.getCause() == null ? e : e.getCause();
            result.putString("result", "FAIL " + root);
            result.putString("trace", android.util.Log.getStackTraceString(root));
            finish(0, result);
        } finally {
            blockStreams.countDown();
            if (conn != null) context.unbindService(conn);
        }
    }

    private void bindAndLaunch() throws Exception {
        context = getTargetContext();
        loader = context.getClassLoader();
        String pkg = context.getPackageName();
        Intent main = context.getPackageManager().getLaunchIntentForPackage(pkg);
        if (main == null) throw new AssertionError("Launch intent missing");
        activity=startActivitySync(main);
        CountDownLatch bound = new CountDownLatch(1);
        IBinder[] binder = new IBinder[1];
        conn = new ServiceConnection() {
            public void onServiceConnected(ComponentName n, IBinder b) { binder[0] = b; bound.countDown(); }
            public void onServiceDisconnected(ComponentName n) {}
        };
        require(context.bindService(new Intent().setClassName(pkg, pkg + ".PlayerService"), conn,
                Context.BIND_AUTO_CREATE), "bind started");
        require(bound.await(10, TimeUnit.SECONDS), "service bound");
        service = method(binder[0].getClass(), "service").invoke(binder[0]);
        await(() -> (Boolean) field(service,"ready"), "service ready");
    }

    private void checkLaunch(int tab,Bundle result)throws Exception{
        SharedPreferences options=getTargetContext().getSharedPreferences("sound",0);
        int prior=options.getInt("launchTab",-1);
        options.edit().putInt("launchTab",tab).commit();
        try{
            bindAndLaunch();
            int page=ui(()->(int)field(activity,"page"));
            require(page==(tab==2?3:tab),"cold start destination");
            result.putInt("tab",tab);
        }finally{
            if(prior<0)options.edit().remove("launchTab").commit();
            else options.edit().putInt("launchTab",prior).commit();
        }
    }
    private static void dragMini(android.view.View mini,float x){
        long t=SystemClock.uptimeMillis();
        for(int action:new int[]{0,2,1}){
            android.view.MotionEvent event=android.view.MotionEvent.obtain(t,t+(action==0?0:120),action,
                    mini.getWidth()*x,action==0?mini.getHeight()*.5f:-mini.getHeight(),0);
            mini.dispatchTouchEvent(event);event.recycle();
        }
    }
    @SuppressWarnings("unchecked")
    private void interaction(Bundle result)throws Exception{
        bindAndLaunch();
        Class<?> cls=activity.getClass();
        Object platform=field(activity,"platforms"),settings=field(activity,"settings");
        Object active=field(platform,"selected");
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        String order=prefs.getString("platformOrder",null);
        int mask=prefs.getInt("quickPlatforms",-1);
        String key="recentSearch."+active;
        String history=prefs.getString(key,null);
        try{
            ui(()->{
                Object[] p=active.getClass().getEnumConstants();
                Method config=method(platform.getClass(),"configure",List.class,active.getClass());
                Method next=method(platform.getClass(),"nextPlatform");
                prefs.edit().putInt("quickPlatforms",7).apply();
                config.invoke(platform,Arrays.asList(p[0],p[2],p[1]),p[1]);
                require(next.invoke(platform)==(active==p[0]?p[2]:p[0]),"custom platform order and skipped entries");
                config.invoke(platform,Arrays.asList(p),p[0]);
                config.invoke(platform,Arrays.asList(p),p[2]);
                require(next.invoke(platform)==null,"all quick platforms disabled");
                method(cls,"openLibrary").invoke(activity);
                return null;
            });
            Thread.sleep(450);
            for(int idx:new int[]{1,2,0}){
                ui(()->{((android.view.View[])field(activity,"tabs"))[idx].performClick();return null;});
                Thread.sleep(70);
                ui(()->{
                    android.view.View title=(android.view.View)field(activity,"heading");
                    require(title.getTranslationX()==0 && title.getAlpha()==1,"stationary library header");
                    return null;
                });
            }
            ui(()->{
                method(cls,"drawerSettings",int.class).invoke(activity,0);
                return null;
            });
            Thread.sleep(380);
            android.view.ViewGroup header=(android.view.ViewGroup)field(settings,"header");
            android.view.View arrow=ui(()->header.getChildAt(0));
            for(int target:new int[]{4,0,5,0}){
                ui(()->{method(settings.getClass(),"show",int.class,int.class).invoke(settings,target,target==0?-1:1);return null;});
                Thread.sleep(70);
                ui(()->{
                    require(header.getChildAt(0)==arrow && header.getTranslationX()==0 && header.getAlpha()==1 &&
                        arrow.getLeft()>=header.getPaddingLeft(),"fixed unclipped settings arrow");
                    return null;
                });
            }
            Object finder=field(activity,"finder");
            ui(()->{
                method(cls,"closeSettings").invoke(activity);
                method(cls,"navigate",int.class,int.class).invoke(activity,0,0);
                return null;
            });
            Thread.sleep(410);
            ui(()->{
                android.view.ViewGroup h=(android.view.ViewGroup)field(activity,"header");
                require(((android.view.View)field(activity,"homePlatform")).isShown(),"home platform visible");
                method(cls,"searchPanel",android.view.View.class,android.view.View.class,String.class)
                        .invoke(activity,h,field(activity,"homePlatform"),"");
                return null;
            });
            Thread.sleep(650);
            ui(()->{
                android.view.ViewGroup bar=(android.view.ViewGroup)field(finder,"bar");
                android.widget.EditText input=(android.widget.EditText)field(finder,"input");
                android.view.View logo=(android.view.View)field(finder,"logo");
                require((int)field(activity,"page")==0 && bar.isShown() && logo.getTranslationX()==0 &&
                    (float)field(finder,"travel")>0 && logo.getRight()<=input.getLeft(),"search overlay, logo travels left without navigation");
                Object catalog=field(activity,"discover");
                ((android.util.LruCache<String,List<?>>)field(catalog,"pages")).put("search:0:QA piano",Collections.emptyList());
                input.setText("QA piano");
                method(finder.getClass(),"submit").invoke(finder);
                require((int)field(activity,"page")==1 && "QA piano".equals(field(catalog,"query")),"submit search");
                require(prefs.getString(key,"").contains("QA piano"),"platform history");
                activity.onBackPressed();
                require((int)field(activity,"page")==0,"return from search to home");
                return null;
            });
        }finally{
            SharedPreferences.Editor restore=prefs.edit().putString(key,history).putString("platformOrder",order);
            if(mask<0)restore.remove("quickPlatforms");else restore.putInt("quickPlatforms",mask);
            restore.commit();
        }
        Class<?> track=loader.loadClass(context.getPackageName()+".Track");
        long id=8_999_900_044L;
        Object song=fixture(track,id,"Gesture fixture",32000);
        ui(()->{
            put(field(service,"tracks"),id,song);
            method(cls,"openLibrary").invoke(activity);
            method(service.getClass(),"play",List.class,long.class).invoke(service,Collections.singletonList(id),id);
            return null;
        });
        await(()->currentId()==id && (Boolean)field(service,"playing"),"mini player audio");
        android.media.MediaPlayer clock=ui(()->(android.media.MediaPlayer)field(service,"player"));
        Thread.sleep(550);
        ui(()->{
            int slot=((List<?>)field(activity,"rows")).indexOf(((Map<?,?>)field(service,"tracks")).get(id));
            require(slot>=0,"fixture is in library");
            method(cls,"playRow",int.class).invoke(activity,slot);
            require((Boolean)field(activity,"expanded") && clock==field(service,"player") && clock.getCurrentPosition()>300,"current song tap expands");
            return null;
        });
        android.view.View mini=(android.view.View)field(activity,"mini");
        for(float x:new float[]{.01f,.26f,.68f,.805f,.93f,.996f}){
            Thread.sleep(380);
            ui(()->{method(cls,"expand",boolean.class).invoke(activity,false);return null;});
            Thread.sleep(360);
            ui(()->{
                dragMini(mini,x);
                require((Boolean)field(activity,"expanded") && clock==field(service,"player") && clock.isPlaying(),"mini swipe "+x);
                android.app.Dialog d=(android.app.Dialog)field(activity,"sheet");
                require(d==null || !d.isShowing(),"swipe did not click a button");return null;
            });
        }
        result.putInt("miniStartPositions",6);
        ui(()->{method(service.getClass(),"stopPlayback").invoke(service);return null;});
        centeredLyrics(result);
    }
    private int centerError(android.widget.ListView list,int i)throws Exception{
        android.view.View row=list.getChildAt(i-list.getFirstVisiblePosition());
        if(row==null)return 10000;
        return Math.abs(row.getTop()+(int)field(row,"center")-list.getHeight()/2);
    }
    // Check the visual center after the row transform. Gravity alone cannot catch
    // a non-current line shrinking towards the left edge instead of its center.
    private void checkLyricX(android.widget.ListView list,Bundle result){
        int samples=result.getInt("lyricLinesChecked");
        float max=result.getFloat("horizontalErrorPx");
        for(int i=0;i<list.getChildCount();i++){
            android.view.ViewGroup row=(android.view.ViewGroup)list.getChildAt(i);
            for(int j=0;j<row.getChildCount();j++){
                android.widget.TextView label=(android.widget.TextView)row.getChildAt(j);
                if(label.getVisibility()!=0)continue;
                android.text.Layout layout=label.getLayout();
                require(layout!=null,"lyric label layout");
                for(int l=0;l<layout.getLineCount();l++){
                    float x=(layout.getLineLeft(l)+layout.getLineRight(l))*.5f;
                    float[] point={label.getX()+label.getCompoundPaddingLeft()+x-label.getScrollX(),0};
                    row.getMatrix().mapPoints(point);
                    float dx=row.getLeft()+point[0]-list.getWidth()*.5f;
                    max=Math.max(max,Math.abs(dx));
                    require(Math.abs(dx)<=2,"lyric dx="+dx+"px scale="+row.getScaleX()+" pivot="+row.getPivotX());
                    samples++;
                }
            }
        }
        result.putInt("lyricLinesChecked",samples);
        result.putFloat("horizontalErrorPx",max);
    }
    private void centeredLyrics(Bundle result)throws Exception{
        Object lines=field(activity,"lines");
        Class<?> type=loader.loadClass(context.getPackageName()+".Lyrics");
        Method bind=method(lines.getClass(),"bind",type),position=method(lines.getClass(),"position",int.class);
        StringBuilder text=new StringBuilder();
        for(int i=0;i<32;i++)text.append("[00:").append(i).append("]Line ").append(i).append(i%5==0?" longer lyrics that wrap over two lines":"").append("\n");
        Method parse=method(type,"parse",byte[].class);
        Object original=parse.invoke(null,(Object)text.toString().getBytes("UTF-8"));
        Object translated=parse.invoke(null,(Object)"[00:01]第一段译文\n[00:15]中间的译文\n[00:31]最后一句".getBytes("UTF-8"));
        Object lyrics=method(type,"translated",type).invoke(original,translated);
        android.widget.ListView list=(android.widget.ListView)field(lines,"list");
        ui(()->{
            setField(activity,"showLyrics",false);
            ((android.view.View)field(activity,"mediaLayer")).setVisibility(8);
            ((android.view.View)lines).setVisibility(0);
            bind.invoke(lines,lyrics);
            return null;
        });
        Thread.sleep(450);
        for(int i:new int[]{0,1,30,31,15}){
            ui(()->{position.invoke(lines,i*1000+100);return null;});
            Thread.sleep(110);
            ui(()->{checkLyricX(list,result);return null;});
            Thread.sleep(340);
            int diff=ui(()->{checkLyricX(list,result);return centerError(list,i);});
            result.putInt("centerPx"+i,diff);
            require(diff<=2,"lyric "+i+" center error "+diff);
        }
        long t=SystemClock.uptimeMillis();
        ui(()->{
            int h=list.getHeight();
            sendTouch(list,t,t,0,h*.75f);sendTouch(list,t,t+150,2,h*.65f);sendTouch(list,t,t+350,2,h*.45f);
            return null;
        });
        Thread.sleep(3200);
        ui(()->{
            require((Boolean)field(lines,"browsing"),"finger held more than 3s");
            int focus=(int)field(lines,"focus");
            require(focus!=15,"manual drag preview");
            checkLyricX(list,result);
            position.invoke(lines,16100);
            require((int)field(lines,"focus")==focus,"clock never steals preview");
            sendTouch(list,t,SystemClock.uptimeMillis(),1,list.getHeight()*.45f);
            return null;
        });
        Thread.sleep(1400);
        long down=SystemClock.uptimeMillis();
        ui(()->{
            int h=list.getHeight();
            sendTouch(list,down,down,0,h*.7f);sendTouch(list,down,down+110,2,h*.61f);
            sendTouch(list,down,down+350,2,h*.5f);sendTouch(list,down,down+650,1,h*.5f);
            return null;
        });
        long released=SystemClock.uptimeMillis();
        Thread.sleep(2650);
        ui(()->{
            require((Boolean)field(lines,"browsing"),"second drag restarts the timer");
            checkLyricX(list,result);
            position.invoke(lines,20100);
            return null;
        });
        await(()->!(Boolean)field(lines,"browsing"),"automatic return");
        long elapsed=SystemClock.uptimeMillis()-released;
        result.putLong("returnAfterMs",elapsed);
        require(elapsed>=2950 && elapsed<3400,"release countdown "+elapsed);
        Thread.sleep(450);
        require(ui(()->{checkLyricX(list,result);return centerError(list,20);})<=2,"latest playing row recentered");
        require(result.getInt("lyricLinesChecked")>0,"measured horizontal alignment");
    }
    private void exercise() throws Exception {
        bindAndLaunch();
        Class<?> track = loader.loadClass(context.getPackageName() + ".Track");
        long firstId = 8_999_900_001L, lastId = 8_999_900_002L;
        Object first = fixture(track, firstId, "QA short local", 920);
        Object last = fixture(track, lastId, "QA next local", 8400);
        Constructor<?> c = track.getDeclaredConstructor(long.class, String.class, String.class, String.class, long.class, String.class);
        c.setAccessible(true);
        Object missing = c.newInstance(991_888_111_222L, "QA unavailable online", "QA", "", 10000L, "");
        long middle = (Long) field(missing,"id");
        // Keep the test deterministic and offline. It injects the same unavailable result
        // that the online resolver delivers on the main looper; it does not exercise a real platform.
        ExecutorService streams = (ExecutorService) field(service, "playbackNet");
        CountDownLatch held = new CountDownLatch(2);
        for (int i = 0; i < 2; i++) streams.submit(() -> {
            held.countDown();
            try { blockStreams.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });
        require(held.await(4, TimeUnit.SECONDS), "resolver workers held");
        List<Long> list = Arrays.asList(firstId, middle, lastId);
        ui(() -> {
            put(field(service,"tracks"), firstId, first);
            put(field(service,"tracks"), lastId, last);
            put(field(service,"savedCloud"), middle, missing);
            method(service.getClass(),"play",List.class,long.class).invoke(service,list,firstId);
            return null;
        });
        await(() -> currentId() == firstId && (Boolean) field(service,"playing"), "first local actually plays");
        await(() -> currentId() == middle && (Boolean) field(service,"wantsPlay"), "local completion advances into online");
        Object stale = ui(() -> field(service,"player"));
        ui(() -> {
            method(service.getClass(),"onlineFailed",String.class).invoke(service,"QA test: unavailable");
            return null;
        });
        await(() -> currentId() == lastId && (Boolean) field(service,"playing"), "online failure skipped to the next local");
        ui(() -> {
            method(service.getClass(),"stream",android.media.MediaPlayer.class,track,String.class)
                    .invoke(service,stale,missing,null);
            require(currentId() == lastId && (Boolean) field(service,"playing"), "stale URL result ignored");
            method(service.getClass(),"play",List.class,long.class).invoke(service,list,middle);
            Object original = field(service,"player");
            method(service.getClass(),"recoverStream",track,String.class).invoke(service,missing,"QA test: expired");
            require(field(service,"player") != original && (Boolean) field(service,"wantsPlay"), "first error replaces player and retries");
            method(service.getClass(),"recoverStream",track,String.class).invoke(service,missing,"QA test: still unavailable");
            require(currentId() == middle && !(Boolean) field(service,"wantsPlay"), "second error stops without skipping a manual selection");
            return null;
        });
    }

    private android.media.MediaPlayer clock;
    private int samples,previous,maxStall;
    private long lastAdvanced,audioStart;
    private int maxRegression;
    private void sampleAudio() throws Exception {
        require(field(service,"player")==clock && (Boolean)field(service,"playing") &&
                (Boolean)field(service,"wantsPlay") && clock.isPlaying(),"audio changed or paused");
        int ms=clock.getCurrentPosition();
        require((Long)field(service,"audioStarted")==audioStart,"audio was restarted");
        // Android's reported playhead can jitter as AudioTrack corrects its timestamp.
        // Require progress past the high-water mark and record the worst clock correction.
        maxRegression=Math.max(maxRegression,previous-ms);
        long now=SystemClock.elapsedRealtime();
        if(ms>previous+5){lastAdvanced=now;previous=ms;}
        maxStall=Math.max(maxStall,(int)(now-lastAdvanced));
        samples++;
    }
    private int waitPicture(Object picture) throws Exception {
        int[] drift={Integer.MAX_VALUE};
        long[] logged={0};
        StringBuilder trace=new StringBuilder();
        try{await(()->{
            sampleAudio();
            long now=SystemClock.elapsedRealtime();
            if(now-logged[0]>900){
                logged[0]=now;
                trace.append(" a=").append(clock.getCurrentPosition());
                android.media.MediaPlayer d=(android.media.MediaPlayer)field(picture,"decoder");
                if(field(picture,"localDecoder")!=null)trace.append(" local=").append(field(picture,"localFrameMs"));
                if(d!=null && (Boolean)field(picture,"prepared")){
                    trace.append(" v=").append(d.getCurrentPosition()).append(" seek=").append(field(picture,"seeking"))
                         .append(" frame=").append(field(picture,"frame")).append(" speed=").append(field(picture,"rate"));
                }
            }
            require(!(Boolean)field(picture,"failed"),"video decoder reported failure");
            if(!(Boolean)field(picture,"aligned"))return false;
            android.media.MediaPlayer decoder=(android.media.MediaPlayer)field(picture,"decoder");
            int ms=decoder==null?(int)field(picture,"localFrameMs"):decoder.getCurrentPosition();
            drift[0]=Math.abs(ms-clock.getCurrentPosition());
            return drift[0]<=150;
        },"picture within 150ms");}
        catch(AssertionError timeout){throw new AssertionError(timeout.getMessage()+" "+trace);}
        return drift[0];
    }
    private void checkArtwork(String label)throws Exception{
        Thread.sleep(650);
        android.graphics.Rect bounds=new android.graphics.Rect();
        String report=ui(()->{
            android.widget.ImageView art=(android.widget.ImageView)field(activity,"cover");
            require(art.isShown(),"cover hidden: "+label);
            int[] point=new int[2];art.getLocationInWindow(point);
            int x=point[0],y=point[1],w=art.getWidth(),h=art.getHeight();
            bounds.set(x+w/10,y+h/10,x+9*w/10,y+9*h/10);
            android.graphics.drawable.Drawable drawable=art.getDrawable();
            return label+" "+bounds+" drawable="+drawable.getClass().getSimpleName()
                    +" alpha="+drawable.getAlpha()+" matrix="+art.getImageMatrix()+" size="+drawable.getBounds();
        });
        android.graphics.Bitmap pixels=android.graphics.Bitmap.createBitmap(48,36,android.graphics.Bitmap.Config.ARGB_8888);
        int[] status={-1};CountDownLatch latch=new CountDownLatch(1);
        android.view.PixelCopy.request(activity.getWindow(),bounds,pixels,r->{status[0]=r;latch.countDown();},new Handler(Looper.getMainLooper()));
        require(latch.await(4,TimeUnit.SECONDS) && status[0]==0,"read window pixels");
        Set<Integer> colors=new HashSet<>();
        for(int x=0;x<48;x++)for(int y=0;y<36;y++)colors.add(pixels.getPixel(x,y));
        require(colors.size()>20,"blank cover "+report+" colors="+colors.size());
    }
    private void localVideo(Bundle result)throws Exception{
        bindAndLaunch();
        Class<?> tc=loader.loadClass(context.getPackageName()+".Track");
        long id=8_999_900_050L;
        File clip=new File(context.getCacheDir(),"qa-motion.mp4");
        try(InputStream in=getContext().getAssets().open("motion.mp4");FileOutputStream out=new FileOutputStream(clip)){
            byte[] data=new byte[65536];int n;
            while((n=in.read(data))>0)out.write(data,0,n);
        }
        Constructor<?> ctor=tc.getDeclaredConstructor(long.class,Uri.class,String.class,String.class,String.class,
                long.class,boolean.class,long.class,boolean.class);
        ctor.setAccessible(true);
        Object track=ctor.newInstance(id,Uri.fromFile(clip),"Motion","QA","",30000L,false,0L,false);
        setField(track,"video",true);
        Object picture=field(activity,"picture");
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        int mode=prefs.getInt("localVideo",0);
        try{
            ui(()->{
                prefs.edit().putInt("localVideo",0).apply();
                put(field(service,"tracks"),id,track);
                method(service.getClass(),"play",List.class,long.class).invoke(service,Collections.singletonList(id),id);
                method(activity.getClass(),"expand",boolean.class).invoke(activity,true);return null;
            });
            await(()->(Boolean)field(service,"playing") && currentId()==id,"local starts");
            ui(()->{
                clock=(android.media.MediaPlayer)field(service,"player");
                audioStart=(Long)field(service,"audioStarted");lastAdvanced=SystemClock.elapsedRealtime();
                return null;
            });
            result.putInt("localDrift",waitPicture(picture));
            result.putInt("localFrames",visibleFrames(picture));
            if(!arguments.getString("size","480x360").equals("480x360"))checkPortrait(picture,result);
            prefs.edit().putInt("localVideo",1).apply();
            await(()->field(picture,"decoder")==null && field(picture,"localDecoder")==null && field(activity,"currentArt")!=null,"local audio-only artwork");
            ui(()->{
                sampleAudio();
                android.view.View art=(android.view.View)field(activity,"cover");
                require(art.isShown() && Math.abs(art.getWidth()*9-art.getHeight()*16)<=10,"local cover cropped to 16:9");
                return null;
            });
            checkArtwork("audio-only");
            // Re-enter the same clip and collapse while the picture is visible.
            prefs.edit().putInt("localVideo",0).apply();
            result.putInt("reopenMs",waitPicture(picture));
            result.putInt("reopenFrames",visibleFrames(picture));
            result.putBoolean("videoTrackOnly",ui(()->field(picture,"localDecoder")!=null));
            ui(()->{method(service.getClass(),"seek",int.class).invoke(service,12800);previous=0;return null;});
            await(()->clock.getCurrentPosition()>=12700,"local seek");
            result.putInt("seekMs",waitPicture(picture));
            result.putInt("seekFrames",visibleFrames(picture));
            Method expand=method(activity.getClass(),"expand",boolean.class);
            ui(()->{expand.invoke(activity,false);return null;});
            Thread.sleep(520);
            Object audio=ctor.newInstance(id+1,Uri.fromFile(clip),"Album art","QA","",30000L,false,0L,false);
            ui(()->{
                put(field(service,"tracks"),id+1,audio);
                method(service.getClass(),"play",List.class,long.class).invoke(service,Collections.singletonList(id+1),id+1);
                return null;
            });
            await(()->(Boolean)field(service,"playing") && currentId()==id+1 && field(activity,"currentArt")!=null,"track after video");
            ui(()->{expand.invoke(activity,true);return null;});
            checkArtwork("switch after collapse");
            result.putBoolean("pixels",true);
        }finally{
            prefs.edit().putInt("localVideo",mode).commit();
            ui(()->{method(service.getClass(),"stopPlayback").invoke(service);return null;});
            clip.delete();
        }
    }
    private File cacheState(){return new File(context.getCacheDir(),"qa-cache-state");}
    // Exercise only the Android result handler. No provider login or credentials are involved.
    private void kugouProfileFixture()throws Exception{
        bindAndLaunch();
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        String key="kugou.web.name";
        require(!prefs.contains(key),"fixture requires an unsigned test device");
        String pkg=context.getPackageName();
        String name="QA KG "+UUID.randomUUID().toString().substring(0,8);
        String json="{playlist:{provider:'kugou',name:'test'},songs:[{id:'1123456789abcdef0123456789abcdef',title:'test'}]}";
        Object imported=method(loader.loadClass(pkg+".Kugou"),"readDesktop",InputStream.class)
                .invoke(null,new ByteArrayInputStream(json.getBytes("UTF-8")));
        Object kg=((List<?>)field(imported,"tracks")).get(0);
        Constructor<?> ctor=kg.getClass().getDeclaredConstructor(long.class,String.class,String.class,
                String.class,long.class,String.class);
        ctor.setAccessible(true);
        Object net=ctor.newInstance(991888116665L,"QA mixed","QA","",60000L,"");
        Method lists=method(service.getClass(),"playlists");
        ui(()->method(service.getClass(),"appendSongs",long.class,String.class,List.class)
                .invoke(service,-1L,name,Arrays.asList(net,kg,kg)));
        await(()->{
            List<?> all=(List<?>)lists.invoke(service);
            return !all.isEmpty() && name.equals(field(all.get(0),"name"));
        },"mixed playlist import");
        Object mixed=((List<?>)lists.invoke(service)).get(0);
        long listId=(long)field(mixed,"id");
        require(((List<?>)field(mixed,"ids")).size()==2,"duplicate recording skipped");
        try{
        ui(()->{
            Object panel=field(activity,"platforms");
            Object previous=field(panel,"selected");
            Method select=method(panel.getClass(),"select",previous.getClass());
            Method callback=method(activity.getClass(),"onActivityResult",int.class,int.class,Intent.class);
            Field fieldId=loader.loadClass(context.getPackageName()+".KugouWeb").getDeclaredField("REQUEST");
            fieldId.setAccessible(true);
            int request=fieldId.getInt(null);
            try{
                Intent display=new Intent().putExtra("name","Relaxer QA").putExtra("avatar","");
                callback.invoke(activity,request,android.app.Activity.RESULT_CANCELED,display);
                callback.invoke(activity,request,android.app.Activity.RESULT_OK,new Intent().putExtra("name","  "));
                require(!prefs.contains(key),"invalid result ignored");
                callback.invoke(activity,request,android.app.Activity.RESULT_OK,display);
                require("Relaxer QA".equals(prefs.getString(key,"")) &&
                        "KUGOU".equals(field(panel,"selected").toString()),"profile and source");
                method(activity.getClass(),"openProfile").invoke(activity);
                Object page=field(activity,"discover");
                require((Boolean)method(page.getClass(),"atProfile").invoke(page),"native profile");
                android.view.View actions=(android.view.View)field(page,"kugouActions");
                require(actions.getVisibility()==android.view.View.VISIBLE,"profile actions");
                android.widget.TextView[] tabs=(android.widget.TextView[])field(page,"groups");
                require(tabs[0].getText().toString().contains("已固定") &&
                        tabs[1].getText().toString().contains("本机歌单"),"local groups");
                tabs[1].performClick();
                Object local=null;
                for(Object item:(List<?>)field(page,"matches")){
                    if(name.equals(field(item,"title")))local=item;
                }
                require(local!=null,"imported playlist in profile");
                method(page.getClass(),"openItem",local.getClass()).invoke(page,local);
                require((long)field(field(activity,"playlists"),"selected")==listId,"open mixed list");
                activity.onBackPressed();
                require((int)field(activity,"page")==1 && (int)field(page,"groupIndex")==1,"return to same tab");
                method(panel.getClass(),"kugouMenu").invoke(panel);
                require(((android.app.Dialog)field(activity,"sheet")).isShowing(),"account sheet");
                method(activity.getClass(),"dismissSheet").invoke(activity);
                callback.invoke(activity,request,android.app.Activity.RESULT_OK,new Intent().putExtra("logout",true));
                require(!prefs.contains(key) && !prefs.contains("kugou.web.avatar"),"profile cleared");
                require(!(Boolean)method(page.getClass(),"atProfile").invoke(page),"profile closes on logout");
            }finally{
                prefs.edit().remove(key).remove("kugou.web.avatar").apply();
                select.invoke(panel,previous);
            }
            return null;
        });
        }finally{
            ui(()->method(service.getClass(),"changeList",long.class,String.class,List.class,boolean.class,String.class)
                    .invoke(service,listId,null,null,false,"QA cleanup"));
            await(()->method(service.getClass(),"playlist",long.class).invoke(service,listId)==null,"remove fixture");
        }
    }
    private void excerptRestore(Bundle result)throws Exception{
        bindAndLaunch();
        Object song=ui(()->method(service.getClass(),"current").invoke(service));
        require(song!=null && "7714189045069498420".equals(field(song,"mid")),"restored share ID");
        Method position=method(service.getClass(),"position");
        int stored=ui(()->(Integer)position.invoke(service));
        result.putInt("originalPositionMs",stored);
        require(stored>=91000 && stored<103000,"original checkpoint");
        ui(()->{method(service.getClass(),"resume").invoke(service);return null;});
        await(()->(Boolean)field(service,"playing"),"restarted excerpt");
        int relative=ui(()->(Integer)position.invoke(service));
        result.putInt("relativePositionMs",relative);
        require(Math.abs(relative+81408-stored)<1300 && (Boolean)field(service,"preview"),"relative playhead after restart");
        ui(()->{method(service.getClass(),"stopPlayback").invoke(service);return null;});
    }
    private void publicTrack(String phase,Bundle report)throws Exception{
        bindAndLaunch();
        String pkg=context.getPackageName();
        Class<?> tc=loader.loadClass(pkg+".Track"),cloud=loader.loadClass(pkg+".CloudMusic"),
                platform=loader.loadClass(pkg+".MusicPlatform"),cache=loader.loadClass(pkg+".PlaybackCache"),
                files=loader.loadClass(pkg+".MusicFiles");
        boolean kg=phase.startsWith("kg"),full=phase.equals("kgFull") || phase.equals("kgListTrack"),middle=phase.endsWith("Middle");
        String term=full?"周杰伦":kg?"https://m.kugou.com/mixsong/"+(middle?"j3uem17":"j75pvef")+".html":
                middle?"7714189045069498420":"6716961204960512001";
        Object p=platform.getEnumConstants()[kg?3:4];
        Method play=method(service.getClass(),"playCatalog",List.class,tc,boolean.class);
        Method songs=method(cloud,"songs",platform,int.class,long.class,String.class);
        Method cached=method(cache,"available",Context.class,tc);
        Method duration=method(service.getClass(),"duration"),position=method(service.getClass(),"position");
        Method seek=method(service.getClass(),"seek",int.class);
        List<?> matches;
        if(phase.equals("kgListTrack")){
            // Public recording, fed through the registered playlist parser. No user session.
            org.json.JSONObject hit=new org.json.JSONObject().put("song_id","453046").put("album_id","2606360")
                    .put("song_name","千山万水").put("singer_name","周杰伦").put("duration",247000);
            Map<Long,Object> rows=new LinkedHashMap<>();
            method(loader.loadClass(pkg+".KugouApi"),"append",Map.class,org.json.JSONArray.class)
                    .invoke(null,rows,new org.json.JSONArray().put(hit));
            matches=new ArrayList<>(rows.values());
        }else matches=(List<?>)songs.invoke(null,p,0,0L,term);
        Object candidate=null;
        for(Object t:matches)if(!full || "千山万水".equals(field(t,"title"))){candidate=t;break;}
        require(candidate!=null,"public test song not found");
        Object song=candidate;
        long id=(Long)field(song,"id"),original=(Long)field(song,"duration");
        report.putString("title",(String)field(song,"title"));
        report.putLong("originalMs",original);
        method(cache,"clear",Context.class,platform).invoke(null,context,p);
        await(()->!(Boolean)cached.invoke(null,context,song),"cache reset");
        ui(()->{play.invoke(service,Collections.singletonList(song),song,false);return null;});
        await(()->currentId()==id && (Boolean)field(service,"playing"),"streaming started");
        int len=ui(()->(Integer)duration.invoke(service)),base=(Integer)field(service,"clipBase"),
                offset=(Integer)field(service,"lyricOffset");
        boolean trial=(Boolean)field(service,"preview");
        report.putBoolean("preview",trial);
        report.putInt("durationMs",len);report.putInt("mediaBaseMs",base);report.putInt("lyricMs",offset);
        require(trial!=full,"incorrect stream type");
        require(Math.abs(len-(full?original:kg?60000:30000))<1800,"incorrect stream length");
        require(Math.abs(offset-(middle?kg?61200:81408:0))<100,"lyric offset");
        require(base==(kg && middle?61200:0),"file start");
        int start=ui(()->(Integer)position.invoke(service));
        Thread.sleep(1250);
        int step=ui(()->(Integer)position.invoke(service))-start;
        report.putInt("progressMs",step);
        require(start<3000 && step>=500 && step<2600,"actual playback clock");
        ui(()->{seek.invoke(service,10300);return null;});
        await(()->Math.abs((Integer)position.invoke(service)-10300)<1300,"seek inside excerpt");
        int raw=ui(()->((android.media.MediaPlayer)field(service,"player")).getCurrentPosition());
        report.putInt("seekInFileMs",raw);
        require(Math.abs(raw-base-10300)<1800,"native seek mismatch");
        await(()->((Map<?,?>)field(service,"savedCloud")).get(id)!=null,"recent persisted");
        Object saved=ui(()->((Map<?,?>)field(service,"savedCloud")).get(id));
        require(Math.abs((Long)field(saved,"duration")-original)<1800 && field(song,"mid").equals(field(saved,"mid")),"recording metadata");
        if(trial){
            require(field(service,"audioStream")==null && !(Boolean)cached.invoke(null,context,song),"sample leaked into cache");
            try{
                method(files,"address",Context.class,tc,int.class).invoke(null,context,song,0);
                throw new AssertionError("preview allowed for download");
            }catch(InvocationTargetException ex){
                Throwable cause=ex.getCause();
                require(cause instanceof IOException && cause.getMessage()!=null && cause.getMessage().contains("试听"),"denied for wrong reason");
                report.putBoolean("downloadRejected",true);
            }
        }else{
            await(()->(Boolean)cached.invoke(null,context,song),"full stream cached");
            report.putBoolean("completeCache",true);
        }
        ui(()->{
            method(service.getClass(),"stopPlayback").invoke(service);
            method(service.getClass(),"saveOnExit").invoke(service);
            return null;
        });
    }
    private void cacheWrite(Bundle result)throws Exception{
        bindAndLaunch();
        String pkg=context.getPackageName();
        Class<?> tc=loader.loadClass(pkg+".Track"),cloud=loader.loadClass(pkg+".CloudMusic");
        Class<?> platform=loader.loadClass(pkg+".MusicPlatform"),cache=loader.loadClass(pkg+".PlaybackCache");
        Method play=method(service.getClass(),"playCatalog",List.class,tc,boolean.class);
        Method find=method(cache,"find",Context.class,tc,int.class);
        Method songs=method(cloud,"songs",platform,int.class,long.class,String.class);
        Class<?> quality=loader.loadClass(pkg+".Quality");
        int q=(Integer)method(quality,"audio",Context.class).invoke(null,context);
        List<?> candidates=(List<?>)songs.invoke(null,platform.getEnumConstants()[0],0,0L,"");
        Map<?,?> urls=(Map<?,?>)method(cloud,"streams",Context.class,List.class,int.class).invoke(null,context,candidates,q);
        Object chosen=null;
        for(Object t:candidates)if(urls.containsKey(field(t,"cloudId")) && !(Boolean)field(t,"vip")){
            chosen=t;break;
        }
        if(chosen==null)for(Object t:candidates)if(urls.containsKey(field(t,"cloudId"))){chosen=t;break;}
        require(chosen!=null,"public catalog provided no complete audio");
        Object song=chosen;
        Method clear=method(cache,"clear",Context.class,platform);
        clear.invoke(null,context,(Object)null);
        await(()->(Long)method(cache,"size").invoke(null)==0L,"cache cleared");
        ui(()->{play.invoke(service,Collections.singletonList(song),song,false);return null;});
        await(()->(Boolean)field(service,"playing"),"streaming audio started");
        require(ui(()->field(service,"audioStream")!=null),"expected read-through stream");
        await(()->find.invoke(null,context,song,q)!=null,"complete file published");
        long id=(Long)field(song,"id");
        await(()->method(service.getClass(),"local",long.class).invoke(service,id)!=null,"recent persisted");
        require(find.invoke(null,context,song,(q+1)%4)==null,"different quality must not hit");
        Class<?> bili=loader.loadClass(pkg+".Bilibili");
        Object original=((List<?>)songs.invoke(null,platform.getEnumConstants()[2],0,0L,"BV1qW4y1a7fU")).get(0);
        List<?> parts=(List<?>)method(bili,"parts",tc).invoke(null,original);
        Object second=parts.get(1);
        long partId=(Long)field(second,"id");
        int tier=(Integer)method(quality,"videoAudio",Context.class).invoke(null,context);
        ui(()->{play.invoke(service,Collections.singletonList(second),second,false);return null;});
        await(()->(Boolean)field(service,"playing") && currentId()==partId,"P2 audio started");
        await(()->find.invoke(null,context,second,tier)!=null,"complete P2 audio cached");
        require(find.invoke(null,context,parts.get(0),tier)==null,"P1 must not hit P2");
        result.putLong("partBytes",((File)find.invoke(null,context,second,tier)).length());
        try(DataOutputStream out=new DataOutputStream(new FileOutputStream(cacheState()))){
            out.writeLong(id);out.writeInt(android.os.Process.myPid());out.writeLong(partId);
        }
        result.putLong("cachedBytes",((File)find.invoke(null,context,song,q)).length());
        ui(()->{method(service.getClass(),"stopPlayback").invoke(service);return null;});
    }
    private void cacheOffline(Bundle result)throws Exception{
        bindAndLaunch();
        long id,partId;
        try(DataInputStream in=new DataInputStream(new FileInputStream(cacheState()))){
            id=in.readLong();require(in.readInt()!=android.os.Process.myPid(),"must be a new process");partId=in.readLong();
        }
        ui(()->{
            method(service.getClass(),"play",List.class,long.class).invoke(service,Collections.singletonList(partId),partId);
            return null;
        });
        await(()->currentId()==partId && (Boolean)field(service,"playing") && field(service,"playingCache")!=null,"offline Bilibili part");
        result.putBoolean("offlineP2",true);
        ui(()->{
            method(service.getClass(),"play",List.class,long.class).invoke(service,Collections.singletonList(id),id);
            return null;
        });
        await(()->currentId()==id && (Boolean)field(service,"playing"),"offline replay from recent");
        ui(()->{
            require(field(service,"playingCache")!=null && field(service,"audioStream")==null,"replaying cache file");
            method(service.getClass(),"seek",int.class).invoke(service,12500);
            return null;
        });
        await(()->(Integer)method(service.getClass(),"position").invoke(service)>=13000,"offline seek and advance");
        Class<?> cache=loader.loadClass(context.getPackageName()+".PlaybackCache");
        method(cache,"clear",Context.class,loader.loadClass(context.getPackageName()+".MusicPlatform")).invoke(null,context,(Object)null);
        await(()->(Long)method(cache,"size").invoke(null)==0L,"purge published files");
        await(()->(Integer)method(service.getClass(),"position").invoke(service)>=14000,"open file survives purge");
        ui(()->{
            result.putInt("offlinePosition",(Integer)method(service.getClass(),"position").invoke(service));
            method(service.getClass(),"stopPlayback").invoke(service);
            return null;
        });
        cacheState().delete();
    }
    private Object fixtureSource()throws Exception{
        Class<?> source=loader.loadClass(context.getPackageName()+".Quality$Source");
        Constructor<?> ctor=source.getDeclaredConstructor(String.class,int.class);
        ctor.setAccessible(true);
        return ctor.newInstance("https://127.0.0.1:1/unused",0);
    }
    private int visibleFrames(Object picture)throws Exception{
        java.util.Set<Long> timestamps=new java.util.HashSet<>();
        for(int i=0;i<18;i++){
            Thread.sleep(80);
            ui(()->{
                sampleAudio();
                android.view.TextureView view=(android.view.TextureView)field(picture,"texture");
                android.view.View image=(android.view.View)field(activity,"cover");
                if(view!=null && view.isAvailable() && view.isShown() && !image.isShown()
                        && ((android.view.View)picture).getAlpha()>.9f){
                    timestamps.add(view.getSurfaceTexture().getTimestamp());
                }
                return null;
            });
        }
        require(timestamps.size()>=5,"stalled or obscured video, unique visible frames="+timestamps.size());
        return timestamps.size();
    }
    private int frameHash(Object picture)throws Exception{
        android.graphics.Rect bounds=ui(()->{
            android.view.View v=(android.view.View)picture;
            int[] origin=new int[2];v.getLocationInWindow(origin);
            return new android.graphics.Rect(origin[0],origin[1],origin[0]+v.getWidth(),origin[1]+v.getHeight());
        });
        android.graphics.Bitmap pixels=android.graphics.Bitmap.createBitmap(54,96,android.graphics.Bitmap.Config.ARGB_8888);
        int[] status={-1};CountDownLatch latch=new CountDownLatch(1);
        android.view.PixelCopy.request(activity.getWindow(),bounds,pixels,r->{status[0]=r;latch.countDown();},new Handler(Looper.getMainLooper()));
        require(latch.await(4,TimeUnit.SECONDS) && status[0]==0,"read displayed video");
        int[] data=new int[54*96];pixels.getPixels(data,0,54,0,0,54,96);pixels.recycle();
        return Arrays.hashCode(data);
    }
    private void checkPortrait(Object picture,Bundle result)throws Exception{
        ui(()->{
            android.view.View v=(android.view.View)picture;
            int w=v.getWidth(),h=v.getHeight();
            result.putString("display",w+"x"+h);
            require(w>0 && h>w && Math.abs((double)w/h-9.0/16)<.03,"wrong portrait bounds "+w+"x"+h);
            v.performClick();
            android.app.Dialog dialog=(android.app.Dialog)field(activity,"sheet");
            require(!(Boolean)field(activity,"showingParts") && (dialog==null || !dialog.isShowing()),"single clip stays on screen");
            return null;
        });
        Set<Integer> hashes=new HashSet<>();
        for(int i=0;i<6;i++){
            Thread.sleep(160);
            ui(()->{sampleAudio();return null;});
            hashes.add(frameHash(picture));
        }
        result.putInt("distinctWindowFrames",hashes.size());
        require(hashes.size()>1,"no motion in actual portrait viewport");
    }
    private void videoSync(Bundle result)throws Exception {
        bindAndLaunch();
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        int mode=prefs.getInt("cloudVideo",0);
        boolean remember=prefs.getBoolean("remember",true);
        Object picture=field(activity,"picture");
        Class<?> billi=loader.loadClass(context.getPackageName()+".Bilibili");
        Object video=((List<?>)method(billi,"songs",int.class,long.class,String.class)
                .invoke(null,0,0L,arguments.getString("bv","BV1qW4y1a7fU"))).get(0);
        Method play=method(service.getClass(),"playCatalog",List.class,video.getClass(),boolean.class);
        Method expand=method(activity.getClass(),"expand",boolean.class);
        Method toggle=method(service.getClass(),"toggle");
        Method current=method(service.getClass(),"current");
        try{
            prefs.edit().putInt("cloudVideo",0).putBoolean("remember",false).commit();
            ui(()->{
                play.invoke(service,Collections.singletonList(video),video,false);
                expand.invoke(activity,true);return null;
            });
            await(()->{
                if(!(Boolean)field(service,"playing")){
                    require((Long)field(picture,"id")==0,"picture must wait for audio");return false;
                }
                require((Integer)field(current.invoke(service),"songType")==1,"remember off starts at P1");
                clock=(android.media.MediaPlayer)field(service,"player");
                audioStart=(Long)field(service,"audioStarted");
                lastAdvanced=SystemClock.elapsedRealtime();return true;
            },"Bilibili audio starts first");
            result.putInt("firstDriftMs",waitPicture(picture));
            result.putInt("initialFrames",visibleFrames(picture));
            if(arguments.containsKey("bv")){
                checkPortrait(picture,result);
                result.putInt("continuedFrames",visibleFrames(picture));
                ui(()->{
                    // Simulate a device that sends frames but misses the seek-complete callback.
                    method(picture.getClass(),"showPicture",boolean.class).invoke(picture,false);
                    setField(picture,"seeking",true);
                    setField(picture,"frames",0);
                    return null;
                });
                result.putInt("missedCallbackDrift",waitPicture(picture));
                ui(()->{method(service.getClass(),"seek",int.class).invoke(service,24000);previous=0;return null;});
                await(()->clock.getCurrentPosition()>=23900,"portrait audio seek");
                result.putInt("afterSeekMs",waitPicture(picture));
                result.putInt("afterSeekFrames",visibleFrames(picture));
                return;
            }
            ui(()->{
                Object before=field(picture,"decoder");
                // A solitary frame following each failed seek must not keep a frozen decoder alive.
                setField(picture,"lastMotion",SystemClock.elapsedRealtime()-5000);
                setField(picture,"lastFrame",SystemClock.elapsedRealtime());
                method(picture.getClass(),"follow",service.getClass(),long.class).invoke(picture,service,SystemClock.elapsedRealtime());
                require(field(picture,"decoder")!=before,"stuck picture rebuilds independently");
                sampleAudio();return null;
            });
            result.putInt("stallRecoveryDrift",waitPicture(picture));
            result.putInt("stallRecoveryFrames",visibleFrames(picture));
            for(int round=0;round<3;round++){
                ui(()->{sampleAudio();expand.invoke(activity,false);return null;});
                for(int i=0;i<9;i++){Thread.sleep(55);ui(()->{sampleAudio();return null;});}
                ui(()->{
                    sampleAudio();require(field(picture,"decoder")==null,"collapsed releases silent picture");
                    expand.invoke(activity,true);return null;
                });
                result.putInt("reopen"+round+"Ms",waitPicture(picture));
            }
            ui(()->{
                sampleAudio();
                require(!(Boolean)field(field(service,"listening"),"sought"),"opening the picture sought the audio");
                method(service.getClass(),"seek",int.class).invoke(service,42000);
                previous=0;return null;
            });
            await(()->clock.getCurrentPosition()>=41900,"audio seek");
            result.putInt("afterSeekMs",waitPicture(picture));
            result.putInt("afterSeekFrames",visibleFrames(picture));
            Method buffering=method(service.getClass(),"audioBuffering",boolean.class);
            ui(()->{buffering.invoke(service,true);return null;});
            await(()->{sampleAudio();return (Long)field(picture,"id")==0 && field(picture,"decoder")==null;},
                    "sustained audio buffering yields video decoder");
            ui(()->{buffering.invoke(service,false);return null;});
            Thread.sleep(400);
            ui(()->{sampleAudio();require((Long)field(picture,"id")==0,"audio recovery head start");return null;});
            await(()->{sampleAudio();return (Long)field(picture,"id")!=0;},"video retries after audio recovers");
            result.putInt("afterSimulatedBufferMs",waitPicture(picture));
            ui(()->{
                sampleAudio();
                ((android.view.View)picture).performClick();
                require((Boolean)field(activity,"showingParts"),"picture opens inline list");
                return null;
            });
            Thread.sleep(430);
            ui(()->{
                sampleAudio();
                require(field(picture,"decoder")==null,"parts release only picture");
                android.app.Dialog dialog=(android.app.Dialog)field(activity,"sheet");
                require(dialog==null || !dialog.isShowing(),"no video dialog");
                Object panel=field(activity,"inlineParts");
                android.widget.EditText search=(android.widget.EditText)field(panel,"query");
                android.widget.ListView list=(android.widget.ListView)field(panel,"list");
                require(search.isShown() && list.getChildCount()>0 && list.getCount()>102,"embedded list visible");
                result.putInt("partCount",list.getCount());
                search.setText("P102");
                require(list.getCount()==1 && (int)field(list.getItemAtPosition(0),"songType")==102,"exact search");
                String title=(String)field(list.getItemAtPosition(0),"title");
                search.setText(title.substring(title.indexOf("·")+1).trim());
                require(list.getCount()>=1,"title search");
                search.setText("P99999");
                require(list.getCount()==0,"no match");
                activity.onBackPressed();
                require(!(Boolean)field(activity,"showingParts") && (Boolean)field(activity,"expanded"),"back to player");
                return null;
            });
            result.putInt("partsReturnDrift",waitPicture(picture));
            result.putInt("maxReportedClockCorrectionMs",maxRegression);
            require(maxRegression<350 && maxStall<700,"audio clock discontinuity "+maxRegression+" / "+maxStall);
            result.putInt("maxObservedStallMs",maxStall);
            result.putInt("playingSamples",samples);
            ui(()->{toggle.invoke(service);return null;});
            await(()->!(Boolean)field(service,"playing"),"manual pause");
            int stopped=ui(()->clock.getCurrentPosition());
            ui(()->{((android.view.View)field(activity,"mediaLayer")).performClick();return null;});
            Thread.sleep(390);
            ui(()->{
                Object panel=field(activity,"inlineParts");
                android.widget.ListView list=(android.widget.ListView)field(panel,"list");
                list.performItemClick(list.getChildAt(0),0,list.getItemIdAtPosition(0));
                require(field(service,"player")==clock && !clock.isPlaying() && Math.abs(clock.getCurrentPosition()-stopped)<100,"same P preserves pause");
                prefs.edit().putInt("cloudVideo",1).putBoolean("remember",true).apply();
                return null;
            });
            Thread.sleep(410);
            ui(()->{
                ((android.view.View)field(activity,"cover")).performClick();
                Object panel=field(activity,"inlineParts");
                ((android.widget.EditText)field(panel,"query")).setText("P02");
                return null;
            });
            Thread.sleep(380);
            ui(()->{
                Object panel=field(activity,"inlineParts");
                android.widget.ListView list=(android.widget.ListView)field(panel,"list");
                require(list.getCount()==1 && list.isShown(),"audio-only cover search");
                list.performItemClick(list.getChildAt(0),0,list.getItemIdAtPosition(0));
                require(!(Boolean)field(activity,"showingParts"),"play returns to picture");
                return null;
            });
            await(()->(Boolean)field(service,"playing") && (Integer)field(current.invoke(service),"songType")==2,"P2 plays");
            Thread.sleep(2300);
            if(ui(()->field(activity,"currentArt")!=null)){checkArtwork("Bilibili audio-only");result.putBoolean("cloudPixels",true);}
            int saved=ui(()->{
                require((Long)field(picture,"id")==0 && field(picture,"decoder")==null,"audio-only skips picture");
                android.view.View cover=(android.view.View)field(activity,"cover");
                require(cover.isShown() && Math.abs(cover.getWidth()*9-cover.getHeight()*16)<=10,"16:9 cover");
                require(((android.widget.ImageView)cover).getImageAlpha()==255,"opaque cover after playback");
                toggle.invoke(service);
                return (Integer)method(service.getClass(),"position").invoke(service);
            });
            require(saved>1100,"P2 progresses");
            ui(()->{
                require(((List<?>)method(service.getClass(),"queueItems").invoke(service)).size()==result.getInt("partCount"),"search preserves sequence");
                method(service.getClass(),"onTaskRemoved",Intent.class).invoke(service,new Intent());return null;
            });
            result.putInt("P2SavedMs",saved);
            SharedPreferences transport=context.getSharedPreferences("transport",0);
            require(!transport.contains("position") && !transport.contains("online_resume"),"only active P bookmark");
            require(Math.abs(transport.getInt("mix_position",0)-saved)<200,"saved P2 at exit");
        }finally{
            prefs.edit().putInt("cloudVideo",mode).putBoolean("remember",remember).commit();
            ui(()->{method(service.getClass(),"stopPlayback").invoke(service);return null;});
        }
    }

    private void partRestore(Bundle result)throws Exception{
        bindAndLaunch();
        Method current=method(service.getClass(),"current"),position=method(service.getClass(),"position");
        SharedPreferences sound=context.getSharedPreferences("sound",0);
        boolean old=sound.getBoolean("remember",true);
        try{
            sound.edit().putBoolean("remember",true).apply();
            Object part=ui(()->{
                Object t=current.invoke(service);
                require((int)field(t,"songType")==2 && !(Boolean)field(service,"wantsPlay"),"restore paused P2 after restart");
                int resume=(int)position.invoke(service);
                result.putInt("P2RestoredMs",resume);
                require(resume>1100,"P2 playhead restored");
                method(service.getClass(),"toggle").invoke(service);
                return t;
            });
            await(()->(Boolean)field(service,"playing") && (int)position.invoke(service)>=result.getInt("P2RestoredMs")-150,"resume actual P2");
            ui(()->{method(service.getClass(),"advance",boolean.class).invoke(service,true);return null;});
            await(()->(Boolean)field(service,"playing") && (int)field(current.invoke(service),"songType")==3,"filtered selection continues to P3");
            ui(()->{method(service.getClass(),"previous").invoke(service);return null;});
            await(()->(Boolean)field(service,"playing") && (int)field(current.invoke(service),"songType")==2,"previous goes to P2");
            int next=ui(()->(int)position.invoke(service));
            result.putInt("switchedBackMs",next);require(next<700,"return to P2 starts fresh");
            Class<?> billi=loader.loadClass(context.getPackageName()+".Bilibili");
            Object video=((List<?>)method(billi,"songs",int.class,long.class,String.class)
                    .invoke(null,0,0L,field(part,"mid"))).get(0);
            ui(()->{
                method(service.getClass(),"playCatalog",List.class,video.getClass(),boolean.class)
                        .invoke(service,Collections.singletonList(video),video,false);
                return null;
            });
            await(()->(Boolean)field(service,"playing") && (int)field(current.invoke(service),"songType")==1,"reopening BV starts at P1");
            require(ui(()->(int)position.invoke(service))<700,"fresh P1");
            require(context.getSharedPreferences("video_progress",0).getAll().isEmpty(),"no per-BV progress");
        }finally{
            sound.edit().putBoolean("remember",old).commit();
            ui(()->{method(service.getClass(),"stopPlayback").invoke(service);return null;});
        }
    }
    private void profilePages()throws Exception{
        Object catalog=field(activity,"discover"),platforms=field(activity,"platforms");
        Object original=field(platforms,"selected");
        Class<?> provider=original.getClass();
        Class<?> item=loader.loadClass(context.getPackageName()+".CatalogItem");
        Constructor<?> create=item.getDeclaredConstructor(int.class,long.class,String.class,String.class,String.class,String.class);
        create.setAccessible(true);
        Object self=create.newInstance(1,0L,"","晚风与海岸","","自建歌单 · 12首");
        Object saved=create.newInstance(1,-1L,"","沿途的声音","","收藏歌单 · 6首");
        setField(saved,"subscribed",true);
        try{
            for(String name:new String[]{"NETEASE","QQ","BILIBILI"}){
                boolean bili=name.equals("BILIBILI");
                ui(()->{
                    Object platform=Arrays.stream(provider.getEnumConstants()).filter(p->p.toString().equals(name)).findFirst().get();
                    setField(platforms,"selected",platform);
                    method(catalog.getClass(),"openProfile").invoke(catalog);
                    setField(catalog,"profileLists",Arrays.asList(self,saved));
                    setField(catalog,"profileAt",SystemClock.elapsedRealtime());
                    setField(activity,"collectionOrigin",3);
                    setField(activity,"page",1);
                    method(activity.getClass(),"filter").invoke(activity);
                    method(catalog.getClass(),"bindProfile",String.class,String.class,String.class,boolean.class)
                        .invoke(catalog,"Relaxer","今天也有一段旋律值得收藏。","",true);
                    return null;
                });
                waitForIdleSync();
                ui(()->{
                    Object card=field(catalog,"profileHeader");
                    require(((android.view.View)card).isShown(),"profile visible");
                    require(((android.view.ViewGroup)card).getChildCount()==3,"profile has only avatar, name and signature");
                    android.view.ViewGroup header=(android.view.ViewGroup)field(catalog,"header");
                    require(header.getChildAt(3).isClickable() && header.getChildAt(3).isShown(),"platform switch in toolbar");
                    require(((List<?>)field(catalog,"matches")).size()==(bili?2:1),"profile first category");
                    android.view.View[] tabs=(android.view.View[])field(catalog,"groups");
                    tabs[1].performClick();
                    require(tabs[1].isSelected() && !tabs[0].isSelected(),"profile category changes");
                    List<?> rows=(List<?>)field(catalog,"matches");
                    require(bili?rows.isEmpty():rows.equals(Collections.singletonList(saved)),"profile second category");
                    tabs[0].performClick();
                    require((Boolean)method(catalog.getClass(),"back").invoke(catalog) && (Integer)field(activity,"page")==3,"profile returns to My Music");
                    return null;
                });
            }
        }finally{ui(()->{setField(platforms,"selected",original);return null;});}
    }

    private void dailyCover() throws Exception {
        ui(()->{
            Object home=field(activity,"home");
            android.widget.ImageView art=(android.widget.ImageView)field(home,"landscape");
            android.view.View card=(android.view.View)art.getParent();
            android.graphics.drawable.Drawable saved=art.getDrawable();
            try{
                // In a ScrollView the card receives an exact width and an unbounded height.
                for(int dp:new int[]{288,380}){
                    int width=Math.round(dp*context.getResources().getDisplayMetrics().density);
                    int w=android.view.View.MeasureSpec.makeMeasureSpec(width,android.view.View.MeasureSpec.EXACTLY);
                    art.setImageDrawable(null);
                    card.measure(w,0);
                    int height=card.getMeasuredHeight();
                    require(height>0,"daily text sets a nonzero height");
                    for(int[] size:new int[][]{{768,768},{384,1024},{1536,256}}){
                        art.setImageBitmap(android.graphics.Bitmap.createBitmap(size[0],size[1],android.graphics.Bitmap.Config.RGB_565));
                        card.measure(w,0);
                        require(card.getMeasuredHeight()==height,"cover changed daily card height from "+height+" to "+card.getMeasuredHeight());
                        card.layout(0,0,width,height);
                        require(art.getWidth()==width && art.getHeight()==height,"cover fills card");
                        android.graphics.RectF rect=new android.graphics.RectF(art.getDrawable().getBounds());
                        art.getImageMatrix().mapRect(rect);
                        require(Math.abs(rect.centerX()-width*.5f)<=1 && Math.abs(rect.centerY()-height*.5f)<=1,"centered crop");
                        require(rect.width()>=width-1 && rect.height()>=height-1 &&
                                (Math.abs(rect.width()-width)<=1 || Math.abs(rect.height()-height)<=1),"full bleed without extra zoom");
                        require(Math.abs(rect.width()/rect.height()-(float)size[0]/size[1])<.01f,"original aspect ratio");
                    }
                }
            }finally{art.setImageDrawable(saved);card.requestLayout();}
            return null;
        });
    }

    @SuppressWarnings("unchecked")
    private void playlistBackdrop(Bundle result)throws Exception{
        bindAndLaunch();
        String pkg=context.getPackageName();
        Object catalog=field(activity,"discover"),bg=field(activity,"browseBackground");
        Object net=loader.loadClass(pkg+".MusicPlatform").getEnumConstants()[0];
        Class<?> entry=loader.loadClass(pkg+".CloudMusic$Playlist");
        Constructor<?> make=entry.getDeclaredConstructor(net.getClass(),long.class,String.class,String.class);
        make.setAccessible(true);
        String a="https://p1.music.126.net/qa-red.jpg",b="https://p1.music.126.net/qa-blue.jpg";
        Object red=make.newInstance(net,100L,"Red",a),blue=make.newInstance(net,101L,"Blue",b);
        Object empty=make.newInstance(net,102L,"Empty","");
        Method open=method(activity.getClass(),"openCollection",entry);
        Method change=method(catalog.getClass(),"openCollection",entry);
        Method refresh=method(activity.getClass(),"refreshPlaylistBackdrop");
        android.util.LruCache<String,List<?>> pages=(android.util.LruCache<String,List<?>>)field(catalog,"pages");
        android.util.LruCache<String,android.graphics.Bitmap> cache=
                (android.util.LruCache<String,android.graphics.Bitmap>)field(catalog,"cache");
        SharedPreferences settings=context.getSharedPreferences("sound",0);
        String option="playlistBackground";
        boolean existed=settings.contains(option),was=settings.getBoolean(option,true);
        try{
            ui(()->{
                settings.edit().putBoolean(option,true).apply();
                method(activity.getClass(),"openPlaylists").invoke(activity);
                for(int n=100;n<=102;n++)pages.put("list:NETEASE:"+n,Collections.emptyList());
                android.graphics.Bitmap square=android.graphics.Bitmap.createBitmap(200,200,android.graphics.Bitmap.Config.ARGB_8888);
                square.eraseColor(0xffff0000);
                android.graphics.Bitmap wide=android.graphics.Bitmap.createBitmap(320,180,android.graphics.Bitmap.Config.ARGB_8888);
                wide.eraseColor(0xff0000ff);
                cache.put("256:"+a,square);cache.put("256:"+b,wide);
                open.invoke(activity,red);
                change.invoke(catalog,blue);
                return null;
            });
            await(()->(float)field(bg,"amount")==1,"cover fade in");
            ui(()->{
                android.graphics.Bitmap image=(android.graphics.Bitmap)field(bg,"cover");
                require(image.getWidth()==192 && image.getHeight()==108,"wide aspect preserved");
                require(image.getPixel(96,54)==0xff0000ff,"latest cover wins");
                int h=(int)field(bg,"bandHeight");
                android.graphics.drawable.Drawable drawable=(android.graphics.drawable.Drawable)bg;
                int w=drawable.getBounds().width();
                android.graphics.Bitmap sample=android.graphics.Bitmap.createBitmap(w,h+2,android.graphics.Bitmap.Config.ARGB_8888);
                drawable.draw(new android.graphics.Canvas(sample));
                int top=sample.getPixel(w/2,1),edge=sample.getPixel(w/2,h-1),below=sample.getPixel(w/2,h);
                require(android.graphics.Color.blue(top)-android.graphics.Color.red(top)>60,"cover behind status bar");
                require(Math.abs(android.graphics.Color.red(edge)-android.graphics.Color.red(below))<=2,"seamless lower edge");
                result.putInt("bandHeightPx",h);
                settings.edit().putBoolean(option,false).apply();refresh.invoke(activity);return null;
            });
            await(()->field(bg,"cover")==null,"background switch off");
            ui(()->{settings.edit().putBoolean(option,true).apply();refresh.invoke(activity);return null;});
            await(()->(float)field(bg,"amount")==1,"background switch on");
            ui(()->{change.invoke(catalog,empty);return null;});
            await(()->field(bg,"cover")==null,"empty playlist uses theme");
            ui(()->{change.invoke(catalog,red);return null;});
            await(()->(float)field(bg,"amount")==1,"square artwork");
            ui(()->{
                require(((android.graphics.Bitmap)field(bg,"cover")).getPixel(96,96)==0xffff0000,"square cover");
                pages.put("search:0:piano",Collections.emptyList());
                method(catalog.getClass(),"searchFor",String.class).invoke(catalog,"piano");return null;
            });
            await(()->field(bg,"cover")==null,"search restores theme");
            ui(()->{activity.onBackPressed();return null;});
            await(()->(float)field(bg,"amount")==1,"back restores cover");
            ui(()->{activity.onBackPressed();return null;});
            await(()->field(bg,"cover")==null,"leaving playlist clears image");
            Class<?> track=loader.loadClass(pkg+".Track");
            Object local=fixture(track,8_999_900_045L,"Local cover",100);
            Method art=method(catalog.getClass(),"playlistBackdrop",track);
            ui(()->{art.invoke(catalog,local);return null;});
            await(()->(float)field(bg,"amount")==1,"generated cover for local audio without embedded art");
            ui(()->{
                android.graphics.Bitmap image=(android.graphics.Bitmap)field(bg,"cover");
                require(image.getPixel(60,20)!=image.getPixel(60,172),"illustrated fallback has distinct colors");
                refresh.invoke(activity);return null;
            });
            await(()->field(bg,"cover")==null,"back to library clears illustration");
        }finally{
            if(existed)settings.edit().putBoolean(option,was).commit();
            else settings.edit().remove(option).commit();
        }
    }
    @SuppressWarnings("unchecked")
    private void pinnedSources(Bundle result)throws Exception{
        bindAndLaunch();
        String pkg=context.getPackageName();
        Object catalog=field(activity,"discover"),panel=field(activity,"platforms");
        Object selected=field(panel,"selected");
        Class<?> provider=selected.getClass();
        Class<?> listClass=loader.loadClass(pkg+".CloudMusic$Playlist");
        Constructor<?> album=listClass.getDeclaredConstructor(provider,long.class,String.class,String.class);
        album.setAccessible(true);
        Method pick=method(panel.getClass(),"select",provider);
        Method open=method(activity.getClass(),"openCollection",listClass);
        Method owner=method(catalog.getClass(),"source");
        android.widget.ListView library=(android.widget.ListView)field(activity,"playlists");
        List<Object> pins=(List<Object>)field(library,"bookmarks");
        List<Object> original=new ArrayList<>(pins);
        SharedPreferences settings=context.getSharedPreferences("sound",0),prefs=context.getSharedPreferences("catalog",0);
        Map<String,?> saved=settings.getAll();
        String savedPins=prefs.getString("bookmarks",null),source=prefs.getString("source",null);
        android.widget.TextView heading=(android.widget.TextView)field(catalog,"section");
        android.widget.ImageButton heart=(android.widget.ImageButton)field(catalog,"saveList");
        android.util.LruCache<String,List<?>> pages=(android.util.LruCache<String,List<?>>)field(catalog,"pages");
        try{
            ui(()->{
                method(activity.getClass(),"openPlaylists").invoke(activity);
                pins.clear();
                int pairs=0;
                for(Object active:provider.getEnumConstants()){
                    pick.invoke(panel,active);
                    for(Object origin:provider.getEnumConstants()){
                        if(active==origin)continue;
                        String prior=prefs.getString("source",null);
                        settings.edit().putInt("playlistMark",2).putInt("playlistAreas",8).apply();
                        Object entry=album.newInstance(origin,172901L,"主歌单","");
                        pins.add(entry);
                        pages.put("list:"+origin+":172901",Collections.emptyList());
                        open.invoke(activity,entry);
                        require(field(panel,"selected")==active && Objects.equals(prior,prefs.getString("source",null)),"global platform unchanged");
                        require(owner.invoke(catalog)==origin && ("list:"+origin+":172901").equals(field(catalog,"pageKey")),"source-scoped playlist key");
                        require(heading.getCompoundDrawablesRelative()[0]!=null && "取消固定".contentEquals(heart.getContentDescription()),"source icon and heart");
                        require(((android.widget.TextView)field(catalog,"caption")).getText().toString().equals(origin.toString().equals("BILIBILI")?"收藏夹":"歌单"),"right playlist type");
                        for(int mode:new int[]{0,1,2}){
                            for(int areas:new int[]{8,23}){
                                settings.edit().putInt("playlistMark",mode).putInt("playlistAreas",areas).apply();
                                method(catalog.getClass(),"preferencesChanged").invoke(catalog);
                                require((heading.getCompoundDrawablesRelative()[0]!=null)==(mode!=0 && areas==8),"pin scope and mode");
                            }
                        }
                        Bundle state=new Bundle();
                        method(catalog.getClass(),"save",Bundle.class).invoke(catalog,state);
                        require(origin.toString().equals(state.getString("cloudSource")),"rotation preserves source");
                        setField(catalog,"searching",true);
                        ((android.widget.EditText)field(catalog,"input")).setText("piano");
                        pages.put("search:0:piano",Collections.emptyList());
                        method(catalog.getClass(),"submit").invoke(catalog);
                        require(owner.invoke(catalog)==active && heading.getCompoundDrawablesRelative()[0]==null,"search uses active platform");
                        activity.onBackPressed();
                        require(owner.invoke(catalog)==origin,"back restores pin");
                        heart.performClick();
                        require(!pins.contains(entry) && pins.isEmpty(),"unpin targets owner");
                        heart.performClick();
                        require(pins.size()==1 && field(pins.get(0),"platform")==origin,"repin targets owner");
                        pins.clear();
                        activity.onBackPressed();
                        require(field(panel,"selected")==active && (int)field(activity,"page")==3,"back to mine on original source");
                        pairs++;
                    }
                }
                result.putInt("platformPairs",pairs);
                return null;
            });
            Object net=provider.getEnumConstants()[0],qq=provider.getEnumConstants()[1];
            Class<?> cloud=loader.loadClass(pkg+".CloudMusic");
            List<?> featured=(List<?>)method(cloud,"featured",provider).invoke(null,net);
            Object entry=featured.get(0);
            ui(()->{
                pick.invoke(panel,qq);
                settings.edit().putInt("playlistMark",2).putInt("playlistAreas",8).apply();
                pins.add(entry);
                method(library.getClass(),"bind",service.getClass()).invoke(library,service);
                int i=library.getHeaderViewsCount()+((List<?>)field(library,"items")).size();
                library.performItemClick(null,i,library.getItemIdAtPosition(i));
                return null;
            });
            await(()->!((List<?>)field(catalog,"songs")).isEmpty(),"live NetEase playlist on QQ toolbar");
            ui(()->{
                List<?> tracks=(List<?>)field(catalog,"songs");
                for(Object t:tracks)require(field(t,"platform")==net,"actual track source");
                require(field(panel,"selected")==qq && heading.getCompoundDrawablesRelative()[0]!=null,"actual QQ toolbar unchanged");
                require((int)field(entry,"count")==tracks.size(),"correct provider count");
                result.putInt("liveSongs",tracks.size());
                return null;
            });
            // Let the explicit platform selection toast dismiss before checking the settled header.
            Thread.sleep(3400);
            ui(()->{
                require(field(panel,"selected")==qq && owner.invoke(catalog)==net,"owner stable after async refresh");
                return null;
            });
        }finally{
            ui(()->{
                pins.clear();pins.addAll(original);
                pick.invoke(panel,selected);
                prefs.edit().putString("bookmarks",savedPins).putString("source",source).commit();
                SharedPreferences.Editor restore=settings.edit();
                for(String key:new String[]{"playlistMark","playlistAreas"}){
                    if(saved.containsKey(key))restore.putInt(key,(int)saved.get(key));else restore.remove(key);
                }
                restore.commit();
                return null;
            });
        }
    }
    private void rowPresentation()throws Exception{
        ui(()->{
            String pkg=context.getPackageName();
            Class<?> track=loader.loadClass(pkg+".Track"),platform=loader.loadClass(pkg+".MusicPlatform");
            Class<?> playlist=loader.loadClass(pkg+".CloudMusic$Playlist");
            Constructor<?> song=track.getDeclaredConstructor(long.class,String.class,String.class,String.class,long.class,String.class);
            Constructor<?> album=playlist.getDeclaredConstructor(platform,long.class,String.class,String.class);
            song.setAccessible(true);album.setAccessible(true);
            Object item=song.newInstance(57065L,"Test","Artist","",190000L,"");
            setField(item,"vip",true);
            Object entry=album.newInstance(field(item,"platform"),913L,"Cloud","");
            setField(entry,"count",199);
            android.widget.TextView line=new android.widget.TextView(activity);
            Method credit=method(activity.getClass(),"songCredit",android.widget.TextView.class,track,String.class,int.class);
            Method origin=method(activity.getClass(),"playlistCredit",android.widget.TextView.class,playlist,int.class);
            SharedPreferences settings=context.getSharedPreferences("sound",0);
            Map<String,?> saved=settings.getAll();
            try{
                settings.edit().putInt("songMark",2).putInt("songAreas",3).putBoolean("songVip",true)
                        .putInt("playlistMark",2).putInt("playlistAreas",8).apply();
                for(int area:new int[]{1,2}){
                    credit.invoke(activity,line,item,"Artist",area);
                    require(line.getCompoundDrawablesRelative()[0]!=null && line.getText().toString().equals("VIP  Artist"),
                            "one platform logo before VIP and artist");
                }
                credit.invoke(activity,line,item,"Artist",4);
                require(line.getCompoundDrawablesRelative()[0]==null && line.getText().toString().startsWith("网易云音乐"),"row clears old icon outside scope");
                origin.invoke(activity,line,entry,8);
                require(line.getCompoundDrawablesRelative()[0]!=null && line.getText().toString().equals("199 首歌曲"),"pinned logo replaces name");
                require(((android.widget.ListView)field(activity,"playlists")).getSelector() instanceof android.graphics.drawable.RippleDrawable,"playlist ripple");
                require(((android.widget.ListView)field(field(activity,"discover"),"list")).getSelector() instanceof android.graphics.drawable.RippleDrawable,"discover ripple");
                require(((android.view.View)field(activity,"cover")).getForeground() instanceof android.graphics.drawable.RippleDrawable,"cover ripple");
            }finally{
                SharedPreferences.Editor restore=settings.edit();
                for(String key:new String[]{"songMark","songAreas","songVip","playlistMark","playlistAreas"}){
                    Object old=saved.get(key);
                    if(old instanceof Boolean)restore.putBoolean(key,(Boolean)old);
                    else if(old instanceof Integer)restore.putInt(key,(Integer)old);
                    else restore.remove(key);
                }
                restore.apply();
            }
            return null;
        });
    }

    @SuppressWarnings("unchecked")
    private void uiPolish() throws Exception {
        bindAndLaunch();
        dailyCover();
        rowPresentation();
        profilePages();
        ui(()->{
            method(activity.getClass(),"openPlaylists").invoke(activity);
            Object lists=field(activity,"playlists");
            android.view.View liked=(android.view.View)((android.view.View)field(lists,"likedCount")).getParent();
            // Keep the emulator library intact. Hide favorites in this UI-thread snapshot only.
            Map<Long,Object> local=(Map<Long,Object>)field(service,"tracks");
            Map<Long,Object> saved=new LinkedHashMap<>(local);
            Object cloud=field(service,"savedCloud");
            liked.performClick();
            activity.onBackPressed();
            try{
                local.clear();setField(service,"savedCloud",Collections.emptyMap());
                for(int i=0;i<20;i++){
                    liked.performClick();
                    require((Long)field(lists,"selected")==0L,"likes opens");
                    android.widget.BaseAdapter adapter=(android.widget.BaseAdapter)field(activity,"adapter");
                    require(adapter.getCount()==0 && adapter.getItemId(0)==android.widget.AdapterView.INVALID_ROW_ID,"empty likes is safe");
                    activity.onBackPressed();
                }
            }finally{
                local.putAll(saved);setField(service,"savedCloud",cloud);
                method(activity.getClass(),"filter").invoke(activity);
            }
            SharedPreferences settings=context.getSharedPreferences("sound",0);
            boolean was=settings.getBoolean("dockLabels",true);
            try{
                for(boolean show:new boolean[]{false,true}){
                    settings.edit().putBoolean("dockLabels",show).apply();
                    method(activity.getClass(),"updateDock").invoke(activity);
                    for(android.widget.TextView v:(android.widget.TextView[])field(activity,"navText"))
                        require((v.getVisibility()==0)==show,"dock label switch");
                }
            }finally{
                settings.edit().putBoolean("dockLabels",was).apply();
                method(activity.getClass(),"updateDock").invoke(activity);
            }
            return null;
        });
        String pkg=context.getPackageName();
        Class<?> tc=loader.loadClass(pkg+".Lyrics");
        Class<?> lc=loader.loadClass(pkg+".LyricView");
        String english="A very long line with a steady rhythm that wraps cleanly on narrow displays without becoming a single truncated line";
        String chinese="这一句歌词由两部分构成，原文和译文应该独立换行，窄屏下也能完整显示，不应该在句子中间省略。";
        Object lyrics=method(tc,"parse",byte[].class).invoke(null,(Object)("[00:01]One\n[00:02]Two\n[00:03]"+english+"\n[00:07]Four\n[00:09]Five").getBytes("UTF-8"));
        Object tr=method(tc,"parse",byte[].class).invoke(null,(Object)("[00:03]"+chinese).getBytes("UTF-8"));
        Object bilingual=method(tc,"translated",tc).invoke(lyrics,tr);
        android.view.View[] view=new android.view.View[1];
        android.widget.ListView[] list=new android.widget.ListView[1];
        int width=ui(()->{
            Constructor<?> c=lc.getDeclaredConstructor(activity.getClass(),Runnable.class);c.setAccessible(true);
            view[0]=(android.view.View)c.newInstance(activity,(Runnable)()->{});
            list[0]=(android.widget.ListView)field(view[0],"list");
            int w=(Integer)method(activity.getClass(),"dp",int.class).invoke(activity,310);
            int h=(Integer)method(activity.getClass(),"dp",int.class).invoke(activity,400);
            activity.addContentView(view[0],new android.widget.FrameLayout.LayoutParams(w,h,android.view.Gravity.CENTER));
            method(lc,"bind",tc).invoke(view[0],bilingual);
            method(lc,"position",int.class).invoke(view[0],3300);
            return w;
        });
        try { await(()->{
            int i=2-list[0].getFirstVisiblePosition();
            if(i<0 || i>=list[0].getChildCount())return false;
            android.view.View r=list[0].getChildAt(i);
            return r.getHeight()>0 && Math.abs((r.getTop()+r.getBottom())/2-list[0].getHeight()/2)<20;
        },"bilingual row centered by measured height"); }
        catch(AssertionError e){
            String details=ui(()->{
                StringBuilder b=new StringBuilder();
                b.append(" h=").append(list[0].getHeight()).append(" pad=").append(list[0].getPaddingTop())
                    .append(" first=").append(list[0].getFirstVisiblePosition()).append(" playing=").append(field(view[0],"playing"));
                for(int i=0;i<list[0].getChildCount();i++){
                    android.view.View row=list[0].getChildAt(i);
                    b.append(" row ").append(i).append(":").append(row.getTop()).append("-").append(row.getBottom());
                }
                return b.toString();
            });
            throw new AssertionError(e.getMessage()+details);
        }
        int baseline=ui(()->{
            android.widget.BaseAdapter ad=(android.widget.BaseAdapter)field(view[0],"adapter");
            android.widget.LinearLayout row=(android.widget.LinearLayout)ad.getView(2,null,list[0]);
            row.measure(android.view.View.MeasureSpec.makeMeasureSpec(width,android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(0,android.view.View.MeasureSpec.UNSPECIFIED));
            android.widget.TextView first=(android.widget.TextView)row.getChildAt(0),second=(android.widget.TextView)row.getChildAt(1);
            require(first.getText().toString().equals(english) && second.getText().toString().equals(chinese),"bilingual lines kept intact");
            require(first.getLineCount()>1 && second.getLineCount()>1 && first.getEllipsize()==null && second.getEllipsize()==null,"both narrow lines wrap without ellipsis");
            int normal=row.getMeasuredHeight();
            first.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,first.getTextSize()*1.3f);
            second.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,second.getTextSize()*1.3f);
            row.measure(android.view.View.MeasureSpec.makeMeasureSpec(width,android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(0,android.view.View.MeasureSpec.UNSPECIFIED));
            require(row.getMeasuredHeight()>normal,"larger font grows row rather than clipping");
            ad.getView(0,row,list[0]);
            require(second.getVisibility()==android.view.View.GONE,"recycling a monolingual row hides the old translation");
            return (Integer)method(service.getClass(),"position").invoke(service);
        });
        ui(()->{
            long t=android.os.SystemClock.uptimeMillis();
            sendTouch(list[0],t,t,android.view.MotionEvent.ACTION_DOWN,280);
            sendTouch(list[0],t,t+100,android.view.MotionEvent.ACTION_MOVE,228);
            sendTouch(list[0],t,t+240,android.view.MotionEvent.ACTION_MOVE,140);
            sendTouch(list[0],t,t+400,android.view.MotionEvent.ACTION_UP,140);
            return null;
        });
        await(()->(Boolean)field(view[0],"browsing"),"scroll opens preview");
        await(()->{
            android.view.View marker=(android.view.View)field(view[0],"marker");
            return marker.isShown() && marker.getHeight()>0
                    && Math.abs(marker.getY()+marker.getHeight()/2f-view[0].getHeight()/2f)<=1;
        },"preview line stays at the middle of the lyrics viewport");
        ui(()->{
            int focused=(int)field(view[0],"focus")-list[0].getFirstVisiblePosition();
            android.view.View r=list[0].getChildAt(focused);
            require(r!=null && r.getTop()<=list[0].getHeight()/2 && r.getBottom()>=list[0].getHeight()/2,
                    "preview chooses row under fixed line");return null;
        });
        await(()->!(Boolean)field(view[0],"browsing"),"idle returns to current line");
        ui(()->{
            require((Integer)method(service.getClass(),"position").invoke(service)==baseline,"preview does not seek");
            ((android.view.ViewGroup)view[0].getParent()).removeView(view[0]);
            android.util.LruCache<Long,android.graphics.Bitmap> local=(android.util.LruCache<Long,android.graphics.Bitmap>)field(activity,"thumbnails");
            Object discover=field(activity,"discover");
            android.util.LruCache<String,android.graphics.Bitmap> online=(android.util.LruCache<String,android.graphics.Bitmap>)field(discover,"cache");
            android.graphics.Bitmap sample=android.graphics.Bitmap.createBitmap(48,48,android.graphics.Bitmap.Config.ARGB_8888);
            local.put(-919L,sample);
            online.put("qa sample",sample);
            require((Integer)method(activity.getClass(),"coverCacheBytes").invoke(activity)>=sample.getByteCount()*2,"counts local and online covers");
            method(activity.getClass(),"openSettingsPanel",int.class).invoke(activity,7);
            Object settings=field(activity,"settings");
            android.widget.TextView cache=(android.widget.TextView)field(settings,"cacheSummary");
            require(cache!=null && !cache.getText().toString().isEmpty(),"Settings displays cache usage");
            List<?> before=new ArrayList<>((List<?>)method(service.getClass(),"queueItems").invoke(service));
            require(((android.view.View)cache.getParent()).performClick(),"cache setting opens confirmation");
            android.app.Dialog sheet=(android.app.Dialog)field(activity,"sheet");
            android.view.View cancel=findText(sheet.getWindow().getDecorView(),"取消");
            require(cancel!=null && cancel.performClick(),"cancelling does not clear");
            require(local.size()>0 && online.size()>0,"cancel preserved cache");
            require(((android.view.View)cache.getParent()).performClick(),"reopen cache confirmation");
            sheet=(android.app.Dialog)field(activity,"sheet");
            android.view.View clear=findText(sheet.getWindow().getDecorView(),"清除缓存");
            require(clear!=null && clear.performClick(),"click clear in settings");
            require(local.size()==0 && online.size()==0 && cache.getText().toString().equals("空"),"targeted clear and Settings updated");
            require(before.equals(method(service.getClass(),"queueItems").invoke(service)),"clearing covers leaves transport alone");
            return null;
        });
    }
    private static android.view.View findText(android.view.View v,String text){
        if(v instanceof android.widget.TextView && text.contentEquals(((android.widget.TextView)v).getText()))return v;
        if(v instanceof android.view.ViewGroup){
            android.view.ViewGroup g=(android.view.ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                android.view.View match=findText(g.getChildAt(i),text);
                if(match!=null)return match;
            }
        }
        return null;
    }
    private void lyricStress(Bundle result)throws Exception{
        bindAndLaunch();
        Object lines=field(activity,"lines");
        Class<?> type=loader.loadClass(context.getPackageName()+".Lyrics");
        Method bind=method(lines.getClass(),"bind",type);
        Method position=method(lines.getClass(),"position",int.class);
        StringBuilder script=new StringBuilder();
        for(int i=0;i<480;i++){
            script.append("[").append(i/60).append(":").append(i%60).append("]Line ").append(i)
                .append(i%3==0?" — A longer lyric that wraps onto multiple lines.":"").append("\n");
        }
        Object lyrics=method(type,"parse",byte[].class).invoke(null,(Object)script.toString().getBytes("UTF-8"));
        Object translations=method(type,"parse",byte[].class).invoke(null,(Object)script.toString().replace("Line","这是一句译文").getBytes("UTF-8"));
        Object longSong=method(type,"translated",type).invoke(lyrics,translations);
        Object shortSong=method(type,"parse",byte[].class).invoke(null,(Object)"[0:01]One\n[0:02]Two".getBytes("UTF-8"));
        android.widget.ListView list=(android.widget.ListView)field(lines,"list");
        int baseline=ui(()->{
            ((android.view.View)field(activity,"details")).setVisibility(0);
            ((android.view.View)lines).setVisibility(0);
            bind.invoke(lines,longSong);position.invoke(lines,100000);
            return (Integer)method(service.getClass(),"position").invoke(service);
        });
        await(()->list.getChildCount()>2 && list.isShown(),"long lyrics visible");
        for(int i=0;i<100;i++){
            final int step=i;
            ui(()->{
                long t=SystemClock.uptimeMillis();
                float h=list.getHeight();
                boolean up=step%4<2;
                sendTouch(list,t,t,0,h*(up?.85f:.15f));
                sendTouch(list,t,t+20,2,h*(up?.70f:.3f));
                sendTouch(list,t,t+45,2,h*(up?.42f:.58f));
                sendTouch(list,t,t+62,1,h*(up?.14f:.86f));
                if(step%10==4){bind.invoke(lines,shortSong);position.invoke(lines,1500);}
                if(step%10==5 || step%10==9)bind.invoke(lines,step%10==5?lyrics:longSong);
                if(step%10!=4)position.invoke(lines,100000+step*1000);
                return null;
            });
            Thread.sleep(73);
        }
        ui(()->{bind.invoke(lines,shortSong);position.invoke(lines,2500);return null;});
        Thread.sleep(600);
        ui(()->{
            require(!(Boolean)field(lines,"browsing") && list.getCount()==2,"old scrolling cancelled on track change");
            require((Integer)method(service.getClass(),"position").invoke(service)==baseline,"browsing did not seek");
            return null;
        });
        result.putInt("fastFlings",100);
    }
    private static void sendTouch(android.view.View view,long down,long event,int action,float y){
        android.view.MotionEvent motion=android.view.MotionEvent.obtain(down,event,action,100f,y,0);
        view.dispatchTouchEvent(motion);motion.recycle();
    }
    private void onlineWrite() throws Exception {
        bindAndLaunch();
        SharedPreferences prefs = context.getSharedPreferences("transport",0);
        require(context.getSharedPreferences("sound",0).edit().putBoolean("remember",true).commit(),"enable remember on test only");
        String localBefore=prefs.getString("queue","");
        require(!localBefore.isEmpty(),"previous local fallback exists");
        Class<?> track = loader.loadClass(context.getPackageName()+".Track");
        Class<?> provider = loader.loadClass(context.getPackageName()+".MusicPlatform");
        Object qq=null;
        for(Object candidate:provider.getEnumConstants())if(((Enum<?>)candidate).name().equals("QQ"))qq=candidate;
        require(qq!=null,"QQ platform");
        Constructor<?> ctor=track.getDeclaredConstructor(provider,long.class,String.class,String.class,String.class,long.class,String.class,String.class,String.class,int.class);
        ctor.setAccessible(true);
        Object song=ctor.newInstance(qq,991_888_113_339L,"QA transient song","QA","",24000L,
                "", "fixtureSong", "fixtureMedia", 1);
        long id=(Long)field(song,"id");
        ExecutorService streamPool = (ExecutorService)field(service,"playbackNet");
        CountDownLatch held = new CountDownLatch(2);
        for(int i=0;i<2;i++)streamPool.submit(()->{held.countDown();try{blockStreams.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}});
        require(held.await(5,TimeUnit.SECONDS),"no live source request");
        prefs.edit().putInt("position",7100).putString("online_resume","old").apply();
        ui(()->{
            method(service.getClass(),"playOnline",List.class,Map.class,track,List.class)
                .invoke(service,Collections.singletonList(song),Collections.singletonMap(991_888_113_339L,fixtureSource()),
                        song,Collections.singletonList(song));
            require(!prefs.contains("online_resume") && !prefs.contains("position") && !prefs.contains("mix_position"),
                    "unplayed online request clears old progress without saving a new one");
            // Inject the same confirmed-track marker set when native playback starts.
            setField(service,"confirmedOnlineId",id);
            setField(service,"pendingMs",9300);
            method(service.getClass(),"onTaskRemoved",Intent.class).invoke(service,new Intent());
            method(service.getClass(),"stopPlayback").invoke(service);
            return null;
        });
        String snap=prefs.getString("online_resume","");
        require(!snap.isEmpty() && !snap.contains("https:") && !snap.contains("unused"),"only public identity saved, not the playback URL");
        require(prefs.getString("queue","").equals(localBefore),"fallback local queue unchanged");
        require(!prefs.contains("position") && !prefs.contains("mix_position"),"previous playheads discarded");
        try(DataOutputStream o=new DataOutputStream(new FileOutputStream(new File(context.getCacheDir(),MIX_BACKUP+".online")))){
            o.writeInt(android.os.Process.myPid());o.writeLong(id);
        }
    }

    private void onlineRestore() throws Exception {
        bindAndLaunch();
        int oldPid;long id;
        try(DataInputStream i=new DataInputStream(new FileInputStream(new File(context.getCacheDir(),MIX_BACKUP+".online")))){
            oldPid=i.readInt();id=i.readLong();
        }
        require(oldPid!=android.os.Process.myPid(),"online checkpoint restored in new process");
        ui(()->{
            SharedPreferences s=context.getSharedPreferences("transport",0);
            require(currentId()==id,"last transient song identity restored; current="+currentId()
                    +", intended="+id+", snapshot="+s.contains("online_resume")
                    +", remember="+context.getSharedPreferences("sound",0).getBoolean("remember",true));
            require(Collections.singletonList(id).equals(method(service.getClass(),"queueItems").invoke(service)),"only the current discovery song is restored");
            require((Integer)method(service.getClass(),"position").invoke(service)==9300,"9300ms initial position restored");
            require(!(Boolean)field(service,"wantsPlay"),"launch remains paused");
            require(((Map<?,?>)field(service,"streams")).isEmpty(),"no carried-over URL");
            Object current=method(service.getClass(),"current").invoke(service);
            require("fixtureMedia".equals(field(current,"mediaMid")),"provider media identifier preserved");
            return null;
        });
        context.getSharedPreferences("sound",0).edit().putBoolean("remember",false).commit();
        ui(()->{method(service.getClass(),"updateRemember").invoke(service);return null;});
        require(!context.getSharedPreferences("transport",0).contains("online_resume"),"remember off clears online checkpoint");
        new File(context.getCacheDir(),MIX_BACKUP+".online").delete();
    }

    private static void setField(Object obj,String name,Object value) throws Exception {
        Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);f.set(obj,value);
    }

    private static final long MIX_FIRST = 8_999_901_001L, MIX_LAST = 8_999_901_002L;
    private static final long MIX_SONG = 991_888_113_333L;
    private static final String MIX_BACKUP = "relaxer-qa-resume.backup";
    private Bundle arguments;
    private void mixWrite() throws Exception {
        bindAndLaunch();
        SharedPreferences transport = context.getSharedPreferences("transport",0);
        SharedPreferences sound = context.getSharedPreferences("sound",0);
        File backup = new File(context.getCacheDir(), MIX_BACKUP);
        require(backup.createNewFile(),"no existing QA backup");
        try (ObjectOutputStream o=new ObjectOutputStream(new FileOutputStream(backup))) {
            o.writeObject(new HashMap<>(transport.getAll()));
            o.writeObject(sound.getAll().get("remember"));
        }
        require(sound.edit().putBoolean("remember",true).commit(),"enable position in isolated QA");
        Class<?> track = loader.loadClass(context.getPackageName()+".Track");
        Object first=fixture(track,MIX_FIRST,"QA restart first",16000);
        Object last=fixture(track,MIX_LAST,"QA restart last",16000);
        Object cloud=savedFixture(track,MIX_SONG);
        long cloudId=(Long)field(cloud,"id");
        android.database.sqlite.SQLiteDatabase db=qaDb();
        db.beginTransaction();
        try {
            for (Object t : Arrays.asList(first,last)) {
                db.execSQL("INSERT INTO tracks(id,uri,title,artist,album,duration) VALUES(?, ?, ?, 'QA', '', 16000)",
                        new Object[]{field(t,"id"), field(t,"uri").toString(), field(t,"title")});
            }
            db.execSQL("INSERT INTO cloud_tracks(id,platform,song,title,duration) VALUES(?,'NETEASE',?,'QA online saved',10000)",
                    new Object[]{cloudId,MIX_SONG});
            db.execSQL("INSERT INTO playlists(id,name) VALUES(?, 'QA restart fixture')",new Object[]{MIX_FIRST});
            db.execSQL("INSERT INTO members(playlist,cloud) VALUES(?, ?)",new Object[]{MIX_FIRST,cloudId});
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
        CountDownLatch ready=new CountDownLatch(1);
        ui(() -> { method(service.getClass(),"refresh",Runnable.class).invoke(service,(Runnable)ready::countDown); return null; });
        require(ready.await(8,TimeUnit.SECONDS),"fixture library reload");
        ui(() -> {
            Object queue=field(service,"queue");
            method(queue.getClass(),"setMode",int.class).invoke(queue,1);
            method(service.getClass(),"play",List.class,long.class).invoke(service, Arrays.asList(MIX_LAST,MIX_FIRST),MIX_LAST);
            return null;
        });
        await(() -> currentId()==MIX_LAST && (Boolean)field(service,"playing"),"baseline local queue");
        ui(() -> {
            method(service.getClass(),"play",List.class,long.class).invoke(service, Arrays.asList(MIX_FIRST,cloudId,MIX_LAST),MIX_FIRST);
            method(service.getClass(),"enqueue",long.class,boolean.class).invoke(service,cloudId,true);
            return null;
        });
        await(() -> currentId()==MIX_FIRST && (Boolean)field(service,"playing"),"mixed queue local song plays");
        ui(() -> { method(service.getClass(),"seek",int.class).invoke(service,3600); return null; });
        await(() -> (Integer)method(service.getClass(),"position").invoke(service)>=3400,"media seek before save");
        ui(() -> {
            method(service.getClass(),"toggle").invoke(service);
            method(service.getClass(),"save",boolean.class).invoke(service,true);
            return null;
        });
        require(transport.getBoolean("resume_mixed",false) && !transport.contains("position"),"only mix progress recorded");
        require(transport.getString("queue","").startsWith(MIX_LAST+","),"previous local snapshot intact");
        require(transport.getString("mix_queue","").equals(MIX_FIRST+","+cloudId+","+MIX_LAST+","),"mix order persisted");
        require(transport.getString("mix_priority","").equals(cloudId+","),"next-song priority persisted");
        int resume=transport.getInt("mix_position",-1);
        require(resume>=3300 && resume<=7000,"mix position persisted");
        ui(()->{method(service.getClass(),"onTaskRemoved",Intent.class).invoke(service,new Intent());return null;});
        try (DataOutputStream out=new DataOutputStream(new FileOutputStream(new File(context.getCacheDir(),MIX_BACKUP+".state")))) {
            out.writeInt(android.os.Process.myPid());out.writeInt(resume);
        }
    }
    private void mixRestore() throws Exception {
        bindAndLaunch();
        int oldPid,resume;
        try (DataInputStream in=new DataInputStream(new FileInputStream(new File(context.getCacheDir(),MIX_BACKUP+".state")))) {
            oldPid=in.readInt();resume=in.readInt();
        }
        require(oldPid!=android.os.Process.myPid(),"actual process replaced");
        Class<?> track=loader.loadClass(context.getPackageName()+".Track");
        long cloudId=(Long)field(savedFixture(track,MIX_SONG),"id");
        ui(() -> {
            require(currentId()==MIX_FIRST,"same current track after restart");
            require(Arrays.asList(MIX_FIRST,cloudId,MIX_LAST).equals(method(service.getClass(),"queueItems").invoke(service)),"same mixed order after restart");
            Object queue=field(service,"queue");
            require(Collections.singletonList(cloudId).equals(method(queue.getClass(),"pendingPriority").invoke(queue)),"same queued next song");
            require((Integer)method(service.getClass(),"mode").invoke(service)==1,"playback mode restored");
            require(!(Boolean)field(service,"wantsPlay"),"no autoplay");
            int actual=(Integer)method(service.getClass(),"position").invoke(service);
            require(actual==resume,"exact saved position before playback: "+actual+" vs "+resume);
            method(service.getClass(),"toggle").invoke(service);
            return null;
        });
        await(() -> (Boolean)field(service,"playing") && (Integer)method(service.getClass(),"position").invoke(service)>=resume-100,"play resumes from saved position");
        ui(() -> {
            method(service.getClass(),"toggle").invoke(service);
            method(service.getClass(),"returnLocal").invoke(service);
            require(currentId()==MIX_LAST && !(Boolean)field(service,"durableMix"),"original local fallback remains playable");
            require((int)method(service.getClass(),"position").invoke(service)==0,"return to local starts fresh");
            return null;
        });
        SharedPreferences t=context.getSharedPreferences("transport",0);
        require(!t.getBoolean("resume_mixed",true),"return-local changes restart target");
        context.getSharedPreferences("sound",0).edit().putBoolean("remember",false).commit();
        ui(() -> {method(service.getClass(),"updateRemember").invoke(service);return null;});
        require(!t.contains("mix_position") && !t.contains("position"),"remember-off removes both positions");
    }

    @SuppressWarnings("unchecked")
    private void mixCleanup() throws Exception {
        bindAndLaunch();
        File backup=new File(context.getCacheDir(),MIX_BACKUP);
        if(!backup.isFile()) return;
        Map<String,?> values;
        Object remember;
        try(ObjectInputStream in=new ObjectInputStream(new FileInputStream(backup))) {
            values=(Map<String,?>)in.readObject(); remember=in.readObject();
        }
        ui(() -> {
            method(service.getClass(),"stopPlayback").invoke(service);
            Field f=service.getClass().getDeclaredField("ready");f.setAccessible(true);f.set(service,false);
            return null;
        });
        SharedPreferences.Editor t=context.getSharedPreferences("transport",0).edit().clear();
        for(Map.Entry<String,?> e:values.entrySet()){
            Object v=e.getValue();
            if(v instanceof String)t.putString(e.getKey(),(String)v);
            else if(v instanceof Long)t.putLong(e.getKey(),(Long)v);
            else if(v instanceof Integer)t.putInt(e.getKey(),(Integer)v);
            else if(v instanceof Boolean)t.putBoolean(e.getKey(),(Boolean)v);
        }
        require(t.commit(),"preferences restored");
        SharedPreferences.Editor sound=context.getSharedPreferences("sound",0).edit();
        if(remember instanceof Boolean)sound.putBoolean("remember",(Boolean)remember);
        else sound.remove("remember");
        require(sound.commit(),"sound preference restored");
        android.database.sqlite.SQLiteDatabase db=qaDb();
        try(android.database.Cursor cursor=db.rawQuery("SELECT uri FROM tracks WHERE id IN (?,?)",
                new String[]{Long.toString(MIX_FIRST),Long.toString(MIX_LAST)})) {
            File dir=context.getCacheDir().getCanonicalFile();
            while(cursor.moveToNext()){
                File f=new File(Uri.parse(cursor.getString(0)).getPath()).getCanonicalFile();
                if(dir.equals(f.getParentFile()) && f.getName().startsWith("relaxer-qa-"))f.delete();
            }
        }
        db.delete("tracks","id IN (?,?)",new String[]{Long.toString(MIX_FIRST),Long.toString(MIX_LAST)});
        db.delete("playlists","id=? AND name='QA restart fixture'",new String[]{Long.toString(MIX_FIRST)});
        db.delete("cloud_tracks","song=? AND title='QA online saved'",new String[]{Long.toString(MIX_SONG)});
        backup.delete();
        new File(context.getCacheDir(),MIX_BACKUP+".state").delete();
        new File(context.getCacheDir(),MIX_BACKUP+".online").delete();
    }
    private void localPriority()throws Exception{
        bindAndLaunch();
        Class<?> track=loader.loadClass(context.getPackageName()+".Track");
        Object cloud=savedFixture(track,MIX_SONG);
        long id=(Long)field(cloud,"id");
        android.database.sqlite.SQLiteDatabase db=qaDb();
        db.execSQL("UPDATE cloud_tracks SET local_id=? WHERE id=?",new Object[]{MIX_FIRST,id});
        CountDownLatch updated=new CountDownLatch(1);
        ui(()->{method(service.getClass(),"refresh",Runnable.class).invoke(service,(Runnable)updated::countDown);return null;});
        require(updated.await(6,TimeUnit.SECONDS),"fixture library linked");
        ui(()->{
            Object match=method(service.getClass(),"match",track).invoke(service,cloud);
            require(match!=null && ((Long)field(match,"id"))==MIX_FIRST,"exact provider ID match");
            method(service.getClass(),"playCatalog",List.class,track,boolean.class).invoke(service,Collections.singletonList(cloud),cloud,false);
            return null;
        });
        await(()->currentId()==id && (Boolean)field(service,"playing"),"actually playing linked local data with online metadata");
        await(()->{
            Object saved=((Map<?,?>)field(service,"savedCloud")).get(id);
            return saved!=null && (long)field(saved,"lastPlayed")>0 && (int)field(saved,"playCount")==0;
        },"online recent activity precedes effective play count");
        await(()->{
            Object saved=((Map<?,?>)field(service,"savedCloud")).get(id);
            return saved!=null && (int)field(saved,"playCount")==1;
        },"online effective play threshold reached once");
        ui(()->{
            List<Object> batch=new ArrayList<>();
            for(long key:new long[]{MIX_LAST,MIX_FIRST,MIX_LAST})batch.add(((Map<?,?>)field(service,"tracks")).get(key));
            method(service.getClass(),"enqueueSongs",List.class,boolean.class).invoke(service,batch,true);
            require(Arrays.asList(id,MIX_LAST,MIX_FIRST).equals(method(service.getClass(),"queueItems").invoke(service)),"batch queue order and duplicate removal");
            return null;
        });
    }
    private android.database.sqlite.SQLiteDatabase qaDb() throws Exception {
        Object db=field(service,"db");
        return (android.database.sqlite.SQLiteDatabase)db.getClass().getMethod("getWritableDatabase").invoke(db);
    }
    private Object savedFixture(Class<?> track,long song) throws Exception {
        Constructor<?> c=track.getDeclaredConstructor(long.class,String.class,String.class,String.class,long.class,String.class);
        c.setAccessible(true);return c.newInstance(song,"QA online saved","QA","",10000L,"");
    }
    @SuppressWarnings("unchecked")
    private static void put(Object map,long id,Object item) { ((Map<Long,Object>) map).put(id,item); }
    private Object fixture(Class<?> track,long id,String title,int ms) throws Exception {
        File wav = File.createTempFile("relaxer-qa-", ".wav", context.getCacheDir());
        int samples = ms * 8;
        try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(wav)))) {
            o.writeBytes("RIFF"); o.writeInt(Integer.reverseBytes(36 + samples*2));
            o.writeBytes("WAVEfmt "); o.writeInt(Integer.reverseBytes(16));
            o.writeShort(Short.reverseBytes((short) 1)); o.writeShort(Short.reverseBytes((short) 1));
            o.writeInt(Integer.reverseBytes(8000)); o.writeInt(Integer.reverseBytes(16000));
            o.writeShort(Short.reverseBytes((short) 2)); o.writeShort(Short.reverseBytes((short) 16));
            o.writeBytes("data"); o.writeInt(Integer.reverseBytes(samples*2));
            for (int i=0;i<samples;i++) o.writeShort(0);
        }
        Constructor<?> c=track.getDeclaredConstructor(long.class, Uri.class, String.class, String.class,String.class,long.class,boolean.class,long.class,boolean.class);
        c.setAccessible(true);
        return c.newInstance(id,Uri.fromFile(wav),title,"QA","", (long)ms,false,0L,false);
    }
    private long currentId() throws Exception {
        Object t=method(service.getClass(),"current").invoke(service);
        return t==null?0:(Long)field(t,"id");
    }
    private void await(Callable<Boolean> check,String label) throws Exception {
        long until=android.os.SystemClock.elapsedRealtime()+17000;
        do {
            if (ui(check)) return;
            Thread.sleep(40);
        } while(android.os.SystemClock.elapsedRealtime()<until);
        throw new AssertionError(label);
    }
    private <T> T ui(Callable<T> c) throws Exception {
        FutureTask<T> f=new FutureTask<>(c);runOnMainSync(f);return f.get();
    }
    private static void require(boolean v,String s) {if(!v)throw new AssertionError(s);}
    private static Method method(Class<?> t,String name,Class<?>... args) throws Exception {
        Method m=t.getDeclaredMethod(name,args);m.setAccessible(true);return m;
    }
    private static Object field(Object o,String name) throws Exception {
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
}
