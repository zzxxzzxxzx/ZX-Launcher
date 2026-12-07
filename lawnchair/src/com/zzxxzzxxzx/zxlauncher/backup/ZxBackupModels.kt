package com.zzxxzzxxzx.zxlauncher.backup

import androidx.annotation.Keep
import app.lawnchair.allapps.tabs.DrawerTab
import app.lawnchair.allapps.tabs.DrawerTabPosition
import com.zzxxzzxxzx.zxlauncher.smartfolder.SmartFolderBackupState
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class ZxDrawerTabsBackup(
    val enabled: Boolean = false,
    val position: String = DrawerTabPosition.TOP.id,
    val tabs: List<DrawerTab> = emptyList(),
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
data class ZxBackupMetadata(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val appVersionName: String = "",
    val appVersionCode: Int = 0,
    val createdAtMillis: Long = 0L,
    val gridColumns: Int = 0,
    val gridRows: Int = 0,
    val drawerTabs: ZxDrawerTabsBackup? = null,
    val appLock: ZxAppLockBackup? = null,
    val smartFolders: SmartFolderBackupState? = null,
) {
    @Keep
    companion object {
        const val CURRENT_FORMAT_VERSION = 1
    }
}
