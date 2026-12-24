package io.github.queqian1961.relaxer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import static io.github.queqian1961.relaxer.Tone.*;

/** First-party sign-in and account pages. The site keeps its own browser state. */
public final class KugouWeb extends Activity {
    static final int REQUEST=18;
    private static final String HOME="https://www.kugou.com/yy/html/rank.html";
    private static final String PROFILE="https://www.kugou.com/newuc/user/uc/type=edit";
    private static boolean started;
    private Appearance palette;
    private TextView status;
    private WebView web;
    private boolean opened,checking,failed;
    private String destination;
    private String avatar="";
    private int polls,revision;
    private String displayName="";
    private int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    private SmoothShape bg(Tone tone,int radius){
        SmoothShape s=new SmoothShape();s.setColor(palette.color(tone));s.setCornerRadius(dp(radius));return s;
    }
    private TextView label(String value,int size,Tone tone){
        TextView v=new TextView(this);
        v.setText(value);v.setTextColor(palette.color(tone));v.setTextSize(size);
        v.setGravity(Gravity.CENTER);return v;
    }
    private TextView button(String text,boolean primary,View.OnClickListener click){
        TextView v=label(text,15,primary?ON_PRIMARY:INK);
        v.setOnClickListener(click);v.setBackground(bg(primary?PRIMARY:SOFT,22));
        return v;
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if(Build.VERSION.SDK_INT>=28 && !started){
            WebView.setDataDirectorySuffix("kugou");started=true;
        }
        palette=new Appearance(AppearanceMode.read(getIntent().getStringExtra("mode")),
                getResources().getConfiguration(),MusicPlatform.KUGOU,getSharedPreferences("sound",0));
        palette.systemBars(getWindow());
        boolean signing=!getIntent().getBooleanExtra("account",false) && android.text.TextUtils.isEmpty(getIntent().getStringExtra("song"));
        if(signing){
            signInSheet();
            return;
        }
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new ThemeBackdrop(palette,dp(230)));
        root.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(dp(16)+insets.getSystemWindowInsetLeft(),dp(6)+insets.getSystemWindowInsetTop(),
                    dp(16)+insets.getSystemWindowInsetRight(),dp(14)+insets.getSystemWindowInsetBottom());
            return insets;
        });
        LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton close=new ImageButton(this);
        close.setImageResource(R.drawable.back);close.setContentDescription("返回");
        close.setColorFilter(palette.color(INK));close.setBackground(bg(CLEAR,20));
        close.setOnClickListener(v->finish());head.addView(close,dp(40),dp(44));
        String hash=getIntent().getStringExtra("song");
        boolean account=getIntent().getBooleanExtra("account",false);
        destination=hash!=null && hash.matches("[0-9a-fA-F]{32}")?MusicPlatform.KUGOU.link(0,hash):PROFILE;
        TextView title=label(account?"酷狗个人账号":"酷狗音乐",21,INK);title.getPaint().setFakeBoldText(true);
        head.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        ImageView badge=new ImageView(this);badge.setImageResource(R.drawable.kugou);
        head.addView(badge,dp(32),dp(32));root.addView(head,-1,dp(56));
        TextView domain=label("www.kugou.com",13,MUTED);
        root.addView(domain,-1,dp(32));
        FrameLayout frame=new FrameLayout(this);frame.setBackground(bg(WHITE,22));frame.setClipToOutline(true);
        root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
        status=label("正在打开酷狗官方登录页…",14,INK);root.addView(status,-1,dp(66));
        LinearLayout bar=new LinearLayout(this);
        bar.addView(button("刷新",false,v->load()),new LinearLayout.LayoutParams(0,-1,1));
        bar.addView(new View(this),dp(10),1);
        TextView action=button("返回Relaxer",true,v->finish());
        bar.addView(action,new LinearLayout.LayoutParams(0,-1,2));
        root.addView(bar,-1,dp(46));
        setContentView(root);
        startBrowser(frame,domain);
    }
    private void signInSheet(){
        FrameLayout outside=new FrameLayout(this);
        outside.setBackgroundColor(0x89000000);outside.setOnClickListener(v->finish());
        outside.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(dp(10)+i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                    dp(10)+i.getSystemWindowInsetRight(),dp(10)+i.getSystemWindowInsetBottom());
            return i;
        });
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);panel.setBackground(bg(PANEL,26));
        panel.setPadding(dp(16),dp(10),dp(16),dp(14));panel.setClickable(true);
        outside.addView(panel,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        View handle=new View(this);handle.setBackground(bg(TRACK,2));
        panel.addView(handle,dp(36),dp(4));
        boolean motion=getIntent().getBooleanExtra("motion",true);
        if(!motion)getWindow().setWindowAnimations(0);
        panel.setOnTouchListener(new View.OnTouchListener(){
            float start;
            @Override public boolean onTouch(View v,MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        if(e.getY()>dp(66))return false;
                        v.animate().cancel();start=e.getRawY()-v.getTranslationY();break;
                    case MotionEvent.ACTION_MOVE:v.setTranslationY(Math.max(0,e.getRawY()-start));break;
                    case MotionEvent.ACTION_UP:
                        if(v.getTranslationY()>dp(48)){finish();return true;}
                    case MotionEvent.ACTION_CANCEL:v.animate().translationY(0).setDuration(motion?150:0).start();break;
                }
                return true;
            }
        });
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView badge=new ImageView(this);badge.setImageResource(R.drawable.kugou);
        row.addView(badge,dp(28),dp(28));
        TextView title=label("登录酷狗音乐",19,INK);title.getPaint().setFakeBoldText(true);
        title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);title.setPadding(dp(10),0,0,0);
        row.addView(title,new LinearLayout.LayoutParams(0,-1,1));
        ImageButton close=new ImageButton(this);close.setImageResource(R.drawable.close);
        close.setContentDescription("关闭");close.setColorFilter(palette.color(INK));close.setBackground(bg(CLEAR,20));
        close.setOnClickListener(v->finish());row.addView(close,dp(44),dp(44));panel.addView(row,-1,dp(52));
        FrameLayout frame=new FrameLayout(this);frame.setBackground(bg(WHITE,18));frame.setClipToOutline(true);
        frame.setContentDescription("酷狗音乐官方扫码登录");
        panel.addView(frame,dp(318),dp(272));
        status=label("正在获取登录二维码…",15,INK);status.getPaint().setFakeBoldText(true);
        panel.addView(status,-1,dp(44));
        TextView domain=label("login-user.kugou.com",12,MUTED);
        panel.addView(domain,-1,dp(20));
        TextView retry=button("刷新二维码",true,v->load());
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(144),dp(44));rp.topMargin=dp(10);
        panel.addView(retry,rp);
        outside.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int width=Math.min(dp(430),r-l-v.getPaddingLeft()-v.getPaddingRight());
            int room=b-t-v.getPaddingTop()-v.getPaddingBottom()-dp(204);
            int qr=Math.min(width-dp(32),Math.max(dp(110),room)*440/376);
            panel.getLayoutParams().width=width;frame.getLayoutParams().width=qr;
            frame.getLayoutParams().height=qr*376/440;panel.requestLayout();
        });
        setContentView(outside);
        if(getIntent().getBooleanExtra("logout",false)){
            retry.setVisibility(View.GONE);
            status.setText("正在退出酷狗账号…");
            if(Build.VERSION.SDK_INT<28){
                // Android 8 has no per-process WebView data directory. Sign out only on Kugou.
                destination="https://www.kugou.com/newuc/login/outlogin";
                startBrowser(frame,domain);
            }else{
                clearKugouBrowser();
            }
        }
        else startBrowser(frame,domain);
    }
    private void signedOut(){
        setResult(RESULT_OK,new Intent().putExtra("logout",true)
                .putExtra("again",getIntent().getBooleanExtra("again",false)));
        finish();
    }
    private void clearKugouBrowser(){
        WebStorage.getInstance().deleteAllData();
        CookieManager.getInstance().removeAllCookies(done->{
            CookieManager.getInstance().flush();
            signedOut();
        });
    }
    private void startBrowser(FrameLayout frame,TextView domain){
        try{web=new WebView(this);}catch(RuntimeException e){status.setText("系统网页组件不可用，请更新 Android System WebView");return;}
        WebSettings settings=web.getSettings();
        settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
        settings.setUseWideViewPort(true);settings.setLoadWithOverviewMode(true);

        settings.setBuiltInZoomControls(true);settings.setDisplayZoomControls(false);
        settings.setUserAgentString(settings.getUserAgentString()
                .replaceFirst("\\(Linux;[^)]*\\)","(X11; Linux x86_64)").replace(" Mobile "," "));
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest request){
                Uri u=request.getUrl();
                if(request.isForMainFrame() && getIntent().getBooleanExtra("logout",false) &&
                        "www.kugou.com".equals(u.getHost()) && "http".equals(u.getScheme())){
                    w.loadUrl(HOME);return true;
                }
                // The account site redirects signed-out visitors to its plain HTTP home page.
                if(request.isForMainFrame() && (checking || PROFILE.equals(destination)) &&
                        "www.kugou.com".equals(u.getHost()) && (u.getPath()==null || u.getPath().length()<=1)){
                    expired();return true;
                }
                return !"https".equals(u.getScheme()) || u.getHost()==null ||
                        !(u.getHost().equals("kugou.com") || u.getHost().endsWith(".kugou.com"));
            }
            @Override public void onPageStarted(WebView w,String url,Bitmap icon){
                if(web!=w)return;
                revision++;opened=false;polls=0;w.removeCallbacks(check);if(destination!=null)domain.setText(Uri.parse(url).getHost());
                else w.setAlpha(0);
            }
            @Override public void onPageFinished(WebView w,String url){
                if(web!=w || failed || url==null || !url.equals(w.getUrl()) || isFinishing())return;
                if(!checking && (destination!=null || url.startsWith("https://www.kugou.com/")))w.removeCallbacks(timeout);
                if(destination!=null){
                    if(getIntent().getBooleanExtra("logout",false)){
                        signedOut();return;
                    }
                    if(destination.equals(PROFILE) && url.startsWith("https://www.kugou.com/") &&
                            !url.startsWith("https://www.kugou.com/newuc/user/")){
                        expired();return;
                    }
                    status.setText("酷狗官方网页");
                    return;
                }
                if(checking && url.startsWith("https://www.kugou.com/newuc/user/")){
                    int current=revision;
                    w.evaluateJavascript("!!(document.body && document.body.innerText.length>15 && "+
                            "/个人|酷狗ID|账号设置|修改资料|基本资料/.test(document.body.innerText))", valid->{
                        if(web!=w || failed || !checking || current!=revision || !url.equals(w.getUrl()))return;
                        if(!"true".equals(valid)){
                            error("酷狗没有返回账号资料，请刷新后重试");return;
                        }
                        w.removeCallbacks(timeout);checking=false;
                        CookieManager.getInstance().flush();
                        setResult(RESULT_OK,new Intent().putExtra("name",displayName).putExtra("avatar",avatar));
                        finish();
                    });
                    return;
                }
                if(checking){expired();return;}
                if(!url.startsWith("https://www.kugou.com/"))return;
                w.removeCallbacks(check);w.postDelayed(check,450);
            }
            @Override public void onReceivedError(WebView w,WebResourceRequest req,WebResourceError err){
                if(req.isForMainFrame())error("酷狗网页连接失败，请刷新");
            }
            @Override public void onReceivedHttpError(WebView w,WebResourceRequest req,WebResourceResponse resp){
                if(req.isForMainFrame())error("酷狗网页暂不可用，请刷新");
            }
        });
        frame.addView(web,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        if(destination==null){
            settings.setBuiltInZoomControls(false);
            web.setVerticalScrollBarEnabled(false);web.setHorizontalScrollBarEnabled(false);
            web.setAlpha(0);
            web.setOnTouchListener((v,event)->v.getAlpha()==0 || event.getAction()==MotionEvent.ACTION_MOVE);
        }
        load();
    }
    private final Runnable timeout=()->error(checking?"账号检查超时，请刷新重试":"酷狗网页加载超时，请刷新");
    private final Runnable check=()->inspect();
    private void error(String message){
        if(web==null || isFinishing())return;
        revision++;failed=true;checking=false;if(destination==null)web.setAlpha(0);
        web.removeCallbacks(check);web.removeCallbacks(timeout);status.setText(message);
    }
    private void expired(){
        if(PROFILE.equals(destination)){
            setResult(RESULT_OK,new Intent().putExtra("expired",true));finish();
        }else error("酷狗未确认登录，请刷新二维码后重试");
    }
    private void load(){
        if(web==null)return;
        revision++;web.removeCallbacks(check);web.removeCallbacks(timeout);
        opened=checking=failed=false;polls=0;displayName="";
        if(destination==null)web.setAlpha(0);
        status.setText(destination==null?"正在获取登录二维码…":"正在打开酷狗官方网页…");
        web.stopLoading();web.postDelayed(timeout,20000);
        web.loadUrl(destination==null?HOME:destination);
    }
    private void verify(){
        checking=true;web.removeCallbacks(check);web.removeCallbacks(timeout);
        status.setText("正在检查酷狗账号…");web.postDelayed(timeout,12000);
        web.loadUrl(PROFILE);
    }
    private void inspect(){
        if(web==null || checking || failed || isFinishing())return;
        web.removeCallbacks(check);
        if(++polls>150){web.setAlpha(0);status.setText("二维码已过期，请刷新");return;}
        int current=++revision;
        web.evaluateJavascript("(function(){if(location.origin!=='https://www.kugou.com')return '';"+
                "var b=document.querySelector('._userinfoBox'),l=document.querySelector('._login');"+
                "var n=b&&b.querySelector('.cmhead1_sp1'),a=b&&b.querySelector('img');"+
                "if(b&&b.offsetWidth&&b.querySelector('._logout')&&n&&n.innerText.trim())"+
                "return [n.innerText.trim().slice(0,48),a?a.src:''];"+
                // Keep the official cross-origin frame intact. Fit its parent to the sheet.
                "var f=document.querySelector('#loginIframe'),box=document.querySelector('#KgPopupLoginBox');"+
                "if(f&&box&&f.offsetWidth&&f.offsetHeight){"+
                "var style=box.style;style.position='fixed';style.left='50%';style.top='50%';style.margin='0';"+
                "style.transform='translate(-50%,-50%) scale('+Math.min(innerWidth/f.offsetWidth,innerHeight/f.offsetHeight)+')';"+
                "return 'ready'}"+
                (!opened?"if(l&&l.offsetWidth){l.click();return 'open'}":"")+
                "return ''})()",raw->{
            if(web==null || current!=revision || checking || isFinishing() || failed)return;
            if(raw!=null && raw.startsWith("["))try{
                org.json.JSONArray profile=new org.json.JSONArray(raw);
                displayName=profile.getString(0);
                avatar=MusicPlatform.KUGOU.media(profile.optString(1),false);
                verify();return;
            }catch(org.json.JSONException invalid){error("账号资料读取失败，请刷新");return;}
            if("\"open\"".equals(raw)){
                opened=true;
            }else if("\"ready\"".equals(raw)){
                if(web.getAlpha()==0){
                    web.setAlpha(1);status.setText("请用酷狗音乐App扫码并确认");
                }
            }else if(polls>12){
                error("二维码加载失败，请刷新");return;
            }
            web.postDelayed(check,1000);
        });
    }
    @Override protected void onDestroy(){
        if(web!=null){
            web.removeCallbacks(timeout);web.removeCallbacks(check);web.stopLoading();((ViewGroup)web.getParent()).removeView(web);
            web.destroy();web=null;
        }
        palette.dispose();super.onDestroy();
    }
}