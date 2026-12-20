package com.zzxxzzxxzx.zxlauncher.widgets.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import androidx.annotation.Keep
import com.zzxxzzxxzx.zxlauncher.media_notify.ZXNotificationService

@Keep
data class NowPlayingSnapshot(
    val hasNotificationAccess: Boolean,
    val isActive: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val packageName: String? = null,
    val albumArt: Bitmap? = null,
)

@Keep
object ZxNowPlayingHelper {

    fun getPrimaryController(context: Context): MediaController? {
        if (!ZXNotificationService.isNotificationAccessGranted(context)) return null
        val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            ?: return null
        val controllers = runCatching {
            manager.getActiveSessions(ZXNotificationService.componentName(context))
        }.getOrNull().orEmpty()
        if (controllers.isEmpty()) return null
        return controllers.firstOrNull { ctrl ->
            ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull { ctrl ->
            val meta = ctrl.metadata
            !meta?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()
        } ?: controllers.first()
    }

    fun readSnapshot(context: Context): NowPlayingSnapshot {
        val granted = ZXNotificationService.isNotificationAccessGranted(context)
        if (!granted) {
            return NowPlayingSnapshot(hasNotificationAccess = false)
        }
        val controller = getPrimaryController(context)
            ?: return NowPlayingSnapshot(hasNotificationAccess = true, isActive = false)

        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?: ""
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        val rawArt = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val roundedArt = rawArt?.let { createRoundedThumbnail(it, sizePx = 128, radiusPx = 28f) }

        return NowPlayingSnapshot(
            hasNotificationAccess = true,
            isActive = title.isNotBlank() || isPlaying,
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            packageName = controller.packageName,
            albumArt = roundedArt,
        )
    }

    fun dispatchPlayPause(context: Context): Boolean {
        val controller = getPrimaryController(context) ?: return false
        return runCatching {
            val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
            if (isPlaying) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
            true
        }.getOrDefault(false)
    }

    fun dispatchPrevious(context: Context): Boolean {
        val controller = getPrimaryController(context) ?: return false
        return runCatching {
            controller.transportControls.skipToPrevious()
            true
        }.getOrDefault(false)
    }

    fun dispatchNext(context: Context): Boolean {
        val controller = getPrimaryController(context) ?: return false
        return runCatching {
            controller.transportControls.skipToNext()
            true
        }.getOrDefault(false)
    }

    private fun createRoundedThumbnail(source: Bitmap, sizePx: Int, radiusPx: Float): Bitmap? {
        return runCatching {
            val softwareSource = if (source.config == Bitmap.Config.HARDWARE) {
                source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
            } else {
                source
            }
            val srcW = softwareSource.width
            val srcH = softwareSource.height
            if (srcW <= 0 || srcH <= 0) {
                if (softwareSource !== source) softwareSource.recycle()
                return null
            }
            val cropSize = minOf(srcW, srcH)
            val cropX = (srcW - cropSize) / 2
            val cropY = (srcH - cropSize) / 2
            val cropped = if (srcW != srcH) {
                Bitmap.createBitmap(softwareSource, cropX, cropY, cropSize, cropSize)
            } else {
                softwareSource
            }
            val scaled = Bitmap.createScaledBitmap(cropped, sizePx, sizePx, true)
            val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, sizePx, sizePx)
            val rectF = RectF(rect)
            canvas.drawRoundRect(rectF, radiusPx, radiusPx, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(scaled, rect, rect, paint)
            if (scaled !== cropped && scaled !== softwareSource && scaled !== source) scaled.recycle()
            if (cropped !== softwareSource && cropped !== source) cropped.recycle()
            if (softwareSource !== source) softwareSource.recycle()
            output
        }.getOrNull()
    }
}
