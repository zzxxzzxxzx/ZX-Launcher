package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.lawnchair.widget.zxglance.ZxMinimalGlancePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

private val Context.zxWidgetSuiteDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zx_widget_suite_prefs",
)

object ZxWidgetPreferences {
    private val KEY_GLOBAL_REFRESH_INTERVAL = stringPreferencesKey("global_refresh_interval")

    private fun widgetIntervalKey(appWidgetId: Int) =
        stringPreferencesKey("widget_refresh_interval_$appWidgetId")

    private fun quickNoteKey(appWidgetId: Int) =
        stringPreferencesKey("widget_quick_note_$appWidgetId")

    // Reuses the existing background opacity system from ZX Minimal Glance (read-only integration)
    fun getBgOpacity(context: Context, appWidgetId: Int): Float {
        return ZxMinimalGlancePrefs.getBgOpacity(context, appWidgetId)
    }

    fun saveBgOpacity(context: Context, appWidgetId: Int, opacity: Float) {
        val showBattery = ZxMinimalGlancePrefs.getShowBattery(context, appWidgetId)
        ZxMinimalGlancePrefs.saveConfig(context, appWidgetId, opacity.coerceIn(0f, 1f), showBattery)
    }

    fun observeGlobalRefreshInterval(context: Context): Flow<WidgetRefreshInterval> {
        return context.applicationContext.zxWidgetSuiteDataStore.data.map { prefs ->
            WidgetRefreshInterval.fromKey(prefs[KEY_GLOBAL_REFRESH_INTERVAL])
        }
    }

    suspend fun getGlobalRefreshInterval(context: Context): WidgetRefreshInterval {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        return WidgetRefreshInterval.fromKey(prefs[KEY_GLOBAL_REFRESH_INTERVAL])
    }

    fun getGlobalRefreshIntervalBlocking(context: Context): WidgetRefreshInterval {
        return runBlocking(Dispatchers.IO) {
            getGlobalRefreshInterval(context)
        }
    }

    suspend fun setGlobalRefreshInterval(context: Context, interval: WidgetRefreshInterval) {
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            prefs[KEY_GLOBAL_REFRESH_INTERVAL] = interval.key
        }
    }

    suspend fun getWidgetRefreshIntervalOverride(
        context: Context,
        appWidgetId: Int,
    ): WidgetRefreshInterval? {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        val raw = prefs[widgetIntervalKey(appWidgetId)] ?: return null
        return WidgetRefreshInterval.entries.firstOrNull { it.key == raw }
    }

    suspend fun getEffectiveRefreshInterval(
        context: Context,
        appWidgetId: Int,
    ): WidgetRefreshInterval {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        val rawOverride = prefs[widgetIntervalKey(appWidgetId)]
        if (rawOverride != null) {
            WidgetRefreshInterval.entries.firstOrNull { it.key == rawOverride }?.let { return it }
        }
        return WidgetRefreshInterval.fromKey(prefs[KEY_GLOBAL_REFRESH_INTERVAL])
    }

    fun getEffectiveRefreshIntervalBlocking(
        context: Context,
        appWidgetId: Int,
    ): WidgetRefreshInterval {
        return runBlocking(Dispatchers.IO) {
            getEffectiveRefreshInterval(context, appWidgetId)
        }
    }

    suspend fun setWidgetRefreshIntervalOverride(
        context: Context,
        appWidgetId: Int,
        interval: WidgetRefreshInterval?,
    ) {
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            val key = widgetIntervalKey(appWidgetId)
            if (interval == null) {
                prefs.remove(key)
            } else {
                prefs[key] = interval.key
            }
        }
    }

    suspend fun getQuickNote(context: Context, appWidgetId: Int): String {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        return prefs[quickNoteKey(appWidgetId)].orEmpty()
    }

    fun getQuickNoteBlocking(context: Context, appWidgetId: Int): String {
        return runBlocking(Dispatchers.IO) {
            getQuickNote(context, appWidgetId)
        }
    }

    suspend fun setQuickNote(context: Context, appWidgetId: Int, text: String) {
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            prefs[quickNoteKey(appWidgetId)] = text
        }
    }

    fun deleteWidgetConfigBlocking(context: Context, appWidgetId: Int) {
        ZxMinimalGlancePrefs.deleteConfig(context, appWidgetId)
        runBlocking(Dispatchers.IO) {
            context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
                prefs.remove(widgetIntervalKey(appWidgetId))
                prefs.remove(quickNoteKey(appWidgetId))
            }
        }
    }
}
