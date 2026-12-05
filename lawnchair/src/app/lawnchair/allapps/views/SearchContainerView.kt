package app.lawnchair.allapps.views

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.View
import android.widget.RelativeLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    private val selectedTabId = MutableStateFlow(TAB_ALL_ID)
    private var tabObserverJob: Job? = null
    private var showScrollbarJob: Job? = null
    private var mainRecyclerView: AllAppsRecyclerView? = null
    private var lastTopInset: Int = 0
    private var lastBottomInset: Int = 0
    private var measuredTabBarHeight: Int = 0
    private var latestTabState: TabBarState? = null
    private var extraTopPaddingPx: Int = 0
    private var extraBottomPaddingPx: Int = 0
    private var pendingFilterRunnable: Runnable? = null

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

    override fun onDetachedFromWindow() {
        pendingFilterRunnable?.let { mainRecyclerView?.removeCallbacks(it) }
        pendingFilterRunnable = null
        tabObserverJob?.cancel()
        tabObserverJob = null
        showScrollbarJob?.cancel()
        showScrollbarJob = null
        super.onDetachedFromWindow()
    }

    override fun getExtraTopPadding(): Int = extraTopPaddingPx

    override fun getExtraBottomPadding(): Int = extraBottomPaddingPx

    override fun reset(animate: Boolean) {
        super.reset(animate)
        updateTabBarVisibility()
    }

    override fun onClearSearchResult() {
        super.onClearSearchResult()
        updateTabBarVisibility()
    }

    private fun setupCustomTabBar() {
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                LawnchairTheme {
                    val enabled by prefs2.appDrawerTabsEnabled.asState()
                    val tabs by prefs2.appDrawerTabs.asState()
                    val currentId by selectedTabId.asStateFlowValue()
                    if (enabled && tabs.isNotEmpty()) {
                        DrawerTabBarContent(
                            tabs = tabs,
                            selectedTabId = currentId,
                            onSelectTab = { id ->
                                selectedTabId.value = id
                            },
                        )
                    }
                }
            }
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                val newHeight = v.height
                if (newHeight > 0 && newHeight != measuredTabBarHeight) {
                    measuredTabBarHeight = newHeight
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
        mSearchContainer?.bringToFront()

        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val topChanged = lastTopInset != systemBars.top
            val bottomChanged = lastBottomInset != systemBars.bottom
            lastTopInset = systemBars.top
            lastBottomInset = systemBars.bottom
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
        if (!visible) {
            setExtraRecyclerPadding(topExtra = 0, bottomExtra = 0)
            return
        }

        val lp = (bar.layoutParams as? RelativeLayout.LayoutParams) ?: RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT,
        )
        val fallbackHeightPx = (52 * resources.displayMetrics.density).toInt()
        val tabBarHeightPx = measuredTabBarHeight.takeIf { it > 0 }
            ?: bar.height.takeIf { it > 0 }
            ?: fallbackHeightPx
        val bottomGapPx = (8 * resources.displayMetrics.density).toInt()
        val isBottom = state.position == DrawerTabPosition.BOTTOM
        val searchAtTop = !isBottom &&
            !isSearchBarHidden() &&
            !isSearchBarFloating() &&
            mSearchContainer != null &&
            mSearchContainer.visibility == View.VISIBLE &&
            mSearchContainer.parent === this
        val targetTopMargin: Int
        val targetBottomMargin: Int
        if (isBottom) {
            val effectiveBottomInset = maxOf(lastBottomInset, bottomInset, navBarScrimHeight)
            val floatingSearchOffset = if (isSearchBarFloating()) mSearchContainer?.height ?: 0 else 0
            targetTopMargin = 0
            targetBottomMargin = effectiveBottomInset + floatingSearchOffset + bottomGapPx
            setExtraRecyclerPadding(topExtra = 0, bottomExtra = tabBarHeightPx + bottomGapPx)
        } else if (searchAtTop) {
            targetTopMargin = 0
            targetBottomMargin = 0
            setExtraRecyclerPadding(topExtra = tabBarHeightPx, bottomExtra = 0)
        } else {
            val effectiveTopInset = maxOf(lastTopInset, topInset)
            targetTopMargin = if (paddingTop < effectiveTopInset) effectiveTopInset - paddingTop else 0
            targetBottomMargin = 0
            setExtraRecyclerPadding(topExtra = tabBarHeightPx, bottomExtra = 0)
        }

        val currentRules = lp.rules
        val hasBottomRule = currentRules[RelativeLayout.ALIGN_PARENT_BOTTOM] != 0
        val hasTopRule = currentRules[RelativeLayout.ALIGN_PARENT_TOP] != 0
        val hasBelowSearchRule = currentRules[RelativeLayout.BELOW] == R.id.search_container_all_apps
        val needsUpdate = lp.topMargin != targetTopMargin ||
            lp.bottomMargin != targetBottomMargin ||
            (isBottom && (!hasBottomRule || hasTopRule || hasBelowSearchRule)) ||
            (searchAtTop && (!hasBelowSearchRule || hasTopRule || hasBottomRule)) ||
            (!isBottom && !searchAtTop && (!hasTopRule || hasBottomRule || hasBelowSearchRule))

        if (needsUpdate) {
            if (isBottom) {
                lp.removeRule(RelativeLayout.ALIGN_PARENT_TOP)
                lp.removeRule(RelativeLayout.BELOW)
                lp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
            } else if (searchAtTop) {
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
        if (searchAtTop) {
            mSearchContainer?.bringToFront()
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

@Composable
private fun DrawerTabBarContent(
    tabs: List<DrawerTab>,
    selectedTabId: String,
    onSelectTab: (String) -> Unit,
) {
    val scrollState = rememberScrollState()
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
            Row(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DrawerTabChip(
                    label = stringResource(R.string.app_drawer_tabs_all),
                    selected = selectedTabId == SearchContainerView.TAB_ALL_ID,
                    onClick = { onSelectTab(SearchContainerView.TAB_ALL_ID) },
                )
                tabs.forEach { tab ->
                    DrawerTabChip(
                        label = tab.title,
                        selected = selectedTabId == tab.id,
                        onClick = { onSelectTab(tab.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0f)
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .clickable(onClick = onClick)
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
