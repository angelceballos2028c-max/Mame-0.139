#include <jni.h>
#include <android/log.h>
#include <mutex>
#include <string>
#include "mame_osd_android.h"

#define AFBN_LOG_TAG "AFBN_MAME_JNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, AFBN_LOG_TAG, __VA_ARGS__)

namespace {
std::mutex gOsdMutex;
afbn::MameOsdAndroid gOsd;

std::string jstringToStd(JNIEnv* env, jstring str) {
    if (!str) return {};
    const char* chars = env->GetStringUTFChars(str, nullptr);
    if (!chars) return {};
    std::string out(chars);
    env->ReleaseStringUTFChars(str, chars);
    return out;
}
} // namespace

extern "C" {

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* /* vm */, void* /* reserved */) {
    LOGI("Loaded libafbn_mame.so | ABI=%s | functional=%d | info=%s",
         gOsd.getTargetAbi().c_str(),
         gOsd.isCoreFunctional() ? 1 : 0,
         gOsd.getCoreVersionString().c_str());
    return JNI_VERSION_1_6;
}

JNIEXPORT jboolean JNICALL
Java_com_example_core_MameJNI_nativeIsCoreFunctional(JNIEnv* /* env */, jobject /* thiz */) {
    return gOsd.isCoreFunctional() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_example_core_MameJNI_nativeGetAbi(JNIEnv* env, jobject /* thiz */) {
    return env->NewStringUTF(gOsd.getTargetAbi().c_str());
}

JNIEXPORT jint JNICALL
Java_com_example_core_MameJNI_nativeInit(
    JNIEnv* env,
    jobject /* thiz */,
    jint sampleRate,
    jint channels,
    jint performanceMode,
    jstring romDir,
    jstring nvramDir,
    jstring stateDir
) {
    std::lock_guard<std::mutex> lock(gOsdMutex);
    afbn::CoreConfig cfg;
    cfg.sampleRate = sampleRate;
    cfg.channels = channels;
    cfg.performanceMode = performanceMode;
    cfg.romPath = jstringToStd(env, romDir);
    cfg.nvramPath = jstringToStd(env, nvramDir);
    cfg.statePath = jstringToStd(env, stateDir);
    return gOsd.init(cfg);
}

JNIEXPORT jint JNICALL
Java_com_example_core_MameJNI_nativeRegisterAuxRomFd(
    JNIEnv* env,
    jobject /* thiz */,
    jstring driverName,
    jint safFd
) {
    std::lock_guard<std::mutex> lock(gOsdMutex);
    return gOsd.registerAuxRomFd(jstringToStd(env, driverName), safFd);
}

JNIEXPORT jint JNICALL
Java_com_example_core_MameJNI_nativeLoadRom(
    JNIEnv* env,
    jobject /* thiz */,
    jstring driverName,
    jstring zipPath,
    jint safFd
) {
    std::lock_guard<std::mutex> lock(gOsdMutex);
    return gOsd.loadRom(jstringToStd(env, driverName), jstringToStd(env, zipPath), safFd);
}

JNIEXPORT jstring JNICALL
Java_com_example_core_MameJNI_nativeVerifyRomSet(
    JNIEnv* env,
    jobject /* thiz */,
    jstring driverName,
    jstring zipPath
) {
    std::lock_guard<std::mutex> lock(gOsdMutex);
    std::string report;
    gOsd.verifyRomSet(jstringToStd(env, driverName), jstringToStd(env, zipPath), report);
    return env->NewStringUTF(report.c_str());
}

JNIEXPORT jint JNICALL
Java_com_example_core_MameJNI_nativeRunFrame(JNIEnv* /* env */, jobject /* thiz */) {
    return gOsd.runSingleFrame();
}

JNIEXPORT jint JNICALL
Java_com_example_core_MameJNI_nativePause(JNIEnv* /* env */, jobject /* thiz */) {
    return gOsd.pause();
}

JNIEXPORT jint JNICALL
Java_com_example_core_MameJNI_nativeResume(JNIEnv* /* env */, jobject /* thiz */) {
    return gOsd.resume();
}

JNIEXPORT jint JNICALL
Java_com_example_core_MameJNI_nativeReset(JNIEnv* /* env */, jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(gOsdMutex);
    return gOsd.reset();
}

JNIEXPORT void JNICALL
Java_com_example_core_MameJNI_nativeShutdown(JNIEnv* /* env */, jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(gOsdMutex);
    gOsd.shutdown();
}

JNIEXPORT void JNICALL
Java_com_example_core_MameJNI_nativeSetInputState(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint playerIndex,
    jint bitmask
) {
    gOsd.setInputState(playerIndex, static_cast<uint32_t>(bitmask));
}

JNIEXPORT jboolean JNICALL
Java_com_example_core_MameJNI_nativeCopyVideoFrame(
    JNIEnv* env,
    jobject /* thiz */,
    jobject directRgbaBuffer,
    jintArray outMeta
) {
    if (!directRgbaBuffer || !outMeta) return JNI_FALSE;
    auto* dst = static_cast<uint8_t*>(env->GetDirectBufferAddress(directRgbaBuffer));
    jlong cap = env->GetDirectBufferCapacity(directRgbaBuffer);
    if (!dst || cap <= 0) return JNI_FALSE;

    afbn::VideoFrameInfo info;
    if (!gOsd.copyLatestVideoFrame(dst, static_cast<size_t>(cap), info)) {
        return JNI_FALSE;
    }

    jint meta[4] = { info.width, info.height, info.pitchBytes, info.rotationDeg };
    env->SetIntArrayRegion(outMeta, 0, 4, meta);
    return JNI_TRUE;
}

JNIEXPORT jint JNICALL
Java_com_example_core_MameJNI_nativePullAudioSamples(
    JNIEnv* env,
    jobject /* thiz */,
    jshortArray outPcm,
    jint maxFrames
) {
    if (!outPcm || maxFrames <= 0) return 0;
    jboolean isCopy = JNI_FALSE;
    jshort* pcm = env->GetShortArrayElements(outPcm, &isCopy);
    if (!pcm) return 0;
    jint frames = gOsd.pullAudioSamples(reinterpret_cast<int16_t*>(pcm), maxFrames);
    env->ReleaseShortArrayElements(outPcm, pcm, 0);
    return frames;
}

JNIEXPORT jint JNICALL
Java_com_example_core_MameJNI_nativeSaveState(
    JNIEnv* env,
    jobject /* thiz */,
    jint slot,
    jstring targetPath
) {
    std::lock_guard<std::mutex> lock(gOsdMutex);
    return gOsd.saveState(slot, jstringToStd(env, targetPath));
}

JNIEXPORT jint JNICALL
Java_com_example_core_MameJNI_nativeLoadState(
    JNIEnv* env,
    jobject /* thiz */,
    jint slot,
    jstring sourcePath
) {
    std::lock_guard<std::mutex> lock(gOsdMutex);
    return gOsd.loadState(slot, jstringToStd(env, sourcePath));
}

JNIEXPORT jstring JNICALL
Java_com_example_core_MameJNI_nativeGetLastError(JNIEnv* env, jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(gOsdMutex);
    return env->NewStringUTF(gOsd.getLastError().c_str());
}

JNIEXPORT jstring JNICALL
Java_com_example_core_MameJNI_nativeGetCoreInfo(JNIEnv* env, jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(gOsdMutex);
    return env->NewStringUTF(gOsd.getCoreVersionString().c_str());
}

} // extern "C"
