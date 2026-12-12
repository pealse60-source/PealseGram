package com.pealsegram.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pealsegram.app.data.ServiceLocator
import com.pealsegram.app.data.settings.AppSettings
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.data.telegram.AuthState
import com.pealsegram.app.data.telegram.TelegramClient
import com.pealsegram.app.data.telegram.TelegramConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class AuthUiState(
    val phone: String = "",
    val code: String = "",
    val password: String = "",
    val apiId: String = "",
    val apiHash: String = "",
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

    private var connectionTimeoutJob: Job? = null

    init {
        viewModelScope.launch {
            val current = runCatching { settings.current() }.getOrNull()
            if (current != null) {
                _ui.update {
                    it.copy(
                        phone = if (it.phone.isBlank()) current.lastPhone.orEmpty() else it.phone,
                        apiId = if (current.telegramApiId > 0) {
                            current.telegramApiId.toString()
                        } else {
                            it.apiId
                        },
                        apiHash = current.telegramApiHash.ifBlank { it.apiHash }
                    )
                }
            }
            // Do not touch the native client until credentials exist: starting
            // it without keys leaves the UI in the "connecting" state forever.
            if (current?.hasTelegramCredentials() == true) {
                connect { client.initialize() }
            } else {
                _ui.update { it.copy(isLoading = false, error = KEYS_REQUIRED_MESSAGE) }
            }
        }
        viewModelScope.launch {
            settings.settings.collect { current ->
                _ui.update {
                    it.copy(
                        phone = if (it.phone.isBlank()) current.lastPhone.orEmpty() else it.phone,
                        apiId = if (current.telegramApiId > 0) {
                            current.telegramApiId.toString()
                        } else {
                            it.apiId
                        },
                        apiHash = current.telegramApiHash.ifBlank { it.apiHash }
                    )
                }
            }
        }
    }

    fun onApiIdChange(value: String) {
        _ui.update { it.copy(apiId = value.filter(Char::isDigit).take(10), error = null) }
    }

    fun onApiHashChange(value: String) {
        _ui.update { it.copy(apiHash = value.trim(), error = null) }
    }

    fun saveApiConfig() {
        if (_ui.value.isLoading) return
        val apiId = _ui.value.apiId.trim().toIntOrNull()
        val apiHash = _ui.value.apiHash.trim()
        if (apiId == null || apiId <= 0 || apiHash.isBlank()) {
            // Never start the native client without credentials: it would sit
            // in the connecting state and leave the form disabled.
            _ui.update { it.copy(isLoading = false, error = KEYS_REQUIRED_MESSAGE) }
            return
        }
        connect(before = {
            settings.update {
                it.copy(telegramApiId = apiId, telegramApiHash = apiHash)
            }
        }) {
            client.initialize()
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
        connect { client.submitPhone(_ui.value.phone) }
    }

    fun submitCode() {
        val code = _ui.value.code
        connect(after = { _ui.update { it.copy(code = "") } }) {
            client.submitCode(code)
        }
    }

    fun submitPassword() {
        val password = _ui.value.password
        connect(after = { _ui.update { it.copy(password = "") } }) {
            client.submitPassword(password)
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
            val stored = runCatching { settings.current() }.getOrNull()
            if (stored?.hasTelegramCredentials() != true) {
                _ui.update { it.copy(isLoading = false, error = KEYS_REQUIRED_MESSAGE) }
                return@launch
            }
            connect { client.initialize() }
        }
    }

    private fun connect(
        before: (suspend () -> Unit)? = null,
        after: (() -> Unit)? = null,
        block: suspend () -> Unit
    ) {
        if (_ui.value.isLoading) return
        viewModelScope.launch {
            _ui.update { it.copy(isLoading = true, error = null) }
            try {
                before?.invoke()
                startConnectionWatchdog()
                val attempt = attempt(block)
                if (client.authState.value !is AuthState.Idle) {
                    connectionTimeoutJob?.cancel()
                }
                _ui.update {
                    it.copy(
                        isLoading = false,
                        error = when {
                            attempt.timedOut -> CONNECTION_TIMEOUT_MESSAGE
                            attempt.error != null -> attempt.error
                            else -> null
                        }
                    )
                }
                after?.invoke()
            } catch (cancelled: CancellationException) {
                _ui.update { it.copy(isLoading = false) }
                throw cancelled
            } catch (failure: Throwable) {
                _ui.update {
                    it.copy(
                        isLoading = false,
                        error = failure.message ?: CONNECTION_FAILED_MESSAGE
                    )
                }
            }
        }
    }

    private suspend fun attempt(block: suspend () -> Unit): Attempt {
        var error: String? = null
        val completed = withTimeoutOrNull(CONNECTION_TIMEOUT_MS) {
            try {
                block()
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                error = failure.message ?: CONNECTION_FAILED_MESSAGE
                false
            }
        }
        return if (completed == null) {
            Attempt(timedOut = true, error = null)
        } else {
            Attempt(timedOut = false, error = error)
        }
    }

    /**
     * The native handshake can return before TDLib emits its first
     * authorization update. If the client is still [AuthState.Idle] after the
     * timeout, surface an error so the spinner does not lock the screen.
     */
    private fun startConnectionWatchdog() {
        connectionTimeoutJob?.cancel()
        connectionTimeoutJob = viewModelScope.launch {
            delay(CONNECTION_TIMEOUT_MS)
            if (client.authState.value is AuthState.Idle) {
                _ui.update {
                    it.copy(isLoading = false, error = CONNECTION_TIMEOUT_MESSAGE)
                }
            }
        }
    }

    private fun AppSettings.hasTelegramCredentials(): Boolean =
        (telegramApiId > 0 && telegramApiHash.isNotBlank()) || TelegramConfig.isConfigured

    private data class Attempt(
        val timedOut: Boolean,
        val error: String?
    )

    fun logout() {
        viewModelScope.launch {
            client.logout()
            _ui.update { AuthUiState() }
        }
    }

    companion object {
        private const val CONNECTION_TIMEOUT_MS = 30_000L
        private const val KEYS_REQUIRED_MESSAGE =
            "Не заданы api_id и api_hash. Введите их в блоке «API-доступ» и нажмите «Сохранить и подключиться»."
        private const val CONNECTION_TIMEOUT_MESSAGE =
            "Не удалось подключиться за 30 секунд. Проверьте сеть, api_id и api_hash и повторите попытку."
        private const val CONNECTION_FAILED_MESSAGE = "Не удалось подключиться к Telegram."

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
