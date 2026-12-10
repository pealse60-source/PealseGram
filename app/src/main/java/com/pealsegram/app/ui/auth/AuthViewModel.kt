package com.pealsegram.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pealsegram.app.data.ServiceLocator
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.data.telegram.AuthState
import com.pealsegram.app.data.telegram.TelegramClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val phone: String = "",
    val code: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null
)

class AuthViewModel(
    private val client: TelegramClient,
    private val settings: SettingsRepository
) : ViewModel() {

    val authState: StateFlow<AuthState> = client.authState

    private val _ui = MutableStateFlow(AuthUiState())
    val ui: StateFlow<AuthUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch { runCatching { client.initialize() } }
        viewModelScope.launch {
            settings.settings.collect { current ->
                if (current.lastPhone != null && _ui.value.phone.isBlank()) {
                    _ui.update { it.copy(phone = current.lastPhone.orEmpty()) }
                }
            }
        }
    }

    fun onPhoneChange(value: String) {
        val filtered = value.filter { it.isDigit() || it == '+' }.take(17)
        _ui.update { it.copy(phone = filtered, error = null) }
    }

    fun onCodeChange(value: String) {
        _ui.update { it.copy(code = value.filter(Char::isDigit).take(8), error = null) }
    }

    fun onPasswordChange(value: String) {
        _ui.update { it.copy(password = value, error = null) }
    }

    fun submitPhone() {
        if (_ui.value.isLoading) return
        viewModelScope.launch {
            _ui.update { it.copy(isLoading = true, error = null) }
            runCatching { client.submitPhone(_ui.value.phone) }
                .onFailure { error -> _ui.update { it.copy(error = error.message) } }
            _ui.update { it.copy(isLoading = false) }
        }
    }

    fun submitCode() {
        if (_ui.value.isLoading) return
        viewModelScope.launch {
            _ui.update { it.copy(isLoading = true, error = null) }
            runCatching { client.submitCode(_ui.value.code) }
                .onFailure { error -> _ui.update { it.copy(error = error.message) } }
            _ui.update { it.copy(isLoading = false, code = "") }
        }
    }

    fun submitPassword() {
        if (_ui.value.isLoading) return
        viewModelScope.launch {
            _ui.update { it.copy(isLoading = true, error = null) }
            runCatching { client.submitPassword(_ui.value.password) }
                .onFailure { error -> _ui.update { it.copy(error = error.message) } }
            _ui.update { it.copy(isLoading = false, password = "") }
        }
    }

    fun changeNumber() {
        viewModelScope.launch { client.logout() }
        _ui.update { it.copy(code = "", password = "", error = null) }
    }

    /** Re-runs the native connection handshake after a transient failure. */
    fun retryConnection() {
        if (_ui.value.isLoading) return
        viewModelScope.launch {
            _ui.update { it.copy(isLoading = true, error = null) }
            runCatching { client.initialize() }
                .onFailure { error -> _ui.update { it.copy(error = error.message) } }
            _ui.update { it.copy(isLoading = false) }
        }
    }

    fun logout() {
        viewModelScope.launch {
            client.logout()
            _ui.update { AuthUiState() }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AuthViewModel(
                    client = ServiceLocator.telegramClient,
                    settings = ServiceLocator.settingsRepository
                )
            }
        }
    }
}
