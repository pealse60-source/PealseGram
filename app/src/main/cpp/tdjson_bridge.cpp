#include <jni.h>
#include <android/log.h>
#include <dlfcn.h>

#include <mutex>
#include <string>

namespace {

constexpr const char* kTag = "PealseGramTdJson";

using td_create_fn = void* (*)();
using td_send_fn = void (*)(void*, const char*);
using td_receive_fn = const char* (*)(void*, double);
using td_execute_fn = const char* (*)(const char*);
using td_destroy_fn = void (*)(void*);

struct TdApi {
    void* handle = nullptr;
    td_create_fn create = nullptr;
    td_send_fn send = nullptr;
    td_receive_fn receive = nullptr;
    td_execute_fn execute = nullptr;
    td_destroy_fn destroy = nullptr;
    bool loaded = false;
};

TdApi& api() {
    static TdApi instance;
    return instance;
}

std::once_flag g_load_once;

void loadApi() {
    std::call_once(g_load_once, [] {
        TdApi& a = api();
        a.handle = dlopen("libtdjson.so", RTLD_NOW | RTLD_GLOBAL);
        if (a.handle == nullptr) {
            __android_log_print(
                ANDROID_LOG_ERROR, kTag,
                "libtdjson.so is not bundled: %s", dlerror());
            return;
        }
        a.create = reinterpret_cast<td_create_fn>(dlsym(a.handle, "td_json_client_create"));
        a.send = reinterpret_cast<td_send_fn>(dlsym(a.handle, "td_json_client_send"));
        a.receive = reinterpret_cast<td_receive_fn>(dlsym(a.handle, "td_json_client_receive"));
        a.execute = reinterpret_cast<td_execute_fn>(dlsym(a.handle, "td_json_client_execute"));
        a.destroy = reinterpret_cast<td_destroy_fn>(dlsym(a.handle, "td_json_client_destroy"));
        a.loaded = a.create != nullptr && a.send != nullptr && a.receive != nullptr &&
                   a.execute != nullptr && a.destroy != nullptr;
        if (!a.loaded) {
            __android_log_print(
                ANDROID_LOG_ERROR, kTag,
                "libtdjson.so is missing one or more td_json_client_* symbols");
        }
    });
}

std::string toStd(JNIEnv* env, jstring value) {
    if (value == nullptr) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    std::string result = chars == nullptr ? std::string() : std::string(chars);
    if (chars != nullptr) env->ReleaseStringUTFChars(value, chars);
    return result;
}

jstring toJString(JNIEnv* env, const char* value) {
    if (value == nullptr) return nullptr;
    return env->NewStringUTF(value);
}

}  // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_com_pealsegram_tdjson_TdJsonBridge_isTdjsonAvailable(JNIEnv*, jclass) {
    loadApi();
    return api().loaded ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_pealsegram_tdjson_TdJsonBridge_create(JNIEnv*, jobject) {
    loadApi();
    if (!api().loaded) return 0L;
    return reinterpret_cast<jlong>(api().create());
}

extern "C" JNIEXPORT void JNICALL
Java_com_pealsegram_tdjson_TdJsonBridge_send(
    JNIEnv* env, jobject, jlong clientId, jstring request) {
    if (!api().loaded || clientId == 0L) return;
    const std::string payload = toStd(env, request);
    api().send(reinterpret_cast<void*>(clientId), payload.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_pealsegram_tdjson_TdJsonBridge_receive(
    JNIEnv* env, jobject, jlong clientId, jdouble timeoutSeconds) {
    if (!api().loaded || clientId == 0L) return nullptr;
    const char* result = api().receive(
        reinterpret_cast<void*>(clientId), static_cast<double>(timeoutSeconds));
    return toJString(env, result);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_pealsegram_tdjson_TdJsonBridge_execute(JNIEnv* env, jobject, jstring request) {
    if (!api().loaded) return nullptr;
    const std::string payload = toStd(env, request);
    return toJString(env, api().execute(payload.c_str()));
}

extern "C" JNIEXPORT void JNICALL
Java_com_pealsegram_tdjson_TdJsonBridge_close(JNIEnv*, jobject, jlong clientId) {
    if (!api().loaded || clientId == 0L) return;
    api().destroy(reinterpret_cast<void*>(clientId));
}
