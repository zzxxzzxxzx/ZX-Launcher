package com.zzxxzzxxzx.zxlauncher.routines

import androidx.annotation.Keep
import java.util.Locale

/**
 * Pure-Kotlin evaluation engine for ZX Smart Routines.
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

    /**
     * Previous ISO day of week (1=Mon..7=Sun).
     */
    private fun previousIsoDay(isoDayOfWeek: Int): Int {
        return if (isoDayOfWeek <= 1) 7 else isoDayOfWeek - 1
    }

    fun matchesRoutine(
        routine: ZxRoutine,
        nowMinutes: Int,
        isoDayOfWeek: Int,
        isCharging: Boolean,
        batteryPercent: Int,
    ): Boolean {
        if (!routine.enabled) return false
        return when (routine.triggerType) {
            RoutineTriggerType.TIME_WINDOW -> {
                val now = clampMinutesOfDay(nowMinutes)
                val start = clampMinutesOfDay(routine.startMinutesOfDay)
                val end = clampMinutesOfDay(routine.endMinutesOfDay)
                if (!isTimeInWindow(now, start, end)) return false
                if (routine.daysOfWeek.isEmpty()) return true
                // For overnight windows after midnight (e.g. 23:00-06:30 at 01:00), attribute to the start day.
                val effectiveDay = if (start > end && now < end) {
                    previousIsoDay(isoDayOfWeek)
                } else {
                    isoDayOfWeek
                }
                effectiveDay in routine.daysOfWeek
            }
            RoutineTriggerType.CHARGING -> isCharging
            RoutineTriggerType.LOW_BATTERY -> !isCharging && batteryPercent in 1 until LOW_BATTERY_THRESHOLD_PERCENT
        }
    }

    /**
     * Selects the highest-priority enabled routine matching the current context.
     * Ties are broken by declaration order in [SmartRoutinesState.routines].
     */
    fun selectWinningRoutine(
        state: SmartRoutinesState,
        nowMinutes: Int,
        isoDayOfWeek: Int,
        isCharging: Boolean,
        batteryPercent: Int,
    ): ZxRoutine? {
        if (!state.masterEnabled) return null
        return state.routines
            .filter { matchesRoutine(it, nowMinutes, isoDayOfWeek, isCharging, batteryPercent) }
            .maxByOrNull { it.priority }
    }

    fun formatMinutesOfDay(minutes: Int): String {
        val safe = clampMinutesOfDay(minutes)
        val hours = safe / 60
        val mins = safe % 60
        return String.format(Locale.US, "%02d:%02d", hours, mins)
    }
}
