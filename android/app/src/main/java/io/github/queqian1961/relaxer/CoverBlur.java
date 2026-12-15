package io.github.queqian1961.relaxer;

import android.graphics.*;

/** A low-frequency background, computed once per cover off the UI thread on every Android version. */
final class CoverBlur {
    private static final int SIZE=192;
    static Bitmap create(Bitmap source){
        return create(source,SIZE,13);
    }
    static Bitmap playlist(Bitmap source){
        // Retain the width of landscape video covers for the shallow header crop.
        int h=Math.max(1,Math.min(SIZE,Math.round(SIZE*(float)source.getHeight()/source.getWidth())));
        return create(source,h,5);
    }
    private static Bitmap create(Bitmap source,int height,int radius){
        Bitmap image=Bitmap.createBitmap(SIZE,height,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);
        float scale=Math.max(SIZE/(float)source.getWidth(),height/(float)source.getHeight());
        float x=(SIZE-source.getWidth()*scale)/2,y=(height-source.getHeight()*scale)/2;
        canvas.drawBitmap(source,null,new RectF(x,y,SIZE-x,height-y),new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] pixels=new int[SIZE*height],buffer=new int[pixels.length];
        image.getPixels(pixels,0,SIZE,0,0,SIZE,height);
        // Three separable box convolutions approximate a Gaussian. Clamp at edges to avoid dark halos.
        for(int pass=0;pass<3;pass++){
            if(Thread.currentThread().isInterrupted())return null;
            blurAndTranspose(pixels,buffer,SIZE,height,radius);
            blurAndTranspose(buffer,pixels,height,SIZE,radius);
        }
        image.setPixels(pixels,0,SIZE,0,0,SIZE,height);
        return image;
    }
    private static void blurAndTranspose(int[] in,int[] out,int width,int height,int radius){
        int count=2*radius+1;
        for(int y=0;y<height;y++){
            int row=y*width,r=0,g=0,b=0;
            for(int x=-radius;x<width+radius;x++){
                int add=in[row+Math.min(width-1,Math.max(0,x))];
                r+=Color.red(add);g+=Color.green(add);b+=Color.blue(add);
                if(x<radius)continue;
                out[(x-radius)*height+y]=Color.rgb(r/count,g/count,b/count);
                int remove=in[row+Math.max(0,x-2*radius)];
                r-=Color.red(remove);g-=Color.green(remove);b-=Color.blue(remove);
            }
        }
    }
}
