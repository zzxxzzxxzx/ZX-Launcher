package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.content.Context
import android.content.res.ColorStateList
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo

@Keep
class ZxBatteryGaugeWidgetProvider : BaseZxWidgetProvider() {

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_battery_gauge)
        val battery = ZxWidgetSystemInfo.readBatteryState(context)
        val isLow = !battery.isCharging && battery.levelPercent in 1 until 20

        val pillBgRes = when {
            isLow -> R.drawable.zx_widget_error_pill_bg
            battery.isCharging -> R.drawable.zx_widget_tertiary_container_pill_bg
            else -> R.drawable.zx_widget_secondary_container_pill_bg
        }
        val iconPillBgRes = when {
            isLow -> R.drawable.zx_widget_error_pill_bg
            battery.isCharging -> R.drawable.zx_widget_tertiary_container_pill_bg
            else -> R.drawable.zx_widget_primary_container_pill_bg
        }
        val statusTextColorRes = when {
            isLow -> R.color.zx_widget_on_error_container
            battery.isCharging -> R.color.zx_widget_on_tertiary_container
            else -> R.color.zx_widget_on_secondary_container
        }
        val iconRes = when {
            isLow -> R.drawable.ic_zx_battery_error
            battery.isCharging -> R.drawable.ic_zx_battery_tertiary
            else -> R.drawable.ic_zx_battery
        }

        views.setTextViewText(R.id.zx_battery_gauge_percent, "${battery.levelPercent}%")
        views.setInt(R.id.zx_battery_icon_pill, "setBackgroundResource", iconPillBgRes)
        views.setImageViewResource(R.id.zx_battery_gauge_icon, iconRes)
        views.setInt(R.id.zx_battery_gauge_status, "setBackgroundResource", pillBgRes)
        views.setTextColor(
            R.id.zx_battery_gauge_status,
            ContextCompat.getColor(context, statusTextColorRes),
        )
        views.setTextViewText(
            R.id.zx_battery_gauge_status,
            when {
                battery.isCharging -> context.getString(R.string.zx_widget_battery_charging)
                isLow -> context.getString(R.string.zx_widget_battery_low)
                else -> context.getString(R.string.zx_widget_battery_ready)
            },
        )
        views.setProgressBar(R.id.zx_battery_gauge_progress, 100, battery.levelPercent, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val tintColorRes = when {
                isLow -> R.color.zx_widget_error
                battery.isCharging -> R.color.zx_widget_tertiary
                else -> R.color.zx_widget_primary
            }
            val trackColorRes = if (isLow) {
                R.color.zx_widget_error_container
            } else {
                R.color.zx_widget_surface_container_highest
            }
            views.setColorStateList(
                R.id.zx_battery_gauge_progress,
                "setProgressTintList",
                ColorStateList.valueOf(ContextCompat.getColor(context, tintColorRes)),
            )
            views.setColorStateList(
                R.id.zx_battery_gauge_progress,
                "setProgressBackgroundTintList",
                ColorStateList.valueOf(ContextCompat.getColor(context, trackColorRes)),
            )
        }
        views.setOnClickPendingIntent(
            R.id.zx_battery_gauge_target,
            ZxWidgetSystemInfo.batterySettingsPendingIntent(context),
        )
        return views
    }
}
