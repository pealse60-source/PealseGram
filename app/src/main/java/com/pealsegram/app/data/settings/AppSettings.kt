package com.pealsegram.app.data.settings

import com.pealsegram.app.domain.model.AiProvider
import com.pealsegram.app.domain.model.BubbleSettings
import com.pealsegram.app.domain.model.BubbleShape
import com.pealsegram.app.domain.model.EnergyMode
import com.pealsegram.app.domain.model.ProxyType
import com.pealsegram.app.domain.model.ThemeMode

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: Long = 0xFF12B8A6,
    val dynamicColor: Boolean = false,
    val fontId: String? = null,
    val fontScale: Float = 1f,
    val bubbles: BubbleSettings = BubbleSettings(),
    // Ghost mode / privacy
    val ghostModeEnabled: Boolean = false,
    val pinHash: String? = null,
    val biometricEnabled: Boolean = false,
    val hideNotificationContent: Boolean = true,
    val secureScreen: Boolean = false,
    val autoLockMinutes: Int = 1,
    // Media
    val autoloadPhotos: Boolean = true,
    val autoloadVideos: Boolean = false,
    val autoloadVoice: Boolean = true,
    val autoloadWifiOnly: Boolean = true,
    val mediaCacheDays: Int = 30,
    // Energy
    val energyMode: EnergyMode = EnergyMode.NORMAL,
    val animationsEnabled: Boolean = true,
    // Proxy
    val proxyEnabled: Boolean = false,
    val proxyType: ProxyType = ProxyType.MT_PROTO,
    val proxyHost: String = "",
    val proxyPort: Int = 0,
    val proxyUsername: String = "",
    val proxyPassword: String = "",
    val proxySecret: String = "",
    // Personalisation
    val hiddenChatIds: Set<Long> = emptySet(),
    val enabledPlugins: Set<String> = emptySet(),
    val layoutJson: String = "",
    val buttonOpacity: Float = 1f,
    val uiCornerRadiusDp: Float = 16f,
    // AI
    val aiProvider: AiProvider = AiProvider.DEEPSEEK,
    val aiApiKey: String = "",
    val aiBaseUrl: String = "",
    val aiModel: String = "deepseek-chat",
    // Telegram API access. Without api_id/api_hash TDLib cannot start.
    val telegramApiId: Int = 0,
    val telegramApiHash: String = "",
    // Push notifications
    val fcmToken: String = "",
    // Session / app
    val archiveEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val sessionActive: Boolean = false,
    val lastPhone: String? = null,
    val lastChatId: Long = 0L
) {
    val bubbleShape: BubbleShape get() = bubbles.shape
}
