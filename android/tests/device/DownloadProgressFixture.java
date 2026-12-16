package io.github.queqian1961.relaxer;

import java.io.*;
import java.util.*;

/** Exact bytes and reported length, exercised without a network request or provider account. */
final class DownloadProgressFixture{
    static void verify()throws Exception{
        byte[] payload=new byte[150009];
        new Random(42).nextBytes(payload);
        verifyLength(payload,payload.length);
        verifyLength(payload,-1L);
        try{
            MusicFiles.copyMeasured(new ByteArrayInputStream(payload),new ByteArrayOutputStream(),
                    payload.length-1,payload.length,null);
            throw new AssertionError("size cap not enforced");
        }catch(IOException expected){}
        Thread.currentThread().interrupt();
        try{
            MusicFiles.copyMeasured(new ByteArrayInputStream(payload),new ByteArrayOutputStream(),
                    payload.length,payload.length,null);
            throw new AssertionError("canceled copy was allowed");
        }catch(InterruptedIOException expected){}finally{Thread.interrupted();}
    }
    private static void verifyLength(byte[] payload,long expected)throws Exception{
        ByteArrayOutputStream output=new ByteArrayOutputStream();
        List<Long> seen=new ArrayList<>();
        long actual=MusicFiles.copyMeasured(new ByteArrayInputStream(payload),output,payload.length,
                expected,(received,total,verifying)->{
                    if(verifying||total!=expected||received!=output.size())throw new AssertionError("unmeasured progress");
                    if(!seen.isEmpty()&&received<seen.get(seen.size()-1))throw new AssertionError("progress regressed");
                    seen.add(received);
                });
        if(actual!=payload.length||!Arrays.equals(payload,output.toByteArray())||
                seen.size()<3||seen.get(0)!=0L||seen.get(1)<=0L||seen.get(1)>=actual||
                seen.get(seen.size()-1)!=actual)throw new AssertionError("missing measured transfer phases");
    }
}
