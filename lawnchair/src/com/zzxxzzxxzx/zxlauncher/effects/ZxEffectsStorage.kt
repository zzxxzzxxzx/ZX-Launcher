package com.zzxxzzxxzx.zxlauncher.effects

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import app.lawnchair.util.kotlinxJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Keep
object ZxEffectsStorage {

    private const val PREFS_NAME = "zx_effects_prefs"
    private const val KEY_STATE_JSON = "effects_state_json"

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(ZxEffectsState())
    val state: StateFlow<ZxEffectsState> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): ZxEffectsState {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_STATE_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                ZxEffectsState()
            } else {
                try {
                    kotlinxJson.decodeFromString<ZxEffectsState>(raw)
                } catch (_: Exception) {
                    ZxEffectsState()
                }
            }
            _state.value = parsed
            initialized = true
        }
        return _state.value
    }

    @Synchronized
    fun update(context: Context, transform: (ZxEffectsState) -> ZxEffectsState) {
        val current = ensureLoaded(context)
        val next = transform(current)
        _state.value = next
        val encoded = kotlinxJson.encodeToString(next)
        prefs(context).edit().putString(KEY_STATE_JSON, encoded).apply()
    }

    fun updateEdgeGlow(context: Context, transform: (EdgeGlowConfig) -> EdgeGlowConfig) {
        update(context) { it.copy(edgeGlow = transform(it.edgeGlow)) }
    }

    fun updateShakeAction(context: Context, transform: (ShakeActionConfig) -> ShakeActionConfig) {
        update(context) { it.copy(shakeAction = transform(it.shakeAction)) }
    }
}
