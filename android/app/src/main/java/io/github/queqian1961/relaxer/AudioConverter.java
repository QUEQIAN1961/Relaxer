package io.github.queqian1961.relaxer;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.nio.*;

/** Bounded streaming PCM pipeline. Never overwrites the source and never accepts encrypted samples. */
final class AudioConverter {
    private static final int EOS=MediaCodec.BUFFER_FLAG_END_OF_STREAM;
    private static final int TIMEOUT=10000;

    private static native long createMp3(int rate,int channels);
    private static native int encodeMp3(long handle,short[] pcm,int size,byte[] output);
    private static native void closeMp3(long handle);
    private static native long createFlac(String path,int rate,int channels);
    private static native boolean writeFlac(long handle,short[] pcm,int size);

    static void convert(Context c,Uri source,File output,boolean wav)throws IOException{
        convert(c,source,output,wav?"wav":"m4a");
    }
    static void convert(Context c,Uri source,File output,String formatName)throws IOException{
        MediaExtractor input=new MediaExtractor();
        MediaCodec decoder=null;
        try(Output sink=new Output(output,formatName)){
            input.setDataSource(c,source,null);
            MediaFormat format=null;
            for(int i=0;i<input.getTrackCount();i++){
                MediaFormat f=input.getTrackFormat(i);
                if(f.getString(MediaFormat.KEY_MIME).startsWith("audio/")){
                    format=f;input.selectTrack(i);break;
                }
            }
            if(format==null || input.getDrmInitData()!=null)throw new IOException("Unsupported source");
            decoder=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            format.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT);
            decoder.configure(format,null,null,0);decoder.start();
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            boolean end=false;
            int stalled=0;
            while(true){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                if(++stalled>1000)throw new IOException("Decoder stalled");
                if(!end){
                    int index=decoder.dequeueInputBuffer(TIMEOUT);
                    if(index>=0){
                        if(input.getSampleTime()>=0 && (input.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_ENCRYPTED)!=0)throw new IOException();
                        ByteBuffer buffer=decoder.getInputBuffer(index);buffer.clear();
                        int length=input.readSampleData(buffer,0);
                        end=length<0;
                        decoder.queueInputBuffer(index,0,Math.max(0,length),end?0:input.getSampleTime(),end?EOS:0);
                        if(!end)input.advance();
                        stalled=0;
                    }
                }
                int index=decoder.dequeueOutputBuffer(info,TIMEOUT);
                if(index<0)continue;
                if(info.size>0){
                    ByteBuffer data=decoder.getOutputBuffer(index);
                    data.position(info.offset);data.limit(info.offset+info.size);
                    sink.write(decoder.getOutputFormat(index),data);
                }
                decoder.releaseOutputBuffer(index,false);stalled=0;
                if((info.flags&EOS)!=0)break;
            }
            sink.finish();
        }finally{
            if(decoder!=null)decoder.release();
            input.release();
        }
    }
    private static final class Output implements Closeable {
        final File file;
        final boolean wav,mp3,flac;
        long handle;
        short[] samples;
        byte[] compressed;
        int channels,rate,track=-1;
        long bytes;
        RandomAccessFile pcm;
        MediaCodec encoder;
        MediaMuxer mux;
        Output(File out,String format){
            file=out;wav=format.equals("wav");mp3=format.equals("mp3");flac=format.equals("flac");
        }
        void encode(int count)throws IOException{
            if(flac){
                if(!writeFlac(handle,samples,count))throw new IOException("FLAC encoding failed");
            }else{
                int n=encodeMp3(handle,samples,count,compressed);
                if(n<0)throw new IOException("MP3 encoding failed");
                pcm.write(compressed,0,n);
            }
        }
        void init(int hz,int count)throws IOException{
            if(hz<=0 || count<1 || count>2)throw new IOException("Unsupported layout");
            channels=count;rate=hz;
            if(mp3||flac){
                System.loadLibrary("relaxermp3");
                samples=new short[8192];
                if(mp3){
                    compressed=new byte[18432];
                    pcm=new RandomAccessFile(file,"rw");pcm.setLength(0);
                    handle=createMp3(rate,channels);
                }else handle=createFlac(file.getPath(),rate,channels);
                if(handle==0)throw new IOException("Encoder unavailable");
                return;
            }
            if(wav){
                pcm=new RandomAccessFile(file,"rw");pcm.setLength(0);pcm.seek(44);return;
            }
            MediaFormat f=MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC,hz,count);
            f.setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            f.setInteger(MediaFormat.KEY_BIT_RATE,count==2?192000:96000);
            encoder=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
            encoder.configure(f,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);encoder.start();
            mux=new MediaMuxer(file.getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        }
        void write(MediaFormat f,ByteBuffer data)throws IOException{
            int hz=f.getInteger(MediaFormat.KEY_SAMPLE_RATE),n=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            if(rate==0)init(hz,n);
            if(rate!=hz || n!=channels || f.containsKey(MediaFormat.KEY_PCM_ENCODING)
                    && f.getInteger(MediaFormat.KEY_PCM_ENCODING)!=AudioFormat.ENCODING_PCM_16BIT)throw new IOException();
            if(mp3||flac){
                if(data.remaining()%(2*channels)!=0)throw new IOException("Incomplete PCM");
                ShortBuffer input=data.order(ByteOrder.nativeOrder()).asShortBuffer();
                while(input.hasRemaining()){
                    int count=Math.min(input.remaining(),samples.length);
                    input.get(samples,0,count);
                    encode(count);bytes+=2L*count;
                }
            }else if(wav){
                if(bytes+data.remaining()>0xffffffffL-36)throw new IOException();
                while(data.hasRemaining())bytes+=pcm.getChannel().write(data);
            }else while(data.hasRemaining())feed(data);
        }
        void feed(ByteBuffer data)throws IOException{
            for(int retry=0;retry<1000;retry++){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                drain(false);
                int index=encoder.dequeueInputBuffer(TIMEOUT);
                if(index<0)continue;
                int n=0;
                if(data!=null){
                    ByteBuffer in=encoder.getInputBuffer(index);in.clear();
                    n=Math.min(data.remaining(),in.remaining());n-=n%(2*channels);
                    if(n==0)throw new IOException();
                    int limit=data.limit();data.limit(data.position()+n);in.put(data);data.limit(limit);
                }
                encoder.queueInputBuffer(index,0,n,bytes*1000000L/(rate*channels*2L),data==null?EOS:0);
                bytes+=n;return;
            }
            throw new IOException("Encoder stalled");
        }
        void drain(boolean finalBlock)throws IOException{
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            int idle=0;
            while(true){
                int index=encoder.dequeueOutputBuffer(info,finalBlock?TIMEOUT:0);
                if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    track=mux.addTrack(encoder.getOutputFormat());mux.start();
                }else if(index>=0){
                    if(info.size>0 && (info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0)
                        mux.writeSampleData(track,encoder.getOutputBuffer(index),info);
                    encoder.releaseOutputBuffer(index,false);
                    if((info.flags&EOS)!=0)return;
                }else if(!finalBlock)return;
                else if(++idle>1000)throw new IOException("Encoder timeout");
            }
        }
        void finish()throws IOException{
            if(bytes==0)throw new IOException();
            if(mp3){encode(0);return;}
            if(flac){
                long fileHandle=handle;handle=0;
                if(!writeFlac(fileHandle,null,0))throw new IOException("FLAC finalization failed");
                return;
            }
            if(wav){
                ByteBuffer h=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
                h.putInt(0x46464952).putInt((int)bytes+36).putInt(0x45564157).putInt(0x20746d66);
                h.putInt(16).putShort((short)1).putShort((short)channels).putInt(rate).putInt(rate*channels*2);
                h.putShort((short)(2*channels)).putShort((short)16).putInt(0x61746164).putInt((int)bytes);
                pcm.seek(0);pcm.write(h.array());
            }else{feed(null);drain(true);mux.stop();}
        }
        public void close()throws IOException{
            if(handle!=0){
                if(mp3)closeMp3(handle);else writeFlac(handle,null,0);
                handle=0;
            }
            if(encoder!=null)encoder.release();
            if(mux!=null)mux.release();
            if(pcm!=null)pcm.close();
        }
    }
}
