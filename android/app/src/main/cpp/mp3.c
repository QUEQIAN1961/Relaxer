#include <jni.h>
#include <stdint.h>
#include "lame.h"
#define API(n) Java_io_github_queqian1961_relaxer_AudioConverter_##n
JNIEXPORT jlong JNICALL API(createMp3)(JNIEnv *env,jclass type,jint rate,jint channels) {
    lame_t h=lame_init();
    if (!h) return 0;
    lame_set_in_samplerate(h,rate);
    lame_set_num_channels(h,channels);
    lame_set_mode(h,channels==1?MONO:JOINT_STEREO);
    lame_set_quality(h,3);
    lame_set_brate(h,channels==1?128:256);
    lame_set_bWriteVbrTag(h,0);
    if (lame_init_params(h)<0){lame_close(h);return 0;}
    return (jlong)(intptr_t)h;
}
JNIEXPORT jint JNICALL API(encodeMp3)(JNIEnv *env,jclass type,jlong handle,jshortArray samples,jint n,jbyteArray result) {
    lame_t h=(lame_t)(intptr_t)handle;
    int size=(*env)->GetArrayLength(env,result);
    jbyte *out=(*env)->GetByteArrayElements(env,result,NULL);
    if (!out) return -1;
    int len=-1;
    if (!n) len=lame_encode_flush(h,(unsigned char*)out,size);
    else if(n>0 && n<=(*env)->GetArrayLength(env,samples)){
        jshort *in=(*env)->GetShortArrayElements(env,samples,NULL);
        if(in){
            len=lame_get_num_channels(h)==1 ? lame_encode_buffer(h,in,in,n,(unsigned char*)out,size)
                : lame_encode_buffer_interleaved(h,in,n/2,(unsigned char*)out,size);
            (*env)->ReleaseShortArrayElements(env,samples,in,JNI_ABORT);
        }
    }
    (*env)->ReleaseByteArrayElements(env,result,out,0);
    return len;
}
JNIEXPORT void JNICALL API(closeMp3)(JNIEnv *env,jclass type,jlong handle){lame_close((lame_t)(intptr_t)handle);}

// libsndfile's public C ABI, supplied alongside FluidSynth for every Android ABI.
typedef struct { int64_t frames; int samplerate, channels, format, sections, seekable; } SF_INFO;
extern void *sf_open(const char *, int, SF_INFO *);
extern int64_t sf_write_short(void *, const short *, int64_t);
extern int sf_close(void *);
JNIEXPORT jlong JNICALL API(createFlac)(JNIEnv *env,jclass type,jstring path,jint rate,jint channels) {
    const char *name=(*env)->GetStringUTFChars(env,path,NULL);
    if(!name)return 0;
    SF_INFO info={.samplerate=rate,.channels=channels,.format=0x170000 | 0x0002}; // FLAC | PCM_16
    void *file=sf_open(name,0x20,&info);
    (*env)->ReleaseStringUTFChars(env,path,name);
    return (jlong)(intptr_t)file;
}
JNIEXPORT jboolean JNICALL API(writeFlac)(JNIEnv *env,jclass type,jlong handle,jshortArray samples,jint n) {
    if(!samples)return sf_close((void*)(intptr_t)handle)==0;
    if(n<=0 || n>(*env)->GetArrayLength(env,samples))return JNI_FALSE;
    jshort *in=(*env)->GetShortArrayElements(env,samples,NULL);
    if(!in)return JNI_FALSE;
    int64_t count=sf_write_short((void*)(intptr_t)handle,in,n);
    (*env)->ReleaseShortArrayElements(env,samples,in,JNI_ABORT);
    return count==n;
}
