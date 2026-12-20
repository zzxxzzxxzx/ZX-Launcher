package com.zzxxzzxxzx.zxlauncher.backup

import android.content.Context
import androidx.annotation.Keep
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Keep
object AutoBackupStorage {

    private const val PREFS_NAME = "zx_auto_backup_prefs"
    private const val KEY_CONFIG = "auto_backup_config_v1"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _state = MutableStateFlow(AutoBackupConfig())
    val state: StateFlow<AutoBackupConfig> = _state.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context): AutoBackupConfig {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val raw = prefs.getString(KEY_CONFIG, null)
                    val parsed = if (raw.isNullOrBlank()) {
                        AutoBackupConfig()
                    } else {
                        runCatching { json.decodeFromString<AutoBackupConfig>(raw) }
                            .getOrDefault(AutoBackupConfig())
                    }
                    _state.value = parsed
                    loaded = true
                }
            }
        }
        return _state.value
    }

    fun update(context: Context, transform: (AutoBackupConfig) -> AutoBackupConfig): AutoBackupConfig {
        val current = ensureLoaded(context)
        val updated = transform(current)
        _state.value = updated
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_CONFIG, json.encodeToString(updated))
        }
        return updated
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        update(context) { it.copy(enabled = enabled) }
        AutoBackupScheduler.sync(context)
    }

    fun setFrequency(context: Context, frequency: AutoBackupFrequency) {
        val updated = update(context) { it.copy(frequency = frequency) }
        if (updated.enabled) {
            AutoBackupScheduler.reschedule(context, frequency)
        }
    }

    fun recordResult(
        context: Context,
        success: Boolean,
        fileName: String,
        timestampMillis: Long = System.currentTimeMillis(),
        errorMessage: String = "",
    ) {
        update(context) {
            it.copy(
                lastBackupMillis = if (success) timestampMillis else it.lastBackupMillis,
                lastBackupFileName = if (success) fileName else it.lastBackupFileName,
                lastBackupSuccess = success,
                lastBackupError = if (success) "" else errorMessage,
            )
        }
    }
}
