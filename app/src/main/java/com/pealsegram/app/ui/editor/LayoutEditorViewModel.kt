package com.pealsegram.app.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pealsegram.app.data.ServiceLocator
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.domain.model.LayoutButtonConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class LayoutEditorUiState(
    val buttons: List<LayoutButtonConfig> = defaultLayout(),
    val selectedId: String? = null,
    val savedMessage: String? = null,
    val loaded: Boolean = false
)

class LayoutEditorViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _state = MutableStateFlow(LayoutEditorUiState())
    val state: StateFlow<LayoutEditorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val parsed = parse(settings.layoutJson)
            _state.update {
                it.copy(
                    buttons = parsed.ifEmpty { defaultLayout() },
                    loaded = true
                )
            }
        }
    }

    fun select(id: String) {
        _state.update { it.copy(selectedId = id) }
    }

    fun move(id: String, dxFraction: Float, dyFraction: Float) {
        _state.update { current ->
            current.copy(
                buttons = current.buttons.map { button ->
                    if (button.id == id) {
                        button.copy(
                            xFraction = (button.xFraction + dxFraction).coerceIn(0.05f, 0.95f),
                            yFraction = (button.yFraction + dyFraction).coerceIn(0.05f, 0.95f)
                        )
                    } else button
                }
            )
        }
    }

    fun setOpacity(id: String, alpha: Float) {
        _state.update { current ->
            current.copy(
                buttons = current.buttons.map {
                    if (it.id == id) it.copy(opacity = alpha.coerceIn(0.2f, 1f)) else it
                }
            )
        }
    }

    fun setCornerRadius(id: String, radius: Float) {
        _state.update { current ->
            current.copy(
                buttons = current.buttons.map {
                    if (it.id == id) it.copy(cornerRadiusDp = radius.coerceIn(0f, 32f)) else it
                }
            )
        }
    }

    fun toggleVisibility(id: String) {
        _state.update { current ->
            current.copy(
                buttons = current.buttons.map {
                    if (it.id == id) it.copy(visible = !it.visible) else it
                }
            )
        }
    }

    fun reset() {
        _state.update { it.copy(buttons = defaultLayout(), selectedId = null) }
    }

    fun save() {
        val payload = JSONArray().apply {
            _state.value.buttons.forEach { button ->
                put(
                    JSONObject()
                        .put("id", button.id)
                        .put("label", button.label)
                        .put("x", button.xFraction.toDouble())
                        .put("y", button.yFraction.toDouble())
                        .put("size", button.sizeDp.toDouble())
                        .put("opacity", button.opacity.toDouble())
                        .put("corner", button.cornerRadiusDp.toDouble())
                        .put("visible", button.visible)
                )
            }
        }.toString()
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(
                    layoutJson = payload,
                    buttonOpacity = _state.value.buttons.map { b -> b.opacity }.average()
                        .toFloat(),
                    uiCornerRadiusDp = _state.value.buttons.map { b -> b.cornerRadiusDp }
                        .average().toFloat()
                )
            }
            _state.update { it.copy(savedMessage = "Раскладка сохранена в DataStore") }
        }
    }

    fun dismissMessage() {
        _state.update { it.copy(savedMessage = null) }
    }

    private fun parse(json: String): List<LayoutButtonConfig> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                LayoutButtonConfig(
                    id = item.optString("id"),
                    label = item.optString("label"),
                    xFraction = item.optDouble("x", 0.5).toFloat(),
                    yFraction = item.optDouble("y", 0.5).toFloat(),
                    sizeDp = item.optDouble("size", 56.0).toFloat(),
                    opacity = item.optDouble("opacity", 1.0).toFloat(),
                    cornerRadiusDp = item.optDouble("corner", 18.0).toFloat(),
                    visible = item.optBoolean("visible", true)
                )
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { LayoutEditorViewModel(ServiceLocator.settingsRepository) }
        }
    }
}

fun defaultLayout(): List<LayoutButtonConfig> = listOf(
    LayoutButtonConfig("search", "Поиск", 0.18f, 0.22f, opacity = 0.94f, cornerRadiusDp = 20f),
    LayoutButtonConfig("archive", "Архив", 0.42f, 0.16f, opacity = 0.88f, cornerRadiusDp = 20f),
    LayoutButtonConfig("ai", "ИИ", 0.70f, 0.24f, opacity = 0.92f, cornerRadiusDp = 24f),
    LayoutButtonConfig("settings", "Настройки", 0.84f, 0.52f, opacity = 0.90f, cornerRadiusDp = 18f),
    LayoutButtonConfig("new_chat", "Новый чат", 0.30f, 0.62f, opacity = 1f, cornerRadiusDp = 26f)
)
