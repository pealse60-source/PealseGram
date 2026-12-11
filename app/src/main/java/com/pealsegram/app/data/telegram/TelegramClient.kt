package com.pealsegram.app.data.telegram

import com.pealsegram.app.domain.model.Chat
import com.pealsegram.app.domain.model.Folder
import com.pealsegram.app.domain.model.Message
import com.pealsegram.app.domain.model.MessageContentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

sealed interface AuthState {
    data object Idle : AuthState
    data class WaitingPhone(
        val error: String? = null,
        val floodWaitSeconds: Int = 0
    ) : AuthState

    data class WaitingCode(
        val phone: String,
        val codeLength: Int = 5,
        val error: String? = null,
        val floodWaitSeconds: Int = 0
    ) : AuthState

    data class WaitingPassword(
        val hint: String? = null,
        val error: String? = null
    ) : AuthState

    data object Ready : AuthState
    data class LoggedOut(val reason: String? = null) : AuthState
}

enum class ConnectionState { ONLINE, CONNECTING, OFFLINE, PROXY }

data class OutgoingMedia(
    val path: String,
    val type: MessageContentType,
    val caption: String = "",
    val durationSec: Int = 0
)

/**
 * Source of truth for Telegram data used by the UI. Implementations must be
 * safe to call from a ViewModel scope.
 */
interface TelegramClient {
    val authState: StateFlow<AuthState>
    val chats: StateFlow<List<Chat>>
    val folders: StateFlow<List<Folder>>
    val connection: StateFlow<ConnectionState>

    suspend fun initialize()
    suspend fun submitPhone(phone: String)
    suspend fun submitCode(code: String)
    suspend fun submitPassword(password: String)
    suspend fun logout()

    /**
     * Opens the UI with the local Room demo dataset while real TDLib
     * credentials are unavailable. No network traffic is performed.
     */
    suspend fun enterDemoMode()

    suspend fun refreshChats()
    fun observeMessages(chatId: Long): Flow<List<Message>>
    suspend fun loadMessages(chatId: Long): List<Message>

    suspend fun sendText(chatId: Long, text: String): Message?
    suspend fun sendMedia(chatId: Long, media: OutgoingMedia): Message?
    suspend fun deleteMessage(chatId: Long, messageId: Long, forEveryone: Boolean)
    suspend fun markRead(chatId: Long)
    suspend fun setChatHidden(chatId: Long, hidden: Boolean)
    suspend fun applyProxy(enabled: Boolean, type: String, host: String, port: Int, secret: String)

    /** Pings the active proxy through TDLib and returns round-trip time in ms. */
    suspend fun pingProxy(): Long

    suspend fun setEnergyMode(mode: String)

    /** Registers an FCM token with Telegram through TDLib `registerDevice`. */
    suspend fun registerPushToken(token: String)

    /** Hands a raw FCM payload to TDLib so it can fetch updates in background. */
    suspend fun processPush(payload: String)
}
