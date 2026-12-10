package com.pealsegram.app.data.privacy

import android.content.Context
import androidx.biometric.BiometricManager
import com.pealsegram.app.data.settings.SettingsRepository
import java.security.MessageDigest

/**
 * Ghost Mode primitives: salted PIN hashing and biometric availability.
 * The raw PIN never leaves the process and is not persisted.
 */
class PrivacyManager(
    private val settings: SettingsRepository
) {
    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val salted = "$SALT:$pin".toByteArray(Charsets.UTF_8)
        return digest.digest(salted).joinToString("") { "%02x".format(it) }
    }

    suspend fun setPin(pin: String) {
        require(pin.length in 4..8) { "PIN must be 4-8 digits" }
        settings.update { it.copy(pinHash = hashPin(pin), ghostModeEnabled = true) }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val stored = settings.current().pinHash ?: return false
        return constantTimeEquals(stored, hashPin(pin))
    }

    suspend fun clearPin() {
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
    }
}

enum class BiometricStatus { AVAILABLE, NOT_ENROLLED, NO_HARDWARE, UNAVAILABLE }
