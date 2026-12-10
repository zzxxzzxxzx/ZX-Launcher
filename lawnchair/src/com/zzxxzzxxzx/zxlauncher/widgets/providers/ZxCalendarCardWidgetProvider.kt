package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.content.Context
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo

@Keep
class ZxCalendarCardWidgetProvider : BaseZxWidgetProvider() {

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_calendar_card)
        views.setOnClickPendingIntent(
            R.id.zx_calendar_card_target,
            ZxWidgetSystemInfo.calendarPendingIntent(context),
        )
        return views
    }
}
