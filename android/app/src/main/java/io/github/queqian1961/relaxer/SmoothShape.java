package io.github.queqian1961.relaxer;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable.Orientation;
import android.os.Build;

/** Tangent and curvature match at the straight edges and the diagonal of each corner. */
final class SmoothShape extends Drawable {
    private android.view.View surface;
    private SurfaceGlass.Layer layer;
    private SurfaceGlass glass;
    void backdrop(android.view.View v,SurfaceGlass.Layer source){
        surface=v;layer=source;invalidateSelf();
    }
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
    private final Path path=new Path();
    private final RectF box=new RectF();
    private float radius,strokeWidth;
    private boolean rightOnly,dirty=true;
    private int ink,stroke,alpha=255;
    private int[] stops;
    private float rampLeft,rampWidth;
    // Coordinates are local to the drawable, including off-shape portions of
    // the shared horizontal gradient. The path still clips every painted pixel.
    void horizontalSpan(float left,float width){
        if(rampLeft==left && rampWidth==width)return;
        rampLeft=left;rampWidth=width;changed();
    }
    private Orientation orientation=Orientation.TOP_BOTTOM;
    void setOrientation(Orientation dir){orientation=dir;changed();}
    void setCornerRadius(float px){radius=px;changed();}
    void rightCorners(float px){rightOnly=true;setCornerRadius(px);}
    void setColor(int value){ink=value;stops=null;paint.setShader(null);invalidateSelf();}
    void setColors(int[] values){stops=values;changed();}
    void setStroke(int width,int value){strokeWidth=width;stroke=value;changed();}
    private void changed(){dirty=true;invalidateSelf();}
    @Override protected void onBoundsChange(Rect b){dirty=true;}
    @Override public void setAlpha(int value){alpha=value;invalidateSelf();}
    @Override public int getAlpha(){return alpha;}
    @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}

    // Incoming and outgoing unit vectors point along the perimeter in clockwise order.
    private void corner(float x,float y,int u,int v,float extent,float r){
        if(r==0){path.lineTo(x,y);return;}
        float b=.293f*r, c=2*b, d=c+(extent-c)*.47f;
        path.lineTo(x-u*extent,y-v*extent);
        path.cubicTo(x-u*d,y-v*d,x-u*c,y-v*c,x-(u+v)*b,y+(u-v)*b);
        path.cubicTo(x-v*c,y+u*c,x-v*d,y+u*d,x-v*extent,y+u*extent);
    }
    private void prepare(){
        if(!dirty)return;
        dirty=false;
        box.set(getBounds());
        box.inset(strokeWidth/2,strokeWidth/2);
        float l=box.left,t=box.top,r=box.right,b=box.bottom;
        float half=Math.max(0,Math.min(box.width(),box.height())*.5f);
        float rad=Math.min(half,Math.max(0,radius-strokeWidth/2));
        float reach=Math.min(half,rad*1.32f);
        path.rewind();
        if(rad==0)path.addRect(box,Path.Direction.CW);
        else if(!rightOnly && box.width()==box.height() && rad>=half)path.addOval(box,Path.Direction.CW);
        else{
            path.moveTo(l+(rightOnly?0:reach),t);
            corner(r,t,1,0,reach,rad);
            corner(r,b,0,1,reach,rad);
            corner(l,b,-1,0,reach,rightOnly?0:rad);
            corner(l,t,0,-1,reach,rightOnly?0:rad);
            path.close();
        }
        if(stops!=null && !box.isEmpty()){
            if(orientation==Orientation.LEFT_RIGHT && rampWidth>0){l=rampLeft;r=l+rampWidth;}
            paint.setShader(new LinearGradient(l,t,orientation==Orientation.TOP_BOTTOM?l:r,
                    orientation==Orientation.LEFT_RIGHT?t:b,stops,null,Shader.TileMode.CLAMP));
        }
    }
    @Override public void getOutline(Outline out){
        prepare();
        if(Build.VERSION.SDK_INT>=33)out.setPath(path);
        else out.setRoundRect(getBounds(),radius);
        out.setAlpha(alpha/255f*(stops==null?Color.alpha(ink)/255f:1));
    }
    void clipPaintedArea(Canvas canvas){prepare();canvas.clipPath(path);}
    @Override public void draw(Canvas canvas){
        if(getBounds().isEmpty() || alpha==0)return;
        prepare();
        int tint=alpha;
        if(surface!=null && surface.isAttachedToWindow() && canvas.isHardwareAccelerated()
                && ((MainActivity)surface.getContext()).glassEnabled()){
            MainActivity a=(MainActivity)surface.getContext();
            if(glass==null)glass=new SurfaceGlass(a);
            glass.paint(canvas,a,surface,layer,this);
            tint=alpha*(layer==SurfaceGlass.Layer.POPUP?158:135)/255;
        }else glass=null;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(stops==null?ink:Color.WHITE);
        paint.setAlpha(paint.getAlpha()*tint/255);
        if(paint.getAlpha()!=0)canvas.drawPath(path,paint);
        if(strokeWidth>0){
            Shader fill=paint.getShader();
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokeWidth);
            paint.setColor(stroke);paint.setAlpha(Color.alpha(stroke)*alpha/255);
            canvas.drawPath(path,paint);
            paint.setShader(fill);
        }
    }
}
