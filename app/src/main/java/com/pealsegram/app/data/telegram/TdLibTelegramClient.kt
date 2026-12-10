package com.pealsegram.app.data.telegram

import com.pealsegram.app.data.local.dao.ArchiveDao
import com.pealsegram.app.data.local.dao.ChatDao
import com.pealsegram.app.data.local.dao.FolderDao
import com.pealsegram.app.data.local.dao.MessageDao
import com.pealsegram.app.data.local.entity.ChatEntity
import com.pealsegram.app.data.local.toArchived
import com.pealsegram.app.data.local.toDomain
import com.pealsegram.app.data.local.toEntity
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.domain.model.Chat
import com.pealsegram.app.domain.model.ChatType
import com.pealsegram.app.domain.model.Folder
import com.pealsegram.app.domain.model.Message
import com.pealsegram.app.domain.model.MessageContentType
import com.pealsegram.app.domain.model.MessageStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

/**
 * Production adapter over [TdLibGateway]. Auth state is driven by TDLib
 * `updateAuthorizationState` updates; chats and messages are mirrored into
 * Room, which keeps the UI offline-first.
 *
 * It is selected automatically when a native TDLib bridge is bundled.
 */
class TdLibTelegramClient(
    private val gateway: TdLibGateway,
    private val settings: SettingsRepository,
    private val chatDao: ChatDao,
    private val messageDao: MessageDao,
    private val folderDao: FolderDao,
    private val archiveDao: ArchiveDao
) : TelegramClient {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _connection = MutableStateFlow(ConnectionState.OFFLINE)
    override val connection: StateFlow<ConnectionState> = _connection.asStateFlow()

    override val chats: StateFlow<List<Chat>> = chatDao.observeAll()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val folders: StateFlow<List<Folder>> = folderDao.observeAll()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val phone = MutableStateFlow("")
    private val tempIds = AtomicLong(-1_000_000L)
    @Volatile
    private var initialized = false

    override suspend fun initialize() {
        if (initialized) return
        if (!gateway.isNativeAvailable) {
            _authState.value = AuthState.WaitingPhone(
                error = "Не удалось загрузить нативную TDLib: в APK нет " +
                    "libtdjson.so для arm64-v8a. Переустановите сборку " +
                    "с нативными библиотеками."
            )
            return
        }
        _connection.value = ConnectionState.CONNECTING
        gateway.start()
        if (!gateway.isNativeAvailable) {
            _authState.value = AuthState.WaitingPhone(
                error = "TDLib не запустилась. Попробуйте повторить подключение."
            )
            return
        }
        initialized = true
        scope.launch {
            gateway.updates.collect { update -> runCatching { handleUpdate(update) } }
        }
        sendRaw(JSONObject().put("@type", "getAuthorizationState"))
    }

    private suspend fun sendRaw(payload: JSONObject): JSONObject? {
        val response = gateway.send(payload.toString())
        if (!response.ok) {
            val error = TdErrorMapper.fromCode(response.code, response.message.orEmpty())
            applyAuthError(error)
            return null
        }
        return response.json?.let { runCatching { JSONObject(it) }.getOrNull() }
    }

    private suspend fun handleUpdate(raw: String) {
        val json = JSONObject(raw)
        when (json.optString("@type")) {
            "updateAuthorizationState" -> {
                val state = json.optJSONObject("authorization_state") ?: return
                handleAuthorizationState(state)
            }
            "updateConnectionState" -> {
                _connection.value = when (json.optJSONObject("state")?.optString("@type")) {
                    "connectionStateReady" -> ConnectionState.ONLINE
                    "connectionStateConnecting", "connectionStateUpdating" -> ConnectionState.CONNECTING
                    else -> ConnectionState.OFFLINE
                }
            }
            "updateNewChat" -> {
                val chat = json.optJSONObject("chat") ?: return
                chatDao.upsert(chat.toEntity())
            }
            "updateChatTitle" -> {
                val chat = chatDao.get(json.optLong("chat_id")) ?: return
                chatDao.upsert(chat.copy(title = json.optString("title")))
            }
            "updateChatReadInbox" -> chatDao.markRead(json.optLong("chat_id"))
            "updateNewMessage" -> {
                val message = json.optJSONObject("message") ?: return
                val mapped = message.toDomainOrNull() ?: return
                messageDao.upsert(mapped.toEntity())
                chatDao.touch(mapped.chatId, mapped.text, mapped.timestamp)
                if (!mapped.isOutgoing) {
                    val chat = chatDao.get(mapped.chatId)
                    if (chat != null) chatDao.upsert(chat.copy(unreadCount = chat.unreadCount + 1))
                }
            }
            "updateMessageSendSucceeded" -> {
                val oldId = json.optLong("old_message_id")
                val message = json.optJSONObject("message")?.toDomainOrNull() ?: return
                if (oldId != message.id) messageDao.deleteById(oldId)
                messageDao.upsert(message.toEntity())
            }
            "updateDeleteMessages" -> {
                val chatId = json.optLong("chat_id")
                val ids = json.optJSONArray("message_ids")
                if (ids != null) {
                    for (i in 0 until ids.length()) {
                        val id = ids.optLong(i)
                        val entity = messageDao.get(id) ?: continue
                        if (settings.current().archiveEnabled) {
                            archiveDao.insert(
                                entity.toDomain().toArchived(
                                    if (json.optBoolean("is_permanent")) "deleted_for_everyone"
                                    else "deleted_for_me"
                                )
                            )
                        }
                        messageDao.markDeleted(id)
                    }
                }
                val chat = chatDao.get(chatId)
                if (chat != null) chatDao.markRead(chatId)
            }
            "error" -> {
                val error = TdErrorMapper.fromCode(json.optInt("code"), json.optString("message"))
                applyAuthError(error)
            }
        }
    }

    private suspend fun handleAuthorizationState(state: JSONObject) {
        when (state.optString("@type")) {
            "authorizationStateWaitPhoneNumber",
            "authorizationStateWaitOtherDeviceConfirmation" -> {
                _authState.value = AuthState.WaitingPhone()
            }
            "authorizationStateWaitCode" -> {
                val codeLength = state.optJSONObject("code_info")
                    ?.optInt("code_length", 5)
                    ?.takeIf { it in 4..8 } ?: 5
                _authState.value = AuthState.WaitingCode(
                    phone = phone.value,
                    codeLength = codeLength
                )
            }
            "authorizationStateWaitPassword" -> {
                _authState.value = AuthState.WaitingPassword(
                    hint = state.optString("password_hint").ifBlank { null }
                )
            }
            "authorizationStateReady" -> {
                settings.saveSession(phone.value)
                _authState.value = AuthState.Ready
                _connection.value = ConnectionState.ONLINE
                refreshChats()
            }
            "authorizationStateClosed" -> {
                settings.clearSession()
                _authState.value = AuthState.LoggedOut()
                initialized = false
            }
        }
    }

    private fun applyAuthError(error: TdError) {
        val message = TdErrorMapper.userMessage(error)
        val flood = error.floodWaitSeconds
        _authState.value = when (val current = _authState.value) {
            is AuthState.WaitingPhone -> current.copy(error = message, floodWaitSeconds = flood)
            is AuthState.WaitingCode -> current.copy(error = message, floodWaitSeconds = flood)
            is AuthState.WaitingPassword -> current.copy(error = message)
            AuthState.Idle -> AuthState.WaitingPhone(error = message, floodWaitSeconds = flood)
            // Errors from regular RPCs (send/edit/delete) must not kick a
            // signed-in user back to the authorization screen.
            else -> current
        }
    }

    override suspend fun submitPhone(phone: String) {
        this.phone.value = phone
        sendRaw(
            JSONObject()
                .put("@type", "setAuthenticationPhoneNumber")
                .put("phone_number", phone)
                .put(
                    "settings",
                    JSONObject()
                        .put("@type", "phoneNumberAuthenticationSettings")
                        .put("allow_flash_call", false)
                        .put("is_current_phone_number", false)
                        .put("allow_sms_retriever_api", false)
                )
        )
    }

    override suspend fun submitCode(code: String) {
        sendRaw(JSONObject().put("@type", "checkAuthenticationCode").put("code", code))
    }

    override suspend fun submitPassword(password: String) {
        sendRaw(
            JSONObject()
                .put("@type", "checkAuthenticationPassword")
                .put("password", password)
        )
    }

    override suspend fun logout() {
        sendRaw(JSONObject().put("@type", "logOut"))
        settings.clearSession()
        _authState.value = AuthState.WaitingPhone()
    }

    override suspend fun refreshChats() {
        sendRaw(
            JSONObject()
                .put("@type", "getChats")
                .put("chat_list", JSONObject().put("@type", "chatListMain"))
                .put("limit", 200)
        )
    }

    override fun observeMessages(chatId: Long): Flow<List<Message>> =
        messageDao.observeForChat(chatId).map { list -> list.map { it.toDomain() } }

    override suspend fun loadMessages(chatId: Long): List<Message> =
        messageDao.getForChat(chatId).map { it.toDomain() }

    override suspend fun sendText(chatId: Long, text: String): Message? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null

        // Offline-first: the bubble appears immediately from Room and is then
        // reconciled with the message returned by TDLib.
        val local = Message(
            id = tempIds.getAndDecrement(),
            chatId = chatId,
            senderId = 0L,
            senderName = "Вы",
            text = trimmed,
            timestamp = System.currentTimeMillis(),
            isOutgoing = true,
            status = MessageStatus.SENDING,
            contentType = MessageContentType.TEXT
        )
        messageDao.upsert(local.toEntity())
        chatDao.touch(chatId, trimmed, local.timestamp)

        val response = sendRaw(
            JSONObject()
                .put("@type", "sendMessage")
                .put("chat_id", chatId)
                .put(
                    "input_message_content",
                    JSONObject()
                        .put("@type", "inputMessageText")
                        .put(
                            "text",
                            JSONObject().put("@type", "formattedText").put("text", trimmed)
                        )
                )
        )

        val sent = response?.toDomainOrNull()
        if (sent != null) {
            messageDao.deleteById(local.id)
            messageDao.upsert(sent.toEntity())
            chatDao.touch(chatId, sent.text, sent.timestamp)
            return sent
        }

        val status = if (response != null) MessageStatus.SENT else MessageStatus.FAILED
        messageDao.get(local.id)?.let { entity ->
            messageDao.upsert(entity.copy(status = status.name))
        }
        return local.copy(status = status)
    }

    override suspend fun sendMedia(chatId: Long, media: OutgoingMedia): Message? {
        val type = when (media.type) {
            MessageContentType.PHOTO -> "inputMessagePhoto"
            MessageContentType.VIDEO -> "inputMessageVideo"
            MessageContentType.STICKER -> "inputMessageSticker"
            MessageContentType.VOICE -> "inputMessageVoiceNote"
            else -> "inputMessageDocument"
        }
        val content = JSONObject().put("@type", type)
        val inputFile = JSONObject().put("@type", "inputFileLocal").put("path", media.path)
        when (media.type) {
            MessageContentType.PHOTO -> content.put("photo", inputFile)
            MessageContentType.VIDEO -> content.put("video", inputFile)
            MessageContentType.STICKER -> content.put("sticker", inputFile)
            MessageContentType.VOICE -> content
                .put("voice_note", inputFile)
                .put("duration", media.durationSec)
            else -> content.put("document", inputFile)
        }
        if (media.caption.isNotBlank()) {
            content.put(
                "caption",
                JSONObject().put("@type", "formattedText").put("text", media.caption)
            )
        }
        sendRaw(
            JSONObject()
                .put("@type", "sendMessage")
                .put("chat_id", chatId)
                .put("input_message_content", content)
        )
        return null
    }

    override suspend fun deleteMessage(chatId: Long, messageId: Long, forEveryone: Boolean) {
        messageDao.get(messageId)?.let { entity ->
            if (settings.current().archiveEnabled) {
                archiveDao.insert(
                    entity.toDomain().toArchived(
                        if (forEveryone) "deleted_for_everyone" else "deleted_for_me"
                    )
                )
            }
            messageDao.markDeleted(messageId)
        }
        sendRaw(
            JSONObject()
                .put("@type", "deleteMessages")
                .put("chat_id", chatId)
                .put("message_ids", org.json.JSONArray().put(messageId))
                .put("revoke", forEveryone)
        )
    }

    override suspend fun markRead(chatId: Long) {
        chatDao.markRead(chatId)
        sendRaw(
            JSONObject()
                .put("@type", "viewMessages")
                .put("chat_id", chatId)
                .put("message_ids", org.json.JSONArray())
                .put("force_read", true)
        )
    }

    override suspend fun setChatHidden(chatId: Long, hidden: Boolean) {
        chatDao.setHidden(chatId, hidden)
        settings.update { current ->
            current.copy(
                hiddenChatIds = if (hidden) current.hiddenChatIds + chatId
                else current.hiddenChatIds - chatId
            )
        }
    }

    override suspend fun applyProxy(
        enabled: Boolean,
        type: String,
        host: String,
        port: Int,
        secret: String
    ) {
        val proxyType = if (type == "SOCKS5") {
            JSONObject()
                .put("@type", "proxyTypeSocks5")
                .put("username", settings.current().proxyUsername)
                .put("password", settings.current().proxyPassword)
        } else {
            JSONObject().put("@type", "proxyTypeMtproto").put("secret", secret)
        }
        sendRaw(
            JSONObject()
                .put("@type", "addProxy")
                .put("server", host)
                .put("port", port)
                .put("enable", enabled)
                .put("type", proxyType)
        )
        _connection.value = if (enabled) ConnectionState.PROXY else ConnectionState.ONLINE
    }

    override suspend fun setEnergyMode(mode: String) {
        // TDLib network polling is managed by the native client.
    }

    // ---- JSON -> Room mapping ----

    private fun JSONObject.toEntity(): ChatEntity {
        val type = optJSONObject("type")?.optString("@type").orEmpty()
        val chatType = when (type) {
            "chatTypeBasicGroup", "chatTypeSupergroup" -> ChatType.GROUP
            "chatTypeSecret" -> ChatType.PRIVATE
            else -> ChatType.PRIVATE
        }
        val title = optString("title").ifBlank { "Chat" }
        val last = optJSONObject("last_message")
        val content = last?.optJSONObject("content")
        val text = content?.optJSONObject("text")?.optString("text")
            ?: last?.optString("content_type")
            ?: ""
        val positions = optJSONObject("positions")
        return ChatEntity(
            id = optLong("id"),
            title = title,
            type = chatType.name,
            lastMessage = text,
            lastMessageTime = (last?.optLong("date") ?: 0L) * 1000,
            unreadCount = optJSONObject("unread_count")?.optInt("count") ?: optInt("unread_count"),
            pinned = positions?.optBoolean("is_pinned") == true,
            muted = optBoolean("is_muted"),
            hidden = false,
            accent = 0xFF12B8A6,
            folderIdsCsv = "",
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun JSONObject.toDomainOrNull(): Message? {
        val messageId = optLong("id", -1L)
        val chatId = optLong("chat_id", -1L)
        if (messageId < 0 || chatId < 0) return null
        val content = optJSONObject("content")
        val contentText = content?.optJSONObject("text")?.optString("text").orEmpty()
        val caption = content?.optJSONObject("caption")?.optJSONObject("text")
            ?.optString("text").orEmpty()
        val type = when (content?.optString("@type")) {
            "messagePhoto" -> MessageContentType.PHOTO
            "messageVideo" -> MessageContentType.VIDEO
            "messageAnimation" -> MessageContentType.VIDEO
            "messageSticker" -> MessageContentType.STICKER
            "messageVoiceNote" -> MessageContentType.VOICE
            "messageAudio" -> MessageContentType.VOICE
            "messageDocument" -> MessageContentType.FILE
            else -> MessageContentType.TEXT
        }
        val sender = optJSONObject("sender_id")
        val senderId = sender?.optLong("user_id") ?: sender?.optLong("chat_id") ?: 0L
        val isOutgoing = optBoolean("is_outgoing")
        val status = if (isOutgoing) MessageStatus.SENT else MessageStatus.READ
        return Message(
            id = messageId,
            chatId = chatId,
            senderId = senderId,
            senderName = if (isOutgoing) "Вы" else "",
            text = contentText.ifBlank { caption },
            timestamp = optLong("date") * 1000,
            isOutgoing = isOutgoing,
            status = status,
            contentType = type,
            mediaDurationSec = content?.optJSONObject("voice_note")?.optInt("duration") ?: 0
        )
    }
}
