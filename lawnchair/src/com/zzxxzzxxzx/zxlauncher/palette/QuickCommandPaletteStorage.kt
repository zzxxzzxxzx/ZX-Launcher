package com.zzxxzzxxzx.zxlauncher.palette

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import app.lawnchair.util.kotlinxJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Keep
@Immutable
@Serializable
data class PaletteAlias(
    val id: String,
    val trigger: String,
    val commandQuery: String,
    val label: String = "",
)

@Keep
data class PalettePrefsState(
    val pinnedIds: Set<String> = emptySet(),
    val recentIds: List<String> = emptyList(),
    val aliases: List<PaletteAlias> = emptyList(),
)

@Keep
object QuickCommandPaletteStorage {

    private const val PREFS_NAME = "zx_command_palette_prefs"
    private const val KEY_PINNED = "pinned_command_ids"
    private const val KEY_RECENT = "recent_command_ids"
    private const val KEY_ALIASES_JSON = "custom_aliases_json"
    private const val MAX_RECENTS = 6
    private const val MAX_ALIASES = 24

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
            val aliasesRaw = sp.getString(KEY_ALIASES_JSON, null)
            val aliases = if (aliasesRaw.isNullOrBlank()) {
                emptyList()
            } else {
                runCatching {
                    kotlinxJson.decodeFromString<List<PaletteAlias>>(aliasesRaw)
                }.getOrDefault(emptyList())
            }
            _state.value = PalettePrefsState(
                pinnedIds = pinned,
                recentIds = recent,
                aliases = aliases,
            )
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

    @Synchronized
    fun upsertAlias(context: Context, alias: PaletteAlias) {
        val current = ensureLoaded(context)
        val cleanTrigger = alias.trigger.trim()
        val cleanQuery = alias.commandQuery.trim()
        if (cleanTrigger.isEmpty() || cleanQuery.isEmpty()) return
        val sanitized = alias.copy(
            trigger = cleanTrigger,
            commandQuery = cleanQuery,
            label = alias.label.trim(),
        )
        val updated = (current.aliases.filterNot {
            it.id == sanitized.id || it.trigger.equals(cleanTrigger, ignoreCase = true)
        } + sanitized).take(MAX_ALIASES)
        _state.value = current.copy(aliases = updated)
        runCatching {
            prefs(context).edit()
                .putString(KEY_ALIASES_JSON, kotlinxJson.encodeToString(updated))
                .apply()
        }
    }

    @Synchronized
    fun deleteAlias(context: Context, aliasId: String) {
        val current = ensureLoaded(context)
        val updated = current.aliases.filterNot { it.id == aliasId }
        _state.value = current.copy(aliases = updated)
        runCatching {
            prefs(context).edit()
                .putString(KEY_ALIASES_JSON, kotlinxJson.encodeToString(updated))
                .apply()
        }
    }
}
