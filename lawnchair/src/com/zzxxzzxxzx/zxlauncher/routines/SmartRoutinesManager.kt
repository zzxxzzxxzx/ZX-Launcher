package com.zzxxzzxxzx.zxlauncher.routines

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.service.quicksettings.TileService
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import com.zzxxzzxxzx.zxlauncher.backup.LayoutProfileManager
import com.zzxxzzxxzx.zxlauncher.effects.PresetModeManager
import com.zzxxzzxxzx.zxlauncher.tiles.SmartRoutineTileService
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo
import java.util.Calendar
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Zero-idle-drain automation coordinator for ZX Smart Routines 2.0.
 *
 * - Captures a [RoutinePreStateSnapshot] before entering a routine and restores exact prior
 *   Preset Mode, Focus Mode, Mindful Launch, and Layout Profile when returning to idle.
 * - Registers audio/headphone broadcasts ONLY when master automation is enabled AND at least
 *   one enabled routine uses [RoutineTriggerType.BLUETOOTH_AUDIO].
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
    private var registeredWithAudio = false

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
            if (state.activeRoutineId != null || state.manualActiveRoutineId != null) {
                SmartRoutinesStorage.setManualActiveRoutine(appContext, null)
                SmartRoutinesStorage.setActiveRoutineId(appContext, null)
                SmartRoutinesStorage.savePreRoutineSnapshot(appContext, null)
                refreshTile(appContext)
            }
            return
        }
        evaluateIfDue(appContext, force = force)
    }

    fun triggerManualRoutine(context: Context, routineId: String) {
        val appContext = context.applicationContext
        SmartRoutinesStorage.ensureLoaded(appContext)
        SmartRoutinesStorage.setMasterEnabled(appContext, true)
        SmartRoutinesStorage.toggleRoutine(appContext, routineId, true)
        SmartRoutinesStorage.setManualActiveRoutine(appContext, routineId)
        syncAndEvaluate(appContext, force = true)
    }

    fun clearManualRoutine(context: Context) {
        val appContext = context.applicationContext
        SmartRoutinesStorage.setManualActiveRoutine(appContext, null)
        syncAndEvaluate(appContext, force = true)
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
        val audioConnected = isHeadphonesOrBluetoothAudioConnected(appContext)

        val winner = SmartRoutineEngine.selectWinningRoutine(
            state = state,
            nowMinutes = nowMinutes,
            isoDayOfWeek = isoDay,
            isCharging = battery.isCharging,
            batteryPercent = battery.levelPercent,
            isBluetoothAudioConnected = audioConnected,
        )

        if (winner?.id == state.activeRoutineId) return

        if (winner != null) {
            // Snapshot exact prior user state when entering routines from idle.
            if (state.activeRoutineId == null && state.preRoutineSnapshot == null) {
                val presetStore = PresetModeManager.ensureLoaded(appContext)
                val wellbeing = AppWellbeingStorage.ensureLoaded(appContext)
                val activeProfileId = runCatching {
                    LayoutProfileManager.loadRegistry(appContext).activeProfileId
                }.getOrNull()
                SmartRoutinesStorage.savePreRoutineSnapshot(
                    appContext,
                    RoutinePreStateSnapshot(
                        presetModeId = presetStore.activePresetId,
                        focusModeEnabled = wellbeing.focusModeEnabled,
                        mindfulLaunchEnabled = wellbeing.mindfulLaunchEnabled,
                        layoutProfileId = activeProfileId,
                    ),
                )
            }
            applyRoutine(appContext, winner)
            SmartRoutinesStorage.setActiveRoutineId(appContext, winner.id)
        } else {
            val hadActive = state.activeRoutineId != null
            val snapshot = state.preRoutineSnapshot
            SmartRoutinesStorage.setActiveRoutineId(appContext, null)
            SmartRoutinesStorage.savePreRoutineSnapshot(appContext, null)
            if (hadActive && state.restoreBalancedWhenIdle) {
                if (snapshot != null) {
                    restoreSnapshot(appContext, snapshot)
                } else {
                    val balanced = PresetModeManager.builtInPresets.firstOrNull {
                        it.id == PresetModeManager.ID_BALANCED
                    }
                    if (balanced != null) {
                        PresetModeManager.applyPreset(appContext, balanced)
                    }
                }
            }
        }
        refreshTile(appContext)
        WidgetUpdateScheduler.refreshSmartStackWidgetsSuspend(appContext)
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
        val targetProfileId = routine.layoutProfileId?.takeIf { it.isNotBlank() }
        if (targetProfileId != null) {
            val registry = runCatching { LayoutProfileManager.loadRegistry(appContext) }.getOrNull()
            if (registry != null &&
                registry.activeProfileId != targetProfileId &&
                registry.profiles.any { it.id == targetProfileId }
            ) {
                runCatching { LayoutProfileManager.switchProfile(appContext, targetProfileId) }
            }
        }
    }

    private suspend fun restoreSnapshot(appContext: Context, snapshot: RoutinePreStateSnapshot) {
        val presetStore = PresetModeManager.ensureLoaded(appContext)
        val allPresets = PresetModeManager.builtInPresets + presetStore.customPresets
        val targetPreset = allPresets.firstOrNull { it.id == snapshot.presetModeId }
            ?: PresetModeManager.builtInPresets.firstOrNull { it.id == PresetModeManager.ID_BALANCED }
        if (targetPreset != null) {
            PresetModeManager.applyPreset(appContext, targetPreset)
        }
        AppWellbeingStorage.setFocusModeEnabled(appContext, snapshot.focusModeEnabled)
        AppWellbeingStorage.setMindfulLaunchEnabled(appContext, snapshot.mindfulLaunchEnabled)

        val priorProfileId = snapshot.layoutProfileId?.takeIf { it.isNotBlank() }
        if (priorProfileId != null) {
            val registry = runCatching { LayoutProfileManager.loadRegistry(appContext) }.getOrNull()
            if (registry != null &&
                registry.activeProfileId != priorProfileId &&
                registry.profiles.any { it.id == priorProfileId }
            ) {
                runCatching { LayoutProfileManager.switchProfile(appContext, priorProfileId) }
            }
        }
    }

    private fun isHeadphonesOrBluetoothAudioConnected(context: Context): Boolean {
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return false
        return runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { device ->
                when (device.type) {
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_USB_HEADSET,
                    -> true
                    else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        device.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
            }
        }.getOrDefault(false)
    }

    private fun refreshTile(context: Context) {
        runCatching {
            TileService.requestListeningState(
                context.applicationContext,
                ComponentName(context.applicationContext, SmartRoutineTileService::class.java),
            )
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
        val enabledRoutines = state.routines.filter { it.enabled }
        val shouldRegister = state.masterEnabled && enabledRoutines.isNotEmpty()
        val needsAudio = shouldRegister && enabledRoutines.any { it.triggerType == RoutineTriggerType.BLUETOOTH_AUDIO }

        if (shouldRegister && receiverRegistered && registeredWithAudio == needsAudio) {
            return
        }
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(stateReceiver) }
            receiverRegistered = false
            registeredWithAudio = false
        }
        if (!shouldRegister) return

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_BATTERY_OKAY)
            addAction(Intent.ACTION_SCREEN_ON)
            if (needsAudio) {
                addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
                addAction(Intent.ACTION_HEADSET_PLUG)
                addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                stateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
            registeredWithAudio = needsAudio
        }
    }
}
