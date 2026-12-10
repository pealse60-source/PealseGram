package com.pealsegram.app.data.archive

import com.pealsegram.app.data.local.dao.ArchiveDao
import com.pealsegram.app.data.local.dao.MessageDao
import com.pealsegram.app.data.local.entity.ArchivedMessageEntity
import com.pealsegram.app.data.local.toArchived
import com.pealsegram.app.data.local.toDomain
import com.pealsegram.app.domain.model.ArchivedMessage
import com.pealsegram.app.domain.model.Message
import com.pealsegram.app.domain.model.MessageContentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ArchiveRepository(
    private val archiveDao: ArchiveDao,
    private val messageDao: MessageDao
) {
    val archived: Flow<List<ArchivedMessage>> =
        archiveDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun forChat(chatId: Long): Flow<List<ArchivedMessage>> =
        archiveDao.observeForChat(chatId).map { list -> list.map { it.toDomain() } }

    suspend fun search(query: String): List<ArchivedMessage> =
        archiveDao.search(query).map { it.toDomain() }

    suspend fun archive(message: Message, reason: String) {
        archiveDao.insert(message.toArchived(reason))
    }

    suspend fun archiveDeleted(messageId: Long, reason: String): Boolean {
        val entity = messageDao.get(messageId) ?: return false
        archiveDao.insert(entity.toDomain().toArchived(reason))
        messageDao.markDeleted(messageId)
        return true
    }

    suspend fun delete(archiveId: Long) = archiveDao.delete(archiveId)

    suspend fun clearOlderThan(days: Int) {
        val cutoff = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        archiveDao.deleteOlderThan(cutoff)
    }

    suspend fun clearAll() = archiveDao.clear()
}

private fun ArchivedMessageEntity.toDomain(): ArchivedMessage = ArchivedMessage(
    archiveId = archiveId,
    messageId = messageId,
    chatId = chatId,
    senderName = senderName,
    text = text,
    contentType = runCatching { MessageContentType.valueOf(contentType) }
        .getOrDefault(MessageContentType.TEXT),
    mediaPath = mediaPath,
    timestamp = timestamp,
    archivedAt = archivedAt,
    reason = reason
)
