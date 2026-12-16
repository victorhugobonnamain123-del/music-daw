#include <jni.h>
#include "AudioEngine.h"
#include <android/log.h>

#define LOG_TAG "MusicDAW_JNI"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

using namespace musicdaw;

// Helper para converter jlong para pointer
inline AudioEngine* getEngine(jlong handle) {
    return reinterpret_cast<AudioEngine*>(handle);
}

extern "C" {

// ============ Lifecycle ============

JNIEXPORT jlong JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeCreate(JNIEnv* env, jobject thiz) {
    auto* engine = new AudioEngine();
    return reinterpret_cast<jlong>(engine);
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeDestroy(JNIEnv* env, jobject thiz, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    if (engine) {
        delete engine;
    }
}

JNIEXPORT jboolean JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeInitialize(JNIEnv* env, jobject thiz, jlong handle, jint sampleRate, jint framesPerCallback) {
    AudioEngine* engine = getEngine(handle);
    if (!engine) return JNI_FALSE;
    return engine->initialize(sampleRate, framesPerCallback) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeShutdown(JNIEnv* env, jobject thiz, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->shutdown();
}

JNIEXPORT jboolean JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeIsRunning(JNIEnv* env, jobject thiz, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    return engine && engine->isRunning() ? JNI_TRUE : JNI_FALSE;
}

// ============ Transport ============

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativePlay(JNIEnv* env, jobject thiz, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->play();
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativePause(JNIEnv* env, jobject thiz, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->pause();
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeStop(JNIEnv* env, jobject thiz, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->stop();
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeSetPlayhead(JNIEnv* env, jobject thiz, jlong handle, jlong framePosition) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setPlayhead(framePosition);
}

JNIEXPORT jlong JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeGetPlayhead(JNIEnv* env, jobject thiz, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    return engine ? engine->getPlayhead() : 0;
}

JNIEXPORT jdouble JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeGetCurrentTimeSeconds(JNIEnv* env, jobject thiz, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    return engine ? engine->getCurrentTimeSeconds() : 0.0;
}

// ============ Track Management ============

JNIEXPORT jint JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeAddAudioTrack(JNIEnv* env, jobject thiz, jlong handle, jstring name) {
    AudioEngine* engine = getEngine(handle);
    if (!engine) return -1;

    const char* nameStr = env->GetStringUTFChars(name, nullptr);
    int32_t id = engine->addAudioTrack(nameStr);
    env->ReleaseStringUTFChars(name, nameStr);
    return id;
}

JNIEXPORT jint JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeAddMidiTrack(JNIEnv* env, jobject thiz, jlong handle, jstring name) {
    AudioEngine* engine = getEngine(handle);
    if (!engine) return -1;

    const char* nameStr = env->GetStringUTFChars(name, nullptr);
    int32_t id = engine->addMidiTrack(nameStr);
    env->ReleaseStringUTFChars(name, nameStr);
    return id;
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeRemoveTrack(JNIEnv* env, jobject thiz, jlong handle, jint trackId) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->removeTrack(trackId);
}

// ============ Audio Track Operations ============

JNIEXPORT jboolean JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeLoadAudioToTrack(JNIEnv* env, jobject thiz, jlong handle, jint trackId, jfloatArray data, jlong frames, jint channels, jint sampleRate) {
    AudioEngine* engine = getEngine(handle);
    if (!engine) return JNI_FALSE;

    jfloat* dataPtr = env->GetFloatArrayElements(data, nullptr);
    jsize len = env->GetArrayLength(data);

    bool result = engine->loadAudioToTrack(trackId, dataPtr, frames, channels, sampleRate);

    env->ReleaseFloatArrayElements(data, dataPtr, JNI_ABORT);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeStartRecording(JNIEnv* env, jobject thiz, jlong handle, jint trackId, jboolean overdub) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->startRecording(trackId, overdub);
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeStopRecording(JNIEnv* env, jobject thiz, jlong handle, jint trackId) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->stopRecording(trackId);
}

// ============ Mixer ============

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeSetTrackVolume(JNIEnv* env, jobject thiz, jlong handle, jint trackId, jfloat volume) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setTrackVolume(trackId, volume);
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeSetTrackPan(JNIEnv* env, jobject thiz, jlong handle, jint trackId, jfloat pan) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setTrackPan(trackId, pan);
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeSetTrackMute(JNIEnv* env, jobject thiz, jlong handle, jint trackId, jboolean muted) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setTrackMute(trackId, muted);
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeSetTrackSolo(JNIEnv* env, jobject thiz, jlong handle, jint trackId, jboolean soloed) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setTrackSolo(trackId, soloed);
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeSetTrackArm(JNIEnv* env, jobject thiz, jlong handle, jint trackId, jboolean armed) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setTrackArm(trackId, armed);
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeSetMasterVolume(JNIEnv* env, jobject thiz, jlong handle, jfloat volume) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setMasterVolume(volume);
}

// ============ Tempo/Time ============

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeSetTempo(JNIEnv* env, jobject thiz, jlong handle, jdouble bpm) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setTempo(bpm);
}

JNIEXPORT jdouble JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeGetTempo(JNIEnv* env, jobject thiz, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    return engine ? engine->getTempo() : 120.0;
}

JNIEXPORT void JNICALL
Java_com_musicdaw_audio_AudioEngine_nativeSetTimeSignature(JNIEnv* env, jobject thiz, jlong handle, jint numerator, jint denominator) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setTimeSignature(numerator, denominator);
}

} // extern "C"