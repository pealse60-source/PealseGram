package com.pealsegram.app.data.plugins

import com.pealsegram.app.data.local.dao.PluginDao
import com.pealsegram.app.data.local.entity.PluginEntity
import com.pealsegram.app.data.local.toDomain
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.domain.model.PluginInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class PluginDefinition(
    val id: String,
    val name: String,
    val description: String,
    val permissions: Set<String>,
    val version: String = "1.0.0"
)

/** Built-in plugins shipped with PealseGram. */
object BuiltInPlugins {
    val all = listOf(
        PluginDefinition(
            id = "auto_reply",
            name = "Автоответчик",
            description = "Отвечает на входящие, когда включён режим «Не беспокоить».",
            permissions = setOf("messages", "notifications")
        ),
        PluginDefinition(
            id = "chat_stats",
            name = "Статистика чатов",
            description = "Считает сообщения, медиа и активность по каждому чату.",
            permissions = setOf("storage")
        ),
        PluginDefinition(
            id = "quick_translate",
            name = "Быстрый перевод",
            description = "Переводит выделенное сообщение через ИИ-ассистента.",
            permissions = setOf("messages", "network", "ai")
        ),
        PluginDefinition(
            id = "ghost_typing",
            name = "Ghost typing",
            description = "Не отправляет статус «печатает» в Ghost Mode.",
            permissions = setOf("messages")
        ),
        PluginDefinition(
            id = "backup_export",
            name = "Экспорт архива",
            description = "Выгружает локальный архив сообщений в JSON.",
            permissions = setOf("storage", "messages")
        )
    )
}

class PluginManager(
    private val pluginDao: PluginDao,
    private val settings: SettingsRepository
) {
    val plugins: Flow<List<PluginInfo>> = combine(
        pluginDao.observeAll(),
        settings.settings
    ) { entities, prefs ->
        entities.map { entity ->
            entity.toDomain().copy(enabled = entity.id in prefs.enabledPlugins)
        }
    }

    suspend fun seedBuiltIns() {
        if (pluginDao.getAll().isEmpty()) {
            pluginDao.upsertAll(
                BuiltInPlugins.all.map { definition ->
                    PluginEntity(
                        id = definition.id,
                        name = definition.name,
                        description = definition.description,
                        version = definition.version,
                        enabled = false,
                        permissionsCsv = definition.permissions.joinToString(","),
                        settingsJson = "{}",
                        builtIn = true
                    )
                }
            )
        }
    }

    suspend fun setEnabled(id: String, enabled: Boolean) {
        pluginDao.setEnabled(id, enabled)
        settings.update { current ->
            current.copy(
                enabledPlugins = if (enabled) current.enabledPlugins + id
                else current.enabledPlugins - id
            )
        }
    }

    suspend fun saveSettings(id: String, json: String) {
        pluginDao.setSettings(id, json)
    }

    suspend fun isEnabled(id: String): Boolean = id in settings.current().enabledPlugins

    fun permissionsOf(id: String): Set<String> =
        BuiltInPlugins.all.firstOrNull { it.id == id }?.permissions.orEmpty()
}
