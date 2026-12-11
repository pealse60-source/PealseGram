package com.pealsegram.app.ui

import android.app.Application
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pealsegram.app.data.ServiceLocator
import com.pealsegram.app.data.settings.AppSettings
import com.pealsegram.app.data.telegram.AuthState
import com.pealsegram.app.data.telegram.TelegramClient
import com.pealsegram.app.domain.model.EnergyMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

/**
 * Application-level state: session gate, persisted settings, custom font and
 * battery-aware power policy.
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = ServiceLocator.settingsRepository
    private val client: TelegramClient = ServiceLocator.telegramClient
    private val fontRepository = ServiceLocator.fontRepository
    private val energyManager = ServiceLocator.energyManager

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AppSettings()
    )

    /**
     * True after the first DataStore emission. The root waits for it so the
     * saved theme/accent is applied before any screen is composed; otherwise
     * the default palette would flash for a frame on every cold start.
     */
    val contentReady: StateFlow<Boolean> = settingsRepository.settings
        .map { true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val authState: StateFlow<AuthState> = client.authState

    private val fontPath = combine(
        settingsRepository.settings,
        fontRepository.fonts
    ) { current, fonts ->
        fonts.firstOrNull { it.id == current.fontId }?.path
    }.distinctUntilChanged()

    val fontFamily: StateFlow<FontFamily?> = fontPath
        .mapLatest { path ->
            path?.let {
                runCatching {
                    FontFamily(Font(File(it)))
                }.getOrNull()
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        ServiceLocator.init(application)
        viewModelScope.launch { runCatching { client.initialize() } }
        viewModelScope.launch {
            energyManager.observeBattery().collect { battery ->
                val current = settingsRepository.current()
                if (battery.isLow && current.energyMode == EnergyMode.NORMAL) {
                    energyManager.applyMode(EnergyMode.SAVER)
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch { client.logout() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as Application
                AppViewModel(application)
            }
        }
    }
}
