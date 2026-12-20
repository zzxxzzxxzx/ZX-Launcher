package com.zzxxzzxxzx.zxlauncher.webapps

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import app.lawnchair.util.kotlinxJson
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Keep
object WebAppRepository {

    private const val PREFS_NAME = "zx_web_apps"
    private const val KEY_SHORTCUTS_JSON = "web_app_shortcuts_json"

    @Volatile
    private var initialized = false

    private val _shortcuts = MutableStateFlow<List<WebAppShortcut>>(emptyList())
    val shortcuts: StateFlow<List<WebAppShortcut>> = _shortcuts.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): List<WebAppShortcut> {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_SHORTCUTS_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                emptyList()
            } else {
                try {
                    kotlinxJson.decodeFromString<List<WebAppShortcut>>(raw)
                } catch (_: Throwable) {
                    emptyList()
                }
            }
            _shortcuts.value = parsed
            initialized = true
        }
        return _shortcuts.value
    }

    @Synchronized
    private fun persist(context: Context, updated: List<WebAppShortcut>): List<WebAppShortcut> {
        _shortcuts.value = updated
        initialized = true
        runCatching {
            val encoded = kotlinxJson.encodeToString(updated)
            prefs(context).edit().putString(KEY_SHORTCUTS_JSON, encoded).apply()
        }
        return updated
    }

    private val EXPLICIT_SCHEME_REGEX = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*:""")

    fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isISOControl() || it == '\n' || it == '\r' }) {
            return ""
        }
        val candidate = if (EXPLICIT_SCHEME_REGEX.containsMatchIn(trimmed)) {
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                return ""
            }
        } else {
            "https://$trimmed"
        }
        val uri = runCatching { android.net.Uri.parse(candidate) }.getOrNull() ?: return ""
        val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT) ?: return ""
        if (scheme != "http" && scheme != "https") return ""
        if (uri.host.isNullOrBlank()) return ""
        return candidate
    }

    fun suggestLabelFromUrl(rawUrl: String): String {
        val normalized = normalizeUrl(rawUrl)
        val host = runCatching { android.net.Uri.parse(normalized).host.orEmpty() }.getOrDefault("")
        val clean = host.removePrefix("www.").removePrefix("m.")
        val primary = clean.substringBefore('.').trim()
        return if (primary.isNotEmpty()) {
            primary.replaceFirstChar { it.uppercase() }
        } else {
            normalized.take(24)
        }
    }

    @Synchronized
    fun upsert(context: Context, shortcut: WebAppShortcut): WebAppShortcut {
        val current = ensureLoaded(context)
        val normalized = shortcut.copy(
            id = shortcut.id.ifBlank { UUID.randomUUID().toString() },
            label = shortcut.label.trim().ifBlank { suggestLabelFromUrl(shortcut.url) },
            url = normalizeUrl(shortcut.url),
        )
        val existingIdx = current.indexOfFirst { it.id == normalized.id }
        val updated = if (existingIdx >= 0) {
            current.toMutableList().apply { set(existingIdx, normalized) }
        } else {
            listOf(normalized) + current
        }
        persist(context, updated)
        return normalized
    }

    @Synchronized
    fun delete(context: Context, id: String) {
        val current = ensureLoaded(context)
        persist(context, current.filterNot { it.id == id })
    }

    @Synchronized
    fun setTabMembership(context: Context, shortcutId: String, tabId: String, included: Boolean) {
        val current = ensureLoaded(context)
        val updated = current.map { item ->
            if (item.id == shortcutId) {
                val nextTabs = if (included) item.drawerTabIds + tabId else item.drawerTabIds - tabId
                item.copy(drawerTabIds = nextTabs)
            } else {
                item
            }
        }
        persist(context, updated)
    }

    fun getById(context: Context, id: String): WebAppShortcut? =
        ensureLoaded(context).firstOrNull { it.id == id }

    fun getForDrawerTab(context: Context, tabId: String): List<WebAppShortcut> =
        ensureLoaded(context).filter { tabId in it.drawerTabIds }
}
