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
                getResources().getConfiguration(),MusicPlatform.KUGOU);
        palette.systemBars(getWindow());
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
        destination=hash!=null && hash.matches("[0-9a-fA-F]{32}")?MusicPlatform.KUGOU.link(0,hash):account?PROFILE:null;
        TextView title=label(destination==null?"酷狗音乐登录":account?"酷狗个人账号":"酷狗音乐",21,INK);title.getPaint().setFakeBoldText(true);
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
        TextView action=button(destination==null?"已确认，检查登录":"返回Relaxer",true,v->{
            if(destination!=null)finish();else if(failed)load();else inspect(true);
        });
        bar.addView(action,new LinearLayout.LayoutParams(0,-1,2));
        root.addView(bar,-1,dp(46));
        setContentView(root);
        if(getIntent().getBooleanExtra("logout",false)){
            bar.setVisibility(View.GONE);
            status.setText("正在退出酷狗账号…");
            if(Build.VERSION.SDK_INT<28){
                // Android 8 has no per-process WebView data directory. Sign out only on Kugou.
                destination="https://www.kugou.com/newuc/login/outlogin";
            }else{
                clearKugouBrowser();return;
            }
        }
        startBrowser(frame,domain);
    }
    private void clearKugouBrowser(){
        WebStorage.getInstance().deleteAllData();
        CookieManager.getInstance().removeAllCookies(done->{
            CookieManager.getInstance().flush();
            setResult(RESULT_OK,new Intent().putExtra("logout",true));finish();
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
                revision++;opened=false;w.removeCallbacks(check);domain.setText(Uri.parse(url).getHost());
            }
            @Override public void onPageFinished(WebView w,String url){
                if(web!=w || failed || url==null || !url.equals(w.getUrl()) || isFinishing())return;
                if(!checking && (destination!=null || url.startsWith("https://www.kugou.com/")))w.removeCallbacks(timeout);
                if(destination!=null){
                    if(getIntent().getBooleanExtra("logout",false)){
                        setResult(RESULT_OK,new Intent().putExtra("logout",true));finish();return;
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
        // Keep the provider's unmodified desktop dialog at the centre of the phone.
        frame.addView(web,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        if(destination==null)frame.addOnLayoutChangeListener((v,l,t,r,b,pl,pt,pr,pb)->{
            if(web==null || (r-l==pr-pl && b-t==pb-pt))return;
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)web.getLayoutParams();
            lp.width=Math.max(r-l,Math.min((r-l)*2,(b-t)*2));
            web.setLayoutParams(lp);
        });
        load();
    }
    private final Runnable timeout=()->error(checking?"账号检查超时，请刷新重试":"酷狗网页加载超时，请刷新");
    private final Runnable check=()->inspect(false);
    private void error(String message){
        if(web==null || isFinishing())return;
        revision++;failed=true;checking=false;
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
        status.setText("正在打开酷狗官方网页…");
        web.stopLoading();web.postDelayed(timeout,20000);
        web.loadUrl(destination==null?HOME:destination);
    }
    private void verify(){
        checking=true;web.removeCallbacks(check);web.removeCallbacks(timeout);
        status.setText("正在检查酷狗账号…");web.postDelayed(timeout,12000);
        web.loadUrl(PROFILE);
    }
    private void inspect(boolean manual){
        if(web==null || checking || failed || isFinishing())return;
        web.removeCallbacks(check);
        if(!manual && ++polls>220){status.setText("登录等待超时，请刷新二维码");return;}
        int current=++revision;
        web.evaluateJavascript("(function(){if(location.origin!=='https://www.kugou.com')return '';"+
                "var b=document.querySelector('._userinfoBox'),l=document.querySelector('._login');"+
                "var n=b&&b.querySelector('.cmhead1_sp1'),a=b&&b.querySelector('img');"+
                "if(b&&b.offsetWidth&&b.querySelector('._logout')&&n&&n.innerText.trim())"+
                "return [n.innerText.trim().slice(0,48),a?a.src:''];"+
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
                opened=true;status.setText("请用酷狗音乐App扫码确认，登录后自动返回");
            }else if(manual){
                status.setText("尚未收到确认，请用酷狗音乐App扫码");
            }else if(!opened && polls==8){
                web.getLayoutParams().width=-1;web.requestLayout();
                status.setText("请点酷狗网页右上方的登录");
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