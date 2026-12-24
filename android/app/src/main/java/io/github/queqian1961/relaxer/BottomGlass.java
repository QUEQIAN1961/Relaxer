package io.github.queqian1961.relaxer;

import android.annotation.TargetApi;
import android.graphics.*;
import android.view.View;

/** Reuse the live page display list. Only the strip behind the controls is filtered. */
@TargetApi(31)
final class BottomGlass {
    private final RenderNode page=new RenderNode("Relaxer browsing content");
    private final RenderNode glass=new RenderNode("Relaxer floating controls");
    private final int halo;
    // Blur only the low-frequency layer at reduced resolution. Text, playback
    // buttons, corners and the actual scrolling pane stay at native resolution.
    private static final int SAMPLE=3;
    private final Paint fade=new Paint(Paint.DITHER_FLAG);
    private int fadeTop=-1,fadeEnd=-1;
    private boolean fadeFloating;
    BottomGlass(float density){
        halo=Math.round(44*density);
        fade.setBlendMode(BlendMode.DST_IN);
        glass.setPivotX(0);glass.setPivotY(0);
        glass.setScaleX(SAMPLE);glass.setScaleY(SAMPLE);
        float radius=18*density/SAMPLE;
        glass.setRenderEffect(RenderEffect.createBlurEffect(radius,radius,Shader.TileMode.CLAMP));
    }
    Canvas begin(int width,int height){
        page.setPosition(0,0,width,height);
        return page.beginRecording(width,height);
    }
    void end(Canvas target){
        page.endRecording();
        target.drawRenderNode(page);
    }
    void prepare(Canvas target,int edge,int background,boolean backdrop,int gestureSpace,boolean floating){
        int w=page.getWidth(),top=Math.max(0,edge-2*halo),h=page.getHeight()-top;
        if(w<=0 || h<=0)return;
        int sw=(w+SAMPLE-1)/SAMPLE,sh=(h+SAMPLE-1)/SAMPLE;
        glass.setPosition(0,top,sw,top+sh);
        Canvas slice=glass.beginRecording(sw,sh);
        try{
            slice.drawColor(background);
            slice.scale(1f/SAMPLE,1f/SAMPLE);
            slice.translate(0,-top);
            slice.drawRenderNode(page);
        }finally{glass.endRecording();}
        // The page effect and the clipped control surfaces share the same
        // sample. When disabled the page stays completely unmodified.
        if(!backdrop)return;
        int start=edge-halo;
        int end=floating?top+h-gestureSpace/2:edge;
        if(start!=fadeTop || end!=fadeEnd || floating!=fadeFloating || fade.getShader()==null){
            fadeTop=start;fadeEnd=end;fadeFloating=floating;
            fade.setShader(new LinearGradient(0,start,0,end,
                    floating?new int[]{0,0x50000000,0xd8000000,0xd8000000,0x85000000}
                            :new int[]{0,0x19000000,0x64000000,0xb8000000,0xee000000},
                    new float[]{0,.23f,.5f,.79f,1},Shader.TileMode.CLAMP));
        }
        int save=target.saveLayer(0,start,w,top+h,null);
        target.drawRenderNode(glass);
        target.drawRect(0,start,w,top+h,fade);
        target.restoreToCount(save);
    }
    void paint(Canvas target,View bar,View mini,View dock,View unfold,View backTop){
        paintControl(target,bar,mini);
        if(dock.getParent()==bar){
            int frame=target.save();
            target.clipRect(0,bar.getTop(),page.getWidth(),bar.getBottom());
            paintControl(target,bar,dock);
            target.restoreToCount(frame);
        }
        // The side buttons live directly in the browser, in workspace coordinates.
        paintControl(target,null,unfold);
        paintControl(target,null,backTop);
    }
    private void paintControl(Canvas c,View bar,View control){
        if(control.getVisibility()!=View.VISIBLE || control.getAlpha()<=0 || control.getWidth()==0
                || control.getHeight()==0 || !(control.getBackground() instanceof SmoothShape))return;
        SmoothShape shape=(SmoothShape)control.getBackground();
        shape.setBounds(0,0,control.getWidth(),control.getHeight());
        float x=control.getX(),y=control.getY();
        if(bar!=null){x+=bar.getX();y+=bar.getY();}
        if(y+control.getHeight()<=glass.getTop())return;
        int save=c.save();
        c.translate(x,y);
        shape.clipPaintedArea(c);
        c.translate(-x,-y);
        if(control.getAlpha()<1)c.saveLayerAlpha(x,y,x+control.getWidth(),y+control.getHeight(),
                Math.round(255*control.getAlpha()));
        c.drawRenderNode(glass);
        c.restoreToCount(save);
    }
    void clear(){page.discardDisplayList();glass.discardDisplayList();}
}
