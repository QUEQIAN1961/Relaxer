package io.github.queqian1961.relaxer;

import android.graphics.*;

/** A low-frequency background, computed once per cover off the UI thread on every Android version. */
final class CoverBlur {
    private static final int SIZE=192, RADIUS=13;
    static Bitmap create(Bitmap source){
        Bitmap image=Bitmap.createBitmap(SIZE,SIZE,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);
        float scale=SIZE/(float)Math.min(source.getWidth(),source.getHeight());
        float x=(SIZE-source.getWidth()*scale)/2,y=(SIZE-source.getHeight()*scale)/2;
        canvas.drawBitmap(source,null,new RectF(x,y,SIZE-x,SIZE-y),new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] pixels=new int[SIZE*SIZE],buffer=new int[pixels.length];
        image.getPixels(pixels,0,SIZE,0,0,SIZE,SIZE);
        // Three separable box convolutions approximate a Gaussian. Clamp at edges to avoid dark halos.
        for(int pass=0;pass<3;pass++){
            if(Thread.currentThread().isInterrupted())return null;
            blurAndTranspose(pixels,buffer);
            blurAndTranspose(buffer,pixels);
        }
        image.setPixels(pixels,0,SIZE,0,0,SIZE,SIZE);
        return image;
    }
    private static void blurAndTranspose(int[] in,int[] out){
        int count=2*RADIUS+1;
        for(int y=0;y<SIZE;y++){
            int row=y*SIZE,r=0,g=0,b=0;
            for(int x=-RADIUS;x<SIZE+RADIUS;x++){
                int add=in[row+Math.min(SIZE-1,Math.max(0,x))];
                r+=Color.red(add);g+=Color.green(add);b+=Color.blue(add);
                if(x<RADIUS)continue;
                out[(x-RADIUS)*SIZE+y]=Color.rgb(r/count,g/count,b/count);
                int remove=in[row+Math.max(0,x-2*RADIUS)];
                r-=Color.red(remove);g-=Color.green(remove);b-=Color.blue(remove);
            }
        }
    }
}
