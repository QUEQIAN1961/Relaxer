package io.github.queqian1961.relaxer;

import android.graphics.Canvas;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;

/** Show the pressed state immediately. Scroll containers still own interception and cancellation. */
final class PressFeedback {
    static class Scroll extends ScrollView {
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
