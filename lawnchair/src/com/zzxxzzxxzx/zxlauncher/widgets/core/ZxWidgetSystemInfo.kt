package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.app.ActivityManager
import android.app.PendingIntent
import android.app.SearchManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognizerIntent
import android.text.format.Formatter
import com.zzxxzzxxzx.zxlauncher.palette.QuickCommandPaletteActivity
import com.zzxxzzxxzx.zxlauncher.widgets.ui.ZxQuickNoteEditorActivity

object ZxWidgetSystemInfo {

    private const val RC_CLOCK = 2101
    private const val RC_CALENDAR = 2102
    private const val RC_SEARCH = 2103
    private const val RC_VOICE = 2104
    private const val RC_CAMERA = 2105
    private const val RC_WIFI = 2106
    private const val RC_BLUETOOTH = 2107
    private const val RC_SOUND = 2108
    private const val RC_LAUNCHER_SETTINGS = 2109
    private const val RC_DEVICE_SETTINGS = 2110
    private const val RC_BATTERY_SETTINGS = 2111
    private const val RC_COMMAND_PALETTE = 2112
    private const val RC_FOCUS_SESSION = 2113
    private const val RC_NOTE_BASE = 2200
    private const val RC_REFRESH_BASE = 2600

    data class BatteryState(
        val levelPercent: Int,
        val isCharging: Boolean,
    )

    fun readBatteryState(context: Context): BatteryState {
        val sticky = runCatching {
            context.applicationContext.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            )
        }.getOrNull()

        parseBatteryIntent(sticky)?.let { return it }

        val batteryManager = context.getSystemService(BatteryManager::class.java)
        val level = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.coerceIn(0, 100) ?: 0
        val charging = batteryManager?.isCharging == true
        return BatteryState(levelPercent = level, isCharging = charging)
    }

    fun parseBatteryIntent(intent: Intent?): BatteryState? {
        if (intent == null) return null
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val percent = ((level * 100f) / scale).toInt().coerceIn(0, 100)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatteryState(levelPercent = percent, isCharging = isCharging)
    }

    fun readAvailableRamFormatted(context: Context): String {
        val am = context.getSystemService(ActivityManager::class.java) ?: return "--"
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return Formatter.formatShortFileSize(context, info.availMem)
    }

    fun readAvailableStorageFormatted(context: Context): String {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            Formatter.formatShortFileSize(context, stat.availableBytes)
        }.getOrDefault("--")
    }

    fun readRamUsedPercent(context: Context): Int {
        val am = context.getSystemService(ActivityManager::class.java) ?: return 0
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        if (info.totalMem <= 0L) return 0
        val used = (info.totalMem - info.availMem).coerceAtLeast(0L)
        return ((used * 100L) / info.totalMem).toInt().coerceIn(0, 100)
    }

    fun readStorageUsedPercent(): Int {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            if (total <= 0L) return 0
            val used = (total - stat.availableBytes).coerceAtLeast(0L)
            ((used * 100L) / total).toInt().coerceIn(0, 100)
        }.getOrDefault(0)
    }

    fun focusSessionPendingIntent(context: Context): PendingIntent {
        val intent = Intent(
            context,
            com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionActivity::class.java,
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return activityPendingIntent(context, RC_FOCUS_SESSION, intent)
    }

    fun clockPendingIntent(context: Context): PendingIntent {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return activityPendingIntent(context, RC_CLOCK, intent)
    }

    fun calendarPendingIntent(context: Context): PendingIntent {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_CALENDAR)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val resolved = if (intent.resolveActivity(context.packageManager) != null) {
            intent
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
        return activityPendingIntent(context, RC_CALENDAR, resolved)
    }

    fun commandPalettePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, QuickCommandPaletteActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return activityPendingIntent(context, RC_COMMAND_PALETTE, intent)
    }

    fun searchPendingIntent(context: Context): PendingIntent {
        val globalSearch = Intent(SearchManager.INTENT_ACTION_GLOBAL_SEARCH).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val intent = when {
            globalSearch.resolveActivity(context.packageManager) != null -> globalSearch
            else -> Intent(Intent.ACTION_WEB_SEARCH).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
        return activityPendingIntent(context, RC_SEARCH, intent)
    }

    fun voiceSearchPendingIntent(context: Context): PendingIntent {
        val voice = Intent(RecognizerIntent.ACTION_WEB_SEARCH).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val intent = if (voice.resolveActivity(context.packageManager) != null) {
            voice
        } else {
            Intent(Intent.ACTION_VOICE_COMMAND).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
        return activityPendingIntent(context, RC_VOICE, intent)
    }

    fun cameraPendingIntent(context: Context): PendingIntent {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return activityPendingIntent(context, RC_CAMERA, intent)
    }

    fun wifiSettingsPendingIntent(context: Context): PendingIntent {
        val intent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return activityPendingIntent(context, RC_WIFI, intent)
    }

    fun bluetoothSettingsPendingIntent(context: Context): PendingIntent {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return activityPendingIntent(context, RC_BLUETOOTH, intent)
    }

    fun soundSettingsPendingIntent(context: Context): PendingIntent {
        val intent = Intent(Settings.ACTION_SOUND_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return activityPendingIntent(context, RC_SOUND, intent)
    }

    fun launcherSettingsPendingIntent(context: Context): PendingIntent {
        val intent = Intent().apply {
            component = ComponentName(
                context.packageName,
                "app.lawnchair.ui.preferences.PreferenceActivity",
            )
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return activityPendingIntent(context, RC_LAUNCHER_SETTINGS, intent)
    }

    fun deviceSettingsPendingIntent(context: Context): PendingIntent {
        val intent = Intent(Settings.ACTION_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return activityPendingIntent(context, RC_DEVICE_SETTINGS, intent)
    }

    fun batterySettingsPendingIntent(context: Context): PendingIntent {
        val batteryIntent = Intent(Intent.ACTION_POWER_USAGE_SUMMARY).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val intent = if (batteryIntent.resolveActivity(context.packageManager) != null) {
            batteryIntent
        } else {
            Intent(Settings.ACTION_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
        return activityPendingIntent(context, RC_BATTERY_SETTINGS, intent)
    }

    fun quickNoteEditorPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, ZxQuickNoteEditorActivity::class.java).apply {
            data = android.net.Uri.parse("zxwidget://note/$appWidgetId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return activityPendingIntent(context, RC_NOTE_BASE + appWidgetId, intent)
    }

    fun manualRefreshPendingIntent(
        context: Context,
        providerClass: Class<out BaseZxWidgetProvider>,
        appWidgetId: Int,
    ): PendingIntent {
        val intent = Intent(context, ZxWidgetActionReceiver::class.java).apply {
            action = BaseZxWidgetProvider.ACTION_MANUAL_REFRESH
            data = Uri.parse("zxwidget://refresh/${providerClass.simpleName}/$appWidgetId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            RC_REFRESH_BASE + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun activityPendingIntent(
        context: Context,
        requestCode: Int,
        intent: Intent,
    ): PendingIntent {
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
