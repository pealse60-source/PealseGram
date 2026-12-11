package com.pealsegram.app.data.local

import com.pealsegram.app.data.local.entity.ArchivedMessageEntity
import com.pealsegram.app.data.local.entity.ChatEntity
import com.pealsegram.app.data.local.entity.FolderEntity
import com.pealsegram.app.data.local.entity.FontEntity
import com.pealsegram.app.data.local.entity.MessageEntity
import com.pealsegram.app.data.local.entity.PluginEntity
import com.pealsegram.app.data.local.entity.UserEntity
import com.pealsegram.app.domain.model.Chat
import com.pealsegram.app.domain.model.ChatType
import com.pealsegram.app.domain.model.Folder
import com.pealsegram.app.domain.model.Message
import com.pealsegram.app.domain.model.MessageContentType
import com.pealsegram.app.domain.model.MessageStatus
import com.pealsegram.app.domain.model.User

fun ChatEntity.toDomain(): Chat = Chat(
    id = id,
    title = title,
    type = runCatching { ChatType.valueOf(type) }.getOrDefault(ChatType.PRIVATE),
    lastMessage = lastMessage,
    lastMessageTime = lastMessageTime,
    unreadCount = unreadCount,
    pinned = pinned,
    muted = muted,
    hidden = hidden,
    accent = accent,
    folderIds = folderIdsCsv.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet(),
    avatarUrl = avatarUrl,
    lastMessageOutgoing = lastMessageOutgoing,
    lastMessageStatus = lastMessageStatus?.let {
        runCatching { MessageStatus.valueOf(it) }.getOrNull()
    },
    lastMessageType = runCatching { MessageContentType.valueOf(lastMessageType) }
        .getOrDefault(MessageContentType.TEXT)
)

fun Chat.toEntity(updatedAt: Long = System.currentTimeMillis()): ChatEntity = ChatEntity(
    id = id,
    title = title,
    type = type.name,
    lastMessage = lastMessage,
    lastMessageTime = lastMessageTime,
    unreadCount = unreadCount,
    pinned = pinned,
    muted = muted,
    hidden = hidden,
    accent = accent,
    folderIdsCsv = folderIds.sorted().joinToString(","),
    updatedAt = updatedAt,
    avatarUrl = avatarUrl,
    lastMessageOutgoing = lastMessageOutgoing,
    lastMessageStatus = lastMessageStatus?.name,
    lastMessageType = lastMessageType.name
)

fun MessageEntity.toDomain(): Message = Message(
    id = id,
    chatId = chatId,
    senderId = senderId,
    senderName = senderName,
    text = text,
    timestamp = timestamp,
    isOutgoing = isOutgoing,
    status = runCatching { MessageStatus.valueOf(status) }.getOrDefault(MessageStatus.SENT),
    contentType = runCatching { MessageContentType.valueOf(contentType) }
        .getOrDefault(MessageContentType.TEXT),
    mediaPath = mediaPath,
    mediaDurationSec = mediaDurationSec,
    replyToId = replyToId,
    deleted = deleted
)

fun Message.toEntity(): MessageEntity = MessageEntity(
    id = id,
    chatId = chatId,
    senderId = senderId,
    senderName = senderName,
    text = text,
    timestamp = timestamp,
    isOutgoing = isOutgoing,
    status = status.name,
    contentType = contentType.name,
    mediaPath = mediaPath,
    mediaDurationSec = mediaDurationSec,
    replyToId = replyToId,
    deleted = deleted
)

fun FolderEntity.toDomain(): Folder = Folder(
    id = id,
    title = title,
    icon = icon,
    isDefault = isDefault,
    chatIds = chatIdsCsv.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()
)

fun Folder.toEntity(): FolderEntity = FolderEntity(
    id = id,
    title = title,
    icon = icon,
    chatIdsCsv = chatIds.sorted().joinToString(","),
    isDefault = isDefault
)

fun User.toEntity(): UserEntity = UserEntity(
    id = id,
    firstName = firstName,
    lastName = lastName,
    username = username,
    phone = phone,
    isPremium = isPremium,
    avatarColor = avatarColor,
    updatedAt = System.currentTimeMillis()
)

fun UserEntity.toDomain(): User = User(
    id = id,
    firstName = firstName,
    lastName = lastName,
    username = username,
    phone = phone,
    isPremium = isPremium,
    avatarColor = avatarColor
)

fun Message.toArchived(reason: String): ArchivedMessageEntity = ArchivedMessageEntity(
    messageId = id,
    chatId = chatId,
    senderName = senderName,
    text = text,
    contentType = contentType.name,
    mediaPath = mediaPath,
    timestamp = timestamp,
    archivedAt = System.currentTimeMillis(),
    reason = reason
)

fun PluginEntity.toDomain(): com.pealsegram.app.domain.model.PluginInfo =
    com.pealsegram.app.domain.model.PluginInfo(
        id = id,
        name = name,
        description = description,
        version = version,
        enabled = enabled,
        permissions = permissionsCsv.split(',').filter { it.isNotBlank() }.toSet(),
        settingsJson = settingsJson,
        builtIn = builtIn
    )

fun FontEntity.toDomain(): com.pealsegram.app.domain.model.FontInfo =
    com.pealsegram.app.domain.model.FontInfo(
        id = id,
        displayName = displayName,
        path = path,
        isSelected = isSelected
    )
