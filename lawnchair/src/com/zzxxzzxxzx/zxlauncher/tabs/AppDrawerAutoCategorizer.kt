package com.zzxxzzxxzx.zxlauncher.tabs

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.os.Build
import android.os.UserManager
import androidx.annotation.Keep
import app.lawnchair.allapps.tabs.DrawerTab
import com.android.launcher3.R
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Keep
data class AutoCategorizeResult(
    val tabs: List<DrawerTab>,
    val categorizedAppCount: Int,
)

object AppDrawerAutoCategorizer {

    private enum class Bucket(val titleRes: Int) {
        GAMES(R.string.auto_categorize_tab_games),
        SOCIAL(R.string.auto_categorize_tab_social),
        MEDIA(R.string.auto_categorize_tab_media),
        PRODUCTIVITY(R.string.auto_categorize_tab_productivity),
        PHOTOGRAPHY(R.string.auto_categorize_tab_photography),
        MAPS(R.string.auto_categorize_tab_maps),
        NEWS(R.string.auto_categorize_tab_news),
        UTILITIES(R.string.auto_categorize_tab_utilities),
        OTHERS(R.string.auto_categorize_tab_others),
    }

    suspend fun categorizeInstalledApps(context: Context): AutoCategorizeResult =
        withContext(Dispatchers.IO) {
            val packageNames = collectLaunchablePackages(context)
            val pm = context.packageManager
            val grouped = linkedMapOf<Bucket, MutableSet<String>>()
            Bucket.entries.forEach { grouped[it] = linkedSetOf() }

            for (pkg in packageNames) {
                val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
                val bucket = mapCategoryToBucket(appInfo)
                grouped.getValue(bucket).add(pkg)
            }

            val tabs = grouped.entries
                .filter { (_, pkgs) -> pkgs.isNotEmpty() }
                .map { (bucket, pkgs) ->
                    DrawerTab(
                        id = UUID.randomUUID().toString(),
                        title = context.getString(bucket.titleRes),
                        packageNames = pkgs,
                    )
                }

            AutoCategorizeResult(
                tabs = tabs,
                categorizedAppCount = packageNames.size,
            )
        }

    private fun collectLaunchablePackages(context: Context): Set<String> {
        val packages = linkedSetOf<String>()
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val userManager = context.getSystemService(UserManager::class.java)

        if (launcherApps != null && userManager != null) {
            for (profile in userManager.userProfiles) {
                runCatching {
                    launcherApps.getActivityList(null, profile).forEach { activityInfo ->
                        val pkg = activityInfo.applicationInfo.packageName
                        if (pkg != context.packageName) {
                            packages.add(pkg)
                        }
                    }
                }
            }
        }

        if (packages.isEmpty()) {
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            context.packageManager.queryIntentActivities(mainIntent, 0).forEach { resolveInfo ->
                val pkg = resolveInfo.activityInfo?.packageName
                if (!pkg.isNullOrBlank() && pkg != context.packageName) {
                    packages.add(pkg)
                }
            }
        }

        return packages
    }

    private fun mapCategoryToBucket(appInfo: ApplicationInfo): Bucket {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return Bucket.OTHERS
        }
        return when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME -> Bucket.GAMES
            ApplicationInfo.CATEGORY_SOCIAL -> Bucket.SOCIAL
            ApplicationInfo.CATEGORY_VIDEO,
            ApplicationInfo.CATEGORY_AUDIO,
            -> Bucket.MEDIA
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> Bucket.PRODUCTIVITY
            ApplicationInfo.CATEGORY_IMAGE -> Bucket.PHOTOGRAPHY
            ApplicationInfo.CATEGORY_MAPS -> Bucket.MAPS
            ApplicationInfo.CATEGORY_NEWS -> Bucket.NEWS
            ApplicationInfo.CATEGORY_ACCESSIBILITY -> Bucket.UTILITIES
            else -> Bucket.OTHERS
        }
    }
}
