package io.github.queqian1961.relaxer;

import android.view.Gravity;
import android.widget.*;
import static io.github.queqian1961.relaxer.Tone.*;

/** Pinned artwork and attribution beside a separately scrolling track list. */
final class PlaylistSummary extends PressFeedback.Scroll {
    private final MainActivity a;
    private final ImageView art;
    private final TextView title,credit;

    static int width(MainActivity a){return Math.min(326,a.contentWidth()/3);}
    PlaylistSummary(MainActivity owner){
        super(owner);a=owner;
        NativeScrollBars.vertical(a,this,NativeScrollBars.COMPACT);
        LinearLayout box=a.column();box.setGravity(Gravity.CENTER_HORIZONTAL);
        addView(box);a.pad(box,18,10);
        int edge=width(a)-36;
        art=a.image(22);
        a.add(box,art,edge,edge,0);
        title=a.label("",22,INK,true);title.setSingleLine(false);
        title.setMaxLines(4);title.setGravity(Gravity.CENTER);
        a.add(box,title,-1,-2,0);a.margin(title,0,19,0,6);
        credit=a.label("",15,MUTED,false);credit.setGravity(Gravity.CENTER);
        a.add(box,credit,-2,32,0);
    }
    private String shown;
    @Override protected void onVisibilityChanged(android.view.View view,int visibility){
        super.onVisibilityChanged(view,visibility);
        if(visibility!=VISIBLE)shown=null;
    }
    void cloud(DiscoverView catalog,CloudMusic.Playlist playlist,int area){
        title.setText(playlist.name);
        a.providerCredit(credit,playlist.platform,area,true,area==MainActivity.AREA_DOCK?"在线歌单":playlist.platform.title);
        catalog.playlistArtwork(art,playlist);
        String key=playlist.platform.name()+":"+playlist.id;
        if(!key.equals(shown)){
            shown=key;
            a.enter(this,32,0);
        }
    }
    void local(Playlist playlist,Track first){
        // The local summary already travels with the entire library body.
        title.setText(playlist.name);
        a.localPlaylistCredit(credit,playlist,a.onDockPlaylist()?MainActivity.AREA_DOCK:MainActivity.AREA_CREATED,
                playlist.id==Playlist.FAVORITES?"我喜欢的音乐":"自建歌单");
        if(first!=null)a.thumbnail(art,first);
        else{
            art.setTag(null);art.setImageDrawable(new MusicArtwork(MusicArtwork.COVER,playlist.name.hashCode()));
        }
    }
}
