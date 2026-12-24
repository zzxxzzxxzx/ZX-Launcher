package com.zzxxzzxxzx.zxlauncher.effects

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.SurfaceControl
import android.view.WindowManager
import androidx.annotation.Keep
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.app.animation.Interpolators
import com.android.launcher3.Flags
import com.android.launcher3.LauncherState
import com.android.launcher3.Utilities
import com.android.launcher3.statehandlers.DepthController
import com.android.launcher3.uioverrides.QuickstepLauncher
import com.android.systemui.shared.system.BlurUtils
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Keep
enum class BlurSupportStatus {
    SUPPORTED,
    DISABLED_IN_SYSTEM,
    UNSUPPORTED_DEVICE,
}

@Keep
object BackgroundBlurSupport {

    const val DEFAULT_ENABLED: Boolean = true
    const val DEFAULT_INTENSITY_PERCENT: Int = 100
    const val MIN_INTENSITY_PERCENT: Int = 0
    const val MAX_INTENSITY_PERCENT: Int = 100

    /**
     * Checks whether the current device and system settings support window-level blurs.
     * Wrapped in [runCatching] for defensive cross-version stability.
     */
    fun checkSupport(context: Context): BlurSupportStatus {
        val supportsWindowsBlur = runCatching {
            BlurUtils.supportsBlursOnWindows()
        }.getOrDefault(false)
        if (!supportsWindowsBlur) {
            return BlurSupportStatus.UNSUPPORTED_DEVICE
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val crossWindowEnabled = runCatching {
                val wm = context.getSystemService(WindowManager::class.java)
                wm?.isCrossWindowBlurEnabled ?: false
            }.getOrDefault(false)
            if (!crossWindowEnabled) {
                return BlurSupportStatus.DISABLED_IN_SYSTEM
            }
        }
        return BlurSupportStatus.SUPPORTED
    }
}

/**
 * Single-pass subclass of [DepthController] that connects ZX Launcher's user-configurable
 * Background Blur toggle and intensity slider directly to the existing Launcher3 depth pipeline.
 *
 * - Avoids double-blurring or duplicate SurfaceControl transactions.
 * - Uses [Shader.TileMode.CLAMP] for Android 12+ workspace [RenderEffect] to prevent dark edges.
 * - Respects [SmartBatterySaverManager] for zero idle / low-power drain.
 */
@Keep
class BackgroundBlurDepthController(
    launcher: QuickstepLauncher,
) : DepthController(launcher) {

    @Volatile
    private var userBlurEnabled: Boolean

    @Volatile
    private var blurIntensityPercent: Int

    private val safeMaxBlurRadiusPx: Int = mMaxBlurRadius.coerceIn(0, Utilities.dpToPx(64f))
    private val supportsWindowBlur: Boolean = runCatching { BlurUtils.supportsBlursOnWindows() }.getOrDefault(false)
    private val oneDpPx: Int = Utilities.dpToPx(1f)

    private var lastAppliedWallpaperZoom: Float = Float.NaN
    private var lastAppliedSurfaceBlur: Int = -1
    private var lastAppliedOpaque: Boolean? = null
    private var lastAppliedEarlyWakeUp: Boolean? = null
    private var lastAppliedWorkspaceBlurRadius: Float = -1f

    init {
        val prefs = PreferenceManager2.getInstance(launcher)
        userBlurEnabled = runCatching {
            prefs.backgroundBlurEnabled.firstCached()
        }.getOrDefault(BackgroundBlurSupport.DEFAULT_ENABLED)
        blurIntensityPercent = runCatching {
            prefs.backgroundBlurIntensity.firstCached()
        }.getOrDefault(BackgroundBlurSupport.DEFAULT_INTENSITY_PERCENT)
            .coerceIn(BackgroundBlurSupport.MIN_INTENSITY_PERCENT, BackgroundBlurSupport.MAX_INTENSITY_PERCENT)
    }

    /**
     * Returns true when background blur is enabled by the user, has a positive intensity,
     * and is not suppressed by Smart Battery Saver.
     */
    fun isUserBlurActive(): Boolean {
        if (!userBlurEnabled || blurIntensityPercent <= 0) {
            return false
        }
        return !runCatching {
            SmartBatterySaverManager.isPowerSavingActive(mLauncher)
        }.getOrDefault(false)
    }

    /**
     * Applies updated user settings immediately without restarting the launcher.
     */
    fun updateBlurConfig(enabled: Boolean, intensityPercent: Int) {
        val clamped = intensityPercent.coerceIn(
            BackgroundBlurSupport.MIN_INTENSITY_PERCENT,
            BackgroundBlurSupport.MAX_INTENSITY_PERCENT,
        )
        val changed = userBlurEnabled != enabled || blurIntensityPercent != clamped
        userBlurEnabled = enabled
        blurIntensityPercent = clamped
        if (changed) {
            resetRenderCaches()
            runCatching { mLauncher.updateBlurStyle() }
            applyDepthAndBlur()
        }
    }

    /**
     * Re-evaluates blur when Smart Battery Saver or system window blur settings change.
     */
    fun refreshForPowerState() {
        resetRenderCaches()
        runCatching { mLauncher.updateBlurStyle() }
        applyDepthAndBlur()
    }

    private fun resetRenderCaches() {
        lastAppliedWallpaperZoom = Float.NaN
        lastAppliedSurfaceBlur = -1
        lastAppliedOpaque = null
        lastAppliedEarlyWakeUp = null
        lastAppliedWorkspaceBlurRadius = -1f
    }

    override fun applyDepthAndBlur(
        transaction: SurfaceControl.Transaction?,
        applyImmediately: Boolean,
        skipSimilarBlur: Boolean,
    ) {
        val depth = max(stateDepth.value, widgetDepth.value).coerceIn(0f, 1f)
        val wallpaperZoom = if (Flags.enableExpressiveFolderExpansion() && folderZoom != null) {
            max(depth, folderZoom.value).coerceIn(0f, 1f)
        } else {
            depth
        }

        val windowToken = runCatching { mLauncher.rootView?.windowToken }.getOrNull()
        if (windowToken != null && Utilities.ATLEAST_R) {
            val targetZoom = if (Flags.enableScalingRevealHomeAnimation()) {
                wallpaperZoom
            } else {
                wallpaperZoom / 3f
            }
            val zoomChanged = lastAppliedWallpaperZoom.isNaN() ||
                abs(targetZoom - lastAppliedWallpaperZoom) >= 0.001f ||
                ((targetZoom == 0f || targetZoom == 1f) && targetZoom != lastAppliedWallpaperZoom)
            if (zoomChanged) {
                lastAppliedWallpaperZoom = targetZoom
                runCatching {
                    mWallpaperManager.setWallpaperZoomOut(windowToken, targetZoom)
                }
            }
        }

        val hasOpaqueBg = runCatching { mLauncher.scrimView?.isFullyOpaque == true }.getOrDefault(false)
        val isSurfaceOpaque = !mHasContentBehindLauncher && hasOpaqueBg && !mPauseBlurs

        val blurAmount = if (Flags.enableScalingRevealHomeAnimation()) {
            Interpolators.clampToProgress(depth, 0f, 0.3f)
        } else {
            depth
        }

        val canBlur = supportsWindowBlur &&
            mCrossWindowBlursEnabled &&
            !hasOpaqueBg &&
            !mPauseBlurs &&
            isUserBlurActive()

        val intensityFraction = blurIntensityPercent / 100f
        val newBlur = if (canBlur) {
            (blurAmount * safeMaxBlurRadiusPx * intensityFraction)
                .roundToInt()
                .coerceIn(0, safeMaxBlurRadiusPx)
        } else {
            0
        }

        val previousBlur = mCurrentBlur
        val delta = abs(newBlur - previousBlur)
        val skipUpdate = skipSimilarBlur &&
            delta < oneDpPx &&
            newBlur != 0 &&
            previousBlur != 0 &&
            blurAmount != 1f

        if (!skipUpdate) {
            mCurrentBlur = newBlur
            blurWorkspaceDepthTargets()
        }

        if (!supportsWindowBlur) {
            closeQuietly(transaction)
            return
        }

        val baseSurface = mBaseSurface
        if (baseSurface == null) {
            closeQuietly(transaction)
            return
        }
        if (!baseSurface.isValid) {
            mWaitingOnSurfaceValidity = true
            onInvalidSurface()
            closeQuietly(transaction)
            return
        }
        mWaitingOnSurfaceValidity = false

        if (skipUpdate) {
            closeQuietly(transaction)
            return
        }

        val blurSurface = if (Flags.enableOverviewBackgroundWallpaperBlur() && mBlurSurface != null) {
            mBlurSurface
        } else {
            mBaseSurface
        }
        if (blurSurface == null || !blurSurface.isValid) {
            closeQuietly(transaction)
            return
        }

        val wantsEarlyWakeUp = blurAmount > 0f && blurAmount < 1f
        if (transaction == null &&
            mCurrentBlur == lastAppliedSurfaceBlur &&
            isSurfaceOpaque == lastAppliedOpaque &&
            wantsEarlyWakeUp == lastAppliedEarlyWakeUp
        ) {
            return
        }

        val finalTransaction = transaction ?: SurfaceControl.Transaction()
        try {
            runCatching {
                if (blurSurface.isValid) {
                    finalTransaction
                        .setBackgroundBlurRadius(blurSurface, mCurrentBlur)
                        .setOpaque(blurSurface, isSurfaceOpaque)
                    if (wantsEarlyWakeUp && !mInEarlyWakeUp) {
                        runCatching { setEarlyWakeup(finalTransaction, true) }
                    } else if (!wantsEarlyWakeUp && mInEarlyWakeUp) {
                        runCatching { setEarlyWakeup(finalTransaction, false) }
                    }
                    finalTransaction.apply()
                    lastAppliedSurfaceBlur = mCurrentBlur
                    lastAppliedOpaque = isSurfaceOpaque
                    lastAppliedEarlyWakeUp = wantsEarlyWakeUp
                }
            }
        } finally {
            closeQuietly(finalTransaction)
        }
    }

    override fun blurWorkspaceDepthTargets(): Boolean {
        if (!Utilities.ATLEAST_S) {
            return false
        }
        val stateManager = mLauncher.stateManager
        val settledState = stateManager.state
        val depth = max(stateDepth.value, widgetDepth.value)

        if (!Flags.allAppsBlur() ||
            !isUserBlurActive() ||
            depth <= 0f ||
            mCurrentBlur <= 0 ||
            (settledState == LauncherState.NORMAL && !stateManager.isInTransition)
        ) {
            if (lastAppliedWorkspaceBlurRadius != 0f) {
                clearWorkspaceRenderEffects()
                lastAppliedWorkspaceBlurRadius = 0f
            }
            return false
        }

        val targetState = stateManager.targetState ?: settledState
        if (!stateManager.currentStableState.shouldBlurWorkspace(targetState)) {
            if (lastAppliedWorkspaceBlurRadius != 0f) {
                clearWorkspaceRenderEffects()
                lastAppliedWorkspaceBlurRadius = 0f
            }
            return false
        }

        val radius = mCurrentBlur.toFloat()
        if (abs(radius - lastAppliedWorkspaceBlurRadius) < 0.5f) {
            return true
        }
        return runCatching {
            val blurEffect = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
            mLauncher.depthBlurTargets.forEach { target ->
                target.setRenderEffect(blurEffect)
            }
            lastAppliedWorkspaceBlurRadius = radius
            true
        }.getOrElse {
            clearWorkspaceRenderEffects()
            lastAppliedWorkspaceBlurRadius = 0f
            false
        }
    }

    private fun closeQuietly(transaction: SurfaceControl.Transaction?) {
        if (transaction != null) {
            runCatching { transaction.close() }
        }
    }
}
