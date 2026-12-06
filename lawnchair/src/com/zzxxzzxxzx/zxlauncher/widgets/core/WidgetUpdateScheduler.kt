package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

/**
 * Coordinates energy-efficient updates for all 8 ZX Native Widgets using:
 * - Android's standard JobScheduler (periodic 15m / 30m / 1h intervals)
 * - Dynamic BroadcastReceiver for ACTION_SCREEN_ON and ACTION_BATTERY_CHANGED (Smart / Screen-On mode)
 * Never uses AlarmManager.
 */
object WidgetUpdateScheduler {

    const val JOB_ID_PERIODIC_REFRESH = 74081

    @Volatile
    private var dynamicReceiver: BroadcastReceiver? = null

    @Volatile
    private var lastBatteryLevel: Int = -1

    @Volatile
    private var lastIsCharging: Boolean? = null

    @Volatile
    private var scheduledPeriodMillis: Long = -1L

    fun sync(context: Context) {
        val appContext = context.applicationContext
        val activeGroups = ZxWidgetRegistry.getAllActiveWidgetIds(appContext)
        if (activeGroups.isEmpty()) {
            cancelPeriodicJob(appContext)
            unregisterDynamicReceiver(appContext)
            return
        }

        var needsSmartReceiver = false
        var shortestPeriodicMillis: Long? = null

        for ((_, ids) in activeGroups) {
            for (id in ids) {
                val interval = ZxWidgetPreferences.getEffectiveRefreshIntervalBlocking(appContext, id)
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

        for ((providerClass, ids) in activeGroups) {
            val filteredIds = ids.filter { id ->
                if (!onlyAutoEligible && !smartOnly) {
                    true
                } else {
                    val interval = ZxWidgetPreferences.getEffectiveRefreshIntervalBlocking(appContext, id)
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

            provider.updateWidgets(appContext, manager, filteredIds)
        }
    }

    fun refreshSingleWidget(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val providerClass = ZxWidgetRegistry.resolveProviderForWidget(appContext, appWidgetId) ?: return
        val provider = runCatching {
            providerClass.getDeclaredConstructor().newInstance()
        }.getOrNull() ?: return
        provider.updateWidgets(appContext, manager, intArrayOf(appWidgetId))
    }

    private fun schedulePeriodicJob(context: Context, periodMillis: Long) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        val existing = scheduler.getPendingJob(JOB_ID_PERIODIC_REFRESH)
        if (existing != null && scheduledPeriodMillis == periodMillis) {
            return
        }

        val jobInfo = JobInfo.Builder(
            JOB_ID_PERIODIC_REFRESH,
            ComponentName(context, ZxWidgetUpdateJobService::class.java),
        )
            .setPeriodic(periodMillis)
            .setPersisted(false)
            .build()

        scheduler.schedule(jobInfo)
        scheduledPeriodMillis = periodMillis
    }

    private fun cancelPeriodicJob(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        scheduler.cancel(JOB_ID_PERIODIC_REFRESH)
        scheduledPeriodMillis = -1L
    }

    private fun ensureDynamicReceiverRegistered(context: Context) {
        if (dynamicReceiver != null) return
        synchronized(this) {
            if (dynamicReceiver != null) return
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    when (intent.action) {
                        Intent.ACTION_SCREEN_ON -> {
                            refreshAllWidgets(ctx, onlyAutoEligible = true, smartOnly = true)
                        }
                        Intent.ACTION_BATTERY_CHANGED -> {
                            val state = ZxWidgetSystemInfo.parseBatteryIntent(intent) ?: return
                            if (state.levelPercent == lastBatteryLevel && state.isCharging == lastIsCharging) {
                                return
                            }
                            lastBatteryLevel = state.levelPercent
                            lastIsCharging = state.isCharging
                            refreshAllWidgets(ctx, onlyAutoEligible = true, smartOnly = true)
                        }
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_BATTERY_CHANGED)
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            dynamicReceiver = receiver
        }
    }

    private fun unregisterDynamicReceiver(context: Context) {
        synchronized(this) {
            val receiver = dynamicReceiver ?: return
            runCatching { context.unregisterReceiver(receiver) }
            dynamicReceiver = null
            lastBatteryLevel = -1
            lastIsCharging = null
        }
    }
}
