package com.zzxxzzxxzx.zxlauncher.routines

import androidx.annotation.Keep
import java.util.Locale

/**
 * Pure-Kotlin evaluation engine for ZX Smart Routines 2.0.
 * Deterministic and free of Android framework dependencies so it can be thoroughly unit-tested.
 */
@Keep
object SmartRoutineEngine {

    const val LOW_BATTERY_THRESHOLD_PERCENT: Int = 20
    private const val MINUTES_PER_DAY: Int = 24 * 60

    fun clampMinutesOfDay(minutes: Int): Int = minutes.coerceIn(0, MINUTES_PER_DAY - 1)

    fun isTimeInWindow(nowMinutes: Int, startMinutes: Int, endMinutes: Int): Boolean {
        val now = clampMinutesOfDay(nowMinutes)
        val start = clampMinutesOfDay(startMinutes)
        val end = clampMinutesOfDay(endMinutes)
        return when {
            start == end -> true
            start < end -> now in start until end
            else -> now >= start || now < end
        }
    }

    private fun previousIsoDay(isoDayOfWeek: Int): Int {
        return if (isoDayOfWeek <= 1) 7 else isoDayOfWeek - 1
    }

    fun matchesRoutine(
        routine: ZxRoutine,
        nowMinutes: Int,
        isoDayOfWeek: Int,
        isCharging: Boolean,
        batteryPercent: Int,
        isBluetoothAudioConnected: Boolean = false,
        manualActiveRoutineId: String? = null,
    ): Boolean {
        if (!routine.enabled) return false
        return when (routine.triggerType) {
            RoutineTriggerType.TIME_WINDOW -> {
                val now = clampMinutesOfDay(nowMinutes)
                val start = clampMinutesOfDay(routine.startMinutesOfDay)
                val end = clampMinutesOfDay(routine.endMinutesOfDay)
                if (!isTimeInWindow(now, start, end)) return false
                if (routine.daysOfWeek.isEmpty()) return true
                val effectiveDay = if (start > end && now < end) {
                    previousIsoDay(isoDayOfWeek)
                } else {
                    isoDayOfWeek
                }
                effectiveDay in routine.daysOfWeek
            }
            RoutineTriggerType.CHARGING -> isCharging
            RoutineTriggerType.LOW_BATTERY -> !isCharging && batteryPercent in 1 until LOW_BATTERY_THRESHOLD_PERCENT
            RoutineTriggerType.BLUETOOTH_AUDIO -> isBluetoothAudioConnected
            RoutineTriggerType.MANUAL -> routine.id == manualActiveRoutineId
        }
    }

    /**
     * Selects the winning routine for the current context:
     * 1. An active enabled MANUAL routine always takes top precedence.
     * 2. Otherwise the highest-priority enabled automatic routine matching context.
     * Ties are broken by declaration order in [SmartRoutinesState.routines].
     */
    fun selectWinningRoutine(
        state: SmartRoutinesState,
        nowMinutes: Int,
        isoDayOfWeek: Int,
        isCharging: Boolean,
        batteryPercent: Int,
        isBluetoothAudioConnected: Boolean = false,
    ): ZxRoutine? {
        if (!state.masterEnabled) return null
        val manualId = state.manualActiveRoutineId
        if (!manualId.isNullOrBlank()) {
            state.routines.firstOrNull {
                it.id == manualId && it.enabled && it.triggerType == RoutineTriggerType.MANUAL
            }?.let { return it }
        }
        return state.routines
            .filter {
                matchesRoutine(
                    routine = it,
                    nowMinutes = nowMinutes,
                    isoDayOfWeek = isoDayOfWeek,
                    isCharging = isCharging,
                    batteryPercent = batteryPercent,
                    isBluetoothAudioConnected = isBluetoothAudioConnected,
                    manualActiveRoutineId = manualId,
                )
            }
            .maxByOrNull { it.priority }
    }

    fun formatMinutesOfDay(minutes: Int): String {
        val safe = clampMinutesOfDay(minutes)
        val hours = safe / 60
        val mins = safe % 60
        return String.format(Locale.US, "%02d:%02d", hours, mins)
    }
}
