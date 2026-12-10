package com.zzxxzzxxzx.zxlauncher.adaptive

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.Tablet
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SliderControl
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import kotlin.math.roundToInt

@Composable
fun AdaptiveLayoutSettingsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()

    LaunchedEffect(Unit) {
        AdaptiveLayoutStorage.ensureLoaded(context)
    }

    val config by AdaptiveLayoutStorage.config.collectAsState()
    val isCurrentlyLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCurrentlyLargeScreen = configuration.smallestScreenWidthDp >= 600
    val isAdaptiveCurrentlyActive = config.enabled && (isCurrentlyLandscape || (config.applyOnLargeScreen && isCurrentlyLargeScreen))

    val portraitColumnsAdapter = prefs.workspaceColumns.getAdapter()
    val portraitRowsAdapter = prefs.workspaceRows.getAdapter()
    val portraitHotseatAdapter = prefs.hotseatColumns.getAdapter()
    val portraitIconSizeAdapter = prefs2.homeIconSizeFactor.getAdapter()

    val maxGridSize = if (prefs.workspaceIncreaseMaxGridSize.getAdapter().state.value) 12 else 10

    val draftLandscapeCols = remember(config.landscapeColumns) { mutableIntStateOf(config.landscapeColumns) }
    val draftLandscapeRows = remember(config.landscapeRows) { mutableIntStateOf(config.landscapeRows) }
    val draftLandscapeHotseat = remember(config.landscapeHotseatColumns) { mutableIntStateOf(config.landscapeHotseatColumns) }
    val draftLandscapeIconScale = remember(config.landscapeIconSizeFactor) { mutableFloatStateOf(config.landscapeIconSizeFactor) }

    val hasUnsavedLandscapeChanges = draftLandscapeCols.intValue != config.landscapeColumns ||
        draftLandscapeRows.intValue != config.landscapeRows ||
        draftLandscapeHotseat.intValue != config.landscapeHotseatColumns ||
        (draftLandscapeIconScale.floatValue * 100).roundToInt() != (config.landscapeIconSizeFactor * 100).roundToInt()

    M3SettingsColumnScreen(
        title = stringResource(R.string.adaptive_layout_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        Surface(
            color = if (isAdaptiveCurrentlyActive) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                M3TonalIconContainer(
                    icon = when {
                        isCurrentlyLandscape -> Icons.Rounded.StayCurrentLandscape
                        isCurrentlyLargeScreen -> Icons.Rounded.ScreenRotation
                        else -> Icons.Rounded.StayCurrentPortrait
                    },
                    emphasized = isAdaptiveCurrentlyActive,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAdaptiveCurrentlyActive) {
                            stringResource(R.string.adaptive_layout_status_landscape_active)
                        } else {
                            stringResource(R.string.adaptive_layout_status_portrait_active)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isAdaptiveCurrentlyActive) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.adaptive_layout_status_summary,
                            portraitColumnsAdapter.state.value,
                            portraitRowsAdapter.state.value,
                            draftLandscapeCols.intValue,
                            draftLandscapeRows.intValue,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isAdaptiveCurrentlyActive) {
                            MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }

        M3PreferenceGroup {
            M3SwitchPreference(
                title = stringResource(R.string.adaptive_layout_enable_title),
                summary = stringResource(R.string.adaptive_layout_enable_description),
                icon = Icons.Rounded.Devices,
                checked = config.enabled,
                onCheckedChange = { enabled ->
                    AdaptiveLayoutStorage.update(context) { it.copy(enabled = enabled) }
                    runCatching {
                        InvariantDeviceProfile.INSTANCE.get(context).onPreferencesChanged(context)
                    }
                },
            )
            ExpandAndShrink(visible = config.enabled) {
                Column {
                    M3GroupDivider(insetStart = 72.dp)
                    M3SwitchPreference(
                        title = stringResource(R.string.adaptive_layout_large_screen_title),
                        summary = stringResource(R.string.adaptive_layout_large_screen_description),
                        icon = Icons.Rounded.Tablet,
                        checked = config.applyOnLargeScreen,
                        onCheckedChange = { applyLarge ->
                            AdaptiveLayoutStorage.update(context) { it.copy(applyOnLargeScreen = applyLarge) }
                            runCatching {
                                InvariantDeviceProfile.INSTANCE.get(context).onPreferencesChanged(context)
                            }
                        },
                    )
                }
            }
            M3GroupDivider(insetStart = 72.dp)
            M3SwitchPreference(
                title = stringResource(R.string.adaptive_layout_nav_rail_title),
                summary = stringResource(R.string.adaptive_layout_nav_rail_description),
                icon = Icons.Rounded.ViewSidebar,
                checked = config.landscapeNavRailEnabled,
                onCheckedChange = { railEnabled ->
                    AdaptiveLayoutStorage.update(context) { it.copy(landscapeNavRailEnabled = railEnabled) }
                },
            )
        }

        ExpandAndShrink(visible = config.enabled) {
            M3PreferenceGroup(heading = stringResource(R.string.adaptive_layout_landscape_section)) {
                M3SliderControl(
                    title = stringResource(R.string.columns),
                    value = draftLandscapeCols.intValue.toFloat(),
                    valueText = "${draftLandscapeCols.intValue}",
                    valueRange = 3f..maxGridSize.toFloat(),
                    steps = (maxGridSize - 4).coerceAtLeast(0),
                    onValueChange = { draftLandscapeCols.intValue = it.roundToInt() },
                )
                M3GroupDivider()
                val maxRows = AdaptiveLayoutConfig.MAX_LANDSCAPE_ROWS.coerceAtMost(maxGridSize)
                M3SliderControl(
                    title = stringResource(R.string.rows),
                    value = draftLandscapeRows.intValue.toFloat(),
                    valueText = "${draftLandscapeRows.intValue}",
                    valueRange = 3f..maxRows.toFloat(),
                    steps = (maxRows - 4).coerceAtLeast(0),
                    onValueChange = { draftLandscapeRows.intValue = it.roundToInt() },
                )
                M3GroupDivider()
                M3SliderControl(
                    title = stringResource(R.string.dock_icons),
                    value = draftLandscapeHotseat.intValue.toFloat(),
                    valueText = "${draftLandscapeHotseat.intValue}",
                    valueRange = 3f..maxGridSize.toFloat(),
                    steps = (maxGridSize - 4).coerceAtLeast(0),
                    onValueChange = { draftLandscapeHotseat.intValue = it.roundToInt() },
                )
                M3GroupDivider()
                M3SliderControl(
                    title = stringResource(R.string.icon_sizes),
                    value = draftLandscapeIconScale.floatValue,
                    valueText = "${(draftLandscapeIconScale.floatValue * 100).roundToInt()}%",
                    valueRange = AdaptiveLayoutConfig.MIN_ICON_SCALE..AdaptiveLayoutConfig.MAX_ICON_SCALE,
                    onValueChange = { draftLandscapeIconScale.floatValue = (it * 20f).roundToInt() / 20f },
                )
                Button(
                    onClick = {
                        ZXHaptics.confirm(view)
                        AdaptiveLayoutStorage.update(context) {
                            it.copy(
                                landscapeColumns = draftLandscapeCols.intValue,
                                landscapeRows = draftLandscapeRows.intValue,
                                landscapeHotseatColumns = draftLandscapeHotseat.intValue,
                                landscapeIconSizeFactor = draftLandscapeIconScale.floatValue,
                            )
                        }
                        runCatching {
                            InvariantDeviceProfile.INSTANCE.get(context).onPreferencesChanged(context)
                        }
                        Toast.makeText(
                            context,
                            R.string.adaptive_layout_applied_toast,
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    enabled = hasUnsavedLandscapeChanges,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(text = stringResource(R.string.action_apply))
                }
            }
        }

        M3PreferenceGroup(heading = stringResource(R.string.adaptive_layout_portrait_section)) {
            M3SliderControl(
                title = stringResource(R.string.columns),
                value = portraitColumnsAdapter.state.value.toFloat(),
                valueText = "${portraitColumnsAdapter.state.value}",
                valueRange = 3f..maxGridSize.toFloat(),
                steps = (maxGridSize - 4).coerceAtLeast(0),
                onValueChange = { portraitColumnsAdapter.onChange(it.roundToInt()) },
            )
            M3GroupDivider()
            M3SliderControl(
                title = stringResource(R.string.rows),
                value = portraitRowsAdapter.state.value.toFloat(),
                valueText = "${portraitRowsAdapter.state.value}",
                valueRange = 3f..maxGridSize.toFloat(),
                steps = (maxGridSize - 4).coerceAtLeast(0),
                onValueChange = { portraitRowsAdapter.onChange(it.roundToInt()) },
            )
            M3GroupDivider()
            M3SliderControl(
                title = stringResource(R.string.dock_icons),
                value = portraitHotseatAdapter.state.value.toFloat(),
                valueText = "${portraitHotseatAdapter.state.value}",
                valueRange = 3f..maxGridSize.toFloat(),
                steps = (maxGridSize - 4).coerceAtLeast(0),
                onValueChange = { portraitHotseatAdapter.onChange(it.roundToInt()) },
            )
            M3GroupDivider()
            M3SliderControl(
                title = stringResource(R.string.icon_sizes),
                value = portraitIconSizeAdapter.state.value,
                valueText = "${(portraitIconSizeAdapter.state.value * 100).roundToInt()}%",
                valueRange = 0.5f..1.5f,
                onValueChange = { portraitIconSizeAdapter.onChange((it * 10f).roundToInt() / 10f) },
            )
        }
    }
}
