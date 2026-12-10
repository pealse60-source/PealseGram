package com.pealsegram.app.data.repository

import com.pealsegram.app.data.local.dao.ChatDao
import com.pealsegram.app.data.local.dao.FolderDao
import com.pealsegram.app.data.local.toDomain
import com.pealsegram.app.data.local.toEntity
import com.pealsegram.app.domain.model.Chat
import com.pealsegram.app.domain.model.Folder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChatRepository(
    private val chatDao: ChatDao,
    private val folderDao: FolderDao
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
}
