package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.content.Context
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo

@Keep
class ZxBatteryGaugeWidgetProvider : BaseZxWidgetProvider() {

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_battery_gauge)
        val battery = ZxWidgetSystemInfo.readBatteryState(context)

        views.setTextViewText(R.id.zx_battery_gauge_percent, "${battery.levelPercent}%")
        views.setTextViewText(
            R.id.zx_battery_gauge_status,
            if (battery.isCharging) {
                context.getString(R.string.zx_widget_battery_charging)
            } else {
                context.getString(R.string.zx_widget_battery_ready)
            },
        )
        views.setImageViewResource(
            R.id.zx_battery_gauge_icon,
            if (battery.isCharging) {
                R.drawable.ic_zx_battery_charging
            } else {
                R.drawable.ic_zx_battery
            },
        )
        views.setProgressBar(R.id.zx_battery_gauge_progress, 100, battery.levelPercent, false)
        views.setOnClickPendingIntent(
            R.id.zx_battery_gauge_target,
            ZxWidgetSystemInfo.batterySettingsPendingIntent(context),
        )
        return views
    }
}
