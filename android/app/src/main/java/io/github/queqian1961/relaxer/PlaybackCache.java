package io.github.queqian1961.relaxer;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaDataSource;
import android.os.SystemClock;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

/** Private, disposable audio cache. Never persist stream addresses or publish partial files. */
final class PlaybackCache {
    static final int[] SIZES={128,256,512,1024,2048,4096};
    private static final long MB=1024L*1024, WEEK=7L*86400000;
    private static final ExecutorService disk=Executors.newSingleThreadExecutor();
    private static final Object LOCK=new Object();
    private static final Set<File> active=new HashSet<>();
    private static volatile long bytes;
    private static volatile int generation;
    static long size(){return bytes;}
    static long limit(Context c){return SIZES[Quality.index(c,"playbackLimit",SIZES.length,2)]*MB;}
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("sound",0);}
    static boolean enabled(Context c){return prefs(c).getBoolean("playbackCache",true);}
    private static File directory(Context c){return new File(c.getCacheDir(),"playback-v1");}
    private static String key(Track t,int quality){
        MusicAccount user=MusicAccount.current(t.platform);
        if(user==null && MusicAccount.saved(t.platform))return null;
        // KuGou's recording hash is stable across charts, search and share pages.
        String media=t.platform==MusicPlatform.KUGOU?"":t.mediaMid;
        String identity=(user==null?"guest":user.uid)+"|"+t.id+"|"+t.mid+"|"+media+"|tier2:"+quality;
        try{
            StringBuilder out=new StringBuilder(t.platform.name()).append('-');
            for(byte b:MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8)))
                out.append(Character.forDigit((b>>>4)&15,16)).append(Character.forDigit(b&15,16));
            return out.toString();
        }catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static boolean valid(File f){
        String[] parts=f.getName().split("[.]");
        if(parts.length!=4 || !"audio".equals(parts[3]))return false;
        try{
            long age=System.currentTimeMillis()-Long.parseLong(parts[1]);
            return age>=0 && age<WEEK && f.length()>0 && f.length()==Long.parseLong(parts[2]);
        }catch(NumberFormatException bad){return false;}
    }
    static boolean available(Context c,Track t){
        return find(c,t,Quality.target(c,t),false)!=null;
    }
    static File find(Context c,Track t,int quality){
        return find(c,t,quality,true);
    }
    private static File find(Context c,Track t,int quality,boolean touch){
        if(!enabled(c) || t.cloudId==0)return null;
        String id=key(t,quality);
        if(id==null)return null;
        synchronized(LOCK){
            File[] found=directory(c).listFiles((dir,name)->name.startsWith(id+".") && name.endsWith(".audio"));
            if(found!=null)for(File f:found){
                if(valid(f)){if(touch)f.setLastModified(System.currentTimeMillis());return f;}
                f.delete();
            }
        }
        return null;
    }
    static void trim(Context context){
        Context c=context.getApplicationContext();
        disk.execute(()->sweep(c,null));
    }
    static void clear(Context context,MusicPlatform platform){
        Context c=context.getApplicationContext();
        synchronized(LOCK){generation++;}
        disk.execute(()->sweep(c,platform==null?"":platform.name()+"-"));
    }
    private static void sweep(Context c,String purge){
        synchronized(LOCK){
            File[] files=directory(c).listFiles();
            long total=0;
            if(files!=null){
                Arrays.sort(files,Comparator.comparingLong(File::lastModified).reversed());
                for(File file:files){
                    if(active.contains(file))continue;
                    if(purge!=null && file.getName().startsWith(purge) || !valid(file) || total+file.length()>limit(c)){
                        if(file.delete())continue;
                    }
                    total+=file.length();
                }
            }
            bytes=total;
        }
    }

    // For range-capable servers one reader feeds both MediaPlayer and the cache.
    // Unsupported responses / low disk space leave the system's network player in charge.
    static Stream open(Context c,Track t,Quality.Source source){
        if(source.preview || !enabled(c) || !CloudMusic.validSource(t,source.url))return null;
        int ticket=generation;
        // A lower server response must never satisfy a higher-quality cache lookup.
        if((t.platform==MusicPlatform.QQ || t.platform==MusicPlatform.NETEASE) && source.reportedLevel<0)return null;
        String id=key(t,source.level);
        if(id==null)return null;
        HttpsURLConnection conn=null;
        try{
            conn=connect(t,source.url,0);
            if(conn.getResponseCode()!=206)return null;
            long length=conn.getContentLengthLong();
            if(length<=0 || length>Math.min(limit(c),128*MB) || length+96*MB>c.getCacheDir().getUsableSpace()
                    || !range(conn,0,length))return null;
            String control=conn.getHeaderField("Cache-Control");
            if(control!=null && control.toLowerCase(Locale.ROOT).contains("no-store"))return null;
            synchronized(LOCK){
                if(ticket!=generation || !enabled(c))return null;
                File dir=directory(c);
                if(!dir.isDirectory() && !dir.mkdirs())return null;
                File temp=File.createTempFile("pending-",".part",dir);
                try{
                    Stream stream=new Stream(c.getApplicationContext(),t,source.url,id,source.level,temp,(int)length,ticket);
                    active.add(temp);
                    stream.start(conn);conn=null;
                    return stream;
                }finally{if(conn!=null){active.remove(temp);temp.delete();}}
            }
        }catch(IOException | RuntimeException unavailable){return null;}
        finally{if(conn!=null)conn.disconnect();}
    }
    private static HttpsURLConnection connect(Track t,String url,int offset)throws IOException{
        HttpsURLConnection conn=(HttpsURLConnection)new URL(url).openConnection();
        conn.setInstanceFollowRedirects(false);conn.setUseCaches(false);
        conn.setConnectTimeout(4500);conn.setReadTimeout(6500);
        for(Map.Entry<String,String> pair:CloudMusic.headers(t).entrySet())conn.setRequestProperty(pair.getKey(),pair.getValue());
        conn.setRequestProperty("Accept-Encoding","identity");
        conn.setRequestProperty("Range","bytes="+offset+"-");
        return conn;
    }
    private static boolean range(HttpsURLConnection conn,int start,long total)throws IOException{
        return conn.getResponseCode()==206 && ("bytes "+start+"-"+(total-1)+"/"+total).equals(conn.getHeaderField("Content-Range"));
    }

    static final class Stream extends MediaDataSource {
        private static final int BLOCK=64*1024;
        private final Context c;
        private final Track track;
        private final String url,id;
        private final int target,length,ticket,blocks;
        private final File temp;
        private final RandomAccessFile data;
        private final BitSet ready=new BitSet();
        private boolean closed,failed,complete,approved,publishing;
        private int wanted;
        Stream(Context c,Track track,String url,String id,int target,File temp,int length,int ticket)throws IOException{
            this.c=c;this.track=track;this.url=url;this.id=id;this.target=target;
            this.temp=temp;this.length=length;this.ticket=ticket;blocks=(length+BLOCK-1)/BLOCK;
            data=new RandomAccessFile(temp,"rw");
        }
        @Override public long getSize(){return length;}
        @Override public synchronized int readAt(long pos,byte[] buffer,int off,int size)throws IOException{
            if(pos<0 || pos>=length || closed)return -1;
            if(size==0)return 0;
            int block=(int)pos/BLOCK;
            long until=SystemClock.elapsedRealtime()+8500;
            while(!ready.get(block)){
                if(closed)return -1;
                long remaining=until-SystemClock.elapsedRealtime();
                if(failed || remaining<=0)throw new IOException("Audio stream stalled");
                wanted=block;
                try{wait(remaining);}catch(InterruptedException cancelled){
                    Thread.currentThread().interrupt();throw new InterruptedIOException();
                }
            }
            int n=Math.min(size,Math.min(length,ready.nextClearBit(block)*BLOCK)-(int)pos);
            data.seek(pos);data.readFully(buffer,off,n);
            return n;
        }
        private void start(HttpsURLConnection initial){
            Thread thread=new Thread(()->fill(initial),"Relaxer-audio-stream");
            thread.setDaemon(true);thread.start();
        }
        private void fill(HttpsURLConnection conn){
            InputStream in=null;
            try{
                byte[] chunk=new byte[BLOCK];
                int block=0;
                while(true){
                    int next;
                    synchronized(this){
                        if(closed)return;
                        next=ready.nextClearBit(block);
                        if(!ready.get(wanted) && (wanted<next || wanted-next>4))next=wanted;
                        if(next>=blocks)next=ready.nextClearBit(0);
                        if(next>=blocks){complete=true;publish();return;}
                    }
                    if(next!=block){
                        conn.disconnect();in=null;
                        block=next;
                        conn=connect(track,url,block*BLOCK);
                        if(!range(conn,block*BLOCK,length))throw new IOException("Invalid audio range");
                    }
                    if(in==null)in=conn.getInputStream();
                    int n=Math.min(BLOCK,length-block*BLOCK);
                    for(int got=0;got<n;){
                        int count=in.read(chunk,got,n-got);
                        if(count<0)throw new EOFException();
                        got+=count;
                    }
                    synchronized(this){
                        if(closed)return;
                        data.seek((long)block*BLOCK);data.write(chunk,0,n);
                        ready.set(block++);notifyAll();
                    }
                }
            }catch(IOException | RuntimeException error){
                synchronized(this){failed=true;notifyAll();}
            }finally{conn.disconnect();}
        }
        synchronized void prepared(int duration){
            approved=duration>0 && (track.duration<=0 || Math.abs(track.duration-duration)<=Math.max(4000,track.duration/20));
            publish();
        }
        private void publish(){
            if(!complete || !approved || publishing || closed)return;
            publishing=true;
            disk.execute(()->{
                boolean keep=enabled(c) && id.equals(key(track,target));
                synchronized(LOCK){
                    active.remove(temp);
                    File file=new File(temp.getParentFile(),id+"."+System.currentTimeMillis()+"."+length+".audio");
                    if(!keep || generation!=ticket || !temp.renameTo(file))temp.delete();
                }
                sweep(c,null);
            });
        }
        @Override public synchronized void close(){
            if(closed)return;
            closed=true;notifyAll();
            try{data.close();}catch(IOException ignored){}
            if(!publishing)disk.execute(()->{synchronized(LOCK){active.remove(temp);temp.delete();}});
        }
    }
}
