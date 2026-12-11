package com.pealsegram.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pealsegram.app.data.telegram.AuthState
import com.pealsegram.app.domain.model.ThemeMode
import com.pealsegram.app.ui.archive.ArchiveScreen
import com.pealsegram.app.ui.archive.ArchiveViewModel
import com.pealsegram.app.ui.auth.AuthScreen
import com.pealsegram.app.ui.auth.AuthViewModel
import com.pealsegram.app.ui.chat.ChatScreen
import com.pealsegram.app.ui.chat.ChatViewModel
import com.pealsegram.app.ui.editor.LayoutEditorScreen
import com.pealsegram.app.ui.editor.LayoutEditorViewModel
import com.pealsegram.app.ui.main.HiddenChatsScreen
import com.pealsegram.app.ui.main.MainScreen
import com.pealsegram.app.ui.main.MainViewModel
import com.pealsegram.app.ui.privacy.LockScreen
import com.pealsegram.app.ui.settings.SettingsScreen
import com.pealsegram.app.ui.settings.SettingsViewModel
import com.pealsegram.app.ui.theme.PealTealDeep
import com.pealsegram.app.ui.theme.PealseGramTheme

private enum class AppScreen {
    MAIN, CHAT, SETTINGS, ARCHIVE, HIDDEN, EDITOR
}

@Composable
fun PealseGramRoot(
    appViewModel: AppViewModel,
    initialChatId: Long? = null,
    onInitialChatHandled: () -> Unit = {}
) {
    val settings by appViewModel.settings.collectAsStateWithLifecycle()
    val contentReady by appViewModel.contentReady.collectAsStateWithLifecycle()
    val fontFamily by appViewModel.fontFamily.collectAsStateWithLifecycle()
    val authState by appViewModel.authState.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM, ThemeMode.MATERIAL_YOU -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val amoled = settings.themeMode == ThemeMode.AMOLED

    PealseGramTheme(
        darkTheme = darkTheme,
        amoled = amoled,
        dynamicColor = settings.dynamicColor || settings.themeMode == ThemeMode.MATERIAL_YOU,
        accentColor = settings.accentColor,
        fontFamily = fontFamily,
        fontScale = settings.fontScale
    ) {
        SecureWindowEffect(settings.secureScreen || settings.ghostModeEnabled)
        NotificationPermissionEffect(
            authState = authState,
            notificationsEnabled = settings.notificationsEnabled
        )

        val needsLock = settings.ghostModeEnabled && settings.pinHash != null
        var unlocked by rememberSaveable { mutableStateOf(false) }
        var stoppedAt by remember { mutableLongStateOf(0L) }
        val lifecycleOwner = LocalLifecycleOwner.current

        DisposableEffect(lifecycleOwner, needsLock, settings.autoLockMinutes) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> stoppedAt = System.currentTimeMillis()
                    Lifecycle.Event.ON_START -> {
                        if (needsLock && stoppedAt > 0) {
                            val timeout = settings.autoLockMinutes * 60_000L
                            if (System.currentTimeMillis() - stoppedAt >= timeout) {
                                unlocked = false
                            }
                            stoppedAt = 0L
                        }
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        Box(Modifier.fillMaxSize()) {
            if (!contentReady) {
                ThemeLoadingSplash()
            } else when {
                authState !is AuthState.Ready -> {
                    val authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
                    AuthScreen(viewModel = authViewModel, onAuthorized = {})
                }
                needsLock && !unlocked -> {
                    LockScreen(onUnlock = { unlocked = true })
                }
                else -> {
                    SignedInApp(
                        appViewModel = appViewModel,
                        onLock = { unlocked = false },
                        initialChatId = initialChatId,
                        onInitialChatHandled = onInitialChatHandled
                    )
                }
            }
        }
    }
}

@Composable
private fun SignedInApp(
    appViewModel: AppViewModel,
    onLock: () -> Unit,
    initialChatId: Long?,
    onInitialChatHandled: () -> Unit
) {
    val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.Factory)
    var screenName by rememberSaveable { mutableStateOf(AppScreen.MAIN.name) }
    var activeChatId by rememberSaveable { mutableLongStateOf(0L) }
    var archiveReturn by rememberSaveable { mutableStateOf(AppScreen.MAIN.name) }
    var hiddenReturn by rememberSaveable { mutableStateOf(AppScreen.MAIN.name) }

    val screen = runCatching { AppScreen.valueOf(screenName) }.getOrDefault(AppScreen.MAIN)

    fun openChat(chatId: Long) {
        activeChatId = chatId
        screenName = AppScreen.CHAT.name
    }

    fun openArchive(returnTo: AppScreen) {
        archiveReturn = returnTo.name
        screenName = AppScreen.ARCHIVE.name
    }

    LaunchedEffect(initialChatId) {
        val target = initialChatId ?: return@LaunchedEffect
        if (target > 0L) {
            openChat(target)
            onInitialChatHandled()
        }
    }

    when (screen) {
        AppScreen.MAIN -> MainScreen(
            viewModel = mainViewModel,
            onOpenChat = ::openChat,
            onOpenSettings = { screenName = AppScreen.SETTINGS.name },
            onOpenArchive = { openArchive(AppScreen.MAIN) },
            onOpenHidden = {
                hiddenReturn = AppScreen.MAIN.name
                screenName = AppScreen.HIDDEN.name
            },
            onLock = onLock
        )

        AppScreen.CHAT -> {
            if (activeChatId == 0L) {
                screenName = AppScreen.MAIN.name
            } else {
                val chatViewModel: ChatViewModel = viewModel(
                    key = "chat-$activeChatId",
                    factory = ChatViewModel.factory(activeChatId)
                )
                ChatScreen(
                    viewModel = chatViewModel,
                    onBack = { screenName = AppScreen.MAIN.name },
                    onOpenArchive = { openArchive(AppScreen.CHAT) }
                )
            }
        }

        AppScreen.SETTINGS -> {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory
            )
            SettingsScreen(
                viewModel = settingsViewModel,
                onBack = { screenName = AppScreen.MAIN.name },
                onOpenEditor = { screenName = AppScreen.EDITOR.name },
                onOpenArchive = { openArchive(AppScreen.SETTINGS) },
                onOpenHidden = {
                    hiddenReturn = AppScreen.SETTINGS.name
                    screenName = AppScreen.HIDDEN.name
                },
                onLock = onLock,
                onLogout = appViewModel::logout
            )
        }

        AppScreen.ARCHIVE -> {
            val archiveViewModel: ArchiveViewModel = viewModel(
                factory = ArchiveViewModel.Factory
            )
            ArchiveScreen(
                viewModel = archiveViewModel,
                onBack = { screenName = archiveReturn }
            )
        }

        AppScreen.HIDDEN -> HiddenChatsScreen(
            viewModel = mainViewModel,
            onBack = { screenName = hiddenReturn },
            onOpenChat = ::openChat,
            onLock = onLock
        )

        AppScreen.EDITOR -> {
            val editorViewModel: LayoutEditorViewModel = viewModel(
                factory = LayoutEditorViewModel.Factory
            )
            LayoutEditorScreen(
                viewModel = editorViewModel,
                onBack = { screenName = AppScreen.SETTINGS.name }
            )
        }
    }

    BackHandler(
        enabled = screen == AppScreen.CHAT ||
            screen == AppScreen.ARCHIVE ||
            screen == AppScreen.HIDDEN ||
            screen == AppScreen.EDITOR
    ) {
        screenName = when (screen) {
            AppScreen.CHAT -> AppScreen.MAIN.name
            AppScreen.ARCHIVE -> archiveReturn
            AppScreen.HIDDEN -> hiddenReturn
            AppScreen.EDITOR -> AppScreen.SETTINGS.name
            else -> AppScreen.MAIN.name
        }
    }
}

@Composable
private fun SecureWindowEffect(secure: Boolean) {
    val context = LocalContext.current
    val activity = context.findActivity()
    DisposableEffect(secure, activity) {
        if (activity != null) {
            if (secure) {
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        onDispose {
            if (activity != null && secure) {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}

@Composable
private fun NotificationPermissionEffect(
    authState: AuthState,
    notificationsEnabled: Boolean
) {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    var requested by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(authState, notificationsEnabled) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (authState is AuthState.Ready && notificationsEnabled && !granted && !requested) {
            requested = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun ThemeLoadingSplash() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PealTealDeep),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(54.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "PealseGram",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Spacer(Modifier.height(18.dp))
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
