package io.github.queqian1961.relaxer;

import android.annotation.TargetApi;
import android.graphics.*;
import android.view.View;

/** A surface can sample only layers below it. Never read the window back from
 * the compositor or include foreground text in the filtered display list. */
@TargetApi(31)
final class SurfaceGlass {
    enum Layer { HEADER, SEARCH, POPUP }
    private static final int SAMPLE=4;
    private final RenderNode blur=new RenderNode("Relaxer surface backdrop");
    private final int[] anchor=new int[2];
    private final int halo;
    SurfaceGlass(MainActivity a){
        halo=a.dp(38);
        float radius=a.dp(18)/(float)SAMPLE;
        blur.setRenderEffect(RenderEffect.createBlurEffect(radius,radius,Shader.TileMode.CLAMP));
    }
    void paint(Canvas target,MainActivity a,View view,Layer layer,SmoothShape shape){
        Rect bounds=shape.getBounds();
        int w=(bounds.width()+halo*2+SAMPLE-1)/SAMPLE,h=(bounds.height()+halo*2+SAMPLE-1)/SAMPLE;
        if(w<=0 || h<=0)return;
        view.getLocationOnScreen(anchor);
        int left=bounds.left-halo,top=bounds.top-halo;
        int x=anchor[0]+left,y=anchor[1]+top;
        blur.setPosition(0,0,w,h);
        Canvas sample=blur.beginRecording(w,h);
        try{
            sample.scale(1f/SAMPLE,1f/SAMPLE);
            sample.translate(-x,-y);
            a.drawBackdrop(sample,layer,anchor);
        }finally{blur.endRecording();}
        int save=target.save();
        shape.clipPaintedArea(target);
        if(shape.getAlpha()<255)target.saveLayerAlpha(bounds.left,bounds.top,bounds.right,bounds.bottom,shape.getAlpha());
        target.translate(left,top);target.scale(SAMPLE,SAMPLE);
        target.drawRenderNode(blur);
        target.restoreToCount(save);
    }
}
