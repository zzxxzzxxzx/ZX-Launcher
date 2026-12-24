package com.zzxxzzxxzx.zxlauncher.palette

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Keep
data class PalettePrefsState(
    val pinnedIds: Set<String> = emptySet(),
    val recentIds: List<String> = emptyList(),
)

@Keep
object QuickCommandPaletteStorage {

    private const val PREFS_NAME = "zx_command_palette_prefs"
    private const val KEY_PINNED = "pinned_command_ids"
    private const val KEY_RECENT = "recent_command_ids"
    private const val MAX_RECENTS = 6

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(PalettePrefsState())
    val state: StateFlow<PalettePrefsState> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): PalettePrefsState {
        if (!initialized) {
            val sp = prefs(context)
            val pinned = sp.getStringSet(KEY_PINNED, emptySet()).orEmpty().toSet()
            val recentRaw = sp.getString(KEY_RECENT, "").orEmpty()
            val recent = if (recentRaw.isBlank()) {
                emptyList()
            } else {
                recentRaw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_RECENTS)
            }
            _state.value = PalettePrefsState(pinnedIds = pinned, recentIds = recent)
            initialized = true
        }
        return _state.value
    }

    @Synchronized
    fun togglePin(context: Context, commandId: String) {
        val current = ensureLoaded(context)
        val updatedPinned = current.pinnedIds.toMutableSet()
        if (!updatedPinned.add(commandId)) {
            updatedPinned.remove(commandId)
        }
        val next = current.copy(pinnedIds = updatedPinned)
        _state.value = next
        prefs(context).edit().putStringSet(KEY_PINNED, updatedPinned).apply()
    }

    @Synchronized
    fun recordRecent(context: Context, commandId: String) {
        val current = ensureLoaded(context)
        val updatedRecent = (listOf(commandId) + current.recentIds.filterNot { it == commandId })
            .take(MAX_RECENTS)
        val next = current.copy(recentIds = updatedRecent)
        _state.value = next
        prefs(context).edit().putString(KEY_RECENT, updatedRecent.joinToString(",")).apply()
    }
}
