package app.lawnchair.widget.zxglance

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.AlarmClock
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import com.android.launcher3.R

@Keep
class ZxMinimalGlanceProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        ensureBatteryMonitorRegistered(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        ensureBatteryMonitorRegistered(context)
        val battery = readBatteryState(context)
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId, battery)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                ensureBatteryMonitorRegistered(context)
                updateAllWidgets(context)
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (appWidgetId in appWidgetIds) {
            ZxMinimalGlancePrefs.deleteConfig(context, appWidgetId)
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        unregisterBatteryMonitor(context)
    }

    data class BatteryState(
        val levelPercent: Int,
        val isCharging: Boolean,
    )

    companion object {
        private const val REQUEST_CODE_CLOCK = 1001
        private const val REQUEST_CODE_CALENDAR = 1002

        @Volatile
        private var batteryReceiver: BroadcastReceiver? = null

        @Volatile
        private var lastBatteryLevel: Int = -1

        @Volatile
        private var lastIsCharging: Boolean? = null

        fun getWidgetIds(context: Context): IntArray {
            val manager = AppWidgetManager.getInstance(context) ?: return IntArray(0)
            return runCatching {
                manager.getAppWidgetIds(ComponentName(context, ZxMinimalGlanceProvider::class.java))
            }.getOrDefault(IntArray(0))
        }

        fun ensureBatteryMonitorRegistered(context: Context) {
            val appContext = context.applicationContext
            val ids = getWidgetIds(appContext)
            val needsMonitor = ids.any { id -> ZxMinimalGlancePrefs.getShowBattery(appContext, id) }
            if (!needsMonitor) {
                unregisterBatteryMonitor(appContext)
                return
            }
            if (batteryReceiver != null) return

            synchronized(this) {
                if (batteryReceiver != null) return
                // Listen strictly to ACTION_SCREEN_ON (zero background wakeups while screen is off).
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context, intent: Intent) {
                        if (intent.action != Intent.ACTION_SCREEN_ON) return
                        val pm = ctx.getSystemService(PowerManager::class.java)
                        if (pm?.isPowerSaveMode == true) return
                        runCatching {
                            val state = readBatteryState(ctx)
                            updateAllWidgets(ctx, state)
                        }
                    }
                }
                runCatching {
                    ContextCompat.registerReceiver(
                        appContext,
                        receiver,
                        IntentFilter(Intent.ACTION_SCREEN_ON),
                        ContextCompat.RECEIVER_NOT_EXPORTED,
                    )
                    batteryReceiver = receiver
                }
            }
        }

        fun unregisterBatteryMonitor(context: Context) {
            synchronized(this) {
                val receiver = batteryReceiver ?: return
                runCatching {
                    context.applicationContext.unregisterReceiver(receiver)
                }
                batteryReceiver = null
                lastBatteryLevel = -1
                lastIsCharging = null
            }
        }

        fun updateAllWidgets(context: Context, batteryState: BatteryState? = null) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = getWidgetIds(context)
            if (ids.isEmpty()) return
            val battery = batteryState ?: readBatteryState(context)
            for (id in ids) {
                updateAppWidget(context, manager, id, battery)
            }
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            batteryState: BatteryState = readBatteryState(context),
        ) {
            val bgOpacity = ZxMinimalGlancePrefs.getBgOpacity(context, appWidgetId)
            val showBattery = ZxMinimalGlancePrefs.getShowBattery(context, appWidgetId)

            val views = RemoteViews(context.packageName, R.layout.zx_minimal_glance_widget)
            val alphaInt = (bgOpacity * 255f).toInt().coerceIn(0, 255)
            views.setInt(R.id.zx_glance_background, "setImageAlpha", alphaInt)

            if (showBattery) {
                views.setViewVisibility(R.id.zx_glance_battery_container, View.VISIBLE)
                views.setTextViewText(R.id.zx_glance_battery_text, "${batteryState.levelPercent}%")
                views.setImageViewResource(
                    R.id.zx_glance_battery_icon,
                    if (batteryState.isCharging) {
                        R.drawable.ic_zx_battery_charging
                    } else {
                        R.drawable.ic_zx_battery
                    },
                )
            } else {
                views.setViewVisibility(R.id.zx_glance_battery_container, View.GONE)
            }

            views.setOnClickPendingIntent(R.id.zx_glance_clock, createClockPendingIntent(context))
            views.setOnClickPendingIntent(R.id.zx_glance_date, createCalendarPendingIntent(context))

            runCatching { appWidgetManager.updateAppWidget(appWidgetId, views) }
        }

        fun readBatteryState(context: Context): BatteryState {
            val sticky = runCatching {
                context.applicationContext.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                )
            }.getOrNull()
            parseBatteryIntent(sticky)?.let {
                lastBatteryLevel = it.levelPercent
                lastIsCharging = it.isCharging
                return it
            }

            val batteryManager = context.getSystemService(BatteryManager::class.java)
            val level = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                ?.coerceIn(0, 100) ?: 0
            val charging = batteryManager?.isCharging == true
            return BatteryState(levelPercent = level, isCharging = charging)
        }

        private fun parseBatteryIntent(intent: Intent?): BatteryState? {
            if (intent == null) return null
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level < 0 || scale <= 0) return null
            val percent = ((level * 100f) / scale).toInt().coerceIn(0, 100)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            return BatteryState(levelPercent = percent, isCharging = isCharging)
        }

        private fun createClockPendingIntent(context: Context): PendingIntent {
            val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            return PendingIntent.getActivity(
                context,
                REQUEST_CODE_CLOCK,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun createCalendarPendingIntent(context: Context): PendingIntent {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CALENDAR)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            return PendingIntent.getActivity(
                context,
                REQUEST_CODE_CALENDAR,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
