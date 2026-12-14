package io.github.queqian1961.relaxer;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import android.view.Surface;
import java.io.IOException;
import java.nio.ByteBuffer;

/** Only the selected picture track is decoded. The service supplies the clock on the UI thread. */
final class LocalVideoDecoder {
    interface Listener {
        void size(double aspect);
        void unavailable();
    }
    private volatile int targetMs;
    private volatile boolean stopped;
    private volatile int outputMs=-1;
    private final Listener listener;
    LocalVideoDecoder(int initialMs,Listener listener){
        targetMs=initialMs;
        this.listener=listener;
    }
    void move(int ms){targetMs=ms;}
    int output(){return outputMs;}
    void stop(){stopped=true;}

    void run(Context context,Uri uri,Surface surface){
        MediaExtractor extractor=new MediaExtractor();
        MediaCodec codec=null;
        try{
            extractor.setDataSource(context,uri,null);
            for(int i=0;i<extractor.getTrackCount();i++){
                MediaFormat format=extractor.getTrackFormat(i);
                String mime=format.getString(MediaFormat.KEY_MIME);
                if(mime==null || !mime.startsWith("video/"))continue;
                extractor.selectTrack(i);
                int width=format.getInteger(MediaFormat.KEY_WIDTH),height=format.getInteger(MediaFormat.KEY_HEIGHT);
                int rotation=format.containsKey(MediaFormat.KEY_ROTATION)?format.getInteger(MediaFormat.KEY_ROTATION):0;
                if(width>0 && height>0)listener.size(rotation%180==0?(double)width/height:(double)height/width);
                if(stopped)return;
                codec=MediaCodec.createDecoderByType(mime);
                codec.configure(format,surface,null,0);
                codec.start();
                decode(extractor,codec);
                return;
            }
            throw new IOException("Missing video track");
        }catch(InterruptedException cancelled){
            Thread.currentThread().interrupt();
        }catch(IOException | RuntimeException failed){
            if(!stopped)listener.unavailable();
        }finally{
            if(codec!=null)codec.release();
            extractor.release();
            surface.release();
        }
    }
    private void decode(MediaExtractor extractor,MediaCodec codec)throws InterruptedException{
        MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
        boolean inputEnd=false,outputEnd=false;
        int lastTarget=targetMs;
        if(lastTarget>100)extractor.seekTo(lastTarget*1000L,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
        while(!stopped){
            int clock=targetMs;
            // Seek only on a clock discontinuity. While decoding a long GOP, discard old
            // frames without flushing, or the decoder may keep returning to the same keyframe.
            if(clock<lastTarget-150 || clock>lastTarget+700){
                codec.flush();
                extractor.seekTo(clock*1000L,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                inputEnd=outputEnd=false;
                outputMs=-1;
            }
            lastTarget=clock;
            if(outputEnd || outputMs>=0 && outputMs>=clock+10){Thread.sleep(12);continue;}
            if(!inputEnd){
                int input=codec.dequeueInputBuffer(2000);
                if(input>=0){
                    ByteBuffer data=codec.getInputBuffer(input);
                    int size=extractor.readSampleData(data,0);
                    if(size<0){
                        codec.queueInputBuffer(input,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        inputEnd=true;
                    }else{
                        codec.queueInputBuffer(input,0,size,extractor.getSampleTime(),0);
                        extractor.advance();
                    }
                }
            }
            int slot=codec.dequeueOutputBuffer(info,3000);
            if(slot<0)continue;
            outputEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
            int ms=(int)(info.presentationTimeUs/1000L);
            // Wait on the audio clock. A pause holds just one frame and keeps the decoder ready.
            while(!stopped && ms>targetMs+25 && targetMs>=lastTarget-150 && targetMs<=lastTarget+700)
                Thread.sleep(10);
            boolean render=!stopped && info.size>0 && ms>=targetMs-90 && ms<=targetMs+25;
            if(render)outputMs=ms;
            codec.releaseOutputBuffer(slot,render);
        }
    }
}
