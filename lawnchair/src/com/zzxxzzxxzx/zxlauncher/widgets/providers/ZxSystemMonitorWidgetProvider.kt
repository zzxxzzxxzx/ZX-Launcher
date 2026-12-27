package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.content.Context
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo

@Keep
class ZxSystemMonitorWidgetProvider : BaseZxWidgetProvider() {

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_system_monitor)
        val battery = ZxWidgetSystemInfo.readBatteryState(context)
        val freeRam = ZxWidgetSystemInfo.readAvailableRamFormatted(context)
        val freeStorage = ZxWidgetSystemInfo.readAvailableStorageFormatted(context)
        val ramUsedPct = ZxWidgetSystemInfo.readRamUsedPercent(context)
        val storageUsedPct = ZxWidgetSystemInfo.readStorageUsedPercent()
        val isLowBattery = !battery.isCharging && battery.levelPercent in 1 until 20

        views.setTextViewText(R.id.zx_sysmon_battery_value, "${battery.levelPercent}%")
        views.setImageViewResource(
            R.id.zx_sysmon_battery_icon,
            when {
                isLowBattery -> R.drawable.ic_zx_battery_error
                battery.isCharging -> R.drawable.ic_zx_battery_charging
                else -> R.drawable.ic_zx_battery
            },
        )
        views.setTextViewText(R.id.zx_sysmon_ram_value, freeRam)
        views.setProgressBar(R.id.zx_sysmon_ram_progress, 100, ramUsedPct, false)
        views.setTextViewText(R.id.zx_sysmon_storage_value, freeStorage)
        views.setProgressBar(R.id.zx_sysmon_storage_progress, 100, storageUsedPct, false)

        views.setOnClickPendingIntent(
            R.id.zx_sysmon_card_target,
            ZxWidgetSystemInfo.deviceSettingsPendingIntent(context),
        )
        views.setOnClickPendingIntent(
            R.id.zx_sysmon_refresh_btn,
            ZxWidgetSystemInfo.manualRefreshPendingIntent(
                context = context,
                providerClass = ZxSystemMonitorWidgetProvider::class.java,
                appWidgetId = appWidgetId,
            ),
        )
        return views
    }
}
