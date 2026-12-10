package com.zzxxzzxxzx.zxlauncher.media_notify

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class VaultCaptureReason {
    LOCKED_APP,
    FOCUS_MODE,
    PROTECTED_APP,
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
    val notificationVaultEnabled: Boolean = false,
    val quietModeAutoSilence: Boolean = false,
    val protectedNotificationPackages: Set<String> = emptySet(),
)

@Keep
@Serializable
data class MediaNotifyPersistedState(
    val settings: MediaNotifySettings = MediaNotifySettings(),
    val entries: List<NotificationVaultEntry> = emptyList(),
)
