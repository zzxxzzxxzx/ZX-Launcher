package com.zzxxzzxxzx.zxlauncher.ui.m3

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.annotation.Keep
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.layout.NestedScrollStretch
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressNudge
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled

/**
 * Standard Material 3 responsive maximum content width for Settings & sub-screens
 * on landscape phones, foldables, and tablets.
 */
val M3SettingsMaxWidth: Dp = 840.dp

/**
 * Unified Spacing & Layout Token System for all Settings and sub-screens.
 */
@Keep
object M3SettingsTokens {
    val ScreenHorizontalPadding: Dp = 16.dp
    val GroupVerticalSpacing: Dp = 16.dp
    val CategoryHeaderStartInset: Dp = 10.dp
    val CategoryHeaderBottomSpacing: Dp = 8.dp
    val CardCornerRadius: Dp = 28.dp
    val RowHorizontalPadding: Dp = 16.dp
    val RowVerticalPadding: Dp = 14.dp
    val RowMinHeight: Dp = 64.dp
    val IconContainerSize: Dp = 42.dp
    val IconToTextSpacing: Dp = 16.dp
    val TitleToSummarySpacing: Dp = 2.dp
    val TextToTrailingSpacing: Dp = 12.dp
    val DividerStartInset: Dp = 74.dp
    val DividerEndInset: Dp = 16.dp
    val ContentTopPadding: Dp = 8.dp
    val ContentBottomPadding: Dp = 28.dp
}

/**
 * Unified Material 3 Expressive morphing back button (`IconButtonDefaults.shapes()`,
 * press scale + subtle leftward arrow nudge, [surfaceContainerHigh]) used across
 * all Settings TopAppBars, Lawnchair legacy preference layouts, and ZX feature screens.
 */
@Keep
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsBackButton(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    contentDescription: String? = stringResource(R.string.action_back),
) {
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }

    FilledTonalIconButton(
        onClick = {
            ZXHaptics.contextClick(view)
            if (onClick != null) {
                onClick()
            } else {
                backDispatcher?.onBackPressed()
            }
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .expressivePressScale(
                interactionSource = interactionSource,
                pressedScale = ZXMotionSpecs.PRESS_SCALE_ICON,
            ),
        shapes = IconButtonDefaults.shapes(),
        interactionSource = interactionSource,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier
                .size(22.dp)
                .expressivePressNudge(
                    interactionSource = interactionSource,
                    nudgeX = (-2.5).dp,
                ),
        )
    }
}

/**
 * Standard Material 3 Expressive Edge-to-Edge Settings Scaffold.
 *
 * Uses [LargeTopAppBar] with expressive spring collapse snap and emphasized typography
 * for primary/phone screens, or [TopAppBar] for sub-screens/expanded screens,
 * respects [WindowInsets.safeDrawing], uses [MaterialTheme.colorScheme.surfaceContainerLowest]
 * as the base surface, and centers content within [M3SettingsMaxWidth] on wide displays.
 */
@Keep
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3SettingsScaffold(
    title: String,
    modifier: Modifier = Modifier,
    backArrowVisible: Boolean = true,
    useLargeTopAppBar: Boolean = !LocalIsExpandedScreen.current,
    onBackClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val scrollBehavior = if (useLargeTopAppBar) {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
            snapAnimationSpec = ZXMotionSpecs.defaultSpatialSpec(
                enabled = expressiveEnabled,
                durationScale = durationScale,
            ),
        )
    } else {
        TopAppBarDefaults.pinnedScrollBehavior()
    }

    val topBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val navIcon: @Composable () -> Unit = {
        if (backArrowVisible) {
            SettingsBackButton(
                onClick = onBackClick,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            if (useLargeTopAppBar) {
                LargeTopAppBar(
                    title = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMediumEmphasized,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = navIcon,
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                    colors = topBarColors,
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = navIcon,
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                    colors = topBarColors,
                )
            }
        },
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
        snackbarHost = snackbarHost,
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = M3SettingsMaxWidth)
                    .fillMaxSize(),
            ) {
                content(innerPadding)
            }
        }
    }
}

/**
 * Convenience scrollable column screen built on [M3SettingsScaffold] with Material 3 Expressive
 * rubber-band stretch overscroll, 16.dp horizontal margins, 16.dp group spacing, and adaptive
 * tablet/landscape centering.
 */
@Keep
@Composable
fun M3SettingsColumnScreen(
    title: String,
    modifier: Modifier = Modifier,
    backArrowVisible: Boolean = !LocalIsExpandedScreen.current,
    useLargeTopAppBar: Boolean = !LocalIsExpandedScreen.current,
    onBackClick: (() -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(M3SettingsTokens.GroupVerticalSpacing),
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    M3SettingsScaffold(
        title = title,
        modifier = modifier,
        backArrowVisible = backArrowVisible,
        useLargeTopAppBar = useLargeTopAppBar,
        onBackClick = onBackClick,
        actions = actions,
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
    ) { innerPadding ->
        NestedScrollStretch(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(innerPadding)
                    .padding(horizontal = M3SettingsTokens.ScreenHorizontalPadding)
                    .padding(
                        top = M3SettingsTokens.ContentTopPadding,
                        bottom = M3SettingsTokens.ContentBottomPadding,
                    ),
                verticalArrangement = verticalArrangement,
                content = content,
            )
        }
    }
}

/**
 * Convenience [LazyColumn] screen built on [M3SettingsScaffold] with Material 3 Expressive
 * rubber-band stretch overscroll, 16.dp horizontal margins, 16.dp section spacing, and adaptive
 * tablet/landscape centering.
 */
@Keep
@Composable
fun M3SettingsLazyColumnScreen(
    title: String,
    modifier: Modifier = Modifier,
    backArrowVisible: Boolean = !LocalIsExpandedScreen.current,
    useLargeTopAppBar: Boolean = !LocalIsExpandedScreen.current,
    onBackClick: (() -> Unit)? = null,
    state: LazyListState = rememberLazyListState(),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(M3SettingsTokens.GroupVerticalSpacing),
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    M3SettingsScaffold(
        title = title,
        modifier = modifier,
        backArrowVisible = backArrowVisible,
        useLargeTopAppBar = useLargeTopAppBar,
        onBackClick = onBackClick,
        actions = actions,
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        NestedScrollStretch(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = state,
                contentPadding = PaddingValues(
                    start = innerPadding.calculateStartPadding(layoutDirection) + M3SettingsTokens.ScreenHorizontalPadding,
                    end = innerPadding.calculateEndPadding(layoutDirection) + M3SettingsTokens.ScreenHorizontalPadding,
                    top = innerPadding.calculateTopPadding() + M3SettingsTokens.ContentTopPadding,
                    bottom = innerPadding.calculateBottomPadding() + M3SettingsTokens.ContentBottomPadding,
                ),
                verticalArrangement = verticalArrangement,
                content = content,
            )
        }
    }
}
