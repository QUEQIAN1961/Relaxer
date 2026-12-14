package io.github.queqian1961.relaxer;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import static io.github.queqian1961.relaxer.Tone.*;

/** Two soft pools of color behind the toolbar. Fade completely before the main list. */
final class ThemeBackdrop extends Drawable {
    private final Paint haze=new Paint(Paint.DITHER_FLAG), glow=new Paint(Paint.DITHER_FLAG);
    private final Paint bar=new Paint();
    private final Appearance palette;
    private final int depth;
    private int topInset,bottomInset;
    ThemeBackdrop(Appearance palette,int depth){
        this.palette=palette;this.depth=depth;
        palette.bind(this,ThemeBackdrop::update);
    }
    void insets(int top,int bottom){
        if(top==topInset && bottom==bottomInset)return;
        topInset=top;bottomInset=bottom;update();
    }
    @Override protected void onBoundsChange(Rect bounds){update();}
    private void update(){
        Rect r=getBounds();
        if(r.isEmpty())return;
        float height=Math.min(depth,(r.height()+topInset)*.59f);
        ellipse(haze,0,-topInset,r.width()*1.25f,height,palette.color(HAZE));
        ellipse(glow,r.width()*.96f,height*.07f-topInset,r.width()*.84f,height*.94f,palette.color(GLOW));
        invalidateSelf();
    }
    private static void ellipse(Paint p,float x,float y,float rx,float ry,int color){
        RadialGradient light=new RadialGradient(0,0,1,new int[]{color,(color&0xffffff)|0x96000000,color&0xffffff},
                new float[]{0,.52f,1},Shader.TileMode.CLAMP);
        Matrix m=new Matrix();m.setScale(rx,ry);m.postTranslate(x,y);
        light.setLocalMatrix(m);p.setShader(light);
    }
    @Override public void draw(Canvas c){
        Rect r=getBounds();
        c.save();c.translate(r.left,r.top);
        c.clipRect(0,0,r.width(),r.height());
        c.drawColor(palette.color(BG));
        c.drawRect(0,0,r.width(),depth,haze);
        c.drawRect(0,0,r.width(),depth,glow);
        if(bottomInset>0){
            bar.setColor(palette.color(BAR));
            c.drawRect(0,r.height()-bottomInset,r.width(),r.height(),bar);
        }
        c.restore();
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
