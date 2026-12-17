package com.zzxxzzxxzx.zxlauncher.privacy

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import app.lawnchair.util.kotlinxJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.util.UUID

@Keep
@Serializable
enum class SecurityEventSource {
    HIDDEN_SPACE_PIN,
    HIDDEN_SPACE_BIOMETRIC,
    APP_LOCK,
    PANIC_LOCK,
}

@Keep
@Immutable
@Serializable
data class SecurityLogEntry(
    val id: String,
    val timestampMillis: Long,
    val source: SecurityEventSource,
    val packageName: String? = null,
    val appLabel: String? = null,
    val attemptCount: Int = 1,
    val unread: Boolean = true,
)

@Keep
@Serializable
private data class SecurityLogStoreData(
    val entries: List<SecurityLogEntry> = emptyList(),
)

/**
 * Local-only security audit log recording failed PIN/Biometric unlock attempts and Panic Lock triggers.
 * Stored strictly on-device with zero network transmission and zero background polling.
 */
@Keep
object SecurityLogStorage {

    private const val PREFS_NAME = "zx_security_log_prefs"
    private const val KEY_LOG_JSON = "security_log_json"
    private const val MAX_ENTRIES = 100
    private const val MERGE_WINDOW_MS = 60_000L

    @Volatile
    private var initialized = false

    private val _entries = MutableStateFlow<List<SecurityLogEntry>>(emptyList())
    val entries: StateFlow<List<SecurityLogEntry>> = _entries.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): List<SecurityLogEntry> {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_LOG_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                emptyList()
            } else {
                runCatching {
                    kotlinxJson.decodeFromString<SecurityLogStoreData>(raw).entries
                }.getOrDefault(emptyList())
            }
            _entries.value = parsed
            initialized = true
        }
        return _entries.value
    }

    @Synchronized
    private fun persist(context: Context, next: List<SecurityLogEntry>) {
        val trimmed = next.take(MAX_ENTRIES)
        _entries.value = trimmed
        val encoded = kotlinxJson.encodeToString(SecurityLogStoreData(trimmed))
        prefs(context).edit().putString(KEY_LOG_JSON, encoded).apply()
    }

    fun recordFailedAttempt(
        context: Context,
        source: SecurityEventSource,
        packageName: String? = null,
    ) {
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        val label = packageName?.let { resolveAppLabel(appContext, it) }
        synchronized(this) {
            val current = ensureLoaded(appContext)
            val head = current.firstOrNull()
            // Merge rapid consecutive retries for the same source/package within 60 seconds
            val updated = if (head != null &&
                head.source == source &&
                head.packageName == packageName &&
                (now - head.timestampMillis) <= MERGE_WINDOW_MS
            ) {
                val merged = head.copy(
                    timestampMillis = now,
                    attemptCount = head.attemptCount + 1,
                    unread = true,
                )
                listOf(merged) + current.drop(1)
            } else {
                val entry = SecurityLogEntry(
                    id = UUID.randomUUID().toString(),
                    timestampMillis = now,
                    source = source,
                    packageName = packageName,
                    appLabel = label,
                    attemptCount = 1,
                    unread = true,
                )
                listOf(entry) + current
            }
            persist(appContext, updated)
        }
    }

    fun recordPanicLock(context: Context) {
        val appContext = context.applicationContext
        synchronized(this) {
            val current = ensureLoaded(appContext)
            val entry = SecurityLogEntry(
                id = UUID.randomUUID().toString(),
                timestampMillis = System.currentTimeMillis(),
                source = SecurityEventSource.PANIC_LOCK,
                attemptCount = 1,
                unread = false,
            )
            persist(appContext, listOf(entry) + current)
        }
    }

    fun unreadAlertCount(context: Context): Int {
        return ensureLoaded(context).count { it.unread && it.source != SecurityEventSource.PANIC_LOCK }
    }

    fun markAllRead(context: Context) {
        val appContext = context.applicationContext
        synchronized(this) {
            val current = ensureLoaded(appContext)
            if (current.none { it.unread }) return
            persist(appContext, current.map { if (it.unread) it.copy(unread = false) else it })
        }
    }

    fun clearAll(context: Context) {
        val appContext = context.applicationContext
        synchronized(this) {
            persist(appContext, emptyList())
        }
    }

    private fun resolveAppLabel(context: Context, packageName: String): String? {
        return try {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}
