package com.zzxxzzxxzx.zxlauncher.effects.blur

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import app.lawnchair.util.kotlinxJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight, thread-safe persistence for [UniversalBlurConfig] using SharedPreferences + JSON.
 * Never modifies Room AppDatabase schemas.
 */
@Keep
object UniversalBlurStorage {

    private const val PREFS_NAME = "zx_universal_blur_prefs"
    private const val KEY_CONFIG_JSON = "universal_blur_config_json"

    @Volatile
    private var initialized = false

    private val _config = MutableStateFlow(UniversalBlurConfig())
    val config: StateFlow<UniversalBlurConfig> = _config.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): UniversalBlurConfig {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_CONFIG_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                UniversalBlurConfig()
            } else {
                try {
                    kotlinxJson.decodeFromString<UniversalBlurConfig>(raw).clamped()
                } catch (_: Exception) {
                    UniversalBlurConfig()
                }
            }
            _config.value = parsed
            initialized = true
        }
        return _config.value
    }

    @Synchronized
    fun update(context: Context, transform: (UniversalBlurConfig) -> UniversalBlurConfig) {
        val current = ensureLoaded(context)
        val next = transform(current).clamped()
        _config.value = next
        runCatching {
            val encoded = kotlinxJson.encodeToString(next)
            prefs(context).edit().putString(KEY_CONFIG_JSON, encoded).apply()
        }
    }
}
