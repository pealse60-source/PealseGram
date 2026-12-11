package com.pealsegram.app.data.notifications

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.pealsegram.app.data.ServiceLocator
import kotlinx.coroutines.launch

/**
 * Fetches the FCM registration token and forwards it to TDLib.
 *
 * Firebase is optional: the repository compiles and runs without
 * `google-services.json`. When Firebase is not configured the call is skipped
 * and push notifications are simply disabled, while the rest of the app keeps
 * working.
 */
object PushTokenRegistrar {

    private const val TAG = "PushTokenRegistrar"

    fun register(context: Context) {
        if (runCatching { FirebaseApp.getApps(context).isEmpty() }.getOrDefault(true)) {
            Log.i(TAG, "Firebase is not configured; push registration skipped")
            return
        }
        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnCompleteListener { task ->
                    val token = task.result?.takeIf { it.isNotBlank() } ?: return@addOnCompleteListener
                    ServiceLocator.applicationScope.launch {
                        runCatching { ServiceLocator.telegramClient.registerPushToken(token) }
                            .onFailure { Log.w(TAG, "TDLib registerDevice failed: ${it.message}") }
                    }
                }
        }.onFailure { Log.w(TAG, "Unable to request FCM token: ${it.message}") }
    }
}
