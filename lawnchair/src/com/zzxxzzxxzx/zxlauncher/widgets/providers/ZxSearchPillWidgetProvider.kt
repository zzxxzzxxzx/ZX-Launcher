package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.content.Context
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo

@Keep
class ZxSearchPillWidgetProvider : BaseZxWidgetProvider() {

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_search_pill)
        views.setOnClickPendingIntent(
            R.id.zx_search_bar_target,
            ZxWidgetSystemInfo.searchPendingIntent(context),
        )
        views.setOnClickPendingIntent(
            R.id.zx_search_voice_btn,
            ZxWidgetSystemInfo.voiceSearchPendingIntent(context),
        )
        views.setOnClickPendingIntent(
            R.id.zx_search_camera_btn,
            ZxWidgetSystemInfo.cameraPendingIntent(context),
        )
        return views
    }
}
