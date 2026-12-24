package io.github.queqian1961.relaxer;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.os.SystemClock;
import android.graphics.drawable.Drawable;
import static io.github.queqian1961.relaxer.Tone.*;

/** Platform light behind the toolbar, fading completely before the main list. */
final class ThemeBackdrop extends Drawable {
    private final Paint haze=new Paint(Paint.DITHER_FLAG), glow=new Paint(Paint.DITHER_FLAG);
    private final Paint bar=new Paint(),aura=new Paint(Paint.DITHER_FLAG);
    private final Appearance palette;
    private final int depth;
    private static final int FRAME_MS=40;
    private static final float CYCLE=17600, TURN=(float)(Math.PI*2);
    // Rows: pigment, center X/Y, radii, and uneven phase. Broad overlapping ellipses,
    // not moving bands: the blends weave around other lobes rather than sliding as one block.
    private static final Tone[] PIGMENT={LIGHT_CORE,LIGHT_SPARK,LIGHT_MIX,LIGHT_CORE,LIGHT_SPARK};
    private static final float[][] LOBES={
            {.08f,.14f,.42f,.67f,.31f},
            {.30f,.09f,.35f,.63f,2.14f},
            {.54f,.29f,.37f,.60f,4.03f},
            {.78f,.12f,.43f,.64f,5.72f},
            {.98f,.02f,.40f,.52f,3.58f}};
    private static final float[] STOPS={0,.40f,.71f,1};
    private static final int[] LIGHT_ALPHA={112,86,84,118,95};
    private static final int[] DARK_ALPHA={112,91,93,126,105};
    private final Paint[] lights=new Paint[LOBES.length];
    private final RadialGradient[] shaders=new RadialGradient[LOBES.length];
    private final int[] pigmentCache=new int[LOBES.length], alphaCache=new int[LOBES.length];
    private final Matrix lightMatrix=new Matrix();
    private final Rect lightDirty=new Rect();
    private float phase, lightHeight;
    private boolean active,scheduled,lightOnly;
    private long frameTime;
    private final Runnable frame=this::frame;
    private int topInset,bottomInset,sidebarRight,sidebarTop;
    void sidebar(int right,int height){
        if(sidebarRight==right&&sidebarTop==height)return;
        sidebarRight=right;sidebarTop=height;
        invalidateSelf();
    }
    private final Paint artwork=new Paint(Paint.DITHER_FLAG|Paint.FILTER_BITMAP_FLAG);
    private int bandHeight;
    private Bitmap cover;
    private ValueAnimator fade;
    private float amount;
    private boolean suppressed;
    ThemeBackdrop(Appearance palette,int depth){
        this.palette=palette;this.depth=depth;
        for(int i=0;i<lights.length;i++)lights[i]=new Paint(Paint.DITHER_FLAG);
        palette.bind(this,ThemeBackdrop::update);
    }
    void insets(int top,int bottom){
        if(top==topInset && bottom==bottomInset)return;
        topInset=top;bottomInset=bottom;update();
    }
    @Override protected void onBoundsChange(Rect bounds){update();crop();}
    void lighting(boolean move){
        if(active!=move){
            active=move;
            // Freeze the same full-width geometry, including when motion is disabled.
            positionLights();invalidateSelf();
        }
        reconcile();
    }
    @Override public boolean setVisible(boolean visible,boolean restart){
        boolean changed=super.setVisible(visible,restart);
        reconcile();
        return changed;
    }
    private boolean canMove(){
        return active && isVisible() && getCallback()!=null && lightHeight>0
                && palette.wovenHeader() && ValueAnimator.areAnimatorsEnabled();
    }
    private void reconcile(){
        if(!canMove()){
            if(scheduled)unscheduleSelf(frame);
            scheduled=false;
        }else if(!scheduled){
            scheduled=true;frameTime=SystemClock.uptimeMillis();
            scheduleSelf(frame,frameTime+FRAME_MS);
        }
    }
    private void frame(){
        if(!canMove()){scheduled=false;return;}
        long now=SystemClock.uptimeMillis();
        phase=(phase+Math.min(100,now-frameTime)/CYCLE)%1f;
        frameTime=now;positionLights();
        lightOnly=true;invalidateSelf();lightOnly=false;
        scheduleSelf(frame,now+FRAME_MS);
    }
    @Override public Rect getDirtyBounds(){return lightOnly?lightDirty:super.getDirtyBounds();}
    private void positionLights(){
        Rect r=getBounds();
        float w=r.width(),h=lightHeight;
        if(w<=0 || h<=0)return;
        for(int i=0;i<shaders.length;i++){
            RadialGradient shader=shaders[i];
            if(shader==null)continue;
            float[] lobe=LOBES[i];
            float time=phase*TURN+lobe[4];
            float x=lobe[0]+(active?.10f*(float)Math.sin(time)+.026f*(float)Math.sin(time*2f):0);
            float y=lobe[1]+(active?.10f*(float)Math.cos(time+.35f)+.02f*(float)Math.sin(time*2f):0);
            float breathing=active?1+.14f*(float)Math.sin(time-.65f):1;
            float rx=w*lobe[2]*breathing,ry=h*lobe[3];
            lightMatrix.setScale(rx,ry);
            lightMatrix.postTranslate(w*x,h*y-topInset*.10f);
            shader.setLocalMatrix(lightMatrix);
        }
    }
    private void woven(){
        Rect r=getBounds();
        // Draw only the upper band; the ellipses taper before the bottom edge.
        lightHeight=r.height()*.21f;
        lightDirty.set(r.left,r.top,r.right,Math.min(r.bottom,r.top+(int)Math.ceil(lightHeight)));
        for(int i=0;i<shaders.length;i++){
            int color=palette.pigment(i,PIGMENT[i]),rgb=color&0xffffff;
            int strength=palette.dark()?DARK_ALPHA[i]:LIGHT_ALPHA[i];
            // White remains white, but is a highlight rather than a glare in dark mode.
            if(color==0xffffffff && palette.dark())strength/=3;
            strength=strength*Color.alpha(color)/255;
            if(shaders[i]==null || pigmentCache[i]!=rgb || alphaCache[i]!=strength){
                pigmentCache[i]=rgb;alphaCache[i]=strength;
                shaders[i]=new RadialGradient(0,0,1, new int[]{rgb|(strength<<24),
                        rgb|(strength*62/100<<24),rgb|(strength*22/100<<24),rgb},STOPS,Shader.TileMode.CLAMP);
                lights[i].setShader(shaders[i]);
            }
        }
        positionLights();
    }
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
        if(r.isEmpty()){lightHeight=0;reconcile();return;}
        if(palette.wovenHeader()){
            woven();reconcile();invalidateSelf();return;
        }
        lightHeight=0;reconcile();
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
        if(palette.wovenHeader()){
            for(Paint light:lights){
                if(light.getShader()==null)continue;
                light.setAlpha(tint);c.drawRect(0,0,r.width(),lightHeight,light);
            }
        }else{
            haze.setAlpha(tint);glow.setAlpha(tint);
            c.drawRect(0,0,r.width(),depth,haze);
            c.drawRect(0,0,r.width(),depth,glow);
            if(aura.getShader()!=null){
                aura.setAlpha(tint);c.drawRect(0,0,r.width(),depth,aura);
            }
        }
        if(mix>0){
            // Limit the brightest dark-mode and darkest light-mode covers behind the controls.
            artwork.setAlpha(Math.round(mix*(93+Color.red(palette.color(BG))*.085f)));
            c.drawRect(0,0,r.width(),bandHeight,artwork);
        }
        if(sidebarRight>0&&sidebarTop>0){
            bar.setColor(palette.color(BAR));
            c.drawRect(0,0,sidebarRight,sidebarTop,bar);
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
