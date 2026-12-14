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
            else if ("uiPolish".equals(phase)) uiPolish();
            else if ("videoSync".equals(phase)) videoSync(result);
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
                if(d!=null && (Boolean)field(picture,"prepared")){
                    trace.append(" v=").append(d.getCurrentPosition()).append(" seek=").append(field(picture,"seeking"))
                         .append(" frame=").append(field(picture,"frame")).append(" speed=").append(field(picture,"rate"));
                }
            }
            require(!(Boolean)field(picture,"failed"),"video decoder reported failure");
            if(!(Boolean)field(picture,"aligned"))return false;
            android.media.MediaPlayer decoder=(android.media.MediaPlayer)field(picture,"decoder");
            drift[0]=Math.abs(decoder.getCurrentPosition()-clock.getCurrentPosition());
            return drift[0]<=150;
        },"picture within 150ms");}
        catch(AssertionError timeout){throw new AssertionError(timeout.getMessage()+" "+trace);}
        return drift[0];
    }
    private void videoSync(Bundle result)throws Exception {
        bindAndLaunch();
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        int mode=prefs.getInt("cloudVideo",0);
        boolean remember=prefs.getBoolean("remember",true);
        Object picture=field(activity,"picture");
        Class<?> billi=loader.loadClass(context.getPackageName()+".Bilibili");
        Object video=((List<?>)method(billi,"songs",int.class,long.class,String.class)
                .invoke(null,0,0L,"BV1qW4y1a7fU")).get(0);
        Method play=method(service.getClass(),"playCatalog",List.class,video.getClass(),boolean.class);
        Method expand=method(activity.getClass(),"expand",boolean.class);
        Method toggle=method(service.getClass(),"toggle");
        Method advance=method(service.getClass(),"advance",boolean.class);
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
            Method buffering=method(service.getClass(),"audioBuffering",boolean.class);
            ui(()->{buffering.invoke(service,true);return null;});
            await(()->{sampleAudio();return (Long)field(picture,"id")==0 && field(picture,"decoder")==null;},
                    "sustained audio buffering yields video decoder");
            ui(()->{buffering.invoke(service,false);return null;});
            Thread.sleep(400);
            ui(()->{sampleAudio();require((Long)field(picture,"id")==0,"audio recovery head start");return null;});
            await(()->{sampleAudio();return (Long)field(picture,"id")!=0;},"video retries after audio recovers");
            result.putInt("afterSimulatedBufferMs",waitPicture(picture));
            result.putInt("maxReportedClockCorrectionMs",maxRegression);
            require(maxRegression<350 && maxStall<700,"audio clock discontinuity "+maxRegression+" / "+maxStall);
            result.putInt("maxObservedStallMs",maxStall);
            result.putInt("playingSamples",samples);
            ui(()->{toggle.invoke(service);return null;});
            await(()->!(Boolean)field(service,"playing"),"manual pause");
            int stopped=ui(()->clock.getCurrentPosition());
            ui(()->{((android.view.View)picture).performClick();return null;});
            Thread.sleep(2200);
            ui(()->{
                require(field(service,"player")==clock && !clock.isPlaying() && Math.abs(clock.getCurrentPosition()-stopped)<100,"sheet preserves pause");
                ((android.app.Dialog)field(activity,"sheet")).dismiss();
                prefs.edit().putInt("cloudVideo",1).putBoolean("remember",true).apply();
                advance.invoke(service,true);return null;
            });
            await(()->(Boolean)field(service,"playing") && (Integer)field(current.invoke(service),"songType")==2,"P2 plays");
            Thread.sleep(2300);
            int saved=ui(()->{
                require((Long)field(picture,"id")==0 && field(picture,"decoder")==null,"audio-only skips picture");
                toggle.invoke(service);
                return (Integer)method(service.getClass(),"position").invoke(service);
            });
            require(saved>1100,"P2 progresses");
            ui(()->{play.invoke(service,Collections.singletonList(video),video,false);return null;});
            await(()->(Boolean)field(service,"playing") && (Integer)field(current.invoke(service),"songType")==2,"remember P2");
            int restored=ui(()->(Integer)method(service.getClass(),"position").invoke(service));
            require(Math.abs(restored-saved)<500,"returned to P2 playhead");
            result.putInt("P2SavedMs",saved);result.putInt("P2RestoredMs",restored);
        }finally{
            prefs.edit().putInt("cloudVideo",mode).putBoolean("remember",remember).commit();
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
                    require(((android.view.View)field(card,"provider")).isClickable(),"working account switch");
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
    private void uiPolish() throws Exception {
        bindAndLaunch();
        dailyCover();
        profilePages();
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
        ui(()->{
            method(service.getClass(),"playOnline",List.class,Map.class,track,List.class)
                .invoke(service,Collections.singletonList(song),Collections.singletonMap(991_888_113_339L,"https://127.0.0.1:1/unused"),
                        song,Collections.singletonList(song));
            require(!prefs.contains("online_resume"),"unplayed online selection does not displace prior queue");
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
        require(transport.getBoolean("resume_mixed",false),"selected mix recorded");
        require(transport.getString("queue","").startsWith(MIX_LAST+","),"previous local snapshot intact");
        require(transport.getString("mix_queue","").equals(MIX_FIRST+","+cloudId+","+MIX_LAST+","),"mix order persisted");
        require(transport.getString("mix_priority","").equals(cloudId+","),"next-song priority persisted");
        int resume=transport.getInt("mix_position",-1);
        require(resume>=3300 && resume<=7000,"mix position persisted");
        // Open a transient discovery selection without letting it make a network request.
        ExecutorService streamPool=(ExecutorService)field(service,"playbackNet");
        CountDownLatch held=new CountDownLatch(2);
        for(int i=0;i<2;i++) streamPool.submit(()->{
            held.countDown();
            try{blockStreams.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}
        });
        require(held.await(4,TimeUnit.SECONDS),"blocked trial network");
        Object transientSong=savedFixture(track,MIX_SONG+1);
        ui(()->{
            method(service.getClass(),"playOnline",List.class,Map.class,track,List.class)
                .invoke(service,Collections.singletonList(transientSong),Collections.singletonMap(MIX_SONG+1,"https://127.0.0.1:1/qa"),
                        transientSong,Collections.singletonList(transientSong));
            method(service.getClass(),"save",boolean.class).invoke(service,true);
            require((Boolean)field(service,"transientQueue"),"public selection marked temporary");
            method(service.getClass(),"stopPlayback").invoke(service);
            return null;
        });
        require(transport.getInt("mix_position",-1)==resume,"temporary selection did not overwrite mix");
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
