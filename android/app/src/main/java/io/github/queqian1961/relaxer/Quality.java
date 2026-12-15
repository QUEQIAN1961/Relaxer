package io.github.queqian1961.relaxer;

import android.content.Context;

final class Quality {
    static final class Source {
        final String url;
        final int level;
        final boolean preview,downloadable;
        final long previewStartMs,previewDurationMs;
        Source(String url,int level){this(url,level,false,true);}
        Source(String url,int level,boolean preview,boolean downloadable){this(url,level,preview,downloadable,0,0);}
        Source(String url,int level,boolean preview,boolean downloadable,long start,long length){
            this.url=url;this.level=level;this.preview=preview;this.downloadable=downloadable && !preview;
            previewStartMs=preview?Math.max(0,start):0;
            previewDurationMs=preview?Math.max(0,length):0;
        }
        // Some preview files start at zero. Others include a leading portion before the permitted interval.
        int mediaStart(int fileMs){
            if(!preview || previewStartMs<=0 || previewDurationMs<=0 || fileMs<=previewDurationMs+800)return 0;
            return previewStartMs<fileMs && previewDurationMs<=fileMs-previewStartMs+800?(int)previewStartMs:0;
        }
        int mediaLength(int fileMs){
            int available=Math.max(0,fileMs-mediaStart(fileMs));
            return preview && previewDurationMs>0?(int)Math.min(available,previewDurationMs):available;
        }
        boolean clipped(long expected,long actual){
            return preview || actual>0 && expected-actual>Math.max(4000,expected/20);
        }
    }
    static int resumePosition(int original,int start,int duration){
        int relative=original-start;
        return relative>=0 && relative<duration?relative:0;
    }
    static final String[] VIDEO_AUDIO={"标准","高品质","极高","无损"};
    static final String[] AUDIO={"标准","极高","无损","Hi-Res"};
    static final String[] LEVEL={"standard","exhigh","lossless","hires"};
    static final String[] VIDEO={"360P","480P","720P","720P 60帧","1080P","1080P+","1080P 60帧","4K","HDR","杜比视界","8K"};
    static final int[] QN={16,32,64,74,80,112,116,120,125,126,127};
    static int index(Context context,String key,int length,int fallback){
        int n=context.getSharedPreferences("sound",0).getInt(key,fallback);
        return n>=0 && n<length?n:fallback;
    }
    static int audio(Context c){return index(c,"audioQuality",LEVEL.length,0);}
    static int videoAudio(Context c){return index(c,"videoAudioQuality",VIDEO_AUDIO.length,0);}
    static int target(Context c,Track t){return t.isBili()?videoAudio(c):audio(c);}
    static int lowerVideo(int quality){
        for(int i=QN.length-1;i>=0;i--)if(QN[i]<quality)return QN[i];
        return 0;
    }
    static int video(Context c){return QN[index(c,"videoQuality",QN.length,4)];}
}
