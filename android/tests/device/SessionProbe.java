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
            for(StackTraceElement frame:error.getStackTrace())if(frame.getClassName().equals(getClass().getName())
                    && !frame.getMethodName().equals("check")){report.putInt("line",frame.getLineNumber());break;}
            report.putString("result","FAIL "+phase+" "+error.getClass().getSimpleName());
            if(error instanceof ScanLogin.Failure)report.putString("stage",error.getMessage());
            finish(0,report);
        }
    }
}
