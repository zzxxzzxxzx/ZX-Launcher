package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import java.util.Calendar
import java.util.concurrent.TimeUnit

object AppUsageStatsHelper {

    private const val TODAY_CACHE_TTL_MS = 20_000L

    @Volatile
    private var cachedDayStartMs: Long = 0L

    @Volatile
    private var cachedAtElapsedMs: Long = 0L

    @Volatile
    private var cachedTodayMap: Map<String, Long> = emptyMap()

    fun invalidateCache() {
        cachedAtElapsedMs = 0L
        cachedTodayMap = emptyMap()
    }

    fun hasUsageStatsPermission(context: Context): Boolean = runCatching {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    fun openUsageAccessSettings(context: Context) {
        val packageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(packageIntent)
        } catch (_: Exception) {
            val fallback = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun getTodayUsageMapMs(context: Context, forceRefresh: Boolean = false): Map<String, Long> {
        if (!hasUsageStatsPermission(context)) return emptyMap()
        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return emptyMap()

        val now = System.currentTimeMillis()
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val nowElapsed = SystemClock.elapsedRealtime()
        if (!forceRefresh &&
            cachedDayStartMs == startOfDay &&
            cachedAtElapsedMs > 0L &&
            nowElapsed - cachedAtElapsedMs < TODAY_CACHE_TTL_MS
        ) {
            return cachedTodayMap
        }

        val result = HashMap<String, Long>()
        val maxSessionMs = 2L * 60L * 60L * 1000L
        try {
            val events = usageStatsManager.queryEvents(startOfDay, now)
            if (events != null) {
                val activeStarts = HashMap<Pair<String, String>, Long>()
                val event = UsageEvents.Event()
                fun flushAllActive(endTs: Long) {
                    for ((key, startedAt) in activeStarts) {
                        if (endTs > startedAt) {
                            val delta = (endTs - startedAt).coerceAtMost(maxSessionMs)
                            result[key.first] = (result[key.first] ?: 0L) + delta
                        }
                    }
                    activeStarts.clear()
                }
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    when (event.eventType) {
                        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                        UsageEvents.Event.KEYGUARD_SHOWN,
                        UsageEvents.Event.DEVICE_SHUTDOWN,
                        -> {
                            flushAllActive(event.timeStamp)
                        }
                        UsageEvents.Event.ACTIVITY_RESUMED -> {
                            val pkg = event.packageName ?: continue
                            val key = pkg to (event.className ?: "")
                            activeStarts.putIfAbsent(key, event.timeStamp)
                        }
                        UsageEvents.Event.ACTIVITY_PAUSED,
                        UsageEvents.Event.ACTIVITY_STOPPED,
                        -> {
                            val pkg = event.packageName ?: continue
                            val key = pkg to (event.className ?: "")
                            val startedAt = activeStarts.remove(key)
                            if (startedAt != null && event.timeStamp > startedAt) {
                                val delta = (event.timeStamp - startedAt).coerceAtMost(maxSessionMs)
                                result[pkg] = (result[pkg] ?: 0L) + delta
                            }
                        }
                    }
                }
                val isInteractive = runCatching {
                    (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive != false
                }.getOrDefault(true)
                if (isInteractive) {
                    flushAllActive(now)
                }
            }
        } catch (_: Exception) {
            // Fallback to aggregated daily stats if queryEvents is restricted
        }

        if (result.isEmpty()) {
            val stats = runCatching {
                usageStatsManager.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    startOfDay,
                    now,
                )
            }.getOrNull().orEmpty()
            for (stat in stats) {
                val total = stat.totalTimeInForeground
                if (total > 0L) {
                    val pkg = stat.packageName ?: continue
                    result[pkg] = (result[pkg] ?: 0L) + total
                }
            }
        }
        cachedDayStartMs = startOfDay
        cachedAtElapsedMs = nowElapsed
        cachedTodayMap = result
        return result
    }

    fun getTodayUsageMinutes(context: Context, packageName: String): Int {
        val ms = getTodayUsageMapMs(context)[packageName] ?: 0L
        return TimeUnit.MILLISECONDS.toMinutes(ms).toInt()
    }

    fun detectSocialAndGamePackages(context: Context): Set<String> = runCatching {
        val pm = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val activities = pm.queryIntentActivities(launchIntent, 0)
        val matched = LinkedHashSet<String>()
        for (ri in activities) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == context.packageName) continue
            val appInfo = try {
                pm.getApplicationInfo(pkg, 0)
            } catch (_: PackageManager.NameNotFoundException) {
                continue
            }
            val isGameFlag = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            val category = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.category
            } else {
                ApplicationInfo.CATEGORY_UNDEFINED
            }
            if (isGameFlag ||
                category == ApplicationInfo.CATEGORY_GAME ||
                category == ApplicationInfo.CATEGORY_SOCIAL
            ) {
                matched.add(pkg)
            }
        }
        matched
    }.getOrDefault(emptySet())
}
