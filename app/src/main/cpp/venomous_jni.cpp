#include <jni.h>
#include <string>
#include <vector>
#include <android/log.h>

#include <sys/utsname.h>

#include "payload_generator.cpp"

extern "C"
JNIEXPORT jbyteArray JNICALL
Java_com_venomous_core_VenomousEngine_generatePayload(
    JNIEnv* env,
    jobject,
    jstring type,
    jstring host,
    jint port
) {
    const char* t = env->GetStringUTFChars(type, nullptr);
    const char* h = env->GetStringUTFChars(host, nullptr);

    try {
        auto payload = venomous::generateDiagnosticPayload(
            t, h, port
        );

        jbyteArray result = env->NewByteArray(payload.size());

        env->SetByteArrayRegion(
            result, 0, payload.size(),
            reinterpret_cast<const jbyte*>(payload.data())
        );

        env->ReleaseStringUTFChars(type, t);
        env->ReleaseStringUTFChars(host, h);

        return result;
    } catch (...) {
        env->ReleaseStringUTFChars(type, t);
        env->ReleaseStringUTFChars(host, h);
        return nullptr;
    }
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_venomous_core_VenomousEngine_getArchitecture(
    JNIEnv* env,
    jobject
) {
#if defined(__aarch64__)
    return env->NewStringUTF("AArch64");
#else
    return env->NewStringUTF("Unsupported");
#endif
}
