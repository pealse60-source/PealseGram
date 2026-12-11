package com.pealsegram.app.data.plugins

import com.pealsegram.app.data.local.dao.PluginDao
import com.pealsegram.app.data.local.entity.PluginEntity
import com.pealsegram.app.data.local.toDomain
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.domain.model.PluginInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import org.json.JSONObject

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

    /**
     * Installs a declarative plugin from JSON. Only the permissions documented
     * in [allowedPermissions] are accepted, and built-in ids cannot be
     * overwritten. This keeps the plugin surface auditable.
     */
    suspend fun installFromJson(raw: String): PluginInfo {
        val json = runCatching { JSONObject(raw) }.getOrElse {
            error("Файл плагина должен содержать JSON")
        }
        val id = json.optString("id").trim()
        require(id.matches(Regex("^[a-z][a-z0-9_]{2,39}$"))) {
            "id плагина: строчные латинские буквы, цифры и _ (3–40 символов)"
        }
        require(BuiltInPlugins.all.none { it.id == id }) {
            "Нельзя заменить встроенный плагин «$id»"
        }
        val name = json.optString("name").trim()
        require(name.isNotBlank()) { "У плагина должно быть имя" }
        val permissions = json.optJSONArray("permissions")
        val parsedPermissions = buildSet {
            if (permissions != null) {
                for (i in 0 until permissions.length()) {
                    val permission = permissions.optString(i).trim()
                    if (permission in allowedPermissions) add(permission)
                }
            }
        }
        val version = json.optString("version").ifBlank { "1.0.0" }
        val description = json.optString("description").trim()
        val entity = PluginEntity(
            id = id,
            name = name,
            description = description,
            version = version,
            enabled = false,
            permissionsCsv = parsedPermissions.joinToString(","),
            settingsJson = json.optJSONObject("settings")?.toString() ?: "{}",
            builtIn = false
        )
        pluginDao.upsertAll(listOf(entity))
        return PluginInfo(
            id = id,
            name = name,
            description = description,
            version = version,
            enabled = false,
            permissions = parsedPermissions,
            settingsJson = entity.settingsJson,
            builtIn = false
        )
    }

    fun exportJson(plugin: PluginInfo): String = JSONObject()
        .put("id", plugin.id)
        .put("name", plugin.name)
        .put("description", plugin.description)
        .put("version", plugin.version)
        .put("permissions", org.json.JSONArray(plugin.permissions.toList()))
        .put("settings", runCatching { JSONObject(plugin.settingsJson) }.getOrElse { JSONObject() })
        .toString(2)

    private companion object {
        val allowedPermissions = setOf("messages", "notifications", "network", "storage", "ai")
    }
}
