package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.annotation.Keep
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Keep
data class DailyUsageSummary(
    val dayStartMs: Long,
    val dayShortLabel: String,
    val dayFullLabel: String,
    val totalScreenTimeMs: Long,
    val unlockCount: Int,
)

@Keep
data class TopAppUsage(
    val packageName: String,
    val appLabel: String,
    val totalTimeMs: Long,
)

@Keep
data class WeeklyUsageReport(
    val days: List<DailyUsageSummary>,
    val topApps: List<TopAppUsage>,
    val totalWeekScreenTimeMs: Long,
    val averageDailyScreenTimeMs: Long,
    val totalWeekUnlocks: Int,
)

object WeeklyUsageInsightsHelper {

    private const val DAYS_COUNT = 7
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun loadWeeklyReport(context: Context): WeeklyUsageReport {
        if (!AppUsageStatsHelper.hasUsageStatsPermission(context)) {
            return emptyReport()
        }
        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return emptyReport()

        val now = System.currentTimeMillis()
        val dayStarts = buildDayStarts(now)
        val rangeStart = dayStarts.first()

        val launchablePackages = queryLaunchablePackages(context)
        val dailyScreenTimeMs = LongArray(DAYS_COUNT)
        val dailyKeyguardUnlocks = IntArray(DAYS_COUNT)
        val dailyScreenOnCounts = IntArray(DAYS_COUNT)
        val weeklyAppTimeMs = HashMap<String, Long>()
        val maxSessionMs = 4L * 60L * 60L * 1000L

        try {
            val events = usageStatsManager.queryEvents(rangeStart, now)
            if (events != null) {
                val activeStarts = HashMap<String, Long>()
                val event = UsageEvents.Event()
                fun flushActive(endTs: Long) {
                    for ((activePkg, startTs) in activeStarts) {
                        if (endTs > startTs && (endTs - startTs) <= maxSessionMs) {
                            accumulateInterval(
                                startTs = startTs,
                                endTs = endTs,
                                dayStarts = dayStarts,
                                pkg = activePkg,
                                dailyScreenTimeMs = dailyScreenTimeMs,
                                weeklyAppTimeMs = weeklyAppTimeMs,
                            )
                        }
                    }
                    activeStarts.clear()
                }

                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    val ts = event.timeStamp
                    if (ts < rangeStart || ts > now) continue
                    val dayIdx = findDayIndex(ts, dayStarts)

                    when (event.eventType) {
                        UsageEvents.Event.KEYGUARD_HIDDEN -> {
                            dailyKeyguardUnlocks[dayIdx]++
                        }

                        UsageEvents.Event.SCREEN_INTERACTIVE -> {
                            dailyScreenOnCounts[dayIdx]++
                        }

                        UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                        UsageEvents.Event.KEYGUARD_SHOWN,
                        UsageEvents.Event.DEVICE_SHUTDOWN,
                        -> {
                            flushActive(ts)
                        }

                        UsageEvents.Event.ACTIVITY_RESUMED -> {
                            val pkg = event.packageName ?: continue
                            if (pkg != context.packageName && pkg in launchablePackages) {
                                activeStarts.putIfAbsent(pkg, ts)
                            }
                        }

                        UsageEvents.Event.ACTIVITY_PAUSED,
                        UsageEvents.Event.ACTIVITY_STOPPED,
                        -> {
                            val pkg = event.packageName ?: continue
                            val startTs = activeStarts.remove(pkg) ?: continue
                            if (ts > startTs) {
                                val cappedEnd = minOf(ts, startTs + maxSessionMs)
                                accumulateInterval(
                                    startTs = startTs,
                                    endTs = cappedEnd,
                                    dayStarts = dayStarts,
                                    pkg = pkg,
                                    dailyScreenTimeMs = dailyScreenTimeMs,
                                    weeklyAppTimeMs = weeklyAppTimeMs,
                                )
                            }
                        }
                    }
                }

                flushActive(now)
            }
        } catch (_: Exception) {
            // Fallback below if queryEvents is restricted on this device
        }

        // Fallback to INTERVAL_DAILY stats if queryEvents yielded no screen time
        if (dailyScreenTimeMs.all { it == 0L }) {
            for (dayIdx in 0 until DAYS_COUNT) {
                val start = dayStarts[dayIdx]
                val end = if (dayIdx == DAYS_COUNT - 1) now else dayStarts[dayIdx + 1]
                val stats = runCatching {
                    usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
                }.getOrNull().orEmpty()
                var dayTotal = 0L
                for (stat in stats) {
                    val pkg = stat.packageName ?: continue
                    if (pkg == context.packageName || pkg !in launchablePackages) continue
                    val fg = stat.totalTimeInForeground
                    if (fg > 0L) {
                        dayTotal += fg
                        weeklyAppTimeMs[pkg] = (weeklyAppTimeMs[pkg] ?: 0L) + fg
                    }
                }
                dailyScreenTimeMs[dayIdx] = dayTotal
            }
        }

        val shortFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val fullFmt = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
        val useKeyguardCounts = dailyKeyguardUnlocks.any { it > 0 }

        val days = List(DAYS_COUNT) { idx ->
            val date = Date(dayStarts[idx])
            val unlocks = if (useKeyguardCounts) dailyKeyguardUnlocks[idx] else dailyScreenOnCounts[idx]
            DailyUsageSummary(
                dayStartMs = dayStarts[idx],
                dayShortLabel = shortFmt.format(date),
                dayFullLabel = fullFmt.format(date),
                totalScreenTimeMs = dailyScreenTimeMs[idx],
                unlockCount = unlocks,
            )
        }

        val pm = context.packageManager
        val topApps = weeklyAppTimeMs.entries
            .asSequence()
            .filter { it.value > 0L && !HiddenSpaceStorage.isHiddenPackage(context, it.key) }
            .sortedByDescending { it.value }
            .take(5)
            .map { (pkg, timeMs) ->
                TopAppUsage(
                    packageName = pkg,
                    appLabel = resolveAppLabel(pm, pkg),
                    totalTimeMs = timeMs,
                )
            }
            .toList()

        val totalWeekMs = days.sumOf { it.totalScreenTimeMs }
        val activeDays = days.count { it.totalScreenTimeMs > 0L }.coerceAtLeast(1)
        val totalUnlocks = days.sumOf { it.unlockCount }

        return WeeklyUsageReport(
            days = days,
            topApps = topApps,
            totalWeekScreenTimeMs = totalWeekMs,
            averageDailyScreenTimeMs = totalWeekMs / activeDays,
            totalWeekUnlocks = totalUnlocks,
        )
    }

    private fun buildDayStarts(nowMs: Long): LongArray {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val starts = LongArray(DAYS_COUNT)
        for (idx in DAYS_COUNT - 1 downTo 0) {
            starts[idx] = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return starts
    }

    private fun findDayIndex(ts: Long, dayStarts: LongArray): Int {
        for (idx in DAYS_COUNT - 1 downTo 0) {
            if (ts >= dayStarts[idx]) return idx
        }
        return 0
    }

    private fun accumulateInterval(
        startTs: Long,
        endTs: Long,
        dayStarts: LongArray,
        pkg: String,
        dailyScreenTimeMs: LongArray,
        weeklyAppTimeMs: HashMap<String, Long>,
    ) {
        var cursor = startTs
        while (cursor < endTs) {
            val dayIdx = findDayIndex(cursor, dayStarts)
            val nextBoundary = if (dayIdx + 1 < DAYS_COUNT) {
                dayStarts[dayIdx + 1]
            } else {
                dayStarts[dayIdx] + DAY_MS
            }
            val segmentEnd = minOf(endTs, nextBoundary)
            val delta = (segmentEnd - cursor).coerceAtLeast(0L)
            dailyScreenTimeMs[dayIdx] += delta
            weeklyAppTimeMs[pkg] = (weeklyAppTimeMs[pkg] ?: 0L) + delta
            cursor = segmentEnd
        }
    }

    private fun startOfDayMillis(timeMs: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun queryLaunchablePackages(context: Context): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        return runCatching {
            context.packageManager.queryIntentActivities(intent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .toHashSet()
        }.getOrDefault(emptySet())
    }

    private fun resolveAppLabel(pm: PackageManager, packageName: String): String {
        return runCatching {
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        }.getOrDefault(packageName)
    }

    private fun emptyReport(): WeeklyUsageReport {
        val todayStart = startOfDayMillis(System.currentTimeMillis())
        val shortFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val fullFmt = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
        val days = List(DAYS_COUNT) { idx ->
            val ts = todayStart - (DAYS_COUNT - 1 - idx) * DAY_MS
            val date = Date(ts)
            DailyUsageSummary(
                dayStartMs = ts,
                dayShortLabel = shortFmt.format(date),
                dayFullLabel = fullFmt.format(date),
                totalScreenTimeMs = 0L,
                unlockCount = 0,
            )
        }
        return WeeklyUsageReport(
            days = days,
            topApps = emptyList(),
            totalWeekScreenTimeMs = 0L,
            averageDailyScreenTimeMs = 0L,
            totalWeekUnlocks = 0,
        )
    }
}
