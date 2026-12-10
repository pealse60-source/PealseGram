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
     * Seeds a small local chat list into Room the first time the app opens.
     * These are honest placeholders for the main screen until TDLib delivers
     * the real dialog list; they use negative ids so they can never collide
     * with Telegram's positive ids.
     */
    suspend fun seedPlaceholderChatsIfEmpty() {
        if (chatDao.getAll().isNotEmpty()) return
        val now = System.currentTimeMillis()
        val chats = listOf(
            Chat(
                id = PLACEHOLDER_SAVED,
                title = "PealseGram",
                type = ChatType.SAVED,
                lastMessage = "Добро пожаловать! Чаты Telegram появятся здесь после синхронизации.",
                lastMessageTime = now - 2 * 60_000,
                unreadCount = 1,
                pinned = true,
                accent = 0xFF0B7A72
            ),
            Chat(
                id = PLACEHOLDER_TEAM,
                title = "Команда PealseGram",
                type = ChatType.GROUP,
                lastMessage = "Сборка с нативной TDLib готова к проверке",
                lastMessageTime = now - 34 * 60_000,
                unreadCount = 3,
                accent = 0xFF3F51B5
            ),
            Chat(
                id = PLACEHOLDER_TIPS,
                title = "Telegram Tips",
                type = ChatType.CHANNEL,
                lastMessage = "Как работают папки и фильтры чатов",
                lastMessageTime = now - 3 * 60 * 60_000,
                unreadCount = 0,
                muted = true,
                accent = 0xFF2196F3
            ),
            Chat(
                id = PLACEHOLDER_ANDROID,
                title = "Android · Compose",
                type = ChatType.CHANNEL,
                lastMessage = "Material 3, анимации и плавные списки",
                lastMessageTime = now - 26 * 60 * 60_000,
                unreadCount = 0,
                accent = 0xFF009688
            )
        )
        chatDao.upsertAll(chats.map { it.toEntity() })
        folderDao.upsertAll(
            listOf(
                Folder(id = 1, title = "Все", icon = "Inbox", isDefault = true),
                Folder(id = 2, title = "Личные", icon = "Person")
            ).map { it.toEntity() }
        )
        messageDao.upsertAll(
            listOf(
                placeholderMessage(
                    PLACEHOLDER_SAVED,
                    "Это локальная заглушка списка чатов. После входа TDLib " +
                        "синхронизирует ваши диалоги.",
                    now - 2 * 60_000
                ),
                placeholderMessage(
                    PLACEHOLDER_TEAM,
                    "Сборка PealseGram готова. Нативная TDLib подключена через JNI.",
                    now - 34 * 60_000
                ),
                placeholderMessage(
                    PLACEHOLDER_TIPS,
                    "Папки помогают разделять личные, рабочие и новостные чаты.",
                    now - 3 * 60 * 60_000
                )
            ).map { it.toEntity() }
        )
    }

    private fun placeholderMessage(chatId: Long, text: String, timestamp: Long): Message =
        Message(
            id = chatId * 1000 - 1,
            chatId = chatId,
            senderName = "PealseGram",
            text = text,
            timestamp = timestamp,
            contentType = MessageContentType.TEXT,
            status = MessageStatus.READ
        )

    private companion object {
        const val PLACEHOLDER_SAVED = -1001L
        const val PLACEHOLDER_TEAM = -1002L
        const val PLACEHOLDER_TIPS = -1003L
        const val PLACEHOLDER_ANDROID = -1004L
    }
}
