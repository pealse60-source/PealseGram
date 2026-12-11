package com.pealsegram.app.data.privacy

import android.content.Context
import androidx.biometric.BiometricManager
import com.pealsegram.app.data.settings.SettingsRepository
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Ghost Mode primitives: salted PIN hashing and biometric availability.
 * The raw PIN never leaves the process and is not persisted.
 */
class PrivacyManager(
    private val settings: SettingsRepository
) {
    private val failedAttempts = AtomicInteger(0)
    private val lockedUntil = AtomicLong(0L)

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val salted = "$SALT:$pin".toByteArray(Charsets.UTF_8)
        return digest.digest(salted).joinToString("") { "%02x".format(it) }
    }

    suspend fun setPin(pin: String) {
        require(pin.length in 4..8) { "PIN must be 4-8 digits" }
        failedAttempts.set(0)
        lockedUntil.set(0L)
        settings.update { it.copy(pinHash = hashPin(pin), ghostModeEnabled = true) }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < lockedUntil.get()) return false
        val stored = settings.current().pinHash ?: return false
        val matches = constantTimeEquals(stored, hashPin(pin))
        if (matches) {
            failedAttempts.set(0)
            lockedUntil.set(0L)
        } else {
            val failures = failedAttempts.incrementAndGet()
            if (failures >= MAX_ATTEMPTS) {
                lockedUntil.set(now + LOCKOUT_MS)
                failedAttempts.set(0)
            }
        }
        return matches
    }

    /** Milliseconds left before another PIN attempt is accepted. */
    fun lockRemainingMillis(): Long =
        (lockedUntil.get() - System.currentTimeMillis()).coerceAtLeast(0L)

    fun lockReason(): String? {
        val remaining = lockRemainingMillis()
        if (remaining <= 0L) return null
        val seconds = (remaining + 999L) / 1000L
        return "Слишком много попыток. Подождите $seconds с."
    }

    suspend fun clearPin() {
        failedAttempts.set(0)
        lockedUntil.set(0L)
        settings.update {
            it.copy(pinHash = null, ghostModeEnabled = false, biometricEnabled = false)
        }
    }

    fun biometricAvailability(context: Context): BiometricStatus {
        val manager = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return when (manager.canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricStatus.NO_HARDWARE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NOT_ENROLLED
            else -> BiometricStatus.UNAVAILABLE
        }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
        return diff == 0
    }

    private companion object {
        const val SALT = "pealsegram-ghost"
        const val MAX_ATTEMPTS = 5
        const val LOCKOUT_MS = 30_000L
    }
}

enum class BiometricStatus { AVAILABLE, NOT_ENROLLED, NO_HARDWARE, UNAVAILABLE }
