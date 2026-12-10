package com.zzxxzzxxzx.zxlauncher.dock

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.annotation.Keep
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.lawnchair.applock.AppLockManager
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val DATASTORE_NAME = "zx_dock_style_prefs"

private val Context.zxDockStyleDataStore: DataStore<Preferences> by preferencesDataStore(
    name = DATASTORE_NAME,
)

@Keep
data class ResolvedDockShortcut(
    val item: DockShortcutItem,
    val label: String,
    val icon: Drawable?,
    val componentName: ComponentName?,
    val userHandle: UserHandle,
)

@Keep
data class LaunchableDockAppOption(
    val componentName: ComponentName,
    val intentUri: String,
    val userSerialNumber: Long,
    val label: String,
    val icon: Drawable?,
    val isWorkProfile: Boolean,
)

/**
 * DataStore-backed preferences and JSON storage for ZX Launcher's Floating Dock & Multi-Page Dock.
 * Page 1 binds directly to Launcher's native Hotseat; Pages 2 & 3 are stored here independently.
 */
@Keep
object DockStylePreferences {

    const val DATASTORE_FILE_NAME = "$DATASTORE_NAME.preferences_pb"

    private val KEY_DOCK_MODE = stringPreferencesKey("dock_style_mode")
    private val KEY_DOCK_PAGE_COUNT = intPreferencesKey("dock_page_count")
    private val KEY_DOCK_BG_OPACITY = floatPreferencesKey("dock_bg_opacity")
    private val KEY_DOCK_CORNER_RADIUS_DP = floatPreferencesKey("dock_corner_radius_dp")
    private val KEY_EXTRA_PAGES_JSON = stringPreferencesKey("dock_extra_pages_json")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun observeConfig(context: Context): Flow<DockStyleConfig> {
        return context.applicationContext.zxDockStyleDataStore.data.map { prefs ->
            readConfigFromPrefs(prefs)
        }
    }

    fun observeExtraPages(context: Context): Flow<DockExtraPagesState> {
        return context.applicationContext.zxDockStyleDataStore.data.map { prefs ->
            readExtraPagesFromPrefs(prefs)
        }
    }

    suspend fun getConfig(context: Context): DockStyleConfig {
        val prefs = context.applicationContext.zxDockStyleDataStore.data.first()
        return readConfigFromPrefs(prefs)
    }

    suspend fun getExtraPages(context: Context): DockExtraPagesState {
        val prefs = context.applicationContext.zxDockStyleDataStore.data.first()
        return readExtraPagesFromPrefs(prefs)
    }

    suspend fun setMode(context: Context, mode: DockStyleMode) {
        context.applicationContext.zxDockStyleDataStore.edit { prefs ->
            prefs[KEY_DOCK_MODE] = mode.id
        }
    }

    suspend fun setPageCount(context: Context, pageCount: Int) {
        val safe = pageCount.coerceIn(DockStyleConfig.MIN_PAGE_COUNT, DockStyleConfig.MAX_PAGE_COUNT)
        context.applicationContext.zxDockStyleDataStore.edit { prefs ->
            prefs[KEY_DOCK_PAGE_COUNT] = safe
        }
    }

    suspend fun setBackgroundOpacity(context: Context, opacity: Float) {
        val safe = opacity.coerceIn(DockStyleConfig.MIN_BG_OPACITY, DockStyleConfig.MAX_BG_OPACITY)
        context.applicationContext.zxDockStyleDataStore.edit { prefs ->
            prefs[KEY_DOCK_BG_OPACITY] = safe
        }
    }

    suspend fun setCornerRadiusDp(context: Context, radiusDp: Float) {
        val safe = radiusDp.coerceIn(DockStyleConfig.MIN_CORNER_RADIUS_DP, DockStyleConfig.MAX_CORNER_RADIUS_DP)
        context.applicationContext.zxDockStyleDataStore.edit { prefs ->
            prefs[KEY_DOCK_CORNER_RADIUS_DP] = safe
        }
    }

    suspend fun addShortcut(
        context: Context,
        pageIndex: Int,
        option: LaunchableDockAppOption,
        maxSlots: Int = DockStyleConfig.MAX_ITEMS_PER_EXTRA_PAGE,
    ): Boolean {
        if (pageIndex != 1 && pageIndex != 2) return false
        var added = false
        context.applicationContext.zxDockStyleDataStore.edit { prefs ->
            val current = readExtraPagesFromPrefs(prefs)
            val targetList = current.itemsForPage(pageIndex).toMutableList()
            val flattened = option.componentName.flattenToShortString()
            val alreadyExists = targetList.any {
                it.componentName == flattened && it.userSerialNumber == option.userSerialNumber
            }
            if (!alreadyExists && targetList.size < maxSlots.coerceIn(1, DockStyleConfig.MAX_ITEMS_PER_EXTRA_PAGE)) {
                targetList.add(
                    DockShortcutItem(
                        id = UUID.randomUUID().toString(),
                        componentName = flattened,
                        intentUri = option.intentUri,
                        userSerialNumber = option.userSerialNumber,
                        label = option.label,
                    ),
                )
                val updated = if (pageIndex == 1) {
                    current.copy(page2 = targetList)
                } else {
                    current.copy(page3 = targetList)
                }
                prefs[KEY_EXTRA_PAGES_JSON] = json.encodeToString(updated)
                added = true
            }
        }
        return added
    }

    suspend fun removeShortcut(context: Context, pageIndex: Int, shortcutId: String) {
        if (pageIndex != 1 && pageIndex != 2) return
        context.applicationContext.zxDockStyleDataStore.edit { prefs ->
            val current = readExtraPagesFromPrefs(prefs)
            val targetList = current.itemsForPage(pageIndex).filterNot { it.id == shortcutId }
            val updated = if (pageIndex == 1) {
                current.copy(page2 = targetList)
            } else {
                current.copy(page3 = targetList)
            }
            prefs[KEY_EXTRA_PAGES_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun replaceShortcut(
        context: Context,
        pageIndex: Int,
        shortcutId: String,
        option: LaunchableDockAppOption,
    ): Boolean {
        if (pageIndex != 1 && pageIndex != 2) return false
        var replaced = false
        context.applicationContext.zxDockStyleDataStore.edit { prefs ->
            val current = readExtraPagesFromPrefs(prefs)
            val list = current.itemsForPage(pageIndex).toMutableList()
            val idx = list.indexOfFirst { it.id == shortcutId }
            if (idx !in list.indices) return@edit
            val flattened = option.componentName.flattenToShortString()
            val duplicateElsewhere = list.withIndex().any { (i, item) ->
                i != idx && item.componentName == flattened && item.userSerialNumber == option.userSerialNumber
            }
            if (duplicateElsewhere) return@edit
            list[idx] = DockShortcutItem(
                id = shortcutId,
                componentName = flattened,
                intentUri = option.intentUri,
                userSerialNumber = option.userSerialNumber,
                label = option.label,
            )
            val updated = if (pageIndex == 1) {
                current.copy(page2 = list)
            } else {
                current.copy(page3 = list)
            }
            prefs[KEY_EXTRA_PAGES_JSON] = json.encodeToString(updated)
            replaced = true
        }
        return replaced
    }

    suspend fun swapShortcutsById(
        context: Context,
        pageIndex: Int,
        firstId: String,
        secondId: String,
    ) {
        if (pageIndex != 1 && pageIndex != 2 || firstId == secondId) return
        context.applicationContext.zxDockStyleDataStore.edit { prefs ->
            val current = readExtraPagesFromPrefs(prefs)
            val list = current.itemsForPage(pageIndex).toMutableList()
            val fromIndex = list.indexOfFirst { it.id == firstId }
            val toIndex = list.indexOfFirst { it.id == secondId }
            if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
                return@edit
            }
            val tmp = list[fromIndex]
            list[fromIndex] = list[toIndex]
            list[toIndex] = tmp
            val updated = if (pageIndex == 1) {
                current.copy(page2 = list)
            } else {
                current.copy(page3 = list)
            }
            prefs[KEY_EXTRA_PAGES_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun swapShortcuts(context: Context, pageIndex: Int, fromIndex: Int, toIndex: Int) {
        if (pageIndex != 1 && pageIndex != 2) return
        context.applicationContext.zxDockStyleDataStore.edit { prefs ->
            val current = readExtraPagesFromPrefs(prefs)
            val list = current.itemsForPage(pageIndex).toMutableList()
            if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
                return@edit
            }
            val tmp = list[fromIndex]
            list[fromIndex] = list[toIndex]
            list[toIndex] = tmp
            val updated = if (pageIndex == 1) {
                current.copy(page2 = list)
            } else {
                current.copy(page3 = list)
            }
            prefs[KEY_EXTRA_PAGES_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun exportBackupPayload(context: Context): DockBackupPayload {
        val prefs = context.applicationContext.zxDockStyleDataStore.data.first()
        return DockBackupPayload(
            config = readConfigFromPrefs(prefs),
            extraPages = readExtraPagesFromPrefs(prefs),
        )
    }

    suspend fun importBackupPayload(context: Context, payload: DockBackupPayload) {
        val safeConfig = payload.config.sanitized()
        val safePages = DockExtraPagesState(
            page2 = payload.extraPages.page2.take(DockStyleConfig.MAX_ITEMS_PER_EXTRA_PAGE),
            page3 = payload.extraPages.page3.take(DockStyleConfig.MAX_ITEMS_PER_EXTRA_PAGE),
        )
        context.applicationContext.zxDockStyleDataStore.edit { prefs ->
            prefs[KEY_DOCK_MODE] = safeConfig.mode.id
            prefs[KEY_DOCK_PAGE_COUNT] = safeConfig.pageCount
            prefs[KEY_DOCK_BG_OPACITY] = safeConfig.backgroundOpacity
            prefs[KEY_DOCK_CORNER_RADIUS_DP] = safeConfig.cornerRadiusDp
            prefs[KEY_EXTRA_PAGES_JSON] = json.encodeToString(safePages)
        }
    }

    fun resolveUserHandle(context: Context, serialNumber: Long): UserHandle {
        val userManager = context.getSystemService(UserManager::class.java)
        return runCatching {
            userManager?.getUserForSerialNumber(serialNumber)
        }.getOrNull() ?: Process.myUserHandle()
    }

    fun resolveShortcut(context: Context, item: DockShortcutItem): ResolvedDockShortcut {
        val appContext = context.applicationContext
        val userHandle = resolveUserHandle(appContext, item.userSerialNumber)
        val component = ComponentName.unflattenFromString(item.componentName)
        val launcherApps = appContext.getSystemService(LauncherApps::class.java)
        val density = appContext.resources.displayMetrics.densityDpi

        if (component != null && launcherApps != null) {
            val activityInfo = runCatching {
                launcherApps.getActivityList(component.packageName, userHandle)
                    .firstOrNull { it.componentName == component }
            }.getOrNull()
            if (activityInfo != null) {
                return ResolvedDockShortcut(
                    item = item,
                    label = activityInfo.label?.toString()?.takeIf { it.isNotBlank() } ?: item.label,
                    icon = runCatching { activityInfo.getBadgedIcon(density) }.getOrNull(),
                    componentName = component,
                    userHandle = userHandle,
                )
            }
        }

        // Fallback via PackageManager
        val pm = appContext.packageManager
        val fallbackIcon = runCatching {
            if (component != null) {
                pm.getActivityIcon(component)
            } else {
                val intent = Intent.parseUri(item.intentUri, Intent.URI_INTENT_SCHEME)
                pm.getActivityIcon(intent)
            }
        }.getOrNull()
        val fallbackLabel = item.label.ifBlank {
            component?.packageName.orEmpty()
        }
        return ResolvedDockShortcut(
            item = item,
            label = fallbackLabel,
            icon = fallbackIcon,
            componentName = component,
            userHandle = userHandle,
        )
    }

    fun extractPackageName(item: DockShortcutItem): String? {
        val component = ComponentName.unflattenFromString(item.componentName)
        return component?.packageName ?: runCatching {
            Intent.parseUri(item.intentUri, Intent.URI_INTENT_SCHEME).`package`
        }.getOrNull()
    }

    fun launchShortcut(context: Context, item: DockShortcutItem) {
        val appContext = context.applicationContext
        val component = ComponentName.unflattenFromString(item.componentName)
        val pkg = extractPackageName(item)

        val doLaunch = {
            val userHandle = resolveUserHandle(appContext, item.userSerialNumber)
            val launcherApps = appContext.getSystemService(LauncherApps::class.java)
            val launchedViaLauncherApps = if (component != null && launcherApps != null) {
                runCatching {
                    launcherApps.startMainActivity(component, userHandle, null, null)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
            if (!launchedViaLauncherApps) {
                runCatching {
                    val intent = Intent.parseUri(item.intentUri, Intent.URI_INTENT_SCHEME).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                }
            }
        }

        if (!pkg.isNullOrBlank()) {
            AppLockManager.launchWithAppLock(appContext, pkg) {
                doLaunch()
            }
        } else {
            doLaunch()
        }
    }

    fun loadAllLaunchableApps(context: Context): List<LaunchableDockAppOption> {
        val appContext = context.applicationContext
        val launcherApps = appContext.getSystemService(LauncherApps::class.java) ?: return emptyList()
        val userManager = appContext.getSystemService(UserManager::class.java)
        val myUser = Process.myUserHandle()
        val profiles = runCatching { userManager?.userProfiles }.getOrNull().orEmpty()
            .ifEmpty { listOf(myUser) }
        val density = appContext.resources.displayMetrics.densityDpi

        val results = mutableListOf<LaunchableDockAppOption>()
        for (profile in profiles) {
            val serial = runCatching { userManager?.getSerialNumberForUser(profile) }.getOrNull() ?: 0L
            val isWork = profile != myUser
            val activities = runCatching { launcherApps.getActivityList(null, profile) }.getOrNull().orEmpty()
            for (info in activities) {
                val component = info.componentName
                if (component.packageName == appContext.packageName) continue
                if (HiddenSpaceStorage.isHiddenPackage(appContext, component.packageName)) continue
                val launchIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    this.component = component
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                }
                results.add(
                    LaunchableDockAppOption(
                        componentName = component,
                        intentUri = launchIntent.toUri(Intent.URI_INTENT_SCHEME),
                        userSerialNumber = serial,
                        label = info.label?.toString().orEmpty().ifBlank { component.packageName },
                        icon = runCatching { info.getBadgedIcon(density) }.getOrNull(),
                        isWorkProfile = isWork,
                    ),
                )
            }
        }
        return results.sortedBy { it.label.lowercase() }
    }

    private fun readConfigFromPrefs(prefs: Preferences): DockStyleConfig {
        return DockStyleConfig(
            mode = DockStyleMode.fromId(prefs[KEY_DOCK_MODE]),
            pageCount = prefs[KEY_DOCK_PAGE_COUNT] ?: DockStyleConfig.DEFAULT_PAGE_COUNT,
            backgroundOpacity = prefs[KEY_DOCK_BG_OPACITY] ?: DockStyleConfig.DEFAULT_BG_OPACITY,
            cornerRadiusDp = prefs[KEY_DOCK_CORNER_RADIUS_DP] ?: DockStyleConfig.DEFAULT_CORNER_RADIUS_DP,
        ).sanitized()
    }

    private fun readExtraPagesFromPrefs(prefs: Preferences): DockExtraPagesState {
        val raw = prefs[KEY_EXTRA_PAGES_JSON] ?: return DockExtraPagesState()
        return runCatching {
            json.decodeFromString<DockExtraPagesState>(raw)
        }.getOrDefault(DockExtraPagesState())
    }
}
