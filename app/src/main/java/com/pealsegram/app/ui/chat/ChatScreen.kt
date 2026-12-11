package com.pealsegram.app.ui.chat

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.pealsegram.app.data.media.VoiceRecorder
import com.pealsegram.app.domain.model.BubbleSettings
import com.pealsegram.app.domain.model.BubbleShape
import com.pealsegram.app.domain.model.Message
import com.pealsegram.app.domain.model.MessageContentType
import com.pealsegram.app.domain.model.MessageStatus
import com.pealsegram.app.ui.common.Avatar
import com.pealsegram.app.ui.common.ChatAvatar
import com.pealsegram.app.ui.common.formatDateHeader
import com.pealsegram.app.ui.common.formatDuration
import com.pealsegram.app.ui.common.formatMessageTime
import kotlinx.coroutines.delay
import java.io.File
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onBack: () -> Unit,
    onOpenArchive: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    var showAttach by remember { mutableStateOf(false) }
    var showAi by remember { mutableStateOf(false) }
    var selectedForDelete by remember { mutableStateOf<Message?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    val recorder = remember { VoiceRecorder(context) }
    var recording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? -> uri?.let { viewModel.sendMedia(it, MessageContentType.PHOTO) } }
    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? -> uri?.let { viewModel.sendMedia(it, MessageContentType.VIDEO) } }
    val stickerPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? -> uri?.let { viewModel.sendMedia(it, MessageContentType.STICKER) } }
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? -> uri?.let { viewModel.sendMedia(it, MessageContentType.FILE) } }

    fun startRecording() {
        recorder.start()
            .onSuccess {
                recording = true
                recordSeconds = 0
            }
            .onFailure { viewModel.clearError() }
    }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) startRecording() }

    LaunchedEffect(recording) {
        while (recording) {
            delay(1000)
            recordSeconds++
        }
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex.coerceAtLeast(0))
        }
    }

    LaunchedEffect(state.error, state.archivedNotice) {
        val text = state.archivedNotice ?: state.error
        if (text != null) {
            snackbar.showSnackbar(text)
            if (state.archivedNotice != null) viewModel.dismissArchiveNotice()
            else viewModel.clearError()
        }
    }

    DisposableEffect(Unit) {
        onDispose { recorder.cancel() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChatAvatar(
                            title = state.chat?.title ?: "Чат",
                            accent = state.chat?.accent ?: 0xFF12B8A6,
                            avatarUrl = state.chat?.avatarUrl,
                            size = 38.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                state.chat?.title ?: "Чат",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (state.settings.ghostModeEnabled) "Ghost Mode"
                                else "online",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showAi = true }) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "ИИ-ассистент")
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Ещё")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Локальный архив") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Archive, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenArchive()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Очистить поле ввода") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    viewModel.setDraft("")
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (recording) {
                RecordingBar(
                    seconds = recordSeconds,
                    onCancel = {
                        recorder.cancel()
                        recording = false
                    },
                    onSend = {
                        recorder.stop()
                            .onSuccess { (file, seconds) ->
                                recording = false
                                viewModel.sendVoice(file.absolutePath, seconds)
                            }
                            .onFailure { recording = false }
                    }
                )
            } else {
                Composer(
                    draft = state.draft,
                    sending = state.sending,
                    onDraftChange = viewModel::setDraft,
                    onSend = viewModel::sendText,
                    onAttach = { showAttach = true },
                    onMic = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) startRecording()
                        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.16f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                itemsIndexed(
                    items = state.messages,
                    key = { _, message -> message.id }
                ) { index, message ->
                    val previous = state.messages.getOrNull(index - 1)
                    val showDate = previous == null ||
                        !sameDay(previous.timestamp, message.timestamp)
                    Column(Modifier.animateItem()) {
                        if (showDate) {
                            DateChip(formatDateHeader(message.timestamp))
                        }
                        MessageBubble(
                            message = message,
                            avatarAccent = state.chat?.accent ?: 0xFF12B8A6,
                            settings = state.settings.bubbles,
                            onLongPress = { selectedForDelete = message }
                        )
                    }
                }
            }
        }
    }

    if (showAttach) {
        ModalBottomSheet(
            onDismissRequest = { showAttach = false },
            sheetState = rememberModalBottomSheetState()
        ) {
            Text(
                "Вложение",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp)
            )
            AttachItem(Icons.Rounded.Image, "Фото") {
                showAttach = false
                photoPicker.launch("image/*")
            }
            AttachItem(Icons.Rounded.Movie, "Видео") {
                showAttach = false
                videoPicker.launch("video/*")
            }
            AttachItem(Icons.Rounded.StickyNote2, "Стикер") {
                showAttach = false
                stickerPicker.launch("image/*")
            }
            AttachItem(Icons.Rounded.InsertDriveFile, "Файл") {
                showAttach = false
                filePicker.launch("*/*")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAi) {
        AiSheet(
            title = state.aiTitle,
            result = state.aiResult,
            loading = state.aiLoading,
            onTranslate = viewModel::translateLast,
            onSummarize = viewModel::summarizeChat,
            onGenerate = viewModel::generateReply,
            onCopy = { text ->
                clipboard.setText(AnnotatedString(text))
            },
            onUse = {
                viewModel.useAiResultAsDraft()
                showAi = false
            },
            onDismiss = {
                viewModel.dismissAi()
                showAi = false
            }
        )
    }

    selectedForDelete?.let { message ->
        AlertDialog(
            onDismissRequest = { selectedForDelete = null },
            title = { Text("Удалить сообщение?") },
            text = {
                Text(
                    if (state.settings.archiveEnabled) {
                        "Копия сообщения останется в локальном архиве PealseGram."
                    } else {
                        "Сообщение будет удалено без возможности восстановления."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteMessage(message, forEveryone = true)
                    selectedForDelete = null
                }) { Text("Удалить у всех") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.deleteMessage(message, forEveryone = false)
                    selectedForDelete = null
                }) { Text("Удалить у меня") }
            }
        )
    }
}

@Composable
private fun Composer(
    draft: String,
    sending: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onAttach: () -> Unit,
    onMic: () -> Unit
) {
    Surface(
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
            IconButton(onClick = onAttach) {
                Icon(Icons.Rounded.Add, contentDescription = "Вложение")
            }
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Сообщение") },
                maxLines = 5,
                shape = RoundedCornerShape(22.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() })
            )
            IconButton(onClick = onMic) {
                Icon(Icons.Rounded.Mic, contentDescription = "Голосовое")
            }
            IconButton(
                onClick = onSend,
                enabled = draft.isNotBlank() && !sending,
                modifier = Modifier
                    .size(46.dp)
                    .background(
                        brush = Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary
                            )
                        ),
                        shape = CircleShape
                    )
            ) {
                if (sending) {
                    CircularProgressIndicator(
                        Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        Icons.Rounded.Send,
                        contentDescription = "Отправить",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun RecordingBar(
    seconds: Int,
    onCancel: () -> Unit,
    onSend: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, tonalElevation = 4.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.error, CircleShape))
            Spacer(Modifier.width(10.dp))
            Text(
                "Запись ${formatDuration(seconds)}",
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            IconButton(onClick = onCancel) {
                Icon(Icons.Rounded.Stop, contentDescription = "Отменить")
            }
            IconButton(onClick = onSend) {
                Icon(Icons.Rounded.Send, contentDescription = "Отправить голосовое")
            }
        }
    }
}

@Composable
private fun DateChip(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
        ) {
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: Message,
    avatarAccent: Long,
    settings: BubbleSettings,
    onLongPress: () -> Unit
) {
    val baseColor = Color(
        if (message.isOutgoing) settings.outgoingColor else settings.incomingColor
    )
    val shape = bubbleShape(settings, message.isOutgoing)
    val contentColor = if (baseColor.luminance() > 0.52f) Color(0xFF0C1512) else Color.White
    val secondary = contentColor.copy(alpha = 0.62f)
    val gradientEnd = lerp(
        baseColor,
        Color(settings.gradientEndColor),
        if (message.isOutgoing) 0.65f else 0.10f
    )
    val bubbleModifier = Modifier
        .widthIn(max = 330.dp)
        .shadow(if (message.isOutgoing) 3.dp else 1.dp, shape, clip = false)
        .clip(shape)
        .then(
            if (settings.gradientEnabled) {
                Modifier.background(
                    Brush.linearGradient(listOf(baseColor, gradientEnd))
                )
            } else {
                Modifier.background(baseColor)
            }
        )
        .then(
            if (settings.strokeWidthDp > 0f) {
                Modifier.border(
                    settings.strokeWidthDp.dp,
                    Color(settings.strokeColor),
                    shape
                )
            } else Modifier
        )
        .combinedClickable(onClick = {}, onLongClick = onLongPress)
        .padding(horizontal = 12.dp, vertical = 8.dp)

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        horizontalArrangement = if (message.isOutgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!message.isOutgoing) {
            Avatar(
                title = message.senderName.ifBlank { "T" },
                accent = avatarAccent,
                size = 28.dp,
                modifier = Modifier.padding(end = 6.dp)
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            if (!message.isOutgoing && message.senderName.isNotBlank()) {
                Text(
                    message.senderName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                )
            }
            Column(bubbleModifier.animateContentSize()) {
                when (message.contentType) {
                    MessageContentType.PHOTO -> PhotoContent(message, contentColor)
                    MessageContentType.VIDEO -> VideoContent(message, contentColor)
                    MessageContentType.STICKER -> StickerContent(message)
                    MessageContentType.VOICE -> VoiceContent(
                        message = message,
                        color = contentColor
                    )
                    else -> {}
                }
                if (message.text.isNotBlank() &&
                    message.contentType !in setOf(MessageContentType.STICKER)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = contentColor
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        formatMessageTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = secondary
                    )
                    if (message.isOutgoing) {
                        Spacer(Modifier.width(3.dp))
                        StatusIcon(message.status, secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoContent(message: Message, contentColor: Color) {
    val path = message.mediaPath
    if (mediaAvailable(path)) {
        val context = LocalContext.current
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(mediaData(path!!))
                .crossfade(true)
                .build(),
            contentDescription = "Фото",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(12.dp))
                .padding(bottom = 4.dp)
        )
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Image, contentDescription = null, tint = contentColor)
            Spacer(Modifier.width(6.dp))
            Text("Фото загружается…", color = contentColor)
        }
    }
}

@Composable
private fun VideoContent(message: Message, contentColor: Color) {
    val path = message.mediaPath
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center
    ) {
        if (mediaAvailable(path)) {
            val context = LocalContext.current
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(mediaData(path!!))
                    .videoFrameMillis(1_000)
                    .crossfade(true)
                    .build(),
                contentDescription = "Видео",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.45f)
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = "Воспроизвести",
                tint = contentColor,
                modifier = Modifier.padding(8.dp).size(30.dp)
            )
        }
    }
}

@Composable
private fun StickerContent(message: Message) {
    val path = message.mediaPath
    when {
        mediaAvailable(path) -> {
            val context = LocalContext.current
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(mediaData(path!!))
                    .crossfade(true)
                    .build(),
                contentDescription = "Стикер",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(150.dp)
            )
        }
        message.text.isNotBlank() -> Text(
            text = message.text,
            fontSize = 58.sp,
            lineHeight = 64.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        else -> Icon(
            Icons.Rounded.StickyNote2,
            contentDescription = "Стикер",
            modifier = Modifier.size(48.dp)
        )
    }
}

@Composable
private fun VoiceContent(message: Message, color: Color) {
    var playing by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose { player?.release() }
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                val path = message.mediaPath ?: return@clickable
                if (playing) {
                    player?.stop()
                    player?.release()
                    player = null
                    playing = false
                } else {
                    runCatching {
                        MediaPlayer().apply {
                            setDataSource(path)
                            prepare()
                            setOnCompletionListener {
                                playing = false
                                release()
                                player = null
                            }
                            start()
                        }
                    }.onSuccess {
                        player = it
                        playing = true
                    }
                }
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(shape = CircleShape, color = color.copy(alpha = 0.18f)) {
            Icon(
                if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = "Голосовое",
                tint = color,
                modifier = Modifier.padding(6.dp).size(20.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text("Голосовое сообщение", color = color, style = MaterialTheme.typography.bodyMedium)
            Text(
                formatDuration(message.mediaDurationSec),
                color = color.copy(alpha = 0.65f),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun StatusIcon(status: MessageStatus, tint: Color) {
    val icon = when (status) {
        MessageStatus.SENDING -> Icons.Rounded.Schedule
        MessageStatus.SENT -> Icons.Rounded.Check
        MessageStatus.DELIVERED, MessageStatus.READ -> Icons.Rounded.DoneAll
        MessageStatus.FAILED -> Icons.Rounded.ErrorOutline
    }
    AnimatedContent(
        targetState = status,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "message-status"
    ) { current ->
        Icon(
            imageVector = when (current) {
                MessageStatus.SENDING -> Icons.Rounded.Schedule
                MessageStatus.SENT -> Icons.Rounded.Check
                MessageStatus.DELIVERED, MessageStatus.READ -> Icons.Rounded.DoneAll
                MessageStatus.FAILED -> Icons.Rounded.ErrorOutline
            },
            contentDescription = current.name,
            tint = if (current == MessageStatus.READ) MaterialTheme.colorScheme.primary
            else tint,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun AttachItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiSheet(
    title: String?,
    result: String?,
    loading: Boolean,
    onTranslate: () -> Unit,
    onSummarize: () -> Unit,
    onGenerate: () -> Unit,
    onCopy: (String) -> Unit,
    onUse: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(Modifier.padding(horizontal = 22.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text("ИИ-ассистент", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                "DeepSeek / OpenAI совместимый API. Ключ задаётся в настройках.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
            )
            if (result == null && !loading) {
                AiAction(Icons.Rounded.AutoAwesome, "Перевести последнее сообщение", onTranslate)
                AiAction(Icons.Rounded.StickyNote2, "Суммировать переписку", onSummarize)
                AiAction(Icons.Rounded.Send, "Сгенерировать ответ", onGenerate)
            }
            if (loading) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Запрос к модели…")
                }
            }
            if (result != null) {
                Text(
                    title.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        result,
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { onCopy(result) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Копировать")
                    }
                    TextButton(onClick = onUse) {
                        Text("Вставить в поле")
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AiAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
}

private fun bubbleShape(settings: BubbleSettings, outgoing: Boolean): RoundedCornerShape {
    val radius = settings.cornerRadiusDp.coerceIn(0f, 32f).dp
    return when (settings.shape) {
        BubbleShape.SQUARE -> RoundedCornerShape(4.dp)
        BubbleShape.PILL -> RoundedCornerShape(28.dp)
        BubbleShape.TAIL -> if (outgoing) {
            RoundedCornerShape(
                topStart = radius,
                topEnd = radius,
                bottomStart = radius,
                bottomEnd = 4.dp
            )
        } else {
            RoundedCornerShape(
                topStart = radius,
                topEnd = radius,
                bottomStart = 4.dp,
                bottomEnd = radius
            )
        }
        BubbleShape.ROUNDED -> RoundedCornerShape(radius)
    }
}

private fun sameDay(first: Long, second: Long): Boolean {
    val zone = ZoneId.systemDefault()
    return Instant.ofEpochMilli(first).atZone(zone).toLocalDate() ==
        Instant.ofEpochMilli(second).atZone(zone).toLocalDate()
}

/** Demo rows may point at remote pictures; downloaded TDLib media is a file. */
private fun mediaAvailable(path: String?): Boolean =
    path != null && (path.startsWith("http://") || path.startsWith("https://") || File(path).isFile)

private fun mediaData(path: String): Any =
    if (path.startsWith("http://") || path.startsWith("https://")) path else File(path)
