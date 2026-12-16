package io.github.queqian1961.relaxer;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

/** A single sweep over the full eligible cache-key set, without blocking the UI or catalog pool. */
final class PinnedCoverWarmup {
    static final int WORKERS=2;
    static final long SETTLE_MS=30_000L, STOP_MS=120_000L, ONLINE_RETRY_MS=15_000L;
    interface Store {
        boolean ready(String key);
        void load(String key);
    }
    static List<String> order(Iterable<String> visible,Iterable<String> remaining){
        LinkedHashSet<String> keys=new LinkedHashSet<>();
        for(String k:visible)if(k!=null&&!k.isEmpty())keys.add(k);
        for(String k:remaining)if(k!=null&&!k.isEmpty())keys.add(k);
        return new ArrayList<>(keys);
    }
    private final List<Future<?>> tasks=new ArrayList<>();
    private volatile boolean canceled;
    synchronized void start(ExecutorService executor,List<String> priority,int visibleCount,BooleanSupplier current,
                            BooleanSupplier online,Store store,Runnable finished){
        if(priority.isEmpty()){finished.run();return;}
        int front=Math.max(0,Math.min(priority.size(),visibleCount));
        // Reserve the first wave for visible misses: a fast worker can assist
        // others on the screen instead of racing ahead into off-screen rows.
        AtomicInteger cursor=new AtomicInteger(), frontLeft=new AtomicInteger(front);
        int n=Math.min(WORKERS,priority.size());
        AtomicInteger slots=new AtomicInteger(n);
        Runnable done=()->{if(slots.decrementAndGet()==0&&!canceled)finished.run();};
        for(int i=0;i<n;i++){
            try{
                tasks.add(executor.submit(()->{
                    try{
                        while(!canceled&&!Thread.currentThread().isInterrupted()&&current.getAsBoolean()){
                            int at=cursor.getAndIncrement();
                            if(at>=priority.size())break;
                            if(at>=front&&frontLeft.get()>0){
                                synchronized(frontLeft){
                                    while(frontLeft.get()>0&&!canceled&&!Thread.currentThread().isInterrupted()&&current.getAsBoolean())
                                        frontLeft.wait(60L);
                                }
                            }
                            if(canceled||Thread.currentThread().isInterrupted()||!current.getAsBoolean())break;
                            try{
                                String key=priority.get(at);
                                if(!store.ready(key)&&online.getAsBoolean())
                                    if(!canceled&&current.getAsBoolean())store.load(key);
                            }catch(RuntimeException unavailable){/* A single damaged cover is not a catalog failure. */}
                            finally{
                                if(at<front&&frontLeft.decrementAndGet()==0)
                                    synchronized(frontLeft){frontLeft.notifyAll();}
                            }
                        }
                    }catch(InterruptedException exit){Thread.currentThread().interrupt();}
                    finally{done.run();}
                }));
            }catch(RejectedExecutionException closing){done.run();}
        }
    }
    synchronized void cancel(){
        canceled=true;
        for(Future<?> task:tasks)task.cancel(true);
        tasks.clear();
    }
}

