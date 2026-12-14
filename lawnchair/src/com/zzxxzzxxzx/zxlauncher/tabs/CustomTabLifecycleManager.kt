package com.zzxxzzxxzx.zxlauncher.tabs

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.annotation.Keep
import app.lawnchair.allapps.tabs.DrawerTab
import app.lawnchair.preferences2.PreferenceManager2
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import com.zzxxzzxxzx.zxlauncher.ui.cache.AppIconCache
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Manages Custom Tab lifecycle events:
 * - New app handling (Auto-Assign by ApplicationInfo.category vs. Uncategorized Queue)
 * - Automatic ghost-entry pruning on uninstall & on-demand reconciliation
 * - Safe empty-tab preservation (never deletes user tabs when their last app is removed)
 * - Hidden Space privacy filtering
 */
@Keep
object CustomTabLifecycleManager {

    private const val TAG = "CustomTabLifecycleMgr"
    private const val RECONCILE_THROTTLE_MS = 3_000L

    private val mutex = Mutex()

    @Volatile
    private var lastReconcileElapsedMs: Long = 0L

    /**
     * Reconciles stored Custom Tabs against currently installed launchable apps on-demand:
     * 1. Prunes uninstalled / disabled ghost packages from every tab (preserving empty tabs).
     * 2. Prunes uninstalled packages from skipped-uncategorized & known-packages sets.
     * 3. Detects apps installed while the launcher was not running and applies the user's
     *    [DrawerTabNewAppBehavior] without moving or overwriting manually organized apps.
     */
    suspend fun reconcile(
        context: Context,
        applyAutoAssignForNewApps: Boolean = true,
        force: Boolean = false,
    ): List<DrawerTab> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val prefs2 = PreferenceManager2.getInstance(appContext)
        val now = SystemClock.elapsedRealtime()
        if (!force && lastReconcileElapsedMs > 0L && (now - lastReconcileElapsedMs) < RECONCILE_THROTTLE_MS) {
            return@withContext runCatching { prefs2.appDrawerTabs.get().first() }.getOrDefault(emptyList())
        }

        mutex.withLock {
            val recheckedNow = SystemClock.elapsedRealtime()
            if (!force && lastReconcileElapsedMs > 0L && (recheckedNow - lastReconcileElapsedMs) < RECONCILE_THROTTLE_MS) {
                return@withLock runCatching { prefs2.appDrawerTabs.get().first() }.getOrDefault(emptyList())
            }

            try {
                HiddenSpaceStorage.ensureLoaded(appContext)
                val installedMap = AppDrawerAutoCategorizer.collectLaunchableApps(appContext)
                val installedPackages = installedMap.keys
                if (installedPackages.isEmpty()) {
                    // Guard against transient boot/package-manager states: never wipe user tabs.
                    return@withLock prefs2.appDrawerTabs.get().first()
                }

                val currentTabs = prefs2.appDrawerTabs.get().first()
                val currentSkipped = prefs2.appDrawerSkippedUncategorizedApps.get().first()
                val currentKnown = prefs2.appDrawerKnownPackages.get().first()
                val behavior = prefs2.appDrawerNewAppBehavior.get().first()

                var tabsChanged = false
                val workingTabs = currentTabs.map { tab ->
                    val pruned = tab.packageNames.filterTo(LinkedHashSet()) { it in installedPackages }
                    if (pruned.size != tab.packageNames.size) {
                        tabsChanged = true
                        // Safe Empty Tab Handling: preserve the DrawerTab even if pruned is empty.
                        tab.copy(packageNames = pruned)
                    } else {
                        tab
                    }
                }.toMutableList()

                val workingSkipped = currentSkipped.filterTo(LinkedHashSet()) { it in installedPackages }
                var skippedChanged = workingSkipped.size != currentSkipped.size

                var knownChanged = false
                val workingKnown: Set<String> = if (currentKnown.isEmpty()) {
                    // First-run baseline: seed known packages without auto-moving existing apps.
                    knownChanged = true
                    installedPackages.toSet()
                } else {
                    val newlyInstalled = installedPackages - currentKnown
                    if (newlyInstalled.isNotEmpty()) {
                        val assignedPackages = workingTabs.flatMapTo(HashSet()) { it.packageNames }
                        for (pkg in newlyInstalled) {
                            if (HiddenSpaceStorage.isHiddenPackage(appContext, pkg)) continue
                            if (pkg in assignedPackages) continue

                            if (applyAutoAssignForNewApps &&
                                behavior == DrawerTabNewAppBehavior.AUTO_ASSIGN &&
                                workingTabs.isNotEmpty()
                            ) {
                                val appInfo = installedMap[pkg] ?: continue
                                val matched = AppDrawerAutoCategorizer.findMatchingTab(
                                    context = appContext,
                                    appInfo = appInfo,
                                    tabs = workingTabs,
                                )
                                if (matched != null) {
                                    val idx = workingTabs.indexOfFirst { it.id == matched.id }
                                    if (idx >= 0) {
                                        val target = workingTabs[idx]
                                        workingTabs[idx] = target.copy(packageNames = target.packageNames + pkg)
                                        assignedPackages.add(pkg)
                                        tabsChanged = true
                                        if (workingSkipped.remove(pkg)) {
                                            skippedChanged = true
                                        }
                                    }
                                }
                            } else if (workingSkipped.remove(pkg)) {
                                skippedChanged = true
                            }
                        }
                    }
                    val nextKnown = installedPackages.toSet()
                    if (nextKnown != currentKnown) {
                        knownChanged = true
                    }
                    nextKnown
                }

                if (tabsChanged) {
                    prefs2.appDrawerTabs.set(workingTabs)
                }
                if (skippedChanged) {
                    prefs2.appDrawerSkippedUncategorizedApps.set(workingSkipped)
                }
                if (knownChanged) {
                    prefs2.appDrawerKnownPackages.set(workingKnown)
                }
                lastReconcileElapsedMs = SystemClock.elapsedRealtime()
                workingTabs
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to reconcile custom tabs", t)
                runCatching { prefs2.appDrawerTabs.get().first() }.getOrDefault(emptyList())
            }
        }
    }

    /**
     * Handles a newly installed package delivered by [android.content.pm.LauncherApps.Callback.onPackageAdded].
     */
    suspend fun handlePackageAdded(context: Context, packageName: String) = withContext(Dispatchers.IO) {
        if (packageName.isBlank()) return@withContext
        val appContext = context.applicationContext
        if (packageName == appContext.packageName) return@withContext

        mutex.withLock {
            try {
                HiddenSpaceStorage.ensureLoaded(appContext)
                val appInfo = AppDrawerAutoCategorizer.resolveLaunchableAppInfo(appContext, packageName)
                    ?: return@withLock

                val prefs2 = PreferenceManager2.getInstance(appContext)
                val currentKnown = prefs2.appDrawerKnownPackages.get().first()
                if (currentKnown.isNotEmpty() && packageName !in currentKnown) {
                    prefs2.appDrawerKnownPackages.set(currentKnown + packageName)
                }

                // Always exclude Hidden Space apps from Auto-Assign and Uncategorized Queue.
                if (HiddenSpaceStorage.isHiddenPackage(appContext, packageName)) {
                    return@withLock
                }

                val currentTabs = prefs2.appDrawerTabs.get().first()
                // Never overwrite or move apps that are already in any custom tab.
                if (currentTabs.any { packageName in it.packageNames }) {
                    return@withLock
                }

                val behavior = prefs2.appDrawerNewAppBehavior.get().first()
                val currentSkipped = prefs2.appDrawerSkippedUncategorizedApps.get().first()

                if (behavior == DrawerTabNewAppBehavior.AUTO_ASSIGN && currentTabs.isNotEmpty()) {
                    val matched = AppDrawerAutoCategorizer.findMatchingTab(
                        context = appContext,
                        appInfo = appInfo,
                        tabs = currentTabs,
                    )
                    if (matched != null) {
                        val updatedTabs = currentTabs.map { tab ->
                            if (tab.id == matched.id) {
                                tab.copy(packageNames = tab.packageNames + packageName)
                            } else {
                                tab
                            }
                        }
                        prefs2.appDrawerTabs.set(updatedTabs)
                        if (packageName in currentSkipped) {
                            prefs2.appDrawerSkippedUncategorizedApps.set(currentSkipped - packageName)
                        }
                    } else if (packageName in currentSkipped) {
                        prefs2.appDrawerSkippedUncategorizedApps.set(currentSkipped - packageName)
                    }
                } else {
                    // Uncategorized Queue: ensure a newly installed/reinstalled app is visible in the queue.
                    if (packageName in currentSkipped) {
                        prefs2.appDrawerSkippedUncategorizedApps.set(currentSkipped - packageName)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to handle package added: $packageName", t)
            }
        }
    }

    /**
     * Handles an uninstalled package delivered by [android.content.pm.LauncherApps.Callback.onPackageRemoved].
     * Removes ghost entries from all tabs while preserving empty tabs.
     */
    suspend fun handlePackageRemoved(context: Context, packageName: String) = withContext(Dispatchers.IO) {
        if (packageName.isBlank()) return@withContext
        val appContext = context.applicationContext
        AppIconCache.evict(packageName)

        mutex.withLock {
            try {
                // Multi-profile guard: only prune if no launcher activity remains in any profile.
                if (AppDrawerAutoCategorizer.hasLauncherActivity(appContext, packageName)) {
                    return@withLock
                }

                val prefs2 = PreferenceManager2.getInstance(appContext)
                val currentTabs = prefs2.appDrawerTabs.get().first()
                var tabsChanged = false
                val updatedTabs = currentTabs.map { tab ->
                    if (packageName in tab.packageNames) {
                        tabsChanged = true
                        // Safe Empty Tab Handling: keep the tab intact even if packageNames becomes empty.
                        tab.copy(packageNames = tab.packageNames - packageName)
                    } else {
                        tab
                    }
                }
                if (tabsChanged) {
                    prefs2.appDrawerTabs.set(updatedTabs)
                }

                val currentSkipped = prefs2.appDrawerSkippedUncategorizedApps.get().first()
                if (packageName in currentSkipped) {
                    prefs2.appDrawerSkippedUncategorizedApps.set(currentSkipped - packageName)
                }

                val currentKnown = prefs2.appDrawerKnownPackages.get().first()
                if (packageName in currentKnown) {
                    prefs2.appDrawerKnownPackages.set(currentKnown - packageName)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to handle package removed: $packageName", t)
            }
        }
    }

    /**
     * Handles package state changes (e.g., disabled or archived apps) by pruning if no launcher
     * activity remains.
     */
    suspend fun handlePackageChanged(context: Context, packageName: String) {
        if (packageName.isBlank()) return
        val hasActivity = withContext(Dispatchers.IO) {
            AppDrawerAutoCategorizer.hasLauncherActivity(context.applicationContext, packageName)
        }
        if (!hasActivity) {
            handlePackageRemoved(context, packageName)
        }
    }

    /**
     * Assigns an uncategorized app to a specific destination tab and removes it from the skipped set.
     */
    suspend fun assignAppToTab(
        context: Context,
        packageName: String,
        targetTabId: String,
    ) = withContext(Dispatchers.IO) {
        if (packageName.isBlank() || targetTabId.isBlank()) return@withContext
        val appContext = context.applicationContext
        mutex.withLock {
            val prefs2 = PreferenceManager2.getInstance(appContext)
            val currentTabs = prefs2.appDrawerTabs.get().first()
            var changed = false
            val updatedTabs = currentTabs.map { tab ->
                if (tab.id == targetTabId && packageName !in tab.packageNames) {
                    changed = true
                    tab.copy(packageNames = tab.packageNames + packageName)
                } else {
                    tab
                }
            }
            if (changed) {
                prefs2.appDrawerTabs.set(updatedTabs)
            }
            val currentSkipped = prefs2.appDrawerSkippedUncategorizedApps.get().first()
            if (packageName in currentSkipped) {
                prefs2.appDrawerSkippedUncategorizedApps.set(currentSkipped - packageName)
            }
        }
    }

    /**
     * Marks an uncategorized app as intentionally skipped ("Skip / Don't categorize").
     */
    suspend fun skipUncategorizedApp(
        context: Context,
        packageName: String,
    ) = withContext(Dispatchers.IO) {
        if (packageName.isBlank()) return@withContext
        val appContext = context.applicationContext
        mutex.withLock {
            val prefs2 = PreferenceManager2.getInstance(appContext)
            val currentSkipped = prefs2.appDrawerSkippedUncategorizedApps.get().first()
            if (packageName !in currentSkipped) {
                prefs2.appDrawerSkippedUncategorizedApps.set(currentSkipped + packageName)
            }
        }
    }

    /**
     * Clears the skipped-uncategorized set so skipped apps can be organized again.
     */
    suspend fun resetSkippedApps(context: Context) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        mutex.withLock {
            PreferenceManager2.getInstance(appContext)
                .appDrawerSkippedUncategorizedApps
                .set(emptySet())
        }
    }

    /**
     * Computes the list of installed launchable apps that are not in any custom tab (excluding "All"),
     * not in Hidden Space, and not marked as skipped.
     */
    suspend fun loadUncategorizedApps(
        context: Context,
        tabs: List<DrawerTab>,
        skippedPackages: Set<String>,
    ): List<UncategorizedAppItem> = withContext(Dispatchers.IO) {
        if (tabs.isEmpty()) return@withContext emptyList()
        val appContext = context.applicationContext
        HiddenSpaceStorage.ensureLoaded(appContext)

        val installedMap = AppDrawerAutoCategorizer.collectLaunchableApps(appContext)
        val assignedPackages = tabs.flatMapTo(HashSet()) { it.packageNames }
        val pm = appContext.packageManager

        installedMap.entries
            .asSequence()
            .filter { (pkg, _) ->
                pkg != appContext.packageName &&
                    pkg !in assignedPackages &&
                    pkg !in skippedPackages &&
                    !HiddenSpaceStorage.isHiddenPackage(appContext, pkg)
            }
            .map { (pkg, appInfo) ->
                val label = runCatching { pm.getApplicationLabel(appInfo)?.toString() }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: pkg
                val suggestedTabId = AppDrawerAutoCategorizer.findMatchingTab(
                    context = appContext,
                    appInfo = appInfo,
                    tabs = tabs,
                )?.id
                UncategorizedAppItem(
                    packageName = pkg,
                    label = label,
                    suggestedTabId = suggestedTabId,
                )
            }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
            .toList()
    }
}
