package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultRepository
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppUsageStatsHelper
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionPolicy
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionService
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.HabitCountdownMode
import com.zzxxzzxxzx.zxlauncher.widgets.core.HabitCountdownStorage
import com.zzxxzzxxzx.zxlauncher.widgets.core.SmartStackCardType
import com.zzxxzzxxzx.zxlauncher.widgets.core.SmartStackPolicy
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxNowPlayingHelper
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetActionReceiver
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo
import com.zzxxzzxxzx.zxlauncher.widgets.ui.ZxHabitCountdownEditorActivity
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 13th native widget: Material 3 Expressive customizable Smart Stack combining up to 8 cards:
 * Glance, Now Playing, Battery, Screen Time, Calendar, Quick Note, Habit & Countdown, and Focus Timer
 * with zero-idle-drain Smart Context auto-switching.
 */
@Keep
class ZxSmartStackWidgetProvider : BaseZxWidgetProvider() {

    override suspend fun buildRemoteViewsSuspend(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_smart_stack)
        val stackState = ZxWidgetPreferences.getSmartStackState(context, appWidgetId)
        val enabledCards = ZxWidgetPreferences.getSmartStackEnabledCards(context, appWidgetId)
        val manualCard = SmartStackCardType.fromIndex(stackState.cardIndex)
        val battery = ZxWidgetSystemInfo.readBatteryState(context)
        val media = ZxNowPlayingHelper.readSnapshot(context)
        val wellbeing = AppWellbeingStorage.ensureLoaded(context)
        val focusSession = FocusSessionService.state.value
        val (minWidthDp, _) = readWidgetSizeDp(context, appWidgetId)
        val isCompactWidth = minWidthDp in 1..209

        val activeCard = SmartStackPolicy.resolveDisplayedCard(
            manualCard = manualCard,
            autoContextEnabled = stackState.autoContextEnabled,
            lastManualSwitchElapsedMs = stackState.lastManualSwitchElapsedMs,
            nowElapsedMs = SystemClock.elapsedRealtime(),
            isMediaPlaying = media.isPlaying,
            batteryPercent = battery.levelPercent,
            isCharging = battery.isCharging,
            focusModeEnabled = wellbeing.focusModeEnabled,
            enabledCards = enabledCards,
            isFocusSessionRunning = focusSession.isActive,
        )

        val posInEnabled = enabledCards.indexOf(activeCard).takeIf { it >= 0 } ?: 0
        views.setTextViewText(
            R.id.zx_stack_page_indicator,
            "${posInEnabled + 1}/${enabledCards.size}",
        )
        views.setViewVisibility(
            R.id.zx_stack_auto_badge,
            if (isCompactWidth) View.GONE else View.VISIBLE,
        )
        views.setTextViewText(
            R.id.zx_stack_auto_badge,
            context.getString(
                if (stackState.autoContextEnabled) {
                    R.string.zx_widget_stack_auto_on
                } else {
                    R.string.zx_widget_stack_auto_off
                },
            ),
        )
        views.setInt(
            R.id.zx_stack_auto_badge,
            "setBackgroundResource",
            if (stackState.autoContextEnabled) {
                R.drawable.zx_widget_tertiary_pill_ripple
            } else {
                R.drawable.zx_widget_tonal_chip_ripple
            },
        )
        views.setTextColor(
            R.id.zx_stack_auto_badge,
            ContextCompat.getColor(
                context,
                if (stackState.autoContextEnabled) {
                    R.color.zx_widget_on_tertiary_container
                } else {
                    R.color.zx_widget_on_secondary_container
                },
            ),
        )
        views.setOnClickPendingIntent(
            R.id.zx_stack_prev_btn,
            stackActionPendingIntent(context, ACTION_SMART_STACK_PREV, appWidgetId, RC_PREV_BASE),
        )
        views.setOnClickPendingIntent(
            R.id.zx_stack_next_btn,
            stackActionPendingIntent(context, ACTION_SMART_STACK_NEXT, appWidgetId, RC_NEXT_BASE),
        )
        views.setOnClickPendingIntent(
            R.id.zx_stack_auto_badge,
            stackActionPendingIntent(context, ACTION_SMART_STACK_TOGGLE_AUTO, appWidgetId, RC_AUTO_BASE),
        )

        // Default optional widgets hidden; specific cards opt in below.
        views.setViewVisibility(R.id.zx_stack_progress, View.GONE)
        views.setViewVisibility(R.id.zx_stack_action_pill, View.GONE)

        when (activeCard) {
            SmartStackCardType.GLANCE -> {
                applyBadgeStyle(
                    context,
                    views,
                    R.drawable.zx_widget_primary_container_pill_bg,
                    R.color.zx_widget_on_primary_container,
                )
                val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                val dateText = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date())
                val chargeSuffix = if (battery.isCharging) " • ${context.getString(R.string.zx_widget_battery_charging)}" else ""
                views.setTextViewText(R.id.zx_stack_card_label, context.getString(R.string.zx_minimal_glance_name))
                views.setTextViewText(R.id.zx_stack_primary_text, timeText)
                views.setTextViewText(
                    R.id.zx_stack_secondary_text,
                    "$dateText • ${battery.levelPercent}%$chargeSuffix",
                )
                views.setOnClickPendingIntent(
                    R.id.zx_stack_body_target,
                    ZxWidgetSystemInfo.clockPendingIntent(context),
                )
            }

            SmartStackCardType.NOW_PLAYING -> {
                applyBadgeStyle(
                    context,
                    views,
                    R.drawable.zx_widget_tertiary_container_pill_bg,
                    R.color.zx_widget_on_tertiary_container,
                )
                views.setTextViewText(R.id.zx_stack_card_label, context.getString(R.string.zx_widget_now_playing_name))
                if (media.isActive && media.title.isNotBlank()) {
                    views.setTextViewText(R.id.zx_stack_primary_text, media.title)
                    views.setTextViewText(
                        R.id.zx_stack_secondary_text,
                        media.artist.ifBlank { context.getString(R.string.zx_widget_now_playing_idle_title) },
                    )
                } else {
                    views.setTextViewText(
                        R.id.zx_stack_primary_text,
                        context.getString(R.string.zx_widget_now_playing_idle_title),
                    )
                    views.setTextViewText(
                        R.id.zx_stack_secondary_text,
                        context.getString(R.string.zx_widget_stack_tap_to_open),
                    )
                }
                val launchIntent = media.packageName?.let { pkg ->
                    context.packageManager.getLaunchIntentForPackage(pkg)
                }
                val clickPi = if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    PendingIntent.getActivity(
                        context,
                        RC_BODY_BASE + appWidgetId,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                } else {
                    ZxWidgetSystemInfo.launcherSettingsPendingIntent(context)
                }
                views.setOnClickPendingIntent(R.id.zx_stack_body_target, clickPi)
            }

            SmartStackCardType.BATTERY -> {
                val isLow = !battery.isCharging && battery.levelPercent in 1 until SmartStackPolicy.LOW_BATTERY_THRESHOLD_PERCENT
                applyBadgeStyle(
                    context,
                    views,
                    when {
                        isLow -> R.drawable.zx_widget_error_pill_bg
                        battery.isCharging -> R.drawable.zx_widget_tertiary_container_pill_bg
                        else -> R.drawable.zx_widget_secondary_container_pill_bg
                    },
                    when {
                        isLow -> R.color.zx_widget_on_error_container
                        battery.isCharging -> R.color.zx_widget_on_tertiary_container
                        else -> R.color.zx_widget_on_secondary_container
                    },
                )
                val statusLabel = when {
                    battery.isCharging -> context.getString(R.string.zx_widget_battery_charging)
                    isLow -> context.getString(R.string.zx_widget_battery_low)
                    else -> context.getString(R.string.zx_widget_battery_ready)
                }
                views.setTextViewText(R.id.zx_stack_card_label, context.getString(R.string.zx_widget_battery_gauge_name))
                views.setTextViewText(R.id.zx_stack_primary_text, "${battery.levelPercent}%")
                views.setTextViewText(R.id.zx_stack_secondary_text, statusLabel)
                showProgress(
                    context = context,
                    views = views,
                    progress = battery.levelPercent,
                    tintColorRes = when {
                        isLow -> R.color.zx_widget_error
                        battery.isCharging -> R.color.zx_widget_tertiary
                        else -> R.color.zx_widget_primary
                    },
                )
                views.setOnClickPendingIntent(
                    R.id.zx_stack_body_target,
                    ZxWidgetSystemInfo.batterySettingsPendingIntent(context),
                )
            }

            SmartStackCardType.SCREEN_TIME -> {
                applyBadgeStyle(
                    context,
                    views,
                    if (wellbeing.focusModeEnabled) {
                        R.drawable.zx_widget_primary_container_pill_bg
                    } else {
                        R.drawable.zx_widget_secondary_container_pill_bg
                    },
                    if (wellbeing.focusModeEnabled) {
                        R.color.zx_widget_on_primary_container
                    } else {
                        R.color.zx_widget_on_secondary_container
                    },
                )
                views.setTextViewText(R.id.zx_stack_card_label, context.getString(R.string.zx_widget_screen_time_header))
                val hasPerm = AppUsageStatsHelper.hasUsageStatsPermission(context)
                if (hasPerm) {
                    val totalMs = AppUsageStatsHelper.getTodayUsageMapMs(context)
                        .filterKeys { it != context.packageName }
                        .values
                        .sum()
                    val mins = TimeUnit.MILLISECONDS.toMinutes(totalMs).coerceAtLeast(0L)
                    val h = mins / 60L
                    val m = mins % 60L
                    val durationStr = when {
                        h > 0L && m > 0L -> context.getString(R.string.zx_widget_duration_hm, h, m)
                        h > 0L -> context.getString(R.string.zx_widget_duration_h, h)
                        else -> context.getString(R.string.zx_widget_duration_m, m)
                    }
                    views.setTextViewText(R.id.zx_stack_primary_text, durationStr)
                    showProgress(
                        context = context,
                        views = views,
                        progress = ((mins * 100L) / 360L).toInt().coerceIn(0, 100),
                        tintColorRes = R.color.zx_widget_primary,
                    )
                } else {
                    views.setTextViewText(
                        R.id.zx_stack_primary_text,
                        context.getString(R.string.zx_widget_screen_time_grant_title),
                    )
                }
                views.setTextViewText(
                    R.id.zx_stack_secondary_text,
                    context.getString(
                        if (wellbeing.focusModeEnabled) R.string.zx_widget_focus_on_pill else R.string.zx_widget_focus_off_pill,
                    ),
                )
                val reportIntent = Intent(Intent.ACTION_VIEW, Uri.parse("zxlauncher://settings/weekly-usage-report")).apply {
                    `package` = context.packageName
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                views.setOnClickPendingIntent(
                    R.id.zx_stack_body_target,
                    PendingIntent.getActivity(
                        context,
                        RC_BODY_BASE + appWidgetId,
                        reportIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }

            SmartStackCardType.CALENDAR -> {
                applyBadgeStyle(
                    context,
                    views,
                    R.drawable.zx_widget_primary_container_pill_bg,
                    R.color.zx_widget_on_primary_container,
                )
                val dayName = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date())
                val dateFull = SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(Date())
                views.setTextViewText(R.id.zx_stack_card_label, context.getString(R.string.zx_widget_calendar_card_name))
                views.setTextViewText(R.id.zx_stack_primary_text, dayName)
                views.setTextViewText(R.id.zx_stack_secondary_text, dateFull)
                views.setOnClickPendingIntent(
                    R.id.zx_stack_body_target,
                    ZxWidgetSystemInfo.calendarPendingIntent(context),
                )
            }

            SmartStackCardType.QUICK_NOTE -> {
                applyBadgeStyle(
                    context,
                    views,
                    R.drawable.zx_widget_secondary_container_pill_bg,
                    R.color.zx_widget_on_secondary_container,
                )
                val linkedId = ZxWidgetPreferences.getLinkedVaultNoteId(context, appWidgetId)
                    ?: ZxWidgetPreferences.getDefaultPinnedVaultNoteId(context)
                val vaultNote = linkedId?.let { id ->
                    SmartVaultRepository.ensureLoaded(context).quickNotes.firstOrNull { it.id == id }
                } ?: SmartVaultRepository.ensureLoaded(context).quickNotes.firstOrNull()
                val noteText = vaultNote?.content
                    ?: ZxWidgetPreferences.getQuickNote(context, appWidgetId)
                views.setTextViewText(R.id.zx_stack_card_label, context.getString(R.string.zx_widget_quick_note_name))
                views.setTextViewText(
                    R.id.zx_stack_primary_text,
                    if (noteText.isNotBlank()) noteText else context.getString(R.string.zx_widget_quick_note_placeholder),
                )
                views.setTextViewText(
                    R.id.zx_stack_secondary_text,
                    context.getString(R.string.zx_widget_stack_tap_to_edit),
                )
                views.setOnClickPendingIntent(
                    R.id.zx_stack_body_target,
                    ZxWidgetSystemInfo.quickNoteEditorPendingIntent(context, appWidgetId),
                )
            }

            SmartStackCardType.HABIT_COUNTDOWN -> {
                applyBadgeStyle(
                    context,
                    views,
                    R.drawable.zx_widget_tertiary_container_pill_bg,
                    R.color.zx_widget_on_tertiary_container,
                )
                val habitWidgetId = resolveHabitWidgetId(context, appWidgetId)
                val config = HabitCountdownStorage.getConfig(context, habitWidgetId)
                val today = LocalDate.now()
                views.setTextViewText(R.id.zx_stack_card_label, context.getString(R.string.zx_widget_habit_name))
                if (config.mode == HabitCountdownMode.DAILY_HABIT) {
                    val checked = HabitCountdownStorage.isCheckedToday(config, today)
                    val streak = HabitCountdownStorage.effectiveStreak(config, today)
                    val title = config.title.ifBlank { context.getString(R.string.zx_widget_habit_default_title) }
                    views.setTextViewText(R.id.zx_stack_primary_text, title)
                    views.setTextViewText(
                        R.id.zx_stack_secondary_text,
                        "${context.getString(R.string.zx_widget_habit_streak_short, streak)} • " +
                            context.getString(
                                if (checked) R.string.zx_widget_habit_checked_today else R.string.zx_widget_habit_tap_to_checkin,
                            ),
                    )
                    views.setViewVisibility(R.id.zx_stack_action_pill, View.VISIBLE)
                    views.setTextViewText(
                        R.id.zx_stack_action_pill,
                        context.getString(
                            if (checked) R.string.zx_widget_habit_done_short else R.string.zx_widget_habit_checkin_short,
                        ),
                    )
                    views.setOnClickPendingIntent(
                        R.id.zx_stack_action_pill,
                        stackActionPendingIntent(
                            context = context,
                            action = ACTION_SMART_STACK_HABIT_CHECKIN,
                            appWidgetId = appWidgetId,
                            baseRequestCode = RC_HABIT_BASE,
                            extraHabitWidgetId = habitWidgetId,
                        ),
                    )
                } else {
                    val days = HabitCountdownStorage.daysUntilTarget(config, today)
                    val title = config.title.ifBlank { context.getString(R.string.zx_widget_countdown_default_title) }
                    val metric = when {
                        days == null -> "--"
                        days > 0L -> context.getString(R.string.zx_widget_countdown_d_minus, days)
                        days == 0L -> context.getString(R.string.zx_widget_countdown_today)
                        else -> context.getString(R.string.zx_widget_countdown_d_plus, -days)
                    }
                    views.setTextViewText(R.id.zx_stack_primary_text, "$metric • $title")
                    views.setTextViewText(
                        R.id.zx_stack_secondary_text,
                        config.targetDateIso.ifBlank { context.getString(R.string.zx_widget_habit_tap_to_configure) },
                    )
                }
                val editIntent = Intent(context, ZxHabitCountdownEditorActivity::class.java).apply {
                    data = Uri.parse("zxwidget://habit-edit/$habitWidgetId")
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, habitWidgetId)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                views.setOnClickPendingIntent(
                    R.id.zx_stack_body_target,
                    PendingIntent.getActivity(
                        context,
                        RC_BODY_BASE + appWidgetId,
                        editIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }

            SmartStackCardType.FOCUS_TIMER -> {
                applyBadgeStyle(
                    context,
                    views,
                    if (focusSession.isActive) {
                        R.drawable.zx_widget_primary_container_pill_bg
                    } else {
                        R.drawable.zx_widget_secondary_container_pill_bg
                    },
                    if (focusSession.isActive) {
                        R.color.zx_widget_on_primary_container
                    } else {
                        R.color.zx_widget_on_secondary_container
                    },
                )
                views.setTextViewText(R.id.zx_stack_card_label, context.getString(R.string.zx_focus_session_title))
                if (focusSession.isActive) {
                    val mmss = FocusSessionPolicy.formatRemainingMmSs(focusSession.remainingSeconds)
                    views.setTextViewText(R.id.zx_stack_primary_text, mmss)
                    views.setTextViewText(
                        R.id.zx_stack_secondary_text,
                        context.getString(
                            if (focusSession.isPaused) {
                                R.string.zx_focus_session_state_paused
                            } else {
                                R.string.zx_focus_session_state_running
                            },
                        ),
                    )
                    showProgress(
                        context = context,
                        views = views,
                        progress = FocusSessionPolicy.progressPercent(
                            focusSession.totalSeconds,
                            focusSession.remainingSeconds,
                        ),
                        tintColorRes = if (focusSession.isPaused) R.color.zx_widget_tertiary else R.color.zx_widget_primary,
                    )
                    views.setViewVisibility(R.id.zx_stack_action_pill, View.VISIBLE)
                    views.setTextViewText(R.id.zx_stack_action_pill, context.getString(R.string.zx_focus_session_stop))
                    views.setOnClickPendingIntent(
                        R.id.zx_stack_action_pill,
                        stackActionPendingIntent(context, ACTION_SMART_STACK_STOP_FOCUS, appWidgetId, RC_STOP_FOCUS_BASE),
                    )
                } else {
                    views.setTextViewText(R.id.zx_stack_primary_text, context.getString(R.string.zx_focus_session_state_ready))
                    views.setTextViewText(R.id.zx_stack_secondary_text, context.getString(R.string.zx_focus_session_subtitle))
                    views.setViewVisibility(R.id.zx_stack_action_pill, View.VISIBLE)
                    views.setTextViewText(R.id.zx_stack_action_pill, context.getString(R.string.zx_focus_session_start_short))
                    views.setOnClickPendingIntent(
                        R.id.zx_stack_action_pill,
                        ZxWidgetSystemInfo.focusSessionPendingIntent(context),
                    )
                }
                views.setOnClickPendingIntent(
                    R.id.zx_stack_body_target,
                    ZxWidgetSystemInfo.focusSessionPendingIntent(context),
                )
            }
        }

        return views
    }

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_smart_stack)
        val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val dateText = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date())
        views.setTextViewText(R.id.zx_stack_card_label, context.getString(R.string.zx_minimal_glance_name))
        views.setTextViewText(R.id.zx_stack_primary_text, timeText)
        views.setTextViewText(R.id.zx_stack_secondary_text, dateText)
        views.setTextViewText(R.id.zx_stack_page_indicator, "1/${SmartStackCardType.entries.size}")
        views.setViewVisibility(R.id.zx_stack_progress, View.GONE)
        views.setViewVisibility(R.id.zx_stack_action_pill, View.GONE)
        views.setOnClickPendingIntent(
            R.id.zx_stack_prev_btn,
            stackActionPendingIntent(context, ACTION_SMART_STACK_PREV, appWidgetId, RC_PREV_BASE),
        )
        views.setOnClickPendingIntent(
            R.id.zx_stack_next_btn,
            stackActionPendingIntent(context, ACTION_SMART_STACK_NEXT, appWidgetId, RC_NEXT_BASE),
        )
        views.setOnClickPendingIntent(
            R.id.zx_stack_auto_badge,
            stackActionPendingIntent(context, ACTION_SMART_STACK_TOGGLE_AUTO, appWidgetId, RC_AUTO_BASE),
        )
        views.setOnClickPendingIntent(
            R.id.zx_stack_body_target,
            ZxWidgetSystemInfo.clockPendingIntent(context),
        )
        return views
    }

    private fun applyBadgeStyle(
        context: Context,
        views: RemoteViews,
        @DrawableRes bgRes: Int,
        @ColorRes textColorRes: Int,
    ) {
        views.setInt(R.id.zx_stack_card_label, "setBackgroundResource", bgRes)
        views.setTextColor(R.id.zx_stack_card_label, ContextCompat.getColor(context, textColorRes))
    }

    private fun showProgress(
        context: Context,
        views: RemoteViews,
        progress: Int,
        @ColorRes tintColorRes: Int,
    ) {
        views.setViewVisibility(R.id.zx_stack_progress, View.VISIBLE)
        views.setProgressBar(R.id.zx_stack_progress, 100, progress.coerceIn(0, 100), false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorStateList(
                R.id.zx_stack_progress,
                "setProgressTintList",
                ColorStateList.valueOf(ContextCompat.getColor(context, tintColorRes)),
            )
        }
    }

    private fun resolveHabitWidgetId(context: Context, fallbackWidgetId: Int): Int {
        val manager = AppWidgetManager.getInstance(context) ?: return fallbackWidgetId
        val ids = runCatching {
            manager.getAppWidgetIds(ComponentName(context, ZxHabitCountdownWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))
        return ids.firstOrNull() ?: fallbackWidgetId
    }

    private fun stackActionPendingIntent(
        context: Context,
        action: String,
        appWidgetId: Int,
        baseRequestCode: Int,
        extraHabitWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    ): PendingIntent {
        val intent = Intent(context, ZxWidgetActionReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("zxwidget://smart-stack/$action/$appWidgetId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            if (extraHabitWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                putExtra(EXTRA_HABIT_WIDGET_ID, extraHabitWidgetId)
            }
        }
        return PendingIntent.getBroadcast(
            context,
            baseRequestCode + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_SMART_STACK_PREV =
            "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_SMART_STACK_PREV"
        const val ACTION_SMART_STACK_NEXT =
            "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_SMART_STACK_NEXT"
        const val ACTION_SMART_STACK_TOGGLE_AUTO =
            "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_SMART_STACK_TOGGLE_AUTO"
        const val ACTION_SMART_STACK_HABIT_CHECKIN =
            "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_SMART_STACK_HABIT_CHECKIN"
        const val ACTION_SMART_STACK_STOP_FOCUS =
            "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_SMART_STACK_STOP_FOCUS"
        const val EXTRA_HABIT_WIDGET_ID = "extra_habit_widget_id"
        private const val RC_PREV_BASE = 3200
        private const val RC_NEXT_BASE = 3300
        private const val RC_AUTO_BASE = 3400
        private const val RC_BODY_BASE = 3500
        private const val RC_HABIT_BASE = 3600
        private const val RC_STOP_FOCUS_BASE = 3700
    }
}
