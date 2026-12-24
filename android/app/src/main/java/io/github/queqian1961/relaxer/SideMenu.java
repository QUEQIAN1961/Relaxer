package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.animation.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.os.Bundle;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;
import static io.github.queqian1961.relaxer.MainActivity.*;

/** Edge gestures belong to the drawer only on top-level browsing screens. */
final class SideMenu extends FrameLayout {
    private static final int FILL=-1, WRAP=-2;
    private final MainActivity a;
    private final ViewGroup content;
    private final View shade;
    private final Paint navigation=new Paint();
    private int navLeft,navRight,navBottom;
    private final LinearLayout panel;
    private final ScrollView scroll;
    private final ImageButton close;
    private final TextView today,date,weekday,count, timer, queue, platform, username, signature;
    private final ImageView avatar,sky;
    private final int slop;
    private float fraction, downX, downY, origin;
    private boolean possible, dragging, opened;
    private ValueAnimator animator;
    private VelocityTracker speed;
    private View trigger;
    private long version=-1;

    SideMenu(MainActivity a, ViewGroup content, Bundle state){
        super(a);this.a=a;this.content=content;
        slop=ViewConfiguration.get(a).getScaledTouchSlop();
        content.setClickable(true);
        addView(content,new LayoutParams(FILL,FILL));
        shade=new View(a);
        shade.setBackgroundColor(0x99000008);
        shade.setOnClickListener(v->dismiss());
        shade.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(shade,new LayoutParams(FILL,FILL));
        panel=a.column();
        panel.setClickable(true);
        panel.setElevation(a.dp(12));
        SmoothShape background=a.palette.gradient(GradientDrawable.Orientation.TOP_BOTTOM,SELECTED,BG,BG);
        float r=a.dp(26);
        background.rightCorners(r);
        background.backdrop(panel,SurfaceGlass.Layer.POPUP);
        panel.setBackground(background);
        if(Build.VERSION.SDK_INT>=28)panel.setAccessibilityPaneTitle("侧栏菜单");
        addView(panel,new LayoutParams(0,FILL,Gravity.LEFT));
        LinearLayout header=a.row();
        header.setPadding(a.dp(20),0,a.dp(8),0);
        ImageView mark=a.image(7);mark.setImageResource(R.drawable.relaxer);
        a.add(header,mark,28,28,0);
        TextView name=a.label("Relaxer",23,INK,true);
        a.add(header,name,0,FILL,1);a.margin(name,10,0,0,0);
        close=a.icon(R.drawable.close,"关闭侧栏",v->dismiss());
        a.add(header,close,48,48,0);
        a.add(panel,header,FILL,a.landscape()?52:68,0);
        scroll=new PressFeedback.Scroll(a);
        LinearLayout body=a.column();
        body.setPadding(a.dp(15),0,a.dp(15),a.dp(20));
        scroll.addView(body,new ScrollView.LayoutParams(FILL,WRAP));
        a.add(panel,scroll,FILL,0,1);
        FrameLayout card=new FrameLayout(a);
        card.setBackground(a.rounded(SOFT,20));card.setClipToOutline(true);
        sky=new ImageView(a);
        card.addView(sky,new LayoutParams(FILL,FILL));
        LinearLayout info=a.row();
        info.setGravity(Gravity.CENTER_VERTICAL);
        info.setPadding(a.dp(16),0,a.dp(8),0);
        info.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xa00c1723,0x760c1723,0x280c1723}));
        avatar=a.image(26);a.add(info,avatar,52,52,0);
        LinearLayout words=a.column();a.add(info,words,0,WRAP,1);a.margin(words,12,0,0,0);
        username=a.label("",19,WHITE,true);a.add(words,username,FILL,28,0);
        signature=a.label("",13,WHITE,false);a.add(words,signature,FILL,22,0);

        a.add(info,icon(R.drawable.forward,WHITE),20,20,0);
        identity();
        card.addView(info,new LayoutParams(FILL,FILL));
        a.touchFeedback(card,20);
        card.setOnClickListener(v->run(a::openStats));
        a.add(body,card,FILL,100,0);
        LinearLayout diary=a.row();a.pad(diary,12,0);diary.setBackground(a.rounded(PANEL,20));
        a.add(body,diary,FILL,86,0);a.margin(diary,0,10,0,0);
        LinearLayout calendar=a.column();calendar.setBackground(a.rounded(SELECTED,13));a.add(diary,calendar,58,60,0);
        weekday=a.label("",12,ACCENT,true);weekday.setGravity(Gravity.CENTER);a.add(calendar,weekday,FILL,25,0);
        date=a.label("",23,INK,true);date.setGravity(Gravity.CENTER);a.add(calendar,date,FILL,30,0);
        LinearLayout metrics=a.column();a.add(diary,metrics,0,WRAP,1);a.margin(metrics,12,0,0,0);
        today=a.label("今日播放时长",15,INK,true);a.add(metrics,today,FILL,28,0);
        count=a.label("",13,MUTED,false);a.add(metrics,count,FILL,23,0);
        a.add(diary,icon(R.drawable.forward,MUTED),20,20,0);a.touchFeedback(diary,20);
        diary.setOnClickListener(v->run(a::showHistory));
        LinearLayout audio=group(body);
        platform=row(audio,R.drawable.discover,"音乐平台",a.platforms()::show);

        timer=row(audio,R.drawable.moon,"定时关闭",a::timeSheet);
        LinearLayout music=group(body);
        queue=row(music,R.drawable.queue,"播放队列",a::openQueue);
        row(music,R.drawable.add,"导入音乐",a::importMusic);
        row(group(body),R.drawable.settings,"设置",()->a.drawerSettings(SettingsView.ROOT));
        opened=state!=null && state.getBoolean("menuOpen");
        reveal(opened?1:0);
        if(opened)scroll.post(()->scroll.scrollTo(0,state.getInt("menuOffset")));
    }
    void navigationArea(int left,int right,int bottom){
        navLeft=left;navRight=right;navBottom=bottom;
        setWillNotDraw(left==0 && right==0 && bottom==0);
        invalidate();
    }
    @Override public void onDrawForeground(Canvas canvas){
        super.onDrawForeground(canvas);
        navigation.setColor(a.palette.navigationColor());
        if(navBottom>0)canvas.drawRect(0,getHeight()-navBottom,getWidth(),getHeight(),navigation);
        if(navLeft>0)canvas.drawRect(0,0,navLeft,getHeight(),navigation);
        if(navRight>0)canvas.drawRect(getWidth()-navRight,0,getWidth(),getHeight(),navigation);
    }
    void refreshGlass(){panel.invalidate();}
    void safeArea(int left,int top,int bottom){panel.setPadding(left,top,0,bottom);}
    private ImageView icon(int image,Tone tint){
        ImageView v=new ImageView(a);v.setImageResource(image);a.palette.icon(v,tint);return v;
    }
    private LinearLayout group(LinearLayout parent){
        LinearLayout box=a.column();
        box.setBackground(a.rounded(PANEL,18));box.setClipToOutline(true);
        a.add(parent,box,FILL,WRAP,0);a.margin(box,0,16,0,0);return box;
    }
    private TextView row(LinearLayout box,int glyph,String title,Runnable action){
        LinearLayout line=a.row();
        line.setPadding(a.dp(15),0,a.dp(12),0);
        a.buttonBg(line,CLEAR,12);
        a.add(line,icon(glyph,INK),22,22,0);
        TextView name=a.label(title,16,INK,true);
        a.add(line,name,WRAP,FILL,0);a.margin(name,13,0,8,0);
        TextView value=a.label("",13,MUTED,false);
        value.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        a.add(line,value,0,FILL,1);
        ImageView arrow=icon(R.drawable.forward,MUTED);
        a.add(line,arrow,17,17,0);a.margin(arrow,5,0,0,0);
        a.add(box,line,FILL,56,0);
        line.setOnClickListener(v->run(action));
        return value;
    }
    private void run(Runnable action){
        if(!opened || dragging)return;
        settle(false);
        action.run();
    }
    void identity(){
        ListeningPage.identity(a,avatar,username,signature);
        android.graphics.Bitmap background=ProfileEditor.read(a,ProfileEditor.CARD);
        sky.setScaleType(background==null?ImageView.ScaleType.FIT_XY:ImageView.ScaleType.CENTER_CROP);
        if(background!=null)sky.setImageBitmap(background);
        else sky.setImageDrawable(MusicArtwork.panorama(a.palette,4));
    }
    private long nextDayRead;
    void refresh(){
        PlayerService p=a.player();
        if(p==null || !p.ready())return;
        if(android.os.SystemClock.elapsedRealtime()>=nextDayRead){
            nextDayRead=android.os.SystemClock.elapsedRealtime()+5000;
            java.time.LocalDate now=java.time.LocalDate.now();
            date.setText(String.valueOf(now.getDayOfMonth()));
            weekday.setText(now.format(java.time.format.DateTimeFormatter.ofPattern("MMM",UiText.locale)));
            p.days(0,data->today.setText(UiText.t("今日播放")+"  "+ListeningDays.duration(data.totals[0])));
        }
        if(version!=p.libraryVersion){
            version=p.libraryVersion;
            long total=0;
            for(Track t:p.listeningHistory())total+=t.playCount;
            count.setText(UiText.t("播放统计")+"  ·  "+total+(UiText.locale.getLanguage().equals("zh")?" 次":""));
        }
        platform.setText(UiText.t(a.platform().title));

        Track t=p.current();
        ((View)queue.getParent()).setVisibility(t==null?GONE:VISIBLE);
        queue.setText(t==null?"":t.title);
        tick();
    }
    void tick(){
        if(a.player()==null)return;
        if(android.os.SystemClock.elapsedRealtime()>=nextDayRead)refresh();
        String s=UiText.t(a.player().timerText());
        if(!s.contentEquals(timer.getText()))timer.setText(s);
    }
    void save(Bundle b){b.putBoolean("menuOpen",dragging?fraction>.5f:opened);b.putInt("menuOffset",scroll.getScrollY());}
    boolean showing(){return opened || fraction>0 || dragging;}
    void open(View from){
        trigger=from;
        a.prepareMenu();refresh();settle(true);
    }
    boolean dismiss(){
        if(!showing())return false;
        if(dragging){finishDrag(false);return true;}
        possible=false;
        if(opened || animator==null)settle(false);
        return true;
    }
    @Override protected void onMeasure(int w,int h){
        int width=MeasureSpec.getSize(w);
        panel.getLayoutParams().width=Math.min(a.dp(360)+panel.getPaddingLeft(),Math.round(width*.84f));
        super.onMeasure(w,h);
        panel.setTranslationX((fraction-1)*panel.getMeasuredWidth());
    }
    private void reveal(float f){
        fraction=Math.max(0,Math.min(f,1));
        int visibility=fraction==0?INVISIBLE:VISIBLE;
        panel.setVisibility(visibility);shade.setVisibility(visibility);
        shade.setAlpha(fraction);
        panel.setTranslationX((fraction-1)*panel.getMeasuredWidth());
        content.setImportantForAccessibility(fraction==0?IMPORTANT_FOR_ACCESSIBILITY_AUTO:
                IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        content.setDescendantFocusability(fraction==0?FOCUS_BEFORE_DESCENDANTS:FOCUS_BLOCK_DESCENDANTS);
    }
    private void stop(){
        if(animator!=null){animator.removeAllListeners();animator.cancel();animator=null;}
    }
    private void settle(boolean open){
        stop();
        opened=open;
        float target=open?1:0;
        if(!a.motion() || fraction==target){reveal(target);focusPanel();return;}
        animator=ValueAnimator.ofFloat(fraction,target);
        animator.setDuration(100+Math.round((open?185:130)*Math.abs(target-fraction)));
        animator.setInterpolator(new PathInterpolator(.18f,0,.18f,1));
        animator.addUpdateListener(v->reveal((float)v.getAnimatedValue()));
        animator.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator anim){animator=null;focusPanel();}
        });
        animator.start();
    }
    private void focusPanel(){
        if(!isInTouchMode()){
            if(opened)close.requestFocus();
            else if(trigger!=null && trigger.isShown())trigger.requestFocus();
        }
        if(!opened)trigger=null;
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                downX=e.getX();downY=e.getY();origin=fraction;
                possible=showing() || (downX>=panel.getPaddingLeft() && downX<=panel.getPaddingLeft()+a.dp(40)
                        && a.canOpenMenu(downY));
                break;
            case MotionEvent.ACTION_MOVE:
                if(!possible || e.getPointerCount()!=1)break;
                float dx=e.getX()-downX,dy=e.getY()-downY;
                if(Math.abs(dy)>slop && Math.abs(dy)>=Math.abs(dx))possible=false;
                if(possible && Math.abs(dx)>slop && Math.abs(dx)>Math.abs(dy)*1.5f){
                    possible=false;
                    if((origin==0 && dx<0) || (origin==1 && dx>0))return false;
                    stop();dragging=true;
                    if(origin==0){a.prepareMenu();refresh();}
                    speed=VelocityTracker.obtain();speed.addMovement(e);
                    reveal(origin+dx/Math.max(1,panel.getWidth()));
                    return true;
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN: possible=false;break;
        }
        return false;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(!dragging)return possible || showing();
        speed.addMovement(e);
        float dx=e.getX()-downX;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_MOVE:reveal(origin+dx/Math.max(1,panel.getWidth()));break;
            case MotionEvent.ACTION_UP:
                speed.computeCurrentVelocity(1000);
                float vx=speed.getXVelocity();
                finishDrag(Math.abs(vx)>a.dp(550)?vx>0:fraction>=.5f);
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:finishDrag(opened);break;
        }
        return true;
    }
    private void finishDrag(boolean open){
        dragging=possible=false;
        if(speed!=null){speed.recycle();speed=null;}
        settle(open);
    }
    void dispose(){stop();if(speed!=null)speed.recycle();}
}
