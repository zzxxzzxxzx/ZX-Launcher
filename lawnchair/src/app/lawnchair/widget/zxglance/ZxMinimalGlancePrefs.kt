package app.lawnchair.widget.zxglance

import android.content.Context
import androidx.core.content.edit

object ZxMinimalGlancePrefs {
    private const val PREFS_NAME = "zx_minimal_glance_prefs"
    private const val KEY_BG_OPACITY_PREFIX = "bg_opacity_"
    private const val KEY_SHOW_BATTERY_PREFIX = "show_battery_"
    private const val KEY_SURFACE_STYLE_PREFIX = "surface_style_"
    private const val KEY_GLOBAL_SURFACE_STYLE = "global_surface_style"

    const val DEFAULT_BG_OPACITY = 0.85f
    const val DEFAULT_SHOW_BATTERY = true

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getBgOpacity(context: Context, appWidgetId: Int): Float {
        return prefs(context)
            .getFloat("$KEY_BG_OPACITY_PREFIX$appWidgetId", DEFAULT_BG_OPACITY)
            .coerceIn(0f, 1f)
    }

    fun getShowBattery(context: Context, appWidgetId: Int): Boolean {
        return prefs(context).getBoolean("$KEY_SHOW_BATTERY_PREFIX$appWidgetId", DEFAULT_SHOW_BATTERY)
    }

    fun getSurfaceStyleOverrideKey(context: Context, appWidgetId: Int): String? {
        return prefs(context).getString("$KEY_SURFACE_STYLE_PREFIX$appWidgetId", null)
            ?.takeIf { it.isNotBlank() }
    }

    fun getGlobalSurfaceStyleKey(context: Context): String? {
        return prefs(context).getString(KEY_GLOBAL_SURFACE_STYLE, null)
            ?.takeIf { it.isNotBlank() }
    }

    fun getEffectiveSurfaceStyleKey(context: Context, appWidgetId: Int): String? {
        return getSurfaceStyleOverrideKey(context, appWidgetId) ?: getGlobalSurfaceStyleKey(context)
    }

    fun setGlobalSurfaceStyleKey(context: Context, styleKey: String) {
        prefs(context).edit {
            putString(KEY_GLOBAL_SURFACE_STYLE, styleKey)
        }
    }

    fun saveSurfaceStyleOverride(context: Context, appWidgetId: Int, styleKey: String?) {
        prefs(context).edit {
            val key = "$KEY_SURFACE_STYLE_PREFIX$appWidgetId"
            if (styleKey.isNullOrBlank()) {
                remove(key)
            } else {
                putString(key, styleKey)
            }
        }
    }

    fun saveConfig(
        context: Context,
        appWidgetId: Int,
        bgOpacity: Float,
        showBattery: Boolean,
        surfaceStyleKey: String? = getSurfaceStyleOverrideKey(context, appWidgetId),
    ) {
        prefs(context).edit {
            putFloat("$KEY_BG_OPACITY_PREFIX$appWidgetId", bgOpacity.coerceIn(0f, 1f))
            putBoolean("$KEY_SHOW_BATTERY_PREFIX$appWidgetId", showBattery)
            val styleKey = "$KEY_SURFACE_STYLE_PREFIX$appWidgetId"
            if (surfaceStyleKey.isNullOrBlank()) {
                remove(styleKey)
            } else {
                putString(styleKey, surfaceStyleKey)
            }
        }
    }

    fun deleteConfig(context: Context, appWidgetId: Int) {
        prefs(context).edit {
            remove("$KEY_BG_OPACITY_PREFIX$appWidgetId")
            remove("$KEY_SHOW_BATTERY_PREFIX$appWidgetId")
            remove("$KEY_SURFACE_STYLE_PREFIX$appWidgetId")
        }
    }
}
