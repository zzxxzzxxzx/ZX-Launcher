package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.os.SystemClock
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import app.lawnchair.widget.zxglance.ZxMinimalGlanceProvider
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxNowPlayingWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxQuickNoteWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxScreenTimeWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.providers.ZxSmartStackWidgetProvider
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Coordinates energy-efficient updates for all Native Widgets using:
 * - Android's standard JobScheduler (periodic 15m / 30m / 1h intervals, Doze & Battery-Not-Low aware)
 * - Dynamic BroadcastReceiver strictly for ACTION_SCREEN_ON (Smart / Screen-On mode, zero wakeups while screen is off)
 * Never uses AlarmManager or ACTION_BATTERY_CHANGED polling.
 */
@Keep
object WidgetUpdateScheduler {

    const val JOB_ID_PERIODIC_REFRESH = 74081
    private const val THEME_REFRESH_DELAY_MS = 250L
    private const val SCREEN_ON_DEBOUNCE_MS = 1500L

    @Volatile
    private var lastScreenOnRefreshElapsedMs = 0L

    private val ioScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
    )

    @Volatile
    private var dynamicReceiver: BroadcastReceiver? = null

    @Volatile
    private var scheduledPeriodMillis: Long = -1L

    @Volatile
    private var deferredThemeRefreshJob: Job? = null

    fun sync(context: Context) {
        val appContext = context.applicationContext
        ioScope.launch {
            runCatching { syncInternal(appContext) }
        }
    }

    suspend fun syncSuspend(context: Context) {
        runCatching { syncInternal(context.applicationContext) }
    }

    /**
     * Defers refreshing installed ZX widgets after a Dark/Light Mode or theme change
     * so the main Launcher frame finishes re-theming smoothly first.
     * No-op when no ZX widgets are installed on the Home Screen.
     */
    fun scheduleDeferredThemeRefresh(
        context: Context,
        delayMs: Long = THEME_REFRESH_DELAY_MS,
    ) {
        val appContext = context.applicationContext
        synchronized(this) {
            deferredThemeRefreshJob?.cancel()
            deferredThemeRefreshJob = ioScope.launch {
                delay(delayMs.coerceIn(200L, 350L))
                val activeGroups = ZxWidgetRegistry.getAllActiveWidgetIds(appContext)
                val glanceIds = ZxMinimalGlanceProvider.getWidgetIds(appContext)
                if (activeGroups.isEmpty() && glanceIds.isEmpty()) return@launch
                refreshAllWidgetsSuspend(
                    context = appContext,
                    onlyAutoEligible = false,
                    smartOnly = false,
                )
            }
        }
    }

    fun refreshAllWidgetsAsync(
        context: Context,
        onlyAutoEligible: Boolean = false,
        smartOnly: Boolean = false,
    ) {
        val appContext = context.applicationContext
        ioScope.launch {
            runCatching {
                refreshAllWidgetsSuspend(
                    context = appContext,
                    onlyAutoEligible = onlyAutoEligible,
                    smartOnly = smartOnly,
                )
            }
        }
    }

    fun runProviderUpdateAsync(
        context: Context,
        appWidgetIds: IntArray,
        provider: BaseZxWidgetProvider,
        pendingResult: BroadcastReceiver.PendingResult?,
    ) {
        if (appWidgetIds.isEmpty()) {
            runCatching { pendingResult?.finish() }
            return
        }
        val appContext = context.applicationContext
        val idsCopy = appWidgetIds.copyOf()
        ioScope.launch {
            try {
                val manager = AppWidgetManager.getInstance(appContext) ?: return@launch
                provider.updateWidgetsSuspend(appContext, manager, idsCopy)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    fun runAsyncWithPendingResult(
        pendingResult: BroadcastReceiver.PendingResult?,
        block: suspend () -> Unit,
    ) {
        ioScope.launch {
            try {
                runCatching { block() }
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    fun getActiveQuickNoteWidgetIds(context: Context): IntArray {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return IntArray(0)
        return runCatching {
            manager.getAppWidgetIds(ComponentName(appContext, ZxQuickNoteWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))
    }

    suspend fun refreshQuickNoteWidgetsSuspend(context: Context) {
        val appContext = context.applicationContext
        val ids = getActiveQuickNoteWidgetIds(appContext)
        if (ids.isNotEmpty()) {
            runCatching {
                val manager = AppWidgetManager.getInstance(appContext) ?: return
                ZxQuickNoteWidgetProvider().updateWidgetsSuspend(appContext, manager, ids)
            }
        }
        refreshSmartStackWidgetsSuspend(appContext)
    }

    fun refreshQuickNoteWidgetsAsync(context: Context) {
        val appContext = context.applicationContext
        ioScope.launch {
            refreshQuickNoteWidgetsSuspend(appContext)
        }
    }

    fun getActiveNowPlayingWidgetIds(context: Context): IntArray {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return IntArray(0)
        return runCatching {
            manager.getAppWidgetIds(ComponentName(appContext, ZxNowPlayingWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))
    }

    suspend fun refreshNowPlayingWidgetsSuspend(context: Context) {
        val appContext = context.applicationContext
        val ids = getActiveNowPlayingWidgetIds(appContext)
        if (ids.isNotEmpty()) {
            runCatching {
                val manager = AppWidgetManager.getInstance(appContext) ?: return
                ZxNowPlayingWidgetProvider().updateWidgetsSuspend(appContext, manager, ids)
            }
        }
        refreshSmartStackWidgetsSuspend(appContext)
    }

    fun refreshNowPlayingWidgetsAsync(context: Context) {
        val appContext = context.applicationContext
        ioScope.launch {
            refreshNowPlayingWidgetsSuspend(appContext)
        }
    }

    suspend fun refreshScreenTimeWidgetsSuspend(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val ids = runCatching {
            manager.getAppWidgetIds(ComponentName(appContext, ZxScreenTimeWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))
        if (ids.isNotEmpty()) {
            runCatching {
                ZxScreenTimeWidgetProvider().updateWidgetsSuspend(appContext, manager, ids)
            }
        }
        refreshSmartStackWidgetsSuspend(appContext)
    }

    suspend fun refreshSmartStackWidgetsSuspend(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val ids = runCatching {
            manager.getAppWidgetIds(ComponentName(appContext, ZxSmartStackWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))
        if (ids.isEmpty()) return
        runCatching {
            ZxSmartStackWidgetProvider().updateWidgetsSuspend(appContext, manager, ids)
        }
    }

    fun refreshScreenTimeWidgetsAsync(context: Context) {
        val appContext = context.applicationContext
        ioScope.launch {
            refreshScreenTimeWidgetsSuspend(appContext)
        }
    }

    fun deleteWidgetsConfigAsync(context: Context, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val appContext = context.applicationContext
        val idsCopy = appWidgetIds.copyOf()
        ioScope.launch {
            for (appWidgetId in idsCopy) {
                runCatching {
                    ZxWidgetPreferences.deleteWidgetConfig(appContext, appWidgetId)
                }
            }
        }
    }

    private suspend fun syncInternal(appContext: Context) {
        val activeGroups = ZxWidgetRegistry.getAllActiveWidgetIds(appContext)
        if (activeGroups.isEmpty()) {
            cancelPeriodicJob(appContext)
            unregisterDynamicReceiver(appContext)
            return
        }

        var needsSmartReceiver = false
        var shortestPeriodicMillis: Long? = null
        val smartBatterySaverActive = SmartBatterySaverManager.isPowerSavingActive(appContext)

        for ((_, ids) in activeGroups) {
            for (id in ids) {
                val configuredInterval = ZxWidgetPreferences.getEffectiveRefreshInterval(appContext, id)
                val interval = if (smartBatterySaverActive && configuredInterval != WidgetRefreshInterval.MANUAL_ONLY) {
                    WidgetRefreshInterval.SMART_SCREEN_ON
                } else {
                    configuredInterval
                }
                when (interval) {
                    WidgetRefreshInterval.SMART_SCREEN_ON -> {
                        needsSmartReceiver = true
                    }
                    WidgetRefreshInterval.MINUTES_15,
                    WidgetRefreshInterval.MINUTES_30,
                    WidgetRefreshInterval.HOUR_1,
                    -> {
                        val period = interval.periodicMillis ?: continue
                        if (shortestPeriodicMillis == null || period < shortestPeriodicMillis) {
                            shortestPeriodicMillis = period
                        }
                    }
                    WidgetRefreshInterval.MANUAL_ONLY -> Unit
                }
            }
        }

        if (needsSmartReceiver) {
            ensureDynamicReceiverRegistered(appContext)
        } else {
            unregisterDynamicReceiver(appContext)
        }

        if (shortestPeriodicMillis != null) {
            schedulePeriodicJob(appContext, shortestPeriodicMillis)
        } else {
            cancelPeriodicJob(appContext)
        }
    }

    suspend fun refreshAllWidgetsSuspend(
        context: Context,
        onlyAutoEligible: Boolean = false,
        smartOnly: Boolean = false,
    ) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val activeGroups = ZxWidgetRegistry.getAllActiveWidgetIds(appContext)
        val smartBatterySaverActive = SmartBatterySaverManager.isPowerSavingActive(appContext)

        for ((providerClass, ids) in activeGroups) {
            val filteredIds = buildList {
                for (id in ids) {
                    if (!onlyAutoEligible && !smartOnly) {
                        add(id)
                    } else {
                        val configuredInterval = ZxWidgetPreferences.getEffectiveRefreshInterval(appContext, id)
                        val interval = if (smartBatterySaverActive && configuredInterval != WidgetRefreshInterval.MANUAL_ONLY) {
                            WidgetRefreshInterval.SMART_SCREEN_ON
                        } else {
                            configuredInterval
                        }
                        val include = when {
                            smartOnly -> interval == WidgetRefreshInterval.SMART_SCREEN_ON
                            onlyAutoEligible -> interval != WidgetRefreshInterval.MANUAL_ONLY
                            else -> true
                        }
                        if (include) add(id)
                    }
                }
            }.toIntArray()

            if (filteredIds.isEmpty()) continue

            val provider = runCatching {
                providerClass.getDeclaredConstructor().newInstance()
            }.getOrNull() ?: continue

            runCatching {
                provider.updateWidgetsSuspend(appContext, manager, filteredIds)
            }
        }

        if (!smartOnly) {
            runCatching {
                ZxMinimalGlanceProvider.updateAllWidgets(appContext)
            }
        }
    }

    suspend fun refreshSingleWidgetSuspend(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val providerClass = ZxWidgetRegistry.resolveProviderForWidget(appContext, appWidgetId) ?: return
        val provider = runCatching {
            providerClass.getDeclaredConstructor().newInstance()
        }.getOrNull() ?: return
        runCatching {
            provider.updateWidgetsSuspend(appContext, manager, intArrayOf(appWidgetId))
        }
    }

    fun refreshSingleWidget(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext
        ioScope.launch {
            runCatching {
                refreshSingleWidgetSuspend(appContext, appWidgetId)
            }
        }
    }

    private fun schedulePeriodicJob(context: Context, periodMillis: Long) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        val existing = runCatching { scheduler.getPendingJob(JOB_ID_PERIODIC_REFRESH) }.getOrNull()
        if (existing != null && (scheduledPeriodMillis == periodMillis || existing.intervalMillis == periodMillis)) {
            scheduledPeriodMillis = periodMillis
            return
        }

        val jobInfo = JobInfo.Builder(
            JOB_ID_PERIODIC_REFRESH,
            ComponentName(context, ZxWidgetUpdateJobService::class.java),
        )
            .setPeriodic(periodMillis)
            .setRequiresBatteryNotLow(true)
            .setPersisted(false)
            .build()

        runCatching {
            scheduler.schedule(jobInfo)
            scheduledPeriodMillis = periodMillis
        }
    }

    private fun cancelPeriodicJob(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        runCatching { scheduler.cancel(JOB_ID_PERIODIC_REFRESH) }
        scheduledPeriodMillis = -1L
    }

    private fun ensureDynamicReceiverRegistered(context: Context) {
        if (dynamicReceiver != null) return
        synchronized(this) {
            if (dynamicReceiver != null) return
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    if (intent.action == Intent.ACTION_SCREEN_ON) {
                        val nowElapsed = SystemClock.elapsedRealtime()
                        if (lastScreenOnRefreshElapsedMs > 0L &&
                            nowElapsed - lastScreenOnRefreshElapsedMs < SCREEN_ON_DEBOUNCE_MS
                        ) {
                            return
                        }
                        lastScreenOnRefreshElapsedMs = nowElapsed
                        val appCtx = ctx.applicationContext
                        val pm = ctx.getSystemService(PowerManager::class.java)
                        val smartSaver = SmartBatterySaverManager.isPowerSavingActive(appCtx)
                        if (pm?.isPowerSaveMode == true && !smartSaver) return
                        ioScope.launch {
                            runCatching {
                                refreshAllWidgetsSuspend(appCtx, onlyAutoEligible = true, smartOnly = true)
                            }
                        }
                    }
                }
            }
            val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
            runCatching {
                ContextCompat.registerReceiver(
                    context,
                    receiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                dynamicReceiver = receiver
            }
        }
    }

    private fun unregisterDynamicReceiver(context: Context) {
        synchronized(this) {
            val receiver = dynamicReceiver ?: return
            runCatching { context.unregisterReceiver(receiver) }
            dynamicReceiver = null
        }
    }
}
