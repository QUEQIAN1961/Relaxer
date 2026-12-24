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
    static final int ROOT=0, EQ=1, MIDI=2, ABOUT=3, STYLE=4, CLOUD=5, PLAY=6, STORAGE=7,LYRICS=8,FLOW=9,
            APPEARANCE=10,COVERS=11,FROST=12,BARS=13,FUSION=14,MARKS=15,QUALITY=16,CACHE=17,DISCLAIMER=18;
    private static final int FILL=-1, WRAP=-2;
    private static final String[] TITLES={"设置","均衡器","MIDI 音色","关于 Relaxer","首页与Dock栏","平台与账号","播放设置","目录与下载","歌词","背景与颜色",
            "外观与动效","封面显示","渐进模糊","横竖屏布局","融合搜索","云端标记","音质与视频","缓存管理","免责声明"};
    private final MainActivity a;
    private final SharedPreferences prefs;
    private final LinearLayout header, content;
    private final ScrollView scroll;
    private int page, homeY, lyricTab;
    private OptionRows flowPreview;
    private boolean pinned;
    private String flowMode;
    private AlbumMotion demo;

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
    private OptionRows dockExtras;
    private boolean syncingDock;
    private static final int[] ORDER={ROOT,PLAY,QUALITY,LYRICS,EQ,MIDI,APPEARANCE,STYLE,FLOW,CLOUD,FUSION,MARKS,STORAGE,CACHE,ABOUT};
    private static int category(int id){
        switch(id){
            case COVERS:case FROST:return APPEARANCE;
            case BARS:return STYLE;
            case DISCLAIMER:return ABOUT;
            default:return id;
        }
    }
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
        a.enter(detailPane,0,0);
    }
    // Use the rail's actual position, including a reversal before entry finishes.
    private void exitFrame(float progress){
        detailPane.setAlpha(1-progress);
        detailPane.setTranslationY(a.fullMotion()?a.dp(18)*progress:0);
        returning.setAlpha(progress);
        returning.setTranslationY(0);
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
                String group=id==PLAY?"播放与声音":id==APPEARANCE?"界面与交互":id==CLOUD?"在线内容":id==STORAGE?"文件与存储":id==ABOUT?"更多":null;
                if(group!=null){
                    TextView label=a.label(group,13,MUTED,true);a.pad(label,24,0);a.add(entries,label,FILL,36,0);
                }
                TextView entry=sections[id]=a.label(id==ROOT?"定时关闭":TITLES[id],16,INK,true);
                a.add(entries,entry,FILL,49,0);a.pad(entry,15,0);
                a.margin(entry,12,2,12,2);
                entry.setOnClickListener(v->{if(id==ROOT)a.timeSheet();else if(id!=page){parents.clear();open(id);}});
            }
            detail=a.column();a.add(this,detail,0,FILL,1);
            a.pad(detail,Math.max(6,(a.screenWidth()-1100)/2),0);
            a.add(header,new View(a),14,1,0);
        }else a.add(header,a.icon(R.drawable.back,"返回",v->a.onBackPressed()),48,48,0);
        detailPane=detail;
        a.add(detail,header,FILL,a.topHeight(),0);
        scroll=new PressFeedback.Scroll(a);
        NativeScrollBars.vertical(a,scroll,NativeScrollBars.PRIMARY);
        scroll.setOnScrollChangeListener((s,x,y,ox,oy)->pinPreview());
        content=a.column();
        content.setPadding(a.dp(16),0,a.dp(16),a.dp(8));
        scroll.addView(content,new ScrollView.LayoutParams(FILL,WRAP));
        int edge=a.tablet()?detail.getPaddingLeft():0;
        if(edge>0){detail.setClipToPadding(false);findFrostedHeader().extendSurface(edge);}
        findFrostedHeader().compactFrost=!a.tablet();
        findFrostedHeader().bindScroll(scroll,content,edge);
        refreshFrostedHeader();
        a.add(detail,scroll,FILL,0,1);
        homeY=state==null?0:state.getInt("homeY");
        restore(state==null?ROOT:state.getInt("settingsPage"),state==null?0:state.getInt("settingsY"));
        int[] trail=state==null?null:state.getIntArray("settingsParents");
        if(trail!=null)for(int i=0;i+2<trail.length;i+=3)
            if(!split || trail[i]!=ROOT)parents.addLast(new ParentRoute(trail[i],trail[i+1],trail[i+2]));
    }
    void save(Bundle state){
        state.putInt("settingsPage",page);state.putInt("settingsY",offset());state.putInt("homeY",homeY);
        int[] trail=new int[parents.size()*3];int i=0;
        for(ParentRoute route:parents){trail[i++]=route.page;trail[i++]=route.y;trail[i++]=route.key;}
        state.putIntArray("settingsParents",trail);
    }
    int page(){return page;}
    ScrollView scroller(){return scroll;}
    int offset(){return scroll.getScrollY();}
    void restore(int target,int y){parents.clear();show(target,0);restoreScroll(page,y);}
    private void restoreScroll(int target,int y){
        if(y<=0)return;
        scroll.addOnLayoutChangeListener(new OnLayoutChangeListener(){
            public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){
                v.removeOnLayoutChangeListener(this);
                if(page==target){v.scrollTo(0,y);header.invalidate();}
            }
        });
    }
    boolean backWithin(int entry){
        return (entry==ROOT || category(page)!=page) && back();
    }
    boolean back(){
        if(page==ROOT)return false;
        if(category(page)!=page && parents.isEmpty()){show(category(page),-1);return true;}
        if(split && parents.isEmpty())return false;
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
                int y=scroll.getScrollY(),height=scroll.getHeight()-scroll.getPaddingBottom();
                if(target.top<y)scroll.scrollTo(0,target.top);
                else if(target.bottom>y+height)scroll.scrollTo(0,target.bottom-height);
                header.invalidate();playReturn(row,parent.key);return true;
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
        if(enteringRows.get(target)!=null)parents.addLast(new ParentRoute(page,homeY,target));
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
    private static void setText(TextView v,String text){if(!UiText.t(text).contentEquals(v.getText()))v.setText(UiText.t(text));}
    String bank(){return prefs.getBoolean("custom",false)?prefs.getString("bankName","自定义音色库"):"GeneralUser GS";}
    String eqName(){return prefs.getBoolean("eq",false)?presetName():"已关闭";}
    private String presetName(){
        int preset=prefs.getInt("preset",0);
        return preset<0 || preset>=ToneCurve.NAMES.length?"自定义":ToneCurve.NAMES[preset];
    }
    private void show(int target,int direction){
        clearReturn();enteringRows.clear();
        if(target!=FLOW || page!=FLOW)flowMode=null;
        if(target!=LYRICS || page!=LYRICS)lyricTab=0;
        flowPreview=null;demo=null;pinned=false;
        page=split&&target==ROOT?PLAY:target;
        if(split)for(int id:ORDER){
            TextView entry=sections[id];boolean current=id==category(page);
            entry.setSelected(current);a.palette.text(entry,current?ACCENT:INK);
            a.buttonBg(entry,current?SELECTED:CLEAR,15);
        }
        stopDockMotion();
        dockLaunchRow=null;dockChoice=null;dockSwitch=null;dockExtras=null;
        header.removeViews(1,header.getChildCount()-1);content.removeAllViews();presets.clear();
        eqSummary=bankSummary=engine=timer=cacheSummary=playbackSummary=null;
        if(split && category(page)!=page)a.add(header,a.icon(R.drawable.back,"返回",v->back()),46,48,0);
        a.add(header,a.label(TITLES[page],a.tablet()?27:page==ROOT?26:23,INK,true),0,FILL,1);
        if(page==EQ || page==MIDI)
            a.add(header,a.icon(R.drawable.reset,"恢复默认",v->reset()),48,48,0);
        if(page==ROOT)overview();
        if(page==STYLE)style();
        if(page==APPEARANCE)appearanceOptions();
        if(page==COVERS)coverSettings();
        if(page==FROST)frostSettings();
        if(page==BARS){barSettings("竖屏","Port");barSettings("横屏","Land");}
        if(page==FUSION)fusionOptions();
        if(page==MARKS)markOptions();
        if(page==QUALITY)qualityOptions();
        if(page==CACHE)cacheSettings();
        if(page==CLOUD)cloud();
        if(page==PLAY)playback();
        if(page==STORAGE)storage();
        if(page==EQ)equalizer();
        if(page==MIDI)midi();
        if(page==ABOUT)about();
        if(page==DISCLAIMER)disclaimer();
        if(page==LYRICS)lyricOptions();
        if(page==FLOW)motionOptions();
        scroll.scrollTo(0,0);
        // The same ScrollView can be rebuilt and restored to exactly the same
        // offset in one layout. Position tracking alone cannot detect that.
        header.invalidate();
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
        label.setMaxWidth(a.dp(Math.min(280,a.screenWidth()-148)));
        label.setAutoSizeTextTypeUniformWithConfiguration(11,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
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
        title.setSingleLine(false);title.setMaxLines(2);
        title.setAutoSizeTextTypeUniformWithConfiguration(11,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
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
    private void appearanceSelector(LinearLayout card){
        LinearLayout group=a.row();
        a.pad(group,6,2);
        a.add(card,group,FILL,54,0);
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
        heading("播放与声音");
        LinearLayout audio=panel();
        enterRow(audio,R.drawable.play,TITLES[PLAY],"播放行为",PLAY);
        enterRow(audio,R.drawable.wave,TITLES[QUALITY],"",QUALITY);
        enterRow(audio,R.drawable.lyrics,TITLES[LYRICS],"排版、倾斜、显示",LYRICS);
        eqSummary=enterRow(audio,R.drawable.equalizer,TITLES[EQ],"",EQ);
        bankSummary=enterRow(audio,R.drawable.piano,TITLES[MIDI],"",MIDI);
        heading("界面与交互");
        LinearLayout visual=panel();
        enterRow(visual,R.drawable.spark,TITLES[APPEARANCE],"主题、字体、动效",APPEARANCE);
        enterRow(visual,R.drawable.home,TITLES[STYLE],"启动页面",STYLE);
        enterRow(visual,R.drawable.sun,TITLES[FLOW],"流光色",FLOW);
        heading("在线内容");
        LinearLayout cloud=panel();
        enterRow(cloud,R.drawable.cloud,TITLES[CLOUD],a.platform().title,CLOUD);
        enterRow(cloud,R.drawable.search,TITLES[FUSION],prefs.getBoolean("fusion",false)?"多平台搜索":"跟随当前平台",FUSION);
        enterRow(cloud,R.drawable.discover,TITLES[MARKS],"",MARKS);
        heading("文件与存储");
        LinearLayout data=panel();
        enterRow(data,R.drawable.download,TITLES[STORAGE],"下载格式",STORAGE);
        enterRow(data,R.drawable.settings,TITLES[CACHE],size(PlaybackCache.size()+CoverStore.diskSize()),CACHE);
        heading("更多");
        enterRow(panel(),R.drawable.info,TITLES[ABOUT],AndroidUpdates.current(a),ABOUT);
    }
    private TextView enterRow(LinearLayout panel,int glyph,String name,String hint,int target){
        TextView value=item(panel,glyph,ACCENT,name,hint,()->open(target));
        enteringRows.put(target,(View)value.getParent());
        return value;
    }
    PlaylistHeader findFrostedHeader(){return (PlaylistHeader)header;}
    void refreshFrostedHeader(){findFrostedHeader().setFrosted(a.settingsActive() && !leavingLandscape() && FrostAreas.enabled(a,FrostAreas.SETTINGS));}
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
                button.setContentDescription((key.startsWith("song")?UiText.t("Dock歌曲标记"):UiText.t("Dock歌单标记"))+labels[i]);
                button.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            }
            button.setOnClickListener(v->{
                int next=multi?prefs.getInt(key,fallback)^(1<<option):option;
                prefs.edit().putInt(key,next).apply();
                for(int n=0;n<row.getChildCount();n++)selected((TextView)row.getChildAt(n),multi?(next&(1<<(offset+n)))!=0:next==n);
                if(page==CLOUD || page==MARKS)a.refreshMarks();
                if(key.equals("animationMode")){
                    a.refreshAmbientLight();
                    NativeScrollBars.refresh(a,getRootView());
                }
                if(key.equals(FrostAreas.KEY))a.refreshFrostedHeaders();
                if(key.equals(FrostAreas.BOTTOM_AREAS))a.refreshBottomFrost();
                if(key.equals("wordMode") || key.equals("lyricsAlign")){a.lyricStyleChanged();previewLyrics();}
                if(key.startsWith("flow"))a.refreshBlur();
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
        choices(box,"hideDock"+suffix,40,true,"首页歌单","发现页歌单","个人页歌单");
        choiceRow(box,"hideDock"+suffix,40,true,3,"本地个人","云端个人","搜索结果");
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
    private final class OptionRows extends FrameLayout{
        final LinearLayout body=a.column();
        private boolean interactive;
        private float progress;
        private Runnable motion;
        void initial(boolean show){frame(show?1:0,show);}
        void reveal(boolean show){
            stop();
            float end=show?1f:0f;
            if(progress==end || !a.motion() || !isAttachedToWindow()){
                initial(show);return;
            }
            motion=animateRows(progress,end,(fraction,done)->{
                if(done)motion=null;
                frame(fraction,done && show);
            });
        }
        private void stop(){
            if(motion!=null){SettingsView.this.removeCallbacks(motion);motion=null;}
        }
        @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
        OptionRows(){
            super(a);addView(body,new FrameLayout.LayoutParams(FILL,WRAP));
        }
        @Override protected void onMeasure(int w,int h){
            super.onMeasure(w,h);
            setMeasuredDimension(getMeasuredWidth(),Math.round(body.getMeasuredHeight()*progress));
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent event){return !interactive;}
        void frame(float fraction,boolean ready){
            progress=fraction;interactive=ready;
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
        dockMotion=animateRows(dockFraction,target,(fraction,done)->{
            if(done)dockMotion=null;
            dockFrame(fraction,done);
        });
    }
    private interface RowFrame {void update(float fraction,boolean done);}
    private Runnable animateRows(float start,float target,RowFrame frame){
        float scale=android.provider.Settings.Global.getFloat(a.getContentResolver(),
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f);
        if(scale<=0){frame.update(target,true);return null;}
        float duration=(a.fullMotion()?310:130)*Math.max(.42f,Math.abs(target-start))*scale;
        android.view.animation.Interpolator ease=new android.view.animation.PathInterpolator(.28f,.04f,.30f,1f);
        // Limit layout jumps after late frames. A reversal starts at the last
        // applied fraction. Post on the parent even when the rows are GONE.
        Runnable animation=new Runnable(){
            long last=android.os.SystemClock.uptimeMillis();
            float elapsed;
            @Override public void run(){
                long now=android.os.SystemClock.uptimeMillis();
                elapsed+=Math.min(now-last,Math.max(20f,duration*.14f));
                last=now;
                if(elapsed>=duration){frame.update(target,true);return;}
                frame.update(start+(target-start)*ease.getInterpolation(elapsed/duration),false);
                postOnAnimation(this);
            }
        };
        postOnAnimation(animation);
        return animation;
    }
    private float dockTargetFraction;
    private void updateDockDestinations(){
        a.refreshDock();
        syncDockOptions();
    }
    private LinearLayout lyricSample;
    private void previewLyrics(){
        if(lyricSample==null || page!=LYRICS)return;
        lyricSample.removeAllViews();
        int extra=Math.round(Math.abs(prefs.getInt("lyricsTilt",0))*Math.min(560,a.screenWidth())*.012f);
        lyricSample.setPadding(a.dp(24),a.dp(22),a.dp(24),a.dp(22+extra));
        int align=prefs.getInt("lyricsAlign",1),tilt=prefs.getInt("lyricsTilt",0);
        String[] lines={"一滴能映天","Small steps make a trail","一弦也成曲","Slow rain fills the well"};
        for(int i=0;i<4;i++){
            TextView line=a.label(lines[i],16,WHITE,true);
            line.setTextSize(16*prefs.getInt("lyricsSize",100)*.01f);
            line.setAlpha(i==1?1:.58f);line.setGravity(Gravity.CENTER_VERTICAL|(align==0?Gravity.LEFT:align==2?Gravity.RIGHT:Gravity.CENTER_HORIZONTAL));
            line.setAutoSizeTextTypeUniformWithConfiguration(10,Math.round(16*prefs.getInt("lyricsSize",100)*.01f),1,android.util.TypedValue.COMPLEX_UNIT_SP);
            line.setRotation(LyricView.angle(tilt,prefs.getInt("lyricsStart",30),prefs.getInt("lyricsCurve",100)*.01f,(i+.5f)/4));
            line.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{v.setPivotX(tilt<0?r-l:0);v.setPivotY((b-t)*.5f);});
            a.add(lyricSample,line,FILL,Math.round(20+prefs.getInt("lyricsSpace",100)*.16f),0);
        }
    }
    private void range(LinearLayout box,String title,String key,int min,int max,int step,int fallback,String unit){
        LinearLayout head=a.row();a.pad(head,16,0);a.add(box,head,FILL,38,0);
        a.add(head,a.label(title,15,INK,true),0,38,1);
        int value=prefs.getInt(key,fallback);
        TextView reading=a.label(value+unit,15,ACCENT,true);a.add(head,reading,WRAP,38,0);
        LinearLayout line=a.row();a.add(box,line,FILL,42,0);
        SeekBar bar=new SeekBar(a);a.palette.progress(bar);bar.setMax((max-min)/step);bar.setProgress((value-min)/step);
        bar.setContentDescription(title);
        for(int sign:new int[]{-1,1}){
            TextView move=a.label(sign<0?"−":"+",22,INK,true);move.setGravity(Gravity.CENTER);
            a.touchFeedback(move,18);move.setOnClickListener(v->bar.setProgress(bar.getProgress()+sign));a.add(line,move,44,42,0);
            if(sign<0)a.add(line,bar,0,42,1);
        }
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int i,boolean user){
                int n=min+i*step;reading.setText(n+unit);prefs.edit().putInt(key,n).apply();
                if(page==LYRICS){previewLyrics();if(!user)a.lyricStyleChanged();}
            }
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){if(page==LYRICS)a.lyricStyleChanged();}
        });
    }
    private void lyricOptions(){
        lyricSample=a.column();a.pad(lyricSample,25,22);
        SmoothShape bg=a.palette.gradient(GradientDrawable.Orientation.TL_BR,SKY,LAKE,FOREST);bg.setCornerRadius(a.dp(22));
        lyricSample.setClipToPadding(false);lyricSample.setBackground(bg);lyricSample.setClipToOutline(true);a.add(content,lyricSample,FILL,WRAP,0);previewLyrics();
        LinearLayout tabs=a.row();a.add(content,tabs,FILL,44,0);a.margin(tabs,0,12,0,12);
        LinearLayout text=panel();
        range(text,"字号","lyricsSize",65,160,5,100,"%");range(text,"歌词间距","lyricsSpace",25,200,5,100,"%");
        choices(text,"lyricsAlign",1,false,"左对齐","居中","右对齐");
        LinearLayout tilt=panel();
        range(tilt,"倾斜角度","lyricsTilt",-12,12,1,0,"°");range(tilt,"起始位置","lyricsStart",0,90,5,30,"%");
        range(tilt,"曲率","lyricsCurve",25,300,5,100,"%");
        item(tilt,R.drawable.reset,ACCENT,"恢复默认","",()->{
            prefs.edit().remove("lyricsSize").remove("lyricsSpace").remove("lyricsAlign").remove("lyricsTilt")
                .remove("lyricsStart").remove("lyricsCurve").apply();a.lyricStyleChanged();reload();
        });
        LinearLayout display=panel();
        toggle(display,R.drawable.lyrics,ACCENT,"西文歌词逐字滚动","latinLetters",false,a::lyricStyleChanged);
        toggle(display,R.drawable.play,ACCENT,"打开播放页时直接显示歌词","lyricsFirst",false,()->{});
        toggle(display,R.drawable.lyrics,ACCENT,"显示翻译","translation",true,()->{
            prefs.edit().putInt("lyricMode",prefs.getBoolean("translation",true)?0:1).apply();a.lyricStyleChanged();
        });
        toggle(display,R.drawable.note,ACCENT,"歌名下方显示当前歌词","miniLyrics",false,a::artworkChanged);
        toggle(display,R.drawable.lyrics,ACCENT,"歌词常亮","awake",false,a::keepLyricsAwake);
        barLabel(display,"歌词高亮");
        choices(display,"wordMode",0,false,"自动逐字","仅原生逐字","逐行");
        toggle(display,R.drawable.lyrics,ACCENT,"AMLL 社区逐字歌词","communityLyrics",false,()->{});
        String[] titles={"排版","倾斜","显示"};
        LinearLayout[] groups={text,tilt,display};
        for(int i=0;i<groups.length;i++){
            int target=i;
            groups[i].setVisibility(i==lyricTab?VISIBLE:GONE);
            TextView button=chip(titles[i],i==lyricTab);
            a.add(tabs,button,0,FILL,1);if(i!=0)a.margin(button,7,0,0,0);
            button.setOnClickListener(v->{
                if(lyricTab==target)return;
                int from=lyricTab;lyricTab=target;
                selected((TextView)tabs.getChildAt(from),false);selected(button,true);
                groups[from].animate().cancel();groups[from].setVisibility(GONE);
                groups[target].setVisibility(VISIBLE);
                a.enter(groups[target],target>from?18:-18,0);
            });
        }
    }
    private void pinPreview(){
        if(flowPreview==null)return;
        int y=scroll.getScrollY();
        boolean next=flowPreview.interactive && flowPreview.getVisibility()==VISIBLE && flowPreview.getHeight()>0 && y>=flowPreview.getBottom();
        flowPreview.setTranslationY(next?y:0);
        if(next==pinned)return;
        pinned=next;
        flowPreview.animate().cancel();
        flowPreview.setTranslationZ(next?a.dp(5):0);
        flowPreview.setClickable(next);
        if(next && a.motion()){
            flowPreview.setAlpha(0);flowPreview.animate().alpha(1).setDuration(155).start();
        }else flowPreview.setAlpha(1);
    }
    private void motionOptions(){
        if(flowMode==null)flowMode=FusionSearch.on(prefs)?"fusion":a.platform().name();
        demo=new AlbumMotion(prefs);
        demo.publish(a.player()==null?null:a.player().cover(),a.palette.color(PRIMARY),Appearance.flowColors(prefs,flowMode));
        AlbumMotion sample=demo;
        OptionRows previewRows=new OptionRows();flowPreview=previewRows;
        View preview=new View(a){
            final Rect area=new Rect();
            @Override protected void onDraw(Canvas canvas){
                area.set(0,0,getWidth(),getHeight());
                if(sample.draw(canvas,area,a.fullMotion() && isShown() && hasWindowFocus() && a.ambientForeground(),a.palette.dark()))postInvalidateDelayed(42);
            }
        };
        preview.setBackground(a.palette.gradient(GradientDrawable.Orientation.TL_BR,HERO,HAZE,HERO_END));
        ((SmoothShape)preview.getBackground()).setCornerRadius(a.dp(20));preview.setClipToOutline(true);
        previewRows.addOnLayoutChangeListener((view,l,t,r,b,ol,ot,or,ob)->pinPreview());
        boolean active=prefs.getBoolean("dynamic",false);
        previewRows.initial(active);
        a.add(content,previewRows,FILL,WRAP,0);
        a.add(previewRows.body,preview,FILL,130,0);a.margin(preview,0,0,0,12);
        LinearLayout options=panel();
        toggle(options,R.drawable.sun,ACCENT,"动态背景","dynamic",false,()->{previewRows.reveal(prefs.getBoolean("dynamic",false));pinPreview();a.refreshBlur();});
        toggle(options,R.drawable.wave,ACCENT,"跟随音乐节奏","flowBeat",false,a::requestBeat);
        choices(options,"flowIntensity",2,false,"柔和","弱","均衡","强","超强");
        range(options,"缩放","flowZoom",0,200,5,100,"%");range(options,"亮度","flowLight",0,200,5,100,"%");
        range(options,"响应速度","flowResponse",25,200,5,100,"%");
        heading("流光色");LinearLayout pigments=panel();
        toggle(pigments,R.drawable.sun,ACCENT,"背景流光","flowingHeader",false,a::refreshAmbientLight);
        flowEditor(pigments);
        heading("流动");LinearLayout motion=panel();
        range(motion,"速度","flowSpeed",0,200,5,100,"%");range(motion,"幅度","flowDrift",0,150,5,100,"%");
        range(motion,"呼吸","flowBreath",0,200,5,100,"%");
        toggle(motion,R.drawable.repeat,ACCENT,"反向","flowReverse",false,()->{});
        item(motion,R.drawable.reset,ACCENT,"恢复默认","",()->{
            SharedPreferences.Editor edit=prefs.edit();
            for(String key:new String[]{"Intensity","Zoom","Light","Response","Speed","Drift","Breath","Reverse"})edit.remove("flow"+key);
            edit.apply();reload();
        });
    }
    private void coverOptions(LinearLayout box){
        note(box,"封面裁剪");
        LinearLayout styles=a.row();a.add(box,styles,FILL,80,0);
        for(int i=0;i<4;i++){
            int n=i;FrameLayout cell=new FrameLayout(a);a.add(styles,cell,0,70,1);
            ImageView image=a.image(new int[]{0,3,10,26}[i]);
            if(a.player()!=null&&a.player().cover()!=null)image.setImageBitmap(a.player().cover());
            else image.setImageDrawable(new MusicArtwork(MusicArtwork.COVER,27));
            cell.addView(image,new FrameLayout.LayoutParams(a.dp(52),a.dp(52),Gravity.CENTER));
            cell.setContentDescription(new String[]{UiText.t("方形"),UiText.t("小圆角"),UiText.t("大圆角"),UiText.t("圆形")}[i]);
            a.buttonBg(cell,prefs.getInt("coverShape",1)==i?SELECTED:CLEAR,16);
            cell.setOnClickListener(v->{prefs.edit().putInt("coverShape",n).apply();a.artworkChanged();reload();});
        }
    }
    private void language(){
        LinearLayout body=a.sheetContent("应用语言");
        ScrollView list=new PressFeedback.Scroll(a);LinearLayout rows=a.column();list.addView(rows);
        int selected=UiText.index(a);
        for(int i=0;i<UiText.CODES.length;i++){
            int choice=i;boolean active=selected==i;
            TextView name=a.label((active?"✓   ":"      ")+(i==0?UiText.t(UiText.NAMES[0]):UiText.NAMES[i]),16,active?ACCENT:INK,active);
            a.add(rows,name,FILL,47,0);a.pad(name,20,0);a.buttonBg(name,active?SELECTED:CLEAR,14);
            name.setOnClickListener(v->{
                a.dismissSheet();if(active)return;
                prefs.edit().putInt("appLanguage",choice).apply();a.recreate();
            });
        }
        a.add(body,list,FILL,Math.max(88,Math.min(a.availableDp()-145,47*UiText.CODES.length)),0);a.presentSheet();
    }
    private String modeTitle(String id){
        return id.equals("fusion")?"融合搜索":MusicPlatform.read(id).title;
    }
    private void selectFlowMode(){
        LinearLayout sheet=a.sheetContent("流光色");
        ScrollView area=new PressFeedback.Scroll(a);LinearLayout rows=a.column();area.addView(rows);
        for(int i=-1;i<MusicPlatform.values().length;i++){
            String id=i<0?"fusion":MusicPlatform.values()[i].name();
            a.option(rows,R.drawable.spark,modeTitle(id),()->{flowMode=id;reload();});
        }
        a.add(sheet,area,FILL,Math.min(408,a.availableDp()-124),0);a.presentSheet();
    }
    private void flowEditor(LinearLayout parent){
        int[] colors=Appearance.flowColors(prefs,flowMode);
        item(parent,R.drawable.spark,ACCENT,modeTitle(flowMode),colors.length==0?"默认":colors.length+" / "+Appearance.MAX_FLOW,this::selectFlowMode);
        LinearLayout row=a.row();a.add(parent,row,FILL,52,0);a.margin(row,12,0,12,5);
        for(int i=0;i<=colors.length && i<Appearance.MAX_FLOW;i++){
            int index=i;
            boolean add=i==colors.length;
            int initial=add?prefs.getInt("tint."+flowMode,flowMode.equals("fusion")?Color.WHITE:
                    PRIMARY.resolve(false,MusicPlatform.read(flowMode))):colors[i];
            TextView dot=a.label(add?"+":"●",add?24:32,ACCENT,true);
            dot.setContentDescription(add?UiText.t("添加"):String.format("#%06X",initial&0xffffff));
            dot.setGravity(Gravity.CENTER);
            if(!add){a.palette.bind(dot,d->d.setTextColor(initial));dot.setShadowLayer(2,0,0,0x88000000);}
            a.buttonBg(dot,SOFT,15);a.add(row,dot,0,44,1);if(i>0)a.margin(dot,6,0,0,0);
            dot.setOnClickListener(v->pickColor(modeTitle(flowMode),null,initial,index));
        }
        if(colors.length>0){
            ImageButton reset=a.icon(R.drawable.reset,"恢复默认",v->applyFlow(new int[0]));
            a.add(row,reset,44,44,0);
        }
    }
    private void applyFlow(int[] colors){
        Appearance.saveFlow(prefs,flowMode,colors);a.themeChanged();a.dismissSheet();reload();
    }
    private void colors(){
        LinearLayout body=a.sheetContent("平台主题");
        ScrollView scroll=new PressFeedback.Scroll(a);LinearLayout entries=a.column();scroll.addView(entries);a.pad(entries,14,0);
        colorLine(entries,"融合搜索","fusion",Color.WHITE);
        for(MusicPlatform p:MusicPlatform.values())colorLine(entries,p.title,p.name(),p==MusicPlatform.APPLE?0xfffa233b:PRIMARY.resolve(false,p));
        a.add(body,scroll,FILL,Math.min(a.availableDp()-122,420),0);a.presentSheet();
    }
    private void colorLine(LinearLayout parent,String title,String id,int fallback){
        String key="tint."+id;
        int chosen=prefs.getInt(key,fallback);
        LinearLayout line=a.row();a.add(parent,line,FILL,56,0);
        View swatch=new View(a);GradientDrawable bg=new GradientDrawable();bg.setColor(chosen);bg.setCornerRadius(a.dp(16));bg.setStroke(2,a.palette.color(MUTED));swatch.setBackground(bg);
        a.add(line,swatch,28,28,0);a.margin(swatch,10,0,10,0);
        a.add(line,a.label(title,15,INK,true),0,48,1);
        a.add(line,a.label(prefs.contains(key)?String.format("#%06X",chosen&0xffffff):"默认",13,MUTED,false),WRAP,44,0);
        a.buttonBg(line,CLEAR,16);
        line.setOnClickListener(v->pickColor(title,key,chosen,-1));
    }
    private void pickColor(String title,String key,int initial,int index){
        LinearLayout body=a.sheetContent(title);
        LinearLayout buttons=a.row();a.pad(buttons,14,0);a.add(body,buttons,FILL,54,0);
        int[] colors={0xfffa233b,0xffdc568e,0xffd07718,0xff2d985f,0xff087da9,0xff7255d9,0xff272933,Color.WHITE};
        EditText hex=new EditText(a);hex.setSingleLine();hex.setTextColor(a.palette.color(INK));hex.setText(String.format("#%06X",initial&0xffffff));
        for(int color:colors){
            TextView dot=a.label("●",30,INK,true);dot.setTextColor(color);dot.setGravity(Gravity.CENTER);dot.setShadowLayer(2,0,0,0x99000000);
            a.add(buttons,dot,0,48,1);dot.setOnClickListener(v->hex.setText(String.format("#%06X",color&0xffffff)));
        }
        LinearLayout input=a.row();a.add(body,input,FILL,54,0);a.pad(input,18,0);a.add(input,hex,0,50,1);
        TextView ok=a.label("应用",16,ACCENT,true);ok.setGravity(Gravity.CENTER);a.buttonBg(ok,SELECTED,18);a.add(input,ok,74,40,0);
        ok.setOnClickListener(v->{
            String raw=hex.getText().toString().trim();
            if(!raw.matches("#?[0-9a-fA-F]{6}")){hex.setError("#RRGGBB");return;}
            int choice=Color.parseColor(raw.startsWith("#")?raw:"#"+raw);
            if(index>=0){
                int[] old=Appearance.flowColors(prefs,flowMode);
                int[] next=Arrays.copyOf(old,Math.max(old.length,index+1));
                next[index]=choice;applyFlow(next);
            }else{
                prefs.edit().putInt(key,choice).apply();a.themeChanged();colors();
            }
        });
        if(index<0)a.option(body,R.drawable.reset,"恢复默认",()->{prefs.edit().remove(key).apply();a.themeChanged();colors();});
        else{
            int[] old=Appearance.flowColors(prefs,flowMode);
            if(index<old.length)a.option(body,R.drawable.close,"移除",()->{
                int[] next=new int[old.length-1];
                System.arraycopy(old,0,next,0,index);
                System.arraycopy(old,index+1,next,index,old.length-index-1);
                applyFlow(next);
            });
        }
        a.presentSheet();
    }
    private void style(){
        heading("启动页面");
        LinearLayout launchPanel=panel();
        choices(launchPanel,"launchTab",0,false,"首页","发现","我的","自定义歌单");
        dockLaunchRow=(LinearLayout)launchPanel.getChildAt(0);
        toggle(launchPanel,R.drawable.home,ACCENT,"首页自动回正","homeAutoTop",true,()->{});
        toggle(launchPanel,R.drawable.heart,ACCENT,"在「我的歌单」显示我喜欢","likedInLists",false,a::refreshPlaylistEntries);
        toggle(launchPanel,R.drawable.discover,ACCENT,"首页在线推荐","recommend",true,a::refreshHome);
        heading("Dock栏");
        LinearLayout dock=panel();
        if(!a.tablet()&&!a.landscape()){
            OptionRows shortcut=new OptionRows();
            Runnable update=()->{
                shortcut.reveal(prefs.getBoolean("foldDock",false));
                a.barStyle();
            };
            toggle(dock,R.drawable.down,ACCENT,"向下浏览时收起Dock栏","foldDock",false,update);
            a.add(dock,shortcut,FILL,WRAP,0);
            toggle(shortcut.body,R.drawable.up_top,ACCENT,"快捷回到顶部","quickTop",false,a::barStyle);
            shortcut.initial(prefs.getBoolean("foldDock",false));
        }
        dockSwitch=toggle(dock,R.drawable.playlists,ACCENT,"固定自定义歌单","dockPlaylist",false,()->{
            if(syncingDock)return;
            if(!a.dockPrefs.enabled())a.dockPrefs.disable(false);
            updateDockDestinations();
        });
        dockExtras=new OptionRows();
        a.add(dock,dockExtras,FILL,WRAP,0);
        dockChoice=item(dockExtras.body,R.drawable.note,ACCENT,"选择歌单",a.dockPrefs.title(),
                ()->a.chooseDockPlaylist(this::updateDockDestinations));
        dockFrame(a.dockPrefs.enabled()?1:0,true);
        item(dock,R.drawable.menu,ACCENT,"Dock栏排序","",()->a.reorderDock(this::updateDockDestinations));
        if(a.sideRail()){
            if(a.screenWidth()>=1000)toggle(dock,R.drawable.home,ACCENT,"展开侧栏文字","tabletLabels",true,a::updateDock);
        }else toggle(dock,R.drawable.home,ACCENT,"Dock栏标识","dockLabels",true,a::updateDock);
        enterRow(dock,R.drawable.settings,TITLES[BARS],"迷你播放器进度条",BARS);
    }
    private void appearanceOptions(){
        heading("外观");
        LinearLayout appearance=panel();
        appearanceSelector(appearance);
        item(appearance,R.drawable.spark,ACCENT,"平台主题","按平台设置",this::colors);
        item(appearance,R.drawable.discover,ACCENT,"应用语言",UiText.NAMES[UiText.index(a)],this::language);
        item(appearance,R.drawable.edit,ACCENT,"界面字体",prefs.getString("fontName","系统默认"),()->{
            LinearLayout panel=a.sheetContent("界面字体");
            a.option(panel,R.drawable.folder,"导入字体文件（TTF / OTF）",a::chooseFont);
            a.option(panel,R.drawable.reset,"恢复系统字体",a::resetFont);
            a.presentSheet();
        });
        enterRow(appearance,R.drawable.note,TITLES[COVERS],"封面裁剪",COVERS);
        heading("界面");
        LinearLayout surface=panel();
        OptionRows surfaces=new OptionRows();
        Runnable syncGlass=()->{
            surfaces.reveal(prefs.getBoolean("detachPlayer",false) && android.os.Build.VERSION.SDK_INT>=31);
            a.barStyle();
        };
        toggle(surface,R.drawable.note,ACCENT,"分离式UI","detachPlayer",false,syncGlass);
        a.add(surface,surfaces,FILL,WRAP,0);
        toggle(surfaces.body,R.drawable.spark,ACCENT,"高斯模糊效果","surfaceGlass",false,a::barStyle);
        surfaces.initial(prefs.getBoolean("detachPlayer",false) && android.os.Build.VERSION.SDK_INT>=31);
        enterRow(surface,R.drawable.spark,TITLES[FROST],"",FROST);
        heading("动画效果");
        LinearLayout animation=panel();
        choices(animation,"animationMode",a.animations(),false,"全量动画","少量动画","关闭动画");
        View divider=new View(a);
        a.palette.bind(divider,v->v.setBackgroundColor(a.palette.color(LINE)));
        animation.addView(divider,new LinearLayout.LayoutParams(FILL,1));
        a.margin(divider,14,2,14,2);
        toggle(animation,R.drawable.up_top,ACCENT,"播放器上滑展开","slidePlayer",true,()->{});
        toggle(animation,R.drawable.playlists,ACCENT,"滚动条",NativeScrollBars.KEY,true,
                ()->NativeScrollBars.refresh(a,getRootView()));
        if(a.tablet())toggle(appearance,R.drawable.info,ACCENT,"平板全屏显示","tabletFullscreen",true,a::refreshStatusBar);
        else{
            heading("全屏展示 · 可多选");
            choices(panel(),"phoneFullscreen",0,true,"竖屏","横屏");
        }
    }
    private void coverSettings(){
        LinearLayout visual=panel();
        coverOptions(visual);
        toggle(visual,R.drawable.note,ACCENT,"展开背景使用歌曲封面","coverBackground",true,a::refreshBlur);
        toggle(visual,R.drawable.pause,ACCENT,"\u6682\u505c\u65f6\u7f29\u5c0f\u5c01\u9762",MainActivity.SHRINK_PAUSED_COVER,false,a::updatePausedCover);
        toggle(visual,R.drawable.playlists,ACCENT,"歌单顶部使用封面","playlistBackground",true,a::refreshPlaylistBackdrop);
        toggle(visual,R.drawable.playlists,ACCENT,"专辑和歌手顶部使用封面或头像","detailBackground",true,a::refreshPlaylistBackdrop);
    }
    private void frostSettings(){
        heading("顶栏渐进模糊 · 可多选");
        LinearLayout frost=panel();
        frostChoices(frost,FrostAreas.KEY);
        note(frost,"仅在列表滚到原有顶栏背后时生效，不影响标题和按钮。");
        if(android.os.Build.VERSION.SDK_INT>=31){
            heading("底部渐进模糊 · 可多选");
            LinearLayout bottom=panel();OptionRows areas=new OptionRows();
            toggle(bottom,R.drawable.down,ACCENT,"底部背景模糊",FrostAreas.BOTTOM,false,()->{
                areas.reveal(prefs.getBoolean(FrostAreas.BOTTOM,false));
                a.refreshBottomFrost();
            });
            a.add(bottom,areas,FILL,WRAP,0);
            frostChoices(areas.body,FrostAreas.BOTTOM_AREAS);
            areas.initial(prefs.getBoolean(FrostAreas.BOTTOM,false));
            note(bottom,"仅模糊页面底部的内容，不影响播放器和按钮的毛玻璃效果。");
        }
    }
    private void frostChoices(LinearLayout box,String key){
        choiceRow(box,key,FrostAreas.ALL,true,0,"设置","首页","发现");
        choiceRow(box,key,FrostAreas.ALL,true,3,"个人","固定","搜索");
        choiceRow(box,key,FrostAreas.ALL,true,6,"普通歌单","曲库与历史","下载记录");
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
            enabled.setContentDescription(UiText.t("长按切换包含")+p.title);
            enabled.setOnCheckedChangeListener((button,on)->{
                panel.configure(order,p);
                a.palette.text(label,on?INK:MUTED);
            });
            a.add(row,enabled,48,48,0);
            a.buttonBg(row,CLEAR,16);row.setOnClickListener(v->enabled.toggle());
            a.add(box,row,FILL,54,0);
        }
    }
    private void fusionOptions(){
        LinearLayout box=panel();
        OptionRows hint=new OptionRows(),providers=new OptionRows();
        toggle(box,R.drawable.search,ACCENT,"多平台搜索","fusion",false,()->{
            boolean active=prefs.getBoolean("fusion",false);
            hint.reveal(!active);providers.reveal(active);a.fusionChanged();
        });
        a.add(box,hint,FILL,WRAP,0);note(hint.body,"跟随当前平台");
        a.add(box,providers,FILL,WRAP,0);
        boolean active=prefs.getBoolean("fusion",false);
        hint.initial(!active);providers.initial(active);
        box=providers.body;
        toggle(box,R.drawable.note,ACCENT,"合并同曲","mergeSongs",true,a::fusionChanged);
        note(box,"按下方顺序展示结果，搜索词仅发送给启用的平台。");
        java.util.List<MusicPlatform> order=FusionSearch.order(prefs);
        for(int i=0;i<order.size();i++){
            int index=i;MusicPlatform p=order.get(i);
            LinearLayout row=a.row();a.add(box,row,FILL,54,0);a.pad(row,12,0);
            ImageView icon=a.image(7);icon.setImageResource(a.platforms().icon(p));a.add(row,icon,28,28,0);
            a.add(row,a.label("  "+p.title,14,INK,true),0,48,1);
            for(int step:new int[]{-1,1}){
                ImageButton move=a.icon(R.drawable.down,(step<0?"上移":"下移")+p.title,v->{
                    java.util.Collections.swap(order,index,index+step);
                    java.util.StringJoiner names=new java.util.StringJoiner(",");
                    for(MusicPlatform item:order)names.add(item.name());
                    prefs.edit().putString("fusionOrder",names.toString()).apply();a.fusionChanged();reload();
                });
                if(step<0)move.setRotation(180);a.pad(move,9,9);a.add(row,move,38,40,0);
                if(i+step<0||i+step>=order.size())move.setVisibility(INVISIBLE);
            }
            PillSwitch enabled=new PillSwitch();String key="search."+p.name();
            enabled.setContentDescription(UiText.t("搜索")+p.title);enabled.setChecked(prefs.getBoolean(key,true));
            enabled.setOnCheckedChangeListener((v,on)->{
                if(!on && FusionSearch.enabled(prefs).size()==1){v.setChecked(true);a.notice("请至少选择一个平台");return;}
                prefs.edit().putBoolean(key,on).apply();a.fusionChanged();
            });
            a.add(row,enabled,48,48,0);
        }
    }
    private void cloud(){
        heading("在线内容");
        LinearLayout account=panel();
        item(account,R.drawable.mine,ACCENT,"音乐平台与账号",a.platform().title,a.platforms()::show);
        heading("长按切换平台");
        LinearLayout order=panel();
        platformRows(order);
        note(content,"按从上到下的顺序循环切换。关闭的平台仍可点按图标选择。");
        heading("歌曲快捷方式 · 可多选");
        LinearLayout shortcuts=panel();
        choices(shortcuts,"quickActions",7,true,"下载","下一首","更多操作");
        note(shortcuts,"关闭“更多操作”后，长按在线歌曲可打开完整菜单。");
    }
    private void markOptions(){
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
    private TextView qualityCell(LinearLayout row,String name,float weight,boolean heading){
        TextView cell=a.label(name,heading?13:14,heading?MUTED:INK,!heading);
        cell.setGravity(Gravity.CENTER);cell.setSingleLine(true);
        cell.setAutoSizeTextTypeUniformWithConfiguration(10,heading?13:14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        a.add(row,cell,0,heading?34:42,weight);
        return cell;
    }
    private void audioTable(LinearLayout parent){
        boolean fusion=FusionSearch.on(prefs);
        List<MusicPlatform> platforms=fusion?FusionSearch.order(prefs):Collections.singletonList(a.platform());
        LinearLayout table=a.column();a.pad(table,9,4);a.add(parent,table,FILL,WRAP,0);
        LinearLayout top=a.row();a.add(table,top,FILL,36,0);
        qualityCell(top,"平台",1,true);qualityCell(top,"歌曲音质",1.28f,true);qualityCell(top,"目标码率",.81f,true);
        for(MusicPlatform p:platforms){
            LinearLayout row=a.row();a.add(table,row,FILL,50,0);
            LinearLayout name=a.row();a.add(row,name,0,44,1);
            ImageView logo=a.image(6);logo.setImageResource(a.platforms().icon(p));a.add(name,logo,23,23,0);
            a.margin(logo,1,0,4,0);
            TextView title=qualityCell(name,p.title,1,false);title.setGravity(Gravity.CENTER_VERTICAL);
            int level=Quality.target(prefs,p),rate=Quality.rate(prefs,p);
            TextView tier=qualityCell(row,Quality.label(p,level),1.28f,false);
            TextView target=qualityCell(row,p==MusicPlatform.APPLE?"—":rate==0?"手动":rate+" kbps",.81f,false);
            if(p==MusicPlatform.APPLE)continue;
            a.margin(tier,4,0,5,0);a.buttonBg(tier,SELECTED,14);a.palette.text(tier,ACCENT);
            a.buttonBg(target,SOFT,14);a.pad(tier,4,0);a.pad(target,3,0);
            tier.setContentDescription(p.title+" · "+tier.getText());
            target.setContentDescription(p.title+" · "+UiText.t("目标码率")+" · "+target.getText());
            tier.setOnClickListener(v->chooseTier(p));
            target.setOnClickListener(v->chooseRate(Collections.singletonList(p)));
        }
        if(fusion)item(parent,R.drawable.wave,ACCENT,"统一目标码率","",()->chooseRate(platforms));
        String playing=a.player()==null?"":a.player().currentQuality();
        if(!playing.isEmpty())note(parent,UiText.t("当前音源")+" · "+playing);
    }
    private void saveAudio(List<MusicPlatform> platforms,int level,int kbps){
        SharedPreferences.Editor edit=prefs.edit();
        for(MusicPlatform p:platforms){
            if(p==MusicPlatform.APPLE)continue;
            edit.putInt("kbps."+p.name(),kbps);
            if(kbps==0)edit.putInt("tier."+p.name(),level<0?Quality.profile(p).highest():level);
        }
        edit.apply();
        if(a.player()!=null)a.player().qualityChanged();
        a.dismissSheet();reload();
    }
    private void chooseTier(MusicPlatform p){
        LinearLayout sheet=a.sheetContent(p.title+" · "+UiText.t("歌曲音质"));
        ScrollView area=new PressFeedback.Scroll(a);LinearLayout rows=a.column();area.addView(rows);
        int current=Quality.target(prefs,p),count=Quality.profile(p).titles.length;
        for(int i=count-1;i>=0;i--){
            int n=i;
            a.option(rows,R.drawable.wave,Quality.label(p,i)+(i==current?"  ✓":""),
                    ()->saveAudio(Collections.singletonList(p),n,0));
        }
        a.add(sheet,area,FILL,Math.min(Math.max(80,a.availableDp()-132),54*count),0);
        a.presentSheet();
    }
    private void chooseRate(List<MusicPlatform> platforms){
        boolean all=platforms.size()>1;
        MusicPlatform first=platforms.get(0);
        LinearLayout sheet=a.sheetContent(all?"统一目标码率":first.title+" · "+UiText.t("目标码率"));
        ScrollView area=new PressFeedback.Scroll(a);LinearLayout rows=a.column();area.addView(rows);
        LinearLayout row=a.row();a.add(rows,row,FILL,56,0);a.pad(row,16,0);
        EditText number=new EditText(a);number.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        number.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});
        number.setSingleLine(true);a.palette.input(number);
        int old=all?0:Quality.rate(prefs,first);
        number.setText(String.valueOf(old>0?old:320));number.setSelectAllOnFocus(true);
        a.add(row,number,0,48,1);a.add(row,a.label("kbps",14,MUTED,false),62,44,0);
        TextView apply=chip("应用",true);a.add(row,apply,74,40,0);
        apply.setOnClickListener(v->{
            String raw=number.getText().toString();
            if(!raw.matches("[0-9]{1,4}") || Integer.parseInt(raw)<=0){number.setError("kbps > 0");return;}
            saveAudio(platforms,0,Integer.parseInt(raw));
        });
        LinearLayout quick=a.row();a.pad(quick,12,0);a.add(rows,quick,FILL,48,0);
        for(int value:new int[]{64,96,128,192,320}){
            TextView choice=chip(String.valueOf(value),false);a.add(quick,choice,0,40,1);a.margin(choice,3,0,3,0);
            choice.setOnClickListener(v->saveAudio(platforms,0,value));
        }
        note(rows,"优先匹配不超过目标的码率，低于最低档时使用最低档。无损和母带请按档位选择。");
        a.option(rows,R.drawable.spark,"最高可用音质",()->saveAudio(platforms,-1,0));
        a.add(sheet,area,FILL,Math.min(258,Math.max(92,a.availableDp()-128)),0);
        a.presentSheet();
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
    }
    private void qualityOptions(){
        heading("音画质量");
        LinearLayout quality=panel();
        audioTable(quality);
        quality(quality,"videoQuality","视频画质",Quality.VIDEO,4,R.drawable.play);
        note(quality,"按曲目和账号权限自动降档，下次播放生效。");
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
        quality(downloads,"downloadFormat","下载格式",new String[]{"原格式","MP3","FLAC","M4A (AAC)","自动"},prefs.getBoolean("autoConvert",true)?4:0,R.drawable.wave);
        toggle(downloads,R.drawable.download,ACCENT,"边听边存","saveOnPlay",false,()->{});
        toggle(downloads,R.drawable.library,ACCENT,"下载后自动导入本地","autoImport",true,()->{});
        note(downloads,"自动模式保留MP3、FLAC、M4A和WAV，其余音频转为M4A。转码无法提升原音质。边听边存仅保存允许下载的完整歌曲。");
    }
    private void cacheSettings(){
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
    private void clause(String heading,String text){
        LinearLayout card=panel();
        a.margin(card,0,0,0,12);
        TextView title=a.label(heading,16,INK,true);
        title.setSingleLine(false);title.setEllipsize(null);
        if(android.os.Build.VERSION.SDK_INT>=28)title.setAccessibilityHeading(true);
        a.add(card,title,FILL,WRAP,0);a.margin(title,16,12,16,5);
        TextView paragraph=a.label(text,15,INK,false);
        paragraph.setSingleLine(false);paragraph.setEllipsize(null);
        paragraph.setLineSpacing(a.dp(4),1);
        a.add(card,paragraph,FILL,WRAP,0);a.margin(paragraph,16,0,16,12);
    }
    private void disclaimer(){
        clause("项目与平台关系",
                "Relaxer是独立开发的开源播放器。平台名称、标志和链接用于标明来源，不代表平台参与开发、提供担保或认可本项目。在线内容由相应服务提供，具体使用条件以适用法律及服务条款为准。");
        clause("作品与使用许可",
                "歌曲、录音、视频、播客、歌词、译文、封面、字体及商标等权利归各自权利人所有。软件的开源许可不授予这些内容的使用权。公开播放、转载、改编或商用前，请另行确认授权。");
        clause("账号与会员权益",
                "请只使用本人有权使用的账号，通过可信的授权页面登录。切勿分享验证码、登录二维码或会话凭据。订阅、续费、退款和设备限制由来源平台处理，登录成功不保证可播放完整曲目或保存文件。");
        clause("地区与服务变化",
                "曲库、试听时长和可用音质可能因地区、授权期限、会员等级及设备而变化。接口调整、作品下架、网络故障或访问限制都可能导致功能中断。请勿规避访问控制或技术保护措施。");
        clause("融合搜索与推荐",
                "融合搜索会将查询发送给启用的平台。相似标题、同名歌手及不同录音可能被误合并，排序也可能遗漏结果。选择现场版、翻唱或重制版时，请核对来源、专辑与时长。推荐结果不代表开发者立场。");
        clause("歌词、封面与资料",
                "平台或社区提供的歌词、翻译、时间轴、封面及歌手资料可能有误、缺失或与当前版本不匹配。署名和发行信息仅供参考，涉及权属或授权时请以权利人公布的信息为准。");
        clause("下载、缓存与边听边存",
                "仅在法律及平台授权允许的范围内保存内容。可在线播放不等于允许下载或传播。开启边听边存可能自动写入文件。缓存可能被清理、过期或因退出账号而失效，请勿将其当作长期备份。");
        clause("音质、转码与音效",
                "音质选项表示请求目标，实际编码和码率取决于可用音源。将有损音频转为FLAC无法恢复丢失的细节。转码可能改变标签、封面或音量。均衡器和MIDI音色也会影响听感，处理前请保留原件。");
        clause("本地文件与备份",
                "请核对授权目录及文件来源，避免导入不可信的媒体、字体或音色库。移动文件、撤销权限或更换存储设备可能使曲库链接失效。清除数据、卸载或更换版本前，请备份重要文件和记录。");
        clause("个人资料与播放记录",
                "本地歌单、固定歌单备注、个人封面及播放统计可能只保存在当前设备，未必与平台同步。统计受计时规则、跳转和系统中断影响，不适合作为结算依据。共用设备时请注意锁屏和通知中的曲目信息。");
        clause("联网与隐私",
                "搜索、播放、推荐、加载封面或歌词及检查更新时，相关服务可能接收IP地址、查询内容、作品编号或必要的授权信息。第三方如何处理数据取决于其隐私政策。反馈问题前请遮盖个人资料及登录信息。");
        clause("系统权限与节奏效果",
                "读取媒体和保存文件需要相应的访问权限。节奏效果使用Android音频可视化接口分析当前播放会话，系统可能将此权限显示为麦克风。可在系统设置中撤销权限，相关功能可能随之受限。");
        clause("流量、电量与设备",
                "高音质、视频、后台播放和自动保存会消耗流量、存储空间及电量，漫游时可能额外收费。系统省电策略、蓝牙连接和设备解码能力可能影响连续播放、延迟与音画同步。");
        clause("听力与使用安全",
                "连接耳机或切换音源前请降低音量，避免长时间高音量收听。驾驶或骑行时请遵守交通法规，避免操作屏幕。动态背景或闪动引起不适时，请关闭相关效果。未成年人请在监护人指导下使用在线服务。");
        clause("更新与第三方组件",
                "检查更新会访问GitHub。安装前请核对项目来源、版本及签名，预览版可能存在兼容问题。外部网页受其运营方管理。第三方代码、图标和音色库分别适用各自许可，详情见关于页的许可与署名。");
        clause("侵权与问题反馈",
                "如发现侵权、错误署名或资料错误，可通过关于页的GitHub入口联系项目维护者。请说明来源平台、作品链接或编号、问题及诉求。公开反馈中不要上传身份证件、账号凭据或未经授权的完整作品。");
        clause("适用法律与责任范围",
                "软件按现状提供。在适用法律允许的范围内，开发者和贡献者不保证服务始终可用、无错误或满足特定用途。因第三方服务、网络中断或数据损失产生的责任依适用法律认定。本声明不限制依法不得排除的责任或用户的法定权利。");
    }
    private void about(){
        ImageView logo=a.image(22);logo.setImageResource(R.drawable.relaxer);
        a.add(content,logo,92,92,0);((LayoutParams)logo.getLayoutParams()).gravity=Gravity.CENTER_HORIZONTAL;
        TextView name=a.label("Relaxer",23,INK,true);name.setGravity(Gravity.CENTER);a.add(content,name,FILL,46,0);
        TextView version=a.label("v"+AndroidUpdates.current(a),15,MUTED,false);version.setGravity(Gravity.CENTER);a.add(content,version,FILL,28,0);
        LinearLayout box=panel();a.margin(box,0,18,0,0);
        item(box,R.drawable.external,ACCENT,"GitHub","QUEQIAN1961/Relaxer",()->a.visit(AndroidUpdates.REPO));
        item(box,R.drawable.refresh,ACCENT,"检查更新","",()->AndroidUpdates.check(a,true));
        toggle(box,R.drawable.automatic,ACCENT,"自动检查更新","autoCheck",false,()->AndroidUpdates.check(a,false));
        enterRow(box,R.drawable.info,TITLES[DISCLAIMER],"",DISCLAIMER);
        heading("开源项目");LinearLayout links=panel();
        String[][] projects={{"QsMusic","Qiersee/QsMusic","MIT"},{"FluidSynth","FluidSynth/fluidsynth","LGPL"},
            {"GeneralUser GS","mrbumpy409/GeneralUser-GS","MIDI"},{"Oboe","google/oboe","Apache 2.0"},
            {"libsndfile","libsndfile/libsndfile","LGPL"},{"FLAC","xiph/flac","BSD"},{"Opus","xiph/opus","BSD"},
            {"Ogg","xiph/ogg","BSD"},{"Vorbis","xiph/vorbis","BSD"},{"QR Code generator","nayuki/QR-Code-generator","MIT"},
            {"Lucide","lucide-icons/lucide","ISC"},{"KuGouMusicApi","MakcRe/KuGouMusicApi","MIT"},
            {"Folia","chthollyphile/folia-major","逐字歌词参考"},{"AMLL TTML DB","amll-dev/amll-ttml-db","逐字歌词"}};
        for(String[] p:projects)item(links,R.drawable.external,ACCENT,p[0],p[2],()->a.visit("https://github.com/"+p[1]));
        item(links,R.drawable.external,ACCENT,"LAME 3.100","LGPL",()->a.visit("https://lame.sourceforge.io/"));
        heading("隐私与数据");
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
