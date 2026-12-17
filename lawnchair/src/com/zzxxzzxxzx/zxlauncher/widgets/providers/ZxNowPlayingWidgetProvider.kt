package com.zzxxzzxxzx.zxlauncher.widgets.providers

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.RemoteViews
import androidx.annotation.Keep
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.media_notify.ZXNotificationService
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.widgets.core.BaseZxWidgetProvider
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxNowPlayingHelper
import kotlinx.coroutines.delay

@Keep
class ZxNowPlayingWidgetProvider : BaseZxWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        // Enable ZXNotificationService component if Notification Access is granted so MediaSessionManager works
        if (ZXNotificationService.isNotificationAccessGranted(context)) {
            ZXNotificationService.syncComponentState(context, true)
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        ZXNotificationService.syncServiceNeed(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val mediaAction = intent.action
        if (mediaAction == ACTION_MEDIA_PREV ||
            mediaAction == ACTION_MEDIA_PLAY_PAUSE ||
            mediaAction == ACTION_MEDIA_NEXT
        ) {
            ZXHaptics.widgetToggleClick(context)
            val appContext = context.applicationContext
            val pendingResult = runCatching { goAsync() }.getOrNull()
            WidgetUpdateScheduler.runAsyncWithPendingResult(pendingResult) {
                when (mediaAction) {
                    ACTION_MEDIA_PREV -> ZxNowPlayingHelper.dispatchPrevious(appContext)
                    ACTION_MEDIA_PLAY_PAUSE -> ZxNowPlayingHelper.dispatchPlayPause(appContext)
                    ACTION_MEDIA_NEXT -> ZxNowPlayingHelper.dispatchNext(appContext)
                }
                delay(220L)
                WidgetUpdateScheduler.refreshNowPlayingWidgetsAsync(appContext)
            }
            return
        }
        super.onReceive(context, intent)
    }

    override suspend fun buildRemoteViewsSuspend(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_now_playing)
        val snapshot = ZxNowPlayingHelper.readSnapshot(context)

        if (!snapshot.hasNotificationAccess) {
            views.setImageViewResource(R.id.zx_now_playing_art, R.drawable.ic_zx_music_note)
            views.setTextViewText(
                R.id.zx_now_playing_title,
                context.getString(R.string.zx_widget_now_playing_grant_title),
            )
            views.setTextViewText(
                R.id.zx_now_playing_artist,
                context.getString(R.string.zx_widget_now_playing_grant_subtitle),
            )
            views.setImageViewResource(R.id.zx_now_playing_play_pause, R.drawable.ic_zx_media_play)
            val grantIntent = openNotificationAccessPendingIntent(context)
            views.setOnClickPendingIntent(R.id.zx_now_playing_info, grantIntent)
            views.setOnClickPendingIntent(R.id.zx_now_playing_art, grantIntent)
            views.setOnClickPendingIntent(R.id.zx_now_playing_play_pause, grantIntent)
            return views
        }

        if (snapshot.isActive) {
            if (snapshot.albumArt != null) {
                views.setImageViewBitmap(R.id.zx_now_playing_art, snapshot.albumArt)
            } else {
                views.setImageViewResource(R.id.zx_now_playing_art, R.drawable.ic_zx_music_note)
            }
            views.setTextViewText(
                R.id.zx_now_playing_title,
                snapshot.title.ifBlank { context.getString(R.string.zx_widget_now_playing_name) },
            )
            views.setTextViewText(
                R.id.zx_now_playing_artist,
                snapshot.artist.ifBlank { context.getString(R.string.zx_widget_now_playing_playing) },
            )
            views.setImageViewResource(
                R.id.zx_now_playing_play_pause,
                if (snapshot.isPlaying) R.drawable.ic_zx_media_pause else R.drawable.ic_zx_media_play,
            )
            val openAppIntent = openMediaAppPendingIntent(context, snapshot.packageName)
            views.setOnClickPendingIntent(R.id.zx_now_playing_info, openAppIntent)
            views.setOnClickPendingIntent(R.id.zx_now_playing_art, openAppIntent)
        } else {
            views.setImageViewResource(R.id.zx_now_playing_art, R.drawable.ic_zx_music_note)
            views.setTextViewText(
                R.id.zx_now_playing_title,
                context.getString(R.string.zx_widget_now_playing_idle_title),
            )
            views.setTextViewText(
                R.id.zx_now_playing_artist,
                context.getString(R.string.zx_widget_now_playing_idle_subtitle),
            )
            views.setImageViewResource(R.id.zx_now_playing_play_pause, R.drawable.ic_zx_media_play)
        }

        views.setOnClickPendingIntent(
            R.id.zx_now_playing_prev,
            mediaActionPendingIntent(context, appWidgetId, ACTION_MEDIA_PREV, RC_PREV_BASE),
        )
        views.setOnClickPendingIntent(
            R.id.zx_now_playing_play_pause,
            mediaActionPendingIntent(context, appWidgetId, ACTION_MEDIA_PLAY_PAUSE, RC_PLAY_BASE),
        )
        views.setOnClickPendingIntent(
            R.id.zx_now_playing_next,
            mediaActionPendingIntent(context, appWidgetId, ACTION_MEDIA_NEXT, RC_NEXT_BASE),
        )
        return views
    }

    override fun buildRemoteViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.zx_widget_now_playing)
        views.setTextViewText(
            R.id.zx_now_playing_title,
            context.getString(R.string.zx_widget_now_playing_idle_title),
        )
        views.setTextViewText(
            R.id.zx_now_playing_artist,
            context.getString(R.string.zx_widget_now_playing_idle_subtitle),
        )
        return views
    }

    private fun mediaActionPendingIntent(
        context: Context,
        appWidgetId: Int,
        actionName: String,
        rcBase: Int,
    ): PendingIntent {
        val intent = Intent(context, ZxNowPlayingWidgetProvider::class.java).apply {
            action = actionName
            data = Uri.parse("zxwidget://media/$actionName/$appWidgetId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            rcBase + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openNotificationAccessPendingIntent(context: Context): PendingIntent {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            context,
            RC_GRANT_ACCESS,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openMediaAppPendingIntent(context: Context, packageName: String?): PendingIntent {
        val launchIntent = packageName?.let { pkg ->
            context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        } ?: Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_MUSIC)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            context,
            RC_OPEN_APP,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_MEDIA_PREV = "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_NOW_PLAYING_PREV"
        const val ACTION_MEDIA_PLAY_PAUSE = "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_NOW_PLAYING_PLAY_PAUSE"
        const val ACTION_MEDIA_NEXT = "com.zzxxzzxxzx.zxlauncher.widgets.ACTION_NOW_PLAYING_NEXT"
        private const val RC_PREV_BASE = 3600
        private const val RC_PLAY_BASE = 3800
        private const val RC_NEXT_BASE = 4000
        private const val RC_GRANT_ACCESS = 3598
        private const val RC_OPEN_APP = 3599
    }
}
