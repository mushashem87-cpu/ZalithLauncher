#include <jni.h>
#include <android/asset_manager.h>
#include <android/asset_manager_jni.h>
#include <cstdint>
#include <cstddef>
#include <string>

#if defined(CLOUD_RUST_AVAILABLE)
extern "C" uint64_t cloud_fnv1a64(const uint8_t* data, size_t len);
#endif

static uint64_t fnv1a_fallback(const uint8_t* data, size_t len) {
    uint64_t hash = UINT64_C(0xcbf29ce484222325);
    for (size_t i = 0; i < len; ++i) {
        hash ^= data[i];
        hash *= UINT64_C(0x100000001b3);
    }
    return hash;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_movtery_zalithlauncher_cloud_CloudNativeBridge_nativeAdd(
        JNIEnv*, jobject, jlong a, jlong b) {
    return static_cast<jlong>(static_cast<int64_t>(a) + static_cast<int64_t>(b));
}

extern "C" JNIEXPORT jint JNICALL
Java_com_movtery_zalithlauncher_cloud_CloudNativeBridge_nativeFpsHint(JNIEnv*, jobject) {
    // Capability marker only. This does not alter renderer frame rate.
    return 1;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_movtery_zalithlauncher_cloud_CloudNativeBridge_nativeWarmAsset(
        JNIEnv* env, jobject, jobject javaAssetManager, jstring javaAssetName) {
    if (javaAssetManager == nullptr || javaAssetName == nullptr) return JNI_FALSE;
    const char* name = env->GetStringUTFChars(javaAssetName, nullptr);
    if (name == nullptr) return JNI_FALSE;
    std::string path(name);
    env->ReleaseStringUTFChars(javaAssetName, name);
    if (path.empty() || path[0] == '/' || path.find("..") != std::string::npos)
        return JNI_FALSE;
    AAssetManager* manager = AAssetManager_fromJava(env, javaAssetManager);
    if (manager == nullptr) return JNI_FALSE;
    AAsset* asset = AAssetManager_open(manager, path.c_str(), AASSET_MODE_BUFFER);
    if (asset == nullptr) return JNI_FALSE;
    // Touch a byte to make the OS page cache warm; no persistent data is changed.
    char byte = 0;
    (void) AAsset_read(asset, &byte, 1);
    AAsset_close(asset);
    return JNI_TRUE;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_movtery_zalithlauncher_cloud_CloudNativeBridge_nativeFnv1a64(
        JNIEnv* env, jobject, jbyteArray input) {
    if (input == nullptr) return 0;
    const jsize length = env->GetArrayLength(input);
    jbyte* bytes = env->GetByteArrayElements(input, nullptr);
    if (bytes == nullptr) return 0;
#if defined(CLOUD_RUST_AVAILABLE)
    const uint64_t result = cloud_fnv1a64(reinterpret_cast<const uint8_t*>(bytes),
                                         static_cast<size_t>(length));
#else
    const uint64_t result = fnv1a_fallback(reinterpret_cast<const uint8_t*>(bytes),
                                          static_cast<size_t>(length));
#endif
    env->ReleaseByteArrayElements(input, bytes, JNI_ABORT);
    return static_cast<jlong>(result);
}
