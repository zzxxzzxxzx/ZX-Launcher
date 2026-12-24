package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultRepository
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppUsageStatsHelper
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.SmartStackCardType
import com.zzxxzzxxzx.zxlauncher.widgets.core.SmartStackPolicy
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxNowPlayingHelper
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetActionReceiver
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 13th native widget: Smart Stack combining Glance, Now Playing, Battery, Screen Time,
 * Calendar, and Quick Note into one compact swipe/tap-to-switch Material You card with
 * zero-idle-drain Smart Context auto-switching.
 */
@Keep
class ZxSmartStackWidgetProvider : BaseZxWidgetProvider() {

    override suspend fun buildRemoteViewsSuspend(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_smart_stack)
        val stackState = ZxWidgetPreferences.getSmartStackState(context, appWidgetId)
        val manualCard = SmartStackCardType.fromIndex(stackState.cardIndex)
        val battery = ZxWidgetSystemInfo.readBatteryState(context)
        val media = ZxNowPlayingHelper.readSnapshot(context)
        val wellbeing = AppWellbeingStorage.ensureLoaded(context)

        val activeCard = SmartStackPolicy.resolveDisplayedCard(
            manualCard = manualCard,
            autoContextEnabled = stackState.autoContextEnabled,
            lastManualSwitchElapsedMs = stackState.lastManualSwitchElapsedMs,
            nowElapsedMs = SystemClock.elapsedRealtime(),
            isMediaPlaying = media.isPlaying,
            batteryPercent = battery.levelPercent,
            isCharging = battery.isCharging,
            focusModeEnabled = wellbeing.focusModeEnabled,
        )

        val totalCards = SmartStackCardType.entries.size
        views.setTextViewText(
            R.id.zx_stack_page_indicator,
            "${activeCard.index + 1}/$totalCards",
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

        when (activeCard) {
            SmartStackCardType.GLANCE -> {
                val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                val dateText = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date())
                val chargeSuffix = if (battery.isCharging) " ⚡" else ""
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
                val statusLabel = context.getString(
                    if (battery.isCharging) R.string.zx_widget_battery_charging else R.string.zx_widget_battery_gauge_name,
                )
                views.setTextViewText(R.id.zx_stack_card_label, context.getString(R.string.zx_widget_battery_gauge_name))
                views.setTextViewText(R.id.zx_stack_primary_text, "${battery.levelPercent}%")
                views.setTextViewText(R.id.zx_stack_secondary_text, statusLabel)
                views.setOnClickPendingIntent(
                    R.id.zx_stack_body_target,
                    ZxWidgetSystemInfo.batterySettingsPendingIntent(context),
                )
            }
            SmartStackCardType.SCREEN_TIME -> {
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
                val linkedId = ZxWidgetPreferences.getLinkedVaultNoteId(context, appWidgetId)
                    ?: ZxWidgetPreferences.getDefaultPinnedVaultNoteId(context)
                val vaultNote = linkedId?.let { id ->
                    SmartVaultRepository.ensureLoaded(context).quickNotes.firstOrNull { it.id == id }
                } ?: SmartVaultRepository.ensureLoaded(context).quickNotes.firstOrNull()
                val noteText = vaultNote?.content
                    ?: ZxWidgetPreferences.getQuickNote(context, appWidgetId)
                views.setTextViewText(R.id.zx_stack_card_label, context.getString(R.string.zx_widget_quick_note_name))
                if (noteText.isNotBlank()) {
                    views.setTextViewText(R.id.zx_stack_primary_text, noteText)
                    views.setTextViewText(
                        R.id.zx_stack_secondary_text,
                        context.getString(R.string.zx_widget_stack_tap_to_edit),
                    )
                } else {
                    views.setTextViewText(
                        R.id.zx_stack_primary_text,
                        context.getString(R.string.zx_widget_quick_note_placeholder),
                    )
                    views.setTextViewText(
                        R.id.zx_stack_secondary_text,
                        context.getString(R.string.zx_widget_stack_tap_to_edit),
                    )
                }
                views.setOnClickPendingIntent(
                    R.id.zx_stack_body_target,
                    ZxWidgetSystemInfo.quickNoteEditorPendingIntent(context, appWidgetId),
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

    private fun stackActionPendingIntent(
        context: Context,
        action: String,
        appWidgetId: Int,
        baseRequestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, ZxWidgetActionReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("zxwidget://smart-stack/$action/$appWidgetId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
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
        private const val RC_PREV_BASE = 3200
        private const val RC_NEXT_BASE = 3300
        private const val RC_AUTO_BASE = 3400
        private const val RC_BODY_BASE = 3500
    }
}
