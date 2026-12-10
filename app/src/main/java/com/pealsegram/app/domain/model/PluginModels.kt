package com.pealsegram.app.domain.model

data class PluginInfo(
    val id: String,
    val name: String,
    val description: String,
    val version: String = "1.0.0",
    val enabled: Boolean = false,
    val permissions: Set<String> = emptySet(),
    val settingsJson: String = "{}",
    val builtIn: Boolean = true
)

data class FontInfo(
    val id: String,
    val displayName: String,
    val path: String,
    val isSelected: Boolean = false
)

data class LayoutButtonConfig(
    val id: String,
    val label: String,
    val xFraction: Float,
    val yFraction: Float,
    val sizeDp: Float = 56f,
    val opacity: Float = 1f,
    val cornerRadiusDp: Float = 18f,
    val visible: Boolean = true
)
