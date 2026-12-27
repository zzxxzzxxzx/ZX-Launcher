package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R

@Keep
abstract class BaseZxWidgetProvider : AppWidgetProvider() {

    /**
     * Override to `true` for capsule-shaped widgets (e.g. Search Pill) so Material 3 surface
     * styles use full-pill drawables instead of rounded-rectangle card drawables.
     */
    open val usePillSurfaceBackground: Boolean = false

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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val pendingResult = runCatching { goAsync() }.getOrNull()
        WidgetUpdateScheduler.runProviderUpdateAsync(
            context = context,
            appWidgetIds = intArrayOf(appWidgetId),
            provider = this,
            pendingResult = pendingResult,
        )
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
        val fallbackStyle = ZxWidgetSurfaceStyle.fromKey(
            app.lawnchair.widget.zxglance.ZxMinimalGlancePrefs.getGlobalSurfaceStyleKey(context),
        )
        for (appWidgetId in appWidgetIds) {
            runCatching {
                val views = buildRemoteViews(context, appWidgetId)
                val overrideKey = app.lawnchair.widget.zxglance.ZxMinimalGlancePrefs
                    .getSurfaceStyleOverrideKey(context, appWidgetId)
                val style = if (overrideKey != null) ZxWidgetSurfaceStyle.fromKey(overrideKey) else fallbackStyle
                applySurfaceStyleAndOpacity(context, appWidgetId, views, style)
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
                val style = ZxWidgetPreferences.getEffectiveSurfaceStyle(context, appWidgetId)
                applySurfaceStyleAndOpacity(context, appWidgetId, views, style)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }

    protected fun applySurfaceStyleAndOpacity(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        surfaceStyle: ZxWidgetSurfaceStyle,
    ) {
        val bgRes = if (usePillSurfaceBackground) {
            surfaceStyle.pillDrawableRes
        } else {
            surfaceStyle.cardDrawableRes
        }
        views.setImageViewResource(R.id.zx_widget_bg, bgRes)
        applyBackgroundOpacity(context, appWidgetId, views)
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

    protected fun readWidgetSizeDp(context: Context, appWidgetId: Int): Pair<Int, Int> {
        val options = runCatching {
            AppWidgetManager.getInstance(context)?.getAppWidgetOptions(appWidgetId)
        }.getOrNull() ?: return 0 to 0
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        return minW to minH
    }

    open suspend fun buildRemoteViewsSuspend(context: Context, appWidgetId: Int): RemoteViews {
        return buildRemoteViews(context, appWidgetId)
    }

    abstract fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews

    companion object {
        const val ACTION_MANUAL_REFRESH = "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_MANUAL_REFRESH"
    }
}
