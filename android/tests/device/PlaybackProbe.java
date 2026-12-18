package io.github.queqian1961.relaxer.qaprobe;

import android.app.Instrumentation;
import android.content.*;
import android.net.Uri;
import android.view.MotionEvent;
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
            else if ("recent41".equals(phase)) recent41(result);
            else if ("playlistBackdrop".equals(phase)) playlistBackdrop(result);
            else if ("ambientFlow".equals(phase)) ambientFlow(result);
            else if ("badgeModes".equals(phase)) badgeModes(result);
            else if ("feature37".equals(phase)) feature37(result);
            else if ("memory47".equals(phase)) memory47(result);
            else if ("feature37Deep".equals(phase)) feature37Deep(result);
            else if ("layout38".equals(phase)) layout38(result,false);
            else if ("layout38Land".equals(phase)) layout38(result,true);
            else if ("pinned39".equals(phase)) pinned39(result);
            else if ("search39".equals(phase)) search39(result);
            else if ("morph39".equals(phase)) morph39(result);
            else if ("selection55".equals(phase)) selection55(result);
            else if ("miniSwipe".equals(phase)) miniSwipe(result);
            else if ("interaction".equals(phase)) interaction(result);
            else if (phase.startsWith("launchTab")) checkLaunch(Integer.parseInt(phase.substring(9)),result);
            else if ("partRestore".equals(phase)) partRestore(result);
            else if ("word45Live".equals(phase)) word45Live(result);
            else if ("word45".equals(phase)) word45(result);
            else if ("home44".equals(phase)) home44(result);
            else if ("rail43".equals(phase)) rail43(result);
            else if ("lyricStress".equals(phase)) lyricStress(result);
            else if ("uiPolish".equals(phase)) uiPolish();
            else if ("localVideo".equals(phase)) localVideo(result);
            else if ("excerptRestore".equals(phase)) excerptRestore(result);
            else if ("kgProfileFixture".equals(phase)) kugouProfileFixture();
            else if ("qsCatalog".equals(phase)) qishuiCatalog(result);
            else if ("entryRows".equals(phase)) entryRows(result);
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

    // Exercise the real crop view without touching the user's saved images.
    private void cropGestures(Bundle result)throws Exception{
        ui(()->{
            Class<?> crop=loader.loadClass(context.getPackageName()+".ProfileCrop");
            Class<?> selection=loader.loadClass(crop.getName()+"$Selection");
            Constructor<?> select=selection.getDeclaredConstructor(android.graphics.Bitmap.class,boolean.class);
            Constructor<?> view=crop.getDeclaredConstructor(activity.getClass(),selection,android.widget.SeekBar.class);
            select.setAccessible(true);view.setAccessible(true);
            android.graphics.Bitmap fixture=android.graphics.Bitmap.createBitmap(640,480,android.graphics.Bitmap.Config.ARGB_8888);
            fixture.eraseColor(android.graphics.Color.CYAN);
            for(boolean avatar:new boolean[]{true,false}){
                Object region=select.newInstance(fixture,avatar);
                android.widget.SeekBar bar=new android.widget.SeekBar(activity);
                android.view.View area=(android.view.View)view.newInstance(activity,region,bar);
                new android.widget.FrameLayout(activity).addView(area);
                area.layout(0,0,800,600);
                long now=SystemClock.uptimeMillis();
                int[] ids={0,1};
                MotionEvent.PointerCoords[] points={new MotionEvent.PointerCoords(),new MotionEvent.PointerCoords()};
                int[] actions={MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN | 256,
                        MotionEvent.ACTION_MOVE,MotionEvent.ACTION_MOVE,MotionEvent.ACTION_MOVE,
                        MotionEvent.ACTION_POINTER_UP | 256,MotionEvent.ACTION_UP};
                for(int i=0;i<actions.length;i++){
                    float radius=60+Math.min(3,Math.max(0,i-1))*35;
                    points[0].x=400-radius;points[1].x=400+radius;
                    points[0].y=points[1].y=300;
                    MotionEvent e=MotionEvent.obtain(now,now+i*20,actions[i],i==0||i==6?1:2,ids,points,0,1,1,0,0,android.view.InputDevice.SOURCE_TOUCHSCREEN,0);
                    try{area.dispatchTouchEvent(e);}finally{e.recycle();}
                }
                require(bar.getProgress()==175 && Math.abs((Float)field(region,"zoom")-2.75f)<.01f,
                        "pinch drives crop and slider avatar="+avatar+" progress="+bar.getProgress()+" zoom="+field(region,"zoom"));
                android.graphics.Bitmap out=(android.graphics.Bitmap)method(crop,"result").invoke(area);
                require(out.getWidth()==(avatar?384:1056)&&out.getHeight()==(avatar?384:320)
                        && out.getPixel(0,0)==android.graphics.Color.CYAN,"crop result bounds");
                method(crop,"reset").invoke(area);
                require(bar.getProgress()==0 && (Float)field(region,"zoom")==1,"reset crop");
            }
            return null;
        });
        result.putBoolean("pinchCropAndReset",true);
    }
    private void pressAndCancel(android.view.View row,String label){
        int[] at=new int[2];row.getLocationOnScreen(at);
        float x=at[0]+row.getWidth()/2f,y=at[1]+row.getHeight()/2f;
        long t=SystemClock.uptimeMillis();
        for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_CANCEL}){
            MotionEvent e=MotionEvent.obtain(t,t,action,x,y,0);
            try{activity.dispatchTouchEvent(e);}finally{e.recycle();}
            require(row.isPressed()==(action==MotionEvent.ACTION_DOWN),label+" immediate pressed/cancel state "+action);
        }
    }
    private void settingsFeedback(Bundle result)throws Exception{
        Class<?> m=activity.getClass();
        android.view.View settings=(android.view.View)field(activity,"settings");
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        boolean had=prefs.contains("phoneFullscreen");
        int initial=prefs.getInt("phoneFullscreen",0);
        boolean tablet=ui(()->(boolean)method(m,"tablet").invoke(activity));
        ui(()->{method(m,"drawerSettings",int.class).invoke(activity,0);return null;});
        Thread.sleep(400);
        ui(()->{
            android.view.View entry=findText(settings,"界面与交互");
            if(!(Boolean)field(settings,"split"))entry=(android.view.View)entry.getParent();
            else entry=((android.view.View[])field(settings,"sections"))[4];
            pressAndCancel(entry,"settings");
            if(!(Boolean)field(settings,"split"))entry.performClick();
            return null;
        });
        Thread.sleep(350);
        ui(()->{
            require(findText(settings,"全屏")==null,"no redundant fullscreen chip");
            require(findText(settings,"背景流光")!=null && findText(settings,"AMLL 社区逐字歌词")!=null,
                    "controls retained");
            if(tablet)require(findText(settings,"平板全屏显示")!=null,"tablet switch retained");
            else{
                android.view.View portrait=findText(settings,"竖屏"),landscape=findText(settings,"横屏");
                require(((android.view.ViewGroup)portrait.getParent()).getChildCount()==2,"only two orientations");
                int mask=initial;
                try{
                    for(int bit:new int[]{1,2,1,2}){
                        (bit==1?portrait:landscape).performClick();mask^=bit;
                        require(prefs.getInt("phoneFullscreen",-1)==mask &&
                                portrait.isSelected()==((mask&1)!=0) && landscape.isSelected()==((mask&2)!=0)
                                && (boolean)method(m,"immersiveMode").invoke(activity)==
                                ((mask&((boolean)method(m,"landscape").invoke(activity)?2:1))!=0),"fullscreen mask "+mask);
                    }
                }finally{
                    if(had)prefs.edit().putInt("phoneFullscreen",initial).apply();else prefs.edit().remove("phoneFullscreen").apply();
                    method(m,"refreshStatusBar").invoke(activity);
                }
            }
            if(!(Boolean)field(settings,"split"))activity.onBackPressed();
            activity.onBackPressed();
            return null;
        });
        await(()->!settings.isShown(),"settings closed");
        Thread.sleep(300);
        result.putBoolean("immediateEntryFeedback",true);
        result.putBoolean(tablet?"tabletFullscreen":"fourFullscreenStates",true);
    }
    private void ambientFlow(Bundle result)throws Exception{
        bindAndLaunch();
        final Class<?> m=activity.getClass();
        final SharedPreferences prefs=context.getSharedPreferences("sound",0);
        final boolean hadFlow=prefs.contains("flowingHeader"),oldFlow=prefs.getBoolean("flowingHeader",false);
        final boolean hadMotion=prefs.contains("animationMode");
        final int oldMotion=prefs.getInt("animationMode",0);
        final Object platform=field(activity,"platforms"),oldPlatform=field(platform,"selected");
        final Class<?> type=oldPlatform.getClass();
        final Object[] brands=type.getEnumConstants();
        final Method select=method(platform.getClass(),"select",type), refresh=method(m,"refreshAmbientLight");
        final Object browse=field(activity,"browseBackground");
        try{
            ui(()->{prefs.edit().putBoolean("flowingHeader",true).putInt("animationMode",0).commit();
                select.invoke(platform,brands[0]);refresh.invoke(activity);return null;});
            await(()->(Boolean)field(browse,"scheduled"),"main header scheduled");
            require(ui(()->{Object root=field(activity,"root");
                int height=((android.view.View)root).getHeight();
                float light=(Float)field(browse,"lightHeight");
                return height>0 && light/height>.199f && light/height<.23f;
            }),"one loop and bounded top height");
            float first=ui(()->(Float)field(browse,"phase"));
            Thread.sleep(520);
            require(ui(()->Math.abs((Float)field(browse,"phase")-first)>.01f),"continuous phase updates");
            ui(()->{
                int[] taps={0};
                android.view.ViewGroup cover=(android.view.ViewGroup)method(m,"playableCover",
                        android.widget.ImageView.class,Runnable.class).invoke(activity,
                        new android.widget.ImageView(activity),(Runnable)()->taps[0]++);
                android.view.View shortcut=cover.getChildAt(1);
                require(shortcut.getBackground()==null &&
                        shortcut.getLayoutParams().width>=40*activity.getResources().getDisplayMetrics().density,
                        "playlist shortcut without disc keeps tap area");
                shortcut.performClick();
                require(taps[0]==1,"single playlist action");
                return null;
            });
            result.putBoolean("playlistShortcut",true);
            final android.view.View dock=(android.view.View)field(activity,"dock");
            int origin=ui(()->(Integer)field(activity,"page"));
            android.view.View bar=(android.view.View)field(activity,"bottomBar");
            android.view.View mini=(android.view.View)field(activity,"mini");
            Method show=method(bar.getClass(),"show",boolean.class,boolean.class,boolean.class);
            ui(()->{
                show.invoke(bar,true,false,false);
                show.invoke(bar,true,true,true);
                return null;
            });
            float[] mid=new float[2];
            await(()->{
                float alpha=mini.getAlpha();
                if(alpha<=0 || alpha>=1)return false;
                mid[0]=alpha;
                show.invoke(bar,true,false,true);
                require(mini.getAlpha()==alpha,"reverse mini without jumping");
                return true;
            },"mini enters progressively");
            await(()->mini.getAlpha()>0 && mini.getAlpha()<mid[0],"mini exits progressively");
            await(()->mini.getVisibility()==android.view.View.GONE,"mini fully gone");
            ui(()->{
                show.invoke(bar,true,currentId()!=0,false);
                method(m,"openStats").invoke(activity);
                return null;
            });
            await(()->{
                float alpha=dock.getAlpha();
                if(alpha<=0 || alpha>=1)return false;
                mid[1]=alpha;activity.onBackPressed();
                require(dock.getAlpha()==alpha,"reverse dock without jumping");
                return true;
            },"dock exits progressively");
            await(()->dock.getAlpha()>mid[1] && dock.getAlpha()<1,"dock reenters progressively");
            await(()->dock.getAlpha()==1,"dock reverse completes");
            ui(()->{method(m,"openStats").invoke(activity);return null;});
            await(()->dock.getVisibility()==android.view.View.GONE,"dock finishes leaving");
            result.putBoolean("reversibleDockAndMini",true);
            ui(()->{
                android.widget.ListView history=(android.widget.ListView)field(field(activity,"stats"),"list");
                if(history.getFirstVisiblePosition()==0 && history.getChildCount()>1){
                    android.view.View row=history.getChildAt(1);
                    if(row.getBottom()<=history.getHeight()){
                        pressAndCancel(row,"history");
                        result.putBoolean("immediateHistoryFeedback",true);
                    }
                }
                return null;
            });
            require(ui(()->dock.getVisibility()==android.view.View.GONE &&
                    "本地主页".contentEquals(((android.widget.TextView)field(activity,"heading")).getText())),
                    "independent listening page");
            if(ui(()->(Boolean)method(m,"sideRail").invoke(activity))){
                Object panel=field(activity,"settings");
                android.view.View list=(android.view.View)field(panel,"sideList");
                ui(()->{
                    method(m,"drawerSettings",int.class).invoke(activity,1);
                    require(list.getTranslationX()>0,"equalizer slide from independent profile");
                    return null;
                });
                await(()->list.getTranslationX()==0,"equalizer settled");
                ui(()->{activity.onBackPressed();return null;});
                await(()->!((android.view.View)panel).isShown(),"back from equalizer");
                require(ui(()->!dock.isShown()),"profile keeps rail hidden");
                result.putBoolean("independentSettings",true);
            }
            ui(()->{activity.onBackPressed();return null;});
            require(ui(()->dock.getVisibility()==android.view.View.VISIBLE &&
                    (Integer)field(activity,"page")==origin),"restore listening page origin");
            await(()->dock.getAlpha()==1,"dock finishes entering");
            result.putBoolean("independentStats",true);
            cropGestures(result);
            settingsFeedback(result);
            ui(()->{
                method(m,"drawerSettings",int.class).invoke(activity,4);
                if((boolean)method(m,"sideRail").invoke(activity))
                    require(((android.view.View)field(field(activity,"settings"),"sideList")).getTranslationX()>0,
                            "settings list enters from right");
                return null;
            });
            require(ui(()->((android.view.View)field(activity,"root")).getBackground()==browse &&
                    ((android.view.View)field(activity,"settings")).getBackground()==null &&
                    ((android.view.View)field(activity,"library")).getVisibility()==android.view.View.INVISIBLE &&
                    (Boolean)field(browse,"scheduled")),"one root surface beneath status and settings");
            if(ui(()->(Boolean)method(m,"sideRail").invoke(activity))){
                android.view.View settings=(android.view.View)field(activity,"settings");
                android.view.View library=(android.view.View)field(activity,"library");
                android.view.View sideList=(android.view.View)field(settings,"sideList");
                boolean exitingRight=false;
                CountDownLatch overlap=new CountDownLatch(1);
                android.view.ViewTreeObserver.OnPreDrawListener aligned=()->{
                    if(library.isShown() && settings.isShown() && sideList.getTranslationX()>0 &&
                            library.getAlpha()>0 && library.getAlpha()<1 &&
                            Math.abs(library.getAlpha()+sideList.getAlpha()-1)<.001f)overlap.countDown();
                    return true;
                };
                ui(()->{library.getViewTreeObserver().addOnPreDrawListener(aligned);return null;});
                for(int sample=0;sample<30;sample++){
                    if(sample==15){
                        await(()->sideList.getTranslationX()==0,"settings list settles at left");
                        ui(()->{activity.onBackPressed();return null;});
                    }
                    if(sample>15 && ui(()->sideList.getTranslationX()>0))exitingRight=true;
                    require(ui(()->settings.getVisibility()!=android.view.View.VISIBLE ||
                            dock.getVisibility()!=android.view.View.VISIBLE ||
                            dock.getWidth()+dock.getTranslationX()<=sideList.getTranslationX()+1),
                            "navigation and settings labels never overlap");
                    require(ui(()->settings.getTranslationY()==0 && settings.getAlpha()==1 &&
                            ((android.view.View)field(activity,"root")).getBackground()==browse &&
                            (settings.isShown()!=library.isShown() || (boolean)field(settings,"leaving") && settings.isShown() && library.isShown())),
                            "stationary root with overlap only on exit");
                    Thread.sleep(18);
                }
                await(()->dock.getVisibility()==android.view.View.VISIBLE &&
                        settings.getVisibility()==android.view.View.GONE,"restore tablet rail");
                ui(()->{library.getViewTreeObserver().removeOnPreDrawListener(aligned);return null;});
                require(exitingRight && overlap.getCount()==0,"settings rail and returning page animate together");
                result.putBoolean("railAndPageShareFrame",true);
                result.putBoolean("settingsListBothDirections",true);
                result.putBoolean("stationarySettings",true);
                ui(()->{method(m,"drawerSettings",int.class).invoke(activity,4);return null;});
            }
            float fullHeight=ui(()->(Float)field(browse,"lightHeight"));
            ui(()->{prefs.edit().putBoolean("flowingHeader",false).commit();refresh.invoke(activity);return null;});
            require(ui(()->!(Boolean)field(browse,"scheduled")&&(Float)field(browse,"lightHeight")==fullHeight),
                    "static and moving use the same full-width top");
            ui(()->{prefs.edit().putBoolean("flowingHeader",true).commit();refresh.invoke(activity);return null;});
            ui(()->{prefs.edit().putInt("animationMode",1).commit();refresh.invoke(activity);return null;});
            float reduced=ui(()->(Float)field(browse,"phase"));
            Thread.sleep(280);
            require(ui(()->!(Boolean)field(browse,"scheduled")&&(Float)field(browse,"phase")==reduced),
                    "reduced motion keeps wide geometry but does not schedule frames");
            ui(()->{prefs.edit().putInt("animationMode",0).commit();refresh.invoke(activity);return null;});
            await(()->(Boolean)field(browse,"scheduled"),"resumed settings flow");
            try(android.os.ParcelFileDescriptor ignored=getUiAutomation().executeShellCommand("input keyevent 3")){}
            await(()->!(Boolean)field(browse,"scheduled")
                    && !(Boolean)field(activity,"lightingResumed"),"background app unschedules shared header");
            float stopped=ui(()->(Float)field(browse,"phase"));
            Thread.sleep(280);
            require(ui(()->(Float)field(browse,"phase")==stopped),"background phase stationary");
            result.putBoolean("bounded25fps",true);
            result.putBoolean("reducedMotionStops",true);
            result.putBoolean("singleRootSurface",true);
            result.putBoolean("activityPauseStops",true);
        }finally{
            ui(()->{SharedPreferences.Editor restore=prefs.edit();
                if(hadFlow)restore.putBoolean("flowingHeader",oldFlow);else restore.remove("flowingHeader");
                if(hadMotion)restore.putInt("animationMode",oldMotion);else restore.remove("animationMode");
                restore.commit();select.invoke(platform,oldPlatform);refresh.invoke(activity);return null;});
        }
    }
    private static void badge(android.widget.TextView view,int mode,String provider,String body,boolean playlist)throws Exception{
        String decorated=mode==3&&!body.isEmpty()?provider+" · "+body:mode==3?provider:body;
        require(view.getText().toString().equals(decorated),"badge text "+mode+" "+view.getText());
        boolean icon=view.getCompoundDrawablesRelative()[0]!=null;
        require(icon==(mode==1||mode==2),"badge drawable "+mode);
        String description=mode==2?provider:mode==1?(playlist?"云端歌单":"云端歌曲"):null;
        if(description!=null&&!body.isEmpty())description+=" · "+body;
        require(Objects.equals(description,view.getContentDescription()),"badge a11y "+mode);
        require(view.getVisibility()==(mode==0&&body.isEmpty()?android.view.View.GONE:android.view.View.VISIBLE),
                "no empty badge-only row");
    }
    private void word45Live(Bundle result)throws Exception{
        bindAndLaunch();
        Class<?> cloud=loader.loadClass(context.getPackageName()+".CloudMusic");
        Class<?> track=loader.loadClass(context.getPackageName()+".Track");
        Class<?> lyrics=loader.loadClass(context.getPackageName()+".Lyrics");
        Constructor<?> ctor=track.getDeclaredConstructor(long.class,String.class,String.class,String.class,long.class,String.class);
        ctor.setAccessible(true);
        Object net=ctor.newInstance(1413464902L,"test","","",0L,"");
        Object yrc=method(cloud,"lyrics",track).invoke(null,net);
        result.putBoolean("neteaseNative",(Boolean)field(yrc,"hasWords"));
        Object title=ctor.newInstance(186016L,"test","","",0L,"");
        Object empty=method(lyrics,"parse",byte[].class).invoke(null,(Object)new byte[0]);
        Method community=method(cloud,"community",track,lyrics);
        Object ttml=community.invoke(null,title,empty);
        result.putBoolean("neteaseTTML",(Boolean)field(ttml,"hasWords"));
        Class<?> platform=loader.loadClass(context.getPackageName()+".MusicPlatform");
        Constructor<?> qqCtor=track.getDeclaredConstructor(platform,long.class,String.class,String.class,
                String.class,long.class,String.class,String.class,String.class,int.class);
        qqCtor.setAccessible(true);
        Object qq=qqCtor.newInstance(platform.getEnumConstants()[1],97773L,"test","","",0L,"","0039MnYb0qxYhV","",0);
        Object qt=community.invoke(null,qq,empty);
        result.putBoolean("qqTTML",(Boolean)field(qt,"hasWords"));
        Object qrc=method(cloud,"lyrics",track).invoke(null,qq);
        result.putBoolean("qqTimed",(Boolean)field(qrc,"timed"));
        result.putBoolean("qqNative",(Boolean)field(qrc,"hasWords"));
        require(result.getBoolean("neteaseNative") && result.getBoolean("neteaseTTML") && result.getBoolean("qqTTML"),"network lyric samples");
    }
    private void word45(Bundle result)throws Exception{
        bindAndLaunch();
        Class<?> lyrics=loader.loadClass(context.getPackageName()+".Lyrics");
        Class<?> view=field(activity,"lines").getClass();
        String script="[0,1000](0,1000,0)前奏\n[1000,5000](1000,1200,0)月光(2200,1400,0)落在(3600,2400,0)遥远的山间\n[6000,1000](6000,1000,0)晚安";
        Method parse=method(lyrics,"parse",byte[].class);
        Object song=parse.invoke(null,(Object)script.getBytes("UTF-8"));
        Object plain=parse.invoke(null,(Object)"[00:00]前奏\n[00:01]月光落在遥远的山间\n[00:06]晚安".getBytes("UTF-8"));
        Method bind=method(view,"bind",lyrics),position=method(view,"position",int.class);
        SharedPreferences settings=context.getSharedPreferences("sound",0);
        boolean had=settings.contains("wordMode");
        int old=settings.getInt("wordMode",0);
        android.view.View lines=ui(()->{
            Constructor<?> ctor=view.getDeclaredConstructor(activity.getClass(),Runnable.class);
            ctor.setAccessible(true);
            android.view.View v=(android.view.View)ctor.newInstance(activity,(Runnable)()->{});
            v.setBackgroundColor(0xfff6f5fb);
            activity.addContentView(v,new android.view.ViewGroup.LayoutParams(-1,-1));
            return v;
        });
        try{
            android.widget.ListView list=(android.widget.ListView)field(lines,"list");
            for(int mode:new int[]{0,1,2}){
                for(Object sample:new Object[]{song,plain}){
                    ui(()->{
                        settings.edit().putInt("wordMode",mode).apply();
                        bind.invoke(lines,sample);
                        position.invoke(lines,1750);
                        return null;
                    });
                    await(()->list.getChildCount()>1 && (int)field(lines,"focus")==1,"centered lyric");
                    Thread.sleep(250);
                    boolean expected=mode==0 || (mode==1 && sample==song);
                    int[] counts=new int[2];
                    for(int i=0;i<2;i++){
                        int moment=i==0?1750:4900;
                        counts[i]=ui(()->{
                            position.invoke(lines,moment);
                            android.view.View row=list.getChildAt(1-list.getFirstVisiblePosition());
                            android.widget.TextView text=(android.widget.TextView)field(row,"original");
                            require((field(text,"timing")!=null)==expected,"timing mode "+mode);
                            android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(text.getWidth(),text.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);
                            text.draw(new android.graphics.Canvas(image));
                            int colored=0;
                            for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)
                                if(android.graphics.Color.alpha(image.getPixel(x,y))>210)colored++;
                            image.recycle();
                            return colored;
                        });
                        if(mode==0 && sample==song)layoutCapture("word45-"+i);
                    }
                    require(expected?counts[1]>counts[0]+20:counts[1]==counts[0],"highlight sweep "+Arrays.toString(counts));
                }
            }
            result.putBoolean("sixHighlightCases",true);
        }finally{
            ui(()->{
                ((android.view.ViewGroup)lines.getParent()).removeView(lines);
                SharedPreferences.Editor restore=settings.edit();
                if(had)restore.putInt("wordMode",old);else restore.remove("wordMode");
                require(restore.commit(),"restore lyric preference before instrumentation exits");
                return null;
            });
        }
    }
    private void home44(Bundle result)throws Exception{
        bindAndLaunch();
        Object home=field(activity,"home"),catalog=field(activity,"discover"),picker=field(activity,"platforms");
        Class<?> h=home.getClass(),platform=field(picker,"selected").getClass();
        Object old=field(picker,"selected"),provider=platform.getEnumConstants()[3];
        Method select=method(picker.getClass(),"select",platform);
        Method cancel=method(catalog.getClass(),"cancelHome");
        Method request=method(h,"requestDue");
        Method songs=method(h,"onlineSongs",List.class,boolean.class);
        Method lists=method(h,"onlineLists",List.class);
        Constructor<?> ctor=loader.loadClass(context.getPackageName()+".Track").getDeclaredConstructor(
                platform,long.class,String.class,String.class,String.class,long.class,String.class,String.class,String.class,int.class);
        ctor.setAccessible(true);
        Object fallback=ctor.newInstance(provider,998231L,"mix","artist","",60000L,"","998231","",0);
        Object daily=ctor.newInstance(provider,998232L,"daily","artist","",60000L,"","998232","",0);
        ui(()->{
            boolean internet=(boolean)field(home,"internet"),connected=(boolean)field(home,"connected");
            try{
                method(activity.getClass(),"restoreDailyHome").invoke(activity);
                setField(home,"connected",false);
                select.invoke(picker,provider);
                cancel.invoke(catalog);
                method(h,"resetOnline").invoke(home);
                setField(home,"internet",true);
                Object d=field(home,"dailyLoad"),s=field(home,"songLoad"),l=field(home,"listLoad");
                request.invoke(home);
                require(!(boolean)field(d,"loading")&&!(boolean)field(l,"loading"),"offline wait");
                setField(home,"connected",true);
                request.invoke(home);
                require((boolean)field(d,"loading")&&(boolean)field(l,"loading")&&!(boolean)field(s,"loading"),"daily first");
                Object first=field(catalog,"homeDaily");
                request.invoke(home);
                require(first==field(catalog,"homeDaily"),"no duplicate");
                songs.invoke(home,Collections.emptyList(),true);
                lists.invoke(home,Collections.emptyList());
                require((boolean)field(d,"failed")&&(boolean)field(l,"failed")&&(boolean)field(s,"loading"),"empty feed launches fallback");
                songs.invoke(home,Collections.singletonList(fallback),false);
                require((boolean)field(d,"failed")&&((List<?>)field(home,"recommendations")).isEmpty(),"mix does not complete daily");
                setField(d,"due",0L);setField(l,"due",0L);
                request.invoke(home);
                require((boolean)field(d,"loading")&&(boolean)field(l,"loading")&&!(boolean)field(s,"loading"),"only failed feeds retried");
                songs.invoke(home,Collections.singletonList(daily),true);
                songs.invoke(home,Collections.singletonList(fallback),false);
                require(((List<?>)field(home,"online")).get(0)==daily,"late public mix cannot replace daily");
                result.putBoolean("dailyRecoveryAndLateMix",true);
                int generation=(int)field(catalog,"homeRevision");
                select.invoke(picker,platform.getEnumConstants()[2]);
                require((int)field(catalog,"homeRevision")>generation&&((List<?>)field(home,"recommendations")).isEmpty(),"platform invalidates old results");
                lists.invoke(home,Collections.emptyList());
                require(!(boolean)field(l,"failed")&&!(boolean)method(l.getClass(),"pending").invoke(l),"empty Bili folders are valid");
                cancel.invoke(catalog);method(h,"resetOnline").invoke(home);
                setField(home,"internet",false);request.invoke(home);
                require(!(boolean)field(s,"loading")&&!(boolean)field(l,"loading"),"online setting off");
                result.putBoolean("switchAndOfflineSetting",true);
            }finally{
                cancel.invoke(catalog);
                setField(home,"connected",connected);setField(home,"internet",internet);
                select.invoke(picker,old);
            }
            return null;
        });
    }
    private void badgeModes(Bundle result)throws Exception{
        bindAndLaunch();
        final Class<?> m=activity.getClass();
        final Object platforms=field(activity,"platforms"),previous=field(platforms,"selected");
        final Class<?> platform=previous.getClass();
        final Object net=platform.getEnumConstants()[0];
        final String provider="网易云音乐";
        final Class<?> track=loader.loadClass(context.getPackageName()+".Track");
        final Class<?> playlist=loader.loadClass(context.getPackageName()+".CloudMusic$Playlist");
        Constructor<?> trackCtor=track.getDeclaredConstructor(platform,long.class,String.class,String.class,
                String.class,long.class,String.class,String.class,String.class,int.class);
        trackCtor.setAccessible(true);
        final Object t=trackCtor.newInstance(net,321009876L,"主题验收示例","示例歌手","示例专辑",60000L,"","321009876","",0);
        Constructor<?> pc=playlist.getDeclaredConstructor(platform,long.class,String.class,String.class);
        pc.setAccessible(true);
        final Object collection=pc.newInstance(net,321009877L,"验收歌单","");
        final Object home=field(activity,"home"),discovery=field(activity,"discover");
        final Class<?> songRow=loader.loadClass(context.getPackageName()+".MainActivity$SongRow");
        Constructor<?> rc=songRow.getDeclaredConstructor(m);rc.setAccessible(true);
        final SharedPreferences prefs=context.getSharedPreferences("sound",0);
        final Map<String,?> initial=prefs.getAll();
        final String[] keys={"songMark","playlistMark","songAreas","playlistAreas"};
        try{
            ui(()->{
                method(platforms.getClass(),"select",platform).invoke(platforms,net);
                method(m,"restoreDailyHome").invoke(activity);
                method(discovery.getClass(),"cancelHome").invoke(discovery);
                method(home.getClass(),"onlineSongs",List.class,boolean.class).invoke(home,Collections.singletonList(t),false);
                method(home.getClass(),"onlineLists",List.class).invoke(home,Collections.singletonList(collection));
                android.widget.LinearLayout rec=(android.widget.LinearLayout)field(home,"cards");
                android.widget.LinearLayout songs=(android.widget.LinearLayout)field(home,"songRows");
                require(rec.getChildCount()==1&&((List<?>)field(home,"mix")).size()==1,"actual home fixture ready");
                method(discovery.getClass(),"showFeatured",List.class).invoke(discovery,Collections.singletonList(collection));
                android.widget.LinearLayout rails=(android.widget.LinearLayout)field(discovery,"cards");
                Object row=rc.newInstance(activity);
                android.widget.TextView details=(android.widget.TextView)field(row,"by");
                android.widget.TextView homeBadge=(android.widget.TextView)field(home,"source");
                android.widget.TextView playlistBadge=(android.widget.TextView)((android.widget.LinearLayout)rec.getChildAt(0)).getChildAt(2);
                android.widget.TextView discoverBadge=(android.widget.TextView)((android.widget.LinearLayout)rails.getChildAt(0)).getChildAt(2);
                android.widget.TextView content=new android.widget.TextView(activity);
                Method rendered=method(m,"songCredit",android.widget.TextView.class,track,String.class,int.class);
                Method refresh=method(m,"refreshMarks");
                for(int song=0;song<4;song++)for(int pl=0;pl<4;pl++){
                    prefs.edit().putInt("songMark",song).putInt("playlistMark",pl).putInt("songAreas",31).putInt("playlistAreas",31).commit();
                    refresh.invoke(activity);
                    method(songRow,"bind",track).invoke(row,t);
                    badge(homeBadge,song,provider,"",false);
                    badge(playlistBadge,pl,provider,"",true);
                    badge(discoverBadge,pl,provider,"",true);
                    rendered.invoke(activity,details,t,"示例歌手 · 1:00",16);
                    badge(details,song,provider,"示例歌手 · 1:00",false);
                    rendered.invoke(activity,content,t,"示例歌手 · 示例专辑",2);
                    badge(content,song,provider,"示例歌手 · 示例专辑",false);
                }
                prefs.edit().putInt("songMark",3).putInt("playlistMark",2).putInt("songAreas",2).putInt("playlistAreas",1).commit();
                refresh.invoke(activity);
                badge(homeBadge,0,provider,"",false);
                badge(playlistBadge,2,provider,"",true);
                badge(discoverBadge,0,provider,"",true);
                rendered.invoke(activity,content,t,"示例歌手",2);
                badge(content,3,provider,"示例歌手",false);
                return null;
            });
            result.putInt("songPlaylistModeCombinations",16);
            result.putBoolean("homeDiscoverAndDetailBadges",true);
            result.putBoolean("noBadgeOnlyLineOrProviderSeparator",true);
        }finally{
            ui(()->{
                SharedPreferences.Editor restore=prefs.edit();
                for(String key:keys){Object value=initial.get(key);if(value instanceof Integer)restore.putInt(key,(Integer)value);else restore.remove(key);}
                restore.commit();
                method(platforms.getClass(),"select",platform).invoke(platforms,previous);
                method(m,"refreshMarks").invoke(activity);
                return null;
            });
        }
    }

    private static android.view.View named(android.view.View tree,String label){
        if(label.contentEquals(tree.getContentDescription()==null?"":tree.getContentDescription()))return tree;
        if(tree instanceof android.widget.TextView&&label.contentEquals(((android.widget.TextView)tree).getText()))return tree;
        if(tree instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)tree;
            for(int i=0;i<group.getChildCount();i++){
                android.view.View found=named(group.getChildAt(i),label);if(found!=null)return found;
            }
        }
        return null;
    }
    private static void clickNamed(android.view.View tree,String title){
        android.view.View target=named(tree,title);
        for(android.view.View view=target;view!=null;){
            if(view.isClickable()&&view.performClick())return;
            view=view.getParent() instanceof android.view.View?(android.view.View)view.getParent():null;
        }
        throw new AssertionError("not clickable: "+title);
    }
    private void feature37(Bundle result)throws Exception{
        bindAndLaunch();
        Class<?> m=activity.getClass();
        Object playlists=field(activity,"playlists"), finder=field(activity,"finder");
        final SharedPreferences prefs=context.getSharedPreferences("sound",0),
                catalog=context.getSharedPreferences("catalog",0);
        boolean hadLikes=prefs.contains("likedInLists"),likes=prefs.getBoolean("likedInLists",false);
        String oldOrder=catalog.getString("playlistOrder",null);
        try{
            ui(()->{method(m,"openPlaylists").invoke(activity);return null;});
            await(()->named((android.view.View)playlists,"下载记录")!=null,"download history entry laid out");
            ui(()->{
                android.view.View tree=(android.view.View)playlists;
                android.view.View liked=(android.view.View)field(playlists,"likedShortcut");
                require(named(tree,"下载记录")!=null,"download history fourth entry");
                require(((android.view.ViewGroup)liked).getChildCount()==2,"quick-card count removed");
                prefs.edit().putBoolean("likedInLists",true).commit();
                method(m,"refreshPlaylistEntries").invoke(activity);
                require(liked.getVisibility()==android.view.View.GONE,"favorite hidden from quick cards");
                List<?> rows=(List<?>)field(playlists,"ordered");
                require(rows.stream().filter(row->{try{return field(row,"name").equals("我喜欢");}catch(Exception e){return false;}}).count()==1,
                        "exactly one favorite row");
                android.view.View dots=named(tree,"我的歌单选项");require(dots!=null&&dots.performClick(),"playlist options");
                android.app.Dialog sheet=(android.app.Dialog)field(activity,"sheet");
                android.view.View group=sheet.getWindow().getDecorView();
                require(named(group,"新建歌单")!=null&&named(group,"调整顺序")!=null,"menu entries");
                if(rows.size()>1){
                    String title=(String)field(rows.get(0),"name");
                    clickNamed(group,"调整顺序");
                    sheet=(android.app.Dialog)field(activity,"sheet");group=sheet.getWindow().getDecorView();
                    android.view.View up=named(group,"下移"+title);
                    require(up!=null&&up.performClick(),"accessible reorder");
                    require(Objects.equals(oldOrder,catalog.getString("playlistOrder",null)),"draft doesn't save");
                    named(group,"取消").performClick();
                    require(Objects.equals(oldOrder,catalog.getString("playlistOrder",null)),"cancel doesn't save");
                    dots.performClick();
                    sheet=(android.app.Dialog)field(activity,"sheet");
                    clickNamed(sheet.getWindow().getDecorView(),"调整顺序");
                    sheet=(android.app.Dialog)field(activity,"sheet");group=sheet.getWindow().getDecorView();
                    named(group,"下移"+title).performClick();
                    named(group,"保存").performClick();
                    require(catalog.getString("playlistOrder",null)!=null,"saved local order");
                }else sheet.dismiss();
                clickNamed(tree,"下载记录");
                android.view.View downloads=(android.view.View)field(activity,"downloadPage");
                require(downloads.isShown()&&named((android.view.View)field(activity,"header"),"下载记录")!=null,
                       "download history is a real navigable page");
                require((field(activity,"sheet")==null||!((android.app.Dialog)field(activity,"sheet")).isShowing())&&(int)field(activity,"page")==4,"no sheet");
                require(((android.view.View)field(activity,"dock")).isShown(),"primary dock stays visible");
                Bundle state=new Bundle();
                method(m,"onSaveInstanceState",Bundle.class).invoke(activity,state);
                require(state.getInt("page")==4&&state.getInt("downloadOrigin")==3,"stores download route for rotation");
                ((android.view.View)field(activity,"goBack")).performClick();
                require((int)field(activity,"page")==3&&!downloads.isShown(),"download back returns to My");
                clickNamed(tree,"最近");
                String pkg=context.getPackageName();
                Class<?> trackType=loader.loadClass(pkg+".Track"), platformType=loader.loadClass(pkg+".MusicPlatform");
                Constructor<?> local=trackType.getDeclaredConstructor(long.class,Uri.class,String.class,String.class,String.class,
                        long.class,boolean.class,long.class,boolean.class);local.setAccessible(true);
                Constructor<?> cloud=trackType.getDeclaredConstructor(platformType,long.class,String.class,String.class,String.class,
                        long.class,String.class,String.class,String.class,int.class);cloud.setAccessible(true);
                List<Object> shown=(List<Object>)field(activity,"rows");shown.clear();
                Object fixture=local.newInstance(6420044L,Uri.parse("content://qa.synthetic/irrelevant"),"本地历史夹具","歌手","",1000L,false,System.currentTimeMillis(),false);
                shown.add(fixture);
                Object cloudRow=cloud.newInstance(platformType.getEnumConstants()[0],85127891L,"云端历史夹具","演示","",1000L,"","","",0);
                setField(cloudRow,"lastPlayed",System.currentTimeMillis()-15000L);
                shown.add(cloudRow);
                android.widget.BaseAdapter songAdapter=(android.widget.BaseAdapter)field(activity,"adapter");
                android.view.ViewGroup parent=(android.view.ViewGroup)field(activity,"songs");
                for(int i=0;i<shown.size();i++){
                    Object row=field(songAdapter.getView(i,null,parent),"face");
                    android.view.View block=(android.view.View)field(row,"playbackSource");
                    require(((android.view.View)field(row,"like")).getVisibility()==android.view.View.GONE,"no recent heart");
                    require(((android.view.View)field(row,i==0?"playbackLocal":"playbackLogo")).getVisibility()==android.view.View.VISIBLE&&
                            (i==0?"本地":"网易云音乐").contentEquals(block.getContentDescription()),"boxed local or native provider logo");
                    android.widget.TextView stamp=(android.widget.TextView)field(row,"played"),artist=(android.widget.TextView)field(row,"by");
                    require(stamp.getText().toString().startsWith("今天")&&!stamp.getText().toString().contains("有效播放"),
                            "timestamp retained without count");
                    require(artist.getCompoundDrawablesRelative()[0]==null&&artist.getContentDescription()==null,
                            "no duplicate inline badge");
                    require(((android.view.View)field(row,"menu")).getVisibility()==android.view.View.VISIBLE,"song menu retained");
                }
                result.putBoolean("recentHistoryLogoTimestampAndNoHeart",true);
                method(m,"restoreDailyHome").invoke(activity);
                android.view.View toolbar=(android.view.View)field(activity,"header");
                android.view.View browser=(android.view.View)field(activity,"browser");
                float alpha=toolbar.getAlpha();
                android.graphics.Rect actual=new android.graphics.Rect();toolbar.getHitRect(actual);
                method(finder.getClass(),"show",android.view.View.class,android.view.View.class,boolean.class,boolean.class,String.class)
                        .invoke(finder,toolbar,field(activity,"homePlatform"),false,true,"");
                android.view.View card=(android.view.View)field(finder,"card");
                require(card.getAlpha()==1&&card.getBackground()==null&&toolbar.getAlpha()==alpha,"native toolbar stays drawn at first frame");
                android.view.View pill=(android.view.View)field(finder,"bar"),body=(android.view.View)field(finder,"scroll");
                require(field(finder,"pill")!=null&&body.getBackground()!=null,"opaque pill and legible results independent of the header");
                require(browser.getImportantForAccessibility()==android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                        "search traps accessibility");
                method(finder.getClass(),"dismiss").invoke(finder);
                return null;
            });
            await(()->!(Boolean)method(finder.getClass(),"open").invoke(finder),"search collapsed cleanly");
            result.putBoolean("searchPillOnlyAndUnderlyingToolbarIntact",true);
            result.putBoolean("favoritePlacementAndReorderCancel",true);
            result.putBoolean("downloadHistoryQuickEntry",true);
        }finally{
            ui(()->{
                SharedPreferences.Editor p=prefs.edit();
                if(hadLikes)p.putBoolean("likedInLists",likes);else p.remove("likedInLists");
                p.commit();
                SharedPreferences.Editor c=catalog.edit();if(oldOrder==null)c.remove("playlistOrder");else c.putString("playlistOrder",oldOrder);
                c.commit();
                return null;
            });
        }
    }

    private void memory47(Bundle result)throws Exception{
        bindAndLaunch();
        Class<?> m=activity.getClass();
        Method update=method(m,"updateTime"),move=method(m,"navigate",int.class,int.class),
                expand=method(m,"expand",boolean.class),stats=method(m,"openStats");
        await(()->currentId()!=0,"restored track required for expanded-player stress");
        for(int batch=0;batch<=6;batch++){
            for(int i=0;i<15;i++){
                final int pos=i;
                ui(()->{move.invoke(activity,pos%2,0);return null;});
                Thread.sleep(55);
                ui(()->{stats.invoke(activity);return null;});
                Thread.sleep(55);
                ui(()->{expand.invoke(activity,true);return null;});
                Thread.sleep(90);
                ui(()->{
                    for(int n=0;n<200;n++)update.invoke(activity);
                    expand.invoke(activity,false);return null;
                });
                Thread.sleep(65);
            }
            ui(()->{move.invoke(activity,0,0);return null;});
            Thread.sleep(1000);
            measure(result,"batch"+batch);
        }
        Thread.sleep(12000);
        measure(result,"rest");
        result.putInt("updateTime",21000);
        result.putInt("cycles",105);
    }
    private void measure(Bundle result,String label)throws Exception{
        int before=Debug.getPss()>Integer.MAX_VALUE?0:(int)Debug.getPss();
        Runtime rt=Runtime.getRuntime();
        rt.gc();System.runFinalization();rt.gc();Thread.sleep(500);
        Debug.MemoryInfo info=new Debug.MemoryInfo();Debug.getMemoryInfo(info);
        String line=label+" beforePss="+before+" pss="+info.getTotalPss()+" javaUsed="+
                (rt.totalMemory()-rt.freeMemory())/1024+" nativeUsed="+Debug.getNativeHeapAllocatedSize()/1024+
                " graphics="+info.getMemoryStat("summary.graphics")+" threads="+Thread.activeCount();
        result.putString(label,line);
        android.util.Log.i("RelaxerMemory47",line);
    }
    private void feature37Deep(Bundle result)throws Exception{
        bindAndLaunch();
        String pkg=context.getPackageName();
        Class<?> main=activity.getClass(), type=loader.loadClass(pkg+".MusicPlatform"),
                collectionType=loader.loadClass(pkg+".CloudMusic$Playlist"), trackType=loader.loadClass(pkg+".Track"),
                scopeType=loader.loadClass(pkg+".PinnedCache$Scope");
        Object catalog=field(activity,"discover");
        Object guest=Arrays.stream(type.getEnumConstants()).filter(it->it.toString().equals("QISHUI")).findFirst().get();
        long id=818001190020299999L;
        Constructor<?> item=collectionType.getDeclaredConstructor(type,long.class,String.class,String.class);item.setAccessible(true);
        Constructor<?> track=trackType.getDeclaredConstructor(type,long.class,String.class,String.class,String.class,
              long.class,String.class,String.class,String.class,int.class);track.setAccessible(true);
        Constructor<?> scopeConstructor=scopeType.getDeclaredConstructor(type,long.class);scopeConstructor.setAccessible(true);
        Object list=item.newInstance(guest,id,"独立缓存验收","");
        Object song=track.newInstance(guest,81800119L,"固定缓存哨兵","演示","",1000L,"","81800119","",0);
        Object scope=scopeConstructor.newInstance(guest,id),cache=field(catalog,"pinnedCache");
        Object fresh=track.newInstance(guest,81800120L,"新曲","新人","",1000L,"","81800120","",0);
        Method rank=method(catalog.getClass(),"rankRecommendations",List.class,Map.class,Set.class);
        Set<Long> previous=new LinkedHashSet<>();
        previous.add((Long)field(song,"id"));
        List<?> next=(List<?>)rank.invoke(null,new ArrayList<>(Arrays.asList(song,fresh,song)),
                Collections.singletonMap("演示",100),previous);
        require(next.size()==2 && next.get(0)==fresh,"unseen tracks before previous daily favorites, deduplicated");
        previous.add((Long)field(fresh,"id"));
        next=(List<?>)rank.invoke(null,new ArrayList<>(Arrays.asList(song,fresh)),
                Collections.singletonMap("演示",100),previous);
        require(next.get(0)==fresh,"avoid repeating first track on identical response");
        result.putBoolean("recommendationBatch",true);
        Object playlists=field(activity,"playlists");
        List<Object> bookmarks=(List<Object>)field(playlists,"bookmarks");
        android.widget.TextView pull=(android.widget.TextView)field(catalog,"pull");
        android.widget.ListView listView=(android.widget.ListView)field(catalog,"list");
        android.view.View browser=(android.view.View)catalog;
        Method open=method(main,"openCollection",collectionType), openMy=method(main,"openPlaylists");
        try{
            int epoch=(int)method(cache.getClass(),"epoch",scopeType).invoke(cache,scope);
            require((boolean)method(cache.getClass(),"write",scopeType,int.class,List.class)
                    .invoke(cache,scope,epoch,Collections.singletonList(song)),"fixture prepared");
            ui(()->{bookmarks.add(list);open.invoke(activity,list);return null;});
            await(()->named(browser,"固定缓存哨兵")!=null,"cached fixture visible before revalidation");
            ui(()->{openMy.invoke(activity);return null;});
            require(ui(()->field(catalog,"pinRefresh")==null),"leaving cancels request");
            result.putBoolean("cachedImmediatelyAndCancelOnLeave",true);
            ui(()->{openMy.invoke(activity);method(main,"openDiscover").invoke(activity);return null;});
            await(()->browser.isShown() && listView.getHeight()>100,"Discover feed active");
            ui(()->{
                Future<?> current=(Future<?>)field(catalog,"feedRequest");
                if(current!=null)current.cancel(true);
                method(catalog.getClass(),"setChartLoading",boolean.class).invoke(catalog,true);
                method(catalog.getClass(),"failure",Exception.class).invoke(catalog,new IOException("offline"));
                require(!(boolean)field(catalog,"changingChart"),"failure releases pull gesture");
                // Drive the real parent touch dispatcher, not the internal refresh method.
                int expected=(int)field(catalog,"featuredRevision");
                long now=SystemClock.uptimeMillis();
                float x=browser.getWidth()*.53f;
                float y=((android.view.View)field(catalog,"header")).getBottom()+20;
                for(int action:new int[]{0,2,1}){
                    android.view.MotionEvent event=android.view.MotionEvent.obtain(now,now+(action==0?0:180),
                       action,action==0?x:x+browser.getWidth()*.06f,action==0?y:y+browser.getHeight()*.28f,0);
                    browser.dispatchTouchEvent(event);event.recycle();
                }
                require((int)field(catalog,"featuredRevision")==expected+1&&
                        (int)field(catalog,"pullRemaining")>=2,"both feeds requested from pull");
                require(pull.getVisibility()==android.view.View.VISIBLE&&listView.getTranslationY()>0,
                        "visible refresh label with gap below");
                require(field(catalog,"feedRequest")!=null&&field(catalog,"playlistRequest")!=null,"two refresh jobs");
                // Settle through the same callback the two branches use, so internet uptime
                // cannot make this UI assertion flaky.
                long token=(long)field(catalog,"pullGeneration");
                Method step=method(catalog.getClass(),"pullDone",long.class);
                for(int n=(int)field(catalog,"pullRemaining");n>0;n--)step.invoke(catalog,token);
                require(pull.getVisibility()!=android.view.View.VISIBLE,"settles when requested branches finish");
                return null;
            });
            result.putBoolean("actualDiscoverPullCoordinatesTwoJobsAndShowsIndicator",true);
        }finally{
            ui(()->{openMy.invoke(activity);bookmarks.remove(list);return null;});
            method(cache.getClass(),"remove",type,long.class).invoke(cache,guest,id);
        }
    }

    private void layoutGesture(android.view.View target,float x,float y,float travel){
        long now=SystemClock.uptimeMillis();
        for(int action:new int[]{0,2,1}){
            android.view.MotionEvent event=android.view.MotionEvent.obtain(now,now+(action==0?0:180),action,
                    x,action==0?y:y+travel,0);
            target.dispatchTouchEvent(event);event.recycle();
        }
    }
    private void layoutCapture(String name)throws Exception{
        Thread.sleep(520);
        android.graphics.Bitmap first=getUiAutomation().takeScreenshot();
        if(first!=null)first.recycle();
        Thread.sleep(90);
        android.graphics.Bitmap image=getUiAutomation().takeScreenshot();
        require(image!=null,"Android screenshot");
        File dir=context.getExternalFilesDir("accept38");
        try(OutputStream out=new FileOutputStream(new File(dir,name+".png"))){
            require(image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out),"screenshot saved");
        }finally{image.recycle();}
    }
    private void searchSkin38(Bundle result)throws Exception{
        Object picker=field(activity,"finder"),mode=field(activity,"appearance");
        Class<?> type=mode.getClass(),m=activity.getClass();
        android.view.View header=(android.view.View)field(activity,"header"),
               pill=(android.view.View)field(picker,"bar");
        Method change=method(m,"appearance",type),open=method(picker.getClass(),"show",
                android.view.View.class,android.view.View.class,boolean.class,boolean.class,String.class);
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        int oldMotion=prefs.getInt("animationMode",0);
        boolean oldFlow=prefs.getBoolean("flowingHeader",false), hadFlow=prefs.contains("flowingHeader"),
                hadMotion=prefs.contains("animationMode"), hadTheme=prefs.contains("appearance");
        try{
            for(Object skin:type.getEnumConstants()){
                if(skin.toString().equals("SYSTEM"))continue;
                ui(()->{
                    prefs.edit().putBoolean("flowingHeader",false).putInt("animationMode",2).commit();
                    change.invoke(activity,skin);method(m,"refreshAmbientLight").invoke(activity);
                    return null;
                });
                Thread.sleep(850);
                final android.graphics.Bitmap closed=getUiAutomation().takeScreenshot();
                require(closed!=null,"closed search pixels");
                ui(()->{open.invoke(picker,header,field(activity,"homePlatform"),false,true,"");return null;});
                await(()->pill.getWidth()>20&&pill.isShown(),"native search pill");
                Thread.sleep(650);
                android.graphics.Bitmap opened=getUiAutomation().takeScreenshot();
                require(opened!=null,"open search pixels");
                int[] p=new int[2];
                ui(()->{pill.getLocationOnScreen(p);return null;});
                int end=Math.min(opened.getHeight(),p[1]+pill.getHeight());
                int w=opened.getWidth(),x=Math.max(0,p[0]/3);
                long delta=0;int count=0;
                for(int y=p[1]+6;y<end-5;y+=2){
                    int b=closed.getPixel(x,y),a=opened.getPixel(x,y);
                    delta+=Math.abs(android.graphics.Color.red(a)-android.graphics.Color.red(b))+
                            Math.abs(android.graphics.Color.green(a)-android.graphics.Color.green(b))+
                            Math.abs(android.graphics.Color.blue(a)-android.graphics.Color.blue(b));
                    count+=3;
                }
                BitmapSave(closed,w,Math.min(closed.getHeight(),end+20),"closed-"+skin.toString().toLowerCase(Locale.ROOT));
                BitmapSave(opened,w,Math.min(opened.getHeight(),end+20),"search-"+skin.toString().toLowerCase(Locale.ROOT));
                closed.recycle();opened.recycle();
                require(count>0&&delta/(double)count<3,"native pixels outside pill match "+skin+" delta "+delta);
                ui(()->{method(picker.getClass(),"dismiss").invoke(picker);return null;});
                await(()->header.getAlpha()==1&&!(boolean)method(picker.getClass(),"open").invoke(picker),
                       "underlying toolbar restored, no movement");
                result.putDouble("edgeDelta"+skin,delta/(double)count);
            }
        }finally{
            ui(()->{
                method(picker.getClass(),"dismiss").invoke(picker);change.invoke(activity,mode);
                SharedPreferences.Editor edit=prefs.edit();
                if(hadFlow)edit.putBoolean("flowingHeader",oldFlow);else edit.remove("flowingHeader");
                if(hadMotion)edit.putInt("animationMode",oldMotion);else edit.remove("animationMode");
                if(!hadTheme)edit.remove("appearance");
                edit.commit();method(m,"refreshAmbientLight").invoke(activity);return null;
            });
        }
    }
    private void BitmapSave(android.graphics.Bitmap image,int w,int h,String name)throws Exception{
        android.graphics.Bitmap crop=android.graphics.Bitmap.createBitmap(image,0,0,w,h);
        try(OutputStream out=new FileOutputStream(new File(context.getExternalFilesDir("accept38"),name+".png"))){
            require(crop.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out),"toolbar crop");
        }finally{if(crop!=image)crop.recycle();}
    }

    private void turn38(boolean landscape)throws Exception{
        android.app.Activity old=activity;
        Instrumentation.ActivityMonitor next=addMonitor(old.getClass().getName(),null,false);
        int orient=landscape?android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE:
                            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
        ui(()->{old.setRequestedOrientation(orient);return null;});
        android.app.Activity active=waitForMonitorWithTimeout(next,12000);
        removeMonitor(next);
        if(active!=null)activity=active;
        await(()->(activity.getResources().getConfiguration().orientation==
                android.content.res.Configuration.ORIENTATION_LANDSCAPE)==landscape,"real orientation change");
    }
    private void layout38(Bundle result,boolean requestedLand)throws Exception {
        bindAndLaunch();
        if((activity.getResources().getConfiguration().orientation==
                android.content.res.Configuration.ORIENTATION_LANDSCAPE)!=requestedLand)turn38(requestedLand);
        Class<?> m=activity.getClass();
        String pkg=context.getPackageName();
        android.content.res.Configuration c=context.getResources().getConfiguration();
        boolean landscape=c.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        boolean split=landscape&&c.screenWidthDp>=500;
        boolean wide=landscape&&c.screenWidthDp>=620;
        String tag=(landscape?"landscape":"portrait")+"-"+c.screenWidthDp;
        result.putString("profile",tag);
        Class<?> platformType=loader.loadClass(pkg+".MusicPlatform"),
                trackType=loader.loadClass(pkg+".Track"), collectionType=loader.loadClass(pkg+".CloudMusic$Playlist"),
                ownType=loader.loadClass(pkg+".Playlist");
        Object provider=platformType.getEnumConstants()[0];
        Constructor<?> track=trackType.getDeclaredConstructor(platformType,long.class,String.class,String.class,String.class,
              long.class,String.class,String.class,String.class,int.class);track.setAccessible(true);
        Constructor<?> cloud=collectionType.getDeclaredConstructor(platformType,long.class,String.class,String.class);cloud.setAccessible(true);
        Constructor<?> own=ownType.getDeclaredConstructor(long.class,String.class,List.class);own.setAccessible(true);
        List<Object> songs=new ArrayList<>(),featured=new ArrayList<>(),mine=new ArrayList<>();
        for(int i=0;i<8;i++){
            String title=i==0?"海边 Live Mix 特别公演版本 限定曲目 演奏现场 Encore 一首非常非常长的歌曲名":i==1?"无人署名曲":"示例歌曲 "+(1+i);
            songs.add(track.newInstance(provider,33099390L+i,title,i==0?"海盐 Studio Orchestra":i==1?"":"演示歌手","合成专辑",120000L,"","","",0));
            featured.add(cloud.newInstance(provider,33099500L+i,"推荐歌单 "+(1+i),""));
            mine.add(own.newInstance(33099600L+i,"我的示例歌单 "+(1+i),Collections.emptyList()));
        }
        Object home=field(activity,"home"),catalog=field(activity,"discover"),playlists=field(activity,"playlists");
        android.widget.LinearLayout today=(android.widget.LinearLayout)field(home,"songRows");
        android.widget.LinearLayout homeCovers=(android.widget.LinearLayout)field(home,"cards");
        android.view.View discoverDeck=(android.view.View)field(catalog,"featured"),
                discoverTabs=(android.view.View)field(catalog,"tabs");
        android.widget.ListView discoverList=(android.widget.ListView)field(catalog,"list");
        android.view.View profile=(android.view.View)field(playlists,"profileEntry"),
                like=(android.view.View)field(playlists,"likedShortcut");
        android.content.SharedPreferences prefs=context.getSharedPreferences("sound",0);
        boolean had=prefs.contains("likedInLists"),old=prefs.getBoolean("likedInLists",false);
        try {
            ui(()->{
                method(m,"restoreDailyHome").invoke(activity);
                setField(home,"internet",true);setField(home,"online",songs);setField(home,"albums",featured);
                method(home.getClass(),"bindSongs").invoke(home);method(home.getClass(),"bindLists").invoke(home);
                return null;
            });
            await(()->today.getChildCount()>0&&homeCovers.getChildCount()>0&&homeCovers.getChildAt(0).getWidth()>0,"fixture daily layout");
            ui(()->{
                require(today.getChildCount()==(wide?5:3),"adaptive song slots");
                int cover=(int)field(homeCovers.getChildAt(0),"width");
                require(!landscape||cover>=104&&cover<=132,"landscape covers near portrait size");
                for(int i=0;i<today.getChildCount();i++){
                    Object row=field(today.getChildAt(i),"face");
                    Object playing=((android.view.View)row).getTag();
                    String title=(String)field(playing,"title"),artist=(String)field(playing,"artist");
                    android.widget.TextView name=(android.widget.TextView)field(row,"name"),body=(android.widget.TextView)field(row,"by");
                    require((title+(landscape&&!artist.isEmpty()?" - "+artist:"")).contentEquals(name.getText())&&name.getMaxLines()==1,
                            "horizontal Home title and artist share original text layout");
                    require(!landscape||artist.isEmpty()||!body.getText().toString().contains(artist),"no repeated Home artist subtitle");
                }
                return null;
            });
            layoutCapture(tag+"-home");
            if(!landscape)searchSkin38(result);

            ui(()->{
                method(m,"openDiscover").invoke(activity);
                Future<?> feed=(Future<?>)field(catalog,"feedRequest"),cats=(Future<?>)field(catalog,"playlistRequest");
                if(feed!=null)feed.cancel(true);if(cats!=null)cats.cancel(true);
                method(catalog.getClass(),"showFeatured",List.class).invoke(catalog,featured);
                method(catalog.getClass(),"displayResults",List.class,int.class,boolean.class).invoke(catalog,songs,0,false);
                discoverList.setSelection(0);
                return null;
            });
            await(()->discoverDeck.isShown()&&discoverList.getHeight()>80&&discoverTabs.isShown(),"actual Discover displayed");
            ui(()->{
                require(((boolean)field(catalog,"sideBySide"))==split,"discover landscape-only columns");
                if(split){
                    int[] p1=new int[2],p2=new int[2];
                    discoverDeck.getLocationOnScreen(p1);discoverList.getLocationOnScreen(p2);
                    require(p1[0]+discoverDeck.getWidth()<=p2[0]+2&&Math.abs(p1[1]-p2[1])<5,
                            "left playlist independent of right list");
                    require(discoverList.getWidth()>discoverDeck.getWidth(),"track column not clipped");
                }
                for(Object song:songs.subList(0,2)){
                    String title=(String)field(song,"title"),artist=(String)field(song,"artist");
                    String line=title+(landscape&&!artist.isEmpty()?" - "+artist:"");
                    android.widget.TextView label=(android.widget.TextView)named((android.view.View)catalog,line);
                    require(label!=null&&label.getMaxLines()==1,"CJK/Latin and absent artist use actual Discover row");
                    if(!artist.isEmpty()&&landscape)require(label.getLayout()!=null&&label.getLayout().getEllipsisCount(0)>0,
                            "long combined title ellipsizes on original baseline");
                }
                return null;
            });
            layoutCapture(tag+"-discover");
            if(split)ui(()->{
                android.view.View root=(android.view.View)catalog,header=(android.view.View)field(catalog,"header");
                float y=header.getBottom()+25, distance=root.getHeight()*.42f;
                Future<?> current=(Future<?>)field(catalog,"feedRequest");
                if(current!=null)current.cancel(true);
                int featuredRevision=(int)field(catalog,"featuredRevision");
                setField(catalog,"changingChart",false);
                require(!discoverList.canScrollVertically(-1),"top of right feed");
                layoutGesture(root,discoverDeck.getWidth()/2f,y,distance);
                require((int)field(catalog,"featuredRevision")==featuredRevision,"left scroll doesn't trigger refresh");
                layoutGesture(root,discoverDeck.getRight()+discoverList.getWidth()/2f,y,distance);
                require((int)field(catalog,"featuredRevision")==featuredRevision+1&&
                        (int)field(catalog,"pullRemaining")>=2,"right pull refreshes both lists");
                method(catalog.getClass(),"cancelPull").invoke(catalog);
                ((android.view.ViewGroup)discoverTabs).getChildAt(2).performClick();
                Bundle saved=new Bundle();
                method(catalog.getClass(),"save",Bundle.class).invoke(catalog,saved);
                require(saved.getInt("feed")==2,"requested right tab persisted");
                result.putBoolean("landscapePullAndTabState",true);
                return null;
            });

            ui(()->{
                prefs.edit().putBoolean("likedInLists",false).commit();
                method(m,"openPlaylists").invoke(activity);
                List<Object> shown=(List<Object>)field(playlists,"ordered");
                shown.clear();shown.addAll(mine);
                android.widget.BaseAdapter rows=(android.widget.BaseAdapter)field(playlists,"adapter");rows.notifyDataSetChanged();
                require(rows.getCount()==(split?4:8),"rows page-wide but two cells per landscape row");
                android.view.View first=rows.getView(0,null,(android.view.ViewGroup)playlists);
                require(named(first,"我的示例歌单 1")!=null&&(named(first,"我的示例歌单 2")!=null)==split,"left-to-right row fill");
                require((profile.getParent() instanceof android.widget.LinearLayout&&((android.widget.LinearLayout)profile.getParent()).getOrientation()==android.widget.LinearLayout.HORIZONTAL)==wide,"responsive profile and shortcuts row");
                return null;
            });
            await(()->named((android.view.View)playlists,"我的示例歌单 1")!=null,"fixture My layout");
            layoutCapture(tag+"-my");
            ui(()->{
                method(m,"downloadHistory").invoke(activity);
                return null;
            });
            await(()-> named((android.view.View)field(activity,"header"),"下载记录")!=null&&
                      ((android.view.View)field(activity,"downloadPage")).isShown(),"full-page route");
            layoutCapture(tag+"-downloads");
            if(requestedLand){
                boolean statusOriginal=prefs.getBoolean("landscapeStatusBar",true),
                        statusSaved=prefs.contains("landscapeStatusBar");
                Method refresh=method(activity.getClass(),"refreshStatusBar");
                if(android.os.Build.VERSION.SDK_INT>=30){
                    ui(()->{prefs.edit().putBoolean("landscapeStatusBar",false).commit();refresh.invoke(activity);return null;});
                    await(()->!activity.getWindow().getDecorView().getRootWindowInsets().isVisible(android.view.WindowInsets.Type.statusBars()),
                        "system status bar hidden in landscape");
                    ui(()->{prefs.edit().putBoolean("landscapeStatusBar",true).commit();refresh.invoke(activity);return null;});
                    await(()->activity.getWindow().getDecorView().getRootWindowInsets().isVisible(android.view.WindowInsets.Type.statusBars()),
                        "system status bar shown in landscape");
                    ui(()->{prefs.edit().putBoolean("landscapeStatusBar",false).commit();refresh.invoke(activity);return null;});
                }
                turn38(false);
                if(split)require(ui(()->(int)field(field(activity,"discover"),"feed")==2),"actual rotation preserved selected right tab");
                if(android.os.Build.VERSION.SDK_INT>=30){
                    await(()->activity.getWindow().getDecorView().getRootWindowInsets().isVisible(android.view.WindowInsets.Type.statusBars()),
                        "portrait unaffected by off toggle");
                    ui(()->{SharedPreferences.Editor edit=prefs.edit();
                        if(statusSaved)edit.putBoolean("landscapeStatusBar",statusOriginal);else edit.remove("landscapeStatusBar");
                        edit.commit();method(activity.getClass(),"refreshStatusBar").invoke(activity);return null;});
                    result.putBoolean("realLandscapeStatusBarAndPortraitInvariant",true);
                }
                await(()->(int)field(activity,"page")==4&&((android.view.View)field(activity,"downloadPage")).isShown(),
                        "independent download route restored after actual rotation");
                result.putBoolean("downloadPageSurvivesRotation",true);
            }
            activity.runOnUiThread(()->activity.onBackPressed());
            await(()->(int)field(activity,"page")==3,"back to My");
            result.putBoolean("homeCoverRailAndMixSlots",true);
            result.putBoolean("discoverColumnsAndMyRowMajorGrid",true);
        } finally {
            ui(()->{
                SharedPreferences.Editor edit=prefs.edit();
                if(had)edit.putBoolean("likedInLists",old);else edit.remove("likedInLists");
                edit.commit();
                return null;
            });
        }
    }

    private void recent41(Bundle result)throws Exception{
        bindAndLaunch();
        Object covers=field(activity,"songCovers");
        android.widget.ListView list=(android.widget.ListView)field(activity,"songs");
        ui(()->{method(activity.getClass(),"showHistory").invoke(activity);return null;});
        await(()->list.isShown()&&list.getChildCount()>0,"recent history visible");
        Set<Long> online=new HashSet<>(),displayed=new HashSet<>(),blank=new HashSet<>();
        int total=ui(list::getCount);
        for(int i=0;i<total;i+=4){
            int first=i;
            ui(()->{list.setSelectionFromTop(first,0);return null;});
            Thread.sleep(320);
            await(()->((Map<?,?>)field(covers,"pending")).isEmpty(),"all visible history covers resolved");
            ui(()->{
                for(int n=0;n<list.getChildCount();n++){
                    Object cell=list.getChildAt(n);
                    if(!cell.getClass().getName().endsWith(".SwipeRow"))continue;
                    android.view.View row=(android.view.View)field(cell,"face");
                    Object t=row.getTag();
                    if(t==null||(long)field(t,"cloudId")==0L)continue;
                    long id=(long)field(t,"id");online.add(id);
                    android.widget.ImageView v=(android.widget.ImageView)field(row,"artView");
                    require(Objects.equals(v.getTag(),id),"wrong history binding");
                    if(v.getDrawable() instanceof android.graphics.drawable.BitmapDrawable){
                        displayed.add(id);
                        android.graphics.Bitmap b=((android.graphics.drawable.BitmapDrawable)v.getDrawable()).getBitmap();
                        int low=255,high=0;
                        for(int x=0;x<12;x++)for(int y=0;y<12;y++){
                            int color=android.graphics.Color.green(b.getPixel(b.getWidth()*x/12,b.getHeight()*y/12));
                            low=Math.min(low,color);high=Math.max(high,color);
                        }
                        if(high-low<8)blank.add(id);
                    }else{
                        String prefix=field(t,"platform").toString();
                        String url=(String)field(t,"artworkUrl");
                        result.putString("missing-"+prefix,url.isEmpty()?"empty":android.net.Uri.parse(url).getHost());
                    }
                }
                return null;
            });
        }
        result.putInt("onlineRows",online.size());result.putInt("displayed",displayed.size());
        result.putInt("nearSolidFrames",blank.size());
        require(online.size()==displayed.size()&&!online.isEmpty(),"online history loaded");
    }
    private int checkCovers(android.widget.ListView list,boolean recent,boolean requireAll)throws Exception{
        int seen=0;
        for(int pos=0;pos<list.getChildCount();pos++){
            android.view.View row=list.getChildAt(pos);
            if(recent&&row.getClass().getName().endsWith(".SwipeRow"))row=(android.view.View)field(row,"face");
            if(row.getTag()==null||!row.getClass().getName().endsWith("$SongRow"))continue;
            int slot=(int)((long)field(row.getTag(),"cloudId")-9113000L);
            if(slot<0||slot>=180)continue;
            android.widget.ImageView view=(android.widget.ImageView)field(row,recent?"artView":"art");
            require(Objects.equals(view.getTag(),field(row.getTag(),"id")),"cover subscribes to current row");
            if(!(view.getDrawable() instanceof android.graphics.drawable.BitmapDrawable)){
                if(requireAll)return 0;
                continue;
            }
            android.graphics.Bitmap b=((android.graphics.drawable.BitmapDrawable)view.getDrawable()).getBitmap();
            int actual=android.graphics.Color.red(b.getPixel(0,0));
            require(Math.abs(actual-(slot*71%251))<=3,"recycled row has wrong cover: "+slot+" got "+actual);
            seen++;
        }
        return seen;
    }
    private void stressCovers(android.widget.ListView list,boolean recent,Bundle result)throws Exception{
        String label=recent?"recent":"pinned";
        await(()->checkCovers(list,recent,true)>=3,label+" initial disk covers");
        int verified=0;
        for(int i=0;i<72;i++){
            int position=1+(i%2==0?i:160-i);
            ui(()->{list.setSelectionFromTop(position,0);return null;});
            Thread.sleep(18);
            verified+=ui(()->checkCovers(list,recent,false));
        }
        for(int direction:new int[]{1,-1,1,-1}){
            ui(()->{list.fling(direction*15500);return null;});
            for(int i=0;i<12;i++){Thread.sleep(22);verified+=ui(()->checkCovers(list,recent,false));}
        }
        ui(()->{list.setSelectionFromTop(1,0);return null;});
        await(()->checkCovers(list,recent,true)>=3,label+" visible covers settle");
        require(verified>0,label+" bitmap checks during scroll");
        result.putInt(label+"CorrectVisibleBitmaps",verified);
    }
    private void pinned39(Bundle result)throws Exception{
        bindAndLaunch();
        String pkg=context.getPackageName();
        Class<?> main=activity.getClass(), type=loader.loadClass(pkg+".MusicPlatform"),
               collection=loader.loadClass(pkg+".CloudMusic$Playlist"), trackType=loader.loadClass(pkg+".Track"),
               scopeType=loader.loadClass(pkg+".PinnedCache$Scope"),
               storeType=loader.loadClass(pkg+".DiscoverView$PinnedSource");
        Object catalog=field(activity,"discover"), mine=field(activity,"playlists"), cache=field(catalog,"pinnedCache");
        Object owner=Arrays.stream(type.getEnumConstants()).filter(it->it.toString().equals("QISHUI")).findFirst().get();
        long id=818011190020299999L;
        Constructor<?> listType=collection.getDeclaredConstructor(type,long.class,String.class,String.class);listType.setAccessible(true);
        Constructor<?> track=trackType.getDeclaredConstructor(type,long.class,String.class,String.class,String.class,long.class,
                String.class,String.class,String.class,int.class);track.setAccessible(true);
        Constructor<?> scopeCtor=scopeType.getDeclaredConstructor(type,long.class);scopeCtor.setAccessible(true);
        Object row=listType.newInstance(owner,id,"封面验收歌单","");
        Object scope=scopeCtor.newInstance(owner,id);
        List<Object> tracks=new ArrayList<>();
        String base="https://relaxer-fixture.douyinpic.com/approved-covers/";
        Class<?> store=loader.loadClass(pkg+".CoverStore");
        File dir=(File)method(store,"directory",android.content.Context.class).invoke(null,context);
        dir.mkdirs();
        List<File> fixtures=new ArrayList<>();
        Map<Long,Object> prior=(Map<Long,Object>)field(service,"savedCloud"),history=new HashMap<>(prior);
        long played=System.currentTimeMillis()+60000L;
        for(int i=0;i<180;i++){
            String url=base+i+".jpg";
            String hash=(String)method(store,"thumbnailKey",String.class).invoke(null,url);
            File dst=new File(dir,hash+".jpg");
            android.graphics.Bitmap tile=android.graphics.Bitmap.createBitmap(64,64,android.graphics.Bitmap.Config.ARGB_8888);
            int color=i*71%251;tile.eraseColor(android.graphics.Color.rgb(color,color,color));
            try(FileOutputStream stream=new FileOutputStream(dst)){
                require(tile.compress(android.graphics.Bitmap.CompressFormat.JPEG,95,stream),"fixture thumbnail");
            }finally{tile.recycle();}
            fixtures.add(dst);
            Object t=track.newInstance(owner,9113000L+i,"封面哨兵 "+i,"离线夹具","",1500L,i%2==0?url:"","","",0);
            if(i%2!=0)setField(t,"cachedThumbnail",hash);
            setField(t,"lastPlayed",played-i);
            history.put((Long)field(t,"id"),t);tracks.add(t);
        }
        List<Object> bookmarks=(List<Object>)field(mine,"bookmarks");
        Object originalStore=field(catalog,"pinSource");
        ExecutorService realImages=(ExecutorService)field(catalog,"images");
        ExecutorService localImages=Executors.newSingleThreadExecutor();
        CountDownLatch hold=new CountDownLatch(1),release=new CountDownLatch(1);
        localImages.submit(()->{try{hold.await();}catch(InterruptedException ignored){}});
        java.util.concurrent.atomic.AtomicInteger calls=new java.util.concurrent.atomic.AtomicInteger();
        List<Object> changed=new ArrayList<>(tracks);
        changed.remove(0);
        Object feed=Proxy.newProxyInstance(loader,new Class<?>[]{storeType},(proxy,m,args)->{
            int nr=calls.incrementAndGet();
            if(nr==1||nr==2)release.await();
            if(nr==3)throw new IOException("fixture offline");
            return changed;
        });
        Method open=method(main,"openCollection",collection),my=method(main,"openPlaylists");
        try{
            int epoch=(int)method(cache.getClass(),"epoch",scopeType).invoke(cache,scope);
            require((boolean)method(cache.getClass(),"write",scopeType,int.class,List.class)
                    .invoke(cache,scope,epoch,tracks),"pinned catalog fixture saved");
            long start=SystemClock.elapsedRealtime();
            ui(()->{
                setField(catalog,"pinSource",feed);setField(catalog,"images",localImages);
                bookmarks.add(row);open.invoke(activity,row);return null;
            });
            await(()->named((android.view.View)catalog,"封面哨兵 0")!=null&&calls.get()==1,
                    "cached rows and immediate refresh while covers blocked");
            long elapsed=SystemClock.elapsedRealtime()-start;
            require(elapsed<5000,"no timer before revalidation");
            ui(()->{my.invoke(activity);return null;});
            require(ui(()->field(catalog,"pinRefresh")==null),"leave cancels refresh");
            ui(()->{open.invoke(activity,row);return null;});
            await(()->calls.get()==2,"second entry refresh is not throttled");
            release.countDown();
            await(()->field(catalog,"songs")==changed&&named((android.view.View)catalog,"封面哨兵 1")!=null,"cloud changes applied");
            await(()->((List<?>)method(cache.getClass(),"read",scopeType).invoke(cache,scope)).size()==179,"updated rows cached");
            ui(()->{my.invoke(activity);open.invoke(activity,row);return null;});
            await(()->calls.get()==3&&field(catalog,"pinRefresh")==null,"offline failure finished");
            require(ui(()->((List<?>)field(catalog,"songs")).size()==179),"offline preserves refreshed rows");
            result.putLong("firstRefreshMs",elapsed);
            result.putInt("checksAcrossThreeVisits",calls.get());
            result.putBoolean("cachedWhileCoversBlockedCloudChangesAndFailureFallback",true);
            stressCovers((android.widget.ListView)field(catalog,"list"),false,result);
            ui(()->{
                my.invoke(activity);setField(service,"savedCloud",history);
                Object covers=field(activity,"songCovers");method(covers.getClass(),"clear").invoke(covers);
                method(main,"showHistory").invoke(activity);return null;
            });
            stressCovers((android.widget.ListView)field(activity,"songs"),true,result);
            android.widget.ImageView[] pair=new android.widget.ImageView[2];
            ui(()->{
                Object covers=field(activity,"songCovers");method(covers.getClass(),"clear").invoke(covers);
                Method bind=method(main,"thumbnail",android.widget.ImageView.class,trackType);
                for(int i=0;i<2;i++){pair[i]=new android.widget.ImageView(activity);bind.invoke(activity,pair[i],tracks.get(35));}
                bind.invoke(activity,pair[0],tracks.get(39));
                return null;
            });
            await(()->pair[0].getDrawable() instanceof android.graphics.drawable.BitmapDrawable&&
                    pair[1].getDrawable() instanceof android.graphics.drawable.BitmapDrawable,"second target retained on rebind");
            result.putBoolean("coalescedSubscribersSurviveRecycling",true);
        }finally{
            release.countDown();localImages.shutdownNow();hold.countDown();
            ui(()->{setField(service,"savedCloud",prior);my.invoke(activity);bookmarks.remove(row);
                setField(catalog,"pinSource",originalStore);setField(catalog,"images",realImages);return null;});
            method(cache.getClass(),"remove",type,long.class).invoke(cache,owner,id);
            for(File tile:fixtures)tile.delete();
        }
    }

    private void searchFrame39(android.view.View root,String title,int h)throws Exception{
        android.graphics.Bitmap crop=ui(()->{
            android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(root.getWidth(),h,android.graphics.Bitmap.Config.ARGB_8888);
            root.draw(new android.graphics.Canvas(b));return b;
        });
        try(OutputStream out=new FileOutputStream(new File(context.getExternalFilesDir("accept39"),title+".png"))){
            require(crop.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out),"search frame crop");
        }finally{crop.recycle();}
    }
    private void testSearchPath39(String label,boolean local,Bundle result)throws Exception{
        Class<?> m=activity.getClass();
        Object finder=field(activity,"finder");
        android.view.View root=(android.view.View)field(activity,"root"),
                browser=(android.view.View)field(activity,"browser"), bar=(android.view.View)field(finder,"bar");
        android.view.View anchor=(android.view.View)field(activity,local?"searchBar":"header");
        android.view.View icon=(android.view.View)field(finder,local?"library":"logo");
        android.view.View original=local?null:(android.view.View)field(activity,"homePlatform");
        Method open=method(finder.getClass(),"show",android.view.View.class,android.view.View.class,
                boolean.class,boolean.class,String.class);
        Method frame=method(finder.getClass(),"frame",float.class);
        ui(()->{
            if(local)method(m,"runSearch",String.class,boolean.class).invoke(activity,"",true);
            else method(m,"restoreDailyHome").invoke(activity);
            return null;
        });
        await(()->anchor.getWidth()>40&&anchor.isShown(),"source toolbar layout");
        float oldAlpha=ui(anchor::getAlpha);
        android.view.View button=(android.view.View)field(finder,"go");
        android.view.View source=local?((android.view.ViewGroup)anchor).getChildAt(((android.view.ViewGroup)anchor).getChildCount()-1):
            (android.view.View)field(activity,"headerSearch");
        int[] coordinates=new int[2];
        ui(()->{source.getLocationInWindow(coordinates);return null;});
        ui(()->{
            open.invoke(finder,anchor,original,local,!local,"");
            require(anchor.getAlpha()==(local?0:oldAlpha) && (local || source.getAlpha()==0 && original.getAlpha()==0),
                    "keep title and replace only duplicate controls");
            require(browser.getImportantForAccessibility()==android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                    "underlay not accessible");
            return null;
        });
        await(()->(float)field(finder,"fraction")==1f&&bar.getAlpha()==1f,"settled real search frame");
        float[][] measured=new float[7][3];
        float[] progress={0f,.25f,.7f,1f,.7f,.25f,0f};
        int h=Math.min(root.getHeight(),root.getPaddingTop()+Math.round(root.getResources().getDisplayMetrics().density*85));
        for(int i=0;i<progress.length;i++){
            int slot=i;float f=progress[i];
            ui(()->{
                frame.invoke(finder,f);
                if(!local)require(anchor.getAlpha()==1 && ((android.view.View)field(activity,"heading")).isShown(),
                        "toolbar stays visible under expanding search");
                if(f==1 && (boolean)method(m,"tablet").invoke(activity)){
                    android.view.View library=(android.view.View)field(activity,"library");
                    int inset=Math.round(8*activity.getResources().getDisplayMetrics().density);
                    require(Math.abs(bar.getWidth()-(library.getWidth()-library.getPaddingLeft()-library.getPaddingRight()-2*inset))<=3,
                            "full tablet column "+label+" pill="+bar.getWidth()+" library="+library.getWidth());
                }
                measured[slot][0]=icon.getTranslationX();measured[slot][1]=icon.getTranslationY();
                measured[slot][2]=bar.getWidth()-(int)field(finder,"pillLeft");
                android.view.View suggestions=(android.view.View)field(finder,"scroll");
                android.graphics.Outline outline=new android.graphics.Outline();
                suggestions.getOutlineProvider().getOutline(suggestions,outline);
                android.graphics.Rect bounds=new android.graphics.Rect();
                if(suggestions.getHeight()>0 && f>.5f)
                    require(outline.getRect(bounds) && bounds.left+suggestions.getLeft()==bar.getLeft()+(int)field(finder,"pillLeft"),
                            "suggestion leading edge aligned "+f);
                int[] at=new int[2];button.getLocationInWindow(at);
                require(Math.abs(at[0]+button.getWidth()/2-coordinates[0]-source.getWidth()/2)<=2
                        &&Math.abs(at[1]+button.getHeight()/2-coordinates[1]-source.getHeight()/2)<=2,
                        "lens remains at original trigger throughout "+label+" f="+f+" "+Arrays.toString(at)+Arrays.toString(coordinates));
                require(bar.getTranslationX()==0f&&button.getAlpha()==1f&&bar.getAlpha()==1f,"lens always visible");
                require(((android.view.View)field(finder,"card")).getBackground()==null,"no header-sized rectangle");
                android.graphics.drawable.Drawable pill=(android.graphics.drawable.Drawable)field(finder,"pill");
                if(f==0f)require(pill.getAlpha()==0,"transparent launch");
                if(f==1f)require(pill.getAlpha()==255&&measured[slot][2]==bar.getWidth(),"full opaque capsule at destination");
                return null;
            });
            if(i==0||i==1||i==3||i==5)searchFrame39(root,label+"-f"+i,h);
        }
        require(measured[1][0]>measured[2][0]&&measured[2][0]>measured[3][0]&&measured[3][0]==0f,
                "moves right to left toward endpoint");
        require(measured[1][2]>0f&&measured[2][2]>measured[1][2]&&Arrays.equals(measured[1],measured[5])&&
                Arrays.equals(measured[2],measured[4]),"cover grows and reverse travel is identical");
        ui(()->{frame.invoke(finder,1f);method(finder.getClass(),"dismiss").invoke(finder);return null;});
        await(()->!(boolean)method(finder.getClass(),"open").invoke(finder)&&anchor.getAlpha()==oldAlpha,
                "normal animated close restored original toolbar");
        result.putBoolean("search39-"+label,true);
    }
    private void titleUnderSearch(Bundle result)throws Exception{
        Class<?> m=activity.getClass();
        Object finder=field(activity,"finder");
        for(String page:new String[]{"openDiscover","openPlaylists","restoreDailyHome"}){
            ui(()->{method(m,page).invoke(activity);return null;});
            Thread.sleep(410);
            boolean discover=page.equals("openDiscover");
            Object owner=discover?field(activity,"discover"):activity;
            android.view.View title=(android.view.View)field(owner,discover?"caption":"heading");
            android.view.ViewGroup header=(android.view.ViewGroup)field(owner,"header");
            int[] original=new int[2];
            ui(()->{
                title.getLocationInWindow(original);
                if(discover)method(owner.getClass(),"beginSearch").invoke(owner);
                else ((android.view.View)field(activity,"headerSearch")).performClick();
                return null;
            });
            for(int i=0;i<2;i++){
                for(int n=0;n<10;n++){
                    ui(()->{
                        int[] point=new int[2];title.getLocationInWindow(point);
                        require(title.isShown() && title.getAlpha()==1 && header.getAlpha()==1 &&
                                Arrays.equals(point,original),"stationary title on "+page);
                        return null;
                    });
                    Thread.sleep(25);
                }
                if(i==0){
                    await(()->(float)field(finder,"fraction")==1f,"search expanded");
                    ui(()->{method(finder.getClass(),"dismiss").invoke(finder);return null;});
                }
            }
            await(()->!((android.view.View)finder).isShown(),"search closed");
        }
        result.putBoolean("allTitlesStayInPlace",true);
    }
    private void search39(Bundle result)throws Exception{
        bindAndLaunch();
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        Map<String,?> saved=prefs.getAll();
        Class<?> mode=loader.loadClass(context.getPackageName()+".AppearanceMode");
        Object old=field(activity,"appearance");
        Method set=method(activity.getClass(),"appearance",mode);
        try{
            boolean initial=activity.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            if(initial)turn38(false);
            ui(()->{prefs.edit().putInt("animationMode",0).putBoolean("flowingHeader",false).commit();
                set.invoke(activity,mode.getEnumConstants()[1]);method(activity.getClass(),"refreshAmbientLight").invoke(activity);return null;});
            Thread.sleep(520);
            titleUnderSearch(result);
            testSearchPath39("portrait-light-home",false,result);
            ui(()->{set.invoke(activity,mode.getEnumConstants()[2]);return null;});
            Thread.sleep(520);
            testSearchPath39("portrait-dark-results",true,result);
            turn38(true);
            testSearchPath39("landscape-dark-home",false,result);
            ui(()->{set.invoke(activity,mode.getEnumConstants()[1]);return null;});
            Thread.sleep(520);
            testSearchPath39("landscape-light-results",true,result);
            Object finder=field(activity,"finder");
            android.view.View origin=(android.view.View)field(activity,"header"),
                bar=(android.view.View)field(finder,"bar");
            ui(()->{prefs.edit().putInt("animationMode",2).commit();method(activity.getClass(),"restoreDailyHome").invoke(activity);
                method(finder.getClass(),"show",android.view.View.class,android.view.View.class,boolean.class,boolean.class,String.class)
                  .invoke(finder,origin,field(activity,"homePlatform"),false,true,"");return null;});
            await(()->bar.getAlpha()==1f&&bar.getTranslationX()==0f&&(field(finder,"motion")==null||!((android.animation.ValueAnimator)field(finder,"motion")).isRunning()),
                    "reduced motion displays final pill without a slide");
            ui(()->{method(finder.getClass(),"dismiss").invoke(finder);return null;});
            result.putBoolean("reducedMotionFinalFrame",true);
        }finally{
            ui(()->{
                set.invoke(activity,old);
                SharedPreferences.Editor edit=prefs.edit();
                for(String key:new String[]{"appearance","flowingHeader","animationMode"}){
                    Object val=saved.get(key);
                    if(val instanceof String)edit.putString(key,(String)val);
                    else if(val instanceof Boolean)edit.putBoolean(key,(Boolean)val);
                    else if(val instanceof Integer)edit.putInt(key,(Integer)val);
                    else edit.remove(key);
                }
                edit.commit();method(activity.getClass(),"refreshAmbientLight").invoke(activity);return null;
            });
        }
    }

    private static Object enumValue(Class<?> type,String name){
        return Arrays.stream(type.getEnumConstants()).filter(v->v.toString().equals(name)).findFirst().get();
    }
    private int morphPixels39(android.graphics.drawable.Drawable glyph,String capture)throws Exception{
        android.graphics.Bitmap tile=ui(()->{
            android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(128,128,android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Rect prior=new android.graphics.Rect(glyph.getBounds());
            glyph.setBounds(8,8,120,120);
            glyph.draw(new android.graphics.Canvas(image));glyph.setBounds(prior);return image;
        });
        int ink=0;
        for(int y=0;y<128;y++)for(int x=0;x<128;x++)if(android.graphics.Color.alpha(tile.getPixel(x,y))>24)ink++;
        if(capture!=null)try(OutputStream out=new FileOutputStream(new File(context.getExternalFilesDir("accept39"),"download-"+capture+".png"))){
            require(tile.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out),"morph frame written");
        }
        tile.recycle();return ink;
    }
    private void morph39(Bundle result)throws Exception{
        bindAndLaunch();
        String pkg=context.getPackageName();
        Class<?> glyphType=loader.loadClass(pkg+".DownloadGlyph"), entryType=loader.loadClass(pkg+".DownloadLedger$Entry"),
                 progressType=loader.loadClass(pkg+".DownloadLedger$Entry$Progress"),
                 stateType=loader.loadClass(pkg+".DownloadLedger$State"), platformType=loader.loadClass(pkg+".MusicPlatform"),
                 trackType=loader.loadClass(pkg+".Track");
        Constructor<?> glyphCtor=glyphType.getDeclaredConstructor(activity.getClass());glyphCtor.setAccessible(true);
        Constructor<?> entryCtor=entryType.getDeclaredConstructor(trackType,stateType,String.class,Uri.class);entryCtor.setAccessible(true);
        Constructor<?> progress=progressType.getDeclaredConstructor(long.class,long.class,boolean.class);progress.setAccessible(true);
        Constructor<?> track=trackType.getDeclaredConstructor(platformType,long.class,String.class,String.class,String.class,long.class,
                String.class,String.class,String.class,int.class);track.setAccessible(true);
        Object item=track.newInstance(platformType.getEnumConstants()[0],11992301L,"下载动画夹具","离线","",1200L,"","","",0);
        long id=(long)field(item,"id");
        Object e=entryCtor.newInstance(item,enumValue(stateType,"QUEUED"),"",null);
        android.graphics.drawable.Drawable glyph=(android.graphics.drawable.Drawable)glyphCtor.newInstance(activity);
        Method bind=method(glyphType,"entry",long.class,entryType),sample=method(glyphType,"sample",long.class,boolean.class);
        android.widget.FrameLayout root=(android.widget.FrameLayout)field(activity,"root");
        android.widget.ImageView view=new android.widget.ImageView(activity);
        int oldMotion=context.getSharedPreferences("sound",0).getInt("animationMode",-1),minInk=Integer.MAX_VALUE;
        try{
            ui(()->{
                context.getSharedPreferences("sound",0).edit().putInt("animationMode",0).commit();
                root.addView(view,new android.widget.FrameLayout.LayoutParams(96,96,android.view.Gravity.CENTER));
                view.setImageDrawable(glyph);bind.invoke(glyph,id,null);return null;
            });
            await(()->view.isShown()&&activity.hasWindowFocus(),"visible drawable callback");
            minInk=Math.min(minInk,morphPixels39(glyph,"idle"));
            android.animation.ValueAnimator animator=android.animation.ValueAnimator.ofFloat(0,1);
            ui(()->{
                bind.invoke(glyph,id,e);
                float[] from=(float[])field(glyph,"from"),goal=(float[])field(glyph,"target");
                require(from[2]>.95f&&goal[2]==0f&&goal[1]<100f,"idle arrow contracts from current rendered pose");
                return null;
            });
            minInk=Math.min(minInk,morphPixels39(glyph,"tap"));
            Thread.sleep(48);minInk=Math.min(minInk,morphPixels39(glyph,"spinner-mid"));
            ui(()->{
                setField(e,"state",enumValue(stateType,"RUNNING"));
                setField(e,"progress",progress.newInstance(42L,100L,false));
                bind.invoke(glyph,id,e);
                float[] target=(float[])field(glyph,"target");
                require(Math.abs(target[6]-.42f)<.001f&&target[7]==-90f,"measured progress from bytes, clockwise top anchor");
                return null;
            });
            minInk=Math.min(minInk,morphPixels39(glyph,"meter-start"));
            Thread.sleep(100);minInk=Math.min(minInk,morphPixels39(glyph,"meter-mid"));
            ui(()->{
                setField(e,"progress",progress.newInstance(0L,-1L,true));
                bind.invoke(glyph,id,e);
                require(((float[])field(glyph,"target"))[3]==0f&&((float[])field(glyph,"target"))[6]==0f,
                        "validation is neutral without completed check or fake percent");
                return null;
            });
            minInk=Math.min(minInk,morphPixels39(glyph,"validation"));
            Thread.sleep(50);
            ui(()->{
                setField(e,"state",enumValue(stateType,"COMPLETE"));
                bind.invoke(glyph,id,e);
                require(((float[])field(glyph,"from"))[3]==0f&&((float[])field(glyph,"target"))[3]==1f,
                        "completed draws forward from current verified phase");
                return null;
            });
            minInk=Math.min(minInk,morphPixels39(glyph,"commit-start"));
            Thread.sleep(235);minInk=Math.min(minInk,morphPixels39(glyph,"commit-finish"));
            ui(()->{
                sample.invoke(glyph,SystemClock.uptimeMillis(),true);
                require(((float[])field(glyph,"visible"))[3]>=.99f,"full check after complete");
                setField(e,"state",enumValue(stateType,"FAILED"));bind.invoke(glyph,id,e);
                require(((float[])field(glyph,"target"))[4]==1f,"failure cross");
                return null;
            });
            minInk=Math.min(minInk,morphPixels39(glyph,"failure"));
            Thread.sleep(25);
            ui(()->{
                setField(e,"state",enumValue(stateType,"CANCELED"));bind.invoke(glyph,id,e);
                require(((float[])field(glyph,"target"))[5]==1f,"canceled dash");
                return null;
            });
            minInk=Math.min(minInk,morphPixels39(glyph,"cancel"));
            ui(()->{
                setField(e,"state",enumValue(stateType,"COMPLETE"));bind.invoke(glyph,id+1,e);
                require((long)field(glyph,"started")<=SystemClock.uptimeMillis()-220,"recycled row displays known result immediately");
                context.getSharedPreferences("sound",0).edit().putInt("animationMode",2).commit();
                setField(e,"state",enumValue(stateType,"QUEUED"));bind.invoke(glyph,id+1,e);
                require((long)field(glyph,"started")<=SystemClock.uptimeMillis()-220,"reduced motion immediately settles");
                return null;
            });
            require(minInk>160,"no sampled stage cleared the downloadable glyph");
            result.putInt("minimumNonTransparentPixels",minInk);
            result.putBoolean("downloadVisualTransitionsMeasuredVerifiedAndStableOnRecycle",true);
        }finally{
            ui(()->{
                root.removeView(view);SharedPreferences.Editor restore=context.getSharedPreferences("sound",0).edit();
                if(oldMotion<0)restore.remove("animationMode");else restore.putInt("animationMode",oldMotion);
                restore.commit();return null;
            });
        }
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
    private void snapshot51(String name)throws Exception{
        android.graphics.Bitmap image=getUiAutomation().takeScreenshot();
        try{BitmapSave(image,image.getWidth(),image.getHeight(),name);}
        finally{image.recycle();}
    }
    private void scrubMini(boolean wide)throws Exception{
        android.widget.SeekBar seek=(android.widget.SeekBar)field(activity,"miniSeek");
        await(()->seek.isShown() && seek.getWidth()>100 && seek.isEnabled() && seek.getMax()>=30000,
                "usable mini timeline");
        Thread.sleep(280);
        snapshot51(wide?"mini-land51":"mini-port51");
        ui(()->{
            int[] at=new int[2];seek.getLocationOnScreen(at);
            long now=SystemClock.uptimeMillis();
            for(int action:new int[]{0,2,1}){
                MotionEvent e=MotionEvent.obtain(now,now+(action==0?0:90),action,
                        at[0]+seek.getWidth()*(action==0?.12f:.5f),at[1]+seek.getHeight()/2f,0);
                try{activity.dispatchTouchEvent(e);}finally{e.recycle();}
            }
            return null;
        });
        await(()->Math.abs((int)method(service.getClass(),"position").invoke(service)-16000)<2000 &&
                !(boolean)field(activity,"expanded"),"mini scrub seeks to midpoint");
        ui(()->{method(service.getClass(),"seek",int.class).invoke(service,1000);return null;});
    }
    private void tapNamed(android.view.View root,String label)throws Exception{
        ui(()->{
            android.view.View button=named(root,label);
            require(button!=null && button.isShown(),"visible "+label);
            while(!button.isClickable() && button.getParent() instanceof android.view.View)
                button=(android.view.View)button.getParent();
            require(button.isEnabled() && button.performClick(),"click "+label);
            return null;
        });
    }
    private android.view.View sheetRoot()throws Exception{
        return ((android.app.Dialog)field(activity,"sheet")).getWindow().getDecorView();
    }
    private void openSelection56(android.view.View menu)throws Exception{
        ui(()->{require(menu.isShown() && menu.performClick(),"list overflow visible");return null;});
        tapNamed(sheetRoot(),"多选");
    }
    @SuppressWarnings("unchecked")
    private void selection55(Bundle result)throws Exception{
        bindAndLaunch();
        String pkg=context.getPackageName();
        Class<?> track=loader.loadClass(pkg+".Track"),cls=activity.getClass();
        long id=8_999_901_550L;
        Object first=fixture(track,id,"海风来信",12000),second=fixture(track,id+1,"山间小路",13000);
        Object cloud=savedFixture(track,8_899_551L),cloud2=savedFixture(track,8_899_552L);
        long onlineId=(long)field(cloud,"id");
        android.database.sqlite.SQLiteDatabase db=qaDb();
        Object library=field(service,"db");
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        Set<String> hidden=prefs.getStringSet("hiddenRecent",null);
        String title="QA55-"+SystemClock.elapsedRealtime();
        long playlist=-1;
        try{
            for(Object t:Arrays.asList(first,second))
                db.execSQL("INSERT INTO tracks(id,uri,title,artist,album,duration) VALUES(?, ?, ?, 'QA', '', 12000)",
                        new Object[]{field(t,"id"),field(t,"uri").toString(),field(t,"title")});
            db.execSQL("UPDATE tracks SET last_played=150001,plays=7 WHERE id=?",new Object[]{id});
            method(library.getClass(),"appendSongs",long.class,String.class,List.class)
                    .invoke(library,-1L,title,Arrays.asList(first,second,cloud));
            playlist=android.database.DatabaseUtils.longForQuery(db,"SELECT id FROM playlists WHERE name=?",new String[]{title});
            final long listId=playlist;
            Method find=method(service.getClass(),"playlist",long.class);
            method(service.getClass(),"refresh",Runnable.class).invoke(service,(Runnable)null);
            await(()->find.invoke(service,listId)!=null,"test playlist indexed");
            android.view.View bar=(android.view.View)field(activity,"selection");
            ui(()->{
                method(cls,"openList",long.class,boolean.class).invoke(activity,listId,false);
                Object summary=field(activity,"playlistSummary");
                if(summary!=null){
                    require(((android.view.View)field(summary,"art")).getScaleX()<1,"cover begins scaled");
                    result.putBoolean("coverEntry",true);
                }
                return null;
            });
            Thread.sleep(560);
            android.view.View select=(android.view.View)field(activity,"importButton");
            android.view.View top=(android.view.View)field(bar,"top");
            openSelection56(select);
            tapNamed(top,"全选");
            Thread.sleep(500);
            require(((Set<?>)field(bar,"checked")).size()==3,"all mixed songs selected");
            require(!((android.view.View)field(activity,"playAll")).isShown(),"normal actions hidden");
            int[] barPos=new int[2],allPos=new int[2];
            ui(()->{
                top.getLocationOnScreen(barPos);
                android.widget.TextView label=(android.widget.TextView)field(bar,"title");
                android.view.View count=(android.view.View)field(bar,"count");
                require(top.isShown() && label.getText().toString().contains(title) && label.getWidth()>0
                        && label.getRight()<=count.getLeft(),"title left of controls");
                named(top,"取消多选").getLocationOnScreen(allPos);
                if((boolean)method(cls,"sideRail").invoke(activity)){
                    android.view.View dock=(android.view.View)field(activity,"dock");
                    require(allPos[0]>=barPos[0]+dock.getWidth(),"batch controls clear rail");
                }
                return null;
            });
            require(allPos[1]<bar.getHeight()*2 && allPos[0]>barPos[0]+top.getWidth()/2,"selection on top right");
            result.putBoolean("overflowAndTitle",true);
            snapshot51("batch55");
            tapNamed(bar,"更多");
            tapNamed(sheetRoot(),"反选");
            require(((Set<?>)field(bar,"checked")).isEmpty(),"invert selection");
            tapNamed(top,"全选");
            tapNamed(bar,"加入歌单");
            require(named(sheetRoot(),"新建歌单")!=null,"add list chooser");
            ui(()->{method(cls,"dismissSheet").invoke(activity);return null;});
            Thread.sleep(350);
            openSelection56(select);tapNamed(top,"全选");tapNamed(bar,"移除");
            tapNamed(sheetRoot(),"取消");
            require(((Set<?>)field(bar,"checked")).size()==3,"cancel keeps selection");
            tapNamed(bar,"移除");tapNamed(sheetRoot(),"移除");
            await(()->((List<?>)field(find.invoke(service,listId),"ids")).isEmpty(),"remove mixed members");
            require(android.database.DatabaseUtils.longForQuery(db,"SELECT count(*) FROM tracks WHERE id IN (?,?)",
                    new String[]{""+id,""+(id+1)})==2,"playlist edit preserves local songs");
            ui(()->{
                Object local=method(service.getClass(),"local",long.class).invoke(service,id);
                method(service.getClass(),"hideRecent",List.class).invoke(service,Collections.singletonList(local));
                require(!((Collection<?>)method(service.getClass(),"history").invoke(service)).contains(local),"hide from recent");
                require(((Collection<?>)method(service.getClass(),"listeningHistory").invoke(service)).contains(local)
                        && (int)field(local,"playCount")==7,"history preserves stats");
                activity.onBackPressed();
                return null;
            });
            result.putBoolean("recentKeepsCounts",true);
            Thread.sleep(360);
            ui(()->{
                Object catalog=field(activity,"discover"),platform=field(cloud,"platform");
                Class<?> info=loader.loadClass(pkg+".CloudMusic$Playlist");
                Constructor<?> ctor=info.getDeclaredConstructor(platform.getClass(),long.class,String.class,String.class);
                ctor.setAccessible(true);
                Object entry=ctor.newInstance(platform,8899551L,"海边的夏天","");
                ((android.util.LruCache<String,List<?>>)field(catalog,"pages")).put("list:NETEASE:8899551",Arrays.asList(cloud,cloud2));
                method(cls,"openCollection",info).invoke(activity,entry);
                Object summary=field(catalog,"collectionInfo");
                if(summary!=null){
                    require(((android.view.View)field(summary,"art")).getScaleX()<1,"online cover begins scaled");
                    result.putBoolean("onlineCoverEntry",true);
                }
                return null;
            });
            Thread.sleep(550);
            Object catalog=field(activity,"discover");
            openSelection56((android.view.View)field(catalog,"copyList"));
            tapNamed(top,"全选");
            Thread.sleep(380);
            require(((Set<?>)field(bar,"checked")).size()==2 && named(bar,"下载").isEnabled() &&
                    named(bar,"移除")==null,"read-only cloud selection");
            snapshot51("cloud55");
            ui(()->{activity.onBackPressed();return null;});
            require(!bar.isShown(),"back cancels selection");
            checkDownloadCovers56(first,second,track,result);
            result.putBoolean("deduplicatedDownloadJobs",true);
            result.putBoolean("mixedPlaylistSelection",true);
        }finally{
            prefs.edit().putStringSet("hiddenRecent",hidden).commit();
            if(playlist>0)db.delete("playlists","id=?",new String[]{""+playlist});
            db.delete("tracks","id IN (?,?)",new String[]{""+id,""+(id+1)});
            db.delete("cloud_tracks","id=?",new String[]{""+onlineId});
        }
    }
    @SuppressWarnings("unchecked")
    private void checkDownloadCovers56(Object first,Object second,Class<?> track,Bundle result)throws Exception{
        Object original=field(service,"downloads");
        Constructor<?> create=original.getClass().getDeclaredConstructor(Context.class);
        create.setAccessible(true);
        SharedPreferences data=context.getSharedPreferences("qa_download_covers",0);
        data.edit().clear().commit();
        Context testContext=new ContextWrapper(context){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                return "download_history".equals(name)?data:super.getSharedPreferences(name,mode);
            }
        };
        Object ledger=create.newInstance(testContext);
        Class<?> store=loader.loadClass(context.getPackageName()+".CoverStore");
        File dir=(File)method(store,"directory",Context.class).invoke(null,context);
        dir.mkdirs();
        Constructor<?> song=track.getDeclaredConstructor(long.class,String.class,String.class,String.class,long.class,String.class);
        song.setAccessible(true);
        List<File> files=new ArrayList<>();
        List<Object> songs=new ArrayList<>();
        String url="https://p1.music.126.net/relaxer-qa56-";
        Map<Long,Object> prior=(Map<Long,Object>)field(service,"savedCloud"),history=new HashMap<>(prior);
        try{
            for(int i=0;i<3;i++){
                String art=url+i+".jpg"+(i==1?"?fixture=temporary":"");
                Object t=song.newInstance(8899561L+i,new String[]{"春江","落日余晖","山海之间"}[i],"QA","",12000L,art);
                songs.add(t);
                if(i==2)history.put((long)field(t,"id"),t);
                String hash=(String)method(store,"thumbnailKey",String.class).invoke(null,art);
                File file=new File(dir,hash+".jpg");files.add(file);
                android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(64,64,android.graphics.Bitmap.Config.ARGB_8888);
                b.eraseColor(new int[]{0xff356db5,0xffe17a49,0xff32a080}[i]);
                try(FileOutputStream stream=new FileOutputStream(file)){
                    require(b.compress(android.graphics.Bitmap.CompressFormat.JPEG,95,stream),"download thumbnail");
                }finally{b.recycle();}
            }
            List<?> added=(List<?>)method(ledger.getClass(),"queueBatch",List.class)
                    .invoke(ledger,Arrays.asList(first,songs.get(0),songs.get(0),second,songs.get(1),songs.get(2)));
            require(added.size()==3,"distinct online jobs");
            for(Object e:added)method(ledger.getClass(),"cancel",e.getClass()).invoke(ledger,e);
            String raw=data.getString("items","");
            org.json.JSONArray rows=new org.json.JSONArray(raw);
            require(rows.getJSONObject(0).getString("art").equals(url+"0.jpg")
                    && !raw.contains("fixture=temporary") && rows.getJSONObject(1).getString("thumb").length()==64,"public address only");
            rows.getJSONObject(2).remove("art");rows.getJSONObject(2).remove("thumb");
            data.edit().putString("items",rows.toString()).commit();
            Object restored=create.newInstance(testContext);
            ui(()->{
                setField(service,"savedCloud",history);setField(service,"downloads",restored);
                method(activity.getClass(),"downloadHistory").invoke(activity);return null;
            });
            android.widget.ListView list=(android.widget.ListView)field(field(activity,"downloadPage"),"list");
            await(()->{
                if(list.getChildCount()<3)return false;
                for(int i=0;i<3;i++){
                    android.widget.ImageView image=(android.widget.ImageView)field(list.getChildAt(i),"cover");
                    if(!(image.getDrawable() instanceof android.graphics.drawable.BitmapDrawable)
                            || !image.getTag().equals(field(songs.get(2-i),"id")))return false;
                }
                return true;
            },"download history has public, hashed and legacy covers after reconstruction");
            Thread.sleep(380);
            snapshot51("downloads56");
            result.putBoolean("downloadCoversRestored",true);
        }finally{
            ui(()->{setField(service,"savedCloud",prior);setField(service,"downloads",original);return null;});
            data.edit().clear().commit();
            for(File file:files)file.delete();
        }
    }
    private void retractSwipe(android.view.View button,long id)throws Exception{
        ui(()->{
            int[] at=new int[2];button.getLocationOnScreen(at);
            long t=SystemClock.uptimeMillis();
            android.view.View strip=(android.view.View)field(activity,"miniInfo");
            android.view.View controls=(android.view.View)field(activity,"miniStrip");
            float scale=activity.getResources().getDisplayMetrics().density;
            int[] steps={0,-6,-32,-83,-18,-18};
            for(int i=0;i<steps.length;i++){
                MotionEvent e=MotionEvent.obtain(t,t+i*22,i==0?0:i==5?1:2,
                        at[0]+button.getWidth()/2f+steps[i]*scale,at[1]+button.getHeight()/2f,0);
                try{activity.dispatchTouchEvent(e);}finally{e.recycle();}
                int[] pos=new int[2];button.getLocationOnScreen(pos);
                require(controls.getTranslationX()==0 && pos[0]==at[0],"stationary controls");
                if(i==1)require(strip.getTranslationX()==0,"ignore tiny drag");
                if(i==3)require(strip.getTranslationX()<-50*scale,"swipe follows finger");
                if(i==4)require(Math.abs(strip.getTranslationX())<12*scale,"swipe follows reversal");
            }
            return null;
        });
        Thread.sleep(380);
        require(ui(()->currentId()==id && ((android.view.View)field(activity,"miniInfo")).getTranslationX()==0
                && (boolean)field(service,"playing")),"retract keeps original playing");
    }
    private void miniInput(android.view.View start,int distance,boolean cancel)throws Exception{
        ui(()->{
            int[] at=new int[2];start.getLocationOnScreen(at);
            float x=at[0]+start.getWidth()/2f,y=at[1]+start.getHeight()/2f;
            float delta=distance*context.getResources().getDisplayMetrics().density;
            long now=SystemClock.uptimeMillis();
            for(int i=0;i<=5;i++){
                int action=i==0?0:i<5?2:cancel?3:1;
                MotionEvent e=MotionEvent.obtain(now,now+i*25,action,x+delta*i/5,y,0);
                try{activity.dispatchTouchEvent(e);}finally{e.recycle();}
            }
            return null;
        });
        Thread.sleep(180);
    }
    // Exercise source-page routing without relying on live account or playlist responses.
    private void checkDockRoutes(SharedPreferences prefs,String key)throws Exception{
        Object discover=field(activity,"discover"),lists=field(activity,"playlists");
        Method hidden=method(activity.getClass(),"hidePageDock");
        Object[] owners={activity,activity,discover,discover,discover,discover,discover,lists,lists};
        String[] keys={"page","collectionOrigin","collection","profile","fromProfile","searching","returnQuery","selected","fromHome"};
        Object[] old=new Object[keys.length];
        for(int i=0;i<keys.length;i++)old[i]=field(owners[i],keys[i]);
        try{
            for(int bit:new int[]{1,2,4,8,16}){
                prefs.edit().putInt(key,bit).apply();
                setField(activity,"page",1);
                setField(discover,"profile",false);
                setField(discover,"fromProfile",false);
                setField(discover,"searching",false);
                setField(discover,"returnQuery","");
                for(int origin:new int[]{0,1,3,6}){
                    setField(activity,"collectionOrigin",origin);
                    setField(discover,"collection",origin==0?-1L:42L);
                    require((boolean)hidden.invoke(activity)==(bit==(origin==0?1:origin==1?2:4)),"cloud playlist origin "+origin);
                }
                setField(activity,"collectionOrigin",3);
                setField(discover,"fromProfile",true);
                require((boolean)hidden.invoke(activity)==(bit==4),"cloud profile playlist");
                setField(discover,"fromProfile",false);
                setField(discover,"collection",0L);
                setField(discover,"profile",true);
                require((boolean)hidden.invoke(activity)==(bit==16),"cloud profile");
                setField(activity,"page",3);
                setField(lists,"selected",42L);
                for(boolean home:new boolean[]{true,false}){
                    setField(lists,"fromHome",home);
                    require((boolean)hidden.invoke(activity)==(bit==(home?1:4)),"local playlist");
                }
                setField(activity,"page",6);
                require((boolean)hidden.invoke(activity)==(bit==8),"local profile");
            }
        }finally{
            for(int i=0;i<keys.length;i++)setField(owners[i],keys[i],old[i]);
        }
    }
    private void miniSwipe(Bundle result)throws Exception{
        bindAndLaunch();
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        boolean wide=activity.getResources().getConfiguration().orientation==2;
        String suffix=wide?"Land":"Port",other=wide?"Port":"Land";
        String seekKey="miniSeek"+suffix,dockKey="hideDock"+suffix;
        Map<String,?> savedChoices=prefs.getAll();
        boolean saved=prefs.contains("miniSwipe"),old=prefs.getBoolean("miniSwipe",true);
        long id=8_999_900_052L;
        Class<?> track=loader.loadClass(context.getPackageName()+".Track");
        Object first=fixture(track,id,"长标题测试 · Relaxer mini player",32000);
        Object second=fixture(track,id+1,"Second",32000);
        Object third=fixture(track,id+2,"Third",32000);
        try{
            prefs.edit().remove("miniSwipe").remove(seekKey).remove(dockKey).commit();
            ui(()->{
                Object tracks=field(service,"tracks");
                put(tracks,id,first);put(tracks,id+1,second);put(tracks,id+2,third);
                method(service.getClass(),"play",List.class,long.class).invoke(service,Arrays.asList(id,id+1,id+2),id);
                return null;
            });
            await(()->currentId()==id && (Boolean)field(service,"playing"),"initial playback");
            Thread.sleep(700);
            android.view.View bar=(android.view.View)field(activity,"mini");
            android.view.View prev=named(bar,"上一首"),queue=named(bar,"播放队列");
            android.view.View play=(android.view.View)field(activity,"miniPlay"),title=(android.view.View)field(activity,"title");
            require(prev!=null && prev.isShown() && title.getWidth()>0 && named(bar,"下一首").isShown(),"mini controls");
            android.widget.TextView artist=(android.widget.TextView)field(activity,"artist");
            ui(()->{
                String longName="这是超长的中文测试歌曲和歌手名字用来验证文字末端渐隐效果不滚动不省略";
                for(android.widget.TextView line:new android.widget.TextView[]{(android.widget.TextView)title,artist}){
                    require(line.getEllipsize()==null && line.isHorizontalFadingEdgeEnabled(),"stationary text");
                    line.setText(longName+longName);
                }
                return null;
            });
            Thread.sleep(240);
            snapshot51("mini54");
            android.view.View group=(android.view.View)title.getParent();
            require(group==((android.view.View)field(activity,"artist")).getParent(),"shared metadata");
            android.view.View info=(android.view.View)field(activity,"miniInfo"),out=(android.view.View)field(activity,"outgoingMini");
            require(group.getParent()==info,"cover and text move together");
            CountDownLatch left=new CountDownLatch(1),right=new CountDownLatch(1);
            float density=activity.getResources().getDisplayMetrics().density;
            android.view.ViewTreeObserver.OnPreDrawListener watch=()->{
                if(out.isShown() && out.getAlpha()<1 && info.getAlpha()<1){
                    if(out.getTranslationX()<-60*density && info.getTranslationX()>0)left.countDown();
                    if(out.getTranslationX()>60*density && info.getTranslationX()<0)right.countDown();
                }
                return true;
            };
            ui(()->{group.getViewTreeObserver().addOnPreDrawListener(watch);return null;});
            retractSwipe(play,id);result.putBoolean("retractSwipe",true);
            miniInput(queue,-86,false);
            await(()->currentId()==id+1,"queue swipe next");
            boolean motion=ui(()->(boolean)method(activity.getClass(),"fullMotion").invoke(activity));
            if(motion)require(left.await(1,TimeUnit.SECONDS),"continue left after release");
            Thread.sleep(120);
            miniInput(title,86,false);
            await(()->currentId()==id,"title swipe previous");
            if(motion){
                require(right.await(1,TimeUnit.SECONDS),"continue right after release");
                result.putBoolean("bothDirectionsAndFixedButtons",true);
            }
            ui(()->{group.getViewTreeObserver().removeOnPreDrawListener(watch);return null;});
            miniInput(play,-76,false);
            await(()->currentId()==id+1 && (Boolean)field(service,"playing"),"play swipe next");
            miniInput(prev,0,false);
            await(()->currentId()==id && (Boolean)field(service,"playing"),"previous tap starts audio");
            miniInput(play,-78,true);
            ui(()->{
                require(currentId()==id,"cancel changed track to "+currentId());
                require((Boolean)field(service,"playing"),"cancel paused playback");
                return null;
            });
            prefs.edit().putBoolean("miniSwipe",false).commit();
            miniInput(title,-68,false);
            miniInput(play,-80,false);
            require(currentId()==id && (Boolean)field(service,"playing") && !(boolean)field(activity,"expanded"),"disabled swipe");
            prefs.edit().putBoolean("miniSwipe",true).commit();
            android.view.View seek=(android.view.View)field(activity,"miniSeek");
            if(seek!=null && seek.isShown()){
                scrubMini(true);
                require(currentId()==id,"scrub kept track");
            }
            ui(()->{method(activity.getClass(),"drawerSettings",int.class).invoke(activity,4);return null;});
            Thread.sleep(500);
            android.view.View header=named((android.view.View)field(activity,"settings"),(wide?"横屏":"竖屏")+" · 可多选");
            android.view.ViewGroup list=(android.view.ViewGroup)header.getParent();
            android.view.View card=list.getChildAt(list.indexOfChild(header)+1);
            ui(()->{card.requestRectangleOnScreen(new android.graphics.Rect(0,0,card.getWidth(),card.getHeight()),true);return null;});
            Thread.sleep(300);
            snapshot51("choices54");
            int selected=(int)method(activity.getClass(),"timelineDefault").invoke(activity);
            for(int bit:new int[]{1,2,1,2}){
                ui(()->{named(card,bit==1?"Dock栏收起时":"Dock栏显示时").performClick();return null;});
                selected^=bit;
                Thread.sleep(390);
                require(prefs.getInt(seekKey,-1)==selected && bar.isShown() && seek.isShown()==((selected&1)!=0),
                        "hidden dock timeline "+selected);
                require(currentId()==id && (Boolean)field(service,"playing"),"visibility leaves playback active");
            }
            String[] pages={"首页歌单","发现页歌单","个人页歌单","本地个人","云端个人"};
            int mask=8;
            for(int i:new int[]{0,1,2,3,4,3}){
                ui(()->{named(card,pages[i]).performClick();return null;});
                mask^=1<<i;
                require(prefs.getInt(dockKey,-1)==mask,"independent dock bit "+i);
            }
            for(String key:new String[]{"miniSeek"+other,"hideDock"+other})
                require(Objects.equals(savedChoices.get(key),prefs.getAll().get(key)),"other orientation unchanged");
            ui(()->{method(activity.getClass(),"closeSettings").invoke(activity);return null;});
            Thread.sleep(450);
            android.view.View dock=(android.view.View)field(activity,"dock");
            for(int flags:new int[]{0,1,2,3}){
                ui(()->{
                    prefs.edit().putInt(seekKey,flags).apply();
                    method(activity.getClass(),"updateChrome").invoke(activity);return null;
                });
                Thread.sleep(390);
                require(bar.isShown() && dock.isShown() && seek.isShown()==((flags&2)!=0),"visible dock timeline "+flags);
            }
            snapshot51("both54");
            scrubMini(wide);
            for(int flags:new int[]{31,0}){
                ui(()->{
                    prefs.edit().putInt(dockKey,flags).apply();
                    method(activity.getClass(),"updateChrome").invoke(activity);
                    method(activity.getClass(),"openStats").invoke(activity);
                    return null;
                });
                Thread.sleep(420);
                require(bar.isShown() && dock.isShown()==(flags==0),"local profile dock "+flags);
                ui(()->{activity.onBackPressed();return null;});
                Thread.sleep(420);
                require(dock.isShown(),"dock returns");
            }
            ui(()->{checkDockRoutes(prefs,dockKey);return null;});
            result.putBoolean("fiveDockRoutes",true);
            ui(()->{
                Object song=savedFixture(track,8899569L);
                method(service.getClass(),"enqueueSongs",List.class,boolean.class).invoke(service,Collections.singletonList(song),false);
                method(activity.getClass(),"openQueue").invoke(activity);
                return null;
            });
            Thread.sleep(550);
            Object panel=field(activity,"queuePanel");
            android.widget.TextView local=(android.widget.TextView)field(panel,"local");
            android.view.View edit=(android.view.View)field(panel,"edit");
            require(local.isShown() && edit.isShown() && local.getParent()==edit.getParent()
                    && local.getRight()<=edit.getLeft() && local.getTop()==edit.getTop()
                    && local.getLayout().getEllipsisCount(0)==0,"local shortcut on queue header");
            snapshot51("queue56");
            tapNamed(local,"上次本地");
            await(()->!(boolean)method(service.getClass(),"canReturnLocal").invoke(service) && currentId()==id,"back to local queue");
            result.putBoolean("localQueueShortcut",true);
            result.putBoolean("orientationChoices",true);
            result.putBoolean("miniSwipe",true);
        }finally{
            SharedPreferences.Editor restore=prefs.edit();
            for(String key:new String[]{seekKey,dockKey})
                if(savedChoices.containsKey(key))restore.putInt(key,(Integer)savedChoices.get(key));else restore.remove(key);
            restore.commit();
            if(saved)prefs.edit().putBoolean("miniSwipe",old).commit();else prefs.edit().remove("miniSwipe").commit();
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
        android.view.View strip=(android.view.View)field(activity,"mini");
        android.view.View dock=(android.view.View)field(activity,"dock");
        int[] pos=new int[2];
        ui(()->{strip.getLocationOnScreen(pos);return null;});
        int startY=pos[1],startWidth=strip.getWidth();
        for(boolean stats:new boolean[]{true,false}){
            ui(()->{
                if(stats)method(cls,"openStats").invoke(activity);
                else method(cls,"drawerSettings",int.class).invoke(activity,0);
                return null;
            });
            await(()->{
                strip.getLocationOnScreen(pos);
                return dock.getAlpha()>0 && dock.getAlpha()<1 && strip.isShown() &&
                        (pos[1]>startY || strip.getWidth()>startWidth);
            },"mini follows shrinking dock");
            await(()->dock.getVisibility()==android.view.View.GONE,"dock exit complete");
            scrubMini(false);
            ui(()->{activity.onBackPressed();return null;});
            await(()->{
                strip.getLocationOnScreen(pos);
                return dock.getAlpha()==1 && pos[1]==startY && strip.getWidth()==startWidth;
            },"mini returns to its starting position");
            require(ui(()->clock==field(service,"player") && clock.isPlaying()),"audio uninterrupted");
        }
        result.putBoolean("miniFollowsDock",true);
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
        turn38(true);
        await(()->((android.view.View)field(activity,"transport")).isShown(),"landscape controls");
        Thread.sleep(420);
        ui(()->{
            android.view.ViewGroup controls=(android.view.ViewGroup)field(activity,"controls");
            android.view.ViewGroup buttons=(android.view.ViewGroup)controls.getChildAt(1);
            String[] labels={"播放队列","下一首",null,"上一首","播放模式"};
            for(int i=0;i<labels.length;i++){
                android.view.View cell=buttons.getChildAt(i);
                if(i==2)require(cell==field(activity,"transport"),"center transport");
                else if(i==4)require(((android.view.ViewGroup)cell).getChildAt(0)==field(activity,"mode"),"mode last");
                else require(labels[i].contentEquals(((android.view.ViewGroup)cell).getChildAt(0).getContentDescription()),
                        "reversed button "+i);
            }
            return null;
        });
        snapshot51("expanded-land51");
        ui(()->{method(cls,"expand",boolean.class).invoke(activity,false);return null;});
        Thread.sleep(400);
        ui(()->{method(cls,"openStats").invoke(activity);return null;});
        scrubMini(true);
        ui(()->{activity.onBackPressed();return null;});
        await(()->!((android.view.View)field(activity,"miniSeek")).isShown(),"phone seek hides on dock return");
        turn38(false);
        ui(()->{method(cls,"expand",boolean.class).invoke(activity,true);return null;});
        Thread.sleep(400);
        result.putBoolean("phoneScrubBothOrientations",true);
        result.putBoolean("reversedPhoneControls",true);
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
    private void qishuiCatalog(Bundle report)throws Exception{
        bindAndLaunch();
        String pkg=context.getPackageName();
        Class<?> qs=loader.loadClass(pkg+".Qishui"),ci=loader.loadClass(pkg+".CatalogItem");
        Method search=method(qs,"search",int.class,String.class);
        Method songs=method(qs,"songs",int.class,long.class,String.class);
        Method detail=method(qs,"detail",ci);
        List<?> tracks=(List<?>)songs.invoke(null,0,0L,"周杰伦");
        require(!tracks.isEmpty(),"no public tracks");
        report.putInt("songs",tracks.size());
        for(int type=1;type<=3;type++){
            List<?> hits=(List<?>)search.invoke(null,type,"周杰伦");
            require(!hits.isEmpty(),"no results: "+type);
            Object first=hits.get(0);
            List<?> rows=type==1?(List<?>)songs.invoke(null,0,(Long)field(first,"id"),""):
                    (List<?>)field(detail.invoke(null,first),"songs");
            require(!rows.isEmpty(),"no detail: "+type);
            report.putInt("results"+type,hits.size());report.putInt("detail"+type,rows.size());
        }
    }
    @SuppressWarnings("unchecked")
    private void entryRows(Bundle report)throws Exception{
        bindAndLaunch();
        Class<?> cls=activity.getClass(),track=loader.loadClass(context.getPackageName()+".Track");
        Constructor<?> create=track.getDeclaredConstructor(long.class,Uri.class,String.class,String.class,
                String.class,long.class,boolean.class,long.class,boolean.class);
        create.setAccessible(true);
        long id=8999900999L;
        Object entry=create.newInstance(id,Uri.EMPTY,"QA entry","QA","QA",180000L,true,1234L,false);
        Map<Long,Object> library=(Map<Long,Object>)field(service,"tracks");
        ui(()->{
            require(!library.containsKey(id),"fixture collision");
            require((Boolean)method(cls,"fullMotion").invoke(activity),"test device requires full animation");
            library.put(id,entry);
            method(cls,"openPlaylists").invoke(activity);return null;
        });
        try{
            Thread.sleep(450);
            for(String page:new String[]{"openLibrary","showHistory","openList"}){
                String[] rows=page.equals("openLibrary")?new String[]{"categories","resultsHeader"}:new String[]{"resultsHeader"};
                ui(()->{
                    if(page.equals("openList"))method(cls,page,long.class,boolean.class).invoke(activity,0L,false);
                    else method(cls,page).invoke(activity);
                    for(String name:rows){
                        android.view.View row=(android.view.View)field(activity,name);
                        require(row.getVisibility()==0 && row.getAlpha()<.5f && Math.abs(row.getTranslationX())>1,
                                page+" "+name+" missing animation");
                    }
                    return null;
                });
                Thread.sleep(480);
                ui(()->{
                    for(String name:rows){
                        android.view.View row=(android.view.View)field(activity,name);
                        require(row.isShown() && row.getAlpha()>.99f && Math.abs(row.getTranslationX())<1,
                                page+" "+name+" did not settle");
                    }
                    return null;
                });
                report.putBoolean(page,true);
            }
        }finally{ui(()->{library.remove(id);return null;});}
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
    private String visiblePinnedArtwork(Object catalog)throws Exception{
        android.widget.ListView list=(android.widget.ListView)field(catalog,"list");
        for(int i=0;i<list.getChildCount();i++){
            android.view.View row=list.getChildAt(i);
            if(row.getTag()==null||!row.getClass().getName().endsWith("$SongRow"))continue;
            android.widget.ImageView art=(android.widget.ImageView)field(row,"art");
            if(art.getDrawable() instanceof android.graphics.drawable.BitmapDrawable)
                return (String)field(row.getTag(),"artworkUrl");
        }
        return "";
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
            await(()->!visiblePinnedArtwork(catalog).isEmpty(),"visible playlist row has actual bitmap");
            String art=ui(()->visiblePinnedArtwork(catalog));
            Class<?> store=loader.loadClass(pkg+".CoverStore"),scope=loader.loadClass(pkg+".PinnedCache$Scope");
            String hash=(String)method(store,"thumbnailKey",String.class).invoke(null,art);
            require(method(store,"cachedThumbnail",android.content.Context.class,String.class)
                    .invoke(null,context,hash)!=null,"real cover present on disk");
            Constructor<?> scopeCtor=scope.getDeclaredConstructor(provider,long.class);scopeCtor.setAccessible(true);
            Object key=scopeCtor.newInstance(net,field(entry,"id"));
            Object cache=field(catalog,"pinnedCache");
            Method read=method(cache.getClass(),"read",scope);
            Constructor<?> ctor=cache.getClass().getDeclaredConstructor(android.content.Context.class);
            ctor.setAccessible(true);
            Object fresh=ctor.newInstance(context);
            List<?> savedTracks=(List<?>)read.invoke(fresh,key);
            require(savedTracks!=null&&!savedTracks.isEmpty(),"cached playlist persisted");
            boolean found=false;
            for(Object t:savedTracks)if(art.equals(field(t,"artworkUrl")))found=true;
            require(found,"visible artwork URL survived catalog disk read");
            Object originalSource=field(catalog,"pinSource");
            Class<?> fetch=loader.loadClass(pkg+".DiscoverView$PinnedSource");
            Object offline=Proxy.newProxyInstance(loader,new Class<?>[]{fetch},(proxy,m,args)->{throw new IOException("offline");});
            Field decoded=store.getDeclaredField("MEMORY");decoded.setAccessible(true);
            try{
                ui(()->{
                    activity.onBackPressed();
                    ((android.util.LruCache<?,?>)field(catalog,"cache")).evictAll();
                    ((android.util.LruCache<?,?>)decoded.get(null)).evictAll();
                    Object covers=field(activity,"songCovers");method(covers.getClass(),"clear").invoke(covers);
                    setField(catalog,"pinnedCache",fresh);setField(catalog,"pinSource",offline);
                    open.invoke(activity,entry);return null;
                });
                await(()->(boolean)field(catalog,"pinChecked")&&!visiblePinnedArtwork(catalog).isEmpty(),
                        "cached playlist and visible bitmap after metadata failure");
                result.putBoolean("liveThumbnailOnDiskAndRestoredAfterMemoryEviction",true);
            }finally{
                ui(()->{setField(catalog,"pinSource",originalSource);setField(catalog,"pinnedCache",cache);return null;});
            }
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
            android.util.LruCache<Long,android.graphics.Bitmap> local=(android.util.LruCache<Long,android.graphics.Bitmap>)field(field(activity,"songCovers"),"thumbnails");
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
    // Run on a landscape tablet with room for the playlist summary.
    private void rail43(Bundle result)throws Exception{
        bindAndLaunch();
        Class<?> m=activity.getClass();
        require((boolean)method(m,"twinPane").invoke(activity),"wide tablet required");
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        boolean had=prefs.contains("animationMode");
        int previous=prefs.getInt("animationMode",0);
        android.view.View[] links=(android.view.View[])field(field(activity,"tabletNav"),"links");
        android.view.View body=(android.view.View)field(activity,"libraryBody");
        android.view.View summary=(android.view.View)field(activity,"playlistSummary");
        try{
            ui(()->{
                prefs.edit().putInt("animationMode",0).commit();
                links[0].performClick();
                return null;
            });
            for(int[] move:new int[][]{{5,1},{4,-1},{6,1},{5,-1},{3,-1},{5,1}}){
                android.view.View target=move[0]==6?(android.view.View)field(activity,"downloadPage"):body;
                ui(()->{
                    links[move[0]].performClick();
                    require(target.getTranslationX()==0&&target.getTranslationY()*move[1]>0,"rail direction "+move[0]);
                    if(move[0]==5)require(summary.getParent()==body && summary.isShown() && body.getAlpha()<1,
                            "favorite artwork enters with list");
                    return null;
                });
                await(()->target.getTranslationY()==0&&target.getAlpha()==1,"vertical animation settled");
            }
            ui(()->{
                Method settings=method(m,"drawerSettings",int.class);
                settings.invoke(activity,0);
                Object panel=field(activity,"settings");
                android.view.View scroll=(android.view.View)field(panel,"scroll");
                android.view.View[] sections=(android.view.View[])field(panel,"sections");
                sections[1].performClick();
                require(scroll.getTranslationX()==0 && scroll.getTranslationY()>0,"settings forward by visual order");
                sections[4].performClick();
                require(scroll.getTranslationY()<0,"settings reverse");
                activity.onBackPressed();
                return null;
            });
            await(()->links[4].isShown(),"rail ready after settings exit");
            ui(()->{
                prefs.edit().putInt("animationMode",2).commit();
                links[4].performClick();links[5].performClick();
                require(body.getTranslationX()==0 && body.getTranslationY()==0 && body.getAlpha()==1,"motion off");
                return null;
            });
            result.putBoolean("railBothDirectionsAndFavoriteArtwork",true);
            result.putBoolean("settingsVisualOrderAndNoMotion",true);
        }finally{
            SharedPreferences.Editor edit=prefs.edit();
            if(had)edit.putInt("animationMode",previous);else edit.remove("animationMode");
            edit.commit();
        }
    }
    private void lyricStress(Bundle result)throws Exception{
        bindAndLaunch();
        // Keep the fixture independent of asynchronous song restoration. A service
        // refresh can hide a manually revealed player or replace its adapter.
        android.view.View lines=ui(()->{
            Constructor<?> ctor=field(activity,"lines").getClass()
                    .getDeclaredConstructor(activity.getClass(),Runnable.class);
            ctor.setAccessible(true);
            android.view.View view=(android.view.View)ctor.newInstance(activity,(Runnable)()->{});
            android.view.View root=activity.getWindow().getDecorView();
            boolean wide=root.getWidth()>root.getHeight();
            activity.addContentView(view,new android.view.ViewGroup.LayoutParams(
                    wide?root.getWidth()/2:-1,wide?-1:root.getHeight()*2/3));
            return view;
        });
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
            ((android.view.ViewGroup)lines.getParent()).removeView(lines);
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
        db.delete("listened_lists","list_id=? AND name='QA playlist origin'",new String[]{String.valueOf(MIX_FIRST)});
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
            Class<?> source=loader.loadClass(context.getPackageName()+".ListenList");
            Constructor<?> ctor=source.getDeclaredConstructor(String.class,long.class,String.class,String.class);
            ctor.setAccessible(true);
            Object ref=ctor.newInstance("NETEASE",MIX_FIRST,"QA playlist origin","");
            method(service.getClass(),"playCatalog",List.class,track,boolean.class,source)
                    .invoke(service,Collections.singletonList(cloud),cloud,false,ref);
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
        try(android.database.Cursor c=db.rawQuery("SELECT plays,last FROM listened_lists WHERE source='NETEASE' AND list_id=?",
                new String[]{String.valueOf(MIX_FIRST)})){
            require(c.moveToFirst()&&c.getInt(0)==1&&c.getLong(1)>0,"valid play credited to original playlist exactly once");
        }
        ui(()->{method(activity.getClass(),"openStats").invoke(activity);return null;});
        await(()->!((List<?>)field(field(activity,"stats"),"history")).isEmpty(),"listening profile loads playlist history");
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
