package com.zzxxzzxxzx.zxlauncher.ui.motion

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight, thread-safe preference store for Material 3 Expressive Motion & Haptics.
 * Defaults to enabled so users get responsive physics and haptics out of the box,
 * while respecting system haptic/animation settings and allowing instant opt-out.
 */
@Keep
object ZXMotionPreferences {

    private const val PREFS_NAME = "zx_motion_haptics_prefs"
    private const val KEY_EXPRESSIVE_ENABLED = "expressive_motion_haptics_enabled"

    @Volatile
    private var initialized = false

    private val _expressiveEnabled = MutableStateFlow(true)
    val expressiveEnabled: StateFlow<Boolean> = _expressiveEnabled.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): Boolean {
        if (!initialized) {
            val saved = runCatching {
                prefs(context).getBoolean(KEY_EXPRESSIVE_ENABLED, true)
            }.getOrDefault(true)
            _expressiveEnabled.value = saved
            initialized = true
        }
        return _expressiveEnabled.value
    }

    @JvmStatic
    fun isEnabled(context: Context): Boolean = ensureLoaded(context)

    @Synchronized
    fun setEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        _expressiveEnabled.value = enabled
        runCatching {
            prefs(context).edit().putBoolean(KEY_EXPRESSIVE_ENABLED, enabled).apply()
        }
    }
}
