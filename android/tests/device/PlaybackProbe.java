package io.github.queqian1961.relaxer.qaprobe;

import android.app.Instrumentation;
import android.content.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;

public final class PlaybackProbe extends Instrumentation {
    private Object service;
    private ClassLoader loader;
    private Context context;
    private final CountDownLatch blockStreams = new CountDownLatch(1);
    private ServiceConnection conn;

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }
    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            exercise();
            result.putString("result", "PASS actual PlayerService: local completion, mixed auto skip, stale callback rejection, manual failure and one refresh");
            finish(-1, result);
        } catch (Throwable e) {
            Throwable root = e.getCause() == null ? e : e.getCause();
            result.putString("result", "FAIL " + root);
            result.putString("trace", android.util.Log.getStackTraceString(root));
            finish(0, result);
        } finally {
            blockStreams.countDown();
            if (conn != null) context.unbindService(conn);
        }
    }

    private void exercise() throws Exception {
        context = getTargetContext();
        loader = context.getClassLoader();
        String pkg = context.getPackageName();
        Intent main = context.getPackageManager().getLaunchIntentForPackage(pkg);
        if (main == null) throw new AssertionError("Launch intent missing");
        startActivitySync(main);
        CountDownLatch bound = new CountDownLatch(1);
        IBinder[] binder = new IBinder[1];
        conn = new ServiceConnection() {
            public void onServiceConnected(ComponentName n, IBinder b) { binder[0] = b; bound.countDown(); }
            public void onServiceDisconnected(ComponentName n) {}
        };
        require(context.bindService(new Intent().setClassName(pkg, pkg + ".PlayerService"), conn,
                Context.BIND_AUTO_CREATE), "bind started");
        require(bound.await(10, TimeUnit.SECONDS), "service bound");
        service = method(binder[0].getClass(), "service").invoke(binder[0]);
        await(() -> (Boolean) field(service,"ready"), "service ready");
        Class<?> track = loader.loadClass(pkg + ".Track");
        long firstId = 8_999_900_001L, lastId = 8_999_900_002L;
        Object first = fixture(track, firstId, "QA short local", 920);
        Object last = fixture(track, lastId, "QA next local", 8400);
        Constructor<?> c = track.getDeclaredConstructor(long.class, String.class, String.class, String.class, long.class, String.class);
        c.setAccessible(true);
        Object missing = c.newInstance(991_888_111_222L, "QA unavailable online", "QA", "", 10000L, "");
        long middle = (Long) field(missing,"id");
        // Keep the test deterministic and offline. It injects the same unavailable result
        // that the online resolver delivers on the main looper; it does not exercise a real platform.
        ExecutorService streams = (ExecutorService) field(service, "playbackNet");
        CountDownLatch held = new CountDownLatch(2);
        for (int i = 0; i < 2; i++) streams.submit(() -> {
            held.countDown();
            try { blockStreams.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });
        require(held.await(4, TimeUnit.SECONDS), "resolver workers held");
        List<Long> list = Arrays.asList(firstId, middle, lastId);
        ui(() -> {
            put(field(service,"tracks"), firstId, first);
            put(field(service,"tracks"), lastId, last);
            put(field(service,"savedCloud"), middle, missing);
            method(service.getClass(),"play",List.class,long.class).invoke(service,list,firstId);
            return null;
        });
        await(() -> currentId() == firstId && (Boolean) field(service,"playing"), "first local actually plays");
        await(() -> currentId() == middle && (Boolean) field(service,"wantsPlay"), "local completion advances into online");
        Object stale = ui(() -> field(service,"player"));
        ui(() -> {
            method(service.getClass(),"onlineFailed",String.class).invoke(service,"QA test: unavailable");
            return null;
        });
        await(() -> currentId() == lastId && (Boolean) field(service,"playing"), "online failure skipped to the next local");
        ui(() -> {
            method(service.getClass(),"stream",android.media.MediaPlayer.class,track,String.class)
                    .invoke(service,stale,missing,null);
            require(currentId() == lastId && (Boolean) field(service,"playing"), "stale URL result ignored");
            method(service.getClass(),"play",List.class,long.class).invoke(service,list,middle);
            Object original = field(service,"player");
            method(service.getClass(),"recoverStream",track,String.class).invoke(service,missing,"QA test: expired");
            require(field(service,"player") != original && (Boolean) field(service,"wantsPlay"), "first error replaces player and retries");
            method(service.getClass(),"recoverStream",track,String.class).invoke(service,missing,"QA test: still unavailable");
            require(currentId() == middle && !(Boolean) field(service,"wantsPlay"), "second error stops without skipping a manual selection");
            return null;
        });
    }

    @SuppressWarnings("unchecked")
    private static void put(Object map,long id,Object item) { ((Map<Long,Object>) map).put(id,item); }
    private Object fixture(Class<?> track,long id,String title,int ms) throws Exception {
        File wav = File.createTempFile("relaxer-qa-", ".wav", context.getCacheDir());
        int samples = ms * 8;
        try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(wav)))) {
            o.writeBytes("RIFF"); o.writeInt(Integer.reverseBytes(36 + samples*2));
            o.writeBytes("WAVEfmt "); o.writeInt(Integer.reverseBytes(16));
            o.writeShort(Short.reverseBytes((short) 1)); o.writeShort(Short.reverseBytes((short) 1));
            o.writeInt(Integer.reverseBytes(8000)); o.writeInt(Integer.reverseBytes(16000));
            o.writeShort(Short.reverseBytes((short) 2)); o.writeShort(Short.reverseBytes((short) 16));
            o.writeBytes("data"); o.writeInt(Integer.reverseBytes(samples*2));
            for (int i=0;i<samples;i++) o.writeShort(0);
        }
        Constructor<?> c=track.getDeclaredConstructor(long.class, Uri.class, String.class, String.class,String.class,long.class,boolean.class,long.class,boolean.class);
        c.setAccessible(true);
        return c.newInstance(id,Uri.fromFile(wav),title,"QA","", (long)ms,false,0L,false);
    }
    private long currentId() throws Exception {
        Object t=method(service.getClass(),"current").invoke(service);
        return t==null?0:(Long)field(t,"id");
    }
    private void await(Callable<Boolean> check,String label) throws Exception {
        long until=android.os.SystemClock.elapsedRealtime()+17000;
        do {
            if (ui(check)) return;
            Thread.sleep(40);
        } while(android.os.SystemClock.elapsedRealtime()<until);
        throw new AssertionError(label);
    }
    private <T> T ui(Callable<T> c) throws Exception {
        FutureTask<T> f=new FutureTask<>(c);runOnMainSync(f);return f.get();
    }
    private static void require(boolean v,String s) {if(!v)throw new AssertionError(s);}
    private static Method method(Class<?> t,String name,Class<?>... args) throws Exception {
        Method m=t.getDeclaredMethod(name,args);m.setAccessible(true);return m;
    }
    private static Object field(Object o,String name) throws Exception {
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
}
