package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.animation.ValueAnimator;
import android.graphics.Rect;
import android.view.*;
import android.widget.*;

/** A left drag exposes buttons. Even a full-width drag never invokes an action. */
final class SwipeRow extends FrameLayout {
    static final class Group {
        private SwipeRow open;
        boolean close() {
            if (open == null) return false;
            open.settle(false);
            return true;
        }
        void watch(ListView list) {
            list.setOnScrollListener(new AbsListView.OnScrollListener() {
                public void onScrollStateChanged(AbsListView v,int state) {
                    if (state != SCROLL_STATE_IDLE) close();
                }
                public void onScroll(AbsListView v,int first,int count,int total) {}
            });
        }
    }

    private final MainActivity a;
    private final Group group;
    final View face;
    private final LinearLayout bar,content;
    private final View details;
    private final Rect clip=new Rect();
    private final int rightPad;
    private ValueAnimator animation;
    private float revealed;
    private final int slop;
    private float x,y,start;
    private boolean dragging, consumeTap, enabled;
    private long key, scope;

    SwipeRow(MainActivity activity, Group owner, LinearLayout content, View details) {
        super(activity);
        a=activity;
        group=owner;
        slop=ViewConfiguration.get(a).getScaledTouchSlop();
        face=content;
        this.content=content;
        this.details=details;
        rightPad=details.getPaddingRight();
        bar=a.row();
        bar.setVisibility(INVISIBLE);
        bar.setPadding(0,0,a.dp(10),0);
        addView(face,new LayoutParams(-1,-2));
        addView(bar,new LayoutParams(-2,-2,Gravity.RIGHT|Gravity.CENTER_VERTICAL));
    }

    // Recycled cells must never carry an open action over to a different song or list.
    void bind(long id,long list,boolean allow) {
        if (key!=id || scope!=list || !allow) reset();
        key=id;
        scope=list;
        enabled=allow;
    }

    TextView action(int icon,String title,boolean destructive) {
        Tone tint=destructive?DANGER:INK;
        TextView button=a.label(title,12,tint,true);
        button.setGravity(Gravity.CENTER);
        a.buttonBg(button,destructive?DANGER_FILL:RAISED,13);
        android.graphics.drawable.Drawable art=a.getDrawable(icon).mutate();
        a.palette.tint(art,tint);
        art.setBounds(0,0,a.dp(20),a.dp(20));
        button.setCompoundDrawables(null,art,null,null);
        button.setCompoundDrawablePadding(a.dp(2));
        a.pad(button,0,5);
        a.add(bar,button,62,50,0);
        a.margin(button,5,0,0,0);
        return button;
    }

    void onAction(TextView button,Runnable run) {
        button.setOnClickListener(v->{
            if (!enabled || group.open!=this) return;
            settle(false);
            if (a.player()!=null) run.run();
        });
    }

    private void reset() {
        if (group.open==this) group.open=null;
        dragging=consumeTap=false;
        if (animation!=null) animation.cancel();
        if (revealed>0) reveal(0);
    }

    @Override protected void onDetachedFromWindow() {
        reset();
        super.onDetachedFromWindow();
    }

    private void reveal(float distance) {
        revealed=Math.min(bar.getWidth(),Math.max(0,distance));
        // Let the cover slide out, then keep the title readable beside the shortcuts.
        float shift=Math.min(revealed,details.getLeft());
        face.setTranslationX(-shift);
        int edge=getWidth()-Math.round(revealed-shift);
        clip.set(0,0,edge,getHeight());
        face.setClipBounds(revealed==0?null:clip);
        int pad=rightPad+Math.max(0,details.getRight()-edge);
        if(details.getPaddingRight()!=pad)
            details.setPadding(details.getPaddingLeft(),details.getPaddingTop(),pad,details.getPaddingBottom());
        for(int i=content.indexOfChild(details)+1;i<content.getChildCount();++i) {
            View trailing=content.getChildAt(i);
            trailing.setAlpha(Math.max(0,1-revealed/a.dp(56)));
            trailing.setImportantForAccessibility(revealed>0?IMPORTANT_FOR_ACCESSIBILITY_NO:IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        }
        bar.setTranslationX(bar.getWidth()-revealed);
        bar.setVisibility(revealed>0?VISIBLE:INVISIBLE);
    }

    private void settle(boolean show) {
        dragging=consumeTap=false;
        if (show) group.open=this;
        else if (group.open==this) group.open=null;
        if (animation!=null) animation.cancel();
        float target=show?bar.getWidth():0;
        if (!a.motion() || revealed==target) {
            reveal(target);
            return;
        }
        animation=ValueAnimator.ofFloat(revealed,target);
        animation.setDuration(165);
        animation.addUpdateListener(v->reveal((float)v.getAnimatedValue()));
        animation.start();
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (!enabled) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                x=e.getX(); y=e.getY();
                start=revealed;
                dragging=false;
                consumeTap=group.open!=null && (group.open!=this || x<getWidth()-start);
                if (group.open!=this) group.close();
                return consumeTap;
            case MotionEvent.ACTION_MOVE:
                return begin(e);
        }
        return false;
    }

    private boolean begin(MotionEvent e) {
        float dx=e.getX()-x;
        if (e.getPointerCount()!=1 || Math.abs(dx)<=slop || Math.abs(dx)<Math.abs(e.getY()-y)*1.4f
                || (start==0 && dx>0)) return false;
        getParent().requestDisallowInterceptTouchEvent(true);
        if(animation!=null)animation.cancel();
        group.open=this;
        dragging=true;
        reveal(start-dx);
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!consumeTap && !dragging) return false;
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (dragging) reveal(start+x-e.getX());
                else begin(e);
                break;
            case MotionEvent.ACTION_UP:
                settle(dragging && start+x-e.getX()>bar.getWidth()*.38f);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                settle(false);
                break;
        }
        return true;
    }
}
