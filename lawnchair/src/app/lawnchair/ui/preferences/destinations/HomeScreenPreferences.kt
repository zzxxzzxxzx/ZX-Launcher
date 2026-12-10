/*
 * Copyright 2022, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.ui.preferences.destinations

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Padding
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.lawnchair.LawnchairApp
import app.lawnchair.data.iconoverride.IconOverrideRepository
import app.lawnchair.nexuslauncher.OverlayCallbackImpl
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.theme.color.ColorMode
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.FeedPreference
import app.lawnchair.ui.preferences.components.GestureHandlerPreference
import app.lawnchair.ui.preferences.components.HomeLayoutSettings
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.OverlayHandlerPreference
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.SliderPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.AdaptiveLayoutSettings
import app.lawnchair.ui.preferences.navigation.Dock
import app.lawnchair.ui.preferences.navigation.Folders
import app.lawnchair.ui.preferences.navigation.HomeScreenGrid
import app.lawnchair.ui.preferences.navigation.LayoutProfiles
import app.lawnchair.ui.preferences.navigation.Search
import app.lawnchair.ui.preferences.navigation.Smartspace
import app.lawnchair.ui.preferences.navigation.Widgets
import app.lawnchair.util.collectAsStateBlocking
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.celllayout.CellPosMapper
import com.zzxxzzxxzx.zxlauncher.adaptive.AdaptiveLayoutStorage
import com.zzxxzzxxzx.zxlauncher.smartfolder.HomeAutoGrouper
import com.zzxxzzxxzx.zxlauncher.workspace.HomeAutoPacker
import kotlinx.coroutines.launch

object HomeScreenRoutes {
    const val GRID = "grid"
    const val POPUP_EDITOR = "popup_editor"
}

/**
 * Shows home-screen settings and exposes tilt-to-page only when a motion sensor is available.
 */
@Composable
fun HomeScreenPreferences(
    modifier: Modifier = Modifier,
) {
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val hasMotionSensor = remember {
        context.getSystemService(SensorManager::class.java)
            ?.let { manager ->
                manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null ||
                    manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
            } == true
    }
    val panToMoveEnabledAdapter = prefs.panToMoveEnabled.getAdapter()
    val panToMoveSensitivityAdapter = prefs.panToMoveSensitivity.getAdapter()
    PreferenceLayout(
        label = stringResource(id = R.string.home_screen_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        val lockHomeScreenAdapter = prefs2.lockHomeScreen.getAdapter()
        val showDeckLayout = prefs2.showDeckLayout.getAdapter().state.value

        if (showDeckLayout) {
            HomeLayoutSettings()
        }

        PreferenceGroup(heading = stringResource(id = R.string.home_screen_components_section)) {
            NavigationActionPreference(
                label = stringResource(id = R.string.dock_label),
                destination = Dock,
                subtitle = stringResource(id = R.string.dock_description),
                icon = Icons.Rounded.Dock,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.folders_label),
                destination = Folders,
                subtitle = stringResource(id = R.string.folders_description),
                icon = Icons.Rounded.Folder,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.zx_widgets_settings_title),
                destination = Widgets,
                subtitle = stringResource(id = R.string.zx_widgets_settings_description),
                icon = Icons.Rounded.Widgets,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.smartspace_widget),
                destination = Smartspace,
                subtitle = stringResource(id = R.string.smartspace_widget_description),
                icon = Icons.Rounded.CalendarToday,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.search_bar_label),
                destination = Search(),
                subtitle = stringResource(id = R.string.drawer_search_description),
                icon = Icons.Rounded.Search,
            )
        }

        PreferenceGroup(heading = stringResource(id = R.string.general_label)) {
            val addIconToHomeAdapter = prefs.addIconToHome.getAdapter()
            val isDeckLayoutAdapter = prefs2.deckLayout.getAdapter()
            ExpandAndShrink(visible = !isDeckLayoutAdapter.state.value) {
                SwitchPreference(
                    checked = (!lockHomeScreenAdapter.state.value && addIconToHomeAdapter.state.value) || isDeckLayoutAdapter.state.value,
                    onCheckedChange = addIconToHomeAdapter::onChange,
                    label = stringResource(id = R.string.auto_add_shortcuts_label),
                    description = if (lockHomeScreenAdapter.state.value) stringResource(id = R.string.home_screen_locked) else null,
                    enabled = lockHomeScreenAdapter.state.value.not(),
                    icon = Icons.Rounded.AddToHomeScreen,
                )
            }
            GestureHandlerPreference(
                adapter = prefs2.doubleTapGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_double_tap),
                icon = Icons.Rounded.TouchApp,
            )
            SwitchPreference(
                prefs.infiniteScrolling.getAdapter(),
                label = stringResource(id = R.string.infinite_scrolling_label),
                description = stringResource(id = R.string.infinite_scrolling_description),
                icon = Icons.Rounded.AllInclusive,
            )
        }
        if (hasMotionSensor) {
            PreferenceGroup {
                SwitchPreference(
                    adapter = panToMoveEnabledAdapter,
                    label = stringResource(id = R.string.pan_to_move_icon_label),
                    description = stringResource(id = R.string.pan_to_move_icon_description),
                    icon = Icons.Rounded.ScreenRotation,
                )
                ExpandAndShrink(visible = panToMoveEnabledAdapter.state.value) {
                    SliderPreference(
                        adapter = panToMoveSensitivityAdapter,
                        label = stringResource(id = R.string.pan_to_move_sensitivity_label),
                        valueRange = 0f..1f,
                        step = 0.05f,
                        showAsPercentage = true,
                        icon = Icons.Rounded.Speed,
                    )
                }
            }
        }
        val isHomeLocked = lockHomeScreenAdapter.state.value
        PreferenceGroup(heading = stringResource(id = R.string.home_screen_actions)) {
            ClickablePreference(
                label = stringResource(id = R.string.home_screen_auto_pack_icons),
                subtitle = if (isHomeLocked) {
                    stringResource(id = R.string.home_screen_locked)
                } else {
                    stringResource(id = R.string.home_screen_auto_pack_icons_description)
                },
                confirmationText = if (isHomeLocked) null else stringResource(id = R.string.home_screen_auto_pack_icons_confirm),
                icon = Icons.Rounded.AutoFixHigh,
                onClick = {
                    if (isHomeLocked) {
                        Toast.makeText(context, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                        return@ClickablePreference
                    }
                    scope.launch {
                        val result = HomeAutoPacker.autoPackHomeScreen(context)
                        val msg = if (result.movedCount > 0) {
                            context.getString(R.string.home_screen_auto_pack_icons_success, result.movedCount)
                        } else {
                            context.getString(R.string.home_screen_auto_pack_icons_already_packed)
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
            )
            ClickablePreference(
                label = stringResource(id = R.string.zx_smart_folder_auto_group_label),
                subtitle = if (isHomeLocked) {
                    stringResource(id = R.string.home_screen_locked)
                } else {
                    stringResource(id = R.string.zx_smart_folder_auto_group_desc)
                },
                confirmationText = if (isHomeLocked) null else stringResource(id = R.string.zx_smart_folder_auto_group_confirm),
                icon = Icons.Rounded.CreateNewFolder,
                onClick = {
                    if (isHomeLocked) {
                        Toast.makeText(context, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                        return@ClickablePreference
                    }
                    scope.launch {
                        val result = HomeAutoGrouper.autoGroupHomeScreenApps(context)
                        val msg = if (result.createdFolderCount > 0) {
                            context.getString(
                                R.string.zx_smart_folder_auto_group_success,
                                result.groupedAppCount,
                                result.createdFolderCount,
                            )
                        } else {
                            context.getString(R.string.zx_smart_folder_auto_group_empty)
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
            )
            ClickablePreference(
                label = stringResource(id = R.string.remove_all_views_from_home_screen),
                subtitle = if (isHomeLocked) stringResource(id = R.string.home_screen_locked) else null,
                confirmationText = if (isHomeLocked) null else stringResource(id = R.string.remove_all_views_from_home_screen_desc),
                icon = Icons.Rounded.DeleteSweep,
                onClick = {
                    if (isHomeLocked) {
                        Toast.makeText(context, R.string.home_screen_locked_toast, Toast.LENGTH_SHORT).show()
                        return@ClickablePreference
                    }
                    scope.launch {
                        clearAllViewsFromHomeScreen(context, LauncherSettings.Favorites.CONTAINER_DESKTOP)
                    }
                },
            )
        }
        val feedAvailable = OverlayCallbackImpl.minusOneAvailable(LocalContext.current)
        val enableFeedAdapter = prefs2.enableFeed.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.minus_one)) {
            SwitchPreference(
                adapter = enableFeedAdapter,
                label = stringResource(id = R.string.minus_one_enable),
                description = if (feedAvailable) null else stringResource(id = R.string.minus_one_unavailable),
                enabled = feedAvailable,
                icon = Icons.Rounded.Newspaper,
            )
            ExpandAndShrink(visible = feedAvailable && enableFeedAdapter.state.value) {
                FeedPreference()
            }
        }
        PreferenceGroup(heading = stringResource(R.string.style)) {
            HomeScreenTextColorPreference()
            OverlayHandlerPreference(
                adapter = prefs2.closingAppOverlay.getAdapter(),
                label = stringResource(id = R.string.app_closing_animation),
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.wallpaper)) {
            SwitchPreference(
                prefs.wallpaperScrolling.getAdapter(),
                label = stringResource(id = R.string.wallpaper_scrolling_label),
                icon = Icons.Rounded.Wallpaper,
            )
            ExpandAndShrink(visible = Utilities.ATLEAST_R) {
                SwitchPreference(
                    prefs2.wallpaperDepthEffect.getAdapter(),
                    label = stringResource(id = R.string.wallpaper_depth_effect_label),
                    description = stringResource(id = R.string.wallpaper_depth_effect_description),
                    icon = Icons.Rounded.Layers,
                )
            }
            SwitchPreference(
                adapter = prefs2.showTopShadow.getAdapter(),
                label = stringResource(id = R.string.show_sys_ui_scrim),
                icon = Icons.Rounded.Gradient,
            )
        }
        val columns by prefs.workspaceColumns.getAdapter()
        val rows by prefs.workspaceRows.getAdapter()
        LaunchedEffect(Unit) {
            AdaptiveLayoutStorage.ensureLoaded(context)
        }
        val adaptiveConfig by AdaptiveLayoutStorage.config.collectAsState()
        PreferenceGroup(heading = stringResource(id = R.string.layout)) {
            NavigationActionPreference(
                label = stringResource(id = R.string.zx_layout_profiles_title),
                destination = LayoutProfiles,
                subtitle = stringResource(id = R.string.zx_layout_profiles_subtitle),
                icon = Icons.Rounded.Dashboard,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.home_screen_grid),
                destination = HomeScreenGrid,
                subtitle = stringResource(id = R.string.x_by_y, columns, rows),
                icon = Icons.Rounded.GridView,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.adaptive_layout_title),
                destination = AdaptiveLayoutSettings,
                icon = Icons.Rounded.Devices,
                subtitle = if (adaptiveConfig.enabled) {
                    stringResource(
                        id = R.string.adaptive_layout_subtitle_enabled,
                        adaptiveConfig.landscapeColumns,
                        adaptiveConfig.landscapeRows,
                    )
                } else {
                    stringResource(id = R.string.adaptive_layout_subtitle_disabled)
                },
            )
            SliderPreference(
                label = stringResource(id = R.string.horizontal_padding_label),
                adapter = prefs2.workspacePaddingHorizontalFactor.getAdapter(),
                step = 0.05f,
                valueRange = 0F..2F,
                showAsPercentage = true,
                icon = Icons.Rounded.SwapHoriz,
            )
            SliderPreference(
                label = stringResource(id = R.string.vertical_padding_label),
                adapter = prefs2.workspacePaddingVerticalFactor.getAdapter(),
                step = 0.05f,
                valueRange = 0F..2F,
                showAsPercentage = true,
                icon = Icons.Rounded.SwapVert,
            )
            SwitchPreference(
                adapter = lockHomeScreenAdapter,
                label = stringResource(id = R.string.home_screen_lock),
                description = stringResource(id = R.string.home_screen_lock_description),
                icon = Icons.Rounded.Lock,
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.popup_menu)) {
            LauncherPopupPreferenceItem()
        }
        val showStatusBarAdapter = prefs2.showStatusBar.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.status_bar_label)) {
            SwitchPreference(
                adapter = showStatusBarAdapter,
                label = stringResource(id = R.string.show_status_bar),
                icon = Icons.Rounded.Visibility,
            )
            ExpandAndShrink(visible = showStatusBarAdapter.state.value) {
                SwitchPreference(
                    adapter = prefs2.darkStatusBar.getAdapter(),
                    label = stringResource(id = R.string.dark_status_bar_label),
                    icon = Icons.Rounded.DarkMode,
                )
            }
            ExpandAndShrink(visible = showStatusBarAdapter.state.value && LawnchairApp.isRecentsEnabled) {
                SwitchPreference(
                    adapter = prefs2.statusBarClock.getAdapter(),
                    label = stringResource(id = R.string.status_bar_clock_label),
                    description = stringResource(id = R.string.status_bar_clock_description),
                    icon = Icons.Rounded.Schedule,
                )
            }
        }
        val homeScreenLabelsAdapter = prefs2.showIconLabelsOnHomeScreen.getAdapter()
        PreferenceGroup(heading = stringResource(id = R.string.icons)) {
            SliderPreference(
                label = stringResource(id = R.string.icon_sizes),
                adapter = prefs2.homeIconSizeFactor.getAdapter(),
                step = 0.1f,
                valueRange = 0.5F..1.5F,
                showAsPercentage = true,
                icon = Icons.Rounded.PhotoSizeSelectLarge,
            )
            SwitchPreference(
                adapter = homeScreenLabelsAdapter,
                label = stringResource(id = R.string.show_labels),
                icon = Icons.Rounded.Label,
            )
            ExpandAndShrink(visible = homeScreenLabelsAdapter.state.value) {
                SliderPreference(
                    label = stringResource(id = R.string.label_size),
                    adapter = prefs2.homeIconLabelSizeFactor.getAdapter(),
                    step = 0.1f,
                    valueRange = 0.5F..1.5F,
                    showAsPercentage = true,
                    icon = Icons.Rounded.FormatSize,
                )
            }
        }
        val overrideRepo = IconOverrideRepository.INSTANCE.get(LocalContext.current)
        val customIconsCount by remember { overrideRepo.observeCount() }.collectAsStateBlocking()
        if (customIconsCount > 0) {
            PreferenceGroup {
                ClickablePreference(
                    label = stringResource(id = R.string.reset_custom_icons),
                    confirmationText = stringResource(id = R.string.reset_custom_icons_confirmation),
                    icon = Icons.Rounded.RestartAlt,
                    onClick = { scope.launch { overrideRepo.deleteAll() } },
                )
            }
        }
        PreferenceGroup(heading = stringResource(id = R.string.widget_button_text)) {
            SwitchPreference(
                adapter = prefs2.roundedWidgets.getAdapter(),
                label = stringResource(id = R.string.force_rounded_widgets),
                icon = Icons.Rounded.RoundedCorner,
            )
            SwitchPreference(
                adapter = prefs2.allowWidgetOverlap.getAdapter(),
                label = stringResource(id = R.string.allow_widget_overlap),
                icon = Icons.Rounded.Layers,
            )
            SwitchPreference(
                adapter = prefs2.widgetUnlimitedSize.getAdapter(),
                label = stringResource(id = R.string.widget_unlimited_size_label),
                description = stringResource(id = R.string.widget_unlimited_size_description),
                icon = Icons.Rounded.OpenInFull,
            )
            SwitchPreference(
                adapter = prefs2.forceWidgetResize.getAdapter(),
                label = stringResource(id = R.string.force_widget_resize_label),
                description = stringResource(id = R.string.force_widget_resize_description),
                icon = Icons.Rounded.AspectRatio,
            )
            SliderPreference(
                label = stringResource(id = R.string.widget_padding_label),
                adapter = prefs2.widgetPaddingFactor.getAdapter(),
                step = 0.05f,
                valueRange = 0F..2F,
                showAsPercentage = true,
                icon = Icons.Rounded.Padding,
            )
        }
    }
}

private fun clearAllViewsFromHomeScreen(context: Context, type: Int) {
    val launcherModel = LauncherAppState.getInstance(context).model
    val modelWriter = launcherModel.getWriter(
        verifyChanges = false,
        cellPosMapper = CellPosMapper.DEFAULT,
        owner = null,
    )
    val isViewsRemoved = modelWriter.clearAllHomeScreenViewsByType(type)
    if (isViewsRemoved) {
        launcherModel.forceReload()
        Toast.makeText(
            context,
            R.string.home_screen_all_views_removed_msg,
            Toast.LENGTH_SHORT,
        ).show()
    }
}

@Composable
fun HomeScreenTextColorPreference(
    modifier: Modifier = Modifier,
) {
    ListPreference(
        adapter = preferenceManager2().workspaceTextColor.getAdapter(),
        entries = ColorMode.entries(),
        label = stringResource(id = R.string.home_screen_text_color),
        icon = Icons.Rounded.FormatColorText,
        modifier = modifier,
    )
}
