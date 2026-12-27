package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import app.lawnchair.util.kotlinxJson
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString

@Keep
object FocusSessionStorage {

    private const val PREFS_NAME = "zx_focus_sessions"
    private const val KEY_HISTORY_JSON = "focus_history_json"
    private const val KEY_LAST_CONFIG_JSON = "focus_last_config_json"

    @Volatile
    private var initialized = false

    private val _history = MutableStateFlow(FocusHistoryPersisted())
    val history: StateFlow<FocusHistoryPersisted> = _history.asStateFlow()

    private val _lastConfig = MutableStateFlow(FocusSessionConfig())
    val lastConfig: StateFlow<FocusSessionConfig> = _lastConfig.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (initialized) return
        val sp = prefs(context)
        val rawHistory = sp.getString(KEY_HISTORY_JSON, null)
        _history.value = if (rawHistory.isNullOrBlank()) {
            FocusHistoryPersisted()
        } else {
            runCatching {
                kotlinxJson.decodeFromString<FocusHistoryPersisted>(rawHistory)
            }.getOrDefault(FocusHistoryPersisted())
        }
        val rawConfig = sp.getString(KEY_LAST_CONFIG_JSON, null)
        _lastConfig.value = if (rawConfig.isNullOrBlank()) {
            FocusSessionConfig()
        } else {
            runCatching {
                kotlinxJson.decodeFromString<FocusSessionConfig>(rawConfig)
            }.getOrDefault(FocusSessionConfig())
        }
        initialized = true
    }

    @Synchronized
    fun saveLastConfig(context: Context, config: FocusSessionConfig) {
        ensureLoaded(context)
        val sanitized = config.copy(
            durationMinutes = FocusSessionPolicy.clampDurationMinutes(config.durationMinutes),
        )
        _lastConfig.value = sanitized
        runCatching {
            prefs(context).edit()
                .putString(KEY_LAST_CONFIG_JSON, kotlinxJson.encodeToString(sanitized))
                .apply()
        }
    }

    @Synchronized
    fun recordCompleted(
        context: Context,
        minutes: Int,
        dateIso: String = LocalDate.now().toString(),
    ): FocusHistoryPersisted {
        ensureLoaded(context)
        val updated = FocusSessionPolicy.recordCompletedSession(_history.value, dateIso, minutes)
        _history.value = updated
        runCatching {
            prefs(context).edit()
                .putString(KEY_HISTORY_JSON, kotlinxJson.encodeToString(updated))
                .apply()
        }
        return updated
    }
}
