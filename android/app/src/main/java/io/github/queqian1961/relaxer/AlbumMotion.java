package io.github.queqian1961.relaxer;

import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;

/** A small palette of feathered cover samples. No per-frame bitmap filtering. */
final class AlbumMotion {
    private final SharedPreferences prefs;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix=new Matrix();
    private final RadialGradient[][] layers=new RadialGradient[2][5];
    private int current;
    private long changed,previous;
    private float phase,energy;
    private volatile float level;
    private android.media.audiofx.Visualizer visualizer;
    private int session;
    // Never attach to session 0 (the device output mix).
    void listen(int id){
        if(session==id)return;
        if(visualizer!=null){
            try{visualizer.release();}catch(RuntimeException ignored){}
            visualizer=null;
        }
        session=id;level=0;
        if(id<=0)return;
        try{
            visualizer=new android.media.audiofx.Visualizer(id);
            visualizer.setCaptureSize(android.media.audiofx.Visualizer.getCaptureSizeRange()[0]);
            visualizer.setDataCaptureListener(new android.media.audiofx.Visualizer.OnDataCaptureListener(){
                public void onWaveFormDataCapture(android.media.audiofx.Visualizer source,byte[] wave,int rate){
                    if(wave==null || wave.length==0)return;
                    float sum=0;
                    for(byte value:wave){int n=(value&255)-128;sum+=n*n;}
                    level=Math.min(1f,(float)Math.sqrt(sum/wave.length)/48f);
                }
                public void onFftDataCapture(android.media.audiofx.Visualizer source,byte[] data,int rate){}
            },Math.min(15000,android.media.audiofx.Visualizer.getMaxCaptureRate()),true,false);
            visualizer.setEnabled(true);
        }catch(RuntimeException | LinkageError unavailable){
            if(visualizer!=null)visualizer.release();
            visualizer=null;
        }
    }
    AlbumMotion(SharedPreferences prefs){this.prefs=prefs;}
    void publish(Bitmap source,int fallback,int[] pigments){
        current^=1;changed=SystemClock.uptimeMillis();
        for(int i=0;i<5;i++){
            int color=source==null?fallback:source.getPixel((1+2*i)*source.getWidth()/10,(1+2*((3*i+1)%5))*source.getHeight()/10);
            float[] hsv=new float[3];Color.colorToHSV(color,hsv);
            hsv[0]=(hsv[0]+(source==null?i*21:0))%360;hsv[1]=Math.min(1,.15f+hsv[1]*1.3f);
            hsv[2]=Math.max(.46f,hsv[2]);color=Color.HSVToColor(hsv);
            if(pigments.length>0)color=pigments[i%pigments.length];
            layers[current][i]=new RadialGradient(0,0,1,new int[]{color,color&0xffffff},null,Shader.TileMode.CLAMP);
        }
    }
    private float pct(String key){return prefs.getInt(key,100)*.01f;}
    boolean draw(Canvas canvas,Rect area,boolean running,boolean dark){
        if(!prefs.getBoolean("dynamic",false)||layers[current][0]==null)return false;
        long now=SystemClock.uptimeMillis();
        float dt=Math.min(65,now-previous)*.001f;previous=now;
        if(running)phase+=dt*.23f*pct("flowSpeed")*(prefs.getBoolean("flowReverse",false)?-1:1);
        float blend=running?Math.min(1,(now-changed)*pct("flowResponse")/1600f):1;
        blend=blend*blend*(3-2*blend);
        if(layers[current^1][0]==null)blend=1;
        float light=pct("flowLight"),drift=pct("flowDrift"),zoom=.55f+.45f*pct("flowZoom"),breath=pct("flowBreath");
        int strength=prefs.getInt("flowIntensity",2);
        energy+=(level-energy)*Math.min(.92f,dt*9*pct("flowResponse"));
        float beat=energy*strength*.5f;
        float opacity=(dark?74:62)*light*(.35f+.32f*strength)*(1+.28f*beat);
        zoom*=1+.09f*beat;
        for(int pass=0;pass<2;pass++){
            float weight=pass==0?1-blend:blend;
            if(weight==0)continue;
            for(int i=0;i<5;i++){
                float t=phase*(1+i*.16f)+i*2.4f;
                float x=area.exactCenterX()+area.width()*(float)Math.cos(t)*.45f*drift;
                float y=area.exactCenterY()+area.height()*(float)Math.sin(t*1.3f)*.46f*drift;
                float wave=(float)Math.sin(t*2.6f)*.14f*breath;
                float radius=Math.max(area.width(),area.height())*(.68f+wave)*zoom;
                RadialGradient shader=layers[pass==0?current^1:current][i];
                matrix.setScale(radius,radius);matrix.postTranslate(x,y);shader.setLocalMatrix(matrix);
                paint.setShader(shader);paint.setAlpha(Math.min(160,(int)(opacity*weight*(1+wave))));
                canvas.drawRect(area,paint);
            }
        }
        canvas.drawColor(dark?0x46080b12:0x52ffffff);
        return running;
    }
}
