package com.pealsegram.app.data.energy

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import com.pealsegram.app.data.settings.SettingsRepository
import com.pealsegram.app.domain.model.EnergyMode
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class BatteryInfo(val levelPercent: Int, val charging: Boolean) {
    val isLow: Boolean get() = levelPercent <= 20 && !charging
}

class EnergyManager(
    private val context: Context,
    private val settings: SettingsRepository
) {
    fun currentBattery(): BatteryInfo {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatteryInfo(
            levelPercent = if (scale > 0) level * 100 / scale else level,
            charging = charging
        )
    }

    fun observeBattery(): Flow<BatteryInfo> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) ?: 100
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                trySend(
                    BatteryInfo(
                        levelPercent = if (scale > 0) level * 100 / scale else level,
                        charging = charging
                    )
                )
            }
        }
        val registered = runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_EXPORTED
            )
        }.isSuccess
        trySend(currentBattery())
        if (!registered) {
            close()
            return@callbackFlow
        }
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    suspend fun applyMode(mode: EnergyMode) {
        settings.update {
            it.copy(
                energyMode = mode,
                animationsEnabled = mode != EnergyMode.ULTRA
            )
        }
        if (mode == EnergyMode.ULTRA) {
            runCatching { WorkManager.getInstance(context).cancelAllWork() }
        }
    }

    /**
     * Automatic downgrade when the battery is low and the phone is not charging.
     */
    suspend fun maybeAutoSaver(previousMode: EnergyMode): EnergyMode {
        val battery = currentBattery()
        if (battery.isLow && previousMode == EnergyMode.NORMAL) {
            applyMode(EnergyMode.SAVER)
            return EnergyMode.SAVER
        }
        return previousMode
    }
}
