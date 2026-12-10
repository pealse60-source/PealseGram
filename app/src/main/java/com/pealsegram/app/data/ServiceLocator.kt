package com.pealsegram.app.data

import android.content.Context
import com.pealsegram.app.data.ai.AiAssistant
import com.pealsegram.app.data.archive.ArchiveRepository
import com.pealsegram.app.data.energy.EnergyManager
import com.pealsegram.app.data.fonts.FontRepository
import com.pealsegram.app.data.local.PealseGramDatabase
import com.pealsegram.app.data.media.MediaRepository
import com.pealsegram.app.data.notifications.NotificationHelper
import com.pealsegram.app.data.plugins.PluginManager
import com.pealsegram.app.data.privacy.PrivacyManager
import com.pealsegram.app.data.repository.ChatRepository
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.data.telegram.DemoTelegramClient
import com.pealsegram.app.data.telegram.TdLibNativeGateway
import com.pealsegram.app.data.telegram.TdLibTelegramClient
import com.pealsegram.app.data.telegram.TelegramClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Hand-rolled dependency container. Keeping it explicit avoids annotation
 * processing overhead and makes the dependency graph easy to audit.
 */
object ServiceLocator {

    @Volatile
    private var appContext: Context? = null

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun init(context: Context) {
        if (appContext == null) {
            synchronized(this) {
                if (appContext == null) {
                    appContext = context.applicationContext
                    bootstrap()
                }
            }
        }
    }

    private fun requireContext(): Context =
        appContext ?: error("ServiceLocator.init(context) must be called first")

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(requireContext())
    }

    val database: PealseGramDatabase by lazy {
        PealseGramDatabase.get(requireContext())
    }

    val chatRepository: ChatRepository by lazy {
        ChatRepository(database.chatDao(), database.folderDao())
    }

    val archiveRepository: ArchiveRepository by lazy {
        ArchiveRepository(database.archiveDao(), database.messageDao())
    }

    val mediaRepository: MediaRepository by lazy {
        MediaRepository(requireContext())
    }

    val fontRepository: FontRepository by lazy {
        FontRepository(requireContext(), database.fontDao())
    }

    val privacyManager: PrivacyManager by lazy {
        PrivacyManager(settingsRepository)
    }

    val pluginManager: PluginManager by lazy {
        PluginManager(database.pluginDao(), settingsRepository)
    }

    val aiAssistant: AiAssistant by lazy {
        AiAssistant(settingsRepository)
    }

    val energyManager: EnergyManager by lazy {
        EnergyManager(requireContext(), settingsRepository)
    }

    val notificationHelper: NotificationHelper by lazy {
        NotificationHelper(requireContext())
    }

    /**
     * Prefers the native TDLib transport when a JNI bridge is bundled,
     * otherwise falls back to the offline demo client.
     */
    val telegramClient: TelegramClient by lazy {
        val gateway = TdLibNativeGateway()
        if (gateway.isNativeAvailable) {
            TdLibTelegramClient(
                gateway = gateway,
                settings = settingsRepository,
                chatDao = database.chatDao(),
                messageDao = database.messageDao(),
                folderDao = database.folderDao(),
                archiveDao = database.archiveDao()
            )
        } else {
            DemoTelegramClient(
                settings = settingsRepository,
                chatDao = database.chatDao(),
                messageDao = database.messageDao(),
                folderDao = database.folderDao(),
                archiveDao = database.archiveDao()
            )
        }
    }

    private fun bootstrap() {
        applicationScope.launch {
            runCatching { pluginManager.seedBuiltIns() }
            runCatching {
                val settings = settingsRepository.current()
                mediaRepository.clearOlderThan(settings.mediaCacheDays)
                archiveRepository.clearOlderThan(settings.mediaCacheDays)
            }
            runCatching { notificationHelper.ensureChannels() }
        }
    }
}
