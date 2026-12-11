package com.pealsegram.app.data.notifications

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.pealsegram.app.data.ServiceLocator
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/**
 * FCM entry point.
 *
 * Two kinds of messages are handled:
 *  * Telegram/TDLib payloads are forwarded to `processPushNotification` so the
 *    native client can sync the update while the UI is in background;
 *  * regular data/notification messages are rendered as local notifications.
 *
 * The service is defensive because the project builds without
 * google-services.json: Firebase may not be initialised at all.
 */
class PealseFirebaseService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        runCatching {
            ServiceLocator.init(applicationContext)
            val settings = runBlocking { ServiceLocator.settingsRepository.current() }
            val data = message.data

            // Let TDLib process Telegram's encrypted push payload first.
            val pushPayload = data["payload"] ?: data["data"] ?: data.toString()
            if (pushPayload.isNotBlank() && data.isNotEmpty()) {
                ServiceLocator.applicationScope.launch {
                    runCatching { ServiceLocator.telegramClient.processPush(pushPayload) }
                        .onFailure { Log.w(TAG, "TDLib push failed: ${it.message}") }
                }
            }

            val chatId = data["chat_id"]?.toLongOrNull() ?: 0L
            val title = data["title"] ?: message.notification?.title ?: "PealseGram"
            val body = data["body"] ?: message.notification?.body ?: "Новое сообщение"
            NotificationHelper(applicationContext).showMessage(
                chatId = chatId,
                title = title,
                body = body,
                hideContent = settings.ghostModeEnabled && settings.hideNotificationContent,
                notificationsEnabled = settings.notificationsEnabled
            )
        }.onFailure { Log.w(TAG, "FCM message skipped: ${it.message}") }
    }

    override fun onNewToken(token: String) {
        Log.d(TAG, "FCM token refreshed")
        if (token.isBlank()) return
        ServiceLocator.init(applicationContext)
        ServiceLocator.applicationScope.launch {
            runCatching { ServiceLocator.telegramClient.registerPushToken(token) }
                .onFailure { Log.w(TAG, "Unable to register FCM token: ${it.message}") }
        }
    }

    private companion object {
        const val TAG = "PealseFirebaseService"
    }
}
