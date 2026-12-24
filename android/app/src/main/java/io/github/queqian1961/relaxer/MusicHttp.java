package io.github.queqian1961.relaxer;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** No global cookie jar, redirects, disk cache or auth on artwork requests. */
final class MusicHttp {
    static final int MAX_JSON=4*1024*1024;
    static final String NET="https://music.163.com", QQ="https://y.qq.com";
    static final String CGI="https://u.y.qq.com/cgi-bin/musicu.fcg";
    static final class HttpError extends IOException {
        final int status;
        HttpError(int status){super("HTTP "+status);this.status=status;}
    }
    static boolean transientHomeFailure(Exception error){
        if(error instanceof MusicHttp.HttpError){
            int status=((MusicHttp.HttpError)error).status;
            return status==408 || status>=500 && status<=599;
        }
        if(error instanceof CloudMusic.StreamError)return false;
        return error instanceof IOException || error instanceof JSONException;
    }
    static class Reply {
        byte[] bytes;
        String location;
        long serverDateMs;
        final Map<String,String> cookies=new HashMap<>();
        void collectCookies(String header){
            // A proxy may fold Set-Cookie headers. A date in Expires also contains a comma.
            for(String part:header.split(",(?=\\s*[^\\s;,=]+\\s*=)")){
                String pair=part.split(";",2)[0];int idx=pair.indexOf('=');
                if(idx>0 && idx<pair.length()-1)
                    cookies.put(pair.substring(0,idx).trim(),pair.substring(idx+1).trim());
            }
        }
        String text(){return new String(bytes,StandardCharsets.UTF_8);}
        JSONObject json() throws JSONException {return new JSONObject(text());}
    }
    static Reply fetch(String url,String body,String cookie,int max) throws IOException {
        try{return request(url,body,cookie,max);}
        catch(UnknownHostException dns){
            // Android can briefly retain a negative DNS answer after a network handover.
            // Only retry name resolution failures, never rejected requests or sign-in responses.
            if(max!=MAX_JSON || Thread.currentThread().isInterrupted())throw dns;
            try{Thread.sleep(2100);}
            catch(InterruptedException cancel){Thread.currentThread().interrupt();throw new InterruptedIOException();}
            return request(url,body,cookie,max);
        }
    }
    private static Reply request(String url,String body,String cookie,int max) throws IOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        URL target=new URL(url);
        String host=target.getHost();
        boolean kg=host.endsWith(".kugou.com") || host.equals("kugou.com");
        boolean soda=host.endsWith(".douyin.com") || host.endsWith(".qishui.com") ||
                !MusicPlatform.QISHUI.media(url,false).isEmpty();
        boolean eapi=NeteaseApi.endpoint(url);
        boolean bili=host.equals("api.bilibili.com") || host.equals("passport.bilibili.com") || host.endsWith(".hdslb.com");
        boolean net=eapi || host.equals("music.163.com") || host.endsWith(".music.126.net");
        boolean login=host.equals("ssl.ptlogin2.qq.com") || host.equals("ssl.ptlogin2.graph.qq.com") ||
                host.equals("graph.qq.com");
        if(!"https".equals(target.getProtocol()) || target.getPort()!=-1 || target.getUserInfo()!=null)
            throw new IOException();
        if(cookie!=null && !(host.equals("api.bilibili.com") || login || eapi || host.equals("music.163.com") || CGI.equals(url)))
            throw new IOException("Invalid session destination");
        HttpsURLConnection conn=(HttpsURLConnection)target.openConnection();
        conn.setConnectTimeout(6500);conn.setReadTimeout(8500);
        conn.setUseCaches(false);conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("Referer",(host.endsWith(".apple.com") || host.endsWith(".mzstatic.com")?"https://music.apple.com":kg?"https://www.kugou.com":soda?"https://www.douyin.com":bili?"https://www.bilibili.com":login?"https://xui.ptlogin2.qq.com":net?NET:QQ)+"/");
        conn.setRequestProperty("User-Agent",bili?"Mozilla/5.0":eapi?NeteaseApi.AGENT:"Relaxer/0.2.8 Android");
        if(cookie!=null)conn.setRequestProperty("Cookie",cookie);
        try{
            if(body!=null){
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type",CGI.equals(url)?"application/json":"application/x-www-form-urlencoded");
                try(OutputStream out=conn.getOutputStream()){out.write(body.getBytes(StandardCharsets.UTF_8));}
            }
            int code=conn.getResponseCode();
            if(NeteaseApi.loginEndpoint(url) && code>=400 && code<500)throw NeteaseApi.rejected(code);
            if(code!=200 && !(login && code>=300 && code<400))throw new HttpError(code);
            Reply result=new Reply();
            result.location=conn.getHeaderField("Location");
            if(bili)result.serverDateMs=conn.getDate();
            for(Map.Entry<String,List<String>> header:conn.getHeaderFields().entrySet()){
                if(!"Set-Cookie".equalsIgnoreCase(header.getKey()))continue;
                for(String item:header.getValue())result.collectCookies(item);
            }
            if(code!=200){result.bytes=new byte[0];return result;}
            if(conn.getContentLengthLong()>max)throw new IOException("Response too large");
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    if(out.size()+n>max)throw new IOException("Response too large");
                    out.write(buf,0,n);
                }
                result.bytes=out.toByteArray();return result;
            }
        }finally{conn.disconnect();}
    }
}
