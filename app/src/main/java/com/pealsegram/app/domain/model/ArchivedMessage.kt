package com.pealsegram.app.domain.model

data class ArchivedMessage(
    val archiveId: Long,
    val messageId: Long,
    val chatId: Long,
    val senderName: String,
    val text: String,
    val contentType: MessageContentType,
    val mediaPath: String?,
    val timestamp: Long,
    val archivedAt: Long,
    val reason: String
)
