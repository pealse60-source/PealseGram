package com.pealsegram.app.domain.model

enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED, MATERIAL_YOU }
enum class EnergyMode { NORMAL, SAVER, ULTRA }
enum class BubbleShape { ROUNDED, SQUARE, PILL, TAIL }
enum class ProxyType { MT_PROTO, SOCKS5 }
enum class AiProvider { DEEPSEEK, OPENAI }

data class BubbleSettings(
    val incomingColor: Long = 0xFFFFFFFF,
    val outgoingColor: Long = 0xFFD6F5EF,
    val gradientEnabled: Boolean = false,
    val gradientEndColor: Long = 0xFF12B8A6,
    val cornerRadiusDp: Float = 18f,
    val strokeWidthDp: Float = 0f,
    val strokeColor: Long = 0x33000000,
    val shape: BubbleShape = BubbleShape.ROUNDED
)
