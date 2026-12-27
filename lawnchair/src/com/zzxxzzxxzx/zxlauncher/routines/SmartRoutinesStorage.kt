package com.zzxxzzxxzx.zxlauncher.routines

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import app.lawnchair.util.kotlinxJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString

@Keep
object SmartRoutinesStorage {

    private const val PREFS_NAME = "zx_smart_routines"
    private const val KEY_STATE_JSON = "smart_routines_state_json"

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(SmartRoutinesState())
    val state: StateFlow<SmartRoutinesState> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): SmartRoutinesState {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_STATE_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                SmartRoutinesState()
            } else {
                runCatching {
                    kotlinxJson.decodeFromString<SmartRoutinesState>(raw)
                }.getOrDefault(SmartRoutinesState())
            }
            val safe = if (parsed.routines.isEmpty()) {
                parsed.copy(routines = defaultBuiltInRoutines())
            } else {
                parsed
            }
            _state.value = safe
            initialized = true
        }
        return _state.value
    }

    @Synchronized
    private fun update(context: Context, transform: (SmartRoutinesState) -> SmartRoutinesState) {
        val current = ensureLoaded(context)
        val next = transform(current)
        _state.value = next
        runCatching {
            prefs(context).edit().putString(KEY_STATE_JSON, kotlinxJson.encodeToString(next)).apply()
        }
    }

    fun setMasterEnabled(context: Context, enabled: Boolean) {
        update(context) { it.copy(masterEnabled = enabled) }
    }

    fun setRestoreBalancedWhenIdle(context: Context, restore: Boolean) {
        update(context) { it.copy(restoreBalancedWhenIdle = restore) }
    }

    fun setActiveRoutineId(context: Context, routineId: String?) {
        update(context) { it.copy(activeRoutineId = routineId) }
    }

    fun setManualActiveRoutine(context: Context, routineId: String?) {
        update(context) { it.copy(manualActiveRoutineId = routineId) }
    }

    fun savePreRoutineSnapshot(context: Context, snapshot: RoutinePreStateSnapshot?) {
        update(context) { it.copy(preRoutineSnapshot = snapshot) }
    }

    fun toggleRoutine(context: Context, routineId: String, enabled: Boolean) {
        update(context) { current ->
            current.copy(
                routines = current.routines.map { routine ->
                    if (routine.id == routineId) routine.copy(enabled = enabled) else routine
                },
                manualActiveRoutineId = if (!enabled && current.manualActiveRoutineId == routineId) {
                    null
                } else {
                    current.manualActiveRoutineId
                },
            )
        }
    }

    fun upsertRoutine(context: Context, routine: ZxRoutine) {
        update(context) { current ->
            val exists = current.routines.any { it.id == routine.id }
            val updated = if (exists) {
                current.routines.map { if (it.id == routine.id) routine else it }
            } else {
                current.routines + routine
            }
            current.copy(routines = updated)
        }
    }

    fun deleteCustomRoutine(context: Context, routineId: String) {
        update(context) { current ->
            val target = current.routines.firstOrNull { it.id == routineId } ?: return@update current
            if (target.isBuiltIn) return@update current
            current.copy(
                activeRoutineId = if (current.activeRoutineId == routineId) null else current.activeRoutineId,
                manualActiveRoutineId = if (current.manualActiveRoutineId == routineId) {
                    null
                } else {
                    current.manualActiveRoutineId
                },
                routines = current.routines.filterNot { it.id == routineId },
            )
        }
    }
}
