package com.pealsegram.app.data.telegram

import com.pealsegram.app.data.local.dao.ArchiveDao
import com.pealsegram.app.data.local.dao.ChatDao
import com.pealsegram.app.data.local.dao.FolderDao
import com.pealsegram.app.data.local.dao.MessageDao
import com.pealsegram.app.data.local.toArchived
import com.pealsegram.app.data.local.toDomain
import com.pealsegram.app.data.local.toEntity
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.domain.model.Chat
import com.pealsegram.app.domain.model.Folder
import com.pealsegram.app.domain.model.Message
import com.pealsegram.app.domain.model.MessageContentType
import com.pealsegram.app.domain.model.MessageStatus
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

/**
 * Offline Telegram client. It exercises the whole UI, Room cache, archive,
 * media and settings stack without requiring the native TDLib library.
 */
class DemoTelegramClient(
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

    override val isDemo: Boolean = true

    override val chats: StateFlow<List<Chat>> = chatDao.observeAll()
        .map { entities -> entities.map { it.toDomain() } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val folders: StateFlow<List<Folder>> = folderDao.observeAll()
        .map { entities -> entities.map { it.toDomain() } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private var pendingPhone: String = ""
    private var codeAttempts: Int = 0

    override suspend fun initialize() {
        _connection.value = ConnectionState.CONNECTING
        seedCache()
        delay(420)
        _connection.value = ConnectionState.ONLINE
        val current = settings.current()
        pendingPhone = current.lastPhone.orEmpty()
        _authState.value = if (current.sessionActive) AuthState.Ready else AuthState.WaitingPhone()
    }

    private suspend fun seedCache() {
        if (chatDao.getAll().isEmpty()) {
            val chats = DemoData.chats()
            chatDao.upsertAll(chats.map { it.toEntity() })
            folderDao.upsertAll(DemoData.folders(chats).map { it.toEntity() })
        }
        DemoData.messages().forEach { (chatId, messages) ->
            if (messageDao.getForChat(chatId).isEmpty()) {
                messageDao.upsertAll(messages.map { it.toEntity() })
            }
        }
    }

    override suspend fun submitPhone(phone: String) {
        val normalized = phone.filter { it.isDigit() || it == '+' }
        _authState.value = AuthState.WaitingPhone()
        delay(500)
        if (normalized.count { it.isDigit() } < 8) {
            _authState.value = AuthState.WaitingPhone(
                error = "Введите номер в международном формате, например +7 999 123-45-67"
            )
            return
        }
        pendingPhone = normalized
        _authState.value = AuthState.WaitingCode(phone = normalized)
    }

    override suspend fun submitCode(code: String) {
        delay(450)
        when {
            code.length < 5 -> {
                _authState.value = AuthState.WaitingCode(
                    phone = pendingPhone,
                    error = "Код состоит из 5 цифр"
                )
            }
            code != DemoCredentials.CODE -> {
                codeAttempts++
                val flood = if (codeAttempts >= 3) {
                    codeAttempts = 0
                    15
                } else {
                    0
                }
                _authState.value = AuthState.WaitingCode(
                    phone = pendingPhone,
                    error = "Неверный код. Demo-код: ${DemoCredentials.CODE}",
                    floodWaitSeconds = flood
                )
            }
            else -> {
                codeAttempts = 0
                if (pendingPhone.endsWith("7")) {
                    _authState.value = AuthState.WaitingPassword(hint = "подсказка: pealsegram")
                } else {
                    finishLogin()
                }
            }
        }
    }

    override suspend fun submitPassword(password: String) {
        delay(450)
        if (password == DemoCredentials.PASSWORD) {
            finishLogin()
        } else {
            _authState.value = AuthState.WaitingPassword(
                hint = "подсказка: pealsegram",
                error = "Неверный пароль двухэтапной проверки"
            )
        }
    }

    private suspend fun finishLogin() {
        settings.saveSession(pendingPhone)
        _authState.value = AuthState.Ready
        _connection.value = ConnectionState.ONLINE
    }

    override suspend fun logout() {
        settings.clearSession()
        _authState.value = AuthState.WaitingPhone()
    }

    override suspend fun refreshChats() {
        _connection.value = ConnectionState.CONNECTING
        delay(300)
        _connection.value = ConnectionState.ONLINE
    }

    override fun observeMessages(chatId: Long): Flow<List<Message>> =
        messageDao.observeForChat(chatId).map { list -> list.map { it.toDomain() } }

    override suspend fun loadMessages(chatId: Long): List<Message> =
        messageDao.getForChat(chatId).map { it.toDomain() }

    override suspend fun sendText(chatId: Long, text: String): Message? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val message = newOutgoing(chatId, trimmed, MessageContentType.TEXT)
        withContext(Dispatchers.IO) {
            messageDao.upsert(message.toEntity())
            chatDao.touch(chatId, trimmed, message.timestamp)
        }
        animateStatuses(message)
        return message
    }

    override suspend fun sendMedia(chatId: Long, media: OutgoingMedia): Message? {
        val message = newOutgoing(
            chatId = chatId,
            text = media.caption.ifBlank { media.type.displayName() },
            type = media.type
        ).copy(mediaPath = media.path, mediaDurationSec = media.durationSec)
        withContext(Dispatchers.IO) {
            messageDao.upsert(message.toEntity())
            chatDao.touch(chatId, message.text, message.timestamp)
        }
        animateStatuses(message)
        return message
    }

    private fun newOutgoing(
        chatId: Long,
        text: String,
        type: MessageContentType
    ): Message = Message(
        id = System.currentTimeMillis() * 1000 + (0..999).random(),
        chatId = chatId,
        senderId = 1L,
        senderName = "Вы",
        text = text,
        timestamp = System.currentTimeMillis(),
        isOutgoing = true,
        status = MessageStatus.SENDING,
        contentType = type
    )

    private fun animateStatuses(message: Message) {
        scope.launch {
            delay(450)
            updateStatus(message.id, MessageStatus.SENT)
            delay(900)
            updateStatus(message.id, MessageStatus.DELIVERED)
            delay(1400)
            updateStatus(message.id, MessageStatus.READ)
        }
    }

    private suspend fun updateStatus(messageId: Long, status: MessageStatus) {
        val entity = messageDao.get(messageId) ?: return
        messageDao.upsert(entity.copy(status = status.name))
    }

    override suspend fun deleteMessage(chatId: Long, messageId: Long, forEveryone: Boolean) {
        val entity = messageDao.get(messageId) ?: return
        val settingsNow = settings.current()
        if (settingsNow.archiveEnabled) {
            archiveDao.insert(entity.toDomain().toArchived(if (forEveryone) "deleted_for_everyone" else "deleted_for_me"))
        }
        messageDao.markDeleted(messageId)
        val chat = chatDao.get(chatId)
        if (chat != null && chat.lastMessageTime <= entity.timestamp) {
            val remaining = messageDao.getForChat(chatId)
                .filterNot { it.deleted }
                .maxByOrNull { it.timestamp }
            chatDao.touch(chatId, remaining?.text ?: "Сообщение удалено", remaining?.timestamp ?: 0L)
        }
    }

    override suspend fun markRead(chatId: Long) {
        chatDao.markRead(chatId)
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
        _connection.value = if (enabled) ConnectionState.PROXY else ConnectionState.ONLINE
    }

    override suspend fun setEnergyMode(mode: String) {
        // Demo transport has no background polling; nothing to throttle here.
    }
}

fun MessageContentType.displayName(): String = when (this) {
    MessageContentType.TEXT -> "Текст"
    MessageContentType.PHOTO -> "Фото"
    MessageContentType.VIDEO -> "Видео"
    MessageContentType.STICKER -> "Стикер"
    MessageContentType.VOICE -> "Голосовое сообщение"
    MessageContentType.FILE -> "Файл"
    MessageContentType.SYSTEM -> "Системное"
}
