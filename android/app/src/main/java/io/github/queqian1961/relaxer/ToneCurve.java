package io.github.queqian1961.relaxer;

/** Octave bands in Hz. Android's legacy effect reports its centers in milliHertz. */
final class ToneCurve {
    static final String[] BANDS={"31","63","125","250","500","1k","2k","4k","8k","16k"};
    static final String[] NAMES={"平直","流行","人声","低音","摇滚","古典","夜间"};
    static final int[][] PRESETS={
        {0,0,0,0,0,0,0,0,0,0}, {2,3,2,0,-1,1,3,3,2,1},
        {-3,-2,-1,0,2,3,4,2,0,-1}, {5,6,4,2,0,0,0,0,0,0},
        {4,3,2,0,-1,0,2,3,4,3}, {2,1,0,0,-1,0,1,2,2,1},
        {-5,-3,-2,0,1,2,1,0,-2,-4}
    };
    static int headroom(int[] gains) {
        int peak=0;
        for(int gain:gains)peak=Math.max(peak,gain);
        return peak;
    }
    static float cutoff(int i) {
        return i==9?20000f:44.194f*(1<<i);
    }
    static short legacyLevel(int[] gains,int trim,int centerMilliHz,short[] limits){
        double octave=Math.log(Math.max(1,centerMilliHz)/31250.0)/Math.log(2);
        double index=Math.max(0,Math.min(9,octave));
        int lo=(int)index;
        double level=gains[lo]+(gains[Math.min(lo+1,9)]-gains[lo])*(index-lo);
        return (short)Math.max(limits[0],Math.min(limits[1],Math.round((level-trim)*100)));
    }
}
