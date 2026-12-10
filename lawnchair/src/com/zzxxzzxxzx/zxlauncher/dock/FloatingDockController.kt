package com.zzxxzzxxzx.zxlauncher.dock

import android.animation.ValueAnimator
import android.app.AlertDialog
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.Toast
import androidx.annotation.Keep
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import app.lawnchair.LawnchairLauncher
import app.lawnchair.applock.AppLockManager
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import com.android.launcher3.InsettableFrameLayout
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.statemanager.StateManager
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceConfig
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionPreferences
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Manages ZX Launcher's Floating Pill Dock and Multi-Page Dock (Pages 1-3) strictly outside AOSP base code.
 * - Classic Mode (default): Leaves Lawnchair/AOSP Hotseat 100% untouched.
 * - Floating Mode: Renders a translucent pill capsule with 1dp border, WindowInsets-aware bottom margin,
 *   page dots (when >1 page), Page 1 bound directly to native Hotseat, and Pages 2-3 backed by DataStore JSON.
 */
@Keep
class FloatingDockController(
    private val launcher: LawnchairLauncher,
) {
    private data class HotseatSnapshot(
        val background: Drawable?,
        val paddingLeft: Int,
        val paddingTop: Int,
        val paddingRight: Int,
        val paddingBottom: Int,
        val translationX: Float,
        val translationY: Float,
        val alpha: Float,
        val visibility: Int,
    )

    private data class WorkspaceSnapshot(
        val paddingLeft: Int,
        val paddingTop: Int,
        val paddingRight: Int,
        val paddingBottom: Int,
        val clipToPadding: Boolean,
        val pageIndicatorTranslationY: Float,
    )

    private var config: DockStyleConfig = DockStyleConfig()
    private var extraPages: DockExtraPagesState = DockExtraPagesState()
    private var visiblePage2: List<DockShortcutItem> = emptyList()
    private var visiblePage3: List<DockShortcutItem> = emptyList()
    private var isLayoutLocked: Boolean = false
    private var showDockLabels: Boolean = false
    private var isHomeState: Boolean = true
    private var stateListenerRegistered: Boolean = false

    private var hotseatSnapshot: HotseatSnapshot? = null
    private var workspaceSnapshot: WorkspaceSnapshot? = null
    private var backdropView: FloatingDockBackdropView? = null
    private var page2View: FloatingDockExtraPageView? = null
    private var page3View: FloatingDockExtraPageView? = null
    private var pageDotsView: FloatingDockPageDotsView? = null

    private var currentPage: Int = 0
    private var scrollPosition: Float = 0f
    private var pageAnimator: ValueAnimator? = null
    private var observeJob: Job? = null
    private var bindExtraPagesJob: Job? = null
    private var activeDialog: AlertDialog? = null

    private val pillBoundsRect = RectF()
    private var layoutListenerAttached = false
    private var dragLayerLayoutListenerAttached = false

    private val hotseatLayoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        if (config.mode == DockStyleMode.FLOATING) {
            updateFloatingGeometry()
        }
    }

    private val dragLayerLayoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        if (config.mode == DockStyleMode.FLOATING) {
            updateFloatingGeometry()
        }
    }

    private val stateListener = object : StateManager.StateListener<LauncherState> {
        override fun onStateTransitionStart(toState: LauncherState) {
            isHomeState = (toState == LauncherState.NORMAL)
            if (!isHomeState && currentPage != 0) {
                snapToPageImmediate(0)
            }
            applyFloatingVisibilityAndTransforms()
        }

        override fun onStateTransitionComplete(finalState: LauncherState) {
            isHomeState = (finalState == LauncherState.NORMAL)
            applyFloatingVisibilityAndTransforms()
        }
    }

    fun onCreate() {
        HiddenSpaceStorage.ensureLoaded(launcher)
        val prefs2 = PreferenceManager2.getInstance(launcher)
        observeJob?.cancel()
        observeJob = launcher.lifecycleScope.launch {
            combine(
                DockStylePreferences.observeConfig(launcher),
                DockStylePreferences.observeExtraPages(launcher),
                prefs2.lockHomeScreen.get(),
                prefs2.enableLabelInDock.get(),
                HiddenSpaceStorage.state,
            ) { dockCfg, pages, locked, labels, hiddenCfg ->
                PentaState(dockCfg, pages, locked, labels, hiddenCfg)
            }.collect { state ->
                val modeChanged = config.mode != state.config.mode
                config = state.config
                extraPages = state.pages
                isLayoutLocked = state.locked
                showDockLabels = state.showLabels

                if (currentPage >= config.pageCount) {
                    currentPage = (config.pageCount - 1).coerceAtLeast(0)
                    scrollPosition = currentPage.toFloat()
                }

                if (config.mode == DockStyleMode.FLOATING) {
                    applyFloatingMode(rebindPages = true)
                } else if (modeChanged || backdropView != null) {
                    restoreClassicMode()
                }
            }
        }
    }

    fun onResume() {
        isHomeState = runCatching { launcher.stateManager.state == LauncherState.NORMAL }.getOrDefault(true)
        if (config.mode == DockStyleMode.FLOATING) {
            registerStateListener()
            applyFloatingMode(rebindPages = true)
        } else {
            restoreClassicMode()
        }
    }

    fun onPause() {
        activeDialog?.dismiss()
        activeDialog = null
        pageAnimator?.cancel()
    }

    fun onDestroy() {
        observeJob?.cancel()
        observeJob = null
        bindExtraPagesJob?.cancel()
        bindExtraPagesJob = null
        activeDialog?.dismiss()
        activeDialog = null
        pageAnimator?.cancel()
        pageAnimator = null
        unregisterStateListener()
        restoreClassicMode()
    }

    fun isFloatingMultiPageActive(): Boolean =
        config.mode == DockStyleMode.FLOATING && config.pageCount > 1 && isHomeState

    fun isPointInDockBounds(x: Float, y: Float): Boolean {
        if (config.mode != DockStyleMode.FLOATING || !isHomeState) return false
        if (pillBoundsRect.isEmpty) return false
        val slop = dp(8f)
        return x >= pillBoundsRect.left - slop &&
            x <= pillBoundsRect.right + slop &&
            y >= pillBoundsRect.top - slop &&
            y <= pillBoundsRect.bottom + dp(20f)
    }

    fun beginHorizontalDrag() {
        pageAnimator?.cancel()
    }

    fun updateHorizontalDrag(totalDeltaX: Float) {
        val pillWidth = pillBoundsRect.width().coerceAtLeast(1f)
        val maxPage = (config.pageCount - 1).coerceAtLeast(0).toFloat()
        val raw = currentPage.toFloat() - (totalDeltaX / pillWidth)
        // Subtle elastic resistance at edges
        scrollPosition = when {
            raw < 0f -> raw * 0.25f
            raw > maxPage -> maxPage + (raw - maxPage) * 0.25f
            else -> raw
        }
        applyFloatingVisibilityAndTransforms()
    }

    fun endHorizontalDrag(velocityXPxPerSec: Float) {
        val maxPage = (config.pageCount - 1).coerceAtLeast(0)
        val flingThreshold = dp(320f)
        val targetPage = when {
            velocityXPxPerSec <= -flingThreshold -> (currentPage + 1).coerceAtMost(maxPage)
            velocityXPxPerSec >= flingThreshold -> (currentPage - 1).coerceAtLeast(0)
            else -> scrollPosition.roundToInt().coerceIn(0, maxPage)
        }
        animateToPage(targetPage)
    }

    private fun animateToPage(targetPage: Int) {
        val safeTarget = targetPage.coerceIn(0, (config.pageCount - 1).coerceAtLeast(0))
        val pageChanged = safeTarget != currentPage
        currentPage = safeTarget
        if (pageChanged) {
            ZXHaptics.clockTick(launcher.hotseat)
        }

        pageAnimator?.cancel()
        if (!ZXMotionPreferences.isEnabled(launcher)) {
            scrollPosition = safeTarget.toFloat()
            applyFloatingVisibilityAndTransforms()
            return
        }

        pageAnimator = ValueAnimator.ofFloat(scrollPosition, safeTarget.toFloat()).apply {
            duration = 260L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { anim ->
                scrollPosition = anim.animatedValue as Float
                applyFloatingVisibilityAndTransforms()
            }
            start()
        }
    }

    private fun snapToPageImmediate(targetPage: Int) {
        pageAnimator?.cancel()
        currentPage = targetPage.coerceIn(0, (config.pageCount - 1).coerceAtLeast(0))
        scrollPosition = currentPage.toFloat()
    }

    private fun applyFloatingMode(rebindPages: Boolean) {
        val dragLayer = launcher.dragLayer ?: return
        val hotseat = launcher.hotseat ?: return

        if (hotseatSnapshot == null) {
            hotseatSnapshot = HotseatSnapshot(
                background = hotseat.background,
                paddingLeft = hotseat.paddingLeft,
                paddingTop = hotseat.paddingTop,
                paddingRight = hotseat.paddingRight,
                paddingBottom = hotseat.paddingBottom,
                translationX = hotseat.translationX,
                translationY = hotseat.translationY,
                alpha = hotseat.alpha,
                visibility = hotseat.visibility,
            )
        }

        if (workspaceSnapshot == null) {
            val workspace = launcher.workspace
            if (workspace != null) {
                val pageIndicator = runCatching { workspace.pageIndicator as? View }.getOrNull()
                workspaceSnapshot = WorkspaceSnapshot(
                    paddingLeft = workspace.paddingLeft,
                    paddingTop = workspace.paddingTop,
                    paddingRight = workspace.paddingRight,
                    paddingBottom = workspace.paddingBottom,
                    clipToPadding = workspace.clipToPadding,
                    pageIndicatorTranslationY = pageIndicator?.translationY ?: 0f,
                )
            }
        }

        if (!layoutListenerAttached) {
            hotseat.addOnLayoutChangeListener(hotseatLayoutListener)
            layoutListenerAttached = true
        }
        if (!dragLayerLayoutListenerAttached) {
            dragLayer.addOnLayoutChangeListener(dragLayerLayoutListener)
            dragLayerLayoutListenerAttached = true
        }

        registerStateListener()
        ensureFloatingViewsAttached(dragLayer, hotseat)

        // Remove classic rectangular background while floating pill backdrop is active
        hotseat.background = null
        val insetH = dp(24)
        val snap = hotseatSnapshot
        if (snap != null) {
            hotseat.setPadding(
                snap.paddingLeft.coerceAtLeast(insetH),
                snap.paddingTop,
                snap.paddingRight.coerceAtLeast(insetH),
                snap.paddingBottom,
            )
        }

        backdropView?.updateStyle(config.backgroundOpacity, config.cornerRadiusDp)
        pageDotsView?.refreshThemeColors()
        updateFloatingGeometry()

        if (rebindPages) {
            rebindExtraPages()
        }
        applyFloatingVisibilityAndTransforms()
    }

    private fun restoreClassicMode() {
        pageAnimator?.cancel()
        currentPage = 0
        scrollPosition = 0f
        unregisterStateListener()

        val hotseat = launcher.hotseat
        if (hotseat != null && layoutListenerAttached) {
            hotseat.removeOnLayoutChangeListener(hotseatLayoutListener)
            layoutListenerAttached = false
        }
        val dragLayer = launcher.dragLayer
        if (dragLayer != null && dragLayerLayoutListenerAttached) {
            dragLayer.removeOnLayoutChangeListener(dragLayerLayoutListener)
            dragLayerLayoutListenerAttached = false
        }

        val snap = hotseatSnapshot
        if (hotseat != null && snap != null) {
            hotseat.background = snap.background
            hotseat.setPadding(snap.paddingLeft, snap.paddingTop, snap.paddingRight, snap.paddingBottom)
            hotseat.translationX = snap.translationX
            hotseat.translationY = snap.translationY
            hotseat.alpha = snap.alpha
            hotseat.visibility = snap.visibility
        }
        hotseatSnapshot = null

        val workspace = launcher.workspace
        val wsSnap = workspaceSnapshot
        if (workspace != null && wsSnap != null) {
            workspace.clipToPadding = wsSnap.clipToPadding
            workspace.setPadding(wsSnap.paddingLeft, wsSnap.paddingTop, wsSnap.paddingRight, wsSnap.paddingBottom)
            val pageIndicator = runCatching { workspace.pageIndicator as? View }.getOrNull()
            if (pageIndicator != null) {
                pageIndicator.translationY = wsSnap.pageIndicatorTranslationY
            }
        }
        workspaceSnapshot = null

        detachFloatingViews()
        pillBoundsRect.setEmpty()
    }

    private fun ensureFloatingViewsAttached(dragLayer: ViewGroup, hotseat: View) {
        val hotseatIndex = dragLayer.indexOfChild(hotseat).coerceAtLeast(0)

        if (backdropView == null) {
            val bg = FloatingDockBackdropView(launcher)
            val lp = InsettableFrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(76),
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                ignoreInsets = true
            }
            runCatching {
                dragLayer.addView(bg, hotseatIndex, lp)
                backdropView = bg
            }
        }

        val afterHotseatIndex = (dragLayer.indexOfChild(hotseat) + 1).coerceAtMost(dragLayer.childCount)
        if (page2View == null) {
            val p2 = FloatingDockExtraPageView(
                context = launcher,
                pageIndex = 1,
                onShortcutClick = { item -> DockStylePreferences.launchShortcut(launcher, item) },
                onShortcutLongClick = { pageIdx, itemIdx, item -> showShortcutActionDialog(pageIdx, itemIdx, item) },
                onAddClick = { pageIdx -> showAddShortcutPickerDialog(pageIdx) },
            ).apply { visibility = View.GONE }
            val lp = InsettableFrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(76),
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                ignoreInsets = true
            }
            runCatching {
                dragLayer.addView(p2, afterHotseatIndex, lp)
                page2View = p2
            }
        }

        if (page3View == null) {
            val p3 = FloatingDockExtraPageView(
                context = launcher,
                pageIndex = 2,
                onShortcutClick = { item -> DockStylePreferences.launchShortcut(launcher, item) },
                onShortcutLongClick = { pageIdx, itemIdx, item -> showShortcutActionDialog(pageIdx, itemIdx, item) },
                onAddClick = { pageIdx -> showAddShortcutPickerDialog(pageIdx) },
            ).apply { visibility = View.GONE }
            val lp = InsettableFrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(76),
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                ignoreInsets = true
            }
            runCatching {
                dragLayer.addView(p3, (dragLayer.indexOfChild(hotseat) + 2).coerceAtMost(dragLayer.childCount), lp)
                page3View = p3
            }
        }

        if (pageDotsView == null) {
            val dots = FloatingDockPageDotsView(launcher)
            val lp = InsettableFrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(12),
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                ignoreInsets = true
            }
            runCatching {
                dragLayer.addView(dots, (dragLayer.indexOfChild(hotseat) + 3).coerceAtMost(dragLayer.childCount), lp)
                pageDotsView = dots
            }
        }
    }

    private fun detachFloatingViews() {
        listOf(backdropView, page2View, page3View, pageDotsView).forEach { view ->
            if (view != null) {
                runCatching { (view.parent as? ViewGroup)?.removeView(view) }
            }
        }
        backdropView = null
        page2View = null
        page3View = null
        pageDotsView = null
    }

    private fun updateFloatingGeometry() {
        val dragLayer = launcher.dragLayer ?: return
        val hotseat = launcher.hotseat ?: return
        val screenW = dragLayer.width.takeIf { it > 0 } ?: launcher.resources.displayMetrics.widthPixels
        val screenH = dragLayer.height.takeIf { it > 0 } ?: launcher.resources.displayMetrics.heightPixels

        val rootInsets = ViewCompat.getRootWindowInsets(dragLayer)
        val navBottomInset = rootInsets
            ?.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.systemGestures())
            ?.bottom
            ?: hotseat.paddingBottom

        val horizontalMargin = dp(16)
        val extraDotsSpace = if (config.pageCount > 1) dp(14) else 0
        val bottomMargin = navBottomInset + dp(10) + extraDotsSpace
        val pillWidth = (screenW - horizontalMargin * 2).coerceAtLeast(dp(200))

        val iconContentHeight = (hotseat.height - hotseat.paddingTop - hotseat.paddingBottom)
            .takeIf { it > dp(48) }
            ?: dp(76)
        val pillHeight = (iconContentHeight + dp(8)).coerceIn(dp(64), dp(98))

        val pillTop = (screenH - bottomMargin - pillHeight).toFloat()
        pillBoundsRect.set(
            horizontalMargin.toFloat(),
            pillTop,
            (horizontalMargin + pillWidth).toFloat(),
            pillTop + pillHeight,
        )

        fun applyPillLayoutParams(view: View?, horizontalPadding: Int = 0) {
            view ?: return
            val lp = (view.layoutParams as? InsettableFrameLayout.LayoutParams)
                ?: InsettableFrameLayout.LayoutParams(pillWidth, pillHeight)
            lp.width = pillWidth
            lp.height = pillHeight
            lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            lp.bottomMargin = bottomMargin
            lp.ignoreInsets = true
            view.layoutParams = lp
            if (horizontalPadding > 0) {
                view.setPadding(horizontalPadding, dp(4), horizontalPadding, dp(4))
            }
        }

        applyPillLayoutParams(backdropView)
        applyPillLayoutParams(page2View, horizontalPadding = dp(10))
        applyPillLayoutParams(page3View, horizontalPadding = dp(10))

        pageDotsView?.let { dots ->
            val dotsLp = (dots.layoutParams as? InsettableFrameLayout.LayoutParams)
                ?: InsettableFrameLayout.LayoutParams(pillWidth, dp(12))
            dotsLp.width = pillWidth
            dotsLp.height = dp(12)
            dotsLp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            dotsLp.bottomMargin = navBottomInset + dp(6)
            dotsLp.ignoreInsets = true
            dots.layoutParams = dotsLp
        }

        // Align hotseat vertically into the floating capsule center if needed
        if (hotseat.height > 0 && hotseat.bottom > 0) {
            val hotseatVisualCenterY = hotseat.top + hotseat.paddingTop +
                (hotseat.height - hotseat.paddingTop - hotseat.paddingBottom) / 2f
            val pillCenterY = pillBoundsRect.centerY()
            val desiredShiftY = (pillCenterY - hotseatVisualCenterY).coerceIn(-dp(36f), dp(12f))
            hotseat.translationY = desiredShiftY
        }

        // Recalculate Workspace bottom padding & Page Indicator offset so the Floating Dock
        // never overlaps the bottom row of Home Screen icons or the Workspace Page Indicator.
        val workspace = launcher.workspace
        val wsSnap = workspaceSnapshot
        if (workspace != null && wsSnap != null && workspace.height > 0 && pillBoundsRect.top > 0f) {
            val desiredWorkspaceBottom = (pillBoundsRect.top - dp(8f)).toInt()
            val baselineContentBottom = workspace.bottom - wsSnap.paddingBottom
            val extraBottomPadding = (baselineContentBottom - desiredWorkspaceBottom).coerceAtLeast(0)
            val targetPaddingBottom = wsSnap.paddingBottom + extraBottomPadding
            if (workspace.paddingBottom != targetPaddingBottom) {
                workspace.clipToPadding = false
                workspace.setPadding(
                    wsSnap.paddingLeft,
                    wsSnap.paddingTop,
                    wsSnap.paddingRight,
                    targetPaddingBottom,
                )
            }
            val pageIndicator = runCatching { workspace.pageIndicator as? View }.getOrNull()
            if (pageIndicator != null) {
                val indicatorBaselineBottom = pageIndicator.bottom
                val indicatorOverlap = (indicatorBaselineBottom - desiredWorkspaceBottom).coerceAtLeast(0)
                val shiftUp = maxOf(extraBottomPadding, indicatorOverlap).toFloat()
                pageIndicator.translationY = wsSnap.pageIndicatorTranslationY - shiftUp
            }
        }
    }

    private fun applyFloatingVisibilityAndTransforms() {
        val hotseat = launcher.hotseat ?: return
        if (config.mode != DockStyleMode.FLOATING) return

        val showFloating = isHomeState
        val pillWidth = pillBoundsRect.width().takeIf { it > 0f }
            ?: (launcher.resources.displayMetrics.widthPixels - dp(32f))

        backdropView?.visibility = if (showFloating) View.VISIBLE else View.GONE

        if (!showFloating) {
            page2View?.visibility = View.GONE
            page3View?.visibility = View.GONE
            pageDotsView?.visibility = View.GONE
            hotseat.translationX = 0f
            hotseat.alpha = 1f
            return
        }

        // Page 0: Native Hotseat
        val hotseatAlpha = (1f - abs(scrollPosition)).coerceIn(0f, 1f)
        hotseat.translationX = -scrollPosition * pillWidth
        hotseat.alpha = hotseatAlpha
        hotseat.visibility = if (hotseatAlpha <= 0.02f) View.INVISIBLE else View.VISIBLE

        // Page 1: Extra Page 2
        page2View?.let { p2 ->
            if (config.pageCount >= 2) {
                val p2Alpha = (1f - abs(scrollPosition - 1f)).coerceIn(0f, 1f)
                p2.translationX = (1f - scrollPosition) * pillWidth
                p2.alpha = p2Alpha
                p2.visibility = if (p2Alpha > 0.02f) View.VISIBLE else View.GONE
            } else {
                p2.visibility = View.GONE
            }
        }

        // Page 2: Extra Page 3
        page3View?.let { p3 ->
            if (config.pageCount >= 3) {
                val p3Alpha = (1f - abs(scrollPosition - 2f)).coerceIn(0f, 1f)
                p3.translationX = (2f - scrollPosition) * pillWidth
                p3.alpha = p3Alpha
                p3.visibility = if (p3Alpha > 0.02f) View.VISIBLE else View.GONE
            } else {
                p3.visibility = View.GONE
            }
        }

        pageDotsView?.updateState(config.pageCount, scrollPosition)
    }

    private fun rebindExtraPages() {
        val maxSlots = PreferenceManager.getInstance(launcher).hotseatColumns.get()
            .coerceIn(3, DockStyleConfig.MAX_ITEMS_PER_EXTRA_PAGE)
        val iconSizePx = runCatching { launcher.deviceProfile.iconSizePx }.getOrDefault(dp(48))
        val locked = isLayoutLocked
        val labels = showDockLabels
        val snapshotPages = extraPages

        bindExtraPagesJob?.cancel()
        bindExtraPagesJob = launcher.lifecycleScope.launch {
            val (filtered2, filtered3, resolved2, resolved3) = withContext(Dispatchers.IO) {
                val f2 = snapshotPages.page2.filterNot { item ->
                    HiddenSpaceStorage.isHiddenPackage(launcher, DockStylePreferences.extractPackageName(item))
                }
                val f3 = snapshotPages.page3.filterNot { item ->
                    HiddenSpaceStorage.isHiddenPackage(launcher, DockStylePreferences.extractPackageName(item))
                }
                val r2 = f2.map { DockStylePreferences.resolveShortcut(launcher, it) }
                val r3 = f3.map { DockStylePreferences.resolveShortcut(launcher, it) }
                FilteredResolvedPages(f2, f3, r2, r3)
            }
            visiblePage2 = filtered2
            visiblePage3 = filtered3
            page2View?.bind(resolved2, maxSlots, locked, labels, iconSizePx)
            page3View?.bind(resolved3, maxSlots, locked, labels, iconSizePx)
        }
    }

    private fun showShortcutActionDialog(pageIndex: Int, itemIndex: Int, item: DockShortcutItem) {
        val visibleList = if (pageIndex == 1) visiblePage2 else visiblePage3
        val maxSlots = PreferenceManager.getInstance(launcher).hotseatColumns.get()
            .coerceIn(3, DockStyleConfig.MAX_ITEMS_PER_EXTRA_PAGE)
        val pkg = DockStylePreferences.extractPackageName(item)
        val isAppLocked = !pkg.isNullOrBlank() && AppLockManager.isAppLocked(launcher, pkg)

        val options = mutableListOf<Pair<String, () -> Unit>>()

        options.add(
            launcher.getString(R.string.zx_dock_replace_app) to {
                if (isLayoutLocked) {
                    Toast.makeText(launcher, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                } else {
                    showReplaceShortcutPickerDialog(pageIndex, item)
                }
            },
        )

        if (itemIndex > 0) {
            val prevItem = visibleList.getOrNull(itemIndex - 1)
            if (prevItem != null) {
                options.add(
                    launcher.getString(R.string.zx_dock_move_left) to {
                        if (isLayoutLocked) {
                            Toast.makeText(launcher, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                        } else {
                            launcher.lifecycleScope.launch {
                                DockStylePreferences.swapShortcutsById(launcher, pageIndex, item.id, prevItem.id)
                            }
                        }
                    },
                )
            }
        }
        if (itemIndex < visibleList.lastIndex) {
            val nextItem = visibleList.getOrNull(itemIndex + 1)
            if (nextItem != null) {
                options.add(
                    launcher.getString(R.string.zx_dock_move_right) to {
                        if (isLayoutLocked) {
                            Toast.makeText(launcher, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                        } else {
                            launcher.lifecycleScope.launch {
                                DockStylePreferences.swapShortcutsById(launcher, pageIndex, item.id, nextItem.id)
                            }
                        }
                    },
                )
            }
        }
        if (visibleList.size < maxSlots) {
            options.add(
                launcher.getString(R.string.zx_dock_add_app) to {
                    showAddShortcutPickerDialog(pageIndex)
                },
            )
        }
        if (!pkg.isNullOrBlank()) {
            val lockLabel = if (isAppLocked) {
                launcher.getString(R.string.zx_dock_unlock_app)
            } else {
                launcher.getString(R.string.zx_dock_lock_app)
            }
            options.add(
                lockLabel to {
                    toggleAppLockForPackage(pkg, item.label.ifBlank { pkg })
                },
            )
        }
        options.add(
            launcher.getString(R.string.zx_dock_remove_app) to {
                if (isLayoutLocked) {
                    Toast.makeText(launcher, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                } else {
                    launcher.lifecycleScope.launch {
                        DockStylePreferences.removeShortcut(launcher, pageIndex, item.id)
                    }
                }
            },
        )

        activeDialog?.dismiss()
        activeDialog = AlertDialog.Builder(launcher)
            .setTitle(item.label.ifBlank { launcher.getString(R.string.zx_dock_page_title, pageIndex + 1) })
            .setItems(options.map { it.first }.toTypedArray()) { _, which ->
                options.getOrNull(which)?.second?.invoke()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun toggleAppLockForPackage(packageName: String, appLabel: String) {
        launcher.lifecycleScope.launch {
            val prefs2 = PreferenceManager2.getInstance(launcher)
            val currentLocked = prefs2.lockedApps.get().first()
            val willLock = packageName !in currentLocked
            val updated = if (willLock) {
                currentLocked + packageName
            } else {
                currentLocked - packageName
            }
            prefs2.lockedApps.set(updated)
            if (willLock) {
                AppLockManager.clearUnlocked(packageName)
            }
            val msgRes = if (willLock) {
                R.string.zx_dock_app_locked_toast
            } else {
                R.string.zx_dock_app_unlocked_toast
            }
            Toast.makeText(launcher, launcher.getString(msgRes, appLabel), Toast.LENGTH_SHORT).show()
        }
    }

    private fun showReplaceShortcutPickerDialog(pageIndex: Int, targetItem: DockShortcutItem) {
        if (isLayoutLocked) {
            Toast.makeText(launcher, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
            return
        }

        launcher.lifecycleScope.launch {
            val allApps = withContext(Dispatchers.IO) {
                DockStylePreferences.loadAllLaunchableApps(launcher)
            }
            if (launcher.isFinishing || launcher.isDestroyed) return@launch

            val existing = extraPages.itemsForPage(pageIndex)
                .filterNot { it.id == targetItem.id }
                .map { it.componentName to it.userSerialNumber }
                .toSet()
            val available = allApps.filterNot {
                (it.componentName.flattenToShortString() to it.userSerialNumber) in existing
            }
            if (available.isEmpty()) return@launch

            val labels = available.map { opt ->
                if (opt.isWorkProfile) "${opt.label} (${launcher.getString(R.string.zx_dock_work_profile_tag)})" else opt.label
            }.toTypedArray()

            activeDialog?.dismiss()
            activeDialog = AlertDialog.Builder(launcher)
                .setTitle(launcher.getString(R.string.zx_dock_replace_app_title, targetItem.label.ifBlank { launcher.getString(R.string.zx_dock_page_title, pageIndex + 1) }))
                .setItems(labels) { _, which ->
                    val chosen = available.getOrNull(which) ?: return@setItems
                    launcher.lifecycleScope.launch {
                        DockStylePreferences.replaceShortcut(launcher, pageIndex, targetItem.id, chosen)
                    }
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    private fun showAddShortcutPickerDialog(pageIndex: Int) {
        if (isLayoutLocked) {
            Toast.makeText(launcher, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
            return
        }

        val maxSlots = PreferenceManager.getInstance(launcher).hotseatColumns.get()
            .coerceIn(3, DockStyleConfig.MAX_ITEMS_PER_EXTRA_PAGE)

        launcher.lifecycleScope.launch {
            val allApps = withContext(Dispatchers.IO) {
                DockStylePreferences.loadAllLaunchableApps(launcher)
            }
            if (launcher.isFinishing || launcher.isDestroyed) return@launch

            val existing = extraPages.itemsForPage(pageIndex)
                .map { it.componentName to it.userSerialNumber }
                .toSet()
            val available = allApps.filterNot {
                (it.componentName.flattenToShortString() to it.userSerialNumber) in existing
            }
            if (available.isEmpty()) return@launch

            val labels = available.map { opt ->
                if (opt.isWorkProfile) "${opt.label} (${launcher.getString(R.string.zx_dock_work_profile_tag)})" else opt.label
            }.toTypedArray()

            activeDialog?.dismiss()
            activeDialog = AlertDialog.Builder(launcher)
                .setTitle(launcher.getString(R.string.zx_dock_add_app_to_page, pageIndex + 1))
                .setItems(labels) { _, which ->
                    val chosen = available.getOrNull(which) ?: return@setItems
                    launcher.lifecycleScope.launch {
                        DockStylePreferences.addShortcut(launcher, pageIndex, chosen, maxSlots)
                    }
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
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

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), launcher.resources.displayMetrics).toInt()

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, launcher.resources.displayMetrics)

    private data class PentaState(
        val config: DockStyleConfig,
        val pages: DockExtraPagesState,
        val locked: Boolean,
        val showLabels: Boolean,
        val hiddenConfig: HiddenSpaceConfig,
    )

    private data class FilteredResolvedPages(
        val filtered2: List<DockShortcutItem>,
        val filtered3: List<DockShortcutItem>,
        val resolved2: List<ResolvedDockShortcut>,
        val resolved3: List<ResolvedDockShortcut>,
    )
}
