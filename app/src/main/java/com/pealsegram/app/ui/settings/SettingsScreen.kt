package com.pealsegram.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pealsegram.app.domain.model.ThemeMode
import com.pealsegram.app.ui.common.SectionTitle
import com.pealsegram.app.ui.common.SettingsCard
import com.pealsegram.app.ui.common.SettingsRow

enum class SettingsPage(val title: String) {
    ROOT("Настройки"),
    APPEARANCE("Оформление"),
    BUBBLES("Пузыри сообщений"),
    FONTS("Шрифты"),
    PRIVACY("Приватность"),
    MEDIA("Медиа и кэш"),
    ENERGY("Энергосбережение"),
    PROXY("Прокси и соединение"),
    AI("ИИ-ассистент"),
    PLUGINS("Плагины"),
    NOTIFICATIONS("Уведомления")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenHidden: () -> Unit,
    onLock: () -> Unit,
    onLogout: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val fonts by viewModel.fonts.collectAsStateWithLifecycle()
    val plugins by viewModel.plugins.collectAsStateWithLifecycle()
    val battery by viewModel.battery.collectAsStateWithLifecycle()
    val cacheBytes by viewModel.cacheBytes.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(SettingsPage.ROOT) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }

    BackHandler {
        if (page == SettingsPage.ROOT) onBack() else page = SettingsPage.ROOT
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = {
                        if (page == SettingsPage.ROOT) onBack() else page = SettingsPage.ROOT
                    }) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                },
                title = {
                    Text(
                        page.title,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                (fadeIn(tween(220)) +
                    slideInHorizontally(tween(220)) { width -> width / 14 })
                    .togetherWith(fadeOut(tween(120)))
            },
            label = "settings-page"
        ) { currentPage ->
            when (currentPage) {
                SettingsPage.ROOT -> SettingsHome(
                    settings = settings,
                    enabledPlugins = plugins.count { it.enabled },
                    onOpenPage = { page = it },
                    onOpenEditor = onOpenEditor,
                    onOpenArchive = onOpenArchive,
                    onOpenHidden = onOpenHidden,
                    onLock = onLock,
                    onLogout = onLogout,
                    modifier = Modifier.padding(padding)
                )
                SettingsPage.APPEARANCE -> AppearancePage(
                    settings = settings,
                    viewModel = viewModel,
                    onOpenBubbles = { page = SettingsPage.BUBBLES },
                    onOpenFonts = { page = SettingsPage.FONTS },
                    onOpenEditor = onOpenEditor,
                    modifier = Modifier.padding(padding)
                )
                SettingsPage.BUBBLES -> BubblesPage(
                    settings = settings,
                    viewModel = viewModel,
                    modifier = Modifier.padding(padding)
                )
                SettingsPage.FONTS -> FontsPage(
                    fonts = fonts,
                    selectedFontId = settings.fontId,
                    busy = busy,
                    viewModel = viewModel,
                    modifier = Modifier.padding(padding)
                )
                SettingsPage.PRIVACY -> PrivacyPage(
                    settings = settings,
                    viewModel = viewModel,
                    onLock = onLock,
                    modifier = Modifier.padding(padding)
                )
                SettingsPage.MEDIA -> MediaPage(
                    settings = settings,
                    cacheBytes = cacheBytes,
                    viewModel = viewModel,
                    onOpenArchive = onOpenArchive,
                    modifier = Modifier.padding(padding)
                )
                SettingsPage.ENERGY -> EnergyPage(
                    settings = settings,
                    battery = battery,
                    viewModel = viewModel,
                    modifier = Modifier.padding(padding)
                )
                SettingsPage.PROXY -> ProxyPage(
                    settings = settings,
                    viewModel = viewModel,
                    busy = busy,
                    modifier = Modifier.padding(padding)
                )
                SettingsPage.AI -> AiPage(
                    settings = settings,
                    busy = busy,
                    viewModel = viewModel,
                    modifier = Modifier.padding(padding)
                )
                SettingsPage.PLUGINS -> PluginsPage(
                    plugins = plugins,
                    viewModel = viewModel,
                    modifier = Modifier.padding(padding)
                )
                SettingsPage.NOTIFICATIONS -> NotificationsPage(
                    settings = settings,
                    viewModel = viewModel,
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
}

@Composable
private fun SettingsHome(
    settings: com.pealsegram.app.data.settings.AppSettings,
    enabledPlugins: Int,
    onOpenPage: (SettingsPage) -> Unit,
    onOpenEditor: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenHidden: () -> Unit,
    onLock: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp
        )
    ) {
        item {
            SectionTitle("Персонализация")
            SettingsCard {
                SettingsRow(
                    "Оформление",
                    themeLabel(settings.themeMode) +
                        if (settings.dynamicColor) " · Material You" else "",
                    Icons.Rounded.Palette,
                    onClick = { onOpenPage(SettingsPage.APPEARANCE) }
                )
                SettingsRow(
                    "Пузыри сообщений",
                    "Цвет, градиент, форма и обводка",
                    Icons.Rounded.ChatBubbleOutline,
                    onClick = { onOpenPage(SettingsPage.BUBBLES) }
                )
                SettingsRow(
                    "Редактор интерфейса",
                    "Drag & Drop, прозрачность и скругления",
                    Icons.Rounded.Dashboard,
                    onClick = onOpenEditor
                )
                SettingsRow(
                    "Кастомные шрифты",
                    "Импорт TTF/OTF и предпросмотр",
                    Icons.Rounded.FontDownload,
                    onClick = { onOpenPage(SettingsPage.FONTS) }
                )
            }
        }
        item {
            SectionTitle("Приватность и данные")
            SettingsCard {
                SettingsRow(
                    "Ghost Mode",
                    if (settings.ghostModeEnabled) "Включён · PIN и биометрия"
                    else "Выключен",
                    Icons.Rounded.Shield,
                    onClick = { onOpenPage(SettingsPage.PRIVACY) }
                )
                SettingsRow(
                    "Скрытые чаты",
                    "Жесты и приватный список",
                    Icons.Rounded.VisibilityOff,
                    onClick = onOpenHidden
                )
                SettingsRow(
                    "Локальный архив",
                    if (settings.archiveEnabled) "Сохраняет удалённые сообщения"
                    else "Отключён",
                    Icons.Rounded.Archive,
                    onClick = onOpenArchive
                )
                SettingsRow(
                    "Медиа и кэш",
                    "Автозагрузка и срок хранения",
                    Icons.Rounded.Storage,
                    onClick = { onOpenPage(SettingsPage.MEDIA) }
                )
            }
        }
        item {
            SectionTitle("Соединение и питание")
            SettingsCard {
                SettingsRow(
                    "Прокси",
                    if (settings.proxyEnabled) {
                        "${settings.proxyType.name} · ${settings.proxyHost}"
                    } else "Не используется",
                    Icons.Rounded.VpnKey,
                    onClick = { onOpenPage(SettingsPage.PROXY) }
                )
                SettingsRow(
                    "Энергосбережение",
                    energyLabel(settings),
                    Icons.Rounded.BatterySaver,
                    onClick = { onOpenPage(SettingsPage.ENERGY) }
                )
                SettingsRow(
                    "Уведомления",
                    if (settings.notificationsEnabled) "Включены" else "Выключены",
                    Icons.Rounded.Notifications,
                    onClick = { onOpenPage(SettingsPage.NOTIFICATIONS) }
                )
            }
        }
        item {
            SectionTitle("Расширения")
            SettingsCard {
                SettingsRow(
                    "Плагины",
                    "Включено: $enabledPlugins из 5",
                    Icons.Rounded.Power,
                    onClick = { onOpenPage(SettingsPage.PLUGINS) }
                )
                SettingsRow(
                    "ИИ-ассистент",
                    "${settings.aiProvider.name} · ${settings.aiModel}",
                    Icons.Rounded.AutoAwesome,
                    onClick = { onOpenPage(SettingsPage.AI) }
                )
            }
        }
        item {
            SectionTitle("Безопасность сеанса")
            SettingsCard {
                if (settings.pinHash != null) {
                    SettingsRow(
                        "Заблокировать сейчас",
                        "Сразу скрыть переписку",
                        Icons.Rounded.Lock,
                        onClick = onLock
                    )
                }
                SettingsRow(
                    "Выйти из аккаунта",
                    "Локальные данные останутся на устройстве",
                    Icons.Rounded.Logout,
                    onClick = onLogout
                )
            }
        }
    }
}

private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "Как в системе"
    ThemeMode.LIGHT -> "Светлая"
    ThemeMode.DARK -> "Тёмная"
    ThemeMode.AMOLED -> "AMOLED"
    ThemeMode.MATERIAL_YOU -> "Material You"
}

private fun energyLabel(settings: com.pealsegram.app.data.settings.AppSettings): String =
    when (settings.energyMode) {
        com.pealsegram.app.domain.model.EnergyMode.NORMAL -> "Обычный режим"
        com.pealsegram.app.domain.model.EnergyMode.SAVER -> "Экономия заряда"
        com.pealsegram.app.domain.model.EnergyMode.ULTRA -> "Ультра-экономия"
    }
