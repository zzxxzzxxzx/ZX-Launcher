package com.zzxxzzxxzx.zxlauncher.adaptive

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.annotation.Keep
import app.lawnchair.util.kotlinxJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Keep
object AdaptiveLayoutStorage {

    private const val PREFS_NAME = "zx_adaptive_layout"
    private const val KEY_CONFIG_JSON = "adaptive_layout_config_json"
    private const val LARGE_SCREEN_MIN_SW_DP = 600

    @Volatile
    private var initialized = false

    private val _config = MutableStateFlow(AdaptiveLayoutConfig())
    val config: StateFlow<AdaptiveLayoutConfig> = _config.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): AdaptiveLayoutConfig {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_CONFIG_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                AdaptiveLayoutConfig()
            } else {
                try {
                    kotlinxJson.decodeFromString<AdaptiveLayoutConfig>(raw)
                } catch (_: Throwable) {
                    AdaptiveLayoutConfig()
                }
            }
            _config.value = parsed.sanitized()
            initialized = true
        }
        return _config.value
    }

    @Synchronized
    fun saveConfig(context: Context, newConfig: AdaptiveLayoutConfig): AdaptiveLayoutConfig {
        val clean = newConfig.sanitized()
        _config.value = clean
        initialized = true
        runCatching {
            val encoded = kotlinxJson.encodeToString(clean)
            prefs(context).edit().putString(KEY_CONFIG_JSON, encoded).apply()
        }
        return clean
    }

    @Synchronized
    fun update(context: Context, transform: (AdaptiveLayoutConfig) -> AdaptiveLayoutConfig): AdaptiveLayoutConfig {
        val current = ensureLoaded(context)
        return saveConfig(context, transform(current))
    }

    fun isLandscapeConfiguration(configuration: Configuration): Boolean =
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    fun isLargeScreenConfiguration(configuration: Configuration): Boolean =
        configuration.smallestScreenWidthDp >= LARGE_SCREEN_MIN_SW_DP

    /**
     * Returns true when the Adaptive Landscape Grid should override the portrait grid
     * for the given [configuration] (landscape orientation, or large screen / external display when enabled).
     */
    fun isAdaptiveGridActive(context: Context, configuration: Configuration = context.resources.configuration): Boolean {
        val current = ensureLoaded(context)
        if (!current.enabled) return false
        return isLandscapeConfiguration(configuration) ||
            (current.applyOnLargeScreen && isLargeScreenConfiguration(configuration))
    }

    /**
     * Returns true when App Drawer Custom Tabs should switch to the side Navigation Rail.
     */
    fun isLandscapeNavRailActive(context: Context, configuration: Configuration = context.resources.configuration): Boolean {
        val current = ensureLoaded(context)
        return current.landscapeNavRailEnabled && isLandscapeConfiguration(configuration)
    }

    private fun AdaptiveLayoutConfig.sanitized(): AdaptiveLayoutConfig = copy(
        landscapeColumns = landscapeColumns.coerceIn(
            AdaptiveLayoutConfig.MIN_GRID_SIZE,
            AdaptiveLayoutConfig.MAX_LANDSCAPE_COLUMNS,
        ),
        landscapeRows = landscapeRows.coerceIn(
            AdaptiveLayoutConfig.MIN_GRID_SIZE,
            AdaptiveLayoutConfig.MAX_LANDSCAPE_ROWS,
        ),
        landscapeHotseatColumns = landscapeHotseatColumns.coerceIn(
            AdaptiveLayoutConfig.MIN_GRID_SIZE,
            AdaptiveLayoutConfig.MAX_LANDSCAPE_COLUMNS,
        ),
        landscapeIconSizeFactor = landscapeIconSizeFactor.coerceIn(
            AdaptiveLayoutConfig.MIN_ICON_SCALE,
            AdaptiveLayoutConfig.MAX_ICON_SCALE,
        ),
    )
}
