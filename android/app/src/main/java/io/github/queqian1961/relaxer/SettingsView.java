package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.content.SharedPreferences;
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
    static final int ROOT=0, EQ=1, MIDI=2, ABOUT=3, STYLE=4, CLOUD=5, PLAY=6, STORAGE=7;
    private static final int FILL=-1, WRAP=-2;
    private static final String[] TITLES={"设置","均衡器","MIDI 音色","关于 Relaxer","界面与交互","云端与标记","播放设置","下载与缓存"};
    private final MainActivity a;
    private final SharedPreferences prefs;
    private final LinearLayout header, content;
    private final ScrollView scroll;
    private int page, homeY;
    private final android.util.SparseArray<View> enteringRows=new android.util.SparseArray<>();
    private final ArrayDeque<ParentRoute> parents=new ArrayDeque<>();
    private int returnGeneration, returnKey=-1;
    private View returnRow;
    private android.graphics.drawable.Drawable previousForeground;
    private android.animation.ValueAnimator returnMotion;
    private static final class ParentRoute {
        final int page,y,key;
        ParentRoute(int page,int y,int key){this.page=page;this.y=y;this.key=key;}
    }
    private Runnable dockMotion;
    private float dockFraction;
    private LinearLayout dockLaunchRow;
    private TextView dockChoice;
    private PillSwitch dockSwitch;
    private DockExtraRows dockExtras;
    private boolean syncingDock;
    private static final int[] ORDER={STYLE,CLOUD,PLAY,STORAGE,EQ,MIDI,ABOUT,ROOT};
    int sidebarWidth(){
        if(!split)return 0;
        if(a.sideRail()&&a.fullRail())return a.railWidth();
        return Math.min(248,Math.max(166,a.screenWidth()/5));
    }
    private final LinearLayout detailPane;
    private boolean leaving;
    private LinearLayout sideList;
    private boolean fromStandalone;
    private View returning;
    private Runnable exitFinished;
    private android.animation.ValueAnimator standaloneExit;
    void positionSidebar(float railProgress){
        if(fromStandalone)return;
        // Match the trailing edge of the outgoing rail, even on a mid-flight reversal.
        sideList.setTranslationX(a.fullMotion()?Math.round(a.dp(sidebarWidth())*railProgress):0);
        sideList.setAlpha(1-railProgress);
        if(leaving)exitFrame(railProgress);
    }
    boolean leavingLandscape(){return leaving;}
    // The list slides within its clipped column. The sidebar fill and root light stay still.
    void resetLandscape(){
        leaving=false;
        if(standaloneExit!=null){standaloneExit.cancel();standaloneExit=null;}
        if(returning!=null){returning.setAlpha(1);returning.setTranslationY(0);returning=null;}
        if(exitFinished!=null){removeCallbacks(exitFinished);exitFinished=null;}
        if(fromStandalone){
            sideList.animate().cancel();sideList.setAlpha(1);sideList.setTranslationX(0);
            fromStandalone=false;
        }
        detailPane.animate().cancel();detailPane.setTranslationY(0);detailPane.setAlpha(1);
    }
    void enterLandscape(boolean standalone){
        resetLandscape();
        fromStandalone=standalone;
        if(standalone)a.enter(sideList,sidebarWidth(),0);
        a.enter(detailPane,0,22);
    }
    // Use the rail's actual position, including a reversal before entry finishes.
    private void exitFrame(float progress){
        detailPane.setAlpha(1-progress);
        detailPane.setTranslationY(a.fullMotion()?a.dp(18)*progress:0);
        returning.setAlpha(progress);
        returning.setTranslationY(a.fullMotion()?-a.dp(14)*(1-progress):0);
        if(progress>=1 && exitFinished!=null){removeCallbacks(exitFinished);post(exitFinished);}
    }
    void leaveLandscape(View page,boolean standalone,Runnable finish){
        leaving=true;returning=page;exitFinished=finish;
        sideList.animate().cancel();detailPane.animate().cancel();
        fromStandalone=standalone;
        exitFrame(0);
        if(!standalone)return;
        // A standalone page has no returning rail to drive the transition.
        standaloneExit=android.animation.ValueAnimator.ofFloat(0,1);
        standaloneExit.setDuration(a.fullMotion()?230:115);
        standaloneExit.setInterpolator(new android.view.animation.PathInterpolator(.22f,0,.18f,1));
        standaloneExit.addUpdateListener(anim->{
            float t=(float)anim.getAnimatedValue();
            sideList.setTranslationX(a.fullMotion()?a.dp(sidebarWidth())*t:0);
            sideList.setAlpha(1-t);
            exitFrame(t);
        });
        standaloneExit.start();
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent event){
        return leaving || super.onInterceptTouchEvent(event);
    }
    private final boolean split;
    private final TextView[] sections=new TextView[TITLES.length];
    private TextView timer, eqSummary, engine, bankSummary, cacheSummary, playbackSummary;
    private Curve curve;
    private final SeekBar[] bands=new SeekBar[10];
    private final List<TextView> presets=new ArrayList<>();
    private boolean updating;

    SettingsView(MainActivity owner,Bundle state){
        super(owner);a=owner;prefs=a.getSharedPreferences("sound",0);
        setOrientation(VERTICAL);
        header=new PlaylistHeader(a);
        header.setPadding(a.dp(4),0,a.dp(8),0);
        LinearLayout detail=this;
        split=a.tablet()||a.landscape()&&a.screenWidth()>=760;
        if(split){
            setOrientation(HORIZONTAL);
            LinearLayout sidebar=a.column();sidebar.setBackground(a.rounded(BAR,0));
            a.add(this,sidebar,sidebarWidth(),FILL,0);
            sideList=a.column();a.add(sidebar,sideList,FILL,FILL,0);
            LinearLayout title=a.row();a.add(sideList,title,FILL,a.topHeight(),0);
            a.add(title,a.icon(R.drawable.back,"返回",v->a.onBackPressed()),48,48,0);
            a.add(title,a.label("设置",25,INK,true),0,FILL,1);
            ScrollView menu=new PressFeedback.Scroll(a);a.add(sideList,menu,FILL,0,1);
            LinearLayout entries=a.column();menu.addView(entries);
            for(int id:ORDER){
                TextView entry=sections[id]=a.label(id==ROOT?"定时关闭":TITLES[id],16,INK,true);
                a.add(entries,entry,FILL,49,0);a.pad(entry,15,0);
                a.margin(entry,12,id==EQ||id==ABOUT?18:2,12,2);
                entry.setOnClickListener(v->{if(id==ROOT)a.timeSheet();else if(id!=page)open(id);});
            }
            detail=a.column();a.add(this,detail,0,FILL,1);
            a.pad(detail,Math.max(6,(a.screenWidth()-1100)/2),0);
            a.add(header,new View(a),14,1,0);
        }else a.add(header,a.icon(R.drawable.back,"返回",v->a.onBackPressed()),48,48,0);
        detailPane=detail;
        a.add(detail,header,FILL,a.topHeight(),0);
        scroll=new PressFeedback.Scroll(a);
        NativeScrollBars.vertical(a,scroll,NativeScrollBars.PRIMARY);
        content=a.column();
        content.setPadding(a.dp(16),0,a.dp(16),a.dp(8));
        scroll.addView(content,new ScrollView.LayoutParams(FILL,WRAP));
        int edge=a.tablet()?detail.getPaddingLeft():0;
        if(edge>0){detail.setClipToPadding(false);findFrostedHeader().extendSurface(edge);}
        findFrostedHeader().bindScroll(scroll,content,edge);
        refreshFrostedHeader();
        a.add(detail,scroll,FILL,0,1);
        homeY=state==null?0:state.getInt("homeY");
        restore(state==null?ROOT:state.getInt("settingsPage"),state==null?0:state.getInt("settingsY"));
        int[] trail=state==null?null:state.getIntArray("settingsParents");
        if(!split && trail!=null)for(int i=0;i+2<trail.length;i+=3)
            parents.addLast(new ParentRoute(trail[i],trail[i+1],trail[i+2]));
    }
    void save(Bundle state){
        state.putInt("settingsPage",page);state.putInt("settingsY",offset());state.putInt("homeY",homeY);
        int[] trail=new int[parents.size()*3];int i=0;
        for(ParentRoute route:parents){trail[i++]=route.page;trail[i++]=route.y;trail[i++]=route.key;}
        state.putIntArray("settingsParents",trail);
    }
    int page(){return page;}
    int offset(){return scroll.getScrollY();}
    void restore(int target,int y){parents.clear();show(target,0);restoreScroll(page,y);}
    private void restoreScroll(int target,int y){
        if(y<=0)return;
        scroll.addOnLayoutChangeListener(new OnLayoutChangeListener(){
            public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){
                v.removeOnLayoutChangeListener(this);
                if(page==target)v.scrollTo(0,y);
            }
        });
    }
    boolean back(){
        if(split||page==ROOT)return false;
        ParentRoute parent=parents.pollLast();
        if(parent==null){show(ROOT,-1);restoreScroll(ROOT,homeY);return true;}
        show(parent.page,-1);
        View row=enteringRows.get(parent.key);
        if(row==null){restoreScroll(parent.page,parent.y);return true;}
        int generation=returnGeneration;
        ViewTreeObserver observer=scroll.getViewTreeObserver();
        observer.addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                if(observer.isAlive())observer.removeOnPreDrawListener(this);
                if(generation!=returnGeneration || !row.isAttachedToWindow())return true;
                scroll.scrollTo(0,parent.y);
                Rect target=new Rect();row.getDrawingRect(target);
                scroll.offsetDescendantRectToMyCoords(row,target);
                int y=scroll.getScrollY(),height=scroll.getHeight();
                if(target.top<y)scroll.scrollTo(0,target.top);
                else if(target.bottom>y+height)scroll.scrollTo(0,target.bottom-height);
                playReturn(row,parent.key);return true;
            }
        });
        return true;
    }
    private void clearReturn(){
        ++returnGeneration;
        if(returnMotion!=null){returnMotion.removeAllListeners();returnMotion.cancel();returnMotion=null;}
        if(returnRow!=null){returnRow.setForeground(previousForeground);returnRow=null;}
        previousForeground=null;returnKey=-1;
    }
    private void playReturn(View row,int key){
        if(!a.motion())return;
        previousForeground=row.getForeground();returnRow=row;returnKey=key;
        SmoothShape shade=new SmoothShape();
        shade.setCornerRadius(a.dp(16));
        int tint=a.palette.color(RIPPLE), rgb=tint&0xffffff;
        int alpha=Math.min(76,Math.max(28,tint>>>24));
        shade.setColor(rgb | alpha<<24);
        row.setForeground(shade);
        returnMotion=android.animation.ValueAnimator.ofInt(alpha,0);
        returnMotion.setDuration(a.fullMotion()?365:145);
        returnMotion.setInterpolator(new android.view.animation.DecelerateInterpolator());
        returnMotion.addUpdateListener(anim->shade.setColor(rgb | (int)anim.getAnimatedValue()<<24));
        returnMotion.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator animation){clearReturn();}
        });
        returnMotion.start();
    }
    void bankChanged(){tick();if(page==MIDI && bankSummary!=null)a.enter(bankSummary,8,0);}
    private void open(int target){
        homeY=offset();
        if(!split && enteringRows.get(target)!=null)parents.addLast(new ParentRoute(page,homeY,target));
        int direction=1;
        if(split)for(int id:ORDER){
            if(id==page)break;
            if(id==target){direction=-1;break;}
        }
        show(target,direction);
    }
    void tick(){
        PlayerService p=a.player();
        if(timer!=null && p!=null)setText(timer,p.timerText());
        if(engine!=null)setText(engine,!prefs.getBoolean("eq",false)?"已关闭":p==null?"播放时生效":p.toneStatus());
        if(bankSummary!=null)setText(bankSummary,bank());
        if(eqSummary!=null)setText(eqSummary,prefs.getBoolean("eq",false)?presetName():"已关闭");
        if(playbackSummary!=null){
            long n=PlaybackCache.size();
            setText(playbackSummary,n==0?"空":android.text.format.Formatter.formatShortFileSize(a,n));
        }
        if(cacheSummary!=null){
            long bytes=CoverStore.diskSize();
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
        clearReturn();enteringRows.clear();
        page=split&&target==ROOT?STYLE:target;
        if(split)for(int id=0;id<sections.length;id++){
            TextView entry=sections[id];entry.setSelected(id==page);
            a.palette.text(entry,id==page?ACCENT:INK);
            a.buttonBg(entry,id==page?SELECTED:CLEAR,15);
        }
        stopDockMotion();
        dockLaunchRow=null;dockChoice=null;dockSwitch=null;dockExtras=null;
        header.removeViews(1,header.getChildCount()-1);content.removeAllViews();presets.clear();
        eqSummary=bankSummary=engine=timer=cacheSummary=playbackSummary=null;
        a.add(header,a.label(TITLES[page],a.tablet()?27:page==ROOT?26:23,INK,true),0,FILL,1);
        if(page==EQ || page==MIDI)
            a.add(header,a.icon(R.drawable.reset,"恢复默认",v->reset()),48,48,0);
        if(page==ROOT)overview();
        if(page==STYLE)style();
        if(page==CLOUD)cloud();
        if(page==PLAY)playback();
        if(page==STORAGE)storage();
        if(page==EQ)equalizer();
        if(page==MIDI)midi();
        if(page==ABOUT)about();
        scroll.scrollTo(0,0);
        if(direction!=0){
            a.enter(header.getChildAt(1),split?0:18*direction,split?12*direction:0);
            a.enter(scroll,split?0:32*direction,split?28*direction:0);
        }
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
    private ImageView badge(int glyph,Tone tint){
        ImageView image=new ImageView(a);image.setImageResource(glyph);
        a.palette.icon(image,tint);image.setBackground(a.rounded(SELECTED,12));
        int pad=a.dp(8);image.setPadding(pad,pad,pad,pad);
        return image;
    }
    private TextView item(LinearLayout target,int glyph,Tone tint,String name,String hint,Runnable action){
        LinearLayout line=a.row();
        line.setPadding(a.dp(14),0,a.dp(14),0);
        a.buttonBg(line,CLEAR,16);
        a.add(line,badge(glyph,tint),36,36,0);
        TextView label=a.label(name,16,INK,true);
        a.add(line,label,WRAP,44,0);a.margin(label,12,0,6,0);
        TextView value=a.label(hint,13,MUTED,false);
        value.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
        a.add(line,value,0,44,1);
        ImageView arrow=new ImageView(a);arrow.setImageResource(R.drawable.forward);a.palette.icon(arrow,MUTED);
        a.add(line,arrow,17,17,0);a.margin(arrow,6,0,0,0);
        line.setOnClickListener(v->action.run());
        a.add(target,line,FILL,56,0);
        return value;
    }
    private final class PillSwitch extends CompoundButton {
        private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final SmoothShape track=new SmoothShape();
        private android.animation.ValueAnimator animator;
        private float position;
        PillSwitch(){
            super(a);setButtonDrawable(null);setBackground(null);track.setCornerRadius(a.dp(13));
            a.palette.bind(this,View::invalidate);
        }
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
            track.setColor(MusicArtwork.blend(a.palette.color(TRACK),a.palette.color(PRIMARY),position));
            track.setBounds((int)x-a.dp(22),(int)mid-a.dp(13),(int)x+a.dp(22),(int)mid+a.dp(13));
            track.draw(c);
            brush.setColor(MusicArtwork.blend(Color.WHITE,a.palette.color(ON_PRIMARY),position));
            c.drawCircle(x+(2*position-1)*a.dp(9),mid,a.dp(10),brush);
        }
    }
    private PillSwitch toggle(LinearLayout target,int icon,Tone tint,String text,String key,boolean fallback,Runnable changed){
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
        a.buttonBg(row,CLEAR,16);row.setOnClickListener(v->toggle.toggle());
        a.add(target,row,FILL,56,0);
        return toggle;
    }
    private void appearanceSelector(){
        heading("外观");
        LinearLayout group=a.row();
        group.setBackground(a.rounded(PANEL,21));
        a.pad(group,5,5);
        a.add(content,group,FILL,60,0);
        int[] icons={R.drawable.automatic,R.drawable.sun,R.drawable.moon};
        for(AppearanceMode mode:AppearanceMode.values()){
            LinearLayout option=a.row();
            option.setGravity(Gravity.CENTER);
            option.setContentDescription(mode.title);
            option.setFocusable(true);
            ImageView image=new ImageView(a);
            image.setImageResource(icons[mode.ordinal()]);
            a.add(option,image,18,18,0);
            a.margin(image,0,0,6,0);
            TextView text=a.label(mode.title,14,MUTED,true);
            text.setGravity(Gravity.CENTER);
            text.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            a.add(option,text,WRAP,FILL,0);
            int width=getResources().getConfiguration().screenWidthDp;
            if(width<355 || getResources().getConfiguration().fontScale>1.15f)image.setVisibility(GONE);
            a.add(group,option,0,FILL,mode==AppearanceMode.SYSTEM?1.28f:1);
            option.setOnClickListener(v->{
                if(a.appearance()==mode)return;
                a.appearance(mode);
                markAppearance(group);
                a.bounce(v);
            });
        }
        markAppearance(group);
    }
    private void markAppearance(LinearLayout group){
        for(int i=0;i<group.getChildCount();i++){
            LinearLayout item=(LinearLayout)group.getChildAt(i);
            boolean selected=i==a.appearance().ordinal();
            item.setSelected(selected);
            Tone tint=selected?ACCENT:MUTED;
            a.palette.text((TextView)item.getChildAt(1),tint);
            a.palette.icon((ImageView)item.getChildAt(0),tint);
            a.buttonBg(item,selected?SELECTED:CLEAR,16);
        }
    }
    private void quality(LinearLayout parent,String key,String name,String[] labels,int fallback,int icon){
        int selected=Quality.index(a,key,labels.length,fallback);
        item(parent,icon,ACCENT,name,labels[selected],()->{
            LinearLayout panel=a.sheetContent(name);
            ScrollView area=new PressFeedback.Scroll(a);LinearLayout choices=a.column();area.addView(choices);
            for(int i=0;i<labels.length;i++){
                int n=i;
                a.option(choices,icon,labels[i]+(n==Quality.index(a,key,labels.length,fallback)?"  ✓":""),()->{
                    prefs.edit().putInt(key,n).apply();
                    if(a.player()!=null)a.player().qualityChanged();
                    reload();
                });
            }
            a.add(panel,area,FILL,Math.min(Math.max(72,a.availableDp()-120),54*labels.length),0);a.presentSheet();
        });
    }
    private void overview(){
        LinearLayout hero=a.row();
        SmoothShape bg=a.palette.gradient(GradientDrawable.Orientation.TL_BR,HERO,SELECTED,HERO_END);
        bg.setCornerRadius(a.dp(21));hero.setBackground(bg);
        hero.setPadding(a.dp(18),0,a.dp(18),0);
        LinearLayout text=a.column();
        a.add(text,a.label("定时关闭",19,INK,true),FILL,32,0);
        timer=a.label("未开启",14,HERO_TEXT,false);
        a.add(text,timer,FILL,23,0);
        a.add(hero,text,0,WRAP,1);
        a.add(hero,badge(R.drawable.moon,ACCENT),46,46,0);
        a.touchFeedback(hero,21);
        hero.setOnClickListener(v->a.timeSheet());
        a.add(content,hero,FILL,82,0);
        heading("偏好设置");
        LinearLayout options=panel();
        enterRow(options,R.drawable.spark,"界面与交互","主题、字体、动效",STYLE);
        enterRow(options,R.drawable.cloud,"云端与标记","账号、快捷操作",CLOUD);
        enterRow(options,R.drawable.play,"播放设置","音质、视频、进度",PLAY);
        enterRow(options,R.drawable.download,"下载与缓存","目录、格式、空间",STORAGE);
        heading("声音");
        LinearLayout sound=panel();
        eqSummary=enterRow(sound,R.drawable.equalizer,"均衡器","",EQ);
        bankSummary=enterRow(sound,R.drawable.piano,"MIDI 音色","",MIDI);
        heading("更多");
        enterRow(panel(),R.drawable.info,"关于 Relaxer","0.2.7 · 安卓预览",ABOUT);
    }
    private TextView enterRow(LinearLayout panel,int glyph,String name,String hint,int target){
        TextView value=item(panel,glyph,ACCENT,name,hint,()->open(target));
        enteringRows.put(target,(View)value.getParent());
        return value;
    }
    private PlaylistHeader findFrostedHeader(){return (PlaylistHeader)header;}
    void refreshFrostedHeader(){findFrostedHeader().setFrosted(FrostAreas.enabled(a,FrostAreas.SETTINGS));}
    void reload(){int y=offset();show(page,0);restoreScroll(page,y);}
    private void choices(LinearLayout box,String key,int fallback,boolean multi,String... labels){
        choiceRow(box,key,fallback,multi,0,labels);
    }
    private void choiceRow(LinearLayout box,String key,int fallback,boolean multi,int offset,String... labels){
        LinearLayout row=a.row();a.add(box,row,FILL,48,0);a.margin(row,10,4,10,6);
        int value=prefs.getInt(key,fallback);
        for(int i=0;i<labels.length;i++){
            int option=offset+i;
            TextView button=chip(labels[i],multi?(value&(1<<option))!=0:value==i);
            button.setTextSize(getResources().getConfiguration().screenWidthDp<370?12:14);
            if(key.endsWith("DockMark")){
                button.setContentDescription((key.startsWith("song")?"Dock歌曲标记":"Dock歌单标记")+labels[i]);
                button.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            }
            button.setOnClickListener(v->{
                int next=multi?prefs.getInt(key,fallback)^(1<<option):option;
                prefs.edit().putInt(key,next).apply();
                for(int n=0;n<row.getChildCount();n++)selected((TextView)row.getChildAt(n),multi?(next&(1<<(offset+n)))!=0:next==n);
                if(page==CLOUD)a.refreshMarks();
                if(key.equals("animationMode")){
                    a.refreshAmbientLight();
                    NativeScrollBars.refresh(a,getRootView());
                }
                if(key.equals(FrostAreas.KEY))a.refreshFrostedHeaders();
                if(key.equals("wordMode"))a.lyricStyleChanged();
                if(key.startsWith("miniSeek") || key.startsWith("hideDock"))a.updateChrome();
                if(key.equals("phoneFullscreen"))a.refreshStatusBar();
            });
            a.add(row,button,0,43,1);
            if(i>0)a.margin(button,6,0,0,0);
        }
    }
    private void barSettings(String orientation,String suffix){
        heading(orientation+" · 可多选");
        LinearLayout box=panel();
        barLabel(box,"迷你播放器进度条");
        choices(box,"miniSeek"+suffix,a.timelineDefault(),true,"Dock栏收起时","Dock栏显示时");
        barLabel(box,"隐藏Dock栏");
        choices(box,"hideDock"+suffix,8,true,"首页歌单","发现页歌单","个人页歌单");
        choiceRow(box,"hideDock"+suffix,8,true,3,"本地个人","云端个人");
    }
    private void barLabel(LinearLayout box,String text){
        TextView label=a.label(text,15,INK,true);
        a.add(box,label,FILL,30,0);a.margin(label,16,6,12,0);
    }
    private void stopDockMotion(){
        if(dockMotion!=null){
            removeCallbacks(dockMotion);dockMotion=null;
        }
    }
    @Override protected void onDetachedFromWindow(){
        stopDockMotion();
        clearReturn();
        super.onDetachedFromWindow();
    }
    private final class DockExtraRows extends FrameLayout{
        final LinearLayout body=a.column();
        private boolean interactive;
        DockExtraRows(){
            super(a);addView(body,new FrameLayout.LayoutParams(FILL,WRAP));
        }
        @Override protected void onMeasure(int w,int h){
            super.onMeasure(w,h);
            setMeasuredDimension(getMeasuredWidth(),Math.round(body.getMeasuredHeight()*dockFraction));
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent event){return !interactive;}
        void frame(float fraction,boolean ready){
            interactive=ready;
            setVisibility(fraction>0?VISIBLE:GONE);
            setImportantForAccessibility(ready?IMPORTANT_FOR_ACCESSIBILITY_AUTO:IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            setDescendantFocusability(ready?FOCUS_AFTER_DESCENDANTS:FOCUS_BLOCK_DESCENDANTS);
            if(!ready)clearFocus();
            body.setAlpha(fraction);
            body.setTranslationY(a.fullMotion()?a.dp(-8)*(1-fraction):0);
            requestLayout();
        }
    }
    private void dockFrame(float fraction,boolean settled){
        dockFraction=fraction;
        View custom=dockLaunchRow.getChildAt(DockPreferences.CUSTOM);
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)custom.getLayoutParams();
        lp.weight=fraction;lp.leftMargin=Math.round(a.dp(6)*fraction);
        custom.setLayoutParams(lp);custom.setVisibility(fraction>0?VISIBLE:GONE);
        custom.setAlpha(Math.min(1,Math.max(0,(fraction-.15f)/.85f)));
        boolean ready=settled && fraction==1f;
        custom.setEnabled(ready);custom.setFocusable(ready);
        custom.setImportantForAccessibility(ready?IMPORTANT_FOR_ACCESSIBILITY_AUTO:IMPORTANT_FOR_ACCESSIBILITY_NO);
        dockExtras.frame(fraction,ready);
    }
    void syncDockOptions(){
        if(page!=STYLE || dockExtras==null)return;
        boolean enabled=a.dockPrefs.enabled();
        if(dockSwitch.isChecked()!=enabled){
            syncingDock=true;dockSwitch.setChecked(enabled);syncingDock=false;
        }
        setText(dockChoice,a.dockPrefs.title());
        int launch=prefs.getInt("launchTab",0);
        for(int i=0;i<dockLaunchRow.getChildCount();i++){
            TextView button=(TextView)dockLaunchRow.getChildAt(i);
            if(button.isSelected()!=(i==launch))selected(button,i==launch);
        }
        float target=enabled?1:0;
        if(!a.motion() || !dockExtras.isLaidOut() && !dockLaunchRow.isLaidOut() || dockFraction==target){
            stopDockMotion();dockFrame(target,true);return;
        }
        if(dockMotion!=null && dockTargetFraction==target)return;
        stopDockMotion();dockTargetFraction=target;
        float start=dockFraction;
        float scale=android.provider.Settings.Global.getFloat(a.getContentResolver(),
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f);
        if(scale<=0){dockFrame(target,true);return;}
        float duration=(a.fullMotion()?310:130)*Math.max(.42f,Math.abs(target-start))*scale;
        android.view.animation.Interpolator ease=new android.view.animation.PathInterpolator(.24f,0,.25f,1f);
        // Limit the distance advanced on a late layout frame. Reversal starts
        // at the last drawn height, even if the first layout stalled.
        dockMotion=new Runnable(){
            long last=android.os.SystemClock.uptimeMillis();
            float elapsed;
            @Override public void run(){
                if(dockMotion!=this)return;
                long now=android.os.SystemClock.uptimeMillis();
                elapsed+=Math.min(now-last,Math.max(32f,duration*.24f));
                last=now;
                if(elapsed>=duration){dockMotion=null;dockFrame(target,true);return;}
                dockFrame(start+(target-start)*ease.getInterpolation(elapsed/duration),false);
                postOnAnimation(this);
            }
        };
        postOnAnimation(dockMotion);
    }
    private float dockTargetFraction;
    private void updateDockDestinations(){
        a.refreshDock();
        syncDockOptions();
    }
    private void style(){
        appearanceSelector();
        toggle(panel(),R.drawable.home,ACCENT,"首页自动回正","homeAutoTop",true,()->{});
        heading("启动页面");
        LinearLayout launchPanel=panel();
        choices(launchPanel,"launchTab",0,false,"首页","发现","我的","自定义歌单");
        dockLaunchRow=(LinearLayout)launchPanel.getChildAt(0);
        heading("Dock栏");
        LinearLayout dock=panel();
        dockSwitch=toggle(dock,R.drawable.playlists,ACCENT,"固定自定义歌单","dockPlaylist",false,()->{
            if(syncingDock)return;
            if(!a.dockPrefs.enabled())a.dockPrefs.disable(false);
            updateDockDestinations();
        });
        dockExtras=new DockExtraRows();
        a.add(dock,dockExtras,FILL,WRAP,0);
        dockChoice=item(dockExtras.body,R.drawable.note,ACCENT,"选择歌单",a.dockPrefs.title(),
                ()->a.chooseDockPlaylist(this::updateDockDestinations));
        dockFrame(a.dockPrefs.enabled()?1:0,true);
        item(dock,R.drawable.menu,ACCENT,"Dock栏排序","",()->a.reorderDock(this::updateDockDestinations));
        LinearLayout visual=panel();a.margin(visual,0,10,0,0);
        toggle(visual,R.drawable.note,ACCENT,"展开背景使用歌曲封面","coverBackground",true,a::refreshBlur);
        toggle(visual,R.drawable.pause,ACCENT,"\u6682\u505c\u65f6\u7f29\u5c0f\u5c01\u9762",MainActivity.SHRINK_PAUSED_COVER,false,a::updatePausedCover);
        toggle(visual,R.drawable.playlists,ACCENT,"歌单顶部使用封面","playlistBackground",true,a::refreshPlaylistBackdrop);
        if(a.sideRail()){
            if(a.screenWidth()>=1000)toggle(dock,R.drawable.home,ACCENT,"展开侧栏文字","tabletLabels",true,a::updateDock);
        }else toggle(dock,R.drawable.home,ACCENT,"Dock栏标识","dockLabels",true,a::updateDock);
        toggle(visual,R.drawable.heart,ACCENT,"在「我的歌单」显示我喜欢","likedInLists",false,a::refreshPlaylistEntries);
        if(a.tablet())toggle(visual,R.drawable.info,ACCENT,"平板全屏显示","tabletFullscreen",true,a::refreshStatusBar);
        else{
            heading("全屏展示 · 可多选");
            choices(panel(),"phoneFullscreen",0,true,"竖屏","横屏");
        }
        toggle(visual,R.drawable.lyrics,ACCENT,"歌词常亮","awake",false,a::keepLyricsAwake);
        item(visual,R.drawable.edit,ACCENT,"界面字体",prefs.getString("fontName","系统默认"),()->{
            LinearLayout panel=a.sheetContent("界面字体");
            a.option(panel,R.drawable.folder,"导入字体文件（TTF / OTF）",a::chooseFont);
            a.option(panel,R.drawable.reset,"恢复系统字体",a::resetFont);
            a.presentSheet();
        });
        barSettings("竖屏","Port");
        barSettings("横屏","Land");
        heading("歌词高亮");
        LinearLayout lyrics=panel();
        choices(lyrics,"wordMode",0,false,"自动逐字","仅原生逐字","逐行");
        toggle(lyrics,R.drawable.lyrics,ACCENT,"AMLL 社区逐字歌词","communityLyrics",false,()->{});
        heading("动画效果");
        LinearLayout animation=panel();
        choices(animation,"animationMode",a.animations(),false,"全量动画","少量动画","关闭动画");
        View divider=new View(a);
        a.palette.bind(divider,v->v.setBackgroundColor(a.palette.color(LINE)));
        animation.addView(divider,new LinearLayout.LayoutParams(FILL,1));
        a.margin(divider,14,2,14,2);
        toggle(animation,R.drawable.sun,ACCENT,"背景流光","flowingHeader",false,a::refreshAmbientLight);
        toggle(animation,R.drawable.playlists,ACCENT,"滚动条",NativeScrollBars.KEY,true,
                ()->NativeScrollBars.refresh(a,getRootView()));
        heading("顶栏渐进模糊 · 可多选");
        LinearLayout frost=panel();
        choiceRow(frost,FrostAreas.KEY,FrostAreas.ALL,true,0,"设置","首页","发现");
        choiceRow(frost,FrostAreas.KEY,FrostAreas.ALL,true,3,"个人","固定","搜索");
        choiceRow(frost,FrostAreas.KEY,FrostAreas.ALL,true,6,"普通歌单","曲库与历史","下载记录");
        note(frost,"仅在列表滚到原有顶栏背后时生效，不影响标题和按钮。");
    }
    private void platformRows(LinearLayout box){
        box.removeAllViews();
        PlatformPanel panel=a.platforms();
        List<MusicPlatform> order=panel.order();
        for(MusicPlatform p:order){
            int index=order.indexOf(p);
            LinearLayout row=a.row();
            a.pad(row,12,0);
            ImageView logo=new ImageView(a);logo.setImageResource(panel.icon(p));
            a.add(row,logo,25,25,0);
            TextView label=a.label(p.title,15,panel.included(p)?INK:MUTED,true);
            a.add(row,label,0,FILL,1);a.margin(label,10,0,0,0);
            for(int step:new int[]{-1,1}){
                int target=index+step;
                ImageButton move=a.icon(R.drawable.down,(step<0?"上移":"下移")+p.title,v->{
                    Collections.swap(order,index,target);
                    panel.configure(order,null);
                    platformRows(box);
                    a.enter(box.getChildAt(target),0,step*10);
                });
                if(step<0)move.setRotation(180);
                boolean enabled=target>=0 && target<order.size();
                move.setEnabled(enabled);move.setAlpha(enabled?1f:.16f);
                a.palette.icon(move,MUTED);a.pad(move,11,10);
                a.add(row,move,42,44,0);
            }
            PillSwitch enabled=new PillSwitch();
            enabled.setChecked(panel.included(p));
            enabled.setContentDescription("长按切换包含"+p.title);
            enabled.setOnCheckedChangeListener((button,on)->{
                panel.configure(order,p);
                a.palette.text(label,on?INK:MUTED);
            });
            a.add(row,enabled,48,48,0);
            a.buttonBg(row,CLEAR,16);row.setOnClickListener(v->enabled.toggle());
            a.add(box,row,FILL,54,0);
        }
    }
    private void cloud(){
        heading("在线内容");
        LinearLayout account=panel();
        item(account,R.drawable.mine,ACCENT,"音乐平台与账号",a.platform().title,a.platforms()::show);
        toggle(account,R.drawable.discover,ACCENT,"首页在线推荐","recommend",true,a::refreshHome);
        heading("长按切换平台");
        LinearLayout order=panel();
        platformRows(order);
        note(content,"按从上到下的顺序循环切换。关闭的平台仍可点按图标选择。");
        heading("歌曲快捷方式 · 可多选");
        LinearLayout shortcuts=panel();
        choices(shortcuts,"quickActions",7,true,"下载","下一首","更多操作");
        note(shortcuts,"关闭“更多操作”后，长按在线歌曲可打开完整菜单。");
        heading("会员标识 · 可多选");
        LinearLayout badges=panel();
        toggle(badges,R.drawable.mine,ACCENT,"账号","accountVip",true,a::refreshMarks);
        toggle(badges,R.drawable.note,ACCENT,"歌曲","songVip",true,a::refreshMarks);
        heading("云端歌曲标记");
        resourceOptions("song",2);
        heading("云端歌单标记");
        resourceOptions("playlist",1);
        heading("Dock固定歌单页");
        LinearLayout dockAppearance=panel();
        toggle(dockAppearance,R.drawable.discover,ACCENT,"歌单页平台标志",DockPreferences.LOGO,true,a::refreshDockAppearance);
        barLabel(dockAppearance,"云端歌单标记");
        choices(dockAppearance,"playlistDockMark",0,false,"跟随","无","云朵","平台标志","平台名");
        barLabel(dockAppearance,"云端歌曲标记");
        choices(dockAppearance,"songDockMark",0,false,"跟随","无","云朵","平台标志","平台名");
        note(dockAppearance,"从Dock或启动页打开时生效。「跟随」沿用上方固定或自建歌单的设置。");
        note(content,"个人指平台个人主页，固定与自建指「我的」里的两类歌单。混合来源的歌单只在「云朵」模式显示云朵。");
    }
    private void resourceOptions(String key,int defaultMark){
        LinearLayout box=panel();
        choices(box,key+"Mark",defaultMark,false,"无","云朵","平台标志","平台名");
        note(box,"显示区域 · 可多选");
        choices(box,key+"Areas",31,true,"首页","发现","个人","固定","自建");
    }
    private void playback(){
        heading("播放行为");
        LinearLayout behavior=panel();
        toggle(behavior,R.drawable.history,ACCENT,"记住退出时的播放进度","remember",true,()->{
            if(a.player()!=null)a.player().updateRemember();
        });
        toggle(behavior,R.drawable.wave,ACCENT,"播放淡入淡出","playbackFade",false,()->{});
        toggle(behavior,R.drawable.next,ACCENT,"迷你播放器滑动切歌","miniSwipe",true,()->{});
        heading("有效播放比例");
        LinearLayout threshold=panel();
        slider(threshold,"听满","threshold",70,100,80,"%",n->{});
        note(threshold,"歌曲开始播放就会出现在最近播放中。正常听满指定比例才计入一次，手动跳转不计。下首歌起生效。");
        heading("音画质量");
        LinearLayout quality=panel();
        quality(quality,"audioQuality","歌曲音质",Quality.AUDIO,0,R.drawable.wave);
        quality(quality,"videoAudioQuality","视频音质",Quality.VIDEO_AUDIO,Quality.videoAudio(a),R.drawable.wave);
        quality(quality,"videoQuality","视频画质",Quality.VIDEO,4,R.drawable.play);
        note(quality,"以所选档位为上限，找不到可用资源时逐档降低。");
        heading("本地视频播放");
        choices(panel(),"localVideo",0,false,"视频","只音频");
        heading("云端视频播放");
        choices(panel(),"cloudVideo",0,false,"视频","只音频");
        note(content,"视频模式在展开播放器时加载画面。收起播放器后只播放音频。");
    }
    private String directoryName(String key){
        String value=prefs.getString(key,"");
        if(value.isEmpty())return key.equals("downloadTree")?"Music/Relaxer · Movies/Relaxer":"Music/Relaxer";
        String id=android.provider.DocumentsContract.getTreeDocumentId(android.net.Uri.parse(value));
        return id.replace("primary:","内部存储/");
    }
    private void directory(LinearLayout box,String key,String title){
        boolean downloads=key.equals("downloadTree");
        item(box,R.drawable.folder,ACCENT,title,"更改",()->{
            LinearLayout body=a.sheetContent(title);
            boolean custom=!prefs.getString(key,"").isEmpty();
            if(custom)a.option(body,R.drawable.external,"打开目录",()->a.viewDirectory(key));
            if(!downloads && custom)a.option(body,R.drawable.refresh,"重新扫描",a::scanLibrary);
            a.option(body,R.drawable.folder,"选择新目录",()->a.chooseDirectory(downloads));
            if(custom)a.option(body,R.drawable.reset,"恢复默认目录",()->a.directoryChanged(key,""));
            a.presentSheet();
        });
        note(box,directoryName(key));
    }
    private void storage(){
        heading("目录");
        LinearLayout folders=panel();
        directory(folders,"musicTree","本地音乐目录");
        directory(folders,"downloadTree","下载目录");
        note(content,"选择本地目录后扫描子文件夹，手动转换也保存到这里。更改目录会保留已导入的文件。");
        heading("下载");
        LinearLayout downloads=panel();
        note(downloads,"视频下载");
        choices(downloads,"videoDownload",0,false,"只音频","音视频");
        toggle(downloads,R.drawable.wave,ACCENT,"自动转换为公有格式","autoConvert",true,()->{});
        toggle(downloads,R.drawable.library,ACCENT,"下载后自动导入本地","autoImport",true,()->{});
        note(downloads,"MP3、FLAC、M4A、WAV保留原格式。开启转换后，其他可解码的音频转为M4A。音视频合并保存为MP4。");
        heading("播放缓存");
        LinearLayout playback=panel();
        toggle(playback,R.drawable.note,ACCENT,"播放缓存","playbackCache",true,()->{});
        item(playback,R.drawable.settings,ACCENT,"播放缓存上限",size(PlaybackCache.limit(a)),()->{
            LinearLayout body=a.sheetContent("播放缓存上限");
            ScrollView area=new PressFeedback.Scroll(a);LinearLayout rows=a.column();area.addView(rows);
            for(int i=0;i<PlaybackCache.SIZES.length;i++){
                int value=i;
                long bytes=PlaybackCache.SIZES[i]*1024L*1024;
                a.option(rows,R.drawable.folder,size(bytes)+(bytes==PlaybackCache.limit(a)?"  ✓":""),()->{
                    prefs.edit().putInt("playbackLimit",value).apply();PlaybackCache.trim(a);reload();
                });
            }
            a.add(body,area,FILL,Math.max(90,Math.min(a.availableDp()-120,324)),0);a.presentSheet();
        });
        playbackSummary=item(playback,R.drawable.reset,ACCENT,"清除播放缓存","",()->a.confirm("清除播放缓存？",
                "清理后需要联网重新获取音频。不会删除下载的文件、收藏和歌单。","清除缓存",()->PlaybackCache.clear(a,null)));
        note(playback,"完整缓存的歌曲和视频音轨可在相同账号、音质下离线重播。最多保留7天，超出上限先清理最久没听的内容。单条超过128MB或平台禁止缓存时仅在线播放。关闭后下次播放生效。");
        heading("封面缓存");
        LinearLayout cache=panel();
        item(cache,R.drawable.folder,ACCENT,"缓存位置","更改",this::cacheLocation);
        note(cache,CoverStore.directory(a).getAbsolutePath());
        item(cache,R.drawable.settings,ACCENT,"缓存占用上限",size(CoverStore.limit(a)),()->{
            LinearLayout body=a.sheetContent("缓存占用上限");
            ScrollView area=new PressFeedback.Scroll(a);LinearLayout rows=a.column();area.addView(rows);
            for(int i=0;i<CoverStore.SIZES.length;i++){
                int value=i;
                long bytes=CoverStore.SIZES[i]*1024L*1024;
                a.option(rows,R.drawable.folder,size(bytes)+(bytes==CoverStore.limit(a)?"  ✓":""),()->{
                    prefs.edit().putInt("cacheLimit",value).apply();a.cacheOptions(null);reload();
                });
            }
            a.add(body,area,FILL,Math.max(90,Math.min(a.availableDp()-120,432)),0);a.presentSheet();
        });
        cacheSummary=item(cache,R.drawable.reset,ACCENT,"清除封面缓存","",()->a.confirm("清除封面缓存？",
                "只清理封面图片，保留音乐、歌单、下载和登录状态。","清除缓存",()->{a.clearCoverCache();tick();}));
    }
    private String size(long bytes){return bytes>=(1L<<30)?(bytes>>30)+" GB":(bytes>>20)+" MB";}
    private void cacheLocation(){
        LinearLayout body=a.sheetContent("缓存位置");
        note(body,"切换位置后清理原目录的封面缓存。安卓系统可在空间不足时回收这些文件。");
        a.option(body,R.drawable.folder,"应用内部缓存",()->{a.cacheOptions("");reload();});
        int index=0;
        for(java.io.File root:a.getExternalCacheDirs())if(root!=null){
            String title=index++==0?"应用外部缓存":"存储卡缓存 "+index;
            a.option(body,R.drawable.folder,title,()->{a.cacheOptions(root.getPath());reload();});
        }
        a.presentSheet();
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
        v.setSelected(on);a.palette.text(v,on?ACCENT:INK);
        a.buttonBg(v,on?SELECTED:SOFT,18);
    }
    private void equalizer(){
        LinearLayout controls=panel();
        toggle(controls,R.drawable.equalizer,ACCENT,"启用均衡器","eq",false,this::applyTone);
        toggle(controls,R.drawable.wave,ACCENT,"自动预留余量","headroom",true,this::applyTone);
        engine=a.label("播放时生效",13,MUTED,false);
        a.add(content,engine,FILL,34,0);a.margin(engine,6,2,0,0);
        curve=new Curve();
        a.add(content,curve,FILL,110,0);
        heading("预设");
        LinearLayout chips=a.row();
        HorizontalScrollView presetsScroll=new PressFeedback.Horizontal(a);
        presetsScroll.addView(chips);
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
        a.palette.progress(bar);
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
        bankSummary=item(sounds,R.drawable.piano,ACCENT,"当前音色","",()->{
            if(!prefs.contains("bankName")){a.importBank();return;}
            boolean custom=prefs.getBoolean("custom",false);
            a.confirm("切换音色库",custom?"恢复内置的GeneralUser GS音色库？":"切换到"+prefs.getString("bankName","自定义音色库")+"？",
                    "切换",()->{prefs.edit().putBoolean("custom",!custom).apply();tick();});
        });
        item(sounds,R.drawable.add,ACCENT,"导入音色库","SF2 / SF3",a::importBank);
        item(sounds,R.drawable.library,ACCENT,"导入MIDI歌曲","MID / MIDI",a::importMidi);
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
        note(content,"本地歌曲和自建歌单保存在设备上。首页可用当前平台补充推荐，可在设置中关闭。在线搜索词在提交或切换搜索平台时发送。扫码登录信息经加密后仅保存在本机。最近播放、手动加入队列的歌曲和下载文件保存在本机。");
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
            p.setColor(a.palette.color(LINE));p.setStrokeWidth(a.dp(1));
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
            p.setShader(new LinearGradient(0,0,0,getHeight(),(a.palette.color(PRIMARY)&0xffffff)|0x99000000,a.palette.color(PRIMARY)&0xffffff,Shader.TileMode.CLAMP));
            c.drawPath(fill,p);p.setShader(null);
            p.setColor(a.palette.color(ACCENT));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(a.dp(2));c.drawPath(line,p);
            p.setStyle(Paint.Style.FILL);p.setColor(a.palette.color(ACCENT));
            for(int i=0;i<10;i++)c.drawCircle(left+i*dx,mid-gains[i]*(mid-a.dp(13))/12,a.dp(3),p);
        }
    }
}
