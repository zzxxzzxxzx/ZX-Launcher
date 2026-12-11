package com.zzxxzzxxzx.zxlauncher.tiles

import android.content.Context
import androidx.annotation.Keep
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.android.launcher3.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.quickTilesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "quick_settings_tiles",
)

@Keep
data class CaffeineConfig(
    val selectedDurationsMinutes: List<Int> = QuickTilesDataStore.DEFAULT_DURATIONS_MINUTES,
    val autoOffOnScreenOff: Boolean = true,
)

@Keep
object QuickTilesDataStore {

    /** Sentinel value representing unlimited (∞) keep-screen-on duration. */
    const val DURATION_INFINITE = -1

    /** All selectable duration chips in Settings, in display order. */
    val ALL_DURATION_OPTIONS: List<Int> = listOf(5, 10, 15, 30, 60, DURATION_INFINITE)

    /** Default cycle order: 5m -> 15m -> 30m -> ∞ -> Off. */
    val DEFAULT_DURATIONS_MINUTES: List<Int> = listOf(5, 15, 30, DURATION_INFINITE)

    private val KEY_CAFFEINE_DURATIONS = stringPreferencesKey("caffeine_durations_csv")
    private val KEY_CAFFEINE_AUTO_OFF = booleanPreferencesKey("caffeine_auto_off_screen_off")

    fun configFlow(context: Context): Flow<CaffeineConfig> {
        val appContext = context.applicationContext
        return appContext.quickTilesDataStore.data.map { prefs ->
            val rawCsv = prefs[KEY_CAFFEINE_DURATIONS]
            val durations = parseDurations(rawCsv)
            val autoOff = prefs[KEY_CAFFEINE_AUTO_OFF] ?: true
            CaffeineConfig(
                selectedDurationsMinutes = durations,
                autoOffOnScreenOff = autoOff,
            )
        }
    }

    suspend fun getConfig(context: Context): CaffeineConfig {
        return runCatching { configFlow(context).first() }
            .getOrElse { CaffeineConfig() }
    }

    suspend fun toggleDurationOption(context: Context, durationMinutes: Int) {
        if (durationMinutes !in ALL_DURATION_OPTIONS) return
        val appContext = context.applicationContext
        appContext.quickTilesDataStore.edit { prefs ->
            val current = parseDurations(prefs[KEY_CAFFEINE_DURATIONS]).toMutableSet()
            if (durationMinutes in current) {
                // Keep at least one duration selected so the tile always has a valid step.
                if (current.size > 1) {
                    current.remove(durationMinutes)
                }
            } else {
                current.add(durationMinutes)
            }
            val ordered = ALL_DURATION_OPTIONS.filter { it in current }
            prefs[KEY_CAFFEINE_DURATIONS] = ordered.joinToString(",")
        }
    }

    suspend fun setAutoOffOnScreenOff(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        appContext.quickTilesDataStore.edit { prefs ->
            prefs[KEY_CAFFEINE_AUTO_OFF] = enabled
        }
    }

    /**
     * Computes the next duration in the user's configured cycle.
     * Returns `null` when the cycle finishes and Caffeine should turn off.
     */
    fun nextDuration(currentDurationMinutes: Int?, configuredDurations: List<Int>): Int? {
        val presets = configuredDurations.ifEmpty { DEFAULT_DURATIONS_MINUTES }
        if (currentDurationMinutes == null) {
            return presets.first()
        }
        val currentIndex = presets.indexOf(currentDurationMinutes)
        if (currentIndex < 0 || currentIndex >= presets.lastIndex) {
            return null
        }
        return presets[currentIndex + 1]
    }

    fun formatDurationChipLabel(context: Context, durationMinutes: Int): String {
        return if (durationMinutes == DURATION_INFINITE) {
            context.getString(R.string.qs_caffeine_duration_infinite)
        } else {
            context.getString(R.string.qs_caffeine_duration_minutes, durationMinutes)
        }
    }

    fun formatRemainingSubtitle(context: Context, durationMinutes: Int, remainingSeconds: Long): String {
        if (durationMinutes == DURATION_INFINITE) {
            return context.getString(R.string.qs_caffeine_subtitle_infinite)
        }
        val safeSec = remainingSeconds.coerceAtLeast(0L)
        return if (safeSec >= 60L) {
            val mins = ((safeSec + 59L) / 60L).toInt()
            context.getString(R.string.qs_caffeine_remaining_minutes, mins)
        } else {
            context.getString(R.string.qs_caffeine_remaining_seconds, safeSec.toInt())
        }
    }

    private fun parseDurations(rawCsv: String?): List<Int> {
        if (rawCsv.isNullOrBlank()) return DEFAULT_DURATIONS_MINUTES
        val parsed = rawCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in ALL_DURATION_OPTIONS }
            .toSet()
        val ordered = ALL_DURATION_OPTIONS.filter { it in parsed }
        return ordered.ifEmpty { DEFAULT_DURATIONS_MINUTES }
    }
}
