package com.zzxxzzxxzx.zxlauncher.webapps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.annotation.Keep
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import app.lawnchair.applock.AppLockManager

@Keep
enum class PinShortcutResult {
    REQUESTED,
    UNSUPPORTED,
    FAILED,
}

@Keep
object WebAppPinManager {

    private const val EXTRA_CUSTOM_TABS_SESSION = "android.support.customtabs.extra.SESSION"
    private const val EXTRA_CUSTOM_TABS_TOOLBAR_COLOR = "android.support.customtabs.extra.TOOLBAR_COLOR"
    private const val EXTRA_CUSTOM_TABS_SHARE_MENU = "android.support.customtabs.extra.SHARE_MENU_ITEM"
    private const val EXTRA_CUSTOM_TABS_SHOW_TITLE = "android.support.customtabs.extra.TITLE_VISIBILITY"
    private const val SERVICE_ACTION_CUSTOM_TABS = "android.support.customtabs.action.CustomTabsService"

    /**
     * Lists installed web browsers on the device for user selection.
     */
    fun getInstalledBrowsers(context: Context): List<BrowserAppOption> {
        val pm = context.packageManager
        val probeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PackageManager.MATCH_ALL
        } else {
            0
        }
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    probeIntent,
                    PackageManager.ResolveInfoFlags.of(flags.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(probeIntent, flags)
            }
        }.getOrDefault(emptyList())

        val seen = LinkedHashSet<String>()
        val result = mutableListOf<BrowserAppOption>()
        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = runCatching { info.loadLabel(pm)?.toString() }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: pkg
            result.add(BrowserAppOption(packageName = pkg, label = label))
        }
        return result.sortedBy { it.label.lowercase() }
    }

    /**
     * Pins a [WebAppShortcut] to the Home Screen using [ShortcutManagerCompat.requestPinShortcut].
     */
    fun pinToHomeScreen(
        context: Context,
        shortcut: WebAppShortcut,
        fallbackPrimaryColor: Int,
    ): PinShortcutResult {
        val appContext = context.applicationContext
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(appContext)) {
            return PinShortcutResult.UNSUPPORTED
        }

        return runCatching {
            val launchIntent = WebAppLauncherActivity.createLaunchIntent(appContext, shortcut)
            val iconCompat = WebAppIconHelper.createShortcutIconCompat(
                context = appContext,
                shortcut = shortcut,
                fallbackPrimaryColor = fallbackPrimaryColor,
            )
            val shortcutInfo = ShortcutInfoCompat.Builder(appContext, "webapp_${shortcut.id}")
                .setShortLabel(shortcut.label.take(25))
                .setLongLabel(shortcut.label.take(50))
                .setIcon(iconCompat)
                .setIntent(launchIntent)
                .build()

            val requested = ShortcutManagerCompat.requestPinShortcut(appContext, shortcutInfo, null)
            if (requested) PinShortcutResult.REQUESTED else PinShortcutResult.UNSUPPORTED
        }.getOrDefault(PinShortcutResult.FAILED)
    }

    /**
     * Launches a [WebAppShortcut] using Custom Tabs, a specific browser, or the system default browser,
     * while honoring Biometric App Lock if the target browser is locked.
     */
    fun openWebApp(
        context: Context,
        shortcut: WebAppShortcut,
        toolbarColor: Int? = null,
    ): Boolean {
        val normalizedUrl = WebAppRepository.normalizeUrl(shortcut.url)
        if (normalizedUrl.isBlank()) return false

        val appContext = context.applicationContext
        val uri = runCatching { Uri.parse(normalizedUrl) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT)
        if ((scheme != "http" && scheme != "https") || uri.host.isNullOrBlank()) return false

        val installedBrowserPkgs = getInstalledBrowsers(appContext).map { it.packageName }.toSet()

        val baseIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        when (shortcut.browserMode) {
            WebAppShortcut.BROWSER_MODE_CUSTOM_TABS -> {
                val extras = Bundle().apply {
                    putBinder(EXTRA_CUSTOM_TABS_SESSION, null)
                    if (toolbarColor != null) {
                        putInt(EXTRA_CUSTOM_TABS_TOOLBAR_COLOR, toolbarColor)
                    }
                    putBoolean(EXTRA_CUSTOM_TABS_SHARE_MENU, true)
                    putInt(EXTRA_CUSTOM_TABS_SHOW_TITLE, 1)
                }
                baseIntent.putExtras(extras)
                val requestedPkg = shortcut.browserPackage?.takeIf { it.isNotBlank() && it in installedBrowserPkgs }
                val targetPkg = requestedPkg ?: findCustomTabsBrowser(appContext)
                if (!targetPkg.isNullOrBlank()) {
                    baseIntent.setPackage(targetPkg)
                }
            }
            WebAppShortcut.BROWSER_MODE_SPECIFIC -> {
                val targetPkg = shortcut.browserPackage?.takeIf { it.isNotBlank() && it in installedBrowserPkgs }
                if (!targetPkg.isNullOrBlank()) {
                    baseIntent.setPackage(targetPkg)
                }
            }
            else -> {
                // System default browser
            }
        }

        val resolvedPkg = runCatching {
            baseIntent.resolveActivity(appContext.packageManager)?.packageName
        }.getOrNull()

        val finalIntent = if (resolvedPkg == null && baseIntent.`package` != null) {
            // Fallback to default browser if the chosen browser was uninstalled
            Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            baseIntent
        }

        val lockTargetPkg = resolvedPkg ?: runCatching {
            finalIntent.resolveActivity(appContext.packageManager)?.packageName
        }.getOrNull() ?: return false

        return runCatching {
            AppLockManager.launchWithAppLock(appContext, lockTargetPkg) {
                runCatching { appContext.startActivity(finalIntent) }
            }
            true
        }.getOrDefault(false)
    }

    private fun findCustomTabsBrowser(context: Context): String? {
        val pm = context.packageManager
        val browsers = getInstalledBrowsers(context)
        for (browser in browsers) {
            val serviceIntent = Intent(SERVICE_ACTION_CUSTOM_TABS).setPackage(browser.packageName)
            val resolved = runCatching { pm.resolveService(serviceIntent, 0) }.getOrNull()
            if (resolved != null) {
                return browser.packageName
            }
        }
        return null
    }
}
