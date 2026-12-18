package io.github.queqian1961.relaxer;

import org.json.*;
import java.util.*;

/** A playlist's identity belongs to the queue, not the page currently on screen. */
final class ListenList {
    final String source,name,cover;
    final long id;
    long plays,last;
    ListenList(String source,long id,String name,String cover){
        this.source=source;this.id=id;this.name=name;this.cover=cover;
    }
    static ListenList local(Playlist p){
        return p==null?null:new ListenList("",p.id,p.name,"");
    }
    JSONObject json()throws JSONException{
        return new JSONObject().put("s",source).put("i",id).put("n",name).put("c",cover);
    }
    static ListenList read(JSONObject o)throws JSONException{
        return new ListenList(o.getString("s"),o.getLong("i"),o.getString("n"),o.optString("c"));
    }
    static String save(Map<Long,ListenList> origins,List<Long> queue){
        Map<ListenList,JSONArray> groups=new LinkedHashMap<>();
        for(Long key:queue){
            ListenList list=origins.get(key);
            if(list!=null)groups.computeIfAbsent(list,k->new JSONArray()).put(key.longValue());
        }
        JSONArray out=new JSONArray();
        try{
            for(Map.Entry<ListenList,JSONArray> e:groups.entrySet())out.put(e.getKey().json().put("keys",e.getValue()));
        }catch(JSONException ignored){return "[]";}
        return out.toString();
    }
    static void restore(Map<Long,ListenList> into,String text){
        try{
            JSONArray groups=new JSONArray(text);
            for(int n=0;n<groups.length();n++){
                JSONObject o=groups.getJSONObject(n);
                ListenList ref=read(o);
                JSONArray ids=o.getJSONArray("keys");
                for(int j=0;j<ids.length();j++)into.put(ids.getLong(j),ref);
            }
        }catch(JSONException ignored){into.clear();}
    }
}
