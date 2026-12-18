package io.github.queqian1961.relaxer;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.media.ExifInterface;
import android.os.Build;
import android.view.*;
import android.widget.SeekBar;
import java.io.*;

/** Coordinates are stored in source pixels so the crop survives a resize or rotation. */
final class ProfileCrop extends View {
    static final class Selection {
        final Bitmap source;
        final boolean avatar;
        float x,y,zoom=1;
        Selection(Bitmap source,boolean avatar){
            this.source=source;this.avatar=avatar;
            x=source.getWidth()/2f;y=source.getHeight()/2f;
        }
    }
    private final Selection s;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF frame=new RectF();
    private final Matrix matrix=new Matrix();
    private final Path mask=new Path();
    private float span;
    private final SeekBar slider;
    private float base,lastX,lastY;
    private final float radius;
    private static final int MAX=400;

    ProfileCrop(MainActivity a,Selection selection,SeekBar seek){
        super(a);s=selection;slider=seek;radius=a.dp(16);
        setContentDescription(s.avatar?"头像裁切区域":"侧栏背景裁切区域");
        setBackground(a.rounded(Tone.SOFT,18));setClipToOutline(true);
        slider.setMax(MAX);slider.setContentDescription("图片缩放");
        slider.setProgress(Math.round((s.zoom-1)*100));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar v){}
            public void onStopTrackingTouch(SeekBar v){}
            public void onProgressChanged(SeekBar v,int value,boolean user){
                if(user)zoom(1+value/100f,frame.centerX(),frame.centerY());
            }
        });
    }
    private static float clamp(float f,float lo,float hi){return Math.max(lo,Math.min(f,hi));}
    private void zoom(float factor,float x,float y){
        if(base<=0)return;
        float next=clamp(factor,1,1+MAX/100f);
        float shift=(1/s.zoom-1/next)/base;
        s.x+=(x-frame.centerX())*shift;s.y+=(y-frame.centerY())*shift;s.zoom=next;
        slider.setProgress(Math.round((next-1)*100));align();
    }
    void reset(){
        s.zoom=1;s.x=s.source.getWidth()/2f;s.y=s.source.getHeight()/2f;
        slider.setProgress(0);align();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        float ratio=s.avatar?1:ProfileEditor.CARD_RATIO;
        float width=Math.min(w*.94f,h*.94f*ratio);
        frame.set((w-width)/2,(h-width/ratio)/2,(w+width)/2,(h+width/ratio)/2);
        base=Math.max(frame.width()/s.source.getWidth(),frame.height()/s.source.getHeight());
        mask.reset();mask.setFillType(Path.FillType.EVEN_ODD);
        mask.addRect(0,0,w,h,Path.Direction.CW);
        float r=s.avatar?width/2:radius;
        mask.addRoundRect(frame,r,r,Path.Direction.CW);align();
    }
    private void align(){
        if(base<=0)return;
        float k=base*s.zoom,dx=frame.width()/(2*k),dy=frame.height()/(2*k);
        s.x=clamp(s.x,dx,s.source.getWidth()-dx);
        s.y=clamp(s.y,dy,s.source.getHeight()-dy);
        matrix.setScale(k,k);matrix.postTranslate(frame.centerX()-s.x*k,frame.centerY()-s.y*k);
        invalidate();
    }
    @Override protected void onDraw(Canvas c){
        paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);
        c.drawBitmap(s.source,matrix,paint);
        paint.setColor(0xac08090c);c.drawPath(mask,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setColor(0xeeffffff);paint.setStrokeWidth(2);
        float r=s.avatar?frame.width()/2:radius;
        c.drawRoundRect(frame,r,r,paint);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(base<=0)return false;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN)getParent().requestDisallowInterceptTouchEvent(true);
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP){
            span=0;getParent().requestDisallowInterceptTouchEvent(false);return true;
        }
        // Tablet system pinch thresholds can exceed the crop frame. Track the two
        // contacts directly and rebase whenever a finger joins or leaves.
        int lifted=action==MotionEvent.ACTION_POINTER_UP?e.getActionIndex():-1;
        int first=lifted==0?1:0;
        float x=e.getX(first),y=e.getY(first),distance=0;
        if(e.getPointerCount()-(lifted>=0?1:0)>=2){
            int second=first+1;
            if(second==lifted)second++;
            float dx=e.getX(second)-x,dy=e.getY(second)-y;
            distance=(float)Math.hypot(dx,dy);
            x+=dx/2;y+=dy/2;
        }
        if(action==MotionEvent.ACTION_MOVE){
            s.x+=(lastX-x)/(s.zoom*base);s.y+=(lastY-y)/(s.zoom*base);
            if(span>=radius && distance>=radius)zoom(s.zoom*distance/span,x,y);
            else align();
        }
        lastX=x;lastY=y;span=distance;return true;
    }
    Bitmap result(){
        int width=s.avatar?384:1056,height=s.avatar?384:320;
        float k=base*s.zoom*width/frame.width();
        Matrix out=new Matrix();out.setScale(k,k);out.postTranslate(width/2f-s.x*k,height/2f-s.y*k);
        Bitmap b=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(b);canvas.drawColor(0xff222334);
        canvas.drawBitmap(s.source,out,new Paint(Paint.FILTER_BITMAP_FLAG|Paint.ANTI_ALIAS_FLAG));
        return b;
    }
    static Bitmap decode(Context c,Uri uri)throws IOException{
        if(Build.VERSION.SDK_INT>=28){
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(),uri),(decoder,info,source)->{
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                float ratio=1800f/Math.max(w,h);
                if(ratio<1)decoder.setTargetSize(Math.max(1,Math.round(w*ratio)),Math.max(1,Math.round(h*ratio)));
            });
        }
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=c.getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
        if(o.outWidth<1||o.outHeight<1)throw new IOException();
        o.inJustDecodeBounds=false;o.inSampleSize=1;
        while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1800)o.inSampleSize*=2;
        Bitmap img;
        try(InputStream in=c.getContentResolver().openInputStream(uri)){img=BitmapFactory.decodeStream(in,null,o);}
        if(img==null)throw new IOException();
        try(InputStream in=c.getContentResolver().openInputStream(uri)){
            ExifInterface exif=new ExifInterface(in);
            Matrix turn=new Matrix();
            switch(exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL)){
                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:turn.setScale(-1,1);break;
                case ExifInterface.ORIENTATION_FLIP_VERTICAL:turn.setScale(1,-1);break;
                case ExifInterface.ORIENTATION_ROTATE_180:turn.setRotate(180);break;
                case ExifInterface.ORIENTATION_ROTATE_90:turn.setRotate(90);break;
                case ExifInterface.ORIENTATION_ROTATE_270:turn.setRotate(-90);break;
                case ExifInterface.ORIENTATION_TRANSPOSE:turn.setRotate(90);turn.postScale(-1,1);break;
                case ExifInterface.ORIENTATION_TRANSVERSE:turn.setRotate(-90);turn.postScale(-1,1);break;
                default:return img;
            }
            return Bitmap.createBitmap(img,0,0,img.getWidth(),img.getHeight(),turn,true);
        }catch(IOException ignored){return img;}
    }
}
