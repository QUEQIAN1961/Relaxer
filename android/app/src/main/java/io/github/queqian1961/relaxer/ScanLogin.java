package io.github.queqian1961.relaxer;

import android.graphics.*;
import android.net.Uri;
import android.os.SystemClock;
import org.json.*;
import java.io.*;
import java.net.*;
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
    private Uri approvedCallback;
    private final Map<String,String> qq=new HashMap<>();
    private MusicAccount account;
    enum State {WAIT, SCANNED, EXPIRED, CANCELED, APPROVED}
    ScanLogin(MusicPlatform p,android.content.Context context){
        platform=p;
        net=p==MusicPlatform.NETEASE?new NeteaseApi(context):null;
    }
    Bitmap start() throws IOException,JSONException {
        if(platform==MusicPlatform.QISHUI)throw QishuiClient.unsupported(0);
        if(platform!=MusicPlatform.QQ){
            String link;
            if(platform==MusicPlatform.KUGOU){
                if(KugouApi.desktop()){
                    key=KugouDesktop.challenge();link=KugouDesktop.link(key);
                }else{
                    JSONObject data=KugouApi.data(KugouApi.call("/qr",null,new JSONObject()));
                    key=data.isNull("ticket")?"":data.getString("ticket");link=data.getString("qrcode");
                }
                Uri target=Uri.parse(link);
                if(key.isEmpty() || !"https".equals(target.getScheme()) ||
                        target.getHost()==null || !(target.getHost().equals("kugou.com") || target.getHost().endsWith(".kugou.com")))
                    throw new Failure("酷狗二维码无效，请刷新");
            }else if(platform==MusicPlatform.BILIBILI){
                link=biliLink(biliRequest(null).json());
            }else{
                key=net.start();link=NET+"/login?codekey="+key;
            }
            System.loadLibrary("relaxerqr");
            int[] pixels=encode(link);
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
    static boolean biliPage(Uri url,boolean mainFrame){
        if(!"https".equals(url.getScheme()))return false;
        String host=url.getEncodedAuthority();
        return "passport.bilibili.com".equals(host) || "account.bilibili.com".equals(host)
                || "m.bilibili.com".equals(host) || "www.bilibili.com".equals(host)
                || !mainFrame && ("api.geetest.com".equals(host) || "static.geetest.com".equals(host));
    }
    static String biliSession(String header){
        if(header!=null)for(String pair:header.split(";")){
            String item=pair.trim();
            if(item.startsWith("SESSDATA=") && item.length()>9)return item.substring(9);
        }
        return null;
    }
    private static Reply biliRequest(String key)throws IOException{
        String operation=key==null?"generate?":"poll?qrcode_key="+Uri.encode(key)+"&";
        try{return fetch(Bilibili.QR+operation+"source=main-fe-header",null,null,MAX_JSON);}
        catch(HttpError error){
            if(Bilibili.needsVerification(error))throw new Failure("哔哩哔哩要求验证，请使用官方网页登录");
            throw error;
        }
    }
    private static int biliCode(JSONObject reply)throws Failure{
        int code=reply.optInt("code",-1);
        if(Bilibili.signatureRejected(reply))throw new Failure("哔哩哔哩未通过扫码签名校验，请刷新或使用官方网页登录");
        if(code==-352 || code==-412)throw new Failure("哔哩哔哩要求验证，请使用官方网页登录");
        return code;
    }
    private static JSONObject biliData(JSONObject reply)throws Failure{
        int code=biliCode(reply);
        JSONObject data=reply.optJSONObject("data");
        if(code!=0 || data==null)throw new Failure("哔哩哔哩登录响应异常（"+code+"），请刷新重试");
        return data;
    }
    // Keep the QR link byte-for-byte. Its key and the polling key must represent the same challenge.
    String biliLink(JSONObject reply)throws Failure{
        JSONObject data=biliData(reply);
        String link=data.optString("url"),id=data.optString("qrcode_key");
        Uri uri=Uri.parse(link);
        boolean current="account.bilibili.com".equals(uri.getEncodedAuthority())
                && "/h5/account-h5/auth/scan-web".equals(uri.getEncodedPath());
        boolean legacy="passport.bilibili.com".equals(uri.getEncodedAuthority())
                && "/qrcode/h5/login".equals(uri.getEncodedPath());
        if(!"https".equals(uri.getScheme()) || !(current || legacy) || uri.getFragment()!=null
                || !id.matches("[a-zA-Z0-9_-]{1,128}") ||
                !uri.getQueryParameters(current?"qrcode_key":"oauthKey").equals(Collections.singletonList(id)))
            throw new Failure("哔哩哔哩二维码不匹配，请刷新重试");
        key=id;
        return link;
    }
    State biliState(Reply reply)throws IOException,JSONException{
        int code=biliCode(biliData(reply.json()));
        switch(code){
            case 86101:return State.WAIT;
            case 86090:return State.SCANNED;
            case 86038:return State.EXPIRED;
            case 0:
                try{account=new MusicAccount(MusicPlatform.BILIBILI,reply.cookies.get("SESSDATA"),"0","",0);}
                catch(IOException invalid){throw new Failure("扫码已确认，但未收到有效会话，请使用官方网页登录");}
                return State.APPROVED;
            default:throw new Failure("哔哩哔哩扫码未完成（"+code+"），请刷新重试");
        }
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
    State desktopState(JSONObject result)throws IOException{
        String state=result.optString("status");
        switch(state){
            case "0":case "5":case "expired":return State.EXPIRED;
            case "3":case "refused":case "canceled":return State.CANCELED;
            case "1":case "new":return State.WAIT;
            case "2":case "scanned":return State.SCANNED;
            case "4":
                String uid=Kugou.text(result,"userid"),token=Kugou.text(result,"token");
                if(!uid.matches("[1-9][0-9]{0,17}") || token.isEmpty())
                    throw new Failure("酷狗未返回完整登录信息，请重新扫码");
                String name=KugouDesktop.profileName(result);
                account=new MusicAccount(platform,token,uid,name.isEmpty()?"酷狗账号 "+uid:name,
                        KugouDesktop.member(result)?1:0,KugouDesktop.picture(result));
                return State.APPROVED;
            default:throw new Failure("酷狗扫码状态异常，请刷新二维码");
        }
    }
    State kugouState(JSONObject reply)throws IOException,JSONException{
        switch(reply.getInt("error_code")){
            case 200300:case 200304:return State.WAIT;
            case 200301:return State.SCANNED;
            case 200302:return State.EXPIRED;
            case 200303:return State.CANCELED;
            default:
                JSONObject result=KugouApi.data(reply);
                if(result.isNull("token") || result.isNull("userid") || result.optLong("userid")<=0 ||
                        result.optLong("expire",Long.MAX_VALUE)<=System.currentTimeMillis()/1000)
                    throw new Failure("酷狗未返回有效账号，请重新扫码");
                account=new MusicAccount(platform,result.getString("token"),result.getString("userid"),"",0);
                return State.APPROVED;
        }
    }
    synchronized State poll() throws IOException,JSONException {
        if(platform==MusicPlatform.QISHUI)throw QishuiClient.unsupported(0);
        if(platform==MusicPlatform.KUGOU && account!=null)return State.APPROVED;
        if(platform==MusicPlatform.KUGOU)return KugouApi.desktop()?desktopState(KugouDesktop.poll(key)):kugouState(KugouApi.call("/poll",null,new JSONObject().put("ticket",key)));
        if(platform==MusicPlatform.BILIBILI){
            return biliState(biliRequest(key));
        }
        if(platform==MusicPlatform.NETEASE)return neteaseState(net.poll(key));
        Reply reply=fetch(QR+"ptqrlogin?u1="+Uri.encode("https://graph.qq.com/oauth2.0/login_jump")
                +"&ptqrtoken="+QQMusic.hash(key,0)+"&ptredirect=0&h=1&t=1&g=1&from_ui=1&ptlang=2052&action=0-0-"
                +System.currentTimeMillis()+"&js_ver=20102616&js_type=1&pt_uistyle=40&aid=716027609&daid=383"
                +"&pt_3rd_aid=100497308&has_onekey=1",null,"qrsig="+key,256*1024);
        return qqState(reply);
    }
    State qqState(Reply reply) throws Failure {
        Matcher args=ARG.matcher(reply.text());
        if(!args.find() || !args.group(1).matches("-?[0-9]{1,8}"))
            throw new Failure("无法识别QQ扫码响应，请刷新二维码");
        switch(args.group(1)){
            case "65":return State.EXPIRED;
            case "66":return State.WAIT;
            case "67":return State.SCANNED;
            case "68":return State.CANCELED;
            case "0":
                if(!args.find() || !args.find())throw new Failure("QQ已确认，但未返回授权信息，请重新扫码");
                // This is a quoted JavaScript argument, not necessarily a literal URL.
                approvedCallback=Uri.parse(args.group(1).replace("\\/","/").replace("\\x26","&")
                        .replace("\\u0026","&").replace("&amp;","&").replace("\\x3d","=").replace("\\x3D","="));
                qq.putAll(reply.cookies);
                return State.APPROVED;
            default:throw new Failure("QQ未完成扫码（"+args.group(1)+"），请刷新二维码重试");
        }
    }
    // A missed poll does not invalidate a live QQ challenge. Never poll again after approval.
    State waitForStatus(long expires,Runnable reconnecting) throws Failure,InterruptedException {
        if(platform!=MusicPlatform.QQ)return withRetry(this::poll,"无法查询扫码状态，请检查网络后刷新");
        return waitForQQ(this::poll,expires,reconnecting);
    }
    State waitForQQ(Step<State> query,long expires,Runnable reconnecting) throws Failure,InterruptedException {
        long backoff=1500;
        while(SystemClock.elapsedRealtime()<expires){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            try{return query.run();}
            catch(Failure rejected){throw rejected;}
            catch(JSONException invalid){throw new Failure("QQ扫码响应异常，请刷新二维码");}
            catch(IOException unavailable){
                if(!retryable(unavailable))throw connectionFailure("QQ扫码查询",unavailable);
                long left=expires-SystemClock.elapsedRealtime();
                if(left<=0)break;
                reconnecting.run();
                Thread.sleep(Math.min(left,backoff));
                backoff=Math.min(5500,backoff*2);
            }
        }
        return State.EXPIRED;
    }
    private static boolean retryable(IOException error){
        if(error instanceof HttpError){
            int status=((HttpError)error).status;
            return status==408 || status>=500 && status<600;
        }
        return !(error instanceof javax.net.ssl.SSLHandshakeException
                || error instanceof javax.net.ssl.SSLPeerUnverifiedException);
    }
    private static Failure connectionFailure(String step,IOException error){
        if(error instanceof HttpError)return new Failure(step+"失败（HTTP "+((HttpError)error).status+"），请稍后重试");
        if(error instanceof UnknownHostException)return new Failure(step+"时域名解析失败，请检查网络");
        if(error instanceof SocketTimeoutException)return new Failure(step+"超时，请稍后重试");
        return new Failure(step+"连接失败，请检查网络后重试");
    }
    interface Step<T> { T run() throws IOException,JSONException; }
    <T> T withRetry(Step<T> request,String hint) throws InterruptedException,Failure {
        for(int attempt=0;;attempt++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            try{return request.run();}
            catch(Failure rejected){throw rejected;}
            catch(IOException | JSONException unavailable){
                if(platform==MusicPlatform.BILIBILI && unavailable instanceof IOException
                        && Bilibili.needsVerification((IOException)unavailable))
                    throw new Failure("哔哩哔哩要求验证，请使用官方网页登录");
                if(platform==MusicPlatform.QQ && unavailable instanceof IOException
                        && !retryable((IOException)unavailable))throw connectionFailure("QQ音乐", (IOException)unavailable);
                if(attempt>=2)throw new Failure(hint);
                Thread.sleep(1500L*(attempt+1));
            }
        }
    }
    MusicAccount verify() throws IOException,JSONException {
        if(platform==MusicPlatform.QISHUI)throw QishuiClient.unsupported(0);
        if(account==null)throw new Failure("未取得音乐账号，请重新扫码");
        // The desktop QR confirmation itself returns the verified identity. Catalogue
        // availability must not decide whether a successful login is saved.
        if(platform==MusicPlatform.KUGOU && KugouApi.desktop())return account;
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
    // An authorization code may be single-use. Only retry failures before a connection was made.
    private <T> T authorizationStep(String stage,Step<T> request) throws Failure,InterruptedException {
        for(int attempt=0;;attempt++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            try{return request.run();}
            catch(Failure rejected){throw rejected;}
            catch(UnknownHostException | ConnectException unavailable){
                if(attempt>=2)throw connectionFailure(stage,unavailable);
                Thread.sleep(1500L*(attempt+1));
            }
            catch(IOException error){throw connectionFailure(stage,error);}
            catch(JSONException malformed){throw new Failure(stage+"响应不完整，请重新扫码");}
        }
    }
    void finishQQ() throws Failure,InterruptedException {
        Uri callback=approvedCallback;
        approvedCallback=null;
        try{
            if(callback==null || !callback.isHierarchical())throw new Failure("缺少QQ授权信息，请重新扫码");
            account=authorize(callback);
        }finally{
            key=null;
            qq.clear();
        }
    }
    static String ticketUrl(Uri callback) throws Failure {
        String id=callback.getQueryParameter("uin"),signature=callback.getQueryParameter("ptsigx");
        if(id==null || !id.matches("[0-9]+") || signature==null || signature.isEmpty())
            throw new Failure("QQ已确认，但授权信息不完整，请重新扫码");
        return "https://ssl.ptlogin2.graph.qq.com/check_sig?uin="+id+"&pttype=1&service=ptqrlogin&nodirect=0&ptsigx="
                +Uri.encode(signature)+"&s_url="+Uri.encode("https://graph.qq.com/oauth2.0/login_jump")
                +"&ptlang=2052&ptredirect=100&aid=716027609&daid=383&j_later=0&low_login_hour=0&regmaster=0"
                +"&pt_login_type=3&pt_aid=0&pt_aaid=16&pt_light=0&pt_3rd_aid=100497308";
    }
    static String ticketRedirect(String current,String target) throws Failure {
        try{
            URI next=URI.create(current).resolve(target);
            if("https".equals(next.getScheme()) && next.getRawUserInfo()==null && next.getPort()==-1
                    && ("graph.qq.com".equals(next.getHost()) || "ssl.ptlogin2.graph.qq.com".equals(next.getHost())))
                return next.toString();
        }catch(IllegalArgumentException invalid){ /* Reject an invalid redirect without logging its contents. */ }
        throw new Failure("QQ授权跳转异常，请重新扫码");
    }
    static String ticket(Map<String,String> cookies){
        for(String name:new String[]{"p_skey","p-skey","pskey"}){
            String value=cookies.get(name);
            if(value!=null && !value.isEmpty())return value;
        }
        return null;
    }
    private MusicAccount authorize(Uri callback) throws Failure,InterruptedException {
        String url=ticketUrl(callback);
        for(int n=0;n<=4;n++){
            String current=url;
            Reply next=authorizationStep("QQ授权确认",()->fetch(current,null,qqCookies(false),MAX_JSON));
            qq.putAll(next.cookies);
            if(ticket(qq)!=null || next.location==null)break;
            url=ticketRedirect(current,next.location);
        }
        String auth=ticket(qq);
        if(auth==null)throw new Failure("QQ未返回授权票据，请重新扫码");
        qq.put("p_skey",auth);
        // QQ Connect uses an alphanumeric state. Keep the full random UUID without separators.
        String state=UUID.randomUUID().toString().replace("-","");
        String form="response_type=code&client_id=100497308&redirect_uri="+Uri.encode(CALLBACK)
                +"&scope=get_user_info&state="+state+"&switch=&from_ptlogin=1&src=1&update_auth=1"
                +"&openapi=1010&g_tk="+QQMusic.hash(auth,5381)+"&auth_time="+System.currentTimeMillis()+"&ui="+UUID.randomUUID();
        Reply grant=authorizationStep("QQ音乐授权",()->fetch("https://graph.qq.com/oauth2.0/authorize",form,qqCookies(true),MAX_JSON));
        String code=grantCode(grant.location,state);
        return exchange(code,false);
    }
    private static final String WX_APP="wx48db31d50e334801";
    static String authorizationUrl(boolean wechat,String state){
        String callback=wechat?CALLBACK.replace("login_type=1","login_type=2"):CALLBACK;
        String endpoint=wechat?"https://open.weixin.qq.com/connect/qrconnect?appid="+WX_APP+"&scope=snsapi_login":
                "https://graph.qq.com/oauth2.0/authorize?client_id=100497308&scope=get_user_info&display=pc";
        return endpoint+"&response_type=code&redirect_uri="+Uri.encode(callback)+"&state="+state;
    }
    void finishWeb(String code,boolean wechat)throws Failure,InterruptedException{
        account=exchange(code,wechat);
    }
    private MusicAccount exchange(String code,boolean wechat)throws Failure,InterruptedException{
        JSONObject response=authorizationStep("QQ音乐登录",()->{
            JSONObject params=new JSONObject().put("code",code);
            if(wechat)return QQMusic.call("music.login.LoginServer","Login",params.put("strAppid",WX_APP),null);
            return QQMusic.call("QQConnectLogin.LoginServer","QQLogin",params,null);
        });
        return qqAccount(response,wechat?1:2);
    }
    static String grantCode(String location,String state) throws Failure {
        if(location==null)throw new Failure("QQ音乐授权未完成，请重新扫码");
        Uri target=Uri.parse(location.trim().replace("&amp;","&"));
        if(!target.isHierarchical() || !"https".equalsIgnoreCase(target.getScheme()))
            throw new Failure("QQ音乐授权回调协议校验失败（Q1）");
        if("graph.qq.com".equalsIgnoreCase(target.getHost()))
            throw new Failure("还需网页授权，请点「返回官方登录」继续（Q2）");
        if(!"y.qq.com".equalsIgnoreCase(target.getHost()) || target.getEncodedUserInfo()!=null
                || (target.getPort()!=-1 && target.getPort()!=443))
            throw new Failure("QQ音乐授权回调域名校验失败（Q3）");
        if(!"/portal/wx_redirect.html".equals(target.getEncodedPath()))
            throw new Failure("QQ音乐授权回调路径校验失败（Q4）");
        if(target.getQueryParameter("error")!=null)
            throw new Failure("QQ音乐授权被拒绝，请重新扫码（Q5）");
        String returned=target.getQueryParameter("state");
        if(returned==null || returned.isEmpty())
            throw new Failure(target.getQueryParameter("code")==null?"QQ音乐授权缺少结果（Q6）":"QQ音乐授权缺少会话标识（Q7）");
        if(!state.equals(returned) || target.getQueryParameters("state").size()!=1)
            throw new Failure("QQ音乐授权会话校验失败（Q8），请重新扫码");
        String code=target.getQueryParameter("code");
        if(code==null || code.isEmpty() || target.getQueryParameters("code").size()!=1)
            throw new Failure("QQ音乐未授予登录权限（Q9），请重新扫码");
        return code;
    }
    static MusicAccount qqAccount(JSONObject response,int loginType) throws Failure {
        int code=response.optInt("code",-1);
        if(code!=0)throw new Failure("QQ音乐登录未完成（"+code+"），请重新扫码");
        try{
            JSONObject data=response.getJSONObject("data");
            if(data.isNull("musickey") || data.optLong("musicid")<=0)throw new IOException();
            return new MusicAccount(MusicPlatform.QQ,data.getString("musickey"),data.getString("musicid"),
                    data.optString("nick"),data.optInt("loginType",loginType));
        }catch(IOException | JSONException invalid){
            throw new Failure("QQ音乐未返回完整账号信息，请重新扫码");
        }
    }
}
