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
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Keep
data class AutoCategorizeResult(
    val tabs: List<DrawerTab>,
    val categorizedAppCount: Int,
)

@Keep
object AppDrawerAutoCategorizer {

    @Keep
    enum class Bucket(
        val titleRes: Int,
        val aliases: Set<String>,
    ) {
        GAMES(
            titleRes = R.string.auto_categorize_tab_games,
            aliases = setOf("games", "game", "เกม", "เกมส์"),
        ),
        SOCIAL(
            titleRes = R.string.auto_categorize_tab_social,
            aliases = setOf("social", "chat", "messaging", "โซเชียล", "แชท", "สังคม"),
        ),
        MEDIA(
            titleRes = R.string.auto_categorize_tab_media,
            aliases = setOf("media", "video", "music", "audio", "entertainment", "วิดีโอและเพลง", "วิดีโอ", "เพลง", "สื่อ", "บันเทิง"),
        ),
        PRODUCTIVITY(
            titleRes = R.string.auto_categorize_tab_productivity,
            aliases = setOf("productivity", "work", "office", "เครื่องมือและงาน", "งาน", "การทำงาน"),
        ),
        PHOTOGRAPHY(
            titleRes = R.string.auto_categorize_tab_photography,
            aliases = setOf("photo & design", "photo", "photography", "camera", "design", "รูปภาพและการแต่งภาพ", "รูปภาพ", "กล้อง", "แต่งภาพ"),
        ),
        MAPS(
            titleRes = R.string.auto_categorize_tab_maps,
            aliases = setOf("maps & travel", "maps", "travel", "navigation", "แผนที่และการเดินทาง", "แผนที่", "เดินทาง"),
        ),
        NEWS(
            titleRes = R.string.auto_categorize_tab_news,
            aliases = setOf("news & reading", "news", "reading", "books", "ข่าวและการอ่าน", "ข่าว", "อ่าน"),
        ),
        UTILITIES(
            titleRes = R.string.auto_categorize_tab_utilities,
            aliases = setOf("utilities", "tools", "utility", "ยูทิลิตี้", "เครื่องมือ"),
        ),
        OTHERS(
            titleRes = R.string.auto_categorize_tab_others,
            aliases = setOf("others", "other", "misc", "อื่นๆ", "อื่น ๆ"),
        ),
    }

    suspend fun categorizeInstalledApps(context: Context): AutoCategorizeResult =
        withContext(Dispatchers.IO) {
            HiddenSpaceStorage.ensureLoaded(context)
            val appInfoMap = collectLaunchableApps(context)
            val grouped = linkedMapOf<Bucket, MutableSet<String>>()
            Bucket.entries.forEach { grouped[it] = linkedSetOf() }

            for ((pkg, appInfo) in appInfoMap) {
                if (HiddenSpaceStorage.isHiddenPackage(context, pkg)) continue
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
                categorizedAppCount = grouped.values.sumOf { it.size },
            )
        }

    fun collectLaunchableApps(context: Context): Map<String, ApplicationInfo> {
        val apps = linkedMapOf<String, ApplicationInfo>()
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val userManager = context.getSystemService(UserManager::class.java)

        if (launcherApps != null && userManager != null) {
            for (profile in userManager.userProfiles) {
                runCatching {
                    launcherApps.getActivityList(null, profile).forEach { activityInfo ->
                        val info = activityInfo.applicationInfo
                        val pkg = info.packageName
                        if (pkg != context.packageName && !apps.containsKey(pkg)) {
                            apps[pkg] = info
                        }
                    }
                }
            }
        }

        if (apps.isEmpty()) {
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val pm = context.packageManager
            runCatching {
                pm.queryIntentActivities(mainIntent, 0).forEach { resolveInfo ->
                    val pkg = resolveInfo.activityInfo?.packageName
                    if (!pkg.isNullOrBlank() && pkg != context.packageName && !apps.containsKey(pkg)) {
                        val info = resolveInfo.activityInfo?.applicationInfo
                            ?: runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                        if (info != null) {
                            apps[pkg] = info
                        }
                    }
                }
            }
        }

        return apps
    }

    fun resolveLaunchableAppInfo(context: Context, packageName: String): ApplicationInfo? {
        if (packageName.isBlank() || packageName == context.packageName) return null
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val userManager = context.getSystemService(UserManager::class.java)

        if (launcherApps != null && userManager != null) {
            for (profile in userManager.userProfiles) {
                val activity = runCatching {
                    launcherApps.getActivityList(packageName, profile).firstOrNull()
                }.getOrNull()
                if (activity != null) {
                    return activity.applicationInfo
                }
            }
        }

        val pm = context.packageManager
        val launchIntent = runCatching { pm.getLaunchIntentForPackage(packageName) }.getOrNull()
            ?: return null
        val resolvedPkg = launchIntent.component?.packageName ?: packageName
        return runCatching { pm.getApplicationInfo(resolvedPkg, 0) }.getOrNull()
    }

    fun hasLauncherActivity(context: Context, packageName: String): Boolean {
        return resolveLaunchableAppInfo(context, packageName) != null
    }

    @Suppress("DEPRECATION")
    fun mapCategoryToBucket(appInfo: ApplicationInfo): Bucket {
        if ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
            return Bucket.GAMES
        }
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

    /**
     * Finds an existing custom tab that matches the Android category of [appInfo].
     * Returns null when no existing tab matches (never creates or overwrites tabs).
     */
    fun findMatchingTab(
        context: Context,
        appInfo: ApplicationInfo,
        tabs: List<DrawerTab>,
    ): DrawerTab? {
        if (tabs.isEmpty()) return null
        val bucket = mapCategoryToBucket(appInfo)
        val localizedTitle = runCatching { context.getString(bucket.titleRes) }
            .getOrDefault("")
            .trim()
            .lowercase(Locale.ROOT)

        // 1. Exact localized title match
        tabs.firstOrNull { tab ->
            val normalized = tab.title.trim().lowercase(Locale.ROOT)
            normalized.isNotEmpty() && normalized == localizedTitle
        }?.let { return it }

        // 2. Exact alias match (English / Thai common category names)
        tabs.firstOrNull { tab ->
            val normalized = tab.title.trim().lowercase(Locale.ROOT)
            normalized in bucket.aliases
        }?.let { return it }

        // 3. Substring alias match for non-OTHERS buckets (e.g. "My Games", "Social Media")
        if (bucket != Bucket.OTHERS) {
            tabs.firstOrNull { tab ->
                val normalized = tab.title.trim().lowercase(Locale.ROOT)
                bucket.aliases.any { alias -> alias.length >= 3 && normalized.contains(alias) }
            }?.let { return it }
        }

        return null
    }
}
