package com.pealsegram.app.ui.settings

import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationImportant
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.pealsegram.app.data.settings.AppSettings
import com.pealsegram.app.ui.common.SectionTitle
import com.pealsegram.app.ui.common.SettingsCard
import com.pealsegram.app.ui.common.SettingsRow

@Composable
fun PrivacyPage(
    settings: AppSettings,
    viewModel: SettingsViewModel,
    onLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val biometricAvailable = remember {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }
    var showPinDialog by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp
        )
    ) {
        item {
            SectionTitle("Ghost Mode")
            SettingsCard {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Ghost Mode скрывает содержимое уведомлений, " +
                                "защищает переключатель задач и блокирует приложение PIN-кодом.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                SwitchRow(
                    "Ghost Mode",
                    if (settings.ghostModeEnabled) "Активен" else "Выключен",
                    settings.ghostModeEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && settings.pinHash == null) {
                            showPinDialog = true
                        } else {
                            viewModel.setGhostMode(enabled)
                        }
                    }
                )
                SettingsRow(
                    title = if (settings.pinHash == null) "Установить PIN-код" else "Изменить PIN-код",
                    subtitle = if (settings.pinHash == null) "4–8 цифр для разблокировки"
                    else "PIN-код установлен",
                    icon = Icons.Rounded.Password,
                    onClick = {
                        pin = ""
                        confirm = ""
                        pinError = null
                        showPinDialog = true
                    }
                )
                if (settings.pinHash != null) {
                    SettingsRow(
                        "Удалить PIN-код",
                        "Отключит Ghost Mode и биометрию",
                        Icons.Rounded.LockOpen,
                        onClick = viewModel::clearPin
                    )
                }
                SwitchRow(
                    "Биометрия",
                    if (biometricAvailable) "Отпечаток или лицо"
                    else "Биометрия недоступна на устройстве",
                    settings.biometricEnabled && settings.pinHash != null,
                    enabled = biometricAvailable && settings.pinHash != null,
                    onCheckedChange = viewModel::setBiometric
                )
            }
        }
        item {
            SectionTitle("Защита содержимого")
            SettingsCard {
                SwitchRow(
                    "Скрывать текст уведомлений",
                    "Показывать только «Новое сообщение»",
                    settings.hideNotificationContent,
                    onCheckedChange = viewModel::setHideNotificationContent
                )
                SwitchRow(
                    "Защита от скриншотов",
                    "FLAG_SECURE для экранов и списка задач",
                    settings.secureScreen || settings.ghostModeEnabled,
                    enabled = !settings.ghostModeEnabled,
                    onCheckedChange = viewModel::setSecureScreen
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(
                        "Автоблокировка: ${settings.autoLockMinutes} мин",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        "После сворачивания приложения",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = settings.autoLockMinutes.toFloat(),
                        onValueChange = { viewModel.setAutoLock(it.toInt()) },
                        valueRange = 0f..30f,
                        steps = 29
                    )
                }
                if (settings.pinHash != null) {
                    SettingsRow(
                        "Заблокировать сейчас",
                        "Скрыть содержимое немедленно",
                        Icons.Rounded.Lock,
                        onClick = onLock
                    )
                }
            }
        }
        item {
            SectionTitle("Уведомления")
            SettingsCard {
                SwitchRow(
                    "Скрывать контент",
                    "Работает и в FCM push-уведомлениях",
                    settings.hideNotificationContent,
                    onCheckedChange = viewModel::setHideNotificationContent
                )
                SettingsRow(
                    "Приватный режим уведомлений",
                    "Без отправителя и текста сообщения",
                    Icons.Rounded.NotificationImportant
                )
                SettingsRow(
                    "Ghost Mode и уведомления",
                    "Содержимое скрывается, когда Ghost Mode включён",
                    Icons.Rounded.VisibilityOff
                )
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            icon = { Icon(Icons.Rounded.Password, contentDescription = null) },
            title = { Text("PIN-код Ghost Mode") },
            text = {
                Column {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            pin = it.filter(Char::isDigit).take(8)
                            pinError = null
                        },
                        label = { Text("Новый PIN (4–8 цифр)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = {
                            confirm = it.filter(Char::isDigit).take(8)
                            pinError = null
                        },
                        label = { Text("Повторите PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        isError = pinError != null,
                        supportingText = pinError?.let { { Text(it) } }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    when {
                        pin.length !in 4..8 -> pinError = "PIN должен содержать 4–8 цифр"
                        pin != confirm -> pinError = "PIN-коды не совпадают"
                        else -> {
                            viewModel.setPin(pin)
                            showPinDialog = false
                        }
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}
