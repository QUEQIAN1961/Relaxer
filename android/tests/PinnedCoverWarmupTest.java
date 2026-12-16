package io.github.queqian1961.relaxer;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class PinnedCoverWarmupTest {
    static void require(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try{
            List<String> visible=Arrays.asList("R4","R2","R4","");
            List<String> larger=new ArrayList<>();
            for(int i=0;i<32;i++)larger.add("R"+i);
            List<String> queue=PinnedCoverWarmup.order(visible,larger);
            require(queue.size()==32&&queue.get(0).equals("R4")&&queue.get(1).equals("R2"),"total and front");
            List<String> attempts=Collections.synchronizedList(new ArrayList<>());
            CountDownLatch front=new CountDownLatch(2), proceed=new CountDownLatch(1), done=new CountDownLatch(1);
            AtomicInteger current=new AtomicInteger(), max=new AtomicInteger();
            PinnedCoverWarmup cold=new PinnedCoverWarmup();
            cold.start(pool,queue,2,()->true,()->true,new PinnedCoverWarmup.Store(){
                public boolean ready(String s){return s.equals("R11");}
                public void load(String s){
                    int inFlight=current.incrementAndGet();max.accumulateAndGet(inFlight,Math::max);
                    attempts.add(s);
                    try{
                        if(s.equals("R4")||s.equals("R2")){front.countDown();proceed.await();}
                        else Thread.sleep(6);
                        if(s.equals("R6"))throw new IllegalStateException("damaged cover fixture");
                    }catch(InterruptedException e){Thread.currentThread().interrupt();}
                    finally{current.decrementAndGet();}
                }
            },done::countDown);
            require(front.await(3,TimeUnit.SECONDS),"starts visible covers");
            require(attempts.size()==2&&new HashSet<>(attempts).equals(new HashSet<>(Arrays.asList("R4","R2"))),"no offscreen jump");
            require(done.getCount()==1,"does not settle before visible results");
            proceed.countDown(); require(done.await(5,TimeUnit.SECONDS),"settles after all nonblocking work");
            require(attempts.size()==31&&new HashSet<>(attempts).size()==31&&attempts.contains("R31"),"all eligible key misses, once");
            require(max.get()==2,"bounded concurrency");
            List<String> offline=new ArrayList<>(),warm=new ArrayList<>();
            CountDownLatch coolDone=new CountDownLatch(2);
            new PinnedCoverWarmup().start(pool,queue,2,()->true,()->false,new PinnedCoverWarmup.Store(){
                public boolean ready(String s){return false;}
                public void load(String s){offline.add(s);}
            },coolDone::countDown);
            new PinnedCoverWarmup().start(pool,queue,2,()->true,()->true,new PinnedCoverWarmup.Store(){
                public boolean ready(String s){return true;}
                public void load(String s){warm.add(s);}
            },coolDone::countDown);
            require(coolDone.await(3,TimeUnit.SECONDS)&&offline.isEmpty()&&warm.isEmpty(),"warm/offline no extra fetch");
            CountDownLatch cancellation=new CountDownLatch(1),never=new CountDownLatch(1),stopDone=new CountDownLatch(1);
            PinnedCoverWarmup pending=new PinnedCoverWarmup();
            pending.start(pool,queue,2,()->true,()->true,new PinnedCoverWarmup.Store(){
                public boolean ready(String s){return false;}
                public void load(String s){
                    cancellation.countDown();try{never.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}
                }
            },stopDone::countDown);
            require(cancellation.await(3,TimeUnit.SECONDS),"work underway");
            pending.cancel();
            require(!stopDone.await(120,TimeUnit.MILLISECONDS),"left screen invalidates completion");
            System.out.println("PASS visible first, 31 misses including last and failed cover, 2-worker bound, warm/offline and cancellation");
        }finally{pool.shutdownNow();}
    }
}

