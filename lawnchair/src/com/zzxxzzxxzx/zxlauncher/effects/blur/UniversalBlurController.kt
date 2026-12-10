package com.zzxxzzxxzx.zxlauncher.effects.blur

import android.animation.ValueAnimator
import android.app.Activity
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import androidx.annotation.Keep
import java.util.function.Consumer
import androidx.core.content.ContextCompat
import app.lawnchair.LawnchairLauncher
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.BubbleTextView
import com.android.launcher3.LauncherState
import com.android.launcher3.anim.AnimatedFloat
import com.android.launcher3.anim.PendingAnimation
import com.android.launcher3.folder.Folder
import com.android.launcher3.statemanager.StateManager
import com.android.launcher3.states.StateAnimationConfig
import com.android.launcher3.util.SystemUiController
import com.android.launcher3.views.BaseDragLayer
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager

/**
 * Central Universal Background Blur & Adaptive Text Contrast Controller.
 *
 * Responsibilities:
 * 1. Hardware-accelerated RenderEffect (TileMode.CLAMP) + Android 12+ Window background blur
 *    with Cubic Ease-In-Out interpolation driven directly by App Drawer swipe progress and Folder open/close.
 * 2. Dithered anti-banding dimming scrim ([UniversalBlurBackdropView]) with Smart Night Dimming
 *    and Auto-Dim in Dark Mode.
 * 3. Adaptive Text Contrast Engine observing [WallpaperManager.OnColorsChangedListener] to automatically
 *    switch Home Screen, Clock, App Drawer, and Folder text colors + Dynamic Soft Text Scrim.
 * 4. Strict Zero-Idle-Drain lifecycle: detaches/clears all RenderEffects, animators, receivers, and
 *    wallpaper color listeners on ON_PAUSE, ON_STOP, ACTION_SCREEN_OFF, or Smart Battery Saver.
 */
@Keep
class UniversalBlurController(
    private val launcher: LawnchairLauncher,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private var backdropView: UniversalBlurBackdropView? = null
    private var receiverRegistered = false
    private var wallpaperListenerRegistered = false
    private var hierarchyListenerRegistered = false

    private var baseWallpaperLuminance: Float = 0.35f
    private var drawerSwipeProgress: Float = 0f // 0 = Home, 1 = App Drawer
    private var folderOpenProgress: Float = 0f // 0 = Closed, 1 = Open
    private var folderAnimator: ValueAnimator? = null
    private var lastAppliedWindowBlurPx: Int = -1
    private var lastAppliedWorkspaceBlurPx: Float = -1f
    private var lastAppliedContrast: AdaptiveContrastStyle? = null

    private val drawerProgressAnimFloat: AnimatedFloat = AnimatedFloat(
        Consumer<Float> { value ->
            drawerSwipeProgress = value.coerceIn(0f, 1f)
            applyCurrentVisualState(updateTextContrast = true)
        },
    )

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                releaseAllEffects(clearListeners = false)
            }
        }
    }

    private val wallpaperColorsListener =
        WallpaperManager.OnColorsChangedListener { colors: WallpaperColors?, which: Int ->
            if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                val darkMode = AdaptiveTextContrastEngine.isSystemDarkMode(launcher)
                baseWallpaperLuminance = AdaptiveTextContrastEngine.extractWallpaperLuminance(
                    colors = colors,
                    fallbackDarkMode = darkMode,
                )
                applyCurrentVisualState(updateTextContrast = true)
            }
        }

    private val dragLayerHierarchyListener = object : ViewGroup.OnHierarchyChangeListener {
        override fun onChildViewAdded(parent: View?, child: View?) {
            if (child is Folder || child is AbstractFloatingView) {
                animateFolderProgress(target = 1f)
            }
        }

        override fun onChildViewRemoved(parent: View?, child: View?) {
            if (child is Folder || child is AbstractFloatingView) {
                val hasOpenFolder = hasVisibleFolderOrOverlay()
                animateFolderProgress(target = if (hasOpenFolder) 1f else 0f)
            }
        }
    }

    /**
     * StateHandler registered in [LawnchairLauncher.collectStateHandlers] to drive
     * real-time Cubic Ease-In-Out blur interpolation during App Drawer swipe gestures.
     */
    fun createStateHandler(): StateManager.StateHandler<LauncherState> =
        object : StateManager.StateHandler<LauncherState> {
            override fun setState(state: LauncherState) {
                val target = if (state == LauncherState.ALL_APPS) 1f else 0f
                drawerProgressAnimFloat.updateValue(target)
                drawerSwipeProgress = target
                applyCurrentVisualState(updateTextContrast = true)
            }

            override fun setStateWithAnimation(
                toState: LauncherState,
                config: StateAnimationConfig,
                animation: PendingAnimation,
            ) {
                val target = if (toState == LauncherState.ALL_APPS) 1f else 0f
                animation.setFloat(
                    drawerProgressAnimFloat,
                    AnimatedFloat.VALUE,
                    target,
                    com.android.app.animation.Interpolators.LINEAR,
                )
            }
        }

    fun onResume() {
        val config = UniversalBlurStorage.ensureLoaded(launcher)
        if (!config.enabled || SmartBatterySaverManager.isPowerSavingActive(launcher)) {
            releaseAllEffects(clearListeners = true)
            return
        }

        baseWallpaperLuminance = AdaptiveTextContrastEngine.readCurrentWallpaperLuminance(launcher)
        drawerSwipeProgress = if (runCatching { launcher.isInState(LauncherState.ALL_APPS) }.getOrDefault(false)) {
            1f
        } else {
            0f
        }
        folderOpenProgress = if (hasVisibleFolderOrOverlay()) 1f else 0f

        registerScreenOffReceiver()
        registerWallpaperColorsListener()
        registerHierarchyListener()
        ensureBackdropAttached()
        applyCurrentVisualState(updateTextContrast = true)
    }

    fun onPause() {
        releaseAllEffects(clearListeners = true)
    }

    fun onStop() {
        releaseAllEffects(clearListeners = true)
    }

    fun onDestroy() {
        releaseAllEffects(clearListeners = true)
        detachBackdrop()
    }

    fun onConfigurationChanged() {
        val config = UniversalBlurStorage.ensureLoaded(launcher)
        if (!config.enabled || SmartBatterySaverManager.isPowerSavingActive(launcher)) {
            releaseAllEffects(clearListeners = true)
            return
        }
        baseWallpaperLuminance = AdaptiveTextContrastEngine.readCurrentWallpaperLuminance(launcher)
        applyCurrentVisualState(updateTextContrast = true)
    }

    private fun animateFolderProgress(target: Float) {
        val config = UniversalBlurStorage.ensureLoaded(launcher)
        if (!config.enabled || SmartBatterySaverManager.isPowerSavingActive(launcher)) {
            folderOpenProgress = 0f
            return
        }
        folderAnimator?.cancel()
        val start = folderOpenProgress
        if (kotlin.math.abs(start - target) < 0.01f) {
            folderOpenProgress = target
            applyCurrentVisualState(updateTextContrast = true)
            return
        }
        folderAnimator = ValueAnimator.ofFloat(start, target).apply {
            duration = if (target > start) 260L else 220L
            addUpdateListener { anim ->
                folderOpenProgress = (anim.animatedValue as Float).coerceIn(0f, 1f)
                applyCurrentVisualState(updateTextContrast = false)
            }
            addListener(
                object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        folderOpenProgress = target
                        applyCurrentVisualState(updateTextContrast = true)
                        folderAnimator = null
                    }
                },
            )
            start()
        }
    }

    private fun applyCurrentVisualState(updateTextContrast: Boolean) {
        if (launcher.isFinishing || launcher.isDestroyed) return
        val config = UniversalBlurStorage.ensureLoaded(launcher)
        if (!config.enabled || SmartBatterySaverManager.isPowerSavingActive(launcher)) {
            releaseAllEffects(clearListeners = false)
            return
        }

        val isDarkMode = AdaptiveTextContrastEngine.isSystemDarkMode(launcher)

        // Cubic Ease-In-Out interpolation for both swipe-to-drawer and folder glassmorphism
        val easedDrawer = AdaptiveTextContrastEngine.cubicEaseInOut(drawerSwipeProgress)
        val easedFolder = AdaptiveTextContrastEngine.cubicEaseInOut(folderOpenProgress)

        val homeBlur = config.homeBlurPercent / 100f
        val drawerBlur = config.drawerBlurPercent / 100f
        val folderBlur = config.folderVaultBlurPercent / 100f

        val baseStateBlur = lerp(homeBlur, drawerBlur, easedDrawer)
        val activeBlurFraction = lerp(baseStateBlur, maxOf(baseStateBlur, folderBlur), easedFolder)
            .coerceIn(0f, 1f)

        val effectiveDimFraction = AdaptiveTextContrastEngine.computeEffectiveDimFraction(
            config = config,
            isDarkMode = isDarkMode,
            forceNightPreview = false,
        )

        // 1. Hardware Window Background Blur (blurs live wallpaper on Android 12+)
        val targetWindowBlurPx = (activeBlurFraction * UniversalBlurConfig.MAX_WINDOW_BLUR_RADIUS_PX)
            .toInt()
            .coerceIn(0, UniversalBlurConfig.MAX_WINDOW_BLUR_RADIUS_PX)
        applyWindowBackgroundBlur(targetWindowBlurPx)

        // 2. Hardware RenderEffect (TileMode.CLAMP) on Workspace behind Drawer/Folder transitions
        val overlayDepth = maxOf(easedDrawer, easedFolder)
        val workspaceBlurPx = if (overlayDepth > 0.01f && activeBlurFraction > 0.01f) {
            val maxPx = dpToPx(UniversalBlurConfig.MAX_BLUR_RADIUS_DP)
            (overlayDepth * activeBlurFraction * maxPx * 0.75f).coerceIn(0f, maxPx)
        } else {
            0f
        }
        applyWorkspaceRenderEffect(workspaceBlurPx)

        // 3. Dithered Anti-Banding Dimming + subtle glassmorphism tint
        val glassTint = (overlayDepth * activeBlurFraction * 0.14f).coerceIn(0f, 0.18f)
        backdropView?.updateBackdrop(
            dimFraction = effectiveDimFraction,
            glassOverlayAlpha = glassTint,
            isDarkMode = isDarkMode,
        )

        // 4. Adaptive Text Contrast Engine
        if (updateTextContrast && config.adaptiveTextContrast) {
            val style = AdaptiveTextContrastEngine.computeContrastStyle(
                baseWallpaperLuminance = baseWallpaperLuminance,
                blurFraction = activeBlurFraction,
                dimFraction = effectiveDimFraction + glassTint * 0.5f,
            )
            applyAdaptiveTextContrast(style)
        }
    }

    private fun applyWindowBackgroundBlur(radiusPx: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (radiusPx == lastAppliedWindowBlurPx) return
        lastAppliedWindowBlurPx = radiusPx
        runCatching {
            val window = launcher.window ?: return
            if (radiusPx > 0) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.setBackgroundBlurRadius(radiusPx)
            } else {
                window.setBackgroundBlurRadius(0)
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            }
        }
    }

    private fun applyWorkspaceRenderEffect(radiusPx: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (kotlin.math.abs(radiusPx - lastAppliedWorkspaceBlurPx) < 0.35f) return
        lastAppliedWorkspaceBlurPx = radiusPx
        runCatching {
            UniversalBlurBackdropView.applyClampBlurEffect(launcher.workspace, radiusPx)
            UniversalBlurBackdropView.applyClampBlurEffect(launcher.hotseat, radiusPx)
        }
    }

    private fun applyAdaptiveTextContrast(style: AdaptiveContrastStyle) {
        val previous = lastAppliedContrast
        if (previous != null &&
            previous.useLightText == style.useLightText &&
            previous.textColor == style.textColor &&
            previous.scrimColor == style.scrimColor
        ) {
            return
        }
        lastAppliedContrast = style

        val shadowRadiusPx = dpToPx(style.scrimRadiusDp)
        val shadowDyPx = dpToPx(style.scrimDyDp)

        runCatching {
            // Update Status Bar icon contrast to match dimmed/blurred wallpaper luminance
            launcher.systemUiController?.updateUiState(
                SystemUiController.UI_STATE_BASE_WINDOW,
                !style.useLightText,
            )
        }

        // Apply to Workspace & Hotseat app labels + clock/smartspace TextViews
        runCatching {
            applyTextStyleRecursively(
                root = launcher.workspace,
                style = style,
                shadowRadiusPx = shadowRadiusPx,
                shadowDyPx = shadowDyPx,
                includeGenericTextViews = true,
            )
        }
        runCatching {
            applyTextStyleRecursively(
                root = launcher.hotseat,
                style = style,
                shadowRadiusPx = shadowRadiusPx,
                shadowDyPx = shadowDyPx,
                includeGenericTextViews = false,
            )
        }

        // Apply to App Drawer icon labels when drawer is visible or transitioning
        if (drawerSwipeProgress > 0.15f) {
            runCatching {
                applyTextStyleRecursively(
                    root = launcher.appsView,
                    style = style,
                    shadowRadiusPx = shadowRadiusPx,
                    shadowDyPx = shadowDyPx,
                    includeGenericTextViews = false,
                )
            }
        }

        // Apply to any open Folder labels
        if (folderOpenProgress > 0.1f) {
            runCatching {
                val dragLayer = launcher.dragLayer
                for (i in 0 until dragLayer.childCount) {
                    val child = dragLayer.getChildAt(i)
                    if (child is Folder) {
                        applyTextStyleRecursively(
                            root = child,
                            style = style,
                            shadowRadiusPx = shadowRadiusPx,
                            shadowDyPx = shadowDyPx,
                            includeGenericTextViews = true,
                        )
                    }
                }
            }
        }
    }

    private fun applyTextStyleRecursively(
        root: View?,
        style: AdaptiveContrastStyle,
        shadowRadiusPx: Float,
        shadowDyPx: Float,
        includeGenericTextViews: Boolean,
    ) {
        if (root == null) return
        when (root) {
            is BubbleTextView -> {
                root.setTextColor(style.textColor)
                root.setShadowLayer(shadowRadiusPx, 0f, shadowDyPx, style.scrimColor)
            }
            is TextView -> {
                if (includeGenericTextViews && root.visibility == View.VISIBLE) {
                    root.setTextColor(style.textColor)
                    root.setShadowLayer(shadowRadiusPx, 0f, shadowDyPx, style.scrimColor)
                }
            }
            is ViewGroup -> {
                val count = root.childCount
                for (i in 0 until count) {
                    applyTextStyleRecursively(
                        root = root.getChildAt(i),
                        style = style,
                        shadowRadiusPx = shadowRadiusPx,
                        shadowDyPx = shadowDyPx,
                        includeGenericTextViews = includeGenericTextViews,
                    )
                }
            }
        }
    }

    private fun hasVisibleFolderOrOverlay(): Boolean {
        return runCatching {
            val dragLayer = launcher.dragLayer ?: return false
            for (i in 0 until dragLayer.childCount) {
                val child = dragLayer.getChildAt(i)
                if (child is Folder && child.visibility == View.VISIBLE) {
                    return true
                }
            }
            false
        }.getOrDefault(false)
    }

    private fun ensureBackdropAttached() {
        if (backdropView != null) return
        val dragLayer = launcher.dragLayer ?: return
        val view = UniversalBlurBackdropView(launcher)
        val lp = BaseDragLayer.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        ).apply {
            ignoreInsets = true
        }
        runCatching {
            // Insert at index 0 so it renders cleanly behind Workspace, Hotseat, Drawer & Folders
            dragLayer.addView(view, 0, lp)
            backdropView = view
        }
    }

    private fun detachBackdrop() {
        val view = backdropView ?: return
        backdropView = null
        runCatching {
            view.releaseResources()
            (view.parent as? ViewGroup)?.removeView(view)
        }
    }

    private fun releaseAllEffects(clearListeners: Boolean) {
        folderAnimator?.cancel()
        folderAnimator = null
        applyWindowBackgroundBlur(0)
        applyWorkspaceRenderEffect(0f)
        backdropView?.releaseResources()
        lastAppliedContrast = null

        if (clearListeners) {
            unregisterScreenOffReceiver()
            unregisterWallpaperColorsListener()
            unregisterHierarchyListener()
        }
    }

    private fun registerScreenOffReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        runCatching {
            ContextCompat.registerReceiver(
                launcher,
                screenOffReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }
    }

    private fun unregisterScreenOffReceiver() {
        if (!receiverRegistered) return
        runCatching { launcher.unregisterReceiver(screenOffReceiver) }
        receiverRegistered = false
    }

    private fun registerWallpaperColorsListener() {
        if (wallpaperListenerRegistered) return
        runCatching {
            val wm = WallpaperManager.getInstance(launcher.applicationContext)
            wm.addOnColorsChangedListener(wallpaperColorsListener, mainHandler)
            wallpaperListenerRegistered = true
        }
    }

    private fun unregisterWallpaperColorsListener() {
        if (!wallpaperListenerRegistered) return
        runCatching {
            val wm = WallpaperManager.getInstance(launcher.applicationContext)
            wm.removeOnColorsChangedListener(wallpaperColorsListener)
        }
        wallpaperListenerRegistered = false
    }

    private fun registerHierarchyListener() {
        if (hierarchyListenerRegistered) return
        runCatching {
            launcher.dragLayer?.setOnHierarchyChangeListener(dragLayerHierarchyListener)
            hierarchyListenerRegistered = true
        }
    }

    private fun unregisterHierarchyListener() {
        if (!hierarchyListenerRegistered) return
        runCatching {
            launcher.dragLayer?.setOnHierarchyChangeListener(null)
        }
        hierarchyListenerRegistered = false
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction.coerceIn(0f, 1f)

    private fun dpToPx(dp: Float): Float = dp * launcher.resources.displayMetrics.density

    companion object {
        /**
         * Applies Glassmorphism window blur behind floating Activities such as Smart App Vault
         * when Universal Blur is enabled and Smart Battery Saver is inactive.
         */
        @JvmStatic
        fun applyGlassmorphismToActivityWindow(activity: Activity) {
            val config = UniversalBlurStorage.ensureLoaded(activity)
            val active = config.enabled &&
                config.folderVaultBlurPercent > 0 &&
                !SmartBatterySaverManager.isPowerSavingActive(activity)

            runCatching {
                val window = activity.window ?: return
                if (!active) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        window.setBackgroundBlurRadius(0)
                        window.attributes = window.attributes.apply {
                            blurBehindRadius = 0
                        }
                    }
                    window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    return
                }

                val blurFraction = config.folderVaultBlurPercent / 100f
                val dimFraction = AdaptiveTextContrastEngine.computeEffectiveDimFraction(
                    config = config,
                    isDarkMode = AdaptiveTextContrastEngine.isSystemDarkMode(activity),
                )

                window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                window.setDimAmount((0.28f + dimFraction * 0.55f).coerceIn(0.15f, 0.72f))

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val blurPx = (blurFraction * UniversalBlurConfig.MAX_WINDOW_BLUR_RADIUS_PX)
                        .toInt()
                        .coerceIn(8, UniversalBlurConfig.MAX_WINDOW_BLUR_RADIUS_PX)
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.setBackgroundBlurRadius(blurPx)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = blurPx
                    }
                }
            }
        }
    }
}
