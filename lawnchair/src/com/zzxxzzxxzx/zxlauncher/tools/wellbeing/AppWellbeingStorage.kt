package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import android.content.Context
import android.content.SharedPreferences
import app.lawnchair.util.kotlinxJson
import com.zzxxzzxxzx.zxlauncher.tiles.FocusModeTileService
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AppWellbeingStorage {

    private const val PREFS_NAME = "zx_app_wellbeing"
    private const val KEY_STATE_JSON = "wellbeing_state_json"

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(AppWellbeingState())
    val state: StateFlow<AppWellbeingState> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): AppWellbeingState {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_STATE_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                AppWellbeingState()
            } else {
                try {
                    kotlinxJson.decodeFromString<AppWellbeingState>(raw)
                } catch (_: Exception) {
                    AppWellbeingState()
                }
            }
            _state.value = parsed
            initialized = true
        }
        return _state.value
    }

    @Synchronized
    private fun update(context: Context, transform: (AppWellbeingState) -> AppWellbeingState) {
        val current = ensureLoaded(context)
        val next = transform(current)
        _state.value = next
        val encoded = kotlinxJson.encodeToString(next)
        prefs(context).edit().putString(KEY_STATE_JSON, encoded).apply()
    }

    fun setFocusModeEnabled(context: Context, enabled: Boolean) {
        update(context) { it.copy(focusModeEnabled = enabled) }
        FocusModeTileService.requestTileRefresh(context)
        WidgetUpdateScheduler.refreshScreenTimeWidgetsAsync(context)
    }

    fun setFocusModePackages(context: Context, packages: Set<String>) {
        update(context) { it.copy(focusModePackages = packages) }
    }

    fun addFocusModePackages(context: Context, packages: Set<String>) {
        if (packages.isEmpty()) return
        update(context) { it.copy(focusModePackages = it.focusModePackages + packages) }
    }

    fun updateAppWellbeing(
        context: Context,
        packageName: String,
        limitMinutes: Int,
        inFocusMode: Boolean,
    ) {
        update(context) { current ->
            val updatedLimits = current.dailyLimitsMinutes.toMutableMap()
            if (limitMinutes <= 0) {
                updatedLimits.remove(packageName)
            } else {
                updatedLimits[packageName] = limitMinutes
            }
            val updatedFocus = if (inFocusMode) {
                current.focusModePackages + packageName
            } else {
                current.focusModePackages - packageName
            }
            current.copy(
                dailyLimitsMinutes = updatedLimits,
                focusModePackages = updatedFocus,
            )
        }
    }

    fun toggleFocusModePackage(context: Context, packageName: String) {
        update(context) { current ->
            val updated = current.focusModePackages.toMutableSet()
            if (!updated.add(packageName)) {
                updated.remove(packageName)
            }
            current.copy(focusModePackages = updated)
        }
    }

    fun setDailyLimitMinutes(context: Context, packageName: String, minutes: Int) {
        update(context) { current ->
            val updated = current.dailyLimitsMinutes.toMutableMap()
            if (minutes <= 0) {
                updated.remove(packageName)
            } else {
                updated[packageName] = minutes
            }
            current.copy(dailyLimitsMinutes = updated)
        }
    }

    fun clearAllLimits(context: Context) {
        update(context) { it.copy(dailyLimitsMinutes = emptyMap()) }
    }

    fun evaluateAppBlock(context: Context, packageName: String): WellbeingCheckResult {
        if (packageName == context.packageName) {
            return WellbeingCheckResult(WellbeingBlockReason.NONE)
        }
        val current = ensureLoaded(context)
        if (current.focusModeEnabled && packageName in current.focusModePackages) {
            return WellbeingCheckResult(
                reason = WellbeingBlockReason.FOCUS_MODE,
                usedMinutesToday = 0,
                limitMinutes = current.dailyLimitsMinutes[packageName] ?: 0,
            )
        }

        val limitMinutes = current.dailyLimitsMinutes[packageName] ?: 0
        if (limitMinutes > 0 && AppUsageStatsHelper.hasUsageStatsPermission(context)) {
            val usedMinutes = AppUsageStatsHelper.getTodayUsageMinutes(context, packageName)
            if (usedMinutes >= limitMinutes) {
                return WellbeingCheckResult(
                    reason = WellbeingBlockReason.DAILY_LIMIT_EXCEEDED,
                    usedMinutesToday = usedMinutes,
                    limitMinutes = limitMinutes,
                )
            }
        }
        return WellbeingCheckResult(WellbeingBlockReason.NONE)
    }
}
