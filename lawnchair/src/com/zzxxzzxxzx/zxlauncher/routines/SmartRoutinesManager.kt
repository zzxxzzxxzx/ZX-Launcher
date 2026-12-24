package com.zzxxzzxxzx.zxlauncher.routines

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import com.zzxxzzxxzx.zxlauncher.effects.PresetModeManager
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo
import java.util.Calendar
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Zero-idle-drain automation coordinator for ZX Smart Routines.
 *
 * Registers dynamic low-frequency broadcasts (power, battery threshold, screen-on) ONLY when
 * master automation is enabled and at least one routine is active. Never schedules alarms or polling.
 */
@Keep
object SmartRoutinesManager {

    private const val EVAL_DEBOUNCE_MS = 60_000L

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
    )

    @Volatile
    private var receiverRegistered = false

    @Volatile
    private var lastEvaluatedElapsedMs = 0L

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val appContext = context?.applicationContext ?: return
            evaluateIfDue(appContext, force = true)
        }
    }

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        val state = SmartRoutinesStorage.ensureLoaded(appContext)
        syncReceiver(appContext, state)
        if (state.masterEnabled && state.routines.any { it.enabled }) {
            evaluateIfDue(appContext, force = true)
        }
    }

    fun syncAndEvaluate(context: Context, force: Boolean = true) {
        val appContext = context.applicationContext
        val state = SmartRoutinesStorage.ensureLoaded(appContext)
        syncReceiver(appContext, state)
        if (!state.masterEnabled) {
            if (state.activeRoutineId != null) {
                SmartRoutinesStorage.setActiveRoutineId(appContext, null)
            }
            return
        }
        evaluateIfDue(appContext, force = force)
    }

    fun evaluateIfDue(context: Context, force: Boolean = false) {
        val appContext = context.applicationContext
        val state = SmartRoutinesStorage.ensureLoaded(appContext)
        if (!state.masterEnabled) return

        val nowElapsed = SystemClock.elapsedRealtime()
        if (!force && lastEvaluatedElapsedMs > 0L && nowElapsed - lastEvaluatedElapsedMs < EVAL_DEBOUNCE_MS) {
            return
        }
        lastEvaluatedElapsedMs = nowElapsed

        scope.launch {
            runCatching { evaluateAndApplyInternal(appContext) }
        }
    }

    private suspend fun evaluateAndApplyInternal(appContext: Context) {
        val state = SmartRoutinesStorage.ensureLoaded(appContext)
        if (!state.masterEnabled) return

        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val isoDay = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        val battery = ZxWidgetSystemInfo.readBatteryState(appContext)

        val winner = SmartRoutineEngine.selectWinningRoutine(
            state = state,
            nowMinutes = nowMinutes,
            isoDayOfWeek = isoDay,
            isCharging = battery.isCharging,
            batteryPercent = battery.levelPercent,
        )

        if (winner?.id == state.activeRoutineId) return

        if (winner != null) {
            applyRoutine(appContext, winner)
            SmartRoutinesStorage.setActiveRoutineId(appContext, winner.id)
        } else {
            val hadActive = state.activeRoutineId != null
            SmartRoutinesStorage.setActiveRoutineId(appContext, null)
            if (hadActive && state.restoreBalancedWhenIdle) {
                val balanced = PresetModeManager.builtInPresets.firstOrNull {
                    it.id == PresetModeManager.ID_BALANCED
                }
                if (balanced != null) {
                    PresetModeManager.applyPreset(appContext, balanced)
                }
            }
        }
    }

    private suspend fun applyRoutine(appContext: Context, routine: ZxRoutine) {
        val presetStore = PresetModeManager.ensureLoaded(appContext)
        val targetPreset = (PresetModeManager.builtInPresets + presetStore.customPresets)
            .firstOrNull { it.id == routine.presetModeId }
        if (targetPreset != null) {
            PresetModeManager.applyPreset(appContext, targetPreset)
        }
        when (routine.focusModeAction) {
            RoutineToggleAction.ENABLE -> AppWellbeingStorage.setFocusModeEnabled(appContext, true)
            RoutineToggleAction.DISABLE -> AppWellbeingStorage.setFocusModeEnabled(appContext, false)
            RoutineToggleAction.UNCHANGED -> Unit
        }
        when (routine.mindfulLaunchAction) {
            RoutineToggleAction.ENABLE -> AppWellbeingStorage.setMindfulLaunchEnabled(appContext, true)
            RoutineToggleAction.DISABLE -> AppWellbeingStorage.setMindfulLaunchEnabled(appContext, false)
            RoutineToggleAction.UNCHANGED -> Unit
        }
    }

    private fun calendarDayToIso(calendarDay: Int): Int = when (calendarDay) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }

    @Synchronized
    private fun syncReceiver(appContext: Context, state: SmartRoutinesState) {
        val shouldRegister = state.masterEnabled && state.routines.any { it.enabled }
        if (shouldRegister) {
            if (receiverRegistered) return
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(Intent.ACTION_BATTERY_LOW)
                addAction(Intent.ACTION_BATTERY_OKAY)
                addAction(Intent.ACTION_SCREEN_ON)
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
