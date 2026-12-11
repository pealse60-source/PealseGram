package com.pealsegram.app.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pealsegram.app.domain.model.PluginInfo
import com.pealsegram.app.ui.common.SectionTitle
import com.pealsegram.app.ui.common.SettingsCard

@Composable
fun PluginsPage(
    plugins: List<PluginInfo>,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    var editing by remember { mutableStateOf<PluginInfo?>(null) }
    var json by remember { mutableStateOf("{}") }
    val context = LocalContext.current
    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()
            }.onSuccess(viewModel::installPlugin)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionTitle("Установленные плагины")
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Плагины расширяют PealseGram. Перед включением проверьте разрешения: " +
                        "они показывают, к каким данным получит доступ расширение.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    importer.launch(arrayOf("application/json", "text/*", "*/*"))
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Импортировать плагин (JSON)")
            }
            Text(
                "Разрешены только декларативные плагины с permissions: messages, " +
                    "notifications, network, storage, ai.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            )
        }
        items(plugins, key = { it.id }) { plugin ->
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Extension,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                plugin.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "v${plugin.version} · ${if (plugin.builtIn) "встроенный" else "внешний"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            editing = plugin
                            json = plugin.settingsJson.ifBlank { "{}" }
                        }) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Настройки плагина")
                        }
                        Switch(
                            checked = plugin.enabled,
                            onCheckedChange = { viewModel.togglePlugin(plugin, it) }
                        )
                    }
                    Text(
                        plugin.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    Row(
                        Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        plugin.permissions.forEach { permission ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    permissionLabel(permission),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("Plugin API")
            SettingsCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Plugin API предоставляет плагинам доступ к сообщениям, " +
                            "уведомлениям, сети, хранилищу и ИИ только после явного разрешения.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Разрешения проверяются при каждом вызове. Отключённый плагин " +
                            "не получает событий и не может отправлять сообщения.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    editing?.let { plugin ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Настройки ${plugin.name}") },
            text = {
                Column {
                    Text(
                        "JSON-конфигурация плагина",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = json,
                        onValueChange = { json = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 5,
                        textStyle = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.savePluginSettings(plugin, json)
                    editing = null
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text("Отмена") }
            }
        )
    }
}

private fun permissionLabel(permission: String): String = when (permission) {
    "messages" -> "сообщения"
    "notifications" -> "уведомления"
    "network" -> "сеть"
    "storage" -> "хранилище"
    "ai" -> "ИИ"
    else -> permission
}
