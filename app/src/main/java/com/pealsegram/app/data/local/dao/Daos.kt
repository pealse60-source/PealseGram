package com.pealsegram.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.pealsegram.app.data.local.entity.ArchivedMessageEntity
import com.pealsegram.app.data.local.entity.ChatEntity
import com.pealsegram.app.data.local.entity.FolderEntity
import com.pealsegram.app.data.local.entity.FontEntity
import com.pealsegram.app.data.local.entity.LayoutEntity
import com.pealsegram.app.data.local.entity.MessageEntity
import com.pealsegram.app.data.local.entity.PluginEntity
import com.pealsegram.app.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY firstName COLLATE NOCASE")
    fun observeAll(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE id = :id")
    suspend fun get(id: Long): UserEntity?

    @Upsert
    suspend fun upsertAll(users: List<UserEntity>)

    @Query("DELETE FROM users")
    suspend fun clear()
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats ORDER BY pinned DESC, lastMessageTime DESC")
    fun observeAll(): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chats ORDER BY pinned DESC, lastMessageTime DESC")
    suspend fun getAll(): List<ChatEntity>

    @Query("SELECT * FROM chats WHERE id = :chatId")
    suspend fun get(chatId: Long): ChatEntity?

    @Upsert
    suspend fun upsert(chat: ChatEntity)

    @Upsert
    suspend fun upsertAll(chats: List<ChatEntity>)

    @Query("UPDATE chats SET hidden = :hidden WHERE id = :chatId")
    suspend fun setHidden(chatId: Long, hidden: Boolean)

    @Query("UPDATE chats SET lastMessage = :text, lastMessageTime = :time WHERE id = :chatId")
    suspend fun touch(chatId: Long, text: String, time: Long)

    @Query("UPDATE chats SET unreadCount = 0 WHERE id = :chatId")
    suspend fun markRead(chatId: Long)

    @Query("SELECT * FROM chats WHERE hidden = 1 ORDER BY lastMessageTime DESC")
    fun observeHidden(): Flow<List<ChatEntity>>

    @Query("DELETE FROM chats WHERE id = :chatId")
    suspend fun delete(chatId: Long)

    @Query("DELETE FROM chats WHERE id < 0")
    suspend fun deletePlaceholders()

    @Query("DELETE FROM chats")
    suspend fun clear()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    fun observeForChat(chatId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    suspend fun getForChat(chatId: Long): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE id = :messageId")
    suspend fun get(messageId: Long): MessageEntity?

    @Query("SELECT * FROM messages WHERE text LIKE '%' || :query || '%' ORDER BY timestamp DESC LIMIT 200")
    suspend fun search(query: String): List<MessageEntity>

    @Upsert
    suspend fun upsert(message: MessageEntity)

    @Upsert
    suspend fun upsertAll(messages: List<MessageEntity>)

    @Query("UPDATE messages SET deleted = 1, text = '' WHERE id = :messageId")
    suspend fun markDeleted(messageId: Long)

    @Query("DELETE FROM messages WHERE chatId = :chatId")
    suspend fun clearChat(chatId: Long)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM messages WHERE chatId < 0")
    suspend fun deletePlaceholders()

    @Query("UPDATE messages SET mediaPath = :path WHERE id = :id")
    suspend fun updateMediaPath(id: Long, path: String)

    @Query("UPDATE messages SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("UPDATE messages SET senderName = :name WHERE id = :id")
    suspend fun updateSenderName(id: Long, name: String)

    @Query(
        "UPDATE messages SET text = :text, contentType = :type, " +
            "mediaPath = :path, mediaDurationSec = :duration WHERE id = :id"
    )
    suspend fun updateContent(
        id: Long,
        text: String,
        type: String,
        path: String?,
        duration: Int
    )
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY id ASC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY id ASC")
    suspend fun getAll(): List<FolderEntity>

    @Upsert
    suspend fun upsertAll(folders: List<FolderEntity>)

    @Upsert
    suspend fun upsert(folder: FolderEntity)

    @Query("DELETE FROM folders")
    suspend fun clear()
}

@Dao
interface ArchiveDao {
    @Query("SELECT * FROM archived_messages ORDER BY archivedAt DESC")
    fun observeAll(): Flow<List<ArchivedMessageEntity>>

    @Query("SELECT * FROM archived_messages WHERE chatId = :chatId ORDER BY archivedAt DESC")
    fun observeForChat(chatId: Long): Flow<List<ArchivedMessageEntity>>

    @Query("SELECT * FROM archived_messages WHERE text LIKE '%' || :query || '%' ORDER BY archivedAt DESC LIMIT 300")
    suspend fun search(query: String): List<ArchivedMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ArchivedMessageEntity): Long

    @Query("DELETE FROM archived_messages WHERE archivedAt < :olderThan")
    suspend fun deleteOlderThan(olderThan: Long)

    @Query("DELETE FROM archived_messages WHERE archiveId = :archiveId")
    suspend fun delete(archiveId: Long)

    @Query("DELETE FROM archived_messages")
    suspend fun clear()
}

@Dao
interface PluginDao {
    @Query("SELECT * FROM plugins ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<PluginEntity>>

    @Query("SELECT * FROM plugins")
    suspend fun getAll(): List<PluginEntity>

    @Upsert
    suspend fun upsertAll(plugins: List<PluginEntity>)

    @Query("UPDATE plugins SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("UPDATE plugins SET settingsJson = :json WHERE id = :id")
    suspend fun setSettings(id: String, json: String)
}

@Dao
interface FontDao {
    @Query("SELECT * FROM fonts ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FontEntity>>

    @Query("SELECT * FROM fonts WHERE isSelected = 1 LIMIT 1")
    suspend fun selected(): FontEntity?

    @Upsert
    suspend fun upsert(font: FontEntity)

    @Query("UPDATE fonts SET isSelected = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun select(id: String)

    @Query("DELETE FROM fonts WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface LayoutDao {
    @Query("SELECT * FROM layouts WHERE key = :key")
    fun observe(key: String): Flow<LayoutEntity?>

    @Query("SELECT * FROM layouts WHERE key = :key")
    suspend fun get(key: String): LayoutEntity?

    @Upsert
    suspend fun upsert(layout: LayoutEntity)
}
