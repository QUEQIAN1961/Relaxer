#include <jni.h>
#include <fluidsynth.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#include <sys/statvfs.h>
#include <unistd.h>

// All Android ABIs are little-endian. The file is private and unlinked after opening.
static int header(FILE *out, uint32_t frames) {
    const uint32_t size = frames * 4;
    const uint32_t words[] = {0x46464952, 36 + size, 0x45564157, 0x20746d66, 16,
                              0x00020001, 44100, 44100*4, 0x00100004, 0x61746164, size};
    return fseek(out, 0, SEEK_SET) == 0 && fwrite(words, 1, sizeof(words), out) == sizeof(words);
}

JNIEXPORT jint JNICALL Java_io_github_queqian1961_relaxer_MidiRenderer_render(
        JNIEnv *env, jobject job, jbyteArray bytes, jstring bank, jint target,
        jint reverb, jint chorus, jint voices, jint speed) {
    fluid_settings_t *settings = new_fluid_settings();
    fluid_synth_t *synth = NULL;
    fluid_player_t *player = NULL;
    const char *font = NULL;
    jbyte *data = NULL;
    FILE *out = NULL;
    int result = -1;
    uint32_t frames = 0;
    const int block = 4096;
    short audio[8192];
    jfieldID cancelled = (*env)->GetFieldID(env, (*env)->GetObjectClass(env,job), "cancelled", "Z");
    if (!settings || !cancelled) goto done;
    fluid_settings_setstr(settings,"player.timing-source","sample");
    fluid_settings_setnum(settings,"synth.sample-rate",44100.0);
    fluid_settings_setint(settings,"synth.polyphony", voices);
    fluid_settings_setint(settings,"synth.reverb.active",reverb>0);
    fluid_settings_setnum(settings,"synth.reverb.level",reverb/100.0);
    fluid_settings_setint(settings,"synth.chorus.active",chorus>0);
    fluid_settings_setnum(settings,"synth.chorus.level",chorus/100.0);
    fluid_settings_setint(settings,"synth.lock-memory",0);
    synth = new_fluid_synth(settings);
    if (!synth) goto done;
    font = (*env)->GetStringUTFChars(env,bank,NULL);
    if (!font || fluid_synth_sfload(synth,font,1)<0) {result=-2;goto done;}
    if (!bytes) {result=1;goto done;} // Validate an imported bank before making it active.
    player = new_fluid_player(synth);
    if (!player) goto done;
    data = (*env)->GetByteArrayElements(env,bytes,NULL);
    if (!data || fluid_player_add_mem(player,data,(*env)->GetArrayLength(env,bytes))!=FLUID_OK) goto done;
    int fd=dup(target);
    if (fd<0) goto done;
    out=fdopen(fd,"wb");
    if (!out) {close(fd);goto done;}
    if (!header(out,0)) {result=-4;goto done;}
    if (fluid_player_play(player)!=FLUID_OK) goto done;
    if (fluid_player_set_tempo(player,FLUID_PLAYER_TEMPO_INTERNAL,speed/100.0)!=FLUID_OK) goto done;
    while (fluid_player_get_status(player)==FLUID_PLAYER_PLAYING) {
        if ((*env)->GetBooleanField(env,job,cancelled)) goto done;
        if (frames >= 44100u*1800u) {result=-3;goto done;}
        if ((frames % (block*256))==0) {
            struct statvfs space;
            if (fstatvfs(fd,&space)==0 && (uint64_t)space.f_bavail*space.f_frsize<32u*1024*1024) {
                result=-4;goto done;
            }
        }
        if (fluid_synth_write_s16(synth,block,audio,0,2,audio,1,2)!=FLUID_OK) goto done;
        if (fwrite(audio,4,block,out)!=block) {result=-4;goto done;}
        frames+=block;
    }
    if (frames>0 && fluid_player_get_total_ticks(player)>0 && header(out,frames) && fflush(out)==0)
        result=(int)(frames*1000LL/44100);
done:
    if (out) fclose(out);
    if (player) {fluid_player_stop(player);delete_fluid_player(player);}
    if (synth) delete_fluid_synth(synth);
    if (settings) delete_fluid_settings(settings);
    if (font) (*env)->ReleaseStringUTFChars(env,bank,font);
    if (data) (*env)->ReleaseByteArrayElements(env,bytes,data,JNI_ABORT);
    return result;
}
