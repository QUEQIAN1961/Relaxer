package io.github.queqian1961.relaxer;

import android.app.Dialog;
import android.view.*;
import android.widget.*;
import java.util.Collections;

/** Optional larger picture. Only explicit transport buttons may change the current audio. */
final class VideoPanel {
    private final MainActivity a;
    private final Track track;
    private PlayerVideo picture;
    private TextView state;
    private Dialog sheet;
    private ImageButton toggle;
    VideoPanel(MainActivity owner,Track song){a=owner;track=song;}
    private boolean matches(Track current){
        if(current==null)return false;
        if(track.isBili() && track.mediaMid.isEmpty())return current.isBili() && track.mid.equals(current.mid);
        return current.id==track.id;
    }
    void show(){
        PlayerService audio=a.player();
        if(audio==null)return;
        // A different item starts audio immediately. Opening the current one preserves pause.
        if(!matches(audio.current()))audio.playCatalog(Collections.singletonList(track),track,false);
        LinearLayout content=a.sheetContent(track.title);
        FrameLayout frame=new FrameLayout(a);
        frame.setBackground(a.rounded(Tone.SOFT,18));frame.setClipToOutline(true);
        picture=new PlayerVideo(a,frame,true);
        state=a.label("正在加载画面…",14,Tone.MUTED,false);state.setGravity(Gravity.CENTER);
        a.add(content,frame,-1,Math.max(90,Math.min(a.availableDp()-200,a.getResources().getConfiguration().screenWidthDp*9/16)),0);
        a.margin(frame,12,0,12,0);
        a.add(content,state,-1,42,0);
        LinearLayout keys=a.row();keys.setGravity(Gravity.CENTER);
        a.add(keys,a.icon(R.drawable.previous,"后退10秒",v->seek(-10000)),56,48,0);
        toggle=a.icon(R.drawable.play,"播放或暂停",v->{if(a.player()!=null)a.player().toggle();});
        a.add(keys,toggle,64,48,0);
        a.add(keys,a.icon(R.drawable.next,"前进10秒",v->seek(10000)),56,48,0);
        a.add(content,keys,-1,48,0);
        sheet=a.presentSheet();
        a.videoDialog(true);
        sheet.setOnDismissListener(d->{state.removeCallbacks(sync);picture.close();a.videoDialog(false);});
        state.post(sync);
    }
    private void seek(int delta){
        PlayerService audio=a.player();
        if(audio!=null && matches(audio.current()) && audio.duration()>0)
            audio.seek(Math.max(0,Math.min(audio.duration()-1,audio.position()+delta)));
    }
    private final Runnable sync=new Runnable(){
        @Override public void run(){
            if(!sheet.isShowing())return;
            PlayerService audio=a.player();
            if(audio==null || !matches(audio.current())){sheet.dismiss();return;}
            toggle.setImageResource(audio.active()?R.drawable.pause:R.drawable.play);
            picture.update(true);
            state.setText(picture.failed()?"画面暂时不可用，仍可收听音频":
                    !picture.aligned()?(audio.active()?"正在加载画面…":"已暂停"):
                    MainActivity.time(audio.position())+" / "+MainActivity.time(audio.duration()));
            state.postDelayed(this,200);
        }
    };
}
