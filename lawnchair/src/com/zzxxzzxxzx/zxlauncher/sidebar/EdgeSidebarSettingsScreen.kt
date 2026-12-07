package com.zzxxzzxxzx.zxlauncher.sidebar

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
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

    PreferenceLayout(
        label = stringResource(R.string.zx_sidebar_title),
        isExpandedScreen = LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup(heading = stringResource(R.string.zx_sidebar_general_section)) {
            SidebarSwitchRow(
                title = stringResource(R.string.zx_sidebar_enable_title),
                subtitle = stringResource(R.string.zx_sidebar_enable_desc),
                checked = config.enabled,
                onCheckedChange = { enabled ->
                    EdgeSidebarStorage.update(context) { it.copy(enabled = enabled) }
                },
            )

            if (config.enabled) {
                ClickablePreference(
                    label = stringResource(R.string.zx_sidebar_preview_title),
                    subtitle = stringResource(R.string.zx_sidebar_preview_desc),
                    onClick = { QuickLaunchPadActivity.launch(context) },
                )
            }
        }

        if (config.enabled) {
            PreferenceGroup(heading = stringResource(R.string.zx_sidebar_appearance_section)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.zx_sidebar_side_title),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = config.side == EdgeSidebarSide.LEFT,
                            onClick = {
                                EdgeSidebarStorage.update(context) {
                                    it.copy(side = EdgeSidebarSide.LEFT)
                                }
                            },
                            label = { Text(stringResource(R.string.zx_sidebar_side_left)) },
                        )
                        FilterChip(
                            selected = config.side == EdgeSidebarSide.RIGHT,
                            onClick = {
                                EdgeSidebarStorage.update(context) {
                                    it.copy(side = EdgeSidebarSide.RIGHT)
                                }
                            },
                            label = { Text(stringResource(R.string.zx_sidebar_side_right)) },
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.zx_sidebar_position_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${(config.verticalPositionFraction * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = config.verticalPositionFraction,
                        onValueChange = { value ->
                            EdgeSidebarStorage.update(context) {
                                it.copy(verticalPositionFraction = value)
                            }
                        },
                        valueRange = EdgeSidebarConfig.MIN_VERTICAL_FRACTION..EdgeSidebarConfig.MAX_VERTICAL_FRACTION,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.zx_sidebar_opacity_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${(config.handleOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = config.handleOpacity,
                        onValueChange = { value ->
                            EdgeSidebarStorage.update(context) {
                                it.copy(handleOpacity = value)
                            }
                        },
                        valueRange = EdgeSidebarConfig.MIN_OPACITY..EdgeSidebarConfig.MAX_OPACITY,
                    )
                }
            }

            PreferenceGroup(heading = stringResource(R.string.zx_sidebar_favorites_section)) {
                ClickablePreference(
                    label = stringResource(R.string.zx_sidebar_pick_favorites_title),
                    subtitle = stringResource(
                        R.string.zx_sidebar_pick_favorites_desc,
                        config.favoritePackages.size,
                        EdgeSidebarConfig.MAX_FAVORITE_APPS,
                    ),
                    onClick = { showFavoritePicker = true },
                )
            }
        }
    }

    if (showFavoritePicker) {
        val allApps = remember {
            HiddenSpaceStorage.loadLaunchableApps(context)
                .filterNot { HiddenSpaceStorage.isHiddenPackage(context, it.packageName) }
        }

        AlertDialog(
            onDismissRequest = { showFavoritePicker = false },
            title = { Text(stringResource(R.string.zx_sidebar_pick_favorites_title)) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                ) {
                    items(allApps, key = { it.packageName }) { app ->
                        val checked = app.packageName in config.favoritePackages
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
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
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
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
                                },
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
            },
            confirmButton = {
                TextButton(onClick = { showFavoritePicker = false }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }
}

@Composable
private fun SidebarSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
