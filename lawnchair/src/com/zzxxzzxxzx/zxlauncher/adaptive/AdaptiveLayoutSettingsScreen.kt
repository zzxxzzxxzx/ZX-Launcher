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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.asPreferenceAdapter
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.controls.SliderPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.R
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

    PreferenceLayout(
        label = stringResource(R.string.adaptive_layout_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        isExpandedScreen = LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        Surface(
            color = if (isAdaptiveCurrentlyActive) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = when {
                        isCurrentlyLandscape -> Icons.Rounded.StayCurrentLandscape
                        isCurrentlyLargeScreen -> Icons.Rounded.ScreenRotation
                        else -> Icons.Rounded.StayCurrentPortrait
                    },
                    contentDescription = null,
                    tint = if (isAdaptiveCurrentlyActive) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAdaptiveCurrentlyActive) {
                            stringResource(R.string.adaptive_layout_status_landscape_active)
                        } else {
                            stringResource(R.string.adaptive_layout_status_portrait_active)
                        },
                        style = MaterialTheme.typography.titleSmall,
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

        PreferenceGroup {
            SwitchPreference(
                checked = config.enabled,
                onCheckedChange = { enabled ->
                    ZXHaptics.contextClick(view)
                    AdaptiveLayoutStorage.update(context) { it.copy(enabled = enabled) }
                    runCatching {
                        InvariantDeviceProfile.INSTANCE.get(context).onPreferencesChanged(context)
                    }
                },
                label = stringResource(R.string.adaptive_layout_enable_title),
                description = stringResource(R.string.adaptive_layout_enable_description),
            )
            ExpandAndShrink(visible = config.enabled) {
                SwitchPreference(
                    checked = config.applyOnLargeScreen,
                    onCheckedChange = { applyLarge ->
                        ZXHaptics.clockTick(view)
                        AdaptiveLayoutStorage.update(context) { it.copy(applyOnLargeScreen = applyLarge) }
                        runCatching {
                            InvariantDeviceProfile.INSTANCE.get(context).onPreferencesChanged(context)
                        }
                    },
                    label = stringResource(R.string.adaptive_layout_large_screen_title),
                    description = stringResource(R.string.adaptive_layout_large_screen_description),
                )
            }
            SwitchPreference(
                checked = config.landscapeNavRailEnabled,
                onCheckedChange = { railEnabled ->
                    ZXHaptics.clockTick(view)
                    AdaptiveLayoutStorage.update(context) { it.copy(landscapeNavRailEnabled = railEnabled) }
                },
                label = stringResource(R.string.adaptive_layout_nav_rail_title),
                description = stringResource(R.string.adaptive_layout_nav_rail_description),
            )
        }

        ExpandAndShrink(visible = config.enabled) {
            PreferenceGroup(heading = stringResource(R.string.adaptive_layout_landscape_section)) {
                SliderPreference(
                    label = stringResource(R.string.columns),
                    adapter = draftLandscapeCols.asPreferenceAdapter(),
                    step = 1,
                    valueRange = 3..maxGridSize,
                )
                SliderPreference(
                    label = stringResource(R.string.rows),
                    adapter = draftLandscapeRows.asPreferenceAdapter(),
                    step = 1,
                    valueRange = 3..AdaptiveLayoutConfig.MAX_LANDSCAPE_ROWS.coerceAtMost(maxGridSize),
                )
                SliderPreference(
                    label = stringResource(R.string.dock_icons),
                    adapter = draftLandscapeHotseat.asPreferenceAdapter(),
                    step = 1,
                    valueRange = 3..maxGridSize,
                )
                SliderPreference(
                    label = stringResource(R.string.icon_sizes),
                    adapter = draftLandscapeIconScale.asPreferenceAdapter(),
                    step = 0.05f,
                    valueRange = AdaptiveLayoutConfig.MIN_ICON_SCALE..AdaptiveLayoutConfig.MAX_ICON_SCALE,
                    showAsPercentage = true,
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
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(text = stringResource(R.string.action_apply))
                }
            }
        }

        PreferenceGroup(heading = stringResource(R.string.adaptive_layout_portrait_section)) {
            SliderPreference(
                label = stringResource(R.string.columns),
                adapter = portraitColumnsAdapter,
                step = 1,
                valueRange = 3..maxGridSize,
            )
            SliderPreference(
                label = stringResource(R.string.rows),
                adapter = portraitRowsAdapter,
                step = 1,
                valueRange = 3..maxGridSize,
            )
            SliderPreference(
                label = stringResource(R.string.dock_icons),
                adapter = portraitHotseatAdapter,
                step = 1,
                valueRange = 3..maxGridSize,
            )
            SliderPreference(
                label = stringResource(R.string.icon_sizes),
                adapter = portraitIconSizeAdapter,
                step = 0.1f,
                valueRange = 0.5f..1.5f,
                showAsPercentage = true,
            )
        }
    }
}
