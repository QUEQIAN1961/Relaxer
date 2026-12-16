package io.github.queqian1961.relaxer;

import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.json.*;
import static io.github.queqian1961.relaxer.MusicPlatform.KUGOU;

/** Port of Relaxer's AdditionalMusicBridge. Protocol reference: MakcRe/KuGouMusicApi,
 * MIT, copyright 2023 MakcRe. See docs/third-party/music-platforms/kugou-MIT.txt. */
final class KugouDesktop {
    private KugouDesktop(){}
    private static final String LOGIN="login-user.kugou.com", CLOUD="cloudlist.service.kugou.com";
    private static final String LINK="https://h5.kugou.com/apps/loginQRCode/html/index.html?appid=1005&";
    private static String md5(String raw)throws IOException{
        try{
            byte[] bytes=MessageDigest.getInstance("MD5").digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder result=new StringBuilder(32);
            for(byte b:bytes)result.append(Integer.toHexString((b&255)+256).substring(1));
            return result.toString();
        }catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
    private static JSONObject request(String service,String path,MusicAccount user,String body,String... pairs)
            throws IOException,JSONException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
        String mid=KugouApi.installId(),time=Long.toString(System.currentTimeMillis()/1000);
        TreeMap<String,String> fields=new TreeMap<>();
        fields.put("mid",mid);fields.put("dfid","-");fields.put("uuid","-");
        fields.put("appid","1005");fields.put("clientver","20489");fields.put("clienttime",time);
        if(user!=null){
            if(user.platform!=KUGOU)throw new IOException();
            fields.put("userid",user.uid);fields.put("token",user.token);
        }
        for(int i=0;i<pairs.length;i+=2)fields.put(pairs[i],pairs[i+1]);
        String salt=LOGIN.equals(service)?"NVPh5oo715z5DIWAeQlhMDsWXXQV4hwt":"OIlwieks28dk2k092lksi2UIkp";
        StringBuilder canonical=new StringBuilder(salt);
        boolean routed=service.endsWith(".service.kugou.com") || service.equals("usercenter.kugou.com");
        Uri.Builder uri=new Uri.Builder().scheme("https").authority(routed?"gateway.kugou.com":service).path(path);
        for(Map.Entry<String,String> field:fields.entrySet()){
            canonical.append(field.getKey()).append('=').append(field.getValue());
            uri.appendQueryParameter(field.getKey(),field.getValue());
        }
        if(body!=null)canonical.append(body);
        uri.appendQueryParameter("signature",md5(canonical.append(salt).toString()));
        return KugouTransport.direct(uri.build(),routed?service:null,body,mid,time);
    }
    static JSONObject data(JSONObject response)throws IOException{
        int code=response.optInt("error_code",response.optInt("errcode",0));
        if(code!=0 || response.optInt("status",1)==0 && response.has("data"))
            throw new ScanLogin.Failure("酷狗音乐请求失败（"+code+"）");
        JSONObject data=response.optJSONObject("data");
        return data==null?response:data;
    }
    static String challenge()throws IOException,JSONException{
        JSONObject result=data(request(LOGIN,"/v2/qrcode",null,null,"appid","1001","type","1",
                "plat","4","srcappid","2919","qrcode_txt",LINK));
        String key=Kugou.text(result,"qrcode","key");
        if(key.isEmpty())throw new ScanLogin.Failure("酷狗未返回二维码，请刷新");
        return key;
    }
    static String link(String key){return LINK+"qrcode="+Uri.encode(key);}
    static JSONObject poll(String key)throws IOException,JSONException{
        JSONObject result=data(request(LOGIN,"/v2/get_userinfo_qrcode",null,null,"plat","4","srcappid","2919","qrcode",key));
        if(result.optInt("error_code")!=0)throw new ScanLogin.Failure("酷狗扫码验证失败（"+result.optInt("error_code")+"）");
        return result;
    }
    static String profileName(JSONObject data){
        return Kugou.text(data,"nickname","nick_name","username","user_name");
    }
    static String picture(JSONObject data){
        return Kugou.cover(Kugou.text(data,"pic","picurl","avatar","userpic","img","user_pic"));
    }
    static boolean member(JSONObject data){
        return data.optInt("vip_type")>0 || data.optInt("is_vip")==1 || data.optInt("is_su_vip")==1
                || data.optInt("su_vip_type")>0 || data.optInt("m_type")>0;
    }
    private static JSONArray rows(JSONObject block,String... names)throws JSONException{
        for(String name:names){
            JSONArray rows=block.optJSONArray(name);
            if(rows!=null)return rows;
        }
        if(block.optInt("total",-1)==0 || block.optInt("total_count",-1)==0)return new JSONArray();
        throw new JSONException("Missing Kugou collection");
    }
    private static JSONObject mine(MusicAccount user,int page)throws IOException,JSONException{
        JSONObject body=new JSONObject().put("userid",Long.parseLong(user.uid)).put("token",user.token)
                .put("total_ver",979).put("type",2).put("page",page).put("pagesize",100);
        return data(request(CLOUD,"/v7/get_all_list",user,body.toString(),"plat","1"));
    }
    // Same public-key envelope as the desktop profile request. QR approval may omit display data.
    static MusicAccount profile(MusicAccount user)throws IOException,JSONException{
        long now=System.currentTimeMillis()/1000;
        String identity=new JSONObject().put("token",user.token).put("clienttime",now).toString();
        StringBuilder proof=new StringBuilder();
        try{
            byte[] key=android.util.Base64.decode("MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDIAG7QOELSYoIJvTFJhMpe1s/gbjDJX51HBNnEl5HXqTW6lQ7LC8jr9fWZTwusknp+sVGzwd40MwP6U5yDE27M/X1+UR4tvOGOqp94TJtQ1EPnWGWXngpeIW5GxoQGao1rmYWAu6oi1z9XkChrsUdC6DJE5E221wf/4WLFxwAtRQIDAQAB",android.util.Base64.DEFAULT);
            PublicKey pub=KeyFactory.getInstance("RSA").generatePublic(new java.security.spec.X509EncodedKeySpec(key));
            javax.crypto.Cipher cipher=javax.crypto.Cipher.getInstance("RSA/ECB/PKCS1Padding");
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,pub);
            for(byte b:cipher.doFinal(identity.getBytes(StandardCharsets.UTF_8)))
                proof.append(Integer.toHexString((b&255)+256).substring(1));
        }catch(GeneralSecurityException e){throw new IOException(e);}
        String body=new JSONObject().put("visit_time",now).put("usertype",1)
                .put("p",proof.toString().toUpperCase(Locale.ROOT)).put("userid",Long.parseLong(user.uid)).toString();
        JSONObject info=data(request("usercenter.kugou.com","/v3/get_my_info",user,body,"plat","1"));
        String id=Kugou.text(info,"userid"),name=profileName(info),avatar=picture(info);
        if(!id.isEmpty() && !user.uid.equals(id))throw new KugouApi.Expired();
        if(id.isEmpty() && name.isEmpty())throw new IOException("Missing profile");
        boolean vip=info.has("vip_type") || info.has("is_vip") || info.has("is_su_vip") ||
                info.has("su_vip_type") || info.has("m_type")?member(info):user.type==1;
        return new MusicAccount(KUGOU,user.token,user.uid,name.isEmpty()?user.name:name,vip?1:0,
                avatar.isEmpty()?user.avatar:avatar);
    }
    static int appendPlaylists(MusicAccount user,JSONObject block,Map<Long,CloudMusic.Playlist> out,
                               Map<Long,String> index)throws JSONException{
        JSONArray rows=rows(block,"info","lists","list");
        for(int i=0;i<rows.length();i++){
            JSONObject item=rows.optJSONObject(i);
            if(item==null)continue;
            String local=Kugou.text(item,"listid","list_id"),global=Kugou.text(item,"global_collection_id");
            String title=Kugou.text(item,"name","listname","title","specialname");
            if(title.isEmpty() || !local.matches("[0-9]{1,18}") && global.isEmpty())continue;
            String owner=Kugou.text(item,"owner_id","create_userid","list_create_userid","create_user_id");
            String[] parts=global.split("_");
            if(parts.length>=5 && parts[0].equals("collection") && parts[2].matches("[1-9][0-9]*"))owner=parts[2];
            boolean saved=(!owner.isEmpty() && !owner.equals("0") && !owner.equals(user.uid))
                    || item.optInt("is_collect")==1 || item.optInt("is_fav")==1;
            boolean ownId=local.matches("[0-9]{1,18}");
            String key=ownId?local:global;
            long id=KugouApi.LIST_BASE+MusicPlatform.stableId(user.uid+":desktop:"+(ownId?"list:":"global:")+key);
            String cover=Kugou.cover(Kugou.text(item,"pic","img","imgurl","picurl","cover","list_pic","cover_url"));
            CloudMusic.Playlist list=new CloudMusic.Playlist(KUGOU,id,title,cover);
            list.subscribed=saved;
            list.count=item.optInt("count",item.optInt("songcount",item.optInt("file_count",-1)));
            out.put(id,list);
            index.put(id,new JSONArray().put(user.uid).put(ownId?"list":"global").put(key).toString());
        }
        return rows.length();
    }
    private static boolean last(JSONObject data,int count,int read){
        int total=data.optInt("total",data.optInt("total_count",-1));
        return count==0 || (total>=0?read>=total:count<100);
    }
    static List<CloudMusic.Playlist> playlists(MusicAccount user)throws IOException,JSONException{
        Map<Long,CloudMusic.Playlist> lists=new LinkedHashMap<>();
        Map<Long,String> index=new HashMap<>();
        for(int page=1,read=0;;page++){
            JSONObject block=mine(user,page);
            int before=lists.size(),count=appendPlaylists(user,block,lists,index);
            if(user!=MusicAccount.current(KUGOU))throw new InterruptedIOException();
            if(last(block,count,read+=count) || lists.size()==before)break;
        }
        KugouApi.saveIndex(user,index);
        return new ArrayList<>(lists.values());
    }
    static void appendTracks(Map<Long,Track> out,JSONArray rows){
        for(int i=0;i<rows.length();i++){
            Track track=Kugou.track(rows.optJSONObject(i));
            if(track!=null)out.putIfAbsent(track.id,track);
        }
    }
    static List<Track> tracks(MusicAccount user,JSONArray ref)throws IOException,JSONException{
        Map<Long,Track> songs=new LinkedHashMap<>();
        String key=ref.getString(2);
        for(int page=1,read=0;;page++){
            JSONObject block;
            if(ref.getString(1).equals("list")){
                JSONObject body=new JSONObject().put("listid",Long.parseLong(key)).put("userid",Long.parseLong(user.uid))
                        .put("area_code",1).put("show_relate_goods",0).put("pagesize",100).put("allplatform",1)
                        .put("show_cover",1).put("type",0).put("token",user.token).put("page",page);
                block=data(request(CLOUD,"/v4/get_list_all_file",user,body.toString()));
            }else{
                block=data(request("gateway.kugou.com","/pubsongs/v2/get_other_list_file_nofilt",user,null,
                        "global_collection_id",key,"area_code","1","begin_idx",String.valueOf(read),
                        "plat","1","type","1","mode","1","personal_switch","1","pagesize","100"));
            }
            if(user!=MusicAccount.current(KUGOU))throw new InterruptedIOException();
            JSONArray rows=rows(block,"info","lists","list","songs","files","file_list");
            int before=songs.size();
            appendTracks(songs,rows);
            if(rows.length()>0 && songs.isEmpty())throw new CloudMusic.StreamError("这张酷狗歌单暂未返回可用曲目");
            if(last(block,rows.length(),read+=rows.length()) || songs.size()==before)break;
        }
        return new ArrayList<>(songs.values());
    }
    static Quality.Source audio(MusicAccount user,Track song,String hash,String[] fields,int quality,boolean download)
            throws IOException,JSONException{
        String album=fields[0].matches("[0-9]{1,20}")?fields[0]:"0";
        String audio=fields.length>6 && fields[6].matches("[0-9]{1,20}")?fields[6]:"0";
        String tier=new String[]{"128","320","flac","hires"}[quality];
        String lower=hash.toLowerCase(Locale.ROOT);
        String key=md5(lower+"57ae12eb6890223e355ccfcb74edf70d"+"1005"+KugouApi.installId()+user.uid);
        JSONObject reply=request("trackercdn.kugou.com","/v5/url",user,null,"key",key,"hash",lower,
                "album_id",album,"album_audio_id",audio,"quality",tier,"area_code","1","ssa_flag","is_fromtrack",
                "version","11430","page_id","151369488","behavior",download?"download":"play","pid","2","cmd","26",
                "pidversion","3001","IsFreePart","0","ppage_id","463467626,350369493,788954147",
                "cdnBackup","1","module","","clientver","11430");
        if(user!=MusicAccount.current(KUGOU))throw new InterruptedIOException();
        JSONObject data=reply.optJSONObject("data");
        if(data!=null){
            Iterator<String> keys=data.keys();
            while(keys.hasNext()){
                String k=keys.next();
                if(!reply.has(k) || "url".equals(k) && reply.optJSONArray(k)!=null && reply.optJSONArray(k).length()==0)
                    reply.put(k,data.get(k));
            }
        }
        if(reply.optInt("status",1)==0 || reply.optInt("error_code")!=0)return null;
        for(String field:new String[]{"url","backupUrl","backup_url"}){
            JSONArray candidates=reply.optJSONArray(field);
            if(candidates==null)candidates=new JSONArray().put(reply.opt(field));
            for(int i=0;i<candidates.length();i++){
                JSONObject record=candidates.optJSONObject(i);
                String candidate=record==null?candidates.optString(i):record.optString("url");
                String url=KUGOU.media(candidate,true);
                if(!url.isEmpty())return Kugou.source(song,reply.put("url",url),download);
            }
        }
        reply.remove("url");
        return Kugou.source(song,reply,download);
    }
    static List<Track> daily(MusicAccount user)throws IOException,JSONException{
        JSONObject block=data(request("everydayrec.service.kugou.com","/everyday_song_recommend",user,"","platform","ios"));
        if(user!=MusicAccount.current(KUGOU))throw new InterruptedIOException();
        Map<Long,Track> songs=new LinkedHashMap<>();
        appendTracks(songs,rows(block,"song_list","songlist","songs","list","info"));
        return new ArrayList<>(songs.values());
    }
}
