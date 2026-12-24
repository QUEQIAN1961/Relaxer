package io.github.queqian1961.relaxer;

import android.content.SharedPreferences;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.*;
import org.json.*;

/** Only the project's Android releases qualify. Never download or start an APK. */
final class AndroidUpdates {
    static final String REPO="https://github.com/QUEQIAN1961/Relaxer";
    private static final AtomicBoolean busy=new AtomicBoolean();
    static String current(MainActivity a){
        try{return a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}
        catch(Exception missing){return "";}
    }
    private static final Pattern VERSION=Pattern.compile("(?i)(\\d+)\\.(\\d+)\\.(\\d+)(?:[.-](?:android[.-])?(\\d+))?");
    static long number(String text){
        Matcher m=VERSION.matcher(text);if(!m.find())return -1;
        long n=0;
        for(int i=1;i<=4;i++){
            String part=m.group(i);
            if(part!=null && part.length()>4)return -1;
            n=n*10000+(part==null?9999:Long.parseLong(part));
        }
        return n;
    }
    private static String newest()throws Exception{
        long best=-1;
        String version="";
        try{
            JSONArray releases=new JSONArray(MusicHttp.fetch("https://api.github.com/repos/QUEQIAN1961/Relaxer/releases?per_page=30",null,null,MusicHttp.MAX_JSON).text());
            for(int i=0;i<releases.length();i++){
                JSONObject release=releases.getJSONObject(i);
                if(release.optBoolean("draft")||release.optBoolean("prerelease"))continue;
                String tag=release.getString("tag_name");
                JSONArray assets=release.optJSONArray("assets");
                boolean apk=false;
                for(int j=0;assets!=null&&j<assets.length();j++)apk|=assets.getJSONObject(j).optString("name").endsWith(".apk");
                if(apk && tag.matches("[A-Za-z0-9._-]+") && number(tag)>best){best=number(tag);version=tag;}
            }
        }catch(Exception ignored){}
        if(version.isEmpty()){
            String feed=MusicHttp.fetch(REPO+"/releases.atom",null,null,2*1024*1024).text();
            Matcher tags=Pattern.compile("(?i)/releases/tag/([a-z0-9._-]*android[a-z0-9._-]*)[\"<]").matcher(feed);
            while(tags.find()){
                String tag=tags.group(1);
                if(!tag.matches("(?i).*(alpha|beta|rc|preview).*")&&number(tag)>best){version=tag;best=number(tag);}
            }
        }
        if(version.isEmpty())throw new java.io.IOException();
        return version;
    }
    static void check(MainActivity a,boolean manual){
        SharedPreferences prefs=a.sound();
        long now=System.currentTimeMillis();
        if(!manual && (!prefs.getBoolean("autoCheck",false)||now-prefs.getLong("lastUpdateCheck",0)<86400000L))return;
        if(!busy.compareAndSet(false,true)){if(manual)a.notice("正在检查更新…");return;}
        if(manual)a.notice("正在检查更新…");
        new Thread(()->{
            try{
                String tag=newest();
                prefs.edit().putLong("lastUpdateCheck",now).apply();
                a.runOnUiThread(()->{
                    if(a.isDestroyed() || a.isFinishing() || !manual&&!prefs.getBoolean("autoCheck",false))return;
                    if(number(tag)>number(current(a)))a.confirm("发现新版本",tag,"查看更新",()->a.visit(REPO+"/releases/tag/"+tag));
                    else if(manual)a.notice(UiText.t("暂无更新")+" · "+tag);
                });
            }catch(Exception failed){
                if(manual)a.runOnUiThread(()->{if(!a.isDestroyed())a.confirm("检查更新失败","无法读取GitHub发行记录。","打开发布页",()->a.visit(REPO+"/releases"));});
            }finally{busy.set(false);}
        },"Relaxer-update").start();
    }
}
