package io.github.queqian1961.relaxer;

import android.graphics.*;
import android.view.View;
import android.widget.FrameLayout;

/** A feathered shadow with its own transparent margin, independent of GPU outline tessellation. */
final class CoverStage extends FrameLayout {
    private final MainActivity a;
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF bounds=new RectF();
    private Bitmap shadow;
    private int width,height;
    private View art,neighbor;

    CoverStage(MainActivity owner){
        super(owner);a=owner;setClipChildren(false);
    }
    void resetShape(){width=0;invalidate();}
    void artwork(View view,View adjacent){art=view;neighbor=adjacent;}
    private void drawShadow(Canvas canvas,View art){
        if(art!=null && art.getVisibility()==VISIBLE && art.getAlpha()>0 && art.getWidth()>0 && art.getHeight()>0){
            int pad=a.dp(30);
            if(width!=art.getWidth()||height!=art.getHeight()){
                width=art.getWidth();height=art.getHeight();
                shadow=shadow(width,height,pad);
            }
            bounds.set(-pad,-pad,width+pad,height+pad);
            art.getMatrix().mapRect(bounds);
            bounds.offset(art.getLeft(),art.getTop());
            canvas.drawBitmap(shadow,null,bounds,brush);
        }
    }
    @Override protected void dispatchDraw(Canvas canvas){
        // Keep both moving sleeves in the artwork pane, away from the lyrics.
        boolean moving=neighbor!=null && neighbor.getVisibility()==VISIBLE;
        if(moving){
            canvas.save();
            canvas.clipRect(0,-a.dp(30),getWidth(),getHeight()+a.dp(30));
            drawShadow(canvas,neighbor);
        }
        drawShadow(canvas,art);
        super.dispatchDraw(canvas);
        if(moving)canvas.restore();
    }
    private Bitmap shadow(int w,int h,int pad){
        // Cache only the shadow. No cover pixels are copied or blurred on track changes.
        float scale=Math.min(1f,512f/(Math.max(w,h)+2*pad));
        Bitmap bitmap=Bitmap.createBitmap(Math.round((w+2*pad)*scale),Math.round((h+2*pad)*scale),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bitmap);
        RectF shape=new RectF(pad*scale,pad*scale,(pad+w)*scale,(pad+h)*scale);
        float r=a.shapeRadius(21,w,w!=h)*scale;
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        // Paint only translucent blurred shapes. Clearing a solid silhouette after
        // rasterization leaves an opaque one-pixel fringe when it is scaled back up.
        p.setColor(0x34000000);
        p.setMaskFilter(new BlurMaskFilter(a.dp(15)*scale,BlurMaskFilter.Blur.NORMAL));
        shape.offset(0,a.dp(6)*scale);
        c.drawRoundRect(shape,r,r,p);
        p.setColor(0x19000000);
        p.setMaskFilter(new BlurMaskFilter(a.dp(5)*scale,BlurMaskFilter.Blur.NORMAL));
        shape.offset(0,-a.dp(4)*scale);
        c.drawRoundRect(shape,r,r,p);
        return bitmap;
    }
}
