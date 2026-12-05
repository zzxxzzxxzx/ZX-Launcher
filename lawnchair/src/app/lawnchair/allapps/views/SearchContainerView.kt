package app.lawnchair.allapps.views

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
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
    private var mainRecyclerView: AllAppsRecyclerView? = null
    private var baseRvPaddingTop: Int? = null
    private var baseRvPaddingBottom: Int? = null
    private var lastBottomInset: Int = 0

    override fun createSearchUiDelegate() = LawnchairSearchUiDelegate(this)

    override fun onFinishInflate() {
        super.onFinishInflate()
        mainRecyclerView = findViewById(R.id.apps_list_view)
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
            applyTabBarLayout(state)
            applyTabFilter(state)
        }.launchIn(lifecycleOwner.lifecycleScope)
    }

    override fun onDetachedFromWindow() {
        tabObserverJob?.cancel()
        tabObserverJob = null
        super.onDetachedFromWindow()
    }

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
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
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
        }
        tabBarView = composeView
        addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP,
            ),
        )

        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            lastBottomInset = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            insets
        }
    }

    private fun applyTabBarLayout(state: TabBarState) {
        val bar = tabBarView ?: return
        val visible = state.enabled && state.tabs.isNotEmpty() && !isSearching
        bar.visibility = if (visible) View.VISIBLE else View.GONE
        if (!visible) {
            setMainRecyclerPadding(topExtra = 0, bottomExtra = 0)
            return
        }

        val lp = (bar.layoutParams as? FrameLayout.LayoutParams) ?: FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
        )
        val tabBarHeightPx = (52 * resources.displayMetrics.density).toInt()
        if (state.position == DrawerTabPosition.BOTTOM) {
            lp.gravity = Gravity.BOTTOM
            lp.topMargin = 0
            lp.bottomMargin = lastBottomInset + (8 * resources.displayMetrics.density).toInt()
            setMainRecyclerPadding(topExtra = 0, bottomExtra = tabBarHeightPx)
        } else {
            lp.gravity = Gravity.TOP
            val searchBottom = mSearchContainer?.bottom?.takeIf { it > 0 }
                ?: resources.getDimensionPixelSize(R.dimen.search_box_container_height)
            lp.topMargin = searchBottom
            lp.bottomMargin = 0
            setMainRecyclerPadding(topExtra = tabBarHeightPx, bottomExtra = 0)
        }
        bar.layoutParams = lp
    }

    private fun updateTabBarVisibility() {
        val bar = tabBarView ?: return
        val enabled = runCatching { prefs2.appDrawerTabsEnabled.firstCached() }.getOrDefault(false)
        val hasTabs = runCatching { prefs2.appDrawerTabs.firstCached().isNotEmpty() }.getOrDefault(false)
        bar.visibility = if (enabled && hasTabs && !isSearching) View.VISIBLE else View.GONE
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

    private fun setMainRecyclerPadding(topExtra: Int, bottomExtra: Int) {
        val rv = resolveMainRecyclerView() ?: return
        val baseTop = baseRvPaddingTop ?: rv.paddingTop.also { baseRvPaddingTop = it }
        val baseBottom = baseRvPaddingBottom ?: rv.paddingBottom.also { baseRvPaddingBottom = it }
        val targetTop = baseTop + topExtra
        val targetBottom = baseBottom + bottomExtra
        if (rv.paddingTop != targetTop || rv.paddingBottom != targetBottom) {
            rv.setPadding(rv.paddingLeft, targetTop, rv.paddingRight, targetBottom)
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

        val applyAction = Runnable {
            try {
                val activeRv = resolveMainRecyclerView() ?: return@Runnable
                if (!activeRv.isAttachedToWindow) return@Runnable
                val appsList = activeRv.apps as? LawnchairAlphabeticalAppsList<*> ?: return@Runnable
                if (appsList.getTabPackageFilter() == targetPackages) return@Runnable

                activeRv.stopScroll()
                (activeRv.layoutManager as? GridLayoutManager)?.spanSizeLookup?.invalidateSpanIndexCache()
                appsList.setTabPackageFilter(targetPackages)
                activeRv.scrollToTop()
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to apply app drawer tab filter", t)
            }
        }

        if (rv.isComputingLayout) {
            rv.post(applyAction)
        } else {
            applyAction.run()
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
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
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
            .clip(RoundedCornerShape(18.dp))
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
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
