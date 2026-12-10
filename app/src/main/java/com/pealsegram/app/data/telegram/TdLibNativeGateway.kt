package com.pealsegram.app.data.telegram

import android.util.Log
import com.pealsegram.tdjson.TdJsonBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Native TDLib transport.
 *
 * Kotlin talks to `libtdjson` through [TdJsonBridge], a small JNI shim built by
 * CMake. The shim is always compiled into the APK; the TDLib shared library is
 * bundled by the JitPack artifact. When the library is missing the gateway
 * reports [isNativeAvailable] = false and the UI shows an actionable error
 * instead of silently switching to demo data.
 */
class TdLibNativeGateway : TdLibGateway {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _updates = MutableSharedFlow<String>(extraBufferCapacity = 256)
    override val updates = _updates.asSharedFlow()

    private val bridge = TdJsonBridge()
    private var clientId: Long = 0L
    private var pollJob: Job? = null
    private var failed = false

    override val isNativeAvailable: Boolean
        get() = !failed && TdJsonBridge.isAvailable()

    override suspend fun start() = withContext(Dispatchers.IO) {
        if (clientId != 0L || failed) return@withContext
        if (!TdJsonBridge.isAvailable()) {
            failed = true
            Log.e(TAG, "TDLib is not bundled; native transport is unavailable")
            return@withContext
        }
        runCatching {
            clientId = bridge.create()
            if (clientId == 0L) {
                failed = true
                Log.e(TAG, "td_json_client_create returned a null client")
                return@withContext
            }
            startPolling()
        }.onFailure {
            failed = true
            Log.e(TAG, "Unable to start native TDLib", it)
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive && clientId != 0L) {
                val json = runCatching { bridge.receive(clientId, 0.5) }.getOrNull()
                if (json.isNullOrBlank()) delay(40) else _updates.emit(json)
            }
        }
    }

    override suspend fun send(json: String): TdResponse = withContext(Dispatchers.IO) {
        if (clientId == 0L) {
            return@withContext TdResponse(
                ok = false,
                code = 0,
                message = "TDLib native bridge is not available"
            )
        }
        runCatching {
            bridge.send(clientId, json)
            TdResponse(ok = true)
        }.getOrElse {
            failed = true
            TdResponse(ok = false, code = -1, message = it.message)
        }
    }

    override fun close() {
        pollJob?.cancel()
        pollJob = null
        if (clientId != 0L) {
            runCatching { bridge.close(clientId) }
            clientId = 0L
        }
    }

    private companion object {
        const val TAG = "TdLibNativeGateway"
    }
}
