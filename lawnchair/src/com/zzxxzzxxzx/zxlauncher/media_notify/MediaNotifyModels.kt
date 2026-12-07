package com.zzxxzzxxzx.zxlauncher.media_notify

import android.graphics.Bitmap
import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class VaultCaptureReason {
    LOCKED_APP,
    FOCUS_MODE,
}

@Keep
@Serializable
data class NotificationVaultEntry(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postedAtMillis: Long,
    val reason: VaultCaptureReason,
)

@Keep
@Serializable
data class MediaNotifySettings(
    val notificationVaultEnabled: Boolean = true,
    val quietModeAutoSilence: Boolean = false,
    val nowPlayingPillEnabled: Boolean = true,
    val showPillOnHome: Boolean = true,
    val showPillInSmartVault: Boolean = true,
)

@Keep
@Serializable
data class MediaNotifyPersistedState(
    val settings: MediaNotifySettings = MediaNotifySettings(),
    val entries: List<NotificationVaultEntry> = emptyList(),
)

/**
 * In-memory snapshot of the currently active media session.
 * Held only in memory (not serialized) because it contains a scaled album art Bitmap.
 */
@Keep
data class NowPlayingState(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String,
    val albumArt: Bitmap?,
    val isPlaying: Boolean,
)
