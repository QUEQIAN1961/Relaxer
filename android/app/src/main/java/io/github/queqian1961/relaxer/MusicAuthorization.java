package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.UUID;
import java.util.concurrent.*;

import static io.github.queqian1961.relaxer.MainActivity.*;

/** Platform-hosted authorization. The WebView session is discarded after verification or dismissal. */
final class MusicAuthorization {
    // This is the app's only WebView. Dismiss callbacks can arrive after a tab switch.
    private static int latestPage;
    private final int page=++latestPage;
    private final MainActivity a;
    private final ExecutorService workers;
    private final boolean wechat;
    private final String state=UUID.randomUUID().toString().replace("-","");
    private WebView web;
    private Dialog dialog;
    private TextView status;
    private Future<?> exchange;
    private boolean finished,bili;
    private static final String BILI_LOGIN="https://passport.bilibili.com/h5-app/passport/login?gourl=https%3A%2F%2Fm.bilibili.com%2F";

    MusicAuthorization(MainActivity a,ExecutorService workers,boolean wechat){
        this.a=a;this.workers=workers;this.wechat=wechat;
    }
    private boolean visible(){return page==latestPage && dialog!=null && dialog.isShowing() && !a.isFinishing();}

    // Keep the web sign-in separate from the verified, encrypted music account.
    private void clearWebSession(ValueCallback<Boolean> ready){
        WebStorage.getInstance().deleteAllData();
        CookieManager.getInstance().removeAllCookies(ready);
    }
    void showBilibili(Runnable refresh,Runnable nativeQr){
        bili=true;
        show(null,refresh,nativeQr);
    }
    void show(Runnable other,Runnable refresh,Runnable nativeQr){
        LinearLayout panel=a.sheetContent(bili?"哔哩哔哩 · 官方网页登录":"登录QQ音乐");
        boolean compact=a.availableDp()<500;
        LinearLayout modes=a.row();
        a.add(panel,modes,-1,42,0);a.margin(modes,16,0,16,6);
        if(bili){
            TextView site=a.label("passport.bilibili.com",14,MUTED,false);
            site.setGravity(Gravity.CENTER);a.add(modes,site,-1,40,0);
        }else for(int i=0;i<2;i++){
            boolean active=(i==1)==wechat;
            TextView option=a.label(i==0?"QQ登录":"微信登录",15,active?ACCENT:MUTED,true);
            option.setGravity(Gravity.CENTER);
            a.buttonBg(option,active?SELECTED:CLEAR,16);
            option.setSelected(active);
            if(!active)option.setOnClickListener(v->other.run());
            a.add(modes,option,0,40,1);
        }
        FrameLayout frame=new FrameLayout(a);
        frame.setBackground(a.rounded(WHITE,18));frame.setClipToOutline(true);
        a.add(panel,frame,-1,Math.max(106,Math.min(bili?600:440,a.availableDp()-(compact?188:226))),0);
        a.margin(frame,14,0,14,0);
        status=a.label("正在打开官方授权页…",13,INK,false);
        status.setSingleLine(false);status.setMaxLines(2);status.setGravity(Gravity.CENTER);
        a.add(panel,status,-1,compact?34:46,0);a.margin(status,12,0,12,0);
        LinearLayout controls=a.row();a.add(panel,controls,-1,42,0);a.margin(controls,16,0,16,0);
        TextView reload=a.label("重新加载",14,ACCENT,true);
        reload.setGravity(Gravity.CENTER);a.buttonBg(reload,SELECTED,18);
        reload.setOnClickListener(v->refresh.run());a.add(controls,reload,0,40,1);
        if(!wechat){
            TextView qr=a.label(bili?"返回扫码":"切换到独立二维码",14,INK,false);
            a.touchFeedback(qr,16);qr.setGravity(Gravity.CENTER);qr.setOnClickListener(v->nativeQr.run());
            a.add(controls,qr,0,40,1);
        }
        if(bili){
            TextView done=a.label("完成登录",14,ON_PRIMARY,true);
            done.setGravity(Gravity.CENTER);a.buttonBg(done,PRIMARY,18);
            done.setOnClickListener(v->checkBili(true));
            a.add(controls,done,0,40,1);
        }
        dialog=bili?a.presentEditor(panel,false):a.presentSheet();
        dialog.setOnDismissListener(d->{
            finished=true;
            if(exchange!=null)exchange.cancel(true);
            if(web!=null){
                web.stopLoading();frame.removeView(web);web.destroy();web=null;
                if(page==latestPage)clearWebSession(null);
            }
        });
        try{
            web=new WebView(a);
            WebSettings settings=web.getSettings();
            settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            // QQ's mobile page offers only an installed-app handoff. Request its desktop QR layout.
            if(!wechat && !bili)settings.setUserAgentString(settings.getUserAgentString()
                    .replaceFirst("\\(Linux;[^)]*\\)","(X11; Linux x86_64)").replace(" Mobile "," "));
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);
            settings.setBuiltInZoomControls(true);settings.setDisplayZoomControls(false);
            settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
            web.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
            web.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){
                    Uri url=request.getUrl();
                    if(bili)return !ScanLogin.biliPage(url,request.isForMainFrame());
                    if(callback(url))return true;
                    if(!"https".equals(url.getScheme()) || url.getUserInfo()!=null || url.getPort()!=-1 && url.getPort()!=443)return true;
                    String host=url.getHost();
                    if(host==null || !host.endsWith(".qq.com"))return true;
                    if(!request.isForMainFrame())return false;
                    return wechat?!host.equals("open.weixin.qq.com"):
                            !host.equals("graph.qq.com") && !host.endsWith(".ptlogin2.qq.com");
                }
                @Override public void onPageStarted(WebView view,String url,Bitmap icon){
                    if(bili){
                        if(!ScanLogin.biliPage(Uri.parse(url),true)){
                            view.stopLoading();fail("登录页跳转异常，请重新加载");
                        }
                    }else if(callback(Uri.parse(url)))view.stopLoading();
                }
                @Override public void onPageFinished(WebView view,String url){
                    if(bili){
                        if(!finished && visible() && ScanLogin.biliPage(Uri.parse(url),true))checkBili(false);
                        return;
                    }
                    if(!finished && visible())status.setText(wechat?"请用微信扫码确认，微信与QQ可能对应不同歌单":"请用手机QQ扫码并完成网页授权，也可切换微信登录");
                }
                @Override public void onReceivedHttpError(WebView view,WebResourceRequest req,WebResourceResponse response){
                    if(!finished && req.isForMainFrame())fail("授权页暂不可用（HTTP "+response.getStatusCode()+"），请稍后重试");
                }
                @Override public void onReceivedError(WebView view,WebResourceRequest req,WebResourceError error){
                    if(!finished && req.isForMainFrame())fail("授权页加载失败，请检查网络后重新加载");
                }
            });
            frame.addView(web,new FrameLayout.LayoutParams(-1,-1));
            clearWebSession(ignored->{
                if(!finished && visible() && web!=null)web.loadUrl(bili?BILI_LOGIN:ScanLogin.authorizationUrl(wechat,state));
            });
        }catch(RuntimeException unavailable){fail("系统无法打开授权页，请更新 Android System WebView");}
    }
    private void checkBili(boolean manual){
        if(!visible() || finished || web==null || exchange!=null)return;
        // Only the Bilibili API's own session is needed. Never read page content or form inputs.
        String session=ScanLogin.biliSession(CookieManager.getInstance().getCookie(Bilibili.API));
        if(session==null){
            status.setText(manual?"尚未收到登录确认，请先在官方页面完成登录":"在官方页面登录后，点下方「完成登录」");
            return;
        }
        status.setText("正在验证哔哩哔哩账号…");
        exchange=workers.submit(()->{
            try{
                MusicAccount account=new MusicAccount(MusicPlatform.BILIBILI,session,"0","",0).verified();
                if(account==null)throw new java.io.IOException();
                String sealed=account.seal();
                a.runOnUiThread(()->{
                    if(!visible() || finished)return;
                    finished=true;
                    MusicAccount.accept(account,sealed);dialog.dismiss();
                    if(a.platform()==MusicPlatform.BILIBILI)a.platformChanged(false);
                    else a.platforms().select(MusicPlatform.BILIBILI);
                    a.notice("哔哩哔哩登录成功");
                });
            }catch(Exception error){
                a.runOnUiThread(()->{
                    if(!visible() || finished)return;
                    exchange=null;status.setText("账号尚未验证通过，请确认登录后重试");
                });
            }
        });
    }
    private void fail(String text){
        if(!visible())return;
        finished=true;status.setText(text);
        if(web!=null)web.setVisibility(View.INVISIBLE);
    }
    private boolean callback(Uri url){
        if(finished || !visible())return true;
        if(!"y.qq.com".equalsIgnoreCase(url.getHost()) || !"/portal/wx_redirect.html".equals(url.getPath()))return false;
        final String code;
        try{code=ScanLogin.grantCode(url.toString(),state);}
        catch(ScanLogin.Failure invalid){fail(invalid.getMessage());return true;}
        finished=true;web.setVisibility(View.INVISIBLE);
        status.setText("正在验证QQ音乐账号…");
        exchange=workers.submit(()->{
            try{
                ScanLogin scan=new ScanLogin(MusicPlatform.QQ,a);
                scan.finishWeb(code,wechat);
                MusicAccount account=scan.withRetry(scan::verify,"QQ音乐账号验证失败，请检查网络后重试");
                String sealed=account.seal();
                a.runOnUiThread(()->{
                    if(!visible())return;
                    MusicAccount.accept(account,sealed);dialog.dismiss();
                    if(a.platform()==MusicPlatform.QQ)a.platformChanged(false);else a.platforms().select(MusicPlatform.QQ);
                    a.notice("QQ音乐登录成功");
                });
            }catch(InterruptedException canceled){Thread.currentThread().interrupt();}
            catch(ScanLogin.Failure error){a.runOnUiThread(()->fail(error.getMessage()));}
            catch(Exception error){a.runOnUiThread(()->fail("QQ音乐账号无法安全保存，请重试"));}
        });
        return true;
    }
}
