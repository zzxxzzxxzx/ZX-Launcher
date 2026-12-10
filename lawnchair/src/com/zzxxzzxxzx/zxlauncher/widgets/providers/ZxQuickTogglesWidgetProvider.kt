package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider

@Keep
class ZxQuickTogglesWidgetProvider : BaseZxWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_QUICK_TOGGLE_CLICK) {
            ZXHaptics.widgetToggleClick(context)
            val target = intent.getStringExtra(EXTRA_TOGGLE_TARGET)
            launchToggleTarget(context, target)
            return
        }
        super.onReceive(context, intent)
    }

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_quick_toggles)
        views.setOnClickPendingIntent(
            R.id.zx_toggle_wifi,
            toggleClickPendingIntent(context, TARGET_WIFI, RC_TOGGLE_WIFI),
        )
        views.setOnClickPendingIntent(
            R.id.zx_toggle_bluetooth,
            toggleClickPendingIntent(context, TARGET_BLUETOOTH, RC_TOGGLE_BLUETOOTH),
        )
        views.setOnClickPendingIntent(
            R.id.zx_toggle_sound,
            toggleClickPendingIntent(context, TARGET_SOUND, RC_TOGGLE_SOUND),
        )
        views.setOnClickPendingIntent(
            R.id.zx_toggle_settings,
            toggleClickPendingIntent(context, TARGET_SETTINGS, RC_TOGGLE_SETTINGS),
        )
        return views
    }

    private fun toggleClickPendingIntent(
        context: Context,
        target: String,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, ZxQuickTogglesWidgetProvider::class.java).apply {
            action = ACTION_QUICK_TOGGLE_CLICK
            data = Uri.parse("zxwidget://toggle/$target")
            putExtra(EXTRA_TOGGLE_TARGET, target)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun launchToggleTarget(context: Context, target: String?) {
        val launchIntent = when (target) {
            TARGET_WIFI -> Intent(Settings.ACTION_WIFI_SETTINGS)
            TARGET_BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            TARGET_SOUND -> Intent(Settings.ACTION_SOUND_SETTINGS)
            TARGET_SETTINGS -> Intent().apply {
                component = ComponentName(
                    context.packageName,
                    "app.lawnchair.ui.preferences.PreferenceActivity",
                )
            }
            else -> return
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(launchIntent) }
    }

    companion object {
        const val ACTION_QUICK_TOGGLE_CLICK =
            "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_QUICK_TOGGLE_CLICK"
        private const val EXTRA_TOGGLE_TARGET = "extra_toggle_target"

        private const val TARGET_WIFI = "wifi"
        private const val TARGET_BLUETOOTH = "bluetooth"
        private const val TARGET_SOUND = "sound"
        private const val TARGET_SETTINGS = "settings"

        private const val RC_TOGGLE_WIFI = 2901
        private const val RC_TOGGLE_BLUETOOTH = 2902
        private const val RC_TOGGLE_SOUND = 2903
        private const val RC_TOGGLE_SETTINGS = 2904
    }
}
