package com.pealsegram.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pealsegram.app.domain.model.AiProvider
import com.pealsegram.app.domain.model.BubbleSettings
import com.pealsegram.app.domain.model.BubbleShape
import com.pealsegram.app.domain.model.EnergyMode
import com.pealsegram.app.domain.model.ProxyType
import com.pealsegram.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.pealseDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "pealsegram_settings")

/** Single source of truth for every user preference, persisted in DataStore. */
class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.pealseDataStore

    val settings: Flow<AppSettings> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs ->
            val next = transform(prefs.toSettings())
            next.writeTo(prefs)
        }
    }

    suspend fun saveSession(phone: String) = update {
        it.copy(sessionActive = true, lastPhone = phone)
    }

    suspend fun clearSession() = update {
        it.copy(sessionActive = false, lastPhone = null)
    }

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val ACCENT = longPreferencesKey("accent_color")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val FONT_ID = stringPreferencesKey("font_id")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val BUBBLE_IN = longPreferencesKey("bubble_in")
        val BUBBLE_OUT = longPreferencesKey("bubble_out")
        val BUBBLE_GRADIENT = booleanPreferencesKey("bubble_gradient")
        val BUBBLE_GRADIENT_END = longPreferencesKey("bubble_gradient_end")
        val BUBBLE_CORNER = floatPreferencesKey("bubble_corner")
        val BUBBLE_STROKE = floatPreferencesKey("bubble_stroke")
        val BUBBLE_STROKE_COLOR = longPreferencesKey("bubble_stroke_color")
        val BUBBLE_SHAPE = stringPreferencesKey("bubble_shape")

        val GHOST = booleanPreferencesKey("ghost_mode")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val BIOMETRIC = booleanPreferencesKey("biometric")
        val HIDE_NOTIFICATIONS = booleanPreferencesKey("hide_notifications")
        val SECURE_SCREEN = booleanPreferencesKey("secure_screen")
        val AUTO_LOCK = intPreferencesKey("auto_lock_minutes")

        val AUTOLOAD_PHOTOS = booleanPreferencesKey("autoload_photos")
        val AUTOLOAD_VIDEOS = booleanPreferencesKey("autoload_videos")
        val AUTOLOAD_VOICE = booleanPreferencesKey("autoload_voice")
        val AUTOLOAD_WIFI = booleanPreferencesKey("autoload_wifi")
        val CACHE_DAYS = intPreferencesKey("cache_days")

        val ENERGY = stringPreferencesKey("energy_mode")
        val ANIMATIONS = booleanPreferencesKey("animations")

        val PROXY_ENABLED = booleanPreferencesKey("proxy_enabled")
        val PROXY_TYPE = stringPreferencesKey("proxy_type")
        val PROXY_HOST = stringPreferencesKey("proxy_host")
        val PROXY_PORT = intPreferencesKey("proxy_port")
        val PROXY_USER = stringPreferencesKey("proxy_user")
        val PROXY_PASSWORD = stringPreferencesKey("proxy_password")
        val PROXY_SECRET = stringPreferencesKey("proxy_secret")

        val HIDDEN_CHATS = stringSetPreferencesKey("hidden_chats")
        val ENABLED_PLUGINS = stringSetPreferencesKey("enabled_plugins")
        val LAYOUT_JSON = stringPreferencesKey("layout_json")
        val BUTTON_OPACITY = floatPreferencesKey("button_opacity")
        val UI_CORNER = floatPreferencesKey("ui_corner")

        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_KEY = stringPreferencesKey("ai_key")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_MODEL = stringPreferencesKey("ai_model")

        val TELEGRAM_API_ID = intPreferencesKey("telegram_api_id")
        val TELEGRAM_API_HASH = stringPreferencesKey("telegram_api_hash")
        val FCM_TOKEN = stringPreferencesKey("fcm_token")

        val ARCHIVE = booleanPreferencesKey("archive_enabled")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val SESSION_ACTIVE = booleanPreferencesKey("session_active")
        val LAST_PHONE = stringPreferencesKey("last_phone")
        val LAST_CHAT = longPreferencesKey("last_chat")
    }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeMode = enumOr(this[Keys.THEME], ThemeMode.SYSTEM),
            accentColor = this[Keys.ACCENT] ?: defaults.accentColor,
            dynamicColor = this[Keys.DYNAMIC] ?: defaults.dynamicColor,
            fontId = this[Keys.FONT_ID],
            fontScale = this[Keys.FONT_SCALE] ?: defaults.fontScale,
            bubbles = BubbleSettings(
                incomingColor = this[Keys.BUBBLE_IN] ?: defaults.bubbles.incomingColor,
                outgoingColor = this[Keys.BUBBLE_OUT] ?: defaults.bubbles.outgoingColor,
                gradientEnabled = this[Keys.BUBBLE_GRADIENT]
                    ?: defaults.bubbles.gradientEnabled,
                gradientEndColor = this[Keys.BUBBLE_GRADIENT_END]
                    ?: defaults.bubbles.gradientEndColor,
                cornerRadiusDp = this[Keys.BUBBLE_CORNER] ?: defaults.bubbles.cornerRadiusDp,
                strokeWidthDp = this[Keys.BUBBLE_STROKE] ?: defaults.bubbles.strokeWidthDp,
                strokeColor = this[Keys.BUBBLE_STROKE_COLOR] ?: defaults.bubbles.strokeColor,
                shape = enumOr(this[Keys.BUBBLE_SHAPE], BubbleShape.ROUNDED)
            ),
            ghostModeEnabled = this[Keys.GHOST] ?: defaults.ghostModeEnabled,
            pinHash = this[Keys.PIN_HASH],
            biometricEnabled = this[Keys.BIOMETRIC] ?: defaults.biometricEnabled,
            hideNotificationContent = this[Keys.HIDE_NOTIFICATIONS]
                ?: defaults.hideNotificationContent,
            secureScreen = this[Keys.SECURE_SCREEN] ?: defaults.secureScreen,
            autoLockMinutes = this[Keys.AUTO_LOCK] ?: defaults.autoLockMinutes,
            autoloadPhotos = this[Keys.AUTOLOAD_PHOTOS] ?: defaults.autoloadPhotos,
            autoloadVideos = this[Keys.AUTOLOAD_VIDEOS] ?: defaults.autoloadVideos,
            autoloadVoice = this[Keys.AUTOLOAD_VOICE] ?: defaults.autoloadVoice,
            autoloadWifiOnly = this[Keys.AUTOLOAD_WIFI] ?: defaults.autoloadWifiOnly,
            mediaCacheDays = this[Keys.CACHE_DAYS] ?: defaults.mediaCacheDays,
            energyMode = enumOr(this[Keys.ENERGY], EnergyMode.NORMAL),
            animationsEnabled = this[Keys.ANIMATIONS] ?: defaults.animationsEnabled,
            proxyEnabled = this[Keys.PROXY_ENABLED] ?: defaults.proxyEnabled,
            proxyType = enumOr(this[Keys.PROXY_TYPE], ProxyType.MT_PROTO),
            proxyHost = this[Keys.PROXY_HOST] ?: defaults.proxyHost,
            proxyPort = this[Keys.PROXY_PORT] ?: defaults.proxyPort,
            proxyUsername = this[Keys.PROXY_USER] ?: defaults.proxyUsername,
            proxyPassword = this[Keys.PROXY_PASSWORD] ?: defaults.proxyPassword,
            proxySecret = this[Keys.PROXY_SECRET] ?: defaults.proxySecret,
            hiddenChatIds = this[Keys.HIDDEN_CHATS]
                ?.mapNotNull { it.toLongOrNull() }?.toSet() ?: defaults.hiddenChatIds,
            enabledPlugins = this[Keys.ENABLED_PLUGINS] ?: defaults.enabledPlugins,
            layoutJson = this[Keys.LAYOUT_JSON] ?: defaults.layoutJson,
            buttonOpacity = this[Keys.BUTTON_OPACITY] ?: defaults.buttonOpacity,
            uiCornerRadiusDp = this[Keys.UI_CORNER] ?: defaults.uiCornerRadiusDp,
            aiProvider = enumOr(this[Keys.AI_PROVIDER], AiProvider.DEEPSEEK),
            aiApiKey = this[Keys.AI_KEY] ?: defaults.aiApiKey,
            aiBaseUrl = this[Keys.AI_BASE_URL] ?: defaults.aiBaseUrl,
            aiModel = this[Keys.AI_MODEL] ?: defaults.aiModel,
            telegramApiId = this[Keys.TELEGRAM_API_ID] ?: defaults.telegramApiId,
            telegramApiHash = this[Keys.TELEGRAM_API_HASH] ?: defaults.telegramApiHash,
            fcmToken = this[Keys.FCM_TOKEN] ?: defaults.fcmToken,
            archiveEnabled = this[Keys.ARCHIVE] ?: defaults.archiveEnabled,
            notificationsEnabled = this[Keys.NOTIFICATIONS] ?: defaults.notificationsEnabled,
            sessionActive = this[Keys.SESSION_ACTIVE] ?: defaults.sessionActive,
            lastPhone = this[Keys.LAST_PHONE],
            lastChatId = this[Keys.LAST_CHAT] ?: defaults.lastChatId
        )
    }

    private fun AppSettings.writeTo(prefs: androidx.datastore.preferences.core.MutablePreferences) {
        prefs[Keys.THEME] = themeMode.name
        prefs[Keys.ACCENT] = accentColor
        prefs[Keys.DYNAMIC] = dynamicColor
        fontId?.let { prefs[Keys.FONT_ID] = it } ?: prefs.remove(Keys.FONT_ID)
        prefs[Keys.FONT_SCALE] = fontScale
        prefs[Keys.BUBBLE_IN] = bubbles.incomingColor
        prefs[Keys.BUBBLE_OUT] = bubbles.outgoingColor
        prefs[Keys.BUBBLE_GRADIENT] = bubbles.gradientEnabled
        prefs[Keys.BUBBLE_GRADIENT_END] = bubbles.gradientEndColor
        prefs[Keys.BUBBLE_CORNER] = bubbles.cornerRadiusDp
        prefs[Keys.BUBBLE_STROKE] = bubbles.strokeWidthDp
        prefs[Keys.BUBBLE_STROKE_COLOR] = bubbles.strokeColor
        prefs[Keys.BUBBLE_SHAPE] = bubbles.shape.name
        prefs[Keys.GHOST] = ghostModeEnabled
        pinHash?.let { prefs[Keys.PIN_HASH] = it } ?: prefs.remove(Keys.PIN_HASH)
        prefs[Keys.BIOMETRIC] = biometricEnabled
        prefs[Keys.HIDE_NOTIFICATIONS] = hideNotificationContent
        prefs[Keys.SECURE_SCREEN] = secureScreen
        prefs[Keys.AUTO_LOCK] = autoLockMinutes
        prefs[Keys.AUTOLOAD_PHOTOS] = autoloadPhotos
        prefs[Keys.AUTOLOAD_VIDEOS] = autoloadVideos
        prefs[Keys.AUTOLOAD_VOICE] = autoloadVoice
        prefs[Keys.AUTOLOAD_WIFI] = autoloadWifiOnly
        prefs[Keys.CACHE_DAYS] = mediaCacheDays
        prefs[Keys.ENERGY] = energyMode.name
        prefs[Keys.ANIMATIONS] = animationsEnabled
        prefs[Keys.PROXY_ENABLED] = proxyEnabled
        prefs[Keys.PROXY_TYPE] = proxyType.name
        prefs[Keys.PROXY_HOST] = proxyHost
        prefs[Keys.PROXY_PORT] = proxyPort
        prefs[Keys.PROXY_USER] = proxyUsername
        prefs[Keys.PROXY_PASSWORD] = proxyPassword
        prefs[Keys.PROXY_SECRET] = proxySecret
        prefs[Keys.HIDDEN_CHATS] = hiddenChatIds.map { it.toString() }.toSet()
        prefs[Keys.ENABLED_PLUGINS] = enabledPlugins
        prefs[Keys.LAYOUT_JSON] = layoutJson
        prefs[Keys.BUTTON_OPACITY] = buttonOpacity
        prefs[Keys.UI_CORNER] = uiCornerRadiusDp
        prefs[Keys.AI_PROVIDER] = aiProvider.name
        prefs[Keys.AI_KEY] = aiApiKey
        prefs[Keys.AI_BASE_URL] = aiBaseUrl
        prefs[Keys.AI_MODEL] = aiModel
        prefs[Keys.TELEGRAM_API_ID] = telegramApiId
        prefs[Keys.TELEGRAM_API_HASH] = telegramApiHash
        prefs[Keys.FCM_TOKEN] = fcmToken
        prefs[Keys.ARCHIVE] = archiveEnabled
        prefs[Keys.NOTIFICATIONS] = notificationsEnabled
        prefs[Keys.SESSION_ACTIVE] = sessionActive
        lastPhone?.let { prefs[Keys.LAST_PHONE] = it } ?: prefs.remove(Keys.LAST_PHONE)
        prefs[Keys.LAST_CHAT] = lastChatId
    }

    private inline fun <reified T : Enum<T>> enumOr(value: String?, fallback: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback
}
