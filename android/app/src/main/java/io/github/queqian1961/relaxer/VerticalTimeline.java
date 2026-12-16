package io.github.queqian1961.relaxer;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.SeekBar;

/** Rotate the native slider so touch, accessibility and focus stay on the actual SeekBar. */
final class VerticalTimeline extends ViewGroup {
    private final SeekBar slider;
    VerticalTimeline(Context context,SeekBar slider){
        super(context);
        this.slider=slider;
        slider.setLayoutDirection(LAYOUT_DIRECTION_LTR);
        slider.setRotation(-90);
        addView(slider);
    }
    @Override protected void onMeasure(int width,int height){
        int w=MeasureSpec.getSize(width),h=MeasureSpec.getSize(height);
        setMeasuredDimension(w,h);
        slider.measure(MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int w=r-l,h=b-t,x=(w-h)/2,y=(h-w)/2;
        slider.layout(x,y,x+h,y+w);
    }
}
