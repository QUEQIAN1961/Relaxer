package io.github.queqian1961.relaxer;

import android.graphics.Canvas;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;

/** Show the pressed state immediately. Scroll containers still own interception and cancellation. */
final class PressFeedback {
    // Android 12+ applies EdgeEffect stretch after recording the viewport. Its
    // matrix isn't part of getLocationInWindow(), so a separate toolbar can't
    // sample it. Use one transform for the children and the toolbar replay.
    static final class Stretch {
        private final View host;
        private PlaylistHeader header;
        private int originalMode;
        private float lastY=Float.NaN,travel,scale=1;
        private boolean bottom,joined;
        private android.animation.ValueAnimator spring;
        Stretch(View host){this.host=host;}
        static Stretch of(View v){
            if(android.os.Build.VERSION.SDK_INT<31)return null;
            if(v instanceof Scroll)return ((Scroll)v).stretch;
            if(v instanceof ThumbList)return ((ThumbList)v).stretch;
            return null;
        }
        void attach(PlaylistHeader owner){
            if(header==owner)return;
            if(header==null){
                originalMode=host.getOverScrollMode();
                if(originalMode==View.OVER_SCROLL_NEVER)return;
                host.setOverScrollMode(View.OVER_SCROLL_NEVER);
            }
            reset();header=owner;
        }
        void detach(PlaylistHeader owner){
            if(header!=owner)return;
            reset();header=null;host.setOverScrollMode(originalMode);
        }
        private void set(float next){
            if(scale==next)return;
            scale=next;host.invalidate();
            if(header!=null)header.invalidate();
        }
        void reset(){
            if(spring!=null)spring.cancel();
            lastY=Float.NaN;travel=0;set(1);
        }
        private boolean canScroll(int direction){
            return host instanceof ListView?((ListView)host).canScrollList(direction):host.canScrollVertically(direction);
        }
        boolean crossesEdge(){return scale>1 && bottom && joined;}
        private void release(){
            travel=0;
            if(scale==1 || spring!=null && spring.isRunning())return;
            if(spring==null){
                spring=new android.animation.ValueAnimator();
                spring.setDuration(260);
                spring.setInterpolator(new android.view.animation.DecelerateInterpolator(2));
                spring.addUpdateListener(anim->set((float)anim.getAnimatedValue()));
            }
            spring.setFloatValues(scale,1f);spring.start();
        }
        void touch(MotionEvent e){
            if(header==null)return;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    reset();lastY=e.getY();break;
                case MotionEvent.ACTION_MOVE:
                    float y=e.getY(),dy=lastY-y;lastY=y;
                    if(Float.isNaN(dy) || dy==0 || host.getHeight()==0 || e.getPointerCount()!=1
                            || !((MainActivity)host.getContext()).motion())return;
                    int edge=dy>0?1:-1;
                    if(canScroll(edge) || !canScroll(-edge)){
                        release();return;
                    }
                    if(travel==0){
                        if(spring!=null && spring.isRunning())return;
                        bottom=edge>0;
                        joined=header.sharesEdge();
                    }
                    travel+=Math.abs(dy);
                    // Saturate gently on long pulls and limit distortion on tablets.
                    float limit=Math.min(host.getHeight()*.045f,host.getResources().getDisplayMetrics().density*32);
                    // A fixed action row or the margin under a search field
                    // separates the surfaces. Pin that seam and let the bottom
                    // give slightly instead of moving text into the gap.
                    float amount=limit/host.getHeight()*(1-1/(1+travel*.16f/limit));
                    set(bottom && !joined?1-amount*.55f:1+amount);
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_POINTER_UP:
                    reset();break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    lastY=Float.NaN;release();break;
            }
        }
        void transform(Canvas canvas,int origin){
            if(scale!=1)canvas.scale(1,scale,0,origin+(crossesEdge()?host.getHeight():0));
        }
        int begin(Canvas canvas){
            if(scale==1)return -1;
            int save=canvas.save();transform(canvas,host.getScrollY());return save;
        }
    }
    static class Scroll extends ScrollView {
        private final Stretch stretch=new Stretch(this);
        @Override public boolean onTouchEvent(MotionEvent e){
            stretch.touch(e);return super.onTouchEvent(e);
        }
        @Override protected void dispatchDraw(Canvas c){
            int save=stretch.begin(c);
            super.dispatchDraw(c);
            if(save>=0)c.restoreToCount(save);
        }
        @Override protected void onDetachedFromWindow(){stretch.reset();super.onDetachedFromWindow();}
        private final NativeScrollBars.FirstReveal thumb=new NativeScrollBars.FirstReveal(false);
        Scroll(MainActivity a){super(a);NativeScrollBars.vertical(a,this,NativeScrollBars.COMPACT);}
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            super.onLayout(changed,l,t,r,b);
            if(thumb.offer(this))NativeScrollBars.reveal(this);
        }
        @Override protected void onVisibilityChanged(View changed,int visibility){
            super.onVisibilityChanged(changed,visibility);
            if(thumb!=null&&thumb.offer(this))NativeScrollBars.reveal(this);
        }
        @Override public boolean dispatchTouchEvent(MotionEvent e){return NativeScrollBars.dispatch(this,e)||super.dispatchTouchEvent(e);}
        @Override public void onDrawForeground(Canvas c){
            super.onDrawForeground(c);
            if(NativeScrollBars.enabled(this))
                NativeScrollBars.draw(this,c,computeVerticalScrollRange(),computeVerticalScrollOffset(),computeVerticalScrollExtent());
        }
        @Override protected void onScrollChanged(int x,int y,int ox,int oy){
            super.onScrollChanged(x,y,ox,oy);NativeScrollBars.reveal(this);
        }
        @Override public boolean shouldDelayChildPressedState(){return false;}
    }
    static final class Horizontal extends HorizontalScrollView {
        private final NativeScrollBars.FirstReveal thumb=new NativeScrollBars.FirstReveal(true);
        Horizontal(MainActivity a){super(a);NativeScrollBars.horizontal(a,this,NativeScrollBars.RAIL);}
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            super.onLayout(changed,l,t,r,b);
            if(thumb.offer(this))NativeScrollBars.reveal(this);
        }
        @Override protected void onVisibilityChanged(View changed,int visibility){
            super.onVisibilityChanged(changed,visibility);
            if(thumb!=null&&thumb.offer(this))NativeScrollBars.reveal(this);
        }
        @Override public boolean dispatchTouchEvent(MotionEvent e){return NativeScrollBars.dispatch(this,e)||super.dispatchTouchEvent(e);}
        @Override public void onDrawForeground(Canvas c){
            super.onDrawForeground(c);
            if(NativeScrollBars.enabled(this))
                NativeScrollBars.draw(this,c,computeHorizontalScrollRange(),computeHorizontalScrollOffset(),computeHorizontalScrollExtent());
        }
        @Override protected void onScrollChanged(int x,int y,int ox,int oy){
            super.onScrollChanged(x,y,ox,oy);NativeScrollBars.reveal(this);
        }
        @Override public boolean shouldDelayChildPressedState(){return false;}
    }
    static class ThumbList extends ListView {
        private final Stretch stretch=new Stretch(this);
        @Override public boolean onTouchEvent(MotionEvent e){
            stretch.touch(e);return super.onTouchEvent(e);
        }
        @Override protected void dispatchDraw(Canvas c){
            int save=stretch.begin(c);
            super.dispatchDraw(c);
            if(save>=0)c.restoreToCount(save);
        }
        @Override protected void onDetachedFromWindow(){stretch.reset();super.onDetachedFromWindow();}
        private final NativeScrollBars.FirstReveal thumb=new NativeScrollBars.FirstReveal(false);
        ThumbList(MainActivity a,int size){super(a);NativeScrollBars.vertical(a,this,size);}
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            super.onLayout(changed,l,t,r,b);
            if(thumb.offer(this))NativeScrollBars.reveal(this);
        }
        @Override protected void onVisibilityChanged(View changed,int visibility){
            super.onVisibilityChanged(changed,visibility);
            if(thumb!=null&&thumb.offer(this))NativeScrollBars.reveal(this);
        }
        @Override public boolean dispatchTouchEvent(MotionEvent e){return NativeScrollBars.dispatch(this,e)||super.dispatchTouchEvent(e);}
        @Override public void onDrawForeground(Canvas c){
            super.onDrawForeground(c);
            if(NativeScrollBars.enabled(this))
                NativeScrollBars.draw(this,c,computeVerticalScrollRange(),computeVerticalScrollOffset(),computeVerticalScrollExtent());
        }
        @Override protected void onScrollChanged(int x,int y,int ox,int oy){
            super.onScrollChanged(x,y,ox,oy);NativeScrollBars.reveal(this);
        }
    }
    static class Rows extends ThumbList {
        private final int slop;
        private View pressedRow;
        private float x,y;
        Rows(MainActivity a){
            super(a,NativeScrollBars.PRIMARY);
            slop=ViewConfiguration.get(a).getScaledTouchSlop();
        }
        @Override public boolean shouldDelayChildPressedState(){return false;}

        // Only adapter-owned taps reach onTouchEvent. A nested action button
        // consumes its own down event and must never light up the whole row.
        @Override public boolean onTouchEvent(MotionEvent event){
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    clearRow();
                    x=event.getX();y=event.getY();
                    int pos=pointToPosition((int)x,(int)y);
                    if(pos>=getHeaderViewsCount() && pos<getCount()-getFooterViewsCount()
                            && getOnItemClickListener()!=null && getAdapter().isEnabled(pos)){
                        View row=getChildAt(pos-getFirstVisiblePosition());
                        if(row!=null && row.isEnabled()){
                            pressedRow=row;
                            if(row.getForeground()==null && !(row.getBackground() instanceof RippleDrawable))
                                ((MainActivity)getContext()).touchFeedback(row,16);
                            row.drawableHotspotChanged(x-row.getLeft(),y-row.getTop());
                            row.setPressed(true);
                        }
                    }
                    break;
                case MotionEvent.ACTION_MOVE:
                    if(Math.abs(event.getX()-x)>slop || Math.abs(event.getY()-y)>slop)clearRow();
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    clearRow();
                    break;
            }
            return super.onTouchEvent(event);
        }
        private void clearRow(){
            if(pressedRow!=null){pressedRow.setPressed(false);pressedRow=null;}
        }
        @Override protected void onDetachedFromWindow(){clearRow();super.onDetachedFromWindow();}
    }
}
