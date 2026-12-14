package io.github.queqian1961.relaxer;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.List;

/** One bookmark per video. A cid keeps its identity if the publisher reorders parts. */
final class VideoHistory {
    private final SharedPreferences prefs;
    private final SharedPreferences sound;
    VideoHistory(Context context){
        prefs=context.getSharedPreferences("video_progress",0);
        sound=context.getSharedPreferences("sound",0);
    }
    void clear(){prefs.edit().clear().apply();}
    private String cid(Track t){
        return sound.getBoolean("remember",true)?prefs.getString("cid."+t.mid,""):"";
    }
    Track select(List<Track> pages){
        String last=cid(pages.get(0));
        for(Track page:pages)if(!last.isEmpty() && last.equals(page.mediaMid))return page;
        return pages.get(0);
    }
    int position(Track t){
        if(t==null || !t.isBili() || t.mediaMid.isEmpty() || !cid(t).equals(t.mediaMid))return 0;
        int ms=prefs.getInt("at."+t.mid,0);
        return ms<0 || t.duration>0 && ms>=t.duration?0:ms;
    }
    void store(Track t,int position,boolean completed){
        if(t==null || !t.isBili() || t.mediaMid.isEmpty() || !sound.getBoolean("remember",true))return;
        SharedPreferences.Editor e=prefs.edit();
        if(completed)e.remove("cid."+t.mid).remove("at."+t.mid);
        else e.putString("cid."+t.mid,t.mediaMid).putInt("at."+t.mid,Math.max(0,position));
        e.apply();
    }
}
