package io.github.queqian1961.relaxer;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import static io.github.queqian1961.relaxer.Tone.*;

/** Native Lucide-derived tray/circle morph. See assets/licenses/lucide-feather-LICENSE.txt. */
final class DownloadGlyph extends Drawable {
    static final int IDLE=0, SPIN=1, METER=2, DONE=3, FAILED=4, CANCELED=5;
    static final int SHAPE=0, SWEEP=1, ARROW=2, CHECK=3, CROSS=4, DASH=5, PROGRESS=6, ANGLE=7;
    static final long DURATION=220;
    private static final int STEPS=48;
    private static final float[] TRAY_X=new float[STEPS+1],TRAY_Y=new float[STEPS+1];
    static {
        float[] x={3,3,5,19,21,21},y={15,19,21,21,19,15};
        float[] lengths={4,2.828f,14,2.828f,4};
        for(int i=0;i<=STEPS;i++){
            float d=27.656f*i/STEPS;int n=0;
            while(n<4&&d>lengths[n])d-=lengths[n++];
            float t=Math.min(1,d/lengths[n]);
            TRAY_X[i]=mix(x[n],x[n+1],t);TRAY_Y[i]=mix(y[n],y[n+1],t);
        }
    }
    private final MainActivity a;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path outline=new Path(),arrow=new Path(),check=new Path(),cross=new Path(),dash=new Path();
    private final RectF ring=new RectF(3,3,21,21);
    private final Runnable frame=()->invalidateSelf();
    private final float[] from=new float[8],target=new float[8],visible=new float[8];
    private long owner=Long.MIN_VALUE,started,spinStarted;
    private int stage=IDLE,alpha=255;
    private float spinAngle=-90;
    private boolean initialized;
    DownloadGlyph(MainActivity a){
        this.a=a;
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);
        p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);
        arrow.moveTo(12,3);arrow.lineTo(12,15);arrow.moveTo(7,10);arrow.lineTo(12,15);arrow.lineTo(17,10);
        check.moveTo(8,12);check.lineTo(11,15);check.lineTo(17,9);
        cross.moveTo(9,9);cross.lineTo(15,15);cross.moveTo(15,9);cross.lineTo(9,15);
        dash.moveTo(8,12);dash.lineTo(16,12);
        to(IDLE,0,-90,target);
    }
    void entry(DownloadLedger.Entry next){entry(next==null?owner:next.track.id,next);}
    void entry(long rowTrackId,DownloadLedger.Entry entry){
        DownloadLedger.Entry.Progress progress=entry==null?null:entry.progress;
        int next=entry==null?IDLE:entry.state==DownloadLedger.State.COMPLETE?DONE:
                entry.state==DownloadLedger.State.FAILED?FAILED:
                entry.state==DownloadLedger.State.CANCELED?CANCELED:
                progress!=null&&progress.total>0&&!progress.verifying&&!entry.committing?METER:SPIN;
        float fraction=next==METER?(float)Math.min(1d,Math.max(0d,(double)progress.received/progress.total)):0;
        long now=SystemClock.uptimeMillis();
        boolean fresh=!initialized||owner!=rowTrackId;
        if(!fresh&&next==stage&&fraction==target[PROGRESS])return;
        sample(now,motion());
        boolean settle=fresh||!motion();
        if(next==SPIN&&stage!=SPIN){spinAngle=visible[ANGLE];spinStarted=now;}
        stage=next;owner=rowTrackId;initialized=true;
        System.arraycopy(visible,0,from,0,visible.length);
        to(next,fraction,next==SPIN?spinAngle:-90,target);
        started=settle?now-DURATION:now;
        unscheduleSelf(frame);invalidateSelf();
    }
    private boolean motion(){return a.fullMotion()&&isVisible()&&getCallback()!=null&&a.hasWindowFocus();}
    static float mix(float from,float to,float f){return from+(to-from)*f;}
    static float ease(float t){
        t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);
    }
    static void to(int stage,float fraction,float angle,float[] out){
        out[SHAPE]=stage==IDLE?0:1;out[SWEEP]=stage==SPIN?78:360;
        out[ARROW]=stage==IDLE?1:0;out[CHECK]=stage==DONE?1:0;
        out[CROSS]=stage==FAILED?1:0;out[DASH]=stage==CANCELED?1:0;
        out[PROGRESS]=stage==METER?fraction:0;out[ANGLE]=angle;
    }
    private void sample(long now,boolean move){
        float t=move?ease((now-started)/(float)DURATION):1;
        for(int i=0;i<visible.length;i++)visible[i]=mix(from[i],target[i],t);
        // Prefer the shortest way back to 12 o'clock; never rewind a spinning arc across a full turn.
        float angle=target[ANGLE];
        if(stage==SPIN&&move)angle=spinAngle+((now-spinStarted)%1000)*.36f;
        float delta=((angle-from[ANGLE]+540)%360+360)%360-180;
        visible[ANGLE]=stage==SPIN&&move?angle:from[ANGLE]+delta*t;
    }
    @Override public boolean setVisible(boolean visible,boolean restart){
        if(!visible)unscheduleSelf(frame);
        return super.setVisible(visible,restart);
    }
    private void path(Canvas c,Path shape,int color,float opacity){
        if(opacity<=0)return;
        p.setColor(color);p.setAlpha(Math.round(alpha*opacity));c.drawPath(shape,p);
    }
    private void outline(float circle,float sweep,float start){
        outline.rewind();
        float count=STEPS*sweep/360f;
        int end=(int)Math.ceil(count);
        for(int i=0;i<=end;i++){
            float step=Math.min(i,count);
            int low=Math.min(STEPS-1,(int)step);
            double angle=Math.toRadians(start+360*step/STEPS);
            float x=mix(mix(TRAY_X[low],TRAY_X[low+1],step-low),12+9*(float)Math.cos(angle),circle);
            float y=mix(mix(TRAY_Y[low],TRAY_Y[low+1],step-low),12+9*(float)Math.sin(angle),circle);
            if(i==0)outline.moveTo(x,y);else outline.lineTo(x,y);
        }
        if(circle==1&&sweep==360)outline.close();
    }
    @Override public void draw(Canvas c){
        Rect b=getBounds();
        float scale=Math.min(b.width(),b.height())/24f;
        if(scale<=0)return;
        long now=SystemClock.uptimeMillis();boolean move=motion();
        sample(now,move);
        c.save();c.translate(b.exactCenterX()-12*scale,b.exactCenterY()-12*scale);c.scale(scale,scale);
        int accent=a.palette.color(ACCENT),muted=a.palette.color(MUTED),error=a.palette.color(DANGER);
        outline(visible[SHAPE],visible[SWEEP],visible[ANGLE]);
        int color=ColorUtils.lerp(ColorUtils.lerp(muted,accent,visible[CHECK]),error,visible[CROSS]);
        path(c,outline,color,1);
        if(visible[PROGRESS]>0){
            p.setColor(accent);p.setAlpha(alpha);
            c.drawArc(ring,-90,360*visible[PROGRESS],false,p);
        }
        path(c,arrow,muted,visible[ARROW]);path(c,check,accent,visible[CHECK]);
        path(c,cross,error,visible[CROSS]);path(c,dash,muted,visible[DASH]);
        c.restore();
        if(move&&(stage==SPIN||now-started<DURATION))scheduleSelf(frame,now+16);
    }
    private static final class ColorUtils {
        static int lerp(int a,int b,float t){
            return Color.rgb(Math.round(mix(Color.red(a),Color.red(b),t)),
                    Math.round(mix(Color.green(a),Color.green(b),t)),Math.round(mix(Color.blue(a),Color.blue(b),t)));
        }
    }
    @Override public int getIntrinsicWidth(){return a.dp(24);}
    @Override public int getIntrinsicHeight(){return a.dp(24);}
    @Override public void setAlpha(int value){alpha=value;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){p.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
