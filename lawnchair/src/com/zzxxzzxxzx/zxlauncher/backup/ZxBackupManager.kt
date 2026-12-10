package com.zzxxzzxxzx.zxlauncher.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import app.lawnchair.allapps.tabs.DrawerTabPosition
import app.lawnchair.backup.LawnchairBackup
import app.lawnchair.preferences2.PreferenceManager2
import com.android.launcher3.BuildConfig
import com.android.launcher3.LauncherAppState
import com.zzxxzzxxzx.zxlauncher.dock.DockStylePreferences
import java.io.InputStream
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object ZxBackupManager {

    const val METADATA_FILE_NAME = "zx_metadata.json"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    suspend fun captureMetadata(
        context: Context,
        includeDrawerTabs: Boolean,
        includeAppLock: Boolean,
    ): ZxBackupMetadata {
        val prefs2 = PreferenceManager2.getInstance(context)
        val idp = LauncherAppState.getIDP(context)

        val drawerTabsBackup = if (includeDrawerTabs) {
            ZxDrawerTabsBackup(
                enabled = prefs2.appDrawerTabsEnabled.get().first(),
                position = prefs2.appDrawerTabPosition.get().first().id,
                tabs = prefs2.appDrawerTabs.get().first(),
            )
        } else {
            null
        }

        val appLockBackup = if (includeAppLock) {
            ZxAppLockBackup(
                lockedPackages = prefs2.lockedApps.get().first().sorted(),
                timeoutMs = prefs2.appLockTimeoutMs.get().first(),
                hideFromSearch = prefs2.appLockHideFromSearch.get().first(),
                hideNotifications = prefs2.appLockHideNotifications.get().first(),
            )
        } else {
            null
        }

        val dockStyleBackup = runCatching {
            DockStylePreferences.exportBackupPayload(context)
        }.getOrNull()

        return ZxBackupMetadata(
            formatVersion = ZxBackupMetadata.CURRENT_FORMAT_VERSION,
            appVersionName = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE,
            createdAtMillis = System.currentTimeMillis(),
            gridColumns = idp.numColumns,
            gridRows = idp.numRows,
            drawerTabs = drawerTabsBackup,
            appLock = appLockBackup,
            dockStyle = dockStyleBackup,
        )
    }

    fun encodeMetadata(metadata: ZxBackupMetadata): ByteArray {
        return json.encodeToString(metadata).toByteArray(Charsets.UTF_8)
    }

    fun decodeMetadata(inputStream: InputStream): ZxBackupMetadata? {
        return runCatching {
            val content = inputStream.readBytes().toString(Charsets.UTF_8)
            json.decodeFromString<ZxBackupMetadata>(content)
        }.getOrNull()
    }

    suspend fun restoreExtrasToPreferences(
        context: Context,
        metadata: ZxBackupMetadata,
        restoreDrawerTabs: Boolean,
        restoreAppLock: Boolean,
    ) {
        val prefs2 = PreferenceManager2.getInstance(context)

        if (restoreDrawerTabs) {
            metadata.drawerTabs?.let { tabsData ->
                prefs2.appDrawerTabsEnabled.set(tabsData.enabled)
                prefs2.appDrawerTabPosition.set(DrawerTabPosition.fromId(tabsData.position))
                prefs2.appDrawerTabs.set(tabsData.tabs)
            }
        }

        if (restoreAppLock) {
            metadata.appLock?.let { lockData ->
                prefs2.lockedApps.set(lockData.lockedPackages.toSet())
                prefs2.appLockTimeoutMs.set(lockData.timeoutMs)
                prefs2.appLockHideFromSearch.set(lockData.hideFromSearch)
                prefs2.appLockHideNotifications.set(lockData.hideNotifications)
            }
        }

        metadata.dockStyle?.let { dockPayload ->
            runCatching {
                DockStylePreferences.importBackupPayload(context, dockPayload)
            }
        }
    }

    fun resolveDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    fun isBackupUri(context: Context, uri: Uri): Boolean {
        val displayName = resolveDisplayName(context, uri)
        if (LawnchairBackup.isBackupFileName(displayName)) return true
        val fallbackName = uri.lastPathSegment?.substringAfterLast('/')
        return LawnchairBackup.isBackupFileName(fallbackName)
    }
}
