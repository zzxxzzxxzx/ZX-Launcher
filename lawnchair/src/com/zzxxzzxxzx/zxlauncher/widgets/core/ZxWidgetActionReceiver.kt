package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.annotation.Keep
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultRepository
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxHabitCountdownWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxNowPlayingWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxQuickNoteWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxScreenTimeWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxSmartStackWidgetProvider
import kotlinx.coroutines.delay

/**
 * Non-exported receiver handling internal interactive widget broadcasts so exported
 * [android.appwidget.AppWidgetProvider] components only accept system APPWIDGET_UPDATE intents.
 */
@Keep
class ZxWidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val appContext = context.applicationContext
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )

        when (action) {
            BaseZxWidgetProvider.ACTION_MANUAL_REFRESH -> {
                val pendingResult = runCatching { goAsync() }.getOrNull()
                WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                        WidgetUpdateScheduler.refreshSingleWidgetSuspend(appContext, appWidgetId)
                    } else {
                        WidgetUpdateScheduler.refreshAllWidgetsSuspend(
                            context = appContext,
                            onlyAutoEligible = false,
                        )
                    }
                }
            }

            ZxScreenTimeWidgetProvider.ACTION_TOGGLE_FOCUS_MODE -> {
                ZXHaptics.widgetToggleClick(context)
                val pendingResult = runCatching { goAsync() }.getOrNull()
                WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                    val current = AppWellbeingStorage.ensureLoaded(appContext)
                    AppWellbeingStorage.setFocusModeEnabled(appContext, !current.focusModeEnabled)
                    WidgetUpdateScheduler.refreshScreenTimeWidgetsSuspend(appContext)
                }
            }

            ZxHabitCountdownWidgetProvider.ACTION_TOGGLE_HABIT_CHECKIN -> {
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                ZXHaptics.widgetToggleClick(context)
                val pendingResult = runCatching { goAsync() }.getOrNull()
                WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                    HabitCountdownStorage.toggleHabitCheckInToday(appContext, appWidgetId)
                    WidgetUpdateScheduler.refreshSingleWidgetSuspend(appContext, appWidgetId)
                }
            }

            ZxNowPlayingWidgetProvider.ACTION_MEDIA_PREV,
            ZxNowPlayingWidgetProvider.ACTION_MEDIA_PLAY_PAUSE,
            ZxNowPlayingWidgetProvider.ACTION_MEDIA_NEXT,
            -> {
                ZXHaptics.widgetToggleClick(context)
                val pendingResult = runCatching { goAsync() }.getOrNull()
                WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                    when (action) {
                        ZxNowPlayingWidgetProvider.ACTION_MEDIA_PREV ->
                            ZxNowPlayingHelper.dispatchPrevious(appContext)
                        ZxNowPlayingWidgetProvider.ACTION_MEDIA_PLAY_PAUSE ->
                            ZxNowPlayingHelper.dispatchPlayPause(appContext)
                        ZxNowPlayingWidgetProvider.ACTION_MEDIA_NEXT ->
                            ZxNowPlayingHelper.dispatchNext(appContext)
                    }
                    delay(220L)
                    WidgetUpdateScheduler.refreshNowPlayingWidgetsSuspend(appContext)
                }
            }

            ZxQuickNoteWidgetProvider.ACTION_TOGGLE_TODO -> {
                val noteId = intent.getStringExtra(ZxQuickNoteWidgetProvider.EXTRA_VAULT_NOTE_ID)
                if (noteId.isNullOrBlank()) return
                ZXHaptics.widgetToggleClick(context)
                val pendingResult = runCatching { goAsync() }.getOrNull()
                WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                    SmartVaultRepository.toggleNoteDone(appContext, noteId)
                    WidgetUpdateScheduler.refreshQuickNoteWidgetsSuspend(appContext)
                }
            }

            ZxSmartStackWidgetProvider.ACTION_SMART_STACK_PREV,
            ZxSmartStackWidgetProvider.ACTION_SMART_STACK_NEXT,
            -> {
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                ZXHaptics.widgetToggleClick(context)
                val pendingResult = runCatching { goAsync() }.getOrNull()
                WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                    val state = ZxWidgetPreferences.getSmartStackState(appContext, appWidgetId)
                    val enabledCards = ZxWidgetPreferences.getSmartStackEnabledCards(appContext, appWidgetId)
                    val current = SmartStackCardType.fromIndex(state.cardIndex)
                    val target = if (action == ZxSmartStackWidgetProvider.ACTION_SMART_STACK_NEXT) {
                        SmartStackPolicy.nextCard(current, enabledCards)
                    } else {
                        SmartStackPolicy.previousCard(current, enabledCards)
                    }
                    ZxWidgetPreferences.setSmartStackCard(
                        context = appContext,
                        appWidgetId = appWidgetId,
                        cardIndex = target.index,
                        manualSwitchElapsedMs = SystemClock.elapsedRealtime(),
                    )
                    WidgetUpdateScheduler.refreshSingleWidgetSuspend(appContext, appWidgetId)
                }
            }

            ZxSmartStackWidgetProvider.ACTION_SMART_STACK_TOGGLE_AUTO -> {
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                ZXHaptics.widgetToggleClick(context)
                val pendingResult = runCatching { goAsync() }.getOrNull()
                WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                    ZxWidgetPreferences.toggleSmartStackAutoContext(appContext, appWidgetId)
                    WidgetUpdateScheduler.refreshSingleWidgetSuspend(appContext, appWidgetId)
                }
            }

            ZxSmartStackWidgetProvider.ACTION_SMART_STACK_HABIT_CHECKIN -> {
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                val habitWidgetId = intent.getIntExtra(
                    ZxSmartStackWidgetProvider.EXTRA_HABIT_WIDGET_ID,
                    appWidgetId,
                )
                ZXHaptics.widgetToggleClick(context)
                val pendingResult = runCatching { goAsync() }.getOrNull()
                WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                    HabitCountdownStorage.toggleHabitCheckInToday(appContext, habitWidgetId)
                    WidgetUpdateScheduler.refreshSingleWidgetSuspend(appContext, habitWidgetId)
                    WidgetUpdateScheduler.refreshSmartStackWidgetsSuspend(appContext)
                }
            }

            ZxSmartStackWidgetProvider.ACTION_SMART_STACK_STOP_FOCUS -> {
                ZXHaptics.widgetToggleClick(context)
                com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionService.stopSession(appContext)
            }
        }
    }
}
