package com.pealsegram.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pealsegram.app.data.ServiceLocator
import com.pealsegram.app.data.ai.AiAssistant
import com.pealsegram.app.data.archive.ArchiveRepository
import com.pealsegram.app.data.energy.BatteryInfo
import com.pealsegram.app.data.energy.EnergyManager
import com.pealsegram.app.data.fonts.FontRepository
import com.pealsegram.app.data.media.MediaRepository
import com.pealsegram.app.data.plugins.PluginManager
import com.pealsegram.app.data.privacy.PrivacyManager
import com.pealsegram.app.data.settings.AppSettings
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.data.telegram.TelegramClient
import com.pealsegram.app.domain.model.AiProvider
import com.pealsegram.app.domain.model.BubbleShape
import com.pealsegram.app.domain.model.EnergyMode
import com.pealsegram.app.domain.model.FontInfo
import com.pealsegram.app.domain.model.PluginInfo
import com.pealsegram.app.domain.model.ProxyType
import com.pealsegram.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val fontRepository: FontRepository,
    private val pluginManager: PluginManager,
    private val privacyManager: PrivacyManager,
    private val mediaRepository: MediaRepository,
    private val archiveRepository: ArchiveRepository,
    private val energyManager: EnergyManager,
    private val client: TelegramClient,
    private val aiAssistant: AiAssistant
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings()
    )

    val fonts: StateFlow<List<FontInfo>> = fontRepository.fonts.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val plugins: StateFlow<List<PluginInfo>> = pluginManager.plugins.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val battery: StateFlow<BatteryInfo> = energyManager.observeBattery().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), BatteryInfo(100, false)
    )

    private val _cacheBytes = MutableStateFlow(0L)
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    init {
        refreshCache()
    }

    fun dismissMessage() {
        _message.value = null
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    fun setTheme(mode: ThemeMode) = update {
        it.copy(themeMode = mode, dynamicColor = mode == ThemeMode.MATERIAL_YOU)
    }

    fun setAccentColor(color: Long) = update {
        it.copy(
            accentColor = color,
            dynamicColor = false,
            themeMode = if (it.themeMode == ThemeMode.MATERIAL_YOU) {
                ThemeMode.SYSTEM
            } else {
                it.themeMode
            }
        )
    }

    fun setDynamicColor(enabled: Boolean) = update { it.copy(dynamicColor = enabled) }
    fun setFontScale(scale: Float) = update { it.copy(fontScale = scale.coerceIn(0.8f, 1.3f)) }

    fun setBubbleIncoming(color: Long) = update {
        it.copy(bubbles = it.bubbles.copy(incomingColor = color))
    }

    fun setBubbleOutgoing(color: Long) = update {
        it.copy(bubbles = it.bubbles.copy(outgoingColor = color))
    }

    fun setBubbleGradient(enabled: Boolean) = update {
        it.copy(bubbles = it.bubbles.copy(gradientEnabled = enabled))
    }

    fun setBubbleGradientEnd(color: Long) = update {
        it.copy(bubbles = it.bubbles.copy(gradientEndColor = color))
    }

    fun setBubbleCorner(value: Float) = update {
        it.copy(bubbles = it.bubbles.copy(cornerRadiusDp = value.coerceIn(0f, 30f)))
    }

    fun setBubbleStroke(width: Float) = update {
        it.copy(bubbles = it.bubbles.copy(strokeWidthDp = width.coerceIn(0f, 5f)))
    }

    fun setBubbleStrokeColor(color: Long) = update {
        it.copy(bubbles = it.bubbles.copy(strokeColor = color))
    }

    fun setBubbleShape(shape: BubbleShape) = update {
        it.copy(bubbles = it.bubbles.copy(shape = shape))
    }

    fun setGhostMode(enabled: Boolean) = update { it.copy(ghostModeEnabled = enabled) }

    fun setPin(pin: String) {
        viewModelScope.launch {
            runCatching { privacyManager.setPin(pin) }
                .onSuccess { _message.value = "PIN-код установлен. Ghost Mode включён." }
                .onFailure { _message.value = it.message }
        }
    }

    fun clearPin() {
        viewModelScope.launch {
            privacyManager.clearPin()
            _message.value = "PIN-код удалён"
        }
    }

    fun setBiometric(enabled: Boolean) = update { it.copy(biometricEnabled = enabled) }
    fun setHideNotificationContent(enabled: Boolean) = update {
        it.copy(hideNotificationContent = enabled)
    }
    fun setSecureScreen(enabled: Boolean) = update { it.copy(secureScreen = enabled) }
    fun setAutoLock(minutes: Int) = update { it.copy(autoLockMinutes = minutes.coerceIn(0, 60)) }

    fun setAutoloadPhotos(enabled: Boolean) = update { it.copy(autoloadPhotos = enabled) }
    fun setAutoloadVideos(enabled: Boolean) = update { it.copy(autoloadVideos = enabled) }
    fun setAutoloadVoice(enabled: Boolean) = update { it.copy(autoloadVoice = enabled) }
    fun setAutoloadWifiOnly(enabled: Boolean) = update { it.copy(autoloadWifiOnly = enabled) }
    fun setCacheDays(days: Int) = update { it.copy(mediaCacheDays = days.coerceIn(1, 365)) }

    fun setArchiveEnabled(enabled: Boolean) = update { it.copy(archiveEnabled = enabled) }
    fun setNotificationsEnabled(enabled: Boolean) = update { it.copy(notificationsEnabled = enabled) }

    fun setEnergyMode(mode: EnergyMode) {
        viewModelScope.launch {
            energyManager.applyMode(mode)
            client.setEnergyMode(mode.name)
            _message.value = when (mode) {
                EnergyMode.NORMAL -> "Обычный режим"
                EnergyMode.SAVER -> "Энергосбережение включено"
                EnergyMode.ULTRA -> "Ультра-экономия: фоновые задачи остановлены"
            }
        }
    }

    fun setAnimationsEnabled(enabled: Boolean) = update { it.copy(animationsEnabled = enabled) }

    fun setTelegramApiId(value: String) = update {
        it.copy(telegramApiId = value.filter(Char::isDigit).take(10).toIntOrNull() ?: 0)
    }
    fun setTelegramApiHash(value: String) = update {
        it.copy(telegramApiHash = value.trim())
    }

    fun setProxyType(type: ProxyType) = update { it.copy(proxyType = type) }
    fun setProxyHost(value: String) = update { it.copy(proxyHost = value.trim()) }
    fun setProxyPort(value: String) = update {
        it.copy(proxyPort = value.filter(Char::isDigit).take(5).toIntOrNull() ?: 0)
    }
    fun setProxyUser(value: String) = update { it.copy(proxyUsername = value.trim()) }
    fun setProxyPassword(value: String) = update { it.copy(proxyPassword = value) }
    fun setProxySecret(value: String) = update { it.copy(proxySecret = value.trim()) }

    fun setProxyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(proxyEnabled = enabled) }
            val current = settingsRepository.current()
            runCatching {
                client.applyProxy(
                    enabled = enabled,
                    type = current.proxyType.name,
                    host = current.proxyHost,
                    port = current.proxyPort,
                    secret = current.proxySecret
                )
            }.onSuccess {
                _message.value = if (enabled) "Прокси применён" else "Прокси отключён"
            }.onFailure {
                _message.value = "Не удалось применить прокси: ${it.message}"
            }
        }
    }

    fun testProxy() {
        viewModelScope.launch {
            _busy.value = true
            runCatching { client.pingProxy() }
                .onSuccess { _message.value = "Прокси отвечает: $it мс" }
                .onFailure { _message.value = "Проверка прокси: ${it.message}" }
            _busy.value = false
        }
    }

    fun setAiProvider(provider: AiProvider) = update {
        it.copy(
            aiProvider = provider,
            aiModel = when (provider) {
                AiProvider.DEEPSEEK -> "deepseek-chat"
                AiProvider.OPENAI -> "gpt-4o-mini"
            }
        )
    }
    fun setAiKey(value: String) = update { it.copy(aiApiKey = value.trim()) }
    fun setAiBaseUrl(value: String) = update { it.copy(aiBaseUrl = value.trim()) }
    fun setAiModel(value: String) = update { it.copy(aiModel = value.trim()) }

    fun testAi() {
        viewModelScope.launch {
            _busy.value = true
            aiAssistant.ask("Отвечай очень кратко.", "Ответь одним словом: работает?")
                .onSuccess { _message.value = "ИИ ответил: $it" }
                .onFailure { _message.value = it.message }
            _busy.value = false
        }
    }

    fun refreshCache() {
        viewModelScope.launch { _cacheBytes.value = mediaRepository.cacheSizeBytes() }
    }

    fun clearMediaCache() {
        viewModelScope.launch {
            val removed = mediaRepository.clearAll()
            _cacheBytes.value = 0L
            _message.value = "Удалено файлов: $removed"
        }
    }

    fun clearArchive() {
        viewModelScope.launch {
            archiveRepository.clearAll()
            _message.value = "Локальный архив очищен"
        }
    }

    fun togglePlugin(plugin: PluginInfo, enabled: Boolean) {
        viewModelScope.launch {
            pluginManager.setEnabled(plugin.id, enabled)
            _message.value = if (enabled) "${plugin.name} включён" else "${plugin.name} выключен"
        }
    }

    fun savePluginSettings(plugin: PluginInfo, json: String) {
        viewModelScope.launch {
            pluginManager.saveSettings(plugin.id, json)
            _message.value = "Настройки ${plugin.name} сохранены"
        }
    }

    fun installPlugin(json: String) {
        viewModelScope.launch {
            runCatching { pluginManager.installFromJson(json) }
                .onSuccess { _message.value = "Плагин «${it.name}» установлен" }
                .onFailure { _message.value = "Не удалось установить плагин: ${it.message}" }
        }
    }

    fun importFont(uri: Uri, suggestedName: String) {
        viewModelScope.launch {
            _busy.value = true
            fontRepository.import(uri, suggestedName)
                .onSuccess { font ->
                    fontRepository.select(font.id)
                    settingsRepository.update { it.copy(fontId = font.id) }
                    _message.value = "Шрифт «${font.displayName}» добавлен"
                }
                .onFailure { _message.value = it.message }
            _busy.value = false
        }
    }

    fun selectFont(font: FontInfo) {
        viewModelScope.launch {
            fontRepository.select(font.id)
            settingsRepository.update { it.copy(fontId = font.id) }
            _message.value = "Шрифт «${font.displayName}» применён"
        }
    }

    fun useSystemFont() {
        viewModelScope.launch {
            settingsRepository.update { it.copy(fontId = null) }
            _message.value = "Используется системный шрифт"
        }
    }

    fun deleteFont(font: FontInfo) {
        viewModelScope.launch {
            if (settingsRepository.current().fontId == font.id) {
                settingsRepository.update { it.copy(fontId = null) }
            }
            fontRepository.delete(font.id)
            _message.value = "Шрифт удалён"
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    settingsRepository = ServiceLocator.settingsRepository,
                    fontRepository = ServiceLocator.fontRepository,
                    pluginManager = ServiceLocator.pluginManager,
                    privacyManager = ServiceLocator.privacyManager,
                    mediaRepository = ServiceLocator.mediaRepository,
                    archiveRepository = ServiceLocator.archiveRepository,
                    energyManager = ServiceLocator.energyManager,
                    client = ServiceLocator.telegramClient,
                    aiAssistant = ServiceLocator.aiAssistant
                )
            }
        }
    }
}
