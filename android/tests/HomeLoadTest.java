package io.github.queqian1961.relaxer;

public final class HomeLoadTest {
    public static void main(String[] args){
        HomeLoad daily=new HomeLoad(),mix=new HomeLoad(),lists=new HomeLoad();
        long now=0;
        assert daily.begin(now) && lists.begin(now);
        assert !daily.begin(now) && !lists.begin(now);
        lists.success();
        for(int delay:new int[]{1500,3000,6000}){
            daily.failure(now,true);
            if(now==0){assert mix.begin(now);mix.success();}
            assert daily.pending() && !daily.begin(now+delay-1);
            now+=delay;
            assert daily.begin(now) && !mix.begin(now) && !lists.begin(now);
            daily.reconnect();
            assert !daily.begin(now);
        }
        daily.failure(now,true);
        assert !daily.pending() && !daily.begin(now+60000);
        daily.reconnect();mix.reconnect();lists.reconnect();
        assert daily.begin(now) && !mix.begin(now) && !lists.begin(now);
        daily.failure(now,false);daily.reconnect();
        assert !daily.pending() && !daily.begin(now+60000);
        daily.reset();assert daily.begin(now);
        daily.success();daily.reconnect();
        assert !daily.pending() && !daily.failed && !daily.loading;
        System.out.println("PASS HomeLoadTest: retry deadlines, exhaustion, reconnect, permanent error and reset");
    }
}
