package com.zzxxzzxxzx.zxlauncher.sidebar

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.lawnchair.LawnchairLauncher
import com.android.launcher3.InsettableFrameLayout
import com.android.launcher3.LauncherState
import com.android.launcher3.statemanager.StateManager

/**
 * Manages the Edge Sidebar Handle overlay on the Home Screen DragLayer.
 * Active strictly while Launcher is resumed and in LauncherState.NORMAL.
 */
@Keep
class EdgeSidebarController(
    private val launcher: LawnchairLauncher,
) {
    private var handleView: EdgeSidebarHandleView? = null
    private var stateListenerRegistered = false
    private var screenOffReceiverRegistered = false
    private var layoutListenerRegistered = false
    private var isHomeState = true

    private val dragLayerLayoutListener = View.OnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
        if (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom) {
            if (handleView != null) {
                applyHandleLayout(EdgeSidebarStorage.state.value)
            }
        }
    }

    private var lastAppliedGravity: Int = 0
    private var lastAppliedTopMargin: Int = -1
    private var lastAppliedWidth: Int = -1
    private var lastAppliedHeight: Int = -1

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                handleView?.stopAnimationsImmediately()
            }
        }
    }

    private val stateListener = object : StateManager.StateListener<LauncherState> {
        override fun onStateTransitionStart(toState: LauncherState) {
            isHomeState = (toState == LauncherState.NORMAL)
            updateVisibility()
        }

        override fun onStateTransitionComplete(finalState: LauncherState) {
            isHomeState = (finalState == LauncherState.NORMAL)
            updateVisibility()
        }
    }

    fun onResume() {
        val config = EdgeSidebarStorage.ensureLoaded(launcher)
        if (!config.enabled) {
            unregisterStateListener()
            unregisterScreenOffReceiver()
            handleView?.animate()?.cancel()
            handleView?.stopAnimationsImmediately()
            handleView?.visibility = View.GONE
            return
        }

        isHomeState = runCatching { launcher.stateManager.state == LauncherState.NORMAL }.getOrDefault(true)
        ensureHandleAttached(config)
        applyHandleLayout(config)
        registerStateListener()
        registerScreenOffReceiver()
        registerLayoutListener()
        updateVisibility(animate = false)
    }

    fun onPause() {
        unregisterStateListener()
        unregisterScreenOffReceiver()
        unregisterLayoutListener()
        handleView?.animate()?.cancel()
        handleView?.stopAnimationsImmediately()
        handleView?.visibility = View.GONE
    }

    fun onDestroy() {
        unregisterStateListener()
        unregisterScreenOffReceiver()
        unregisterLayoutListener()
        val view = handleView
        if (view != null) {
            view.stopAnimationsImmediately()
            runCatching { (view.parent as? ViewGroup)?.removeView(view) }
            handleView = null
        }
    }

    private fun ensureHandleAttached(config: EdgeSidebarConfig) {
        if (handleView != null) return
        val dragLayer = launcher.dragLayer ?: return
        runCatching {
            val view = EdgeSidebarHandleView(launcher) { velocityPxPerSec ->
                QuickLaunchPadActivity.launch(launcher, velocityPxPerSec)
            }.apply {
                // Keep Edge Handle visually above EdgeGlowOverlayView without interfering with touches
                translationZ = dp(4).toFloat()
            }
            val lp = buildLayoutParams(config)
            dragLayer.addView(view, lp)
            handleView = view
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
                applyHandleLayout(EdgeSidebarStorage.state.value)
                insets
            }
        }
    }

    private fun applyHandleLayout(config: EdgeSidebarConfig) {
        val view = handleView ?: return
        runCatching {
            view.configure(config.side, config.handleOpacity)
            val lp = buildLayoutParams(config)
            if (lp.gravity != lastAppliedGravity ||
                lp.topMargin != lastAppliedTopMargin ||
                lp.width != lastAppliedWidth ||
                lp.height != lastAppliedHeight
            ) {
                lastAppliedGravity = lp.gravity
                lastAppliedTopMargin = lp.topMargin
                lastAppliedWidth = lp.width
                lastAppliedHeight = lp.height
                view.layoutParams = lp
            }
            bringHandleToFrontIfNeeded(view)
        }
    }

    @SuppressLint("RtlHardcoded")
    private fun buildLayoutParams(config: EdgeSidebarConfig): InsettableFrameLayout.LayoutParams {
        val handleWidthPx = dp(24)
        val handleHeightPx = dp(112)
        val dragLayer = launcher.dragLayer
        val screenHeight = dragLayer?.height?.takeIf { it > 0 }
            ?: launcher.resources.displayMetrics.heightPixels
        val systemBars = dragLayer?.let { ViewCompat.getRootWindowInsets(it) }
            ?.getInsets(WindowInsetsCompat.Type.systemBars())
        val minTop = (systemBars?.top ?: 0) + dp(48)
        val maxTop = (screenHeight - handleHeightPx - (systemBars?.bottom ?: 0) - dp(48)).coerceAtLeast(minTop)
        val topOffset = ((screenHeight - handleHeightPx) * config.verticalPositionFraction)
            .toInt()
            .coerceIn(minTop, maxTop)

        val horizontalGravity = if (config.side == EdgeSidebarSide.LEFT) {
            Gravity.LEFT
        } else {
            Gravity.RIGHT
        }

        return InsettableFrameLayout.LayoutParams(handleWidthPx, handleHeightPx).apply {
            gravity = Gravity.TOP or horizontalGravity
            topMargin = topOffset
            ignoreInsets = true
        }
    }

    private fun bringHandleToFrontIfNeeded(view: View) {
        val parent = view.parent as? ViewGroup ?: return
        if (parent.childCount > 0 && parent.getChildAt(parent.childCount - 1) !== view) {
            view.bringToFront()
        }
    }

    private fun updateVisibility(animate: Boolean = true) {
        val view = handleView ?: return
        val enabled = EdgeSidebarStorage.ensureLoaded(launcher).enabled
        val shouldShow = enabled && isHomeState
        if (shouldShow) {
            if (view.visibility == View.VISIBLE && view.alpha >= 0.99f) {
                bringHandleToFrontIfNeeded(view)
                return
            }
            view.animate().cancel()
            if (view.visibility != View.VISIBLE) {
                view.alpha = if (animate) 0f else 1f
                view.visibility = View.VISIBLE
            }
            bringHandleToFrontIfNeeded(view)
            if (animate) {
                view.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                view.animate()
                    .alpha(1f)
                    .setDuration(VISIBILITY_FADE_MS)
                    .setListener(
                        object : AnimatorListenerAdapter() {
                            override fun onAnimationEnd(animation: Animator) {
                                view.setLayerType(View.LAYER_TYPE_NONE, null)
                            }

                            override fun onAnimationCancel(animation: Animator) {
                                view.setLayerType(View.LAYER_TYPE_NONE, null)
                            }
                        },
                    )
                    .start()
            } else {
                view.alpha = 1f
            }
        } else {
            if (view.visibility == View.GONE) return
            view.animate().cancel()
            if (animate && view.alpha > 0.01f) {
                view.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                view.animate()
                    .alpha(0f)
                    .setDuration(VISIBILITY_FADE_MS)
                    .setListener(
                        object : AnimatorListenerAdapter() {
                            private var cancelled = false

                            override fun onAnimationCancel(animation: Animator) {
                                cancelled = true
                                view.setLayerType(View.LAYER_TYPE_NONE, null)
                            }

                            override fun onAnimationEnd(animation: Animator) {
                                view.setLayerType(View.LAYER_TYPE_NONE, null)
                                if (!cancelled) {
                                    view.visibility = View.GONE
                                }
                            }
                        },
                    )
                    .start()
            } else {
                view.alpha = 0f
                view.visibility = View.GONE
            }
        }
    }

    private fun registerStateListener() {
        if (stateListenerRegistered) return
        runCatching {
            launcher.stateManager.addStateListener(stateListener)
            stateListenerRegistered = true
        }
    }

    private fun unregisterStateListener() {
        if (!stateListenerRegistered) return
        runCatching { launcher.stateManager.removeStateListener(stateListener) }
        stateListenerRegistered = false
    }

    private fun registerScreenOffReceiver() {
        if (screenOffReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                launcher,
                screenOffReceiver,
                IntentFilter(Intent.ACTION_SCREEN_OFF),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            screenOffReceiverRegistered = true
        }
    }

    private fun unregisterScreenOffReceiver() {
        if (!screenOffReceiverRegistered) return
        runCatching { launcher.unregisterReceiver(screenOffReceiver) }
        screenOffReceiverRegistered = false
    }

    private fun registerLayoutListener() {
        if (layoutListenerRegistered) return
        val dragLayer = launcher.dragLayer ?: return
        dragLayer.addOnLayoutChangeListener(dragLayerLayoutListener)
        layoutListenerRegistered = true
    }

    private fun unregisterLayoutListener() {
        if (!layoutListenerRegistered) return
        runCatching { launcher.dragLayer?.removeOnLayoutChangeListener(dragLayerLayoutListener) }
        layoutListenerRegistered = false
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            launcher.resources.displayMetrics,
        ).toInt()

    companion object {
        private const val VISIBILITY_FADE_MS = 140L
    }
}
