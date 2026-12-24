package io.github.queqian1961.relaxer;

import android.content.Context;

final class Quality {
    static final class Source {
        final String url;
        final int level;
        int reportedLevel=-1,kbps;
        Source reported(int tier,int rate){
            reportedLevel=tier;kbps=rate;return this;
        }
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
    static final String[] LEVEL=AudioProfile.NET_LEVELS;
    static AudioProfile profile(MusicPlatform p){return AudioProfile.valueOf(p.name());}
    static int rate(android.content.SharedPreferences prefs,MusicPlatform p){
        return prefs.getInt("kbps."+p.name(),0);
    }
    static int target(android.content.SharedPreferences prefs,MusicPlatform p){
        AudioProfile profile=profile(p);
        int rate=rate(prefs,p);
        if(rate>0)return profile.match(rate);
        int manual=prefs.getInt("tier."+p.name(),-1);
        if(manual>=0 && manual<profile.titles.length)return manual;
        int legacy=prefs.getInt(p==MusicPlatform.BILIBILI?"videoAudioQuality":"audioQuality",-1);
        return legacy>=0 && legacy<4?profile.legacy[legacy]:profile.match(320);
    }
    static String label(MusicPlatform p,int n){
        AudioProfile profile=profile(p);
        if(n<0 || n>=profile.titles.length)return "";
        return UiText.t(profile.titles[n])+(n<profile.rates.length && p!=MusicPlatform.QISHUI?
                " · "+profile.rates[n]+" kbps":"");
    }
    static String netCodec(String level){
        return level.equals("lossless") || level.equals("hires") || level.equals("jymaster")?"flac":"mp3";
    }
    static final String[] VIDEO={"360P","480P","720P","720P 60帧","1080P","1080P+","1080P 60帧","4K","HDR","杜比视界","8K"};
    static final int[] QN={16,32,64,74,80,112,116,120,125,126,127};
    static int index(Context context,String key,int length,int fallback){
        int n=context.getSharedPreferences("sound",0).getInt(key,fallback);
        return n>=0 && n<length?n:fallback;
    }
    static int videoAudio(Context c){return target(c.getSharedPreferences("sound",0),MusicPlatform.BILIBILI);}
    static int target(Context c,Track t){return t.platform==null?0:target(c.getSharedPreferences("sound",0),t.platform);}
    static int lowerVideo(int quality){
        for(int i=QN.length-1;i>=0;i--)if(QN[i]<quality)return QN[i];
        return 0;
    }
    static int video(Context c){return QN[index(c,"videoQuality",QN.length,4)];}
}
