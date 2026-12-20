package com.zzxxzzxxzx.zxlauncher.tools.power

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Automatic Smart Battery Saver controller designed for Zero Idle Drain.
 *
 * Activates automatically when:
 * - Smart Battery Saver preference is enabled, AND
 * - Either Android system Power Save Mode (`PowerManager.isPowerSaveMode`) is ON,
 *   OR the device is not charging and battery level is below 20%.
 *
 * While active:
 * - Temporarily pauses Edge Glow animations.
 * - Forces all 9 Native Widgets into Screen-On Only (`SMART_SCREEN_ON`) refresh mode,
 *   cancelling periodic background jobs until charging resumes or battery reaches >= 20%.
 *
 * Listens strictly to low-frequency system threshold broadcasts (never polls ACTION_BATTERY_CHANGED).
 */
@Keep
object SmartBatterySaverManager {

    private const val PREFS_NAME = "zx_smart_battery_saver_prefs"
    private const val KEY_ENABLED = "smart_battery_saver_enabled"
    const val LOW_BATTERY_THRESHOLD_PERCENT = 20

    @Volatile
    private var initialized = false

    @Volatile
    private var receiverRegistered = false

    @Volatile
    private var lastSyncedSavingState: Boolean? = null

    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _isSavingActive = MutableStateFlow(false)
    val isSavingActive: StateFlow<Boolean> = _isSavingActive.asStateFlow()

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val appContext = context?.applicationContext ?: return
            refreshState(appContext, resyncWidgets = true)
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun initialize(context: Context) {
        val appContext = context.applicationContext
        if (!initialized) {
            val saved = runCatching {
                prefs(appContext).getBoolean(KEY_ENABLED, true)
            }.getOrDefault(true)
            _enabled.value = saved
            initialized = true
        }
        syncReceiver(appContext, _enabled.value)
        refreshState(appContext, resyncWidgets = false)
    }

    @Synchronized
    fun setEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        initialized = true
        _enabled.value = enabled
        runCatching {
            prefs(appContext).edit().putBoolean(KEY_ENABLED, enabled).apply()
        }
        syncReceiver(appContext, enabled)
        refreshState(appContext, resyncWidgets = true)
    }

    @JvmStatic
    fun isEnabled(context: Context): Boolean {
        if (!initialized) initialize(context)
        return _enabled.value
    }

    /**
     * Reads cached Smart Battery Saver state without per-frame IPC or silently mutating
     * state ahead of [refreshState] broadcast widget syncs.
     */
    @JvmStatic
    fun isPowerSavingActive(context: Context): Boolean {
        val appContext = context.applicationContext
        if (!initialized) initialize(appContext)
        if (!_enabled.value) return false
        return _isSavingActive.value
    }

    @Synchronized
    fun refreshState(context: Context, resyncWidgets: Boolean = true): Boolean {
        val appContext = context.applicationContext
        val current = if (_enabled.value) evaluateSystemLowPower(appContext) else false
        _isSavingActive.value = current
        val syncedBefore = lastSyncedSavingState
        if (resyncWidgets && syncedBefore != current) {
            lastSyncedSavingState = current
            runCatching { WidgetUpdateScheduler.sync(appContext) }
        } else if (syncedBefore == null) {
            lastSyncedSavingState = current
        }
        return current
    }

    private fun evaluateSystemLowPower(context: Context): Boolean {
        val powerManager = context.getSystemService(PowerManager::class.java)
        if (powerManager?.isPowerSaveMode == true) {
            return true
        }

        val battery = ZxWidgetSystemInfo.readBatteryState(context)
        if (battery.isCharging) {
            return false
        }

        // Guard against unreadable 0% on emulators/devices without a battery sensor.
        val bm = context.getSystemService(BatteryManager::class.java)
        val capacity = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: battery.levelPercent
        val effectivePercent = if (battery.levelPercent in 1..100) {
            battery.levelPercent
        } else if (capacity in 1..100) {
            capacity
        } else {
            100
        }

        return effectivePercent < LOW_BATTERY_THRESHOLD_PERCENT
    }

    private fun syncReceiver(appContext: Context, shouldRegister: Boolean) {
        if (shouldRegister) {
            if (receiverRegistered) return
            val filter = IntentFilter().apply {
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                addAction(Intent.ACTION_BATTERY_LOW)
                addAction(Intent.ACTION_BATTERY_OKAY)
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            }
            runCatching {
                ContextCompat.registerReceiver(
                    appContext,
                    stateReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                receiverRegistered = true
            }
        } else {
            if (!receiverRegistered) return
            runCatching { appContext.unregisterReceiver(stateReceiver) }
            receiverRegistered = false
        }
    }
}
