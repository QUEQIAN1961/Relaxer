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
        check(NeteaseQr.endpoint(base+"unikey") && NeteaseQr.endpoint(base+"client/login"));
        check(!NeteaseQr.endpoint(base+"client/login?redirect=1"));
        check(!NeteaseQr.endpoint(base.replace("https:","http:")+"unikey"));
        check(!NeteaseQr.endpoint(base.replace("163.com","163.com.invalid")+"unikey"));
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
    @Override public void onCreate(Bundle args){phase=args.getString("phase");start();}
    @Override public void onStart(){
        Bundle report=new Bundle();
        try {
            check(getTargetContext().getPackageName().equals("io.github.queqian1961.relaxer.sessionprobe"));
            MusicAccount.init(getTargetContext());
            SharedPreferences store=getTargetContext().getSharedPreferences("music_sessions",0);
            switch(phase){
                case "neteaseFixtures":
                    neteaseFixtures();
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
                    Bitmap image=login.start();
                    check(image.getWidth()>100 && image.getHeight()==image.getWidth());
                    image.recycle();
                    Thread.sleep(2000);
                    check(login.poll()==ScanLogin.State.WAIT);
                    if(p==NETEASE){
                        Thread.sleep(2300);
                        check(login.poll()==ScanLogin.State.WAIT);
                    }
                    check(!MusicAccount.saved(p));
                    break;
                default:throw new IllegalArgumentException();
            }
            check(store.edit().commit());
            report.putString("result","PASS "+phase);
            finish(-1,report);
        }catch(Throwable error){
            report.putString("result","FAIL "+phase+" "+error.getClass().getSimpleName());
            if(error instanceof ScanLogin.Failure)report.putString("stage",error.getMessage());
            finish(0,report);
        }
    }
}
