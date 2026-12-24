package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.inputmethod.EditorInfo;
import android.text.InputFilter;
import android.text.InputType;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

import static io.github.queqian1961.relaxer.MainActivity.*;

/** Common platform controls for the home bar, discovery, search and the drawer. */
final class PlatformPanel {
    private static final int FILL=-1,WRAP=-2;
    private final MainActivity a;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService workers=Executors.newFixedThreadPool(2);
    private final List<ImageButton> icons=new ArrayList<>();
    private MusicPlatform selected;
    private boolean closed;

    PlatformPanel(MainActivity a){
        this.a=a;
        MusicAccount.init(a);AppleMusic.init(a);
        if(AppleMusic.catalog==null)AppleMusic.catalog=new AppleCatalog(a);
        selected=MusicPlatform.read(a.getSharedPreferences("catalog",0).getString("source",""));
    }
    MusicPlatform current(){return selected;}
    int icon(MusicPlatform p){
        switch(p){
            case BILIBILI:return R.drawable.bilibili;
            case KUGOU:return R.drawable.kugou;
            case QISHUI:return R.drawable.qishui;
            case APPLE:return a.sound().getBoolean("appleRed",false)?R.drawable.apple_red:R.drawable.apple;
            case QQ:return R.drawable.qq;
            default:return R.drawable.netease;
        }
    }
    private static final int ALL=(1<<MusicPlatform.values().length)-1;
    List<MusicPlatform> order(){
        List<MusicPlatform> result=new ArrayList<>();
        for(String name:a.sound().getString("platformOrder","").split(",")){
            for(MusicPlatform p:MusicPlatform.values())
                if(p.name().equals(name) && !result.contains(p))result.add(p);
        }
        for(MusicPlatform p:MusicPlatform.values())if(!result.contains(p))result.add(p);
        return result;
    }
    boolean included(MusicPlatform p){
        return (a.sound().getInt("quickPlatforms",ALL)&(1<<p.ordinal()))!=0;
    }
    void configure(List<MusicPlatform> order,MusicPlatform toggle){
        StringJoiner list=new StringJoiner(",");
        for(MusicPlatform p:order)list.add(p.name());
        int mask=a.sound().getInt("quickPlatforms",ALL);
        if(toggle!=null)mask^=1<<toggle.ordinal();
        a.sound().edit().putString("platformOrder",list.toString()).putInt("quickPlatforms",mask).apply();
        for(ImageButton button:icons)update(button);
    }
    MusicPlatform nextPlatform(){
        List<MusicPlatform> cycle=order();
        cycle.removeIf(p->!included(p));
        if(cycle.isEmpty())return null;
        MusicPlatform next=cycle.get((cycle.indexOf(selected)+1)%cycle.size());
        return next==selected?null:next;
    }
    private void update(ImageButton v){
        boolean fusion=FusionSearch.on(a.sound());
        if(fusion){
            int side=a.dp(28);
            android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(side,side,android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas=new android.graphics.Canvas(bitmap);
            android.graphics.Path clip=new android.graphics.Path();clip.addCircle(side/2f,side/2f,side/2f,android.graphics.Path.Direction.CW);
            canvas.clipPath(clip);android.graphics.drawable.Drawable logo=a.getDrawable(R.drawable.relaxer);
            logo.setBounds(0,0,side,side);logo.draw(canvas);v.setImageBitmap(bitmap);
        }else v.setImageResource(icon(selected));
        MusicPlatform next=nextPlatform();
        String hint=next==null?"点按选择平台":"长按切换到"+next.title;
        v.setContentDescription((fusion?UiText.t("融合搜索，"):"")+UiText.t("音乐平台，当前")+selected.title+"，"+hint);
        v.setTooltipText(hint);
    }
    ImageButton button(){
        ImageButton v=a.icon(icon(selected),"音乐平台",view->show());
        a.palette.icon(v,null);a.pad(v,11,11);update(v);
        v.setOnLongClickListener(view->{
            MusicPlatform next=nextPlatform();
            if(next!=null)select(next);else a.notice("可在「云端与标记」中调整长按切换");
            return true;
        });
        icons.add(v);return v;
    }
    void refreshIcons(){for(ImageButton icon:icons)update(icon);}
    void select(MusicPlatform p){
        if(selected==p)return;
        selected=p;
        a.getSharedPreferences("catalog",0).edit().putString("source",p.name()).apply();
        for(ImageButton button:icons){update(button);if(button.isShown())a.bounce(button);}
        a.platformChanged(true);
        a.notice("已切换到"+p.title);
    }
    private boolean alive(Dialog dialog){return !closed && dialog.isShowing() && !a.isFinishing();}
    void show(){
        a.catalog().cancelSelection();
        LinearLayout panel=a.sheetContent("音乐平台");
        LinearLayout rows=a.column();
        ScrollView scroll=new PressFeedback.Scroll(a);scroll.addView(rows);
        boolean compact=a.availableDp()<318;
        a.add(panel,scroll,FILL,Math.min(compact?160:MusicPlatform.values().length*80+42,Math.max(96,a.availableDp()-116)),0);
        for(MusicPlatform p:MusicPlatform.values()){
            boolean on=p==selected;
            LinearLayout row=a.row();a.buttonBg(row,on?SELECTED:SOFT,18);
            row.setSelected(on);a.pad(row,12,0);a.add(rows,row,FILL,72,0);a.margin(row,14,4,14,4);
            ImageView icon=new ImageView(a);icon.setImageResource(icon(p));a.add(row,icon,34,34,0);
            LinearLayout info=a.column();
            a.add(info,a.label(p.title,16,INK,true),FILL,26,0);
            TextView status=a.label(on?"当前使用":"点击切换",13,on?ACCENT:MUTED,false);
            a.add(info,status,FILL,21,0);a.add(row,info,0,WRAP,1);a.margin(info,11,0,5,0);
            boolean saved=MusicAccount.saved(p);
            boolean browser=p==MusicPlatform.KUGOU && kugouAccount();
            if(browser)status.setText(a.sound().getString("kugou.web.name",UiText.t("酷狗网页账号")));
            boolean official=p==MusicPlatform.QISHUI || p==MusicPlatform.APPLE;
            if(p==MusicPlatform.APPLE)status.setText(AppleMusic.regionName()+(AppleSession.enabled()?" · 已连接":" · 公开试听"));
            else if(official)status.setText(on?"当前使用 · 公开曲库":UiText.t("公开曲库"));
            TextView login=a.label(official?"选项":browser?"同步":saved?"账号":"登录",14,on?ACCENT:INK,true);
            login.setGravity(Gravity.CENTER);a.buttonBg(login,on?EMPHASIS:RAISED,22);
            login.setContentDescription(browser?UiText.t("扫码同步酷狗歌单"):p==MusicPlatform.KUGOU && !saved?UiText.t("酷狗音乐扫码登录"):official?p.title+UiText.t("使用选项"):(saved?UiText.t("管理"):UiText.t("登录"))+p.title+(saved?UiText.t("账号"):""));
            a.add(row,login,64,44,0);
            row.setOnClickListener(v->{a.dismissSheet();select(p);});
            login.setOnClickListener(v->{if(saved)manage(p);else login(p);});
            if(saved){
                workers.execute(()->{
                    MusicAccount account=MusicAccount.current(p);
                    ui.post(()->{
                        if(!closed && status.isAttachedToWindow() && account!=null)
                            status.setText((on?"当前 · ":"")+(account.name.isEmpty()?UiText.t("已保存账号"):account.name));
                    });
                });
            }
        }
        TextView hint=a.label(nextPlatform()==null?"在「云端与标记」中调整长按切换":"长按顶部图标，切换到"+nextPlatform().title,13,MUTED,false);
        hint.setGravity(Gravity.CENTER);
        if(!compact)a.add(rows,hint,FILL,42,0);
        a.presentSheet();
    }
    void unavailable(Track track){
        MusicPlatform p=track.platform;
        LinearLayout panel=a.sheetContent(track.title);
        TextView note=a.label(p.title+"暂未提供这首歌的完整音源",14,MUTED,false);
        note.setSingleLine(false);note.setMaxLines(2);
        a.add(panel,note,FILL,44,0);a.margin(note,22,0,18,0);
        boolean saved=MusicAccount.saved(p);
        boolean browser=p==MusicPlatform.KUGOU && kugouAccount();
        a.option(panel,icon(p),p==MusicPlatform.APPLE?"Apple Music 选项":p==MusicPlatform.QISHUI?"汽水音乐使用选项":saved || browser?"查看"+p.title+"账号":"登录"+p.title,()->{
            if(browser)kugouMenu();else if(saved)manage(p);else login(p);
        });
        a.option(panel,R.drawable.external,"在"+p.title+"中打开",()->a.catalog().openSong(track));
        a.presentSheet();
    }
    private void manage(MusicPlatform p){
        LinearLayout panel=a.sheetContent(p.title+"账号");
        TextView state=a.label("正在验证登录状态…",14,MUTED,false);
        a.add(panel,state,FILL,40,0);a.margin(state,22,0,16,0);
        a.option(panel,R.drawable.playlists,"我的云端歌单",()->mine(p));
        if(p==MusicPlatform.KUGOU)a.option(panel,R.drawable.playlists,"导入桌面歌单",a::importKugouList);
        a.option(panel,R.drawable.refresh,"重新登录",()->login(p));
        a.option(panel,R.drawable.close,"退出登录",()->a.confirm("退出"+p.title+"？",
                "清除此设备上的登录信息和该平台的在线播放队列。其他平台账号和本地歌单会保留。","退出登录",()->{
                    MusicAccount.forget(p);
                    a.catalog().clearAccountCache(p);
                    if(a.player()!=null)a.player().signedOut(p);
                    if(selected==p)a.platformChanged(false);
                    a.notice("已退出"+p.title);
                }));
        Dialog dialog=a.presentSheet();
        Future<?> check=workers.submit(()->{
            try{
                MusicAccount account=MusicAccount.current(p);
                MusicAccount valid=account==null?null:account.verified();
                ui.post(()->{
                    if(!alive(dialog))return;
                    state.setText(valid==null?UiText.t("会话已失效，请重新登录"):valid.name.isEmpty()?UiText.t("已登录"):"已登录 · "+valid.name);
                });
            }catch(Exception error){ui.post(()->{if(alive(dialog))state.setText(UiText.t("暂时无法验证，请检查网络"));});}
        });
        dialog.setOnDismissListener(d->check.cancel(true));
    }
    private void mine(MusicPlatform p){
        LinearLayout panel=a.sheetContent(p.title+" · 我的歌单");
        ScrollView scroll=new PressFeedback.Scroll(a);LinearLayout items=a.column();scroll.addView(items);
        a.add(panel,scroll,FILL,Math.min(410,Math.max(110,a.availableDp()-132)),0);
        TextView hint=a.label("正在读取歌单…",15,MUTED,false);
        hint.setGravity(Gravity.CENTER);a.add(items,hint,FILL,80,0);
        Dialog dialog=a.presentSheet();
        Future<?> task=workers.submit(()->{
            try{
                MusicAccount account=MusicAccount.current(p);
                if(account==null)throw new IllegalStateException();
                List<CloudMusic.Playlist> lists=CloudMusic.mine(account);
                ui.post(()->{
                    if(!alive(dialog))return;
                    if(lists.isEmpty()){hint.setText(UiText.t("账号下暂时没有可用的歌单"));return;}
                    items.removeAllViews();
                    for(CloudMusic.Playlist list:lists)a.option(items,R.drawable.playlists,list.name,()->a.openCollection(list));
                });
            }catch(Exception error){ui.post(()->{
                if(alive(dialog)){hint.setText(UiText.t("读取失败，点此检查账号或重新登录"));hint.setOnClickListener(v->manage(p));}
            });}
        });
        dialog.setOnDismissListener(d->task.cancel(true));
    }
    // Never put a desktop QR, an in-app browser or a cookie bridge in this sheet.
    private Dialog qishuiSheet;
    boolean qishuiVisible(){return qishuiSheet!=null && alive(qishuiSheet);}
    void qishuiOptions(){
        LinearLayout panel=a.sheetContent("汽水音乐");
        TextView note=a.label(QishuiClient.NOTICE,14,MUTED,false);
        note.setSingleLine(false);note.setLineSpacing(a.dp(3),1);
        a.pad(note,22,4);a.add(panel,note,FILL,WRAP,0);
        Intent app=a.getPackageManager().getLaunchIntentForPackage(QishuiClient.OFFICIAL_APP);
        a.option(panel,R.drawable.external,app!=null?"打开汽水音乐 App":"打开汽水音乐官网",()->{
            if(app!=null){
                try{a.startActivity(app);return;}
                catch(ActivityNotFoundException|SecurityException unavailable){/* uninstalled while open */}
            }
            try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(QishuiClient.OFFICIAL_SITE))
                    .addCategory(Intent.CATEGORY_BROWSABLE));}
            catch(ActivityNotFoundException|SecurityException unavailable){a.notice("请在浏览器打开 qishui.douyin.com");}
        });
        a.option(panel,R.drawable.playlists,"打开公开歌单或歌曲链接",this::qishuiShare);
        a.option(panel,R.drawable.playlists,"从桌面文件导入歌单",a::importQishuiList);
        a.option(panel,R.drawable.qishui,"使用汽水公开曲库",()->select(MusicPlatform.QISHUI));
        qishuiSheet=a.presentSheet();
        qishuiSheet.setOnDismissListener(dialog->{if(dialog==qishuiSheet)qishuiSheet=null;});
    }
    private void qishuiShare(){
        LinearLayout panel=a.sheetContent("打开汽水分享链接");
        EditText input=new EditText(a);a.styleInput(input);a.palette.input(input);
        input.setHint(UiText.t("粘贴汽水音乐的公开分享链接"));input.setTextSize(15);
        input.setSingleLine();input.setBackground(a.searchField());a.pad(input,14,0);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8192)});
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        input.setImeOptions(EditorInfo.IME_ACTION_GO|EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);input.setSaveEnabled(false);
        a.add(panel,input,FILL,48,0);a.margin(input,14,6,14,4);
        TextView open=a.label("查看",15,ON_PRIMARY,true);open.setGravity(Gravity.CENTER);
        a.buttonBg(open,PRIMARY,24);a.add(panel,open,FILL,46,0);a.margin(open,14,8,14,2);
        open.setOnClickListener(v->{
            MusicShare share=MusicShare.parse(input.getText().toString());
            if(share==null || share.provider!=MusicPlatform.QISHUI){
                input.setError("请粘贴汽水音乐的公开歌单或歌曲链接");return;
            }
            a.dismissSheet();a.acceptShare(share);
        });
        input.setOnEditorActionListener((v,id,key)->{
            if(key==null || key.getAction()==KeyEvent.ACTION_DOWN)open.performClick();
            return true;
        });
        a.presentEditor(panel);a.focusSearch(input);
    }
    private void appleOptions(){
        MusicPlatform p=MusicPlatform.APPLE;
        LinearLayout body=a.sheetContent("Apple Music");
        boolean connected=AppleSession.enabled();
        a.add(body,a.label(connected?"已连接 · 播放权限由 Apple Music 确认":"未登录时仅提供公开试听",14,MUTED,false),FILL,44,0);
        a.option(body,icon(p),"使用 Apple Music",()->select(p));
        a.option(body,R.drawable.external,connected?"管理 Apple Music 账号":"登录 Apple Music",()->AppleSession.login(a));
        if(connected)a.option(body,R.drawable.close,"断开 Relaxer 连接",()->{
            AppleMusic.authorized=false;
            a.sound().edit().putBoolean("appleAuthorized",false).apply();
            if(selected==p)a.platformChanged(true);else a.catalog().fusionChanged();
            a.notice("已切回公开试听。退出 Apple 账号请前往官方页面");
        });
        a.option(body,icon(p),"曲库地区 · "+AppleMusic.regionName(),()->{
            LinearLayout areas=a.sheetContent("曲库地区");
            for(int i=0;i<AppleMusic.MARKETS.length;i++){
                String market=AppleMusic.MARKETS[i];
                a.option(areas,icon(p),AppleMusic.NAMES[i]+(AppleMusic.region.equals(market)?"  ✓":""),()->{
                    if(market.equals(AppleMusic.region))return;
                    AppleMusic.region=market;a.sound().edit().putString("appleRegion",market).apply();
                    if(selected==p)a.platformChanged(true);else a.catalog().fusionChanged();
                });
            }
            a.presentSheet();
        });
        a.option(body,R.drawable.external,"打开 Apple Music",()->a.visit(AppleSession.home()));
        boolean red=a.sound().getBoolean("appleRed",false);
        a.option(body,red?R.drawable.apple:R.drawable.apple_red,red?"切换黑白图标":"切换经典红色图标",()->{
            a.sound().edit().putBoolean("appleRed",!red).apply();refreshIcons();
        });
        a.presentSheet();
    }
    void login(MusicPlatform p){
        if(p==MusicPlatform.APPLE){appleOptions();return;}
        if(p==MusicPlatform.QISHUI){qishuiOptions();return;}
        if(p==MusicPlatform.QQ){webLogin(false);return;}
        qrLogin(p);
    }
    boolean hasProfile(){
        return MusicAccount.saved(selected) || selected==MusicPlatform.KUGOU && kugouAccount();
    }
    boolean kugouAccount(){return !MusicAccount.saved(MusicPlatform.KUGOU) && a.sound().contains("kugou.web.name");}
    void kugouWeb(String mode,String hash){
        a.dismissSheet();
        a.startActivityForResult(new android.content.Intent(a,KugouWeb.class)
                .putExtra("account",mode.equals("account")).putExtra("logout",mode.equals("logout") || mode.equals("again"))
                .putExtra("again",mode.equals("again")).putExtra("motion",a.fullMotion())
                .putExtra("song",hash).putExtra("mode",a.sound().getString("appearance","")),KugouWeb.REQUEST);
    }
    void kugouResult(android.content.Intent result){
        boolean expired=result.getBooleanExtra("expired",false);
        if(expired || result.getBooleanExtra("logout",false)){
            a.sound().edit().remove("kugou.web.name").remove("kugou.web.avatar").apply();
            if(selected==MusicPlatform.KUGOU)a.platformChanged(false);
            if(expired){a.notice("酷狗网页版登录已过期，请重新扫码");login(MusicPlatform.KUGOU);}
            else if(result.getBooleanExtra("again",false))login(MusicPlatform.KUGOU);
            else a.notice("已退出酷狗网页版");
            return;
        }
        if(!result.hasExtra("name"))return;
        String name=result.getStringExtra("name");
        if(name==null || name.trim().isEmpty())return;
        a.sound().edit().putString("kugou.web.name",name)
                .putString("kugou.web.avatar",result.getStringExtra("avatar")).apply();
        if(selected==MusicPlatform.KUGOU)a.platformChanged(false);else select(MusicPlatform.KUGOU);
        a.notice("酷狗网页版已登录 · "+name);
    }
    void kugouMenu(){
        LinearLayout panel=a.sheetContent(a.sound().getString("kugou.web.name","酷狗音乐"));
        TextView info=a.label("扫码登录后可查看酷狗自建和收藏歌单。",14,MUTED,false);
        a.pad(info,22,0);a.add(panel,info,FILL,40,0);
        if(selected==MusicPlatform.KUGOU && !a.catalog().atProfile())
            a.option(panel,R.drawable.playlists,"我的酷狗歌单",a::openProfile);
        a.option(panel,R.drawable.playlists,"导入桌面歌单",a::importKugouList);
        a.option(panel,R.drawable.kugou,"查看酷狗网页账号",()->kugouWeb("account",""));
        a.option(panel,R.drawable.refresh,"扫码同步云端歌单",()->login(MusicPlatform.KUGOU));
        a.option(panel,R.drawable.close,"退出登录",()->kugouWeb("logout",""));
        a.presentSheet();
    }
    private void webLogin(boolean wechat){
        new MusicAuthorization(a,workers,wechat).show(()->webLogin(!wechat),()->webLogin(wechat),
                ()->qrLogin(MusicPlatform.QQ));
    }
    private void biliWeb(){
        new MusicAuthorization(a,workers,false).showBilibili(this::biliWeb,()->qrLogin(MusicPlatform.BILIBILI));
    }
    // Keep a live challenge across rotation only. Never persist QR codes or the Activity.
    static final class MusicScan {
        final ScanLogin login;
        MusicScan(MusicPlatform p){login=new ScanLogin(p,null);}
        Bitmap code;
        long expires;
        boolean scanned;
        volatile boolean finished;
        synchronized Bitmap start()throws Exception{
            if(code==null){code=login.start();expires=SystemClock.elapsedRealtime()+150000;}
            return code;
        }
    }
    private MusicScan currentScan;
    private Dialog currentDialog;
    MusicScan activeScan(){
        return currentScan!=null && !currentScan.finished && alive(currentDialog)?currentScan:null;
    }
    void resumeScan(MusicScan scan){qrLogin(scan.login.platform,scan);}
    private void qrLogin(MusicPlatform p){
        qrLogin(p,p.additional()?new MusicScan(p):null);
    }
    private void qrLogin(MusicPlatform p,MusicScan pending){
        if(p==MusicPlatform.APPLE){appleOptions();return;}
        if(p==MusicPlatform.QISHUI){qishuiOptions();return;}
        LinearLayout panel=a.sheetContent("登录"+p.title);
        boolean wide=a.landscape();
        int size=Math.max(124,Math.min(wide?178:212,a.availableDp()-(wide?120:245)));
        LinearLayout body=wide?a.row():a.column();body.setGravity(Gravity.CENTER);
        a.add(panel,body,FILL,WRAP,0);a.margin(body,12,6,12,4);
        ImageView image=new ImageView(a);image.setBackground(a.rounded(WHITE,18));a.pad(image,10,10);
        image.setContentDescription(p.title+UiText.t("登录二维码"));a.add(body,image,size,size,0);image.setVisibility(View.INVISIBLE);
        LinearLayout detail=a.column();detail.setGravity(Gravity.CENTER);
        a.add(body,detail,wide?0:FILL,WRAP,wide?1:0);
        TextView status=a.label("正在获取登录二维码…",15,INK,true);
        status.setSingleLine(false);status.setGravity(Gravity.CENTER);a.add(detail,status,FILL,58,0);
        String notice=p==MusicPlatform.NETEASE?"可能显示电脑端登录，仅确认本人发起的请求\n":"";
        String guide=p==MusicPlatform.BILIBILI?"扫码提示签名不正确时，可用下方官方网页登录":"同一台手机可截图后从扫一扫的相册识别";
        TextView note=a.label(notice+guide+"\n请勿分享登录二维码",13,MUTED,false);
        note.setGravity(Gravity.CENTER);note.setSingleLine(false);
        a.add(detail,note,FILL,WRAP,0);
        TextView retry=a.label("刷新二维码",15,ACCENT,true);retry.setGravity(Gravity.CENTER);a.buttonBg(retry,SELECTED,22);
        if(p==MusicPlatform.QQ || p==MusicPlatform.BILIBILI){
            LinearLayout actions=a.row();
            a.add(detail,actions,FILL,44,0);a.margin(actions,0,10,0,0);
            a.add(actions,retry,0,44,1);
            TextView official=a.label(p==MusicPlatform.BILIBILI?"官方网页登录":"返回官方登录",14,INK,true);
            official.setGravity(Gravity.CENTER);a.buttonBg(official,RAISED,22);
            official.setOnClickListener(v->{if(p==MusicPlatform.BILIBILI)biliWeb();else webLogin(false);});
            a.add(actions,official,0,44,1);a.margin(official,8,0,0,0);
        }else{
            a.add(detail,retry,130,44,0);a.margin(retry,0,10,0,0);
        }
        // Allow a single phone to use the provider's album scanner. Never save an image automatically.
        Dialog dialog=a.presentSheet();
        if(pending!=null){currentScan=pending;currentDialog=dialog;}
        Future<?> task=workers.submit(()->{
            try{
                ScanLogin scan=pending!=null?pending.login:new ScanLogin(p,a);
                Bitmap bitmap=pending!=null?pending.start():p==MusicPlatform.QQ?scan.withRetry(scan::start,"无法获取QQ二维码，请检查网络后刷新"):scan.start();
                String waiting="请用"+(p==MusicPlatform.QQ?"手机QQ":p.title+"App")+"扫码并确认";
                ui.post(()->{
                    if(!alive(dialog))return;
                    image.setImageBitmap(bitmap);image.setVisibility(View.VISIBLE);
                    status.setText(pending!=null && pending.scanned?UiText.t("已扫码，请在手机上确认"):waiting);
                });
                long expires=pending!=null?pending.expires:SystemClock.elapsedRealtime()+150000;
                boolean scanned=pending!=null && pending.scanned;
                while(SystemClock.elapsedRealtime()<expires){
                    Thread.sleep(1900);
                    if(SystemClock.elapsedRealtime()>=expires)break;
                    ScanLogin.State result=scan.waitForStatus(expires,()->ui.post(()->{
                        if(alive(dialog))status.setText(UiText.t("网络暂时中断，正在重连，请勿刷新"));
                    }));
                    if(result==ScanLogin.State.EXPIRED)break;
                    if(result==ScanLogin.State.CANCELED){end(dialog,image,status,"登录已取消，可刷新重试");return;}
                    if(result==ScanLogin.State.SCANNED || result==ScanLogin.State.WAIT){
                        scanned|=result==ScanLogin.State.SCANNED;
                        if(pending!=null)pending.scanned=scanned;
                        String text=scanned?"已扫码，请在手机上确认":waiting;
                        ui.post(()->{if(alive(dialog) && !text.contentEquals(status.getText()))status.setText(text);});
                        continue;
                    }
                    if(p==MusicPlatform.QQ){
                        ui.post(()->{if(alive(dialog))status.setText(UiText.t("已确认，正在登录QQ音乐…"));});
                        scan.finishQQ();
                    }
                    ui.post(()->{if(alive(dialog))status.setText(UiText.t("正在验证音乐账号…"));});
                    MusicAccount account=scan.withRetry(scan::verify,"已确认扫码，但无法读取账号，请检查网络后重试");
                    String encrypted;
                    try{encrypted=account.seal();}
                    catch(Exception error){throw new ScanLogin.Failure("账号已验证，但本机无法安全保存登录信息");}
                    ui.post(()->{
                        if(!alive(dialog))return;
                        MusicAccount.accept(account,encrypted);
                        if(p==MusicPlatform.KUGOU)a.sound().edit().remove("kugou.web.name").remove("kugou.web.avatar").apply();
                        dialog.dismiss();
                        if(p==selected)a.platformChanged(false);else select(p);
                        a.notice(p.title+"登录成功"+(account.name.isEmpty()?"":" · "+account.name));
                    });
                    return;
                }
                end(dialog,image,status,"二维码已过期，请刷新");
            }catch(InterruptedException stopped){Thread.currentThread().interrupt();}
            catch(ScanLogin.Failure failure){end(dialog,image,status,failure.getMessage());}
            catch(Exception | LinkageError unavailable){end(dialog,image,status,"无法获取登录二维码，请检查网络后刷新");}
        });
        dialog.setOnDismissListener(d->{
            task.cancel(true);image.setImageDrawable(null);
            if(currentDialog==dialog){currentScan=null;currentDialog=null;}
        });
        retry.setOnClickListener(v->qrLogin(p));
    }
    private void end(Dialog dialog,ImageView image,TextView status,String text){
        ui.post(()->{
            if(!alive(dialog))return;
            if(currentDialog==dialog)currentScan.finished=true;
            image.setImageDrawable(null);image.setBackground(a.rounded(SOFT,18));
            image.setVisibility(View.VISIBLE);image.setImageResource(R.drawable.refresh);a.palette.icon(image,MUTED);
            a.pad(image,48,48);status.setText(text);
        });
    }
    void close(){closed=true;workers.shutdownNow();ui.removeCallbacksAndMessages(null);}
}
