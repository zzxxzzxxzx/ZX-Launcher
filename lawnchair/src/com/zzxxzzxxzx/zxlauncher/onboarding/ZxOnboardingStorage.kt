package com.zzxxzzxxzx.zxlauncher.onboarding

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep

@Keep
object ZxOnboardingStorage {

    private const val PREFS_NAME = "zx_onboarding_prefs"
    private const val KEY_COMPLETED = "onboarding_completed"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isCompleted(context: Context): Boolean =
        runCatching { prefs(context).getBoolean(KEY_COMPLETED, false) }.getOrDefault(true)

    fun markCompleted(context: Context) {
        runCatching {
            prefs(context).edit().putBoolean(KEY_COMPLETED, true).apply()
        }
    }

    /**
     * Returns true ONLY for genuinely fresh installs that have never completed onboarding
     * and have no pre-existing ZX Launcher custom configuration stores.
     */
    fun shouldAutoShowOnStartup(context: Context): Boolean {
        val appContext = context.applicationContext
        if (isCompleted(appContext)) return false

        val hasExistingConfig = listOf(
            "zx_effects_prefs",
            "zx_preset_modes",
            "zx_app_wellbeing",
        ).any { name ->
            runCatching {
                appContext.getSharedPreferences(name, Context.MODE_PRIVATE).all.isNotEmpty()
            }.getOrDefault(false)
        }
        if (hasExistingConfig) {
            markCompleted(appContext)
            return false
        }
        return true
    }
}
