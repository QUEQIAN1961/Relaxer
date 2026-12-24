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
            if ("i18n208".equals(phase)) i18n208(result);
            else if ("save208".equals(phase)) save208(result);
            else if ("formats208".equals(phase)) formats208(result);
            else if ("mixWrite".equals(phase)) mixWrite();
            else if ("mixRestore".equals(phase)) mixRestore();
            else if ("localPriority".equals(phase)) localPriority();
            else if ("catalog20808".equals(phase)) catalog20808(result);
            else if ("phaseJDetail209".equals(phase)||"phaseJTablet209".equals(phase)) phaseJDetail209(result,phase.contains("Tablet"));
            else if ("phaseJPodcast209".equals(phase)) phaseJPodcast209(result);
            else if ("searchScope209".equals(phase) || "searchVideo209".equals(phase) || "searchFilter209".equals(phase)) searchPhase209(result,phase);
            else if ("player212".equals(phase)||"player212Land".equals(phase)) player212(result,phase.endsWith("Land"));
            else if ("player211".equals(phase)) player211(result);
            else if ("edge208".equals(phase)) {edge208=true;restoredCover72(result);}
            else if ("searchDock72".equals(phase)) {searchDock72=true; restoredCover72(result);}
            else if ("restoredCover72".equals(phase)) restoredCover72(result);
            else if ("pausedCover64".equals(phase)) pausedCover64(result,false);
            else if ("pausedCoverTablet64".equals(phase)) pausedCover64(result,true);
            else if ("pausedCoverRestart64".equals(phase)) pausedCoverRestart64(result);
            else if ("mixCleanup".equals(phase)) mixCleanup();
            else if ("onlineWrite".equals(phase)) onlineWrite();
            else if ("onlineRestore".equals(phase)) onlineRestore();
            else if ("pins".equals(phase)) pinnedSources(result);
            else if ("recent41".equals(phase)) recent41(result);
            else if ("playlistBackdrop".equals(phase)) playlistBackdrop(result);
            else if ("ambientFlow".equals(phase)) ambientFlow(result);
            else if ("dockMarks70".equals(phase)) dockMarks70(result);
            else if ("badgeModes".equals(phase)) badgeModes(result);
            else if ("feature37".equals(phase)) feature37(result);
            else if ("memory47".equals(phase)) memory47(result);
            else if ("feature37Deep".equals(phase)) feature37Deep(result);
            else if ("layout38".equals(phase)) layout38(result,false);
            else if ("layout38Land".equals(phase)) layout38(result,true);
            else if ("pinned39".equals(phase)) pinned39(result);
            else if ("search39".equals(phase)) search39(result);
            else if ("morph39".equals(phase)) morph39(result);
            else if (Arrays.asList("dock57","cloudStart57","localStart57","dock57Land").contains(phase)) dock57(result,phase);
            else if ("dock59".equals(phase)) dock59(result);
            else if ("seam61".equals(phase)) { seamRun61=true; dock59(result); }
            else if ("frostAreas62".equals(phase)) frostAreas62(result);
            else if ("profileCorner67".equals(phase)) profileCorner67(result);
            else if ("scrollBarsModal68".equals(phase)) scrollBarsModal68(result);
            else if ("scrollBarsMotion68".equals(phase)) scrollBarsMotion68(result);
            else if ("scrollBarsLyric68".equals(phase)) scrollBarsLyric68(result,false);
            else if ("thumbLyric69".equals(phase)) scrollBarsLyric68(result,true);
            else if ("scrollIndicatorsSetOff69".equals(phase)) scrollIndicatorsSetOff69(result);
            else if ("scrollIndicatorsAfterRestart69".equals(phase)) scrollIndicatorsAfterRestart69(result);
            else if ("frostScroll62".equals(phase)) frostScroll62(result);
            else if ("homeViewport65".equals(phase)) homeViewport65(result);
            else if ("scrollBars68".equals(phase) || "scrollBarsDark68".equals(phase) || "scrollBarsTablet68".equals(phase)) scrollBars68(result,phase);
            else if ("homeEdge68".equals(phase)) homeEdge68(result);
            else if ("thumbDrag69".equals(phase) || "thumbList69".equals(phase) || "thumbTablet69".equals(phase)) thumbDrag69(result,phase);
            else if ("homeAutoTopSetOff67".equals(phase)) homeAutoTopSetOff67(result);
            else if ("homeAutoTopAfterRestart67".equals(phase)) homeAutoTopAfterRestart67(result);
            else if ("frostCatalog62".equals(phase)) frostCatalog62(result,true);
            else if ("frostDetail63".equals(phase)) frostDetail63(result);
            else if ("songCover64".equals(phase)) songCover64(result);
            else if ("migrationSeed57".equals(phase)) migrationSeed57(result);
            else if ("migrationRead64".equals(phase)) migrationRead64(result);
            else if ("discoverPortraitSeam64".equals(phase)) discoverPortraitSeam64(result);
            else if ("discoverRetire65".equals(phase)) { discoverRetireRun65=true; discoverPortraitSeam64(result); }
            else if ("discoverFling65".equals(phase)) { discoverFlingRun65=true; discoverRetireRun65=true; discoverPortraitSeam64(result); }
            else if ("discoverGesture66".equals(phase)) { discoverGestureRun66=true; discoverRetireRun65=true; discoverPortraitSeam64(result); }
            else if ("discoverColdGesture66".equals(phase)) { discoverColdGestureRun66=true; discoverGestureRun66=true; discoverRetireRun65=true; discoverPortraitSeam64(result); }
            else if ("discoverCorner67".equals(phase)) { discoverCornerRun67=true; discoverColdGestureRun66=true; discoverGestureRun66=true; discoverRetireRun65=true; discoverPortraitSeam64(result); }
            else if ("wideThumb67".equals(phase)) wideThumb67(result);
            else if ("discoverReturnMotion67".equals(phase)) { discoverReturnMotionRun67=true; discoverColdGestureRun66=true; discoverGestureRun66=true; discoverRetireRun65=true; discoverPortraitSeam64(result); }
            else if ("discoverHeldCorner67".equals(phase)) { discoverHeldCornerRun67=true; discoverColdGestureRun66=true; discoverGestureRun66=true; discoverRetireRun65=true; discoverPortraitSeam64(result); }
            else if ("discoverTopGesture66".equals(phase)) { discoverTopGestureRun66=true; discoverRetireRun65=true; discoverPortraitSeam64(result); }
            else if ("discoverMotion64".equals(phase)) { discoverMotionRun64=true; discoverPortraitSeam64(result); }
            else if ("frostGeometry62".equals(phase)) frostCatalog62(result,false);
            else if ("frostTablet62".equals(phase)) frostTablet62(result);
            else if ("feedEdges70".equals(phase)) { feedEdges70=tabletEdges65=true; frostDetail63(result); }
            else if ("frostTabletEdges65".equals(phase)) { tabletEdges65=true; frostDetail63(result); }
            else if ("frostQaReset62".equals(phase)){
                SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
                SharedPreferences.Editor e=prefs.edit();
                for(String key:new String[]{"hideDockLand","hideDockPort"})if(prefs.getAll().get(key) instanceof Boolean)e.remove(key);
                e.commit();
                result.putBoolean("removedOnlyMistypedInstrumentationPreferences",true);
            }
            else if ("frostRestartMark62".equals(phase)) frostRestart62(result,false);
            else if ("frostRestartRead62".equals(phase)) frostRestart62(result,true);
            else if ("dock59Rotate".equals(phase)) rotateDock59(result);
            else if ("frostGradient60".equals(phase)) frostGradient60(result);
            else if ("settingsReturn59".equals(phase)) settingsReturn59(result);
            else if ("dock58System".equals(phase)) systemDockMotion58(result);
            else if (Arrays.asList("coldLocal59","coldCloud59").contains(phase)) coldDock59(result,"coldCloud59".equals(phase));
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
            else if ("tabletProfile65".equals(phase)) tabletProfile65(result);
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
            android.view.View entry=findText(settings,"外观与动效");
            if(!(Boolean)field(settings,"split"))entry=(android.view.View)entry.getParent();
            else entry=((android.view.View[])field(settings,"sections"))[10];
            pressAndCancel(entry,"settings");
            entry.performClick();
            return null;
        });
        Thread.sleep(350);
        ui(()->{
            require(findText(settings,"全屏")==null,"no redundant fullscreen chip");
            require(findText(settings,"分离式UI")!=null && findText(settings,"界面")!=null,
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
        ui(()->{
            method(m,"drawerSettings",int.class).invoke(activity,9);
            require(findText(settings,"背景流光")!=null && findText(settings,"流光色")!=null,"background controls grouped");
            activity.onBackPressed();return null;
        });
        await(()->!settings.isShown(),"background page closed");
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
            Method show=method(bar.getClass(),"show",boolean.class,boolean.class,boolean.class,boolean.class);
            ui(()->{
                show.invoke(bar,true,false,false,false);
                show.invoke(bar,true,true,false,true);
                return null;
            });
            float[] mid=new float[2];
            await(()->{
                float alpha=mini.getAlpha();
                if(alpha<=0 || alpha>=1)return false;
                mid[0]=alpha;
                show.invoke(bar,true,false,false,true);
                require(mini.getAlpha()==alpha,"reverse mini without jumping");
                return true;
            },"mini enters progressively");
            await(()->mini.getAlpha()>0 && mini.getAlpha()<mid[0],"mini exits progressively");
            await(()->mini.getVisibility()==android.view.View.GONE,"mini fully gone");
            ui(()->{
                show.invoke(bar,true,currentId()!=0,false,false);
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
        final String[] keys={"songMark","playlistMark","songAreas","playlistAreas","recommend"};
        try{
            ui(()->{
                prefs.edit().putBoolean("recommend",true).commit();
                method(platforms.getClass(),"select",platform).invoke(platforms,net);
                method(home.getClass(),"resetOnline").invoke(home);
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
                putBack(prefs,initial,keys);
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
    @SuppressWarnings("unchecked")
    private void dock57(Bundle result,String phase)throws Exception{
        boolean cloudStart="cloudStart57".equals(phase),localStart="localStart57".equals(phase);
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> old=prefs.getAll();
        String[] keys={"dockPlaylist","dockOrder","dockTarget","dockTitle","launchTab","hideDockLand","hideDockPort"};
        prefs.edit().putBoolean("dockPlaylist",true).putString("dockOrder","3012").putInt("launchTab",3)
                .putString("dockTarget","local:0").putString("dockTitle","我喜欢")
                .putInt("hideDockLand",4).putInt("hideDockPort",4).commit();
        SharedPreferences saved=getTargetContext().getSharedPreferences("catalog",0);
        String prior=saved.getString("bookmarks",null);
        String name="晚风来信";
        long id=-1;
        android.database.sqlite.SQLiteOpenHelper seed=null;
        try{
            if(localStart){
                Context ctx=getTargetContext();
                Constructor<?> ctor=ctx.getClassLoader().loadClass(ctx.getPackageName()+".MusicLibrary")
                        .getDeclaredConstructor(Context.class);
                ctor.setAccessible(true);seed=(android.database.sqlite.SQLiteOpenHelper)ctor.newInstance(ctx);
                id=(Long)method(seed.getClass(),"writePlaylist",long.class,String.class,List.class,boolean.class)
                        .invoke(seed,-1L,name,null,false);
                require(id>0,"seed distinct local playlist");
                prefs.edit().putString("dockTarget","local:"+id).putString("dockTitle",name).commit();
            }
            if(cloudStart){
                org.json.JSONObject fixture=new org.json.JSONObject().put("id",8899570L).put("name","云端夜曲").put("platform","QQ");
                saved.edit().putString("bookmarks",new org.json.JSONArray().put(fixture).toString()).commit();
                prefs.edit().putString("dockTarget","cloud:QQ:8899570").putString("dockTitle","云端夜曲").commit();
            }
            bindAndLaunch();
            if("dock57Land".equals(phase) && activity.getResources().getConfiguration().orientation!=2)turn38(true);
            result.putInt("observedOrientation",activity.getResources().getConfiguration().orientation);
            result.putInt("observedWidthDp",activity.getResources().getConfiguration().screenWidthDp);
            Class<?> cls=activity.getClass();
            Object lists=field(activity,"playlists");
            android.view.ViewGroup dock=(android.view.ViewGroup)field(activity,"dock");
            boolean rail=(boolean)method(cls,"sideRail").invoke(activity);
            android.view.ViewGroup tabs=rail?(android.view.ViewGroup)field(dock,"primary"):dock;
            android.view.View settings=(android.view.View)field(activity,"settings");
            Method style=method(cls,"drawerSettings",int.class),close=method(cls,"closeSettings");
            if(localStart){
                final long target=id;
                await(()->tabs.getChildCount()==4 && tabs.getChildAt(0).isSelected() && tabs.isShown()
                        && (long)field(lists,"selected")==target && field(lists,"current")!=null && named(tabs,name)!=null,
                        "cold start to specific non-favorite local playlist");
                result.putBoolean("customLocalColdStart",true);return;
            }
            if(cloudStart){
                Object catalog=field(activity,"discover");
                await(()->tabs.getChildCount()==4 && tabs.getChildAt(0).isSelected() && tabs.isShown()
                        && (int)field(activity,"page")==1 && (long)field(catalog,"collection")==8899570L
                        && field(catalog,"collectionSource").toString().equals("QQ"),"cold start to pinned playlist");
                result.putBoolean("cloudColdStart",true);
                return;
            }
            await(()->tabs.getChildCount()==4 && tabs.getChildAt(0).isSelected() && tabs.isShown()
                    && (long)field(lists,"selected")==0L && field(lists,"current")!=null,"launch to favorites");
            Thread.sleep(420);
            snapshot51("dock57-start");
            tapNamed(tabs,"首页");
            ui(()->{style.invoke(activity,4);return null;});
            Thread.sleep(480);
            tapNamed(settings,"固定自定义歌单");
            await(()->tabs.getChildCount()==3 && prefs.getInt("launchTab",-1)==0 && !named(settings,"自定义歌单").isShown(),
                    "switch off keeps all mandatory tabs and resets startup");
            tapNamed(settings,"固定自定义歌单");
            await(()->named(settings,"自定义歌单").isEnabled(),"custom launch choice settles");
            tapNamed(settings,"自定义歌单");
            require(prefs.getInt("launchTab",-1)==3,"startup choice enabled");
            tapNamed(settings,"Dock栏排序");
            tapNamed(sheetRoot(),"下移我喜欢");Thread.sleep(320);snapshot51("dock57-sort");tapNamed(sheetRoot(),"保存");
            require("0312".equals(prefs.getString("dockOrder","")) && tabs.getChildAt(1)==named(tabs,"我喜欢"),"reordered");
            Object db=field(service,"db");
            id=(Long)method(db.getClass(),"writePlaylist",long.class,String.class,List.class,boolean.class)
                    .invoke(db,-1L,name,null,false);
            final long target=id;
            method(service.getClass(),"refresh",Runnable.class).invoke(service,(Runnable)null);
            await(()->method(service.getClass(),"playlist",long.class).invoke(service,target)!=null,"list available");
            tapNamed(settings,"选择歌单");tapNamed(sheetRoot(),name);
            Thread.sleep(400);
            snapshot51("dock57-style");
            ui(()->{close.invoke(activity);return null;});
            Thread.sleep(550);
            tapNamed(tabs,name);
            await(()->(long)field(lists,"selected")==target && tabs.getChildAt(1).isSelected() && tabs.isShown(),"custom local opens");
            Thread.sleep(400);
            snapshot51("dock57-local");
            Method change=method(service.getClass(),"changeList",long.class,String.class,List.class,boolean.class,String.class);
            ui(()->{change.invoke(service,target,"月光来信",null,false,"改名");return null;});
            await(()->named(tabs,"月光来信")!=null,"rename tracks stable id");
            ui(()->{change.invoke(service,target,null,null,false,"删除");return null;});
            await(()->tabs.getChildCount()==3 && prefs.getInt("launchTab",-1)==0 && (int)field(activity,"page")==0,"deleted target resets");
            id=-1;
            result.putBoolean("startupReorderRenameDelete",true);
            Object catalog=field(activity,"discover");
            Object platform=method(cls,"platform").invoke(activity);
            Object source=platform.getClass().getEnumConstants()[platform.toString().equals("NETEASE")?1:0];
            Class<?> info=loader.loadClass(context.getPackageName()+".CloudMusic$Playlist");
            Constructor<?> ctor=info.getDeclaredConstructor(platform.getClass(),long.class,String.class,String.class);
            ctor.setAccessible(true);
            Object entry=ctor.newInstance(source,8899570L,"云端夜曲","");
            List<Object> bookmarks=(List<Object>)field(lists,"bookmarks");
            ui(()->{
                int duplicates=0;
                for(Object item:bookmarks)if((long)field(item,"id")==8899570L && field(item,"platform")==source)duplicates++;
                result.putInt("previousFixtureCount",duplicates);
                if(duplicates==0)bookmarks.add(entry);
                ((android.util.LruCache<String,List<?>>)field(catalog,"pages")).put("list:"+source+":8899570",Collections.emptyList());
                style.invoke(activity,4);return null;
            });
            Thread.sleep(450);
            tapNamed(settings,"固定自定义歌单");
            await(()->named(settings,"自定义歌单").isEnabled(),"cloud choice reveal settles");
            tapNamed(settings,"选择歌单");tapNamed(sheetRoot(),"云端夜曲");
            ui(()->{close.invoke(activity);return null;});
            Thread.sleep(500);tapNamed(tabs,"云端夜曲");
            await(()->tabs.getChildAt(1).isSelected() && (long)field(catalog,"collection")==8899570L
                    && field(catalog,"collectionSource")==source && method(cls,"platform").invoke(activity)==platform,"cloud source independent");
            Thread.sleep(350);snapshot51("dock57-cloud");
            tapNamed(tabs,"我的");
            require((int)field(activity,"page")==3 && (long)field(lists,"selected")==-1L,"mine remains accessible");
            tapNamed(tabs,"发现");require((int)field(activity,"page")==1,"discover remains accessible");
            tapNamed(tabs,"首页");require((int)field(activity,"page")==0,"home remains accessible");
            ui(()->{method(cls,"bookmark",info).invoke(activity,entry);return null;});
            require(tabs.getChildCount()==3,"unpin removes shortcut");
            result.putBoolean("independentCloudAndRequiredTabs",true);
        }finally{
            if(id>0)(seed==null?qaDb():seed.getWritableDatabase()).delete("playlists","id=?",new String[]{Long.toString(id)});
            if(seed!=null)seed.close();
            saved.edit().putString("bookmarks",prior).commit();
            SharedPreferences.Editor restore=prefs.edit();
            for(String key:keys){
                Object value=old.get(key);
                if(value instanceof Integer)restore.putInt(key,(Integer)value);
                else if(value instanceof String)restore.putString(key,(String)value);
                else if(value instanceof Boolean)restore.putBoolean(key,(Boolean)value);
                else restore.remove(key);
            }
            restore.commit();
        }
    }
    private void putBack(SharedPreferences prefs,Map<String,?> prior,String... keys){
        SharedPreferences.Editor e=prefs.edit();
        for(String key:keys){
            Object value=prior.get(key);
            if(value instanceof String)e.putString(key,(String)value);
            else if(value instanceof Boolean)e.putBoolean(key,(Boolean)value);
            else if(value instanceof Integer)e.putInt(key,(Integer)value);
            else e.remove(key);
        }
        e.commit();
    }
    private void checkDockChrome(boolean cloud,boolean logo,boolean navigation)throws Exception{
        Class<?> cls=activity.getClass();
        Object toolbar=cloud?field(activity,"discover"):activity;
        android.view.View back=(android.view.View)field(toolbar,cloud?"back":"goBack");
        android.view.View platform=(android.view.View)field(toolbar,cloud?"topPlatform":"homePlatform");
        android.view.View menu=(android.view.View)field(toolbar,cloud?"menu":"menuButton");
        android.view.View dock=(android.view.View)field(activity,"dock");
        boolean rail=(Boolean)method(cls,"sideRail").invoke(activity);
        await(()->(boolean)method(cls,"onDockPlaylist").invoke(activity) && !back.isShown() &&
                platform.isShown()==logo && dock.isShown()==navigation && menu.isShown()==(!rail||!navigation),"dedicated toolbar and navigation "+cloud+"/"+logo+"/"+navigation);
        ui(()->{
            require((int)method(cls,"visibleRailWidth").invoke(activity)==(rail&&navigation?(int)method(cls,"railWidth").invoke(activity):0),"rail spacing");
            require((cloud?(android.view.View)((android.view.ViewGroup)field(toolbar,"header")).getChildAt(((android.view.ViewGroup)field(toolbar,"header")).getChildCount()-1)
                    :(android.view.View)field(activity,"headerSearch")).isShown(),"search retained while platform icon is hidden");
            return null;
        });
    }
    private void coldDock59(Bundle result,boolean cloud)throws Exception{
        Context ctx=getTargetContext();
        SharedPreferences prefs=ctx.getSharedPreferences("sound",0), catalog=ctx.getSharedPreferences("catalog",0);
        Map<String,?> before=prefs.getAll(),cloudBefore=catalog.getAll();
        if(cloud)catalog.edit().putString("bookmarks","[{\"id\":8899570,\"name\":\"QA58 online\",\"platform\":\"QQ\"}]").commit();
        prefs.edit().putBoolean("dockPlaylist",true).putInt("launchTab",3)
                .putString("dockTarget",cloud?"cloud:QQ:8899570":"local:0")
                .putString("dockTitle",cloud?"QA58 online":"我喜欢")
                .putBoolean("dockPlaylistLogo",false).putBoolean("dockPlaylistNavigation",false).commit();
        try{
            bindAndLaunch();
            checkDockChrome(cloud,false,true);
            Object tray=field(activity,"dock");
            android.view.View tabs=(boolean)method(activity.getClass(),"sideRail").invoke(activity)?
                    (android.view.View)field(tray,"primary"):(android.view.View)tray;
            tapNamed(tabs,"发现");
            await(()->(int)field(activity,"page")==1 && !(boolean)method(activity.getClass(),"onDockPlaylist").invoke(activity),"Discovery reachable from cold custom root");
            tapNamed(tabs,"我的");
            await(()->(int)field(activity,"page")==3,"My reachable");
            tapNamed(tabs,"首页");
            await(()->(int)field(activity,"page")==0,"Home reachable");
            tapNamed(tabs,cloud?"QA58 online":"我喜欢");
            checkDockChrome(cloud,false,true);
            ui(()->{activity.onBackPressed();return null;});
            await(()->(int)field(activity,"page")==0 && tabs.isShown(),"system back still takes custom root Home");
            require(!prefs.getBoolean("dockPlaylistLogo",true) && !prefs.getBoolean("dockPlaylistNavigation",true),"chrome prefs retained");
            result.putBoolean("coldAndSafeExit",true);
        }finally{
            putBack(prefs,before,"dockPlaylist","launchTab","dockTarget","dockTitle","dockPlaylistLogo","dockPlaylistNavigation");
            putBack(catalog,cloudBefore,"bookmarks");
        }
    }
    private void dockMarks70(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> before=prefs.getAll();
        prefs.edit().putBoolean("dockPlaylist",true).putInt("launchTab",0).putString("dockTarget","local:0")
                .putInt("animationMode",2).putInt("songAreas",8).putInt("playlistAreas",16)
                .putInt("songMark",2).putInt("playlistMark",1).remove("songDockMark").remove("playlistDockMark").commit();
        try{
            bindAndLaunch();
            Class<?> cls=activity.getClass(),track=loader.loadClass(context.getPackageName()+".Track");
            Object playlists=field(activity,"playlists"),catalog=field(activity,"discover"),dock=field(activity,"dockPrefs");
            Object song=savedFixture(track,8964570073L),source=field(song,"platform"),library=field(service,"db");
            String name="QA70 标记 "+System.nanoTime();
            long key=8964570074L;
            Object cache=field(catalog,"pinnedCache");
            android.database.sqlite.SQLiteDatabase db=qaDb();
            long id=(long)method(library.getClass(),"writePlaylist",long.class,String.class,List.class,boolean.class)
                    .invoke(library,-1L,name,Collections.emptyList(),false);
            try{
                method(library.getClass(),"appendSongs",long.class,String.class,List.class).invoke(library,id,null,Collections.singletonList(song));
                method(service.getClass(),"refresh",Runnable.class).invoke(service,(Runnable)null);
                await(()->method(service.getClass(),"playlist",long.class).invoke(service,id)!=null,"indexed saved online song");
                for(boolean cloud:new boolean[]{false,true}){
                    if(cloud){
                        Class<?> type=loader.loadClass(context.getPackageName()+".PinnedCache$Scope");
                        Constructor<?> sc=type.getDeclaredConstructor(source.getClass(),long.class);
                        sc.setAccessible(true);
                        Object scope=sc.newInstance(source,key);
                        int epoch=(int)method(cache.getClass(),"epoch",type).invoke(cache,scope);
                        require((boolean)method(cache.getClass(),"write",type,int.class,List.class)
                                .invoke(cache,scope,epoch,Collections.singletonList(song)),"cached cloud fixture");
                    }
                    ui(()->{
                        if(cloud){
                            method(cls,"openDiscover").invoke(activity);
                            Constructor<?> pc=loader.loadClass(context.getPackageName()+".CloudMusic$Playlist")
                                    .getDeclaredConstructor(source.getClass(),long.class,String.class,String.class);
                            pc.setAccessible(true);
                            ((List<Object>)field(playlists,"bookmarks")).add(pc.newInstance(source,key,name,""));
                            Class<?> pin=loader.loadClass(context.getPackageName()+".DiscoverView$PinnedSource");
                            setField(catalog,"pinSource",java.lang.reflect.Proxy.newProxyInstance(loader,new Class[]{pin},(obj,m,args)->Collections.singletonList(song)));
                        }
                        method(dock.getClass(),"target",String.class,String.class).invoke(dock,cloud?"cloud:"+source+":"+key:"local:"+id,name);
                        method(cls,"refreshDock").invoke(activity);
                        method(cls,"openDockPlaylist").invoke(activity);
                        return null;
                    });
                    android.widget.ListView list=(android.widget.ListView)field(cloud?catalog:activity,cloud?"list":"songs");
                    await(()->list.isShown() && list.getChildCount()>list.getHeaderViewsCount() && (boolean)method(cls,"onDockPlaylist").invoke(activity),"Dock music rows "+cloud);
                    Object summary=field(cloud?catalog:activity,cloud?"collectionInfo":"playlistSummary");
                    android.widget.TextView title=(android.widget.TextView)(summary==null?field(cloud?catalog:activity,cloud?"section":"heading"):field(summary,"credit"));
                    android.view.View settings=(android.view.View)field(activity,"settings");
                    String[] labels={"跟随","无","云朵","平台标志","平台名"};
                    for(int i=0;i<=5;i++){
                        final int sm=i%5,pm=(i==0||i==5)?0:5-i;
                        if(i!=0){
                            ui(()->{method(cls,"drawerSettings",int.class).invoke(activity,5);return null;});
                            await(()->settings.isShown() && named(settings,"Dock歌曲标记跟随").getWidth()>0,"new settings panel");
                            waitForIdleSync();
                            ui(()->{
                                android.widget.ScrollView panel=(android.widget.ScrollView)field(settings,"scroll");
                                panel.scrollTo(0,panel.getChildAt(0).getHeight());return null;
                            });
                            await(()->named(settings,"Dock歌曲标记"+labels[sm]).getGlobalVisibleRect(new android.graphics.Rect())
                                    && named(settings,"Dock歌单标记"+labels[pm]).getGlobalVisibleRect(new android.graphics.Rect()),
                                    "both Dock controls reachable in settings");
                            if(i==1){
                                Thread.sleep(240);
                                android.graphics.Bitmap shot=getUiAutomation().takeScreenshot();
                                BitmapSave(shot,shot.getWidth(),shot.getHeight(),"marks70-"+(int)activity.getResources().getConfiguration().screenWidthDp);
                                shot.recycle();
                            }
                            tapNamed(settings,"Dock歌曲标记"+labels[sm]);
                            require(prefs.getInt("playlistDockMark",0)==(i==1?0:6-i),"song setting independent");
                            tapNamed(settings,"Dock歌单标记"+labels[pm]);
                            require(prefs.getInt("songDockMark",0)==sm && prefs.getInt("playlistDockMark",0)==pm,"settings persist");
                            ui(()->{method(cls,"closeSettings").invoke(activity);return null;});
                        }
                        int songMode=sm==0?(cloud?2:0):sm-1,playlistMode=pm==0?(cloud?0:1):pm-1;
                        waitForIdleSync();
                        ui(()->{
                            Object row=list.getChildAt(list.getHeaderViewsCount()-list.getFirstVisiblePosition());
                            android.widget.TextView by=(android.widget.TextView)field(cloud?row:field(row,"face"),"by");
                            require(by.isShown() && title.isShown(),"visible song and playlist labels");
                            for(android.widget.TextView label:new android.widget.TextView[]{by,title}){
                                String body=label.getText().toString();
                                int mode=label==by?songMode:playlistMode;
                                if(mode==3)body=body.replaceFirst("^网易云音乐 · ","");
                                require(!body.startsWith("网易云音乐") && !body.isEmpty(),"single provider prefix");
                                badge(label,mode,"网易云音乐",body,label==title);
                            }
                            return null;
                        });
                    }
                    result.putString("dockMarks70-"+(cloud?"cloud":"local"),"5 modes, independent, inherited and restored");
                }
                require(prefs.getInt("songAreas",0)==8 && prefs.getInt("playlistAreas",0)==16,"ordinary regions unchanged");
            }finally{
                db.delete("playlists","id=?",new String[]{Long.toString(id)});
                db.delete("cloud_tracks","id=?",new String[]{String.valueOf(field(song,"id"))});
                method(cache.getClass(),"remove",source.getClass(),long.class).invoke(cache,source,key);
            }
        }finally{
            putBack(prefs,before,"dockPlaylist","launchTab","dockTarget","dockTitle","animationMode","songAreas","playlistAreas",
                    "songMark","playlistMark","songDockMark","playlistDockMark");
        }
    }
    private void dock59(Bundle result)throws Exception{
        Context ctx=getTargetContext();
        SharedPreferences prefs=ctx.getSharedPreferences("sound",0),catalog=ctx.getSharedPreferences("catalog",0);
        Map<String,?> before=prefs.getAll(),oldLists=catalog.getAll();
        prefs.edit().putBoolean("dockPlaylist",false).putInt("launchTab",0).putString("dockOrder","0123")
                .putString("dockTarget","local:0").putString("dockTitle","我喜欢").putInt("animationMode",0)
                .remove("dockPlaylistLogo").remove("dockPlaylistNavigation").commit();
        try{
            bindAndLaunch();
            Class<?> cls=activity.getClass();
            android.view.View settings=(android.view.View)field(activity,"settings");
            android.widget.ScrollView scroll=(android.widget.ScrollView)field(settings,"scroll");
            ui(()->{method(cls,"drawerSettings",int.class).invoke(activity,4);return null;});
            Thread.sleep(540);
            android.view.View launch=(android.view.View)field(settings,"dockLaunchRow"),extras=(android.view.View)field(settings,"dockExtras");
            android.view.View custom=named(launch,"自定义歌单"),choice=named(extras,"选择歌单");
            android.view.View deckSwitch=(android.view.View)named(settings,"固定自定义歌单").getParent();
            require(!choice.isShown() && !custom.isShown(),"closed controls are not visible");
            final int[] initial=new int[1];
            ui(()->{scroll.scrollTo(0,18);initial[0]=scroll.getScrollY();return null;});
            final StringBuilder phases=new StringBuilder();
            final boolean[] reversed={false},middle={false},jump={false};
            final int[] base={0};
            final android.view.View sorting=(android.view.View)named(settings,"Dock栏排序").getParent();
            final android.view.ViewTreeObserver.OnPreDrawListener frame=()->{
                float f;
                try{f=(float)field(settings,"dockFraction");}catch(Exception e){throw new IllegalStateException(e);}
                int visibleHeight=extras.getVisibility()==android.view.View.GONE?0:extras.getHeight();
                if(phases.length()<240)phases.append(String.format(Locale.ROOT," %.2f/%d",f,visibleHeight));
                if(f>.06f && f<.98f && extras.getHeight()>0 && custom.getWidth()>0){
                    middle[0]=true;
                    if(extras.getImportantForAccessibility()!=android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)
                        jump[0]=true;
                    if(!reversed[0] && f>.22f){
                        reversed[0]=true;
                        deckSwitch.performClick();
                        try{if(Math.abs((float)field(settings,"dockFraction")-f)>.01f)jump[0]=true;}
                        catch(Exception e){throw new IllegalStateException(e);}
                    }
                }
                if(Math.abs(sorting.getTop()-base[0]-visibleHeight)>1)jump[0]=true;
                return true;
            };
            ui(()->{base[0]=sorting.getTop();settings.getViewTreeObserver().addOnPreDrawListener(frame);
                require(deckSwitch.performClick(),"enable from actual switch");return null;});
            try{
                await(()->reversed[0] && !choice.isShown() && !custom.isShown(),"mid-flight reversal and collapsed layout");
                require(middle[0] && !jump[0],"shared frame geometry and accessible hidden descendants");
            }finally{
                ui(()->{settings.getViewTreeObserver().removeOnPreDrawListener(frame);return null;});
                result.putString("motionFrames",phases.toString());
            }
            require(scroll.getScrollY()==initial[0],"setting scroll held steady");
            tapNamed(settings,"固定自定义歌单");
            await(()->choice.isShown() && custom.isEnabled() && extras.getImportantForAccessibility()==android.view.View.IMPORTANT_FOR_ACCESSIBILITY_AUTO,"open rows interactive");
            ui(()->{
                for(String title:new String[]{"选择歌单"}){
                    android.widget.TextView label=(android.widget.TextView)named(extras,title);
                    require(label.getLayout()!=null && label.getLayout().getEllipsisCount(0)==0,"full label at available width: "+title);
                }
                return null;
            });
            result.putBoolean("labelsFitWithoutEllipsis",true);
            snapshot51("dock59-style");
            tapNamed(settings,"选择歌单");tapNamed(sheetRoot(),"✓  我喜欢");
            require(named(settings,"歌单页平台标志")==null && named(settings,"歌单页 Dock 栏")==null,
                    "UI no longer includes either old row");
            boolean rail=(boolean)method(cls,"sideRail").invoke(activity);
            android.view.ViewGroup dock=(android.view.ViewGroup)field(activity,"dock");
            android.view.View tabs=rail?(android.view.View)field(dock,"primary"):dock;
            String logo="歌单页平台标志";
            ui(()->{
                prefs.edit().putBoolean("dockPlaylistNavigation",false).putBoolean("dockPlaylistLogo",false)
                    .putInt("hideDockPort",4).putInt("hideDockLand",4).putBoolean("flowingHeader",false).commit();
                method(cls,"drawerSettings",int.class).invoke(activity,5);return null;
            });
            await(()->named(settings,logo)!=null && named(settings,logo).isShown(),"moved option visible in Cloud & badges");
            ui(()->{
                scroll.scrollTo(0,((android.view.ViewGroup)scroll.getChildAt(0)).getHeight());
                return null;
            });
            Thread.sleep(300);
            snapshot51("dock59-cloud-setting");
            ui(()->{method(cls,"closeSettings").invoke(activity);return null;});
            await(()->tabs.isShown(),"browse dock available");
            tapNamed(tabs,"我喜欢");checkDockChrome(false,false,true);
            tapNamed(tabs,"发现");
            await(()->(int)field(activity,"page")==1 && !(boolean)method(cls,"onDockPlaylist").invoke(activity),
                    "old false preference does not block direct switching");
            tapNamed(tabs,"我的");
            ui(()->{method(cls,"openList",long.class,boolean.class).invoke(activity,0L,false);return null;});
            await(()->((android.view.View)field(activity,"goBack")).isShown() && !dock.isShown(),"ordinary playlist retains its navigation preference");
            long code=getTargetContext().getPackageManager().getPackageInfo(getTargetContext().getPackageName(),0).getLongVersionCode();
            boolean ordinaryEnabled=code>=20762 && (prefs.getInt("frostAreas",511)&128)!=0;
            require((boolean)field(field(activity,"header"),"frosted")==ordinaryEnabled,"ordinary playlist honors its independent scope");
            ui(()->{activity.onBackPressed();method(cls,"drawerSettings",int.class).invoke(activity,5);return null;});
            tapNamed(settings,logo);
            require(prefs.getBoolean("dockPlaylistLogo",false),"stored Logo toggle updated by relocated row");
            require(Objects.equals(before.get("songMark"),prefs.getAll().get("songMark"))
                    && Objects.equals(before.get("playlistMark"),prefs.getAll().get("playlistMark")),"badge preferences independent");
            ui(()->{method(cls,"closeSettings").invoke(activity);return null;});
            await(()->tabs.isShown(),"dock after cloud settings");
            tapNamed(tabs,"我喜欢");checkDockChrome(false,true,true);
            Object finder=field(activity,"finder");
            ui(()->{((android.view.View)field(activity,"headerSearch")).performClick();return null;});
            await(()->(boolean)method(finder.getClass(),"open").invoke(finder),"custom search opens");
            ui(()->{activity.onBackPressed();return null;});
            await(()->!(boolean)method(finder.getClass(),"open").invoke(finder),"search closes without leaving custom root");
            checkDockChrome(false,true,true);
            tapNamed(tabs,"首页");
            checkFrostFixtures59(result,tabs);
            result.putBoolean("migratedAndSwitchable",true);
            result.putBoolean("relocatedAndIndependent",true);
        }finally{
            putBack(prefs,before,"dockPlaylist","dockTarget","dockTitle","dockOrder","launchTab","animationMode","dockPlaylistLogo","dockPlaylistNavigation",
                    "flowingHeader","hideDockPort","hideDockLand","appearance");
            putBack(catalog,oldLists,"bookmarks");
        }
    }
    @SuppressWarnings("unchecked")
    private void checkFrostFixtures59(Bundle result,android.view.View tabs)throws Exception{
        Class<?> cls=activity.getClass();
        Object playlists=field(activity,"playlists"), catalog=field(activity,"discover");
        Class<?> track=loader.loadClass(context.getPackageName()+".Track");
        Object first=fixture(track,8_999_759_001L,"QA 59 High contrast artwork",3000);
        String uri=field(first,"uri").toString();
        android.database.sqlite.SQLiteDatabase db=qaDb();
        ArrayList<Long> ids=new ArrayList<>();
        ArrayList<Object> cloud=new ArrayList<>();
        final long base=8_999_759_001L;
        Object library=field(service,"db");
        long list=-1;
        try{
            db.beginTransaction();
            try{
                for(int i=0;i<24;i++){
                    long id=base+i;ids.add(id);
                    db.execSQL("INSERT INTO tracks(id, uri, title, artist, album, duration) VALUES (?, ?, ?, ?, ?, ?)",
                            new Object[]{id,uri+"#"+i,"边缘模糊测试  ◉  "+i,"QA high contrast","",3000});
                    Object online=savedFixture(track,8_959_100L+i);
                    if(seamRun61)method(track,"membership",boolean.class).invoke(online,true);
                    cloud.add(online);
                }
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            list=(long)method(library.getClass(),"writePlaylist",long.class,String.class,List.class,boolean.class)
                    .invoke(library,-1L,"QA59 扫屏歌单",ids,false);
            final long localId=list;
            method(service.getClass(),"refresh",Runnable.class).invoke(service,(Runnable)null);
            await(()->method(service.getClass(),"playlist",long.class).invoke(service,localId)!=null,"local Frost fixture indexed");
            Object dockPrefs=field(activity,"dockPrefs");
            Method target=method(dockPrefs.getClass(),"target",String.class,String.class), refresh=method(cls,"refreshDock"),
                   open=method(cls,"openDockPlaylist");
            Class<?> mode=loader.loadClass(context.getPackageName()+".AppearanceMode");
            Method appearance=method(cls,"appearance",mode);
            Object old=field(activity,"appearance");
            try{
                ui(()->{
                    target.invoke(dockPrefs,"local:"+localId,"QA59 扫屏歌单");
                    refresh.invoke(activity);appearance.invoke(activity,mode.getEnumConstants()[1]);return null;
                });
                tapNamed(tabs,"QA59 扫屏歌单");
                checkDockChrome(false,true,true);
                checkFrost59((android.view.View)field(activity,"header"),(android.widget.ListView)field(activity,"songs"),"local-light",result);
                ui(()->{appearance.invoke(activity,mode.getEnumConstants()[2]);return null;});
                checkFrost59((android.view.View)field(activity,"header"),(android.widget.ListView)field(activity,"songs"),"local-dark",result);
                Object p=method(cls,"platform").invoke(activity);
                Object source=p.getClass().getEnumConstants()[0];
                Class<?> info=loader.loadClass(context.getPackageName()+".CloudMusic$Playlist");
                Constructor<?> ctor=info.getDeclaredConstructor(p.getClass(),long.class,String.class,String.class);
                ctor.setAccessible(true);
                final long fixtureCloudId=seamRun61?8_899_956_121L:8_995_959L;
                Object entry=ctor.newInstance(source,fixtureCloudId,"QA59 云端扫屏","");
                if(seamRun61){
                    Class<?> type=loader.loadClass(context.getPackageName()+".PinnedCache$Scope");
                    Constructor<?> scopeCtor=type.getDeclaredConstructor(p.getClass(),long.class);
                    scopeCtor.setAccessible(true);
                    Object scope=scopeCtor.newInstance(source,fixtureCloudId);
                    Object cache=field(catalog,"pinnedCache");
                    int revision=(int)method(cache.getClass(),"epoch",type).invoke(cache,scope);
                    require((boolean)method(cache.getClass(),"write",type,int.class,List.class)
                            .invoke(cache,scope,revision,cloud),"deterministic pinned cache");
                    Class<?> pin=loader.loadClass(context.getPackageName()+".DiscoverView$PinnedSource");
                    Object fixtureSource=java.lang.reflect.Proxy.newProxyInstance(loader,new Class[]{pin},(obj,m,args)->cloud);
                    ui(()->{setField(catalog,"pinSource",fixtureSource);return null;});
                }
                ui(()->{
                    ((List<Object>)field(playlists,"bookmarks")).add(entry);
                    ((android.util.LruCache<String,List<?>>)field(catalog,"pages")).put("list:"+source+":"+fixtureCloudId,cloud);
                    target.invoke(dockPrefs,"cloud:"+source+":"+fixtureCloudId,"QA59 云端扫屏");refresh.invoke(activity);return null;
                });
                tapNamed(tabs,"QA59 云端扫屏");
                checkDockChrome(true,true,true);
                checkFrost59((android.view.View)field(catalog,"header"),(android.widget.ListView)field(catalog,"list"),"cloud-dark",result);
                if(seamRun61){
                    ui(()->{appearance.invoke(activity,mode.getEnumConstants()[1]);return null;});
                    checkFrost59((android.view.View)field(catalog,"header"),(android.widget.ListView)field(catalog,"list"),"cloud-light",result);
                }
                tapNamed(tabs,"首页");
            }finally{ui(()->{appearance.invoke(activity,old);return null;});}
        }finally{
            if(list>0)db.delete("playlists","id=?",new String[]{Long.toString(list)});
            db.delete("tracks","id BETWEEN ? AND ?",new String[]{Long.toString(base),Long.toString(base+23)});
            new File(((Uri)field(first,"uri")).getPath()).delete();
        }
    }
    private boolean seamRun61;
    private void seam61(android.view.View header,android.widget.ListView list,String label,Bundle result)throws Exception{
        await(()->list.isShown() && list.getCount()>=15 && (boolean)field(header,"frosted"),"fixture loaded");
        float dp=header.getResources().getDisplayMetrics().density;
        int[] positions={25,42,25};
        for(int i=0;i<3;i++){
            int offset=Math.round(positions[i]*dp);
            if(i>0){
                int delta=offset-Math.round(positions[i-1]*dp);
                int from=ui(()->list.getChildAt(0).getTop());
                ui(()->{list.smoothScrollBy(delta,180);return null;});
                Thread.sleep(270);
                int moved=ui(()->list.getChildAt(0).getTop())-from;
                require(delta*moved<0,"live scroll changed in the expected direction");
                result.putString(label+"-motion-"+i,delta+"/"+moved);
            }
            // Allow exact sub-pixel registration across different APKs even
            // when the live scroll animation rounds by one device pixel.
            ui(()->{list.setVerticalScrollBarEnabled(false);list.setSelectionFromTop(4,-offset);return null;});
            await(()->list.getFirstVisiblePosition()==4 && list.getChildAt(0).getTop()<-5,"fixture scrolled");
            Thread.sleep(450);
            final boolean cloud=label.startsWith("cloud");
            final int size=144;
            final android.graphics.Bitmap synth=android.graphics.Bitmap.createBitmap(size,size,android.graphics.Bitmap.Config.ARGB_8888);
            final int[] pixels=new int[size*size];
            for(int y=0;y<size;y++)for(int x=0;x<size;x++){
                int ray=((x*7/size)&1)*45;
                int hill=y>(92+8*Math.sin(x*.057))?35:0;
                pixels[y*size+x]=android.graphics.Color.rgb(196+(x*52/size)-hill,28+ray+(y*30/size),105+(x*85/size)-hill);
            }
            synth.setPixels(pixels,0,size,0,0,size,size);
            final android.graphics.drawable.BitmapDrawable paint=new android.graphics.drawable.BitmapDrawable(list.getResources(),synth);
            final int[] g=new int[6];
            final java.util.IdentityHashMap<android.widget.ImageView,android.graphics.drawable.Drawable> savedInk=new java.util.IdentityHashMap<>();
            final java.util.IdentityHashMap<android.widget.ImageView,android.graphics.drawable.Drawable> savedImage=new java.util.IdentityHashMap<>();
            final java.util.IdentityHashMap<android.widget.ImageView,android.graphics.drawable.BitmapDrawable> testImage=new java.util.IdentityHashMap<>();
            final android.view.ViewTreeObserver.OnPreDrawListener fixture=()->{
                if(list.getFirstVisiblePosition()!=4 || list.getChildCount()==0)return true;
                try{
                    android.view.View row=list.getChildAt(0);
                    if(!cloud)row=(android.view.View)field(row,"face");
                    android.widget.ImageView art=(android.widget.ImageView)field(row,cloud?"art":"artView");
                    if(!savedInk.containsKey(art)){
                        savedInk.put(art,art.getForeground());
                        savedImage.put(art,art.getDrawable());
                        testImage.put(art,new android.graphics.drawable.BitmapDrawable(list.getResources(),synth));
                    }
                    if(art.getDrawable()!=testImage.get(art)){art.setImageDrawable(testImage.get(art));header.invalidate();}
                    if(art.getForeground()!=paint){art.setForeground(paint);header.invalidate();}
                    android.widget.TextView name=(android.widget.TextView)field(row,"name");
                    if(!"Glimmer / Seam reference".contentEquals(name.getText()))name.setText("Glimmer / Seam reference");
                    int[] a=new int[2],h=new int[2],v=new int[2];
                    art.getLocationOnScreen(a);header.getLocationOnScreen(h);list.getLocationOnScreen(v);
                    g[0]=a[0];g[1]=a[1];g[2]=art.getWidth();g[3]=art.getHeight();
                    g[4]=h[1]+header.getHeight();g[5]=v[1]+list.getListPaddingTop();
                }catch(Exception e){throw new IllegalStateException("native seam fixture",e);}
                return true;
            };
            ui(()->{list.getViewTreeObserver().addOnPreDrawListener(fixture);fixture.onPreDraw();header.invalidate();return null;});
            android.graphics.Bitmap img;
            try{
                Thread.sleep(280);
                img=getUiAutomation().takeScreenshot();
                // Rendering may lag the UI thread after changing route or appearance.
                // Accept only a frame whose physical pixels show the intended artwork.
                for(int draw=0;cloud && draw<12;draw++){
                    int rgb=img.getPixel(g[0]+g[2]/2,Math.max(g[1]+g[3]/3,g[5]+4));
                    if((rgb>>16&255)>170 && (rgb&255)>100 && (rgb>>8&255)<125)break;
                    img.recycle();
                    Thread.sleep(100);
                    ui(()->{fixture.onPreDraw();header.invalidate();return null;});
                    img=getUiAutomation().takeScreenshot();
                }
            }finally{
                ui(()->{
                    list.getViewTreeObserver().removeOnPreDrawListener(fixture);
                    for(Map.Entry<android.widget.ImageView,android.graphics.drawable.Drawable> e:savedInk.entrySet()){
                        e.getKey().setForeground(e.getValue());
                        e.getKey().setImageDrawable(savedImage.get(e.getKey()));
                    }
                    return null;
                });
            }
            try{
                int x0=g[0]+g[2]/4,x1=g[0]+3*g[2]/4,edge=g[4];
                int sum=0,n=0;
                for(int x=x0;x<x1;x++)for(int d=1;d<=3;d++){
                    int up=img.getPixel(x,edge-d),down=img.getPixel(x,edge+d-1);
                    sum+=Math.abs((up>>16&255)-(down>>16&255))+Math.abs((up>>8&255)-(down>>8&255))+Math.abs((up&255)-(down&255));n+=3;
                }
                int mad=sum*100/Math.max(1,n);
                int actual=img.getPixel(g[0]+g[2]/2,Math.max(g[1]+g[3]/3,g[5]+4));
                long code=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
                result.putString(label+"-"+i,Arrays.toString(g)+" MADx100="+mad);
                BitmapSave(img,img.getWidth(),img.getHeight(),"seam61-"+code+"-"+label+"-"+i);
                if(cloud)require((actual>>16&255)>170 && (actual&255)>100 && (actual>>8&255)<125,
                        "the real sharp row contains intended magenta artwork "+label+" "+Arrays.toString(g)
                        +" rgb="+Integer.toHexString(actual));
                if(code>=20761){
                    if(label.startsWith("cloud")){
                        require(g[4]==g[5] && g[1]+5<edge && g[1]+g[3]>edge+5,
                                "cover really crosses the shared boundary "+label+" "+Arrays.toString(g));
                        require(mad<1200,"continuous native artwork at boundary "+label+" "+Arrays.toString(g)+" "+mad);
                    }else{
                        require(g[5]>g[4] && g[1]>g[4] && mad<1200,
                                "separate controls keep their real gap "+label+" "+Arrays.toString(g)+" "+mad);
                    }
                }
            }finally{img.recycle();}
        }
    }
    private void checkFrost59(android.view.View header,android.widget.ListView list,String label,Bundle result)throws Exception{
        if(seamRun61){seam61(header,list,label,result);return;}
        await(()->list.isShown() && list.getCount()>=15 && (boolean)field(header,"frosted"),"long test playlist and enabled frost "+label);
        int clip=Math.min(header.getHeight()-6,Math.round(43*header.getResources().getDisplayMetrics().density));
        Method set=method(header.getClass(),"setFrosted",boolean.class);
        boolean scrollbar=list.isVerticalScrollBarEnabled();
        ui(()->{list.setVerticalScrollBarEnabled(false);list.setSelectionFromTop(4,-clip);return null;});
        await(()->list.getFirstVisiblePosition()==4 && list.getChildCount()>0 && list.getChildAt(0).getTop()<-8,
                "partly clipped song "+label);
        // Let synthetic cover artwork and themed cover tint settle on both axes.
        Thread.sleep(1400);
        final int[] loc=new int[2];
        ui(()->{header.getLocationOnScreen(loc);set.invoke(header,false);return null;});
        Thread.sleep(220);
        android.graphics.Bitmap clear=getUiAutomation().takeScreenshot();
        ui(()->{set.invoke(header,true);return null;});
        Thread.sleep(330);
        android.graphics.Bitmap blur=getUiAutomation().takeScreenshot();
        try{
            require(clear!=null && blur!=null,"compositor images available");
            Object hw=field(header,"hardware");
            require(hw!=null && !((boolean)field(header,"hardwareUnavailable")) && field(hw,"progressive")!=null,
                    "hardware progressive blur used on Android 15 "+label);
            int width=clear.getWidth(),height=clear.getHeight(),changed=0,out=0,maxDiff=0;
            int[] neutral=new int[width],effect=new int[width];
            long code=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
            int endY=loc[1]+header.getHeight();
            if(code>=20802 && ui(()->screenY208(list))==endY)
                endY+=Math.round(24*header.getResources().getDisplayMetrics().density);
            for(int y=code>=20802?0:Math.max(0,loc[1]-6);y<height-48;y++){
                clear.getPixels(neutral,0,width,0,y,width,1);
                blur.getPixels(effect,0,width,0,y,width,1);
                for(int x=0;x<width;x++){
                    int n=neutral[x],v=effect[x];
                    int d=Math.abs((n&255)-(v&255))+Math.abs((n>>8&255)-(v>>8&255))+Math.abs((n>>16&255)-(v>>16&255));
                    if(d<=5)continue;
                    if(y>=loc[1] && y<loc[1]+header.getHeight() && x>=loc[0] && x<loc[0]+header.getWidth()){
                        changed++;maxDiff=Math.max(maxDiff,d);
                    }else if(code<20802 || y>=endY || x<loc[0] || x>=loc[0]+header.getWidth())out++;
                }
            }
            result.putString(label+"Bounds",Arrays.toString(loc)+" "+header.getWidth()+"x"+header.getHeight()
                    +" inside="+changed+" outside="+out+" maxDiff="+maxDiff);
            BitmapSave(clear,clear.getWidth(),clear.getHeight(),"dock59-"+label+"-clear");
            BitmapSave(blur,blur.getWidth(),blur.getHeight(),"dock59-"+label+"-frost");
            require(changed>15 && maxDiff>12 && out==0,"frost visible in toolbar and confined to allowed band "+label);
        }finally{
            if(clear!=null)clear.recycle();if(blur!=null)blur.recycle();
            ui(()->{list.setVerticalScrollBarEnabled(scrollbar);return null;});
        }
    }
    private void checkFrostArea62(Object owner,String barName,Object viewport,boolean enabled)throws Exception{
        await(()->{
            Object bar=field(owner,barName);
            return field(bar,"viewport")==viewport && ((boolean)field(bar,"frosted"))==enabled;
        },"right frost viewport/mask "+barName+" "+enabled);
    }
    private void checkBrowseFrost62(String entry,int bit,Object owner,String barName,Object viewport,
                                   SharedPreferences prefs,int mask)throws Exception{
        Class<?> cls=activity.getClass();
        ui(()->{method(cls,entry).invoke(activity);return null;});
        checkFrostArea62(owner,barName,viewport,(mask&bit)!=0);
        ui(()->{
            prefs.edit().putInt("frostAreas",mask^bit).commit();
            method(cls,"refreshFrostedHeaders").invoke(activity);return null;
        });
        checkFrostArea62(owner,barName,viewport,(mask&bit)==0);
        ui(()->{prefs.edit().putInt("frostAreas",mask).commit();method(cls,"refreshFrostedHeaders").invoke(activity);return null;});
    }
    private void frostAreas62(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> prior=prefs.getAll();
        prefs.edit().remove("frostAreas").putInt("launchTab",0).putBoolean("dockPlaylist",true)
                .putString("dockTarget","local:0").putString("dockTitle","我喜欢").commit();
        try{
            bindAndLaunch();
            Class<?> cls=activity.getClass();
            android.view.View settings=(android.view.View)field(activity,"settings");
            android.widget.ScrollView scroll=(android.widget.ScrollView)field(settings,"scroll");
            android.view.ViewGroup content=(android.view.ViewGroup)field(settings,"content");
            ui(()->{method(cls,"drawerSettings",int.class).invoke(activity,4);return null;});
            await(()->named(content,"顶栏渐进模糊 · 可多选")!=null,"settings frost section rendered");
            android.view.View heading=named(content,"顶栏渐进模糊 · 可多选");
            android.view.View group=content.getChildAt(content.indexOfChild(heading)+1);
            String[] labels={"设置","首页","发现","个人","固定","搜索","普通歌单","曲库与历史","下载记录"};
            int mask=511;
            for(String name:labels)require(named(group,name).isSelected(),"all scopes default selected");
            checkFrostArea62(settings,"header",scroll,true);
            for(int i=0;i<labels.length;i++){
                tapNamed(group,labels[i]);mask^=1<<i;
                require(prefs.getInt("frostAreas",-1)==mask,"independent disable "+labels[i]);
                for(int j=0;j<labels.length;j++)require(named(group,labels[j]).isSelected()==((mask&(1<<j))!=0),"check state follows bit");
            }
            checkFrostArea62(settings,"header",scroll,false);
            for(int i:new int[]{0,1,3,4,5,7,8}){
                tapNamed(group,labels[i]);mask|=1<<i;
                require(prefs.getInt("frostAreas",-1)==mask,"independent enable "+labels[i]);
            }
            checkFrostArea62(settings,"header",scroll,true);
            ui(()->{method(cls,"closeSettings").invoke(activity);return null;});
            Object discover=field(activity,"discover"),songs=field(activity,"songs");
            Object dl=field(activity,"downloadPage");
            checkBrowseFrost62("restoreDailyHome",2,activity,"header",field(activity,"home"),prefs,mask);
            checkBrowseFrost62("openPlaylists",8,activity,"header",field(activity,"playlists"),prefs,mask);
            checkBrowseFrost62("openDiscover",4,discover,"header",field(discover,"list"),prefs,mask);
            checkBrowseFrost62("openLibrary",128,activity,"header",songs,prefs,mask);
            checkBrowseFrost62("downloadHistory",256,activity,"header",method(dl.getClass(),"scrollList").invoke(dl),prefs,mask);
            checkBrowseFrost62("openDockPlaylist",16,activity,"header",songs,prefs,mask);
            ui(()->{method(cls,"openList",long.class,boolean.class).invoke(activity,0L,false);return null;});
            checkFrostArea62(activity,"header",songs,(mask&128)!=0); // ordinary favourites use library, not Dock policy
            ui(()->{
                prefs.edit().putInt("frostAreas",maskForLibraryOff62(prefs)).commit();
                method(cls,"refreshFrostedHeaders").invoke(activity);return null;
            });
            checkFrostArea62(activity,"header",songs,false);
            final int saved=mask;
            ui(()->{
                prefs.edit().putInt("frostAreas",saved).commit();
                method(cls,"restoreDailyHome").invoke(activity);
                ((android.view.View)field(activity,"headerSearch")).performClick();return null;
            });
            Object finder=field(activity,"finder");
            await(()->(boolean)method(finder.getClass(),"open").invoke(finder),"real search overlay opens");
            // The overlay samples the same still-frosted page from the first frame.
            checkFrostArea62(activity,"header",field(activity,"home"),true);
            ui(()->{activity.onBackPressed();return null;});
            await(()->!(boolean)method(finder.getClass(),"open").invoke(finder),"overlay closes");
            checkFrostArea62(activity,"header",field(activity,"home"),true);
            ui(()->{method(cls,"runSearch",String.class,boolean.class).invoke(activity,"QA seam",true);return null;});
            checkFrostArea62(activity,"searchBar",songs,true);
            checkBrowseFrost62("restoreDailyHome",2,activity,"header",field(activity,"home"),prefs,saved);
            boolean landscape=activity.getResources().getConfiguration().orientation==2;
            turn38(!landscape);
            require(prefs.getInt("frostAreas",-1)==saved,"scope bits persist through activity recreation");
            turn38(landscape);
            require(prefs.getInt("frostAreas",-1)==saved,"scope bits persist on reverse rotation");
            result.putInt("areasToggled",9);
            result.putBoolean("independentRouting",true);
            result.putBoolean("searchOverlayRecovery",true);
            result.putBoolean("preservedAfterRotation",true);
        }finally{putBack(prefs,prior,"frostAreas","launchTab","dockPlaylist","dockTarget","dockTitle");}
    }
    private void frostTablet62(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> old=prefs.getAll();
        prefs.edit().putInt("launchTab",0).putInt("animationMode",0).putInt("frostAreas",511)
                .putBoolean("dockPlaylist",true).putBoolean("dockPlaylistLogo",true)
                .putInt("hideDockLand",0).putInt("hideDockPort",0)
                .putBoolean("flowingHeader",false).putBoolean("playlistBackground",false)
                .putString("dockTarget","local:0").putString("dockTitle","我喜欢").commit();
        try{
            bindAndLaunch();
            android.content.res.Configuration c=activity.getResources().getConfiguration();
            require(c.smallestScreenWidthDp>=600,"actual tablet-side application configuration");
            result.putString("tabletLayout",c.screenWidthDp+"x"+c.screenHeightDp+"dp");
            Object tray=field(activity,"dock");
            android.view.View tabs=(boolean)method(activity.getClass(),"sideRail").invoke(activity)?
                    (android.view.View)field(tray,"primary"):(android.view.View)tray;
            seamRun61=true;
            checkFrostFixtures59(result,tabs);
            result.putBoolean("pinnedTabletChromeAndSeams",true);
        }finally{
            seamRun61=false;
            putBack(prefs,old,"launchTab","animationMode","frostAreas","dockPlaylist","dockPlaylistLogo",
                    "dockTarget","dockTitle","flowingHeader","playlistBackground","hideDockPort","hideDockLand","appearance");
        }
    }
    private static final String[] MIGRATION_KEYS64={"launchTab","dockPlaylist","dockTarget","dockTitle","dockPlaylistNavigation","shrinkPausedCover"};
    private static final long MIGRATION_TRACK64=8_999_765_764L;
    private static final String MIGRATION_NAME64="QA signed upgrade 57-64";
    private void migrationSeed57(Bundle result)throws Exception{
        bindAndLaunch();
        long code=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
        require(code==20757,"seed must run on signed .57");
        SharedPreferences sound=context.getSharedPreferences("sound",0), guard=context.getSharedPreferences("qa_signed_migration_57_64",0);
        require(!guard.contains("state"),"previous migration fixture must be cleaned first");
        Map<String,?> prior=sound.getAll();
        org.json.JSONObject state=new org.json.JSONObject();
        for(String key:MIGRATION_KEYS64)if(prior.containsKey(key))state.put(key,prior.get(key));
        android.database.sqlite.SQLiteDatabase d=qaDb();
        Class<?> track=loader.loadClass(context.getPackageName()+".Track");
        Uri uri=(Uri)field(fixture(track,MIGRATION_TRACK64,MIGRATION_NAME64,2300),"uri");
        long playlist=-1;
        boolean seeded=false;
        try{
            d.execSQL("INSERT INTO tracks(id,uri,title,artist,album,duration) VALUES(?,?,?,?,?,?)",
                    new Object[]{MIGRATION_TRACK64,uri.toString(),MIGRATION_NAME64,"QA signed upgrade","",2300});
            Object source=field(service,"db");
            playlist=(long)method(source.getClass(),"writePlaylist",long.class,String.class,List.class,boolean.class)
                    .invoke(source,-1L,MIGRATION_NAME64,Collections.singletonList(MIGRATION_TRACK64),false);
            require(playlist>0,"native fixture playlist persisted");
            require(guard.edit().putString("state",state.toString()).putLong("playlist",playlist)
                    .putString("uri",uri.toString()).commit(),"restoration checkpoint persisted");
            require(sound.edit().putInt("launchTab",3).putBoolean("dockPlaylist",true)
                    .putString("dockTarget","local:"+playlist).putString("dockTitle",MIGRATION_NAME64).commit(),"native startup preferences seeded");
            seeded=true;
            result.putLong("migrationPlaylist",playlist);
            result.putLong("migrationTrack",MIGRATION_TRACK64);
            result.putBoolean("migrationPausePrefOriginallyAbsent",!prior.containsKey("shrinkPausedCover"));
        }finally{
            if(!seeded){
                if(playlist>0)d.delete("playlists","id=?",new String[]{Long.toString(playlist)});
                d.delete("tracks","id=?",new String[]{Long.toString(MIGRATION_TRACK64)});
                new File(uri.getPath()).delete();
                putBack(sound,prior,MIGRATION_KEYS64);guard.edit().clear().commit();
            }
        }
    }
    private void migrationRead64(Bundle result)throws Exception{
        bindAndLaunch();
        long code=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
        require(code==20764,"read must run on signed .64");
        SharedPreferences sound=context.getSharedPreferences("sound",0), guard=context.getSharedPreferences("qa_signed_migration_57_64",0);
        String saved=guard.getString("state",null), path=guard.getString("uri",null);
        long id=guard.getLong("playlist",-1);
        require(saved!=null && path!=null && id>0 && "file".equals(Uri.parse(path).getScheme()),"matching .57 migration checkpoint exists");
        org.json.JSONObject prior=new org.json.JSONObject(saved);
        android.database.sqlite.SQLiteDatabase d=qaDb();
        boolean owned=false;
        try(android.database.Cursor row=d.rawQuery("SELECT title,uri,duration FROM tracks WHERE id=?",new String[]{Long.toString(MIGRATION_TRACK64)})){
            require(row.moveToFirst() && MIGRATION_NAME64.equals(row.getString(0)) && path.equals(row.getString(1))
                    && row.getLong(2)==2300 && new File(Uri.parse(path).getPath()).isFile(),"same native .57 track row and private WAV preserved");
            owned=true;
        }finally{
            if(!owned)result.putBoolean("migrationGuardRetained",true);
        }
        try{
            require(sound.getInt("launchTab",-1)==3 && sound.getBoolean("dockPlaylist",false)
                    && ("local:"+id).equals(sound.getString("dockTarget",""))
                    && MIGRATION_NAME64.equals(sound.getString("dockTitle","")),"original .57 startup route preserved");
            require(prior.has("dockPlaylistNavigation")==sound.contains("dockPlaylistNavigation")
                    && (!prior.has("dockPlaylistNavigation") || prior.getBoolean("dockPlaylistNavigation")
                        ==sound.getBoolean("dockPlaylistNavigation",true)),"legacy navigation preference not manufactured by QA");
            if(!prior.has("shrinkPausedCover")){
                require(!sound.contains("shrinkPausedCover") && !sound.getBoolean("shrinkPausedCover",false),"new pause-cover preference defaults off without a migrated setting");
                result.putBoolean("migrationPauseDefaultOff",true);
            }
            checkDockChrome(false,sound.getBoolean("dockPlaylistLogo",true),true);
            Object playlist=method(service.getClass(),"playlist",long.class).invoke(service,id);
            require(playlist!=null && ((List<?>)field(playlist,"ids")).contains(MIGRATION_TRACK64),"same native playlist membership survived upgrade");
            android.widget.ListView list=(android.widget.ListView)field(activity,"songs");
            await(()->list.isShown() && list.getCount()==1,"same fixture opened via fixed startup route");
            result.putLong("migrationPlaylist",id);result.putLong("migrationTrack",MIGRATION_TRACK64);
            result.putBoolean("migrationSigned57To64DataAndStartup",true);
        }finally{
            d.delete("playlists","id=? AND name=?",new String[]{Long.toString(id),MIGRATION_NAME64});
            d.delete("tracks","id=? AND title=? AND uri=?",new String[]{Long.toString(MIGRATION_TRACK64),MIGRATION_NAME64,path});
            new File(Uri.parse(path).getPath()).delete();
            Map<String,Object> restore=new HashMap<>();
            for(String key:MIGRATION_KEYS64)if(prior.has(key))restore.put(key,prior.get(key));
            putBack(sound,restore,MIGRATION_KEYS64);
            guard.edit().clear().commit();
        }
    }
    private void songCover64(Bundle result)throws Exception{
        bindAndLaunch();
        String pkg=context.getPackageName();
        Class<?> cls=loader.loadClass(pkg+".SongCovers");
        Class<?> type=loader.loadClass(pkg+".Track");
        Constructor<?> ctor=cls.getDeclaredConstructor(activity.getClass());ctor.setAccessible(true);
        Object covers=ctor.newInstance(activity);
        Object a=fixture(type,8_999_764_003L,"cover race A",1800),
               b=fixture(type,8_999_764_003L,"cover race B",1800);
        ExecutorService disk=(ExecutorService)field(covers,"disk");
        CountDownLatch holding=new CountDownLatch(1),blocked=new CountDownLatch(1);
        disk.execute(()->{blocked.countDown();try{holding.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}});
        require(blocked.await(3,TimeUnit.SECONDS),"no real disk/network completion can race the controlled fixture");
        final android.graphics.Bitmap[] images={android.graphics.Bitmap.createBitmap(12,12,android.graphics.Bitmap.Config.ARGB_8888),
                               android.graphics.Bitmap.createBitmap(12,12,android.graphics.Bitmap.Config.ARGB_8888)};
        images[0].eraseColor(0xffed247a);images[1].eraseColor(0xff00839c);
        try{
            ui(()->{
                Method bind=method(cls,"bind",android.widget.ImageView.class,type);
                android.widget.ImageView recycled=new android.widget.ImageView(activity),
                        keeper=new android.widget.ImageView(activity), second=new android.widget.ImageView(activity);
                recycled.setImageBitmap(images[1]);
                Map<?,?> pending=(Map<?,?>)field(covers,"pending"),bindings=(Map<?,?>)field(covers,"bindings");
                bind.invoke(covers,recycled,a);
                require(recycled.getDrawable()!=null && !(recycled.getDrawable() instanceof android.graphics.drawable.BitmapDrawable),
                        "recycled first row immediately gets its placeholder");
                bind.invoke(covers,keeper,a);
                Object keyA=bindings.get(recycled),jobA=pending.get(keyA);
                require(keyA.equals(bindings.get(keeper)) && pending.size()==1 && jobA!=null
                        && ((Set<?>)field(jobA,"targets")).size()==2,"same key deduplicates two live image views");
                bind.invoke(covers,recycled,b);
                bind.invoke(covers,second,b);
                Object keyB=bindings.get(recycled),jobB=pending.get(keyB);
                require(!keyA.equals(keyB)&&keyB.equals(bindings.get(second))&&pending.size()==2
                        && ((Set<?>)field(jobA,"targets")).size()==1 && ((Set<?>)field(jobB,"targets")).size()==2
                        && !(recycled.getDrawable() instanceof android.graphics.drawable.BitmapDrawable),
                        "same id with different underlying URI is newly placeholder bound and isolated");
                Method finish=method(jobA.getClass(),"finish",android.graphics.Bitmap.class,boolean.class);
                finish.invoke(jobA,images[0],false);
                require(((android.graphics.drawable.BitmapDrawable)keeper.getDrawable()).getBitmap()==images[0]
                        && !(recycled.getDrawable() instanceof android.graphics.drawable.BitmapDrawable),
                        "late A reaches only the interested row, never the recycled B row");
                finish.invoke(jobB,images[1],false);
                require(((android.graphics.drawable.BitmapDrawable)recycled.getDrawable()).getBitmap()==images[1]
                        && ((android.graphics.drawable.BitmapDrawable)second.getDrawable()).getBitmap()==images[1]
                        && pending.isEmpty(),"current B draws on both views and clears jobs");
                return null;
            });
            result.putBoolean("cover64PlaceholderDifferentSourceLateReplyAndDedup",true);
        }finally{
            ui(()->{method(cls,"close").invoke(covers);return null;});
            holding.countDown();
            for(Object t:new Object[]{a,b})new File(((Uri)field(t,"uri")).getPath()).delete();
        }
    }
    private boolean discoverMotionRun64;
    private boolean discoverRetireRun65;
    private boolean discoverFlingRun65;
    private boolean discoverGestureRun66;
    private boolean discoverColdGestureRun66;
    private boolean discoverCornerRun67;
    private boolean discoverReturnMotionRun67;
    private boolean discoverHeldCornerRun67;
    private boolean discoverTopGestureRun66;
    @SuppressWarnings("unchecked")
    private void discoverPortraitSeam64(Bundle result)throws Exception{
        SharedPreferences p=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> old=p.getAll();
        p.edit().putInt("launchTab",0).putInt("animationMode",0).putInt("frostAreas",511)
                .putBoolean("flowingHeader",false).putBoolean("recommend",false).putBoolean("playlistBackground",false).commit();
        try{
            bindAndLaunch();
            if(activity.getResources().getConfiguration().orientation!=1)turn38(false);
            android.content.res.Configuration cfg=activity.getResources().getConfiguration();
            require(discoverGestureRun66 || cfg.orientation==1 && cfg.screenWidthDp>=312 && cfg.screenWidthDp<=430,"compact portrait geometry");
            long code=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
            result.putString("seam64Viewport",cfg.screenWidthDp+"x"+cfg.screenHeightDp+"dp code="+code);
            Class<?> cls=activity.getClass(), track=loader.loadClass(context.getPackageName()+".Track");
            Object discover=field(activity,"discover");
            android.widget.ListView list=(android.widget.ListView)field(discover,"list");
            android.view.View toolbar=(android.view.View)field(discover,"header");
            ArrayList<Object> tracks=new ArrayList<>();
            for(int i=0;i<26;i++){
                Object t=savedFixture(track,7_649_800L+i);
                if(discoverColdGestureRun66){
                    String url="https://qa.invalid/discover-cold-v66/"+i;
                    setField(t,"artworkUrl",url);setField(t,"title","冷启动 Cold "+i);
                    Class<?> store=loader.loadClass(context.getPackageName()+".CoverStore");
                    Field memory=store.getDeclaredField("MEMORY");memory.setAccessible(true);
                    android.util.LruCache<String,android.graphics.Bitmap> covers=(android.util.LruCache<String,android.graphics.Bitmap>)memory.get(null);
                    android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(64,64,android.graphics.Bitmap.Config.ARGB_8888);
                    int[] colors={0xfff01981,0xff43cdb9,0xff633bea,0xfffe9a2b};
                    int[] pixels=new int[4096];
                    int color=colors[i%4];
                    for(int y=0;y<64;y++)for(int x=0;x<64;x++){
                        int line=(x/8+y/13)%2==0?0:0x00101010;
                        pixels[y*64+x]=(x>9&&x<13)?0xfffafeee:color^line;
                    }
                    image.setPixels(pixels,0,64,0,0,64,64);
                    covers.put("768:"+url,image);covers.put("256:"+url,image);
                }
                method(track,"membership",boolean.class).invoke(t,true);tracks.add(t);
            }
            ui(()->{
                ((android.util.LruCache<String,List<?>>)field(discover,"pages")).put("feed:0",tracks);
                method(cls,"openDiscover").invoke(activity);
                method(discover.getClass(),"reload",boolean.class).invoke(discover,false);
                list.setVerticalScrollBarEnabled(false);return null;
            });
            await(()->toolbar.isShown() && list.isShown() && list.getCount()>=25 && (boolean)field(toolbar,"frosted"),"native portrait Discover feed");
            if(discoverTopGestureRun66){discoverTopGesture66(toolbar,list,code,result);return;}
            if(discoverReturnMotionRun67){discoverReturnMotion67(toolbar,list,code,result);return;}
            if(discoverHeldCornerRun67){discoverHeldCorner67(toolbar,list,code,result);return;}
            if(discoverRetireRun65){discoverRetire65(toolbar,list,code,result);return;}
            int[] indices=discoverMotionRun64?new int[]{4}:new int[]{4,4,5,4};
            int[] clips={25,42,25,25};
            for(int i=0;i<indices.length;i++){
                int row=indices[i],clip=Math.round(clips[i]*list.getResources().getDisplayMetrics().density);
                ui(()->{list.setSelectionFromTop(row,-clip);return null;});
                await(()->list.getFirstVisiblePosition()==row && Math.abs(list.getChildAt(0).getTop()+clip)<=2,"exact held join position");
                discoverFrame64(toolbar,list,code,i,row,result);
            }
        }finally{putBack(p,old,"frostAreas","launchTab","animationMode","flowingHeader","recommend","playlistBackground");}
    }
    private void discoverRetire65(android.view.View bar,android.widget.ListView list,long code,Bundle result)throws Exception{
        float density=list.getResources().getDisplayMetrics().density;
        final Map<Integer,android.graphics.drawable.BitmapDrawable> artByPosition=new HashMap<>();
        final Map<android.widget.ImageView,android.graphics.drawable.Drawable> originals=new java.util.IdentityHashMap<>();
        final int[] colors={0xfff01981,0xff43cdb9,0xff633bea,0xfffe9a2b};
        android.view.ViewTreeObserver.OnPreDrawListener decorate=()->{
            for(int i=0;i<list.getChildCount();i++){
                android.view.View row=list.getChildAt(i);
                if(!row.getClass().getSimpleName().equals("SongRow"))continue;
                int index=list.getFirstVisiblePosition()+i;
                try{
                    android.widget.ImageView art=(android.widget.ImageView)field(row,"art");
                    if(!originals.containsKey(art))originals.put(art,art.getForeground());
                    android.graphics.drawable.BitmapDrawable overlay=artByPosition.get(index);
                    if(overlay==null){
                        android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(64,64,android.graphics.Bitmap.Config.ARGB_8888);
                        int base=colors[index%4];
                        int[] pixels=new int[4096];
                        for(int y=0;y<64;y++)for(int x=0;x<64;x++){
                            int d=(int)(12*Math.sin(x*.31)+9*Math.cos(y*.28)) + ((x/7+y/11)%2)*12-10;
                            pixels[y*64+x]=android.graphics.Color.rgb(
                                    Math.max(0,Math.min(255,(base>>16&255)+d)),Math.max(0,Math.min(255,(base>>8&255)+d)),
                                    Math.max(0,Math.min(255,(base&255)+d)));
                        }
                        b.setPixels(pixels,0,64,0,0,64,64);
                        overlay=new android.graphics.drawable.BitmapDrawable(list.getResources(),b);
                        artByPosition.put(index,overlay);
                    }
                    if(art.getForeground()!=overlay){art.setForeground(overlay);bar.invalidate();}
                }catch(Exception e){throw new IllegalStateException("decorate native Discover SongRow",e);}
            }
            return true;
        };
        int[] approach={22,10,6,4,3,3,3,3,4,5,3,4,4,4,6,18,54,0,0,-6,-6,-12,-28,-44,-6,0};
        List<String> trajectory=new ArrayList<>();
        boolean crossover=false,reentry=false;
        int lostAt=-1,predecessor=-1,previous=-1;
        boolean beforeVisible=false;
        ui(()->{
            list.setSelectionFromTop(4,discoverColdGestureRun66?-Math.round(30*density):0);
            if(!discoverColdGestureRun66)list.getViewTreeObserver().addOnPreDrawListener(decorate);
            return null;
        });
        try{
            await(()->list.getFirstVisiblePosition()==4 && list.getChildCount()>0,"native Discover runway");
            Thread.sleep(370);
            if(discoverFlingRun65){discoverFling65(list,code,result);return;}
            if(discoverGestureRun66){discoverGesture66(bar,list,code,result);return;}
            for(int i=0;i<approach.length;i++){
                int step=Math.round(approach[i]*density);
                if(step!=0)ui(()->{list.scrollListBy(step);return null;});
                Thread.sleep(i==13||i==14?150:45);
                int[] q=ui(()->{
                    int[] h=new int[2],a=new int[2];bar.getLocationOnScreen(h);
                    android.view.View first=list.getChildAt(0);
                    android.widget.ImageView art=(android.widget.ImageView)field(first,"art");
                    art.getLocationOnScreen(a);
                    android.widget.ImageView next=(android.widget.ImageView)field(list.getChildAt(1),"art");
                    int[] witness=new int[2];next.getLocationOnScreen(witness);
                    return new int[]{list.getFirstVisiblePosition(),first.getTop(),h[0],h[1],bar.getWidth(),
                            bar.getHeight(),a[0],a[1],art.getWidth(),art.getHeight(),witness[0]+next.getWidth()/2,witness[1]};
                });
                int retired=q[0]-1;
                android.graphics.Bitmap frame=null;
                int seenY=-1,attempts=0,expected=colors[(q[0]+1)%4];
                long sampledAt=android.os.SystemClock.uptimeMillis();
                for(;attempts<9;attempts++){
                    if(frame!=null)frame.recycle();
                    frame=getUiAutomation().takeScreenshot();
                    if(frame!=null){
                        seenY=retireWitness65(frame,q[10],q[11],expected);
                        if(seenY>=0 && Math.abs(seenY-q[11])<=2)break;
                    }
                    Thread.sleep(65);
                }
                if(frame==null || seenY<0 || Math.abs(seenY-q[11])>2){
                    if(frame!=null)frame.recycle();
                    throw new AssertionError("compositor did not show expected native second row at "+Arrays.toString(q)+" seen="+seenY);
                }
                int[] area=new int[4];
                try{
                    int start=q[6]+q[8]/5,end=q[6]+q[8]*4/5;
                    for(int y=q[3]+Math.round(.28f*q[5]);y<q[3]+q[5]-3;y++)for(int x=start;x<end;x++){
                        int c=frame.getPixel(x,y),r=c>>16&255,g=c>>8&255,b=c&255;
                        if(r-g>40 && b-g>25 && r-b>20)area[0]++;
                        else if(g-r>27 && b-r>21)area[1]++;
                        else if(b-r>32 && b-g>37)area[2]++;
                        else if(r-b>64 && r-g>33)area[3]++;
                    }
                    BitmapSave(frame,frame.getWidth(),frame.getHeight(),"discover-retire65-"+code+"-"+i);
                }finally{frame.recycle();}
                if(previous>=0 && q[0]>previous)crossover=true;
                boolean inMatchedRun=step>=0 && q[0]==previous && retired==predecessor;
                int hits=area[Math.floorMod(retired,4)];
                if(!inMatchedRun){lostAt=-1;beforeVisible=false;}
                if(inMatchedRun && beforeVisible && hits<12 && lostAt<0)lostAt=i;
                if(inMatchedRun && lostAt>=0 && hits>45)reentry=true;
                if(hits>45)beforeVisible=true;
                String state="step="+step+" geom="+Arrays.toString(q)+" retired="+retired+
                        " paletteHits="+Arrays.toString(area)+" predecessorHits="+hits
                        +" witnessY="+seenY+" attempts="+(attempts+1)+" sampleMs="+(android.os.SystemClock.uptimeMillis()-sampledAt);
                result.putString(String.format(Locale.ROOT,"retire65-%02d",i),state);
                trajectory.add(state);
                previous=q[0];predecessor=retired;
            }
            result.putInt("retire65Frames",approach.length);
            result.putBoolean("retire65FirstRowAdvanced",crossover);
            result.putBoolean("retire65PossibleAbruptReentry",reentry);
            result.putString("retire65Method","ListView.scrollListBy incremental forward, fast advance, held frames and reverse / physical compositor captures");
            require(crossover,"native row retirement actually crossed firstVisiblePosition");
        }finally{
            ui(()->{
                list.getViewTreeObserver().removeOnPreDrawListener(decorate);
                for(Map.Entry<android.widget.ImageView,android.graphics.drawable.Drawable> item:originals.entrySet())
                    item.getKey().setForeground(item.getValue());
                return null;
            });
        }
    }
    private void discoverTopGesture66(android.view.View bar,android.widget.ListView list,long code,Bundle result)throws Exception{
        final float density=list.getResources().getDisplayMetrics().density;
        final int count=ui(list::getCount);
        final Object firstSong=ui(()->list.getItemAtPosition(list.getHeaderViewsCount()));
        require(firstSong!=null,"native top first song identity");
        ui(()->{list.setSelectionFromTop(0,0);return null;});
        await(()->list.getChildCount()>0 && list.getFirstVisiblePosition()==0 && list.getChildAt(0).getTop()==0,
                "exact Discover top before gesture");
        Thread.sleep(360);
        final int[] box=ui(()->{int[] v=new int[2],h=new int[2];list.getLocationOnScreen(v);bar.getLocationOnScreen(h);
            return new int[]{v[0],v[1],list.getWidth(),list.getHeight(),h[0],h[1],bar.getWidth(),bar.getHeight()};});
        String prefix="gesture66-"+code+"-top-";
        snapshot51(prefix+"anchor");
        final float x=box[0]+box[2]*.55f, y=box[1]+box[3]*.65f;
        final long down=android.os.SystemClock.uptimeMillis();
        int mid;
        sendMotion66(down,x,y,MotionEvent.ACTION_DOWN,false);
        try{
            sendMotion66(down,x,y-10*density,MotionEvent.ACTION_MOVE,false);
            for(int d=14;d<=30;d+=4){
                Thread.sleep(23);sendMotion66(down,x,y-d*density,MotionEvent.ACTION_MOVE);
            }
            await(()->list.getFirstVisiblePosition()==0 && list.getChildAt(0).getTop()<0,"actual small upward scroll, header still first");
            mid=ui(()->list.getChildAt(0).getTop());
            require(mid>=-Math.round(34*density),"small gesture stays near top");
            snapshot51(prefix+"up");
            for(int d=26;d>=0;d=Math.max(-1,d-4)){
                Thread.sleep(23);sendMotion66(down,x,y-d*density,MotionEvent.ACTION_MOVE);
            }
            sendMotion66(down,x,y,MotionEvent.ACTION_MOVE);
        }finally{sendMotion66(down,x,y,MotionEvent.ACTION_UP);}
        await(()->list.getChildCount()>0 && list.getFirstVisiblePosition()==0 && list.getChildAt(0).getTop()==0,
                "same real drag reversed to exact top");
        Thread.sleep(450);
        require(ui(()->list.isShown() && bar.isShown() && list.getCount()==count
                && list.getItemAtPosition(list.getHeaderViewsCount())==firstSong
                && list.getFirstVisiblePosition()==0 && list.getChildAt(0).getTop()==0),
                "reversal keeps original feed, first song and top position; no selection/replacement");
        snapshot51(prefix+"settled");
        java.io.File captures=context.getExternalFilesDir("accept38");
        android.graphics.Bitmap before=android.graphics.BitmapFactory.decodeFile(new java.io.File(captures,prefix+"anchor.png").getPath());
        android.graphics.Bitmap after=android.graphics.BitmapFactory.decodeFile(new java.io.File(captures,prefix+"settled.png").getPath());
        require(before!=null && after!=null,"physical top frames readable");
        int changed=0, checked=0;
        try{
            // Keep status and system bars out; sample only the real header footprint.
            for(int yy=box[5]+Math.max(0,box[7]/6);yy<box[5]+box[7];yy+=2)
                for(int xx=box[4];xx<box[4]+box[6];xx+=3){
                    int a=before.getPixel(xx,yy), b=after.getPixel(xx,yy);
                    if(Math.max(Math.abs((a>>16&255)-(b>>16&255)),
                        Math.max(Math.abs((a>>8&255)-(b>>8&255)),Math.abs((a&255)-(b&255))))>12)changed++;
                    checked++;
                }
        }finally{before.recycle();after.recycle();}
        result.putString("gesture66Top","0/0>0/"+mid+">0/0 same-first-song=true headerChanged="+changed+"/"+checked);
        require(checked>0 && changed*200<checked,"returned header has no material stale artwork or text");
    }
    private void discoverHeldCorner67(android.view.View bar,android.widget.ListView list,long code,Bundle result)throws Exception{
        float dp=list.getResources().getDisplayMetrics().density;
        int anchor=-Math.round(30*dp);
        ui(()->{list.setSelectionFromTop(4,anchor);return null;});
        await(()->list.getChildCount()>1 && list.getFirstVisiblePosition()==4 && list.getChildAt(0).getTop()==anchor
                && list.getAlpha()>.999f,"native held-gesture anchor");
        Thread.sleep(370);
        int[] vp=ui(()->{
            int[] l=new int[2],b=new int[2];list.getLocationOnScreen(l);bar.getLocationOnScreen(b);
            return new int[]{l[0],l[1],list.getWidth(),list.getHeight(),b[0],b[1],bar.getWidth(),bar.getHeight()};
        });
        final String prefix="heldCorner67-"+code+"-";
        float x=vp[0]+vp[2]*.55f,y=vp[1]+vp[3]*.35f;
        int moved=Math.round(10*dp);
        long down=android.os.SystemClock.uptimeMillis();
        sendMotion66(down,x,y,MotionEvent.ACTION_DOWN,false);
        try{
            sendMotion66(down,x,y+moved,MotionEvent.ACTION_MOVE,false);
            int[] q=heldCornerState67(list,vp);
            for(int i=0;i<44 && q[0]==4 && q[1]<-2;i++){
                // While far from the seam, take a bounded step; near it use single physical pixels.
                int step=Math.max(1,Math.min(Math.round(5*dp),(-q[1]-2)/2));
                moved+=step;
                sendMotion66(down,x,y+moved,MotionEvent.ACTION_MOVE);
                Thread.sleep(45);
                q=heldCornerState67(list,vp);
            }
            require(q[0]==4&&q[1]>=-2&&q[1]<=0,"same touch remains at last pre-attachment native pixel "+Arrays.toString(q));
            Thread.sleep(270);
            int[] before=heldCornerState67(list,vp);
            snapshot51(prefix+"late-unmounted");
            require(Arrays.equals(before,heldCornerState67(list,vp)),"physical pre-attachment screenshot position held during capture");
            for(int i=0;i<4;i++){
                moved+=Math.round(4*dp);
                sendMotion66(down,x,y+moved,MotionEvent.ACTION_MOVE);
                Thread.sleep(65);
            }
            await(()->list.getFirstVisiblePosition()==3,"same real finger advances and native predecessor attaches");
            Thread.sleep(190);
            int[] just=heldCornerState67(list,vp);
            snapshot51(prefix+"near-mounted");
            require(Arrays.equals(just,heldCornerState67(list,vp)),"physical early attached screenshot bracket fixed");
            for(int i=0;i<5;i++){
                moved+=Math.round(8*dp);
                sendMotion66(down,x,y+moved,MotionEvent.ACTION_MOVE);
                Thread.sleep(45);
            }
            Thread.sleep(290);
            int[] nativeArt=heldCornerState67(list,vp);
            snapshot51(prefix+"mounted");
            require(nativeArt[0]==3&&Arrays.equals(nativeArt,heldCornerState67(list,vp)),
                    "same native mounted row and position through capture");
            result.putString("heldCorner67Viewport",Arrays.toString(vp));
            result.putString("heldCorner67Before",Arrays.toString(before));
            result.putString("heldCorner67Near",Arrays.toString(just));
            result.putString("heldCorner67Mounted",Arrays.toString(nativeArt));
            result.putString("heldCorner67Method","one actual DOWN and incremental MOVEs then UP, separate physical held screenshot brackets, initial synthetic scroll anchor only");
        }finally{sendMotion66(down,x,y+moved,MotionEvent.ACTION_UP);}
    }
    private int[] heldCornerState67(android.widget.ListView list,int[] viewport)throws Exception{
        return ui(()->{
            int p=list.getFirstVisiblePosition();
            android.view.View row=list.getChildAt(0);
            int[] at=new int[2];android.view.View thumb=(android.view.View)field(row,"art");thumb.getLocationOnScreen(at);
            // If p3 is not yet attached, derive its bottom from its successor's exact y and
            // verified gapless equal-height native row pitch; art remains at the matching x.
            return new int[]{p,row.getTop(),at[0],at[1]-(p==4?row.getHeight():0),thumb.getWidth(),thumb.getHeight(),row.getHeight()};
        });
    }
    private void discoverReturnMotion67(android.view.View bar,android.widget.ListView list,long code,Bundle result)throws Exception{
        final float dp=list.getResources().getDisplayMetrics().density;
        final int offset=-Math.round(4*dp);
        final android.view.View[] tabs=(android.view.View[])field(activity,"destinations");
        final android.view.View title=(android.view.View)method(field(activity,"discover").getClass(),"heading")
                .invoke(field(activity,"discover"));
        ui(()->{list.setSelectionFromTop(4,offset);return null;});
        await(()->list.getChildCount()>0&&list.getFirstVisiblePosition()==4&&list.getChildAt(0).getTop()==offset
                &&list.getAlpha()>.999f&&tabs[0].isShown()&&tabs[1].isSelected(),"settled cold p4 anchor with visible Dock");
        Thread.sleep(380);
        final String prefix="return67-"+code+"-";
        snapshot51(prefix+"anchor");
        tapDock67(tabs[0]);
        await(()->tabs[0].isSelected()&&!list.isShown(),"go Home through actual touchscreen Dock");
        Thread.sleep(420);
        final List<String> trace=new ArrayList<>();
        final long t0=android.os.SystemClock.uptimeMillis();
        android.view.ViewTreeObserver.OnPreDrawListener listener=()->{
            if(list.isShown() && trace.size()<400)
                trace.add((android.os.SystemClock.uptimeMillis()-t0)+":"+returnGeometry67(bar,list,title));
            return true;
        };
        ui(()->{bar.getViewTreeObserver().addOnPreDrawListener(listener);return null;});
        final List<android.graphics.Bitmap> shots=new ArrayList<>();
        final List<String> stamps=new ArrayList<>();
        try{
            tapDock67(tabs[1]);
            await(()->list.isShown()&&tabs[1].isSelected(),"return via actual Discover Dock item");
            for(int f=0;f<5;f++){
                String before=ui(()->returnGeometry67(bar,list,title));
                long t=android.os.SystemClock.uptimeMillis()-t0;
                android.graphics.Bitmap shot=getUiAutomation().takeScreenshot();
                shots.add(shot);
                stamps.add(t+":"+before+">"+ui(()->returnGeometry67(bar,list,title)));
                if(list.getAlpha()>.999f && f>=2)break;
            }
            await(()->list.getAlpha()>.999f&&Math.abs(list.getTranslationX())<.01f&&Math.abs(list.getTranslationY())<.01f
                    &&list.getChildCount()>0&&list.getFirstVisiblePosition()==4&&list.getChildAt(0).getTop()==offset,
                    "Discover return preserves exact native p4 offset through real Dock");
            Thread.sleep(190);
            snapshot51(prefix+"settled");
            result.putString("return67Anchor","position=4 offset="+offset+" final="+ui(()->returnGeometry67(bar,list,title)));
            result.putString("return67Predraw",ui(()->String.join(";",trace)));
            result.putString("return67CompositorBrackets",String.join(";",stamps));
            for(int i=0;i<shots.size();i++){
                android.graphics.Bitmap shot=shots.get(i);
                if(shot!=null)BitmapSave(shot,shot.getWidth(),shot.getHeight(),prefix+"frame-"+i);
            }
            require(ui(()->trace.stream().anyMatch(line->!line.contains("alpha=1.000,"))),
                    "genuine native Dock transition had transformed rendered frames");
        }finally{
            for(android.graphics.Bitmap shot:shots)if(shot!=null)shot.recycle();
            ui(()->{bar.getViewTreeObserver().removeOnPreDrawListener(listener);return null;});
        }
    }
    private void tapDock67(android.view.View button)throws Exception{
        int[] xy=ui(()->{int[] at=new int[2];button.getLocationOnScreen(at);
            return new int[]{at[0]+button.getWidth()/2,at[1]+button.getHeight()/2};});
        long down=android.os.SystemClock.uptimeMillis();
        sendMotion66(down,xy[0],xy[1],MotionEvent.ACTION_DOWN,false);
        sendMotion66(down,xy[0],xy[1],MotionEvent.ACTION_UP,false);
    }
    private String returnGeometry67(android.view.View bar,android.widget.ListView list,android.view.View title){
        int[] b=new int[2],v=new int[2],h=new int[2];
        bar.getLocationOnScreen(b);list.getLocationOnScreen(v);title.getLocationOnScreen(h);
        return String.format(Locale.ROOT,"p=%d/y=%d,alpha=%.3f,tx=%.2f,ty=%.2f,list=%d/%d,bar=%d/%d/%d/%d,title=%d/%d",
                list.getFirstVisiblePosition(),list.getChildCount()>0?list.getChildAt(0).getTop():0,list.getAlpha(),
                list.getTranslationX(),list.getTranslationY(),v[0],v[1],b[0],b[1],bar.getWidth(),bar.getHeight(),h[0],h[1]);
    }
    private void discoverGesture66(android.view.View bar,android.widget.ListView list,long code,Bundle result)throws Exception{
        final float density=list.getResources().getDisplayMetrics().density;
        int[] viewport=ui(()->{
            int[] v=new int[2],h=new int[2];list.getLocationOnScreen(v);bar.getLocationOnScreen(h);
            return new int[]{v[0],v[1],list.getWidth(),list.getHeight(),h[0],h[1],bar.getWidth(),bar.getHeight()};
        });
        result.putString("gesture66Geometry",Arrays.toString(viewport));
        final List<String> trace=new ArrayList<>();
        final long begin=android.os.SystemClock.uptimeMillis();
        int[] last={-1,Integer.MIN_VALUE};
        android.view.ViewTreeObserver.OnPreDrawListener listener=()->{
            if(list.getChildCount()==0)return true;
            int first=list.getFirstVisiblePosition(),top=list.getChildAt(0).getTop();
            if(trace.size()<1100&&(last[0]!=first||last[1]!=top)){
                trace.add((android.os.SystemClock.uptimeMillis()-begin)+":"+first+"/"+top);
                last[0]=first;last[1]=top;
            }
            return true;
        };
        ui(()->{list.getViewTreeObserver().addOnPreDrawListener(listener);return null;});
        try{
            if(discoverColdGestureRun66){
                int startY=ui(()->list.getChildAt(0).getTop());
                require(startY<0 && ui(list::getFirstVisiblePosition)==4,"restored cold anchor");
                snapshot51("gesture66-"+code+"-cold-anchor");
                if(discoverCornerRun67)cornerPreview67(bar,list,code,viewport,result);
                gestureLeg66(list,viewport,code,"cold-reverse",-Math.min((int)(83*density),viewport[3]/4),1150,8,result);
                require(ui(list::getFirstVisiblePosition)<=3,"first real drag exposes previously unattached predecessor");
                snapshot51("gesture66-"+code+"-cold-settled");
                if(discoverCornerRun67)cornerMounted67(list,code,viewport,result);
                result.putString("gesture66ColdAnchor","row=4 startY="+startY+" final="+ui(list::getFirstVisiblePosition));
                result.putString("gesture66ColdArtwork","native CoverStore memory slots seeded before navigation; no mounted overlay");
                result.putString("gesture66Predraw",ui(()->String.join(",",trace)));
                return;
            }
            gestureLeg66(list,viewport,code,"out",Math.min((int)(310*density),viewport[3]/2),950,7,result);
            int out=ui(list::getFirstVisiblePosition);
            gestureLeg66(list,viewport,code,"slow-reverse",-Math.min((int)(180*density),viewport[3]/3),1250,10,result);
            int slow=ui(list::getFirstVisiblePosition);
            gestureLeg66(list,viewport,code,"fast-reverse",-Math.min((int)(125*density),viewport[3]/4),225,5,result);
            gestureLeg66(list,viewport,code,"micro-out",Math.round(18*density),400,4,result);
            gestureLeg66(list,viewport,code,"micro-back",-Math.round(18*density),390,4,result);
            result.putString("gesture66NativeRows","out="+out+" slow="+slow+" final="+ui(list::getFirstVisiblePosition));
            result.putString("gesture66Predraw",ui(()->String.join(",",trace)));
            require(out>=7 && slow<out && ui(()->trace.size())>=16,"actual attached native rows advance and reverse");
        }finally{ui(()->{list.getViewTreeObserver().removeOnPreDrawListener(listener);return null;});}
    }
    private void cornerPreview67(android.view.View bar,android.widget.ListView list,long code,int[] viewport,Bundle result)throws Exception{
        int[] art=ui(()->{
            android.view.View first=list.getChildAt(0);
            android.view.View thumb=(android.view.View)field(first,"art");
            return new int[]{first.getTop(),first.getHeight(),thumb.getLeft(),thumb.getTop(),thumb.getWidth(),thumb.getHeight()};
        });
        result.putString("corner67PreviewGeometry",Arrays.toString(art));
        // Offscreen source ground truth, before any reverse touch could attach p3.
        Object rec=ui(()->{
            for(Object row:(Iterable<?>)field(bar,"previews"))
                if(((Number)field(row,"position")).intValue()==3)return row;
            return null;
        });
        require(rec!=null,"actual pre-attachment predecessor cached by frosted toolbar");
        Object source;
        try{source=field(rec,"picture");}catch(NoSuchFieldException e){source=null;}
        if(source instanceof android.graphics.Picture){
            android.graphics.Bitmap sample=android.graphics.Bitmap.createBitmap(viewport[2],art[1],android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas=new android.graphics.Canvas(sample);
            canvas.drawPicture((android.graphics.Picture)source);
            int[] corners=cornerPurples67(sample,art[2],art[3],art[4],art[5]);
            try{BitmapSave(sample,sample.getWidth(),sample.getHeight(),"corner67-"+code+"-preview-source");}
            finally{sample.recycle();}
            result.putString("corner67PreviewSource",Arrays.toString(corners));
        }else result.putString("corner67PreviewSource","not a software Picture");
        snapshot51("corner67-"+code+"-pre-attachment");
    }
    private int[] cornerPurples67(android.graphics.Bitmap image,int x,int y,int w,int h){
        int side=Math.max(2,Math.round(w*.07f)),left=0,right=0,body=0;
        for(int yy=1;yy<=side;yy++)for(int xx=1;xx<=side;xx++){
            if(purple67(image.getPixel(x+xx,y+h-1-yy)))left++;
            if(purple67(image.getPixel(x+w-1-xx,y+h-1-yy)))right++;
            if(purple67(image.getPixel(x+w/2+xx,y+h/2+yy)))body++;
        }
        return new int[]{left,right,body,side*side};
    }
    private void wideThumb67(Bundle result)throws Exception{
        bindAndLaunch();
        long code=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
        Class<?> track=loader.loadClass(context.getPackageName()+".Track");
        Class<?> toolbar=loader.loadClass(context.getPackageName()+".PlaylistHeader");
        Object song=savedFixture(track,7_649_899L);
        android.widget.FrameLayout root=(android.widget.FrameLayout)field(activity,"root");
        float dp=root.getResources().getDisplayMetrics().density;
        android.widget.ImageView thumb=ui(()->{
            android.widget.ImageView iv=(android.widget.ImageView)method(activity.getClass(),"image",int.class).invoke(activity,9);
            iv.setImageDrawable(new android.graphics.drawable.ColorDrawable(0xff633bea));
            android.widget.FrameLayout.LayoutParams box=new android.widget.FrameLayout.LayoutParams(1,1);
            box.leftMargin=Math.round(30*dp);box.topMargin=Math.round(176*dp);
            root.addView(iv,box);
            return iv;
        });
        try{
            for(int i=0;i<3;i++){
                boolean wide=i==1;
                ui(()->{setField(song,"video",wide);
                    method(activity.getClass(),"sizeThumbnail",android.widget.ImageView.class,track,int.class).invoke(activity,thumb,song,48);
                    return null;});
                int width=Math.round((wide?72:48)*dp),height=wide?Math.round(width*9f/16):width;
                await(()->thumb.getWidth()==width&&thumb.getHeight()==height,"native reused thumbnail dimensions");
                Thread.sleep(260);
                android.graphics.Picture src=ui(()->(android.graphics.Picture)method(toolbar,"record",android.view.View.class,
                        int.class,int.class).invoke(null,thumb,width,height));
                require(src!=null,"native Picture recording from actual cover ImageView");
                android.graphics.Bitmap pic=android.graphics.Bitmap.createBitmap(width,height,android.graphics.Bitmap.Config.ARGB_8888);
                int[] xy=ui(()->{int[] at=new int[2];thumb.getLocationOnScreen(at);return at;});
                android.graphics.Bitmap gpu=getUiAutomation().takeScreenshot();
                try{
                    new android.graphics.Canvas(pic).drawPicture(src);
                    int[] a=cornerPurples67(pic,0,0,width,height),b=cornerPurples67(gpu,xy[0],xy[1],width,height);
                    result.putString("wideThumb67-"+i,width+"x"+height+" source="+Arrays.toString(a)+" gpu="+Arrays.toString(b));
                    require(a[2]*2>=a[3]&&b[2]*2>=b[3],"source and live GPU keep filled center");
                    require((b[0]+b[1])*2<b[3]*3,"hardware reference is rounded after reuse");
                    if(code>=20767)require((a[0]+a[1])*2<a[3]*3 &&
                            Math.abs(a[0]+a[1]-b[0]-b[1])*3<=a[3],
                            "software contour matches native hardware shape after reuse");
                    BitmapSave(pic,width,height,"wideThumb67-"+code+"-"+i+"-picture");
                    android.graphics.Bitmap crop=android.graphics.Bitmap.createBitmap(gpu,xy[0],xy[1],width,height);
                    try{BitmapSave(crop,width,height,"wideThumb67-"+code+"-"+i+"-gpu");}
                    finally{crop.recycle();}
                }finally{gpu.recycle();pic.recycle();}
            }
        }finally{ui(()->{root.removeView(thumb);return null;});}
    }
    private boolean purple67(int c){
        int r=c>>16&255,g=c>>8&255,b=c&255;
        return (c>>>24)>128&&b-r>45&&b-g>52;
    }
    private void cornerMounted67(android.widget.ListView list,long code,int[] viewport,Bundle result)throws Exception{
        int[] art=ui(()->{
            int index=3-list.getFirstVisiblePosition();
            require(index>=0&&index<list.getChildCount(),"native predecessor has attached");
            android.view.View thumb=(android.view.View)field(list.getChildAt(index),"art");
            int[] at=new int[2];thumb.getLocationOnScreen(at);
            return new int[]{at[0],at[1],thumb.getWidth(),thumb.getHeight()};
        });
        require(art[1]+art[3]-Math.round(.07f*art[3])-1>viewport[1],"attached bottom corners clear toolbar");
        android.graphics.Bitmap image=getUiAutomation().takeScreenshot();
        try{
            int[] corners=cornerPurples67(image,art[0],art[1],art[2],art[3]);
            result.putString("corner67Mounted",Arrays.toString(corners)+" art="+Arrays.toString(art));
            require(corners[2]*2>=corners[3] && (corners[0]+corners[1])*5<corners[3]*4,
                    "same native purple cover has rounded bottom corners after mount");
            BitmapSave(image,image.getWidth(),image.getHeight(),"corner67-"+code+"-mounted");
        }finally{image.recycle();}
    }
    private void gestureLeg66(android.widget.ListView list,int[] box,long code,String name,int delta,int duration,int frames,Bundle result)throws Exception{
        long down=android.os.SystemClock.uptimeMillis();
        float x=box[0]+box[2]*.55f;
        float y=box[1]+box[3]*(delta>0?.76f:.23f);
        java.util.concurrent.atomic.AtomicReference<Throwable> error=new java.util.concurrent.atomic.AtomicReference<>();
        Thread inject=new Thread(()->{
            try{
                sendMotion66(down,x,y,MotionEvent.ACTION_DOWN,!discoverColdGestureRun66);
                if(discoverColdGestureRun66)
                    sendMotion66(down,x,y-Math.copySign(9*list.getResources().getDisplayMetrics().density,delta),
                            MotionEvent.ACTION_MOVE,false);
                int steps=Math.max(9,duration/18);
                for(int j=1;j<=steps;j++){
                    long wait=down+(long)duration*j/steps-android.os.SystemClock.uptimeMillis();
                    if(wait>0)Thread.sleep(wait);
                    if(discoverColdGestureRun66 && Math.abs(delta*j/(float)steps)<9*list.getResources().getDisplayMetrics().density)continue;
                    sendMotion66(down,x,y-delta*j/(float)steps,MotionEvent.ACTION_MOVE);
                }
                sendMotion66(down,x,y-delta,MotionEvent.ACTION_UP);
            }catch(Throwable e){error.set(e);}
        },"QA native Discover touch");
        inject.start();
        StringBuilder ticks=new StringBuilder();
        for(int f=0;f<frames;f++){
            long wait=down+(long)duration*(f+1)/(frames+1)-android.os.SystemClock.uptimeMillis();
            if(wait>0)Thread.sleep(wait);
            String before=ui(()->list.getFirstVisiblePosition()+"/"+(list.getChildCount()==0?0:list.getChildAt(0).getTop()));
            android.graphics.Bitmap shot=getUiAutomation().takeScreenshot();
            String after=ui(()->list.getFirstVisiblePosition()+"/"+(list.getChildCount()==0?0:list.getChildAt(0).getTop()));
            require(shot!=null,"physical gesture screenshot");
            try{BitmapSave(shot,shot.getWidth(),shot.getHeight(),"gesture66-"+code+"-"+name+"-"+f);}
            finally{shot.recycle();}
            if(ticks.length()>0)ticks.append(',');
            ticks.append(android.os.SystemClock.uptimeMillis()-down).append(':').append(before).append('>').append(after);
        }
        inject.join(2500);
        require(!inject.isAlive() && error.get()==null,"native touch injected: "+error.get());
        Thread.sleep(280);
        result.putString("gesture66-"+name,"deltaPx="+delta+" durationMs="+duration+" samples="+ticks);
    }
    private void sendMotion66(long down,float x,float y,int action){
        sendMotion66(down,x,y,action,true);
    }
    private void sendMotion66(long down,float x,float y,int action,boolean sync){
        MotionEvent e=MotionEvent.obtain(down,android.os.SystemClock.uptimeMillis(),action,x,y,0);
        e.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        try{require(getUiAutomation().injectInputEvent(e,sync),"touch accepted "+action);}
        finally{e.recycle();}
    }
    private void discoverFling65(android.widget.ListView list,long code,Bundle result)throws Exception{
        int velocity=Math.round(2400*list.getResources().getDisplayMetrics().density);
        long start=android.os.SystemClock.uptimeMillis();
        List<String> positions=new ArrayList<>();
        int[] last={-1,Integer.MIN_VALUE};
        android.view.ViewTreeObserver.OnPreDrawListener trace=()->{
            if(list.getChildCount()==0)return true;
            int first=list.getFirstVisiblePosition(),top=list.getChildAt(0).getTop();
            if(positions.size()<360 && (first!=last[0] || top!=last[1])){
                positions.add((android.os.SystemClock.uptimeMillis()-start)+":"+first+"/"+top);
                last[0]=first;last[1]=top;
            }
            return true;
        };
        try{
            ui(()->{list.getViewTreeObserver().addOnPreDrawListener(trace);list.fling(velocity);return null;});
            Thread.sleep(135);snapshot51("discover-fling65-"+code+"-forward");
            await(()->list.getFirstVisiblePosition()>=7,"native positive fling advances more than two rows");
            Thread.sleep(500);
            int turn=ui(list::getFirstVisiblePosition);
            ui(()->{list.fling(-velocity);return null;});
            Thread.sleep(135);snapshot51("discover-fling65-"+code+"-reverse");
            await(()->list.getFirstVisiblePosition()<=turn-3,"native reverse fling retreats more than two rows");
            Thread.sleep(500);snapshot51("discover-fling65-"+code+"-settled");
            result.putString("discover65Fling","velocityPxS="+velocity+" first=4 reverseAt="+turn+" final="+ui(list::getFirstVisiblePosition));
            result.putString("discover65FlingPredrawTrace",ui(()->String.join(",",positions)));
            require(ui(()->positions.size())>=8,"multiple actual native positions drawn");
        }finally{ui(()->{list.getViewTreeObserver().removeOnPreDrawListener(trace);return null;});}
    }
    private static int retireWitness65(android.graphics.Bitmap image,int x,int expectedY,int color){
        int red=color>>16&255,green=color>>8&255,blue=color&255;
        for(int y=Math.max(0,expectedY-12);y<Math.min(image.getHeight()-2,expectedY+13);y++){
            boolean matches=true;
            for(int dy=0;dy<3;dy++){
                int c=image.getPixel(x,y+dy),r=c>>16&255,g=c>>8&255,b=c&255;
                if(Math.abs((r-g)-(red-green))>16 || Math.abs((b-g)-(blue-green))>16
                        || Math.abs((r+g+b)-(red+green+blue))>90){matches=false;break;}
            }
            if(matches)return y;
        }
        return -1;
    }
    private void discoverFrame64(android.view.View bar,android.widget.ListView list,long code,int i,int index,Bundle result)throws Exception{
        android.graphics.Bitmap fixture=android.graphics.Bitmap.createBitmap(96,96,android.graphics.Bitmap.Config.ARGB_8888);
        int[] values=new int[96*96];
        int boundary=43;
        for(int y=0;y<96;y++)for(int x=0;x<96;x++){
            int dy=y/4;
            // One strong, fixed vertical edge and an independent smooth y signal.
            values[y*96+x]=x<boundary?android.graphics.Color.rgb(25+dy,158+dy,176):
                    android.graphics.Color.rgb(208+dy,(index==5?77:31)+dy,130+dy);
        }
        fixture.setPixels(values,0,96,0,0,96,96);
        android.graphics.drawable.BitmapDrawable overlay=new android.graphics.drawable.BitmapDrawable(list.getResources(),fixture);
        final android.view.View row=ui(()->list.getChildAt(0));
        final android.widget.ImageView art=(android.widget.ImageView)field(row,"art");
        final android.widget.TextView title=(android.widget.TextView)field(row,"name");
        final android.view.View more=(android.view.View)field(row,"external");
        final android.graphics.drawable.Drawable saved=ui(art::getForeground);
        final CharSequence oldTitle=ui(title::getText);
        int[] g=ui(()->{
            int[] h=new int[2],r=new int[2],v=new int[2],t=new int[2],m=new int[2];
            bar.getLocationOnScreen(h);art.getLocationOnScreen(r);list.getLocationOnScreen(v);
            title.getLocationOnScreen(t);more.getLocationOnScreen(m);
            require(h[1]+bar.getHeight()==v[1]+list.getListPaddingTop(),"Discover source touches original header");
            require(more.isShown() && more.isClickable() && title.isShown(),"native title and more button retained");
            art.setForeground(overlay);title.setText(index==5?"Aurora / 反向":"Glimmer / 封面边缘");
            bar.invalidate();
            return new int[]{h[0],h[1],bar.getWidth(),bar.getHeight(),r[0],r[1],art.getWidth(),art.getHeight(),t[0],t[1],m[0],m[1]};
        });
        android.graphics.Bitmap shot=null,clear=null,repeat=null;
        Method set=method(bar.getClass(),"setFrosted",boolean.class);
        try{
            int join=g[1]+g[3], xExpected=g[4]+Math.round(g[6]*boundary/96f);
            require(g[5]+6<join && g[5]+g[7]>join+7,"genuine art spanning toolbar and list");
            if(discoverMotionRun64)motionFrames64(bar,list,set,code,g,result);
            Thread.sleep(500);
            shot=discoverStable64(join,xExpected,Math.max(8,g[6]/4));
            Thread.sleep(140);
            repeat=discoverStable64(join,xExpected,Math.max(8,g[6]/4));
            ui(()->{set.invoke(bar,false);return null;});
            Thread.sleep(350);
            clear=discoverStable64(join,xExpected,Math.max(8,g[6]/4));
            int[] upper=new int[4],lower=new int[4];
            double rgb=0,expectedRgb=0;int n=0,stable=0,below=0;
            for(int k=0;k<4;k++){
                int yA=join-1-k,yB=join+k;
                upper[k]=discoverArtEdge64(shot,xExpected,yA,Math.max(8,g[6]/4));
                lower[k]=discoverArtEdge64(shot,xExpected,yB,Math.max(8,g[6]/4));
                int ya=Math.max(0,Math.min(95,(yA-g[5])*96/g[7]));
                int yb=Math.max(0,Math.min(95,(yB-g[5])*96/g[7]));
                expectedRgb+=2*(yb/4-ya/4)/3.0;
                for(int x=g[4]+g[6]/5;x<g[4]+4*g[6]/5;x++){
                    int a=shot.getPixel(x,yA),b=shot.getPixel(x,yB);
                    rgb+=rgb64(a,b);n++;
                    if(rgb64(a,repeat.getPixel(x,yA))>5)stable++;
                    if(rgb64(b,clear.getPixel(x,yB))>5)below++;
                }
            }
            double widthError=0;for(int k=0;k<4;k++){widthError+=Math.abs(upper[k]-lower[k]);}
            result.putString("discover64-"+i,String.format(Locale.ROOT,
                "row=%d geometry=%s expectedX=%d upper=%s lower=%s avgXShift=%.2f yJoinMAD=%.2f expectedSourceMAD=%.2f unstable=%d lowerChanged=%d",
                index,Arrays.toString(g),xExpected,Arrays.toString(upper),Arrays.toString(lower),widthError/4,rgb/n,expectedRgb/4,stable,below));
            BitmapSave(shot,shot.getWidth(),shot.getHeight(),"discover64-"+code+"-"+i+"-frost");
            BitmapSave(clear,clear.getWidth(),clear.getHeight(),"discover64-"+code+"-"+i+"-clear");
            require(list.getFirstVisiblePosition()==index && list.getChildAt(0)==row,"same native row/registration held during capture");
            for(int x:lower)require(Math.abs(x-xExpected)<=3,"actual sharp source edge matches deterministic artwork");
            require(stable<n/10+2 && below==0,"settled seam and unaffected sharp list");
            if(discoverMotionRun64 && code>=20764)
                require(widthError<=4 && rgb/n<12,"translation rest must recapture the registered cover without a scroll");
        }finally{
            if(shot!=null)shot.recycle();if(clear!=null)clear.recycle();if(repeat!=null)repeat.recycle();
            ui(()->{art.setForeground(saved);title.setText(oldTitle);set.invoke(bar,true);return null;});
        }
    }
    private void motionFrames64(android.view.View bar,android.widget.ListView list,Method set,long code,int[] g,Bundle result)throws Exception{
        float amount=26*list.getResources().getDisplayMetrics().density;
        android.graphics.Bitmap clear=null,moving=null,settled=null;
        try{
            ui(()->{
                list.animate().cancel();list.setTranslationX(amount);list.setAlpha(.65f);
                set.invoke(bar,false);return null;
            });
            Thread.sleep(300);clear=getUiAutomation().takeScreenshot();
            ui(()->{set.invoke(bar,true);bar.invalidate();return null;});
            Thread.sleep(360);moving=getUiAutomation().takeScreenshot();
            require(clear!=null && moving!=null,"actual translated compositor frames");
            int toolbarChanged=0,belowChanged=0,coverHits=0,join=g[1]+g[3];
            int x0=g[4]+Math.round(amount)+g[6]/4, x1=x0+g[6]/2;
            for(int y=g[1];y<join+8;y++)for(int x=g[0];x<g[0]+g[2];x++){
                int src=clear.getPixel(x,y),dst=moving.getPixel(x,y);
                if(rgb64(src,dst)>4){
                    if(y<join)toolbarChanged++;else belowChanged++;
                }
                if(y>=join && x>=x0 && x<x1){
                    int r=dst>>16&255,b=dst&255,gc=dst>>8&255;
                    if((r-gc>24 || gc-r>24) && b>65)coverHits++;
                }
            }
            result.putString("discover64Motion","geometry="+Arrays.toString(g)+" shift="+amount+
                    " alpha=.65 toolbarChanged="+toolbarChanged+" belowChanged="+belowChanged+" translatedSourceHits="+coverHits);
            BitmapSave(clear,clear.getWidth(),clear.getHeight(),"discover-motion64-"+code+"-moving-clear");
            BitmapSave(moving,moving.getWidth(),moving.getHeight(),"discover-motion64-"+code+"-moving-frost");
            require(belowChanged==0 && coverHits>(x1-x0)*3,"sharp translated cover present and stable in moving shot");
            if(code>=20764)require(toolbarChanged<24,"no stale painted row during movement");
            // Only change the real transform. Calling bar.invalidate/requestLayout
            // here would hide the exact exit bug, and no scrolling is involved.
            ui(()->{list.setTranslationX(0f);list.setAlpha(1f);return null;});
            Thread.sleep(350);settled=getUiAutomation().takeScreenshot();
            require(settled!=null,"physical frame after transform settled");
            BitmapSave(settled,settled.getWidth(),settled.getHeight(),"discover-motion64-"+code+"-settled");
        }finally{
            if(clear!=null)clear.recycle();if(moving!=null)moving.recycle();if(settled!=null)settled.recycle();
        }
    }
    private android.graphics.Bitmap discoverStable64(int join,int x,int range)throws Exception{
        for(int attempt=0;attempt<18;attempt++){
            android.graphics.Bitmap b=getUiAutomation().takeScreenshot();
            if(b!=null){
                if(Math.abs(discoverArtEdge64(b,x,join,range)-x)<=3 &&
                        Math.abs(discoverArtEdge64(b,x,join+2,range)-x)<=3){
                    int left=b.getPixel(x-6,join+2),right=b.getPixel(x+6,join+2);
                    if((left>>8&255)>(left>>16&255)+35 && (right>>16&255)>(right>>8&255)+35)return b;
                }
                b.recycle();
            }
            Thread.sleep(115);
        }
        throw new AssertionError("real sharp artwork was not present in the compositor capture");
    }
    private static int discoverArtEdge64(android.graphics.Bitmap b,int x,int y,int radius){
        double peak=Double.NEGATIVE_INFINITY;int best=x-radius;
        for(int c=x-radius;c<=x+radius;c++){
            int a=b.getPixel(c-1,y),z=b.getPixel(c,y);
            double score=((z>>16&255)-(a>>16&255))-((z>>8&255)-(a>>8&255));
            if(score>peak){peak=score;best=c;}
        }
        return best;
    }
    private static double rgb64(int a,int b){
        return (Math.abs((a>>16&255)-(b>>16&255))+Math.abs((a>>8&255)-(b>>8&255))+Math.abs((a&255)-(b&255)))/3.0;
    }
    @SuppressWarnings("unchecked")
    private void frostDetail63(Bundle result)throws Exception{
        SharedPreferences p=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> prior=p.getAll();
        p.edit().putInt("launchTab",0).putInt("animationMode",0).putInt("frostAreas",511)
                .putBoolean("flowingHeader",false).putBoolean("recommend",false).putBoolean("playlistBackground",false).commit();
        try{
            bindAndLaunch();
            String preferred=tabletEdges65?"landscape":arguments==null?"":arguments.getString("detailOrientation","");
            if(!preferred.isEmpty()){
                boolean land=preferred.equals("landscape");
                if((activity.getResources().getConfiguration().orientation==2)!=land)turn38(land);
            }
            Object d=field(activity,"discover");
            android.widget.ListView list=(android.widget.ListView)field(d,"list");
            android.view.View bar=(android.view.View)field(d,"header");
            Class<?> cls=activity.getClass(), item=loader.loadClass(context.getPackageName()+".Track");
            Object platform=method(cls,"platform").invoke(activity);
            Class<?> info=loader.loadClass(context.getPackageName()+".CloudMusic$Playlist");
            Constructor<?> ctor=info.getDeclaredConstructor(platform.getClass(),long.class,String.class,String.class);
            ctor.setAccessible(true);
            long id=7_639_031L;
            Object entry=ctor.newInstance(platform,id,"Detail fixture","");
            ArrayList<Object> fixtures=new ArrayList<>();
            for(int i=0;i<26;i++){
                Object t=savedFixture(item,7_639_100L+i);
                method(item,"membership",boolean.class).invoke(t,true);fixtures.add(t);
            }
            Object original=field(activity,"appearance");
            Method setMode=method(cls,"appearance",original.getClass());
            Method toggle=method(bar.getClass(),"setFrosted",boolean.class);
            long code=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
            android.content.res.Configuration cfg=activity.getResources().getConfiguration();
            result.putString("detailViewport",cfg.screenWidthDp+"x"+cfg.screenHeightDp+"dp orientation="+cfg.orientation+" code="+code);
            if(tabletEdges65)require(cfg.smallestScreenWidthDp>=600&&cfg.screenWidthDp>=1100,"wide true tablet profile for viewport edge probe");
            try{
                ui(()->{
                    android.util.LruCache<String,List<?>> pages=(android.util.LruCache<String,List<?>>)field(d,"pages");
                    if(feedEdges70){
                        pages.put("feed:"+field(d,"feed"),fixtures);
                        method(cls,"openDiscover").invoke(activity);
                    }else{
                        pages.put("list:"+platform+":"+id,fixtures);
                        method(cls,"openCollection",info).invoke(activity,entry);
                    }
                    list.setVerticalScrollBarEnabled(false);
                    return null;
                });
                await(()->bar.isShown() && list.getCount()>=25 && (boolean)field(bar,"frosted"),"native cloud playlist ready");
                for(int theme:new int[]{1,2}){
                    String label=theme==1?"light":"dark";
                    ui(()->{setMode.invoke(activity,original.getClass().getEnumConstants()[theme]);list.setSelectionFromTop(4,0);return null;});
                    await(()->list.getFirstVisiblePosition()==4 && list.getChildCount()>0 && list.getChildAt(0).getHeight()>20,"native song row laid out");
                    // Leave enough actual native row source behind the full toolbar
                    // even when desktop density makes the stock song row shorter.
                    int targetHeight=bar.getHeight()+16;
                    ui(()->{
                        android.view.View first=list.getChildAt(0);
                        if(first.getHeight()<targetHeight){
                            android.view.ViewGroup.LayoutParams params=first.getLayoutParams();
                            params.height=targetHeight;first.setLayoutParams(params);
                        }
                        return null;
                    });
                    await(()->list.getFirstVisiblePosition()==4 && list.getChildAt(0).getHeight()>=targetHeight,"native source covers upper band");
                    int rowh=ui(()->list.getChildAt(0).getHeight());
                    for(int i=0;i<3;i++){
                        int local=i==1?9:3;
                        int offset=-rowh+local;
                        ui(()->{list.setSelectionFromTop(4,offset);return null;});
                        await(()->list.getFirstVisiblePosition()==4 && Math.abs(list.getChildAt(0).getTop()-offset)<=2,"stable clipped row");
                        if(tabletEdges65){compareTabletEdges65(bar,list,toggle,label,result);break;}
                        detailFrame63(bar,list,toggle,code,label,i,result);
                    }
                }
            }finally{ui(()->{setMode.invoke(activity,original);return null;});}
        }finally{putBack(p,prior,"frostAreas","launchTab","animationMode","flowingHeader","recommend","playlistBackground","appearance");}
    }
    private boolean tabletEdges65,feedEdges70;
    private void compareTabletEdges65(android.view.View bar,android.widget.ListView list,Method toggle,
                                      String theme,Bundle result)throws Exception {
        final android.view.View row=ui(()->list.getChildAt(0));
        final android.graphics.drawable.Drawable previous=ui(row::getForeground);
        final int[] geo=ui(()->{
            int[] h=new int[2],v=new int[2],r=new int[2];
            bar.getLocationOnScreen(h);list.getLocationOnScreen(v);row.getLocationOnScreen(r);
            int left=Math.max(h[0],v[0]),right=Math.min(h[0]+bar.getWidth(),v[0]+list.getWidth());
            require(r[0]==left&&r[0]+row.getWidth()==right,"actual full-width native row is in shot");
            int rail=Math.round((int)method(activity.getClass(),"visibleRailWidth").invoke(activity)*bar.getResources().getDisplayMetrics().density);
            require(h[0]==rail && h[0]+bar.getWidth()==bar.getRootView().getWidth(),
                    "toolbar reaches rail and right edge "+Arrays.toString(h)+" width="+bar.getWidth()+" rail="+rail);
            require(h[0]<left && h[1]+bar.getHeight()==v[1],"toolbar vertically adjacent to list");
            require((left-h[0]>h[0]+bar.getWidth()-right+4)!=feedEdges70,"real inspector geometry");
            return new int[]{h[0],h[1],h[0]+bar.getWidth(),h[1]+bar.getHeight(),left,right};
        });
        android.graphics.Bitmap off=null,on=null;
        try{
            ui(()->{row.setForeground(new android.graphics.drawable.ColorDrawable(0xffff28c9));
                toggle.invoke(bar,false);bar.invalidate();return null;});
            Thread.sleep(430);
            off=getUiAutomation().takeScreenshot();
            ui(()->{toggle.invoke(bar,true);bar.invalidate();return null;});
            Thread.sleep(430);
            on=getUiAutomation().takeScreenshot();
            require(off!=null&&on!=null,"live GPU tablet compositor captures");
            int left=feedEdges70?geo[0]:geo[4],right=geo[2],mid=(left+right)/2;
            int sampleY=geo[1]+Math.round(.32f*(geo[3]-geo[1]));
            double dl=0,dr=0,dc=0;
            for(int y=sampleY-4;y<=sampleY+4;y++)for(int i=0;i<5;i++){
                dl+=rgb64(off.getPixel(left+1+i,y),on.getPixel(left+1+i,y));
                dr+=rgb64(off.getPixel(right-2-i,y),on.getPixel(right-2-i,y));
                dc+=rgb64(off.getPixel(mid-2+i,y),on.getPixel(mid-2+i,y));
            }
            require(dc/45>15,"opaque native row influences toolbar center");
            // Compare pure fixture contrast against the toolbar center at the same Y,
            // so theme contrast and vertical opacity gradients cancel out.
            double ratioL=dl/dc,ratioR=dr/dc;
            int outside=0,below=0;
            for(int y=geo[1];y<geo[3];y++)for(int x=0;x<off.getWidth();x++)
                if((x<left||x>=right)&&rgb64(off.getPixel(x,y),on.getPixel(x,y))>3)outside++;
            for(int y=geo[3];y<Math.min(geo[3]+4,off.getHeight());y++)for(int x=left;x<right;x++)
                if(rgb64(off.getPixel(x,y),on.getPixel(x,y))>3)below++;
            result.putString("tabletEdges65-"+theme,Arrays.toString(geo)+" near edges/center="+ratioL+","+ratioR+
                    " outside="+outside+" below="+below);
            BitmapSave(off,off.getWidth(),off.getHeight(),(feedEdges70?"feed-edges70-":"tablet-edges70-")+theme+"-off");
            BitmapSave(on,on.getWidth(),on.getHeight(),(feedEdges70?"feed-edges70-":"tablet-edges70-")+theme+"-on");
            require(ratioL>=.78&&ratioR>=.78,"frost must not visibly weaken at either edge of the actual pane");
            require(outside<16&&below<16,"rail, adjacent inspector and sharp list remain unchanged");
        }finally{
            ui(()->{row.setForeground(previous);bar.invalidate();return null;});
            if(off!=null)off.recycle();
            if(on!=null)on.recycle();
        }
    }
    private void detailFrame63(android.view.View bar,android.widget.ListView list,Method toggle,long code,String theme,int step,Bundle result)throws Exception{
        final boolean identity=arguments!=null && "true".equals(arguments.getString("identity63",""));
        final android.view.View row=ui(()->list.getChildAt(0));
        final android.graphics.drawable.Drawable saved=ui(row::getForeground);
        final int[] area=ui(()->{
            int[] h=new int[2],r=new int[2],v=new int[2];
            bar.getLocationOnScreen(h);row.getLocationOnScreen(r);list.getLocationOnScreen(v);
            int bottom=h[1]+bar.getHeight();
            require(bottom==v[1]+list.getListPaddingTop(),"real adjacent toolbar geometry");
            int start=Math.max(h[0]+bar.getWidth()/3,r[0]+row.getWidth()/3);
            int end=Math.min(h[0]+bar.getWidth()*2/3,r[0]+row.getWidth()*2/3);
            require(end-start>32,"measurement lane clear of left title and right icons");
            row.setForeground(new android.graphics.drawable.Drawable(){
                final android.graphics.Paint ink=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                @Override public void draw(android.graphics.Canvas c){
                    int a=start-r[0],b=end-r[0];
                    float density=row.getResources().getDisplayMetrics().density;
                    if(identity){
                        paintIdentity63(c,a,b,row.getHeight(),h[1]-r[1]+bar.getHeight()*.115f,density);
                        return;
                    }
                    int size=Math.max(2,Math.round(density*2)),line=Math.max(7,Math.round(density*7));
                    for(int y=0;y<row.getHeight();y+=size){
                        for(int x=a;x<b;x+=size){
                            ink.setColor(((x-a)/size+y/size)%2==0?0xfffc76ba:0xff25345c);
                            c.drawRect(x,y,Math.min(x+size,b),y+size,ink);
                        }
                    }
                    ink.setTextSize(line);ink.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);ink.setColor(0xfffaffff);
                    for(int y=line;y<row.getHeight();y+=line+size)c.drawText("标志 GLIMMER ◉ 细节",a+size,y,ink);
                }
                @Override public void setAlpha(int a){}
                @Override public void setColorFilter(android.graphics.ColorFilter f){}
                @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
            });
            toggle.invoke(bar,false);return new int[]{h[0],h[1],bar.getWidth(),bar.getHeight(),start,end,r[1],bottom};
        });
        Thread.sleep(identity?740:320);
        android.graphics.Bitmap clear=getUiAutomation().takeScreenshot(),frost=null,again=null;
        try{
            ui(()->{toggle.invoke(bar,true);bar.invalidate();return null;});Thread.sleep(identity?590:420);
            frost=getUiAutomation().takeScreenshot();Thread.sleep(180);again=getUiAutomation().takeScreenshot();
            require(clear!=null && frost!=null && again!=null,"physical screenshots");
            int y0=Math.max(area[1]+2,area[6]+2), y1=area[1]+Math.round(area[3]*.23f)-1;
            if(identity){
                // UiAutomation can initially return the previous compositor buffer.
                // Qualify a pair of adjacent physical frames with a moved signal,
                // not a false absence of detail in the unblurred frame.
                for(int n=0;n<12;n++){
                    int delta=0,change=0,m=0;
                    for(int y=y0;y<y1;y+=4)for(int x=area[4]+4;x<area[5]-4;x+=5){
                        delta+=Math.abs(deltaPixel63(clear,frost,x,y));
                        if(Math.abs(deltaPixel63(frost,again,x,y))>3)change++;
                        m++;
                    }
                    if(delta>2*m && change<Math.max(1,m/30))break;
                    frost.recycle();frost=again;
                    Thread.sleep(190);again=getUiAutomation().takeScreenshot();
                    require(again!=null,"fresh settled physical frame");
                }
            }
            int signal=0,unstable=0,points=0,edgeChanges=0;
            double derivative=0, lowerDerivative=0;
            for(int y=y0;y<y1;y++)for(int x=area[4]+3;x<area[5]-3;x++){
                int a=deltaPixel63(clear,frost,x,y), b=deltaPixel63(clear,frost,x+1,y);
                signal+=Math.abs(a);derivative+=Math.abs(a-b);points++;
                if(Math.abs(luma60(frost.getPixel(x,y))-luma60(again.getPixel(x,y)))>3)unstable++;
            }
            for(int y=area[7]-2;y<area[7];y++)for(int x=area[4]+3;x<area[5]-3;x++)
                lowerDerivative+=Math.abs(luma60(frost.getPixel(x,y))-luma60(frost.getPixel(x,y+1)));
            for(int y=area[7];y<area[7]+5;y++)for(int x=area[4]+3;x<area[5]-3;x++)
                if(Math.abs(deltaPixel63(clear,frost,x,y))>3)edgeChanges++;
            String name=theme+"-"+step;
            result.putString((identity?"identity-":"detail-")+name,String.format(Locale.ROOT,
                "geometry=%s topY=%d..%d points=%d contrast=%.4f topHF=%.5f seamMAD=%.3f unstable=%d belowChanged=%d",
                Arrays.toString(area),y0,y1,points,signal/(double)Math.max(1,points),
                derivative/Math.max(1,signal),lowerDerivative/(2*Math.max(1,area[5]-area[4]-6)),unstable,edgeChanges));
            String stem=(identity?"identity63-":"detail63-")+code+"-"+name;
            BitmapSave(clear,clear.getWidth(),clear.getHeight(),stem+"-clear");
            BitmapSave(frost,frost.getWidth(),frost.getHeight(),stem+"-frost");
            if(identity){
                android.graphics.Bitmap raw=android.graphics.Bitmap.createBitmap(area[5]-area[4],area[3],android.graphics.Bitmap.Config.ARGB_8888);
                try{
                    android.graphics.Canvas c=new android.graphics.Canvas(raw);
                    c.translate(0,area[6]-area[1]);
                    int sourceHeight=ui(row::getHeight);
                    paintIdentity63(c,0,raw.getWidth(),sourceHeight,area[1]-area[6]+area[3]*.115f,row.getResources().getDisplayMetrics().density);
                    BitmapSave(raw,raw.getWidth(),raw.getHeight(),stem+"-source");
                }finally{raw.recycle();}
            }
            require(points>100 && (!identity || signal>2*points) && list.getChildAt(0)==row,"top band's actual source held throughout exposure");
            require(unstable<points/20+2 && edgeChanges==0,"stable exposure and untouched lower pixels");
        }finally{
            if(clear!=null)clear.recycle();if(frost!=null)frost.recycle();if(again!=null)again.recycle();
            ui(()->{row.setForeground(saved);return null;});
        }
    }
    private static void paintIdentity63(android.graphics.Canvas c,int left,int right,int height,float y,float density){
        android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        int width=right-left;
        p.setShader(new android.graphics.LinearGradient(left,0,right,height*.2f,
                new int[]{0xff412855,0xff7b416a,0xff313e58},new float[]{0,.53f,1},android.graphics.Shader.TileMode.CLAMP));
        c.drawRect(left,0,right,height,p);p.setShader(null);
        float scale=Math.min(density,width/142f);
        float side=9.5f*scale,cx=left+width*.19f;
        android.graphics.RectF cover=new android.graphics.RectF(cx-side/2,y-side/2,cx+side/2,y+side/2);
        p.setColor(0xffe19bee);c.drawRoundRect(cover,scale,scale,p);
        p.setColor(0xff53439d);c.drawCircle(cx+side*.21f,y-side*.21f,side*.115f,p);
        android.graphics.Path crest=new android.graphics.Path();
        crest.moveTo(cx-side*.44f,y+side*.29f);
        crest.lineTo(cx-side*.13f,y-side*.15f);
        crest.lineTo(cx+side*.05f,y+side*.06f);
        crest.lineTo(cx+side*.23f,y-side*.05f);
        crest.lineTo(cx+side*.43f,y+side*.29f);crest.close();
        p.setColor(0xff160f46);c.drawPath(crest,p);
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);p.setTextSize(7.7f*scale);
        float base=y-(p.ascent()+p.descent())*.5f;
        p.setColor(0xfffffbf5);
        c.drawText("灯塔  GLIMMER",left+width*.28f,base,p);
        float bx=left+width*.77f;
        p.setColor(0xffdc293e);
        c.drawRoundRect(bx-7*scale,y-3.6f*scale,bx+7*scale,y+3.6f*scale,2*scale,2*scale,p);
        p.setColor(0xfffff5f6);p.setTextSize(5.6f*scale);p.setTextAlign(android.graphics.Paint.Align.CENTER);
        c.drawText("VIP",bx,y-(p.ascent()+p.descent())*.5f,p);
    }
    private static int deltaPixel63(android.graphics.Bitmap a,android.graphics.Bitmap b,int x,int y){
        return luma60(b.getPixel(x,y))-luma60(a.getPixel(x,y));
    }
    @SuppressWarnings("unchecked")
    private void frostCatalog62(Bundle result,boolean live)throws Exception{
        SharedPreferences p=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> prior=p.getAll();
        p.edit().putInt("launchTab",0).putInt("animationMode",0).putInt("frostAreas",511)
                .putBoolean("flowingHeader",false).putBoolean("recommend",false).putBoolean("playlistBackground",false).commit();
        try{
            bindAndLaunch();
            if(activity.getResources().getConfiguration().orientation!=android.content.res.Configuration.ORIENTATION_LANDSCAPE)
                turn38(true);
            android.content.res.Configuration window=activity.getResources().getConfiguration();
            result.putString("activityViewport",window.screenWidthDp+"x"+window.screenHeightDp+"dp orientation="+window.orientation);
            Class<?> cls=activity.getClass();
            Object d=field(activity,"discover");
            android.widget.ListView list=(android.widget.ListView)field(d,"list");
            final android.view.View header=(android.view.View)field(d,"header");
            final android.view.View search=(android.view.View)field(d,"search");
            final android.view.View featured=(android.view.View)field(d,"featured");
            Class<?> item=loader.loadClass(context.getPackageName()+".Track");
            ArrayList<Object> fixtures=new ArrayList<>();
            for(int i=0;i<25;i++){
                Object t=savedFixture(item,7_621_000L+i);
                method(item,"membership",boolean.class).invoke(t,true);fixtures.add(t);
            }
            String term="QA catalogue frost fixture";
            android.util.LruCache<String,List<?>> cache=(android.util.LruCache<String,List<?>>)field(d,"pages");
            ui(()->{
                cache.put("feed:0",fixtures);
                method(cls,"openDiscover").invoke(activity);
                method(d.getClass(),"reload",boolean.class).invoke(d,false);return null;
            });
            await(()->list.isShown() && list.getCount()>=25 && featured.isShown(),"actual Discover split/rows bound");
            require((boolean)field(d,"sideBySide"),"actual split layout at "+window.screenWidthDp+"x"+window.screenHeightDp+"dp");
            if(live)seam61(header,list,"cloud-tablet-discover",result);
            ui(()->{list.setSelectionFromTop(4,-30);return null;});
            await(()->list.getFirstVisiblePosition()==4 && list.getChildAt(0).getTop()<-5,"split source stays scrolled");
            // The discover slide starts the right list at a transient X position.
            // Register pane edges after that real translation has completed.
            await(()->Math.abs(list.getTranslationX())<.02f && Math.abs(list.getTranslationY())<.02f,"settled Discover pane geometry");
            final int[] area=ui(()->{
                int[] h=new int[2],v=new int[2],f=new int[2];
                header.getLocationOnScreen(h);list.getLocationOnScreen(v);featured.getLocationOnScreen(f);
                require(f[0]+featured.getWidth()<=v[0] && h[0]<v[0] && v[1]==h[1]+header.getHeight(),
                        "right ScrollView is adjacent and left pane lies outside its aperture");
                return new int[]{h[0],h[1],v[0],v[1],h[0]+header.getWidth(),f[0]+featured.getWidth()};
            });
            result.putString("splitGeometry",Arrays.toString(area));
            final Method toggle=method(header.getClass(),"setFrosted",boolean.class);
            ui(()->{toggle.invoke(header,false);return null;});
            Thread.sleep(500);
            android.graphics.Bitmap before=live?getUiAutomation().takeScreenshot():ui(()->drawToolbar62(header));
            ui(()->{toggle.invoke(header,true);return null;});
            Thread.sleep(500);
            android.graphics.Bitmap after=live?getUiAutomation().takeScreenshot():ui(()->drawToolbar62(header));
            require(before!=null && after!=null,"physical compositor screenshot is accessible");
            try{
                ui(()->{
                    int[] lpos=new int[2],fpos=new int[2];
                    list.getLocationOnScreen(lpos);featured.getLocationOnScreen(fpos);
                    require(lpos[0]==area[2] && lpos[1]==area[3] && fpos[0]+featured.getWidth()==area[5],
                            "both pane edges remained registered through the capture");
                    return null;
                });
                int l=0,r=0;
                for(int y=area[1];y<area[3];y++)for(int x=area[0];x<area[4];x++){
                    int px=live?x:x-area[0],py=live?y:y-area[1];
                    if(before.getPixel(px,py)!=after.getPixel(px,py)){
                        if(x<area[2])l++;else r++;
                    }
                }
                result.putString("splitHeaderPixels","left="+l+" right="+r);
                result.putString("splitCapture",live?"live screen / GPU":"current native toolbar / software Canvas shared clip path");
                String origin=live?"frost62-wide-discover":"frost62-canvas-discover";
                BitmapSave(before,before.getWidth(),before.getHeight(),origin+"-clear");
                BitmapSave(after,after.getWidth(),after.getHeight(),origin+"-frost");
                require(l==0 && r>100,"only right data pane can change the adjacent toolbar");
            }finally{before.recycle();after.recycle();}
            ui(()->{
                cache.put("search:"+field(d,"searchType")+":"+term,fixtures);
                method(cls,"runSearch",String.class,boolean.class).invoke(activity,term,false);return null;
            });
            await(()->search.isShown() && !header.isShown() && list.getCount()>=25,"submitted online search uses real rows and rounded bar");
            checkFrostArea62(d,"search",list,true);
            ui(()->{
                p.edit().putInt("frostAreas",511&~32).commit();
                method(cls,"refreshFrostedHeaders").invoke(activity);return null;
            });
            checkFrostArea62(d,"search",list,false);
            Object platform=method(cls,"platform").invoke(activity);
            Class<?> info=loader.loadClass(context.getPackageName()+".CloudMusic$Playlist");
            Constructor<?> ctor=info.getDeclaredConstructor(platform.getClass(),long.class,String.class,String.class);
            ctor.setAccessible(true);
            long id=7_629_347L;
            Object entry=ctor.newInstance(platform,id,"QA ordinary playlist","");
            ui(()->{
                cache.put("list:"+platform+":"+id,fixtures);
                method(cls,"openCollection",info).invoke(activity,entry);return null;
            });
            await(()->header.isShown() && list.getCount()>=25,"ordinary online playlist with real rows");
            checkFrostArea62(d,"header",list,true);
            ui(()->{
                p.edit().putInt("frostAreas",511&~64).commit();
                method(cls,"refreshFrostedHeaders").invoke(activity);return null;
            });
            checkFrostArea62(d,"header",list,false);
            result.putBoolean("searchAndOrdinaryScopesIndependent",true);
        }finally{putBack(p,prior,"frostAreas","launchTab","animationMode","flowingHeader","recommend","playlistBackground");}
    }
    private static android.graphics.Bitmap drawToolbar62(android.view.View toolbar){
        android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(toolbar.getWidth(),toolbar.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);
        toolbar.draw(new android.graphics.Canvas(b));
        return b;
    }
    private android.widget.CompoundButton homeAutoTopSwitch67()throws Exception{
        return ui(()->{
            method(activity.getClass(),"drawerSettings",int.class).invoke(activity,4);
            android.view.View settings=(android.view.View)field(activity,"settings");
            android.view.View title=named(settings,"首页自动回正");
            require(title!=null && title.isShown(),"Home auto-top setting shown");
            if(title instanceof android.widget.CompoundButton)return (android.widget.CompoundButton)title;
            android.view.ViewGroup row=(android.view.ViewGroup)title.getParent();
            for(int i=0;i<row.getChildCount();i++){
                android.view.View child=row.getChildAt(i);
                if(child instanceof android.widget.CompoundButton)return (android.widget.CompoundButton)child;
            }
            throw new AssertionError("Home auto-top switch missing");
        });
    }
    private void restoreHomeAutoTop67(SharedPreferences prefs,SharedPreferences marker){
        SharedPreferences.Editor edit=prefs.edit();
        if(marker.getBoolean("existed",false))edit.putBoolean("homeAutoTop",marker.getBoolean("original",true));
        else edit.remove("homeAutoTop");
        require(edit.commit(),"original Home auto-top restored");
        require(marker.edit().clear().commit(),"restart test marker cleared");
    }
    private void homeAutoTopSetOff67(Bundle result)throws Exception{
        Context c=getTargetContext();
        SharedPreferences prefs=c.getSharedPreferences("sound",0);
        SharedPreferences marker=c.getSharedPreferences("qa_home_auto_top_restart_67",0);
        require(!marker.contains("process"),"previous Home persistence test must be cleaned first");
        int pid=android.os.Process.myPid();
        require(marker.edit().putInt("process",pid).putBoolean("existed",prefs.contains("homeAutoTop"))
                .putBoolean("original",prefs.getBoolean("homeAutoTop",true)).commit(),"restart test marker saved");
        boolean success=false;
        try{
            bindAndLaunch();
            android.widget.CompoundButton toggle=homeAutoTopSwitch67();
            android.view.View settings=(android.view.View)field(activity,"settings");
            if(!ui(toggle::isChecked)){
                tapNamed(settings,"首页自动回正");
                await(toggle::isChecked,"UI switch turns ON first");
            }
            tapNamed(settings,"首页自动回正");
            await(()->!toggle.isChecked(),"UI switch turns OFF");
            require(!prefs.getBoolean("homeAutoTop",true) && prefs.edit().commit(),"OFF persisted before stopping process");
            result.putInt("settingWriteProcess",pid);
            success=true;
        }finally{if(!success)restoreHomeAutoTop67(prefs,marker);}
    }
    private void homeAutoTopAfterRestart67(Bundle result)throws Exception{
        Context c=getTargetContext();
        SharedPreferences prefs=c.getSharedPreferences("sound",0);
        SharedPreferences marker=c.getSharedPreferences("qa_home_auto_top_restart_67",0);
        require(marker.contains("process"),"first phase saved its marker");
        try{
            int current=android.os.Process.myPid();
            require(current!=marker.getInt("process",current),"different app process after force-stop");
            require(prefs.contains("homeAutoTop") && !prefs.getBoolean("homeAutoTop",true),"OFF loaded from disk");
            bindAndLaunch();
            android.widget.CompoundButton toggle=homeAutoTopSwitch67();
            require(ui(()->toggle.isShown() && !toggle.isChecked()),"fresh settings UI shows OFF");
            result.putInt("settingReadProcess",current);
            result.putBoolean("offSurvivesAppRestart",true);
        }finally{restoreHomeAutoTop67(prefs,marker);}
    }
    @SuppressWarnings({"unchecked","rawtypes"})
    private void homeEdge68(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> prior=prefs.getAll();
        prefs.edit().putString("appearance","LIGHT").putInt("animationMode",0).putInt("launchTab",0)
                .putInt("frostAreas",0).putBoolean("flowingHeader",false).putBoolean("recommend",false).commit();
        try{
            bindAndLaunch();
            if(activity.getResources().getConfiguration().orientation!=2)turn38(true);
            android.content.res.Configuration cfg=activity.getResources().getConfiguration();
            require(cfg.orientation==2&&cfg.smallestScreenWidthDp>=750&&cfg.screenWidthDp>=1200,
                    "true 1280x800-class tablet Home landscape");
            Class<?> cls=activity.getClass();
            android.widget.ScrollView home=(android.widget.ScrollView)field(activity,"home");
            android.view.View bar=(android.view.View)field(activity,"header");
            android.widget.HorizontalScrollView rail=(android.widget.HorizontalScrollView)field(home,"rail");
            android.view.ViewGroup cards=(android.view.ViewGroup)field(home,"cards");
            Class<?> playlist=loader.loadClass(context.getPackageName()+".Playlist");
            Constructor<?> draft=playlist.getDeclaredConstructor(long.class,String.class,List.class);draft.setAccessible(true);
            List<Object> data=new ArrayList<>();
            for(int i=0;i<9;i++)data.add(draft.newInstance(765981L+i,"QA Edge Mix "+(i+1),Arrays.asList(765980L+i)));
            ui(()->{setField(home,"personal",data);method(home.getClass(),"bindLists").invoke(home);return null;});
            await(()->home.isShown()&&rail.isShown()&&rail.canScrollHorizontally(1)&&cards.getChildCount()>=7,
                    "actual upper-right native playlist carousel with offline cards");
            final float dp=home.getResources().getDisplayMetrics().density;
            android.graphics.Bitmap[] art=new android.graphics.Bitmap[cards.getChildCount()];
            final int[] hues={0xffee1a81,0xff05beda,0xffffaa17,0xff6748df,0xff3dcb82};
            for(int i=0;i<art.length;i++){
                android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(144,144,android.graphics.Bitmap.Config.ARGB_8888);
                int[] pixels=new int[144*144];int hue=hues[i%hues.length];
                for(int y=0;y<144;y++)for(int x=0;x<144;x++)
                    pixels[144*y+x]=(x/9+y/10)%2==0?hue:hue^0x00222618;
                b.setPixels(pixels,0,144,0,0,144,144);art[i]=b;
            }
            ui(()->{
                for(int i=0;i<art.length;i++)
                    ((android.widget.ImageView)field(cards.getChildAt(i),"art")).setImageBitmap(art[i]);
                return null;
            });
            final int[] geom=ui(()->{
                android.graphics.Rect rh=new android.graphics.Rect(),rr=new android.graphics.Rect();
                home.getGlobalVisibleRect(rh);rail.getGlobalVisibleRect(rr);
                android.view.View first=cards.getChildAt(0), second=cards.getChildAt(1), last=cards.getChildAt(cards.getChildCount()-1);
                return new int[]{rh.left,rh.top,rh.right,rh.bottom,rr.left,rr.top,rr.right,rr.bottom,
                    second.getLeft()-first.getRight(),cards.getWidth()-last.getRight(), first.getWidth(),cards.getWidth()};
            });
            result.putString("homeEdge68Geometry",Arrays.toString(geom));
            require(geom[4]>geom[0]+120 && geom[6]==geom[2] && geom[6]-geom[4]>=350,
                    "actual upper-right rail clips at native right content boundary, not a parent gutter");
            require(Math.abs(geom[8]-Math.round(12*dp))<=2 && geom[9]>=Math.round(5*dp)&&geom[9]<=Math.round(24*dp),
                    "12dp inter-card spacing and small terminal tail remain");
            barTouch68(rail,true,2,"homeEdge68-rail",result);
            final int moved=ui(rail::getScrollX);
            require(moved>0&&ui(home::getScrollY)==0,"real horizontal rail touch leaves native vertical Home unchanged");
            ui(()->{
                // Show a real partial card at the original physical edge rather than a
                // cherry-picked inter-card gap. Actual finger motion was verified above.
                int xInCards=cards.getChildAt(4).getLeft()+cards.getChildAt(4).getWidth()/2;
                rail.scrollTo(xInCards-rail.getWidth(),0);
                return null;
            });
            attachHomeTail65(home);
            ui(()->{
                int[] loc=new int[2],hh=new int[2];rail.getLocationOnScreen(loc);bar.getLocationOnScreen(hh);
                home.scrollBy(0,loc[1]-(hh[1]+Math.round(9*dp)));
                return null;
            });
            Thread.sleep(340);
            int[] header=ui(()->{
                int[] loc=new int[2];bar.getLocationOnScreen(loc);
                return new int[]{loc[0],loc[1],loc[0]+bar.getWidth(),loc[1]+bar.getHeight()};
            });
            final int[] shell=ui(()->{
                android.view.View library=(android.view.View)field(activity,"library");
                android.graphics.Rect r=new android.graphics.Rect();
                require(library.getGlobalVisibleRect(r),"actual Home library pane visible");
                return new int[]{r.left,r.top,r.right,r.bottom};
            });
            result.putString("homeEdge68Bounds","header="+Arrays.toString(header)+
                    " wholePane="+Arrays.toString(shell)+" HomeSource="+Arrays.toString(geom));
            require(header[0]==shell[0]&&header[2]==shell[2]&&geom[0]>=shell[0]&&geom[2]==shell[2],
                    "shared toolbar fills actual library pane without copying its content's intentional inner inset");
            long code=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
            final String names="homeEdge68-"+code+"-";
            Class<?> appearance=loader.loadClass(context.getPackageName()+".AppearanceMode");
            List<String> errors68=new ArrayList<>();
            for(String theme:new String[]{"LIGHT","DARK"}){
                Object selected=Enum.valueOf((Class)appearance,theme);
                ui(()->{method(cls,"appearance",appearance).invoke(activity,selected);return null;});
                Thread.sleep(550);
                int sc=ui(home::getScrollY),sx=ui(rail::getScrollX);
                int[] delta=captureHomeEdge68(prefs,cls,home,rail,sc,sx,header,names+"art-"+theme,result);
                result.putString("homeEdge68Artwork-"+theme,Arrays.toString(delta)+" offset="+sc+"/"+sx);
                if(!(delta[1]>30 && delta[2]==0 &&delta[3]==0 && delta[6]>3))
                    errors68.add("art "+theme+" right edge or outside: "+Arrays.toString(delta));
            }
            android.widget.LinearLayout body=(android.widget.LinearLayout)home.getChildAt(0);
            android.widget.ImageView witness=ui(()->{
                android.widget.ImageView v=new android.widget.ImageView(activity);
                v.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
                android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(156,120,android.graphics.Bitmap.Config.ARGB_8888);
                int[] pix=new int[156*120];
                for(int yy=0;yy<120;yy++)for(int xx=0;xx<156;xx++)pix[156*yy+xx]=(yy/8)%2==0?
                        (xx<78?0xff1c26a4:0xffd83816):(xx<78?0xffeea71a:0xff03c7d4);
                b.setPixels(pix,0,156,0,0,156,120);v.setImageBitmap(b);
                body.addView(v,new android.widget.LinearLayout.LayoutParams(-1,Math.round(180*dp)));
                body.addView(new android.view.View(activity),new android.widget.LinearLayout.LayoutParams(-1,Math.round(920*dp)));
                return v;
            });
            await(()->witness.getHeight()>0,"contrast control in actual full-width scrolling Home");
            ui(()->{int[] q=new int[2];witness.getLocationOnScreen(q);home.scrollBy(0,q[1]-header[1]+Math.round(20*dp));return null;});
            Thread.sleep(380);
            for(String theme:new String[]{"LIGHT","DARK"}){
                Object selected=Enum.valueOf((Class)appearance,theme);
                ui(()->{method(cls,"appearance",appearance).invoke(activity,selected);return null;});
                Thread.sleep(550);
                int[] delta=captureHomeEdge68(prefs,cls,home,rail,ui(home::getScrollY),ui(rail::getScrollX),header,names+"control-"+theme,result);
                result.putString("homeEdge68Control-"+theme,Arrays.toString(delta));
                if(!(delta[0]>30&&delta[1]>30&&delta[2]==0&&delta[3]==0&&delta[5]>3&&delta[6]>3))
                    errors68.add("full-width control "+theme+" edges/outside: "+Arrays.toString(delta));
                int[] distinct=compareHomeEdge68(names+"art-"+theme+"-blur",names+"control-"+theme+"-blur",header);
                result.putString("homeEdge68DistinctSource-"+theme,Arrays.toString(distinct));
                if(!(distinct[0]>300&&distinct[1]>20))
                    errors68.add("art vs control "+theme+" distinct live source: "+Arrays.toString(distinct));
            }
            result.putString("homeEdge68Viewport",cfg.screenWidthDp+"x"+cfg.screenHeightDp+" header="+Arrays.toString(header));
            require(errors68.isEmpty(),"Home GPU physical verification: "+errors68);
        }finally{putBack(prefs,prior,"appearance","animationMode","launchTab","frostAreas","flowingHeader","recommend");}
    }
    private int[] captureHomeEdge68(SharedPreferences prefs,Class<?> cls,android.widget.ScrollView home,
                                    android.widget.HorizontalScrollView rail,int sc,int sx,int[] box,String name,Bundle result)throws Exception{
        android.graphics.Bitmap clear=null,blur=null;
        try{
            ui(()->{prefs.edit().putInt("frostAreas",0).commit();method(cls,"refreshFrostedHeaders").invoke(activity);return null;});
            Thread.sleep(300);clear=getUiAutomation().takeScreenshot();
            result.putString(name+"-off",ui(()->homeFrostState68(home,rail)));
            ui(()->{prefs.edit().putInt("frostAreas",2).commit();method(cls,"refreshFrostedHeaders").invoke(activity);return null;});
            long enabledAt=SystemClock.uptimeMillis(),gpuMark=0;
            // Read-only compositor polling: initial RuntimeShader/RenderEffect compilation can outlast
            // a first screenshot. Do not invalidate, move the list, or change the screenshot target.
            while(SystemClock.uptimeMillis()-enabledAt<2150L){
                Thread.sleep(110);
                if(blur!=null)blur.recycle();
                blur=getUiAutomation().takeScreenshot();
                if(clear==null||blur==null)continue;
                scan68: for(int yy=box[1]+8;yy<box[3]-5;yy+=3)for(int xx=box[2]-9;xx<box[2]-1;xx+=2)
                    if(deltaHome68(clear.getPixel(xx,yy),blur.getPixel(xx,yy))>4){gpuMark=SystemClock.uptimeMillis()-enabledAt;break scan68;}
                if(gpuMark>0)break;
            }
            result.putString(name+"-coldCompositorMs",Long.toString(gpuMark));
            result.putString(name+"-on",ui(()->homeFrostState68(home,rail)));
            require(ui(()->{
                android.view.View real=(android.view.View)field(activity,"header");
                return real.isHardwareAccelerated() && (boolean)field(real,"frosted")
                        && field(real,"hardware")!=null && !(boolean)field(real,"hardwareUnavailable");
            }),"live real Home header produced GPU-backed blur, no static fallback");
            require(clear!=null&&blur!=null&&ui(home::getScrollY)==sc&&ui(rail::getScrollX)==sx,
                    "actual on/off screenshots have identical native artwork registration and scroll");
            int left=0,right=0,railDelta=0,below=0,center=0,leftEnd=0,rightEnd=0;
            for(int yy=box[1]+2;yy<box[3];yy++){
                for(int xx=Math.max(0,box[0]-30);xx<Math.min(clear.getWidth(),box[2]+2);xx++){
                    if(deltaHome68(clear.getPixel(xx,yy),blur.getPixel(xx,yy))<=4)continue;
                    if(xx<box[0]||xx>=box[2])railDelta++;
                    else if(xx<box[0]+12){left++;if(xx<box[0]+2)leftEnd++;}
                    else if(xx>=box[2]-12){right++;if(xx>=box[2]-2)rightEnd++;}
                    else center++;
                }
            }
            for(int yy=box[3];yy<Math.min(clear.getHeight(),box[3]+35);yy++)
                for(int xx=box[0];xx<box[2];xx++)
                    if(deltaHome68(clear.getPixel(xx,yy),blur.getPixel(xx,yy))>4)below++;
            BitmapSave(clear,clear.getWidth(),clear.getHeight(),name+"-clear");
            BitmapSave(blur,blur.getWidth(),blur.getHeight(),name+"-blur");
            int[] physical={left,right,railDelta,below,center,leftEnd,rightEnd};
            result.putString(name+"-physical",Arrays.toString(physical));
            // Software replay is diagnostic only: software clipping need not exactly
            // reproduce GPU shape. It answers whether the same positioned source actually
            // contains artwork at toolbar y at all, before the shader is applied.
            android.graphics.Bitmap replay=ui(()->drawHomeReplay68(home));
            try{
                result.putString(name+"-unblurred-overlap",Arrays.toString(homeReplayStats68(replay)));
                BitmapSave(replay,replay.getWidth(),replay.getHeight(),name+"-raw-source");
            }finally{replay.recycle();}
            return physical;
        }finally{if(clear!=null)clear.recycle();if(blur!=null)blur.recycle();}
    }
    private String homeFrostState68(android.widget.ScrollView home,android.widget.HorizontalScrollView rail)throws Exception{
        android.view.View h=(android.view.View)field(activity,"header");
        android.view.View body=home.getChildAt(0);
        Object g=field(h,"hardware");
        Object enter=field(h,"entrance");
        return "bar="+viewPosHome68(h)+" viewport="+viewPosHome68(home)+" body="+viewPosHome68(body)+
                " rail="+viewPosHome68(rail)+" scroll="+home.getScrollY()+"/"+rail.getScrollX()+
                " enabled="+field(h,"frosted")+" frameUsable="+field(h,"frameUsable")+" frameChild="+
                field(h,"frameChildX")+"/"+field(h,"frameChildY")+" clipY="+field(h,"frameClipY")+
                " frameViewport="+field(h,"frameX")+"/"+field(h,"frameY")+" frameWidth="+field(h,"frameWidth")+
                " opacity="+field(h,"frameOpacity")+" homeBleed="+field(h,"homeBleed")+" unavailable="+field(h,"hardwareUnavailable")+
                " permitted="+method(activity.getClass(),"mayPaintFrost",android.view.View.class).invoke(activity,h)+
                " scrollMatches="+(field(h,"scrollSource")==home)+
                " contentMatches="+(field(h,"content")==body)+
                " entrance="+(enter instanceof android.view.View?viewPosHome68((android.view.View)enter):"-")+
                (g==null?" hw=none":" strip="+nodeHome68(field(g,"strip"))+" pane="+nodeHome68(field(g,"paneSource"))+
                " lastHeight="+field(g,"lastHeight")+" lastContiguous="+field(g,"lastContiguous"));
    }
    private String nodeHome68(Object object){
        if(!(object instanceof android.graphics.RenderNode))return "-";
        android.graphics.RenderNode n=(android.graphics.RenderNode)object;
        return n.getLeft()+"/"+n.getTop()+"/"+n.getRight()+"/"+n.getBottom()+"~"+n.getAlpha()+"#"+n.hasDisplayList();
    }
    private String viewPosHome68(android.view.View v){
        int[] q=new int[2];v.getLocationInWindow(q);
        return q[0]+"/"+q[1]+"/"+v.getWidth()+"/"+v.getHeight()+"~"+v.getAlpha();
    }
    private android.graphics.Bitmap drawHomeReplay68(android.widget.ScrollView home)throws Exception{
        android.view.View h=(android.view.View)field(activity,"header"),body=home.getChildAt(0);
        int[] head=new int[2],child=new int[2],vp=new int[2];
        h.getLocationInWindow(head);body.getLocationInWindow(child);home.getLocationInWindow(vp);
        int left=Math.max(0,vp[0]-head[0]),right=Math.min(h.getWidth(),vp[0]-head[0]+home.getWidth()),height=h.getHeight();
        android.graphics.Bitmap replay=android.graphics.Bitmap.createBitmap(h.getWidth(),height,android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas=new android.graphics.Canvas(replay);
        canvas.clipRect(left,0,right,height);
        canvas.translate(child[0]-head[0],child[1]-head[1]);body.draw(canvas);
        return replay;
    }
    private int[] homeReplayStats68(android.graphics.Bitmap replay){
        int w=replay.getWidth(),h=replay.getHeight(),left12=0,right12=0,center=0,strong=0;
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int c=replay.getPixel(x,y),r=c>>16&255,g=c>>8&255,b=c&255;
            if((c>>>24)==0)continue;
            if(x<12)left12++;else if(x>=w-12)right12++;else center++;
            if(Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))>55)strong++;
        }
        return new int[]{left12,right12,center,strong};
    }
    private int[] compareHomeEdge68(String first,String second,int[] box)throws Exception{
        java.io.File dir=context.getExternalFilesDir("accept38");
        android.graphics.Bitmap a=android.graphics.BitmapFactory.decodeFile(new java.io.File(dir,first+".png").getPath());
        android.graphics.Bitmap b=android.graphics.BitmapFactory.decodeFile(new java.io.File(dir,second+".png").getPath());
        require(a!=null&&b!=null,"captured original physical Home source comparisons exist");
        int region=0,edge=0;
        try{
            int left=box[0]+(box[2]-box[0])*2/3;
            for(int y=box[1]+3;y<box[3]-3;y++)for(int x=left;x<box[2];x++){
                if(deltaHome68(a.getPixel(x,y),b.getPixel(x,y))>8){region++;if(x>=box[2]-12)edge++;}
            }
            return new int[]{region,edge};
        }finally{a.recycle();b.recycle();}
    }
    private int deltaHome68(int a,int b){
        return Math.max(Math.abs((a>>16&255)-(b>>16&255)),Math.max(Math.abs((a>>8&255)-(b>>8&255)),Math.abs((a&255)-(b&255))));
    }
    @SuppressWarnings("unchecked")
    private void scrollBars68(Bundle result,String phase)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> previous=prefs.getAll();
        boolean tablet=phase.contains("Tablet"),dark=phase.contains("Dark");
        prefs.edit().putString("appearance",dark?"DARK":"LIGHT").putInt("launchTab",0).putInt("animationMode",0)
                .putInt("frostAreas",0).putBoolean("recommend",false).putBoolean("flowingHeader",false).commit();
        try{
            bindAndLaunch();
            if((activity.getResources().getConfiguration().orientation==2)!=tablet)turn38(tablet);
            require(!tablet || activity.getResources().getConfiguration().smallestScreenWidthDp>=600,"true tablet");
            Class<?> cls=activity.getClass();
            long version=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
            String stem="bars68-"+version+"-"+phase+"-";
            android.widget.ScrollView home=(android.widget.ScrollView)field(activity,"home");
            require(ui(home::isShown),"native Home start");
            if(!tablet){
                attachHomeTail65(home);
                Class<?> playlist=loader.loadClass(context.getPackageName()+".Playlist");
                Constructor<?> draft=playlist.getDeclaredConstructor(long.class,String.class,List.class);draft.setAccessible(true);
                List<Object> sample=new ArrayList<>();
                for(int i=0;i<8;i++)sample.add(draft.newInstance(765001L+i,"QA mix "+i,Arrays.asList(765100L+i)));
                android.widget.HorizontalScrollView rail=(android.widget.HorizontalScrollView)field(home,"rail");
                ui(()->{setField(home,"personal",sample); method(home.getClass(),"bindLists").invoke(home);return null;});
                await(()->rail.isShown() && rail.canScrollHorizontally(1),"real native Home recommendation card overflow");
                ui(()->{
                    android.graphics.Rect location=new android.graphics.Rect(0,0,rail.getWidth(),rail.getHeight());
                    home.offsetDescendantRectToMyCoords(rail,location);
                    home.scrollTo(0,Math.max(0,location.top-Math.round(75*home.getResources().getDisplayMetrics().density)));
                    return null;
                });
                // Nested native rail touches must not move Home's independent vertical viewport.
                Thread.sleep(420);
                int homeY=ui(home::getScrollY);
                barTouch68(rail,true,2,stem+"home-rail",result);
                require(ui(home::getScrollY)==homeY,"horizontal rail gesture does not move Home vertically");
                ui(()->{setField(home,"personal",sample.subList(0,1));method(home.getClass(),"bindLists").invoke(home);
                    rail.scrollTo(0,0);return null;});
                await(()->rail.isShown()&&rail.getChildAt(0).getWidth()<=rail.getWidth()
                        &&!rail.canScrollHorizontally(1)&&!rail.canScrollHorizontally(-1),"one native recommendation card has no overflow");
                Thread.sleep(1300);
                barNoOverflow68(rail,stem+"home-one-card",result);
                ui(()->{home.scrollTo(0,0);return null;});
                Thread.sleep(400);
                barTouch68(home,false,4,stem+"home",result);
            }
            Object discover=field(activity,"discover");
            Class<?> track=loader.loadClass(context.getPackageName()+".Track");
            List<Object> tracks=new ArrayList<>();
            for(int i=0;i<45;i++)tracks.add(savedFixture(track,765680L+i));
            android.widget.ListView list=(android.widget.ListView)field(discover,"list");
            ui(()->{((android.util.LruCache<String,List<?>>)field(discover,"pages")).put("feed:0",tracks);return null;});
            if(!tablet){
                android.view.View[] tabs=(android.view.View[])field(activity,"destinations");
                await(tabs[1]::isShown,"actual phone Discover Dock cell");
                tapDock67(tabs[1]);
                await(tabs[1]::isSelected,"native Dock accessibility selection after real tap");
            }else ui(()->{method(cls,"openDiscover").invoke(activity);return null;});
            ui(()->{method(discover.getClass(),"reload",boolean.class).invoke(discover,false);return null;});
            await(()->list.isShown()&&list.getCount()>=44&&list.canScrollVertically(1),"actual native Discover overflow");
            Thread.sleep(350);
            barTouch68(list,false,4,stem+"discover",result);
            if(tablet){
                android.widget.ScrollView inspector=(android.widget.ScrollView)field(discover,"inspector");
                require(inspector!=null,"actual Discover tablet inspector exists");
                barConfig68(inspector,false,3);
                // Inject an offline public artist fixture and surface it through the actual
                // inspector's existing visibility policy; never open a provider or user account.
                Class<?> ci=loader.loadClass(context.getPackageName()+".CatalogItem");
                Constructor<?> item=ci.getDeclaredConstructor(int.class,long.class,String.class,String.class,String.class,String.class);
                item.setAccessible(true);
                Object artist=item.newInstance(3,765900L,"","QA public artist","","Task fixture");
                ui(()->{setField(discover,"detail",artist);method(discover.getClass(),"markCollection").invoke(discover);return null;});
                await(inspector::isShown,"actual tablet public-detail inspector is visible");
                attachHomeTail65(inspector);
                await(()->inspector.canScrollVertically(1),"offline, real inspector has independent overflow");
                // Let the main native ListView finish the preceding gesture and reflow
                // at its new split width before measuring a separate inspector touch.
                Thread.sleep(280);
                String mainAt=stableOffset68(list);
                barTouch68(inspector,false,3,stem+"inspector",result);
                String mainAfter=stableOffset68(list);
                result.putString(stem+"inspector-independent",mainAt+">"+mainAfter);
                require(mainAt.equals(mainAfter),"touching independent inspector does not move settled Discover rows: "+mainAt+">"+mainAfter);
                return;
            }
            ui(()->{method(cls,"drawerSettings",int.class).invoke(activity,1);return null;});
            android.view.View settings=(android.view.View)field(activity,"settings");
            android.widget.ScrollView settingsBody=(android.widget.ScrollView)field(settings,"scroll");
            await(()->settings.isShown()&&settingsBody.isShown(),"actual Settings equalizer page");
            android.widget.HorizontalScrollView eq=findHorizontal68(settingsBody);
            require(eq!=null,"real EQ horizontal preset strip");
            await(()->eq.isShown()&&eq.canScrollHorizontally(1),"EQ preset overflow");
            Thread.sleep(470);
            barTouch68(eq,true,2,stem+"eq-presets",result);
            ui(()->{method(cls,"drawerSettings",int.class).invoke(activity,4);return null;});
            Thread.sleep(400);
            if(!ui(()->settingsBody.canScrollVertically(1)||settingsBody.canScrollVertically(-1))){
                attachHomeTail65(settingsBody);
            }
            barTouch68(settingsBody,false,4,stem+"settings",result);
        }finally{putBack(prefs,previous,"appearance","launchTab","animationMode","frostAreas","recommend","flowingHeader");}
    }
    private android.widget.HorizontalScrollView findHorizontal68(android.view.View v){
        if(v instanceof android.widget.HorizontalScrollView)return (android.widget.HorizontalScrollView)v;
        if(v instanceof android.view.ViewGroup){
            android.view.ViewGroup parent=(android.view.ViewGroup)v;
            for(int i=0;i<parent.getChildCount();i++){
                android.widget.HorizontalScrollView hit=findHorizontal68(parent.getChildAt(i));if(hit!=null)return hit;
            }
        }
        return null;
    }
    private void barNoOverflow68(android.widget.HorizontalScrollView rail,String stem,Bundle result)throws Exception{
        int[] g=ui(()->{
            int[] a=new int[2];rail.getLocationOnScreen(a);
            android.graphics.Rect r=new android.graphics.Rect();rail.getGlobalVisibleRect(r);
            return new int[]{a[0],a[1],rail.getWidth(),rail.getHeight(),r.left,r.top,r.right,r.bottom,rail.getScrollBarSize()};
        });
        float x=g[4]+(g[6]-g[4])*.80f,y=g[5]+(g[7]-g[5])*.70f;
        int dx=Math.min(100,Math.round((g[6]-g[4])*.35f));
        long down=android.os.SystemClock.uptimeMillis();
        android.graphics.Bitmap idle=getUiAutomation().takeScreenshot(),touch=null;
        try{
            sendMotion66(down,x,y,MotionEvent.ACTION_DOWN,false);
            sendMotion66(down,x-dx*.65f,y,MotionEvent.ACTION_MOVE,false);
            sendMotion66(down,x-dx,y,MotionEvent.ACTION_MOVE);
            Thread.sleep(80);
            touch=getUiAutomation().takeScreenshot();
            require(touch!=null&&idle!=null,"physical one-card no-overflow control");
            require(ui(()->rail.getScrollX()==0&&!rail.canScrollHorizontally(-1)&&!rail.canScrollHorizontally(1)),
                    "non-overflowing native rail stays at zero after real swipe");
            int[] k=barPixels68(touch,idle,g,true);
            result.putString(stem,"range=0 and matching scrollbar edge="+Arrays.toString(k));
            require(k[1]<3,"one card has no physical scrollbar thumb under touch");
            BitmapSave(touch,touch.getWidth(),touch.getHeight(),stem+"-touch");
            BitmapSave(idle,idle.getWidth(),idle.getHeight(),stem+"-idle");
        }finally{
            sendMotion66(down,x-dx,y,MotionEvent.ACTION_UP);
            if(touch!=null)touch.recycle();if(idle!=null)idle.recycle();
        }
    }
    private void barConfig68(android.view.View pane,boolean horizontal,int dp)throws Exception{
        float density=pane.getResources().getDisplayMetrics().density;
        require(ui(()->pane.getScrollBarSize()==Math.round(dp*density)
                &&scrollIndicator69(pane)
                &&pane.isScrollbarFadingEnabled()
                &&(pane.getScrollBarStyle()==android.view.View.SCROLLBARS_INSIDE_OVERLAY
                  ||pane.getScrollBarStyle()==android.view.View.SCROLLBARS_OUTSIDE_OVERLAY)
                &&(!(pane instanceof android.widget.AbsListView)||!((android.widget.AbsListView)pane).isFastScrollEnabled())),
                "native "+dp+"dp overlay scrollbar with fade and no fast scroll: "+pane.getClass().getSimpleName()
                +" actual size="+ui(pane::getScrollBarSize));
    }
    private String barOffset68(android.view.View pane){
        if(pane instanceof android.widget.ListView){
            android.widget.ListView l=(android.widget.ListView)pane;
            return l.getFirstVisiblePosition()+"/"+(l.getChildCount()==0?0:l.getChildAt(0).getTop());
        }
        return pane.getScrollX()+"/"+pane.getScrollY();
    }
    private String stableOffset68(android.view.View pane)throws Exception{
        int held=0;String previous="";
        for(int i=0;i<24;i++){
            String curr=ui(()->{
                int[] xy=new int[2];pane.getLocationOnScreen(xy);
                return barOffset68(pane)+"@"+xy[0]+","+xy[1]+":"+pane.getWidth()+"x"+pane.getHeight();
            });
            if(curr.equals(previous)){if(++held>=4)return curr;}else held=0;
            previous=curr;Thread.sleep(90);
        }
        throw new AssertionError("native pane did not settle after reflow/fling: "+previous);
    }
    private void barTouch68(android.view.View pane,boolean horizontal,int dp,String stem,Bundle result)throws Exception{
        barConfig68(pane,horizontal,dp);
        int[] geo=ui(()->{
            int[] a=new int[2];pane.getLocationOnScreen(a);
            android.graphics.Rect visible=new android.graphics.Rect();
            require(pane.getGlobalVisibleRect(visible),"actual viewport is visible");
            return new int[]{a[0],a[1],pane.getWidth(),pane.getHeight(),visible.left,visible.top,visible.right,visible.bottom,
                    pane.getScrollBarSize(),pane.getScrollBarDefaultDelayBeforeFade(),pane.getScrollBarFadeDuration()};
        });
        final String start=ui(()->barOffset68(pane));
        float x=geo[4]+(geo[6]-geo[4])*(horizontal?.72f:.37f),y=geo[5]+(geo[7]-geo[5])*(horizontal?.46f:.68f);
        int delta=Math.min(Math.round((horizontal?95:165)*pane.getResources().getDisplayMetrics().density),
                Math.round((horizontal?geo[6]-geo[4]:geo[7]-geo[5])*.41f));
        require(delta>=20,"genuine non-trivial touch distance");
        long down=android.os.SystemClock.uptimeMillis();
        android.graphics.Bitmap on=null,idle=null;
        sendMotion66(down,x,y,MotionEvent.ACTION_DOWN,false);
        try{
            for(int i=1;i<=7;i++){
                float d=delta*i/7f;
                sendMotion66(down,x-(horizontal?d:0),y-(horizontal?0:d),MotionEvent.ACTION_MOVE,i>1);
                Thread.sleep(21);
            }
            await(()->!barOffset68(pane).equals(start),"actual content moved under native touch");
            final String held=ui(()->barOffset68(pane));
            on=getUiAutomation().takeScreenshot();
            require(held.equals(ui(()->barOffset68(pane))),"visible thumb physical frame has exact held content");
            Thread.sleep(geo[9]+geo[10]+320L);
            idle=getUiAutomation().takeScreenshot();
            require(held.equals(ui(()->barOffset68(pane))),"idle physical frame has identical scroll offset");
            require(on!=null&&idle!=null,"physical visible / idle screenshots");
            int[] metric=barPixels68(on,idle,geo,horizontal);
            result.putString(stem,Arrays.toString(geo)+" "+start+">"+held+" edge="+Arrays.toString(metric));
            BitmapSave(on,on.getWidth(),on.getHeight(),stem+"-visible");
            BitmapSave(idle,idle.getWidth(),idle.getHeight(),stem+"-idle");
            require(metric[0]>=2 && metric[2]>0 && metric[2]<=geo[8]+2,
                    "actual hardware thumb paints inside expected native strip and fades: "+Arrays.toString(metric));
        }finally{
            sendMotion66(down,x-(horizontal?delta:0),y-(horizontal?0:delta),MotionEvent.ACTION_UP);
            if(on!=null)on.recycle();if(idle!=null)idle.recycle();
        }
    }
    private int[] barPixels68(android.graphics.Bitmap on,android.graphics.Bitmap idle,int[] g,boolean horizontal){
        int orth=horizontal?g[1]+g[3]:g[0]+g[2];
        int screenEdge=horizontal?on.getHeight():on.getWidth();
        int start=horizontal?g[4]:g[5],end=horizontal?g[6]:g[7];
        int n=0,run=0,best=0,thick=0,outside=0;
        // The production scrollbar is overlay right/bottom; restrict to its real viewport.
        // Skip boundaries to avoid shared controls and retain edge/body comparison separately.
        for(int at=start+3;at<end-3;at++){
            int t=0;
            for(int dd=1;dd<=g[8]+3;dd++){
                int axis=orth-dd;if(axis<0||axis>=screenEdge)continue;
                int x=horizontal?at:axis,y=horizontal?axis:at;
                if(x<0||y<0||x>=on.getWidth()||y>=on.getHeight())continue;
                int a=on.getPixel(x,y), b=idle.getPixel(x,y);
                int diff=Math.max(Math.abs((a>>16&255)-(b>>16&255)),Math.max(Math.abs((a>>8&255)-(b>>8&255)),Math.abs((a&255)-(b&255))));
                if(diff>6){if(dd<=g[8]+1)t++;else outside++;}
            }
            if(t>0){n++;best=Math.max(best,++run);thick=Math.max(thick,t);}else run=0;
        }
        return new int[]{n,best,thick,outside};
    }
    @SuppressWarnings("unchecked")
    private void thumbDrag69(Bundle result,String phase)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> old=prefs.getAll();
        final boolean tablet=phase.equals("thumbTablet69"),listPhase=tablet||phase.equals("thumbList69");
        prefs.edit().remove("scrollIndicators").putString("appearance","LIGHT").putInt("launchTab",0)
                .putInt("animationMode",0).putInt("frostAreas",0).putBoolean("recommend",false)
                .putBoolean("flowingHeader",false).commit();
        try{
            bindAndLaunch();
            if((activity.getResources().getConfiguration().orientation==2)!=tablet)turn38(tablet);
            android.content.res.Configuration c=activity.getResources().getConfiguration();
            require(tablet?c.smallestScreenWidthDp>=750&&c.screenWidthDp>=1200:c.screenWidthDp>=312&&c.screenWidthDp<=430,
                    "native target portrait phone or true tablet landscape reference geometry for thumb touch");
            Class<?> cls=activity.getClass();
            Class<?> nb=loader.loadClass(context.getPackageName()+".NativeScrollBars");
            Method bounds=method(nb,"bounds",android.view.View.class);
            Method refresh=method(nb,"refresh",cls,android.view.View.class);
            android.view.View root=(android.view.View)field(activity,"root");
            long code=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
            String prefix="thumb69-"+code+"-"+phase+"-";
            if(listPhase){
                Object d=field(activity,"discover");
                Class<?> track=loader.loadClass(context.getPackageName()+".Track");
                List<Object> fixture=new ArrayList<>();
                for(int i=0;i<66;i++)fixture.add(savedFixture(track,769160L+i));
                final android.widget.ListView list=(android.widget.ListView)field(d,"list");
                ui(()->{((android.util.LruCache<String,List<?>>)field(d,"pages")).put("feed:0",fixture);return null;});
                if(tablet)ui(()->{method(cls,"openDiscover").invoke(activity);return null;});
                else{
                    android.view.View[] tabs=(android.view.View[])field(activity,"destinations");
                    tapDock67(tabs[1]);
                    await(tabs[1]::isSelected,"touch selects actual Discover dock");
                }
                ui(()->{method(d.getClass(),"reload",boolean.class).invoke(d,false);return null;});
                await(()->list.isShown()&&list.getCount()>=66&&list.canScrollVertically(1),"real Discover adapter long offline feed");
                Thread.sleep(480);
                if(tablet){
                    android.widget.ScrollView inspector=(android.widget.ScrollView)field(d,"inspector");
                    require(inspector!=null,"actual discover tablet inspector");
                    Class<?> ci=loader.loadClass(context.getPackageName()+".CatalogItem");
                    Constructor<?> item=ci.getDeclaredConstructor(int.class,long.class,String.class,String.class,String.class,String.class);
                    item.setAccessible(true);
                    Object detail=item.newInstance(3,769920L,"","QA local fixture artist","","Offline fixture");
                    ui(()->{setField(d,"detail",detail);method(d.getClass(),"markCollection").invoke(d);return null;});
                    await(inspector::isShown,"actual Discover inspector has opened for local offline fixture");
                    attachHomeTail65(inspector);
                    await(()->inspector.canScrollVertically(1)&&list.canScrollVertically(1),"independent simultaneous real overflow");
                    String left0=stableOffset68(inspector);
                    thumbAxis69(list,false,bounds,prefix+"discover",result);
                    String left1=stableOffset68(inspector);
                    require(left0.equals(left1),"active main thumb never changes compact inspector viewport "+left0+">"+left1);
                    String right0=stableOffset68(list);
                    thumbAxis69(inspector,false,bounds,prefix+"inspector",result);
                    thumbCancel69(inspector,bounds,prefix+"inspector",result);
                    String right1=stableOffset68(list);
                    require(right0.equals(right1),"active/canceled inspector touch never changes main Discover viewport "+right0+">"+right1);
                    result.putString(prefix+"independent","inspector="+left0+">"+left1+" list="+right0+">"+right1);
                    thumbDisabled69(list,false,root,refresh,bounds,prefs,prefix+"discover",result);
                    require(ui(()->thumbBounds69(bounds,inspector).isEmpty()),"global switch also disables inactive compact pane");
                }else{
                    thumbAxis69(list,false,bounds,prefix+"discover",result);
                    thumbSwipe69(list,false,Math.round(35*list.getResources().getDisplayMetrics().density));
                    thumbSettled69(list);
                    require(!ui(()->thumbBounds69(bounds,list)).isEmpty(),"ordinary-action check begins while thumb is visible");
                    tapOriginalDiscoverAction69(list,result);
                    thumbDisabled69(list,false,root,refresh,bounds,prefs,prefix+"discover",result);
                }
                return;
            }
            final android.widget.ScrollView home=(android.widget.ScrollView)field(activity,"home");
            final android.widget.HorizontalScrollView rail=(android.widget.HorizontalScrollView)field(home,"rail");
            Class<?> playlist=loader.loadClass(context.getPackageName()+".Playlist");
            Constructor<?> draft=playlist.getDeclaredConstructor(long.class,String.class,List.class);draft.setAccessible(true);
            List<Object> fixture=new ArrayList<>();
            for(int i=0;i<9;i++)fixture.add(draft.newInstance(769010L+i,"QA thumb mix "+(i+1),Arrays.asList(769100L+i)));
            ui(()->{setField(home,"personal",fixture);method(home.getClass(),"bindLists").invoke(home);return null;});
            attachHomeTail65(home);
            await(()->home.isShown()&&home.canScrollVertically(1)&&rail.isShown()&&rail.canScrollHorizontally(1),
                "native Home and its actual recommendation rail overflow");
            ui(()->{
                android.graphics.Rect r=new android.graphics.Rect(0,0,rail.getWidth(),rail.getHeight());
                home.offsetDescendantRectToMyCoords(rail,r);
                home.scrollTo(0,Math.max(0,r.top-Math.round(56*home.getResources().getDisplayMetrics().density/2)));
                return null;
            });
            Thread.sleep(510);
            int parentAt=ui(home::getScrollY);
            thumbAxis69(rail,true,bounds,prefix+"home-rail",result);
            require(parentAt==ui(home::getScrollY),"normal and thumb horizontal drags preserve Home vertical offset");
            thumbDisabled69(rail,true,root,refresh,bounds,prefs,prefix+"home-rail",result);
            ui(()->{prefs.edit().putBoolean("scrollIndicators",true).commit();refresh.invoke(null,activity,root);
                setField(home,"personal",fixture.subList(0,1));method(home.getClass(),"bindLists").invoke(home);
                rail.scrollTo(0,0);return null;});
            await(()->rail.isShown()&&!rail.canScrollHorizontally(1)&&!rail.canScrollHorizontally(-1)
                    && thumbBounds69(bounds,rail).isEmpty(),"one native Home card cannot expose thumb");
            ui(()->{home.scrollTo(0,0);return null;});Thread.sleep(350);
            thumbAxis69(home,false,bounds,prefix+"home",result);
            thumbDisabled69(home,false,root,refresh,bounds,prefs,prefix+"home",result);
        }finally{putBack(prefs,old,"scrollIndicators","appearance","launchTab","animationMode","frostAreas","recommend","flowingHeader");}
    }
    private boolean scrollIndicator69(android.view.View view)throws Exception{
        Class<?> nb=loader.loadClass(context.getPackageName()+".NativeScrollBars");
        try{
            return Boolean.TRUE.equals(method(nb,"enabled",android.view.View.class).invoke(null,view));
        }catch(NoSuchMethodException old){
            return view.isHorizontalScrollBarEnabled() || view.isVerticalScrollBarEnabled();
        }
    }
    private android.graphics.Rect thumbBounds69(Method bounds,android.view.View view)throws Exception{
        Object r=bounds.invoke(null,view);
        return r instanceof android.graphics.Rect?new android.graphics.Rect((android.graphics.Rect)r):new android.graphics.Rect();
    }
    private int[] thumbView69(android.view.View view)throws Exception{
        return ui(()->{
            int[] at=new int[2];view.getLocationOnScreen(at);
            android.graphics.Rect clip=new android.graphics.Rect();
            require(view.getGlobalVisibleRect(clip),"touch target is visible in actual window");
            return new int[]{at[0],at[1],view.getWidth(),view.getHeight(),clip.left,clip.top,clip.right,clip.bottom};
        });
    }
    private void thumbAxis69(android.view.View v,boolean horizontal,Method bounds,String stem,Bundle report)throws Exception{
        final float den=v.getResources().getDisplayMetrics().density;
        final String normalStart=ui(()->barOffset68(v));
        // Genuine body scroll awakens the thumb before its normal fade timeout.
        thumbSwipe69(v,horizontal,Math.round(36*den));
        await(()->!barOffset68(v).equals(normalStart),"ordinary scroll interaction already worked");
        String settled=thumbSettled69(v);
        android.graphics.Rect thumb=ui(()->thumbBounds69(bounds,v));
        require(!thumb.isEmpty(),"native drawn thumb is hittable shortly after actual scroll");
        int[] a=thumbView69(v);
        int tx=a[0]+thumb.centerX()-(horizontal || v instanceof android.widget.ListView?0:Math.round(7*den));
        int ty=a[1]+thumb.centerY()-(horizontal?Math.round(5*den):0);
        require(tx>=a[4]&&tx<a[6]&&ty>=a[5]&&ty<a[7],"actual thumb hit lies inside visible scroll owner");
        final String atDown=ui(()->barOffset68(v));
        int min=horizontal?a[4]+1:a[5]+1,max=horizontal?a[6]-2:a[7]-2,start=horizontal?tx:ty;
        int mid=start+Math.max(3,(max-start)/3);
        int at=start;
        long down=android.os.SystemClock.uptimeMillis();
        sendMotion66(down,tx,ty,MotionEvent.ACTION_DOWN);
        require(ui(()->thumbOwner69(v)),"real pointer-down captured only by the painted owner's thumb: "+stem
                +" local="+thumb+" viewport="+Arrays.toString(a)+" pointer="+tx+"/"+ty
                +" scroll="+atDown+" current="+ui(()->thumbBounds69(bounds,v))
                +" focus="+ui(v::hasWindowFocus)+" rect="+ui(()->{
                    android.graphics.Rect r=new android.graphics.Rect();v.getLocalVisibleRect(r);return r;
                }));
        require(atDown.equals(ui(()->barOffset68(v))),"grabbing the thumb alone cannot jump content: settled="+settled+", before="+atDown+", down="+ui(()->barOffset68(v)));
        String forward,edge,reverse;
        try{
            for(int step=1;step<=5;step++){
                at=start+(mid-start)*step/5;
                sendMotion66(down,horizontal?at:tx,horizontal?ty:at,MotionEvent.ACTION_MOVE);
                Thread.sleep(65);
            }
            await(()->!barOffset68(v).equals(atDown),"thumb-only slow move scrolls the actual content");
            forward=ui(()->barOffset68(v));
            long hold=v.getScrollBarDefaultDelayBeforeFade()+v.getScrollBarFadeDuration()+330L;
            Thread.sleep(hold);
            android.graphics.Rect held=ui(()->thumbBounds69(bounds,v));
            require(!held.isEmpty()&&forward.equals(ui(()->barOffset68(v))),"holding thumb past normal fade stays visible and stationary: "+stem+" bounds="+held+" scroll "+forward+">"+ui(()->barOffset68(v)));
            snapshot51(stem+"-held");
            at=max;sendMotion66(down,horizontal?at:tx,horizontal?ty:at,MotionEvent.ACTION_MOVE);
            await(()->!canThumbScroll69(v,horizontal,1),"thumb physically reaches native end");
            edge=ui(()->barOffset68(v));Thread.sleep(180);
            snapshot51(stem+"-end");
            at=min;sendMotion66(down,horizontal?at:tx,horizontal?ty:at,MotionEvent.ACTION_MOVE);
            await(()->!canThumbScroll69(v,horizontal,-1),"same pointer reversed to opposite native endpoint");
            reverse=ui(()->barOffset68(v));Thread.sleep(180);
            snapshot51(stem+"-reverse");
            report.putString(stem+"-drag",atDown+">"+forward+">"+edge+">"+reverse+
                    " boundsLocal="+thumb+" heldLocal="+held+" viewport="+Arrays.toString(a)+" holdMs="+hold);
        }finally{sendMotion66(down,horizontal?at:tx,horizontal?ty:at,MotionEvent.ACTION_UP);}
        await(()->thumbBounds69(bounds,v).isEmpty(),"released thumb naturally fades and is no longer an invisible hit target");
        final String after=ui(()->barOffset68(v));
        require(after.equals(reverse),"thumb release does not hand gesture to a content fling: "+reverse+">"+after);
        snapshot51(stem+"-released");
    }
    private String thumbSettled69(android.view.View pane)throws Exception{
        // Two unchanged compositor intervals, not the longer tablet reflow
        // debounce: we intentionally grab before the live thumb fades.
        String prev=ui(()->barOffset68(pane));
        int equal=0;
        for(int i=0;i<12;i++){
            Thread.sleep(33);
            String now=ui(()->barOffset68(pane));
            if(now.equals(prev)){
                if(++equal>=3)return now;
            }else equal=0;
            prev=now;
        }
        throw new AssertionError("body scroll too fast to exercise stationary thumb grab: "+prev);
    }
    private void tapOriginalDiscoverAction69(android.widget.ListView list,Bundle report)throws Exception{
        android.view.View button=ui(()->{
            android.graphics.Rect rectangle=new android.graphics.Rect();
            if(!list.getGlobalVisibleRect(rectangle))return null;
            for(int i=1;i<list.getChildCount()-1;i++){
                android.view.View item=findRowAction69(list.getChildAt(i));
                android.graphics.Rect r=new android.graphics.Rect();
                if(item!=null&&item.getGlobalVisibleRect(r)&&rectangle.contains(r.centerX(),r.centerY()))return item;
            }
            return null;
        });
        require(button!=null,"ordinary visible Discover row had its original action");
        final int[] point=ui(()->{
            int[] xy=new int[2];button.getLocationOnScreen(xy);
            return new int[]{xy[0]+button.getWidth()/2,xy[1]+button.getHeight()/2};
        });
        final String at=ui(()->barOffset68(list));
        long tap=android.os.SystemClock.uptimeMillis();
        sendMotion66(tap,point[0],point[1],MotionEvent.ACTION_DOWN,false);
        sendMotion66(tap,point[0],point[1],MotionEvent.ACTION_UP,false);
        await(()->{
            android.app.Dialog d=(android.app.Dialog)field(activity,"sheet");
            return d!=null&&d.isShowing();
        },"real original Discover row action opens its sheet, not a track jump");
        ui(()->{((android.app.Dialog)field(activity,"sheet")).dismiss();return null;});
        await(list::hasWindowFocus,"row options sheet dismissed");
        require(at.equals(ui(()->barOffset68(list))),"ordinary action left the list at identical position");
        report.putString("discoverThumb69HistoricAction","native more action opened and closed; scroll registration unchanged");
    }
    private android.view.View findRowAction69(android.view.View v){
        if(v instanceof android.widget.ImageButton&&"\u6b4c\u66f2\u64cd\u4f5c".contentEquals(
                v.getContentDescription()==null?"":v.getContentDescription()))return v;
        if(v instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                android.view.View hit=findRowAction69(group.getChildAt(i));if(hit!=null)return hit;
            }
        }
        return null;
    }
    private boolean thumbOwner69(android.view.View v)throws Exception {
        Class<?> nb=loader.loadClass(context.getPackageName()+".NativeScrollBars");
        return Boolean.TRUE.equals(method(nb,"activeInside",android.view.View.class).invoke(null,v));
    }
    private boolean canThumbScroll69(android.view.View v,boolean horizontal,int direction){
        return horizontal?v.canScrollHorizontally(direction):v.canScrollVertically(direction);
    }
    private void thumbDisabled69(android.view.View v,boolean horizontal,android.view.View root,Method refresh,Method bounds,
                                 SharedPreferences prefs,String stem,Bundle report)throws Exception{
        ui(()->{prefs.edit().putBoolean("scrollIndicators",false).commit();refresh.invoke(null,activity,root);return null;});
        Method enabled=method(bounds.getDeclaringClass(),"enabled",android.view.View.class);
        await(()->thumbBounds69(bounds,v).isEmpty()&&!(Boolean)enabled.invoke(null,v),
                "OFF immediately hides actual thumb and its pointer target");
        require(ui(v::isShown)&&ui(v::hasWindowFocus),"OFF test keeps original route visible and focused");
        String prior=ui(()->barOffset68(v));
        thumbSwipe69(v,horizontal,Math.round(45*v.getResources().getDisplayMetrics().density));
        await(()->!barOffset68(v).equals(prior),"disabled indicator leaves underlying normal swipe unchanged");
        require(ui(()->thumbBounds69(bounds,v).isEmpty()),"disabled scrollbar cannot awaken on ordinary touch");
        snapshot51(stem+"-disabled");
        report.putString(stem+"-disabled","unbounded/no visible thumb "+prior+">"+ui(()->barOffset68(v)));
    }
    private void thumbCancel69(android.view.View view,Method bounds,String stem,Bundle report)throws Exception{
        final float scale=view.getResources().getDisplayMetrics().density;
        thumbSwipe69(view,false,Math.round(35*scale));
        android.graphics.Rect rect=ui(()->thumbBounds69(bounds,view));
        require(!rect.isEmpty(),"visible thumb before cancellation test");
        int[] xy=thumbView69(view);
        int x=xy[0]+rect.centerX(), y=xy[1]+rect.centerY(), yy=Math.min(xy[7]-2,y+Math.round(42*scale));
        String first=ui(()->barOffset68(view));
        long down=android.os.SystemClock.uptimeMillis();
        sendMotion66(down,x,y,MotionEvent.ACTION_DOWN,false);
        String during;
        try{
            for(int i=1;i<=4;i++){
                sendMotion66(down,x,y+(yy-y)*i/4f,MotionEvent.ACTION_MOVE);
                Thread.sleep(45);
            }
            await(()->!barOffset68(view).equals(first),"real compact thumb is dragging prior to ACTION_CANCEL");
            during=ui(()->barOffset68(view));
            snapshot51(stem+"-before-cancel");
        }finally{sendMotion66(down,x,yy,MotionEvent.ACTION_CANCEL);}
        await(()->thumbBounds69(bounds,view).isEmpty(),"action cancel relinquishes thumb ownership and fades");
        String after=ui(()->barOffset68(view));
        require(after.equals(during),"canceled drag does not launch a fling or jump: "+during+">"+after);
        snapshot51(stem+"-canceled");
        thumbSwipe69(view,false,Math.round(34*scale));
        await(()->!barOffset68(view).equals(after),"real next pointer resumes independent content after cancellation");
        report.putString(stem+"-cancel",first+">"+during+">"+after+">"+ui(()->barOffset68(view)));
    }
    private void thumbSwipe69(android.view.View view,boolean horizontal,int change)throws Exception{
        int[] r=thumbView69(view);
        float x=r[4]+(r[6]-r[4])*.64f,y=r[5]+(r[7]-r[5])*.68f;
        long down=android.os.SystemClock.uptimeMillis();
        sendMotion66(down,x,y,MotionEvent.ACTION_DOWN,false);
        for(int i=1;i<=8;i++){
            float delta=change*i/8f;
            sendMotion66(down,x-(horizontal?delta:0),y-(horizontal?0:delta),MotionEvent.ACTION_MOVE,i!=1);
            Thread.sleep(24);
        }
        Thread.sleep(115);
        sendMotion66(down,x-(horizontal?change:0),y-(horizontal?0:change),MotionEvent.ACTION_UP);
    }
    private void homeViewport65(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> prior=prefs.getAll();
        prefs.edit().putInt("launchTab",0).putInt("animationMode",2).putBoolean("recommend",false).remove("homeAutoTop").commit();
        try{
            bindAndLaunch();
            if(activity.getResources().getConfiguration().orientation!=android.content.res.Configuration.ORIENTATION_PORTRAIT)turn38(false);
            Class<?> cls=activity.getClass();
            final Method navigate=method(cls,"navigate",int.class,int.class);
            final android.widget.ScrollView initial=(android.widget.ScrollView)field(activity,"home");
            attachHomeTail65(initial);
            final android.view.View picks=((android.view.View[])field(initial,"sections"))[3];
            final float density=initial.getResources().getDisplayMetrics().density;
            final int offset=Math.round(12*density);
            require(ui(initial::getScrollY)==0,"fresh Home is at top before any route");
            final int initialTop=ui(()->{
                int coordinate=(Integer)method(initial.getClass(),"sectionTop",android.view.View.class).invoke(initial,picks);
                initial.scrollTo(0,coordinate+offset);
                return coordinate;
            });
            require(initialTop>Math.round(70*density),"test uses a real heading well below top");
            final int before=initialTop+offset;
            await(()->initial.isShown() && initial.getScrollY()==before,"initial Home is scrollable");
            ui(()->{method(cls,"drawerSettings",int.class).invoke(activity,4);return null;});
            await(()->(boolean)method(cls,"settingsActive").invoke(activity),"settings over Home with ON");
            ui(()->{activity.onBackPressed();return null;});
            await(()->initial.isShown() && initial.getScrollY()==before,"dismissing settings with ON does not reset Home");
            ui(()->{navigate.invoke(activity,1,0);navigate.invoke(activity,0,0);return null;});
            await(()->initial.isShown() && initial.getScrollY()==0,"default ON returns Home to top");
            ui(()->{initial.scrollTo(0,before);method(cls,"drawerSettings",int.class).invoke(activity,4);return null;});
            tapNamed((android.view.View)field(activity,"settings"),"首页自动回正");
            require(!prefs.getBoolean("homeAutoTop",true),"UI toggle stores OFF");
            ui(()->{method(cls,"closeSettings").invoke(activity);return null;});
            await(()->initial.isShown() && initial.getScrollY()==before,"settings itself preserves Home");
            for(int n=0;n<2;n++){
                ui(()->{navigate.invoke(activity,1,0);return null;});
                await(()->!initial.isShown(),"left Home for Discover");
                ui(()->{navigate.invoke(activity,0,0);return null;});
                await(initial::isShown,"returned via Home navigation target");
                require(Math.abs(ui(initial::getScrollY)-before)<=1,"Home tab preserves viewport, pass "+n);
            }
            ui(()->{method(cls,"drawerSettings",int.class).invoke(activity,4);return null;});
            await(()->(boolean)method(cls,"settingsActive").invoke(activity),"settings active");
            ui(()->{method(cls,"closeSettings").invoke(activity);return null;});
            await(initial::isShown,"Home after settings");
            require(Math.abs(ui(initial::getScrollY)-before)<=1,"settings round trip preserves viewport");
            ui(()->{
                method(cls,"searchPanel",android.view.View.class,android.view.View.class,String.class).invoke(
                        activity,field(activity,"header"),field(activity,"homePlatform"),"");
                return null;
            });
            Object finder=field(activity,"finder");
            await(()->(boolean)method(finder.getClass(),"open").invoke(finder),"Home search overlay opened");
            ui(()->{activity.onBackPressed();return null;});
            await(()->!(boolean)method(finder.getClass(),"open").invoke(finder),"Home search overlay dismissed");
            require(Math.abs(ui(initial::getScrollY)-before)<=1,"search overlay round trip preserves viewport");
            ui(()->{method(cls,"openList",long.class,boolean.class).invoke(activity,0L,true);return null;});
            await(()->!initial.isShown(),"entered favorites detail from Home");
            ui(()->{activity.onBackPressed();return null;});
            await(initial::isShown,"Home after favorites back");
            require(Math.abs(ui(initial::getScrollY)-before)<=1,"return from a playlist preserves viewport");
            final int added=Math.round(96*density);
            final android.view.View delayed=ui(()->{
                android.view.ViewGroup parent=(android.view.ViewGroup)picks.getParent();
                android.view.View spacer=new android.view.View(activity);
                parent.addView(spacer,parent.indexOfChild(picks),new android.view.ViewGroup.LayoutParams(-1,added));
                return spacer;
            });
            await(()->delayed.getHeight()==added,"delayed content above native picks heading measured");
            final int adjusted=ui(initial::getScrollY);
            require(Math.abs(adjusted-before-added)<=1,"native heading remains at same viewport Y during growth; expected +"+added+" actual "+(adjusted-before));
            Bundle portrait=new Bundle();
            ui(()->{method(initial.getClass(),"save",Bundle.class).invoke(initial,portrait);return null;});
            require(portrait.getInt("homeViewportSection")==3 && Math.abs(portrait.getFloat("homeViewportOffsetDp")-12)<=1,
                    "saved position is Picks + 12dp, not stale absolute Y");
            turn38(true);
            android.widget.ScrollView landscape=(android.widget.ScrollView)field(activity,"home");
            attachHomeTail65(landscape);
            Bundle rotated=new Bundle();
            ui(()->{method(landscape.getClass(),"save",Bundle.class).invoke(landscape,rotated);return null;});
            require(rotated.getInt("homeViewportSection")==3 && Math.abs(rotated.getFloat("homeViewportOffsetDp")-12)<=1,
                    "landscape recreation retains semantic anchor even if columns overlap");
            turn38(false);
            android.widget.ScrollView returned=(android.widget.ScrollView)field(activity,"home");
            attachHomeTail65(returned);
            android.view.View restored=((android.view.View[])field(returned,"sections"))[3];
            final int restoredTop=ui(()->(Integer)method(returned.getClass(),"sectionTop",android.view.View.class).invoke(returned,restored));
            require(Math.abs(ui(returned::getScrollY)-restoredTop-offset)<=1,
                    "portrait after rotate returns to original heading offset in its new layout");
            require(!prefs.getBoolean("homeAutoTop",true),"OFF survives Activity recreation");
            ui(()->{navigate.invoke(activity,0,0);return null;});
            await(()->returned.getScrollY()==0,"active Home reselect intentionally scrolls to top");
            result.putBoolean("defaultOnAndSavedOff",true);
            result.putInt("startScrollY",before);
            result.putInt("growthPx",added);
            result.putInt("viewportAfterGrowthPx",adjusted);
            result.putFloat("restoredSectionOffsetDp",rotated.getFloat("homeViewportOffsetDp"));
            result.putString("viewportPaths","cold Home at top; Discover/Home twice; Settings; search; Favorites back; delayed layout; rotation each way; active reselect");
        }finally{putBack(prefs,prior,"launchTab","animationMode","recommend","homeAutoTop");}
    }

    /** Supply enough scroll range without injecting account records or relying on live network. */
    private void attachHomeTail65(android.widget.ScrollView home)throws Exception{
        android.view.View tail=ui(()->{
            android.view.ViewGroup child=(android.view.ViewGroup)home.getChildAt(0);
            android.view.View filler=new android.view.View(activity);
            child.addView(filler,new android.view.ViewGroup.LayoutParams(-1,Math.round(900*home.getResources().getDisplayMetrics().density)));
            return filler;
        });
        await(()->tail.getHeight()>0,"Home fixture tail is laid out");
    }

    private void frostScroll62(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> prior=prefs.getAll();
        prefs.edit().putInt("launchTab",0).putInt("frostAreas",511).putInt("animationMode",0)
                .putBoolean("flowingHeader",false).putBoolean("playlistBackground",false).putBoolean("recommend",false).commit();
        try{
            bindAndLaunch();
            Class<?> cls=activity.getClass();
            Object mode=field(activity,"appearance");
            Method setMode=method(cls,"appearance",mode.getClass());
            try{
                for(int theme:new int[]{1,2}){
                    final String themed=theme==1?"light":"dark";
                    ui(()->{setMode.invoke(activity,mode.getClass().getEnumConstants()[theme]);
                        method(cls,"restoreDailyHome").invoke(activity);return null;});
                    Thread.sleep(450);
                    android.widget.ScrollView home=(android.widget.ScrollView)field(activity,"home");
                    frostScrollPixels62(home,(android.view.View)field(activity,"header"),"home-"+themed,result);
                    ui(()->{method(cls,"drawerSettings",int.class).invoke(activity,4);return null;});
                    Thread.sleep(550);
                    Object settings=field(activity,"settings");
                    frostScrollPixels62((android.widget.ScrollView)field(settings,"scroll"),
                            (android.view.View)field(settings,"header"),"settings-"+themed,result);
                    ui(()->{method(cls,"closeSettings").invoke(activity);return null;});
                }
            }finally{ui(()->{setMode.invoke(activity,mode);return null;});}
        }finally{putBack(prefs,prior,"launchTab","frostAreas","animationMode","flowingHeader","playlistBackground","recommend","appearance");}
    }
    private void frostScrollPixels62(android.widget.ScrollView scrolling,android.view.View bar,String label,Bundle result)throws Exception{
        android.view.ViewGroup content=(android.view.ViewGroup)scrolling.getChildAt(0);
        final float dp=scrolling.getResources().getDisplayMetrics().density;
        final android.view.View marker=new android.view.View(activity);
        final android.view.View extra=new android.view.View(activity);
        final Method toggle=method(bar.getClass(),"setFrosted",boolean.class);
        final int[] loc=new int[2],start=new int[2],target=new int[2];
        final int arm=Math.round(42*dp);
        ui(()->{
            content.addView(marker,0,new android.view.ViewGroup.LayoutParams(-1,Math.round(235*dp)));
            content.addView(extra,new android.view.ViewGroup.LayoutParams(-1,Math.round(630*dp)));
            toggle.invoke(bar,false);return null;
        });
        try{
            await(()->marker.getHeight()>0 && extra.getHeight()>0,"layout of physical contrast row "+label);
            final int center=ui(()->{
                int mid=Math.round(marker.getWidth()*.50f);
                marker.setForeground(new EdgeTarget60(mid,arm));
                bar.getLocationOnScreen(loc);scrolling.getLocationOnScreen(start);
                require(loc[1]+bar.getHeight()==start[1],"original toolbar boundary "+label+" bar="+loc[1]+"/"+bar.getHeight()+" viewport="+start[1]);
                marker.getLocationOnScreen(target);
                scrolling.scrollTo(0,scrolling.getScrollY()+target[1]-start[1]+bar.getHeight()+Math.round(30*dp));
                marker.postInvalidateOnAnimation();
                return mid;
            });
            final int boundary=loc[1]+bar.getHeight();
            final int sampleX=target[0]+center+Math.round(17*dp);
            android.graphics.Bitmap before=stableFrostScreen62(sampleX,boundary+15,label);
            try{
                ui(()->{toggle.invoke(bar,true);return null;});
                await(()->field(bar,"hardware")!=null,"native frosted ScrollView actually draws "+label);
                Thread.sleep(530);
                android.graphics.Bitmap after=stableFrostScreen62(sampleX,boundary+15,label);
                try{
                    int width=after.getWidth(),height=after.getHeight(),inside=0,outside=0;
                    int[] a=new int[width],b=new int[width];
                    for(int y=Math.max(0,loc[1]-6);y<height-48;y++){
                        before.getPixels(a,0,width,0,y,width,1);after.getPixels(b,0,width,0,y,width,1);
                        for(int x=0;x<width;x++){
                            int m=a[x],n=b[x];
                            int d=Math.abs((m&255)-(n&255))+Math.abs((m>>8&255)-(n>>8&255))+Math.abs((m>>16&255)-(n>>16&255));
                            if(d<=6)continue;
                            if(y>=loc[1]&&y<boundary&&x>=loc[0]&&x<loc[0]+bar.getWidth())inside++;
                            else outside++;
                        }
                    }
                    int sum=0,n=0;
                    for(int x=sampleX-Math.round(4*dp);x<sampleX+Math.round(7*dp);x++)
                        for(int dy=1;dy<=3;dy++){sum+=Math.abs(luma60(after.getPixel(x,boundary-dy))-luma60(after.getPixel(x,boundary+dy-1)));n++;}
                    int crossing=sum*100/Math.max(1,n);
                    result.putString(label,"inside="+inside+" outside="+outside+" boundaryLumaMADx100="+crossing);
                    BitmapSave(before,width,height,"frost62-"+label+"-clear");
                    BitmapSave(after,width,height,"frost62-"+label+"-frost");
                    require(inside>100 && outside==0 && crossing<800,
                            "actual continuously scrolled view stays inside its original header "+label);
                }finally{after.recycle();}
            }finally{before.recycle();}
        }finally{ui(()->{content.removeView(marker);content.removeView(extra);scrolling.scrollTo(0,0);return null;});}
    }
    private android.graphics.Bitmap stableFrostScreen62(int x,int y,String label)throws Exception{
        for(int i=0;i<24;i++){
            android.graphics.Bitmap picture=getUiAutomation().takeScreenshot();
            if(picture!=null){
                if((picture.getPixel(x,y)&0xffffff)==0xe8e8e8)return picture;
                if(i==23)BitmapSave(picture,picture.getWidth(),picture.getHeight(),"frost62-"+label+"-not-ready");
                picture.recycle();
            }
            Thread.sleep(110);
        }
        throw new AssertionError("physical scrolled target not yet drawn: "+label+" at "+x+","+y);
    }
    private void frostRestart62(Bundle result,boolean read)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        SharedPreferences checkpoint=getTargetContext().getSharedPreferences("qa62-probe-local",0);
        final int expected=511&~2&~32;
        if(read){
            require(checkpoint.getBoolean("hasOriginal",false),"checkpoint for restart test");
            try{
                require(prefs.getInt("frostAreas",-1)==expected,"checkboxes survived a stopped Android process");
                bindAndLaunch();
                Class<?> cls=activity.getClass();
                ui(()->{method(cls,"restoreDailyHome").invoke(activity);return null;});
                checkFrostArea62(activity,"header",field(activity,"home"),false);
                ui(()->{method(cls,"openDiscover").invoke(activity);return null;});
                Object d=field(activity,"discover");
                checkFrostArea62(d,"header",field(d,"list"),true);
                result.putBoolean("persistedAcrossProcess",true);
            }finally{
                SharedPreferences.Editor back=prefs.edit().putInt("launchTab",checkpoint.getInt("oldTab",0));
                if(checkpoint.getBoolean("hadMask",false))back.putInt("frostAreas",checkpoint.getInt("oldMask",511));
                else back.remove("frostAreas");
                back.commit();checkpoint.edit().clear().commit();
            }
        }else{
            checkpoint.edit().putBoolean("hasOriginal",true).putBoolean("hadMask",prefs.contains("frostAreas"))
                    .putInt("oldMask",prefs.getInt("frostAreas",511)).putInt("oldTab",prefs.getInt("launchTab",0)).commit();
            prefs.edit().putInt("frostAreas",511).putInt("launchTab",0).commit();
            bindAndLaunch();
            Class<?> cls=activity.getClass();
            android.view.ViewGroup content=(android.view.ViewGroup)field(field(activity,"settings"),"content");
            ui(()->{method(cls,"drawerSettings",int.class).invoke(activity,4);return null;});
            await(()->named(content,"顶栏渐进模糊 · 可多选")!=null,"settings frost chooser");
            android.view.ViewGroup panel=(android.view.ViewGroup)content.getChildAt(content.indexOfChild(named(content,"顶栏渐进模糊 · 可多选"))+1);
            tapNamed(panel,"首页");tapNamed(panel,"搜索");
            require(prefs.getInt("frostAreas",511)==expected,"two actual UI checkbox changes");
            Thread.sleep(300);result.putInt("maskBeforeForceStop",expected);
        }
    }
    private int maskForLibraryOff62(SharedPreferences prefs){return prefs.getInt("frostAreas",511)&~128;}
    private void rotateDock59(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> before=prefs.getAll();
        prefs.edit().putBoolean("dockPlaylist",true).putInt("launchTab",0)
                .putString("dockTarget","local:0").putString("dockTitle","我喜欢")
                .putBoolean("dockPlaylistLogo",false).putBoolean("dockPlaylistNavigation",false).commit();
        try{
            bindAndLaunch();
            tapNamed((android.view.View)field(activity,"dock"),"我喜欢");
            checkDockChrome(false,false,true);
            turn38(true);checkDockChrome(false,false,true);
            turn38(false);checkDockChrome(false,false,true);
            require(!prefs.getBoolean("dockPlaylistLogo",true),"migrated logo preference survived orientation changes");
            result.putBoolean("rotationAndPersistedUiChoices",true);
        }finally{
            putBack(prefs,before,"dockPlaylist","launchTab","dockTarget","dockTitle","dockPlaylistLogo","dockPlaylistNavigation");
        }
    }
    private void settingsReturn59(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> prior=prefs.getAll();
        prefs.edit().putInt("launchTab",0).putInt("animationMode",0).commit();
        try{
            bindAndLaunch();
            Class<?> cls=activity.getClass();
            Object settings=field(activity,"settings");
            Method drawer=method(cls,"drawerSettings",int.class);
            Object old=field(activity,"appearance");
            Method appearance=method(cls,"appearance",old.getClass());
            ui(()->{drawer.invoke(activity,0);return null;});
            boolean split=(boolean)field(settings,"split");
            if(split){
                tapNamed((android.view.View)settings,"云端与标记");
                await(()->(int)method(settings.getClass(),"page").invoke(settings)==5,"side selector goes to Cloud");
                tapNamed((android.view.View)settings,"界面与交互");
                require((int)field(settings,"returnKey")==-1 && ((Collection<?>)field(settings,"parents")).isEmpty(),
                        "split side selector is not a pushed settings row");
                result.putBoolean("splitSelectorsNotPushed",true);
                return;
            }
            String[] labels={"界面与交互","云端与标记","播放设置","下载与缓存","均衡器","MIDI 音色","关于 Relaxer"};
            int[] ids={4,5,6,7,1,2,3};
            android.widget.ScrollView scroll=(android.widget.ScrollView)field(settings,"scroll");
            int count=0;
            try{
                for(int i=0;i<labels.length;i++){
                    final int key=ids[i];
                    final Object mode=old.getClass().getEnumConstants()[i%2==0?1:2];
                    ui(()->{appearance.invoke(activity,mode);return null;});
                    Thread.sleep(220);
                    ui(()->{if(key==3)scroll.scrollTo(0,scroll.getChildAt(0).getHeight());return null;});
                    int expectedY=scroll.getScrollY();
                    tapNamed((android.view.View)settings,labels[i]);
                    await(()->(int)method(settings.getClass(),"page").invoke(settings)==key,"pushed real settings row "+key);
                    if(i%2==0)tapNamed((android.view.View)field(settings,"header"),"返回");
                    else ui(()->{activity.onBackPressed();return null;});
                    await(()->{
                        android.view.View row=(android.view.View)field(settings,"returnRow");
                        boolean pulse=row!=null && row==((android.util.SparseArray<?>)field(settings,"enteringRows")).get(key)
                                && row.getForeground()!=null && field(settings,"returnMotion")!=null;
                        if((int)field(settings,"returnKey")!=key || !pulse)return false;
                        if(expectedY>0)require(Math.abs(scroll.getScrollY()-expectedY)<3,"prior scroll preserved when row already visible");
                        return true;
                    },"only the actual source row acquires its native return foreground "+key);
                    await(()->(int)field(settings,"returnKey")==-1 && field(settings,"returnRow")==null,"pulse completes and clears");
                    count++;
                }
                ui(()->{scroll.scrollTo(0,0);return null;});
                tapNamed((android.view.View)settings,"定时关闭");
                await(()->((android.app.Dialog)field(activity,"sheet")).isShowing(),"modal example opens");
                ui(()->{((android.app.Dialog)field(activity,"sheet")).dismiss();return null;});
                require((int)field(settings,"returnKey")==-1,"modal dismissal has no returning-row pulse");
                ui(()->{prefs.edit().putInt("animationMode",2).commit();return null;});
                tapNamed((android.view.View)settings,"界面与交互");
                ui(()->{activity.onBackPressed();return null;});
                await(()->(int)method(settings.getClass(),"page").invoke(settings)==0,"reduced motion returns to settings");
                require((int)field(settings,"returnKey")==-1,"stop motion avoids flash");
                result.putInt("returnRowsVerified",count);
                result.putBoolean("toolbarAndSystemBack",true);
                result.putBoolean("modalAndReducedMotion",true);
            }finally{ui(()->{appearance.invoke(activity,old);return null;});}
        }finally{putBack(prefs,prior,"launchTab","animationMode","appearance");}
    }
    private void frostGradient60(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> old=prefs.getAll();
        prefs.edit().putInt("animationMode",0).putInt("launchTab",0).putBoolean("dockPlaylist",true)
                .putBoolean("dockPlaylistLogo",true).putString("dockTarget","local:0")
                .putString("dockTitle","我喜欢").putBoolean("flowingHeader",false).putBoolean("playlistBackground",false).commit();
        try{
            bindAndLaunch();
            long code=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
            result.putLong("candidateCode",code);
            result.putInt("widthDp",activity.getResources().getConfiguration().screenWidthDp);
            Class<?> cls=activity.getClass();
            Object source=field(service,"db"), dockPrefs=field(activity,"dockPrefs");
            Object oldMode=field(activity,"appearance");
            Method mode=method(cls,"appearance",oldMode.getClass()), apply=method(cls,"refreshDock");
            Method target=method(dockPrefs.getClass(),"target",String.class,String.class);
            Class<?> track=loader.loadClass(context.getPackageName()+".Track");
            long base=8_999_760_001L,list=-1;
            Uri file=(Uri)field(fixture(track,base,"Edge test",1800),"uri");
            android.database.sqlite.SQLiteDatabase d=qaDb();
            ArrayList<Long> ids=new ArrayList<>();
            try{
                d.beginTransaction();
                try{
                    for(int i=0;i<22;i++){
                        long id=base+i;ids.add(id);
                        d.execSQL("INSERT INTO tracks(id,uri,title,artist,album,duration) VALUES(?,?,?,?,?,?)",
                                new Object[]{id,file.toString()+"#"+i,"测量片段 "+i,"QA","",1800});
                    }
                    d.setTransactionSuccessful();
                }finally{d.endTransaction();}
                list=(long)method(source.getClass(),"writePlaylist",long.class,String.class,List.class,boolean.class)
                        .invoke(source,-1L,"边缘对照",ids,false);
                final long id=list;
                method(service.getClass(),"refresh",Runnable.class).invoke(service,(Runnable)null);
                await(()->method(service.getClass(),"playlist",long.class).invoke(service,id)!=null,"contrast fixture indexed");
                ui(()->{
                    target.invoke(dockPrefs,"local:"+id,"边缘对照");
                    apply.invoke(activity);
                    method(cls,"openDockPlaylist").invoke(activity);return null;
                });
                checkDockChrome(false,true,true);
                android.widget.ListView rows=(android.widget.ListView)field(activity,"songs");
                android.view.View bar=(android.view.View)field(activity,"header");
                boolean scrollBars=rows.isVerticalScrollBarEnabled();
                ui(()->{rows.setVerticalScrollBarEnabled(false);return null;});
                try{
                    for(int theme:new int[]{1,2}){
                        ui(()->{mode.invoke(activity,oldMode.getClass().getEnumConstants()[theme]);rows.setSelectionFromTop(4,0);return null;});
                        measureGradient60(rows,bar,theme==1?"light":"dark",code,result);
                    }
                }finally{
                    ui(()->{rows.setVerticalScrollBarEnabled(scrollBars);mode.invoke(activity,oldMode);return null;});
                }
            }finally{
                if(list>0)d.delete("playlists","id=?",new String[]{Long.toString(list)});
                d.delete("tracks","id BETWEEN ? AND ?",new String[]{Long.toString(base),Long.toString(base+21)});
                new File(file.getPath()).delete();
            }
        }finally{putBack(prefs,old,"animationMode","launchTab","dockPlaylist","dockPlaylistLogo",
                "dockTarget","dockTitle","flowingHeader","playlistBackground","appearance");}
    }
    private static final class EdgeTarget60 extends android.graphics.drawable.Drawable{
        final int edge,arm;
        final android.graphics.Paint p=new android.graphics.Paint();
        EdgeTarget60(int edge,int arm){this.edge=edge;this.arm=arm;}
        @Override public void draw(android.graphics.Canvas c){
            android.graphics.Rect r=getBounds();
            p.setColor(0xff202020);c.drawRect(edge-arm,r.top,edge,r.bottom,p);
            p.setColor(0xffe8e8e8);c.drawRect(edge,r.top,edge+arm,r.bottom,p);
        }
        @Override public void setAlpha(int alpha){}
        @Override public void setColorFilter(android.graphics.ColorFilter filter){}
        @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
    }
    private void measureGradient60(android.widget.ListView rows,android.view.View bar,String theme,long code,Bundle result)throws Exception{
        await(()->rows.isShown() && rows.getFirstVisiblePosition()==4 && rows.getChildCount()>0,"visible contrast row");
        int h=ui(()->rows.getChildAt(0).getHeight());
        ui(()->{rows.setSelectionFromTop(4,-h+3);return null;});
        await(()->rows.getFirstVisiblePosition()==4 && rows.getChildAt(0).getTop()<=-h+5,"scrolled test edge behind toolbar");
        float density=activity.getResources().getDisplayMetrics().density;
        final android.view.View item=ui(()->rows.getChildAt(0));
        final int edge=Math.round(item.getWidth()*.53f);
        final int arm=Math.round(57*density);
        final int[] loc=new int[2],viewport=new int[2],head=new int[2];
        final Method toggle=method(bar.getClass(),"setFrosted",boolean.class);
        final Object saved=ui(item::getForeground);
        final EdgeTarget60 stripe=new EdgeTarget60(edge,arm);
        ui(()->{
            rows.getLocationOnScreen(viewport);bar.getLocationOnScreen(head);
            loc[0]=viewport[0]+item.getLeft()+edge;
            loc[1]=bar.getHeight()-(rows.getListPaddingTop()-item.getTop());
            item.setForeground(stripe);
            toggle.invoke(bar,false);
            return null;
        });
        Thread.sleep(1300);
        android.graphics.Bitmap clear=getUiAutomation().takeScreenshot();
        ui(()->{toggle.invoke(bar,true);return null;});
        Thread.sleep(300);
        android.graphics.Bitmap applied=getUiAutomation().takeScreenshot();
        try{
            int[] ys={head[1]+Math.round(bar.getHeight()*.88f),
                    head[1]+Math.max(Math.round(bar.getHeight()*.57f),loc[1]+Math.round(8*density)),
                    head[1]+Math.max(Math.round(bar.getHeight()*.31f),loc[1]+Math.round(5*density))};
            require(ys[0]>ys[1] && ys[1]>ys[2] && ys[2]>head[1],"distinct physical sample heights");
            double[] widths=new double[ys.length];
            for(int i=0;i<ys.length;i++)widths[i]=spread60(clear,applied,loc[0],ys[i],density)/density;
            result.putString(theme+"SpreadDp",String.format(Locale.ROOT,"%.2f, %.2f, %.2f",widths[0],widths[1],widths[2]));
            result.putString(theme+"Positions",Arrays.toString(ys)+" toolbar="+Arrays.toString(head)+" "+bar.getWidth()+"x"+bar.getHeight()+" edgeX="+loc[0]);
            int count=0,w=clear.getWidth(),hpx=clear.getHeight(),statusPixels=0;
            // 20802 extends the same real toolbar source to y=0. Control rows
            // between header and list must still be completely untouched.
            int startY=code>=20802?0:head[1];
            int endY=head[1]+bar.getHeight();
            if(code>=20802 && viewport[1]==endY)endY+=Math.round(24*density);
            int[] before=new int[w],after=new int[w];
            for(int y=0;y<hpx-48;y++){
                clear.getPixels(before,0,w,0,y,w,1);applied.getPixels(after,0,w,0,y,w,1);
                for(int x=0;x<w;x++){
                    if(Math.abs(luma60(before[x])-luma60(after[x]))<=3)continue;
                    if(y<startY || y>=endY || x<head[0] || x>=head[0]+bar.getWidth())count++;
                    // The row is separated by a fixed action strip. At status height the
                    // spread extends past the stripe, so sample across the icon-free area.
                    else if(y<head[1] && x>w/5 && x<4*w/5)statusPixels++;
                }
            }
            result.putInt(theme+"Outside",count);
            BitmapSave(clear,w,hpx,"edge60-"+code+"-"+theme+"-clear");
            BitmapSave(applied,w,hpx,"edge60-"+code+"-"+theme+"-frost");
            result.putInt(theme+"StatusPixels",statusPixels);
            require(count==0,"contrast fixture stays in the status/toolbar band and contiguous fade");
            if(code>=20802 && head[1]>0)require(statusPixels>0,"status bar receives real fixture pixels");
            if(code>=20760){
                require(widths[0]>.15f && widths[1]>widths[0]+1 && widths[2]>widths[1]+.6f,
                        "measured 20–80% width increases from bottom to top: "+Arrays.toString(widths));
                Object hardware=field(bar,"hardware");
                require(hardware!=null && !(boolean)field(bar,"hardwareUnavailable"),"GPU effect path active");
            }
        }finally{
            clear.recycle();applied.recycle();
            ui(()->{item.setForeground((android.graphics.drawable.Drawable)saved);return null;});
        }
    }
    private static int luma60(int p){return ((p>>16&255)*3+(p>>8&255)*6+(p&255))/10;}
    private double spread60(android.graphics.Bitmap off,android.graphics.Bitmap on,int cx,int y,float dp){
        int w=Math.round(35*dp);
        double[] samples=new double[w*2+1];
        for(int i=0;i<samples.length;i++){
            double n=0;
            for(int dy=-2;dy<=2;dy++)n+=luma60(on.getPixel(cx+i-w,y+dy))-luma60(off.getPixel(cx+i-w,y+dy));
            samples[i]=n/5;
        }
        int tails=Math.max(2,(int)(6*dp));
        double dark=0,light=0;
        for(int i=0;i<tails;i++){dark+=samples[i];light+=samples[samples.length-1-i];}
        dark/=tails;light/=tails;
        if(light-dark<2)return 0;
        double low=cross60(samples,w,dark+(light-dark)*.2),high=cross60(samples,w,dark+(light-dark)*.8);
        return Math.max(0,high-low);
    }
    private static double cross60(double[] s,int center,double goal){
        // Search from the known edge toward the appropriate plateau so weak
        // changes far away from the edge cannot masquerade as extra blur.
        int left=center-1,right=center+1;
        if(s[center]<goal){
            left=center;
            while(right<s.length-1 && s[right]<goal){left=right;right++;}
        }else{
            right=center;
            while(left>0 && s[left]>goal){right=left;left--;}
        }
        double d=s[right]-s[left];
        return d<.001?(left+right)*.5:left+(goal-s[left])*(right-left)/d;
    }
    private void systemDockMotion58(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> before=prefs.getAll();
        prefs.edit().putBoolean("dockPlaylist",false).putInt("launchTab",0).putInt("animationMode",0).commit();
        try{
            bindAndLaunch();
            Class<?> cls=activity.getClass();
            Object settings=field(activity,"settings");
            ui(()->{
                require(!(boolean)method(cls,"motion").invoke(activity),"Android system motion disabled");
                method(cls,"drawerSettings",int.class).invoke(activity,4);
                android.view.View control=(android.view.View)named((android.view.View)settings,"固定自定义歌单").getParent();
                require(control.performClick() && (float)field(settings,"dockFraction")==1,"effective system reduced motion opens immediately");
                require(control.performClick() && (float)field(settings,"dockFraction")==0,"effective system reduced motion closes immediately");
                return null;
            });
            result.putBoolean("systemReducedMotionImmediate",true);
        }finally{putBack(prefs,before,"dockPlaylist","launchTab","animationMode");}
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
                    android.view.View body=(android.view.View)field(activity,"libraryBody");
                    require(((android.view.View)field(summary,"art")).getScaleX()==1 && body.getTranslationX()>0
                            && body.getAlpha()<1,"cover enters with list at full scale");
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
                    require(((android.view.View)field(summary,"art")).getScaleX()==1
                            && ((android.view.View)summary).getTranslationX()>0 && ((android.view.View)summary).getAlpha()<1,
                            "online cover slides left without resizing");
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
                if(i==4)require(Math.abs(strip.getTranslationX()+18*scale)<2,"swipe follows reversal");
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
            android.view.View info=(android.view.View)field(activity,"miniInfo"),out=(android.view.View)field(activity,"neighborMini");
            require(group.getParent()==info,"cover and text move together");
            CountDownLatch left=new CountDownLatch(1),right=new CountDownLatch(1);
            float density=activity.getResources().getDisplayMetrics().density;
            android.view.ViewTreeObserver.OnPreDrawListener watch=()->{
                if(out.isShown() && out.getAlpha()==1 && info.getAlpha()==1
                        && Math.abs(Math.abs(out.getTranslationX()-info.getTranslationX())-info.getWidth())<2){
                    if(info.getTranslationX()<-60*density && out.getTranslationX()>0)left.countDown();
                    if(info.getTranslationX()>60*density && out.getTranslationX()<0)right.countDown();
                }
                return true;
            };
            ui(()->{group.getViewTreeObserver().addOnPreDrawListener(watch);return null;});
            retractSwipe(play,id);result.putBoolean("retractSwipe",true);
            miniInput(queue,-108,false);
            await(()->currentId()==id+1,"queue swipe next");
            boolean motion=ui(()->(boolean)method(activity.getClass(),"fullMotion").invoke(activity));
            if(motion)require(left.await(1,TimeUnit.SECONDS),"continue left after release");
            Thread.sleep(120);
            miniInput(title,108,false);
            await(()->currentId()==id,"title swipe previous");
            if(motion){
                require(right.await(1,TimeUnit.SECONDS),"continue right after release");
                result.putBoolean("bothDirectionsAndFixedButtons",true);
            }
            ui(()->{group.getViewTreeObserver().removeOnPreDrawListener(watch);return null;});
            miniInput(play,-108,false);
            await(()->currentId()==id+1 && (Boolean)field(service,"playing"),"play swipe next");
            miniInput(prev,0,false);
            await(()->currentId()==id && (Boolean)field(service,"playing"),"previous tap starts audio");
            miniInput(play,-108,true);
            ui(()->{
                require(currentId()==id,"cancel changed track to "+currentId());
                require((Boolean)field(service,"playing"),"cancel paused playback");
                return null;
            });
            prefs.edit().putBoolean("miniSwipe",false).commit();
            miniInput(title,-108,false);
            miniInput(play,-108,false);
            require(currentId()==id && (Boolean)field(service,"playing") && !(boolean)field(activity,"expanded"),"disabled swipe");
            prefs.edit().putBoolean("miniSwipe",true).commit();
            android.view.View seek=(android.view.View)field(activity,"miniSeek");
            if(seek!=null && seek.isShown()){
                scrubMini(true);
                require(currentId()==id,"scrub kept track");
            }
            ui(()->{method(activity.getClass(),"drawerSettings",int.class).invoke(activity,13);return null;});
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
            String[] pages={"首页歌单","发现页歌单","个人页歌单","本地个人","云端个人","搜索结果"};
            boolean searchChoice=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode()>=20804;
            int mask=searchChoice?40:8;
            for(int i:searchChoice?new int[]{0,1,2,3,4,5,3,5}:new int[]{0,1,2,3,4,3}){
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
                await(()->!((android.animation.ValueAnimator)field(field(activity,"bottomBar"),"motion")).isRunning(),
                        "profile navigation settled");
                require(bar.isShown() && dock.isShown()==(flags==0),"local profile dock "+flags
                        +" mini="+bar.isShown()+" dock="+dock.isShown()+" page="+field(activity,"page")
                        +" hidden="+method(activity.getClass(),"hidePageDock").invoke(activity));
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
        // Exercise the documented default UI, not display settings left by other isolated probes.
        SharedPreferences options=getTargetContext().getSharedPreferences("sound",0);
        String[] keys={"animationMode","hideDockPort","hideDockLand","miniSeekPort","miniSeekLand"};
        int[] defaults={0,8,8,1,1}, prior=new int[keys.length];
        boolean[] saved=new boolean[keys.length];
        SharedPreferences.Editor setup=options.edit();
        for(int i=0;i<keys.length;i++){
            saved[i]=options.contains(keys[i]);
            prior[i]=options.getInt(keys[i],defaults[i]);
            setup.putInt(keys[i],defaults[i]);
        }
        setup.commit();
        result.putString("previousLayout",Arrays.toString(prior));
        try{interactionDefaultLayout(result);}
        finally{
            SharedPreferences.Editor restore=options.edit();
            for(int i=0;i<keys.length;i++)if(saved[i])restore.putInt(keys[i],prior[i]);else restore.remove(keys[i]);
            restore.commit();
        }
    }
    @SuppressWarnings("unchecked")
    private void interactionDefaultLayout(Bundle result)throws Exception{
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
        long id=8_999_900_044L + SystemClock.elapsedRealtime();
        Object song=fixture(track,id,"Gesture fixture",32000);
        android.database.sqlite.SQLiteDatabase database=qaDb();
        // A service refresh rebuilds its in-memory track map from SQLite. Use a real
        // library fixture, as a user-imported track would, and release it after the test.
        database.execSQL("INSERT INTO tracks(id,uri,title,artist,album,duration) VALUES(?, ?, ?, 'QA', '', 32000)",
                new Object[]{id,field(song,"uri").toString(),"Gesture fixture"});
        try{
            method(service.getClass(),"refresh",Runnable.class).invoke(service,(Runnable)null);
            await(()->((Map<?,?>)field(service,"tracks")).get(id)!=null,"gesture fixture indexed");
            ui(()->{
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
                final boolean[] crossing={false};
                final android.view.View root=activity.getWindow().getDecorView();
                final long[] begun={0};
                final StringBuilder frames=new StringBuilder();
                android.view.ViewTreeObserver.OnPreDrawListener frame=()->{
                    strip.getLocationOnScreen(pos);
                    float alpha=dock.getAlpha();
                    int dy=pos[1]-startY,dw=strip.getWidth()-startWidth;
                    if(frames.length()<420)frames.append(" ").append(SystemClock.elapsedRealtime()-begun[0]).append(":")
                        .append((int)(alpha*100)).append("/").append(dy).append("/").append(dw).append("/").append(strip.isShown()?1:0);
                    if(alpha>0 && alpha<1 && strip.isShown() && (dy>0 || dw>0))crossing[0]=true;
                    return true;
                };
                ui(()->{
                    begun[0]=SystemClock.elapsedRealtime();root.getViewTreeObserver().addOnPreDrawListener(frame);
                    result.putString("transitionStart"+stats,"y="+startY+" w="+startWidth+" a="+dock.getAlpha()+" d="+dock.getHeight()+" shown="+strip.isShown()+" motion="+method(cls,"motion").invoke(activity));
                    if(stats)method(cls,"openStats").invoke(activity);
                    else method(cls,"drawerSettings",int.class).invoke(activity,0);
                    return null;
                });
                try{await(()->crossing[0],"mini follows shrinking dock");}
                finally{ui(()->{
                    root.getViewTreeObserver().removeOnPreDrawListener(frame);
                    result.putString("transitionFrames"+stats,frames.toString());
                    return null;
                });}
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
        }finally{
            database.delete("tracks","id=?",new String[]{Long.toString(id)});
            new File(((Uri)field(song,"uri")).getPath()).delete();
        }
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
    private static final String PAUSE64="shrinkPausedCover";
    private static final String PAUSE_LABEL64="\u6682\u505c\u65f6\u7f29\u5c0f\u5c01\u9762";

    private boolean searchDock72,edge208;
    private static int screenY208(android.view.View v){
        int[] pos=new int[2];v.getLocationOnScreen(pos);return pos[1];
    }
    private void pullSeam20803(Bundle result)throws Exception{
        android.widget.ScrollView home=(android.widget.ScrollView)field(activity,"home");
        android.view.ViewGroup body=(android.view.ViewGroup)home.getChildAt(0);
        android.view.View bar=(android.view.View)field(activity,"header");
        await(()->home.isShown() && home.getHeight()>0 && bar.isShown(),"home ready for bottom pull");
        int height=home.getHeight();
        android.view.View marker=new android.view.View(activity);
        android.graphics.Rect stripe=new android.graphics.Rect();
        android.graphics.Paint paint=new android.graphics.Paint();
        marker.setBackground(new android.graphics.drawable.ColorDrawable(0xff1030ed){
            @Override public void draw(android.graphics.Canvas c){
                super.draw(c);paint.setColor(0xffed3010);c.drawRect(stripe,paint);
            }
        });
        ui(()->{body.addView(marker,new android.widget.LinearLayout.LayoutParams(-1,height*2));return null;});
        long down=0;
        try{
            await(()->marker.getHeight()==height*2,"extra scrolling content");
            int[] xy=ui(()->{
                home.scrollTo(0,body.getHeight());
                int[] pos=new int[2];home.getLocationOnScreen(pos);
                int y=pos[1]-screenY208(marker);
                stripe.set(0,y+height/100,marker.getWidth(),y+height/12);
                marker.invalidate();
                return pos;
            });
            int x=xy[0]+home.getWidth()/2,y=xy[1];
            waitForIdleSync();Thread.sleep(200);
            if(context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode()>=20805){
                android.view.View workspace=(android.view.View)((android.view.View)field(activity,"bottomBar")).getParent();
                int gesture=(int)field(workspace,"gestureSpace");
                if(gesture>0){
                    SharedPreferences prefs=context.getSharedPreferences("sound",0);
                    boolean independent=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode()>=20806;
                    for(boolean detached:new boolean[]{false,true}){
                        ui(()->{
                            prefs.edit().putBoolean("detachPlayer",detached).apply();
                            method(activity.getClass(),"barStyle").invoke(activity);
                            // Align a known blue point below the red seam stripe
                            // with the handle, regardless of padding or device size.
                            int sampleY=home.getRootView().getHeight()-gesture/2;
                            home.scrollBy(0,screenY208(marker)+marker.getHeight()*9/10-sampleY);
                            return null;
                        });
                        waitForIdleSync();Thread.sleep(160);
                        android.graphics.Bitmap screen=getUiAutomation().takeScreenshot();
                        try{
                            int sample=screen.getPixel(x-home.getWidth()/5,screen.getHeight()-gesture/2);
                            result.putString(detached?"floatingGesture":"connectedGesture",Integer.toHexString(sample));
                            if(independent && !detached){
                                Object palette=field(activity,"palette");
                                Class<?> tone=loader.loadClass(context.getPackageName()+".Tone");
                                Object barTone=Enum.valueOf((Class)tone,"BAR");
                                int expected=(int)method(palette.getClass(),"color",tone).invoke(palette,barTone);
                                require(sample==expected,"connected gesture strip matches Dock");
                            }else if(independent)require(sample==0xff1030ed,"unmodified page under detached gesture strip");
                            else require(android.graphics.Color.blue(sample)>android.graphics.Color.red(sample)+38,
                                    "real blue content visible under gesture navigation");
                        }finally{screen.recycle();}
                    }
                    if(independent){
                        require((int)field(activity,"bottomAreas")==0,"bottom blur defaults off");
                        android.graphics.Rect savedStripe=new android.graphics.Rect(stripe);
                        for(int mask:new int[]{2,1,0}){
                            ui(()->{
                                int sy=home.getRootView().getHeight()-gesture/2-screenY208(marker);
                                stripe.set(0,sy-4,marker.getWidth(),sy+4);marker.invalidate();
                                prefs.edit().putBoolean("bottomFrost",mask!=0).putInt("bottomFrostAreas",mask).commit();
                                method(activity.getClass(),"refreshBottomFrost").invoke(activity);
                                return null;
                            });
                            waitForIdleSync();Thread.sleep(170);
                            android.graphics.Bitmap frame=getUiAutomation().takeScreenshot();
                            try{
                                int pixel=frame.getPixel(x-home.getWidth()/5,frame.getHeight()-gesture/2);
                                result.putString("bottomMask"+mask,Integer.toHexString(pixel));
                                require(mask==2?android.graphics.Color.red(pixel)<210:pixel==0xffed3010,
                                        "bottom blur only in enabled area "+mask);
                            }finally{frame.recycle();}
                        }
                        ui(()->{stripe.set(savedStripe);marker.invalidate();return null;});
                    }
                    ui(()->{home.scrollTo(0,body.getHeight());return null;});
                    waitForIdleSync();Thread.sleep(160);
                }
            }
            android.graphics.Bitmap rest=getUiAutomation().takeScreenshot();
            try{require(android.graphics.Color.blue(rest.getPixel(x,y-3))>android.graphics.Color.red(rest.getPixel(x,y-3)),
                    "blue marker above seam before pull");}finally{rest.recycle();}
            down=SystemClock.uptimeMillis();
            sendMotion66(down,x,y+height*.72f,MotionEvent.ACTION_DOWN);
            for(int i=1;i<=12;i++)sendMotion66(down,x,y+height*(.72f-.04f*i),MotionEvent.ACTION_MOVE);
            waitForIdleSync();Thread.sleep(100);
            android.graphics.Bitmap held=getUiAutomation().takeScreenshot();
            try{
                int above=held.getPixel(x,y-3),below=held.getPixel(x,y+3);
                result.putString("heldSeam",Integer.toHexString(above)+"/"+Integer.toHexString(below));
                require(android.graphics.Color.red(above)>android.graphics.Color.blue(above)+60
                        && android.graphics.Color.red(below)>android.graphics.Color.blue(below)+60,
                        "same red stripe across the toolbar join while stretched");
            }finally{held.recycle();}
            sendMotion66(down,x,y+height*.24f,MotionEvent.ACTION_UP);down=0;
            await(()->(float)field(field(bar,"stretch"),"scale")==1,"spring returns to rest");
            waitForIdleSync();Thread.sleep(100);
            android.graphics.Bitmap after=getUiAutomation().takeScreenshot();
            try{require(android.graphics.Color.blue(after.getPixel(x,y-3))>android.graphics.Color.red(after.getPixel(x,y-3)),
                    "blue marker restored after release");}finally{after.recycle();}
            // Reverse before lifting the finger. The scroll must take over while
            // the shared transform returns to identity.
            int end=ui(home::getScrollY);
            down=SystemClock.uptimeMillis();
            sendMotion66(down,x,y+height*.72f,MotionEvent.ACTION_DOWN);
            for(int i=1;i<=8;i++)sendMotion66(down,x,y+height*(.72f-.05f*i),MotionEvent.ACTION_MOVE);
            await(()->(float)field(field(bar,"stretch"),"scale")>1,"second pull registered");
            for(int i=1;i<=6;i++)sendMotion66(down,x,y+height*(.32f+.04f*i),MotionEvent.ACTION_MOVE);
            await(()->home.getScrollY()<end && (float)field(field(bar,"stretch"),"scale")==1,"reverse scroll takes over");
            sendMotion66(down,x,y+height*.56f,MotionEvent.ACTION_CANCEL);down=0;
            result.putBoolean("reversePull",true);
            if(context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode()>=20807)
                transitionFrames207(result,home,bar);
        }finally{
            if(down!=0)sendMotion66(down,100,200,MotionEvent.ACTION_CANCEL);
            ui(()->{body.removeView(marker);home.scrollTo(0,0);return null;});
        }
    }
    @SuppressWarnings({"unchecked","rawtypes"})
    private void searchPhase209(Bundle result,String phase)throws Exception{
        boolean video=phase.equals("searchVideo209"),filterCase=phase.equals("searchFilter209");
        SharedPreferences sound=getTargetContext().getSharedPreferences("sound",0), catalog=getTargetContext().getSharedPreferences("catalog",0);
        Map<String,?> priorSound=sound.getAll(),priorCatalog=catalog.getAll();
        String provider=video?"BILIBILI":"NETEASE", term=filterCase?"QA Artist J":"QA phase J result matrix";
        SharedPreferences.Editor fixturePrefs=sound.edit().putBoolean("fusion",filterCase)
                .putBoolean("recommend",false).putInt("launchTab",0);
        String[] maskKeys={"search.NETEASE","search.QQ","search.BILIBILI","search.KUGOU","search.QISHUI","search.APPLE"};
        if(filterCase){
            fixturePrefs.putString("fusionOrder","NETEASE,QQ");
            for(String key:maskKeys)fixturePrefs.putBoolean(key,key.equals("search.NETEASE")||key.equals("search.QQ"));
        }
        fixturePrefs.commit();
        catalog.edit().putString("source",provider).commit();
        final java.util.List<Runnable> scheduled=new ArrayList<>();
        final java.util.concurrent.ExecutorService held=new java.util.concurrent.AbstractExecutorService(){
            boolean stop;
            public void execute(Runnable r){scheduled.add(r);}
            public void shutdown(){stop=true;}
            public java.util.List<Runnable> shutdownNow(){stop=true;return Collections.emptyList();}
            public boolean isShutdown(){return stop;}
            public boolean isTerminated(){return stop;}
            public boolean awaitTermination(long t,TimeUnit u){return stop;}
        };
        try{
            bindAndLaunch();
            String pkg=context.getPackageName();
            Class<?> platform=loader.loadClass(pkg+".MusicPlatform"),ct=loader.loadClass(pkg+".CatalogItem"),
                    tt=loader.loadClass(pkg+".Track"),bt=loader.loadClass(pkg+".FusionSearch$Bucket");
            Object owner=Enum.valueOf((Class)platform,provider),qq=Enum.valueOf((Class)platform,"QQ");
            Object discover=field(activity,"discover");
            android.widget.ListView list=(android.widget.ListView)field(discover,"list");
            android.view.ViewGroup chips=(android.view.ViewGroup)field(discover,"filters");
            android.view.View filter=(android.view.View)field(discover,"filterButton");
            Map<Integer,Object> tabs=(Map<Integer,Object>)field(discover,"searchTabs");
            Constructor<?> makeTab=loader.loadClass(pkg+".DiscoverView$SearchTab").getDeclaredConstructor();
            Constructor<?> bucket=bt.getDeclaredConstructor(),item=ct.getDeclaredConstructor(int.class,long.class,
                    String.class,String.class,String.class,String.class);
            Constructor<?> track=tt.getDeclaredConstructor(platform,long.class,String.class,String.class,String.class,
                    long.class,String.class,String.class,String.class,int.class);
            for(Constructor<?> ctor:new Constructor<?>[]{makeTab,bucket,item,track})ctor.setAccessible(true);
            Method append=method(bt,"append",bt);
            java.util.concurrent.ExecutorService nativePool=(java.util.concurrent.ExecutorService)field(discover,"searchPool");
            try{
                ui(()->{
                    setField(discover,"searchPool",held);
                    require(method(activity.getClass(),"platform").invoke(activity)==owner,"real selected provider from catalog settings");
                    setField(discover,"tabScope",filterCase?"true|[NETEASE, QQ]|"+term:"false|["+provider+"]|"+term);
                    for(int kind:video?new int[]{5}:new int[]{0,1,2,3}){
                        Object tab=makeTab.newInstance(), accumulated=bucket.newInstance(), first=bucket.newInstance();
                        ((Map)field(field(tab,"results"),"raw")).put(owner,accumulated);
                        tabs.put(kind,tab);
                        if(kind==0||kind==5){
                            for(int j=0;j<(kind==5?30:18);j++)
                                ((List)field(first,"tracks")).add(kind==0?savedFixture(tt,209100+j):
                                        track.newInstance(owner,209900L+j,"QA Bili "+j,"Offline author","",190000L,"","BV1UV411q7eN","",0));
                        }else for(int j=0;j<8;j++){
                            String name=filterCase&&kind==3&&j<2?term:"QA kind "+kind+" #"+j;
                            String subtitle=filterCase&&kind==3&&j<2?(j==0?"1 \u9996 \u00b7 0 \u5f20\u4e13\u8f91":"42 \u9996 \u00b7 9 \u5f20\u4e13\u8f91"):"";
                            Object row=item.newInstance(kind,2091000L+100L*kind+j,"",name,"",subtitle);
                            setField(row,"owner",owner);
                            ((List)field(first,"items")).add(row);
                        }
                        method(bt,"rank",String.class,int.class).invoke(first,term,kind);
                        append.invoke(accumulated,first);
                        if(!video)setField(accumulated,"done",true);
                        if(filterCase){
                            Object secondary=bucket.newInstance(),secondaryFirst=bucket.newInstance();
                            if(kind==3){
                                Object artist=item.newInstance(3,2093399L,"",term,"","51 \u9996 \u00b7 8 \u5f20\u4e13\u8f91");
                                setField(artist,"owner",qq);
                                ((List)field(secondaryFirst,"items")).add(artist);
                            }
                            method(bt,"rank",String.class,int.class).invoke(secondaryFirst,term,kind);
                            append.invoke(secondary,secondaryFirst);
                            setField(secondary,"done",true);
                            ((Map)field(field(tab,"results"),"raw")).put(qq,secondary);
                        }
                    }
                    method(activity.getClass(),"runSearch",String.class,boolean.class).invoke(activity,term,false);
                    return null;
                });
                await(()->list.isShown()&&list.getChildCount()>0,"real search result route entered");
                if(filterCase){
                    checkSearchFilter209(discover,filter,qq,list,scheduled,result);
                }else if(!video){
                    final Map<Integer,Object> homes=new HashMap<>(tabs);
                    ui(()->{
                        List summary=(List)field(discover,"summaryRows");
                        require(summary.size()==23 && summary.get(0).equals(3) && summary.get(3).equals(0) &&
                                summary.get(14).equals(1) && summary.get(20).equals(2),"native non-fusion overview 2/10/5/2 order");
                        require(chips.isShown()&&filter.isShown() && list.getFooterViewsCount()==0,"native overview controls and no continuation footer");
                        return null;
                    });
                    snapshot51("phaseJ209-overview-fixture");
                    for(int kind:new int[]{1,2,3,0,4,1}){
                        ui(()->{
                            android.view.View chip=null;
                            for(int i=0;i<chips.getChildCount();i++)if(Integer.valueOf(kind).equals(chips.getChildAt(i).getTag()))chip=chips.getChildAt(i);
                            require(chip!=null&&chip.isShown()&&chip.performClick(),"actual cached category chip "+kind);
                            return null;
                        });
                        waitForIdleSync();
                        ui(()->{
                            require((int)field(discover,"searchType")==kind,"category chip selected");
                            Object original=homes.get(kind==4?0:kind);
                            require(tabs.get(kind==4?0:kind)==original&&field(discover,"fusion")==field(original,"results")
                                    && ((Map)field(original,"pending")).isEmpty() && scheduled.isEmpty(),"same cache and no submitted provider work "+kind);
                            return null;
                        });
                    }
                    result.putString("phaseJ209Overview","native single source 2 artist / 10 songs / 5 playlists / 2 albums, six actual chips, 0 work submissions");
                    phaseJVoices209(result,tt);
                }else{
                    ui(()->{
                        require((int)field(discover,"searchType")==5&&!chips.isShown()&&!filter.isShown()
                                &&list.getFooterViewsCount()==1&&tabs.size()==1&&scheduled.isEmpty(),"single-source Bili video-only page and native continuation");
                        android.view.View more=(android.view.View)field(discover,"nextPage");
                        require(more.performClick(),"actual more-result footer action");
                        require(scheduled.size()==1&&((Map)field(tabs.get(5),"pending")).size()==1,"Bili requested exactly one next video page");
                        Object same=field(tabs.get(5),"results");
                        Object accumulated=((Map)field(same,"raw")).get(owner),page=bucket.newInstance();
                        List rows=(List)field(page,"tracks");
                        rows.add(track.newInstance(owner,209929L,"QA duplicate","Offline author","",190000L,"","BV1UV411q7eN","",0));
                        rows.add(track.newInstance(owner,209958L,"QA added video","Offline author","",205000L,"","BV1UV411q7eN","",0));
                        append.invoke(accumulated,page);
                        ((Map)field(tabs.get(5),"pending")).clear();
                        setField(accumulated,"done",true);
                        method(discover.getClass(),"showFusion").invoke(discover);
                        List videos=(List)field(discover,"songs");
                        require(videos.size()==31&&list.getFooterViewsCount()==0,"fixture next page appends unique result and retires footer");
                        Object newest=videos.stream().filter(x->{try{return (long)field(x,"cloudId")==209958L;}catch(Exception e){return false;}}).findFirst().orElse(null);
                        require(newest!=null && (long)field(newest,"duration")==205000L,"new Bili video provider identity and duration retained");
                        return null;
                    });
                    snapshot51("phaseJ209-bili-next-fixture");
                    result.putString("phaseJ209Bili","actual video-only route and footer; one next work submission intercepted before HTTP; fixture next page dedup/render");
                }
            }finally{ui(()->{method(discover.getClass(),"clearTabs").invoke(discover);setField(discover,"searchPool",nativePool);return null;});held.shutdown();}
        }finally{
            putBack(sound,priorSound,"fusion","recommend","launchTab","fusionOrder");
            if(filterCase)putBack(sound,priorSound,maskKeys);
            putBack(catalog,priorCatalog,"source");
        }
    }
    private void checkSearchFilter209(Object discover,android.view.View filter,Object qq,android.widget.ListView list,
                                      List<Runnable> scheduled,Bundle result)throws Exception{
        final android.view.View more=(android.view.View)field(discover,"copyList");
        await(()->filter.isShown()&&more.isShown(),"visible overview filter immediately beside its more action");
        final String before=ui(()->{
            List<?> overview=(List<?>)field(discover,"summaryRows");
            require(overview.size()>=3&&overview.get(0).equals(3),"artist overview first");
            Object a=overview.get(1),b=overview.get(2);
            long ai=(long)field(a,"id"),bi=(long)field(b,"id");
            require((ai==2091301L&&bi==2093399L)||(bi==2091301L&&ai==2093399L),
                    "two strong same-name provider rows precede low-evidence NetEase profile in actual overview");
            int[] f=new int[2],m=new int[2];filter.getLocationOnScreen(f);more.getLocationOnScreen(m);
            require(f[1]==m[1]&&Math.abs(f[0]+filter.getWidth()-m[0])<=1,"filter is immediately left of visible ellipsis on same line");
            result.putString("phaseJ209FilterGeometry",Arrays.toString(f)+"/"+filter.getWidth()+" -> "+Arrays.toString(m));
            result.putString("phaseJ209ArtistStrongIds",ai+"/"+bi);
            return barOffset68(list);
        });
        snapshot51("phaseJ209-filter-overview");
        tapDock67(filter);
        await(()->field(activity,"sheet") instanceof android.app.Dialog && ((android.app.Dialog)field(activity,"sheet")).isShowing(),"native search filter sheet");
        String qqLabel=(String)field(qq,"title");
        String artist="\u6b4c\u624b",apply="\u5e94\u7528\u7b5b\u9009";
        tapNamed(sheetRoot(),qqLabel);
        tapNamed(sheetRoot(),artist);
        snapshot51("phaseJ209-filter-draft");
        sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
        await(()->!(field(activity,"sheet") instanceof android.app.Dialog)||!((android.app.Dialog)field(activity,"sheet")).isShowing(),
                "real Back cancels draft sheet");
        require(ui(()->field(discover,"focusSource")==null&&(int)field(discover,"searchType")==4
                &&before.equals(barOffset68(list))&&scheduled.isEmpty()),"cancel leaves actual overview, native scroll anchor and cache intact");
        tapDock67(filter);
        await(()->field(activity,"sheet") instanceof android.app.Dialog && ((android.app.Dialog)field(activity,"sheet")).isShowing(),"native filters reopen");
        tapNamed(sheetRoot(),qqLabel);
        tapNamed(sheetRoot(),artist);
        tapNamed(sheetRoot(),apply);
        await(()->field(discover,"focusSource")==qq&&(int)field(discover,"searchType")==3,
                "apply live sheet changes platform and artist category");
        List<?> visible=ui(()->new ArrayList<>((List<?>)field(discover,"matches")));
        require(visible.size()==1&&(long)field(visible.get(0),"id")==2093399L&&scheduled.isEmpty(),
                "applied sheet reuses cached QQ exact artist single result with zero HTTP work");
        Thread.sleep(850);snapshot51("phaseJ209-filter-apply");
        result.putString("phaseJ209Filter","physical filter and ellipsis adjacency; QQ and Artist draft canceled, then applied from real sheet; no network");
    }
    private void phaseJVoices209(Bundle result,Class<?> tt)throws Exception{
        Class<?> media=loader.loadClass(context.getPackageName()+".SearchMedia");
        Method voices=method(media,"voices",org.json.JSONArray.class);
        for(int page=0;page<2;page++){
            org.json.JSONArray rows=new org.json.JSONArray();
            for(int j=0;j<50;j++){
                int n=page*50+j;
                rows.put(new org.json.JSONObject().put("id",2093400+n).put("mainTrackId",2095400+n).put("name","QA episode "+n)
                        .put("duration",121000+n).put("coverUrl","https://p1.music.126.net/qa.png")
                        .put("mainSong",new org.json.JSONObject().put("id",2095400+n).put("fee",1))
                        .put("dj",new org.json.JSONObject().put("nickname","QA host")).put("radio",new org.json.JSONObject().put("name","QA podcast")));
            }
            List<?> decoded=(List<?>)voices.invoke(null,rows);
            require(decoded.size()==50,"fifty valid fixture programs in each page");
            Object first=decoded.get(0),last=decoded.get(49);
            require((long)field(first,"cloudId")==2095400L+page*50&&(long)field(last,"cloudId")==2095449L+page*50,
                    "podcast page media identity and order");
            require((long)field(first,"duration")==121000L+page*50&&"QA host".equals(field(first,"artist"))
                    &&"QA podcast".equals(field(first,"album"))&&Boolean.TRUE.equals(field(first,"vip"))
                    &&"NETEASE".equals(field(first,"platform").toString())
                    &&("program:"+(2093400+page*50)).equals(field(first,"mid"))
                    &&!((String)field(first,"artworkUrl")).isEmpty(),
                    "episode keeps provider + media ID, program key, duration, cover, credit, collection and VIP");
        }
        result.putString("phaseJ209Podcast","two offline 50-entry native decoder pages, source IDs/duration/credits/VIP retained; no live playback attempted");
    }
    private void tapPhaseJ209(android.view.View v)throws Exception{
        int[] point=ui(()->{
            int[] at=new int[2];v.getLocationOnScreen(at);
            return new int[]{at[0]+v.getWidth()/2,at[1]+v.getHeight()/2};
        });
        long at=android.os.SystemClock.uptimeMillis();
        sendMotion66(at,point[0],point[1],MotionEvent.ACTION_DOWN);
        sendMotion66(at,point[0],point[1],MotionEvent.ACTION_UP);
    }
    private void phaseJPodcast209(Bundle result)throws Exception{
        SharedPreferences sound=getTargetContext().getSharedPreferences("sound",0),catalog=getTargetContext().getSharedPreferences("catalog",0);
        Map<String,?> priorS=sound.getAll(),priorC=catalog.getAll();
        sound.edit().putBoolean("fusion",false).putBoolean("recommend",false).putInt("launchTab",0).commit();
        catalog.edit().putString("source","NETEASE").commit();
        try{
            bindAndLaunch();
            if(activity.getResources().getConfiguration().orientation==2)turn38(false);
            Class<?> ct=loader.loadClass(context.getPackageName()+".CatalogItem");
            Object d=field(activity,"discover");
            android.widget.ListView rows=(android.widget.ListView)field(d,"list");
            android.view.View funnel=(android.view.View)field(d,"filterButton");
            ui(()->{method(activity.getClass(),"runSearch",String.class,boolean.class).invoke(activity,"\u6545\u4e8b",false);return null;});
            await(()->rows.isShown()&&funnel.isShown()&&rows.getChildCount()>0,"native NetEase search result funnel");
            tapDock67(funnel);
            await(()->{android.app.Dialog x=(android.app.Dialog)field(activity,"sheet");return x!=null&&x.isShowing();},"real filter sheet");
            ui(()->{
                android.view.View pane=((android.app.Dialog)field(activity,"sheet")).getWindow().getDecorView();
                android.view.View kind=findText(pane,"\u64ad\u5ba2");
                require(kind!=null&&kind.performClick(),"existing podcast category");
                android.view.View go=findText(pane,"\u5e94\u7528\u7b5b\u9009");
                require(go!=null&&go.performClick(),"apply existing podcast category");
                return null;
            });
            await(()->detailRow209(rows,ct,7,null)!=null,"real public podcast result visible");
            Object station=ui(()->{
                List<?> matches=(List<?>)field(d,"matches");
                for(int i=0;i<matches.size();i++){
                    Object row=matches.get(i);
                    java.util.regex.Matcher m=java.util.regex.Pattern.compile("(\\d+)\\s*[\u671f\u96c6]").matcher((String)field(row,"subtitle"));
                    if(m.find()&&Integer.parseInt(m.group(1))>=115){
                        rows.setSelectionFromTop(i+rows.getHeaderViewsCount(),rows.getPaddingTop());
                        return row;
                    }
                }
                return null;
            });
            require(station!=null,"public podcast result with at least 115 listed episodes");
            String stationName=(String)field(station,"title");
            await(()->detailRow209(rows,ct,7,stationName)!=null,"known long public podcast's row is in physical viewport");
            android.view.View radio=ui(()->detailRow209(rows,ct,7,stationName));
            tapPhaseJ209(radio);
            try{
                await(()->field(d,"detail")!=null && (int)field(field(d,"detail"),"type")==7
                        && ((List<?>)field(d,"songs")).size()>=45 && (int)field(d,"programOffset")>=50,
                        "first raw 50-episode page displays playable public podcast episodes");
            }finally{
                result.putString("phaseJ209PodcastFirst",stationName+" count="+((List<?>)field(d,"songs")).size()
                        +" cursor="+field(d,"programOffset")+" type="+field(d,"searchType"));
            }
            Thread.sleep(850);snapshot51("phaseJ209-podcast-first");
            List<?> initial=ui(()->new ArrayList<>((List<?>)field(d,"songs")));
            int consumed=(int)ui(()->field(d,"programOffset"));
            ui(()->{rows.setSelectionFromTop(initial.size()-2,0);return null;});
            await(()->((List<?>)field(d,"songs")).size()>=initial.size()+40,"visible near-end rows request and render page two");
            List<?> next=ui(()->new ArrayList<>((List<?>)field(d,"songs")));
            require(next.get(0)==initial.get(0),"added page retains exact visible episode metadata and sequence");
            Set<Long> ids=new HashSet<>();
            for(Object t:next)ids.add((long)field(t,"id"));
            require(ids.size()==next.size()&&ids.size()>=initial.size()+40&&consumed>=50,"unique actual second-page episodes");
            Thread.sleep(850);snapshot51("phaseJ209-podcast-second");
            result.putString("phaseJ209ActualPodcast",initial.size()+" -> "+next.size()+" unique public episodes using actual filter, result row and native near-end paging");
        }finally{putBack(sound,priorS,"fusion","recommend","launchTab");putBack(catalog,priorC,"source");}
    }

    private android.view.View detailRow209(android.view.View v,Class<?> ct,int type,String title)throws Exception{
        Object tag=v.getTag();
        if(ct.isInstance(tag)&&(int)field(tag,"type")==type&&v.isShown()
                && (title==null||title.equalsIgnoreCase((String)field(tag,"title")))){
            android.graphics.Rect r=new android.graphics.Rect();
            if(v.getGlobalVisibleRect(r)&&r.height()>=Math.min(v.getHeight(),Math.round(42*v.getResources().getDisplayMetrics().density)))
                return v;
        }
        if(v instanceof android.view.ViewGroup){
            android.view.ViewGroup g=(android.view.ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                android.view.View hit=detailRow209(g.getChildAt(i),ct,type,title);
                if(hit!=null)return hit;
            }
        }
        return null;
    }
    private void phaseJDetail209(Bundle result,boolean tablet)throws Exception{
        SharedPreferences sound=getTargetContext().getSharedPreferences("sound",0), catalog=getTargetContext().getSharedPreferences("catalog",0);
        Map<String,?> oldSound=sound.getAll(),oldCatalog=catalog.getAll();
        sound.edit().putBoolean("fusion",false).putBoolean("recommend",false).putInt("launchTab",0).putInt("animationMode",0).commit();
        catalog.edit().putString("source","APPLE").commit();
        try{
            bindAndLaunch();
            if((activity.getResources().getConfiguration().orientation==2)!=tablet)turn38(tablet);
            android.content.res.Configuration cfg=activity.getResources().getConfiguration();
            require(!tablet||cfg.smallestScreenWidthDp>=750,"true landscape tablet layout");
            Class<?> ct=loader.loadClass(context.getPackageName()+".CatalogItem");
            Object d=field(activity,"discover");
            android.widget.ListView list=(android.widget.ListView)field(d,"list");
            ui(()->{method(activity.getClass(),"runSearch",String.class,boolean.class).invoke(activity,"Tobu",false);return null;});
            try{
                await(()->list.isShown() && detailRow209(list,ct,3,"Tobu")!=null,"public Apple catalog exact Tobu artist row visible from native search");
            }catch(AssertionError missing){
                snapshot51("artist210-search-error");
                result.putString("searchState",ui(()->{
                    Object tab=((Map)field(d,"searchTabs")).get(3);
                    String data="rows="+((List)field(d,"summaryRows")).size()+" first="+list.getFirstVisiblePosition();
                    if(tab!=null)for(Object bucket:((Map)field(field(tab,"results"),"raw")).values()){
                        data+=" pending="+field(bucket,"loading")+" error="+field(bucket,"error");
                        for(Object row:(List)field(bucket,"items"))data+=" "+field(row,"title");
                    }
                    return data;
                }));
                throw missing;
            }
            Thread.sleep(650);
            android.view.View artistRow=ui(()->detailRow209(list,ct,3,"Tobu"));
            require(artistRow!=null,"actual artist row stays on viewport after pending overview groups settle");
            int[] starts={0};float[] previous={0};
            android.view.ViewTreeObserver.OnPreDrawListener motion=()->{
                float x=Math.abs(list.getTranslationX());
                if(x>previous[0]+2)starts[0]++;
                previous[0]=x;return true;
            };
            ui(()->{list.getViewTreeObserver().addOnPreDrawListener(motion);return null;});
            tapPhaseJ209(artistRow);
            try{
                await(()->field(d,"detail")!=null && (int)field(field(d,"detail"),"type")==3 && ((List<?>)field(d,"songs")).size()>4,
                        "actual search artist row opens to real artist's tracks");
            }finally {
                Object entry=field(d,"detail");
                result.putString("phaseJ209ArtistRoute",(entry==null?"no detail":field(entry,"title")+":"+field(entry,"type"))
                        +" tracks="+((List<?>)field(d,"songs")).size()+" status="
                        +((android.widget.TextView)field(d,"status")).getText());
            }
            android.view.View hero=(android.view.View)field(d,"identity");
            android.view.View art=(android.view.View)field(d,"identityArt");
            Object shelf=field(d,"shelf");
            long id=(long)field(field(d,"detail"),"id");
            require(ui(()->art.getWidth()==art.getHeight()&&art.getClipToOutline()),"artist outline");
            await(()->((List<?>)field(d,"songs")).size()==6 && list.getFooterViewsCount()==1 &&
                    ((List<?>)field(field(d,"artistPage"),"albums"))!=null,"six tracks and album section");
            if(tablet)require(ui(()->((android.view.View)field(d,"inspector")).isShown()),"split artist pane");
            Thread.sleep(650);snapshot51(tablet?"phaseJ210-tablet-artist":"phaseJ210-phone-artist");
            result.putInt("artistEntrances",starts[0]);require(starts[0]==1,"one artist slide across network completion");
            for(int kind:new int[]{1,2}){
                android.view.View open=(android.view.View)(kind==1?field(d,"allTracks"):field(shelf,"viewAll"));
                require(ui(open::performClick),"view all enabled");
                await(()->(int)field(field(d,"artistPage"),"works")==kind && !hero.isShown()
                        && list.getFooterViewsCount()==0 && ((android.view.View)field(d,"sortWorks")).isShown(),"dedicated works list");
                if(kind==1)await(()->field(field(d,"artistPage"),"fullSongs")!=null,"artist catalog settled");
                Thread.sleep(400);
                String key=kind==1?"songs":"matches";
                List<?> full=(List<?>)field(d,key);
                require(full.size()>6,"catalog size "+key);
                result.putInt("all"+key,full.size());
                snapshot51((tablet?"tablet":"phone")+"211-"+key);
                ui(()->{((android.view.View)field(d,"sortWorks")).performClick();return null;});
                Thread.sleep(360);
                android.app.Dialog sort=(android.app.Dialog)field(activity,"sheet");
                require(sort.isShowing(),"sort panel visible");
                snapshot51((tablet?"tablet":"phone")+"211-sort"+key);
                ui(()->{sort.dismiss();return null;});
                for(int mode:new int[]{3,1,2,0,0}){
                    ui(()->{method(d.getClass(),"applyWorksSort",int.class).invoke(d,mode);return null;});
                    List<?> sorted=(List<?>)field(d,key);
                    require(sorted.size()==full.size(),"lossless sort");
                    if(mode==3 || kind==2 && mode!=0){
                        java.text.Collator collator=java.text.Collator.getInstance(Locale.CHINA);
                        collator.setStrength(java.text.Collator.PRIMARY);
                        for(int k=1;k<sorted.size();k++){
                            Object x=sorted.get(k-1),y=sorted.get(k);
                            if(mode==3)require(collator.compare((String)field(x,"title"),(String)field(y,"title"))<=0,"name order");
                            else{
                                String attr=mode==1?"year":"count";
                                int lhs=(int)field(x,attr),rhs=(int)field(y,attr);
                                require(rhs<=0 || lhs>=rhs,"descending "+attr);
                            }
                        }
                    }
                }
                ui(()->{method(d.getClass(),"back").invoke(d);return null;});
                await(()->hero.isShown() && ((List<?>)field(d,"songs")).size()==6 && list.getFooterViewsCount()==1,"back to preview");
                Thread.sleep(390);
            }
            android.widget.HorizontalScrollView horizontal=(android.widget.HorizontalScrollView)field(shelf,"scroll");
            ui(()->{list.setSelection(list.getCount()-1);return null;});
            await(()->horizontal.isShown() && detailRow209(horizontal,ct,2,null)!=null,"inline album cells");
            android.view.ViewGroup columns=(android.view.ViewGroup)field(shelf,"columns");
            require(ui(()->columns.getChildCount()>1 && columns.getChildAt(0).getWidth()==horizontal.getWidth()
                    && ((android.view.ViewGroup)columns.getChildAt(0)).getChildCount()==3),"one column with three albums");
            ui(()->{horizontal.fling(1200);return null;});
            await(()->horizontal.getScrollX()==horizontal.getWidth(),"second column settled");
            Thread.sleep(400);
            snapshot51(tablet?"phaseJ210-tablet-albums":"phaseJ210-phone-albums");
            android.view.View albumRow=ui(()->detailRow209(horizontal,ct,2,null));
            require(ui(()->(int)field(albumRow.getTag(),"count")>0),"real track count");
            require(ui(()->((android.view.ViewGroup)albumRow).getChildAt(3) instanceof android.widget.ImageButton),"favorite action");
            starts[0]=0;previous[0]=0;
            tapPhaseJ209(albumRow);
            await(()->field(d,"detail")!=null&&(int)field(field(d,"detail"),"type")==2&&!((List<?>)field(d,"songs")).isEmpty(),
                    "album row opens real album and track list");
            int phoneSize=ui(()->Math.round(art.getWidth()/art.getResources().getDisplayMetrics().density));
            require(ui(()->art.getHeight()==art.getWidth())&& (tablet?phoneSize<=160:cfg.screenWidthDp<360||phoneSize>=150),
                    "real album hero sized for current layout: "+phoneSize);
            long album=(long)field(field(d,"detail"),"id");
            Thread.sleep(850);snapshot51(tablet?"phaseJ209-tablet-album":"phaseJ209-phone-album");
            result.putInt("albumEntrances",starts[0]);require(starts[0]==1,"one album slide across network completion");
            ui(()->{list.getViewTreeObserver().removeOnPreDrawListener(motion);return null;});
            if(!tablet){
                turn38(true);
                Object restored=field(activity,"discover");
                await(()->field(restored,"detail")!=null&&(long)field(field(restored,"detail"),"id")==album
                        && field(restored,"parentArtist")!=null&&!((List<?>)field(restored,"songs")).isEmpty(),"actual rotation restores nested album and parent identity");
                require(ui(()->((android.view.View)field(restored,"detailPane")).isShown()),"short landscape keeps parallel album/list layout");
                Thread.sleep(850);snapshot51("phaseJ209-phone-land-album");
            }
            Object active=field(activity,"discover");
            tapDock67((android.view.View)field(active,"back"));
            await(()->field(active,"detail")!=null&&(long)field(field(active,"detail"),"id")==id
                    && (int)field(field(active,"detail"),"type")==3&&!((List<?>)field(active,"songs")).isEmpty(),"toolbar returns from album to real original artist");
            Object restoredShelf=field(active,"shelf");
            android.widget.HorizontalScrollView strip=(android.widget.HorizontalScrollView)field(restoredShelf,"scroll");
            try{
                await(()->strip.getWidth()>0 && strip.getScrollX()==strip.getWidth(),"return restores album page");
            }finally{
                result.putString("shelfState",ui(()->"stored="+field(field(active,"artistPage"),"shelfPage")
                        +" bound="+field(restoredShelf,"page")+" x="+strip.getScrollX()+"/"+strip.getWidth()
                        +" first="+((android.widget.ListView)field(active,"list")).getFirstVisiblePosition()));
            }
            tapDock67((android.view.View)field(active,"searchAction"));
            android.widget.EditText input=(android.widget.EditText)field(active,"artistInput");
            await(()->input.isShown(),"artist search");
            String title=(String)field(((List<?>)field(field(active,"artistPage"),"albums")).get(0),"title");
            ui(()->{input.setText(title);((android.view.ViewGroup)field(active,"artistTabs")).getChildAt(1).performClick();return null;});
            await(()->!((List<?>)field(active,"matches")).isEmpty(),"current artist album search");
            ui(()->{
                input.setText("");((android.view.ViewGroup)field(active,"artistTabs")).getChildAt(0).performClick();
                List<?> songs=(List<?>)field(active,"songs");require(songs.size()>6,"search spans full loaded songs");
                input.setText((String)field(songs.get(7),"title"));return null;
            });
            require(!((List<?>)field(active,"songs")).isEmpty(),"eighth track reachable");
            ui(()->{method(active.getClass(),"back").invoke(active);return null;});
            await(()->!input.isShown() && ((List<?>)field(active,"songs")).size()==6,"exit scoped search");
            Thread.sleep(500);
            android.widget.ListView results=(android.widget.ListView)field(active,"list");
            int[] slides={0,0};float[] lastPosition={0};
            android.view.ViewTreeObserver.OnPreDrawListener nav=()->{
                float x=results.getTranslationX();
                if(x<-2 && x<lastPosition[0]-2)slides[0]++;
                if(x>2 && x>lastPosition[0]+2)slides[1]++;
                lastPosition[0]=x;return true;
            };
            ui(()->{results.getViewTreeObserver().addOnPreDrawListener(nav);return null;});
            tapDock67((android.view.View)field(active,"back"));
            await(()->Boolean.TRUE.equals(method(active.getClass(),"atSearch").invoke(active))
                    && "Tobu".equals(field(active,"query")) && !((List<?>)field(active,"summaryRows")).isEmpty(),"second Back restores query and overview");
            Thread.sleep(450);
            require(slides[0]==1,"one return slide into cached search, got "+slides[0]);
            ui(()->{
                Constructor<?> make=ct.getDeclaredConstructor(int.class,long.class,String.class,String.class,String.class,String.class);
                make.setAccessible(true);
                Object item=make.newInstance(1,987654321L,"","QA List","","");
                setField(item,"owner",method(activity.getClass(),"platform").invoke(activity));
                Class<?> track=loader.loadClass(context.getPackageName()+".Track");
                List<Object> rows=new ArrayList<>();
                for(int k=0;k<12;k++)rows.add(savedFixture(track,991000+k));
                ((android.util.LruCache)field(active,"pages")).put("list:APPLE:987654321",rows);
                method(active.getClass(),"openItem",ct).invoke(active,item);return null;
            });
            await(()->((List<?>)field(active,"songs")).size()==12,"playlist from cached results");
            Thread.sleep(480);
            result.putString("routeSlides",java.util.Arrays.toString(slides));
            require(slides[1]==1,"one playlist slide, got "+slides[1]);
            ui(()->{results.getViewTreeObserver().removeOnPreDrawListener(nav);return null;});
            result.putString("phaseJ209Detail",(tablet?"Pad":"Phone portrait then actual rotation")+" public search -> Tobu artist -> real albums -> album -> artist -> original search; album square "+phoneSize+"dp");
        }finally{putBack(sound,oldSound,"fusion","recommend","launchTab","animationMode");putBack(catalog,oldCatalog,"source");}
    }

    private void catalog20808(Bundle result)throws Exception{
        bindAndLaunch();
        String pkg=context.getPackageName();
        Class<?> apple=loader.loadClass(pkg+".AppleMusic");
        Method songs=method(apple,"songs",int.class,long.class,String.class,int.class);
        Method search=method(apple,"search",int.class,String.class,int.class);
        Method preview=method(apple,"preview",loader.loadClass(pkg+".Track"));
        Set<Long> ids=new HashSet<>();
        List<?> first=(List<?>)songs.invoke(null,0,0L,"Tobu",0);
        for(Object t:first)ids.add((Long)field(t,"id"));
        int n=ids.size();
        for(Object t:(List<?>)songs.invoke(null,0,0L,"Tobu",1))ids.add((Long)field(t,"id"));
        result.putInt("appleSongs",ids.size());
        require(n>0 && ids.size()>n,"distinct Apple Music pages");
        Object stream=preview.invoke(null,first.get(0));
        require((boolean)field(stream,"preview") && !(boolean)field(stream,"downloadable"),"public preview only");
        android.media.MediaPlayer mp=new android.media.MediaPlayer();
        try{
            mp.setDataSource((String)field(stream,"url"));
            mp.prepare();mp.setVolume(0,0);mp.start();Thread.sleep(1100);
            result.putInt("previewPosition",mp.getCurrentPosition());
            require(mp.getCurrentPosition()>0,"Apple Music preview decodes");
        }finally{mp.release();}
        List<?> albums=(List<?>)search.invoke(null,2,"Tobu",0);
        require(!albums.isEmpty(),"album search");
        Object album=albums.get(0);
        Object detail=method(apple,"detail",album.getClass()).invoke(null,album);
        result.putInt("albumSongs",((List<?>)field(detail,"songs")).size());
        require(result.getInt("albumSongs")>0,"album lookup");
        List<?> lists=(List<?>)search.invoke(null,1,"Taylor Swift",0);
        result.putInt("applePlaylists",lists.size());
        require(!lists.isEmpty(),"MusicKit playlist search");
        List<?> playlist=(List<?>)songs.invoke(null,0,(long)field(lists.get(0),"id"),"",0);
        result.putInt("playlistSongs",playlist.size());
        require(!playlist.isEmpty(),"MusicKit playlist tracks");
        List<?> artists=(List<?>)search.invoke(null,3,"Tobu",0);
        require(!artists.isEmpty() && !((String)field(artists.get(0),"cover")).isEmpty(),"MusicKit artist art");
        result.putInt("appleArtists",artists.size());
        Object artist=method(apple,"detail",artists.get(0).getClass()).invoke(null,artists.get(0));
        result.putInt("artistSongs",((List<?>)field(artist,"songs")).size());
        require(result.getInt("artistSongs")>0,"artist tracks");
        List<?> next=(List<?>)search.invoke(null,1,"Taylor Swift",1);
        require(!next.isEmpty() && !field(next.get(0),"id").equals(field(lists.get(0),"id")),"MusicKit second page");
        result.putInt("applePlaylistsPageTwo",next.size());
    }
    private void transitionFrames207(Bundle result,android.widget.ScrollView home,android.view.View bar)throws Exception{
        Object band=field(activity,"frostBand"),bg=field(activity,"browseBackground");
        android.view.View root=(android.view.View)field(activity,"root"),mini=(android.view.View)field(activity,"mini"),
                thumb=(android.view.View)field(activity,"thumb"),cover=(android.view.View)field(activity,"cover"),
                settings=(android.view.View)field(activity,"settings");
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        Method expand=method(activity.getClass(),"expand",boolean.class);
        int[] frames=new int[3];
        String[] error={null};
        android.view.ViewTreeObserver.OnPreDrawListener check=()->{
            try{
                if(root.getBackground()!=bg)error[0]="backdrop reparented";
                if(home.isShown() && field(band,"active")!=bar)error[0]="missing band on visible frame";
                if((boolean)field(activity,"playerTransition")){
                    if(!(boolean)field(activity,"flyingCover") || thumb.getAlpha()!=0 || cover.getAlpha()!=0)
                        error[0]="flight must own both endpoints";
                    if(((android.view.View)field(activity,"details")).getTranslationY()!=0)
                        error[0]="transport moved into system gesture strip";
                    frames[(boolean)field(activity,"expanded")?0:1]++;
                }
                if(settings.isShown() && home.isShown())frames[2]++;
            }catch(Exception failure){error[0]=failure.toString();}
            return true;
        };
        ui(()->{
            prefs.edit().putBoolean("bottomFrost",true).putInt("bottomFrostAreas",511).apply();
            method(activity.getClass(),"refreshBottomFrost").invoke(activity);
            home.scrollTo(0,home.getHeight());
            root.getViewTreeObserver().addOnPreDrawListener(check);
            return null;
        });
        try{
            waitForIdleSync();Thread.sleep(220);
            int y=ui(home::getScrollY);
            for(boolean open:new boolean[]{true,false,true,false}){
                ui(()->{expand.invoke(activity,open);return null;});
                if(open && frames[1]>0)Thread.sleep(95);
                else await(()->!(boolean)field(activity,"playerTransition"),"player settled");
            }
            require(ui(()->thumb.getAlpha()==1 && cover.getAlpha()==1 && mini.isShown()),"flight hands off to mini");
            ui(()->{method(activity.getClass(),"drawerSettings",int.class).invoke(activity,0);return null;});
            Thread.sleep(420);
            ui(()->{activity.onBackPressed();return null;});
            await(()->!settings.isShown(),"settings return");
            require(ui(()->home.getScrollY()==y),"return keeps scroll position");
            require(error[0]==null,"invalid frame: "+error[0]);
            require(frames[0]>0 && frames[1]>0 && frames[2]>0,"observed opening, closing and settings return");
            result.putString("playerAndSettingsFrames",java.util.Arrays.toString(frames));
            for(boolean enabled:new boolean[]{false,true}){
                ui(()->{
                    prefs.edit().putBoolean("surfaceGlass",enabled).apply();
                    method(activity.getClass(),"barStyle").invoke(activity);
                    require((mini.getBackground().getAlpha()<255)==enabled,"control blur independent of page blur");
                    return null;
                });
            }
        }finally{
            ui(()->{
                root.getViewTreeObserver().removeOnPreDrawListener(check);
                prefs.edit().remove("bottomFrost").remove("bottomFrostAreas").apply();
                method(activity.getClass(),"refreshBottomFrost").invoke(activity);return null;
            });
        }
    }
    private void edgeLayout208(Bundle result)throws Exception{
        if(context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode()>=20803
                && android.os.Build.VERSION.SDK_INT>=33)pullSeam20803(result);
        Object catalog=field(activity,"discover");
        android.widget.ListView list=(android.widget.ListView)field(catalog,"list");
        android.view.View filters=(android.view.View)field(catalog,"filters"),strip=(android.view.View)field(catalog,"sectionBar");
        android.view.View mini=(android.view.View)field(activity,"mini"),left=(android.view.View)field(activity,"unfold"),
                right=(android.view.View)field(activity,"backTop");
        boolean separatedUI=context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode()>=20804;
        // Seed the in-memory result cache so the test runs without remote calls.
        ui(()->{
            String pkg=context.getPackageName();
            Class<?> fusion=loader.loadClass(pkg+".FusionSearch");
            List<?> order=(List<?>)method(fusion,"enabled",SharedPreferences.class).invoke(null,context.getSharedPreferences("sound",0));
            Constructor<?> ctor=loader.loadClass(pkg+".FusionSearch$Bucket").getDeclaredConstructor();
            Constructor<?> track=loader.loadClass(pkg+".Track").getDeclaredConstructor(long.class,String.class,String.class,
                    String.class,long.class,String.class);
            ctor.setAccessible(true);track.setAccessible(true);
            Object songs=field(catalog,"fusion");
            if(separatedUI){
                Constructor<?> tab=loader.loadClass(pkg+".DiscoverView$SearchTab").getDeclaredConstructor();
                tab.setAccessible(true);
                Map tabs=(Map)field(catalog,"searchTabs");
                for(int i=0;i<4;i++)tabs.put(i,tab.newInstance());
                setField(catalog,"tabScope","true|"+order+"|QA");
                Constructor<?> item=loader.loadClass(pkg+".CatalogItem").getDeclaredConstructor(int.class,long.class,
                        String.class,String.class,String.class,String.class);
                item.setAccessible(true);
                for(int type=1;type<=3;type++){
                    Map raw=(Map)field(field(tabs.get(type),"results"),"raw");
                    for(Object provider:order){
                        Object bucket=ctor.newInstance();
                        setField(bucket,"done",true);raw.put(provider,bucket);
                    }
                    List entries=(List)field(raw.get(order.get(0)),"items");
                    for(int i=0;i<6;i++)entries.add(item.newInstance(type,1000L+i,"","QA "+i,"",""));
                }
                songs=field(tabs.get(0),"results");
            }
            Map buckets=(Map)field(songs,"raw");
            for(Object provider:order)buckets.put(provider,ctor.newInstance());
            List rows=(List)field(buckets.get(order.get(0)),"tracks");
            for(int i=0;i<60;i++)rows.add(track.newInstance(81000000L+i,"QA "+i,"Edge","",180000L,""));
            ((List)field(buckets.get(order.get(0)),"ends")).add(rows.size());
            for(Object bucket:buckets.values())setField(bucket,"done",true);
            method(activity.getClass(),"runSearch",String.class,boolean.class).invoke(activity,"QA",false);
            List summary=(List)field(catalog,"summaryRows");
            require(summary.size()==23 && summary.get(0).equals(3) && summary.get(3).equals(0)
                    && summary.get(14).equals(1) && summary.get(20).equals(2),"overview order and section limits");
            result.putString("overview","2 artists, 10 songs, 5 playlists, 2 albums");
            method(catalog.getClass(),"chooseType",int.class).invoke(catalog,0);
            return null;
        });
        await(()->list.isShown() && list.getCount()-list.getFooterViewsCount()==61 && list.getChildCount()>2 && strip.getHeight()>0,"fusion fixture");
        waitForIdleSync();
        android.animation.ValueAnimator barMotion=(android.animation.ValueAnimator)field(field(activity,"bottomBar"),"motion");
        if(separatedUI){
            android.view.View dock=(android.view.View)field(activity,"dock");
            await(()->!barMotion.isRunning() && !dock.isShown() && mini.isShown(),"search hides only Dock by default");
            int width=activity.getResources().getConfiguration().smallestScreenWidthDp;
            float density=activity.getResources().getDisplayMetrics().density;
            int stripHeight=ui(()->((android.view.View)field(activity,"miniStrip")).getHeight());
            require(stripHeight==Math.round((width>=600?54:48)*density),"compact strip dimension");
            result.putInt("miniStripPx",stripHeight);
            Map tabs=(Map)field(catalog,"searchTabs");
            Map original=new HashMap(tabs);
            int[] initial=new int[2];ui(()->{filters.getLocationInWindow(initial);return null;});
            for(int index:new int[]{1,2,3,0,2,0}){
                ui(()->{((android.view.ViewGroup)filters).getChildAt(index+1).performClick();return null;});
                waitForIdleSync();
                ui(()->{
                    int[] pos=new int[2];filters.getLocationInWindow(pos);
                    require(pos[0]==initial[0] && list.getTranslationX()==0,"search categories horizontally fixed");
                    require(tabs.get(index)==original.get(index) && field(catalog,"fusion")==field(tabs.get(index),"results")
                            && ((Map)field(tabs.get(index),"pending")).isEmpty(),"cached category reused without new requests");
                    return null;
                });
            }
            result.putString("tabReuse","6 switches / 0 new requests");
            ui(()->{
                context.getSharedPreferences("sound",0).edit().putInt("hideDockPort",8).putInt("hideDockLand",8).commit();
                method(activity.getClass(),"updateChrome").invoke(activity);return null;
            });
            await(()->!barMotion.isRunning() && dock.isShown() && list.getChildCount()>2,"search Dock opt-in");
        }
        boolean fold=ui(()->!(boolean)method(activity.getClass(),"tablet").invoke(activity)
                && activity.getResources().getConfiguration().orientation==1);
        boolean foldMotion=fold && context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode()>=20805;
        Set<Integer> widths=new LinkedHashSet<>();
        android.view.ViewTreeObserver.OnPreDrawListener samples=()->{
            if(left.isShown() && left.getAlpha()>0 && left.getAlpha()<1)widths.add(mini.getWidth());
            return true;
        };
        ui(()->{
            if(foldMotion)mini.getViewTreeObserver().addOnPreDrawListener(samples);
            require(list.getHeaderViewsCount()==1 && filters.getParent()==list.getChildAt(0)
                    && strip.getParent()==filters.getParent(),"both filters belong to the first list row");
            android.view.View filterButton=(android.view.View)field(catalog,"filterButton");
            android.view.View more=(android.view.View)field(catalog,"copyList");
            require(filterButton.isShown() && more.isShown() && filterButton.getParent()==strip &&
                    filterButton.getRight()<=more.getLeft(),"filter before overflow");
            int dy=filters.getHeight()/2,y=screenY208(filters),p=screenY208(strip),r=screenY208(list.getChildAt(1));
            list.scrollListBy(dy);
            require(screenY208(filters)==y-dy && screenY208(strip)==p-dy && screenY208(list.getChildAt(1))==r-dy,
                    "both filters move with songs");
            list.scrollListBy(list.getChildAt(0).getHeight()+dy);
            if(fold)method(activity.getClass(),"setFolded",boolean.class).invoke(activity,true);
            return null;
        });
        await(()->!barMotion.isRunning() && list.getFirstVisiblePosition()>0 && !strip.isShown() && !filters.isShown(),"filters scrolled away");
        waitForIdleSync();
        ui(()->{
            if(foldMotion){
                mini.getViewTreeObserver().removeOnPreDrawListener(samples);
                result.putString("foldWidths",widths.toString());
                require(widths.size()>=2,"several intermediate player widths while fading side controls");
                require(left.getBackground().getAlpha()<255 && right.getBackground().getAlpha()<255,
                        "both folded controls have translucent glass");
                Object mid=mini.getBackground();
                int[] xy=new int[2];mini.getLocationInWindow(xy);
                float origin=xy[0]+(float)field(mid,"rampLeft"),width=(float)field(mid,"rampWidth");
                require(width>mini.getWidth(),"ramp includes side controls");
                for(android.view.View part:new android.view.View[]{left,right}){
                    part.getLocationInWindow(xy);
                    Object fill=part.getBackground();
                    require(field(fill,"stops")==field(mid,"stops") && (float)field(fill,"rampWidth")==width
                            && Math.abs(xy[0]+(float)field(fill,"rampLeft")-origin)<1
                            && part.getBackground().getAlpha()==mini.getBackground().getAlpha(),"same ramp through all three shapes");
                }
                result.putString("continuousGradient",origin+" / "+width);
            }
            if(fold){
                for(android.view.View v:new android.view.View[]{left,right})
                    require(v.isShown() && mini.isShown() && screenY208(v)==screenY208(mini) && v.getHeight()==mini.getHeight(),
                            "aligned collapsed controls: "+viewPosHome68(v)+" vs "+viewPosHome68(mini));
                result.putString("folded",viewPosHome68(left)+" "+viewPosHome68(mini)+" "+viewPosHome68(right));
            }
            list.setSelection(list.getCount()-1);
            return null;
        });
        await(()->list.getLastVisiblePosition()==60,"last result reachable");
        if(foldMotion){
            SharedPreferences preferences=context.getSharedPreferences("sound",0);
            ui(()->{
                preferences.edit().putBoolean("quickTop",false).apply();
                method(activity.getClass(),"barStyle").invoke(activity);return null;
            });
            waitForIdleSync();
            ui(()->{
                int[] at=new int[2];left.getLocationInWindow(at);int start=at[0];
                mini.getLocationInWindow(at);
                require(!right.isShown() && left.isShown() && (float)field(mini.getBackground(),"rampWidth")==at[0]+mini.getWidth()-start,
                        "two-part ramp ends exactly at the wider player");
                preferences.edit().putBoolean("quickTop",true).apply();
                method(activity.getClass(),"barStyle").invoke(activity);
                result.putBoolean("twoPartGradient",true);return null;
            });
            waitForIdleSync();
        }
        ui(()->{
            android.view.View last=list.getChildAt(list.getChildCount()-1);
            require(!mini.isShown() || screenY208(last)+last.getHeight()<=screenY208(mini),"last song clears player");
            method(activity.getClass(),"goTop").invoke(activity);
            return null;
        });
        await(()->!barMotion.isRunning() && filters.isShown() && strip.isShown() && list.getFirstVisiblePosition()==0
                && list.getChildAt(0).getTop()==list.getListPaddingTop() && !left.isShown() && !right.isShown(),"filters restored without standalone shortcut");
        waitForIdleSync();
        ui(()->{
            android.view.ViewGroup dock=(android.view.ViewGroup)field(activity,"dock");
            if(dock.isShown() && dock.getWidth()>dock.getHeight()){
                int y=-1,h=0,n=0;
                for(int i=0;i<dock.getChildCount();i++){
                    android.view.View v=dock.getChildAt(i);
                    if(!v.isShown())continue;
                    if(n++==0){y=screenY208(v);h=v.getHeight();}
                    require(screenY208(v)==y && v.getHeight()==h,"equal dock destinations");
                }
                require(n>=2 && y+h<=dock.getRootView().getHeight(),"expanded dock buttons in bounds");
                result.putString("dock",n+" buttons at y="+y+" height="+h);
            }
            result.putString("viewport",activity.getResources().getConfiguration().screenWidthDp+"dp");
            return null;
        });
    }
    private void searchDockFrames72(Bundle result)throws Exception{
        android.view.View root=(android.view.View)field(activity,"root");
        android.view.View mini=(android.view.View)field(activity,"mini"),dock=(android.view.View)field(activity,"dock");
        android.view.View finder=(android.view.View)field(activity,"finder");
        android.view.View trigger=(android.view.View)field(activity,"headerSearch");
        await(()->mini.isShown() && dock.isShown() && trigger.isShown() && mini.getHeight()>0,"real dock and restored mini visible");
        Thread.sleep(500);
        android.view.View[] bars={mini,dock};
        int[] original=new int[2],jump=new int[2],at=new int[2],frames=new int[2];
        boolean[] ime={false};
        android.view.ViewTreeObserver.OnPreDrawListener watcher=()->{
            android.view.WindowInsets insets=root.getRootWindowInsets();
            if(insets!=null&&insets.isVisible(android.view.WindowInsets.Type.ime())){
                ime[0]=true;frames[1]++;
            }
            frames[0]++;
            for(int i=0;i<bars.length;i++)if(bars[i].isShown()&&bars[i].getAlpha()>.01f){
                bars[i].getLocationOnScreen(at);
                jump[i]=Math.max(jump[i],original[i]-at[1]);
            }
            return true;
        };
        ui(()->{
            for(int i=0;i<bars.length;i++){bars[i].getLocationOnScreen(at);original[i]=at[1];}
            root.getViewTreeObserver().addOnPreDrawListener(watcher);
            return null;
        });
        try{
            for(int round=0;round<2;round++){
                ui(()->{ime[0]=false;require(trigger.performClick(),"tap search");return null;});
                await(()->ime[0] && finder.isShown() && (float)field(finder,"fraction")>.99f,"real keyboard opened");
                Thread.sleep(460);
                ui(()->{
                    int bottom=root.getRootWindowInsets().getInsets(android.view.WindowInsets.Type.ime()).bottom;
                    android.view.View card=(android.view.View)field(finder,"card");
                    card.getLocationOnScreen(at);
                    require(bottom>0 && at[1]+card.getHeight()<=root.getRootView().getHeight()-bottom+1,"history clears keyboard");
                    method(finder.getClass(),"dismiss").invoke(finder);return null;
                });
                await(()->!finder.isShown() && !(boolean)field(activity,"keyboard") && mini.isShown() && dock.isShown(),"dock restored");
                Thread.sleep(400);
            }
        }finally{
            ui(()->{root.getViewTreeObserver().removeOnPreDrawListener(watcher);return null;});
            result.putString("searchFrames72","frames/ime="+Arrays.toString(frames)+" mini/dock upward px="+Arrays.toString(jump));
        }
        require(jump[0]<=1 && jump[1]<=1,"no upward jump on keyboard show or hide");
    }
    private void save208(Bundle result)throws Exception{
        bindAndLaunch();
        SharedPreferences sound=context.getSharedPreferences("sound",0);
        SharedPreferences history=context.getSharedPreferences("download_history",0);
        Map<String,?> saved=sound.getAll(),records=history.getAll();
        String pkg=context.getPackageName();
        Class<?> track=loader.loadClass(pkg+".Track"),bili=loader.loadClass(pkg+".Bilibili");
        Object ledger=field(service,"downloads");
        Method find=method(ledger.getClass(),"find",long.class);
        Object candidate=null;long shortest=180001;
        for(Object row:(List<?>)method(bili,"songs",int.class,long.class,String.class).invoke(null,0,0L,"")){
            long len=(long)field(row,"duration");
            if(len>=15000 && len<shortest){shortest=len;candidate=row;}
        }
        require(candidate!=null,"short public video");
        Object song=((List<?>)method(bili,"parts",track).invoke(null,candidate)).get(0);
        long id=(long)field(song,"id");
        require(find.invoke(ledger,id)==null,"unused fixture");
        Uri published=null;
        try{
            sound.edit().putBoolean("saveOnPlay",true).putInt("downloadFormat",1).putInt("videoDownload",0)
                .remove("downloadTree").putBoolean("autoImport",false).commit();
            ui(()->{method(service.getClass(),"playCatalog",List.class,track,boolean.class)
                    .invoke(service,Collections.singletonList(song),song,false);return null;});
            await(()->currentId()==id && (boolean)field(service,"playing"),"online playback");
            await(()->find.invoke(ledger,id)!=null,"automatic download started");
            Object entry=find.invoke(ledger,id);
            long deadline=SystemClock.elapsedRealtime()+90000;
            while(SystemClock.elapsedRealtime()<deadline && Arrays.asList("RUNNING","QUEUED").contains(field(entry,"state").toString()))Thread.sleep(250);
            require("COMPLETE".equals(field(entry,"state").toString()),"saved: "+field(entry,"detail"));
            published=(Uri)field(entry,"uri");
            android.media.MediaMetadataRetriever reader=new android.media.MediaMetadataRetriever();
            try{
                reader.setDataSource(context,published);
                long ms=Long.parseLong(reader.extractMetadata(9));
                require(reader.extractMetadata(12).contains("mpeg") && Math.abs(ms-(long)field(song,"duration"))<=4000,"MP3 readback");
                result.putLong("autoSavedMp3Ms",ms);
            }finally{reader.release();}
        }finally{
            ui(()->{method(service.getClass(),"userPause").invoke(service);return null;});
            if(published!=null && "content".equals(published.getScheme()))context.getContentResolver().delete(published,null,null);
            putBack(sound,saved,"saveOnPlay","downloadFormat","videoDownload","downloadTree","autoImport");
            putBack(history,records,"items");
        }
    }
    private void i18n208(Bundle result)throws Exception{
        Context c=getTargetContext();
        String base="io.github.queqian1961.relaxer.";
        Class<?> ui=c.getClassLoader().loadClass(base+"UiText");
        Method load=ui.getDeclaredMethod("load",Context.class,android.content.res.Configuration.class);load.setAccessible(true);
        Method trans=ui.getDeclaredMethod("t",String.class);trans.setAccessible(true);
        SharedPreferences prefs=c.getSharedPreferences("sound",0);
        int old=prefs.getInt("appLanguage",0);
        String[] codes={"zh-Hant","en","ja","ko","fr","de","es","ru","pt"};
        try{
            for(int i=0;i<codes.length;i++){
                String code=codes[i];
                try(InputStream in=c.getAssets().open("i18n/"+code+".json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] data=new byte[8192];int n;
                    while((n=in.read(data))!=-1)out.write(data,0,n);
                    org.json.JSONObject dict=new org.json.JSONObject(out.toString("UTF-8"));
                    prefs.edit().putInt("appLanguage",i+2).commit();
                    load.invoke(null,c,c.getResources().getConfiguration());
                    String test=(String)trans.invoke(null,"设置");
                    result.putString(code,test+" / "+dict.getString("设置"));
                    require(test.equals(dict.getString("设置")),code+" translation");
                    for(String key:new String[]{"界面","分离式UI","高斯模糊效果","修改本地备注","免责声明","项目与平台关系","适用法律与责任范围"}){
                        require(!dict.getString(key).isEmpty() && dict.getString(key).equals(trans.invoke(null,key)),code+" "+key);
                    }
                    require(!dict.has("设计灵感 · MIT"),"remove legacy credit "+code);
                }
            }
        }finally{prefs.edit().putInt("appLanguage",old).commit();}
    }
    private void formats208(Bundle result)throws Exception{
        Context app=getTargetContext();
        String base="io.github.queqian1961.relaxer.";
        Class<?> converter=app.getClassLoader().loadClass(base+"AudioConverter");
        Method convert=converter.getDeclaredMethod("convert",Context.class,Uri.class,File.class,String.class);
        convert.setAccessible(true);
        File source=File.createTempFile("qa-sine",".wav",app.getCacheDir());
        try{
            java.nio.ByteBuffer wav=java.nio.ByteBuffer.allocate(44+44100*8).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            wav.putInt(0x46464952).putInt(wav.capacity()-8).putInt(0x45564157).putInt(0x20746d66).putInt(16);
            wav.putShort((short)1).putShort((short)2).putInt(44100).putInt(176400).putShort((short)4).putShort((short)16);
            wav.putInt(0x61746164).putInt(wav.capacity()-44);
            for(int n=0;n<88200;n++){
                short sample=(short)(Math.sin(n*2*Math.PI*440/44100)*15000);
                wav.putShort(sample).putShort(sample);
            }
            try(FileOutputStream out=new FileOutputStream(source)){out.write(wav.array());}
            for(String ext:new String[]{"mp3","flac","m4a","wav"}){
                File output=File.createTempFile("qa-convert","."+ext,app.getCacheDir());
                android.media.MediaMetadataRetriever retriever=new android.media.MediaMetadataRetriever();
                try{
                    convert.invoke(null,app,Uri.fromFile(source),output,ext);
                    retriever.setDataSource(output.getAbsolutePath());
                    long ms=Long.parseLong(retriever.extractMetadata(9));
                    String mime=retriever.extractMetadata(12);
                    if(Math.abs(2000-ms)>150 || output.length()<2000 || mime==null ||
                            !mime.contains(ext.equals("mp3")?"mpeg":ext.equals("m4a")?"mp4":ext))
                        throw new AssertionError(ext+" "+mime+" duration="+ms);
                    result.putString(ext,mime+" "+ms+"ms "+output.length()+"B");
                }finally{retriever.release();output.delete();}
            }
        }finally{source.delete();}
    }
    private void drag212(long start,float x,float y,int action)throws Exception{
        // Inject at the Activity like miniInput. InputDispatcher resamples MOVE
        // coordinates up to half a step ahead on the virtual device.
        ui(()->{
            MotionEvent event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,x,y,0);
            try{activity.dispatchTouchEvent(event);}finally{event.recycle();}
            return null;
        });
    }
    private void miniDrag212(Bundle result,String tag,long id,int direction)throws Exception{
        android.view.View info=(android.view.View)field(activity,"miniInfo"),other=(android.view.View)field(activity,"neighborMini");
        android.widget.TextView next=(android.widget.TextView)field(activity,"neighborTitle"),by=(android.widget.TextView)field(activity,"neighborArtist");
        android.widget.ImageView thumb=(android.widget.ImageView)field(activity,"neighborThumb");
        android.view.View play=(android.view.View)field(activity,"miniPlay"),seek=(android.view.View)field(activity,"miniSeek");
        float density=activity.getResources().getDisplayMetrics().density;
        float threshold=Math.min(Math.round(density*100),Math.max(Math.round(density*56),info.getWidth()*.4f));
        require(info.isShown() && info.getWidth()>threshold,"room for mini drag "+info.getWidth());
        result.putString(tag+"Gate","width="+info.getWidth()+" threshold="+threshold);
        for(int mode:new int[]{0,1,2,3}){
            int[] at=new int[2],button=new int[2],timeline=new int[2];
            ui(()->{info.getLocationOnScreen(at);play.getLocationOnScreen(button);seek.getLocationOnScreen(timeline);return null;});
            float x=at[0]+info.getWidth()*.5f,y=at[1]+info.getHeight()*.5f;
            long start=SystemClock.uptimeMillis(),before=currentId();
            float dx=direction*(threshold+(mode==1?-4:6)*density);
            drag212(start,x,y,MotionEvent.ACTION_DOWN);
            drag212(start,x+direction*13*density,y,MotionEvent.ACTION_MOVE);
            require(ui(()->other.isShown() && Math.abs(info.getTranslationX()-direction*13*density)<2
                    && Math.abs(other.getTranslationX()-info.getTranslationX()+direction*info.getWidth())<2),"immediate mini preview");
            if(mode==2){
                drag212(start,x-direction*36*density,y,MotionEvent.ACTION_MOVE);
                require(ui(()->info.getTranslationX()*direction<0 && other.getTranslationX()*direction>0
                        && next.getText().toString().equals("QA Sleeve "+Math.floorMod(before-id+direction,3))),"reverse in flight");
            }
            for(int n=1;n<=5;n++)drag212(start,x+dx*n/5,y,MotionEvent.ACTION_MOVE);
            Thread.sleep(120);
            ui(()->{
                int[] pos=new int[2];play.getLocationOnScreen(pos);
                require(Arrays.equals(pos,button),"mini transport fixed");
                seek.getLocationOnScreen(pos);require(Arrays.equals(pos,timeline),"timeline fixed");
                require(currentId()==before && other.isShown() && Math.abs(info.getTranslationX()-dx)<2
                        && Math.abs(other.getTranslationX()-dx+direction*info.getWidth())<2,"two sliding mini rows");
                require(thumb.getParent()==other && next.getParent()==by.getParent()
                        && ((android.view.View)next.getParent()).getParent()==other && thumb.getDrawable()!=null
                        && next.getText().toString().equals("QA Sleeve "+(before-id-direction)) && by.getText().toString().equals("QA"),"neighbor contents");
                return null;
            });
            if(mode==0)snapshot51(tag+"-mini");
            float end=mode==2?direction*14*density:dx;
            if(mode==2)drag212(start,x+end,y,MotionEvent.ACTION_MOVE);
            drag212(start,x+end,y,mode==0?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP);
            await(()->currentId()==before-(mode==3?direction:0) && !other.isShown()
                    && info.getTranslationX()==0 && field(activity,"miniMotion")==null,"settled mini "+tag+" "+mode);
            Thread.sleep(140);
        }
    }
    private void player212(Bundle result,boolean landscape)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0),catalog=getTargetContext().getSharedPreferences("catalog",0);
        Map<String,?> old=prefs.getAll(),prior=catalog.getAll();
        long id=8999900212L;
        List<Object> music=new ArrayList<>();
        try{
            prefs.edit().putBoolean("recommend",false).putBoolean("remember",false).putInt("launchTab",0)
                .putBoolean("foldDock",true).putBoolean("quickTop",true).putInt("animationMode",0)
                .putBoolean("slidePlayer",true).putBoolean("lyricsFirst",false).putBoolean("dockPlaylist",false).putBoolean("miniSwipe",true).commit();
            catalog.edit().putString("bookmarks","[{\"platform\":\"QQ\",\"id\":112233,\"name\":\"Original\"},{\"platform\":\"NETEASE\",\"id\":112233,\"name\":\"Other\"}]").commit();
            bindAndLaunch();
            if((activity.getResources().getConfiguration().orientation==2)!=landscape)turn38(landscape);
            await(()->field(activity,"service")!=null,"activity attached");
            Class<?> tt=loader.loadClass(context.getPackageName()+".Track");
            for(int i=0;i<3;i++)music.add(fixture(tt,id+i,"QA Sleeve "+i,60000));
            ui(()->{
                Object tracks=field(service,"tracks");
                for(int i=0;i<3;i++)put(tracks,id+i,music.get(i));
                method(service.getClass(),"play",List.class,long.class).invoke(service,Arrays.asList(id,id+1,id+2),id);
                return null;
            });
            await(()->currentId()==id && (Boolean)field(service,"playing"),"silent fixtures ready");
            android.view.View cover=(android.view.View)field(activity,"cover"),other=(android.view.View)field(activity,"neighborCover");
            Method expand=method(activity.getClass(),"expand",boolean.class);
            boolean wide=activity.getResources().getConfiguration().orientation==2;
            boolean tablet=(boolean)method(activity.getClass(),"tablet").invoke(activity);
            String tag=tablet?"pad212":wide?"wide212":"phone212";
            Thread.sleep(450);
            miniDrag212(result,tag,id,-1);
            miniDrag212(result,tag+"-prev",id,1);
            // An automatic transition during a drag must not turn one swipe into a double skip.
            android.view.View info=(android.view.View)field(activity,"miniInfo"),neighbor=(android.view.View)field(activity,"neighborMini");
            int[] p=ui(()->{int[] at=new int[2];info.getLocationOnScreen(at);return at;});
            long down=SystemClock.uptimeMillis();
            float left=p[0]+info.getWidth()*.18f,right=p[0]+info.getWidth()*.84f,mid=p[1]+info.getHeight()*.5f;
            drag212(down,right,mid,MotionEvent.ACTION_DOWN);
            drag212(down,left,mid,MotionEvent.ACTION_MOVE);
            require(ui(neighbor::isShown),"interrupted drag began");
            ui(()->{method(service.getClass(),"advance",boolean.class).invoke(service,false);return null;});
            drag212(down,left,mid,MotionEvent.ACTION_UP);
            Thread.sleep(340);
            require(ui(()->currentId()==id+1 && !neighbor.isShown() && info.getTranslationX()==0),"no second skip after auto");
            ui(()->{method(service.getClass(),"previous").invoke(service);return null;});
            await(()->currentId()==id && (Boolean)field(service,"playing"),"resume first track");
            result.putBoolean("interruptedMini",true);
            Thread.sleep(260);
            ui(()->{expand.invoke(activity,true);return null;});
            await(()->!(boolean)field(activity,"playerTransition") && cover.isShown() && cover.getWidth()>0,"full cover");
            Thread.sleep(300);
            for(int action:new int[]{0,2,-1,1}){
                int[] at=ui(()->{int[] pos=new int[2];cover.getLocationOnScreen(pos);return pos;});
                float x=at[0]+cover.getWidth()*.5f,y=at[1]+cover.getHeight()*.5f;
                float shortPull=Math.min(cover.getWidth()*.30f,120*activity.getResources().getDisplayMetrics().density);
                float dx=(action==1?1:-1)*(action==2?shortPull:cover.getWidth()*.54f);
                long start=SystemClock.uptimeMillis(),before=currentId();
                drag212(start,x,y,MotionEvent.ACTION_DOWN);
                for(int k=1;k<=6;k++)drag212(start,x+dx*k/6,y,MotionEvent.ACTION_MOVE);
                Thread.sleep(65);drag212(start,x+dx,y,MotionEvent.ACTION_MOVE);
                Thread.sleep(200);
                result.putString("swipe"+action,ui(()->{
                    Object drag=field(activity,"playerGestures");
                    return "origin="+x+","+y+" dx="+dx+" cover="+cover.getTranslationX()+" adjacent="+other.getTranslationX()
                            +" visible="+other.isShown()+" start="+field(drag,"initial")+" eligible="+field(drag,"eligible")
                            +" active="+field(drag,"dragging")+" track="+currentId()+" before="+before;
                }));
                if(action==0){
                    int width=cover.getWidth(),stage=((android.view.View)field(activity,"mediaLayer")).getWidth();
                    float pitch=Math.abs(other.getTranslationX()-cover.getTranslationX());
                    float density=activity.getResources().getDisplayMetrics().density;
                    int oldPitch=Math.max(width+Math.round(20*density),(stage+width)/2+Math.round(4*density));
                    float side=width*cover.getScaleX();
                    result.putString("gapPx",(oldPitch-side)+" -> "+(pitch-side));
                    require(Math.abs(pitch-side-2*(oldPitch-side))<=1,"doubled artwork gap");
                    snapshot51(tag+"-swipe");
                }
                require(ui(()->currentId()==before && Math.abs(cover.getTranslationX()-dx)<3 && other.isShown()
                        && other.getTranslationX()*dx<0),"both covers follow finger before commit");
                drag212(start,x+dx,y,action==0?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP);
                await(()->currentId()==(action<0?id+1:id) && !other.isShown() && cover.getTranslationX()==0,"swipe settles "+action);
                Thread.sleep(240);
            }
            ui(()->{((android.view.View)field(activity,"playerNext")).performClick();return null;});
            await(()->currentId()==id+1 && cover.getTranslationX()==0 && !other.isShown(),"button bypasses swipe");
            ui(()->{method(service.getClass(),"advance",boolean.class).invoke(service,false);return null;});
            await(()->currentId()==id+2 && cover.getTranslationX()==0 && !other.isShown(),"auto bypasses swipe");
            result.putString("covers","drag, cancel, left, right, button and automatic");
            ui(()->{expand.invoke(activity,false);return null;});
            await(()->!(boolean)field(activity,"playerTransition"),"collapsed");
            if(!wide && !tablet){
                ui(()->{method(activity.getClass(),"setFolded",boolean.class).invoke(activity,true);return null;});
                try{
                    await(()->!((android.view.View)field(activity,"miniBack")).isShown(),"folded previous hidden");
                }finally{result.putString("foldState",ui(()->field(activity,"folded")+" "+field(activity,"foldProgress")+" "+field(activity,"page")));}
                Thread.sleep(180);
                miniDrag212(result,tag+"-fold",id,1);
                ui(()->{expand.invoke(activity,true);return null;});
                await(()->!(boolean)field(activity,"playerTransition"),"expand from folded");
                for(String key:new String[]{"intro","sub","playerPrevious","playerNext","transport","playerQueue"}){
                    android.view.View v=(android.view.View)field(activity,key);
                    require(ui(()->v.isShown() && v.getAlpha()==1 && v.getTranslationX()==0 && v.getTranslationY()==0),"handoff "+key);
                }
                ui(()->{expand.invoke(activity,false);return null;});
                await(()->!(boolean)field(activity,"playerTransition"),"folded round trip");
                result.putBoolean("foldedHandoff",true);
            }
            Object library=field(activity,"playlists");
            List<?> pins=(List<?>)field(library,"bookmarks");
            Object pin=pins.get(0);
            Method set=method(library.getClass(),"saveRemark",pin.getClass(),String.class);
            Method label=method(pin.getClass(),"displayName");
            ui(()->{method(activity.getClass(),"openPlaylists").invoke(activity);return null;});
            Thread.sleep(500);
            android.widget.ListView lists=(android.widget.ListView)library;
            ui(()->{
                int index=((List<?>)field(library,"ordered")).indexOf(pin);
                int cols=(int)field(library,"columns");
                lists.setSelection(lists.getHeaderViewsCount()+index/cols);
                return null;
            });
            await(()->findText(lists,"Original")!=null,"pinned row");
            snapshot51(tag+"-pinned");
            ui(()->{
                android.view.View row=findText(lists,"Original");
                while(row!=null && !row.getClass().getName().endsWith("$CloudRow"))row=(android.view.View)row.getParent();
                require(row!=null && named(row,"修改本地备注")==null,"no exposed edit shortcut");
                clickNamed(row,"管理歌单");return null;
            });
            Thread.sleep(950);
            snapshot51(tag+"-pin-menu");
            ui(()->{
                android.view.View menu=((android.app.Dialog)field(activity,"sheet")).getWindow().getDecorView();
                require(findText(menu,"取消固定")!=null,"pin actions");
                clickNamed(menu,"修改本地备注");return null;
            });
            Thread.sleep(480);
            ui(()->{
                android.app.Dialog editor=(android.app.Dialog)field(activity,"sheet");
                android.view.View root=editor.getWindow().getDecorView();
                require(root.findFocus() instanceof android.widget.EditText,"remark editor");
                ((android.widget.EditText)root.findFocus()).setText("  Morning  ");
                clickNamed(root,"保存");
                return null;
            });
            Thread.sleep(430);
            ui(()->{
                require(label.invoke(pin).equals("Morning") && field(pin,"name").equals("Original")
                        && label.invoke(pins.get(1)).equals("Other"),"local alias isolation");
                require(new org.json.JSONArray(catalog.getString("bookmarks","")).getJSONObject(0).getString("remark").equals("Morning"),"alias persisted");
                set.invoke(library,pin," ");require(label.invoke(pin).equals("Original"),"restore original");
                method(activity.getClass(),"drawerSettings",int.class).invoke(activity,0);
                return null;
            });
            result.putBoolean("localRemark",true);Thread.sleep(500);
            Object settings=field(activity,"settings");
            boolean split=(boolean)field(settings,"split");
            snapshot51(tag+"-settings");
            for(int page:new int[]{6,16,8,1,2,10,4,9,5,14,15,7,17,3}){
                ui(()->{
                    if(split)((android.view.View[])field(settings,"sections"))[page].performClick();
                    else method(settings.getClass(),"open",int.class).invoke(settings,page);
                    require((int)field(settings,"page")==page,"settings page "+page);
                    return null;
                });
                Thread.sleep(250);
                for(int child:page==10?new int[]{11,12}:page==4?new int[]{13}:page==3?new int[]{18}:new int[]{}){
                    ui(()->{
                        if(child==18){
                            android.view.View about=(android.view.View)settings;
                            android.view.View qs=findText(about,"QsMusic");
                            require(qs!=null && findText((android.view.View)qs.getParent(),"MIT")!=null,"QsMusic license only");
                            clickNamed(about,"免责声明");
                        }else method(settings.getClass(),"open",int.class).invoke(settings,child);
                        return null;
                    });
                    Thread.sleep(320);
                    if(child==18){
                        android.widget.ScrollView scroll=(android.widget.ScrollView)field(settings,"scroll");
                        require(ui(()->(int)field(settings,"page")==18 && ((android.view.ViewGroup)field(settings,"content")).getChildCount()==17
                                && findText(scroll,"项目与平台关系")!=null),"disclaimer first section");
                        snapshot51(tag+"-notice");
                        ui(()->{scroll.scrollTo(0,scroll.getChildAt(0).getHeight());return null;});
                        Thread.sleep(360);
                        require(ui(()->scroll.getScrollY()>0 && findText(scroll,"适用法律与责任范围").getGlobalVisibleRect(new android.graphics.Rect())),"disclaimer last section");
                        snapshot51(tag+"-notice-end");result.putInt("disclaimerSections",17);
                    }
                    ui(()->{activity.onBackPressed();require((int)field(settings,"page")==page,"nested back "+child);return null;});
                    Thread.sleep(260);
                }
                if(!split){ui(()->{activity.onBackPressed();require((int)field(settings,"page")==0,"back to index");return null;});Thread.sleep(250);}
            }
            result.putString("settings",tag+" 14 categories and 4 subpages");
        }finally{
            putBack(catalog,prior,"bookmarks");
            putBack(prefs,old,"recommend","remember","launchTab","foldDock","quickTop","animationMode","slidePlayer","lyricsFirst","dockPlaylist","miniSwipe");
            for(Object t:music)new File(((Uri)field(t,"uri")).getPath()).delete();
        }
    }
    private void player211(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        SharedPreferences transport=getTargetContext().getSharedPreferences("transport",0);
        Map<String,?> saved=prefs.getAll(),before=transport.getAll();
        try{
            prefs.edit().putBoolean(PAUSE64,true).putBoolean("remember",true).putInt("animationMode",0)
                    .putInt("launchTab",0).putBoolean("recommend",false).remove("slidePlayer")
                    .putBoolean("detachPlayer",false).putBoolean("foldDock",false).putBoolean("bottomFrost",false).commit();
            String snapshot=new org.json.JSONObject().put("platform","NETEASE").put("song",71234567L)
                    .put("title","Morning Light").put("artist","Tobu / Itro").put("album","Sunburst")
                    .put("duration",120000).put("position",15000).toString();
            transport.edit().putString("online_resume",snapshot).commit();
            bindAndLaunch();await(()->currentId()!=0,"paused song ready");Thread.sleep(450);
            boolean tablet=(boolean)method(activity.getClass(),"tablet").invoke(activity);
            String prefix=tablet?"pad211":activity.getResources().getConfiguration().orientation==2?"land211":"port211";
            Method expand=method(activity.getClass(),"expand",boolean.class);
            android.view.ViewGroup details=(android.view.ViewGroup)field(activity,"details");
            android.view.View card=(android.view.View)field(activity,"playerContent");
            android.view.View bar=(android.view.View)field(activity,"bar");
            android.view.View thumb=(android.view.View)field(activity,"thumb"),cover=(android.view.View)field(activity,"cover");
            Map<String,int[]> coordinates=new HashMap<>();
            for(boolean open:new boolean[]{true,false}){
                ui(()->{expand.invoke(activity,open);
                    ((android.animation.ValueAnimator)field(activity,"playerMotion")).pause();return null;});
                Thread.sleep(200);
                for(float f:open?new float[]{.14f,.37f,.68f,.78f,.95f,1f}:new float[]{.90f,.78f,.68f,.37f}){
                    ui(()->{
                        method(activity.getClass(),"playerFrame",float.class,boolean.class).invoke(activity,f,false);
                        require(details.getTranslationY()==0 && details.getClipChildren() && (f>=.72f || card.getTranslationY()>0),
                                "safe viewport and moving inner content");
                        for(String key:new String[]{"transport","playerNext","playerPrevious","playerQueue"}){
                            android.view.View v=(android.view.View)field(activity,key);
                            int[] at=new int[2];v.getLocationInWindow(at);
                            if(!coordinates.containsKey(key))coordinates.put(key,at);
                            int[] anchor=coordinates.get(key);
                            require(v.getTranslationX()==0 && v.getTranslationY()==0 && v.getAlpha()==1
                                    && Math.abs(at[0]-anchor[0])<=1 && Math.abs(at[1]-anchor[1])<=1,
                                    "stationary "+key+" f="+f+" "+Arrays.toString(anchor)+" -> "+Arrays.toString(at));
                        }
                        require(thumb.getAlpha()==0 && cover.getAlpha()==0 && (boolean)field(activity,"flyingCover"),"single cover");
                        if(!tablet && f>.3f){
                            float y=(float)method(activity.getClass(),"flightTop",float.class).invoke(activity,f);
                            require(y>=bar.getHeight()+card.getTranslationY()+details.getTop()-2,"art clear of heading at "+f);
                        }
                        return null;
                    });
                    Thread.sleep(280);snapshot51(prefix+(open?"-in":"-out")+Math.round(f*100));
                }
                ui(()->{((android.animation.ValueAnimator)field(activity,"playerMotion")).end();return null;});
                if(open){
                    ui(()->{((android.view.View)field(activity,"sub")).performClick();return null;});
                    Thread.sleep(350);
                    android.app.Dialog sheet=(android.app.Dialog)field(activity,"sheet");
                    require(findText(sheet.getWindow().getDecorView(),"Tobu")!=null && findText(sheet.getWindow().getDecorView(),"Itro")!=null,"artist choices");
                    snapshot51(prefix+"-artists");
                    ui(()->{sheet.dismiss();((android.view.View)field(activity,"detailMenu")).performClick();return null;});
                    Thread.sleep(360);
                    android.app.Dialog menu=(android.app.Dialog)field(activity,"sheet");
                    require(findText(menu.getWindow().getDecorView(),"查看歌手")!=null && findText(menu.getWindow().getDecorView(),"查看专辑")!=null,"both credit actions");
                    snapshot51(prefix+"-menu");ui(()->{menu.dismiss();return null;});
                }
            }
            ui(()->{
                prefs.edit().putBoolean("slidePlayer",false).apply();
                expand.invoke(activity,true);
                method(activity.getClass(),"playerFrame",float.class,boolean.class).invoke(activity,.5f,false);
                require(card.getTranslationY()==0 && details.getAlpha()>0 && details.getAlpha()<1,"fade preserved");
                ((android.animation.ValueAnimator)field(activity,"playerMotion")).end();
                expand.invoke(activity,false);return null;
            });
            await(()->!(boolean)field(activity,"playerTransition"),"return settled");
            result.putInt("stationaryControls",coordinates.size());
            android.view.View settings=(android.view.View)field(activity,"settings");
            for(String[] pair:new String[][]{{"分离式UI","高斯模糊效果"},{"向下浏览时收起Dock栏","快捷回到顶部"}}){
                boolean surface=pair[0].equals("分离式UI");
                ui(()->{method(activity.getClass(),"drawerSettings",int.class).invoke(activity,surface?10:4);return null;});
                Thread.sleep(450);
                require((findText(settings,"界面")!=null)==surface && (findText(settings,"分离式UI")!=null)==surface
                        && (findText(settings,"高斯模糊效果")!=null)==surface,"surface section ownership");
                if(!surface && !prefix.equals("port211"))continue;
                android.view.View toggle=(android.view.View)findText(settings,pair[0]).getParent();
                android.view.View child=findText(settings,pair[1]);
                android.view.View block=(android.view.View)child.getParent().getParent().getParent();
                ui(()->toggle.performClick());
                StringBuilder report=new StringBuilder();
                try{
                    await(()->{
                        float f=(float)field(block,"progress");
                        if(report.length()<140)report.append(" ").append(f).append("/").append(block.getHeight());
                        return block.getHeight()>0 && f>0 && f<1f;
                    },"intermediate height "+pair[0]);
                }finally{result.putString("heights"+pair[0],report.toString());}
                ui(()->{
                    float f=(float)field(block,"progress");
                    toggle.performClick();
                    require(Math.abs((float)field(block,"progress")-f)<.01f,"no reversal jump");return null;
                });
                await(()->!child.isShown(),"closed after reversal");
                ui(()->toggle.performClick());
                await(()->child.isShown() && (boolean)field(block,"interactive"),"open and interactive");
                if(surface)snapshot51(prefix+"-interface");
                ui(()->{prefs.edit().putInt("animationMode",2).apply();toggle.performClick();
                    require(!child.isShown(),"motion disabled");prefs.edit().putInt("animationMode",0).apply();return null;});
            }
            result.putString("player211",prefix+" slide, fade, cover, credits, settings reversal and animation off");
        }finally{
            putBack(prefs,saved,PAUSE64,"remember","animationMode","launchTab","recommend","detachPlayer","foldDock","bottomFrost","slidePlayer");
            putBack(transport,before,"online_resume","position","mix_position");
        }
    }
    private void restoredCover72(Bundle result)throws Exception{
        SharedPreferences sound=getTargetContext().getSharedPreferences("sound",0);
        SharedPreferences transport=getTargetContext().getSharedPreferences("transport",0);
        Map<String,?> saved=sound.getAll(),old=transport.getAll();
        try{
            sound.edit().putBoolean(PAUSE64,true).putBoolean("remember",true).putInt("animationMode",0).commit();
            if(edge208)sound.edit().remove("bottomFrost").remove("bottomFrostAreas").remove("hideDockPort").remove("hideDockLand").putInt("frostAreas",511).putBoolean("fusion",true).putBoolean("search.NETEASE",true)
                    .putBoolean("quickTop",true).putBoolean("detachPlayer",true).putBoolean("surfaceGlass",true).putBoolean("foldDock",true).commit();
            if(searchDock72 || edge208)sound.edit().putInt("launchTab",0).putBoolean("recommend",false).commit();
            String snapshot=new org.json.JSONObject().put("platform","NETEASE").put("song",71234567L)
                    .put("title","QA restored music").put("duration",120000).put("position",15000).toString();
            transport.edit().putString("online_resume",snapshot).commit();
            bindAndLaunch();
            await(()->field(activity,"service")!=null && currentId()!=0,"rebound current track");
            if(edge208){edgeLayout208(result);return;}
            if(searchDock72){searchDockFrames72(result);return;}
            android.view.View art=(android.view.View)field(activity,"cover");
            boolean tablet=(Boolean)method(activity.getClass(),"tablet").invoke(activity);
            String layout=(tablet?"tablet":"phone")+(activity.getResources().getConfiguration().orientation==2?"-land":"-port");
            for(int i=0;i<2;i++){
                ui(()->{
                    Object t=method(service.getClass(),"current").invoke(service);
                    require(t!=null && (long)field(t,"cloudId")==71234567L && !(boolean)field(service,"wantsPlay")
                            && !(boolean)field(service,"playing"),"restored track never played");
                    method(activity.getClass(),"expand",boolean.class).invoke(activity,true);
                    require(art.getScaleX()==.85f && art.getScaleY()==.85f,"paused cover correct before first frame");
                    return null;
                });
                openCover64();
                require(ui(()->art.getScaleX()==.85f && art.getScaleY()==.85f),"still small after expansion");
                if(i==0)captureCover64(layout+"-restored72");
                ui(()->{method(activity.getClass(),"expand",boolean.class).invoke(activity,false);return null;});
                await(()->!(boolean)field(activity,"playerTransition"),"collapse settled");
            }
            result.putString("pausedFirstFrame",layout+" cold and reopen 85%");
        }finally{
            if(edge208)putBack(sound,saved,"bottomFrost","bottomFrostAreas","hideDockPort","hideDockLand","frostAreas","fusion","search.NETEASE","quickTop","detachPlayer","surfaceGlass","foldDock");
            putBack(sound,saved,PAUSE64,"remember","animationMode","launchTab","recommend");
            putBack(transport,old,"online_resume","position","mix_position");
        }
    }
    private void pausedCover64(Bundle result,boolean tablet)throws Exception{
        bindAndLaunch();
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        if(!tablet && activity.getResources().getConfiguration().orientation!=1)turn38(false);
        require((Boolean)ui(()->method(activity.getClass(),"tablet").invoke(activity))==tablet,
                "run requested cover probe on its phone/tablet viewport");
        Object prior=prefs.getAll().get(PAUSE64);
        Object animation=prefs.getAll().get("animationMode");
        Object fade=prefs.getAll().get("playbackFade");
        prefs.edit().remove(PAUSE64).putInt("animationMode",0).putBoolean("playbackFade",false).commit();
        long id=8_649_640_001L;
        Object track=fixture(loader.loadClass(context.getPackageName()+".Track"),id,"QA Cover scale 64",120000);
        Method toggle=method(service.getClass(),"toggle");
        Method userPause=method(service.getClass(),"userPause");
        Method resume=method(service.getClass(),"resume");
        try{
            ui(()->{
                put(field(service,"tracks"),id,track);
                method(service.getClass(),"play",List.class,long.class).invoke(service,Collections.singletonList(id),id);
                return null;
            });
            await(()->currentId()==id&&(Boolean)field(service,"playing"),"real synthetic local WAV playing");
            openCover64();
            final android.view.View art=(android.view.View)field(activity,"cover");
            final int baseline=ui(()->oldCoverSide64(art));
            final int previous=tablet?baseline:Math.round(.8f*baseline);
            final int expected=tablet?previous:Math.round(previous*1.10f);
            final String prefix=tablet?(activity.getResources().getConfiguration().orientation==2?"tablet-land":"tablet-port"):"phone-port";
            await(()->art.getWidth()==expected&&art.getHeight()==expected,"square dimension "+expected+" from "+baseline);
            int[][] controls=ui(()->coverControls64());
            float[] center=ui(()->coverCenter64(art));
            require(!prefs.contains(PAUSE64)&&art.getScaleX()==1f,"default is off and cover unscaled");
            ui(()->{toggle.invoke(service);return null;});
            await(()->!(Boolean)field(service,"playing") && (Boolean)method(service.getClass(),"pausedForCover").invoke(service),"default-off explicit pause");
            require(ui(()->art.getScaleX()==1f),"default-off pause keeps normal cover scale");
            captureCover64(prefix+"-normal71");

            ui(()->{
                method(activity.getClass(),"expand",boolean.class).invoke(activity,false);return null;
            });
            await(()->!(Boolean)field(activity,"playerTransition"),"returned to library before opening settings");
            // Use the real setting row rather than writing the preference directly.
            ui(()->{method(activity.getClass(),"drawerSettings",int.class).invoke(activity,4);return null;});
            final android.view.View settings=(android.view.View)field(activity,"settings");
            await(()->settings.isShown()&&named(settings,PAUSE_LABEL64)!=null,"appearance settings exposes pause-cover switch");
            ui(()->{clickNamed(settings,PAUSE_LABEL64);return null;});
            require(prefs.getBoolean(PAUSE64,false),"switch stores the preference");
            ui(()->{method(activity.getClass(),"closeSettings").invoke(activity);return null;});
            openCover64();
            float paused=.85f;
            await(()->Math.abs(art.getScaleX()-paused)<.001f&&Math.abs(art.getScaleY()-paused)<.001f,
                    "explicit pause gets selected cover scale after opening player");
            {
                captureCover64(prefix+"-paused71");
                float[] pausedCenter=ui(()->coverCenter64(art));
                require(Math.abs(pausedCenter[0]-center[0])<=1&&Math.abs(pausedCenter[1]-center[1])<=1,"scaled cover has same center");
                require(Arrays.deepEquals(controls,ui(()->coverControls64())),"title/transport/timeline bounds unaltered");
                require(art.getWidth()==expected&&art.getHeight()==expected,"shrink does not re-layout cover");
            }
            ui(()->{toggle.invoke(service);return null;});
            await(()->(Boolean)field(service,"playing")&&art.getScaleX()==1f&&art.getScaleY()==1f,"resume settles at full scale");
            if(!tablet){
                ui(()->{
                    require((Boolean)method(activity.getClass(),"motion").invoke(activity),"animations enabled for reverse test");
                    toggle.invoke(service);
                    return null;
                });
                await(()->art.getScaleX()<.995f&&art.getScaleX()>.855f,"pause has an intermediate visible scale");
                ui(()->{
                    float at=art.getScaleX();
                    toggle.invoke(service);
                    require(Math.abs(art.getScaleX()-at)<.005f,"mid-flight resume does not snap");
                    return null;
                });
                await(()->art.getScaleX()==1f&&(Boolean)field(service,"playing"),"mid-flight resume returns to 100 percent");
                ui(()->{
                    method(service.getClass(),"pause",boolean.class).invoke(service,true);
                    require(!(Boolean)method(service.getClass(),"pausedForCover").invoke(service)&&art.getScaleX()==1f,"transient focus pause does not shrink");
                    resume.invoke(service);
                    return null;
                });
                await(()->(Boolean)field(service,"playing"),"focus gain resumes fixture");
                ui(()->{
                    setField(service,"buffering",true);
                    userPause.invoke(service);
                    require(!(Boolean)method(service.getClass(),"pausedForCover").invoke(service)&&art.getScaleX()==1f,"explicit stop of buffering does not shrink");
                    setField(service,"buffering",false);
                    resume.invoke(service);
                    return null;
                });
                await(()->(Boolean)field(service,"playing"),"buffering fixture resumes");
                prefs.edit().putInt("animationMode",2).commit();
                ui(()->{
                    userPause.invoke(service);
                    require(art.getScaleX()==.85f&&art.getScaleY()==.85f,"off/reduced motion shrinks synchronously");
                    resume.invoke(service);
                    require(art.getScaleX()==1f&&art.getScaleY()==1f,"off/reduced motion resumes synchronously");
                    return null;
                });
                await(()->(Boolean)field(service,"playing"),"reduced motion resume plays");
                turn38(true);
                openCover64();
                final android.view.View landscape=(android.view.View)field(activity,"cover");
                int wideSide=ui(()->oldCoverSide64(landscape));
                require(wideSide>0&&landscape.getWidth()==wideSide&&landscape.getHeight()==wideSide,"landscape keeps old square dimension");
                Thread.sleep(650);
                captureCover64("phone-land-normal71");
                ui(()->{userPause.invoke(service);return null;});
                require(ui(()->landscape.getScaleX()==.85f&&landscape.getScaleY()==.85f),"phone landscape shrinks on pause");
                result.putInt("landscapePausedSidePx",Math.round(wideSide*.85f));
                captureCover64("phone-land-paused71");
                result.putInt("landscapeUnchangedSidePx",wideSide);
                // Finish rotation before the following cold-start preference probe.
                turn38(false);
                waitForIdleSync();
                result.putBoolean("centerControlsFocusBufferingReducedMotion",true);
            }else{
                ui(()->{userPause.invoke(service);return null;});
                await(()->art.getScaleX()==.85f&&art.getScaleY()==.85f,"pause while expanded on tablet");
                await(()->{
                    android.graphics.RectF shadow=(android.graphics.RectF)field(art.getParent(),"bounds");
                    int pad=(int)method(activity.getClass(),"dp",int.class).invoke(activity,30);
                    return Math.abs(shadow.width()-(expected+2*pad)*paused)<1 &&
                            Math.abs(shadow.centerX()-art.getLeft()-expected/2f)<1;
                },"tablet shadow follows paused artwork");
                ui(()->{resume.invoke(service);return null;});
                await(()->art.getScaleX()==1f&&(Boolean)field(service,"playing"),"tablet resume");
                result.putBoolean("tabletShadowAndTransport",true);
            }
            result.putString("layout71",prefix);
            result.putInt("oldSquareSidePx",previous);
            result.putInt("pausedSidePx",Math.round(expected*paused));
            result.putInt("currentNormalSidePx",expected);
            result.putFloat("pausedScale",paused);
            result.putBoolean("storedSwitch",prefs.getBoolean(PAUSE64,false));
        }finally{
            // Main phone phase leaves the user's isolated QA switch on for a fresh-process read.
            SharedPreferences.Editor e=prefs.edit();
            if(animation instanceof Integer)e.putInt("animationMode",(Integer)animation);else e.remove("animationMode");
            if(fade instanceof Boolean)e.putBoolean("playbackFade",(Boolean)fade);else e.remove("playbackFade");
            if(tablet){if(prior instanceof Boolean)e.putBoolean(PAUSE64,(Boolean)prior);else e.remove(PAUSE64);}
            e.commit();
            ui(()->{method(service.getClass(),"stopPlayback").invoke(service);return null;});
        }
    }
    private void pausedCoverRestart64(Bundle result)throws Exception{
        bindAndLaunch();
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        require(prefs.getBoolean(PAUSE64,false),"pause-cover option persisted across process restart");
        ui(()->{method(activity.getClass(),"drawerSettings",int.class).invoke(activity,4);return null;});
        android.view.View settings=(android.view.View)field(activity,"settings");
        await(()->settings.isShown()&&named(settings,PAUSE_LABEL64)!=null,"persisted option present");
        ui(()->{clickNamed(settings,PAUSE_LABEL64);return null;});
        require(!prefs.getBoolean(PAUSE64,true),"settings row reopened checked and toggled off");
        prefs.edit().remove(PAUSE64).commit();
        result.putBoolean("restoredCheckedThenResetFixtureToDefault",true);
    }
    private void openCover64()throws Exception{
        ui(()->{
            if(!(Boolean)field(activity,"expanded"))method(activity.getClass(),"expand",boolean.class).invoke(activity,true);
            return null;
        });
        await(()->(Boolean)field(activity,"expanded")&&!(Boolean)field(activity,"playerTransition")
                &&((android.view.View)field(activity,"cover")).isShown()&&((android.view.View)field(activity,"cover")).getWidth()>0,
                "expanded player settled");
    }
    private int oldCoverSide64(android.view.View art)throws Exception{
        android.view.View stage=(android.view.View)art.getParent();
        boolean land=activity.getResources().getConfiguration().orientation==2;
        boolean tablet=(Boolean)method(activity.getClass(),"tablet").invoke(activity);
        Method dp=method(activity.getClass(),"dp",int.class);
        if(tablet&&land)return (Integer)method(activity.getClass(),"tabletArtSize",int.class,int.class)
                .invoke(activity,stage.getWidth(),stage.getHeight());
        int oldSide=Math.min(stage.getWidth()-(Integer)dp.invoke(activity,land?28:58),
                stage.getHeight()-(Integer)dp.invoke(activity,26));
        return tablet?Math.min(oldSide,Math.min((Integer)dp.invoke(activity,476),Math.round(stage.getWidth()*.52f))):oldSide;
    }
    private float[] coverCenter64(android.view.View art){
        int[] location=new int[2];art.getLocationInWindow(location);
        return new float[]{location[0]+art.getWidth()*art.getScaleX()/2,location[1]+art.getHeight()*art.getScaleY()/2};
    }
    private int[][] coverControls64()throws Exception{
        String[] names={"bar","controls","seek","transport"};
        int[][] bounds=new int[names.length][4];
        for(int i=0;i<names.length;i++){
            android.view.View v=(android.view.View)field(activity,names[i]);
            int[] xy=new int[2];v.getLocationInWindow(xy);
            bounds[i]=new int[]{xy[0],xy[1],v.getWidth(),v.getHeight()};
        }
        return bounds;
    }
    private void captureCover64(String name)throws Exception{
        Thread.sleep(150);
        android.graphics.Bitmap picture=getUiAutomation().takeScreenshot();
        require(picture!=null,"cover acceptance screenshot");
        try(OutputStream out=new FileOutputStream(new File(context.getExternalFilesDir("accept64"),name+".png"))){
            require(picture.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out),"cover screenshot saved");
        }finally{picture.recycle();}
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
    @SuppressWarnings("unchecked")
    private void tabletProfile65(Bundle result)throws Exception{
        bindAndLaunch();
        if(activity.getResources().getConfiguration().orientation!=2)turn38(true);
        require((Boolean)ui(()->method(activity.getClass(),"twinPane").invoke(activity)),"tablet split profile route");
        SharedPreferences prefs=context.getSharedPreferences("sound",0);
        Map<String,?> prior=prefs.getAll();
        String key="kugou.web.name",avatarKey="kugou.web.avatar";
        require(!prefs.contains(key),"synthetic profile test requires an unsigned test device");
        prefs.edit().putInt("animationMode",0).commit();
        Object panel=field(activity,"platforms");
        Object selected=field(panel,"selected");
        Object page=field(activity,"discover");
        android.view.View card=(android.view.View)field(page,"profileHeader");
        android.view.View inspector=(android.view.View)field(page,"inspector");
        android.view.View rail=(android.view.View)field(activity,"tabletNav");
        android.widget.ImageView avatar=(android.widget.ImageView)field(card,"avatar");
        Method open=method(activity.getClass(),"openProfile");
        Method callback=method(activity.getClass(),"onActivityResult",int.class,int.class,Intent.class);
        Field fieldId=loader.loadClass(context.getPackageName()+".KugouWeb").getDeclaredField("REQUEST");
        fieldId.setAccessible(true);
        int request=fieldId.getInt(null);
        final String cached="https://fixture.invalid/profile65.png";
        android.graphics.Bitmap picture=android.graphics.Bitmap.createBitmap(64,64,android.graphics.Bitmap.Config.ARGB_8888);
        picture.eraseColor(0xff4f2ac5);
        try{
            int[] fixed=new int[2];
            CountDownLatch painted=new CountDownLatch(1);
            float[] entranceFrame=new float[2];
            android.view.ViewTreeObserver.OnPreDrawListener frame=new android.view.ViewTreeObserver.OnPreDrawListener(){
                public boolean onPreDraw(){
                    if(card.isShown() && card.getWidth()>0 && card.getTranslationX()>0 && card.getAlpha()<.99f){
                        android.view.ViewTreeObserver observer=card.getViewTreeObserver();
                        entranceFrame[0]=card.getTranslationX();
                        entranceFrame[1]=card.getAlpha();
                        observer.removeOnPreDrawListener(this);
                        observer.registerFrameCommitCallback(painted::countDown);
                    }
                    return true;
                }
            };
            ui(()->{
                callback.invoke(activity,request,android.app.Activity.RESULT_OK,
                        new Intent().putExtra("name","QA Tablet Profile 65").putExtra("avatar",""));
                rail.getLocationOnScreen(fixed);
                card.getViewTreeObserver().addOnPreDrawListener(frame);
                open.invoke(activity);
                require(card.getTranslationX()>0&&card.getAlpha()<.8f&&card.getScaleX()==1f&&card.getScaleY()==1f,
                        "complete rectangular card enters from right and fades without scaling");
                require(inspector.getTranslationX()==0&&inspector.getAlpha()==1f&&rail.getTranslationX()==0,
                        "fixed inspector and rail are not animated");
                require(card.getBackground()!=null&&named(card,"QA Tablet Profile 65")!=null,"whole native populated profile card");
                return null;
            });
            boolean frameCommitted=painted.await(3500,TimeUnit.MILLISECONDS);
            if(!frameCommitted)ui(()->{card.getViewTreeObserver().removeOnPreDrawListener(frame);return null;});
            result.putString("tabletCardGPUFrameMotion",Arrays.toString(entranceFrame)+" committed="+frameCommitted);
            android.graphics.Bitmap entering=getUiAutomation().takeScreenshot();
            if(entering!=null){BitmapSave(entering,entering.getWidth(),entering.getHeight(),"tablet-profile65-enter");entering.recycle();}
            await(()->card.isShown()&&card.getAlpha()==1f&&card.getTranslationX()==0,"card settles at native position");
            ui(()->{
                int[] now=new int[2];rail.getLocationOnScreen(now);
                require(Arrays.equals(fixed,now)&&rail.getAlpha()==1f,"stationary rail bounds");
                ((android.util.LruCache<String,android.graphics.Bitmap>)field(page,"cache")).put("256:"+cached,picture);
                prefs.edit().putString(avatarKey,cached).apply();
                method(page.getClass(),"loadProfile",boolean.class).invoke(page,false);
                require(card.getAlpha()==1f&&card.getTranslationX()==0,"late cached avatar never replays card entry");
                require(avatar.getDrawable() instanceof android.graphics.drawable.BitmapDrawable&&
                        ((android.graphics.drawable.BitmapDrawable)avatar.getDrawable()).getBitmap()==picture,"late avatar applied by production binding");
                return null;
            });
            android.graphics.Bitmap settled=getUiAutomation().takeScreenshot();
            if(settled!=null){BitmapSave(settled,settled.getWidth(),settled.getHeight(),"tablet-profile65-settled");settled.recycle();}
            ui(()->{
                method(page.getClass(),"beginSearch").invoke(page);
                return null;
            });
            await(()->(Boolean)method(field(activity,"finder").getClass(),"open").invoke(field(activity,"finder")),"search over native profile");
            ui(()->{activity.onBackPressed();return null;});
            await(()->!(Boolean)method(field(activity,"finder").getClass(),"open").invoke(field(activity,"finder"))&&
                    card.isShown()&&card.getAlpha()==1f&&card.getTranslationX()==0,"closing search does not replay visible card");
            ui(()->{activity.onBackPressed();return null;});
            await(()->!card.isShown()&&card.getTranslationX()==0&&card.getAlpha()==1f,"profile closes with no stale transform");
            for(int mode:new int[]{1,2}){
                prefs.edit().putInt("animationMode",mode).commit();
                ui(()->{
                    open.invoke(activity);
                    require(card.getTranslationX()==0&&card.getScaleX()==1f&&(mode==2?card.getAlpha()==1f:card.getAlpha()<1f),
                            "reduced motion only fades; disabled motion is immediate");
                    activity.onBackPressed();
                    return null;
                });
                await(()->!card.isShown()&&card.getAlpha()==1f,"leaving fast resets card for next entry");
            }
            result.putBoolean("tabletCardSlideFadeNoScaleLateAvatarRailSearchAndReducedMotion",true);
        }finally{
            ui(()->{
                callback.invoke(activity,request,android.app.Activity.RESULT_OK,new Intent().putExtra("logout",true));
                method(panel.getClass(),"select",selected.getClass()).invoke(panel,selected);
                return null;
            });
            putBack(prefs,prior,"animationMode",key,avatarKey);
        }
    }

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
        List<?> candidates=(List<?>)songs.invoke(null,platform.getEnumConstants()[0],0,0L,"");
        int q=(Integer)method(quality,"target",Context.class,tc).invoke(null,context,candidates.get(0));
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
            Class<?> item=loader.loadClass(pkg+".CatalogItem");
            Constructor<?> makeItem=item.getDeclaredConstructor(int.class,long.class,String.class,String.class,String.class,String.class);
            Constructor<?> makeTrack=track.getDeclaredConstructor(long.class,String.class,String.class,String.class,long.class,String.class);
            makeItem.setAccessible(true);makeTrack.setAccessible(true);
            Object missing=makeItem.newInstance(2,331L,"","Album","","Artist");
            Object song=makeTrack.newInstance(332L,"First","Artist","Album",180000L,b);
            boolean oldDetail=settings.getBoolean("detailBackground",true),hadDetail=settings.contains("detailBackground");
            try{
                ui(()->{
                    settings.edit().putBoolean("detailBackground",true).apply();
                    open.invoke(activity,empty);
                    setField(catalog,"detail",missing);
                    setField(catalog,"detailArtwork","");
                    method(catalog.getClass(),"displayResults",List.class,int.class,boolean.class)
                            .invoke(catalog,Collections.singletonList(song),0,false);
                    return null;
                });
                await(()->(float)field(bg,"amount")==1,"album fallback visible");
                ui(()->{
                    require(b.equals(field(catalog,"detailArtwork")),"album fallback comes from first track");
                    require(((android.graphics.Bitmap)field(bg,"cover")).getPixel(96,54)==0xff0000ff,"first track color");
                    result.putBoolean("albumFallback",true);return null;
                });
            }finally{
                if(hadDetail)settings.edit().putBoolean("detailBackground",oldDetail).commit();
                else settings.edit().remove("detailBackground").commit();
            }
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
            android.util.LruCache<Object,android.graphics.Bitmap> local=(android.util.LruCache<Object,android.graphics.Bitmap>)field(field(activity,"songCovers"),"thumbnails");
            Object discover=field(activity,"discover");
            android.util.LruCache<String,android.graphics.Bitmap> online=(android.util.LruCache<String,android.graphics.Bitmap>)field(discover,"cache");
            android.graphics.Bitmap sample=android.graphics.Bitmap.createBitmap(48,48,android.graphics.Bitmap.Config.ARGB_8888);
            Object seed=-919L;
            Class<?> coverKey=null;
            try{coverKey=loader.loadClass(this.context.getPackageName()+".SongCovers$CoverKey");}
            catch(ClassNotFoundException olderPreview){}
            if(coverKey!=null){
                Class<?> track=this.loader.loadClass(this.context.getPackageName()+".Track");
                Class<?> download=this.loader.loadClass(this.context.getPackageName()+".DownloadLedger$Entry");
                Constructor<?> key=coverKey.getDeclaredConstructor(track,track,download);key.setAccessible(true);
                Object t=fixture(track,-919L,"local cover cache fixture",1000);
                seed=key.newInstance(t,t,null);
                new File(((Uri)field(t,"uri")).getPath()).delete();
            }
            local.put(seed,sample);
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
    @SuppressWarnings("unchecked")
    private void profileCorner67(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        SharedPreferences vault=getTargetContext().getSharedPreferences("music_sessions",0);
        Map<String,?> prior=prefs.getAll();
        require(!vault.contains("NETEASE"),"profile corner fixture requires a signed-out isolated test device");
        prefs.edit().putInt("launchTab",0).putInt("animationMode",0).putInt("frostAreas",511)
                .putBoolean("flowingHeader",false).putBoolean("recommend",false).commit();
        try{
            bindAndLaunch();
            if(activity.getResources().getConfiguration().orientation!=1)turn38(false);
            final Object catalog=field(activity,"discover"),panel=field(activity,"platforms");
            final Object original=field(panel,"selected");
            final Object net=Arrays.stream(original.getClass().getEnumConstants()).filter(x->"NETEASE".equals(x.toString())).findFirst().get();
            final android.widget.ListView list=(android.widget.ListView)field(catalog,"list");
            final android.view.View bar=(android.view.View)field(catalog,"header");
            final Method frost=method(bar.getClass(),"setFrosted",boolean.class);
            final android.view.View[] groups=(android.view.View[])field(catalog,"groups");
            final Class<?> item=loader.loadClass(context.getPackageName()+".CatalogItem");
            final Constructor<?> create=item.getDeclaredConstructor(int.class,long.class,String.class,String.class,String.class,String.class);
            create.setAccessible(true);
            final String url="https://fixture.invalid/profile-corner67.png";
            final android.graphics.Bitmap cover=android.graphics.Bitmap.createBitmap(128,128,android.graphics.Bitmap.Config.ARGB_8888);
            final android.graphics.Canvas art=new android.graphics.Canvas(cover);
            final android.graphics.Paint brush=new android.graphics.Paint(3);
            cover.eraseColor(0xff5a14cf);
            brush.setColor(0xffff857a);art.drawRect(23,0,47,128,brush);
            brush.setColor(0xff8024ef);art.drawRect(68,0,91,128,brush);
            final android.util.LruCache<String,android.graphics.Bitmap> cache=(android.util.LruCache<String,android.graphics.Bitmap>)field(catalog,"cache");
            final List<Object> rows=new ArrayList<>();
            rows.add(create.newInstance(1,670001L,"","QA own playlist",url,"\u81ea\u5efa\u6b4c\u5355 \u00b7 4\u9996"));
            for(int k=0;k<24;k++){
                Object row=create.newInstance(1,670002L+k,"",String.format(Locale.ROOT,"QA collection %02d",k),url,
                        "\u6536\u85cf\u6b4c\u5355 \u00b7 "+(18+k)+"\u9996");
                setField(row,"subscribed",true);
                rows.add(row);
            }
            // Marker only to enable the native entry gate. No session material
            // or provider response: renderer uses the production warm profile cache.
            require(vault.edit().putString("NETEASE","qa-no-valid-session").commit(),"isolated profile gate");
            try{
                ui(()->{
                    setField(panel,"selected",net);
                    setField(catalog,"accountLoaded",net); // Never start account profile lookup.
                    cache.put("256:"+url,cover);
                    setField(catalog,"profileLists",new ArrayList<>(rows.subList(0,2)));
                    setField(catalog,"profileAt",SystemClock.elapsedRealtime());
                    method(activity.getClass(),"openProfile").invoke(activity);
                    method(catalog.getClass(),"bindProfile",String.class,String.class,String.class,boolean.class)
                            .invoke(catalog,"QA NetEase 67","Non-network profile fixture","",false);
                    require(groups[1].performClick(),"tap actual Favorites category");
                    return null;
                });
                await(()->groups[1].isSelected()&&list.isShown()&&list.getCount()==2&&list.getChildCount()==2,"short native profile Favorites list");
                final long code=getTargetContext().getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode();
                Thread.sleep(425);
                final int[] shortBox=ui(()->profileRect67(list));
                require(!ui(()->list.canScrollVertically(1)),"one-row native list fits at this portrait size");
                int[] shortParts=ui(()->profileRowParts67(list.getChildAt(1)));
                profileReverse67(shortBox);
                Thread.sleep(350);
                require(Arrays.equals(shortParts,ui(()->profileRowParts67(list.getChildAt(1)))),"no stale offset for short result after lift");
                profileShot67("profile67-"+code+"-short-settled");
                ui(()->{
                    setField(catalog,"profileLists",rows);
                    setField(catalog,"profileAt",SystemClock.elapsedRealtime());
                    require(groups[0].performClick()&&groups[1].performClick(),"real category rebind on cached longer response");
                    list.setSelection(list.getCount()-1);
                    return null;
                });
                await(()->list.getCount()==25&&list.getLastVisiblePosition()==24&&!list.canScrollVertically(1),"actual long list reaches native end");
                final int firstAtEnd=ui(list::getFirstVisiblePosition);
                int[] box=ui(()->profileRect67(list));
                profileReverse67(box);
                Thread.sleep(350);
                final int combined=ui(list::getFirstVisiblePosition);
                require(combined>=0&&combined<=firstAtEnd,"combined reverse/lift remains in a legal native position");
                if(combined==firstAtEnd){
                    // Some phone EdgeEffects consume the reversal while unwinding
                    // the Android 12+ stretch. Keep that full gesture as evidence,
                    // let the stretch settle, then do an independent native drag.
                    Thread.sleep(500);
                    profileDown67(box,Math.round(box[3]*.35f));
                    Thread.sleep(360);
                }
                int reversed=ui(list::getFirstVisiblePosition);
                require(reversed<firstAtEnd,"native reverse moves toward earlier results: "+firstAtEnd+" to "+reversed);
                profileShot67("profile67-"+code+"-reverse-settled");

                // Register an exact real text/heart/cover row across the old
                // boundary after the gesture. Both frames use the same row.
                float d=activity.getResources().getDisplayMetrics().density;
                int offset=Math.round(43*d);
                ui(()->{list.setSelectionFromTop(7,-offset);frost.invoke(bar,true);return null;});
                await(()->list.getFirstVisiblePosition()==7&&list.getChildAt(0)!=null&&list.getChildAt(0).getTop()<0,
                        "native CatalogItem row straddles old profile toolbar");
                final int[] parts=ui(()->profileRowParts67(list.getChildAt(0)));
                final int[] bounds=ui(()->profileRect67(bar));
                final int seam=bounds[1]+bounds[3];
                require(seam==box[1],"original profile toolbar joins native ListView");
                require(parts[1]<seam&&parts[1]+parts[3]>seam&&parts[9]<seam&&parts[9]+parts[11]>seam,
                        "native artwork and subtitle both cross the boundary: "+Arrays.toString(parts));
                Thread.sleep(220);
                android.graphics.Bitmap on=getUiAutomation().takeScreenshot();
                try{
                    require(on!=null,"hardware crossing screenshot");
                    BitmapSave(on,on.getWidth(),on.getHeight(),"profile67-"+code+"-cross-on");
                    ui(()->{frost.invoke(bar,false);return null;});
                    Thread.sleep(220);
                    require(Arrays.equals(parts,ui(()->profileRowParts67(list.getChildAt(0)))),"exact pose after toggling renderer");
                    android.graphics.Bitmap off=getUiAutomation().takeScreenshot();
                    try{
                        require(off!=null,"hardware clear screenshot");
                        BitmapSave(off,off.getWidth(),off.getHeight(),"profile67-"+code+"-cross-off");
                        int[] laneDiff=new int[6];
                        for(int i=0;i<3;i++){
                            int p=4*i;
                            for(int y=Math.max(bounds[1],seam-26);y<seam+8;y++)
                                for(int x=parts[p];x<parts[p]+parts[p+2];x++){
                                    int a=on.getPixel(x,y),b=off.getPixel(x,y);
                                    int delta=Math.abs((a&255)-(b&255))+Math.abs((a>>8&255)-(b>>8&255))+Math.abs((a>>16&255)-(b>>16&255));
                                    if(delta>10)laneDiff[i*2+(y<seam?0:1)]++;
                                }
                        }
                        result.putString("scrollEndAndReverse",firstAtEnd+"->"+combined+"->"+reversed);
                        result.putString("profileOldSeamCoverHeartSubtitle",seam+" "+Arrays.toString(laneDiff));
                        result.putString("profileNativeCoverHeartSubtitleRects",Arrays.toString(parts));
                        require(laneDiff[0]+laneDiff[2]+laneDiff[4]>0,"GPU draws into the original blurred header");
                        require(laneDiff[1]==0&&laneDiff[3]==0&&laneDiff[5]==0,"blur must not paint into the visible native row below old toolbar");
                    }finally{if(off!=null)off.recycle();}
                }finally{if(on!=null)on.recycle();}

                final List<Object> coldRows=new ArrayList<>();
                coldRows.add(create.newInstance(1,671001L,"","QA cold own playlist",url,"QA"));
                for(int k=0;k<24;k++){
                    Object row=create.newInstance(1,671002L+k,"","QA cold "+k,url,
                            "\u6536\u85cf\u6b4c\u5355 \u00b7 "+(78+k)+"\u9996");
                    setField(row,"subscribed",true);coldRows.add(row);
                }
                ui(()->{
                    frost.invoke(bar,true);
                    setField(catalog,"profileLists",coldRows);
                    setField(catalog,"profileAt",SystemClock.elapsedRealtime());
                    groups[0].performClick();groups[1].performClick();
                    list.setSelectionFromTop(7,-1);
                    return null;
                });
                profileColdReverse67(list,bar,code,box,coldRows,result);
            }finally{
                ui(()->{
                    if((Boolean)method(catalog.getClass(),"atProfile").invoke(catalog))activity.onBackPressed();
                    setField(panel,"selected",original);setField(catalog,"profileLists",null);
                    setField(catalog,"accountLoaded",null);cache.remove("256:"+url);
                    method(activity.getClass(),"refreshFrostedHeaders").invoke(activity);
                    return null;
                });
                vault.edit().remove("NETEASE").commit();
            }
        }finally{putBack(prefs,prior,"launchTab","animationMode","frostAreas","flowingHeader","recommend");}
    }
    private void profileColdReverse67(android.widget.ListView list,android.view.View bar,long code,int[] box,
                                      List<Object> rows,Bundle result)throws Exception{
        final int next=7, prior=next-1;
        final Object expected=rows.get(prior);
        final int delta=Math.round(56*list.getResources().getDisplayMetrics().density);
        ui(()->{list.setSelectionFromTop(next,-1);return null;});
        await(()->list.getFirstVisiblePosition()==next&&list.getChildAt(0)!=null&&list.getChildAt(0).getTop()==-1,
                "cold native ResultRow anchor near top toolbar");
        if(code>=20767)await(()->profilePreviewEntry67(bar,"previews",prior,expected)!=null,"true cold detached profile predecessor exists");
        final Object preview=ui(()->{
            require(list.getFirstVisiblePosition()==next&&list.getChildAt(0).getTag()==rows.get(next),
                    "recorded row immediately precedes the mounted row");
            require(profilePreviewEntry67(bar,"recent",prior,expected)==null,"predecessor has never mounted after dataset replaced");
            return profilePreviewEntry67(bar,"previews",prior,expected);
        });
        if(code<20767)require(preview==null,".66 baseline has no cold ResultRow backdrop");
        // UI layout can complete before the last dataset's GPU frame retires.
        // Keep the same cold pose while the compositor catches up.
        waitForIdleSync();
        Thread.sleep(170);
        ui(()->{
            require(list.getFirstVisiblePosition()==next&&list.getChildAt(0).getTag()==rows.get(next)
                    &&profilePreviewEntry67(bar,"recent",prior,expected)==null,"same unattached row at hardware capture");
            return null;
        });
        profileShot67("profile67-"+code+"-cold-before-attachment");
        profileDown67(box,delta);
        await(()->list.getFirstVisiblePosition()==prior&&list.getChildAt(0)!=null&&list.getChildAt(0).getTag()==expected,
                "real downward gesture attaches that exact cold predecessor");
        profileShot67("profile67-"+code+"-cold-native-attached");
        if(preview==null){
            result.putString("profile67ColdPreview","baseline absent before actual attachment");
            return;
        }
        final android.graphics.Picture picture=(android.graphics.Picture)field(preview,"picture");
        final int width=(Integer)field(preview,"width"),height=(Integer)field(preview,"height");
        final android.graphics.Bitmap recorded=android.graphics.Bitmap.createBitmap(width,height,android.graphics.Bitmap.Config.ARGB_8888);
        final android.graphics.Bitmap live=android.graphics.Bitmap.createBitmap(width,height,android.graphics.Bitmap.Config.ARGB_8888);
        try{
            new android.graphics.Canvas(recorded).drawPicture(picture);
            final int[] parts=ui(()->{
                android.view.View row=list.getChildAt(0);
                int[] rowBox=profileRect67(row), childBoxes=profileRowParts67(row);
                row.draw(new android.graphics.Canvas(live));
                for(int i=0;i<12;i+=4){childBoxes[i]-=rowBox[0];childBoxes[i+1]-=rowBox[1];}
                return childBoxes;
            });
            BitmapSave(recorded,width,height,"profile67-"+code+"-cold-preview-picture");
            BitmapSave(live,width,height,"profile67-"+code+"-cold-native-picture");
            int[] seen=new int[3],matches=new int[3],previewPixels=new int[3],overlap=new int[3];
            for(int i=0;i<3;i++){
                int x0=parts[i*4],y0=parts[i*4+1],w=parts[i*4+2],h=parts[i*4+3];
                for(int j=Math.max(0,y0);j<Math.min(height,y0+h);j++)
                    for(int k=Math.max(0,x0);k<Math.min(width,x0+w);k++){
                        int a=live.getPixel(k,j),b=recorded.getPixel(k,j);
                        if((b>>>24)>=155)previewPixels[i]++;
                        if((a>>>24)<155)continue;
                        if((b>>>24)>=155)overlap[i]++;
                        seen[i]++;
                        int difference=Math.abs((a&255)-(b&255))+Math.abs((a>>8&255)-(b>>8&255))
                                +Math.abs((a>>16&255)-(b>>16&255))+Math.abs((a>>>24)-(b>>>24));
                        if(difference<=48)matches[i]++;
                    }
            }
            result.putString("profile67ColdPreview","cover/heart/subtitle "+Arrays.toString(matches)+"/"+Arrays.toString(seen));
            result.putString("profile67ColdPreviewOccupancy",Arrays.toString(previewPixels)+"/"+Arrays.toString(overlap));
            result.putString("profile67ColdLocalRegions",Arrays.toString(parts));
            for(int i=0;i<3;i++)
                require(seen[i]>4&&matches[i]*100>=seen[i]*75,"cold predecessor preview matches genuine native "+i+": "+matches[i]+"/"+seen[i]);
        }finally{recorded.recycle();live.recycle();}
    }
    private Object profilePreviewEntry67(android.view.View bar,String name,int position,Object identity)throws Exception{
        for(Object record:(Collection<?>)field(bar,name))
            if((Integer)field(record,"position")==position&&field(record,"key")==identity&&field(record,"picture")!=null)
                return record;
        return null;
    }

    private int[] profileRect67(android.view.View view){
        int[] screen=new int[2];view.getLocationOnScreen(screen);
        return new int[]{screen[0],screen[1],view.getWidth(),view.getHeight()};
    }
    private int[] profileRowParts67(android.view.View row)throws Exception{
        require(row.getClass().getSimpleName().equals("ResultRow"),"native profile result view");
        android.widget.ImageView art=(android.widget.ImageView)field(row,"art");
        android.widget.TextView subtitle=(android.widget.TextView)field(row,"info");
        android.view.View heart=(android.view.View)field(row,"pin");
        require(art.getClipToOutline()&&art.getDrawable() instanceof android.graphics.drawable.BitmapDrawable&&heart.isShown()&&
                subtitle.getText().toString().contains("\u6536\u85cf\u6b4c\u5355"),"rounded cover, Favorites subtitle and trailing heart in same real row");
        int[] rects=new int[12];
        System.arraycopy(profileRect67(art),0,rects,0,4);
        System.arraycopy(profileRect67(heart),0,rects,4,4);
        System.arraycopy(profileRect67(subtitle),0,rects,8,4);
        return rects;
    }
    private void profileReverse67(int[] bounds)throws Exception{
        float x=bounds[0]+bounds[2]*.72f, y=bounds[1]+bounds[3]*.74f;
        long down=SystemClock.uptimeMillis();
        profileTouch67(down,MotionEvent.ACTION_DOWN,x,y);
        for(int i=1;i<=8;i++){
            Thread.sleep(22);
            profileTouch67(down,MotionEvent.ACTION_MOVE,x,y-bounds[3]*.44f*i/8f);
        }
        for(int i=1;i<=12;i++){
            Thread.sleep(22);
            profileTouch67(down,MotionEvent.ACTION_MOVE,x,y-bounds[3]*.44f+bounds[3]*.55f*i/12f);
        }
        profileTouch67(down,MotionEvent.ACTION_UP,x,y+bounds[3]*.11f);
    }
    private void profileDown67(int[] box,int delta)throws Exception{
        float x=box[0]+box[2]*.66f,y=box[1]+box[3]*.37f;
        long down=SystemClock.uptimeMillis();
        profileTouch67(down,MotionEvent.ACTION_DOWN,x,y);
        for(int n=1;n<=12;n++){
            Thread.sleep(22);
            profileTouch67(down,MotionEvent.ACTION_MOVE,x,y+delta*n/12f);
        }
        Thread.sleep(160);
        profileTouch67(down,MotionEvent.ACTION_UP,x,y+delta);
    }
    private void profileTouch67(long down,int action,float x,float y)throws Exception{
        MotionEvent e=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,x,y,0);
        e.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        try{require(getUiAutomation().injectInputEvent(e,true),"profile touch event "+action);}
        finally{e.recycle();}
    }
    private void profileShot67(String name)throws Exception{
        android.graphics.Bitmap img=getUiAutomation().takeScreenshot();
        require(img!=null,"hardware profile frame "+name);
        try{BitmapSave(img,img.getWidth(),img.getHeight(),name);}
        finally{img.recycle();}
    }

    private void scrollBarsMotion68(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> initial=prefs.getAll();
        prefs.edit().putInt("launchTab",0).putInt("animationMode",0)
                .putInt("frostAreas",0).putBoolean("recommend",false).commit();
        try{
            bindAndLaunch();
            if(activity.getResources().getConfiguration().orientation==2)turn38(false);
            android.widget.ScrollView primary=(android.widget.ScrollView)field(activity,"home");
            android.widget.HorizontalScrollView rail=(android.widget.HorizontalScrollView)field(primary,"rail");
            Class<?> tool=loader.loadClass(getTargetContext().getPackageName()+".NativeScrollBars");
            Method refresh=method(tool,"refresh",activity.getClass(),android.view.View.class);
            android.view.View root=activity.getWindow().getDecorView();
            final boolean system=android.animation.ValueAnimator.areAnimatorsEnabled();
            List<String> modes=new ArrayList<>();
            for(int x=0;x<4;x++){
                final int mode=x==3?0:x;
                modes.add(ui(()->{
                    prefs.edit().putInt("animationMode",mode).commit();
                    refresh.invoke(null,activity,root);
                    int delay=primary.getScrollBarDefaultDelayBeforeFade(),fade=primary.getScrollBarFadeDuration();
                    require(delay==700&&rail.getScrollBarDefaultDelayBeforeFade()==delay&&rail.getScrollBarFadeDuration()==fade,
                            "native main and horizontal bars refresh together");
                    require(fade==(!system||mode==2?0:mode==1?90:175),"matches app/system animation policy");
                    return mode+":"+delay+"/"+fade;
                }));
            }
            result.putString("motionModes68","systemAnimation="+system+" modes="+modes+" widthDp="
                    +activity.getResources().getConfiguration().screenWidthDp);
        }finally{putBack(prefs,initial,"launchTab","animationMode","frostAreas","recommend");}
    }

    private void scrollBarsModal68(Bundle result)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> prior=prefs.getAll();
        org.json.JSONArray history=new org.json.JSONArray();
        for(int i=0;i<12;i++)history.put("QA scrollable local search history row "+i+" with a long term");
        prefs.edit().putString("recentSearch.local",history.toString()).putInt("launchTab",0)
                .putInt("animationMode",0).putBoolean("recommend",false).commit();
        try{
            bindAndLaunch();
            Object finder=field(activity,"finder");
            Method shown=method(finder.getClass(),"open");
            android.widget.ScrollView scroll=(android.widget.ScrollView)field(finder,"scroll");
            ui(()->{
                android.view.View header=(android.view.View)field(activity,"header");
                method(finder.getClass(),"show",android.view.View.class,android.view.View.class,boolean.class,boolean.class,String.class)
                        .invoke(finder,header,null,true,true,"");
                return null;
            });
            await(()->(boolean)shown.invoke(finder)&&scroll.isShown()&&scroll.canScrollVertically(1)
                    &&(float)field(finder,"fraction")>.99f,"real Search modal with overflowing native history");
            // Wait for the Android keyboard's resize/slide, not just our pill.
            Thread.sleep(650);
            require(ui(()->scroll.canScrollVertically(1)),"native Search history still overflows after keyboard settles");
            searchModalBarTouch68(scroll,result);
            require((boolean)ui(()->shown.invoke(finder)),"vertical drag never steals/taps a search chip");
            ui(()->{method(finder.getClass(),"dispose").invoke(finder);return null;});
            await(()->!(boolean)shown.invoke(finder),"search modal closes through native lifecycle");
            result.putBoolean("searchModalTouchAndDismiss",true);
        }finally{putBack(prefs,prior,"recentSearch.local","launchTab","animationMode","recommend");}
    }

    private void searchModalBarTouch68(android.widget.ScrollView pane,Bundle result)throws Exception{
        barConfig68(pane,false,3);
        final float density=pane.getResources().getDisplayMetrics().density;
        int[] g=ui(()->{
            int[] xy=new int[2];pane.getLocationOnScreen(xy);
            android.graphics.Rect local=new android.graphics.Rect(),display=new android.graphics.Rect();
            require(pane.getLocalVisibleRect(local),"search body's local viewport is visible");
            local.offset(xy[0],xy[1]);pane.getWindowVisibleDisplayFrame(display);
            android.graphics.Rect physical=new android.graphics.Rect(local);
            physical.intersect(display);
            int imeBottom=0;
            android.view.WindowInsets insets=pane.getRootWindowInsets();
            if(android.os.Build.VERSION.SDK_INT>=30&&insets!=null&&insets.isVisible(android.view.WindowInsets.Type.ime())){
                imeBottom=insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
                int windowBottom=activity.getWindowManager().getCurrentWindowMetrics().getBounds().bottom;
                physical.bottom=Math.min(physical.bottom,windowBottom-imeBottom);
            }
            return new int[]{xy[0],xy[1],pane.getWidth(),pane.getHeight(),physical.left,physical.top,physical.right,physical.bottom,
                    pane.getScrollBarSize(),pane.getScrollBarDefaultDelayBeforeFade(),pane.getScrollBarFadeDuration(),
                    imeBottom,pane.getChildAt(0).getHeight(),display.top,display.bottom};
        });
        result.putString("bars68SearchInitial",Arrays.toString(g)+" y="+ui(pane::getScrollY));
        int usable=g[7]-g[5];
        require(usable>Math.round(85*density)&&g[6]-g[4]>Math.round(40*density),"reachable Search viewport above IME: "+Arrays.toString(g));
        int start=ui(pane::getScrollY);
        // The left inset is inside the scroll's rounded viewport but outside
        // history-chip taps. Stay well above the keyboard's physical boundary.
        float x=g[4]+Math.round(5*density),y=g[5]+usable*.71f;
        float span=Math.min(Math.round(150*density),usable*.44f);
        long down=SystemClock.uptimeMillis();
        android.graphics.Bitmap on=null,idle=null;
        List<Integer> moves=new ArrayList<>();
        boolean released=false;
        sendMotion66(down,x,y,MotionEvent.ACTION_DOWN,false);
        try{
            for(int i=1;i<=8;i++){
                // Cross touch slop promptly; then allow the native ScrollView
                // to consume a series of moves with a stationary finger at end.
                float d=i==1?Math.min(span*.35f,24*density):span*i/8f;
                sendMotion66(down,x,y-d,MotionEvent.ACTION_MOVE,i>2);
                Thread.sleep(27);
                moves.add(ui(pane::getScrollY));
            }
            int held=ui(pane::getScrollY);
            result.putString("bars68SearchTouchTrace","xy="+x+","+y+" span="+span+" "+start+">"+moves);
            if(held<=start)profileShot67("bars68-search-modal-no-move");
            require(held>start,"physical Search drag must move native history; "+moves+" viewport "+Arrays.toString(g));
            // Since .70 the indicator stays visible while the finger rests.
            Thread.sleep(g[9]+g[10]+100L);
            on=getUiAutomation().takeScreenshot();
            sendMotion66(down,x,y-span,MotionEvent.ACTION_UP);
            released=true;
            Thread.sleep(g[9]+g[10]+350L);
            idle=getUiAutomation().takeScreenshot();
            require(held==ui(pane::getScrollY),"visible and faded Search pictures use the same native offset");
            require(on!=null&&idle!=null,"actual Search thumb compositor frames");
            int[] m=barPixels68(on,idle,g,false);
            result.putString("bars68-search-modal",Arrays.toString(g)+" "+start+">"+held+" edge="+Arrays.toString(m));
            BitmapSave(on,on.getWidth(),on.getHeight(),"bars68-search-modal-visible");
            BitmapSave(idle,idle.getWidth(),idle.getHeight(),"bars68-search-modal-idle");
            require(m[0]>=2&&m[2]>0&&m[2]<=g[8]+2,"real compact Search thumb appears and fades inside expected strip");
        }finally{
            if(!released)sendMotion66(down,x,y-span,MotionEvent.ACTION_UP);
            if(on!=null)on.recycle();if(idle!=null)idle.recycle();
        }
    }

    private void scrollBarsLyric68(Bundle result,boolean thumbPhase)throws Exception{
        SharedPreferences prefs=getTargetContext().getSharedPreferences("sound",0);
        Map<String,?> prior=prefs.getAll();
        prefs.edit().putInt("launchTab",0).putInt("animationMode",0).putBoolean("recommend",false).commit();
        try{
            bindAndLaunch();
            android.view.View lyricsView=ui(()->{
                Constructor<?> ctor=field(activity,"lines").getClass().getDeclaredConstructor(activity.getClass(),Runnable.class);
                ctor.setAccessible(true);
                android.view.View v=(android.view.View)ctor.newInstance(activity,(Runnable)()->{});
                android.view.View root=activity.getWindow().getDecorView();
                v.setBackgroundColor(0xfff6f4fb);
                activity.addContentView(v,new android.view.ViewGroup.LayoutParams(-1,Math.max(250,root.getHeight()*2/3)));
                return v;
            });
            android.widget.ListView list=(android.widget.ListView)field(lyricsView,"list");
            Class<?> lyricType=loader.loadClass(context.getPackageName()+".Lyrics");
            Method parse=method(lyricType,"parse",byte[].class), bind=method(lyricsView.getClass(),"bind",lyricType),
                    position=method(lyricsView.getClass(),"position",int.class), transport=method(service.getClass(),"position");
            StringBuilder script=new StringBuilder();
            for(int i=0;i<96;i++)script.append("[").append(i/60).append(":").append(i%60)
                    .append("]QA lyric browser row ").append(i).append("\n");
            Object longer=parse.invoke(null,(Object)script.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Object shortOne=parse.invoke(null,(Object)"[0:00]Single short lyric".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            try{
                int baseline=ui(()->{
                    if((Boolean)field(service,"playing"))method(service.getClass(),"pause",boolean.class).invoke(service,false);
                    bind.invoke(lyricsView,longer);position.invoke(lyricsView,24000);
                    return (int)transport.invoke(service);
                });
                await(()->list.isShown()&&list.getChildCount()>2&&list.getFirstVisiblePosition()>12,
                        "native timed lyric layout follows initial playhead");
                require(!ui(()->scrollIndicator69(list)),"lyric follow does not arm native bar");
                final String startAuto=ui(()->barOffset68(list));
                ui(()->{position.invoke(lyricsView,26200);return null;});
                await(()->!barOffset68(list).equals(startAuto),"clock drives actual list follow");
                require(!ui(()->scrollIndicator69(list)),"true auto follow still indicator-free");
                Thread.sleep(350);
                profileShot67(thumbPhase?"bars69-lyrics-auto-follow":"bars68-lyrics-follow");
                if(thumbPhase){
                    thumbLyricHeld69(lyricsView,list,position,transport,baseline,result);
                    return;
                }
                int[] geo=ui(()->{
                    int[] at=new int[2];list.getLocationOnScreen(at);
                    android.graphics.Rect v=new android.graphics.Rect();require(list.getGlobalVisibleRect(v),"lyrics fixture on hardware");
                    return new int[]{at[0],at[1],list.getWidth(),list.getHeight(),v.left,v.top,v.right,v.bottom,
                            list.getScrollBarSize(),list.getScrollBarDefaultDelayBeforeFade(),list.getScrollBarFadeDuration()};
                });
                float x=geo[4]+(geo[6]-geo[4])*.42f,y=geo[5]+(geo[7]-geo[5])*.72f;
                float dy=Math.min((geo[7]-geo[5])*.42f,130*list.getResources().getDisplayMetrics().density);
                long down=SystemClock.uptimeMillis();
                final String origin=ui(()->barOffset68(list));
                sendMotion66(down,x,y,MotionEvent.ACTION_DOWN,false);
                android.graphics.Bitmap on=null,idle=null;
                try{
                    for(int i=1;i<=8;i++){
                        sendMotion66(down,x,y-dy*i/8f,MotionEvent.ACTION_MOVE,i>1);
                        Thread.sleep(20);
                    }
                    await(()->scrollIndicator69(list)&&(boolean)field(list,"manualScroll")
                            &&!barOffset68(list).equals(origin),"real lyric touch arms native scrollbar and scrolls content");
                    barConfig68(list,false,3);
                    String held=ui(()->barOffset68(list));
                    int focus=ui(()->(int)field(lyricsView,"focus"));
                    ui(()->{
                        position.invoke(lyricsView,29300);
                        require((int)field(lyricsView,"focus")==focus,"clock does not steal held lyric preview");
                        require((int)transport.invoke(service)==baseline,"dragging lyric preview does not seek player");
                        return null;
                    });
                    on=getUiAutomation().takeScreenshot();
                    Thread.sleep(geo[9]+geo[10]+330L);
                    idle=getUiAutomation().takeScreenshot();
                    require(held.equals(ui(()->barOffset68(list))),"held and faded lyric frames share exact list position");
                    require(on!=null&&idle!=null,"hardware lyric edge screenshots");
                    int[] metric=barPixels68(on,idle,geo,false);
                    result.putString("bars68LyricsTouch",Arrays.toString(geo)+" "+origin+">"+held+" edge="+Arrays.toString(metric));
                    BitmapSave(on,on.getWidth(),on.getHeight(),"bars68-lyrics-touch");
                    BitmapSave(idle,idle.getWidth(),idle.getHeight(),"bars68-lyrics-held-idle");
                    require(metric[0]>=2&&metric[2]>0&&metric[2]<=geo[8]+2,"real compact scrollbar visible and correctly fades in held lyric pose");
                }finally{
                    sendMotion66(down,x,y-dy,MotionEvent.ACTION_UP);
                    if(on!=null)on.recycle();if(idle!=null)idle.recycle();
                }
                await(()->!scrollIndicator69(list),"native lyric bar is off after manual idle");
                // A new fast physical swipe releases with velocity. Poll the
                // motion flag together with subsequent movement, not synthetic state.
                down=SystemClock.uptimeMillis();
                sendMotion66(down,x,y,MotionEvent.ACTION_DOWN,false);
                for(int i=1;i<=6;i++){sendMotion66(down,x,y-dy*i/6f,MotionEvent.ACTION_MOVE,false);Thread.sleep(13);}
                final String releaseAt=ui(()->barOffset68(list));
                sendMotion66(down,x,y-dy,MotionEvent.ACTION_UP,true);
                await(()->!(boolean)field(lyricsView,"fingerDown") && (boolean)field(list,"manualScroll")
                        &&scrollIndicator69(list) && !barOffset68(list).equals(releaseAt),
                        "native lyric fling keeps scrollbar armed while list coasts after release");
                profileShot67("bars68-lyrics-fling");
                await(()->!(Boolean)field(lyricsView,"browsing")&&!scrollIndicator69(list),"idle follow resumes without indicator");
                require((int)ui(()->transport.invoke(service))==baseline,"fling and idle follow do not seek transport");
                ui(()->{bind.invoke(lyricsView,shortOne);position.invoke(lyricsView,100);return null;});
                await(()->list.getCount()==1&&list.getChildCount()==1&&!list.canScrollList(-1)&&!list.canScrollList(1),
                        "short native lyric fits viewport");
                long shortDown=SystemClock.uptimeMillis();
                sendMotion66(shortDown,x,y,MotionEvent.ACTION_DOWN,false);
                try{
                    for(int i=1;i<=6;i++){sendMotion66(shortDown,x,y-dy*i/6f,MotionEvent.ACTION_MOVE,i>1);Thread.sleep(18);}
                    require(!ui(()->scrollIndicator69(list)),"no phantom scrollbar on a short lyric after real touch");
                    profileShot67("bars68-lyrics-short");
                }finally{sendMotion66(shortDown,x,y-dy,MotionEvent.ACTION_UP);}
                result.putString("bars68LyricsBehavior","automatic follow without indicator; touch and fling indicators; no seek; short non-overflow");
            }finally{ui(()->{((android.view.ViewGroup)lyricsView.getParent()).removeView(lyricsView);return null;});}
        }finally{putBack(prefs,prior,"launchTab","animationMode","recommend");}
    }

    private void thumbLyricHeld69(android.view.View lyricsView,android.widget.ListView list,
                                      Method position,Method transport,int baseline,Bundle result)throws Exception{
        Class<?> bars=loader.loadClass(context.getPackageName()+".NativeScrollBars");
        final Method bounds=method(bars,"bounds",android.view.View.class);
        final int[] pane=thumbView69(list);
        final float density=list.getResources().getDisplayMetrics().density;
        float center=pane[4]+(pane[6]-pane[4])*.4f,y=pane[5]+(pane[7]-pane[5])*.65f;
        float body=Math.min(Math.round(70*density),(pane[7]-pane[5])*.22f);
        long touch=SystemClock.uptimeMillis();
        sendMotion66(touch,center,y,MotionEvent.ACTION_DOWN,false);
        for(int i=1;i<=8;i++){
            sendMotion66(touch,center,y-body*i/8f,MotionEvent.ACTION_MOVE,true);Thread.sleep(29);
        }
        Thread.sleep(110);
        sendMotion66(touch,center,y-body,MotionEvent.ACTION_UP,true);
        await(()->scrollIndicator69(list)&&!thumbBounds69(bounds,list).isEmpty()
                &&(boolean)field(lyricsView,"browsing")&&!(boolean)field(lyricsView,"fingerDown"),
                "manual lyric body drag exposes a real hittable thumb");
        android.graphics.Rect thumb=ui(()->thumbBounds69(bounds,list));
        final int before=ui(()->(int)field(lyricsView,"focus"));
        float thumbX=pane[0]+thumb.exactCenterX(),thumbY=pane[1]+thumb.exactCenterY();
        float travel=Math.min((pane[7]-pane[5])*.22f,pane[7]-thumbY-16);
        require(travel>=Math.round(46*density),"native visible lyric thumb has enough forward travel");
        long down=SystemClock.uptimeMillis();
        boolean released=false;
        sendMotion66(down,thumbX,thumbY,MotionEvent.ACTION_DOWN,true);
        try{
            await(()->(boolean)field(lyricsView,"fingerDown")&&(boolean)field(lyricsView,"browsing"),
                    "actual thumb pointer takes ownership of the lyric preview");
            for(int i=1;i<=6;i++){
                sendMotion66(down,thumbX,thumbY+travel*i/6f,MotionEvent.ACTION_MOVE,true);Thread.sleep(21);
            }
            await(()->(int)field(lyricsView,"focus")>before,"moving thumb previews a later lyric");
            final int held=ui(()->(int)field(lyricsView,"focus"));
            final String at=ui(()->barOffset68(list));
            ui(()->{position.invoke(lyricsView,30100);return null;});
            Thread.sleep(3450);
            require(ui(()->(boolean)field(lyricsView,"fingerDown") && (boolean)field(lyricsView,"browsing")
                    && scrollIndicator69(list)&&!thumbBounds69(bounds,list).isEmpty()
                    &&(int)field(lyricsView,"focus")==held && at.equals(barOffset68(list))),
                    "thumb remains visible and preview stable beyond auto-follow timeout");
            require((int)ui(()->transport.invoke(service))==baseline,"held and moved thumb never seeks the transport");
            profileShot67("bars69-lyrics-thumb-held");
            sendMotion66(down,thumbX,thumbY+travel*.20f,MotionEvent.ACTION_MOVE,true);
            await(()->(int)field(lyricsView,"focus")<held,"same real pointer reverses to earlier lyric");
            int reverse=ui(()->(int)field(lyricsView,"focus"));
            profileShot67("bars69-lyrics-thumb-reversed");
            sendMotion66(down,thumbX,thumbY+travel*.20f,MotionEvent.ACTION_UP,true);
            released=true;
            await(()->!(boolean)field(lyricsView,"fingerDown"),"thumb releases native lyric ownership");
            await(()->!(boolean)field(lyricsView,"browsing")&&!scrollIndicator69(list)&&thumbBounds69(bounds,list).isEmpty(),
                    "existing follow resumes without a visible or hittable thumb");
            require((int)ui(()->transport.invoke(service))==baseline,"thumb release/follow does not seek the transport");
            profileShot67("bars69-lyrics-thumb-follow");
            result.putString("lyricsThumbSelection69",before+">"+held+">"+reverse+" [held 3450ms; follow resumed]");
        }finally{if(!released)sendMotion66(down,thumbX,thumbY,MotionEvent.ACTION_CANCEL,true);}
    }

    private android.widget.CompoundButton scrollIndicatorSwitch69()throws Exception{
        android.view.View settings=ui(()->{
            method(activity.getClass(),"drawerSettings",int.class).invoke(activity,4);
            return (android.view.View)field(activity,"settings");
        });
        await(()->settings.isShown()&&settings.getWidth()>0,"interface settings visible");
        android.widget.CompoundButton toggle=ui(()->{
            android.view.View label=named(settings,"\u6eda\u52a8\u6761");
            require(label!=null,"real scrollbar preference row exists");
            if(label instanceof android.widget.CompoundButton)return (android.widget.CompoundButton)label;
            android.view.ViewGroup row=(android.view.ViewGroup)label.getParent();
            for(int i=0;i<row.getChildCount();i++)
                if(row.getChildAt(i) instanceof android.widget.CompoundButton)
                    return (android.widget.CompoundButton)row.getChildAt(i);
            throw new AssertionError("native scroll indicator switch");
        });
        ui(()->{toggle.requestRectangleOnScreen(new android.graphics.Rect(0,0,toggle.getWidth(),toggle.getHeight()),true);return null;});
        await(()->{
            android.graphics.Rect visible=new android.graphics.Rect();
            return toggle.getGlobalVisibleRect(visible)&&visible.height()>=toggle.getHeight()*3/4;
        },"switch brought into native viewport");
        Thread.sleep(390);
        return toggle;
    }

    private void restoreScrollIndicators69(SharedPreferences prefs,SharedPreferences marker){
        SharedPreferences.Editor edit=prefs.edit();
        if(marker.getBoolean("present",false))edit.putBoolean("scrollIndicators",marker.getBoolean("value",true));
        else edit.remove("scrollIndicators");
        require(edit.commit(),"restore original scrollbar preference");
        require(marker.edit().clear().commit(),"remove isolated scrollbar restart marker");
    }

    private void scrollIndicatorsSetOff69(Bundle result)throws Exception{
        Context ctx=getTargetContext();
        SharedPreferences prefs=ctx.getSharedPreferences("sound",0);
        SharedPreferences marker=ctx.getSharedPreferences("qa_scroll_indicators69",0);
        require(!marker.contains("pid"),"old QA marker must be cleaned before starting");
        require(marker.edit().putInt("pid",android.os.Process.myPid()).putBoolean("present",prefs.contains("scrollIndicators"))
                .putBoolean("value",prefs.getBoolean("scrollIndicators",true)).commit(),"write original preference and process");
        boolean complete=false;
        try{
            require(prefs.edit().remove("scrollIndicators").commit(),"test default with no stored choice");
            bindAndLaunch();
            android.widget.CompoundButton toggle=scrollIndicatorSwitch69();
            android.widget.ScrollView settingsScroll=(android.widget.ScrollView)field(field(activity,"settings"),"scroll");
            require(ui(()->toggle.isChecked()&&scrollIndicator69(settingsScroll)),"default ON in actual UI and attached native pane");
            int at=ui(settingsScroll::getScrollY);
            tapDock67(toggle);
            await(()->!toggle.isChecked()&&!scrollIndicator69(settingsScroll),"user disables visible Settings indicator immediately");
            require(ui(settingsScroll::getScrollY)==at,"toggle does not reset settings viewport");
            tapDock67(toggle);
            await(()->toggle.isChecked()&&scrollIndicator69(settingsScroll),"user reenables previously attached indicator");
            require(ui(settingsScroll::getScrollY)==at,"reenabling preserves settings viewport");
            tapDock67(toggle);
            await(()->!toggle.isChecked()&&!scrollIndicator69(settingsScroll),"disable via real switch before restart");
            require(prefs.contains("scrollIndicators")&&!prefs.getBoolean("scrollIndicators",true)
                    &&prefs.edit().commit(),"OFF persisted before stopping the package");
            result.putBoolean("defaultOnAndLiveToggleWithoutOffsetChange",true);
            result.putInt("writePid69",android.os.Process.myPid());
            complete=true;
        }finally{if(!complete)restoreScrollIndicators69(prefs,marker);}
    }

    private void scrollIndicatorsAfterRestart69(Bundle result)throws Exception{
        Context ctx=getTargetContext();
        SharedPreferences prefs=ctx.getSharedPreferences("sound",0);
        SharedPreferences marker=ctx.getSharedPreferences("qa_scroll_indicators69",0);
        require(marker.contains("pid"),"run scrollIndicatorsSetOff69 first");
        try{
            final int pid=android.os.Process.myPid();
            require(pid!=marker.getInt("pid",pid),"force-stop and launch a fresh process");
            require(prefs.contains("scrollIndicators")&&!prefs.getBoolean("scrollIndicators",true),"OFF read from disk");
            bindAndLaunch();
            android.widget.CompoundButton toggle=scrollIndicatorSwitch69();
            android.widget.ScrollView settingsScroll=(android.widget.ScrollView)field(field(activity,"settings"),"scroll");
            android.widget.ScrollView home=(android.widget.ScrollView)field(activity,"home");
            require(ui(()->!toggle.isChecked()&&!scrollIndicator69(settingsScroll)),
                    "restored OFF displayed and applied to newly attached Settings");
            ui(()->{
                method(activity.getClass(),"closeSettings").invoke(activity);
                method(activity.getClass(),"restoreDailyHome").invoke(activity);return null;
            });
            await(()->home.isShown()&&!scrollIndicator69(home),"new process Home path respects persisted OFF");
            result.putInt("readPid69",pid);
            result.putBoolean("offPersistsInSettingsAndHomeAfterRestart",true);
        }finally{restoreScrollIndicators69(prefs,marker);}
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
