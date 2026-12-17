package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.HabitCountdownMode
import com.zzxxzzxxzx.zxlauncher.widgets.core.HabitCountdownStorage
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.ui.ZxHabitCountdownEditorActivity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Keep
class ZxHabitCountdownWidgetProvider : BaseZxWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TOGGLE_HABIT_CHECKIN) {
            val appWidgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            )
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                ZXHaptics.widgetToggleClick(context)
                val appContext = context.applicationContext
                val pendingResult = runCatching { goAsync() }.getOrNull()
                WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                    HabitCountdownStorage.toggleHabitCheckInToday(appContext, appWidgetId)
                    WidgetUpdateScheduler.refreshSingleWidgetSuspend(appContext, appWidgetId)
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (id in appWidgetIds) {
            HabitCountdownStorage.deleteConfig(context, id)
        }
    }

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_habit_countdown)
        val config = HabitCountdownStorage.getConfig(context, appWidgetId)
        val today = LocalDate.now()

        if (config.mode == HabitCountdownMode.DAILY_HABIT) {
            val checked = HabitCountdownStorage.isCheckedToday(config, today)
            val streak = HabitCountdownStorage.effectiveStreak(config, today)
            val title = config.title.ifBlank { context.getString(R.string.zx_widget_habit_default_title) }
            views.setTextViewText(R.id.zx_habit_badge, context.getString(R.string.zx_widget_habit_mode_habit))
            views.setTextViewText(R.id.zx_habit_title, title)
            views.setTextViewText(
                R.id.zx_habit_primary_metric,
                context.getString(R.string.zx_widget_habit_streak_short, streak),
            )
            views.setTextViewText(
                R.id.zx_habit_subtitle,
                context.getString(
                    if (checked) {
                        R.string.zx_widget_habit_checked_today
                    } else {
                        R.string.zx_widget_habit_tap_to_checkin
                    },
                ),
            )
            views.setViewVisibility(R.id.zx_habit_check_btn, View.VISIBLE)
            views.setTextViewText(R.id.zx_habit_check_btn, if (checked) "☑" else "☐")
            views.setOnClickPendingIntent(
                R.id.zx_habit_check_btn,
                toggleCheckInPendingIntent(context, appWidgetId),
            )
        } else {
            val days = HabitCountdownStorage.daysUntilTarget(config, today)
            val title = config.title.ifBlank { context.getString(R.string.zx_widget_countdown_default_title) }
            views.setTextViewText(R.id.zx_habit_badge, context.getString(R.string.zx_widget_habit_mode_countdown))
            views.setTextViewText(R.id.zx_habit_title, title)
            val primaryText = when {
                days == null -> "--"
                days > 0L -> context.getString(R.string.zx_widget_countdown_d_minus, days)
                days == 0L -> context.getString(R.string.zx_widget_countdown_today)
                else -> context.getString(R.string.zx_widget_countdown_d_plus, -days)
            }
            val dateLabel = runCatching {
                val parsed = LocalDate.parse(config.targetDateIso)
                parsed.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))
            }.getOrDefault(config.targetDateIso)

            views.setTextViewText(R.id.zx_habit_primary_metric, primaryText)
            views.setTextViewText(
                R.id.zx_habit_subtitle,
                dateLabel.ifBlank { context.getString(R.string.zx_widget_habit_tap_to_configure) },
            )
            views.setViewVisibility(R.id.zx_habit_check_btn, View.GONE)
        }

        views.setOnClickPendingIntent(
            R.id.zx_habit_target,
            editorPendingIntent(context, appWidgetId),
        )
        return views
    }

    private fun toggleCheckInPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, ZxHabitCountdownWidgetProvider::class.java).apply {
            action = ACTION_TOGGLE_HABIT_CHECKIN
            data = Uri.parse("zxwidget://habit-checkin/$appWidgetId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            RC_CHECKIN_BASE + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun editorPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, ZxHabitCountdownEditorActivity::class.java).apply {
            data = Uri.parse("zxwidget://habit-edit/$appWidgetId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            RC_EDIT_BASE + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_TOGGLE_HABIT_CHECKIN =
            "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_HABIT_TOGGLE_CHECKIN"
        private const val RC_CHECKIN_BASE = 3100
        private const val RC_EDIT_BASE = 3400
    }
}
