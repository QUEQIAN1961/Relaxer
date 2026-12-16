package io.github.queqian1961.relaxer;

import android.content.Context;
import org.json.*;
import java.io.IOException;

/** Only compiled into the standalone session test package. No network or production accounts. */
final class KugouTransport {
    static boolean desktop;
    static int polls,mediaCalls;
    static String endpoint(Context context){return desktop?"":"https://fixture.invalid";}
    static JSONObject direct(android.net.Uri uri,String router,String body,String mid,String time)throws IOException,JSONException{
        if(!desktop || !mid.equals(uri.getQueryParameter("mid")) || !"https".equals(uri.getScheme())
                || !uri.getQueryParameter("signature").matches("[0-9a-f]{32}"))throw new AssertionError();
        String path=uri.getPath();
        JSONObject data;
        if(uri.getHost().equals("login-user.kugou.com")){
            if(uri.getQueryParameter("token")!=null)throw new AssertionError();
            if(path.equals("/v2/qrcode"))data=new JSONObject("{qrcode:'fixture-ticket'}");
            else if(path.equals("/v2/get_userinfo_qrcode") && "fixture-ticket".equals(uri.getQueryParameter("qrcode"))){
                polls++;
                data=polls==1?new JSONObject("{status:1}"):polls==2?new JSONObject("{status:2}"):
                        new JSONObject("{status:4,userid:123,token:'sample-only',nickname:'昵称',vip_type:1,pic:'https://c1.kgimg.com/avatar.jpg'}");
            }else throw new AssertionError();
        }else{
            if(!"sample-only".equals(uri.getQueryParameter("token")) || !"123".equals(uri.getQueryParameter("userid")))throw new AssertionError();
            if(path.equals("/v5/url")){
                if(!"trackercdn.kugou.com".equals(uri.getHost()) || !"701".equals(uri.getQueryParameter("album_audio_id")))throw new AssertionError();
                mediaCalls++;
                boolean download=uri.getQueryParameter("behavior").equals("download");
                boolean preview=!"128".equals(uri.getQueryParameter("quality"));
                return new JSONObject().put("status",1).put("is_preview",preview)
                        .put("can_download",download).put("timeLength",preview?30:190)
                        .put("url",new JSONArray().put("https://sharefs.kugou.com/test.mp3"));
            }
            if(!uri.getHost().equals("gateway.kugou.com"))throw new AssertionError();
            if(path.equals("/v3/get_my_info")){
                if(!"usercenter.kugou.com".equals(router) || !new JSONObject(body).getString("p").matches("[A-F0-9]{256}"))
                    throw new AssertionError();
                data=new JSONObject("{userid:123,nickname:'更新昵称'}");
            }else if(path.equals("/everyday_song_recommend")){
                if(!body.isEmpty() || !"everydayrec.service.kugou.com".equals(router))throw new AssertionError();
                data=new JSONObject("{song_list:[{hash:'0123456789abcdef0123456789abcdef',filename:'甲 - 测试'}]}");
            }else{
                JSONObject input=new JSONObject(body);
                if(!"cloudlist.service.kugou.com".equals(router) || !input.getString("token").equals("sample-only")
                        || input.getLong("userid")!=123)throw new AssertionError();
                int page=input.getInt("page");
                if(page>2)throw new AssertionError();
                if(path.equals("/v7/get_all_list"))data=new JSONObject(page==1?
                        "{total:2,info:[{listid:1,name:'我喜欢',count:2,global_collection_id:'collection_a_123_b_c'}]}":
                        "{total:2,info:[{listid:2,name:'我的收藏',count:1,global_collection_id:'collection_a_456_b_c'}]}");
                else if(path.equals("/v4/get_list_all_file")){
                    if(input.getLong("listid")!=1)throw new AssertionError();
                    data=new JSONObject(page==1?
                        "{total:2,info:[{hash:'0123456789abcdef0123456789abcdef',name:'甲 - 测试.FLAC',timelen:190000,album_audio_id:701,privilege:8}]}":
                        "{total:2,info:[{hash:'1123456789abcdef0123456789abcdef',songname:'第二首',singerinfo:[{name:'乙'}]}]}");
                }else throw new AssertionError();
            }
        }
        return new JSONObject().put("status",1).put("error_code",0).put("data",data);
    }
    static JSONObject post(String endpoint,String path,JSONObject request)throws IOException,JSONException{
        if(!endpoint.equals("https://fixture.invalid") || request.optString("device_id").isEmpty())
            throw new AssertionError();
        JSONObject data;
        if(path.equals("/qr"))data=new JSONObject().put("ticket","test").put("qrcode","https://www.kugou.com/");
        else if(path.equals("/poll") && request.getString("ticket").equals("test"))
            data=new JSONObject("{userid:101,token:'test-only'}");
        else{
            if(!request.getString("token").equals("test-only") || !request.getString("userid").equals("101"))
                throw new AssertionError();
            int page=request.optInt("page",1);
            switch(path){
                case "/profile":
                    data=new JSONObject("{nick_name:'Test user',vip_info:[{type:'svip',is_vip:1}],img:'https://imgessl.kugou.com/avatar.jpg'}");break;
                case "/self":case "/other":case "/featured":
                    if(page>2)throw new AssertionError();
                    data=new JSONObject().put("total",path.equals("/self")?2:1)
                        .put("playlists",new JSONArray().put(new JSONObject().put("playlist_id","abc-"+page)
                        .put("playlist_name",page==1?"我喜欢":"第二页").put("total",2)));break;
                case "/daily":case "/tracks":case "/list":
                    if(path.equals("/tracks") && !request.has("type"))throw new AssertionError();
                    if(page>2)throw new AssertionError();
                    data=new JSONObject().put("total",2).put("songs",new JSONArray().put(new JSONObject()
                        .put("song_id","s-"+page).put("song_name","test-"+page).put("singer_name","artist")
                        .put("is_vip_song",1).put("try_playable",1).put("playable_code",3)));break;
                default:throw new AssertionError();
            }
        }
        return new JSONObject().put("error_code",0).put("data",data);
    }
}
