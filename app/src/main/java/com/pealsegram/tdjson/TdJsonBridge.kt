package com.pealsegram.tdjson

/**
 * JNI bridge to the TDLib JSON API.
 *
 * `libpealsegram_tdjson.so` is built from `src/main/cpp` and resolves the
 * `td_json_client_*` symbols from `libtdjson.so` at runtime. The TDLib shared
 * objects are packaged from the JitPack `com.github.tdlib:tdlib` artifact, so a
 * missing native artifact produces a clear "unavailable" state instead of a
 * crash or a silent demo mode.
 */
class TdJsonBridge {

    external fun create(): Long

    external fun send(clientId: Long, request: String)

    external fun receive(clientId: Long, timeout: Double): String?

    external fun execute(request: String): String?

    external fun close(clientId: Long)

    companion object {
        @Volatile
        private var bridgeLoaded = false

        @Volatile
        private var available: Boolean? = null

        /** True when both the shim and the TDLib native library are present. */
        @JvmStatic
        fun isAvailable(): Boolean {
            available?.let { return it }
            val loaded = ensureLoaded()
            val result = loaded && runCatching { isTdjsonAvailable() }.getOrDefault(false)
            available = result
            return result
        }

        private fun ensureLoaded(): Boolean {
            if (bridgeLoaded) return true
            bridgeLoaded = runCatching {
                System.loadLibrary("pealsegram_tdjson")
                true
            }.getOrDefault(false)
            return bridgeLoaded
        }

        @JvmStatic
        private external fun isTdjsonAvailable(): Boolean
    }
}
