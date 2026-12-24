package io.github.queqian1961.relaxer;

import android.app.Instrumentation;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.graphics.Bitmap;
import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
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
    private void catalogFixtures()throws Exception{
        org.json.JSONArray items=new org.json.JSONArray("[{aid:8877665544332,bvid:'BV1234567890',duration:'2:04',title:'a',author:'UP'}]");
        check(CloudMusic.neteaseLyrics(new JSONObject("{lrc:{lyric:'[00:00.00]暂无歌词'}}")).lines.isEmpty());
        Track video=Bilibili.videos(items).get(0);
        MusicHttp.Reply populated=new MusicHttp.Reply(),empty=new MusicHttp.Reply(),verify=new MusicHttp.Reply();
        populated.bytes=("{code:0,data:{list:"+items+"}}").getBytes(StandardCharsets.UTF_8);
        empty.bytes="{code:0,data:{list:[]}}".getBytes(StandardCharsets.UTF_8);
        verify.bytes="{code:-352}".getBytes(StandardCharsets.UTF_8);
        check(Bilibili.homeVideos(path->path.contains("popular")?empty:populated).size()==1);
        check(Bilibili.homeVideos(path->{
            if(path.contains("popular"))throw new MusicHttp.HttpError(503);
            return populated;
        }).get(0).id==video.id);
        check(!MusicHttp.transientHomeFailure(new MusicHttp.HttpError(412)));
        check(!MusicHttp.transientHomeFailure(new MusicHttp.HttpError(429)));
        try{
            Bilibili.homeVideos(path->{check(path.contains("popular"));return verify;});
            throw new AssertionError("verification must be respected");
        }catch(CloudMusic.StreamError blocked){check(Bilibili.needsVerification(blocked) && !MusicHttp.transientHomeFailure(blocked));}
        JSONObject folder=new JSONObject("{info:{},medias:[{cover:'//i0.hdslb.com/first.jpg'}]}");
        check(Bilibili.folderCover(folder).equals("https://i0.hdslb.com/first.jpg"));
        folder.getJSONObject("info").put("cover","https://i1.hdslb.com/own.jpg");
        check(Bilibili.folderCover(folder).endsWith("/own.jpg"));
        check(Bilibili.folderCover(new JSONObject()).isEmpty());
        check(Bilibili.resolvedMedia("https://zz12.yirujs.com/media"));
        check(!Bilibili.resolvedMedia("http://zz12.yirujs.com/media"));
        check(!Bilibili.resolvedMedia("https://zz12.yirujs.com.example.org/media"));
        check(!Bilibili.resolvedMedia("https://name@zz12.yirujs.com/media"));
        check(!Bilibili.resolvedMedia("https://zz12.yirujs.com:8080/media"));
        check(BILIBILI.media("https://zz12.yirujs.com/media",true).isEmpty());
        check(video.duration==124000 && video.id>QQ.trackId(999999999999L));
        JSONObject data=new JSONObject("{aid:8877665544332,bvid:'BV1234567890',title:'a',pages:[{cid:101,part:'a',duration:80,page:1},{cid:102,part:'b',duration:44,page:2}]}");
        java.util.List<Track> parts=Bilibili.parts(video,data);
        check(parts.size()==2 && parts.get(0).id==video.id && parts.get(1).id!=video.id);
        ListeningSession stats=new ListeningSession();
        stats.reset(80);stats.start(0);
        check(!stats.sample(7999,10000,false) && stats.sample(8000,10000,false) && !stats.sample(10000,10000,true));
        stats.reset(70);stats.start(0);stats.seek();check(!stats.sample(9000,10000,false));
        stats.reset(100);stats.start(0);
        check(!stats.sample(9799,10000,false) && stats.sample(9800,10000,true));
        check(parts.get(1).mediaMid.equals("102") && parts.get(1).duration==44000);
        check(BILIBILI.link(parts.get(1).cloudId,video.mid).endsWith("?p=2"));
        check(Bilibili.filterParts(parts,"  ").size()==2);
        check(Bilibili.filterParts(parts," P02 ").equals(java.util.Collections.singletonList(parts.get(1))));
        check(Bilibili.filterParts(parts,"B").equals(java.util.Collections.singletonList(parts.get(1))));
        check(Bilibili.filterParts(parts,"P3").isEmpty());
        JSONObject dash=new JSONObject("{video:[{id:64,baseUrl:'https://a.bilivideo.com/64'},{id:80,baseUrl:'https://b.bilivideo.com/80'}],audio:[{bandwidth:80,baseUrl:'https://a.bilivideo.com/lo'},{bandwidth:320,baseUrl:'https://a.bilivideo.com/hi'}]}");
        check(Bilibili.choose(dash,0,64,true).endsWith("/64"));
        check(Bilibili.choose(dash,0,80,true).endsWith("/80"));
        check(Bilibili.choose(dash,2,80,false).endsWith("/hi"));
        check(Bilibili.choose(dash,0,80,false).endsWith("/lo"));
        check(Bilibili.choose(dash,1,74,false).endsWith("/lo"));
        check(Bilibili.choose(dash,2,74,true).endsWith("/64"));
        check(Bilibili.choose(dash,2,32,true).isEmpty());
        check(Bilibili.candidates(dash,80,true).get(1).level==64);
        check(Bilibili.candidates(dash,3,false).get(1).level==0);
        dash.put("dolby",new JSONObject("{audio:[{baseUrl:'https://a.bilivideo.com/dolby',bandwidth:448000}]}"));
        dash.put("flac",new JSONObject("{audio:{baseUrl:'https://a.bilivideo.com/flac'}}"));
        check(Bilibili.choose(dash,3,80,false).endsWith("/flac"));
        check(Bilibili.choose(dash,4,80,false).endsWith("/dolby"));
        check(Bilibili.candidates(dash,4,false).get(0).kbps==448);
        check(Quality.lowerVideo(80)==74 && Quality.lowerVideo(16)==0);
        check(CatalogItem.qqMember(new JSONObject("{identity:{vip:1,svip:0}}")));
        check(CatalogItem.qqMember(new JSONObject("{identity:{svip:1}}")));
        check(CatalogItem.qqMember(new JSONObject("{svip:1}")));
        check(!CatalogItem.qqMember(new JSONObject("{identity:{vip:0,svip:0}}")));
        check(QQMusic.dailyId(new JSONObject("{data:[{id:1,subtype:77},{subtype:510,tid:123456}]}"),0)==123456);
        try(MusicLibrary db=new MusicLibrary(getTargetContext())){
            db.queueSnapshot(parts);
            check(db.savedCloud().size()==2);
            db.onlineActivity(parts.get(1),false,44000);
            db.onlineActivity(parts.get(1),true,0);
            db.queueSnapshot(java.util.Collections.emptyList());
            Track saved=db.savedCloud().get(parts.get(1).id);
            check(db.savedCloud().size()==1 && saved.favorite && saved.playCount==1 && saved.lastPlayed>0);
            db.register(saved,android.net.Uri.parse("content://test/audio/11"),44000);
            long id=db.savedCloud().get(saved.id).sourceId;
            check(id>0 && db.all().get(1).sourceId==saved.id);
            db.remove(id);
            check(db.savedCloud().get(saved.id).sourceId==0);
        }
    }
    private void mediaFixtures()throws Exception{
        android.content.Context c=getTargetContext();
        java.io.File wav=new java.io.File(c.getCacheDir(),"probe.wav");
        java.io.File aac=new java.io.File(c.getCacheDir(),"probe.m4a");
        java.io.File copy=new java.io.File(c.getCacheDir(),"probe-copy.wav");
        try(java.io.DataOutputStream o=new java.io.DataOutputStream(new java.io.BufferedOutputStream(new java.io.FileOutputStream(wav)))){
            int n=44100;
            o.writeBytes("RIFF");o.writeInt(Integer.reverseBytes(36+n*2));o.writeBytes("WAVEfmt ");
            o.writeInt(Integer.reverseBytes(16));o.writeShort(256);o.writeShort(256);
            o.writeInt(Integer.reverseBytes(n));o.writeInt(Integer.reverseBytes(n*2));o.writeShort(512);o.writeShort(4096);
            o.writeBytes("data");o.writeInt(Integer.reverseBytes(n*2));
            for(int i=0;i<n;i++)o.writeShort(Short.reverseBytes((short)(Math.sin(i/16.0)*8000)));
        }
        AudioConverter.convert(c,android.net.Uri.fromFile(wav),aac,false);
        AudioConverter.convert(c,android.net.Uri.fromFile(aac),copy,true);
        for(java.io.File f:new java.io.File[]{aac,copy}){
            android.media.MediaMetadataRetriever meta=new android.media.MediaMetadataRetriever();
            try{
                meta.setDataSource(f.getAbsolutePath());
                long ms=Long.parseLong(meta.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));
                check(ms>880 && ms<1200);
            }finally{meta.release();}
        }
        check(copy.length()>78000);
        try(MusicLibrary db=new MusicLibrary(c)){
            Track source=new Track(12,android.net.Uri.fromFile(wav),"Relaxer fixture 18","QA","",1000,false,0,false);
            int size=db.all().size();
            MusicFiles.save(c,source,false,db);
            Track out=db.all().get(size);
            try{
                check(out.duration>900 && out.duration<1300 && out.artist.equals("QA"));
                try(android.content.res.AssetFileDescriptor fd=c.getContentResolver().openAssetFileDescriptor(out.uri,"r")){
                    check(fd!=null && fd.getLength()>0);
                }
            }finally{
                if("content".equals(out.uri.getScheme()))c.getContentResolver().delete(out.uri,null,null);
                else if("file".equals(out.uri.getScheme()))new java.io.File(out.uri.getPath()).delete();
                db.remove(out.id);
            }
        }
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
        java.util.Map<Long,Quality.Source> accepted=CloudMusic.neteaseUrls(new JSONObject().put("code",200).put("data",sources),2);
        check(accepted.size()==2 && "https://m7.music.126.net/test.mp3".equals(accepted.get(100L).url));
        check(!accepted.get(100L).preview && accepted.get(101L).preview && !accepted.get(101L).downloadable);
        CloudMusic.offer(accepted,101L,new Quality.Source("full",0));
        CloudMusic.offer(accepted,101L,new Quality.Source("clip",3,true,true));
        check("full".equals(accepted.get(101L).url));
        Quality.Source window=new Quality.Source("sample",0,true,true,61200,60000);
        check(!window.downloadable && window.mediaStart(60000)==0 && window.mediaLength(60000)==60000);
        check(window.mediaStart(121200)==61200 && window.mediaLength(121200)==60000);
        check(window.mediaStart(240000)==61200 && window.mediaLength(240000)==60000);
        Track qq=QQMusic.parseSongs(new org.json.JSONArray(
                "[{id:1,mid:'x',interval:180,file:{media_mid:'media123',try_begin:61200}}]")).get(0);
        check(!qq.preview && qq.previewStartMs==61200 && qq.mediaMid.equals("media123"));
        java.util.Map<String,Track> songs=java.util.Collections.singletonMap(qq.mid,qq);
        JSONObject reply=new JSONObject("{sip:['https://aqqmusic.tc.qq.com/'],midurlinfo:[{songmid:'x',result:0}]}");
        JSONObject sourceEntry=reply.getJSONArray("midurlinfo").getJSONObject(0);
        for(String path:new String[]{"RS02a.mp3","/audio/rs02a.mp3","https://aqqmusic.tc.qq.com/audio/RS02a.mp3"}){
            sourceEntry.put("purl",path);
            Quality.Source trial=QQMusic.parseSources(reply,songs,0,false).get(1L);
            check(trial.preview && !trial.downloadable && trial.previewStartMs==61200 && trial.mediaStart(30000)==0);
        }
        sourceEntry.put("purl","M500a.mp3?x=/RS02a.mp3");
        Quality.Source full=QQMusic.parseSources(reply,songs,6,false).get(1L);
        check(full.level==1 && full.reportedLevel==1);
        for(int i=0;i<AudioProfile.QQ_FILES.length;i++){
            sourceEntry.put("purl",AudioProfile.QQ_FILES[i]+"media123"+AudioProfile.QQ_EXT[i]);
            Quality.Source stream=QQMusic.parseSources(reply,songs,6,false).get(1L);
            check(stream.level==i && stream.reportedLevel==i && !stream.preview);
        }
        sourceEntry.put("purl","M500a.mp3?x=/RS02a.mp3");
        check(!full.preview && full.downloadable && full.previewStartMs==0);
        check(QQMusic.parseSources(reply,songs,0,true).get(1L).previewStartMs==61200);
        sourceEntry.put("purl","RS02broken%.mp3");
        check(QQMusic.parseSources(reply,songs,0,false).isEmpty());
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
    private static MusicHttp.Reply textReply(String text){
        MusicHttp.Reply r=new MusicHttp.Reply();
        r.bytes=text.getBytes(StandardCharsets.UTF_8);return r;
    }
    private static void rejected(ScanLogin.Step<?> step,String reason)throws Exception{
        try{step.run();throw new AssertionError();}
        catch(ScanLogin.Failure expected){check(expected.getMessage().contains(reason));}
    }
    private void biliFixtures()throws Exception{
        // Desktop Phase G sample. Compare the entire wire query, including UTF-8 escaping.
        String names="7cd084941338484aae1ad9425b84077c4932caff0ff746eab6f01bf08b70ac45";
        long seconds=1702204169L;
        check(Bilibili.signedQuery(names,seconds,"foo","114","bar","514","baz","1919810")
                .equals("bar=514&baz=1919810&foo=114&wts=1702204169&w_rid=6149fdadf571698ca7e6a567265cd0ee"));
        check(Bilibili.signedQuery(names,seconds,"keyword","a!'()* b")
                .equals("keyword=a%20b&wts=1702204169&w_rid=64a0a64376e516e8d94a50fa2ff8b6d8"));
        check(Bilibili.signedQuery(names,seconds,"keyword","钢琴 A+B/%~","page","1")
                .equals("keyword=%E9%92%A2%E7%90%B4%20A%2BB%2F%25~&page=1&wts=1702204169&w_rid=f5d54c7af3542d75459d1a8466bd33ed"));

        class FakeApi implements Bilibili.Transport {
            int nav,requests;
            final String expiredKeys=new StringBuilder(names).reverse().toString();
            public MusicHttp.Reply load(String path)throws IOException{
                if(path.equals("web-interface/nav")){
                    String keys=nav++==0?expiredKeys:names;
                    MusicHttp.Reply reply=textReply("{code:-101,data:{wbi_img:{img_url:'https://i0.hdslb.com/"
                            +keys.substring(0,32)+".png?size=1',sub_url:'https://i0.hdslb.com/"+keys.substring(32)+".png'}}}");
                    reply.serverDateMs=seconds*1000;
                    return reply;
                }
                requests++;
                check(nav>0 && requests<=5);
                long timestamp=Long.parseLong(android.net.Uri.parse(path).getQueryParameter("wts"));
                check(timestamp>=seconds && timestamp<=seconds+30);
                check(path.equals("items?"+Bilibili.signedQuery(nav==1?expiredKeys:names,timestamp,"page","1")));
                return textReply(nav==1?"{code:-3}":"{code:0,data:{ok:true}}");
            }
        }
        FakeApi api=new FakeApi();
        Bilibili.Signer signer=new Bilibili.Signer();
        check(signer.query(api,"","items","page","1").getBoolean("ok"));
        check(api.nav==2 && api.requests==2);
        signer.query(api,"","items","page","1");
        check(api.nav==2 && api.requests==3);
        signer.query(api,"100","items","page","1");
        check(api.nav==3 && api.requests==4);
        for(boolean denied:new boolean[]{false,true}){
            int[] calls={0};
            FakeApi failing=new FakeApi();
            Bilibili.Transport service=path->{
                if(path.equals("web-interface/nav"))return failing.load(path);
                check(++calls[0]<=2);
                return textReply(denied?"{code:-412}":"{code:-403,message:'签名不正确'}");
            };
            try{new Bilibili.Signer().query(service,"","items","page","1");throw new AssertionError();}
            catch(CloudMusic.StreamError error){
                check(Bilibili.needsVerification(error)==denied);
                check(error.getMessage().contains(denied?"要求验证":"签名"));
                check(failing.nav==calls[0] && calls[0]==(denied?1:2));
            }
        }

        ScanLogin scan=new ScanLogin(BILIBILI,getTargetContext());
        JSONObject qr=new JSONObject("{code:0,data:{qrcode_key:'fixture'}}");
        JSONObject data=qr.getJSONObject("data");
        String url="https://account.bilibili.com/h5/account-h5/auth/scan-web?qrcode_key=fixture&from=main-fe-header";
        String old="https://passport.bilibili.com/qrcode/h5/login?oauthKey=fixture";
        for(String valid:new String[]{url,old}){
            data.put("url",valid);check(scan.biliLink(qr).equals(valid));
        }
        for(String invalid:new String[]{url.replace("fixture","different"),url+"&qrcode_key=fixture",
                url.replace("https:","http:"),url.replace(".com/",".com.example.org/"),old+"#other"}){
            data.put("url",invalid);rejected(()->scan.biliLink(qr),"不匹配");
        }
        check(scan.biliState(textReply("{code:0,data:{code:86101}}"))==ScanLogin.State.WAIT);
        check(scan.biliState(textReply("{code:0,data:{code:86090}}"))==ScanLogin.State.SCANNED);
        check(scan.biliState(textReply("{code:0,data:{code:86038}}"))==ScanLogin.State.EXPIRED);
        rejected(()->scan.biliState(textReply("{code:-3}")),"签名");
        rejected(()->scan.biliState(textReply("{code:0,data:{code:-3}}")),"签名");
        rejected(()->scan.biliState(textReply("{code:-352}")),"要求验证");
        rejected(()->scan.biliState(textReply("{code:0,data:{code:-400,message:'签名不正确'}}")),"签名");
        rejected(()->scan.biliState(textReply("{code:0,data:{code:-412}}")),"要求验证");
        check(Bilibili.needsVerification(new MusicHttp.HttpError(412)));
        check(!Bilibili.needsVerification(new MusicHttp.HttpError(403)));
        MusicHttp.Reply ok=textReply("{code:0,data:{code:0}}");
        rejected(()->scan.biliState(ok),"有效会话");
        ok.cookies.put("SESSDATA","fixture");
        check(scan.biliState(ok)==ScanLogin.State.APPROVED && !MusicAccount.saved(BILIBILI));
        check("fixture%2C".equals(ScanLogin.biliSession("other=1; SESSDATA=fixture%2C; a=2")));
        check(ScanLogin.biliSession("XSESSDATA=test; SESSDATA=")==null);
        check(ScanLogin.biliPage(android.net.Uri.parse(old),true));
        for(String bad:new String[]{"http://passport.bilibili.com","https://passport.bilibili.com.example.org",
                "https://passport.bilibili.com@example.org","https://api.geetest.com","file:///test"})
            check(!ScanLogin.biliPage(android.net.Uri.parse(bad),true));
    }
    private void qqFixtures()throws Exception{
        ScanLogin scan=new ScanLogin(QQ,getTargetContext());
        check(scan.qqState(textReply("ptuiCB('66','0','','0','wait')"))==ScanLogin.State.WAIT);
        check(scan.qqState(textReply("ptuiCB('67','0','','0','scanned')"))==ScanLogin.State.SCANNED);
        check(scan.qqState(textReply("ptuiCB('65','0','','0','expired')"))==ScanLogin.State.EXPIRED);
        check(scan.qqState(textReply("ptuiCB('68','0','','0','cancel')"))==ScanLogin.State.CANCELED);
        int[] tries={0},reconnects={0};
        long until=android.os.SystemClock.elapsedRealtime()+20000;
        check(scan.waitForQQ(()->{
            int i=tries[0]++;
            if(i==0)throw new java.net.UnknownHostException();
            if(i==1)throw new java.net.SocketTimeoutException();
            return scan.qqState(textReply("ptuiCB('67','0','')"));
        },until,()->reconnects[0]++)==ScanLogin.State.SCANNED);
        check(tries[0]==3 && reconnects[0]==2);
        check(scan.waitForQQ(()->{throw new AssertionError();},0,()->{})==ScanLogin.State.EXPIRED);
        try{
            scan.waitForQQ(()->scan.qqState(textReply("ptuiCB('123','0','')")),until,()->{throw new AssertionError();});
            throw new AssertionError();
        }catch(ScanLogin.Failure error){check(error.getMessage().contains("123"));}
        rejected(()->scan.qqState(textReply("not a callback")),"识别");
        check(scan.qqState(textReply("ptuiCB('0','0','https://ssl.ptlogin2.graph.qq.com/check_sig?uin=123\\x26ptsigx=test')"))==ScanLogin.State.APPROVED);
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
            KugouTransport.desktop=phase.startsWith("desktopKg");
            MusicAccount.init(getTargetContext());
            SharedPreferences store=getTargetContext().getSharedPreferences("music_sessions",0);
            switch(phase){
                case "mixedWrite":
                    try(MusicLibrary db=new MusicLibrary(getTargetContext())){
                        db.getWritableDatabase().execSQL("INSERT INTO tracks(uri,title,artist,album,duration) VALUES ('fixture','local','','',123)");
                        long id=db.writePlaylist(Playlist.NONE,"Mix",java.util.Collections.singletonList(1L),false);
                        Track net=new Track(33,"N","Artist","",1000,"");
                        net.cachedThumbnail=CoverStore.thumbnailKey("https://p1.music.126.net/test.jpg?temp");
                        db.onlineActivity(net,false,1000);
                        Track qq=new Track(QQ,33,"Q","Artist","",1111,"","m","media",1);
                        qq.previewStartMs=61200;
                        Track kg=new Track(KUGOU,33,"K","Singer","",210000,"","hash","123|h|||slug|0",0);
                        Track soda=new Track(QISHUI,33,"S","Singer","",123000,"","7714189045069498420","",0);
                        db.appendSongs(id,null,java.util.Arrays.asList(net,qq,net,kg,soda));
                        check(db.playlists().get(0).ids.equals(java.util.Arrays.asList(1L,net.id,qq.id,kg.id,soda.id)));
                        db.onlineActivity(new Track(KUGOU,33,"K","Singer","",210000,"","hash","||sq|||345",0),true,0);
                        db.onlineActivity(kg,true,0);
                    }
                    break;
                case "mixedRead":
                    try(MusicLibrary db=new MusicLibrary(getTargetContext())){
                        Playlist mix=db.playlists().get(0);
                        check(db.all().size()==1 && mix.ids.size()==5);
                        Track prior=db.savedCloud().get(NETEASE.trackId(33));
                        check(prior.lastPlayed>0&&prior.artworkUrl.isEmpty());
                        check(prior.cachedThumbnail.equals(CoverStore.thumbnailKey("https://p1.music.126.net/test.jpg?temp")));
                        String newer="https://p1.music.126.net/fresh.jpg";
                        db.repairArtwork(prior,newer);
                        check(newer.equals(db.savedCloud().get(prior.id).artworkUrl));
                        db.onlineActivity(new Track(33,"N","Artist","",1000,"https://p1.music.126.net/second.jpg"),false,1000);
                        db.onlineActivity(prior,false,1000);
                        check(db.savedCloud().get(prior.id).artworkUrl.endsWith("/second.jpg"));
                        db.getWritableDatabase().execSQL("UPDATE cloud_tracks SET last_played=0 WHERE id=?",new Object[]{prior.id});
                        check(db.savedCloud().get(QQ.trackId(33)).mediaMid.equals("media"));
                        check(db.savedCloud().get(QQ.trackId(33)).previewStartMs==61200);
                        check(db.savedCloud().get(KUGOU.trackId(33)).mediaMid.equals("123|h|sq||slug|345"));
                        check(db.savedCloud().get(QISHUI.trackId(33)).mid.equals("7714189045069498420"));
                        db.writePlaylist(mix.id,null,mix.ids,true);
                        check(db.playlists().get(0).ids.equals(mix.ids));
                        db.removeMember(mix.id,NETEASE.trackId(33));
                        check(db.savedCloud().size()==3 && db.all().size()==1);
                        db.deletePlaylist(mix.id);
                        check(db.savedCloud().isEmpty() && db.all().size()==1);
                    }
                    break;
                case "desktopKgLogin":{
                    ScanLogin scan=new ScanLogin(KUGOU,getTargetContext());
                    check(scan.start().getWidth()>80);
                    check(scan.desktopState(new JSONObject("{status:5}"))==ScanLogin.State.EXPIRED);
                    check(scan.desktopState(new JSONObject("{status:3}"))==ScanLogin.State.CANCELED);
                    try{scan.desktopState(new JSONObject("{status:4,userid:123}"));throw new AssertionError();}
                    catch(ScanLogin.Failure expected){}
                    check(scan.poll()==ScanLogin.State.WAIT && scan.poll()==ScanLogin.State.SCANNED);
                    check(!MusicAccount.saved(KUGOU));
                    check(scan.poll()==ScanLogin.State.APPROVED && scan.poll()==ScanLogin.State.APPROVED);
                    check(KugouTransport.polls==3);
                    MusicAccount user=scan.verify();
                    check(user.name.equals("昵称") && user.type==1 && user.uid.equals("123"));
                    MusicAccount.accept(user,user.seal());
                    check(!store.getString("KUGOU","").contains("sample-only"));
                    java.util.List<CatalogItem> mine=CatalogItem.mine(KUGOU);
                    check(mine.size()==2 && !mine.get(0).subscribed && mine.get(1).subscribed);
                    store.edit().putLong("desktop_list",mine.get(0).id).commit();
                    break;
                }
                case "desktopKgRestore":{
                    MusicAccount user=MusicAccount.current(KUGOU);
                    check(user.verified().name.equals("更新昵称"));
                    CatalogItem info=CatalogItem.profile(user);
                    check(info.title.equals("更新昵称") && info.vip && info.cover.endsWith("avatar.jpg"));
                    long id=store.getLong("desktop_list",0);
                    java.util.List<Track> songs=CloudMusic.songs(KUGOU,0,id,"");
                    check(songs.size()==2 && songs.get(0).title.equals("测试") && songs.get(1).artist.equals("乙") && songs.get(0).vip);
                    check(CloudMusic.daily(getTargetContext(),KUGOU).get(0).id==songs.get(0).id);
                    Quality.Source full=Kugou.resolve(songs.get(0),3,false);
                    check(!full.preview && !full.downloadable && KugouTransport.mediaCalls==4);
                    Quality.Source allowed=Kugou.resolve(songs.get(0),1,true);
                    check(!allowed.preview && allowed.downloadable && KugouTransport.mediaCalls==6);
                    MusicAccount other=new MusicAccount(KUGOU,"other-test","102","other",0);
                    MusicAccount.accept(other,other.seal());
                    try{CloudMusic.songs(KUGOU,0,id,"");throw new AssertionError();}
                    catch(CloudMusic.StreamError expected){}
                    MusicAccount.forget(KUGOU);
                    break;
                }
                case "kugouFixtures":{
                    Kugou.fixtures();
                    String id="0123456789abcdef0123456789abcdef";
                    JSONObject song=new JSONObject().put("id",id).put("provider","kugou")
                            .put("title","Track 1").put("artist","Artist").put("album","Album")
                            .put("duration",234567).put("requiresSubscription",true)
                            .put("cover","https://c1.kgimg.com/test.jpg")
                            .put("kugouHashes",new JSONObject().put("lossless",id));
                    JSONObject snapshot=new JSONObject().put("playlist",new JSONObject()
                            .put("name","我喜欢").put("provider","kugou")).put("songs",new org.json.JSONArray()
                            .put(song).put(song).put(new JSONObject().put("title","invalid"))
                            .put(new JSONObject().put("id","1123456789abcdef0123456789abcdef").put("title","Track 2")));
                    Kugou.Imported imported=Kugou.readDesktop(new java.io.ByteArrayInputStream(
                            snapshot.toString().getBytes(StandardCharsets.UTF_8)));
                    check(!imported.name.equals("我喜欢") && imported.tracks.size()==2);
                    Track first=imported.tracks.get(0);
                    check(first.vip && first.duration==234567 && first.title.equals("Track 1") &&
                            first.mediaMid.contains(id.toUpperCase(java.util.Locale.ROOT)) &&
                            first.artworkUrl.equals("https://c1.kgimg.com/test.jpg"));
                    check(KUGOU.media(first.artworkUrl,true).isEmpty());
                    check(imported.tracks.get(1).title.equals("Track 2"));
                    snapshot.getJSONObject("playlist").put("provider","qq");
                    try{
                        Kugou.readDesktop(new java.io.ByteArrayInputStream(snapshot.toString().getBytes(StandardCharsets.UTF_8)));
                        throw new AssertionError("foreign list");
                    }catch(IOException expected){}
                    MusicLibrary library=new MusicLibrary(getTargetContext());
                    try{
                        library.appendSongs(Playlist.NONE,imported.name,imported.tracks);
                        Playlist created=library.playlists().get(0);
                        library.appendSongs(created.id,null,imported.tracks);
                        check(library.playlists().get(0).ids.size()==2);
                        check(library.savedCloud().get(first.id).duration==234567);
                        library.deletePlaylist(created.id);
                    }finally{library.close();}
                    ScanLogin scan=new ScanLogin(KUGOU,getTargetContext());
                    check(scan.start().getWidth()>80);
                    check(scan.kugouState(new JSONObject("{error_code:200300}"))==ScanLogin.State.WAIT);
                    check(scan.kugouState(new JSONObject("{error_code:200301}"))==ScanLogin.State.SCANNED);
                    check(scan.kugouState(new JSONObject("{error_code:200302}"))==ScanLogin.State.EXPIRED);
                    check(scan.kugouState(new JSONObject("{error_code:200303}"))==ScanLogin.State.CANCELED);
                    try{scan.kugouState(new JSONObject("{error_code:0,data:{userid:101}}"));throw new AssertionError();}
                    catch(ScanLogin.Failure expected){}
                    check(!MusicAccount.saved(KUGOU) && scan.poll()==ScanLogin.State.APPROVED);
                    MusicAccount account=scan.verify();
                    check(!MusicAccount.saved(KUGOU) && account.name.equals("Test user"));
                    MusicAccount.accept(account,account.seal());
                    check(!store.getString("KUGOU","").contains("test-only"));
                    java.util.List<CatalogItem> lists=CatalogItem.mine(KUGOU);
                    check(lists.size()==3 && !lists.get(0).subscribed && lists.get(2).subscribed);
                    check(!lists.get(0).title.isEmpty() && lists.get(0).id!=lists.get(2).id);
                    store.edit().putLong("fixture_list",lists.get(0).id).commit();
                    break;
                }
                case "kugouRestore":{
                    MusicAccount user=MusicAccount.current(KUGOU);
                    check(user!=null && user.verified().name.equals("Test user"));
                    CatalogItem card=CatalogItem.profile(user);
                    check(card.vip && !card.cover.isEmpty());
                    long id=store.getLong("fixture_list",0);
                    java.util.List<Track> songs=CloudMusic.songs(KUGOU,0,id,"");
                    check(songs.size()==2 && songs.get(0).vip && songs.get(0).preview);
                    check(CloudMusic.daily(getTargetContext(),KUGOU).size()==1);
                    long pick=CloudMusic.featured(KUGOU).get(0).id;
                    check(pick!=id && CloudMusic.songs(KUGOU,0,pick,"").size()==2);
                    MusicAccount other=new MusicAccount(KUGOU,"other-test","102","other",0);
                    MusicAccount.accept(other,other.seal());
                    try{CloudMusic.songs(KUGOU,0,id,"");throw new AssertionError();}
                    catch(CloudMusic.StreamError wrongOwner){}
                    MusicAccount.forget(KUGOU);
                    check(!MusicAccount.saved(KUGOU));
                    break;
                }
                case "qishuiFixtures":{
                    Qishui.fixtures();
                    check(Qishui.results(new JSONObject("{results:[{id:1}],result_groups:[{},null,{data:[null,{id:2}]}]}")).length()==2);
                    // All legacy QR entry points must fail closed before transport or persistence.
                    ScanLogin login=new ScanLogin(QISHUI,getTargetContext());
                    for(int path=0;path<3;path++){
                        try{
                            if(path==0)login.start();else if(path==1)login.poll();else login.verify();
                            throw new AssertionError("desktop QR entry still active");
                        }catch(ScanLogin.Failure expected){
                            check(!expected.getMessage().contains("刷新") && expected.getMessage().contains("汽水音乐 App"));
                        }
                    }
                    MusicAccount sample=new MusicAccount(QISHUI,"test-only-qs","301","",0);
                    MusicAccount.accept(sample,sample.seal());
                    check(!MusicAccount.saved(QISHUI) && MusicAccount.current(QISHUI)==null && !store.contains("QISHUI"));
                    check(QishuiTransport.requests==0);
                    // An independent synthetic grant exercises the existing private parser only.
                    QishuiTransport.enabled=true;
                    QishuiTransport.responseCode=2156;
                    try{sample.verified();throw new AssertionError("rejected 2156 accepted");}
                    catch(ScanLogin.Failure expected){
                        check(expected.getMessage().contains("2156") && !expected.getMessage().contains("刷新"));
                    }
                    check(!MusicAccount.saved(QISHUI) && QishuiTransport.requests==1);
                    QishuiTransport.responseCode=0;
                    MusicAccount user=sample.verified();
                    check(user.uid.equals("301") && user.name.equals("测试用户") && user.type==1);
                    MusicAccount.accept(user,user.seal());
                    check(!store.getString("QISHUI","").contains("test-only-qs"));
                    break;
                }
                case "qishuiRestore":{
                    check(store.contains("QISHUI") && !MusicAccount.saved(QISHUI) && MusicAccount.current(QISHUI)==null);
                    check(QishuiTransport.requests==0);
                    QishuiTransport.enabled=true;
                    MusicAccount user=MusicAccount.current(QISHUI);
                    check(user!=null && user.verified().uid.equals("301") && CatalogItem.profile(user).vip);
                    java.util.List<CatalogItem> mine=CatalogItem.mine(QISHUI);
                    check(mine.size()==3 && !mine.get(0).subscribed && !mine.get(1).subscribed && mine.get(2).subscribed);
                    java.util.List<Track> tracks=Qishui.accountTracks(user,mine.get(0).id);
                    check(tracks.size()==1 && tracks.get(0).mid.equals("7714189045069498420"));
                    MusicAccount.forget(QISHUI);
                    try{Qishui.accountTracks(user,mine.get(0).id);throw new AssertionError("stale account");}
                    catch(java.io.InterruptedIOException expected){}
                    break;
                }
                case "playlistTransfer":{
                    String title="汽水验收 🎵";
                    String a="{\"id\":\"6716961204960512001\",\"title\":\"First\",\"artist\":\"A\",\"album\":\"B\"}";
                    String b="{\"id\":\"7714189045069498420\",\"title\":\"Second\",\"artist\":\"\",\"album\":\"\"}";
                    String header="{\"format\":\"relaxer-playlist\",\"version\":1,\"provider\":\"qishui\",\"name\":\""+title+"\",\"tracks\":[";
                    String good=header+a+","+b+","+a+"]}";
                    PlaylistTransfer list=PlaylistTransfer.read(new ByteArrayInputStream(good.getBytes(StandardCharsets.UTF_8)));
                    check(list.name.equals(title)&&list.duplicates==1&&list.tracks.size()==2);
                    check(list.tracks.get(0).mid.equals("6716961204960512001")&&list.tracks.get(1).mid.equals("7714189045069498420"));
                    check(list.tracks.get(0).platform==QISHUI&&list.tracks.get(0).uri==null);
                    for(String bad:new String[]{good+"{}",good.replace("\"version\":1","\"version\":2"),
                            good.replace("\"version\":1","\"version\":\"1\""),good.replace("\"artist\":\"A\"","\"artist\":\"A\",\"url\":\"https://example.test/stream\""),
                            good.replace("\"title\":\"First\"","\"title\":\"First\",\"title\":\"Duplicate property\""),
                            good.replace("\"title\":\"First\"","\"title\":\"\\u202eFirst\""),header+"]}", "[]",
                            header+a+String.join("",Collections.nCopies(1000,","+a))+"]}"}){
                        try{PlaylistTransfer.read(new ByteArrayInputStream(bad.getBytes(StandardCharsets.UTF_8)));throw new AssertionError("bad transfer accepted");}
                        catch(PlaylistTransfer.Invalid expected){}
                    }
                    try{PlaylistTransfer.read(new ByteArrayInputStream(new byte[1024*1024+1]));throw new AssertionError("huge transfer accepted");}
                    catch(PlaylistTransfer.Invalid expected){}
                    try{PlaylistTransfer.read(new ByteArrayInputStream(new byte[]{(byte)0xC3,0x28}));throw new AssertionError("broken UTF-8 accepted");}
                    catch(PlaylistTransfer.Invalid expected){}
                    MusicLibrary db=new MusicLibrary(getTargetContext());
                    try{
                        String first=db.importPlaylistTransfer(list),second=db.importPlaylistTransfer(list);
                        check(first.equals(title)&&second.equals(title+" (2)"));
                        List<Playlist> results=db.playlists();
                        for(String name:new String[]{first,second}){
                            boolean found=false;
                            for(Playlist entry:results)if(entry.name.equals(name)){
                                found=true;
                                check(entry.ids.equals(Arrays.asList(list.tracks.get(0).id,list.tracks.get(1).id)));
                            }
                            check(found);
                        }
                        for(Playlist entry:results)if(entry.name.equals(first)||entry.name.equals(second))db.deletePlaylist(entry.id);
                    }finally{db.close();}
                    break;
                }
                case "listenLists":{
                    try(MusicLibrary db=new MusicLibrary(getTargetContext())){
                        Track local=new Track(17L,android.net.Uri.EMPTY,"同名","歌手","",10000,false,70L,false);
                        Track cloud=new Track(QQ,19L,"同名","歌手","",10000,"","m","",0,false,95L);
                        Track other=new Track(18L,android.net.Uri.EMPTY,"同名","歌手","",10000,false,80L,false);
                        local.sourceId=cloud.id;cloud.sourceId=local.id;
                        local.playCount=3;cloud.playCount=5;other.playCount=1;
                        java.util.Map<Long,Track> index=new java.util.HashMap<>();
                        for(Track t:new Track[]{cloud,local,other})index.put(t.id,t);
                        java.util.List<ListenSong> merged=ListenSong.merge(index.values(),index::get);
                        check(merged.size()==2 && merged.get(0).count==8 && merged.get(0).last==95);
                        check(merged.get(0).track(1)==local && merged.get(0).track(2)==cloud && merged.get(1).count==1);
                        ListenList first=new ListenList("QQ",18,"网络","");
                        ListenList second=new ListenList("",18,"本地","");
                        db.listStarted(first);db.listStarted(second);
                        db.increment(NETEASE.trackId(33),true,first);
                        db.increment(1,false,first);db.increment(1,false,second);
                        java.util.List<ListenList> lists=db.listHistory();
                        check(lists.size()==2);
                        for(ListenList ref:lists)check(ref.plays==(ref.source.isEmpty()?1:2) && ref.last>0);
                        java.util.Map<Long,ListenList> refs=new java.util.HashMap<>();
                        refs.put(4L,first);refs.put(7L,second);refs.put(8L,first);
                        String stored=ListenList.save(refs,java.util.Arrays.asList(4L,7L,8L));
                        refs.clear();ListenList.restore(refs,stored);
                        check(refs.size()==3 && refs.get(4L)==refs.get(8L) && refs.get(7L).source.isEmpty());
                    }
                    break;
                }
                case "profiles207":{
                    SharedPreferences audio=getTargetContext().getSharedPreferences("qaProfiles",0);
                    check(Quality.target(audio,QQ)==3 && Quality.target(audio,APPLE)==0);
                    audio.edit().putInt("audioQuality",0).putInt("videoAudioQuality",2).apply();
                    check(Quality.target(audio,QQ)==1 && Quality.target(audio,BILIBILI)==2);
                    for(MusicPlatform p:values())audio.edit().putInt("kbps."+p.name(),192).apply();
                    check(Quality.target(audio,QQ)==2 && Quality.target(audio,KUGOU)==0 &&
                            Quality.target(audio,NETEASE)==1 && Quality.target(audio,BILIBILI)==2);
                    audio.edit().putInt("kbps.QQ",0).putInt("tier.QQ",6).apply();
                    check(Quality.target(audio,QQ)==6 && Quality.target(audio,NETEASE)==1);
                    check(!Quality.label(QQ,6).contains("kbps") && !Quality.label(QISHUI,1).contains("kbps"));
                    check(Quality.label(QQ,3).contains("320 kbps"));
                    break;
                }
                case "media209":{
                    int checks=0;
                    for(MusicPlatform p:new MusicPlatform[]{NETEASE,QQ,KUGOU,APPLE}){
                        for(int type:new int[]{SearchMedia.LYRIC,SearchMedia.MV,SearchMedia.PODCAST,SearchMedia.VOICE,SearchMedia.EPISODE}){
                            if(!SearchMedia.supports(p,type))continue;
                            String term=type==SearchMedia.PODCAST || type==SearchMedia.EPISODE || type==SearchMedia.VOICE?
                                    (p==APPLE?"TED":"故事"):p==APPLE?"Adele":"周杰伦";
                            FusionSearch.Bucket b=FusionSearch.Bucket.fetch(p,type,term,0);
                            int count=b.items.size()+b.tracks.size();
                            report.putString(p.name()+type,count+(b.error==null?"":" "+b.error.getClass().getSimpleName()));
                            if(count>0)checks++;
                            if(p==NETEASE && type==SearchMedia.PODCAST && count>0){
                                CatalogItem.Detail first=SearchMedia.programs(b.items.get(0),0);
                                report.putInt("programs",first.songs.size());check(!first.songs.isEmpty());
                                if(first.nextOffset>0){
                                    CatalogItem.Detail next=SearchMedia.programs(b.items.get(0),first.nextOffset);
                                    check(!next.songs.isEmpty() && first.songs.get(0).id!=next.songs.get(0).id);
                                    report.putInt("morePrograms",next.songs.size());
                                }
                            }
                            if(type==SearchMedia.VOICE && count>0){
                                boolean playable=false;
                                for(Track t:b.tracks.subList(0,Math.min(3,b.tracks.size()))){
                                    try{playable=CloudMusic.playable(getTargetContext(),t,null,0)!=null;}
                                    catch(IOException ignored){}
                                    if(playable)break;
                                }
                                report.putBoolean("voiceStream",playable);check(playable);
                            }
                        }
                    }
                    check(checks==11);break;
                }
                case "fusion208":{
                    FusionSearch artists=new FusionSearch();
                    CatalogItem one=new CatalogItem(3,1,"","PIKASONIC","","");
                    CatalogItem other=new CatalogItem(3,2,"","PIKASONIC Cover","","");
                    CatalogItem two=new CatalogItem(3,3,"","Pikasonic","","");
                    CatalogItem unrelated=new CatalogItem(3,4,"","Unrelated","","");
                    for(MusicPlatform p:Arrays.asList(QQ,NETEASE)){
                        FusionSearch.Bucket b=new FusionSearch.Bucket();
                        b.items.addAll(p==QQ?Arrays.asList(one,other,unrelated):Arrays.asList(two));
                        b.rank(" PIKASONIC ",CatalogItem.ARTIST);artists.raw.put(p,b);
                    }
                    check(artists.rows(Arrays.asList(QQ,NETEASE),null,b->b.items).equals(Arrays.asList(one,two,other,unrelated)));
                    check(artists.rows(Arrays.asList(NETEASE,QQ),null,b->b.items).equals(Arrays.asList(two,one,other,unrelated)));
                    check(!SearchMedia.supports(BILIBILI,SearchMedia.ALL) && SearchMedia.supports(BILIBILI,SearchMedia.VIDEO));
                    check(!SearchMedia.supports(BILIBILI,CatalogItem.ARTIST));
                    check(Arrays.equals(SearchMedia.LIMITS,new int[]{2,10,5,2}));
                    List<MusicPlatform> order=Arrays.asList(QQ,NETEASE,APPLE,BILIBILI);
                    FusionSearch search=new FusionSearch();
                    java.util.Map<MusicPlatform,FusionSearch.Bucket> page=new java.util.EnumMap<>(MusicPlatform.class);
                    for(MusicPlatform p:order){search.raw.put(p,new FusionSearch.Bucket());page.put(p,new FusionSearch.Bucket());}
                    Track first=new Track(QQ,333,"Sea Sky","One & Two","A",182000,"","","",0);
                    Track second=new Track(NETEASE,333,"Sea-Sky","Two / One","B",181000,"","","",0);
                    Track live=new Track(NETEASE,334,"Sea Sky (Live)","One & Two","C",182000,"","","",0);
                    Track longVersion=new Track(APPLE,335,"SEA SKY","One & Two","D",199000,"","","",0);
                    Track video=new Track(BILIBILI,336,"Sea Sky","One & Two","E",182000,"","","",0);
                    page.get(QQ).tracks.add(first);
                    page.get(NETEASE).tracks.addAll(Arrays.asList(second,live));
                    page.get(APPLE).tracks.add(longVersion);
                    page.get(BILIBILI).tracks.add(video);
                    for(MusicPlatform p:order)search.raw.get(p).append(page.get(p));
                    check(search.merge(order,null,true).equals(Arrays.asList(first,longVersion,video,live)));
                    check(search.versions.get(first.id).equals(Arrays.asList(first,second)));
                    check(search.merge(order,null,false).size()==5);
                    check(search.merge(order,NETEASE,true).equals(Arrays.asList(second,live)));
                    check(search.merge(Arrays.asList(NETEASE,QQ),null,true).get(0)==second);
                    FusionSearch.Bucket later=new FusionSearch.Bucket(),qq=search.raw.get(QQ);
                    Track next=new Track(QQ,338,"New","Artist","",198000,"","","",0);
                    later.tracks.add(first);later.tracks.add(next);
                    later.error=new IOException();qq.append(later);
                    check(qq.ends.size()==1 && qq.error!=null && !qq.done);
                    later.error=null;qq.append(later);
                    check(search.merge(order,null,true).equals(Arrays.asList(first,longVersion,video,live,next)));
                    check(qq.ends.size()==2 && !qq.done && qq.error==null);
                    qq.append(later);
                    check(qq.done && qq.tracks.size()==2);
                    try(android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.create(null)){
                        ListeningDays.create(db);
                        ListenList a=new ListenList("QQ",14,"List A","");
                        ListenList b=new ListenList("",14,"List B","");
                        ListeningDays.add(db,500,first,a,6000);
                        ListeningDays.add(db,500,first,a,2000);
                        ListeningDays.add(db,500,first,b,3000);
                        ListeningDays.add(db,500,second,b,4000);
                        ListeningDays.add(db,499,live,null,523);
                        ListeningDays.add(db,493,first,a,1200);
                        ListeningDays today=new ListeningDays(db,500,0);
                        check(Arrays.equals(today.totals,new long[]{15000,523,0,0,0,0,0}));
                        check(today.songs.size()==2 && today.songs.get(0).ms==11000);
                        check(today.lists.size()==2 && today.lists.get(0).ms==8000);
                        check(new ListeningDays(db,500,1).songs.get(0).ms==523);
                    }
                    break;
                }
                case "downloadLedger":{
                    android.content.Context c=getTargetContext();
                    DownloadLedger ledger=new DownloadLedger(c);
                    Track song=new Track(NETEASE,741114L,"下载样例","演示歌手","",90000L,"","741114","",0);
                    DownloadLedger.Entry e=ledger.queue(song);
                    check(e!=null&&e.state==DownloadLedger.State.QUEUED&&ledger.queue(song)==null);
                    check(ledger.cancel(e)&&e.state==DownloadLedger.State.CANCELED&&!ledger.start(e));
                    e=ledger.queue(song);
                    check(ledger.start(e)&&e.state==DownloadLedger.State.RUNNING);
                    ledger.finish(e,null,"授权未通过");
                    check(e.state==DownloadLedger.State.FAILED);
                    DownloadLedger restored=new DownloadLedger(c);
                    check(restored.find(song.id).state==DownloadLedger.State.FAILED);
                    check(restored.find(song.id).detail.equals("授权未通过"));
                    e=restored.queue(song);
                    check(new DownloadLedger(c).find(song.id).state==DownloadLedger.State.FAILED);
                    check(restored.start(e));
                    restored.commit(e);check(!restored.cancel(e));
                    File f=File.createTempFile("validated-download",".txt",c.getCacheDir());
                    try{
                        try(FileOutputStream out=new FileOutputStream(f)){out.write(42);}
                        check(DownloadLedger.exists(c,android.net.Uri.fromFile(f)));
                        restored.finish(e,android.net.Uri.fromFile(f),null);
                        restored.missing(e);restored.verify(c);
                        check(e.state==DownloadLedger.State.COMPLETE);
                        restored.missing(e);e.uri=null;
                        Track local=new Track(41L,android.net.Uri.fromFile(f),"下载样例","演示歌手","",90000L,false,0,false);
                        check(!restored.restoreExisting(c,song,local));
                        local.sourceId=song.id;
                        check(restored.restoreExisting(c,song,local));
                        e=restored.find(song.id);
                        check(e.state==DownloadLedger.State.COMPLETE);
                        check(new DownloadLedger(c).find(song.id).state==DownloadLedger.State.COMPLETE);
                    }finally{f.delete();}
                    check(!DownloadLedger.exists(c,e.uri));
                    restored.missing(e);check(e.state==DownloadLedger.State.FAILED);
                    break;
                }
                case "downloadProgressFixture":DownloadProgressFixture.verify();break;
                case "downloadCommitFixture":{
                    android.content.Context c=getTargetContext();
                    File f=File.createTempFile("fixture-source-",".wav",c.getCacheDir());
                    android.net.Uri published=null;
                    MusicLibrary db=new MusicLibrary(c);
                    try{
                        int rate=22050, samples=rate, pcm=samples*2;
                        java.nio.ByteBuffer bytes=java.nio.ByteBuffer.allocate(44+pcm).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                        bytes.put("RIFF".getBytes(StandardCharsets.US_ASCII));bytes.putInt(36+pcm);
                        bytes.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII));bytes.putInt(16);
                        bytes.putShort((short)1).putShort((short)1).putInt(rate).putInt(rate*2)
                                .putShort((short)2).putShort((short)16);
                        bytes.put("data".getBytes(StandardCharsets.US_ASCII));bytes.putInt(pcm);
                        for(int i=0;i<samples;i++)bytes.putShort((short)(3000*Math.sin(440*2*Math.PI*i/rate)));
                        try(FileOutputStream out=new FileOutputStream(f)){out.write(bytes.array());}
                        Track local=new Track(818001234L,android.net.Uri.fromFile(f),
                                "合成发布验证","仅测试","",1000L,false,0L,false);
                        java.util.concurrent.atomic.AtomicInteger gates=new java.util.concurrent.atomic.AtomicInteger();
                        int initial=db.all().size();
                        boolean blocked=false;
                        try{
                            MusicFiles.publish(c,local,true,db,()->{
                                gates.incrementAndGet();throw new java.io.InterruptedIOException("fixture canceled publication");
                            });
                        }catch(java.io.InterruptedIOException expected){blocked=true;}
                        check(blocked&&gates.get()==1&&db.all().size()==initial);
                        MusicFiles.Published ready=MusicFiles.publish(c,local,true,db,gates::incrementAndGet);
                        published=ready.uri;
                        check(ready.imported&&gates.get()==2&&DownloadLedger.exists(c,published)&&db.all().size()==initial+1);
                        Track remote=new Track(741115L,local.title,local.artist,"",1000L,"");
                        db.register(remote,published,1000);
                        long original=db.savedCloud().get(remote.id).sourceId;
                        android.net.Uri stale=android.net.Uri.parse("content://media/external/audio/media/987654321000");
                        db.getWritableDatabase().execSQL("UPDATE tracks SET uri=? WHERE id=?",new Object[]{stale.toString(),original});
                        DownloadLedger records=new DownloadLedger(c);
                        DownloadLedger.Entry entry=records.queue(remote);
                        records.finish(entry,stale,null);records.verify(c);
                        check(entry.state==DownloadLedger.State.FAILED);
                        check(records.repairMissing(c,db,db.all()));
                        check(entry.state==DownloadLedger.State.COMPLETE&&published.equals(entry.uri));
                        check(db.all().stream().anyMatch(row->row.id==original&&row.uri.equals(ready.uri)));
                    }finally{
                        if(published!=null)c.getContentResolver().delete(published,null,null);
                        db.close();f.delete();
                    }
                    break;
                }
                case "pinnedCoverDisk":{
                    android.content.Context c=getTargetContext();
                    String url="https://fixture.douyinpic.com/cache-only/";
                    java.lang.reflect.Method digest=CoverStore.class.getDeclaredMethod("digest",String.class);
                    digest.setAccessible(true);
                    File dir=CoverStore.directory(c);
                    if(!dir.exists())check(dir.mkdirs());
                    File thumb=new File(dir,(String)digest.invoke(null,"256:"+url)+".jpg");
                    File wrongTier=new File(dir,(String)digest.invoke(null,"768:"+url)+".jpg");
                    android.graphics.Bitmap tile=android.graphics.Bitmap.createBitmap(24,24,android.graphics.Bitmap.Config.ARGB_8888);
                    try{
                        check(CoverStore.cachedThumbnail(c,CoverStore.thumbnailKey(url))==null);
                        try(FileOutputStream out=new FileOutputStream(wrongTier)){
                            check(tile.compress(android.graphics.Bitmap.CompressFormat.JPEG,92,out));
                        }
                        check(CoverStore.cachedThumbnail(c,CoverStore.thumbnailKey(url))==null);
                        try(FileOutputStream out=new FileOutputStream(thumb)){out.write(new byte[]{1,4,7,9});}
                        check(CoverStore.cachedThumbnail(c,CoverStore.thumbnailKey(url))==null);
                        try(FileOutputStream out=new FileOutputStream(thumb)){
                            check(tile.compress(android.graphics.Bitmap.CompressFormat.JPEG,92,out));
                        }
                        String key=CoverStore.thumbnailKey(url);
                        check(CoverStore.cachedThumbnail(c,key)!=null);
                        check(CoverStore.load(c,url,256)!=null);
                        check(thumb.delete()&&CoverStore.load(c,url,256)!=null);
                        check(PinnedCache.publicArtwork(url+"?signature=fixture",QISHUI).isEmpty());
                    }finally{tile.recycle();thumb.delete();wrongTier.delete();}
                    break;
                }
                case "pinnedCache":{
                    android.content.Context c=getTargetContext();
                    check(PinnedCache.fresh(1,PinnedCache.TTL)
                            &&!PinnedCache.fresh(1,PinnedCache.TTL+1));
                    PinnedCache cache=new PinnedCache(c);
                    Track soda=new Track(QISHUI,12345,"公开歌曲","演示","",80000,"","6716961204960512001","",0);
                    PinnedCache.Scope open=new PinnedCache.Scope(QISHUI,768577000L);
                    check(open.anonymous);
                    int old=cache.epoch(open);
                    check(cache.write(open,old,Collections.singletonList(soda)));
                    PinnedCache restored=new PinnedCache(c);
                    List<Track> tracks=restored.read(open);
                    check(tracks!=null&&tracks.size()==1&&tracks.get(0).mid.equals(soda.mid));
                    check(PinnedCache.sameRows(tracks,Collections.singletonList(soda)));
                    check(!PinnedCache.sameRows(tracks,Collections.emptyList()));
                    File file=new File(new File(c.getCacheDir(),"pinned-catalog-v1"),open.key()+".json");
                    check(file.isFile()&&file.length()>0);
                    String json="{\"saved\":1,\"tracks\":[{}]}";
                    try(FileOutputStream out=new FileOutputStream(file)){out.write(json.getBytes(StandardCharsets.UTF_8));}
                    check(new PinnedCache(c).read(open)==null);
                    cache.remove(QISHUI,open.id);
                    check(!cache.write(open,old,Collections.singletonList(soda)));
                    check(cache.read(open)==null);
                    MusicAccount sample=new MusicAccount(BILIBILI,"fiction","101","演示",0);
                    MusicAccount.accept(sample,sample.seal());
                    PinnedCache.Scope locked=new PinnedCache.Scope(BILIBILI,156L);
                    Track video=new Track(BILIBILI,11234,"私有列表样例","","",50000,"https://i0.hdslb.com/test.jpg","BV1111111111","1",0);
                    check(!locked.anonymous);
                    check(cache.write(locked,cache.epoch(locked),Collections.singletonList(video)));
                    check(new PinnedCache(c).read(locked).get(0).artworkUrl.equals(video.artworkUrl));
                    String signed="https://i0.hdslb.com/test.jpg?signature=fixture";
                    Track temporary=new Track(BILIBILI,11234,"私有列表样例","","",50000,signed,"BV1111111111","1",0);
                    check(!PinnedCache.sameRows(cache.read(locked),Collections.singletonList(temporary)));
                    check(cache.write(locked,cache.epoch(locked),Collections.singletonList(temporary)));
                    Track recovered=new PinnedCache(c).read(locked).get(0);
                    check(recovered.artworkUrl.isEmpty()&&recovered.cachedThumbnail.equals(CoverStore.thumbnailKey(signed)));
                    MusicAccount other=new MusicAccount(BILIBILI,"fiction2","102","演示 2",0);
                    MusicAccount.accept(other,other.seal());
                    check(!locked.current()&&new PinnedCache(c).read(new PinnedCache.Scope(BILIBILI,156L))==null);
                    MusicAccount.forget(BILIBILI);cache.dropPrivate(BILIBILI);
                    check(cache.read(new PinnedCache.Scope(BILIBILI,156L))==null);
                    MusicAccount.accept(sample,sample.seal());
                    check(new PinnedCache(c).read(new PinnedCache.Scope(BILIBILI,156L))==null);
                    MusicAccount.forget(BILIBILI);
                    break;
                }
                case "biliFixtures":
                    biliFixtures();
                    break;
                case "catalogFixtures":
                    catalogFixtures();
                    break;
                case "mediaFixtures":
                    mediaFixtures();
                    break;
                case "biliVideo":{
                    report.putString("step","catalog");
                    java.util.List<Track> videos=Bilibili.songs(0,0,"");
                    check(!videos.isEmpty());
                    report.putString("step","parts");
                    Track first=Bilibili.parts(videos.get(0)).get(0);
                    report.putString("step","audio");
                    String audio=Bilibili.stream(getTargetContext(),first,false);
                    check(audio!=null);
                    report.putString("step","video");
                    check(Bilibili.stream(getTargetContext(),first,true)!=null);
                    break;
                }
                case "biliParts":{
                    java.util.List<Track> videos=Bilibili.songs(0,0,"https://www.bilibili.com/video/BV1qW4y1a7fU/");
                    java.util.List<Track> parts=Bilibili.parts(videos.get(0));
                    check(parts.size()>1 && !parts.get(0).mediaMid.equals(parts.get(1).mediaMid));
                    check(Bilibili.stream(getTargetContext(),parts.get(1),false)!=null);
                    report.putInt("parts",parts.size());
                    break;
                }
                case "biliDownload":case "videoDownload":{
                    android.content.Context c=getTargetContext();
                    boolean video=phase.equals("videoDownload");
                    c.getSharedPreferences("sound",0).edit().putInt("videoDownload",video?1:0).putInt("videoQuality",0).apply();
                    Track shortVideo=null;
                    for(Track t:Bilibili.songs(0,0,"")){
                        if(t.duration>=15000 && t.duration<=180000 && (shortVideo==null || t.duration<shortVideo.duration))shortVideo=t;
                    }
                    check(shortVideo!=null);
                    Track song=Bilibili.parts(shortVideo).get(0);
                    check(song.duration>0 && song.duration<=180000);
                    report.putLong("expectedMs",song.duration);
                    try(MusicLibrary db=new MusicLibrary(c)){
                        int before=db.all().size();
                        MusicFiles.save(c,song,false,db);
                        Track out=db.all().get(before);
                        try{
                            check(out.video==video);
                            check(db.savedCloud().get(song.id).sourceId==out.id && out.sourceId==song.id);
                            android.media.MediaPlayer mp=new android.media.MediaPlayer();
                            try{
                                mp.setDataSource(c,out.uri);mp.prepare();
                                report.putInt("localMs",mp.getDuration());
                                if(video)check(mp.getVideoWidth()>0 && mp.getVideoHeight()>0);
                                check(Math.abs(mp.getDuration()-song.duration)<4000);
                            }finally{mp.release();}
                        }finally{
                            if("content".equals(out.uri.getScheme()))c.getContentResolver().delete(out.uri,null,null);
                            else if("file".equals(out.uri.getScheme()))new java.io.File(out.uri.getPath()).delete();
                            db.remove(out.id);
                        }
                        check(db.all().size()==before);
                    }
                    break;
                }
                case "biliSearch":
                    check(!Bilibili.songs(0,0,"钢琴").isEmpty());
                    break;
                case "biliUsers":{
                    report.putString("step","users");
                    java.util.List<CatalogItem> users=Bilibili.users("哔哩哔哩");
                    check(!users.isEmpty());
                    report.putInt("users",users.size());break;
                }
                case "biliUploads":{
                    check(!Bilibili.uploads(8047632L).isEmpty());break;
                }
                case "catalogNet":case "catalogQQ":
                    MusicPlatform source=phase.equals("catalogNet")?NETEASE:QQ;
                    for(int type=1;type<=3;type++){
                        report.putInt("category",type);
                        java.util.List<CatalogItem> found=CatalogItem.search(source,type,"Coldplay");
                        check(!found.isEmpty());
                        if(type>1)check(!found.get(0).load(source).songs.isEmpty());
                    }
                    break;
                case "qualityQQ":case "qualityNet":{
                    MusicPlatform provider=phase.equals("qualityQQ")?QQ:NETEASE;
                    check(MusicAccount.current(provider)==null);
                    java.util.List<Track> rows=CloudMusic.songs(provider,0,0L,"");
                    rows=rows.subList(0,Math.min(20,rows.size()));
                    report.putInt("catalog",rows.size());
                    AudioProfile profile=Quality.profile(provider);
                    boolean playable=false;
                    for(int n:new int[]{profile.match(128),profile.match(192),profile.match(320),profile.highest()}){
                        java.util.Map<Long,Quality.Source> urls=provider==QQ?QQMusic.streams(rows,n):
                                CloudMusic.streams(getTargetContext(),rows,n);
                        int complete=0,exact=0;
                        for(Track track:rows){
                            Quality.Source src=urls.get(track.cloudId);
                            if(src==null || src.preview)continue;
                            complete++;
                            if(src.reportedLevel==n)exact++;
                            if(!playable && n==profile.match(320)){
                                Quality.Source ok=CloudMusic.playable(getTargetContext(),track,src,n);
                                if(ok!=null && !ok.preview){
                                    playable=true;report.putString("checked",Quality.label(provider,ok.reportedLevel));
                                }
                            }
                        }
                        report.putString("level"+n,"full="+complete+" matched="+exact);
                    }
                    if(!playable){
                        java.util.Map<Long,Quality.Source> found=CloudMusic.streams(getTargetContext(),rows,profile.match(320));
                        for(Track track:rows){
                            Quality.Source src=found.get(track.cloudId);
                            if(src==null || src.preview)continue;
                            Quality.Source ok=CloudMusic.playable(getTargetContext(),track,src,profile.match(320));
                            if(ok!=null && !ok.preview){
                                playable=true;report.putString("fallback",Quality.label(provider,ok.reportedLevel));break;
                            }
                        }
                    }
                    check(playable);break;
                }
                case "neteaseFixtures":
                    neteaseFixtures();
                    break;
                case "qqFixtures":
                    qqFixtures();
                    break;
                case "write":
                    QishuiTransport.enabled=true; // also test sealed storage with the synthetic provider
                    for(MusicPlatform p:values()){
                        if(p==APPLE){
                            try{new MusicAccount(p,"fixture","100","sample",2);throw new AssertionError();}
                            catch(IOException unsupported){check(!MusicAccount.saved(p));}
                            continue;
                        }
                        MusicAccount sample=new MusicAccount(p,"fixture-"+p.name(),"100","sample",2);
                        MusicAccount.accept(sample,sample.seal());
                        String raw=store.getString(p.name(),"");
                        check(!raw.isEmpty() && !raw.contains("fixture-") && !raw.contains("sample"));
                    }
                    break;
                case "read":
                    QishuiTransport.enabled=true; // also test sealed storage with the synthetic provider
                    for(MusicPlatform p:values()){
                        MusicAccount account=MusicAccount.current(p);
                        if(p==APPLE){check(account==null && !MusicAccount.saved(p));continue;}
                        check(account!=null && account.platform==p && account.token.equals("fixture-"+p.name()));
                        if(p.additional()){
                            try{account.cookies();throw new AssertionError();}catch(IllegalStateException separate){}
                            continue;
                        }
                        check(account.cookies().contains(p==BILIBILI?"SESSDATA=":p==QQ?"qm_keyst=":"MUSIC_U="));
                        check(!account.cookies().contains(p.other().name()));
                    }
                    MusicAccount.forget(NETEASE);
                    check(MusicAccount.current(NETEASE)==null && MusicAccount.saved(QQ));
                    break;
                case "separation":
                    QishuiTransport.enabled=true; // also test sealed storage with the synthetic provider
                    check(!MusicAccount.saved(NETEASE) && MusicAccount.current(QQ)!=null);
                    store.edit().putString("NETEASE",store.getString("QQ",null)).commit();
                    check(MusicAccount.current(NETEASE)==null);
                    for(MusicPlatform provider:values())MusicAccount.forget(provider);
                    break;
                case "clear":
                    QishuiTransport.enabled=true; // also test sealed storage with the synthetic provider
                    for(MusicPlatform p:values())check(!MusicAccount.saved(p) && MusicAccount.current(p)==null);
                    break;
                case "BILIBILI":case "NETEASE":case "QQ":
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
            if(error instanceof CloudMusic.StreamError)report.putString("stage",error.getMessage());
            if(error instanceof MusicHttp.HttpError)report.putInt("http",((MusicHttp.HttpError)error).status);
            if(error instanceof ScanLogin.Failure)report.putString("stage",error.getMessage());
            finish(0,report);
        }
    }
}
