package io.github.queqian1961.relaxer;

import android.content.Context;

final class Quality {
    static final String[] AUDIO={"标准","极高","无损","Hi-Res"};
    static final String[] LEVEL={"standard","exhigh","lossless","hires"};
    static final String[] VIDEO={"360P","480P","720P","720P 60帧","1080P","1080P+","1080P 60帧","4K","HDR","杜比视界","8K"};
    static final int[] QN={16,32,64,74,80,112,116,120,125,126,127};
    static int index(Context context,String key,int length,int fallback){
        int n=context.getSharedPreferences("sound",0).getInt(key,fallback);
        return n>=0 && n<length?n:fallback;
    }
    static int audio(Context c){return index(c,"audioQuality",LEVEL.length,0);}
    static int video(Context c){return QN[index(c,"videoQuality",QN.length,4)];}
}
