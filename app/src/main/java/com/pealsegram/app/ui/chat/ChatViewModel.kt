package com.pealsegram.app.ui.chat

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pealsegram.app.data.ServiceLocator
import com.pealsegram.app.data.ai.AiAssistant
import com.pealsegram.app.data.media.MediaRepository
import com.pealsegram.app.data.settings.AppSettings
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.data.telegram.OutgoingMedia
import com.pealsegram.app.data.telegram.TelegramClient
import com.pealsegram.app.domain.model.Chat
import com.pealsegram.app.domain.model.Message
import com.pealsegram.app.domain.model.MessageContentType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChatUiState(
    val chat: Chat? = null,
    val messages: List<Message> = emptyList(),
    val draft: String = "",
    val sending: Boolean = false,
    val error: String? = null,
    val aiLoading: Boolean = false,
    val aiTitle: String? = null,
    val aiResult: String? = null,
    val settings: AppSettings = AppSettings(),
    val archivedNotice: String? = null
)

class ChatViewModel(
    private val chatId: Long,
    private val client: TelegramClient,
    private val settingsRepository: SettingsRepository,
    private val mediaRepository: MediaRepository,
    private val aiAssistant: AiAssistant
) : ViewModel() {

    private val draft = MutableStateFlow("")
    private val local = MutableStateFlow(LocalState())

    private data class LocalState(
        val sending: Boolean = false,
        val error: String? = null,
        val aiLoading: Boolean = false,
        val aiTitle: String? = null,
        val aiResult: String? = null,
        val archivedNotice: String? = null
    )

    private data class Base(
        val chats: List<Chat>,
        val messages: List<Message>,
        val settings: AppSettings
    )

    val state: StateFlow<ChatUiState> = combine(
        client.chats,
        client.observeMessages(chatId),
        settingsRepository.settings,
        draft,
        local
    ) { chats, messages, settings, draftText, localState ->
        ChatUiState(
            chat = chats.firstOrNull { it.id == chatId },
            messages = messages.filterNot { it.deleted },
            draft = draftText,
            sending = localState.sending,
            error = localState.error,
            aiLoading = localState.aiLoading,
            aiTitle = localState.aiTitle,
            aiResult = localState.aiResult,
            settings = settings,
            archivedNotice = localState.archivedNotice
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChatUiState())

    init {
        viewModelScope.launch {
            runCatching { client.loadMessages(chatId) }
                .onFailure { error ->
                    local.value = local.value.copy(
                        error = error.message ?: "Не удалось загрузить историю"
                    )
                }
            runCatching { client.markRead(chatId) }
        }
    }

    fun setDraft(value: String) {
        draft.value = value
    }

    fun sendText() {
        val text = draft.value.trim()
        if (text.isBlank()) return
        draft.value = ""
        viewModelScope.launch {
            local.value = local.value.copy(sending = true, error = null)
            runCatching { client.sendText(chatId, text) }
                .onFailure { error ->
                    draft.value = text
                    local.value = local.value.copy(error = error.message ?: "Не удалось отправить")
                }
            local.value = local.value.copy(sending = false)
        }
    }

    fun sendMedia(uri: Uri, type: MessageContentType, caption: String = "") {
        viewModelScope.launch {
            local.value = local.value.copy(sending = true, error = null)
            val file = mediaRepository.importUri(uri)
            if (file == null) {
                local.value = local.value.copy(
                    sending = false,
                    error = "Не удалось прочитать выбранный файл"
                )
                return@launch
            }
            runCatching {
                client.sendMedia(
                    chatId,
                    OutgoingMedia(
                        path = file.absolutePath,
                        type = type,
                        caption = caption
                    )
                )
            }.onFailure { error ->
                local.value = local.value.copy(
                    error = error.message ?: "Не удалось отправить вложение"
                )
            }
            local.value = local.value.copy(sending = false)
        }
    }

    fun sendVoice(path: String, durationSec: Int) {
        viewModelScope.launch {
            local.value = local.value.copy(sending = true, error = null)
            runCatching {
                client.sendMedia(
                    chatId,
                    OutgoingMedia(
                        path = path,
                        type = MessageContentType.VOICE,
                        durationSec = durationSec
                    )
                )
            }.onFailure { error ->
                local.value = local.value.copy(
                    error = error.message ?: "Не удалось отправить голосовое"
                )
            }
            local.value = local.value.copy(sending = false)
        }
    }

    fun deleteMessage(message: Message, forEveryone: Boolean) {
        viewModelScope.launch {
            val archiveEnabled = settingsRepository.current().archiveEnabled
            runCatching { client.deleteMessage(chatId, message.id, forEveryone) }
                .onSuccess {
                    local.value = local.value.copy(
                        archivedNotice = if (archiveEnabled) {
                            "Сообщение скрыто и сохранено в локальном архиве"
                        } else {
                            "Сообщение удалено"
                        }
                    )
                }
                .onFailure { error ->
                    local.value = local.value.copy(error = error.message)
                }
        }
    }

    fun translateLast() = runAi("Перевод последнего сообщения") {
        val text = contextText()
        aiAssistant.translate(text)
    }

    fun summarizeChat() = runAi("Суммаризация переписки") {
        val text = contextText(limit = 80)
        aiAssistant.summarize(text)
    }

    fun generateReply() = runAi("Сгенерированный ответ") {
        val text = contextText(limit = 40)
        aiAssistant.generateReply(text)
    }

    fun useAiResultAsDraft() {
        val result = local.value.aiResult ?: return
        draft.value = result
        local.value = local.value.copy(aiResult = null, aiTitle = null)
    }

    fun dismissAi() {
        local.value = local.value.copy(aiResult = null, aiTitle = null, aiLoading = false)
    }

    fun clearError() {
        local.value = local.value.copy(error = null)
    }

    fun dismissArchiveNotice() {
        local.value = local.value.copy(archivedNotice = null)
    }

    private fun contextText(limit: Int = 60): String =
        state.value.messages.takeLast(limit).joinToString("\n") { message ->
            "${if (message.isOutgoing) "Я" else message.senderName.ifBlank { "Собеседник" }}: ${message.text}"
        }.ifBlank { "Нет текста для обработки" }

    private fun runAi(title: String, action: suspend () -> Result<String>) {
        viewModelScope.launch {
            local.value = local.value.copy(
                aiLoading = true,
                aiTitle = title,
                aiResult = null,
                error = null
            )
            action()
                .onSuccess { result ->
                    local.value = local.value.copy(aiLoading = false, aiResult = result)
                }
                .onFailure { error ->
                    local.value = local.value.copy(
                        aiLoading = false,
                        aiResult = "Ошибка: ${error.message ?: "неизвестная ошибка"}"
                    )
                }
        }
    }

    companion object {
        fun factory(chatId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ChatViewModel(
                    chatId = chatId,
                    client = ServiceLocator.telegramClient,
                    settingsRepository = ServiceLocator.settingsRepository,
                    mediaRepository = ServiceLocator.mediaRepository,
                    aiAssistant = ServiceLocator.aiAssistant
                )
            }
        }
    }
}
