package io.github.queqian1961.relaxer;

import android.graphics.*;
import android.graphics.drawable.Drawable;

import java.util.Random;

/** Original, resolution-independent illustrations for the local player. */
final class MusicArtwork extends Drawable {
    static final int PANORAMA = -1, RECORD = 0, SLEEVES = 1, HEADSET = 2, COVER = 3;
    // Sky, horizon, sunlight, distant ridge, foreground, deep water.
    private static final int[][] PALETTES = {
        {0xff432361,0xffff7588,0xffffe6ae,0xffbb406a,0xff4c194d,0xff180f29},
        {0xff163552,0xff6dc5c7,0xffffecaf,0xff397598,0xff16405d,0xff0a192e},
        {0xff392e6d,0xffbca1f7,0xffffdfdf,0xff7769c1,0xff412c7a,0xff19142f},
        {0xff5e2737,0xffffa168,0xffffebc0,0xffc95642,0xff652638,0xff271724},
        {0xff192e60,0xff628dea,0xffeefaff,0xff394da1,0xff262456,0xff0b1122}
    };
    private final int type, seed;
    private int[] panorama;

    static MusicArtwork panorama(Appearance palette,int seed){
        MusicArtwork sky=new MusicArtwork(PANORAMA,seed);
        sky.panorama=new int[6];
        palette.bind(sky,view->{
            int[] colors=view.panorama;
            colors[0]=palette.color(Tone.SKY);colors[1]=palette.color(Tone.HORIZON);
            colors[2]=palette.color(Tone.SUN);colors[3]=palette.color(Tone.RIDGE);
            colors[4]=palette.color(Tone.FOREST);colors[5]=palette.color(Tone.LAKE);
            view.invalidateSelf();
        });
        return sky;
    }
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private static final Shader.TileMode CLAMP = Shader.TileMode.CLAMP;
    MusicArtwork(int type, int seed) { this.type = type; this.seed = seed; }
    private void color(int value) { p.setShader(null); p.setColor(value); }
    private void grad(float x, float y, float x2, float y2, int... colors) {
        p.setColor(Color.WHITE);
        p.setShader(new LinearGradient(x, y, x2, y2, colors, null, CLAMP));
    }
    private void stroke(float width) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(width); }
    private void fill() { p.setStyle(Paint.Style.FILL); }
    private void tile(Canvas c) {
        // The lower third is reserved for the category title.
        if (type == RECORD) grad(0, 0, 120, 100, 0xff9a3f63, 0xff50233e);
        else if (type == SLEEVES) grad(0, 0, 100, 120, 0xff6f55a1, 0xff352454);
        else grad(0, 0, 110, 110, 0xff367386, 0xff1a344d);
        c.drawPaint(p);
        c.save();
        c.translate(71, 42);
        c.rotate(type == RECORD ? -18 : 13);
        if (type == RECORD) {
            p.setShader(new SweepGradient(0, 0, new int[]{0xff130e22,0xff493249,0xff191221,
                    0xff140f1e,0xff684456,0xff241729,0xff130e22}, null));
            c.drawCircle(0,0,43,p);
            stroke(.52f);
            color(0x36f9cecf);
            for (int i=19; i<=42; i+=3) c.drawCircle(0,0,i,p);
            fill();
            grad(-12,-12,14,14,0xffffb795,0xfffa4167);
            c.drawCircle(0,0,16,p);
            color(0xff291927);
            c.drawCircle(0,0,3,p);
        } else if (type == SLEEVES) {
            c.rotate(-28);
            color(0x99cab6ff); c.drawRoundRect(-37,-26,21,32,5,5,p);
            c.rotate(12);
            color(0xff6e4aa5); c.drawRoundRect(-30,-28,28,30,5,5,p);
            c.rotate(15);
            grad(-25,-33,12,29,0xffe1c9ff,0xffa185ff,0xff6548c9);
            c.drawRoundRect(-23,-32,39,30,5,5,p);
            color(0xfff8eeff); c.drawCircle(17,-13,9,p);
            color(0xff8860ca);
            path.reset(); path.moveTo(-23,12); path.lineTo(1,-7); path.lineTo(15,5);
            path.lineTo(27,-4); path.lineTo(39,7); path.lineTo(39,22);
            path.lineTo(-23,22); path.close(); c.drawPath(path,p);
            color(0xff51319c); c.drawRoundRect(-23,13,39,30,5,5,p);
        } else {
            c.rotate(-34);
            stroke(8); color(0xff1e4257);
            c.drawArc(-31,-31,31,38,170,200,false,p);
            stroke(6); grad(-32,-29,30,-2,0xff78dada,0xffcefff8,0xff55bfcf);
            c.drawArc(-31,-34,31,35,171,198,false,p);
            fill();
            for(int i=0;i<2;i++) {
                c.scale(-1,1);
                grad(19,-3,37,25,0xffa6eceb,0xff50aec4,0xff226a86);
                c.drawRoundRect(18,-4,40,27,10,10,p);
                color(0xff103042); c.drawRoundRect(13,-5,27,29,6,6,p);
                color(0xff85ceda); c.drawRoundRect(24,-2,27,25,2,2,p);
            }
        }
        c.restore();
        grad(0,40,0,105,0x00121021,0x97110f1e);
        c.drawPaint(p);
    }

    private void landscape(Canvas c, float width) {
        boolean wide = type == PANORAMA;
        int[] colors = panorama!=null?panorama:PALETTES[Math.floorMod(seed, PALETTES.length)];
        float x = width * (wide ? .75f : .42f + Math.floorMod(seed, 22) / 100f);
        float y = wide ? 40 : 38;
        float r = wide ? 17 : 14;
        grad(0,0,0,71,colors[0],colors[1],colors[2]);
        c.drawPaint(p);
        p.setShader(new RadialGradient(x,y,60,new int[]{colors[2],colors[1],colors[1]&0xffffff},
                new float[]{0,.4f,1},CLAMP));
        c.drawPaint(p);
        Random rand = new Random(seed);
        for(int i=0;i<115;i++) {
            color(Color.argb(48+rand.nextInt(150),255,246,230));
            c.drawCircle(rand.nextFloat()*width,rand.nextFloat()*32,.08f+rand.nextFloat()*.24f,p);
        }
        // Faint grooves around a luminous sun, reflected on water.
        stroke(.28f);
        color(0x4ffff1e0);
        for(float radius = r+3;radius < r+20;radius+=4) c.drawCircle(x,y,radius,p);
        fill();
        grad(0,y-r,0,y+r,0xfffff6d7,colors[2],colors[1]);
        c.drawCircle(x,y,r,p);
        color(wide?colors[4]:0xff3f214d); stroke(.7f);
        for(int i=0;i<3;i++){
            float bx=x-r-7-i*5, by=y-12+i*3+(i==1?2:0);
            path.reset(); path.moveTo(bx-2,by); path.quadTo(bx,by,bx+.5f,by+1.4f);
            path.quadTo(bx+1,by-.4f,bx+3.2f,by-.8f); c.drawPath(path,p);
        }
        fill();
        for(int layer=0;layer<4;layer++){
            float phase = rand.nextFloat()*6;
            path.reset(); path.moveTo(0,70);
            for(float u=0;u<=width+1;u+=.7f) {
                float distance=Math.min(Math.abs(u-x)/58,1);
                float noise=(float)(Math.sin(phase+u/10)*4+Math.sin(phase*3+u/5)*2+Math.sin(u/1.7))
                        +rand.nextFloat()*1.3f;
                float ridge = 52 + layer*4.6f - distance*(15 + noise + 2*layer) + noise*.33f;
                path.lineTo(u, ridge);
            }
            path.lineTo(width,70); path.close();
            color(blend(colors[3],colors[4],layer*.27f));
            c.drawPath(path,p);
        }
        grad(0,66,0,101,colors[3],colors[4],colors[5]); c.drawRect(0,66,width,101,p);
        p.setShader(new RadialGradient(x,65,33,colors[1],colors[1]&0xffffff,CLAMP));
        c.drawRect(0,66,width,101,p);
        for(int i=0;i<180;i++){
            float z=rand.nextFloat();
            float dx=x+(rand.nextFloat()-.5f)*(7+z*26);
            color((colors[2]&0xffffff) | ((int)(210*(1-z))<<24));
            c.drawRect(dx,66+z*29,dx+rand.nextFloat()*5,66.1f+z*29+.28f*rand.nextFloat(),p);
        }
        for(int side=0;side<2;side++) {
            c.save();
            if(side==1){ c.translate(width,0); c.scale(-1,1); }
            float reach=(side==1?width-x:x)*.86f;
            for(int layer=0;layer<3;layer++) {
                float base=70+layer*10;
                path.reset(); path.moveTo(0,101);
                for(float u=0;u<=reach;u+=.5f) {
                    float height=base-(reach-u)*(.24f+.06f*layer) + (float)Math.sin(u*.24f+layer*5)*2;
                    path.lineTo(u,height);
                    if(rand.nextFloat()>.4f) path.lineTo(u+.2f,height-rand.nextFloat()*(1.5f+layer));
                }
                path.lineTo(reach,base+2); path.lineTo(0,base+layer*6); path.close();
                color(blend(colors[4],colors[5],.42f+layer*.28f)); c.drawPath(path,p);
                reach*=.91f;
            }
            c.restore();
        }
        if(wide){
            int shadow=colors[5]&0xffffff;
            grad(0,0,width*.8f,0,0xe5000000|shadow,0x92000000|shadow,shadow);
            c.drawPaint(p);
        }
    }
    static int blend(int a, int b, float f) {
        return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),
                Math.round(Color.green(a)*(1-f)+Color.green(b)*f),
                Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));
    }
    static int tone(int seed) { return PALETTES[Math.floorMod(seed,PALETTES.length)][3]; }
    @Override public void draw(Canvas canvas) {
        Rect b=getBounds();
        if(b.isEmpty()) return;
        canvas.save();
        canvas.clipRect(b);
        canvas.translate(b.left,b.top);
        if(type == PANORAMA || type == COVER) {
            float scale=b.height()/100f;
            canvas.scale(scale,scale);
            landscape(canvas,b.width()/scale);
        } else {
            canvas.scale(b.width()/110f,b.height()/104f);
            tile(canvas);
        }
        canvas.restore();
    }
    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter filter) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
