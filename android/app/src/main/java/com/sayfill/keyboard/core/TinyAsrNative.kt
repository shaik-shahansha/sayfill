package com.sayfill.keyboard.core

/**
 * JNI surface for the native TinyASR bridge in `android/core/src/lib.rs`.
 * All methods are blocking; call them from a background worker thread.
 */
internal object TinyAsrNative {
    init {
        System.loadLibrary("sayfill_core")
    }

    external fun nativeVersion(): Int
    external fun nativeLoadModel(asrPath: String, vadPath: String, paraPath: String, threads: Int): Long
    external fun nativeFreeModel(handle: Long)
    external fun nativeCreateSession(modelHandle: Long, language: String): Long
    external fun nativePush(sessionHandle: Long, samples: FloatArray): String?
    external fun nativeFinish(sessionHandle: Long): String?
    external fun nativeFreeSession(sessionHandle: Long)
}
