package com.zzxxzzxxzx.zxlauncher.adaptive

import androidx.annotation.Keep
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.lawnchair.allapps.tabs.DrawerTab
import app.lawnchair.allapps.views.SearchContainerView
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import kotlin.math.roundToInt

@Keep
private data class RailItemMetrics(
    val yPx: Float,
    val widthPx: Int,
    val heightPx: Int,
)

/**
 * Vertical Material 3 Navigation Rail for App Drawer Custom Tabs in Landscape mode.
 * Maximizes vertical app grid area while respecting system bar and display cutout insets.
 */
@Composable
fun DrawerLandscapeNavRail(
    tabs: List<DrawerTab>,
    selectedTabId: String,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val view = LocalView.current
    val density = LocalDensity.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val itemMetrics = remember { mutableStateMapOf<String, RailItemMetrics>() }
    val selectedMetrics = itemMetrics[selectedTabId]

    val pillY by animateFloatAsState(
        targetValue = selectedMetrics?.yPx ?: 0f,
        animationSpec = if (expressiveEnabled) ZXMotionSpecs.tabPillSpring() else snap(),
        label = "drawer_rail_pill_y",
    )
    val pillHeightPx by animateFloatAsState(
        targetValue = (selectedMetrics?.heightPx ?: 0).toFloat(),
        animationSpec = if (expressiveEnabled) ZXMotionSpecs.tabPillSpring() else snap(),
        label = "drawer_rail_pill_height",
    )

    Box(
        modifier = modifier
            .width(96.dp)
            .fillMaxHeight()
            .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
        ) {
            Box(
                modifier = Modifier
                    .verticalScroll(scrollState)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            ) {
                if (selectedMetrics != null && pillHeightPx > 0f) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(0, pillY.roundToInt()) }
                            .fillMaxWidth()
                            .height(with(density) { pillHeightPx.toDp() })
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DrawerRailItem(
                        label = stringResource(R.string.app_drawer_tabs_all),
                        selected = selectedTabId == SearchContainerView.TAB_ALL_ID,
                        expressiveEnabled = expressiveEnabled,
                        hasSlidingPill = selectedMetrics != null,
                        onMeasured = { metrics ->
                            itemMetrics[SearchContainerView.TAB_ALL_ID] = metrics
                        },
                        onClick = {
                            if (selectedTabId != SearchContainerView.TAB_ALL_ID) {
                                ZXHaptics.clockTick(view)
                            }
                            onSelectTab(SearchContainerView.TAB_ALL_ID)
                        },
                    )
                    tabs.forEach { tab ->
                        DrawerRailItem(
                            label = tab.title,
                            selected = selectedTabId == tab.id,
                            expressiveEnabled = expressiveEnabled,
                            hasSlidingPill = selectedMetrics != null,
                            onMeasured = { metrics ->
                                itemMetrics[tab.id] = metrics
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
private fun DrawerRailItem(
    label: String,
    selected: Boolean,
    expressiveEnabled: Boolean,
    hasSlidingPill: Boolean,
    onMeasured: (RailItemMetrics) -> Unit,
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
        label = "drawer_rail_content_color",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                onMeasured(
                    RailItemMetrics(
                        yPx = coords.positionInParent().y,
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
            .clip(RoundedCornerShape(16.dp))
            .background(fallbackContainerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
