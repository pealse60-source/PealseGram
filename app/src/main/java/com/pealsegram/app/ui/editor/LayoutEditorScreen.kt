package com.pealsegram.app.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pealsegram.app.domain.model.LayoutButtonConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayoutEditorScreen(
    viewModel: LayoutEditorViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val selected = state.buttons.firstOrNull { it.id == state.selectedId }

    LaunchedEffect(state.savedMessage) {
        state.savedMessage?.let {
            snackbar.showSnackbar(it)
            viewModel.dismissMessage()
        }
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
                    Column {
                        Text("Редактор интерфейса", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Перетащите кнопки по холсту",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::reset) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Сбросить")
                    }
                    IconButton(onClick = viewModel::save) {
                        Icon(Icons.Rounded.Save, contentDescription = "Сохранить")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            EditorCanvas(
                state = state,
                onSelect = viewModel::select,
                onMove = viewModel::move,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
            Surface(
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    if (selected == null) {
                        Text(
                            "Выберите кнопку на холсте, чтобы изменить прозрачность и скругление.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                selected.label,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "Видимость",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Spacer(Modifier.width(6.dp))
                            Switch(
                                checked = selected.visible,
                                onCheckedChange = { viewModel.toggleVisibility(selected.id) }
                            )
                        }
                        Text(
                            "Прозрачность: ${(selected.opacity * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = selected.opacity,
                            onValueChange = { viewModel.setOpacity(selected.id, it) },
                            valueRange = 0.2f..1f
                        )
                        Text(
                            "Скругление: ${selected.cornerRadiusDp.toInt()} dp",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = selected.cornerRadiusDp,
                            onValueChange = { viewModel.setCornerRadius(selected.id, it) },
                            valueRange = 0f..32f
                        )
                    }
                    Button(
                        onClick = viewModel::save,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Сохранить раскладку")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorCanvas(
    state: LayoutEditorUiState,
    onSelect: (String) -> Unit,
    onMove: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
    val background = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(background)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                RoundedCornerShape(26.dp)
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = size.width / 6f
            var x = 0f
            while (x <= size.width) {
                drawLine(gridColor, start = androidx.compose.ui.geometry.Offset(x, 0f),
                    end = androidx.compose.ui.geometry.Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(gridColor, start = androidx.compose.ui.geometry.Offset(0f, y),
                    end = androidx.compose.ui.geometry.Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        state.buttons.forEach { button ->
            if (!button.visible) return@forEach
            val size = button.sizeDp.dp
            val selected = button.id == state.selectedId
            Box(
                modifier = Modifier
                    .offset(
                        x = maxWidth * button.xFraction - size / 2,
                        y = maxHeight * button.yFraction - size / 2
                    )
                    .size(size)
                    .graphicsLayer { alpha = button.opacity }
                    .clip(RoundedCornerShape(button.cornerRadiusDp.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface
                    )
                    .border(
                        if (selected) 2.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        RoundedCornerShape(button.cornerRadiusDp.dp)
                    )
                    .pointerInput(button.id, widthPx, heightPx) {
                        detectDragGestures(
                            onDragStart = { onSelect(button.id) }
                        ) { change, dragAmount ->
                            change.consume()
                            onMove(
                                button.id,
                                dragAmount.x / widthPx,
                                dragAmount.y / heightPx
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = iconFor(button),
                        contentDescription = button.label,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = button.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
        Text(
            "Холст раскладки · нажмите и перетащите",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp)
        )
    }
}

private fun iconFor(button: LayoutButtonConfig): ImageVector = when (button.id) {
    "search" -> Icons.Rounded.Search
    "archive" -> Icons.Rounded.Archive
    "ai" -> Icons.Rounded.AutoAwesome
    "settings" -> Icons.Rounded.Settings
    "new_chat" -> Icons.Rounded.Add
    else -> Icons.Rounded.Add
}
