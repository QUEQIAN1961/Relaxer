package io.github.queqian1961.relaxer;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.IntConsumer;
import static io.github.queqian1961.relaxer.MainActivity.*;

/** Settings share the same navigation stack, mini player, and audio service as the library. */
final class SettingsView extends LinearLayout {
    static final int ROOT=0, EQ=1, MIDI=2, ABOUT=3;
    private static final int FILL=-1, WRAP=-2, PANEL=0xff201e28;
    private static final String[] TITLES={"设置","均衡器","MIDI 音色","关于 Relaxer"};
    private final MainActivity a;
    private final SharedPreferences prefs;
    private final LinearLayout header, content;
    private final ScrollView scroll;
    private int page, homeY;
    private TextView timer, eqSummary, engine, bankSummary, cacheSummary;
    private Curve curve;
    private final SeekBar[] bands=new SeekBar[10];
    private final List<TextView> presets=new ArrayList<>();
    private boolean updating;

    SettingsView(MainActivity owner,Bundle state){
        super(owner);a=owner;prefs=a.getSharedPreferences("sound",0);
        setOrientation(VERTICAL);
        header=a.row();
        header.setPadding(a.dp(18),0,a.dp(8),0);
        a.add(this,header,FILL,a.landscape()?52:64,0);
        scroll=new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        content=a.column();
        content.setPadding(a.dp(16),0,a.dp(16),a.dp(8));
        scroll.addView(content,new ScrollView.LayoutParams(FILL,WRAP));
        a.add(this,scroll,FILL,0,1);
        homeY=state==null?0:state.getInt("homeY");
        restore(state==null?ROOT:state.getInt("settingsPage"),state==null?0:state.getInt("settingsY"));
    }
    void save(Bundle state){
        state.putInt("settingsPage",page);state.putInt("settingsY",offset());state.putInt("homeY",homeY);
    }
    int page(){return page;}
    int offset(){return scroll.getScrollY();}
    void restore(int target,int y){show(target,0);restoreScroll(target,y);}
    private void restoreScroll(int target,int y){
        if(y<=0)return;
        scroll.addOnLayoutChangeListener(new OnLayoutChangeListener(){
            public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){
                v.removeOnLayoutChangeListener(this);
                if(page==target)v.scrollTo(0,y);
            }
        });
    }
    void home(){if(page!=ROOT){show(ROOT,-1);restoreScroll(ROOT,homeY);}}
    boolean back(){if(page==ROOT)return false;home();return true;}
    void bankChanged(){tick();if(page==MIDI && bankSummary!=null)a.enter(bankSummary,8,0);}
    private void open(int target){homeY=offset();show(target,1);}
    void tick(){
        PlayerService p=a.player();
        if(timer!=null && p!=null)setText(timer,p.timerText());
        if(engine!=null)setText(engine,!prefs.getBoolean("eq",false)?"已关闭":p==null?"播放时生效":p.toneStatus());
        if(bankSummary!=null)setText(bankSummary,bank());
        if(eqSummary!=null)setText(eqSummary,prefs.getBoolean("eq",false)?presetName():"已关闭");
        if(cacheSummary!=null){
            int bytes=a.coverCacheBytes();
            setText(cacheSummary,bytes==0?"空":android.text.format.Formatter.formatShortFileSize(a,bytes));
        }
    }
    private static void setText(TextView v,String text){if(!text.contentEquals(v.getText()))v.setText(text);}
    String bank(){return prefs.getBoolean("custom",false)?prefs.getString("bankName","自定义音色库"):"GeneralUser GS";}
    String eqName(){return prefs.getBoolean("eq",false)?presetName():"已关闭";}
    private String presetName(){
        int preset=prefs.getInt("preset",0);
        return preset<0 || preset>=ToneCurve.NAMES.length?"自定义":ToneCurve.NAMES[preset];
    }
    private void show(int target,int direction){
        page=target;
        header.removeAllViews();content.removeAllViews();presets.clear();
        eqSummary=bankSummary=engine=timer=cacheSummary=null;
        View back=a.icon(R.drawable.back,"返回",v->a.onBackPressed());
        a.add(header,back,48,48,0);a.margin(back,-14,0,0,0);
        a.add(header,a.label(TITLES[page],page==ROOT?26:23,INK,true),0,FILL,1);
        if(page==EQ || page==MIDI)
            a.add(header,a.icon(R.drawable.reset,"恢复默认",v->reset()),48,48,0);
        if(page==ROOT)overview();
        if(page==EQ)equalizer();
        if(page==MIDI)midi();
        if(page==ABOUT)about();
        scroll.scrollTo(0,0);
        if(direction!=0){a.enter(header,18*direction,0);a.enter(scroll,32*direction,0);}
        tick();
    }
    private void reset(){
        a.confirm("恢复默认设置？",page==EQ?"均衡器将恢复平直曲线并关闭，预留余量会重新开启。":
                "恢复内置音色、原速和默认效果。已导入的音色库会保留。","恢复默认",()->{
            SharedPreferences.Editor e=prefs.edit();
            if(page==EQ){
                for(int i=0;i<10;i++)e.remove("gain"+i);
                e.remove("preset").remove("eq").remove("headroom");
            }else e.remove("speed").remove("voices").remove("chorus").remove("reverb").remove("custom");
            e.apply();
            applyTone();show(page,0);a.enter(content,0,8);
        });
    }
    private void heading(String name){
        TextView label=a.label(name,14,MUTED,true);
        a.add(content,label,FILL,34,0);a.margin(label,5,4,0,0);
    }
    private LinearLayout panel(){
        LinearLayout card=a.column();
        card.setBackground(a.rounded(PANEL,20));
        card.setClipToOutline(true);
        card.setPadding(0,a.dp(4),0,a.dp(4));
        a.add(content,card,FILL,WRAP,0);
        return card;
    }
    private TextView note(LinearLayout target,String text){
        TextView note=a.label(text,13,MUTED,false);
        note.setSingleLine(false);note.setLineSpacing(a.dp(3),1);
        note.setPadding(a.dp(12),a.dp(10),a.dp(12),a.dp(8));
        a.add(target,note,FILL,WRAP,0);
        return note;
    }
    private ImageView badge(int glyph,int tint){
        ImageView image=new ImageView(a);image.setImageResource(glyph);
        image.setColorFilter(tint);image.setBackground(a.rounded(MusicArtwork.blend(PANEL,tint,.16f),12));
        int pad=a.dp(8);image.setPadding(pad,pad,pad,pad);
        return image;
    }
    private TextView item(LinearLayout target,int glyph,int tint,String name,String hint,Runnable action){
        LinearLayout line=a.row();
        line.setPadding(a.dp(14),0,a.dp(14),0);
        a.buttonBg(line,0,16);
        a.add(line,badge(glyph,tint),36,36,0);
        TextView label=a.label(name,16,INK,true);
        a.add(line,label,WRAP,44,0);a.margin(label,12,0,6,0);
        TextView value=a.label(hint,13,MUTED,false);
        value.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
        a.add(line,value,0,44,1);
        ImageView arrow=new ImageView(a);arrow.setImageResource(R.drawable.forward);arrow.setColorFilter(MUTED);
        a.add(line,arrow,17,17,0);a.margin(arrow,6,0,0,0);
        line.setOnClickListener(v->action.run());
        a.add(target,line,FILL,56,0);
        return value;
    }
    private final class PillSwitch extends CompoundButton {
        private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
        private android.animation.ValueAnimator animator;
        private float position;
        PillSwitch(){super(a);setButtonDrawable(null);setBackground(null);}
        @Override public CharSequence getAccessibilityClassName(){return Switch.class.getName();}
        @Override public void setChecked(boolean checked){
            super.setChecked(checked);
            if(animator!=null)animator.cancel();
            float end=checked?1:0;
            if(!isLaidOut() || !a.motion()){position=end;invalidate();return;}
            animator=android.animation.ValueAnimator.ofFloat(position,end);
            animator.setDuration(180);
            animator.addUpdateListener(v->{position=(float)v.getAnimatedValue();invalidate();});
            animator.start();
        }
        @Override protected void onDraw(Canvas c){
            float mid=getHeight()/2f,x=getWidth()/2f;
            brush.setColor(MusicArtwork.blend(0xff54525f,RED,position));
            c.drawRoundRect(x-a.dp(22),mid-a.dp(13),x+a.dp(22),mid+a.dp(13),a.dp(13),a.dp(13),brush);
            brush.setColor(INK);
            c.drawCircle(x+(2*position-1)*a.dp(9),mid,a.dp(10),brush);
        }
    }
    private void toggle(LinearLayout target,int icon,int tint,String text,String key,boolean fallback,Runnable changed){
        LinearLayout row=a.row();
        row.setPadding(a.dp(14),0,a.dp(14),0);
        a.add(row,badge(icon,tint),36,36,0);
        TextView title=a.label(text,16,INK,true);
        a.add(row,title,0,FILL,1);a.margin(title,12,0,6,0);
        PillSwitch toggle=new PillSwitch();
        toggle.setChecked(prefs.getBoolean(key,fallback));
        toggle.setContentDescription(text);
        toggle.setOnCheckedChangeListener((v,on)->{
            prefs.edit().putBoolean(key,on).apply();
            changed.run();tick();
        });
        a.add(row,toggle,48,48,0);
        a.buttonBg(row,0,16);row.setOnClickListener(v->toggle.toggle());
        a.add(target,row,FILL,56,0);
    }
    private void overview(){
        LinearLayout hero=a.row();
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff673049,0xff41304e,0xff2e253e});
        bg.setCornerRadius(a.dp(21));hero.setBackground(bg);
        hero.setPadding(a.dp(18),0,a.dp(18),0);
        LinearLayout text=a.column();
        a.add(text,a.label("定时关闭",19,INK,true),FILL,32,0);
        timer=a.label("未开启",14,0xffffc5d6,false);
        a.add(text,timer,FILL,23,0);
        a.add(hero,text,0,WRAP,1);
        a.add(hero,badge(R.drawable.moon,0xffffabc4),46,46,0);
        hero.setOnClickListener(v->a.timeSheet());
        a.add(content,hero,FILL,82,0);
        heading("音频");
        LinearLayout sound=panel();
        eqSummary=item(sound,R.drawable.equalizer,RED,"均衡器","",()->open(EQ));
        bankSummary=item(sound,R.drawable.piano,0xffc1a1ff,"MIDI 音色","",()->open(MIDI));
        heading("播放与界面");
        LinearLayout app=panel();
        toggle(app,R.drawable.history,0xff83c6ff,"记住播放进度","remember",true,()->{
            if(a.player()!=null)a.player().updateRemember();
        });
        toggle(app,R.drawable.spark,0xffffb76d,"界面动效","motion",true,()->{});
        toggle(app,R.drawable.discover,RED,"首页在线推荐","recommend",true,a::refreshHome);
        toggle(app,R.drawable.lyrics,0xff72d6c0,"歌词常亮","awake",false,a::keepLyricsAwake);
        heading("缓存");
        cacheSummary=item(panel(),R.drawable.reset,0xff8eddd0,"封面缓存","",()->{
            a.confirm("清除封面缓存？","仅清除可重新加载的封面缩略图，不会删除音乐、歌单、下载或登录状态。",
                    "清除缓存",()->{
                        a.clearCoverCache();
                        tick();
                        if(a.player()!=null)a.player().message("封面缓存已清除");
                    });
        });
        heading("更多");
        item(panel(),R.drawable.info,0xffa2aaff,"关于 Relaxer","0.2.7 · 安卓预览",()->open(ABOUT));
    }
    private final Runnable applyWhenReady=this::applyTone;
    private void applyTone(){
        a.getWindow().getDecorView().removeCallbacks(applyWhenReady);
        if(a.player()!=null)a.player().applyTone();
        tick();
    }
    private TextView chip(String text,boolean on){
        TextView v=a.label(text,14,INK,true);v.setGravity(Gravity.CENTER);
        selected(v,on);return v;
    }
    private void selected(TextView v,boolean on){
        v.setSelected(on);v.setTextColor(on?0xffff9fb4:INK);
        a.buttonBg(v,on?0xff59273f:0xff2c2a36,18);
    }
    private void equalizer(){
        LinearLayout controls=panel();
        toggle(controls,R.drawable.equalizer,RED,"启用均衡器","eq",false,this::applyTone);
        toggle(controls,R.drawable.wave,0xffa1c5ff,"自动预留余量","headroom",true,this::applyTone);
        engine=a.label("播放时生效",13,MUTED,false);
        a.add(content,engine,FILL,34,0);a.margin(engine,6,2,0,0);
        curve=new Curve();
        a.add(content,curve,FILL,110,0);
        heading("预设");
        LinearLayout chips=a.row();
        HorizontalScrollView presetsScroll=new HorizontalScrollView(a);
        presetsScroll.setHorizontalScrollBarEnabled(false);presetsScroll.addView(chips);
        a.add(content,presetsScroll,FILL,48,0);
        for(int i=0;i<ToneCurve.NAMES.length;i++){
            final int key=i;
            TextView button=chip(ToneCurve.NAMES[i],prefs.getInt("preset",0)==i);
            presets.add(button);a.add(chips,button,70,44,0);a.margin(button,0,0,8,0);
            button.setOnClickListener(v->{
                updating=true;
                SharedPreferences.Editor editor=prefs.edit().putInt("preset",key);
                for(int j=0;j<bands.length;j++){
                    editor.putInt("gain"+j,ToneCurve.PRESETS[key][j]);
                    bands[j].setProgress(ToneCurve.PRESETS[key][j]+12);
                }
                editor.apply();updating=false;curve.interpolate();refreshCurve();applyTone();a.bounce(button);
            });
        }
        heading("频段调节  ·  ±12 dB");
        LinearLayout eq=panel();
        for(int i=0;i<10;i++){
            final int key=i;
            bands[i]=slider(eq,ToneCurve.BANDS[i]+" Hz","gain"+i,-12,12,0," dB",value->{
                if(!updating){
                    curve.sync();
                    if(prefs.getInt("preset",0)!=-1){
                        prefs.edit().putInt("preset",-1).apply();
                        refreshCurve();
                    }else curve.invalidate();
                    View root=a.getWindow().getDecorView();
                    root.removeCallbacks(applyWhenReady);
                    root.postOnAnimation(applyWhenReady);
                }
            });
        }
        note(content,"自动预留余量会按最高增益降低输入电平，减少削波。关闭均衡器后仍可编辑曲线。");
    }
    private void refreshCurve(){
        for(int i=0;i<presets.size();i++)selected(presets.get(i),prefs.getInt("preset",0)==i);
        curve.invalidate();
    }
    private SeekBar slider(LinearLayout parent,String name,String key,int min,int max,int fallback,String unit,IntConsumer change){
        LinearLayout row=a.row();row.setPadding(a.dp(13),0,a.dp(13),0);
        a.add(row,a.label(name,13,INK,true),64,WRAP,0);
        int now=prefs.getInt(key,fallback);
        TextView value=a.label(now+unit,13,MUTED,false);
        value.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
        SeekBar bar=new SeekBar(a);
        bar.setContentDescription(name);bar.setMax(max-min);bar.setProgress(now-min);
        bar.setProgressTintList(ColorStateList.valueOf(RED));bar.setThumbTintList(ColorStateList.valueOf(INK));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
            public void onProgressChanged(SeekBar b,int index,boolean user){
                int level=index+min;
                value.setText(level+unit);
                if(user){prefs.edit().putInt(key,level).apply();change.accept(level);}
            }
        });
        a.add(row,bar,0,48,1);a.add(row,value,52,WRAP,0);
        a.add(parent,row,FILL,48,0);
        return bar;
    }
    private void midi(){
        LinearLayout sounds=panel();
        bankSummary=item(sounds,R.drawable.piano,0xffbc9eff,"当前音色","",()->{
            if(!prefs.contains("bankName")){a.importBank();return;}
            boolean custom=prefs.getBoolean("custom",false);
            a.confirm("切换音色库",custom?"恢复内置的GeneralUser GS音色库？":"切换到"+prefs.getString("bankName","自定义音色库")+"？",
                    "切换",()->{prefs.edit().putBoolean("custom",!custom).apply();tick();});
        });
        item(sounds,R.drawable.add,RED,"导入音色库","SF2 / SF3",a::importBank);
        item(sounds,R.drawable.library,0xff80d5ca,"导入MIDI歌曲","MID / MIDI",a::importMidi);
        heading("合成参数");
        LinearLayout options=panel();
        slider(options,"混响","reverb",0,100,70,"%",i->{});
        slider(options,"合唱","chorus",0,100,60,"%",i->{});
        slider(options,"速度","speed",50,150,100,"%",i->{});
        heading("最大复音数");
        LinearLayout choices=a.row();
        a.add(content,choices,FILL,46,0);
        for(int voices:new int[]{64,128,256,512}){
            TextView v=chip(String.valueOf(voices),prefs.getInt("voices",256)==voices);
            a.add(choices,v,0,44,1);a.margin(v,3,0,3,0);
            v.setOnClickListener(b->{
                prefs.edit().putInt("voices",voices).apply();
                for(int i=0;i<choices.getChildCount();i++)selected((TextView)choices.getChildAt(i),choices.getChildAt(i)==v);
                a.bounce(v);
            });
        }
        note(content,"下次合成时生效。点“当前音色”可切换音色库。");
        TextView replay=chip("重新合成并播放当前MIDI",true);
        a.add(content,replay,FILL,48,0);a.margin(replay,0,4,0,0);
        replay.setOnClickListener(v->{if(a.player()!=null)a.player().replayMidi();});
    }
    private void about(){
        String version="";
        try{version=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}
        catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
        heading(version==null || version.isEmpty()?"Relaxer":"Relaxer  ·  "+version);
        note(content,"本地歌曲和自建歌单保存在设备上。首页可用当前平台补充推荐，可在设置中关闭。在线搜索词在提交或切换搜索平台时发送。扫码登录信息经加密后仅保存在本机。在线播放队列只保存在当前会话中。");
        heading("音频组件");
        note(content,"FluidSynth 2.6.3 · GeneralUser GS 2.0.3\nAndroid DynamicsProcessing / Equalizer");
        heading("开源许可与署名");
        try{
            for(String file:a.getAssets().list("licenses")){
                TextView link=a.label(file,14,INK,false);
                a.buttonBg(link,PANEL,14);
                link.setPadding(a.dp(15),0,0,0);
                a.add(content,link,FILL,48,0);a.margin(link,0,0,0,5);
                link.setOnClickListener(v->a.showLicense(file));
            }
        }catch(java.io.IOException ignored){a.notice("许可文件暂不可用");}
    }
    private final class Curve extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] levels=new float[10];
        private android.animation.ValueAnimator animation;
        Curve(){super(a);setBackground(a.rounded(PANEL,18));setClipToOutline(true);}
        @Override protected void onAttachedToWindow(){super.onAttachedToWindow();sync();}
        @Override protected void onDetachedFromWindow(){if(animation!=null)animation.cancel();super.onDetachedFromWindow();}
        void sync(){
            if(animation!=null)animation.cancel();
            int[] gains=ToneControl.gains(prefs);
            for(int i=0;i<10;i++)levels[i]=gains[i];
        }
        void interpolate(){
            if(!a.motion()){sync();return;}
            if(animation!=null)animation.cancel();
            float[] from=levels.clone();
            int[] target=ToneControl.gains(prefs);
            animation=android.animation.ValueAnimator.ofFloat(0,1);
            animation.setDuration(225);
            animation.addUpdateListener(v->{
                float progress=(float)v.getAnimatedValue();
                for(int i=0;i<10;i++)levels[i]=from[i]+(target[i]-from[i])*progress;
                invalidate();
            });
            animation.start();
        }
        @Override protected void onDraw(Canvas c){
            float[] gains=levels;
            float mid=getHeight()/2f, left=a.dp(20), dx=(getWidth()-2*left)/9;
            Path line=new Path();
            p.setColor(0x25ffffff);p.setStrokeWidth(a.dp(1));
            c.drawLine(left,mid,getWidth()-left,mid,p);
            float last=0;
            for(int i=0;i<10;i++){
                float x=left+dx*i,y=mid-gains[i]*(mid-a.dp(13))/12;
                if(i==0)line.moveTo(x,y);
                else line.cubicTo(x-dx/2,last,x-dx/2,y,x,y);
                last=y;
            }
            Path fill=new Path(line);
            fill.lineTo(getWidth()-left,getHeight());fill.lineTo(left,getHeight());fill.close();
            p.setShader(new LinearGradient(0,0,0,getHeight(),0xaaff547c,0x00ff547c,Shader.TileMode.CLAMP));
            c.drawPath(fill,p);p.setShader(null);
            p.setColor(RED);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(a.dp(2));c.drawPath(line,p);
            p.setStyle(Paint.Style.FILL);p.setColor(0xffffccdc);
            for(int i=0;i<10;i++)c.drawCircle(left+i*dx,mid-gains[i]*(mid-a.dp(13))/12,a.dp(3),p);
        }
    }
}
