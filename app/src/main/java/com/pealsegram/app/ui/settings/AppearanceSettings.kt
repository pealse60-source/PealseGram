package com.pealsegram.app.ui.settings

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pealsegram.app.data.settings.AppSettings
import com.pealsegram.app.domain.model.BubbleShape
import com.pealsegram.app.domain.model.FontInfo
import com.pealsegram.app.domain.model.ThemeMode
import com.pealsegram.app.ui.common.SectionTitle
import com.pealsegram.app.ui.common.SettingsCard
import com.pealsegram.app.ui.common.SettingsRow
import java.io.File

@Composable
fun AppearancePage(
    settings: AppSettings,
    viewModel: SettingsViewModel,
    onOpenBubbles: () -> Unit,
    onOpenFonts: () -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp
        )
    ) {
        item {
            SectionTitle("Тема")
            SettingsCard {
                Column(Modifier.padding(14.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED).forEach { mode ->
                            ThemePreviewCard(
                                mode = mode,
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setTheme(mode) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(ThemeMode.SYSTEM, ThemeMode.MATERIAL_YOU).forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setTheme(mode) },
                                label = { Text(themeTitle(mode)) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Тема сохраняется мгновенно в DataStore и применяется " +
                            "без перезапуска приложения.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    SwitchRow(
                        title = "Динамические цвета",
                        subtitle = "Material You на Android 12+",
                        checked = settings.dynamicColor,
                        onCheckedChange = viewModel::setDynamicColor
                    )
                    Text(
                        "Масштаб шрифта: ${(settings.fontScale * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    Slider(
                        value = settings.fontScale,
                        onValueChange = viewModel::setFontScale,
                        valueRange = 0.8f..1.3f,
                        steps = 4
                    )
                }
            }
        }
        item {
            SectionTitle("Акцентный цвет")
            SettingsCard {
                Column(Modifier.padding(vertical = 12.dp)) {
                    Row(
                        Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        accentChoices.forEach { (name, color) ->
                            AccentChoice(
                                name = name,
                                color = color,
                                selected = settings.accentColor == color,
                                onClick = { viewModel.setAccentColor(color) }
                            )
                        }
                    }
                    Text(
                        "Акцент применяется к кнопкам, выделению, галочкам прочтения " +
                            "и активным вкладкам.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)
                    )
                }
            }
        }
        item {
            SectionTitle("Интерфейс")
            SettingsCard {
                SettingsRow(
                    "Пузыри сообщений",
                    "Цвета, форма, градиенты и обводки",
                    Icons.Rounded.ChatBubbleOutline,
                    onClick = onOpenBubbles
                )
                SettingsRow(
                    "Шрифты",
                    "Импорт TTF/OTF и предпросмотр",
                    Icons.Rounded.FontDownload,
                    onClick = onOpenFonts
                )
                SettingsRow(
                    "Редактор интерфейса",
                    "Перетаскивайте кнопки, меняйте прозрачность",
                    Icons.Rounded.Dashboard,
                    onClick = onOpenEditor
                )
            }
        }
    }
}

@Composable
fun BubblesPage(
    settings: AppSettings,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val bubble = settings.bubbles
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp
        )
    ) {
        item {
            SectionTitle("Предпросмотр")
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BubblePreview(
                        "Привет! Как тебе новая тема?",
                        outgoing = false,
                        settings = settings
                    )
                    BubblePreview(
                        "Огонь. Пузыри настраиваются идеально",
                        outgoing = true,
                        settings = settings
                    )
                }
            }
        }
        item {
            SectionTitle("Входящие")
            SettingsCard {
                ColorPalette(
                    selected = bubble.incomingColor,
                    onSelect = viewModel::setBubbleIncoming
                )
            }
        }
        item {
            SectionTitle("Исходящие")
            SettingsCard {
                ColorPalette(
                    selected = bubble.outgoingColor,
                    onSelect = viewModel::setBubbleOutgoing
                )
                SwitchRow(
                    title = "Градиент",
                    subtitle = "Плавный переход цвета в пузыре",
                    checked = bubble.gradientEnabled,
                    onCheckedChange = viewModel::setBubbleGradient
                )
                if (bubble.gradientEnabled) {
                    ColorPalette(
                        selected = bubble.gradientEndColor,
                        onSelect = viewModel::setBubbleGradientEnd
                    )
                }
            }
        }
        item {
            SectionTitle("Форма")
            SettingsCard {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BubbleShape.entries.forEach { shape ->
                        FilterChip(
                            selected = bubble.shape == shape,
                            onClick = { viewModel.setBubbleShape(shape) },
                            label = { Text(shapeTitle(shape)) }
                        )
                    }
                }
                Column(Modifier.padding(horizontal = 14.dp)) {
                    Text(
                        "Скругление: ${bubble.cornerRadiusDp.toInt()} dp",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = bubble.cornerRadiusDp,
                        onValueChange = viewModel::setBubbleCorner,
                        valueRange = 0f..30f
                    )
                    Text(
                        "Обводка: ${String.format("%.1f", bubble.strokeWidthDp)} dp",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = bubble.strokeWidthDp,
                        onValueChange = viewModel::setBubbleStroke,
                        valueRange = 0f..5f,
                        steps = 4
                    )
                    if (bubble.strokeWidthDp > 0f) {
                        ColorPalette(
                            selected = bubble.strokeColor,
                            onSelect = viewModel::setBubbleStrokeColor
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
fun FontsPage(
    fonts: List<FontInfo>,
    selectedFontId: String?,
    busy: Boolean,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            val name = queryDisplayName(context, it)
            viewModel.importFont(it, name)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp
        )
    ) {
        item {
            SectionTitle("Системный шрифт")
            SettingsCard {
                SettingsRow(
                    "PealseGram Sans",
                    if (selectedFontId == null) "Используется сейчас" else "По умолчанию",
                    trailing = {
                        if (selectedFontId == null) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    onClick = viewModel::useSystemFont
                )
            }
        }
        item {
            SectionTitle("Импортированные шрифты")
            SettingsCard {
                if (fonts.isEmpty()) {
                    Text(
                        "Пока нет шрифтов. Добавьте TTF или OTF-файл.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                fonts.forEach { font ->
                    FontRow(
                        font = font,
                        selected = font.id == selectedFontId,
                        onClick = { viewModel.selectFont(font) },
                        onDelete = { viewModel.deleteFont(font) }
                    )
                }
                Button(
                    onClick = { picker.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    enabled = !busy,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Импортировать TTF / OTF")
                }
            }
        }
        item {
            SectionTitle("Предпросмотр")
            SettingsCard {
                val selected = fonts.firstOrNull { it.id == selectedFontId }
                val family = remember(selected?.path) {
                    selected?.path?.let { path ->
                        runCatching { FontFamily(Font(File(path))) }.getOrNull()
                    }
                }
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "PealseGram",
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = family
                    )
                    Text(
                        "Съешь ещё этих мягких французских булок, да выпей чаю. " +
                            "ABCDEFGHIJKLMNOPQRSTUVWXYZ 0123456789",
                        style = MaterialTheme.typography.bodyLarge,
                        fontFamily = family,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FontRow(
    font: FontInfo,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val family = remember(font.path) {
        runCatching { FontFamily(Font(File(font.path))) }.getOrNull()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                font.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = family,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (selected) "Применён" else "Нажмите, чтобы применить",
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить шрифт")
        }
    }
}

@Composable
private fun ThemePreviewCard(
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val background = when (mode) {
        ThemeMode.LIGHT -> Color(0xFFF7FAF9)
        ThemeMode.DARK -> Color(0xFF101815)
        ThemeMode.AMOLED -> Color.Black
        else -> MaterialTheme.colorScheme.surface
    }
    val accent = if (mode == ThemeMode.LIGHT) Color(0xFF0B7A72) else Color(0xFF12B8A6)
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(background, RoundedCornerShape(11.dp))
                .padding(9.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth(0.72f)
                        .height(5.dp)
                        .background(accent.copy(alpha = 0.85f), CircleShape)
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(accent.copy(alpha = 0.30f), CircleShape)
                )
                Box(
                    Modifier
                        .fillMaxWidth(0.55f)
                        .height(4.dp)
                        .background(accent.copy(alpha = 0.18f), CircleShape)
                )
            }
            if (selected) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.align(Alignment.TopEnd).size(16.dp)
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            themeTitle(mode),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AccentChoice(
    name: String,
    color: Long,
    selected: Boolean,
    onClick: () -> Unit
) {
    val swatch = Color(color)
    Column(
        modifier = Modifier
            .width(62.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(swatch, CircleShape)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Выбран цвет $name",
                    tint = if (swatch.luminance() > 0.55f) Color(0xFF0C1512) else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ColorPalette(selected: Long, onSelect: (Long) -> Unit) {
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        palette.forEach { color ->
            val isSelected = selected == color
            Box(
                Modifier
                    .size(38.dp)
                    .background(Color(color), CircleShape)
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(color) }
            )
        }
    }
}

@Composable
private fun BubblePreview(text: String, outgoing: Boolean, settings: AppSettings) {
    val bubble = settings.bubbles
    val color = Color(if (outgoing) bubble.outgoingColor else bubble.incomingColor)
    val gradientEnd = lerp(
        color,
        Color(bubble.gradientEndColor),
        if (outgoing) 0.65f else 0.10f
    )
    val textColor = if (color.luminance() > 0.52f) Color(0xFF0C1512) else Color.White
    val shape = when (bubble.shape) {
        BubbleShape.SQUARE -> RoundedCornerShape(4.dp)
        BubbleShape.PILL -> RoundedCornerShape(28.dp)
        BubbleShape.ROUNDED -> RoundedCornerShape(bubble.cornerRadiusDp.dp)
        BubbleShape.TAIL -> RoundedCornerShape(
            topStart = bubble.cornerRadiusDp.dp,
            topEnd = bubble.cornerRadiusDp.dp,
            bottomStart = if (outgoing) bubble.cornerRadiusDp.dp else 4.dp,
            bottomEnd = if (outgoing) 4.dp else bubble.cornerRadiusDp.dp
        )
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start
    ) {
        val modifier = Modifier
            .border(
                bubble.strokeWidthDp.dp,
                Color(bubble.strokeColor),
                shape
            )
            .background(
                if (bubble.gradientEnabled) {
                    Brush.linearGradient(
                        listOf(color, gradientEnd)
                    )
                } else {
                    Brush.linearGradient(listOf(color, color))
                },
                shape
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
        Text(text, color = textColor, modifier = modifier)
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "font.ttf"
}

private fun themeTitle(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "Системная"
    ThemeMode.LIGHT -> "Светлая"
    ThemeMode.DARK -> "Тёмная"
    ThemeMode.AMOLED -> "AMOLED"
    ThemeMode.MATERIAL_YOU -> "Material You"
}

private fun shapeTitle(shape: BubbleShape): String = when (shape) {
    BubbleShape.ROUNDED -> "Скруглённые"
    BubbleShape.SQUARE -> "Квадратные"
    BubbleShape.PILL -> "Капсула"
    BubbleShape.TAIL -> "С хвостиком"
}

private val accentChoices = listOf(
    "Мята" to 0xFF12B8A6,
    "Океан" to 0xFF2196F3,
    "Индиго" to 0xFF3F51B5,
    "Фиолет" to 0xFF7C4DFF,
    "Роза" to 0xFFE91E63,
    "Закат" to 0xFFFF7043,
    "Лайм" to 0xFF8BC34A,
    "Графит" to 0xFF546E7A
)

private val palette = listOf(
    0xFFFFFFFF, 0xFFF2F5F4, 0xFFD6F5EF, 0xFFB8F3EC,
    0xFFBBDEFB, 0xFFD1C4E9, 0xFFFFDAD5, 0xFFFFF3C4,
    0xFF114B45, 0xFF0B7A72, 0xFF12B8A6, 0xFF3F51B5,
    0xFF673AB7, 0xFFE91E63, 0xFF795548, 0xFF263238,
    0x33000000, 0x330B7A72, 0x66FF6B5E
)
