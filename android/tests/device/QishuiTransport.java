package io.github.queqian1961.relaxer;

import org.json.*;
import java.util.*;

/** Local data only. Never issue a challenge or contact a provider. */
final class QishuiTransport {
    static boolean enabled;
    static int responseCode, requests;
    static boolean accountEnabled(){return enabled;}
    static JSONObject request(MusicAccount user,String operation,String... args)throws JSONException{
        requests++;
        if(!enabled || !"test-only-qs".equals(user.token))throw new AssertionError("unexpected account");
        JSONObject json=new JSONObject();
        if(responseCode!=0)return json.put("error_code",responseCode);
        List<String> params=Arrays.asList(args);
        if(operation.equals("profile"))
            json.put("my_info",new JSONObject("{id:'301',nickname:'测试用户',is_vip:1}"));
        else if(operation.equals("created")){
            boolean next=params.contains("next");
            json.put("playlists",new JSONArray(next?"[{id:'7000000000000000002',title:'第二页'}]":
                    "[{id:'7000000000000000001',title:'自建',count_tracks:1}]"));
            json.put("has_more",!next).put("next_cursor","next");
        }else if(operation.equals("saved"))
            json.put("mixed_collections",new JSONArray("[{album:{}},{playlist:{id:'7000000000000000003',title:'已收藏'}},{playlist:{id:'7000000000000000001',title:'重复'}}]"));
        else if(operation.equals("playlist") && params.contains("7000000000000000001")){
            json.put("playlist",new JSONObject("{id:'7000000000000000001'}"));
            json.put("media_resources",new JSONArray("[{entity:{track_wrapper:{track:{id:'7714189045069498420',name:'私人歌曲',duration:90000}}}}]"));
        }else throw new AssertionError("unexpected Qishui operation");
        return json;
    }
}
