package com.zzxxzzxxzx.zxlauncher.media_notify

import android.content.Context
import android.content.SharedPreferences
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.util.kotlinxJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Thread-safe storage for Notification Vault entries (capped at 100 latest items)
 * and Media / Notification feature settings.
 */
object MediaNotifyStorage {

    private const val PREFS_NAME = "zx_media_notify_prefs"
    private const val KEY_STATE_JSON = "media_notify_state_json"
    const val MAX_VAULT_ENTRIES = 100
    private const val DUPLICATE_WINDOW_MS = 2_000L

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(MediaNotifyPersistedState())
    val state: StateFlow<MediaNotifyPersistedState> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): MediaNotifyPersistedState {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_STATE_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                MediaNotifyPersistedState()
            } else {
                try {
                    kotlinxJson.decodeFromString<MediaNotifyPersistedState>(raw)
                } catch (_: Exception) {
                    MediaNotifyPersistedState()
                }
            }
            _state.value = parsed.copy(entries = parsed.entries.take(MAX_VAULT_ENTRIES))
            initialized = true
        }
        return _state.value
    }

    @Synchronized
    private fun update(
        context: Context,
        transform: (MediaNotifyPersistedState) -> MediaNotifyPersistedState,
    ) {
        val current = ensureLoaded(context)
        val next = transform(current)
        _state.value = next
        val encoded = kotlinxJson.encodeToString(next)
        prefs(context).edit().putString(KEY_STATE_JSON, encoded).apply()
    }

    fun updateSettings(
        context: Context,
        transform: (MediaNotifySettings) -> MediaNotifySettings,
    ) {
        update(context) { current ->
            current.copy(settings = transform(current.settings))
        }
    }

    fun recordNotification(
        context: Context,
        packageName: String,
        appLabel: String,
        title: String,
        text: String,
        postedAtMillis: Long,
        reason: VaultCaptureReason,
    ) {
        val cleanTitle = title.trim()
        val cleanText = text.trim()
        if (cleanTitle.isEmpty() && cleanText.isEmpty()) return

        update(context) { current ->
            val recentDuplicate = current.entries.firstOrNull { existing ->
                existing.packageName == packageName &&
                    existing.title == cleanTitle &&
                    existing.text == cleanText &&
                    kotlin.math.abs(postedAtMillis - existing.postedAtMillis) <= DUPLICATE_WINDOW_MS
            }
            if (recentDuplicate != null) {
                return@update current
            }

            val entry = NotificationVaultEntry(
                id = UUID.randomUUID().toString(),
                packageName = packageName,
                appLabel = appLabel.ifBlank { packageName },
                title = cleanTitle,
                text = cleanText,
                postedAtMillis = postedAtMillis,
                reason = reason,
            )
            val updatedList = (listOf(entry) + current.entries).take(MAX_VAULT_ENTRIES)
            current.copy(entries = updatedList)
        }
    }

    fun deleteEntry(context: Context, entryId: String) {
        update(context) { current ->
            current.copy(entries = current.entries.filterNot { it.id == entryId })
        }
    }

    fun deleteAppEntries(context: Context, packageName: String) {
        update(context) { current ->
            current.copy(entries = current.entries.filterNot { it.packageName == packageName })
        }
    }

    fun clearAllEntries(context: Context) {
        update(context) { current ->
            current.copy(entries = emptyList())
        }
    }

    fun toggleProtectedNotificationPackage(context: Context, packageName: String, enabled: Boolean) {
        updateSettings(context) { current ->
            val nextSet = current.protectedNotificationPackages.toMutableSet()
            if (enabled) {
                nextSet.add(packageName)
            } else {
                nextSet.remove(packageName)
            }
            if (enabled) {
                current.copy(
                    notificationVaultEnabled = true,
                    quietModeAutoSilence = true,
                    protectedNotificationPackages = nextSet,
                )
            } else {
                current.copy(protectedNotificationPackages = nextSet)
            }
        }
        if (enabled) {
            ZXNotificationService.syncComponentState(context, true)
        }
    }

    /**
     * Returns true when Biometric App Lock has at least one locked app configured
     * or Protected Apps has notification-archived apps configured,
     * requiring biometric authentication before opening Notification Vault.
     */
    fun requiresBiometricForVault(context: Context): Boolean {
        return try {
            val prefs2 = PreferenceManager2.getInstance(context.applicationContext)
            if (prefs2.lockedApps.firstCached(prefs2).isNotEmpty()) return true
            ensureLoaded(context).settings.protectedNotificationPackages.isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }
}
