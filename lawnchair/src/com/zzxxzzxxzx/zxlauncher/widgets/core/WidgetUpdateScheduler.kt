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
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import app.lawnchair.widget.zxglance.ZxMinimalGlanceProvider
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

    private val ioScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
    )

    @Volatile
    private var dynamicReceiver: BroadcastReceiver? = null

    @Volatile
    private var scheduledPeriodMillis: Long = -1L

    fun sync(context: Context) {
        val appContext = context.applicationContext
        ioScope.launch {
            runCatching { syncInternal(appContext) }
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

    fun refreshAllWidgets(
        context: Context,
        onlyAutoEligible: Boolean = false,
        smartOnly: Boolean = false,
    ) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val activeGroups = ZxWidgetRegistry.getAllActiveWidgetIds(appContext)

        val smartBatterySaverActive = SmartBatterySaverManager.isPowerSavingActive(appContext)

        for ((providerClass, ids) in activeGroups) {
            val filteredIds = ids.filter { id ->
                if (!onlyAutoEligible && !smartOnly) {
                    true
                } else {
                    val configuredInterval = ZxWidgetPreferences.getEffectiveRefreshIntervalBlocking(appContext, id)
                    val interval = if (smartBatterySaverActive && configuredInterval != WidgetRefreshInterval.MANUAL_ONLY) {
                        WidgetRefreshInterval.SMART_SCREEN_ON
                    } else {
                        configuredInterval
                    }
                    when {
                        smartOnly -> interval == WidgetRefreshInterval.SMART_SCREEN_ON
                        onlyAutoEligible -> interval != WidgetRefreshInterval.MANUAL_ONLY
                        else -> true
                    }
                }
            }.toIntArray()

            if (filteredIds.isEmpty()) continue

            val provider = runCatching {
                providerClass.getDeclaredConstructor().newInstance()
            }.getOrNull() ?: continue

            runCatching {
                provider.updateWidgets(appContext, manager, filteredIds)
            }
        }

        if (!smartOnly) {
            runCatching {
                ZxMinimalGlanceProvider.updateAllWidgets(appContext)
            }
        }
    }

    fun refreshSingleWidget(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val providerClass = ZxWidgetRegistry.resolveProviderForWidget(appContext, appWidgetId) ?: return
        val provider = runCatching {
            providerClass.getDeclaredConstructor().newInstance()
        }.getOrNull() ?: return
        runCatching {
            provider.updateWidgets(appContext, manager, intArrayOf(appWidgetId))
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
                        val appCtx = ctx.applicationContext
                        val pm = ctx.getSystemService(PowerManager::class.java)
                        val smartSaver = SmartBatterySaverManager.isPowerSavingActive(appCtx)
                        if (pm?.isPowerSaveMode == true && !smartSaver) return
                        ioScope.launch {
                            runCatching {
                                refreshAllWidgets(appCtx, onlyAutoEligible = true, smartOnly = true)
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
