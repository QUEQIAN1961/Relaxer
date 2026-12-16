package io.github.queqian1961.relaxer;

import android.content.Context;
import org.json.*;
import java.io.IOException;

/** Only compiled into the standalone session test package. No network or production accounts. */
final class KugouTransport {
    static String endpoint(Context context){return "https://fixture.invalid";}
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
