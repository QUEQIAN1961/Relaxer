package io.github.queqian1961.relaxer;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;

/** Renders away from the playback looper. Each request owns its own native synth. */
final class MidiRenderer {
    static { System.loadLibrary("relaxermidi"); }
    volatile boolean cancelled;
    private native int render(byte[] midi, String font, int target,
                              int reverb, int chorus, int polyphony, int speed);

    private static void copy(InputStream source, OutputStream sink, long limit) throws IOException {
        try(InputStream in=source; OutputStream out=sink) {
            if (in == null) throw new IOException();
            byte[] buffer=new byte[65536];
            int read;
            while((read=in.read(buffer))!=-1){
                limit-=read;
                if(limit<0 || Thread.currentThread().isInterrupted()) throw new IOException();
                out.write(buffer,0,read);
            }
        }
    }
    static synchronized void install(Context c, Uri uri, String name) throws IOException {
        File stage=File.createTempFile("bank-", ".sf2", c.getFilesDir());
        try {
            copy(c.getContentResolver().openInputStream(uri),new FileOutputStream(stage),256L*1024*1024);
            if(new MidiRenderer().render(null,stage.getPath(),-1,0,0,64,100)!=1)
                throw new IOException();
            if(!stage.renameTo(new File(c.getFilesDir(),"custom.sf2"))) throw new IOException();
            c.getSharedPreferences("sound",0).edit().putString("bankName",name).putBoolean("custom",true).apply();
        } finally {stage.delete();}
    }
    private static synchronized File bank(Context c,SharedPreferences settings) throws IOException {
        File custom=new File(c.getFilesDir(),"custom.sf2");
        if(settings.getBoolean("custom",false) && custom.isFile())return custom;
        File builtIn=new File(c.getFilesDir(),"GeneralUserGS-2.0.3.sf2");
        if(!builtIn.exists()){
            File stage=File.createTempFile("gs-", ".sf2",c.getFilesDir());
            try{
                copy(c.getAssets().open("GeneralUser-GS.sf2"),new FileOutputStream(stage),40L*1024*1024);
                if(!stage.renameTo(builtIn)) throw new IOException();
            }finally {stage.delete();}
        }
        return builtIn;
    }
    int synthesize(Context c, Uri uri, ParcelFileDescriptor target) throws IOException {
        if(c.getFilesDir().getUsableSpace()<64L*1024*1024)return -4;
        SharedPreferences prefs=c.getSharedPreferences("sound",0);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        copy(c.getContentResolver().openInputStream(uri),out,8L*1024*1024);
        if(cancelled)return -1;
        File font=bank(c,prefs);
        if(cancelled)return -1;
        return render(out.toByteArray(),font.getPath(),target.getFd(),
                prefs.getInt("reverb",70),prefs.getInt("chorus",60),
                prefs.getInt("voices",256),prefs.getInt("speed",100));
    }
}
