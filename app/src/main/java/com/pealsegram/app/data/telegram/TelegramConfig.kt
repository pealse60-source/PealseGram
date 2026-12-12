package com.pealsegram.app.data.telegram

import com.pealsegram.app.BuildConfig

/**
 * Build-time Telegram API credentials.
 *
 * The values are injected by Gradle from the git-ignored `local.properties`
 * file or from CI environment variables, so no real key is ever committed to
 * the source tree. Runtime overrides saved in DataStore still take priority
 * over this configuration.
 */
object TelegramConfig {
    val apiId: Int = BuildConfig.TELEGRAM_API_ID
    val apiHash: String = BuildConfig.TELEGRAM_API_HASH

    val isConfigured: Boolean
        get() = apiId > 0 && apiHash.isNotBlank()
}
