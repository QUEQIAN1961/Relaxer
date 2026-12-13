package io.github.queqian1961.relaxer;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Iterator;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

/** The same QR protocol as src/ui-bridge/online-music-bridge.cpp. */
final class NeteaseQr {
    private static final String HOST="https://interfacepc.music.163.com";
    private static final String QR="/api/login/qrcode/";
    private static final String START=QR+"unikey", CHECK=QR+"client/login";
    private static final String VERSION="3.1.29.205117";
    static final String AGENT="Mozilla/5.0 (Windows NT 10.0; WOW64) AppleWebKit/537.36 (KHTML, like Gecko) Safari/537.36 Chrome/91.0.4472.164 NeteaseMusicDesktop/"+VERSION;
    private final String device;
    private String nmtid,csrf;

    NeteaseQr(Context context){
        device=installationId(context);
    }

    // Random per installation. Do not use a hardware identifier or a QQ session.
    private static synchronized String installationId(Context context){
        SharedPreferences prefs=context.getSharedPreferences("netease_qr",Context.MODE_PRIVATE);
        String id=prefs.getString("installation",null);
        if(id==null){
            id=UUID.randomUUID().toString();
            prefs.edit().putString("installation",id).apply();
        }
        return id;
    }

    private static String url(String path){return HOST+"/e"+path.substring(1);}
    static boolean endpoint(String url){
        return url.equals(url(START)) || url.equals(url(CHECK));
    }

    private static String hex(byte[] bytes){
        String digits="0123456789abcdef";
        StringBuilder text=new StringBuilder(bytes.length*2);
        for(byte b:bytes)text.append(digits.charAt((b&255)>>>4)).append(digits.charAt(b&15));
        return text.toString();
    }

    // EAPI wire format only. Local session storage uses an Android Keystore key and AES-GCM.
    static String form(String path,String json) throws IOException {
        try{
            byte[] digest=MessageDigest.getInstance("MD5").digest(
                    ("nobody"+path+"use"+json+"md5forencrypt").getBytes(StandardCharsets.UTF_8));
            String plain=path+"-36cd479b6b5-"+json+"-36cd479b6b5-"+hex(digest);
            Cipher cipher=Cipher.getInstance("AES/ECB/PKCS5Padding");
            cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec("e82ckenh8dichen8".getBytes(StandardCharsets.US_ASCII),"AES"));
            return "params="+hex(cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8)));
        }catch(GeneralSecurityException error){throw new IOException("EAPI unavailable",error);}
    }

    private MusicHttp.Reply request(String key) throws IOException,JSONException {
        String path=key==null?START:CHECK;
        long now=System.currentTimeMillis();
        JSONObject header=new JSONObject().put("os","pc").put("appver",VERSION)
                .put("osver","Microsoft-Windows-10-Professional-build-19045-64bit")
                .put("deviceId",device).put("channel","netease").put("versioncode","140")
                .put("buildver",Long.toString(now/1000)).put("requestId",
                        String.format(Locale.ROOT,"%d_%04d",now,ThreadLocalRandom.current().nextInt(10000)));
        if(nmtid!=null)header.put("NMTID",nmtid);
        if(csrf!=null)header.put("__csrf",csrf);
        StringJoiner cookies=new StringJoiner("; ");
        for(Iterator<String> it=header.keys();it.hasNext();){
            String name=it.next();
            cookies.add(name+"="+Uri.encode(header.getString(name)));
        }
        JSONObject body=new JSONObject().put("type",3).put("header",header).put("e_r",false);
        if(key!=null)body.put("key",key);
        MusicHttp.Reply reply=MusicHttp.fetch(url(path),form(path,body.toString()),cookies.toString(),MusicHttp.MAX_JSON);
        if(reply.cookies.containsKey("NMTID"))nmtid=reply.cookies.get("NMTID");
        if(reply.cookies.containsKey("__csrf"))csrf=reply.cookies.get("__csrf");
        return reply;
    }

    String start() throws IOException,JSONException {
        JSONObject reply=request(null).json();
        int code=reply.optInt("code",-1);
        if(code!=200)throw rejected(code);
        String key=reply.optString("unikey");
        if(!key.matches("[A-Za-z0-9_-]{10,256}"))throw new ScanLogin.Failure("网易云未返回有效二维码，请刷新");
        return key;
    }

    MusicHttp.Reply poll(String key) throws IOException,JSONException {return request(key);}

    static ScanLogin.Failure rejected(int code){
        if(code==8821)return new ScanLogin.Failure("网易云拒绝了本次扫码（8821），请稍后重试");
        if(code==429 || code==-460)return new ScanLogin.Failure("网易云暂时限制登录（"+code+"），请稍后重试");
        return new ScanLogin.Failure(code==-1?"无法识别网易云登录响应，请刷新":"网易云未完成登录（"+code+"），请稍后重试");
    }
}
