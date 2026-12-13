package io.github.queqian1961.relaxer;

import android.app.Instrumentation;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.graphics.Bitmap;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import static io.github.queqian1961.relaxer.MusicPlatform.*;

/** Runs only in the isolated probe APK. Each phase runs in a fresh Android process. */
public final class SessionProbe extends Instrumentation {
    private String phase;
    private static void check(boolean valid){if(!valid)throw new AssertionError();}
    private static MusicHttp.Reply fixture(int code,String token) throws Exception {
        MusicHttp.Reply r=new MusicHttp.Reply();
        r.bytes=new JSONObject().put("code",code).toString().getBytes(StandardCharsets.UTF_8);
        if(token!=null)r.cookies.put("MUSIC_U",token);
        return r;
    }
    private void neteaseFixtures() throws Exception {
        String base="https://interfacepc.music.163.com/eapi/login/qrcode/";
        check(NeteaseApi.endpoint(base+"unikey") && NeteaseApi.endpoint(base+"client/login"));
        check(!NeteaseApi.endpoint(base+"client/login?redirect=1"));
        check(!NeteaseApi.endpoint(base.replace("https:","http:")+"unikey"));
        check(!NeteaseApi.endpoint(base.replace("163.com","163.com.invalid")+"unikey"));
        String player="https://interfacepc.music.163.com/eapi/song/enhance/player/url/v1";
        check(NeteaseApi.endpoint(player) && !NeteaseApi.loginEndpoint(player));
        check(!NeteaseApi.endpoint(player+"/other") && !NeteaseApi.endpoint(player.replace("163.com","163.com.invalid")));
        check(!CloudMusic.audioHeaders().containsKey("Cookie"));
        org.json.JSONArray sources=new org.json.JSONArray();
        for(int i=0;i<5;i++){
            JSONObject item=new JSONObject().put("id",100+i).put("code",i==2?403:200)
                    .put("url",i==3?"https://invalid.test/file":"http://m7.music.126.net/test.mp3");
            if(i==1)item.put("freeTrialInfo",new JSONObject());
            if(i==4)item.put("url",JSONObject.NULL);
            sources.put(item);
        }
        java.util.Map<Long,String> accepted=CloudMusic.neteaseUrls(new JSONObject().put("code",200).put("data",sources));
        check(accepted.size()==1 && "https://m7.music.126.net/test.mp3".equals(accepted.get(100L)));
        try{
            new NeteaseApi(getTargetContext()).playback("[1]",new MusicAccount(QQ,"fixture","1","",2));
            throw new AssertionError();
        }catch(IOException expected){check("Missing NetEase session".equals(expected.getMessage()));}
        ScanLogin login=new ScanLogin(NETEASE,getTargetContext());
        check(login.neteaseState(fixture(801,null))==ScanLogin.State.WAIT);
        check(login.neteaseState(fixture(802,null))==ScanLogin.State.SCANNED);
        check(login.neteaseState(fixture(800,null))==ScanLogin.State.EXPIRED);
        for(int code:new int[]{8821,429,-460,999,803}){
            MusicHttp.Reply response=fixture(code,null);
            int[] calls={0};
            try{
                login.withRetry(()->{calls[0]++;return login.neteaseState(response);},"unexpected");
                throw new AssertionError();
            }catch(ScanLogin.Failure denied){
                check(calls[0]==1);
                check(denied.getMessage().contains(code==803?"有效会话":Integer.toString(code)));
            }
        }
        int[] calls={0};
        MusicHttp.Reply approved=fixture(803,"fixture-net");
        check(login.withRetry(()->{
            if(calls[0]++==0)throw new IOException();
            return login.neteaseState(approved);
        },"unexpected")==ScanLogin.State.APPROVED);
        check(calls[0]==2 && !MusicAccount.saved(NETEASE));
        MusicAccount candidate=new MusicAccount(NETEASE,"fixture-net","0","",0);
        check(candidate.verifiedNetease(new JSONObject().put("code",301))==null);
        JSONObject response=new JSONObject().put("code",200);
        check(candidate.verifiedNetease(response)==null);
        JSONObject profile=new JSONObject().put("userId",12345678901L).put("nickname","sample");
        response.put("profile",profile);
        MusicAccount verified=candidate.verifiedNetease(response);
        check(verified.uid.equals("12345678901") && verified.name.equals("sample"));
        profile.put("userId",123L);
        check(verified.verifiedNetease(response)==null);
        check(!MusicAccount.saved(NETEASE));
    }
    private static MusicHttp.Reply qqReply(String text){
        MusicHttp.Reply r=new MusicHttp.Reply();
        r.bytes=text.getBytes(StandardCharsets.UTF_8);return r;
    }
    private static void rejected(ScanLogin.Step<?> step,String reason)throws Exception{
        try{step.run();throw new AssertionError();}
        catch(ScanLogin.Failure expected){check(expected.getMessage().contains(reason));}
    }
    private void qqFixtures()throws Exception{
        ScanLogin scan=new ScanLogin(QQ,getTargetContext());
        check(scan.qqState(qqReply("ptuiCB('66','0','','0','wait')"))==ScanLogin.State.WAIT);
        check(scan.qqState(qqReply("ptuiCB('67','0','','0','scanned')"))==ScanLogin.State.SCANNED);
        check(scan.qqState(qqReply("ptuiCB('65','0','','0','expired')"))==ScanLogin.State.EXPIRED);
        check(scan.qqState(qqReply("ptuiCB('68','0','','0','cancel')"))==ScanLogin.State.CANCELED);
        int[] tries={0},reconnects={0};
        long until=android.os.SystemClock.elapsedRealtime()+20000;
        check(scan.waitForQQ(()->{
            int i=tries[0]++;
            if(i==0)throw new java.net.UnknownHostException();
            if(i==1)throw new java.net.SocketTimeoutException();
            return scan.qqState(qqReply("ptuiCB('67','0','')"));
        },until,()->reconnects[0]++)==ScanLogin.State.SCANNED);
        check(tries[0]==3 && reconnects[0]==2);
        check(scan.waitForQQ(()->{throw new AssertionError();},0,()->{})==ScanLogin.State.EXPIRED);
        try{
            scan.waitForQQ(()->scan.qqState(qqReply("ptuiCB('123','0','')")),until,()->{throw new AssertionError();});
            throw new AssertionError();
        }catch(ScanLogin.Failure error){check(error.getMessage().contains("123"));}
        rejected(()->scan.qqState(qqReply("not a callback")),"识别");
        check(scan.qqState(qqReply("ptuiCB('0','0','https://ssl.ptlogin2.graph.qq.com/check_sig?uin=123\\x26ptsigx=test')"))==ScanLogin.State.APPROVED);
        String host="https://ssl.ptlogin2.graph.qq.com";
        String link=ScanLogin.ticketUrl(android.net.Uri.parse(host+"/check_sig?uin=123&ptsigx=ok"));
        check(link.startsWith(host+"/check_sig?uin=123&"));
        check(ScanLogin.ticketRedirect(link,"/login_jump").equals(host+"/login_jump"));
        rejected(()->ScanLogin.ticketRedirect(link,"https://graph.qq.com.example.org/"),"跳转");
        rejected(()->ScanLogin.ticketRedirect(link,"http://graph.qq.com/"),"跳转");
        MusicHttp.Reply cookies=new MusicHttp.Reply();
        cookies.collectCookies("a=1; Expires=Sun, 01 Jan 2034 00:00:00 GMT, p-skey=fixture==; Path=/");
        check(cookies.cookies.size()==2 && "fixture==".equals(ScanLogin.ticket(cookies.cookies)));
        for(boolean wechat:new boolean[]{false,true}){
            android.net.Uri page=android.net.Uri.parse(ScanLogin.authorizationUrl(wechat,"nonce"));
            check("https".equals(page.getScheme()) && "nonce".equals(page.getQueryParameter("state")));
            check("code".equals(page.getQueryParameter("response_type")));
            check((wechat?"open.weixin.qq.com":"graph.qq.com").equals(page.getHost()));
            check((wechat?"/connect/qrconnect":"/oauth2.0/authorize").equals(page.getPath()));
            check((wechat?"snsapi_login":"get_user_info").equals(page.getQueryParameter("scope")));
            android.net.Uri redirect=android.net.Uri.parse(page.getQueryParameter("redirect_uri"));
            check((wechat?"2":"1").equals(redirect.getQueryParameter("login_type")));
            check("https://y.qq.com/".equals(redirect.getQueryParameter("surl")));
            String success=redirect+"&code=fixture&state=nonce";
            check("fixture".equals(ScanLogin.grantCode(success,"nonce")));
            rejected(()->ScanLogin.grantCode(success,"next-session"),"Q8");
        }
        String target="https://y.qq.com/portal/wx_redirect.html?code=fixture&state=nonce";
        check(ScanLogin.grantCode(target,"nonce").equals("fixture"));
        check(ScanLogin.grantCode(target.replace("&state=","&amp;state="),"nonce").equals("fixture"));
        rejected(()->ScanLogin.grantCode(target,"wrong"),"校验");
        rejected(()->ScanLogin.grantCode(target+"&state=nonce","nonce"),"Q8");
        rejected(()->ScanLogin.grantCode(target+"&code=other","nonce"),"Q9");
        rejected(()->ScanLogin.grantCode(target+"&error=access_denied","nonce"),"Q5");
        rejected(()->ScanLogin.grantCode("https://graph.qq.com/oauth2.0/authorize","nonce"),"Q2");
        rejected(()->ScanLogin.grantCode(target.replace("y.qq.com","user@y.qq.com"),"nonce"),"Q3");
        rejected(()->ScanLogin.grantCode(target.replace("y.qq.com","y.qq.com:8443"),"nonce"),"Q3");
        rejected(()->ScanLogin.grantCode(target.replace("&state=nonce",""),"nonce"),"Q7");
        rejected(()->ScanLogin.grantCode(target.replace("wx_redirect","other"),"nonce"),"Q4");
        rejected(()->ScanLogin.grantCode(target.replace("https:","http:"),"nonce"),"Q1");
        rejected(()->ScanLogin.grantCode(target.replace("y.qq.com","other.example.org"),"nonce"),"校验");
        rejected(()->ScanLogin.qqAccount(new JSONObject().put("code",1234),2),"1234");
        JSONObject response=new JSONObject().put("code",0).put("data",new JSONObject().put("musicid",1234));
        rejected(()->ScanLogin.qqAccount(response,2),"完整账号");
        response.getJSONObject("data").put("musickey","fake-session");
        MusicAccount candidate=ScanLogin.qqAccount(response,2);
        check(ScanLogin.qqAccount(response,1).type==1);
        check(candidate.uid.equals("1234") && candidate.platform==QQ && !MusicAccount.saved(QQ));
    }
    @Override public void onCreate(Bundle args){phase=args.getString("phase");start();}
    @Override public void onStart(){
        Bundle report=new Bundle();
        try {
            check(getTargetContext().getPackageName().equals("io.github.queqian1961.relaxer.sessionprobe"));
            MusicAccount.init(getTargetContext());
            SharedPreferences store=getTargetContext().getSharedPreferences("music_sessions",0);
            switch(phase){
                case "mixedWrite":
                    try(MusicLibrary db=new MusicLibrary(getTargetContext())){
                        db.getWritableDatabase().execSQL("INSERT INTO tracks(uri,title,artist,album,duration) VALUES ('fixture','local','','',123)");
                        long id=db.writePlaylist(Playlist.NONE,"Mix",java.util.Collections.singletonList(1L),false);
                        Track net=new Track(33,"N","Artist","",1000,"");
                        Track qq=new Track(QQ,33,"Q","Artist","",1111,"","m","media",1);
                        db.appendSongs(id,null,java.util.Arrays.asList(net,qq,net));
                        check(db.playlists().get(0).ids.equals(java.util.Arrays.asList(1L,net.id,qq.id)));
                    }
                    break;
                case "mixedRead":
                    try(MusicLibrary db=new MusicLibrary(getTargetContext())){
                        Playlist mix=db.playlists().get(0);
                        check(db.all().size()==1 && mix.ids.size()==3);
                        check(db.savedCloud().get(QQ.trackId(33)).mediaMid.equals("media"));
                        db.writePlaylist(mix.id,null,mix.ids,true);
                        check(db.playlists().get(0).ids.equals(mix.ids));
                        db.removeMember(mix.id,NETEASE.trackId(33));
                        check(db.savedCloud().size()==1 && db.all().size()==1);
                        db.deletePlaylist(mix.id);
                        check(db.savedCloud().isEmpty() && db.all().size()==1);
                    }
                    break;
                case "catalogNet":case "catalogQQ":
                    MusicPlatform source=phase.equals("catalogNet")?NETEASE:QQ;
                    for(int type=1;type<=3;type++){
                        report.putInt("category",type);
                        java.util.List<CatalogItem> found=CatalogItem.search(source,type,"Coldplay");
                        check(!found.isEmpty());
                        if(type>1)check(!found.get(0).load(source).songs.isEmpty());
                    }
                    break;
                case "neteaseFixtures":
                    neteaseFixtures();
                    break;
                case "qqFixtures":
                    qqFixtures();
                    break;
                case "write":
                    for(MusicPlatform p:values()){
                        MusicAccount sample=new MusicAccount(p,"fixture-"+p.name(),"100","sample",2);
                        MusicAccount.accept(sample,sample.seal());
                        String raw=store.getString(p.name(),"");
                        check(!raw.isEmpty() && !raw.contains("fixture-") && !raw.contains("sample"));
                    }
                    break;
                case "read":
                    for(MusicPlatform p:values()){
                        MusicAccount account=MusicAccount.current(p);
                        check(account!=null && account.platform==p && account.token.equals("fixture-"+p.name()));
                        check(account.cookies().contains(p==QQ?"qm_keyst=":"MUSIC_U="));
                        check(!account.cookies().contains(p.other().name()));
                    }
                    MusicAccount.forget(NETEASE);
                    check(MusicAccount.current(NETEASE)==null && MusicAccount.saved(QQ));
                    break;
                case "separation":
                    check(!MusicAccount.saved(NETEASE) && MusicAccount.current(QQ)!=null);
                    store.edit().putString("NETEASE",store.getString("QQ",null)).commit();
                    check(MusicAccount.current(NETEASE)==null);
                    MusicAccount.forget(NETEASE);MusicAccount.forget(QQ);
                    break;
                case "clear":
                    for(MusicPlatform p:values())check(!MusicAccount.saved(p) && MusicAccount.current(p)==null);
                    break;
                case "NETEASE":case "QQ":
                    MusicPlatform p=MusicPlatform.valueOf(phase);
                    check(!MusicAccount.saved(p));
                    ScanLogin login=new ScanLogin(p,getTargetContext());
                    Bitmap image=login.withRetry(login::start,"无法获取二维码");
                    check(image.getWidth()>100 && image.getHeight()==image.getWidth());
                    image.recycle();
                    long expires=android.os.SystemClock.elapsedRealtime()+60000;
                    int[] recovered={0};
                    for(int i=0;i<(p==QQ?6:2);i++){
                        Thread.sleep(2000);
                        check(login.waitForStatus(expires,()->recovered[0]++)==ScanLogin.State.WAIT);
                        report.putInt("polls",i+1);
                    }
                    report.putInt("reconnects",recovered[0]);
                    check(!MusicAccount.saved(p));
                    break;
                default:throw new IllegalArgumentException();
            }
            check(store.edit().commit());
            report.putString("result","PASS "+phase);
            finish(-1,report);
        }catch(Throwable error){
            for(StackTraceElement frame:error.getStackTrace())if(frame.getClassName().equals(getClass().getName())
                    && !frame.getMethodName().equals("check")){report.putInt("line",frame.getLineNumber());break;}
            report.putString("result","FAIL "+phase+" "+error.getClass().getSimpleName());
            if(error instanceof ScanLogin.Failure)report.putString("stage",error.getMessage());
            finish(0,report);
        }
    }
}
