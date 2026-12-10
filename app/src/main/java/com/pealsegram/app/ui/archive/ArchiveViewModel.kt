package com.pealsegram.app.ui.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pealsegram.app.data.ServiceLocator
import com.pealsegram.app.data.archive.ArchiveRepository
import com.pealsegram.app.domain.model.ArchivedMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ArchiveUiState(
    val entries: List<ArchivedMessage> = emptyList(),
    val query: String = ""
)

class ArchiveViewModel(
    private val repository: ArchiveRepository
) : ViewModel() {

    private val query = MutableStateFlow("")

    val state: StateFlow<ArchiveUiState> = combine(
        repository.archived,
        query
    ) { entries, search ->
        ArchiveUiState(
            entries = if (search.isBlank()) entries else entries.filter {
                it.text.contains(search, ignoreCase = true) ||
                    it.senderName.contains(search, ignoreCase = true)
            },
            query = search
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ArchiveUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun delete(entry: ArchivedMessage) {
        viewModelScope.launch { repository.delete(entry.archiveId) }
    }

    fun clearAll() {
        viewModelScope.launch { repository.clearAll() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ArchiveViewModel(ServiceLocator.archiveRepository) }
        }
    }
}
