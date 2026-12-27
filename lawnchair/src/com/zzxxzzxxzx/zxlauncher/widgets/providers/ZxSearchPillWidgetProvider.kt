package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.content.Context
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSystemInfo

@Keep
class ZxSearchPillWidgetProvider : BaseZxWidgetProvider() {

    override val usePillSurfaceBackground: Boolean = true

    override suspend fun buildRemoteViewsSuspend(context: Context, appWidgetId: Int): RemoteViews {
        val opensPalette = ZxWidgetPreferences.getSearchPillOpensPalette(context)
        return buildViews(context, opensPalette)
    }

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        return buildViews(context, opensPalette = false)
    }

    private fun buildViews(context: Context, opensPalette: Boolean): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_search_pill)
        views.setOnClickPendingIntent(
            R.id.zx_search_bar_target,
            if (opensPalette) {
                ZxWidgetSystemInfo.commandPalettePendingIntent(context)
            } else {
                ZxWidgetSystemInfo.searchPendingIntent(context)
            },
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
