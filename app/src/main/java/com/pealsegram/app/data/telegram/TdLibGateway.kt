package com.pealsegram.app.data.telegram

import kotlinx.coroutines.flow.Flow

/**
 * Thin boundary around TDLib. [TdLibNativeGateway] talks to the bundled
 * `libtdjson` through the CMake JNI shim; there is no demo transport.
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
