package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppUsageStatsHelper
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionPolicy
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionService
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetActionReceiver
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo
import java.util.concurrent.TimeUnit

@Keep
class ZxScreenTimeWidgetProvider : BaseZxWidgetProvider() {

    override suspend fun buildRemoteViewsSuspend(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_screen_time)
        val wellbeing = AppWellbeingStorage.ensureLoaded(context)
        val session = FocusSessionService.state.value
        val hasPerm = AppUsageStatsHelper.hasUsageStatsPermission(context)

        val focusActive = session.isActive || wellbeing.focusModeEnabled
        views.setInt(
            R.id.zx_screen_time_focus_btn,
            "setBackgroundResource",
            if (focusActive) {
                R.drawable.zx_widget_primary_pill_ripple
            } else {
                R.drawable.zx_widget_tonal_chip_ripple
            },
        )
        views.setTextColor(
            R.id.zx_screen_time_focus_btn,
            ContextCompat.getColor(
                context,
                if (focusActive) R.color.zx_widget_on_primary else R.color.zx_widget_on_secondary_container,
            ),
        )
        views.setTextViewText(
            R.id.zx_screen_time_focus_btn,
            when {
                session.isActive -> {
                    val mmss = FocusSessionPolicy.formatRemainingMmSs(session.remainingSeconds)
                    context.getString(R.string.zx_focus_session_pill_running, mmss)
                }
                wellbeing.focusModeEnabled -> context.getString(R.string.zx_widget_focus_on_pill)
                else -> context.getString(R.string.zx_widget_focus_off_pill)
            },
        )
        views.setOnClickPendingIntent(
            R.id.zx_screen_time_focus_btn,
            if (session.isActive) {
                ZxWidgetSystemInfo.focusSessionPendingIntent(context)
            } else {
                toggleFocusPendingIntent(context, appWidgetId)
            },
        )

        if (!hasPerm) {
            views.setTextViewText(
                R.id.zx_screen_time_total,
                context.getString(R.string.zx_widget_screen_time_grant_title),
            )
            views.setTextViewTextSize(R.id.zx_screen_time_total, TypedValue.COMPLEX_UNIT_SP, 16f)
            views.setTextViewText(
                R.id.zx_screen_time_top_apps,
                context.getString(R.string.zx_widget_screen_time_grant_desc),
            )
            views.setOnClickPendingIntent(
                R.id.zx_screen_time_target,
                openWeeklyReportPendingIntent(context),
            )
            return views
        }

        views.setTextViewTextSize(R.id.zx_screen_time_total, TypedValue.COMPLEX_UNIT_SP, 24f)
        val usageMap = AppUsageStatsHelper.getTodayUsageMapMs(context)
            .filterKeys { it != context.packageName }
        val totalMs = usageMap.values.sum()
        views.setTextViewText(R.id.zx_screen_time_total, formatCompactDuration(context, totalMs))

        val pm = context.packageManager
        val topEntries = usageMap.entries
            .filter { (pkg, ms) -> ms >= 60_000L && pm.getLaunchIntentForPackage(pkg) != null }
            .sortedByDescending { it.value }
            .take(3)

        val topText = if (topEntries.isEmpty()) {
            context.getString(R.string.zx_widget_screen_time_no_usage)
        } else {
            topEntries.joinToString(" • ") { (pkg, ms) ->
                val label = resolveAppLabel(pm, pkg)
                "$label ${formatCompactDuration(context, ms)}"
            }
        }
        views.setTextViewText(R.id.zx_screen_time_top_apps, topText)
        views.setOnClickPendingIntent(
            R.id.zx_screen_time_target,
            openWeeklyReportPendingIntent(context),
        )
        return views
    }

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_screen_time)
        views.setTextViewText(R.id.zx_screen_time_total, formatCompactDuration(context, 0L))
        views.setTextViewText(
            R.id.zx_screen_time_focus_btn,
            context.getString(R.string.zx_widget_focus_off_pill),
        )
        views.setTextViewText(
            R.id.zx_screen_time_top_apps,
            context.getString(R.string.zx_widget_screen_time_no_usage),
        )
        views.setOnClickPendingIntent(
            R.id.zx_screen_time_target,
            openWeeklyReportPendingIntent(context),
        )
        views.setOnClickPendingIntent(
            R.id.zx_screen_time_focus_btn,
            toggleFocusPendingIntent(context, appWidgetId),
        )
        return views
    }

    private fun resolveAppLabel(pm: PackageManager, pkg: String): String {
        return runCatching {
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))
    }

    private fun formatCompactDuration(context: Context, millis: Long): String {
        val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(millis).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes > 0L -> context.getString(R.string.zx_widget_duration_hm, hours, minutes)
            hours > 0L -> context.getString(R.string.zx_widget_duration_h, hours)
            else -> context.getString(R.string.zx_widget_duration_m, minutes)
        }
    }

    private fun toggleFocusPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, ZxWidgetActionReceiver::class.java).apply {
            action = ACTION_TOGGLE_FOCUS_MODE
            data = Uri.parse("zxwidget://focus-toggle/$appWidgetId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            RC_TOGGLE_FOCUS_BASE + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openWeeklyReportPendingIntent(context: Context): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("zxlauncher://settings/weekly-usage-report")).apply {
            `package` = context.packageName
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            RC_OPEN_REPORT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_TOGGLE_FOCUS_MODE =
            "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_SCREEN_TIME_TOGGLE_FOCUS"
        private const val RC_TOGGLE_FOCUS_BASE = 2900
        private const val RC_OPEN_REPORT = 2899
    }
}
