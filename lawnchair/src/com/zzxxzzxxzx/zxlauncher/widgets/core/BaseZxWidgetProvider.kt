package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R

@Keep
abstract class BaseZxWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetUpdateScheduler.sync(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        WidgetUpdateScheduler.sync(context)
        val pendingResult = runCatching { goAsync() }.getOrNull()
        WidgetUpdateScheduler.runProviderUpdateAsync(
            context = context,
            appWidgetIds = appWidgetIds,
            provider = this,
            pendingResult = pendingResult,
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_MANUAL_REFRESH -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    val pendingResult = runCatching { goAsync() }.getOrNull()
                    WidgetUpdateScheduler.runProviderUpdateAsync(
                        context = context,
                        appWidgetIds = intArrayOf(appWidgetId),
                        provider = this,
                        pendingResult = pendingResult,
                    )
                } else {
                    WidgetUpdateScheduler.refreshAllWidgetsAsync(context, onlyAutoEligible = false)
                }
            }
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                WidgetUpdateScheduler.sync(context)
                WidgetUpdateScheduler.refreshAllWidgetsAsync(context, onlyAutoEligible = true)
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        WidgetUpdateScheduler.deleteWidgetsConfigAsync(context, appWidgetIds)
        WidgetUpdateScheduler.sync(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetUpdateScheduler.sync(context)
    }

    fun updateWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            runCatching {
                val views = buildRemoteViews(context, appWidgetId)
                applyBackgroundOpacity(context, appWidgetId, views)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }

    suspend fun updateWidgetsSuspend(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            runCatching {
                val views = buildRemoteViewsSuspend(context, appWidgetId)
                applyBackgroundOpacity(context, appWidgetId, views)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }

    protected fun applyBackgroundOpacity(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
    ) {
        val opacity = ZxWidgetPreferences.getBgOpacity(context, appWidgetId)
        val alphaInt = (opacity * 255f).toInt().coerceIn(0, 255)
        views.setInt(R.id.zx_widget_bg, "setImageAlpha", alphaInt)
    }

    open suspend fun buildRemoteViewsSuspend(context: Context, appWidgetId: Int): RemoteViews {
        return buildRemoteViews(context, appWidgetId)
    }

    abstract fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews

    companion object {
        const val ACTION_MANUAL_REFRESH = "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_MANUAL_REFRESH"
    }
}
