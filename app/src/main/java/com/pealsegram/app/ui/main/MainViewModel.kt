package com.pealsegram.app.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pealsegram.app.data.ServiceLocator
import com.pealsegram.app.data.repository.ChatRepository
import com.pealsegram.app.data.settings.AppSettings
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.data.telegram.ConnectionState
import com.pealsegram.app.data.telegram.TelegramClient
import com.pealsegram.app.domain.model.Chat
import com.pealsegram.app.domain.model.Folder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val chats: List<Chat> = emptyList(),
    val hiddenChats: List<Chat> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val selectedFolderId: Int = 0,
    val query: String = "",
    val connection: ConnectionState = ConnectionState.OFFLINE,
    val settings: AppSettings = AppSettings(),
    val loading: Boolean = true
) {
    val unreadTotal: Int get() = chats.sumOf { it.unreadCount }
    val currentFolder: Folder?
        get() = folders.firstOrNull { it.id == selectedFolderId }
}

class MainViewModel(
    private val client: TelegramClient,
    private val settingsRepository: SettingsRepository,
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val selectedFolder = MutableStateFlow(0)
    private val query = MutableStateFlow("")

    private data class Base(
        val chats: List<Chat>,
        val folders: List<Folder>,
        val settings: AppSettings
    )

    private val base = combine(
        chatRepository.observeChats(includeHidden = true),
        chatRepository.observeFolders(),
        settingsRepository.settings
    ) { chats, folders, settings -> Base(chats, folders, settings) }

    val state: StateFlow<MainUiState> = combine(
        base,
        selectedFolder,
        query,
        client.connection
    ) { base, folderId, search, connection ->
        val chats = base.chats
        val folders = base.folders
        val settings = base.settings
        val visible = chats.filter { !it.hidden && it.id !in settings.hiddenChatIds }
        val filteredByFolder = if (folderId == 0) visible
        else visible.filter { folderId in it.folderIds }
        val filtered = if (search.isBlank()) filteredByFolder
        else filteredByFolder.filter {
            it.title.contains(search, ignoreCase = true) ||
                it.lastMessage.contains(search, ignoreCase = true)
        }
        MainUiState(
            chats = filtered.sortedWith(
                compareByDescending<Chat> { it.pinned }.thenByDescending { it.lastMessageTime }
            ),
            hiddenChats = chats.filter { it.hidden || it.id in settings.hiddenChatIds },
            folders = folders,
            selectedFolderId = folderId,
            query = search,
            connection = connection,
            settings = settings,
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    init {
        viewModelScope.launch {
            // Demo cards are useful only before the first login. Once a
            // session exists the list must contain real TDLib chats only.
            if (!settingsRepository.current().sessionActive) {
                runCatching { chatRepository.seedPlaceholderChatsIfEmpty() }
            }
            runCatching { client.initialize() }
        }
    }

    fun selectFolder(id: Int) {
        selectedFolder.value = id
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun openChat(chatId: Long) {
        viewModelScope.launch {
            runCatching { client.markRead(chatId) }
            settingsRepository.update { it.copy(lastChatId = chatId) }
        }
    }

    fun refresh() {
        viewModelScope.launch { runCatching { client.refreshChats() } }
    }

    fun hideChat(chatId: Long, hidden: Boolean = true) {
        viewModelScope.launch { runCatching { client.setChatHidden(chatId, hidden) } }
    }

    fun unhideChat(chatId: Long) {
        viewModelScope.launch {
            runCatching { client.setChatHidden(chatId, false) }
            settingsRepository.update { it.copy(hiddenChatIds = it.hiddenChatIds - chatId) }
        }
    }

    fun markRead(chatId: Long) {
        viewModelScope.launch { runCatching { client.markRead(chatId) } }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MainViewModel(
                    client = ServiceLocator.telegramClient,
                    settingsRepository = ServiceLocator.settingsRepository,
                    chatRepository = ServiceLocator.chatRepository
                )
            }
        }
    }
}
