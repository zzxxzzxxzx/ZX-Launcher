package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.util.Locale
import kotlinx.serialization.Serializable

@Keep
@Immutable
@Serializable
data class FocusSessionConfig(
    val durationMinutes: Int = 25,
    val enableFocusMode: Boolean = true,
    val enableMindfulLaunch: Boolean = true,
    val silenceNotifications: Boolean = true,
    val keepScreenAwake: Boolean = false,
)

@Keep
@Immutable
@Serializable
data class FocusSessionSnapshot(
    val priorFocusModeEnabled: Boolean = false,
    val priorMindfulLaunchEnabled: Boolean = false,
    val priorQuietAutoSilence: Boolean = false,
)

@Keep
@Immutable
data class FocusSessionState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val totalSeconds: Long = 0L,
    val remainingSeconds: Long = 0L,
    val startedAtWallMs: Long = 0L,
    val config: FocusSessionConfig = FocusSessionConfig(),
    val snapshot: FocusSessionSnapshot? = null,
    val shieldedNotificationCount: Int = 0,
) {
    val isActive: Boolean
        get() = isRunning || isPaused
}

@Keep
@Immutable
@Serializable
data class FocusHistoryDay(
    val dateIso: String,
    val focusedMinutes: Int = 0,
    val completedSessions: Int = 0,
)

@Keep
@Immutable
@Serializable
data class FocusHistoryPersisted(
    val days: List<FocusHistoryDay> = emptyList(),
    val totalSessions: Int = 0,
    val totalFocusedMinutes: Int = 0,
)

/**
 * Pure-Kotlin policy and streak calculations for Focus Sessions / Deep Work Timer.
 */
@Keep
object FocusSessionPolicy {

    const val MIN_DURATION_MINUTES = 5
    const val MAX_DURATION_MINUTES = 180
    const val MIN_PARTIAL_RECORD_MINUTES = 5
    private const val MAX_HISTORY_DAYS = 60

    fun clampDurationMinutes(minutes: Int): Int {
        return minutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)
    }

    fun formatRemainingMmSs(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun progressPercent(totalSeconds: Long, remainingSeconds: Long): Int {
        if (totalSeconds <= 0L) return 0
        val elapsed = (totalSeconds - remainingSeconds).coerceIn(0L, totalSeconds)
        return ((elapsed * 100L) / totalSeconds).toInt().coerceIn(0, 100)
    }

    fun recordCompletedSession(
        history: FocusHistoryPersisted,
        dateIso: String,
        minutes: Int,
    ): FocusHistoryPersisted {
        val safeMinutes = minutes.coerceAtLeast(1)
        val mutable = history.days.associateBy { it.dateIso }.toMutableMap()
        val existing = mutable[dateIso]
        mutable[dateIso] = if (existing != null) {
            existing.copy(
                focusedMinutes = existing.focusedMinutes + safeMinutes,
                completedSessions = existing.completedSessions + 1,
            )
        } else {
            FocusHistoryDay(
                dateIso = dateIso,
                focusedMinutes = safeMinutes,
                completedSessions = 1,
            )
        }
        val trimmedDays = mutable.values
            .sortedByDescending { it.dateIso }
            .take(MAX_HISTORY_DAYS)
        return FocusHistoryPersisted(
            days = trimmedDays,
            totalSessions = history.totalSessions + 1,
            totalFocusedMinutes = history.totalFocusedMinutes + safeMinutes,
        )
    }

    /**
     * Counts consecutive days with at least one completed session ending at [todayIso]
     * (or yesterday if today hasn't logged a session yet, preserving active streaks).
     */
    fun computeStreakDays(
        days: List<FocusHistoryDay>,
        todayIso: String = LocalDate.now().toString(),
    ): Int {
        val activeDates = days
            .filter { it.completedSessions > 0 && it.focusedMinutes > 0 }
            .map { it.dateIso }
            .toSet()
        if (activeDates.isEmpty()) return 0

        val today = runCatching { LocalDate.parse(todayIso) }.getOrNull() ?: return 0
        var cursor = if (today.toString() in activeDates) {
            today
        } else {
            today.minusDays(1)
        }
        var streak = 0
        while (cursor.toString() in activeDates && streak <= MAX_HISTORY_DAYS) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun lastSevenDaysMinutes(
        days: List<FocusHistoryDay>,
        todayIso: String = LocalDate.now().toString(),
    ): Int {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrNull() ?: return 0
        val start = today.minusDays(6).toString()
        val end = today.toString()
        return days
            .filter { it.dateIso in start..end }
            .sumOf { it.focusedMinutes }
    }

    fun lastSevenDaysSessions(
        days: List<FocusHistoryDay>,
        todayIso: String = LocalDate.now().toString(),
    ): Int {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrNull() ?: return 0
        val start = today.minusDays(6).toString()
        val end = today.toString()
        return days
            .filter { it.dateIso in start..end }
            .sumOf { it.completedSessions }
    }
}
