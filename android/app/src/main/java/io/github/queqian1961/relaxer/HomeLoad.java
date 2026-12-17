package io.github.queqian1961.relaxer;

/** One independent home request. Times use elapsedRealtime, never wall time. */
final class HomeLoad {
    private static final long STOP=Long.MAX_VALUE;
    private long due;
    private int retries;
    private boolean retryable;
    boolean loading,failed;

    boolean ready(long now){return !loading && due<=now;}
    boolean pending(){return loading || due!=STOP;}
    boolean begin(long now){
        if(!ready(now))return false;
        due=STOP;loading=true;
        return true;
    }
    void success(){
        due=STOP;retries=0;loading=failed=retryable=false;
    }
    void failure(long now,boolean temporary){
        loading=false;failed=true;retryable=temporary;
        due=temporary && retries<3?now+(1500L<<retries++):STOP;
    }
    void reconnect(){
        if(!loading && retryable)reset();
    }
    void reset(){
        success();due=0;
    }
}
