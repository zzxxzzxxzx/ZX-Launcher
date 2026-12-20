package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import app.lawnchair.util.kotlinxJson
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Keep
@Serializable
enum class HabitCountdownMode {
    DAILY_HABIT,
    EVENT_COUNTDOWN,
}

@Keep
@Serializable
data class HabitCountdownWidgetConfig(
    val mode: HabitCountdownMode = HabitCountdownMode.DAILY_HABIT,
    val title: String = "",
    /** ISO-8601 date string (YYYY-MM-DD) for EVENT_COUNTDOWN mode. */
    val targetDateIso: String = "",
    /** Last check-in date ISO-8601 (YYYY-MM-DD) for DAILY_HABIT mode. */
    val lastCheckedDateIso: String = "",
    /** Consecutive streak count for DAILY_HABIT mode. */
    val streakCount: Int = 0,
    /** Streak value before today's check-in so unchecking today restores prior streak cleanly. */
    val previousStreakBeforeToday: Int = 0,
    /** Previous check-in date before today so unchecking today restores prior date cleanly. */
    val previousCheckedDateIso: String = "",
)

@Keep
object HabitCountdownStorage {

    private const val PREFS_NAME = "zx_habit_countdown_widgets"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun keyFor(appWidgetId: Int): String = "habit_widget_$appWidgetId"

    fun getConfig(context: Context, appWidgetId: Int): HabitCountdownWidgetConfig {
        val raw = prefs(context).getString(keyFor(appWidgetId), null)
        if (raw.isNullOrBlank()) {
            val defaultTarget = LocalDate.now().plusDays(14).toString()
            return HabitCountdownWidgetConfig(
                mode = HabitCountdownMode.DAILY_HABIT,
                title = "",
                targetDateIso = defaultTarget,
            )
        }
        return runCatching {
            kotlinxJson.decodeFromString<HabitCountdownWidgetConfig>(raw)
        }.getOrDefault(
            HabitCountdownWidgetConfig(
                mode = HabitCountdownMode.DAILY_HABIT,
                title = "",
                targetDateIso = LocalDate.now().plusDays(14).toString(),
            ),
        )
    }

    fun saveConfig(context: Context, appWidgetId: Int, config: HabitCountdownWidgetConfig) {
        val encoded = kotlinxJson.encodeToString(config)
        prefs(context).edit().putString(keyFor(appWidgetId), encoded).apply()
    }

    fun deleteConfig(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove(keyFor(appWidgetId)).apply()
    }

    fun isCheckedToday(config: HabitCountdownWidgetConfig, today: LocalDate = LocalDate.now()): Boolean {
        return config.lastCheckedDateIso == today.toString()
    }

    fun effectiveStreak(config: HabitCountdownWidgetConfig, today: LocalDate = LocalDate.now()): Int {
        if (config.lastCheckedDateIso.isBlank()) return 0
        val lastDate = runCatching { LocalDate.parse(config.lastCheckedDateIso) }.getOrNull() ?: return 0
        val gap = ChronoUnit.DAYS.between(lastDate, today)
        return if (gap in 0L..1L) config.streakCount.coerceAtLeast(0) else 0
    }

    fun toggleHabitCheckInToday(context: Context, appWidgetId: Int): HabitCountdownWidgetConfig {
        val current = getConfig(context, appWidgetId)
        val today = LocalDate.now()
        val todayIso = today.toString()
        val next = if (current.lastCheckedDateIso == todayIso) {
            current.copy(
                lastCheckedDateIso = current.previousCheckedDateIso,
                streakCount = current.previousStreakBeforeToday.coerceAtLeast(0),
            )
        } else {
            val lastDate = runCatching { LocalDate.parse(current.lastCheckedDateIso) }.getOrNull()
            val gap = if (lastDate != null) ChronoUnit.DAYS.between(lastDate, today) else Long.MAX_VALUE
            val baseStreak = if (gap == 1L) current.streakCount.coerceAtLeast(0) else 0
            current.copy(
                previousCheckedDateIso = current.lastCheckedDateIso,
                previousStreakBeforeToday = if (gap <= 1L) current.streakCount.coerceAtLeast(0) else 0,
                lastCheckedDateIso = todayIso,
                streakCount = baseStreak + 1,
            )
        }
        saveConfig(context, appWidgetId, next)
        return next
    }

    fun daysUntilTarget(config: HabitCountdownWidgetConfig, today: LocalDate = LocalDate.now()): Long? {
        if (config.targetDateIso.isBlank()) return null
        val target = runCatching { LocalDate.parse(config.targetDateIso) }.getOrNull() ?: return null
        return ChronoUnit.DAYS.between(today, target)
    }
}
