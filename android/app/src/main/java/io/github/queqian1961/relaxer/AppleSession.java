package io.github.queqian1961.relaxer;

import android.app.Dialog;
import android.content.*;
import static io.github.queqian1961.relaxer.AppleMusic.authorized;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.Arrays;
import org.json.*;

/** The Apple page owns authentication and protected playback. Never export browser credentials. */
final class AppleSession {
    static boolean enabled(){return authorized;}
    static String home(){return "https://music.apple.com/"+AppleMusic.region+"/browse";}
    private static boolean music(Uri uri){
        return "https".equals(uri.getScheme()) && "music.apple.com".equals(uri.getHost()) && uri.getPort()==-1;
    }
    private static boolean allowed(Uri uri){
        String host=uri.getHost();
        return "https".equals(uri.getScheme()) && uri.getPort()==-1 && uri.getUserInfo()==null &&
                host!=null && (host.endsWith(".apple.com") || host.endsWith(".apple.com.cn"));
    }
    static WebView browser(Context c,boolean login){
        WebView w=new WebView(c);
        WebSettings s=w.getSettings();
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(login);
        s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);
        // The mobile landing page only offers an app download.
        String ua=s.getUserAgentString();
        s.setUserAgentString(ua.replaceFirst("[(][^)]*[)]","(X11; Linux x86_64)").replace(" Mobile","").replace("Version/4.0 ",""));
        if(login)CookieManager.getInstance().setAcceptThirdPartyCookies(w,true);
        w.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                return r.isForMainFrame() && !(login?allowed(r.getUrl()):music(r.getUrl()));
            }
        });
        w.setWebChromeClient(new WebChromeClient(){
            @Override public void onPermissionRequest(PermissionRequest r){
                if(music(r.getOrigin()) && Arrays.asList(r.getResources()).contains(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))
                    r.grant(new String[]{PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID});
                else r.deny();
            }
        });
        return w;
    }
    static void evaluate(WebView w,String body,ValueCallback<String> callback){
        if(w.getUrl()==null || !music(Uri.parse(w.getUrl()))){if(callback!=null)callback.onReceiveValue("null");return;}
        w.evaluateJavascript("(function(){if(location.origin!=='https://music.apple.com')return null;"+
                "try{var m=window.MusicKit && MusicKit.getInstance();if(!m)return null;"+body+"}catch(e){return null}})()",callback);
    }
    static void login(MainActivity a){
        Dialog dialog=new Dialog(a,android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout panel=a.column(),bar=a.row();
        WebView w;
        try{w=browser(a,true);}catch(RuntimeException error){a.notice("请安装或更新 Android System WebView");return;}
        a.add(bar,a.icon(R.drawable.back,"返回",v->dialog.dismiss()),48,48,0);
        TextView title=a.label("Apple Music · 官方登录",15,Tone.INK,true);
        a.add(bar,title,0,48,1);
        TextView confirm=a.label("完成登录",15,Tone.ACCENT,true);
        confirm.setGravity(Gravity.CENTER);
        a.add(bar,confirm,96,48,0);a.add(panel,bar,-1,52,0);a.add(panel,w,-1,0,1);
        panel.setBackgroundColor(Tone.PANEL.resolve(a.palette.dark(),MusicPlatform.APPLE));
        dialog.setContentView(panel);
        dialog.setOnDismissListener(d->{
            CookieManager.getInstance().flush();
            panel.removeView(w);w.stopLoading();w.destroy();
        });
        confirm.setOnClickListener(v->evaluate(w,"return m.isAuthorized?(m.storefrontId||'ok'):'off';",value->{
            if(!dialog.isShowing())return;
            if(value==null || "null".equals(value)){a.notice("请等待 Apple Music 页面加载，然后完成登录");return;}
            String market=value.replace(String.valueOf((char)34),"");
            authorized=!"off".equals(market);
            SharedPreferences.Editor edit=a.sound().edit().putBoolean("appleAuthorized",authorized);
            if(authorized && Arrays.asList(AppleMusic.MARKETS).contains(market)){
                AppleMusic.region=market;edit.putString("appleRegion",market);
            }
            edit.apply();
            if(!authorized){a.notice("尚未获得授权，请在 Apple Music 页面登录");return;}
            dialog.dismiss();a.notice("已连接 Apple Music · "+AppleMusic.regionName());
            if(a.platform()==MusicPlatform.APPLE)a.platformChanged(true);else a.platforms().select(MusicPlatform.APPLE);
        }));
        dialog.show();
        dialog.getWindow().setLayout(-1,-1);
        if(Build.VERSION.SDK_INT>=30)panel.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets inset=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(inset.left,inset.top,inset.right,inset.bottom);return i;
        });
        w.loadUrl(home());
    }
    interface Listener {
        void started();
        void ended();
        void unavailable();
    }
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final WebView web;
    private final Listener listener;
    private final long song;
    private boolean closed,queued,started,paused;
    private int polling;
    private int position,duration;
    private long lastTick,deadline;
    AppleSession(Context context,Track track,int start,Listener listener){
        this.listener=listener;song=track.cloudId;position=start;duration=(int)track.duration;
        web=browser(context,false);
        web.loadUrl(home());deadline=SystemClock.elapsedRealtime()+24000;
        ui.postDelayed(this::poll,400);
    }
    private void poll(){
        if(closed)return;
        if(!paused && SystemClock.elapsedRealtime()>deadline){listener.unavailable();return;}
        int ticket=++polling;
        String script="if(!m.isAuthorized)return false;"+
            "var t=m.nowPlayingItem;return [!!window.relaxerError,!!m.isPlaying,m.currentPlaybackTime||0,m.currentPlaybackDuration||0,t&&t.id||'',m.playbackState];";
        evaluate(web,script,value->{
            if(closed || ticket!=polling)return;
            try{
                if("false".equals(value) && deadline-SystemClock.elapsedRealtime()<15000){
                    listener.unavailable();return;
                }
                if(!"null".equals(value) && !"false".equals(value) && value!=null){
                    JSONArray state=new JSONArray(value);
                    if(state.getBoolean(0)){listener.unavailable();return;}
                    if(started && !paused && state.optInt(5)==5){listener.ended();return;}
                    if(!queued){
                        queued=true;
                        evaluate(web,"window.relaxerPaused="+paused+";m.setQueue({song:'"+song+"'})"+
                            ".then(function(){if(!window.relaxerPaused)return m.play()})"+
                            ".catch(function(){window.relaxerError=true});return true;",null);
                    }else if(state.optString(4).equals(Long.toString(song))){
                        int ms=(int)(1000*state.optDouble(2,0)),length=(int)(1000*state.optDouble(3,0));
                        long now=SystemClock.elapsedRealtime();
                        if(state.optBoolean(1) && !paused){
                            if(length>0 && duration>0 && length+4000<duration && length<=90000){listener.unavailable();return;}
                            if(length>0)duration=length;
                            lastTick=now;deadline=now+12000;
                            if(!started){
                                started=true;
                                if(position>0)seek(position);
                                listener.started();
                            }else position=ms;
                        }else if(started && !paused && (state.optInt(5)==5 || duration>0 && position()>=duration-400)){
                            listener.ended();return;
                        }
                    }
                }
            }catch(JSONException invalid){listener.unavailable();return;}
            if(!closed && !paused)ui.postDelayed(this::poll,400);
        });
    }
    int position(){
        long ms=position+(started&&!paused?Math.min(750,SystemClock.elapsedRealtime()-lastTick):0);
        return (int)(duration>0?Math.min(duration,ms):ms);
    }
    int duration(){return duration;}
    void seek(int ms){
        position=ms;lastTick=SystemClock.elapsedRealtime();
        if(started)evaluate(web,"m.seekToTime("+(ms/1000.0)+");return true;",null);
    }
    void volume(float level){evaluate(web,"m.volume="+level+";return true;",null);}
    void pause(){
        position=position();paused=true;polling++;ui.removeCallbacksAndMessages(null);
        evaluate(web,"window.relaxerPaused=true;m.pause();return true;",null);
    }
    void resume(){
        if(!paused)return;
        paused=false;lastTick=SystemClock.elapsedRealtime();deadline=lastTick+24000;
        ui.postDelayed(this::poll,400);
        if(queued)evaluate(web,"window.relaxerPaused=false;m.play().catch(function(){window.relaxerError=true});return true;",null);
    }
    void close(){
        closed=true;ui.removeCallbacksAndMessages(null);
        web.stopLoading();web.destroy();
    }
}
