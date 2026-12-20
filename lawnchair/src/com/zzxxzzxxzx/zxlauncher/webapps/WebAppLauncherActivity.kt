package com.zzxxzzxxzx.zxlauncher.webapps

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.annotation.Keep
import com.android.launcher3.R

/**
 * Trampoline Activity invoked by pinned Home Screen Web App shortcuts so the shortcut
 * honors the user's Custom Tabs / preferred browser setting and App Lock protection.
 */
@Keep
class WebAppLauncherActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val shortcutId = intent?.getStringExtra(EXTRA_SHORTCUT_ID)
        val fallbackUrl = intent?.getStringExtra(EXTRA_FALLBACK_URL)
        val fallbackMode = intent?.getStringExtra(EXTRA_FALLBACK_BROWSER_MODE)
            ?: WebAppShortcut.BROWSER_MODE_CUSTOM_TABS
        val fallbackPkg = intent?.getStringExtra(EXTRA_FALLBACK_BROWSER_PACKAGE)

        val stored = shortcutId?.let { WebAppRepository.getById(this, it) }
        val target = stored ?: fallbackUrl?.let { raw ->
            val normalized = WebAppRepository.normalizeUrl(raw)
            if (normalized.isBlank()) {
                null
            } else {
                val validatedBrowserPkg = fallbackPkg?.takeIf { pkg ->
                    pkg.isNotBlank() && WebAppPinManager.getInstalledBrowsers(this).any { it.packageName == pkg }
                }
                val safeMode = when (fallbackMode) {
                    WebAppShortcut.BROWSER_MODE_CUSTOM_TABS,
                    WebAppShortcut.BROWSER_MODE_SPECIFIC,
                    WebAppShortcut.BROWSER_MODE_DEFAULT,
                    -> fallbackMode
                    else -> WebAppShortcut.BROWSER_MODE_CUSTOM_TABS
                }
                WebAppShortcut(
                    id = shortcutId ?: "pinned",
                    label = WebAppRepository.suggestLabelFromUrl(normalized),
                    url = normalized,
                    browserMode = safeMode,
                    browserPackage = validatedBrowserPkg,
                )
            }
        }

        if (target == null || !WebAppPinManager.openWebApp(this, target)) {
            Toast.makeText(this, R.string.webapp_open_failed, Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    @Keep
    companion object {
        const val ACTION_LAUNCH_WEB_APP = "com.zzxxzzxxzx.zxlauncher.action.LAUNCH_WEB_APP"
        const val EXTRA_SHORTCUT_ID = "extra_webapp_id"
        const val EXTRA_FALLBACK_URL = "extra_webapp_url"
        const val EXTRA_FALLBACK_BROWSER_MODE = "extra_webapp_browser_mode"
        const val EXTRA_FALLBACK_BROWSER_PACKAGE = "extra_webapp_browser_package"

        fun createLaunchIntent(context: Context, shortcut: WebAppShortcut): Intent =
            Intent(ACTION_LAUNCH_WEB_APP).apply {
                setClass(context.applicationContext, WebAppLauncherActivity::class.java)
                putExtra(EXTRA_SHORTCUT_ID, shortcut.id)
                putExtra(EXTRA_FALLBACK_URL, shortcut.url)
                putExtra(EXTRA_FALLBACK_BROWSER_MODE, shortcut.browserMode)
                if (!shortcut.browserPackage.isNullOrBlank()) {
                    putExtra(EXTRA_FALLBACK_BROWSER_PACKAGE, shortcut.browserPackage)
                }
            }
    }
}
