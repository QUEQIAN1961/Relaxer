package io.github.queqian1961.relaxer;

import android.content.SharedPreferences;
import android.media.audiofx.*;
import android.os.Build;

/** Effects are attached only to Relaxer's current audio session. */
final class ToneControl {
    private AudioEffect effect;
    private int session;
    String status="播放时生效";
    static int[] gains(SharedPreferences p) {
        int[] g=new int[10];
        for(int i=0;i<g.length;i++)g[i]=p.getInt("gain"+i,0);
        return g;
    }
    void release(){
        if(effect!=null){ effect.release(); effect=null; }
        status="播放时生效";
    }
    void apply(int id, SharedPreferences p) {
        if(id==0 || id!=session){release();session=id;}
        if(!p.getBoolean("eq",false)){release();status="已关闭";return;}
        if(id==0){status="播放时生效";return;}
        int[] g=gains(p);
        int trim=p.getBoolean("headroom",true)?ToneCurve.headroom(g):0;
        if(Build.VERSION.SDK_INT>=28 && !(effect instanceof Equalizer)) {
            try {
                if(effect==null) effect=Modern.make(id);
                Modern.apply(effect,g,trim);
                status="10段均衡器已连接";
                return;
            } catch(RuntimeException | LinkageError ignored) {release();}
        }
        try {
            if(effect==null)effect=new Equalizer(0,id);
            Equalizer eq=(Equalizer)effect;
            short[] limits=eq.getBandLevelRange();
            for(short i=0;i<eq.getNumberOfBands();i++){
                eq.setBandLevel(i,ToneCurve.legacyLevel(g,trim,eq.getCenterFreq(i),limits));
            }
            if(eq.setEnabled(true)!=AudioEffect.SUCCESS || !eq.getEnabled())throw new IllegalStateException();
            status="系统"+eq.getNumberOfBands()+"段均衡器已连接";
        } catch(RuntimeException ignored) {release();status="当前设备不支持均衡器";}
    }
    private static final class Modern {
        static AudioEffect make(int session) {
            DynamicsProcessing.Config cfg=new DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,2,true,10,false,0,false,0,true).build();
            return new DynamicsProcessing(0,session,cfg);
        }
        static void apply(AudioEffect effect,int[] gains,int trim){
            DynamicsProcessing fx=(DynamicsProcessing)effect;
            fx.setInputGainAllChannelsTo(-trim);
            DynamicsProcessing.Eq eq=new DynamicsProcessing.Eq(true,true,10);
            for(int i=0;i<10;i++)eq.setBand(i,new DynamicsProcessing.EqBand(true,ToneCurve.cutoff(i),gains[i]));
            fx.setPreEqAllChannelsTo(eq);
            if(fx.setEnabled(true)!=AudioEffect.SUCCESS || !fx.getEnabled())throw new IllegalStateException();
        }
    }
}
