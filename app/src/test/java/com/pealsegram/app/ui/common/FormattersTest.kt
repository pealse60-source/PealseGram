package com.pealsegram.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class FormattersTest {

    private val zone = ZoneId.systemDefault()

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun `same day is formatted as time`() {
        val now = millis(2026, 3, 10, 18, 0)
        val message = millis(2026, 3, 10, 9, 5)
        assertEquals("09:05", formatChatTime(message, now))
    }

    @Test
    fun `yesterday is formatted as word`() {
        val now = millis(2026, 3, 10, 18, 0)
        val message = millis(2026, 3, 9, 22, 0)
        assertEquals("Вчера", formatChatTime(message, now))
    }

    @Test
    fun `date header for yesterday`() {
        val now = millis(2026, 3, 10, 18, 0)
        val message = millis(2026, 3, 9, 22, 0)
        assertEquals("Вчера", formatDateHeader(message, now))
    }

    @Test
    fun `duration is zero padded`() {
        assertEquals("1:05", formatDuration(65))
        assertEquals("0:07", formatDuration(7))
    }

    @Test
    fun `bytes are human readable`() {
        assertEquals("512 Б", formatBytes(512))
        assertEquals("1.0 КБ", formatBytes(1024))
    }
}
