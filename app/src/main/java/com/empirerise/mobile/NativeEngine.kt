package com.empirerise.mobile

/**
 * JNI bridge to the native hex-grid kernel.
 * The Kotlin fallback keeps gameplay available if the native library cannot be loaded.
 */
object NativeEngine {
    private val loaded: Boolean = try {
        System.loadLibrary("empire_native")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    private external fun nativeHexDistance(q1: Int, r1: Int, q2: Int, r2: Int): Int
    private external fun nativeSeededRoll(seed: Int, q: Int, r: Int, fallback: Int): Int

    fun hexDistance(q1: Int, r1: Int, q2: Int, r2: Int): Int {
        if (loaded) return nativeHexDistance(q1, r1, q2, r2)
        val dq = q1 - q2
        val dr = r1 - r2
        return (kotlin.math.abs(dq) + kotlin.math.abs(dr) + kotlin.math.abs(dq + dr)) / 2
    }

    fun seededRoll(seed: Int, q: Int, r: Int, fallback: Int): Int {
        if (loaded) return nativeSeededRoll(seed, q, r, fallback)
        return fallback.coerceIn(0, 99)
    }
}
