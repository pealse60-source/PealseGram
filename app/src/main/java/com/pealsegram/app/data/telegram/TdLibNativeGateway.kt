package com.pealsegram.app.data.telegram

import android.util.Log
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
import java.lang.reflect.Method

/**
 * Reflective TDLib transport.
 *
 * The APK never links TDLib classes at compile time, which keeps the JitPack
 * dependency declaration isolated. If a JSON bridge is present
 * (`com.pealsegram.tdjson.TdJsonBridge`) it is used; otherwise
 * [isNativeAvailable] is false and the app switches to the demo client.
 */
class TdLibNativeGateway : TdLibGateway {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _updates = MutableSharedFlow<String>(extraBufferCapacity = 256)
    override val updates = _updates.asSharedFlow()

    private var bridge: Any? = null
    private var clientId: Long = 0L
    private var sendMethod: Method? = null
    private var receiveMethod: Method? = null
    private var pollJob: Job? = null
    private var failed = false

    private val bridgeClass: Class<*>? = runCatching {
        Class.forName("com.pealsegram.tdjson.TdJsonBridge")
    }.getOrNull()

    override val isNativeAvailable: Boolean
        get() = bridgeClass != null && !failed

    override suspend fun start() = withContext(Dispatchers.IO) {
        if (!isNativeAvailable) {
            Log.i(TAG, "Native TDLib bridge is not bundled; demo mode will be used")
            return@withContext
        }
        runCatching {
            val instance = bridgeClass!!.getDeclaredConstructor().newInstance()
            bridge = instance
            clientId = instance.javaClass.getMethod("create").invoke(instance) as Long
            sendMethod = instance.javaClass.getMethod(
                "send", Long::class.javaPrimitiveType, String::class.java
            )
            receiveMethod = instance.javaClass.getMethod(
                "receive", Long::class.javaPrimitiveType, Double::class.javaPrimitiveType
            )
            startPolling()
        }.onFailure {
            failed = true
            Log.e(TAG, "Unable to start native TDLib bridge", it)
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                val json = runCatching {
                    receiveMethod?.invoke(bridge, clientId, 0.5) as? String
                }.getOrNull()
                if (json.isNullOrBlank()) delay(80) else _updates.emit(json)
            }
        }
    }

    override suspend fun send(json: String): TdResponse = withContext(Dispatchers.IO) {
        val method = sendMethod
        if (method == null || bridge == null) {
            return@withContext TdResponse(
                ok = false,
                code = 0,
                message = "TDLib native bridge is not available"
            )
        }
        runCatching {
            val result = method.invoke(bridge, clientId, json) as? String
            if (result.isNullOrBlank()) {
                TdResponse(ok = true)
            } else {
                TdResponse(ok = true, json = result)
            }
        }.getOrElse {
            failed = true
            TdResponse(ok = false, code = -1, message = it.message)
        }
    }

    override fun close() {
        pollJob?.cancel()
        runCatching {
            bridge?.javaClass?.getMethod("close", Long::class.javaPrimitiveType)
                ?.invoke(bridge, clientId)
        }
        bridge = null
    }

    private companion object {
        const val TAG = "TdLibNativeGateway"
    }
}
