package io.github.queqian1961.relaxer;

import android.content.*;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

final class KugouTransport {
    static String endpoint(Context context){
        int id=context.getResources().getIdentifier("kugou_gateway","string",context.getPackageName());
        return id==0?"":context.getString(id).trim();
    }
    static JSONObject direct(android.net.Uri uri,String router,String body,String mid,String time)throws IOException,JSONException{
        HttpsURLConnection c=(HttpsURLConnection)new URL(uri.toString()).openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setConnectTimeout(6500);c.setReadTimeout(8500);
            c.setRequestProperty("User-Agent","Relaxer/0.2.7 Android");
            c.setRequestProperty("Referer","https://www.kugou.com/");
            c.setRequestProperty("mid",mid);c.setRequestProperty("clienttime",time);
            if(router!=null)c.setRequestProperty("x-router",router);
            if(body!=null){
                c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
                byte[] data=body.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(data.length);
                try(OutputStream out=c.getOutputStream()){out.write(data);}
            }
            int status=c.getResponseCode();
            if(status!=200)throw new MusicHttp.HttpError(status);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];
                for(int n;(n=in.read(buf))!=-1;){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    if(out.size()+n>MusicHttp.MAX_JSON)throw new IOException();
                    out.write(buf,0,n);
                }
                return new JSONObject(out.toString("UTF-8"));
            }
        }finally{c.disconnect();}
    }
    static JSONObject post(String gateway,String route,JSONObject args)throws IOException,JSONException{
        HttpsURLConnection c=(HttpsURLConnection)new URL(gateway+route).openConnection();
        try{
            c.setRequestMethod("POST");c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setConnectTimeout(8000);c.setReadTimeout(12000);c.setDoOutput(true);
            c.setRequestProperty("Content-Type","application/json");
            try(OutputStream out=c.getOutputStream()){out.write(args.toString().getBytes(StandardCharsets.UTF_8));}
            if(c.getResponseCode()!=200)throw new IOException("Kugou service unavailable");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){
                byte[] buf=new byte[8192];
                for(int n;(n=in.read(buf))!=-1;){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    if(bytes.size()+n>MusicHttp.MAX_JSON)throw new IOException();
                    bytes.write(buf,0,n);
                }
            }
            return new JSONObject(bytes.toString("UTF-8"));
        }finally{c.disconnect();}
    }
}
