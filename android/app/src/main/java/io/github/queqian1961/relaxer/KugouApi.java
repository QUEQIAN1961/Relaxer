package io.github.queqian1961.relaxer;

import android.content.*;
import java.io.*;
import java.util.*;
import org.json.*;
import static io.github.queqian1961.relaxer.MusicPlatform.KUGOU;

/** Native desktop-compatible accounts by default. An explicitly configured OpenAPI provider stays isolated. */
final class KugouApi {
    private KugouApi(){}
    static final long LIST_BASE=4_000_000_000_000L;
    private static SharedPreferences store;
    private static String gateway="",device="";
    static void init(Context context){
        store=context.getSharedPreferences("kugou_catalog",0);
        gateway=KugouTransport.endpoint(context);
        if(!enabled())return;
        device=store.getString("device","");
        if(device.isEmpty()){
            device=UUID.randomUUID().toString();
            store.edit().putString("device",device).apply();
        }
    }
    static boolean desktop(){return gateway.isEmpty();}
    static boolean enabled(){return desktop() || gateway.startsWith("https://");}
    static String installId(){return device.replace("-","");}
    static void saveIndex(MusicAccount user,Map<Long,String> index)throws IOException{
        SharedPreferences.Editor editor=store.edit();
        for(Map.Entry<Long,String> entry:index.entrySet())editor.putString("list."+entry.getKey(),entry.getValue());
        synchronized(MusicAccount.class){
            if(user!=MusicAccount.current(KUGOU))throw new InterruptedIOException();
            editor.apply();
        }
    }
    static String binding(){return gateway+"|"+device;}
    static boolean personal(){return enabled() && MusicAccount.saved(KUGOU);}
    static boolean publicFeed(MusicPlatform p){return p.additional() && !(p==KUGOU && personal());}
    static JSONObject call(String route,MusicAccount user,JSONObject args)throws IOException,JSONException{
        if(desktop() || !enabled())throw new ScanLogin.Failure("酷狗音乐账号服务尚未配置");
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        args.put("device_id",device);
        if(user!=null){
            if(user.platform!=KUGOU)throw new IOException();
            args.put("userid",user.uid).put("token",user.token);
        }
        return KugouTransport.post(gateway,route,args);
    }
    static JSONObject data(JSONObject response)throws IOException,JSONException{
        int code=response.getInt("error_code");
        if(code==200003 || code==200601 || code==200603)throw new Expired();
        if(code!=0)throw new ScanLogin.Failure("酷狗音乐请求失败（"+code+"）");
        return response.getJSONObject("data");
    }
    static final class Expired extends CloudMusic.StreamError {
        Expired(){super("酷狗登录已失效，请重新扫码");}
    }
    static CatalogItem profile(MusicAccount account)throws IOException,JSONException{
        if(account==null || account.platform!=KUGOU)throw new IOException();
        if(desktop()){
            MusicAccount info=account;
            try{
                info=KugouDesktop.profile(account);
                MusicAccount.updateKugouProfile(account,info);
            }catch(Expired invalid){throw invalid;}
            catch(IOException|JSONException unavailable){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            }
            return new CatalogItem(0,0,"",info.name,info.avatar,"酷狗音乐").member(info.type==1);
        }
        return profileData(data(call("/profile",account,new JSONObject())));
    }
    static CatalogItem profileData(JSONObject info)throws IOException,JSONException{
        String name=info.optString("nick_name","").trim();
        if(info.isNull("nick_name") || name.isEmpty())throw new IOException("Missing nickname");
        boolean vip=info.optInt("is_su_vip")==1;
        JSONArray tiers=info.optJSONArray("vip_info");
        for(int i=0;tiers!=null && i<tiers.length();i++){
            JSONObject tier=tiers.getJSONObject(i);
            String kind=tier.optString("type");
            if(("svip".equals(kind) || "mvip".equals(kind)) && tier.optInt("is_vip")==1)vip=true;
        }
        return new CatalogItem(0,0,"",name,KUGOU.media(info.optString("img"),false),"酷狗音乐").member(vip);
    }
    static List<CloudMusic.Playlist> playlists(MusicAccount user,boolean featured)throws IOException,JSONException{
        if(user==null)throw new IOException();
        if(desktop())return featured?Kugou.featured():KugouDesktop.playlists(user);
        Map<Long,CloudMusic.Playlist> out=new LinkedHashMap<>();
        SharedPreferences.Editor index=store.edit();
        for(String kind:featured?new String[]{"featured"}:new String[]{"self","other"}){
            for(int page=1,read=0;;page++){
                JSONObject block=data(call("/"+kind,user,new JSONObject().put("page",page)));
                JSONArray rows=block.getJSONArray("playlists");
                int before=out.size();
                for(int i=0;i<rows.length();i++){
                    JSONObject row=rows.getJSONObject(i);
                    String key=row.getString("playlist_id");
                    if(row.isNull("playlist_id") || key.isEmpty())continue;
                    String owner=featured?"":user.uid;
                    long id=LIST_BASE+MusicPlatform.stableId(owner+":"+kind+":"+key);
                    CloudMusic.Playlist p=new CloudMusic.Playlist(KUGOU,id,row.getString("playlist_name"),
                            row.optString("pic").replace("{size}","400"));
                    p.subscribed=kind.equals("other");p.count=row.optInt("total",-1);
                    out.put(id,p);
                    index.putString("list."+id,new JSONArray().put(owner).put(kind).put(key).toString());
                }
                read+=rows.length();
                if(featured || out.size()==before || read>=block.getInt("total"))break;
            }
        }
        if(user!=MusicAccount.current(KUGOU))throw new InterruptedIOException();
        index.apply();
        return new ArrayList<>(out.values());
    }
    static List<Track> tracks(long id)throws IOException,JSONException{
        MusicAccount user=MusicAccount.current(KUGOU);
        String meta=store.getString("list."+id,null);
        if(user==null || meta==null)throw new CloudMusic.StreamError("请登录酷狗音乐并刷新歌单");
        JSONArray ref=new JSONArray(meta);
        boolean featured=ref.getString(1).equals("featured");
        if(!featured && !user.uid.equals(ref.getString(0)))throw new CloudMusic.StreamError("请切换到固定这张歌单的酷狗账号");
        if(desktop())return KugouDesktop.tracks(user,ref);
        JSONObject args=new JSONObject().put("playlist_id",ref.getString(2));
        if(!featured)args.put("type",ref.getString(1));
        Map<Long,Track> out=new LinkedHashMap<>();
        for(int page=1,read=0;;page++){
            JSONObject block=data(call(featured?"/list":"/tracks",user,args.put("page",page)));
            JSONArray rows=block.getJSONArray("songs");
            int before=out.size();
            append(out,rows);
            read+=rows.length();
            if(user!=MusicAccount.current(KUGOU))throw new InterruptedIOException();
            if(out.size()==before || read>=block.getInt("total"))break;
        }
        return new ArrayList<>(out.values());
    }
    static List<Track> daily()throws IOException,JSONException{
        MusicAccount user=MusicAccount.current(KUGOU);
        if(user==null)throw new IOException();
        Map<Long,Track> out=new LinkedHashMap<>();
        if(desktop())return KugouDesktop.daily(user);
        append(out,data(call("/daily",user,new JSONObject())).getJSONArray("songs"));
        if(user!=MusicAccount.current(KUGOU))throw new InterruptedIOException();
        return new ArrayList<>(out.values());
    }
    static void append(Map<Long,Track> out,JSONArray rows)throws JSONException{
        for(int i=0;i<rows.length();i++){
            JSONObject o=rows.getJSONObject(i);
            if(o.isNull("song_id") || o.isNull("song_name"))continue;
            String key="kg:"+o.getString("song_id");
            String artist=o.optString("singer_name","");
            if(artist.isEmpty() && o.optJSONArray("singers")!=null){
                StringJoiner names=new StringJoiner("、");
                JSONArray singers=o.getJSONArray("singers");
                for(int k=0;k<singers.length();k++)names.add(singers.getJSONObject(k).optString("singer_name"));
                artist=names.toString();
            }
            String albumId=o.isNull("album_id")?"":o.optString("album_id");
            Track t=new Track(KUGOU,MusicPlatform.stableId(key+"|"+albumId),o.getString("song_name"),artist,
                    o.optString("album_name"),o.optLong("duration"),KUGOU.media(o.optString("album_img",
                    o.optString("album_img_small")).replace("{size}","400"),false),key,albumId,0)
                    .membership(o.optInt("is_vip_song")==1)
                    .preview(o.optInt("playable_code")>0 && o.optInt("try_playable")==1);
            out.putIfAbsent(t.id,t);
        }
    }
}
