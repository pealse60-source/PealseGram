package com.pealsegram.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: Long,
    val firstName: String,
    val lastName: String,
    val username: String?,
    val phone: String?,
    val isPremium: Boolean,
    val avatarColor: Long,
    val updatedAt: Long
)

@Entity(tableName = "chats", indices = [Index("lastMessageTime")])
data class ChatEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val type: String,
    val lastMessage: String,
    val lastMessageTime: Long,
    val unreadCount: Int,
    val pinned: Boolean,
    val muted: Boolean,
    val hidden: Boolean,
    val accent: Long,
    val folderIdsCsv: String,
    val updatedAt: Long,
    /** Remote avatar URL used by Coil; null falls back to gradient initials. */
    val avatarUrl: String? = null,
    val lastMessageOutgoing: Boolean = false,
    val lastMessageStatus: String? = null,
    val lastMessageType: String = "TEXT"
)

@Entity(tableName = "messages", indices = [Index("chatId"), Index("timestamp")])
data class MessageEntity(
    @PrimaryKey val id: Long,
    val chatId: Long,
    val senderId: Long,
    val senderName: String,
    val text: String,
    val timestamp: Long,
    val isOutgoing: Boolean,
    val status: String,
    val contentType: String,
    val mediaPath: String?,
    val mediaDurationSec: Int,
    val replyToId: Long?,
    val deleted: Boolean
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: Int,
    val title: String,
    val icon: String,
    val chatIdsCsv: String,
    val isDefault: Boolean
)

@Entity(tableName = "archived_messages", indices = [Index("chatId"), Index("archivedAt")])
data class ArchivedMessageEntity(
    @PrimaryKey(autoGenerate = true) val archiveId: Long = 0L,
    val messageId: Long,
    val chatId: Long,
    val senderName: String,
    val text: String,
    val contentType: String,
    val mediaPath: String?,
    val timestamp: Long,
    val archivedAt: Long,
    val reason: String
)

@Entity(tableName = "plugins")
data class PluginEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val version: String,
    val enabled: Boolean,
    val permissionsCsv: String,
    val settingsJson: String,
    val builtIn: Boolean
)

@Entity(tableName = "fonts")
data class FontEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val path: String,
    val addedAt: Long,
    val isSelected: Boolean
)

@Entity(tableName = "layouts")
data class LayoutEntity(
    @PrimaryKey val key: String,
    val payload: String,
    val updatedAt: Long
)
