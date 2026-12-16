package io.github.queqian1961.relaxer;

import android.content.Context;
import android.graphics.*;
import android.util.LruCache;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Process-wide decoded tiers plus a disposable, bounded artwork directory. */
final class CoverStore {
    static final int[] SIZES={64,96,256,512,1024,2048,4096,8192};
    static long limit(Context c){return SIZES[Quality.index(c,"cacheLimit",SIZES.length,4)]*1024L*1024;}
    static long diskSize(){return bytes;}
    private static final LruCache<String,Bitmap> MEMORY=new LruCache<String,Bitmap>(16*1024*1024){
        @Override protected int sizeOf(String key,Bitmap b){return b.getAllocationByteCount();}
    };
    private static final Object DISK=new Object();
    private static final Object[] locks=new Object[31];
    static {for(int i=0;i<locks.length;i++)locks[i]=new Object();}
    private static volatile int generation;
    private static volatile long bytes;
    private static long lastTrim;
    static int size(){return MEMORY.size()+(int)Math.min(Integer.MAX_VALUE/2,bytes);}
    static File directory(Context c){
        String path=c.getSharedPreferences("sound",0).getString("cacheLocation","");
        if(!path.isEmpty())for(File root:c.getExternalCacheDirs())
            if(root!=null && root.getPath().equals(path))return new File(root,"artwork-v1");
        return new File(c.getCacheDir(),"artwork-v1");
    }
    static void move(Context c,String location,java.util.concurrent.Executor worker){
        File old=directory(c);
        c.getSharedPreferences("sound",0).edit().putString("cacheLocation",location).apply();
        File target=directory(c);
        if(target.equals(old))return;
        ++generation;bytes=0;
        worker.execute(()->{
            synchronized(DISK){
                if(!old.equals(directory(c))){
                    File[] files=old.listFiles();
                    if(files!=null)for(File f:files)if(f.getName().matches("[a-f0-9]{64}[.]jpg"))f.delete();
                }
                trim(c);
            }
        });
    }
    private static String digest(String key){
        try{
            StringBuilder out=new StringBuilder();
            for(byte b:MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8))){
                out.append(Character.forDigit((b>>>4)&15,16)).append(Character.forDigit(b&15,16));
            }
            return out.toString();
        }catch(NoSuchAlgorithmException error){throw new AssertionError(error);}
    }
    static void trim(Context c){
        synchronized(DISK){
            File[] files=directory(c).listFiles();long total=0;
            if(files!=null){
                for(File f:files)total+=f.length();
                if(total>limit(c)){
                    Arrays.sort(files,Comparator.comparingLong(File::lastModified));
                    for(File f:files){
                        if(total<=limit(c)*9/10)break;
                        long n=f.length();if(f.delete())total-=n;
                    }
                }
            }
            bytes=total;lastTrim=android.os.SystemClock.elapsedRealtime();
        }
    }
    static void clear(Context c,java.util.concurrent.Executor worker){
        ++generation;MEMORY.evictAll();bytes=0;
        worker.execute(()->{
            synchronized(DISK){
                File[] files=directory(c).listFiles();
                if(files!=null)for(File file:files)file.delete();
                trim(c);
            }
        });
    }
    private static final LinkedHashMap<String,Long> PIN_MISSES=new LinkedHashMap<>();
    private static final long PIN_COOLDOWN=90000L;
    static boolean pinnedReady(Context c,String url) {
        if(url.isEmpty())return false;
        String key="256:"+url;
        if(MEMORY.get(key)!=null)return true;
        File local=new File(directory(c),digest(key)+".jpg");
        if(!local.isFile()||local.length()==0)return false;
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(local.getPath(),opts);
        return opts.outWidth>0&&opts.outHeight>0;
    }
    static void fillPinned(Context c,String url) {
        long now=android.os.SystemClock.elapsedRealtime();
        synchronized(PIN_MISSES){
            Long last=PIN_MISSES.get(url);
            if(last!=null&&now-last<PIN_COOLDOWN)return;
        }
        Bitmap ready=load(c,url,256);
        if(Thread.currentThread().isInterrupted())return;
        synchronized(PIN_MISSES){
            if(ready!=null)PIN_MISSES.remove(url);
            else PIN_MISSES.put(url,android.os.SystemClock.elapsedRealtime());
            while(PIN_MISSES.size()>1000)PIN_MISSES.remove(PIN_MISSES.keySet().iterator().next());
        }
    }
    static String key(Track t){return t.cloudId>0?t.artworkUrl:t.midi?"":"local:"+t.id+":"+t.uri;}
    static Bitmap peek(Track t){
        if(t==null)return null;
        String key=key(t);
        Bitmap large=MEMORY.get("768:"+key);
        return large!=null?large:MEMORY.get("256:"+key);
    }
    static Bitmap load(Context c,String url,int size){return read(c,url,null,size);}
    static Bitmap load(Context c,Track t,int size){return read(c,key(t),t,size);}
    private static Bitmap read(Context c,String source,Track t,int size){
        if(source.isEmpty())return null;
        int tier=size>256?768:256;
        String key=tier+":"+source;
        int revision=generation;
        synchronized(locks[Math.floorMod(key.hashCode(),locks.length)]){
            if(revision!=generation || Thread.currentThread().isInterrupted())return null;
            Bitmap image=MEMORY.get(key);
            if(image!=null)return image;
            File dir=directory(c),file=new File(dir,digest(key)+".jpg");
            if(file.isFile()){
                image=BitmapFactory.decodeFile(file.getPath());
                if(image!=null)file.setLastModified(System.currentTimeMillis());
            }
            if(image==null){
                image=t!=null && t.cloudId==0?MusicLibrary.cover(c,t.uri,tier):CloudMusic.image(source,tier);
                if(image==null || revision!=generation || Thread.currentThread().isInterrupted())return null;
                File temp=null;
                try{
                    if(dir.isDirectory() || dir.mkdirs()){
                        temp=File.createTempFile("cover-",".tmp",dir);
                        try(FileOutputStream stream=new FileOutputStream(temp)){
                            if(!image.compress(Bitmap.CompressFormat.JPEG,92,stream))throw new IOException();
                        }
                        synchronized(DISK){
                            if(revision==generation && temp.renameTo(file)){
                                bytes+=file.length();
                                if(bytes>limit(c) || android.os.SystemClock.elapsedRealtime()-lastTrim>60000)trim(c);
                            }
                        }
                    }
                }catch(IOException ignored){ /* Decoded artwork remains usable on a full disk. */ }
                finally{if(temp!=null)temp.delete();}
            }
            if(revision!=generation)return null;
            MEMORY.put(key,image);
            return image;
        }
    }
}
