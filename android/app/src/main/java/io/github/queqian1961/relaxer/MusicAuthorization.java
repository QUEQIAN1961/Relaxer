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

/** QQ Connect and WeChat render their own consent UI. Only the matching music callback is accepted. */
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
    private boolean finished;

    MusicAuthorization(MainActivity a,ExecutorService workers,boolean wechat){
        this.a=a;this.workers=workers;this.wechat=wechat;
    }
    private boolean visible(){return page==latestPage && dialog!=null && dialog.isShowing() && !a.isFinishing();}

    // Keep the web sign-in separate from the verified, encrypted music account.
    private void clearWebSession(ValueCallback<Boolean> ready){
        WebStorage.getInstance().deleteAllData();
        CookieManager.getInstance().removeAllCookies(ready);
    }
    void show(Runnable other,Runnable refresh,Runnable nativeQr){
        LinearLayout panel=a.sheetContent("登录QQ音乐");
        boolean compact=a.availableDp()<500;
        LinearLayout modes=a.row();
        a.add(panel,modes,-1,42,0);a.margin(modes,16,0,16,6);
        for(int i=0;i<2;i++){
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
        a.add(panel,frame,-1,Math.max(106,Math.min(440,a.availableDp()-(compact?188:226))),0);
        a.margin(frame,14,0,14,0);
        status=a.label("正在打开官方授权页…",13,INK,false);
        status.setSingleLine(false);status.setMaxLines(2);status.setGravity(Gravity.CENTER);
        a.add(panel,status,-1,compact?34:46,0);a.margin(status,12,0,12,0);
        LinearLayout controls=a.row();a.add(panel,controls,-1,42,0);a.margin(controls,16,0,16,0);
        TextView reload=a.label("重新加载",14,ACCENT,true);
        reload.setGravity(Gravity.CENTER);a.buttonBg(reload,SELECTED,18);
        reload.setOnClickListener(v->refresh.run());a.add(controls,reload,0,40,1);
        if(!wechat){
            TextView qr=a.label("切换到独立二维码",14,INK,false);
            qr.setGravity(Gravity.CENTER);qr.setOnClickListener(v->nativeQr.run());
            a.add(controls,qr,0,40,1);
        }
        dialog=a.presentSheet();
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
            if(!wechat)settings.setUserAgentString(settings.getUserAgentString()
                    .replaceFirst("\\(Linux;[^)]*\\)","(X11; Linux x86_64)").replace(" Mobile "," "));
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);
            settings.setBuiltInZoomControls(true);settings.setDisplayZoomControls(false);
            settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
            web.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
            web.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){
                    Uri url=request.getUrl();
                    if(callback(url))return true;
                    if(!"https".equals(url.getScheme()) || url.getUserInfo()!=null || url.getPort()!=-1 && url.getPort()!=443)return true;
                    String host=url.getHost();
                    if(host==null || !host.endsWith(".qq.com"))return true;
                    if(!request.isForMainFrame())return false;
                    return wechat?!host.equals("open.weixin.qq.com"):
                            !host.equals("graph.qq.com") && !host.endsWith(".ptlogin2.qq.com");
                }
                @Override public void onPageStarted(WebView view,String url,Bitmap icon){
                    if(callback(Uri.parse(url)))view.stopLoading();
                }
                @Override public void onPageFinished(WebView view,String url){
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
                if(!finished && visible() && web!=null)web.loadUrl(ScanLogin.authorizationUrl(wechat,state));
            });
        }catch(RuntimeException unavailable){fail("系统无法打开授权页，请更新 Android System WebView");}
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
