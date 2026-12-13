package io.github.queqian1961.relaxer;

import android.graphics.*;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.regex.*;

import static io.github.queqian1961.relaxer.MusicHttp.*;

/** A short-lived challenge. All operations run sequentially on a worker. */
final class ScanLogin {
    private static final String QR="https://ssl.ptlogin2.qq.com/";
    private final NeteaseApi net;
    static final class Failure extends IOException {
        Failure(String hint){super(hint);}
    }
    private static final String CALLBACK="https://y.qq.com/portal/wx_redirect.html?login_type=1&surl=https://y.qq.com/";
    private static final Pattern ARG=Pattern.compile("'((?:\\\\.|[^'])*)'");
    private static native int[] encode(String link);
    final MusicPlatform platform;
    private String key;
    private final Map<String,String> qq=new HashMap<>();
    private MusicAccount account;
    enum State {WAIT, SCANNED, EXPIRED, CANCELED, APPROVED}
    ScanLogin(MusicPlatform p,android.content.Context context){
        platform=p;
        net=p==MusicPlatform.NETEASE?new NeteaseApi(context):null;
    }
    Bitmap start() throws IOException,JSONException {
        if(platform==MusicPlatform.NETEASE){
            key=net.start();
            System.loadLibrary("relaxerqr");
            int[] pixels=encode(NET+"/login?codekey="+key);
            if(pixels==null)throw new IOException();
            int n=(int)Math.sqrt(pixels.length);
            Bitmap qr=Bitmap.createBitmap(pixels,n,n,Bitmap.Config.ARGB_8888);
            return Bitmap.createScaledBitmap(qr,n*10,n*10,false);
        }
        Reply result=fetch(QR+"ptqrshow?appid=716027609&e=2&l=M&s=3&d=72&v=4&daid=383&pt_3rd_aid=100497308&t="
                +Math.random(),null,null,256*1024);
        key=result.cookies.get("qrsig");
        if(key==null || key.isEmpty())throw new IOException();
        Bitmap qr=BitmapFactory.decodeByteArray(result.bytes,0,result.bytes.length);
        if(qr==null)throw new IOException();
        return qr;
    }
    State neteaseState(Reply reply) throws IOException,JSONException {
        int code=reply.json().optInt("code",-1);
        switch(code){
            case 800:return State.EXPIRED;
            case 801:return State.WAIT;
            case 802:return State.SCANNED;
            case 803:
                try{account=new MusicAccount(MusicPlatform.NETEASE,reply.cookies.get("MUSIC_U"),"0","",0);}
                catch(IOException invalid){throw new Failure("网易云已确认，但未返回有效会话，请重新扫码");}
                return State.APPROVED;
            default:throw NeteaseApi.rejected(code);
        }
    }
    State poll() throws IOException,JSONException {
        if(platform==MusicPlatform.NETEASE)return neteaseState(net.poll(key));
        Reply reply=fetch(QR+"ptqrlogin?u1="+Uri.encode("https://graph.qq.com/oauth2.0/login_jump")
                +"&ptqrtoken="+QQMusic.hash(key,0)+"&ptredirect=0&h=1&t=1&g=1&from_ui=1&ptlang=2052&action=0-0-"
                +System.currentTimeMillis()+"&js_ver=20102616&js_type=1&pt_uistyle=40&aid=716027609&daid=383"
                +"&pt_3rd_aid=100497308&has_onekey=1",null,"qrsig="+key,256*1024);
        Matcher args=ARG.matcher(reply.text());
        if(!args.find())throw new IOException();
        switch(args.group(1)){
            case "65":return State.EXPIRED;
            case "66":return State.WAIT;
            case "67":return State.SCANNED;
            case "68":return State.CANCELED;
            case "0":
                if(!args.find() || !args.find())throw new IOException();
                qq.putAll(reply.cookies);
                account=authorize(Uri.parse(args.group(1)));
                return State.APPROVED;
            default:throw new IOException();
        }
    }
    interface Step<T> { T run() throws IOException,JSONException; }
    <T> T withRetry(Step<T> request,String hint) throws InterruptedException,Failure {
        for(int attempt=0;;attempt++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            try{return request.run();}
            catch(Failure rejected){throw rejected;}
            catch(IOException | JSONException unavailable){
                if(platform!=MusicPlatform.NETEASE || attempt>=2)throw new Failure(hint);
                Thread.sleep(1500L*(attempt+1));
            }
        }
    }
    MusicAccount verify() throws IOException,JSONException {
        MusicAccount verified=account.verified();
        if(verified==null)throw new Failure("已确认扫码，但账号验证未通过，请重新扫码");
        return verified;
    }
    private String qqCookies(boolean graph){
        StringJoiner values=new StringJoiner("; ");
        for(String name:new String[]{"uin","skey","p_uin","p_skey","pt4_token","pt2gguin","ptcz"}){
            if(!graph && name.startsWith("p_"))continue;
            String value=qq.get(name);
            if(value!=null)values.add(name+"="+value);
        }
        return values.toString();
    }
    private MusicAccount authorize(Uri callback) throws IOException,JSONException {
        String id=callback.getQueryParameter("uin"),signature=callback.getQueryParameter("ptsigx");
        if(id==null || !id.matches("[0-9]+") || signature==null || signature.isEmpty())throw new IOException();
        String url="https://ssl.ptlogin2.graph.qq.com/check_sig?uin="+id+"&pttype=1&service=ptqrlogin&nodirect=0&ptsigx="
                +Uri.encode(signature)+"&s_url="+Uri.encode("https://graph.qq.com/oauth2.0/login_jump")
                +"&ptlang=2052&ptredirect=100&aid=716027609&daid=383&j_later=0&low_login_hour=0&regmaster=0"
                +"&pt_login_type=3&pt_aid=0&pt_aaid=16&pt_light=0&pt_3rd_aid=100497308";
        for(int n=0;n<4;n++){
            Reply next=fetch(url,null,qqCookies(false),MAX_JSON);
            qq.putAll(next.cookies);
            if(qq.containsKey("p_skey") || next.location==null)break;
            Uri location=Uri.parse(next.location);
            if(!"https".equals(location.getScheme()) || !"graph.qq.com".equals(location.getHost())
                    || location.getEncodedUserInfo()!=null || location.getPort()!=-1)throw new IOException();
            url=next.location;
        }
        String auth=qq.get("p_skey");
        if(auth==null)throw new IOException();
        String state=UUID.randomUUID().toString();
        String form="response_type=code&client_id=100497308&redirect_uri="+Uri.encode(CALLBACK)
                +"&scope=get_user_info&state="+state+"&switch=&from_ptlogin=1&src=1&update_auth=1"
                +"&g_tk="+QQMusic.hash(auth,5381)+"&auth_time="+System.currentTimeMillis()+"&ui="+UUID.randomUUID();
        Reply grant=fetch("https://graph.qq.com/oauth2.0/authorize",form,qqCookies(true),MAX_JSON);
        qq.clear();
        if(grant.location==null)throw new IOException();
        Uri target=Uri.parse(grant.location);
        String code=target.getQueryParameter("code");
        if(!"https".equals(target.getScheme()) || !"y.qq.com".equals(target.getHost())
                || !"/portal/wx_redirect.html".equals(target.getPath())
                || !state.equals(target.getQueryParameter("state")) || code==null || code.isEmpty())throw new IOException();
        JSONObject response=QQMusic.call("QQConnectLogin.LoginServer","QQLogin",new JSONObject().put("code",code),null);
        if(response.optInt("code",-1)!=0)throw new IOException();
        JSONObject data=response.getJSONObject("data");
        return new MusicAccount(platform,data.getString("musickey"),data.getString("musicid"),data.optString("nick"),
                data.optInt("loginType",2));
    }
}
