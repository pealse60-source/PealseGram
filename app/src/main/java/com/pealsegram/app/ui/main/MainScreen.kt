package com.pealsegram.app.ui.main

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pealsegram.app.data.telegram.ConnectionState
import com.pealsegram.app.domain.model.Chat
import com.pealsegram.app.domain.model.ChatType
import com.pealsegram.app.domain.model.Folder
import com.pealsegram.app.domain.model.MessageContentType
import com.pealsegram.app.domain.model.MessageStatus
import com.pealsegram.app.ui.common.Avatar
import com.pealsegram.app.ui.common.ChatAvatar
import com.pealsegram.app.ui.common.EmptyState
import com.pealsegram.app.ui.common.formatChatTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onOpenChat: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenHidden: () -> Unit,
    onLock: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.14f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        TopAppBar(
            title = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "PealseGram",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    ConnectionLine(state.connection)
                }
            },
            actions = {
                IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Обновить")
                }
                IconButton(onClick = onOpenArchive) {
                    Icon(Icons.Rounded.Archive, contentDescription = "Архив")
                }
                IconButton(onClick = onOpenHidden) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = "Скрытые чаты")
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Настройки")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            placeholder = { Text("Поиск по чатам и сообщениям") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp)
        )

        if (state.folders.isNotEmpty()) {
            FolderTabs(
                folders = state.folders,
                selected = state.selectedFolderId,
                onSelect = viewModel::selectFolder
            )
        }

        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (state.chats.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.ChatBubbleOutline,
                title = if (state.query.isBlank()) "Пока нет чатов" else "Ничего не найдено",
                text = if (state.query.isBlank()) {
                    "Начните переписку или измените выбранную папку."
                } else {
                    "Попробуйте изменить поисковый запрос."
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(state.chats, key = { it.id }) { chat ->
                    SwipeableChatRow(
                        chat = chat,
                        modifier = Modifier.animateItem(),
                        onClick = {
                            viewModel.openChat(chat.id)
                            onOpenChat(chat.id)
                        },
                        onHide = { viewModel.hideChat(chat.id) },
                        onMarkRead = { viewModel.markRead(chat.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionLine(connection: ConnectionState) {
    val (text, color) = when (connection) {
        ConnectionState.ONLINE -> "online" to Color(0xFF2EAD68)
        ConnectionState.CONNECTING -> "подключение…" to Color(0xFFFFA726)
        ConnectionState.PROXY -> "через прокси" to Color(0xFF7E57C2)
        ConnectionState.OFFLINE -> "офлайн" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(7.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (stateUnreadHint(connection) != null) {
            Text(
                " · ${stateUnreadHint(connection)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun stateUnreadHint(connection: ConnectionState): String? = when (connection) {
    ConnectionState.PROXY -> "MTProto / SOCKS5"
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderTabs(
    folders: List<Folder>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    ScrollableTabRow(
        selectedTabIndex = folders.indexOfFirst { it.id == selected }.coerceAtLeast(0),
        edgePadding = 12.dp,
        containerColor = MaterialTheme.colorScheme.background,
        divider = {}
    ) {
        folders.forEach { folder ->
            Tab(
                selected = folder.id == selected,
                onClick = { onSelect(folder.id) },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = folderIcon(folder.icon),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(folder.title, maxLines = 1)
                    }
                }
            )
        }
    }
}

private fun folderIcon(name: String): ImageVector = when (name) {
    "Person" -> Icons.Rounded.Person
    "Group" -> Icons.Rounded.Group
    "Campaign" -> Icons.Rounded.Campaign
    "MarkChatUnread" -> Icons.Rounded.MarkChatUnread
    else -> Icons.Rounded.Inbox
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableChatRow(
    chat: Chat,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onHide: () -> Unit,
    onMarkRead: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onHide()
                true
            } else false
        }
    )
    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        MaterialTheme.colorScheme.errorContainer,
                        RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Скрыть",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    ) {
        ChatRow(chat, onClick, onMarkRead, onHide)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRow(
    chat: Chat,
    onClick: () -> Unit,
    onMarkRead: () -> Unit,
    onHide: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(24.dp)
    Box {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(if (chat.pinned) 3.dp else 1.dp, shape, clip = false)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(chat.accent).copy(alpha = if (chat.pinned) 0.22f else 0.10f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    shape = shape
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuExpanded = true }
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    ChatAvatar(
                        title = chat.title,
                        accent = chat.accent,
                        avatarUrl = chat.avatarUrl,
                        size = 56.dp
                    )
                    if (chat.type == ChatType.PRIVATE) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(14.dp)
                                .background(MaterialTheme.colorScheme.surface, CircleShape)
                                .padding(3.dp)
                                .background(Color(0xFF2EAD68), CircleShape)
                        )
                    }
                    if (chat.type != ChatType.PRIVATE) {
                        Surface(
                            modifier = Modifier.align(Alignment.BottomEnd),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Icon(
                                imageVector = when (chat.type) {
                                    ChatType.GROUP -> Icons.Rounded.Group
                                    ChatType.CHANNEL -> Icons.Rounded.Campaign
                                    else -> Icons.Rounded.Inbox
                                },
                                contentDescription = null,
                                modifier = Modifier.padding(3.dp).size(13.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = chat.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (chat.pinned) {
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (chat.muted) {
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = formatChatTime(chat.lastMessageTime),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (chat.unreadCount > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (chat.lastMessageOutgoing && chat.lastMessageStatus != null) {
                            LastMessageStatus(
                                status = chat.lastMessageStatus,
                                tint = if (chat.unreadCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        previewIcon(chat.lastMessageType)?.let { icon ->
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = chat.lastMessage.ifBlank { "Нет сообщений" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (chat.unreadCount > 0) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (chat.unreadCount > 0) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.tertiary
                                            )
                                        ),
                                        CircleShape
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (chat.unreadCount > 99) "99+" else "${chat.unreadCount}",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Отметить прочитанным") },
                leadingIcon = { Icon(Icons.Rounded.MarkChatRead, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onMarkRead()
                }
            )
            DropdownMenuItem(
                text = { Text("Скрыть чат") },
                leadingIcon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onHide()
                }
            )
        }
    }
}

@Composable
private fun LastMessageStatus(status: MessageStatus, tint: Color) {
    val icon = when (status) {
        MessageStatus.SENDING -> Icons.Rounded.Schedule
        MessageStatus.SENT -> Icons.Rounded.Check
        MessageStatus.DELIVERED, MessageStatus.READ -> Icons.Rounded.DoneAll
        MessageStatus.FAILED -> Icons.Rounded.ErrorOutline
    }
    Icon(
        imageVector = icon,
        contentDescription = when (status) {
            MessageStatus.READ -> "Прочитано"
            MessageStatus.DELIVERED -> "Доставлено"
            MessageStatus.SENT -> "Отправлено"
            MessageStatus.SENDING -> "Отправляется"
            MessageStatus.FAILED -> "Ошибка отправки"
        },
        modifier = Modifier.size(15.dp),
        tint = if (status == MessageStatus.READ) {
            MaterialTheme.colorScheme.primary
        } else {
            tint
        }
    )
}

private fun previewIcon(type: MessageContentType): ImageVector? = when (type) {
    MessageContentType.PHOTO -> Icons.Rounded.Image
    MessageContentType.VIDEO -> Icons.Rounded.Movie
    MessageContentType.STICKER -> Icons.Rounded.StickyNote2
    MessageContentType.VOICE -> Icons.Rounded.Mic
    else -> null
}
