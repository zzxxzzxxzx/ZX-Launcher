package com.zzxxzzxxzx.zxlauncher.tools.vault

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Keep
@Immutable
@Serializable
data class ClipboardEntry(
    val id: String,
    val text: String,
    val createdAtMillis: Long,
    val isPinned: Boolean = false,
) {
    val isUrl: Boolean
        get() = text.startsWith("http://", ignoreCase = true) ||
            text.startsWith("https://", ignoreCase = true)
}

@Keep
@Immutable
@Serializable
data class QuickNoteEntry(
    val id: String,
    val content: String,
    val isTodo: Boolean = false,
    val isDone: Boolean = false,
    val createdAtMillis: Long,
)

@Keep
@Immutable
@Serializable
data class PinnedSnippetEntry(
    val id: String,
    val title: String,
    val content: String,
    val requireBiometric: Boolean = false,
    val createdAtMillis: Long,
)

@Keep
@Immutable
@Serializable
data class SmartVaultData(
    val clipboardHistory: List<ClipboardEntry> = emptyList(),
    val quickNotes: List<QuickNoteEntry> = emptyList(),
    val pinnedSnippets: List<PinnedSnippetEntry> = emptyList(),
)
