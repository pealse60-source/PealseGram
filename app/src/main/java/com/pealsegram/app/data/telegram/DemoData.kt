package com.pealsegram.app.data.telegram

import com.pealsegram.app.domain.model.Chat
import com.pealsegram.app.domain.model.ChatType
import com.pealsegram.app.domain.model.Folder
import com.pealsegram.app.domain.model.Message
import com.pealsegram.app.domain.model.MessageContentType
import com.pealsegram.app.domain.model.MessageStatus

/**
 * Demo credentials are intentionally visible in the UI, because the offline
 * demo client is the default when the native TDLib bridge is not bundled.
 */
object DemoCredentials {
    const val CODE = "12345"
    const val PASSWORD = "pealsegram"
}

object DemoData {

    fun chats(now: Long = System.currentTimeMillis()): List<Chat> = listOf(
        Chat(
            id = 1001, title = "Аня Соколова", type = ChatType.PRIVATE,
            lastMessage = "Договорились, до вечера!", lastMessageTime = now - 2 * 60_000,
            unreadCount = 2, pinned = true, accent = 0xFFE91E63, folderIds = setOf(1, 4)
        ),
        Chat(
            id = 1002, title = "Работа • Design", type = ChatType.GROUP,
            lastMessage = "Макет главного экрана готов ✅", lastMessageTime = now - 11 * 60_000,
            unreadCount = 5, pinned = true, accent = 0xFF3F51B5, folderIds = setOf(2, 4)
        ),
        Chat(
            id = 1003, title = "PealseGram Devs", type = ChatType.GROUP,
            lastMessage = "Сборка APK прошла успешно", lastMessageTime = now - 26 * 60_000,
            unreadCount = 0, accent = 0xFF009688, folderIds = setOf(2)
        ),
        Chat(
            id = 1004, title = "Telegram Tips", type = ChatType.CHANNEL,
            lastMessage = "Новые возможности папок и фильтров", lastMessageTime = now - 49 * 60_000,
            unreadCount = 1, muted = true, accent = 0xFF2196F3, folderIds = setOf(3, 4)
        ),
        Chat(
            id = 1005, title = "Мама", type = ChatType.PRIVATE,
            lastMessage = "Позвони, когда сможешь ❤️", lastMessageTime = now - 74 * 60_000,
            unreadCount = 1, accent = 0xFFFF9800, folderIds = setOf(1, 4)
        ),
        Chat(
            id = 1006, title = "Сохранённые сообщения", type = ChatType.SAVED,
            lastMessage = "Идеи для PealseGram", lastMessageTime = now - 3 * 60 * 60_000,
            unreadCount = 0, accent = 0xFF607D8B, folderIds = setOf(1)
        ),
        Chat(
            id = 1007, title = "Новости технологий", type = ChatType.CHANNEL,
            lastMessage = "ИИ-ассистенты в мессенджерах: тренды 2026",
            lastMessageTime = now - 5 * 60 * 60_000, unreadCount = 8,
            muted = true, accent = 0xFF9C27B0, folderIds = setOf(3, 4)
        ),
        Chat(
            id = 1008, title = "Книжный клуб", type = ChatType.GROUP,
            lastMessage = "Встречаемся в субботу в 18:00", lastMessageTime = now - 8 * 60 * 60_000,
            unreadCount = 0, accent = 0xFF795548, folderIds = setOf(2)
        ),
        Chat(
            id = 1009, title = "Алексей Петров", type = ChatType.PRIVATE,
            lastMessage = "Скинь, пожалуйста, файл ещё раз",
            lastMessageTime = now - 22 * 60 * 60_000, unreadCount = 0,
            accent = 0xFF00BCD4, folderIds = setOf(1)
        ),
        Chat(
            id = 1010, title = "Music Lounge", type = ChatType.CHANNEL,
            lastMessage = "Плейлист недели: late night coding",
            lastMessageTime = now - 27 * 60 * 60_000, unreadCount = 3,
            muted = true, accent = 0xFF673AB7, folderIds = setOf(3, 4)
        ),
        Chat(
            id = 1011, title = "Cinema Club", type = ChatType.GROUP,
            lastMessage = "Обсуждаем финал сезона 🎬",
            lastMessageTime = now - 2 * 24 * 60 * 60_000, unreadCount = 0,
            accent = 0xFFF44336, folderIds = setOf(2)
        ),
        Chat(
            id = 1012, title = "PealseGram News", type = ChatType.CHANNEL,
            lastMessage = "PealseGram 1.0: что нового",
            lastMessageTime = now - 3 * 24 * 60 * 60_000, unreadCount = 0,
            muted = true, accent = 0xFF0B7A72, folderIds = setOf(3)
        )
    )

    fun folders(chats: List<Chat>): List<Folder> = listOf(
        Folder(id = 0, title = "Все", icon = "Inbox", isDefault = true),
        Folder(id = 1, title = "Личные", icon = "Person", chatIds = idsOf(chats, 1)),
        Folder(id = 2, title = "Группы", icon = "Group", chatIds = idsOf(chats, 2)),
        Folder(id = 3, title = "Каналы", icon = "Campaign", chatIds = idsOf(chats, 3)),
        Folder(id = 4, title = "Непрочитанные", icon = "MarkChatUnread", chatIds = idsOf(chats, 4))
    )

    private fun idsOf(chats: List<Chat>, folderId: Int): Set<Long> =
        chats.filter { folderId in it.folderIds }.map { it.id }.toSet()

    fun messages(now: Long = System.currentTimeMillis()): Map<Long, List<Message>> =
        mapOf(
            1001L to thread(1001, "Аня Соколова", now, listOf(
                "Привет! Ты уже видел новый PealseGram?",
                "Да, поставил вчера вечером 😊",
                "Как тебе темы? Особенно AMOLED",
                "Огонь. И пузыри настраиваются как хочешь",
                "Мне ещё редактор интерфейса понравился",
                "Там drag & drop, можно всё переставить",
                "Кстати, не забудь про встречу в 19:00",
                "Договорились, до вечера!"
            )),
            1002L to thread(1002, "Работа • Design", now, listOf(
                "Коллеги, обновил дизайн-систему",
                "Добавил новые токены для тёмной темы",
                "Отлично, посмотрю после обеда",
                "Главный экран стал чище, карточки дышат",
                "Макет главного экрана готов ✅"
            )),
            1003L to thread(1003, "PealseGram Devs", now, listOf(
                "Подключили TDLib через JitPack",
                "Главное — не Maven Central 😄",
                "Room уже кэширует чаты и сообщения",
                "DataStore хранит все настройки",
                "Сборка APK прошла успешно"
            )),
            1004L to thread(1004, "Telegram Tips", now, listOf(
                "Папки помогают разделить работу и личное",
                "Можно закрепить до пяти чатов",
                "Новые возможности папок и фильтров"
            )),
            1005L to thread(1005, "Мама", now, listOf(
                "Сынок, как дела?",
                "Всё хорошо, работаю над приложением",
                "Не забывай отдыхать",
                "Позвони, когда сможешь ❤️"
            )),
            1006L to thread(1006, "Сохранённые сообщения", now, listOf(
                "Идеи для PealseGram:",
                "1. Ghost Mode с PIN",
                "2. Плагины и разрешения",
                "3. ИИ-ассистент в чате",
                "Идеи для PealseGram"
            )),
            1007L to thread(1007, "Новости технологий", now, listOf(
                "Что нового в мире Android",
                "Compose Multiplatform набирает обороты",
                "ИИ-ассистенты в мессенджерах: тренды 2026"
            )),
            1008L to thread(1008, "Книжный клуб", now, listOf(
                "В этом месяце читаем «Проект Хейл Мэри»",
                "Отличный выбор!",
                "Встречаемся в субботу в 18:00"
            )),
            1009L to thread(1009, "Алексей Петров", now, listOf(
                "Привет, глянь макет чата",
                "Выглядит аккуратно",
                "Только статусы сообщений проверь",
                "Скинь, пожалуйста, файл ещё раз"
            )),
            1010L to thread(1010, "Music Lounge", now, listOf(
                "Новый эмбиент-микс уже в канале",
                "Плейлист недели: late night coding"
            )),
            1011L to thread(1011, "Cinema Club", now, listOf(
                "Кто смотрел новый эпизод?",
                "Финал сильно удивил",
                "Обсуждаем финал сезона 🎬"
            )),
            1012L to thread(1012, "PealseGram News", now, listOf(
                "Мы запустили закрытую бету",
                "PealseGram 1.0: что нового"
            ))
        )

    private fun thread(
        chatId: Long,
        senderName: String,
        now: Long,
        texts: List<String>
    ): List<Message> {
        val interval = 4 * 60_000L
        val start = now - texts.size * interval
        return texts.mapIndexed { index, text ->
            val outgoing = index % 3 == 2
            Message(
                id = chatId * 10_000 + index,
                chatId = chatId,
                senderId = if (outgoing) 1L else chatId + 500,
                senderName = if (outgoing) "Вы" else senderName,
                text = text,
                timestamp = start + index * interval,
                isOutgoing = outgoing,
                status = if (outgoing) MessageStatus.READ else MessageStatus.READ,
                contentType = MessageContentType.TEXT
            )
        }
    }
}
