package io.github.queqian1961.relaxer;

/** Measure media progression, not wall time spent waiting for a network response. */
final class ListeningSession {
    private int threshold,previous;
    private long heard;
    private boolean sought,counted;
    void reset(int percent){
        threshold=Math.min(100,Math.max(70,percent));
        heard=previous=0;sought=counted=false;
    }
    void start(int position){previous=position;}
    void seek(){sought=true;}
    boolean sample(int position,int duration,boolean completed){
        if(sought || counted || duration<=0)return false;
        if(position>previous)heard+=position-previous;
        previous=Math.max(previous,position);
        if(heard<(duration*(long)threshold+99)/100 &&
                !(completed && threshold==100 && heard>=duration-250))return false;
        counted=true;
        return true;
    }
}
