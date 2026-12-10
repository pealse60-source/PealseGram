package com.pealsegram.app.data.telegram

import kotlinx.coroutines.flow.Flow

/**
 * Thin boundary around TDLib. Two implementations exist:
 *
 *  - [TdLibNativeGateway] talks to a bundled `libtdjson` through an optional JNI
 *    bridge (`com.pealsegram.tdjson.TdJsonBridge`). It uses reflection so the
 *    project compiles without the native artifact, exactly as required by the
 *    JitPack-only dependency setup.
 *  - [com.pealsegram.app.data.telegram.DemoTelegramClient] is the offline
 *    fallback used when the native library is not present in the APK.
 */
interface TdLibGateway {
    val isNativeAvailable: Boolean
    val updates: Flow<String>

    suspend fun start()
    suspend fun send(json: String): TdResponse
    fun close()
}

data class TdResponse(
    val ok: Boolean,
    val json: String? = null,
    val code: Int = 0,
    val message: String? = null
)
