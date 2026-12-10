package app.lawnchair.allapps.views

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.widget.RelativeLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zzxxzzxxzx.zxlauncher.adaptive.AdaptiveLayoutStorage
import com.zzxxzzxxzx.zxlauncher.adaptive.DrawerLandscapeNavRail
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppDrawerStrip
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppRepository
import kotlin.math.roundToInt
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import app.lawnchair.allapps.AllAppsSearchInput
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

class SearchContainerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LauncherAllAppsContainerView(context, attrs, defStyleAttr) {

    private val prefs2 = PreferenceManager2.getInstance(context)
    private var tabBarView: ComposeView? = null
    private var webAppsStripView: ComposeView? = null
    private val selectedTabId = MutableStateFlow(TAB_ALL_ID)
    private val landscapeRailMode = MutableStateFlow(false)
    private var tabObserverJob: Job? = null
    private var adaptiveObserverJob: Job? = null
    private var webAppsObserverJob: Job? = null
    private var showScrollbarJob: Job? = null
    private var hideSearchBarJob: Job? = null
    private var searchBarHiddenByPref: Boolean = false
    private var hasInitializedSearchBarPref: Boolean = false
    private var mainRecyclerView: AllAppsRecyclerView? = null
    private var lastTopInset: Int = 0
    private var lastBottomInset: Int = 0
    private var lastLeftInset: Int = 0
    private var measuredTabBarHeight: Int = 0
    private var measuredTabBarWidth: Int = 0
    private var measuredWebAppsStripHeight: Int = 0
    private var hasVisibleWebAppsInTab: Boolean = false
    private var latestTabState: TabBarState? = null
    private var extraTopPaddingPx: Int = 0
    private var extraBottomPaddingPx: Int = 0
    private var pendingFilterRunnable: Runnable? = null
    private var fastScrollerEnabled: Boolean = true
    private var lastAppliedHeaderTopExtra: Int = 0
    private var lastAppliedFastScrollerTopExtra: Int = 0
    private var lastAppliedRailStartOffset: Int = 0

    override fun createSearchUiDelegate() = LawnchairSearchUiDelegate(this)

    override fun onFinishInflate() {
        super.onFinishInflate()
        mainRecyclerView = findViewById(R.id.apps_list_view)
        mSearchContainer?.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, oldBottom ->
            if (bottom != oldBottom) {
                latestTabState?.let { state ->
                    post { applyTabBarLayout(state) }
                }
            }
        }
        setupCustomTabBar()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        AdaptiveLayoutStorage.ensureLoaded(context)
        WebAppRepository.ensureLoaded(context)
        landscapeRailMode.value = AdaptiveLayoutStorage.isLandscapeNavRailActive(context, resources.configuration)
        val lifecycleOwner = findViewTreeLifecycleOwner() ?: return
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

        adaptiveObserverJob?.cancel()
        adaptiveObserverJob = AdaptiveLayoutStorage.config
            .onEach {
                val railActive = AdaptiveLayoutStorage.isLandscapeNavRailActive(context, resources.configuration)
                if (landscapeRailMode.value != railActive) {
                    landscapeRailMode.value = railActive
                }
                latestTabState?.let { applyTabBarLayout(it) }
            }
            .launchIn(lifecycleOwner.lifecycleScope)

        webAppsObserverJob?.cancel()
        webAppsObserverJob = combine(
            WebAppRepository.shortcuts,
            selectedTabId,
        ) { shortcuts, currentTabId ->
            currentTabId != TAB_ALL_ID && shortcuts.any { currentTabId in it.drawerTabIds }
        }.onEach { hasWebApps ->
            hasVisibleWebAppsInTab = hasWebApps
            latestTabState?.let { applyTabBarLayout(it) }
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

        hideSearchBarJob?.cancel()
        hideSearchBarJob = prefs2.hideAppDrawerSearchBar.get()
            .catch { throwable ->
                Log.e(TAG, "Error observing hideAppDrawerSearchBar preference", throwable)
            }
            .onEach { hidden ->
                val animate = hasInitializedSearchBarPref && searchBarHiddenByPref != hidden
                searchBarHiddenByPref = hidden
                hasInitializedSearchBarPref = true
                (mSearchContainer as? AllAppsSearchInput)?.setSearchBarHidden(hidden, animate)
                latestTabState?.let { state ->
                    applyTabBarLayout(state)
                } ?: applySearchBarHiddenFallbackPadding()
            }
            .launchIn(lifecycleOwner.lifecycleScope)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val railActive = AdaptiveLayoutStorage.isLandscapeNavRailActive(context, newConfig)
        if (landscapeRailMode.value != railActive) {
            landscapeRailMode.value = railActive
        }
        latestTabState?.let { state ->
            post { applyTabBarLayout(state) }
        }
    }

    override fun onDetachedFromWindow() {
        pendingFilterRunnable?.let { mainRecyclerView?.removeCallbacks(it) }
        pendingFilterRunnable = null
        tabObserverJob?.cancel()
        tabObserverJob = null
        adaptiveObserverJob?.cancel()
        adaptiveObserverJob = null
        webAppsObserverJob?.cancel()
        webAppsObserverJob = null
        showScrollbarJob?.cancel()
        showScrollbarJob = null
        hideSearchBarJob?.cancel()
        hideSearchBarJob = null
        super.onDetachedFromWindow()
    }

    override fun getExtraTopPadding(): Int = extraTopPaddingPx

    override fun getExtraBottomPadding(): Int = extraBottomPaddingPx

    override fun reset(animate: Boolean) {
        super.reset(animate)
        updateTabBarVisibility()
        applyFastScrollerVisibilityState()
    }

    override fun onClearSearchResult() {
        super.onClearSearchResult()
        updateTabBarVisibility()
        applyFastScrollerVisibilityState()
    }

    override fun setShowFastScroller(show: Boolean) {
        fastScrollerEnabled = show
        super.setShowFastScroller(show)
        applyFastScrollerVisibilityState()
    }

    override fun updateSearchResultsVisibility() {
        super.updateSearchResultsVisibility()
        applyFastScrollerVisibilityState()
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
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                LawnchairTheme {
                    val enabled by prefs2.appDrawerTabsEnabled.asState()
                    val tabs by prefs2.appDrawerTabs.asState()
                    val currentId by selectedTabId.asStateFlowValue()
                    val useLandscapeRail by landscapeRailMode.asStateFlowValue()
                    if (enabled && tabs.isNotEmpty()) {
                        val onSelect: (String) -> Unit = { id ->
                            selectedTabId.value = id
                            if (isSearching || mSearchUiManager?.editText?.hasFocus() == true) {
                                runCatching { mSearchUiManager?.resetSearch() }
                            }
                        }
                        if (useLandscapeRail) {
                            DrawerLandscapeNavRail(
                                tabs = tabs,
                                selectedTabId = currentId,
                                onSelectTab = onSelect,
                            )
                        } else {
                            DrawerTabBarContent(
                                tabs = tabs,
                                selectedTabId = currentId,
                                onSelectTab = onSelect,
                            )
                        }
                    }
                }
            }
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                val newHeight = v.height
                val newWidth = v.width
                if ((newHeight > 0 && newHeight != measuredTabBarHeight) ||
                    (newWidth > 0 && newWidth != measuredTabBarWidth)
                ) {
                    if (newHeight > 0) measuredTabBarHeight = newHeight
                    if (newWidth > 0) measuredTabBarWidth = newWidth
                    latestTabState?.let { state ->
                        post { applyTabBarLayout(state) }
                    }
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
                    latestTabState?.let { state ->
                        post { applyTabBarLayout(state) }
                    }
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
        mSearchContainer?.bringToFront()

        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            val topChanged = lastTopInset != systemBars.top
            val bottomChanged = lastBottomInset != systemBars.bottom
            val leftChanged = lastLeftInset != systemBars.left
            lastTopInset = systemBars.top
            lastBottomInset = systemBars.bottom
            lastLeftInset = systemBars.left
            if (topChanged || bottomChanged || leftChanged) {
                latestTabState?.let { applyTabBarLayout(it) }
            }
            insets
        }
        ViewCompat.requestApplyInsets(this)
    }

    private fun applySearchBarHiddenFallbackPadding() {
        val isOnSheet = runCatching { mActivityContext.deviceProfile.shouldShowAllAppsOnSheet() }.getOrDefault(false)
        if (searchBarHiddenByPref && !isOnSheet) {
            val effectiveTopInset = maxOf(lastTopInset, topInset)
            val statusBarClearance = (effectiveTopInset - paddingTop).coerceAtLeast(0)
            setExtraRecyclerPadding(topExtra = statusBarClearance, bottomExtra = 0)
            syncHeaderAndScrollerTopOffset(statusBarClearance)
        } else {
            setExtraRecyclerPadding(topExtra = 0, bottomExtra = 0)
            syncHeaderAndScrollerTopOffset(0)
        }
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

        val searchBarEffectivelyHidden = isSearchBarHidden() || searchBarHiddenByPref
        val isOnSheet = runCatching { mActivityContext.deviceProfile.shouldShowAllAppsOnSheet() }.getOrDefault(false)
        if (!visible) {
            syncRailStartOffset(0)
            if (searchBarEffectivelyHidden && !isOnSheet) {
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

        val useLandscapeRail = AdaptiveLayoutStorage.isLandscapeNavRailActive(context, resources.configuration)
        if (landscapeRailMode.value != useLandscapeRail) {
            landscapeRailMode.value = useLandscapeRail
        }

        val searchAtTop = !searchBarEffectivelyHidden &&
            !isSearchBarFloating() &&
            mSearchContainer != null &&
            mSearchContainer.visibility == View.VISIBLE &&
            mSearchContainer.parent === this

        if (useLandscapeRail) {
            val railWidthPx = measuredTabBarWidth.takeIf { it > 0 && it < width / 2 }
                ?: (96 * resources.displayMetrics.density).toInt()
            val effectiveTopInset = maxOf(lastTopInset, topInset)
            val effectiveBottomInset = maxOf(lastBottomInset, bottomInset, navBarScrimHeight)
            val effectiveLeftInset = (lastLeftInset - paddingLeft).coerceAtLeast(0)
            val topClearance = if (searchBarEffectivelyHidden && !isOnSheet) {
                (effectiveTopInset - paddingTop).coerceAtLeast(0)
            } else {
                0
            }

            val railLp = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT,
                RelativeLayout.LayoutParams.MATCH_PARENT,
            ).apply {
                addRule(RelativeLayout.ALIGN_PARENT_START)
                if (searchAtTop) {
                    addRule(RelativeLayout.BELOW, R.id.search_container_all_apps)
                } else {
                    addRule(RelativeLayout.ALIGN_PARENT_TOP)
                    topMargin = topClearance
                }
                bottomMargin = effectiveBottomInset
                marginStart = effectiveLeftInset
            }
            bar.layoutParams = railLp

            val railOffsetPx = effectiveLeftInset + railWidthPx
            syncRailStartOffset(railOffsetPx)

            if (strip != null && showWebAppsStrip) {
                val stripLp = RelativeLayout.LayoutParams(
                    RelativeLayout.LayoutParams.MATCH_PARENT,
                    RelativeLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    if (searchAtTop) {
                        addRule(RelativeLayout.BELOW, R.id.search_container_all_apps)
                    } else {
                        addRule(RelativeLayout.ALIGN_PARENT_TOP)
                        topMargin = topClearance
                    }
                    marginStart = railOffsetPx
                }
                strip.layoutParams = stripLp
            }

            setExtraRecyclerPadding(
                topExtra = topClearance + webAppsStripHeightPx,
                bottomExtra = 0,
            )
            syncHeaderAndScrollerTopOffset(topClearance + webAppsStripHeightPx)
            if (searchAtTop && mSearchContainer != null && indexOfChild(mSearchContainer) != childCount - 1) {
                mSearchContainer.bringToFront()
            }
            return
        }

        // Portrait / horizontal tab bar mode
        syncRailStartOffset(0)
        val lp = (bar.layoutParams as? RelativeLayout.LayoutParams) ?: RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT,
        )
        val fallbackHeightPx = (52 * resources.displayMetrics.density).toInt()
        val tabBarHeightPx = measuredTabBarHeight.takeIf { it > 0 && it < height / 3 }
            ?: bar.height.takeIf { it > 0 && it < height / 3 }
            ?: fallbackHeightPx
        val bottomGapPx = (8 * resources.displayMetrics.density).toInt()
        val isBottom = state.position == DrawerTabPosition.BOTTOM
        val searchAtTopPortrait = !isBottom && searchAtTop
        val targetTopMargin: Int
        val targetBottomMargin: Int
        if (isBottom) {
            val effectiveBottomInset = maxOf(lastBottomInset, bottomInset, navBarScrimHeight)
            val floatingSearchOffset = if (isSearchBarFloating() && !searchBarEffectivelyHidden) {
                mSearchContainer?.height ?: 0
            } else {
                0
            }
            val topClearance = if (searchBarEffectivelyHidden && !isOnSheet) {
                (maxOf(lastTopInset, topInset) - paddingTop).coerceAtLeast(0)
            } else {
                0
            }
            targetTopMargin = 0
            targetBottomMargin = effectiveBottomInset + floatingSearchOffset + bottomGapPx
            setExtraRecyclerPadding(
                topExtra = topClearance + webAppsStripHeightPx,
                bottomExtra = tabBarHeightPx + bottomGapPx,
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
                isBottom -> if (searchAtTop) 0 else if (searchBarEffectivelyHidden && !isOnSheet) {
                    (maxOf(lastTopInset, topInset) - paddingTop).coerceAtLeast(0)
                } else {
                    0
                }
                searchAtTopPortrait -> tabBarHeightPx
                else -> targetTopMargin + tabBarHeightPx
            }
            val stripLp = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.MATCH_PARENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                if (searchAtTop) {
                    addRule(RelativeLayout.BELOW, R.id.search_container_all_apps)
                } else {
                    addRule(RelativeLayout.ALIGN_PARENT_TOP)
                }
                topMargin = stripTopOffset
                marginStart = 0
            }
            strip.layoutParams = stripLp
        }

        if (searchAtTop && mSearchContainer != null && indexOfChild(mSearchContainer) != childCount - 1) {
            mSearchContainer.bringToFront()
        }
        val topHeaderOffset = (if (visible && !isBottom) tabBarHeightPx else 0) + webAppsStripHeightPx
        syncHeaderAndScrollerTopOffset(topHeaderOffset)
    }

    private fun syncRailStartOffset(railOffsetPx: Int) {
        if (lastAppliedRailStartOffset == railOffsetPx) return
        val delta = railOffsetPx - lastAppliedRailStartOffset
        lastAppliedRailStartOffset = railOffsetPx

        resolveMainRecyclerView()?.let { rv ->
            val rvLp = rv.layoutParams as? RelativeLayout.LayoutParams
            if (rvLp != null) {
                rvLp.marginStart = (rvLp.marginStart + delta).coerceAtLeast(0)
                rv.layoutParams = rvLp
            }
        }
        mHeader?.let { header ->
            val headerLp = header.layoutParams as? RelativeLayout.LayoutParams
            if (headerLp != null) {
                headerLp.marginStart = (headerLp.marginStart + delta).coerceAtLeast(0)
                header.layoutParams = headerLp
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
                    if (appsList.getTabPackageFilter() == targetPackages) return

                    activeRv.stopScroll()
                    (activeRv.layoutManager as? GridLayoutManager)?.spanSizeLookup?.invalidateSpanIndexCache()
                    appsList.setTabPackageFilter(targetPackages)
                    activeRv.scrollToPosition(0)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to apply app drawer tab filter", t)
                }
            }
        }

        pendingFilterRunnable = applyAction
        rv.post(applyAction)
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
    val density = LocalDensity.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val chipMetrics = remember { mutableStateMapOf<String, TabChipMetrics>() }
    val selectedMetrics = chipMetrics[selectedTabId]

    val pillX by animateFloatAsState(
        targetValue = selectedMetrics?.xPx ?: 0f,
        animationSpec = if (expressiveEnabled) ZXMotionSpecs.tabPillSpring() else snap(),
        label = "drawer_tab_pill_x",
    )
    val pillWidthPx by animateFloatAsState(
        targetValue = (selectedMetrics?.widthPx ?: 0).toFloat(),
        animationSpec = if (expressiveEnabled) ZXMotionSpecs.tabPillSpring() else snap(),
        label = "drawer_tab_pill_width",
    )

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
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                if (selectedMetrics != null && pillWidthPx > 0f) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(pillX.roundToInt(), 0) }
                            .width(with(density) { pillWidthPx.toDp() })
                            .height(with(density) { selectedMetrics.heightPx.toDp() })
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                    )
                }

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
