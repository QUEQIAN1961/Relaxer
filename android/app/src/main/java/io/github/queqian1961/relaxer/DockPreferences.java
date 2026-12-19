package io.github.queqian1961.relaxer;

import android.content.SharedPreferences;
import java.util.*;

/** Stable tab IDs are independent of both page IDs and their displayed positions. */
final class DockPreferences {
    static final int CUSTOM=3;
    private final SharedPreferences prefs;
    DockPreferences(SharedPreferences prefs){this.prefs=prefs;}
    static final String LOGO="dockPlaylistLogo";
    // .58's optional hidden navigation is deliberately ignored on this root.
    boolean showsLogo(){return prefs.getBoolean(LOGO,true);}
    boolean enabled(){return prefs.getBoolean("dockPlaylist",false);}
    String key(){return prefs.getString("dockTarget","local:0");}
    String title(){return prefs.getString("dockTitle",Playlist.LIKED);}
    void target(String key,String title){
        prefs.edit().putString("dockTarget",key).putString("dockTitle",title).apply();
    }
    void disable(boolean forget){
        SharedPreferences.Editor edit=prefs.edit().putBoolean("dockPlaylist",false);
        if(prefs.getInt("launchTab",0)==CUSTOM)edit.putInt("launchTab",0);
        if(forget)edit.remove("dockTarget").remove("dockTitle");
        edit.apply();
    }
    List<Integer> order(){
        String saved=prefs.getString("dockOrder","0123");
        List<Integer> ids=new ArrayList<>();
        int last=enabled()?CUSTOM:2;
        for(char c:(saved+"0123").toCharArray()){
            int id=c-'0';
            if(id>=0 && id<=last && !ids.contains(id))ids.add(id);
        }
        return ids;
    }
    void saveOrder(List<Integer> ids){
        StringBuilder next=new StringBuilder();
        for(int id:ids)next.append(id);
        if(!enabled()){
            int slot=prefs.getString("dockOrder","0123").indexOf('3');
            next.insert(slot>=0 && slot<3?slot:3,'3');
        }
        prefs.edit().putString("dockOrder",next.toString()).apply();
    }
}
