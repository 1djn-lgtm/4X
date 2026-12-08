#include <jni.h>
#include <cstdint>
#include <cstdlib>

extern "C" JNIEXPORT jint JNICALL
Java_com_empirerise_mobile_NativeEngine_nativeHexDistance(
    JNIEnv*, jobject, jint q1, jint r1, jint q2, jint r2) {
    const int dq = q1 - q2;
    const int dr = r1 - r2;
    const int distance = (std::abs(dq) + std::abs(dr) + std::abs(dq + dr)) / 2;
    return static_cast<jint>(distance);
}

extern "C" JNIEXPORT jint JNICALL
Java_com_empirerise_mobile_NativeEngine_nativeSeededRoll(
    JNIEnv*, jobject, jint seed, jint q, jint r, jint fallback) {
    // Stable integer mixer: a seed and axial coordinate always produce the same result.
    std::uint32_t x = static_cast<std::uint32_t>(seed);
    x ^= static_cast<std::uint32_t>(q) * 0x9E3779B9u;
    x ^= static_cast<std::uint32_t>(r) * 0x85EBCA6Bu;
    x ^= x >> 16;
    x *= 0x7FEB352Du;
    x ^= x >> 15;
    x *= 0x846CA68Bu;
    x ^= x >> 16;
    (void)fallback;
    return static_cast<jint>(x % 100u);
}
