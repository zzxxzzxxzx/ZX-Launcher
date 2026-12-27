package com.zzxxzzxxzx.zxlauncher.effects

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.util.kotlinxJson
import com.zzxxzzxxzx.zxlauncher.media_notify.ZXNotificationService
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionPreferences
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetRefreshInterval
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSurfaceStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.roundToInt

@Keep
@Immutable
@Serializable
data class ZxPresetMode(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean = false,
    val edgeGlowEnabled: Boolean,
    val edgeGlowStyle: EdgeGlowStyle = EdgeGlowStyle.AMBIENT_BLOOM,
    val edgeGlowColorMode: EdgeGlowColorMode = EdgeGlowColorMode.SYSTEM_DYNAMIC,
    val edgeGlowColorPreset: EdgeGlowColorPreset = EdgeGlowColorPreset.CYBER_BLUE,
    val edgeGlowCustomSolidColor: Int? = null,
    val edgeGlowCustomGradientColors: List<Int>? = null,
    val edgeGlowStrokeWidthDp: Float = 5f,
    val backgroundBlurEnabled: Boolean = true,
    val backgroundBlurIntensity: Int = 40,
    val expressiveMotionEnabled: Boolean = true,
    val smartBatterySaverEnabled: Boolean = true,
    val widgetRefreshIntervalKey: String = WidgetRefreshInterval.SMART_SCREEN_ON.key,
    val widgetSurfaceStyleKey: String? = null,
)

@Keep
@Immutable
@Serializable
data class PresetModeStoreState(
    val activePresetId: String? = null,
    val customPresets: List<ZxPresetMode> = emptyList(),
)

/**
 * Manages One-Tap Visual & Experience Preset Modes combining Edge Glow, Background Blur,
 * Expressive Motion & Haptics, Smart Battery Saver, and Widget Refresh cadence.
 */
@Keep
object PresetModeManager {

    private const val PREFS_NAME = "zx_preset_modes"
    private const val KEY_STATE_JSON = "preset_modes_state_json"

    const val ID_BALANCED = "builtin_balanced"
    const val ID_MINIMALIST = "builtin_minimalist"
    const val ID_EXPRESSIVE_NEON = "builtin_expressive_neon"
    const val ID_ULTRA_BATTERY = "builtin_ultra_battery"

    val builtInPresets: List<ZxPresetMode> = listOf(
        ZxPresetMode(
            id = ID_BALANCED,
            name = "Balanced",
            isBuiltIn = true,
            edgeGlowEnabled = true,
            edgeGlowStyle = EdgeGlowStyle.AMBIENT_BLOOM,
            edgeGlowColorMode = EdgeGlowColorMode.SYSTEM_DYNAMIC,
            edgeGlowStrokeWidthDp = 5f,
            backgroundBlurEnabled = true,
            backgroundBlurIntensity = 45,
            expressiveMotionEnabled = true,
            smartBatterySaverEnabled = true,
            widgetRefreshIntervalKey = WidgetRefreshInterval.SMART_SCREEN_ON.key,
        ),
        ZxPresetMode(
            id = ID_MINIMALIST,
            name = "Minimalist Focus",
            isBuiltIn = true,
            edgeGlowEnabled = false,
            edgeGlowStyle = EdgeGlowStyle.AMBIENT_BLOOM,
            edgeGlowColorMode = EdgeGlowColorMode.SYSTEM_DYNAMIC,
            edgeGlowStrokeWidthDp = 3f,
            backgroundBlurEnabled = true,
            backgroundBlurIntensity = 20,
            expressiveMotionEnabled = true,
            smartBatterySaverEnabled = true,
            widgetRefreshIntervalKey = WidgetRefreshInterval.SMART_SCREEN_ON.key,
        ),
        ZxPresetMode(
            id = ID_EXPRESSIVE_NEON,
            name = "Expressive Neon",
            isBuiltIn = true,
            edgeGlowEnabled = true,
            edgeGlowStyle = EdgeGlowStyle.AURORA_SWEEP,
            edgeGlowColorMode = EdgeGlowColorMode.PRESET,
            edgeGlowColorPreset = EdgeGlowColorPreset.NEON_AURORA,
            edgeGlowStrokeWidthDp = 7f,
            backgroundBlurEnabled = true,
            backgroundBlurIntensity = 75,
            expressiveMotionEnabled = true,
            smartBatterySaverEnabled = false,
            widgetRefreshIntervalKey = WidgetRefreshInterval.MINUTES_30.key,
        ),
        ZxPresetMode(
            id = ID_ULTRA_BATTERY,
            name = "Ultra Battery",
            isBuiltIn = true,
            edgeGlowEnabled = false,
            edgeGlowStyle = EdgeGlowStyle.AMBIENT_BLOOM,
            edgeGlowColorMode = EdgeGlowColorMode.SYSTEM_DYNAMIC,
            edgeGlowStrokeWidthDp = 3f,
            backgroundBlurEnabled = false,
            backgroundBlurIntensity = 0,
            expressiveMotionEnabled = false,
            smartBatterySaverEnabled = true,
            widgetRefreshIntervalKey = WidgetRefreshInterval.MANUAL_ONLY.key,
        ),
    )

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(PresetModeStoreState())
    val state: StateFlow<PresetModeStoreState> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): PresetModeStoreState {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_STATE_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                PresetModeStoreState()
            } else {
                runCatching {
                    kotlinxJson.decodeFromString<PresetModeStoreState>(raw)
                }.getOrDefault(PresetModeStoreState())
            }
            _state.value = parsed
            initialized = true
        }
        return _state.value
    }

    @Synchronized
    private fun update(context: Context, transform: (PresetModeStoreState) -> PresetModeStoreState) {
        val current = ensureLoaded(context)
        val next = transform(current)
        _state.value = next
        val encoded = kotlinxJson.encodeToString(next)
        prefs(context).edit().putString(KEY_STATE_JSON, encoded).apply()
    }

    private fun intensityToRadiusDp(intensity: Int): Int {
        val clamped = intensity.coerceIn(0, 100)
        return (4 + (clamped * 60f / 100f)).roundToInt().coerceIn(4, 64)
    }

    private fun radiusDpToIntensity(radiusDp: Int): Int {
        val clamped = radiusDp.coerceIn(4, 64)
        return (((clamped - 4) * 100f) / 60f).roundToInt().coerceIn(0, 100)
    }

    suspend fun applyPreset(context: Context, preset: ZxPresetMode) {
        val appContext = context.applicationContext
        val prefs = PreferenceManager.getInstance(appContext)

        ZxEffectsStorage.updateEdgeGlow(appContext) { current ->
            current.copy(
                enabled = preset.edgeGlowEnabled,
                style = preset.edgeGlowStyle,
                colorMode = preset.edgeGlowColorMode,
                colorPreset = preset.edgeGlowColorPreset,
                customSolidColor = preset.edgeGlowCustomSolidColor ?: current.customSolidColor,
                customGradientColors = preset.edgeGlowCustomGradientColors?.takeIf { it.isNotEmpty() }
                    ?: current.customGradientColors,
                strokeWidthDp = preset.edgeGlowStrokeWidthDp.coerceIn(2f, 12f),
            )
        }

        val targetRadius = intensityToRadiusDp(preset.backgroundBlurIntensity)
        withContext(Dispatchers.Main) {
            if (prefs.glassBlurEnabled.get() != preset.backgroundBlurEnabled) {
                prefs.glassBlurEnabled.set(preset.backgroundBlurEnabled)
            }
            if (prefs.glassBlurRadius.get() != targetRadius) {
                prefs.glassBlurRadius.set(targetRadius)
            }
        }

        ZXMotionPreferences.setEnabled(appContext, preset.expressiveMotionEnabled)
        SmartBatterySaverManager.setEnabled(appContext, preset.smartBatterySaverEnabled)

        val interval = WidgetRefreshInterval.fromKey(preset.widgetRefreshIntervalKey)
        ZxWidgetPreferences.setGlobalRefreshInterval(appContext, interval)
        preset.widgetSurfaceStyleKey?.let { key ->
            val style = ZxWidgetSurfaceStyle.fromKey(key)
            ZxWidgetPreferences.setGlobalSurfaceStyle(appContext, style)
        }
        WidgetUpdateScheduler.sync(appContext)
        WidgetUpdateScheduler.refreshAllWidgetsAsync(appContext)
        ZXNotificationService.syncServiceNeed(appContext)

        update(appContext) { it.copy(activePresetId = preset.id) }
    }

    suspend fun captureCurrentAsCustomPreset(context: Context, name: String): ZxPresetMode? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val appContext = context.applicationContext
        val prefs = PreferenceManager.getInstance(appContext)
        val edgeGlow = ZxEffectsStorage.ensureLoaded(appContext).edgeGlow
        ZXMotionPreferences.ensureLoaded(appContext)
        SmartBatterySaverManager.initialize(appContext)

        val preset = ZxPresetMode(
            id = "custom_${UUID.randomUUID()}",
            name = trimmed,
            isBuiltIn = false,
            edgeGlowEnabled = edgeGlow.enabled,
            edgeGlowStyle = edgeGlow.style,
            edgeGlowColorMode = edgeGlow.colorMode,
            edgeGlowColorPreset = edgeGlow.colorPreset,
            edgeGlowCustomSolidColor = edgeGlow.customSolidColor,
            edgeGlowCustomGradientColors = edgeGlow.customGradientColors,
            edgeGlowStrokeWidthDp = edgeGlow.strokeWidthDp,
            backgroundBlurEnabled = prefs.glassBlurEnabled.get(),
            backgroundBlurIntensity = radiusDpToIntensity(prefs.glassBlurRadius.get()),
            expressiveMotionEnabled = ZXMotionPreferences.expressiveEnabled.value,
            smartBatterySaverEnabled = SmartBatterySaverManager.enabled.value,
            widgetRefreshIntervalKey = ZxWidgetPreferences.getGlobalRefreshInterval(appContext).key,
            widgetSurfaceStyleKey = ZxWidgetPreferences.getGlobalSurfaceStyle(appContext).key,
        )
        return saveCustomPreset(appContext, preset, setActive = true)
    }

    fun saveCustomPreset(
        context: Context,
        preset: ZxPresetMode,
        setActive: Boolean = false,
    ): ZxPresetMode {
        val sanitized = preset.copy(isBuiltIn = false)
        update(context) { current ->
            current.copy(
                activePresetId = if (setActive) sanitized.id else current.activePresetId,
                customPresets = listOf(sanitized) + current.customPresets.filterNot { it.id == sanitized.id },
            )
        }
        return sanitized
    }

    fun deleteCustomPreset(context: Context, presetId: String) {
        update(context) { current ->
            current.copy(
                activePresetId = if (current.activePresetId == presetId) null else current.activePresetId,
                customPresets = current.customPresets.filterNot { it.id == presetId },
            )
        }
    }
}
