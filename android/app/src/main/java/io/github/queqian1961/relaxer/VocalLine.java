package io.github.queqian1961.relaxer;

import android.graphics.*;
import android.text.Layout;
import android.widget.TextView;

/** Draw the existing shaped text, keeping font metrics, wrapping and centering intact. */
final class VocalLine extends TextView {
    private final MainActivity a;
    private final Matrix transform=new Matrix();
    private LinearGradient edge;
    private int sung,waiting;
    private WordTiming timing;
    private long clock;
    VocalLine(MainActivity activity){super(activity);a=activity;}

    void highlight(WordTiming value,long ms){
        if(timing==value){
            if(value==null || clock==ms)return;
            long last=value.units[value.units.length-1].end;
            if(clock>=last && ms>=last)return;
        }
        timing=value;clock=ms;
        invalidate();
    }

    @Override protected void onDraw(Canvas c){
        Layout layout=getLayout();
        Paint paint=getPaint();
        // A manually scrolled row at the edge already owns a vertical fade shader.
        if(timing==null || layout==null || paint.getShader()!=null || clock>=timing.units[timing.units.length-1].end){
            super.onDraw(c);return;
        }
        WordTiming.Unit u=timing.units[timing.at(clock)];
        if(u.to>length() || u.from<0 || u.to<=u.from){super.onDraw(c);return;}
        int accent=getCurrentTextColor(),ink=a.palette.color(Tone.INK);
        int dim=(ink&0xffffff)|0x86000000;
        if(edge==null || sung!=accent || waiting!=dim){
            sung=accent;waiting=dim;
            edge=new LinearGradient(0,0,1,0,sung,waiting,Shader.TileMode.CLAMP);
        }
        int first=layout.getLineForOffset(u.from),last=layout.getLineForOffset(u.to-1);
        float fraction=Math.min(1f,Math.max(0f,(clock-u.start)/(float)(u.end-u.start)));
        // A very long English token may wrap. Advance across the wrapped parts in order.
        float offset=u.from+(u.to-u.from)*fraction;
        int n=Math.min(last,layout.getLineForOffset((int)offset));
        int start=Math.max(u.from,layout.getLineStart(n)),end=Math.min(u.to,layout.getLineEnd(n));
        float local=Math.max(0,Math.min(1,(offset-start)/Math.max(1,end-start)));
        boolean rtl=layout.getParagraphDirection(n)<0;
        float x0=layout.getPrimaryHorizontal(start);
        float x1=end==layout.getLineEnd(n)?(rtl?layout.getLineLeft(n):layout.getLineRight(n)):layout.getPrimaryHorizontal(end);
        float feather=Math.min(a.dp(12),Math.max(a.dp(3),Math.abs(x1-x0)*.45f));
        float dir=x1<x0?-1:1;
        float x=x0+(x1-x0)*local+dir*feather*(local-1);
        transform.setScale(dir*feather,1);transform.postTranslate(x,0);
        edge.setLocalMatrix(transform);
        int original=paint.getColor(),save=c.save();
        try{
            c.translate(getCompoundPaddingLeft(),getExtendedPaddingTop());
            int top=layout.getLineTop(n),bottom=layout.getLineBottom(n);
            if(n>0)drawRange(c,layout,0,top,sung,null);
            drawRange(c,layout,top,bottom,Color.WHITE,edge);
            if(n+1<layout.getLineCount())drawRange(c,layout,bottom,layout.getHeight(),waiting,null);
        }finally{
            paint.setShader(null);paint.setColor(original);c.restoreToCount(save);
        }
    }
    private void drawRange(Canvas canvas,Layout layout,int top,int bottom,int color,Shader shader){
        int save=canvas.save();
        canvas.clipRect(0,top,layout.getWidth(),bottom);
        layout.getPaint().setColor(color);
        layout.getPaint().setShader(shader);
        layout.draw(canvas);
        canvas.restoreToCount(save);
    }
}
