package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.content.Context
import androidx.annotation.Keep
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.lawnchair.widget.zxglance.ZxMinimalGlancePrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.zxWidgetSuiteDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zx_widget_suite_prefs",
)

@Keep
data class SmartStackWidgetState(
    val cardIndex: Int = 0,
    val autoContextEnabled: Boolean = true,
    val lastManualSwitchElapsedMs: Long = 0L,
)

@Keep
object ZxWidgetPreferences {
    private val KEY_GLOBAL_REFRESH_INTERVAL = stringPreferencesKey("global_refresh_interval")
    private val KEY_GLOBAL_SURFACE_STYLE = stringPreferencesKey("global_widget_surface_style")
    private val KEY_DEFAULT_PINNED_VAULT_NOTE_ID = stringPreferencesKey("default_pinned_vault_note_id")
    private val KEY_SEARCH_PILL_OPENS_PALETTE = booleanPreferencesKey("search_pill_opens_palette")

    private fun stackCardIndexKey(appWidgetId: Int) = intPreferencesKey("stack_card_index_$appWidgetId")
    private fun stackAutoContextKey(appWidgetId: Int) = booleanPreferencesKey("stack_auto_context_$appWidgetId")
    private fun stackManualTsKey(appWidgetId: Int) = longPreferencesKey("stack_manual_ts_$appWidgetId")
    private fun stackEnabledCardsKey(appWidgetId: Int) = stringPreferencesKey("stack_enabled_cards_$appWidgetId")

    private fun widgetIntervalKey(appWidgetId: Int) =
        stringPreferencesKey("widget_refresh_interval_$appWidgetId")

    private fun widgetSurfaceStyleKey(appWidgetId: Int) =
        stringPreferencesKey("widget_surface_style_$appWidgetId")

    private fun quickNoteKey(appWidgetId: Int) =
        stringPreferencesKey("widget_quick_note_$appWidgetId")

    private fun linkedVaultNoteIdKey(appWidgetId: Int) =
        stringPreferencesKey("widget_quick_note_vault_id_$appWidgetId")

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

    suspend fun setQuickNote(context: Context, appWidgetId: Int, text: String) {
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            prefs[quickNoteKey(appWidgetId)] = text
        }
    }

    suspend fun getLinkedVaultNoteId(context: Context, appWidgetId: Int): String? {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        return prefs[linkedVaultNoteIdKey(appWidgetId)]?.takeIf { it.isNotBlank() }
    }

    suspend fun setLinkedVaultNoteId(context: Context, appWidgetId: Int, noteId: String?) {
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            val key = linkedVaultNoteIdKey(appWidgetId)
            if (noteId.isNullOrBlank()) {
                prefs.remove(key)
            } else {
                prefs[key] = noteId
            }
        }
    }

    suspend fun getDefaultPinnedVaultNoteId(context: Context): String? {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        return prefs[KEY_DEFAULT_PINNED_VAULT_NOTE_ID]?.takeIf { it.isNotBlank() }
    }

    suspend fun setDefaultPinnedVaultNoteId(context: Context, noteId: String?) {
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            if (noteId.isNullOrBlank()) {
                prefs.remove(KEY_DEFAULT_PINNED_VAULT_NOTE_ID)
            } else {
                prefs[KEY_DEFAULT_PINNED_VAULT_NOTE_ID] = noteId
            }
        }
    }

    suspend fun getAllLinkedVaultNoteIds(
        context: Context,
        activeQuickNoteWidgetIds: IntArray,
    ): Set<String> {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        return buildSet {
            for (id in activeQuickNoteWidgetIds) {
                prefs[linkedVaultNoteIdKey(id)]?.takeIf { it.isNotBlank() }?.let(::add)
            }
            if (activeQuickNoteWidgetIds.isEmpty()) {
                prefs[KEY_DEFAULT_PINNED_VAULT_NOTE_ID]?.takeIf { it.isNotBlank() }?.let(::add)
            }
        }
    }

    suspend fun pinVaultNoteToWidgets(
        context: Context,
        noteId: String,
        activeQuickNoteWidgetIds: IntArray,
    ): Boolean {
        var linkedToExistingWidget = false
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            prefs[KEY_DEFAULT_PINNED_VAULT_NOTE_ID] = noteId
            if (activeQuickNoteWidgetIds.isNotEmpty()) {
                val targetId = activeQuickNoteWidgetIds.firstOrNull { id ->
                    prefs[linkedVaultNoteIdKey(id)].isNullOrBlank()
                } ?: activeQuickNoteWidgetIds.first()
                prefs[linkedVaultNoteIdKey(targetId)] = noteId
                linkedToExistingWidget = true
            }
        }
        return linkedToExistingWidget
    }

    suspend fun unpinVaultNoteFromWidgets(
        context: Context,
        noteId: String,
        activeQuickNoteWidgetIds: IntArray,
    ) {
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            if (prefs[KEY_DEFAULT_PINNED_VAULT_NOTE_ID] == noteId) {
                prefs.remove(KEY_DEFAULT_PINNED_VAULT_NOTE_ID)
            }
            for (id in activeQuickNoteWidgetIds) {
                val key = linkedVaultNoteIdKey(id)
                if (prefs[key] == noteId) {
                    prefs.remove(key)
                }
            }
        }
    }

    fun observeSearchPillOpensPalette(context: Context): Flow<Boolean> {
        return context.applicationContext.zxWidgetSuiteDataStore.data.map { prefs ->
            prefs[KEY_SEARCH_PILL_OPENS_PALETTE] ?: false
        }
    }

    suspend fun getSearchPillOpensPalette(context: Context): Boolean {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        return prefs[KEY_SEARCH_PILL_OPENS_PALETTE] ?: false
    }

    suspend fun setSearchPillOpensPalette(context: Context, enabled: Boolean) {
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            prefs[KEY_SEARCH_PILL_OPENS_PALETTE] = enabled
        }
    }

    suspend fun getSmartStackState(context: Context, appWidgetId: Int): SmartStackWidgetState {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        return SmartStackWidgetState(
            cardIndex = prefs[stackCardIndexKey(appWidgetId)] ?: 0,
            autoContextEnabled = prefs[stackAutoContextKey(appWidgetId)] ?: true,
            lastManualSwitchElapsedMs = prefs[stackManualTsKey(appWidgetId)] ?: 0L,
        )
    }

    suspend fun setSmartStackCard(
        context: Context,
        appWidgetId: Int,
        cardIndex: Int,
        manualSwitchElapsedMs: Long,
    ) {
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            prefs[stackCardIndexKey(appWidgetId)] = cardIndex
            prefs[stackManualTsKey(appWidgetId)] = manualSwitchElapsedMs
        }
    }

    suspend fun toggleSmartStackAutoContext(context: Context, appWidgetId: Int): Boolean {
        var nextValue = true
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            val current = prefs[stackAutoContextKey(appWidgetId)] ?: true
            nextValue = !current
            prefs[stackAutoContextKey(appWidgetId)] = nextValue
        }
        return nextValue
    }

    suspend fun getSmartStackEnabledCards(
        context: Context,
        appWidgetId: Int,
    ): List<SmartStackCardType> {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        return SmartStackPolicy.decodeEnabledCards(prefs[stackEnabledCardsKey(appWidgetId)])
    }

    suspend fun setSmartStackEnabledCards(
        context: Context,
        appWidgetId: Int,
        cards: List<SmartStackCardType>,
    ) {
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            prefs[stackEnabledCardsKey(appWidgetId)] = SmartStackPolicy.encodeEnabledCards(cards)
        }
    }

    fun observeGlobalSurfaceStyle(context: Context): Flow<ZxWidgetSurfaceStyle> {
        return context.applicationContext.zxWidgetSuiteDataStore.data.map { prefs ->
            ZxWidgetSurfaceStyle.fromKey(prefs[KEY_GLOBAL_SURFACE_STYLE])
        }
    }

    suspend fun getGlobalSurfaceStyle(context: Context): ZxWidgetSurfaceStyle {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        return ZxWidgetSurfaceStyle.fromKey(prefs[KEY_GLOBAL_SURFACE_STYLE])
    }

    suspend fun setGlobalSurfaceStyle(context: Context, style: ZxWidgetSurfaceStyle) {
        ZxMinimalGlancePrefs.setGlobalSurfaceStyleKey(context, style.key)
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            prefs[KEY_GLOBAL_SURFACE_STYLE] = style.key
        }
    }

    suspend fun getWidgetSurfaceStyleOverride(
        context: Context,
        appWidgetId: Int,
    ): ZxWidgetSurfaceStyle? {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        val raw = prefs[widgetSurfaceStyleKey(appWidgetId)] ?: return null
        return ZxWidgetSurfaceStyle.entries.firstOrNull { it.key == raw }
    }

    suspend fun getEffectiveSurfaceStyle(
        context: Context,
        appWidgetId: Int,
    ): ZxWidgetSurfaceStyle {
        val prefs = context.applicationContext.zxWidgetSuiteDataStore.data.first()
        val rawOverride = prefs[widgetSurfaceStyleKey(appWidgetId)]
        if (rawOverride != null) {
            ZxWidgetSurfaceStyle.entries.firstOrNull { it.key == rawOverride }?.let { return it }
        }
        return ZxWidgetSurfaceStyle.fromKey(prefs[KEY_GLOBAL_SURFACE_STYLE])
    }

    suspend fun setWidgetSurfaceStyleOverride(
        context: Context,
        appWidgetId: Int,
        style: ZxWidgetSurfaceStyle?,
    ) {
        ZxMinimalGlancePrefs.saveSurfaceStyleOverride(context, appWidgetId, style?.key)
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            val key = widgetSurfaceStyleKey(appWidgetId)
            if (style == null) {
                prefs.remove(key)
            } else {
                prefs[key] = style.key
            }
        }
    }

    suspend fun deleteWidgetConfig(context: Context, appWidgetId: Int) {
        ZxMinimalGlancePrefs.deleteConfig(context, appWidgetId)
        context.applicationContext.zxWidgetSuiteDataStore.edit { prefs ->
            prefs.remove(widgetIntervalKey(appWidgetId))
            prefs.remove(widgetSurfaceStyleKey(appWidgetId))
            prefs.remove(quickNoteKey(appWidgetId))
            prefs.remove(linkedVaultNoteIdKey(appWidgetId))
            prefs.remove(stackCardIndexKey(appWidgetId))
            prefs.remove(stackAutoContextKey(appWidgetId))
            prefs.remove(stackManualTsKey(appWidgetId))
            prefs.remove(stackEnabledCardsKey(appWidgetId))
        }
    }
}
