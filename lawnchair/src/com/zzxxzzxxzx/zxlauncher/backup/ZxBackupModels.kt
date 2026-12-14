package com.zzxxzzxxzx.zxlauncher.backup

import androidx.annotation.Keep
import app.lawnchair.allapps.tabs.DrawerTab
import app.lawnchair.allapps.tabs.DrawerTabPosition
import com.zzxxzzxxzx.zxlauncher.tabs.DrawerTabNewAppBehavior
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class ZxDrawerTabsBackup(
    val enabled: Boolean = false,
    val position: String = DrawerTabPosition.TOP.id,
    val tabs: List<DrawerTab> = emptyList(),
    val newAppBehavior: String = DrawerTabNewAppBehavior.UNCATEGORIZED_QUEUE.id,
    val skippedUncategorizedPackages: List<String> = emptyList(),
) {
    @Keep
    companion object
}

@Keep
@Serializable
data class ZxAppLockBackup(
    val lockedPackages: List<String> = emptyList(),
    val timeoutMs: Long = 0L,
    val hideFromSearch: Boolean = false,
    val hideNotifications: Boolean = false,
) {
    @Keep
    companion object
}

@Keep
@Serializable
data class ZxBackgroundBlurBackup(
    val enabled: Boolean = true,
    val intensity: Int = 100,
) {
    @Keep
    companion object
}

@Keep
@Serializable
data class ZxBackupMetadata(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val appVersionName: String = "",
    val appVersionCode: Int = 0,
    val createdAtMillis: Long = 0L,
    val gridColumns: Int = 0,
    val gridRows: Int = 0,
    val drawerTabs: ZxDrawerTabsBackup? = null,
    val appLock: ZxAppLockBackup? = null,
    val backgroundBlur: ZxBackgroundBlurBackup? = null,
) {
    @Keep
    companion object {
        const val CURRENT_FORMAT_VERSION = 1
    }
}
