package com.zzxxzzxxzx.zxlauncher.media_notify

import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import androidx.annotation.Keep
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.lawnchair.LawnchairLauncher
import com.android.launcher3.InsettableFrameLayout
import com.android.launcher3.LauncherState
import com.android.launcher3.statemanager.StateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Manages the floating Now Playing Pill overlay on the Home Screen DragLayer.
 * Follows EdgeGlowController's lifecycle pattern: active strictly while Launcher is resumed
 * and in LauncherState.NORMAL, auto-hiding whenever no media is playing or setting is off.
 */
@Keep
class NowPlayingPillController(
    private val launcher: LawnchairLauncher,
) {
    private var pillView: NowPlayingPillOverlayView? = null
    private var scope: CoroutineScope? = null
    private var collectorJob: Job? = null
    private var stateListenerRegistered = false
    private var isHomeState = true

    private val stateListener = object : StateManager.StateListener<LauncherState> {
        override fun onStateTransitionStart(toState: LauncherState) {
            isHomeState = (toState == LauncherState.NORMAL)
            updateVisibilityNow()
        }

        override fun onStateTransitionComplete(finalState: LauncherState) {
            isHomeState = (finalState == LauncherState.NORMAL)
            updateVisibilityNow()
        }
    }

    fun onResume() {
        val persisted = MediaNotifyStorage.ensureLoaded(launcher)
        val settings = persisted.settings
        if (!settings.nowPlayingPillEnabled || !settings.showPillOnHome ||
            !ZXNotificationService.isNotificationAccessGranted(launcher)
        ) {
            hideAndStopCollecting()
            return
        }

        NowPlayingMediaManager.start(launcher)
        isHomeState = launcher.stateManager.state == LauncherState.NORMAL
        ensureOverlayAttached()
        registerStateListenerIfNeeded()
        startCollecting()
    }

    fun onPause() {
        hideAndStopCollecting()
    }

    fun onDestroy() {
        hideAndStopCollecting()
        val view = pillView
        if (view != null) {
            (view.parent as? ViewGroup)?.removeView(view)
            pillView = null
        }
    }

    private fun hideAndStopCollecting() {
        collectorJob?.cancel()
        collectorJob = null
        scope?.cancel()
        scope = null
        unregisterStateListenerIfNeeded()
        pillView?.visibility = View.GONE
    }

    private fun ensureOverlayAttached() {
        if (pillView != null) return
        val dragLayer = launcher.dragLayer ?: return
        val maxWidthPx = dp(336)
        val screenWidth = launcher.resources.displayMetrics.widthPixels
        val targetWidth = minOf(maxWidthPx, screenWidth - dp(32)).coerceAtLeast(dp(220))

        val view = NowPlayingPillOverlayView(launcher)
        val lp = InsettableFrameLayout.LayoutParams(
            targetWidth,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ignoreInsets = true
            topMargin = resolveTopOffset(dragLayer)
        }

        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val topInset = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            val params = v.layoutParams as? ViewGroup.MarginLayoutParams
            if (params != null) {
                params.topMargin = topInset + dp(8)
                v.layoutParams = params
            }
            insets
        }

        dragLayer.addView(view, lp)
        pillView = view
    }

    private fun resolveTopOffset(anchor: View): Int {
        val insets = ViewCompat.getRootWindowInsets(anchor)
        val statusBarTop = insets?.getInsets(WindowInsetsCompat.Type.statusBars())?.top ?: dp(28)
        return statusBarTop + dp(8)
    }

    private fun startCollecting() {
        if (collectorJob?.isActive == true) return
        val activeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = activeScope
        collectorJob = activeScope.launch {
            combine(
                MediaNotifyStorage.state,
                NowPlayingMediaManager.nowPlaying,
            ) { persisted, media ->
                val enabled = persisted.settings.nowPlayingPillEnabled &&
                    persisted.settings.showPillOnHome
                if (enabled && isHomeState) media else null
            }.collect { media ->
                val view = pillView ?: return@collect
                view.bind(media)
                if (media != null) {
                    view.bringToFront()
                }
            }
        }
    }

    private fun updateVisibilityNow() {
        val view = pillView ?: return
        val settings = MediaNotifyStorage.ensureLoaded(launcher).settings
        val media = if (settings.nowPlayingPillEnabled && settings.showPillOnHome && isHomeState) {
            NowPlayingMediaManager.nowPlaying.value
        } else {
            null
        }
        view.bind(media)
        if (media != null) {
            view.bringToFront()
        }
    }

    private fun registerStateListenerIfNeeded() {
        if (stateListenerRegistered) return
        launcher.stateManager.addStateListener(stateListener)
        stateListenerRegistered = true
    }

    private fun unregisterStateListenerIfNeeded() {
        if (!stateListenerRegistered) return
        runCatching { launcher.stateManager.removeStateListener(stateListener) }
        stateListenerRegistered = false
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            launcher.resources.displayMetrics,
        ).toInt()
}
