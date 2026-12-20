package com.zzxxzzxxzx.zxlauncher.tools.vault

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.widget.Toast
import app.lawnchair.applock.AppLockManager
import app.lawnchair.util.kotlinxJson
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SmartVaultRepository {

    private const val PREFS_NAME = "zx_smart_vault"
    private const val KEY_DATA_JSON = "vault_data_json"
    private const val MAX_CLIPBOARD_ITEMS = 50

    @Volatile
    private var initialized = false

    private val _data = MutableStateFlow(SmartVaultData())
    val data: StateFlow<SmartVaultData> = _data.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context): SmartVaultData {
        if (!initialized) {
            val raw = prefs(context).getString(KEY_DATA_JSON, null)
            val parsed = if (raw.isNullOrBlank()) {
                SmartVaultData()
            } else {
                try {
                    kotlinxJson.decodeFromString<SmartVaultData>(raw)
                } catch (_: Exception) {
                    SmartVaultData()
                }
            }
            _data.value = parsed
            initialized = true
        }
        return _data.value
    }

    @Synchronized
    private fun update(context: Context, transform: (SmartVaultData) -> SmartVaultData) {
        val current = ensureLoaded(context)
        val next = transform(current)
        _data.value = next
        val encoded = kotlinxJson.encodeToString(next)
        prefs(context).edit().putString(KEY_DATA_JSON, encoded).apply()
    }

    private const val MAX_CLIPBOARD_TEXT_LENGTH = 8_192

    @Volatile
    private var lastSensitiveCopiedText: String? = null

    /** Captures the current system clipboard text (if non-blank, non-sensitive, and new) into history. */
    fun captureCurrentClipboard(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        val primaryClip = cm.primaryClip ?: return false
        if (primaryClip.itemCount <= 0) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val isSensitive = primaryClip.description?.extras
                ?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
            if (isSensitive) return false
        }
        val text = primaryClip.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() } ?: return false
        if (text == lastSensitiveCopiedText) return false
        addClipboardText(context, text)
    }.getOrDefault(false)

    fun addClipboardText(context: Context, text: String): Boolean {
        val trimmed = text.trim().take(MAX_CLIPBOARD_TEXT_LENGTH)
        if (trimmed.isEmpty()) return false
        var added = false
        update(context) { current ->
            val existing = current.clipboardHistory.firstOrNull { it.text == trimmed }
            val now = System.currentTimeMillis()
            val updated = if (existing != null) {
                val moved = existing.copy(createdAtMillis = now)
                listOf(moved) + current.clipboardHistory.filterNot { it.id == existing.id }
            } else {
                added = true
                val entry = ClipboardEntry(
                    id = UUID.randomUUID().toString(),
                    text = trimmed,
                    createdAtMillis = now,
                    isPinned = false,
                )
                listOf(entry) + current.clipboardHistory
            }
            val pinned = updated.filter { it.isPinned }
            val unpinned = updated.filterNot { it.isPinned }.take(MAX_CLIPBOARD_ITEMS)
            current.copy(clipboardHistory = pinned + unpinned)
        }
        return added
    }

    fun togglePinClipboard(context: Context, id: String) {
        update(context) { current ->
            val toggled = current.clipboardHistory.map {
                if (it.id == id) it.copy(isPinned = !it.isPinned) else it
            }
            val sorted = toggled.sortedWith(
                compareByDescending<ClipboardEntry> { it.isPinned }
                    .thenByDescending { it.createdAtMillis },
            )
            current.copy(clipboardHistory = sorted)
        }
    }

    fun deleteClipboardEntry(context: Context, id: String) {
        update(context) { current ->
            current.copy(clipboardHistory = current.clipboardHistory.filterNot { it.id == id })
        }
    }

    fun clearUnpinnedClipboard(context: Context) {
        update(context) { current ->
            current.copy(clipboardHistory = current.clipboardHistory.filter { it.isPinned })
        }
    }

    fun getQuickNoteById(context: Context, id: String): QuickNoteEntry? {
        if (id.isBlank()) return null
        return ensureLoaded(context).quickNotes.firstOrNull { it.id == id }
    }

    fun addQuickNote(context: Context, content: String, isTodo: Boolean) {
        addQuickNoteReturning(context, content, isTodo)
    }

    fun addQuickNoteReturning(context: Context, content: String, isTodo: Boolean): QuickNoteEntry? {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return null
        val entry = QuickNoteEntry(
            id = UUID.randomUUID().toString(),
            content = trimmed,
            isTodo = isTodo,
            isDone = false,
            createdAtMillis = System.currentTimeMillis(),
        )
        update(context) { current ->
            current.copy(quickNotes = listOf(entry) + current.quickNotes)
        }
        WidgetUpdateScheduler.refreshQuickNoteWidgetsAsync(context)
        return entry
    }

    fun updateQuickNote(
        context: Context,
        id: String,
        content: String,
        isTodo: Boolean? = null,
    ): QuickNoteEntry? {
        val trimmed = content.trim()
        if (id.isBlank() || trimmed.isEmpty()) return null
        var updatedEntry: QuickNoteEntry? = null
        update(context) { current ->
            current.copy(
                quickNotes = current.quickNotes.map { note ->
                    if (note.id == id) {
                        val nextTodo = isTodo ?: note.isTodo
                        val next = note.copy(
                            content = trimmed,
                            isTodo = nextTodo,
                            isDone = if (nextTodo) note.isDone else false,
                        )
                        updatedEntry = next
                        next
                    } else {
                        note
                    }
                },
            )
        }
        if (updatedEntry != null) {
            WidgetUpdateScheduler.refreshQuickNoteWidgetsAsync(context)
        }
        return updatedEntry
    }

    fun toggleNoteDone(context: Context, id: String) {
        update(context) { current ->
            current.copy(
                quickNotes = current.quickNotes.map {
                    if (it.id == id) it.copy(isDone = !it.isDone) else it
                },
            )
        }
        WidgetUpdateScheduler.refreshQuickNoteWidgetsAsync(context)
    }

    fun deleteQuickNote(context: Context, id: String) {
        update(context) { current ->
            current.copy(quickNotes = current.quickNotes.filterNot { it.id == id })
        }
        WidgetUpdateScheduler.refreshQuickNoteWidgetsAsync(context)
    }

    fun addPinnedSnippet(
        context: Context,
        title: String,
        content: String,
        requireBiometric: Boolean,
    ): PinnedSnippetEntry? {
        val trimmedTitle = title.trim()
        val trimmedContent = content.trim()
        if (trimmedTitle.isEmpty() || trimmedContent.isEmpty()) return null
        val entry = PinnedSnippetEntry(
            id = UUID.randomUUID().toString(),
            title = trimmedTitle,
            content = trimmedContent,
            requireBiometric = requireBiometric,
            createdAtMillis = System.currentTimeMillis(),
        )
        update(context) { current ->
            current.copy(pinnedSnippets = listOf(entry) + current.pinnedSnippets)
        }
        return entry
    }

    fun updatePinnedSnippet(
        context: Context,
        id: String,
        title: String,
        content: String,
        requireBiometric: Boolean,
    ): PinnedSnippetEntry? {
        val trimmedTitle = title.trim()
        val trimmedContent = content.trim()
        if (id.isBlank() || trimmedTitle.isEmpty() || trimmedContent.isEmpty()) return null
        var updated: PinnedSnippetEntry? = null
        update(context) { current ->
            current.copy(
                pinnedSnippets = current.pinnedSnippets.map { existing ->
                    if (existing.id == id) {
                        val next = existing.copy(
                            title = trimmedTitle,
                            content = trimmedContent,
                            requireBiometric = requireBiometric,
                        )
                        updated = next
                        next
                    } else {
                        existing
                    }
                },
            )
        }
        return updated
    }

    fun deletePinnedSnippet(context: Context, id: String) {
        update(context) { current ->
            current.copy(pinnedSnippets = current.pinnedSnippets.filterNot { it.id == id })
        }
    }

    fun copyToClipboard(context: Context, text: String, isSensitive: Boolean = false) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val clip = ClipData.newPlainText(context.getString(R.string.zx_vault_title), text)
            if (isSensitive) {
                lastSensitiveCopiedText = text.trim()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val extras = android.os.PersistableBundle().apply {
                        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                    }
                    clip.description.extras = extras
                }
            }
            cm.setPrimaryClip(clip)
            Toast.makeText(context, R.string.zx_vault_copied_toast, Toast.LENGTH_SHORT).show()
        }
    }

    fun shareText(context: Context, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, context.getString(R.string.zx_vault_share_chooser)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun openUrl(context: Context, url: String) {
        val trimmed = url.trim()
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return
        val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT)
        if ((scheme != "http" && scheme != "https") || uri.host.isNullOrBlank()) return

        val appContext = context.applicationContext
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resolvedPkg = runCatching {
            intent.resolveActivity(appContext.packageManager)?.packageName
        }.getOrNull() ?: return
        AppLockManager.launchWithAppLock(appContext, resolvedPkg) {
            runCatching { appContext.startActivity(intent) }
        }
    }
}
