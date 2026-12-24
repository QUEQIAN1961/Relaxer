package io.github.queqian1961.relaxer;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;

/** One clock for navigation and the now-playing strip, including interrupted moves. */
final class PlaybackBar extends LinearLayout {
    private final MainActivity a;
    private final boolean sideRail,inline;
    private final ValueAnimator motion=ValueAnimator.ofFloat(0,1);
    private View nav,player;
    private SettingsView settings;
    private boolean initialized,wantNav,wantPlayer;
    private float navFraction,playerFraction,fromNav,fromPlayer;
    private float fold,fromFold;
    private boolean wantFold;
    private final PathInterpolator normalCurve=new PathInterpolator(.22f,0,.18f,1);
    private final PathInterpolator foldCurve=new PathInterpolator(.32f,0,.32f,1);
    private int playerOffset,options;
    private float seekFraction,fromSeek,targetSeek;

    PlaybackBar(MainActivity owner){
        super(owner);
        a=owner;sideRail=a.sideRail();inline=a.landscape()&&!a.tablet();
        setOrientation(inline?HORIZONTAL:VERTICAL);
        if(inline)setGravity(android.view.Gravity.CENTER_VERTICAL);

        motion.addUpdateListener(anim->{
            float t=(float)anim.getAnimatedValue();
            fold=fromFold+((wantFold?1:0)-fromFold)*t;
            navFraction=fromNav+((wantNav?1:0)-fromNav)*t;
            playerFraction=fromPlayer+((wantPlayer?1:0)-fromPlayer)*t;
            seekFraction=fromSeek+(targetSeek-fromSeek)*t;
            render(t>=1);
        });
    }
    void bind(View dock,View mini,SettingsView panel){nav=dock;player=mini;settings=panel;}
    void stop(){motion.cancel();}
    void show(boolean navigation,boolean playing,boolean folding,boolean animate){
        int next=a.timelineOptions();
        if(initialized && navigation==wantNav && playing==wantPlayer && folding==wantFold && options==next){
            if(!motion.isRunning() || animate)return;
        }
        motion.cancel();
        wantNav=navigation;wantPlayer=playing;wantFold=folding;options=next;
        targetSeek=(options&(navigation?2:1))!=0?1:0;
        if(!initialized || !animate){
            fold=wantFold?1:0;seekFraction=targetSeek;
            initialized=true;navFraction=wantNav?1:0;playerFraction=wantPlayer?1:0;
            render(true);return;
        }
        fromSeek=seekFraction;
        fromNav=navFraction;fromPlayer=playerFraction;
        fromFold=fold;
        boolean foldingNow=fold!=(wantFold?1f:0f);
        motion.setInterpolator(foldingNow?foldCurve:normalCurve);
        int duration=foldingNow?Math.max(100,Math.round(350*Math.abs((wantFold?1:0)-fold))):230;
        motion.setDuration(a.fullMotion()?duration:Math.min(130,duration));
        render(false);motion.start();
    }
    private void render(boolean done){
        boolean showNav=wantNav || (!done && navFraction>0);
        boolean showPlayer=wantPlayer || (!done && playerFraction>0);
        nav.setVisibility(showNav?VISIBLE:GONE);
        player.setVisibility(showPlayer?VISIBLE:GONE);
        setVisibility(showPlayer || (!sideRail && showNav)?VISIBLE:GONE);
        nav.setAlpha(navFraction);player.setAlpha(playerFraction);
        a.foldFrame(fold);
        a.miniTimeline(seekFraction,options);
        if(sideRail){
            int width=a.dp(a.railWidth());
            int edge=Math.round(navFraction*width);
            nav.setTranslationX(a.fullMotion()?edge-width:0);
            settings.positionSidebar(navFraction);
            setPadding(edge,0,0,0);
            if(!showPlayer)return;
        }
        requestLayout();
    }
    private static int heightWithMargins(View child){
        if(child.getVisibility()==GONE)return 0;
        LayoutParams lp=(LayoutParams)child.getLayoutParams();
        return child.getMeasuredHeight()+lp.topMargin+lp.bottomMargin;
    }
    @Override protected void onMeasure(int w,int h){
        super.onMeasure(w,h);
        if(!initialized)return;
        int miniHeight=heightWithMargins(player);
        int dockHeight=sideRail?0:heightWithMargins(nav);
        if(inline){
            // Landscape phones give the remaining width to the surviving control.
            playerOffset=0;
            if(miniHeight>0 && dockHeight>0){
                int x=((LayoutParams)player.getLayoutParams()).leftMargin;
                int hiddenNav=Math.round((1-navFraction)*nav.getMeasuredWidth());
                playerOffset=Math.round((1-playerFraction)*(player.getMeasuredWidth()+x));
                widen(player,hiddenNav);widen(nav,playerOffset);
            }
            setMeasuredDimension(getMeasuredWidth(),Math.round(Math.max(playerFraction*miniHeight,navFraction*dockHeight)));
        }else{
            playerOffset=Math.round((1-playerFraction)*miniHeight);
            setMeasuredDimension(getMeasuredWidth(),Math.round(playerFraction*miniHeight+navFraction*dockHeight));
        }
    }
    @Override protected boolean drawChild(android.graphics.Canvas c,View child,long time){
        if(child!=nav || sideRail || inline || navFraction>=1)return super.drawChild(c,child,time);
        int state=c.save();
        c.clipRect(0,0,getWidth(),getHeight());
        boolean result=super.drawChild(c,child,time);
        c.restoreToCount(state);return result;
    }
    private static void widen(View v,int extra){
        if(extra>0)v.measure(MeasureSpec.makeMeasureSpec(v.getMeasuredWidth()+extra,MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(v.getMeasuredHeight(),MeasureSpec.EXACTLY));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);
        if(!initialized || sideRail)return;
        if(inline){
            player.setTranslationX(-playerOffset);
            nav.setTranslationX(-playerOffset);
        }else{
            // Slide the mini player behind the dock without moving the dock itself.
            nav.setTranslationY(-playerOffset);
        }
    }
}
