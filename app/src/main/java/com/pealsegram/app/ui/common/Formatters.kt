package com.pealsegram.app.ui.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val locale = Locale("ru", "RU")
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", locale)
private val shortDateFormatter = DateTimeFormatter.ofPattern("dd.MM.yy", locale)
private val weekdayFormatter = DateTimeFormatter.ofPattern("EEEE", locale)
private val fullDateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", locale)

private fun localDate(timestamp: Long): LocalDate =
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()

fun formatChatTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    if (timestamp <= 0L) return ""
    val date = localDate(timestamp)
    val today = localDate(now)
    return when {
        date == today -> Instant.ofEpochMilli(timestamp)
            .atZone(ZoneId.systemDefault()).format(timeFormatter)
        date == today.minusDays(1) -> "Вчера"
        date.isAfter(today.minusDays(7)) -> {
            val name = date.format(weekdayFormatter)
            name.replaceFirstChar { it.uppercase() }
        }
        else -> date.format(shortDateFormatter)
    }
}

fun formatMessageTime(timestamp: Long): String =
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(timeFormatter)

fun formatDateHeader(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val date = localDate(timestamp)
    val today = localDate(now)
    return when {
        date == today -> "Сегодня"
        date == today.minusDays(1) -> "Вчера"
        else -> date.format(fullDateFormatter)
    }
}

fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", safe / 60, safe % 60)
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes Б"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f КБ", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.1f МБ", mb)
    return String.format(Locale.US, "%.1f ГБ", mb / 1024.0)
}

fun formatPhone(phone: String): String = phone.ifBlank { "PealseGram" }

fun sanitizePhone(value: String): String =
    value.filter { it.isDigit() || it == '+' }.take(17)
