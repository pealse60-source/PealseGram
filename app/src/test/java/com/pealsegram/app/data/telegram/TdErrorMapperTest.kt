package com.pealsegram.app.data.telegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TdErrorMapperTest {

    @Test
    fun `invalid phone is mapped`() {
        val error = TdErrorMapper.fromCode(400, "PHONE_NUMBER_INVALID")
        assertEquals(TdErrorKind.PHONE_INVALID, error.kind)
    }

    @Test
    fun `invalid code is mapped`() {
        val error = TdErrorMapper.fromCode(400, "PHONE_CODE_INVALID")
        assertEquals(TdErrorKind.CODE_INVALID, error.kind)
    }

    @Test
    fun `invalid password is mapped`() {
        val error = TdErrorMapper.fromCode(400, "PASSWORD_HASH_INVALID")
        assertEquals(TdErrorKind.PASSWORD_INVALID, error.kind)
    }

    @Test
    fun `flood wait extracts seconds`() {
        val error = TdErrorMapper.fromCode(420, "FLOOD_WAIT_42")
        assertEquals(TdErrorKind.FLOOD_WAIT, error.kind)
        assertEquals(42, error.floodWaitSeconds)
        assertTrue(error.isRetryable)
    }

    @Test
    fun `network errors are retryable`() {
        val error = TdErrorMapper.fromCode(503, "Service unavailable")
        assertEquals(TdErrorKind.NETWORK, error.kind)
        assertTrue(error.isRetryable)
    }

    @Test
    fun `user message for flood wait includes seconds`() {
        val text = TdErrorMapper.userMessage(
            TdError(TdErrorKind.FLOOD_WAIT, 420, "FLOOD_WAIT_15", 15)
        )
        assertTrue(text.contains("15"))
    }
}
