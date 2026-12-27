package app.lawnchair.widget.zxglance

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo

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
                        val pendingResult = runCatching { goAsync() }.getOrNull()
                        val appCtx = ctx.applicationContext
                        WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                            val state = readBatteryState(appCtx)
                            updateAllWidgets(appCtx, state)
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
            val surfaceStyle = com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSurfaceStyle.fromKey(
                ZxMinimalGlancePrefs.getEffectiveSurfaceStyleKey(context, appWidgetId),
            )

            val views = RemoteViews(context.packageName, R.layout.zx_minimal_glance_widget)
            views.setImageViewResource(R.id.zx_glance_background, surfaceStyle.cardDrawableRes)
            val alphaInt = (bgOpacity * 255f).toInt().coerceIn(0, 255)
            views.setInt(R.id.zx_glance_background, "setImageAlpha", alphaInt)

            if (showBattery) {
                val isLow = !batteryState.isCharging && batteryState.levelPercent in 1 until 20
                val pillBgRes = when {
                    isLow -> R.drawable.zx_widget_error_pill_bg
                    batteryState.isCharging -> R.drawable.zx_widget_primary_container_pill_bg
                    else -> R.drawable.zx_widget_tertiary_container_pill_bg
                }
                val textColorRes = when {
                    isLow -> R.color.zx_widget_on_error_container
                    batteryState.isCharging -> R.color.zx_widget_on_primary_container
                    else -> R.color.zx_widget_on_tertiary_container
                }
                val iconRes = when {
                    isLow -> R.drawable.ic_zx_battery_error
                    batteryState.isCharging -> R.drawable.ic_zx_battery_charging
                    else -> R.drawable.ic_zx_battery_tertiary
                }
                views.setViewVisibility(R.id.zx_glance_battery_container, View.VISIBLE)
                views.setInt(R.id.zx_glance_battery_container, "setBackgroundResource", pillBgRes)
                views.setTextViewText(R.id.zx_glance_battery_text, "${batteryState.levelPercent}%")
                views.setTextColor(
                    R.id.zx_glance_battery_text,
                    ContextCompat.getColor(context, textColorRes),
                )
                views.setImageViewResource(R.id.zx_glance_battery_icon, iconRes)
            } else {
                views.setViewVisibility(R.id.zx_glance_battery_container, View.GONE)
            }

            views.setOnClickPendingIntent(R.id.zx_glance_clock, ZxWidgetSystemInfo.clockPendingIntent(context))
            views.setOnClickPendingIntent(R.id.zx_glance_date, ZxWidgetSystemInfo.calendarPendingIntent(context))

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
    }
}
