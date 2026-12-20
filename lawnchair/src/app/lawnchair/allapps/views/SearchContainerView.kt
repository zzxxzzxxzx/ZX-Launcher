package app.lawnchair.allapps.views

import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.RelativeLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zzxxzzxxzx.zxlauncher.tabs.CustomTabLifecycleManager
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveBreathe
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppDrawerStrip
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppRepository
import kotlin.math.roundToInt
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import app.lawnchair.allapps.LawnchairAlphabeticalAppsList
import app.lawnchair.allapps.tabs.DrawerTab
import app.lawnchair.allapps.tabs.DrawerTabPosition
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.asState
import app.lawnchair.preferences2.firstCached
import app.lawnchair.search.LawnchairSearchUiDelegate
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.R
import com.android.launcher3.allapps.AllAppsRecyclerView
import com.android.launcher3.allapps.LauncherAllAppsContainerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchContainerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LauncherAllAppsContainerView(context, attrs, defStyleAttr) {

    private val prefs2 = PreferenceManager2.getInstance(context)
    private var tabBarView: ComposeView? = null
    private var tabBarViewId: Int = View.NO_ID
    private var webAppsStripView: ComposeView? = null
    private var emptyTabView: ComposeView? = null
    private val selectedTabId = MutableStateFlow(TAB_ALL_ID)
    private val selectedTabEmptyState = MutableStateFlow(false)
    private var tabObserverJob: Job? = null
    private var webAppsObserverJob: Job? = null
    private var showScrollbarJob: Job? = null
    private var reconcileJob: Job? = null
    private var pendingLayoutRunnable: Runnable? = null
    private var mainRecyclerView: AllAppsRecyclerView? = null
    private var lastTopInset: Int = 0
    private var lastBottomInset: Int = 0
    private var measuredTabBarHeight: Int = 0
    private var measuredWebAppsStripHeight: Int = 0
    private var hasVisibleWebAppsInTab: Boolean = false
    private var latestTabState: TabBarState? = null
    private var extraTopPaddingPx: Int = 0
    private var extraBottomPaddingPx: Int = 0
    private var pendingFilterRunnable: Runnable? = null
    private var fastScrollerEnabled: Boolean = true
    private var lastAppliedHeaderTopExtra: Int = 0
    private var lastAppliedFastScrollerTopExtra: Int = 0
    private var lastAppliedBottomAnchored: Boolean? = null
    private var lastAppliedListBottomGap: Int = -1
    private var lastAppliedFastScrollerBottomMargin: Int = -1

    override fun createSearchUiDelegate() = LawnchairSearchUiDelegate(this)

    override fun onFinishInflate() {
        super.onFinishInflate()
        mainRecyclerView = findViewById(R.id.apps_list_view)
        mSearchContainer?.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, oldBottom ->
            if (bottom != oldBottom) {
                scheduleTabBarLayout()
            }
        }
        setupCustomTabBar()
    }

    private fun scheduleTabBarLayout() {
        pendingLayoutRunnable?.let { removeCallbacks(it) }
        val runnable = Runnable {
            pendingLayoutRunnable = null
            latestTabState?.let { applyTabBarLayout(it) }
        }
        pendingLayoutRunnable = runnable
        post(runnable)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val lifecycleOwner = findViewTreeLifecycleOwner() ?: return
        reconcileJob?.cancel()
        reconcileJob = lifecycleOwner.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                WebAppRepository.ensureLoaded(context)
            }
            CustomTabLifecycleManager.reconcile(
                context = context,
                applyAutoAssignForNewApps = true,
                force = false,
            )
        }
        tabObserverJob?.cancel()
        tabObserverJob = combine(
            prefs2.appDrawerTabsEnabled.get(),
            prefs2.appDrawerTabs.get(),
            prefs2.appDrawerTabPosition.get(),
            selectedTabId,
        ) { enabled, tabs, position, currentId ->
            TabBarState(enabled, tabs, position, currentId)
        }.catch { throwable ->
            Log.e(TAG, "Error observing app drawer tabs state", throwable)
        }.onEach { state ->
            latestTabState = state
            applyTabBarLayout(state)
            applyTabFilter(state)
        }.launchIn(lifecycleOwner.lifecycleScope)

        webAppsObserverJob?.cancel()
        webAppsObserverJob = combine(
            WebAppRepository.shortcuts,
            selectedTabId,
        ) { shortcuts, currentTabId ->
            currentTabId != TAB_ALL_ID && shortcuts.any { currentTabId in it.drawerTabIds }
        }.onEach { hasWebApps ->
            hasVisibleWebAppsInTab = hasWebApps
            latestTabState?.let { state ->
                applyTabBarLayout(state)
                applyTabFilter(state)
            }
        }.launchIn(lifecycleOwner.lifecycleScope)

        showScrollbarJob?.cancel()
        showScrollbarJob = prefs2.showScrollbar.get()
            .catch { throwable ->
                Log.e(TAG, "Error observing showScrollbar preference", throwable)
            }
            .onEach { show ->
                setShowFastScroller(show)
            }
            .launchIn(lifecycleOwner.lifecycleScope)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        scheduleTabBarLayout()
    }

    override fun onDetachedFromWindow() {
        pendingLayoutRunnable?.let { removeCallbacks(it) }
        pendingLayoutRunnable = null
        pendingFilterRunnable?.let { mainRecyclerView?.removeCallbacks(it) }
        pendingFilterRunnable = null
        reconcileJob?.cancel()
        reconcileJob = null
        tabObserverJob?.cancel()
        tabObserverJob = null
        webAppsObserverJob?.cancel()
        webAppsObserverJob = null
        showScrollbarJob?.cancel()
        showScrollbarJob = null
        super.onDetachedFromWindow()
    }

    override fun setInsets(insets: Rect) {
        super.setInsets(insets)
        scheduleTabBarLayout()
    }

    override fun rebindAdapters(force: Boolean) {
        super.rebindAdapters(force)
        lastAppliedBottomAnchored = null
        lastAppliedListBottomGap = -1
        lastAppliedFastScrollerBottomMargin = -1
        latestTabState?.let { state ->
            applyTabBarLayout(state)
        }
    }

    override fun getExtraTopPadding(): Int = extraTopPaddingPx

    override fun getExtraBottomPadding(): Int = extraBottomPaddingPx

    override fun reset(animate: Boolean) {
        super.reset(animate)
        updateTabBarVisibility()
        applyFastScrollerVisibilityState()
        updateEmptyTabOverlayVisibility()
    }

    override fun onClearSearchResult() {
        super.onClearSearchResult()
        updateTabBarVisibility()
        applyFastScrollerVisibilityState()
        updateEmptyTabOverlayVisibility()
    }

    override fun setShowFastScroller(show: Boolean) {
        fastScrollerEnabled = show
        super.setShowFastScroller(show)
        applyFastScrollerVisibilityState()
    }

    override fun updateSearchResultsVisibility() {
        super.updateSearchResultsVisibility()
        applyFastScrollerVisibilityState()
        updateEmptyTabOverlayVisibility()
    }

    override fun shouldContainerScroll(ev: MotionEvent): Boolean {
        val bar = tabBarView
        if (bar != null && bar.visibility == View.VISIBLE &&
            runCatching { mActivityContext.dragLayer.isEventOverView(bar, ev) }.getOrDefault(false)
        ) {
            return false
        }
        val strip = webAppsStripView
        if (strip != null && strip.visibility == View.VISIBLE &&
            runCatching { mActivityContext.dragLayer.isEventOverView(strip, ev) }.getOrDefault(false)
        ) {
            return false
        }
        if (!fastScrollerEnabled) {
            mTouchHandler = null
        }
        return super.shouldContainerScroll(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!fastScrollerEnabled) {
            mTouchHandler = null
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!fastScrollerEnabled) {
            mTouchHandler = null
        }
        return super.onTouchEvent(ev)
    }

    private fun applyFastScrollerVisibilityState() {
        val scroller = mFastScroller ?: return
        val shouldShow = fastScrollerEnabled && !isSearching
        if (!shouldShow) {
            runCatching { scroller.endFastScrolling() }
            if (mTouchHandler === scroller) {
                mTouchHandler = null
            }
            scroller.isEnabled = false
            scroller.visibility = View.GONE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { scroller.systemGestureExclusionRects = emptyList() }
            }
            findViewById<View>(R.id.fast_scroller_popup)?.apply {
                animate().cancel()
                alpha = 0f
                visibility = View.GONE
            }
            findViewById<View>(R.id.scroll_letter_layout)?.apply {
                animate().cancel()
                alpha = 0f
                visibility = View.GONE
            }
        } else {
            scroller.isEnabled = true
            scroller.visibility = View.VISIBLE
        }
    }

    private fun setupCustomTabBar() {
        val generatedTabBarId = View.generateViewId()
        tabBarViewId = generatedTabBarId
        val composeView = ComposeView(context).apply {
            id = generatedTabBarId
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                LawnchairTheme {
                    val enabled by prefs2.appDrawerTabsEnabled.asState()
                    val tabs by prefs2.appDrawerTabs.asState()
                    val currentId by selectedTabId.asStateFlowValue()
                    if (enabled && tabs.isNotEmpty()) {
                        val onSelect: (String) -> Unit = { id ->
                            selectedTabId.value = id
                            if (isSearching || mSearchUiManager?.editText?.hasFocus() == true) {
                                runCatching { mSearchUiManager?.resetSearch() }
                            }
                        }
                        DrawerTabBarContent(
                            tabs = tabs,
                            selectedTabId = currentId,
                            onSelectTab = onSelect,
                        )
                    }
                }
            }
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                val newHeight = v.height
                if (newHeight > 0 && newHeight != measuredTabBarHeight) {
                    measuredTabBarHeight = newHeight
                    scheduleTabBarLayout()
                }
            }
        }
        tabBarView = composeView
        val initialLp = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            if (!isSearchBarHidden() && !isSearchBarFloating() && mSearchContainer != null) {
                addRule(RelativeLayout.BELOW, R.id.search_container_all_apps)
            } else {
                addRule(RelativeLayout.ALIGN_PARENT_TOP)
            }
        }
        addView(composeView, initialLp)

        val stripComposeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                LawnchairTheme {
                    val enabled by prefs2.appDrawerTabsEnabled.asState()
                    val currentId by selectedTabId.asStateFlowValue()
                    val allWebApps by WebAppRepository.shortcuts.collectAsState()
                    val tabWebApps = remember(enabled, currentId, allWebApps) {
                        if (enabled && currentId != TAB_ALL_ID) {
                            allWebApps.filter { currentId in it.drawerTabIds }
                        } else {
                            emptyList()
                        }
                    }
                    if (tabWebApps.isNotEmpty()) {
                        WebAppDrawerStrip(shortcuts = tabWebApps)
                    }
                }
            }
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                val newHeight = v.height
                if (newHeight != measuredWebAppsStripHeight) {
                    measuredWebAppsStripHeight = newHeight
                    scheduleTabBarLayout()
                }
            }
        }
        webAppsStripView = stripComposeView
        val stripLp = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            addRule(RelativeLayout.ALIGN_PARENT_TOP)
        }
        addView(stripComposeView, stripLp)

        val emptyComposeView = ComposeView(context).apply {
            visibility = View.GONE
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                LawnchairTheme {
                    val isEmpty by selectedTabEmptyState.asStateFlowValue()
                    if (isEmpty) {
                        DrawerTabEmptyState()
                    }
                }
            }
        }
        emptyTabView = emptyComposeView
        val emptyLp = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            addRule(RelativeLayout.CENTER_IN_PARENT)
        }
        addView(emptyComposeView, emptyLp)
        mSearchContainer?.bringToFront()

        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val resolvedTop = systemBars.top
            val resolvedBottom = maxOf(systemBars.bottom, navBars.bottom)
            val topChanged = lastTopInset != resolvedTop
            val bottomChanged = lastBottomInset != resolvedBottom
            lastTopInset = resolvedTop
            lastBottomInset = resolvedBottom
            if (topChanged || bottomChanged) {
                latestTabState?.let { applyTabBarLayout(it) }
            }
            insets
        }
        ViewCompat.requestApplyInsets(this)
    }

    private fun applyTabBarLayout(state: TabBarState) {
        val bar = tabBarView ?: return
        val visible = state.enabled && state.tabs.isNotEmpty()
        val targetVisibility = if (visible) View.VISIBLE else View.GONE
        if (bar.visibility != targetVisibility) {
            bar.visibility = targetVisibility
        }
        val strip = webAppsStripView
        val showWebAppsStrip = visible && hasVisibleWebAppsInTab && !isSearching
        val stripVisibility = if (showWebAppsStrip) View.VISIBLE else View.GONE
        if (strip != null && strip.visibility != stripVisibility) {
            strip.visibility = stripVisibility
        }
        val webAppsStripHeightPx = if (showWebAppsStrip) {
            measuredWebAppsStripHeight.takeIf { it > 0 }
                ?: strip?.height?.takeIf { it > 0 }
                ?: (96 * resources.displayMetrics.density).toInt()
        } else {
            0
        }

        val searchBarHidden = isSearchBarHidden()
        val isOnSheet = runCatching { mActivityContext.deviceProfile.shouldShowAllAppsOnSheet() }.getOrDefault(false)
        if (!visible) {
            syncBottomContainerAndScrollerBounds(anchorAboveBottomTab = false, listToTabGapPx = 0)
            if (searchBarHidden && !isOnSheet) {
                val effectiveTopInset = maxOf(lastTopInset, topInset)
                val statusBarClearance = (effectiveTopInset - paddingTop).coerceAtLeast(0)
                setExtraRecyclerPadding(topExtra = statusBarClearance, bottomExtra = 0)
                syncHeaderAndScrollerTopOffset(statusBarClearance)
            } else {
                setExtraRecyclerPadding(topExtra = 0, bottomExtra = 0)
                syncHeaderAndScrollerTopOffset(0)
            }
            return
        }

        val searchAtTop = !searchBarHidden &&
            !isSearchBarFloating() &&
            mSearchContainer != null &&
            mSearchContainer.visibility == View.VISIBLE &&
            mSearchContainer.parent === this

        val lp = (bar.layoutParams as? RelativeLayout.LayoutParams) ?: RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT,
        )
        val fallbackHeightPx = (52 * resources.displayMetrics.density).toInt()
        val maxReasonableTabHeight = if (height > 0) height / 3 else Int.MAX_VALUE
        val tabBarHeightPx = measuredTabBarHeight.takeIf { it > 0 && it < maxReasonableTabHeight }
            ?: bar.height.takeIf { it > 0 && it < maxReasonableTabHeight }
            ?: fallbackHeightPx
        val navClearancePx = (8 * resources.displayMetrics.density).toInt()
        val listToTabGapPx = (8 * resources.displayMetrics.density).toInt()
        val isBottom = state.position == DrawerTabPosition.BOTTOM
        val searchAtTopPortrait = !isBottom && searchAtTop
        val targetTopMargin: Int
        val targetBottomMargin: Int
        if (isBottom) {
            val effectiveBottomInset = maxOf(lastBottomInset, bottomInset, navBarScrimHeight)
            val floatingSearchOffset = if (isSearchBarFloating() && !searchBarHidden) {
                mSearchContainer?.height ?: 0
            } else {
                0
            }
            val topClearance = if (searchBarHidden && !isOnSheet) {
                (maxOf(lastTopInset, topInset) - paddingTop).coerceAtLeast(0)
            } else {
                0
            }
            targetTopMargin = 0
            targetBottomMargin = effectiveBottomInset + floatingSearchOffset + navClearancePx
            setExtraRecyclerPadding(
                topExtra = topClearance + webAppsStripHeightPx,
                bottomExtra = 0,
            )
        } else if (searchAtTopPortrait) {
            targetTopMargin = 0
            targetBottomMargin = 0
            setExtraRecyclerPadding(topExtra = tabBarHeightPx + webAppsStripHeightPx, bottomExtra = 0)
        } else {
            if (isOnSheet) {
                targetTopMargin = resources.getDimensionPixelSize(R.dimen.bottom_sheet_handle_area_height)
                targetBottomMargin = 0
                setExtraRecyclerPadding(topExtra = tabBarHeightPx + webAppsStripHeightPx, bottomExtra = 0)
            } else {
                val effectiveTopInset = maxOf(lastTopInset, topInset)
                targetTopMargin = (effectiveTopInset - paddingTop).coerceAtLeast(0)
                targetBottomMargin = 0
                setExtraRecyclerPadding(
                    topExtra = targetTopMargin + tabBarHeightPx + webAppsStripHeightPx,
                    bottomExtra = 0,
                )
            }
        }

        val currentRules = lp.rules
        val hasBottomRule = currentRules[RelativeLayout.ALIGN_PARENT_BOTTOM] != 0
        val hasTopRule = currentRules[RelativeLayout.ALIGN_PARENT_TOP] != 0
        val hasBelowSearchRule = currentRules[RelativeLayout.BELOW] == R.id.search_container_all_apps
        val hasStartRule = currentRules[RelativeLayout.ALIGN_PARENT_START] != 0
        val needsUpdate = lp.width != RelativeLayout.LayoutParams.MATCH_PARENT ||
            lp.height != RelativeLayout.LayoutParams.WRAP_CONTENT ||
            lp.marginStart != 0 ||
            hasStartRule ||
            lp.topMargin != targetTopMargin ||
            lp.bottomMargin != targetBottomMargin ||
            (isBottom && (!hasBottomRule || hasTopRule || hasBelowSearchRule)) ||
            (searchAtTopPortrait && (!hasBelowSearchRule || hasTopRule || hasBottomRule)) ||
            (!isBottom && !searchAtTopPortrait && (!hasTopRule || hasBottomRule || hasBelowSearchRule))

        if (needsUpdate) {
            lp.width = RelativeLayout.LayoutParams.MATCH_PARENT
            lp.height = RelativeLayout.LayoutParams.WRAP_CONTENT
            lp.marginStart = 0
            lp.removeRule(RelativeLayout.ALIGN_PARENT_START)
            if (isBottom) {
                lp.removeRule(RelativeLayout.ALIGN_PARENT_TOP)
                lp.removeRule(RelativeLayout.BELOW)
                lp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
            } else if (searchAtTopPortrait) {
                lp.removeRule(RelativeLayout.ALIGN_PARENT_TOP)
                lp.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                lp.addRule(RelativeLayout.BELOW, R.id.search_container_all_apps)
            } else {
                lp.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                lp.removeRule(RelativeLayout.BELOW)
                lp.addRule(RelativeLayout.ALIGN_PARENT_TOP)
            }
            lp.topMargin = targetTopMargin
            lp.bottomMargin = targetBottomMargin
            bar.layoutParams = lp
        }

        if (strip != null && showWebAppsStrip) {
            val stripTopOffset = when {
                isBottom -> when {
                    searchAtTop -> 0
                    isOnSheet -> resources.getDimensionPixelSize(R.dimen.bottom_sheet_handle_area_height)
                    searchBarHidden -> (maxOf(lastTopInset, topInset) - paddingTop).coerceAtLeast(0)
                    else -> 0
                }
                searchAtTopPortrait -> tabBarHeightPx
                else -> targetTopMargin + tabBarHeightPx
            }
            val currentStripLp = strip.layoutParams as? RelativeLayout.LayoutParams
            val hasBelowRule = currentStripLp?.rules?.get(RelativeLayout.BELOW) == R.id.search_container_all_apps
            val hasTopRule = (currentStripLp?.rules?.get(RelativeLayout.ALIGN_PARENT_TOP) ?: 0) != 0
            val stripNeedsUpdate = currentStripLp == null ||
                currentStripLp.topMargin != stripTopOffset ||
                currentStripLp.marginStart != 0 ||
                (searchAtTop && (!hasBelowRule || hasTopRule)) ||
                (!searchAtTop && (!hasTopRule || hasBelowRule))
            if (stripNeedsUpdate) {
                val stripLp = currentStripLp ?: RelativeLayout.LayoutParams(
                    RelativeLayout.LayoutParams.MATCH_PARENT,
                    RelativeLayout.LayoutParams.WRAP_CONTENT,
                )
                stripLp.width = RelativeLayout.LayoutParams.MATCH_PARENT
                stripLp.height = RelativeLayout.LayoutParams.WRAP_CONTENT
                stripLp.removeRule(RelativeLayout.BELOW)
                stripLp.removeRule(RelativeLayout.ALIGN_PARENT_TOP)
                if (searchAtTop) {
                    stripLp.addRule(RelativeLayout.BELOW, R.id.search_container_all_apps)
                } else {
                    stripLp.addRule(RelativeLayout.ALIGN_PARENT_TOP)
                }
                stripLp.topMargin = stripTopOffset
                stripLp.marginStart = 0
                strip.layoutParams = stripLp
            }
        }

        if (searchAtTop && mSearchContainer != null && indexOfChild(mSearchContainer) != childCount - 1) {
            mSearchContainer.bringToFront()
        }
        val topHeaderOffset = (if (visible && !isBottom) tabBarHeightPx + (if (!searchAtTopPortrait && !isOnSheet) targetTopMargin else 0) else 0) + webAppsStripHeightPx
        syncHeaderAndScrollerTopOffset(topHeaderOffset)
        syncBottomContainerAndScrollerBounds(
            anchorAboveBottomTab = visible && isBottom,
            listToTabGapPx = if (visible && isBottom) listToTabGapPx else 0,
        )
    }

    /**
     * Constrains the App Drawer RecyclerView container(s) and Fast Scroller via
     * [RelativeLayout.ABOVE] so their bottom edge physically terminates above the bottom Custom
     * Tab Bar (clipping items cleanly above the tab bar instead of scrolling behind it).
     * Resets to default rules when tabs are disabled or positioned at Top.
     */
    private fun syncBottomContainerAndScrollerBounds(
        anchorAboveBottomTab: Boolean,
        listToTabGapPx: Int,
    ) {
        val barId = tabBarViewId
        val shouldAnchorAbove = anchorAboveBottomTab && barId != View.NO_ID
        val appsContainer = runCatching { appsRecyclerViewContainer }.getOrNull()
        val searchRv = findViewById<View>(R.id.search_results_list_view)

        val appsLp = appsContainer?.layoutParams as? RelativeLayout.LayoutParams
        val searchLp = searchRv?.layoutParams as? RelativeLayout.LayoutParams
        val appsNeedsUpdate = appsLp != null && (
            appsContainer.clipToOutline != shouldAnchorAbove ||
                (shouldAnchorAbove && (appsLp.rules[RelativeLayout.ABOVE] != barId || appsLp.bottomMargin != listToTabGapPx)) ||
                (!shouldAnchorAbove && (appsLp.rules[RelativeLayout.ABOVE] != 0 || appsLp.bottomMargin != 0))
            )
        val searchNeedsUpdate = searchLp != null && (
            searchRv.clipToOutline != shouldAnchorAbove ||
                (shouldAnchorAbove && (searchLp.rules[RelativeLayout.ABOVE] != barId || searchLp.bottomMargin != listToTabGapPx)) ||
                (!shouldAnchorAbove && (searchLp.rules[RelativeLayout.ABOVE] != 0 || searchLp.bottomMargin != 0))
            )

        if (lastAppliedBottomAnchored != shouldAnchorAbove ||
            lastAppliedListBottomGap != listToTabGapPx ||
            appsNeedsUpdate ||
            searchNeedsUpdate
        ) {
            lastAppliedBottomAnchored = shouldAnchorAbove
            lastAppliedListBottomGap = listToTabGapPx

            if (appsContainer != null && appsLp != null) {
                if (shouldAnchorAbove) {
                    appsLp.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                    appsLp.addRule(RelativeLayout.ABOVE, barId)
                    appsLp.bottomMargin = listToTabGapPx
                    appsContainer.outlineProvider = ViewOutlineProvider.BOUNDS
                    appsContainer.clipToOutline = true
                } else {
                    appsLp.removeRule(RelativeLayout.ABOVE)
                    appsLp.bottomMargin = 0
                    appsContainer.clipToOutline = false
                }
                appsContainer.layoutParams = appsLp
                appsContainer.requestLayout()
            }

            if (searchRv != null && searchLp != null) {
                if (shouldAnchorAbove) {
                    searchLp.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                    searchLp.addRule(RelativeLayout.ABOVE, barId)
                    searchLp.bottomMargin = listToTabGapPx
                    searchRv.outlineProvider = ViewOutlineProvider.BOUNDS
                    searchRv.clipToOutline = true
                } else {
                    searchLp.removeRule(RelativeLayout.ABOVE)
                    searchLp.bottomMargin = 0
                    searchRv.clipToOutline = false
                }
                searchRv.layoutParams = searchLp
                searchRv.requestLayout()
            }
        }

        val defaultScrollerBottomMargin = if (isSearchBarFloating()) {
            (mSearchContainer?.height ?: 0) +
                resources.getDimensionPixelSize(R.dimen.fastscroll_bottom_margin_floating_search)
        } else {
            0
        }
        val targetScrollerBottomMargin = if (shouldAnchorAbove) {
            listToTabGapPx
        } else {
            defaultScrollerBottomMargin
        }

        val scroller = mFastScroller
        val scrollerLp = scroller?.layoutParams as? RelativeLayout.LayoutParams
        val scrollerNeedsUpdate = scrollerLp != null && (
            (shouldAnchorAbove && (scrollerLp.rules[RelativeLayout.ABOVE] != barId || scrollerLp.rules[RelativeLayout.ALIGN_PARENT_BOTTOM] != 0 || scrollerLp.bottomMargin != targetScrollerBottomMargin)) ||
                (!shouldAnchorAbove && (scrollerLp.rules[RelativeLayout.ABOVE] != 0 || scrollerLp.rules[RelativeLayout.ALIGN_PARENT_BOTTOM] == 0 || scrollerLp.bottomMargin != targetScrollerBottomMargin))
            )

        if (lastAppliedFastScrollerBottomMargin != targetScrollerBottomMargin || scrollerNeedsUpdate) {
            lastAppliedFastScrollerBottomMargin = targetScrollerBottomMargin
            if (scroller != null && scrollerLp != null) {
                if (shouldAnchorAbove) {
                    scrollerLp.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                    scrollerLp.addRule(RelativeLayout.ABOVE, barId)
                } else {
                    scrollerLp.removeRule(RelativeLayout.ABOVE)
                    scrollerLp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                }
                scrollerLp.bottomMargin = targetScrollerBottomMargin
                scroller.layoutParams = scrollerLp
                scroller.requestLayout()
            }
            findViewById<View>(R.id.scroll_letter_layout)?.let { letterLayout ->
                val letterLp = letterLayout.layoutParams as? RelativeLayout.LayoutParams
                if (letterLp != null) {
                    if (shouldAnchorAbove) {
                        letterLp.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                        letterLp.addRule(RelativeLayout.ABOVE, barId)
                    } else {
                        letterLp.removeRule(RelativeLayout.ABOVE)
                        letterLp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                    }
                    letterLp.bottomMargin = targetScrollerBottomMargin
                    letterLayout.layoutParams = letterLp
                    letterLayout.requestLayout()
                }
            }
        }
    }

    private fun syncHeaderAndScrollerTopOffset(topTabHeightPx: Int) {
        val header = mHeader
        if (header != null) {
            val headerLp = header.layoutParams as? RelativeLayout.LayoutParams
            if (headerLp != null && lastAppliedHeaderTopExtra != topTabHeightPx) {
                val delta = topTabHeightPx - lastAppliedHeaderTopExtra
                headerLp.topMargin = (headerLp.topMargin + delta).coerceAtLeast(0)
                lastAppliedHeaderTopExtra = topTabHeightPx
                header.layoutParams = headerLp
            }
        }
        val scroller = mFastScroller
        if (scroller != null) {
            val scrollerLp = scroller.layoutParams as? RelativeLayout.LayoutParams
            if (scrollerLp != null && lastAppliedFastScrollerTopExtra != topTabHeightPx) {
                val delta = topTabHeightPx - lastAppliedFastScrollerTopExtra
                scrollerLp.topMargin = (scrollerLp.topMargin + delta).coerceAtLeast(0)
                lastAppliedFastScrollerTopExtra = topTabHeightPx
                scroller.layoutParams = scrollerLp
            }
        }
    }

    private fun updateTabBarVisibility() {
        val state = latestTabState
        if (state != null) {
            applyTabBarLayout(state)
            return
        }
        val bar = tabBarView ?: return
        val enabled = runCatching { prefs2.appDrawerTabsEnabled.firstCached() }.getOrDefault(false)
        val hasTabs = runCatching { prefs2.appDrawerTabs.firstCached().isNotEmpty() }.getOrDefault(false)
        val visible = enabled && hasTabs
        bar.visibility = if (visible) View.VISIBLE else View.GONE
        if (!visible) {
            syncBottomContainerAndScrollerBounds(anchorAboveBottomTab = false, listToTabGapPx = 0)
            setExtraRecyclerPadding(topExtra = 0, bottomExtra = 0)
        }
    }

    private fun resolveMainRecyclerView(): AllAppsRecyclerView? {
        val cached = mainRecyclerView
        if (cached != null && cached.isAttachedToWindow) {
            return cached
        }
        return findViewById<AllAppsRecyclerView>(R.id.apps_list_view)?.also {
            mainRecyclerView = it
        }
    }

    private fun setExtraRecyclerPadding(topExtra: Int, bottomExtra: Int) {
        if (extraTopPaddingPx != topExtra || extraBottomPaddingPx != bottomExtra) {
            extraTopPaddingPx = topExtra
            extraBottomPaddingPx = bottomExtra
            reapplyAdapterPaddings()
        }
    }

    private fun applyTabFilter(state: TabBarState) {
        val rv = resolveMainRecyclerView() ?: return
        val targetPackages: Set<String>? = if (!state.enabled || state.tabs.isEmpty() || state.selectedId == TAB_ALL_ID) {
            null
        } else {
            val tab = state.tabs.firstOrNull { it.id == state.selectedId }
            if (tab == null) {
                selectedTabId.value = TAB_ALL_ID
                null
            } else {
                tab.packageNames.toSet()
            }
        }

        pendingFilterRunnable?.let { rv.removeCallbacks(it) }
        val applyAction = object : Runnable {
            override fun run() {
                if (pendingFilterRunnable === this) {
                    pendingFilterRunnable = null
                }
                try {
                    val activeRv = resolveMainRecyclerView() ?: return
                    if (!activeRv.isAttachedToWindow) return
                    if (activeRv.isComputingLayout) {
                        pendingFilterRunnable = this
                        activeRv.post(this)
                        return
                    }
                    val appsList = activeRv.apps as? LawnchairAlphabeticalAppsList<*> ?: return
                    if (appsList.getTabPackageFilter() != targetPackages) {
                        activeRv.stopScroll()
                        (activeRv.layoutManager as? GridLayoutManager)?.spanSizeLookup?.invalidateSpanIndexCache()
                        appsList.setTabPackageFilter(targetPackages)
                        if ((activeRv.adapter?.itemCount ?: 0) > 0) {
                            activeRv.scrollToPosition(0)
                        }
                    }
                    val isTabEmpty = targetPackages != null &&
                        !hasVisibleWebAppsInTab &&
                        (targetPackages.isEmpty() || !appsList.hasVisibleTabApps())
                    selectedTabEmptyState.value = isTabEmpty
                    updateEmptyTabOverlayVisibility()
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to apply app drawer tab filter", t)
                }
            }
        }

        pendingFilterRunnable = applyAction
        rv.post(applyAction)
    }

    private fun updateEmptyTabOverlayVisibility() {
        val overlay = emptyTabView ?: return
        val shouldShow = selectedTabEmptyState.value &&
            !isSearching &&
            latestTabState?.let { it.enabled && it.tabs.isNotEmpty() && it.selectedId != TAB_ALL_ID } == true
        val targetVisibility = if (shouldShow) View.VISIBLE else View.GONE
        if (overlay.visibility != targetVisibility) {
            overlay.visibility = targetVisibility
        }
    }

    private data class TabBarState(
        val enabled: Boolean,
        val tabs: List<DrawerTab>,
        val position: DrawerTabPosition,
        val selectedId: String,
    )

    companion object {
        private const val TAG = "SearchContainerView"
        const val TAB_ALL_ID = "__all__"
    }
}

@Composable
private fun <T> MutableStateFlow<T>.asStateFlowValue(): State<T> {
    val state = remember(this) { mutableStateOf(value) }
    LaunchedEffect(this) {
        collect { state.value = it }
    }
    return state
}

private data class TabChipMetrics(
    val xPx: Float,
    val widthPx: Int,
    val heightPx: Int,
)

@Composable
private fun DrawerTabBarContent(
    tabs: List<DrawerTab>,
    selectedTabId: String,
    onSelectTab: (String) -> Unit,
) {
    val scrollState = rememberScrollState()
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val pillColor = MaterialTheme.colorScheme.secondaryContainer
    val chipMetrics = remember { mutableStateMapOf<String, TabChipMetrics>() }
    val selectedMetrics = chipMetrics[selectedTabId]

    val pillXState = animateFloatAsState(
        targetValue = selectedMetrics?.xPx ?: 0f,
        animationSpec = if (expressiveEnabled && durationScale > 0f) {
            ZXMotionSpecs.tabPillSpring(durationScale = durationScale)
        } else {
            snap()
        },
        label = "drawer_tab_pill_x",
    )
    val pillWidthState = animateFloatAsState(
        targetValue = (selectedMetrics?.widthPx ?: 0).toFloat(),
        animationSpec = if (expressiveEnabled && durationScale > 0f) {
            ZXMotionSpecs.tabPillSpring(durationScale = durationScale)
        } else {
            snap()
        },
        label = "drawer_tab_pill_width",
    )

    val pillPopScale = remember { Animatable(1f) }
    LaunchedEffect(selectedTabId) {
        if (expressiveEnabled && durationScale > 0f) {
            pillPopScale.snapTo(0.88f)
            pillPopScale.animateTo(
                targetValue = 1f,
                animationSpec = ZXMotionSpecs.expressivePop(durationScale = durationScale),
            )
        } else {
            pillPopScale.snapTo(1f)
        }
        val m = chipMetrics[selectedTabId]
        if (m != null) {
            val targetScroll = (m.xPx - 120f).roundToInt().coerceAtLeast(0)
            scrollState.animateScrollTo(targetScroll)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .drawBehind {
                        val metrics = selectedMetrics ?: return@drawBehind
                        val w = pillWidthState.value
                        val h = metrics.heightPx.toFloat()
                        if (w > 0f && h > 0f) {
                            val pop = pillPopScale.value
                            val scaledH = h * (0.85f + 0.15f * pop)
                            val topOffset = (h - scaledH) / 2f
                            val corner = scaledH / 2f
                            drawRoundRect(
                                color = pillColor,
                                topLeft = Offset(pillXState.value, topOffset),
                                size = Size(w, scaledH),
                                cornerRadius = CornerRadius(corner, corner),
                            )
                        }
                    },
            ) {

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DrawerTabChip(
                        label = stringResource(R.string.app_drawer_tabs_all),
                        selected = selectedTabId == SearchContainerView.TAB_ALL_ID,
                        expressiveEnabled = expressiveEnabled,
                        hasSlidingPill = selectedMetrics != null,
                        onMeasured = { metrics ->
                            chipMetrics[SearchContainerView.TAB_ALL_ID] = metrics
                        },
                        onClick = {
                            if (selectedTabId != SearchContainerView.TAB_ALL_ID) {
                                ZXHaptics.clockTick(view)
                            }
                            onSelectTab(SearchContainerView.TAB_ALL_ID)
                        },
                    )
                    tabs.forEach { tab ->
                        DrawerTabChip(
                            label = tab.title,
                            selected = selectedTabId == tab.id,
                            expressiveEnabled = expressiveEnabled,
                            hasSlidingPill = selectedMetrics != null,
                            onMeasured = { metrics ->
                                chipMetrics[tab.id] = metrics
                            },
                            onClick = {
                                if (selectedTabId != tab.id) {
                                    ZXHaptics.clockTick(view)
                                }
                                onSelectTab(tab.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerTabChip(
    label: String,
    selected: Boolean,
    expressiveEnabled: Boolean,
    hasSlidingPill: Boolean,
    onMeasured: (TabChipMetrics) -> Unit,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val fallbackContainerColor = if (selected && !hasSlidingPill) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0f)
    }
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
        label = "drawer_tab_content_color",
    )

    Box(
        modifier = Modifier
            .onGloballyPositioned { coords ->
                onMeasured(
                    TabChipMetrics(
                        xPx = coords.positionInParent().x,
                        widthPx = coords.size.width,
                        heightPx = coords.size.height,
                    ),
                )
            }
            .expressivePressScale(
                interactionSource = interactionSource,
                pressedScale = ZXMotionSpecs.PRESS_SCALE_SUBTLE,
                enabled = expressiveEnabled,
            )
            .clip(RoundedCornerShape(50))
            .background(fallbackContainerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DrawerTabEmptyState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.expressiveEntrance(index = 0),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                M3TonalIconContainer(
                    icon = Icons.Rounded.Tab,
                    emphasized = false,
                    size = 52.dp,
                    modifier = Modifier.expressiveBreathe(minScale = 0.96f, maxScale = 1.05f),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.app_drawer_tabs_empty_tab_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.app_drawer_tabs_empty_tab_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
