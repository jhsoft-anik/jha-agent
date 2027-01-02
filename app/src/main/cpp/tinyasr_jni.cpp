// JNI bridge for the tinyasr Rust library (dakaraush/tinyasr, Apache-2.0).
//
// Not built by Gradle (there is no externalNativeBuild block): CI compiles it
// with the NDK clang++ against the Rust static library built for
// aarch64-linux-android, producing app/src/main/jniLibs/arm64-v8a/libtinyasr_jni.so.
// See the "Build TinyASR native library" step in .github/workflows/android-debug.yml.
//
// Kotlin side: com.jhsoft.jha.voice.ondevice.TinyAsrNative
//   version(): Int
//   load(modelPath, vadPath, threads): Long   (0 on failure, reason in logcat)
//   transcribe(handle, pcmFloat16k, language): String?  (one JSON word array per line)
//   free(handle)
#include <jni.h>
#include <android/log.h>
#include <cstdint>
#include <string>
#include <vector>

#include "tinyasr.h"

namespace {
const char* kTag = "tinyasr_jni";
}  // namespace

extern "C" JNIEXPORT jint JNICALL
Java_com_jhsoft_jha_voice_ondevice_TinyAsrNative_version(JNIEnv* env, jclass clazz) {
    (void)env;
    (void)clazz;
    return static_cast<jint>(tinyasr_version());
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_jhsoft_jha_voice_ondevice_TinyAsrNative_load(JNIEnv* env, jclass clazz, jstring model_path,
                                                      jstring vad_path, jint threads) {
    (void)clazz;
    const char* model = env->GetStringUTFChars(model_path, nullptr);
    const char* vad = env->GetStringUTFChars(vad_path, nullptr);
    if (model == nullptr || vad == nullptr) {
        if (model != nullptr) env->ReleaseStringUTFChars(model_path, model);
        if (vad != nullptr) env->ReleaseStringUTFChars(vad_path, vad);
        return 0;
    }
    char err[512] = {0};
    tinyasr_models* models = tinyasr_load_file(model, vad, err, sizeof(err));
    env->ReleaseStringUTFChars(model_path, model);
    env->ReleaseStringUTFChars(vad_path, vad);
    if (models == nullptr) {
        __android_log_print(ANDROID_LOG_WARN, kTag, "tinyasr_load_file failed: %s", err);
        return 0;
    }
    if (threads > 0) tinyasr_set_threads(models, static_cast<uint32_t>(threads));
    return reinterpret_cast<jlong>(models);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_jhsoft_jha_voice_ondevice_TinyAsrNative_transcribe(JNIEnv* env, jclass clazz, jlong handle,
                                                            jfloatArray pcm, jstring language) {
    (void)clazz;
    auto* models = reinterpret_cast<tinyasr_models*>(handle);
    if (models == nullptr || pcm == nullptr) return nullptr;
    const char* lang = language != nullptr ? env->GetStringUTFChars(language, nullptr) : nullptr;
    if (lang == nullptr) return nullptr;

    const jsize n = env->GetArrayLength(pcm);
    std::vector<float> buf(static_cast<size_t>(n));
    if (n > 0) env->GetFloatArrayRegion(pcm, 0, n, buf.data());

    char err[512] = {0};
    tinyasr_file* file = tinyasr_file_new(models, lang, 4, err, sizeof(err));
    env->ReleaseStringUTFChars(language, lang);
    if (file == nullptr) {
        __android_log_print(ANDROID_LOG_WARN, kTag, "tinyasr_file_new failed: %s", err);
        return nullptr;
    }
    if (!buf.empty()) tinyasr_file_push(file, buf.data(), buf.size());
    tinyasr_file_finish(file);

    // Strings returned by tinyasr_file_next are owned by the file object and
    // valid only until the next call, so copy each piece immediately.
    std::string all;
    const char* piece = nullptr;
    while ((piece = tinyasr_file_next(file)) != nullptr) {
        if (!all.empty()) all.push_back('\n');
        all += piece;
    }
    tinyasr_file_free(file);
    return env->NewStringUTF(all.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_jhsoft_jha_voice_ondevice_TinyAsrNative_free(JNIEnv* env, jclass clazz, jlong handle) {
    (void)env;
    (void)clazz;
    tinyasr_free(reinterpret_cast<tinyasr_models*>(handle));
}
