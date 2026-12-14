package io.github.queqian1961.relaxer;

import android.app.Dialog;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

/** The audio service owns transport. The silent DASH video follows seeks and pauses. */
final class VideoPanel {
    private final MainActivity a;
    private final Track track;
    private final ExecutorService loader=Executors.newSingleThreadExecutor();
    private VideoView video;
    private TextView state;
    private Dialog sheet;
    private boolean ready;
    private int ceiling;
    private ImageButton toggle;
    VideoPanel(MainActivity owner,Track song){a=owner;track=song;}
    void show(){
        LinearLayout content=a.sheetContent(track.title);
        FrameLayout frame=new FrameLayout(a);
        frame.setBackground(a.rounded(Tone.SOFT,18));frame.setClipToOutline(true);
        video=new VideoView(a);
        frame.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        state=a.label("正在加载视频…",14,Tone.MUTED,false);state.setGravity(Gravity.CENTER);
        a.add(content,frame,-1,Math.max(90,Math.min(a.availableDp()-200,a.getResources().getConfiguration().screenWidthDp*9/16)),0);
        a.margin(frame,12,0,12,0);
        a.add(content,state,-1,42,0);
        LinearLayout keys=a.row();keys.setGravity(Gravity.CENTER);
        a.add(keys,a.icon(R.drawable.previous,"后退10秒",v->seek(-10000)),56,48,0);
        toggle=a.icon(R.drawable.play,"播放或暂停",v->{if(ready && a.player()!=null)a.player().toggle();});
        a.add(keys,toggle,64,48,0);
        a.add(keys,a.icon(R.drawable.next,"前进10秒",v->seek(10000)),56,48,0);
        a.add(content,keys,-1,48,0);
        sheet=a.presentSheet();
        sheet.setOnDismissListener(d->{loader.shutdownNow();video.removeCallbacks(sync);video.stopPlayback();});
        video.setOnPreparedListener(mp->{
            if(!sheet.isShowing() || a.player()==null)return;
            mp.setVolume(0,0);
            PlayerService audio=a.player();
            if(audio.current()==null || audio.current().id!=track.id)audio.playCatalog(Collections.singletonList(track),track,false);
            else if(!audio.active())audio.toggle();
            ready=true;video.removeCallbacks(sync);video.post(sync);
        });
        video.setOnErrorListener((mp,what,extra)->{
            ready=false;video.removeCallbacks(sync);
            if(sheet.isShowing() && ceiling>64){
                state.setText("正在尝试兼容画质…");load(64);
            }else state.setText("视频暂时无法播放，可尝试降低画质");
            return true;
        });
        load(Quality.video(a));
    }
    private void load(int limit){
        ceiling=limit;
        loader.submit(()->{
            try{
                String url=Bilibili.stream(a,track,true,limit);
                if(url==null)throw new java.io.IOException();
                a.runOnUiThread(()->{if(sheet.isShowing())video.setVideoURI(Uri.parse(url),Bilibili.headers());});
            }catch(Exception e){a.runOnUiThread(()->{if(sheet.isShowing())state.setText("未获取到可用画面，请检查账号或视频权限");});}
        });
    }
    private void seek(int delta){
        PlayerService audio=a.player();
        if(ready && audio!=null && audio.current()!=null && audio.current().id==track.id)
            audio.seek(Math.max(0,Math.min(audio.duration(),audio.position()+delta)));
    }
    private final Runnable sync=new Runnable(){
        @Override public void run(){
            if(!sheet.isShowing() || !ready)return;
            PlayerService audio=a.player();
            if(audio==null || audio.current()==null || audio.current().id!=track.id){sheet.dismiss();return;}
            int ms=audio.position();
            toggle.setImageResource(audio.active()?R.drawable.pause:R.drawable.play);
            if(Math.abs(ms-video.getCurrentPosition())>650)video.seekTo(ms);
            if(audio.running() && !video.isPlaying())video.start();
            if(!audio.running() && video.isPlaying())video.pause();
            state.setText(MainActivity.time(ms)+" / "+MainActivity.time(audio.duration()));
            video.postDelayed(this,500);
        }
    };
}
