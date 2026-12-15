package io.github.queqian1961.relaxer;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import static io.github.queqian1961.relaxer.Tone.*;

/** Platform light behind the toolbar, fading completely before the main list. */
final class ThemeBackdrop extends Drawable {
    private final Paint haze=new Paint(Paint.DITHER_FLAG), glow=new Paint(Paint.DITHER_FLAG);
    private final Paint bar=new Paint(),aura=new Paint(Paint.DITHER_FLAG);
    private final Appearance palette;
    private final int depth;
    private int topInset,bottomInset;
    private final Paint artwork=new Paint(Paint.DITHER_FLAG|Paint.FILTER_BITMAP_FLAG);
    private int bandHeight;
    private Bitmap cover;
    private ValueAnimator fade;
    private float amount;
    private boolean suppressed;
    ThemeBackdrop(Appearance palette,int depth){
        this.palette=palette;this.depth=depth;
        palette.bind(this,ThemeBackdrop::update);
    }
    void insets(int top,int bottom){
        if(top==topInset && bottom==bottomInset)return;
        topInset=top;bottomInset=bottom;update();
    }
    @Override protected void onBoundsChange(Rect bounds){update();crop();}
    void playlistBand(int height,boolean hide){
        if(height!=bandHeight){bandHeight=height;crop();}
        if(suppressed!=hide){suppressed=hide;invalidateSelf();}
    }
    void playlist(Bitmap image,boolean animate){
        if(fade!=null){fade.cancel();fade=null;}
        if(image!=null && image!=cover){
            cover=image;amount=0;crop();
        }
        float target=image==null?0:1;
        if(!animate || amount==target || !isVisible()){
            strength(target,image==null);return;
        }
        fade=ValueAnimator.ofFloat(amount,target);
        fade.setDuration(image==null?160:240);
        fade.addUpdateListener(frame->strength((float)frame.getAnimatedValue(),image==null));
        fade.start();
    }
    private void strength(float alpha,boolean removing){
        amount=alpha;
        if(removing && alpha==0){
            cover=null;artwork.setShader(null);
        }
        invalidateSelf();
    }
    private void crop(){
        int w=getBounds().width();
        if(cover==null || w<=0 || bandHeight<=0)return;
        // The status bar, toolbar and section title share one crop, fixed as the list scrolls.
        Shader.TileMode clamp=Shader.TileMode.CLAMP;
        BitmapShader image=new BitmapShader(cover,clamp,clamp);
        float scale=Math.max(w/(float)cover.getWidth(),bandHeight/(float)cover.getHeight());
        Matrix matrix=new Matrix();
        matrix.setScale(scale,scale);
        matrix.postTranslate((w-cover.getWidth()*scale)*.5f,(bandHeight-cover.getHeight()*scale)*.5f);
        image.setLocalMatrix(matrix);
        Shader mask=new LinearGradient(0,0,0,bandHeight,
                new int[]{0xff000000,0xf5000000,0xb9000000,0x4b000000,0x0e000000,0},
                new float[]{0,.24f,.46f,.68f,.88f,1},clamp);
        artwork.setShader(new ComposeShader(image,mask,PorterDuff.Mode.DST_IN));
        ColorMatrix color=new ColorMatrix();
        color.setSaturation(1.25f);
        artwork.setColorFilter(new ColorMatrixColorFilter(color));
        invalidateSelf();
    }
    private void update(){
        Rect r=getBounds();
        if(r.isEmpty())return;
        float height=Math.min(depth,(r.height()+topInset)*.59f);
        ellipse(haze,0,-topInset,r.width()*1.25f,height,palette.color(HAZE));
        ellipse(glow,r.width()*.96f,height*.07f-topInset,r.width()*.84f,height*.94f,palette.color(GLOW));
        int center=palette.color(AURA);
        if(Color.alpha(center)>0)ellipse(aura,r.width()*.55f,-topInset,r.width()*.46f,height*.82f,center);
        else aura.setShader(null);
        invalidateSelf();
    }
    private static void ellipse(Paint p,float x,float y,float rx,float ry,int color){
        int middle=(color&0xffffff)|(Color.alpha(color)*150/255<<24);
        RadialGradient light=new RadialGradient(0,0,1,new int[]{color,middle,color&0xffffff},
                new float[]{0,.52f,1},Shader.TileMode.CLAMP);
        Matrix m=new Matrix();m.setScale(rx,ry);m.postTranslate(x,y);
        light.setLocalMatrix(m);p.setShader(light);
    }
    @Override public void draw(Canvas c){
        Rect r=getBounds();
        c.save();c.translate(r.left,r.top);
        c.clipRect(0,0,r.width(),r.height());
        c.drawColor(palette.color(BG));
        float mix=suppressed || artwork.getShader()==null?0:amount;
        int tint=Math.round(255*(1-.9f*mix));
        haze.setAlpha(tint);glow.setAlpha(tint);
        c.drawRect(0,0,r.width(),depth,haze);
        c.drawRect(0,0,r.width(),depth,glow);
        if(aura.getShader()!=null){
            aura.setAlpha(tint);
            c.drawRect(0,0,r.width(),depth,aura);
        }
        if(mix>0){
            // Limit the brightest dark-mode and darkest light-mode covers behind the controls.
            artwork.setAlpha(Math.round(mix*(93+Color.red(palette.color(BG))*.085f)));
            c.drawRect(0,0,r.width(),bandHeight,artwork);
        }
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
