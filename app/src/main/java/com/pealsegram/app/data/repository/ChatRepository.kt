package com.pealsegram.app.data.repository

import com.pealsegram.app.data.local.dao.ChatDao
import com.pealsegram.app.data.local.dao.FolderDao
import com.pealsegram.app.data.local.dao.MessageDao
import com.pealsegram.app.data.local.toDomain
import com.pealsegram.app.data.local.toEntity
import com.pealsegram.app.domain.model.Chat
import com.pealsegram.app.domain.model.ChatType
import com.pealsegram.app.domain.model.Folder
import com.pealsegram.app.domain.model.Message
import com.pealsegram.app.domain.model.MessageContentType
import com.pealsegram.app.domain.model.MessageStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChatRepository(
    private val chatDao: ChatDao,
    private val folderDao: FolderDao,
    private val messageDao: MessageDao
) {
    fun observeChats(includeHidden: Boolean = false): Flow<List<Chat>> =
        chatDao.observeAll().map { entities ->
            entities.map { it.toDomain() }.filter { includeHidden || !it.hidden }
        }

    fun observeHiddenChats(): Flow<List<Chat>> =
        chatDao.observeHidden().map { list -> list.map { it.toDomain() } }

    fun observeFolders(): Flow<List<Folder>> =
        folderDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun setHidden(chatId: Long, hidden: Boolean) = chatDao.setHidden(chatId, hidden)

    suspend fun saveFolder(folder: Folder) = folderDao.upsert(folder.toEntity())

    suspend fun renameChat(chatId: Long, title: String) {
        val chat = chatDao.get(chatId) ?: return
        chatDao.upsert(chat.copy(title = title))
    }

    suspend fun chatsSnapshot(): List<Chat> =
        chatDao.getAll().map { it.toDomain() }

    /**
     * Seeds a small, fully local demo dataset the first time the app opens.
     * Real TDLib traffic is disabled until api_id/api_hash are configured, so
     * every screen can be developed and reviewed against these five chats.
     *
     * The ids are negative on purpose: Telegram chat ids are positive, so demo
     * rows can never collide with ids delivered by TDLib later.
     */
    suspend fun seedDemoDataIfEmpty() {
        if (chatDao.getAll().isNotEmpty()) return
        val now = System.currentTimeMillis()
        val chats = listOf(
            Chat(
                id = DEMO_ALICE,
                title = "Алиса",
                type = ChatType.PRIVATE,
                lastMessage = "Созвонимся в 19:00?",
                lastMessageTime = now - 3 * 60_000,
                unreadCount = 2,
                pinned = true,
                accent = 0xFFE91E63,
                avatarUrl = "https://i.pravatar.cc/300?img=47",
                folderIds = setOf(FOLDER_PERSONAL)
            ),
            Chat(
                id = DEMO_TEAM,
                title = "Команда PealseGram",
                type = ChatType.GROUP,
                lastMessage = "Сборка готова 🚀",
                lastMessageTime = now - 18 * 60_000,
                unreadCount = 4,
                accent = 0xFF3F51B5,
                avatarUrl = "https://picsum.photos/seed/pealse-team/300",
                folderIds = setOf(FOLDER_GROUPS),
                lastMessageOutgoing = true,
                lastMessageStatus = MessageStatus.READ
            ),
            Chat(
                id = DEMO_SASHA,
                title = "Саша",
                type = ChatType.PRIVATE,
                lastMessage = "📷 Фото",
                lastMessageTime = now - 55 * 60_000,
                unreadCount = 0,
                accent = 0xFF009688,
                avatarUrl = "https://i.pravatar.cc/300?img=12",
                folderIds = setOf(FOLDER_PERSONAL),
                lastMessageOutgoing = true,
                lastMessageStatus = MessageStatus.READ,
                lastMessageType = MessageContentType.PHOTO
            ),
            Chat(
                id = DEMO_TIPS,
                title = "Telegram Tips",
                type = ChatType.CHANNEL,
                lastMessage = "🎨 Стикер",
                lastMessageTime = now - 5 * 60 * 60_000,
                unreadCount = 0,
                muted = true,
                accent = 0xFF2196F3,
                avatarUrl = "https://picsum.photos/seed/telegram-tips/300",
                folderIds = setOf(FOLDER_CHANNELS),
                lastMessageType = MessageContentType.STICKER
            ),
            Chat(
                id = DEMO_WORK,
                title = "Работа",
                type = ChatType.GROUP,
                lastMessage = "Отправил документы",
                lastMessageTime = now - 26 * 60 * 60_000,
                unreadCount = 0,
                accent = 0xFFFF7043,
                avatarUrl = "https://i.pravatar.cc/300?img=33",
                folderIds = setOf(FOLDER_GROUPS),
                lastMessageOutgoing = true,
                lastMessageStatus = MessageStatus.SENT
            )
        )
        chatDao.upsertAll(chats.map { it.toEntity() })
        folderDao.upsertAll(
            listOf(
                Folder(id = FOLDER_ALL, title = "Все", icon = "Inbox", isDefault = true),
                Folder(id = FOLDER_PERSONAL, title = "Личные", icon = "Person"),
                Folder(id = FOLDER_GROUPS, title = "Группы", icon = "Group"),
                Folder(id = FOLDER_CHANNELS, title = "Каналы", icon = "Campaign")
            ).map { it.toEntity() }
        )
        messageDao.upsertAll(
            listOf(
                // Алиса — обычная текстовая переписка.
                demoMessage(DEMO_ALICE, 1, "Алиса", "Привет! Ты уже видел новый дизайн PealseGram?", now - 42 * 60_000),
                demoMessage(DEMO_ALICE, 2, "Вы", "Да, пузыри и анимации выглядят отлично", now - 39 * 60_000, outgoing = true, status = MessageStatus.READ),
                demoMessage(DEMO_ALICE, 3, "Вы", "Скинь, пожалуйста, макет", now - 8 * 60_000, outgoing = true, status = MessageStatus.DELIVERED),
                demoMessage(DEMO_ALICE, 4, "Алиса", "Созвонимся в 19:00?", now - 3 * 60_000),

                // Команда PealseGram — групповой чат с прочитанными галочками.
                demoMessage(DEMO_TEAM, 1, "Команда", "Сборка с нативной TDLib готова к проверке", now - 2 * 60 * 60_000),
                demoMessage(DEMO_TEAM, 2, "Вы", "Проверяю логи и миграции Room", now - 60 * 60_000, outgoing = true, status = MessageStatus.READ),
                demoMessage(DEMO_TEAM, 3, "Команда", "Не забудьте про seed-данные для UI", now - 20 * 60_000),
                demoMessage(DEMO_TEAM, 4, "Вы", "Сборка готова 🚀", now - 18 * 60_000, outgoing = true, status = MessageStatus.READ),

                // Саша — последнее сообщение с фотографией.
                demoMessage(DEMO_SASHA, 1, "Саша", "Посмотри, какой закат сегодня", now - 2 * 60 * 60_000),
                demoMessage(
                    DEMO_SASHA, 2, "Вы", "Вечерний закат", now - 55 * 60_000,
                    outgoing = true, status = MessageStatus.READ,
                    contentType = MessageContentType.PHOTO,
                    mediaPath = "https://picsum.photos/seed/pealse-sunset/900/600"
                ),

                // Telegram Tips — стикер в канале.
                demoMessage(DEMO_TIPS, 1, "Telegram Tips", "Папки помогают разделять личные и рабочие чаты", now - 7 * 60 * 60_000),
                demoMessage(
                    DEMO_TIPS, 2, "Telegram Tips", "🎉", now - 5 * 60 * 60_000,
                    contentType = MessageContentType.STICKER
                ),

                // Работа — исходящее сообщение, которое ещё не прочитали.
                demoMessage(DEMO_WORK, 1, "Руководитель", "Нужны документы до вечера", now - 28 * 60 * 60_000),
                demoMessage(DEMO_WORK, 2, "Вы", "Отправил документы", now - 26 * 60 * 60_000, outgoing = true, status = MessageStatus.SENT)
            ).map { it.toEntity() }
        )
    }

    private fun demoMessage(
        chatId: Long,
        index: Int,
        sender: String,
        text: String,
        timestamp: Long,
        outgoing: Boolean = false,
        status: MessageStatus = if (outgoing) MessageStatus.SENT else MessageStatus.READ,
        contentType: MessageContentType = MessageContentType.TEXT,
        mediaPath: String? = null,
        durationSec: Int = 0
    ): Message = Message(
        id = chatId * 1000 - index,
        chatId = chatId,
        senderName = sender,
        text = text,
        timestamp = timestamp,
        isOutgoing = outgoing,
        contentType = contentType,
        status = status,
        mediaPath = mediaPath,
        mediaDurationSec = durationSec
    )

    private companion object {
        const val DEMO_ALICE = -1001L
        const val DEMO_TEAM = -1002L
        const val DEMO_SASHA = -1003L
        const val DEMO_TIPS = -1004L
        const val DEMO_WORK = -1005L

        const val FOLDER_ALL = 1
        const val FOLDER_PERSONAL = 2
        const val FOLDER_GROUPS = 3
        const val FOLDER_CHANNELS = 4
    }
}
