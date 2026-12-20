package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.content.Context
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo

@Keep
class ZxQuickTogglesWidgetProvider : BaseZxWidgetProvider() {

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_quick_toggles)
        views.setOnClickPendingIntent(
            R.id.zx_toggle_wifi,
            ZxWidgetSystemInfo.wifiSettingsPendingIntent(context),
        )
        views.setOnClickPendingIntent(
            R.id.zx_toggle_bluetooth,
            ZxWidgetSystemInfo.bluetoothSettingsPendingIntent(context),
        )
        views.setOnClickPendingIntent(
            R.id.zx_toggle_sound,
            ZxWidgetSystemInfo.soundSettingsPendingIntent(context),
        )
        views.setOnClickPendingIntent(
            R.id.zx_toggle_settings,
            ZxWidgetSystemInfo.launcherSettingsPendingIntent(context),
        )
        return views
    }
}
