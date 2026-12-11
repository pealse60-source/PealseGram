package com.pealsegram.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VoiceChat
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pealsegram.app.data.energy.BatteryInfo
import com.pealsegram.app.data.settings.AppSettings
import com.pealsegram.app.domain.model.AiProvider
import com.pealsegram.app.domain.model.EnergyMode
import com.pealsegram.app.domain.model.ProxyType
import com.pealsegram.app.ui.common.SectionTitle
import com.pealsegram.app.ui.common.SettingsCard
import com.pealsegram.app.ui.common.SettingsRow
import com.pealsegram.app.ui.common.formatBytes
import com.pealsegram.app.ui.widget.WidgetUpdater

@Composable
fun MediaPage(
    settings: AppSettings,
    cacheBytes: Long,
    viewModel: SettingsViewModel,
    onOpenArchive: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp
        )
    ) {
        item {
            SectionTitle("Автозагрузка")
            SettingsCard {
                SwitchRow("Фото", "Загружать автоматически", settings.autoloadPhotos,
                    viewModel::setAutoloadPhotos, Icons.Rounded.Image)
                SwitchRow("Видео", "Может расходовать трафик", settings.autoloadVideos,
                    viewModel::setAutoloadVideos, Icons.Rounded.Movie)
                SwitchRow("Голосовые", "Автозагрузка voice note", settings.autoloadVoice,
                    viewModel::setAutoloadVoice, Icons.Rounded.VoiceChat)
                SwitchRow("Только Wi-Fi", "Не скачивать медиа в мобильной сети",
                    settings.autoloadWifiOnly, viewModel::setAutoloadWifiOnly,
                    Icons.Rounded.Cached)
            }
        }
        item {
            SectionTitle("Кэш")
            SettingsCard {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Размер медиа-кэша", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                formatBytes(cacheBytes),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        "Хранить файлы: ${settings.mediaCacheDays} дн.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                    Slider(
                        value = settings.mediaCacheDays.toFloat(),
                        onValueChange = { viewModel.setCacheDays(it.toInt()) },
                        valueRange = 1f..180f,
                        steps = 179
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = viewModel::refreshCache,
                            modifier = Modifier.weight(1f)
                        ) { Text("Обновить") }
                        OutlinedButton(
                            onClick = viewModel::clearMediaCache,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Очистить")
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("Локальный архив")
            SettingsCard {
                SwitchRow(
                    "Сохранять удалённые",
                    "Копии сообщений остаются в Room",
                    settings.archiveEnabled,
                    viewModel::setArchiveEnabled,
                    Icons.Rounded.Storage
                )
                SettingsRow(
                    "Открыть архив",
                    "Просмотр и поиск удалённых сообщений",
                    Icons.Rounded.Storage,
                    onClick = onOpenArchive
                )
                SettingsRow(
                    "Очистить архив",
                    "Удалить все локальные копии",
                    Icons.Rounded.DeleteSweep,
                    onClick = viewModel::clearArchive
                )
            }
        }
    }
}

@Composable
fun EnergyPage(
    settings: AppSettings,
    battery: BatteryInfo,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp
        )
    ) {
        item {
            SectionTitle("Батарея")
            SettingsCard {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${battery.levelPercent}% · ${
                                if (battery.charging) "заряжается" else "от батареи"
                            }",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    LinearProgressIndicator(
                        progress = { battery.levelPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .height(8.dp),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    if (battery.isLow) {
                        Text(
                            "Низкий заряд: PealseGram автоматически переключит режим экономии.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        }
        item {
            SectionTitle("Режим")
            SettingsCard {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EnergyMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.energyMode == mode,
                            onClick = { viewModel.setEnergyMode(mode) },
                            label = { Text(energyTitle(mode)) }
                        )
                    }
                }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        when (settings.energyMode) {
                            EnergyMode.NORMAL -> "Полная функциональность и анимации."
                            EnergyMode.SAVER -> "Меньше фоновой активности, экономия трафика."
                            EnergyMode.ULTRA -> "Анимации отключены, WorkManager задачи остановлены."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SwitchRow(
                    "Анимации",
                    "Плавные переходы интерфейса",
                    settings.animationsEnabled,
                    viewModel::setAnimationsEnabled,
                    Icons.Rounded.AutoAwesome
                )
            }
        }
    }
}

@Composable
fun ProxyPage(
    settings: AppSettings,
    viewModel: SettingsViewModel,
    busy: Boolean,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp
        )
    ) {
        item {
            SectionTitle("Telegram API")
            SettingsCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "TDLib требует api_id и api_hash, полученные на my.telegram.org. " +
                            "Значения можно также передать при сборке через " +
                            "-Ppealsegram.apiId и -Ppealsegram.apiHash.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = if (settings.telegramApiId == 0) "" else settings.telegramApiId.toString(),
                        onValueChange = viewModel::setTelegramApiId,
                        label = { Text("api_id") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.telegramApiHash,
                        onValueChange = viewModel::setTelegramApiHash,
                        label = { Text("api_hash") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Изменения применяются после повторного входа в аккаунт.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
        item {
            SectionTitle("Тип прокси")
            SettingsCard {
                Row(
                    Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProxyType.entries.forEach { type ->
                        FilterChip(
                            selected = settings.proxyType == type,
                            onClick = { viewModel.setProxyType(type) },
                            label = {
                                Text(if (type == ProxyType.MT_PROTO) "MTProto" else "SOCKS5")
                            }
                        )
                    }
                }
                SwitchRow(
                    "Использовать прокси",
                    "Применить после сохранения",
                    settings.proxyEnabled,
                    viewModel::setProxyEnabled,
                    Icons.Rounded.VpnKey
                )
            }
        }
        item {
            SectionTitle("Параметры")
            SettingsCard {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = settings.proxyHost,
                        onValueChange = viewModel::setProxyHost,
                        label = { Text("Сервер") },
                        placeholder = { Text("proxy.example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = if (settings.proxyPort == 0) "" else settings.proxyPort.toString(),
                        onValueChange = viewModel::setProxyPort,
                        label = { Text("Порт") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (settings.proxyType == ProxyType.SOCKS5) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = settings.proxyUsername,
                            onValueChange = viewModel::setProxyUser,
                            label = { Text("Логин (необязательно)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = settings.proxyPassword,
                            onValueChange = viewModel::setProxyPassword,
                            label = { Text("Пароль") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = settings.proxySecret,
                            onValueChange = viewModel::setProxySecret,
                            label = { Text("MTProto secret") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Секрет генерируется ботом @MTProxybot.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.setProxyEnabled(settings.proxyEnabled) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Применить")
                        }
                        OutlinedButton(
                            onClick = viewModel::testProxy,
                            enabled = !busy && settings.proxyEnabled,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Проверить")
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("Диагностика")
            SettingsCard {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        "Прокси применяется через TDLib addProxy. При ошибке проверьте " +
                            "сервер, порт и secret. SOCKS5 поддерживает логин и пароль.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AiPage(
    settings: AppSettings,
    busy: Boolean,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp
        )
    ) {
        item {
            SectionTitle("Провайдер")
            SettingsCard {
                Row(
                    Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiProvider.entries.forEach { provider ->
                        FilterChip(
                            selected = settings.aiProvider == provider,
                            onClick = { viewModel.setAiProvider(provider) },
                            label = { Text(provider.name) }
                        )
                    }
                }
                Text(
                    "Запросы отправляются напрямую с устройства в OpenAI-совместимый API.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }
        item {
            SectionTitle("Подключение")
            SettingsCard {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = settings.aiApiKey,
                        onValueChange = viewModel::setAiKey,
                        label = { Text("API-ключ") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.aiBaseUrl,
                        onValueChange = viewModel::setAiBaseUrl,
                        label = { Text("Base URL (необязательно)") },
                        placeholder = {
                            Text(
                                if (settings.aiProvider == AiProvider.DEEPSEEK)
                                    "https://api.deepseek.com"
                                else "https://api.openai.com"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.aiModel,
                        onValueChange = viewModel::setAiModel,
                        label = { Text("Модель") },
                        placeholder = {
                            Text(
                                if (settings.aiProvider == AiProvider.DEEPSEEK)
                                    "deepseek-chat" else "gpt-4o-mini"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = viewModel::testAi,
                        enabled = !busy && settings.aiApiKey.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                Modifier.width(18.dp).height(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Проверить подключение")
                    }
                }
            }
        }
        item {
            SectionTitle("Возможности")
            SettingsCard {
                SettingsRow(
                    "Перевод",
                    "Перевод последнего сообщения в чате",
                    Icons.Rounded.AutoAwesome
                )
                SettingsRow(
                    "Суммаризация",
                    "Краткое резюме переписки",
                    Icons.Rounded.AutoAwesome
                )
                SettingsRow(
                    "Генерация ответа",
                    "Черновик ответа в выбранном тоне",
                    Icons.Rounded.AutoAwesome
                )
                Text(
                    "Ключ хранится в DataStore приложения. Не используйте общий ключ " +
                        "на устройствах с несколькими пользователями.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

@Composable
fun NotificationsPage(
    settings: AppSettings,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var permissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> permissionGranted = granted }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp
        )
    ) {
        item {
            SectionTitle("Push-уведомления")
            SettingsCard {
                SwitchRow(
                    "Уведомления",
                    "FCM и локальные сообщения",
                    settings.notificationsEnabled,
                    viewModel::setNotificationsEnabled,
                    Icons.Rounded.Notifications
                )
                SwitchRow(
                    "Скрывать содержимое",
                    "Только «Новое сообщение»",
                    settings.hideNotificationContent,
                    viewModel::setHideNotificationContent,
                    Icons.Rounded.Notifications
                )
                SettingsRow(
                    "Разрешение Android",
                    if (permissionGranted) "Разрешено" else "Требуется разрешение",
                    Icons.Rounded.Notifications,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= 33) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
        }
        item {
            SectionTitle("Виджет")
            SettingsCard {
                SettingsRow(
                    "Виджет на рабочий стол",
                    "Последний чат и превью сообщения",
                    Icons.Rounded.Widgets,
                    onClick = {
                        WidgetUpdater.saveAndRefresh(
                            context,
                            "PealseGram",
                            "Чаты под рукой"
                        )
                    }
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        "Добавьте виджет PealseGram через меню рабочего стола. " +
                            "FCM работает после добавления google-services.json в CI.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(24.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun energyTitle(mode: EnergyMode): String = when (mode) {
    EnergyMode.NORMAL -> "Normal"
    EnergyMode.SAVER -> "Saver"
    EnergyMode.ULTRA -> "Ultra"
}
