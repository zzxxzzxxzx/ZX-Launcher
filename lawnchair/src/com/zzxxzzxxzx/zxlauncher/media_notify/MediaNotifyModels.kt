package com.zzxxzzxxzx.zxlauncher.media_notify

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class VaultCaptureReason {
    LOCKED_APP,
    FOCUS_MODE,
    PROTECTED_APP,
    DIGEST_BATCH,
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
    val digestEnabled: Boolean = false,
    val digestScheduleMinutes: List<Int> = listOf(12 * 60, 18 * 60),
    val digestPackages: Set<String> = emptySet(),
    val lastDigestDeliveredAtMillis: Long = 0L,
)

@Keep
@Serializable
data class MediaNotifyPersistedState(
    val settings: MediaNotifySettings = MediaNotifySettings(),
    val entries: List<NotificationVaultEntry> = emptyList(),
)
