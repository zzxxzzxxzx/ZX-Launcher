package com.zzxxzzxxzx.zxlauncher.sidebar

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3Option
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SegmentedSelector
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SliderControl
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import kotlin.math.roundToInt

@Composable
fun EdgeSidebarSettingsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        EdgeSidebarStorage.ensureLoaded(context)
    }

    val config by EdgeSidebarStorage.state.collectAsState()
    var showFavoritePicker by remember { mutableStateOf(false) }

    M3SettingsColumnScreen(
        title = stringResource(R.string.zx_sidebar_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        M3PreferenceGroup(heading = stringResource(R.string.zx_sidebar_general_section)) {
            M3SwitchPreference(
                title = stringResource(R.string.zx_sidebar_enable_title),
                summary = stringResource(R.string.zx_sidebar_enable_desc),
                icon = Icons.Rounded.Dock,
                emphasizedIcon = config.enabled,
                checked = config.enabled,
                onCheckedChange = { enabled ->
                    EdgeSidebarStorage.update(context) { it.copy(enabled = enabled) }
                },
            )

            if (config.enabled) {
                M3GroupDivider()
                M3PreferenceItem(
                    title = stringResource(R.string.zx_sidebar_preview_title),
                    summary = stringResource(R.string.zx_sidebar_preview_desc),
                    icon = Icons.Rounded.PlayArrow,
                    showChevron = true,
                    onClick = { QuickLaunchPadActivity.launch(context) },
                )
            }
        }

        if (config.enabled) {
            M3PreferenceGroup(heading = stringResource(R.string.zx_sidebar_appearance_section)) {
                M3SegmentedSelector(
                    title = stringResource(R.string.zx_sidebar_side_title),
                    options = listOf(
                        M3Option(EdgeSidebarSide.LEFT, stringResource(R.string.zx_sidebar_side_left)),
                        M3Option(EdgeSidebarSide.RIGHT, stringResource(R.string.zx_sidebar_side_right)),
                    ),
                    selected = config.side,
                    onSelect = { side ->
                        EdgeSidebarStorage.update(context) { it.copy(side = side) }
                    },
                )

                M3GroupDivider()
                var positionDraft by remember(config.verticalPositionFraction) {
                    mutableFloatStateOf(config.verticalPositionFraction)
                }
                M3SliderControl(
                    title = stringResource(R.string.zx_sidebar_position_title),
                    value = positionDraft,
                    valueText = "${(positionDraft * 100).roundToInt()}%",
                    valueRange = EdgeSidebarConfig.MIN_VERTICAL_FRACTION..EdgeSidebarConfig.MAX_VERTICAL_FRACTION,
                    onValueChange = { positionDraft = it },
                    onValueChangeFinished = {
                        EdgeSidebarStorage.update(context) {
                            it.copy(verticalPositionFraction = positionDraft)
                        }
                    },
                )

                M3GroupDivider()
                var opacityDraft by remember(config.handleOpacity) {
                    mutableFloatStateOf(config.handleOpacity)
                }
                M3SliderControl(
                    title = stringResource(R.string.zx_sidebar_opacity_title),
                    value = opacityDraft,
                    valueText = "${(opacityDraft * 100).roundToInt()}%",
                    valueRange = EdgeSidebarConfig.MIN_OPACITY..EdgeSidebarConfig.MAX_OPACITY,
                    onValueChange = { opacityDraft = it },
                    onValueChangeFinished = {
                        EdgeSidebarStorage.update(context) {
                            it.copy(handleOpacity = opacityDraft)
                        }
                    },
                )
            }

            M3PreferenceGroup(heading = stringResource(R.string.zx_sidebar_favorites_section)) {
                M3PreferenceItem(
                    title = stringResource(R.string.zx_sidebar_pick_favorites_title),
                    summary = stringResource(
                        R.string.zx_sidebar_pick_favorites_desc,
                        config.favoritePackages.size,
                        EdgeSidebarConfig.MAX_FAVORITE_APPS,
                    ),
                    icon = Icons.Rounded.Apps,
                    showChevron = true,
                    onClick = { showFavoritePicker = true },
                )
            }
        }
    }

    if (showFavoritePicker) {
        val allApps by produceState<List<com.zzxxzzxxzx.zxlauncher.privacy.InstalledAppItem>?>(initialValue = null, showFavoritePicker) {
            value = withContext(Dispatchers.IO) {
                HiddenSpaceStorage.loadLaunchableApps(context)
                    .filterNot { HiddenSpaceStorage.isHiddenPackage(context, it.packageName) }
            }
        }

        AlertDialog(
            onDismissRequest = { showFavoritePicker = false },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.zx_sidebar_pick_favorites_title)) },
            text = {
                val loadedApps = allApps
                if (loadedApps == null) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                ) {
                    items(
                        items = loadedApps,
                        key = { it.packageName },
                        contentType = { "sidebar_favorite_app" },
                    ) { app ->
                        val checked = app.packageName in config.favoritePackages
                        val toggleFavorite = {
                            val ok = EdgeSidebarStorage.toggleFavoritePackage(context, app.packageName)
                            if (!ok) {
                                Toast.makeText(
                                    context,
                                    context.getString(
                                        R.string.zx_sidebar_max_favorites_toast,
                                        EdgeSidebarConfig.MAX_FAVORITE_APPS,
                                    ),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = checked,
                                    role = Role.Checkbox,
                                    onValueChange = { toggleFavorite() },
                                )
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                            )
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFavoritePicker = false }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }
}
