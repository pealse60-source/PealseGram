package com.pealsegram.app.domain.model

/** Domain models shared by the data, domain and ui layers. */

data class User(
    val id: Long,
    val firstName: String,
    val lastName: String = "",
    val username: String? = null,
    val phone: String? = null,
    val isPremium: Boolean = false,
    val avatarColor: Long = 0L
) {
    val displayName: String
        get() = listOf(firstName, lastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { username ?: "PealseGram" }

    val initials: String
        get() = displayName
            .split(' ')
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "P" }
}

enum class ChatType { PRIVATE, GROUP, CHANNEL, SAVED }

data class Chat(
    val id: Long,
    val title: String,
    val type: ChatType = ChatType.PRIVATE,
    val lastMessage: String = "",
    val lastMessageTime: Long = 0L,
    val unreadCount: Int = 0,
    val pinned: Boolean = false,
    val muted: Boolean = false,
    val folderIds: Set<Int> = emptySet(),
    val hidden: Boolean = false,
    val accent: Long = 0xFF12B8A6,
    val avatarUrl: String? = null,
    val lastMessageOutgoing: Boolean = false,
    val lastMessageStatus: MessageStatus? = null,
    val lastMessageType: MessageContentType = MessageContentType.TEXT
) {
    val initials: String
        get() = title.split(' ')
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "P" }
}

data class Folder(
    val id: Int,
    val title: String,
    val icon: String = "",
    val chatIds: Set<Long> = emptySet(),
    val isDefault: Boolean = false
)

enum class MessageStatus { SENDING, SENT, DELIVERED, READ, FAILED }

enum class MessageContentType { TEXT, PHOTO, VIDEO, STICKER, VOICE, FILE, SYSTEM }

data class Message(
    val id: Long,
    val chatId: Long,
    val senderId: Long = 0L,
    val senderName: String = "",
    val text: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isOutgoing: Boolean = false,
    val status: MessageStatus = MessageStatus.SENT,
    val contentType: MessageContentType = MessageContentType.TEXT,
    val mediaPath: String? = null,
    val mediaDurationSec: Int = 0,
    val replyToId: Long? = null,
    val deleted: Boolean = false
)
