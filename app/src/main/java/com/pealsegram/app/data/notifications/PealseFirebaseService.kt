package com.pealsegram.app.data.notifications

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.pealsegram.app.data.ServiceLocator
import kotlinx.coroutines.runBlocking

/**
 * FCM entry point. It is intentionally defensive: the repository builds
 * without google-services.json, so FirebaseApp may not be initialised.
 */
class PealseFirebaseService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        runCatching {
            ServiceLocator.init(applicationContext)
            val settings = runBlocking { ServiceLocator.settingsRepository.current() }
            val data = message.data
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
    }

    private companion object {
        const val TAG = "PealseFirebaseService"
    }
}
