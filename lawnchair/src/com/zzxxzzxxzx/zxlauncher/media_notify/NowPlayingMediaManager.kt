package com.zzxxzzxxzx.zxlauncher.media_notify

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import androidx.annotation.Keep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Observes active system MediaSessions via MediaSessionManager + ZXNotificationService
 * and publishes a lightweight NowPlayingState for the Home Screen pill and Smart App Vault.
 */
@Keep
object NowPlayingMediaManager {

    private const val MAX_ARTWORK_PX = 160

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _nowPlaying = MutableStateFlow<NowPlayingState?>(null)
    val nowPlaying: StateFlow<NowPlayingState?> = _nowPlaying.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var mediaSessionManager: MediaSessionManager? = null

    @Volatile
    private var activeController: MediaController? = null

    @Volatile
    private var started = false

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            updateControllers(controllers.orEmpty())
        }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishCurrentState()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishCurrentState()
        }

        override fun onSessionDestroyed() {
            refreshActiveSessions()
        }
    }

    @Synchronized
    fun start(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!ZXNotificationService.isNotificationAccessGranted(ctx)) {
            stop()
            return
        }

        val manager = ctx.getSystemService(MediaSessionManager::class.java) ?: return
        mediaSessionManager = manager
        val component = ZXNotificationService.componentName(ctx)

        if (!started) {
            try {
                manager.addOnActiveSessionsChangedListener(
                    activeSessionsListener,
                    component,
                    mainHandler,
                )
                started = true
            } catch (_: SecurityException) {
                started = false
                _nowPlaying.value = null
                return
            }
        }
        refreshActiveSessions()
    }

    @Synchronized
    fun stop() {
        val manager = mediaSessionManager
        if (started && manager != null) {
            runCatching { manager.removeOnActiveSessionsChangedListener(activeSessionsListener) }
        }
        detachController()
        started = false
        _nowPlaying.value = null
    }

    @Synchronized
    fun refreshActiveSessions() {
        val ctx = appContext ?: return
        if (!ZXNotificationService.isNotificationAccessGranted(ctx)) {
            stop()
            return
        }
        val manager = mediaSessionManager
            ?: ctx.getSystemService(MediaSessionManager::class.java)?.also { mediaSessionManager = it }
            ?: return
        val controllers = try {
            manager.getActiveSessions(ZXNotificationService.componentName(ctx))
        } catch (_: SecurityException) {
            emptyList()
        }
        updateControllers(controllers)
    }

    @Synchronized
    private fun updateControllers(controllers: List<MediaController>) {
        val chosen = pickBestController(controllers)
        if (chosen?.sessionToken != activeController?.sessionToken) {
            detachController()
            activeController = chosen
            chosen?.registerCallback(controllerCallback, mainHandler)
        }
        publishCurrentState()
    }

    private fun detachController() {
        val prev = activeController
        if (prev != null) {
            runCatching { prev.unregisterCallback(controllerCallback) }
            activeController = null
        }
    }

    private fun pickBestController(controllers: List<MediaController>): MediaController? {
        if (controllers.isEmpty()) return null

        val playing = controllers.firstOrNull { controller ->
            val state = controller.playbackState?.state
            state == PlaybackState.STATE_PLAYING ||
                state == PlaybackState.STATE_BUFFERING ||
                state == PlaybackState.STATE_FAST_FORWARDING ||
                state == PlaybackState.STATE_REWINDING
        }
        if (playing != null) return playing

        return controllers.firstOrNull { controller ->
            val state = controller.playbackState?.state
            val hasTitle = !extractTitle(controller.metadata).isNullOrBlank()
            hasTitle && (state == PlaybackState.STATE_PAUSED || state == PlaybackState.STATE_CONNECTING)
        }
    }

    private fun publishCurrentState() {
        val controller = activeController
        val ctx = appContext
        if (controller == null || ctx == null) {
            _nowPlaying.value = null
            return
        }

        val playbackState = controller.playbackState?.state ?: PlaybackState.STATE_NONE
        if (playbackState == PlaybackState.STATE_NONE ||
            playbackState == PlaybackState.STATE_STOPPED ||
            playbackState == PlaybackState.STATE_ERROR
        ) {
            _nowPlaying.value = null
            return
        }

        val metadata = controller.metadata
        val title = extractTitle(metadata).orEmpty().trim()
        if (title.isEmpty()) {
            _nowPlaying.value = null
            return
        }

        val artist = extractArtist(metadata).orEmpty().trim()
        val pkg = controller.packageName.orEmpty()
        val appLabel = resolveAppLabel(ctx, pkg)
        val rawArt = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val scaledArt = rawArt?.let { scaleArtwork(it) }
        val isPlaying = playbackState == PlaybackState.STATE_PLAYING ||
            playbackState == PlaybackState.STATE_BUFFERING

        _nowPlaying.value = NowPlayingState(
            packageName = pkg,
            appLabel = appLabel,
            title = title,
            artist = artist.ifEmpty { appLabel },
            albumArt = scaledArt,
            isPlaying = isPlaying,
        )
    }

    private fun extractTitle(metadata: MediaMetadata?): String? {
        if (metadata == null) return null
        return metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
    }

    private fun extractArtist(metadata: MediaMetadata?): String? {
        if (metadata == null) return null
        return metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
    }

    private fun scaleArtwork(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= MAX_ARTWORK_PX && h <= MAX_ARTWORK_PX) return bitmap
        val ratio = MAX_ARTWORK_PX.toFloat() / maxOf(w, h).coerceAtLeast(1)
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return try {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun resolveAppLabel(context: Context, packageName: String): String {
        if (packageName.isBlank()) return ""
        return try {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    fun togglePlayPause() {
        val controller = activeController ?: return
        val controls = controller.transportControls
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        runCatching {
            if (isPlaying) controls.pause() else controls.play()
        }
    }

    fun skipToNext() {
        runCatching { activeController?.transportControls?.skipToNext() }
    }

    fun skipToPrevious() {
        runCatching { activeController?.transportControls?.skipToPrevious() }
    }

    fun openMediaApp(context: Context) {
        val controller = activeController
        val sessionIntent = controller?.sessionActivity
        if (sessionIntent != null) {
            val sent = runCatching {
                sessionIntent.send()
                true
            }.getOrDefault(false)
            if (sent) return
        }

        val pkg = controller?.packageName ?: _nowPlaying.value?.packageName ?: return
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return
        if (context !is Activity) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(launchIntent) }
    }
}
