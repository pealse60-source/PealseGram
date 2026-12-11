package com.pealsegram.app.data.telegram

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.Log
import com.pealsegram.app.BuildConfig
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Production adapter over [TdLibGateway].
 *
 * Auth and every other query use TDLib's asynchronous JSON protocol: requests
 * carry a unique `@extra` value and the matching response is completed by the
 * update collector. Room mirrors chats/messages so the Compose UI stays
 * offline-first while TDLib keeps the list updated in real time.
 */
class TdLibTelegramClient(
    private val context: Context,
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
    private val requestIds = AtomicLong()
    private val pending = ConcurrentHashMap<String, CompletableDeferred<JSONObject>>()
    private val senderNames = ConcurrentHashMap<Long, String>()
    private val downloads = ConcurrentHashMap<Int, DownloadTarget>()
    private val placeholdersCleared = AtomicBoolean(false)

    @Volatile
    private var initialized = false

    @Volatile
    private var demoMode = false

    @Volatile
    private var apiId: Int = 0

    @Volatile
    private var apiHash: String = ""

    @Volatile
    private var activeProxyId: Int = 0

    private data class ParsedMessage(
        val message: Message,
        val fileId: Int? = null
    )

    private data class DownloadTarget(
        val chatId: Long,
        val messageId: Long
    )

    private class TdRequestException(val error: TdError) :
        IllegalStateException(TdErrorMapper.userMessage(error))

    // ---------------------------------------------------------------- lifecycle

    override suspend fun initialize() {
        if (demoMode) {
            _authState.value = AuthState.Ready
            return
        }
        if (initialized) return
        val current = settings.current()
        apiId = current.telegramApiId.takeIf { it > 0 } ?: BuildConfig.TELEGRAM_API_ID
        apiHash = current.telegramApiHash.ifBlank { BuildConfig.TELEGRAM_API_HASH }
        if (apiId <= 0 || apiHash.isBlank()) {
            _authState.value = AuthState.WaitingPhone(
                error = "Не заданы api_id и api_hash Telegram. Откройте «API-доступ» " +
                    "на этом экране или в настройках соединения."
            )
            return
        }
        if (!gateway.isNativeAvailable) {
            _authState.value = AuthState.WaitingPhone(
                error = "Не удалось загрузить нативную TDLib: в APK нет " +
                    "libtdjson.so для вашей архитектуры. Переустановите сборку " +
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
            gateway.updates.collect { update ->
                runCatching { handleUpdate(update) }
                    .onFailure { Log.w(TAG, "Update failed: ${it.message}") }
            }
        }
        sendOneWay(JSONObject().put("@type", "getAuthorizationState"))
    }

    private fun resetClient() {
        initialized = false
        activeProxyId = 0
        pending.values.forEach { it.cancel() }
        pending.clear()
        downloads.clear()
        gateway.close()
    }

    // ---------------------------------------------------------------- requests

    private suspend fun request(payload: JSONObject, timeoutMs: Long = 45_000): JSONObject {
        val extra = "pg-${requestIds.incrementAndGet()}"
        payload.put("@extra", extra)
        val deferred = CompletableDeferred<JSONObject>()
        pending[extra] = deferred
        try {
            val sent = gateway.send(payload.toString())
            if (!sent.ok) {
                throw TdRequestException(
                    TdErrorMapper.fromCode(sent.code, sent.message.orEmpty())
                )
            }
            val response = withTimeoutOrNull(timeoutMs) { deferred.await() }
                ?: throw TdRequestException(
                    TdError(TdErrorKind.NETWORK, 0, "Таймаут ответа TDLib")
                )
            if (response.optString("@type") == "error") {
                throw TdRequestException(
                    TdErrorMapper.fromCode(
                        response.optInt("code"),
                        response.optString("message")
                    )
                )
            }
            return response
        } finally {
            pending.remove(extra)
        }
    }

    /** Fire-and-forget requests used for state changes whose response is not needed. */
    private fun sendOneWay(payload: JSONObject) {
        scope.launch {
            runCatching { gateway.send(payload.toString()) }
                .onFailure { Log.w(TAG, "TDLib request failed: ${it.message}") }
        }
    }

    private suspend fun authRequest(payload: JSONObject): JSONObject? = try {
        request(payload)
    } catch (error: TdRequestException) {
        applyAuthError(error.error)
        throw error
    }

    private suspend fun handleUpdate(raw: String) {
        val json = JSONObject(raw)
        val type = json.optString("@type")

        val extra = json.optString("@extra")
        if (extra.isNotBlank()) {
            val deferred = pending.remove(extra)
            if (deferred != null) {
                deferred.complete(json)
                return
            }
        }

        if (type == "error") {
            val error = TdErrorMapper.fromCode(json.optInt("code"), json.optString("message"))
            // A late error without @extra is either an auth problem or a
            // harmless background failure; never kick a signed-in user out.
            applyAuthError(error)
            return
        }

        when (type) {
            "updateAuthorizationState" -> {
                val state = json.optJSONObject("authorization_state") ?: return
                handleAuthorizationState(state)
            }
            "updateConnectionState" -> {
                _connection.value = when (json.optJSONObject("state")?.optString("@type")) {
                    "connectionStateReady" -> ConnectionState.ONLINE
                    "connectionStateConnecting",
                    "connectionStateConnectingToProxy",
                    "connectionStateUpdating" -> ConnectionState.CONNECTING
                    "connectionStateWaitingForNetwork" -> ConnectionState.OFFLINE
                    else -> ConnectionState.OFFLINE
                }
            }
            "updateNewChat" -> {
                val chat = json.optJSONObject("chat") ?: return
                val id = chat.optLong("id")
                if (id > 0 && placeholdersCleared.compareAndSet(false, true)) {
                    chatDao.deletePlaceholders()
                    messageDao.deletePlaceholders()
                }
                if (id > 0) chatDao.upsert(chat.toChatEntity())
            }
            "updateChatTitle" -> {
                val chat = chatDao.get(json.optLong("chat_id")) ?: return
                chatDao.upsert(chat.copy(title = json.optString("title").ifBlank { chat.title }))
            }
            "updateChatLastMessage" -> {
                val chat = chatDao.get(json.optLong("chat_id")) ?: return
                val last = json.optJSONObject("last_message")
                val positions = json.optJSONArray("positions")
                chatDao.upsert(
                    chat.copy(
                        lastMessage = last?.contentPreview() ?: chat.lastMessage,
                        lastMessageTime = (last?.optLong("date") ?: 0L) * 1000,
                        pinned = positions?.isPinned() ?: chat.pinned
                    )
                )
            }
            "updateChatPosition" -> {
                val chat = chatDao.get(json.optLong("chat_id")) ?: return
                val position = json.optJSONObject("position")
                chatDao.upsert(chat.copy(pinned = position?.optBoolean("is_pinned") == true))
            }
            "updateChatReadInbox" -> {
                val chat = chatDao.get(json.optLong("chat_id")) ?: return
                chatDao.upsert(
                    chat.copy(unreadCount = json.optInt("unread_count"))
                )
                if (json.optInt("unread_count") == 0) chatDao.markRead(chat.id)
            }
            "updateChatIsMarkedAsUnread" -> {
                val chat = chatDao.get(json.optLong("chat_id")) ?: return
                if (json.optBoolean("is_marked_as_unread")) {
                    chatDao.upsert(chat.copy(unreadCount = maxOf(chat.unreadCount, 1)))
                }
            }
            "updateDeleteChat" -> chatDao.delete(json.optLong("chat_id"))
            "updateNewMessage" -> {
                val message = json.optJSONObject("message") ?: return
                val parsed = message.toParsedOrNull() ?: return
                val mapped = parsed.message
                messageDao.upsert(mapped.toEntity())
                chatDao.touch(mapped.chatId, mapped.text, mapped.timestamp)
                if (!mapped.isOutgoing) {
                    val chat = chatDao.get(mapped.chatId)
                    if (chat != null) {
                        chatDao.upsert(chat.copy(unreadCount = chat.unreadCount + 1))
                    }
                }
                resolveSender(mapped.senderId, mapped.id)
                scheduleMedia(parsed)
            }
            "updateMessageContent" -> {
                val messageId = json.optLong("message_id")
                val entity = messageDao.get(messageId) ?: return
                val content = json.optJSONObject("new_content") ?: return
                val parsed = jsonObjectMessage(
                    messageId = messageId,
                    chatId = entity.chatId,
                    content = content,
                    isOutgoing = entity.isOutgoing,
                    date = entity.timestamp / 1000,
                    senderId = entity.senderId
                ) ?: return
                messageDao.updateContent(
                    id = messageId,
                    text = parsed.message.text,
                    type = parsed.message.contentType.name,
                    path = parsed.message.mediaPath ?: entity.mediaPath,
                    duration = parsed.message.mediaDurationSec
                )
                scheduleMedia(parsed)
            }
            "updateMessageSendSucceeded" -> {
                val oldId = json.optLong("old_message_id")
                val message = json.optJSONObject("message") ?: return
                val parsed = message.toParsedOrNull() ?: return
                if (oldId != parsed.message.id) messageDao.deleteById(oldId)
                messageDao.upsert(parsed.message.toEntity())
                chatDao.touch(
                    parsed.message.chatId,
                    parsed.message.text,
                    parsed.message.timestamp
                )
                scheduleMedia(parsed)
            }
            "updateMessageSendFailed" -> {
                val oldId = json.optLong("old_message_id")
                messageDao.updateStatus(oldId, MessageStatus.FAILED.name)
            }
            "updateMessageSendAcknowledged" -> {
                messageDao.updateStatus(
                    json.optLong("message_id"),
                    MessageStatus.SENT.name
                )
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
                                    if (json.optBoolean("is_permanent")) {
                                        "deleted_for_everyone"
                                    } else {
                                        "deleted_for_me"
                                    }
                                )
                            )
                        }
                        messageDao.markDeleted(id)
                    }
                }
                val chat = chatDao.get(chatId)
                if (chat != null) chatDao.markRead(chatId)
            }
            "updateFile" -> handleFileUpdate(json.optJSONObject("file") ?: return)
            "updateUser" -> {
                val user = json.optJSONObject("user") ?: return
                val id = user.optLong("id")
                if (id > 0) senderNames[id] = user.displayName()
            }
            "updateOption", "updateChatDraftMessage", "updateChatOnlineMemberCount",
            "updateChatNotificationSettings", "updateMessageEdited",
            "updateMessageInteractionInfo", "updateChatAction" -> Unit
        }
    }

    private suspend fun handleAuthorizationState(state: JSONObject) {
        when (state.optString("@type")) {
            "authorizationStateWaitTdlibParameters" -> {
                if (apiId <= 0 || apiHash.isBlank()) {
                    _authState.value = AuthState.WaitingPhone(
                        error = "Не заданы api_id и api_hash Telegram."
                    )
                    return
                }
                sendOneWay(
                    JSONObject()
                        .put("@type", "setTdlibParameters")
                        .put("use_test_dc", false)
                        .put("database_directory", File(context.filesDir, "tdlib/db").also { it.mkdirs() }.absolutePath)
                        .put("files_directory", File(context.filesDir, "tdlib/files").also { it.mkdirs() }.absolutePath)
                        .put("database_encryption_key", "")
                        .put("use_file_database", true)
                        .put("use_chat_info_database", true)
                        .put("use_message_database", true)
                        .put("use_secret_chats", true)
                        .put("api_id", apiId)
                        .put("api_hash", apiHash)
                        .put("system_language_code", "ru")
                        .put("device_model", Build.MODEL ?: "Android")
                        .put("system_version", Build.VERSION.RELEASE ?: "Android")
                        .put("application_version", BuildConfig.VERSION_NAME)
                )
            }
            "authorizationStateWaitEncryptionKey" -> {
                sendOneWay(
                    JSONObject()
                        .put("@type", "checkDatabaseEncryptionKey")
                        .put("encryption_key", "")
                )
            }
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
            "authorizationStateWaitRegistration" -> {
                _authState.value = AuthState.WaitingPhone(
                    error = "Регистрация новых аккаунтов в PealseGram недоступна. " +
                        "Войдите в существующий аккаунт через официальный клиент."
                )
            }
            "authorizationStateReady" -> {
                settings.saveSession(phone.value.ifBlank {
                    settings.current().lastPhone.orEmpty()
                })
                _authState.value = AuthState.Ready
                _connection.value = ConnectionState.ONLINE
                scope.launch {
                    runCatching { refreshChats() }
                    runCatching { applySavedProxy() }
                    runCatching { registerStoredPushToken() }
                }
            }
            "authorizationStateLoggingOut",
            "authorizationStateClosing" -> _connection.value = ConnectionState.OFFLINE
            "authorizationStateClosed" -> {
                settings.clearSession()
                resetClient()
                _authState.value = AuthState.WaitingPhone()
                // TDLib closes the client after logOut; recreate it so the user
                // can sign in with another number without restarting the app.
                scope.launch {
                    delay(300)
                    runCatching { initialize() }
                }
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
            else -> current
        }
    }

    // -------------------------------------------------------------------- auth

    override suspend fun submitPhone(phone: String) {
        this.phone.value = phone
        authRequest(
            JSONObject()
                .put("@type", "setAuthenticationPhoneNumber")
                .put("phone_number", phone)
                .put(
                    "settings",
                    JSONObject()
                        .put("@type", "phoneNumberAuthenticationSettings")
                        .put("allow_flash_call", false)
                        .put("allow_missed_call", false)
                        .put("is_current_phone_number", false)
                        .put("has_unknown_phone_number", false)
                        .put("allow_sms_retriever_api", false)
                        .put("firebase_authentication_settings", JSONObject.NULL)
                        .put("authentication_tokens", JSONArray())
                )
        )
    }

    override suspend fun submitCode(code: String) {
        authRequest(JSONObject().put("@type", "checkAuthenticationCode").put("code", code))
    }

    override suspend fun submitPassword(password: String) {
        authRequest(
            JSONObject()
                .put("@type", "checkAuthenticationPassword")
                .put("password", password)
        )
    }

    override suspend fun logout() {
        if (!demoMode) {
            runCatching {
                request(JSONObject().put("@type", "logOut"), timeoutMs = 10_000)
            }
        }
        demoMode = false
        settings.clearSession()
        _authState.value = AuthState.WaitingPhone()
    }

    override suspend fun enterDemoMode() {
        // The UI is driven entirely by seeded Room rows; native TDLib is never
        // started, so a device without api_id/api_hash can still explore every
        // screen while the real backend is being wired up.
        demoMode = true
        initialized = false
        _connection.value = ConnectionState.OFFLINE
        _authState.value = AuthState.Ready
    }

    // ------------------------------------------------------------------- chats

    override suspend fun refreshChats() {
        if (demoMode) return
        request(
            JSONObject()
                .put("@type", "getChats")
                .put("chat_list", JSONObject().put("@type", "chatListMain"))
                .put("limit", 200)
        )
    }

    override fun observeMessages(chatId: Long): Flow<List<Message>> =
        messageDao.observeForChat(chatId).map { list -> list.map { it.toDomain() } }

    override suspend fun loadMessages(chatId: Long): List<Message> {
        if (demoMode) return messageDao.getForChat(chatId).map { it.toDomain() }
        sendOneWay(JSONObject().put("@type", "openChat").put("chat_id", chatId))
        val response = runCatching {
            request(
                JSONObject()
                    .put("@type", "getChatHistory")
                    .put("chat_id", chatId)
                    .put("from_message_id", 0)
                    .put("offset", 0)
                    .put("limit", 60)
                    .put("only_local", false)
            )
        }.getOrNull() ?: return messageDao.getForChat(chatId).map { it.toDomain() }

        val array = response.optJSONArray("messages") ?: return emptyList()
        val loaded = mutableListOf<Message>()
        for (i in array.length() - 1 downTo 0) {
            val parsed = array.optJSONObject(i)?.toParsedOrNull() ?: continue
            messageDao.upsert(parsed.message.toEntity())
            loaded += parsed.message
            scheduleMedia(parsed)
        }
        return loaded.sortedBy { it.timestamp }
    }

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
        if (demoMode) {
            messageDao.updateStatus(local.id, MessageStatus.SENT.name)
            chatDao.get(chatId)?.let { chat ->
                chatDao.upsert(
                    chat.copy(
                        lastMessage = trimmed,
                        lastMessageTime = local.timestamp,
                        lastMessageOutgoing = true,
                        lastMessageStatus = MessageStatus.SENT.name,
                        lastMessageType = MessageContentType.TEXT.name
                    )
                )
            }
            return local.copy(status = MessageStatus.SENT)
        }

        val response = try {
            request(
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
                            .put("link_preview_options", JSONObject.NULL)
                            .put("clear_draft", false)
                    )
            )
        } catch (error: TdRequestException) {
            messageDao.updateStatus(local.id, MessageStatus.FAILED.name)
            throw error
        }

        val sent = response.optJSONObject("message")?.toParsedOrNull()?.message
        if (sent != null) {
            messageDao.deleteById(local.id)
            messageDao.upsert(sent.toEntity())
            chatDao.touch(chatId, sent.text, sent.timestamp)
            return sent
        }

        messageDao.updateStatus(local.id, MessageStatus.SENT.name)
        return local.copy(status = MessageStatus.SENT)
    }

    override suspend fun sendMedia(chatId: Long, media: OutgoingMedia): Message? {
        val file = File(media.path)
        if (!file.isFile) throw IllegalArgumentException("Файл вложения не найден")

        val local = Message(
            id = tempIds.getAndDecrement(),
            chatId = chatId,
            senderId = 0L,
            senderName = "Вы",
            text = media.caption,
            timestamp = System.currentTimeMillis(),
            isOutgoing = true,
            status = MessageStatus.SENDING,
            contentType = media.type,
            mediaPath = media.path,
            mediaDurationSec = media.durationSec
        )
        messageDao.upsert(local.toEntity())
        chatDao.touch(chatId, media.caption.ifBlank { media.type.preview() }, local.timestamp)
        if (demoMode) {
            messageDao.updateStatus(local.id, MessageStatus.SENT.name)
            chatDao.get(chatId)?.let { chat ->
                chatDao.upsert(
                    chat.copy(
                        lastMessage = media.caption.ifBlank { media.type.preview() },
                        lastMessageTime = local.timestamp,
                        lastMessageOutgoing = true,
                        lastMessageStatus = MessageStatus.SENT.name,
                        lastMessageType = media.type.name
                    )
                )
            }
            return local.copy(status = MessageStatus.SENT)
        }

        val inputFile = JSONObject().put("@type", "inputFileLocal").put("path", media.path)
        val dimensions = withContext(Dispatchers.IO) { probeMedia(file, media.type) }
        val content = when (media.type) {
            MessageContentType.PHOTO -> JSONObject()
                .put("@type", "inputMessagePhoto")
                .put(
                    "photo",
                    JSONObject()
                        .put("@type", "inputPhoto")
                        .put("photo", inputFile)
                        .put("thumbnail", JSONObject.NULL)
                        .put("video", JSONObject.NULL)
                        .put("added_sticker_file_ids", JSONArray())
                        .put("width", dimensions.width)
                        .put("height", dimensions.height)
                )
                .put("caption", formattedCaption(media.caption))
                .put("show_caption_above_media", false)
                .put("self_destruct_type", JSONObject.NULL)
                .put("has_spoiler", false)
            MessageContentType.STICKER -> JSONObject()
                .put("@type", "inputMessageSticker")
                .put("sticker", inputFile)
                .put("thumbnail", JSONObject.NULL)
                .put("width", dimensions.width)
                .put("height", dimensions.height)
                .put("emoji", "")
            MessageContentType.VIDEO -> JSONObject()
                .put("@type", "inputMessageVideo")
                .put(
                    "video",
                    JSONObject()
                        .put("@type", "inputVideo")
                        .put("video", inputFile)
                        .put("thumbnail", JSONObject.NULL)
                        .put("cover", JSONObject.NULL)
                        .put("start_timestamp", 0)
                        .put("added_sticker_file_ids", JSONArray())
                        .put("duration", dimensions.durationSec)
                        .put("width", dimensions.width)
                        .put("height", dimensions.height)
                        .put("supports_streaming", true)
                )
                .put("caption", formattedCaption(media.caption))
                .put("show_caption_above_media", false)
                .put("self_destruct_type", JSONObject.NULL)
                .put("has_spoiler", false)
            MessageContentType.VOICE -> JSONObject()
                .put("@type", "inputMessageVoiceNote")
                .put("voice_note", inputFile)
                .put(
                    "duration",
                    if (dimensions.durationSec > 0) dimensions.durationSec else media.durationSec
                )
                .put("waveform", "")
                .put("caption", formattedCaption(media.caption))
                .put("self_destruct_type", JSONObject.NULL)
            else -> JSONObject()
                .put("@type", "inputMessageDocument")
                .put(
                    "document",
                    JSONObject()
                        .put("@type", "inputDocument")
                        .put("document", inputFile)
                        .put("thumbnail", JSONObject.NULL)
                        .put("disable_content_type_detection", false)
                )
                .put("caption", formattedCaption(media.caption))
        }

        val response = try {
            request(
                JSONObject()
                    .put("@type", "sendMessage")
                    .put("chat_id", chatId)
                    .put("input_message_content", content)
            )
        } catch (error: TdRequestException) {
            messageDao.updateStatus(local.id, MessageStatus.FAILED.name)
            throw error
        }

        val sent = response.optJSONObject("message")?.toParsedOrNull()?.message
        if (sent != null) {
            val hydrated = sent.copy(
                text = sent.text.ifBlank { media.caption },
                mediaPath = media.path,
                mediaDurationSec = if (sent.mediaDurationSec > 0) {
                    sent.mediaDurationSec
                } else {
                    media.durationSec
                }
            )
            messageDao.deleteById(local.id)
            messageDao.upsert(hydrated.toEntity())
            chatDao.touch(
                chatId,
                hydrated.text.ifBlank { media.type.preview() },
                hydrated.timestamp
            )
            return hydrated
        }

        messageDao.updateStatus(local.id, MessageStatus.SENT.name)
        return local.copy(status = MessageStatus.SENT)
    }

    override suspend fun deleteMessage(chatId: Long, messageId: Long, forEveryone: Boolean) {
        val entity = messageDao.get(messageId)
        if (entity != null && settings.current().archiveEnabled) {
            archiveDao.insert(
                entity.toDomain().toArchived(
                    if (forEveryone) "deleted_for_everyone" else "deleted_for_me"
                )
            )
        }
        messageDao.markDeleted(messageId)
        runCatching {
            request(
                JSONObject()
                    .put("@type", "deleteMessages")
                    .put("chat_id", chatId)
                    .put("message_ids", JSONArray().put(messageId))
                    .put("revoke", forEveryone)
            )
        }
    }

    override suspend fun markRead(chatId: Long) {
        val last = messageDao.getForChat(chatId).lastOrNull { it.id > 0 }
        chatDao.markRead(chatId)
        if (last != null) {
            runCatching {
                request(
                    JSONObject()
                        .put("@type", "viewMessages")
                        .put("chat_id", chatId)
                        .put("message_ids", JSONArray().put(last.id))
                        .put("force_read", true)
                )
            }
        }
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

    // ----------------------------------------------------------------- proxies

    override suspend fun applyProxy(
        enabled: Boolean,
        type: String,
        host: String,
        port: Int,
        secret: String
    ) {
        if (!enabled) {
            runCatching { request(JSONObject().put("@type", "disableProxy")) }
            activeProxyId = 0
            settings.update { it.copy(proxyEnabled = false) }
            _connection.value = ConnectionState.ONLINE
            return
        }
        require(host.isNotBlank()) { "Укажите сервер прокси" }
        require(port in 1..65535) { "Некорректный порт прокси" }

        val proxyType = if (type == "SOCKS5") {
            JSONObject()
                .put("@type", "proxyTypeSocks5")
                .put("username", settings.current().proxyUsername)
                .put("password", settings.current().proxyPassword)
        } else {
            require(secret.isNotBlank()) { "Укажите MTProto secret" }
            JSONObject().put("@type", "proxyTypeMtproto").put("secret", secret)
        }
        request(
            JSONObject()
                .put("@type", "addProxy")
                .put("server", host)
                .put("port", port)
                .put("enable", true)
                .put("type", proxyType)
        ).let { proxy ->
            activeProxyId = proxy.optInt("id", activeProxyId)
        }
        settings.update {
            it.copy(
                proxyEnabled = true,
                proxyType = if (type == "SOCKS5") {
                    com.pealsegram.app.domain.model.ProxyType.SOCKS5
                } else {
                    com.pealsegram.app.domain.model.ProxyType.MT_PROTO
                }
            )
        }
        _connection.value = ConnectionState.PROXY
    }

    private suspend fun applySavedProxy() {
        val current = settings.current()
        if (!current.proxyEnabled || current.proxyHost.isBlank() || current.proxyPort == 0) return
        runCatching {
            applyProxy(
                enabled = true,
                type = current.proxyType.name,
                host = current.proxyHost,
                port = current.proxyPort,
                secret = current.proxySecret
            )
        }.onFailure { Log.w(TAG, "Saved proxy was not applied: ${it.message}") }
    }

    override suspend fun setEnergyMode(mode: String) {
        // Network polling is driven by the native TDLib client. The mode only
        // affects UI animation and background work.
    }

    override suspend fun pingProxy(): Long {
        if (activeProxyId == 0) {
            error("Прокси не включён. Сохраните параметры и повторите проверку.")
        }
        val started = System.currentTimeMillis()
        val response = request(
            JSONObject()
                .put("@type", "pingProxy")
                .put("proxy_id", activeProxyId),
            timeoutMs = 20_000
        )
        val seconds = response.optDouble("seconds", -1.0)
        return if (seconds >= 0.0) {
            (seconds * 1000.0).toLong().coerceAtLeast(1L)
        } else {
            (System.currentTimeMillis() - started).coerceAtLeast(1L)
        }
    }

    // ------------------------------------------------------------------ pushes

    override suspend fun registerPushToken(token: String) {
        settings.update { it.copy(fcmToken = token) }
        if (_authState.value !is AuthState.Ready || token.isBlank()) return
        sendRegisterDevice(token)
    }

    private suspend fun registerStoredPushToken() {
        val token = settings.current().fcmToken
        if (token.isNotBlank()) {
            runCatching { sendRegisterDevice(token) }
        }
    }

    private suspend fun sendRegisterDevice(token: String) {
        request(
            JSONObject()
                .put("@type", "registerDevice")
                .put(
                    "device_token",
                    JSONObject()
                        .put("@type", "deviceTokenFirebaseCloudMessaging")
                        .put("token", token)
                        .put("encrypt", false)
                )
                .put("other_user_ids", JSONArray())
        )
    }

    override suspend fun processPush(payload: String) {
        if (payload.isBlank()) return
        if (!initialized) runCatching { initialize() }
        sendOneWay(
            JSONObject()
                .put("@type", "processPushNotification")
                .put("payload", payload)
        )
    }

    // ------------------------------------------------------------ update files

    private fun handleFileUpdate(file: JSONObject) {
        val fileId = file.optInt("id", -1)
        if (fileId < 0) return
        val target = downloads[fileId] ?: return
        val local = file.optJSONObject("local") ?: return
        if (!local.optBoolean("is_downloading_completed")) return
        val path = local.optString("path").takeIf { it.isNotBlank() } ?: return
        downloads.remove(fileId)
        scope.launch {
            messageDao.updateMediaPath(target.messageId, path)
            chatDao.touch(target.chatId, "Медиа", System.currentTimeMillis())
        }
    }

    private suspend fun scheduleMedia(parsed: ParsedMessage) {
        val fileId = parsed.fileId ?: return
        val existing = parsed.message.mediaPath
        if (!existing.isNullOrBlank() && File(existing).exists()) return
        if (!shouldAutoload(parsed.message.contentType)) return
        downloads[fileId] = DownloadTarget(parsed.message.chatId, parsed.message.id)
        scope.launch {
            runCatching {
                request(
                    JSONObject()
                        .put("@type", "downloadFile")
                        .put("file_id", fileId)
                        .put("priority", 16)
                        .put("offset", 0)
                        .put("limit", 0)
                        .put("synchronous", false),
                    timeoutMs = 20_000
                )
            }.onFailure { downloads.remove(fileId) }
        }
    }

    private suspend fun shouldAutoload(type: MessageContentType): Boolean {
        val current = settings.current()
        return when (type) {
            MessageContentType.PHOTO -> current.autoloadPhotos
            MessageContentType.VIDEO -> current.autoloadVideos
            MessageContentType.VOICE -> current.autoloadVoice
            MessageContentType.STICKER -> true
            else -> false
        }
    }

    private suspend fun resolveSender(senderId: Long, messageId: Long) {
        if (senderId <= 0) return
        val cached = senderNames[senderId]
        if (cached != null) {
            if (cached.isNotBlank()) messageDao.updateSenderName(messageId, cached)
            return
        }
        scope.launch {
            runCatching {
                val user = request(JSONObject().put("@type", "getUser").put("user_id", senderId))
                val name = user.displayName()
                if (name.isNotBlank()) {
                    senderNames[senderId] = name
                    messageDao.updateSenderName(messageId, name)
                }
            }
        }
    }

    // ----------------------------------------------------------- JSON mapping

    private fun JSONObject.toChatEntity(): ChatEntity {
        val chatType = when (optJSONObject("type")?.optString("@type")) {
            "chatTypeBasicGroup", "chatTypeSupergroup" -> ChatType.GROUP
            "chatTypeSecret" -> ChatType.PRIVATE
            else -> ChatType.PRIVATE
        }
        val last = optJSONObject("last_message")
        val positions = optJSONArray("positions")
        val muted = (optJSONObject("notification_settings")?.optInt("mute_for", 0) ?: 0) > 0
        return ChatEntity(
            id = optLong("id"),
            title = optString("title").ifBlank { "Chat" },
            type = chatType.name,
            lastMessage = last?.contentPreview().orEmpty(),
            lastMessageTime = (last?.optLong("date") ?: 0L) * 1000,
            unreadCount = optInt("unread_count", 0),
            pinned = positions?.isPinned() ?: false,
            muted = muted,
            hidden = false,
            accent = accentFor(optLong("id")),
            folderIdsCsv = "",
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun JSONObject.toParsedOrNull(): ParsedMessage? {
        val messageId = optLong("id", -1L)
        val chatId = optLong("chat_id", -1L)
        if (messageId < 0 || chatId < 0) return null
        val content = optJSONObject("content") ?: return null
        val sender = optJSONObject("sender_id")
        val senderId = sender?.optLong("user_id") ?: sender?.optLong("chat_id") ?: 0L
        return jsonObjectMessage(
            messageId = messageId,
            chatId = chatId,
            content = content,
            isOutgoing = optBoolean("is_outgoing"),
            date = optLong("date"),
            senderId = senderId
        )
    }

    private fun jsonObjectMessage(
        messageId: Long,
        chatId: Long,
        content: JSONObject,
        isOutgoing: Boolean,
        date: Long,
        senderId: Long
    ): ParsedMessage? {
        val type = when (content.optString("@type")) {
            "messagePhoto" -> MessageContentType.PHOTO
            "messageVideo", "messageAnimation" -> MessageContentType.VIDEO
            "messageSticker" -> MessageContentType.STICKER
            "messageVoiceNote", "messageAudio" -> MessageContentType.VOICE
            "messageDocument" -> MessageContentType.FILE
            else -> MessageContentType.TEXT
        }
        val text = content.optJSONObject("text")?.optString("text")
            ?: content.optJSONObject("caption")?.optJSONObject("text")?.optString("text")
            ?: ""
        val file = content.mediaFile()
        val duration = content.optJSONObject("voice_note")?.optInt("duration")
            ?: content.optJSONObject("video")?.optInt("duration")
            ?: content.optJSONObject("audio")?.optInt("duration")
            ?: 0
        val message = Message(
            id = messageId,
            chatId = chatId,
            senderId = senderId,
            senderName = when {
                isOutgoing -> "Вы"
                senderId > 0 -> senderNames[senderId].orEmpty()
                else -> ""
            },
            text = text,
            timestamp = date * 1000,
            isOutgoing = isOutgoing,
            status = if (isOutgoing) MessageStatus.SENT else MessageStatus.READ,
            contentType = type,
            mediaPath = file?.localPath(),
            mediaDurationSec = duration
        )
        return ParsedMessage(message, file?.optInt("id", -1)?.takeIf { it > 0 })
    }

    private fun JSONObject.contentPreview(): String {
        val content = optJSONObject("content") ?: return ""
        val text = content.optJSONObject("text")?.optString("text")
            ?: content.optJSONObject("caption")?.optJSONObject("text")?.optString("text")
        if (!text.isNullOrBlank()) return text
        return when (content.optString("@type")) {
            "messagePhoto" -> "📷 Фото"
            "messageVideo", "messageAnimation" -> "🎬 Видео"
            "messageSticker" -> "Стикер"
            "messageVoiceNote" -> "🎤 Голосовое"
            "messageAudio" -> "🎵 Аудио"
            "messageDocument" -> "📎 Файл"
            "messagePoll" -> "📊 Опрос"
            "messageLocation" -> "📍 Геолокация"
            else -> ""
        }
    }

    private fun JSONObject.mediaFile(): JSONObject? {
        val type = optString("@type")
        val file = when (type) {
            "messagePhoto" -> {
                val sizes = optJSONObject("photo")?.optJSONArray("sizes") ?: return null
                var best: JSONObject? = null
                var bestArea = 0
                for (i in 0 until sizes.length()) {
                    val photo = sizes.optJSONObject(i)?.optJSONObject("photo") ?: continue
                    val area = sizes.optJSONObject(i).optInt("width") *
                        sizes.optJSONObject(i).optInt("height")
                    if (area >= bestArea) {
                        bestArea = area
                        best = photo
                    }
                }
                best
            }
            "messageVideo" -> optJSONObject("video")?.optJSONObject("video")
            "messageAnimation" -> optJSONObject("animation")?.optJSONObject("animation")
            "messageSticker" -> optJSONObject("sticker")?.optJSONObject("sticker")
            "messageVoiceNote" -> optJSONObject("voice_note")?.optJSONObject("voice")
            "messageAudio" -> optJSONObject("audio")?.optJSONObject("audio")
            "messageDocument" -> optJSONObject("document")?.optJSONObject("document")
            else -> null
        }
        return file
    }

    private fun JSONObject.localPath(): String? {
        val local = optJSONObject("local") ?: return null
        if (!local.optBoolean("is_downloading_completed")) return null
        return local.optString("path").takeIf { it.isNotBlank() && File(it).exists() }
    }

    private fun JSONArray.isPinned(): Boolean {
        for (i in 0 until length()) {
            val position = optJSONObject(i) ?: continue
            if (position.optBoolean("is_pinned")) return true
            if (position.optString("list") == "chatListMain" && position.optLong("order") != 0L) {
                return true
            }
        }
        return false
    }

    private fun JSONObject.displayName(): String {
        val first = optString("first_name")
        val last = optString("last_name")
        return listOf(first, last)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { optString("username") }
    }

    private fun formattedCaption(caption: String): JSONObject =
        JSONObject()
            .put("@type", "formattedText")
            .put("text", caption)

    private fun MessageContentType.preview(): String = when (this) {
        MessageContentType.PHOTO -> "📷 Фото"
        MessageContentType.VIDEO -> "🎬 Видео"
        MessageContentType.STICKER -> "Стикер"
        MessageContentType.VOICE -> "🎤 Голосовое"
        MessageContentType.FILE -> "📎 Файл"
        else -> ""
    }

    private data class MediaDimensions(
        val width: Int,
        val height: Int,
        val durationSec: Int
    )

    private fun probeMedia(file: File, type: MessageContentType): MediaDimensions {
        return when (type) {
            MessageContentType.VIDEO -> {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    val width = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 0
                    val height = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 0
                    val duration = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()?.div(1000)?.toInt() ?: 0
                    MediaDimensions(width, height, duration)
                } finally {
                    runCatching { retriever.release() }
                }
            }
            MessageContentType.VOICE -> {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    val duration = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()?.div(1000)?.toInt() ?: 0
                    MediaDimensions(0, 0, duration)
                } finally {
                    runCatching { retriever.release() }
                }
            }
            else -> {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, options)
                MediaDimensions(
                    width = options.outWidth.coerceAtLeast(1),
                    height = options.outHeight.coerceAtLeast(1),
                    durationSec = 0
                )
            }
        }
    }

    private fun accentFor(chatId: Long): Long {
        val palette = longArrayOf(
            0xFF12B8A6, 0xFF0B7A72, 0xFF3F51B5, 0xFF673AB7,
            0xFFE91E63, 0xFF009688, 0xFF795548, 0xFF263238
        )
        val index = ((chatId xor (chatId ushr 32)).toInt() and Int.MAX_VALUE) % palette.size
        return palette[index]
    }

    private companion object {
        const val TAG = "TdLibTelegramClient"
    }
}
