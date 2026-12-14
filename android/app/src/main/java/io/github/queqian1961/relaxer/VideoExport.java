package io.github.queqian1961.relaxer;

import android.media.*;
import java.io.*;
import java.nio.ByteBuffer;

/** Interleave the authorized audio and picture streams without another video encode. */
final class VideoExport {
    private static MediaFormat select(MediaExtractor in,File source,String prefix)throws IOException{
        in.setDataSource(source.getAbsolutePath());
        if(in.getDrmInitData()!=null)throw new IOException("Protected stream");
        for(int i=0;i<in.getTrackCount();i++){
            MediaFormat format=in.getTrackFormat(i);
            if(format.getString(MediaFormat.KEY_MIME).startsWith(prefix)){
                in.selectTrack(i);
                return format;
            }
        }
        throw new IOException("Missing stream");
    }
    static void combine(File sound,File picture,File target)throws IOException{
        MediaExtractor audio=new MediaExtractor(),video=new MediaExtractor();
        MediaMuxer mux=null;
        try{
            MediaFormat a=select(audio,sound,"audio/"),v=select(video,picture,"video/");
            mux=new MediaMuxer(target.getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int ai=mux.addTrack(a),vi=mux.addTrack(v);mux.start();
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            ByteBuffer buffer=ByteBuffer.allocateDirect(8*1024*1024);
            long startA=audio.getSampleTime(),startV=video.getSampleTime();
            if(startA<0 || startV<0)throw new EOFException();
            long endA=0,endV=0;
            while(audio.getSampleTime()>=0 || video.getSampleTime()>=0){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                boolean sonic=video.getSampleTime()<0 || audio.getSampleTime()>=0
                        && audio.getSampleTime()-startA<=video.getSampleTime()-startV;
                MediaExtractor in=sonic?audio:video;
                long time=Math.max(0,in.getSampleTime()-(sonic?startA:startV));
                if(sonic)endA=Math.max(endA,time);else endV=Math.max(endV,time);
                int flags=in.getSampleFlags();
                if((flags&MediaExtractor.SAMPLE_FLAG_ENCRYPTED)!=0)throw new IOException("Protected sample");
                buffer.clear();
                int size=in.readSampleData(buffer,0);
                if(size<=0)throw new EOFException();
                info.set(0,size,time,(flags&MediaExtractor.SAMPLE_FLAG_SYNC)!=0?MediaCodec.BUFFER_FLAG_KEY_FRAME:0);
                mux.writeSampleData(sonic?ai:vi,buffer,info);
                in.advance();
            }
            if(Math.abs(endA-endV)>2000000)throw new IOException("Mismatched audio and video lengths");
            mux.stop();
        }finally{
            audio.release();video.release();
            if(mux!=null)mux.release();
        }
    }
}
