package io.github.queqian1961.relaxer;

import android.content.SharedPreferences;
import android.widget.ImageButton;
import java.util.*;
import org.json.*;
import static io.github.queqian1961.relaxer.Tone.*;

/** Local catalog bookmarks, independent of liked tracks and pinned playlists. */
final class CatalogFavorites {
    private final MainActivity a;
    private final SharedPreferences preferences;
    private final LinkedHashMap<String,CatalogItem> items=new LinkedHashMap<>();
    int revision;
    CatalogFavorites(MainActivity a){
        this.a=a;preferences=a.getSharedPreferences("catalog",0);
        try{
            JSONArray rows=new JSONArray(preferences.getString("favoriteEntities","[]"));
            for(int i=0;i<rows.length();i++){
                JSONObject row=rows.optJSONObject(i);if(row==null)continue;
                int type=row.optInt("type");
                if(type!=CatalogItem.ARTIST && type!=CatalogItem.ALBUM || row.optLong("id")<=0)continue;
                CatalogItem item=new CatalogItem(type,row.optLong("id"),row.optString("mid"),
                        row.optString("title"),row.optString("cover"),row.optString("subtitle"));
                try{item.owner=MusicPlatform.valueOf(row.optString("owner"));}
                catch(IllegalArgumentException unknown){continue;}
                item.count=row.optInt("count",-1);
                items.put(key(item),item);
            }
        }catch(JSONException ignored){}
    }
    private String key(CatalogItem item){
        return item.owner+":"+item.type+":"+item.id+(item.owner==MusicPlatform.APPLE?":"+item.mid:"");
    }
    List<CatalogItem> list(int type){
        List<CatalogItem> rows=new ArrayList<>();
        for(CatalogItem item:items.values())if(item.type==type)rows.add(item);
        Collections.reverse(rows);
        return rows;
    }
    private void toggle(CatalogItem item){
        if(items.remove(key(item))==null)items.put(key(item),item);
        JSONArray rows=new JSONArray();
        for(CatalogItem row:items.values()){
            try{
                rows.put(new JSONObject().put("type",row.type).put("id",row.id).put("mid",row.mid)
                        .put("owner",row.owner.name()).put("title",row.title).put("cover",row.cover)
                        .put("subtitle",row.subtitle).put("count",row.count));
            }catch(JSONException invalid){throw new IllegalStateException(invalid);}
        }
        preferences.edit().putString("favoriteEntities",rows.toString()).apply();
        revision++;
    }
    void heart(ImageButton button,CatalogItem item){
        boolean on=items.containsKey(key(item));
        button.setSelected(on);
        button.setImageResource(on?R.drawable.heart:R.drawable.outline);
        a.palette.icon(button,on?ACCENT:MUTED);
        button.setContentDescription(UiText.t(on?"取消收藏":"收藏")+" · "+item.title);
        button.setOnClickListener(v->{
            toggle(item);heart(button,item);a.bounce(v);
        });
    }
}
