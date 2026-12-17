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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.asState
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.theme.color.ColorOption
import app.lawnchair.theme.color.ColorStyle
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalPreferenceInteractor
import app.lawnchair.ui.preferences.components.FontPreference
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.NotificationDotsPreference
import app.lawnchair.ui.preferences.components.ThemePreference
import app.lawnchair.ui.preferences.components.colorpreference.ColorContrastWarning
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.components.notificationDotsEnabled
import app.lawnchair.ui.preferences.components.notificationServiceEnabled
import app.lawnchair.ui.preferences.data.liveinfo.liveInformationManager
import app.lawnchair.ui.preferences.destinations.icons.ThemedIconsState
import app.lawnchair.ui.preferences.navigation.GeneralAdvancedIcons
import app.lawnchair.ui.preferences.navigation.GeneralIconPack
import app.lawnchair.ui.preferences.navigation.GeneralIconShape
import app.lawnchair.ui.preferences.navigation.GeneralThemedIcons
import app.lawnchair.ui.preferences.navigation.BackgroundBlur
import app.lawnchair.ui.preferences.navigation.PresetModes
import app.lawnchair.ui.preferences.navigation.ZxEffects
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.zzxxzzxxzx.zxlauncher.effects.EdgeGlowStyle
import com.zzxxzzxxzx.zxlauncher.effects.ZxEffectsStorage
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionPreferences

@Composable
fun GeneralPreferences(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val liveInfoManager = liveInformationManager()
    val iconPacks by LocalPreferenceInteractor.current.iconPacks.collectAsStateWithLifecycle()
    val themedIconsAdapter = prefs.themedIcons.getAdapter()
    val drawerThemedIconsAdapter = prefs.drawerThemedIcons.getAdapter()
    val iconShapeAdapter = prefs2.iconShape.getAdapter()

    val currentIconPackName = iconPacks
        .find { it.packageName == preferenceManager().iconPackPackage.get() }
        ?.name
    val themedIconsState = ThemedIconsState.getForSettings(
        themedIcons = themedIconsAdapter.state.value,
        drawerThemedIcons = drawerThemedIconsAdapter.state.value,
    )
    val themedIconsSubtitle = stringResource(id = themedIconsState.labelResourceId)
    val iconShapeSubtitle = iconShapeEntries(context)
        .firstOrNull { it.value == iconShapeAdapter.state.value }
        ?.label?.invoke()
        ?: stringResource(id = R.string.custom)

    PreferenceLayout(
        backArrowVisible = !LocalIsExpandedScreen.current,
        label = stringResource(id = R.string.general_label),
        modifier = modifier,
    ) {
        PreferenceGroup {
            SwitchPreference(
                adapter = prefs.allowRotation.getAdapter(),
                label = stringResource(id = R.string.home_screen_rotation_label),
                description = stringResource(id = R.string.home_screen_rotation_description),
                icon = Icons.Rounded.ScreenRotation,
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.updater)) {
            if (BuildConfig.APPLICATION_ID.contains("nightly")) {
                SwitchPreference(
                    adapter = prefs2.autoUpdaterNightly.getAdapter(),
                    label = stringResource(id = R.string.auto_updater_label),
                    description = stringResource(id = R.string.auto_updater_description),
                    icon = Icons.Rounded.SystemUpdate,
                )
            }
            SwitchPreference(
                adapter = liveInfoManager.enabled.getAdapter(),
                label = stringResource(id = R.string.live_information_label),
                description = stringResource(id = R.string.live_information_description),
                icon = Icons.Rounded.Campaign,
            )
        }
        ExpandAndShrink(visible = prefs2.enableFontSelection.asState().value) {
            PreferenceGroup(heading = stringResource(id = R.string.font_label)) {
                FontPreference(
                    fontPref = prefs.fontWorkspace,
                    label = stringResource(R.string.fontWorkspace),
                    icon = Icons.Rounded.FontDownload,
                )
                FontPreference(
                    fontPref = prefs.fontHeading,
                    label = stringResource(R.string.fontHeading),
                    icon = Icons.Rounded.Title,
                )
                FontPreference(
                    fontPref = prefs.fontHeadingMedium,
                    label = stringResource(R.string.fontHeadingMedium),
                    icon = Icons.Rounded.TextFields,
                )
                FontPreference(
                    fontPref = prefs.fontBody,
                    label = stringResource(R.string.fontBody),
                    icon = Icons.Rounded.FormatSize,
                )
                FontPreference(
                    fontPref = prefs.fontBodyMedium,
                    label = stringResource(R.string.fontBodyMedium),
                    icon = Icons.Rounded.FormatSize,
                )
            }
        }

        PreferenceGroup(
            modifier = Modifier,
            heading = stringResource(id = R.string.icons),
        ) {
            NavigationActionPreference(
                label = stringResource(id = R.string.icon_pack),
                destination = GeneralIconPack,
                subtitle = currentIconPackName,
                icon = Icons.Rounded.Apps,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.themed_icon_title),
                destination = GeneralThemedIcons,
                subtitle = themedIconsSubtitle,
                icon = Icons.Rounded.ColorLens,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.icon_shape_label),
                destination = GeneralIconShape(ShapeRoute.APP_SHAPE),
                subtitle = iconShapeSubtitle,
                icon = Icons.Rounded.Category,
                endWidget = {
                    IconShapePreview(iconShape = iconShapeAdapter.state.value)
                },
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.advanced_icon_settings_title),
                destination = GeneralAdvancedIcons,
                icon = Icons.Rounded.Tune,
            )
        }

        val accentColorAdapter = prefs2.accentColor.getAdapter()
        val showColorStyle = !(Utilities.ATLEAST_S && accentColorAdapter.state.value == ColorOption.SystemAccent) ||
            !Utilities.ATLEAST_S

        PreferenceGroup(heading = stringResource(id = R.string.colors)) {
            ThemePreference()
            ColorPreference(preference = prefs2.accentColor)
            ExpandAndShrink(visible = showColorStyle) {
                ColorStylePreference(prefs2.colorStyle.getAdapter())
            }
        }

        PreferenceGroup(heading = stringResource(id = R.string.zx_effects_section)) {
            val view = LocalView.current
            ZXMotionPreferences.ensureLoaded(context)
            val expressiveEnabled by ZXMotionPreferences.expressiveEnabled.collectAsState()
            SwitchPreference(
                checked = expressiveEnabled,
                onCheckedChange = { enabled ->
                    ZXMotionPreferences.setEnabled(context, enabled)
                    if (enabled) {
                        ZXHaptics.confirm(view)
                    }
                },
                label = stringResource(id = R.string.expressive_motion_haptics_title),
                description = stringResource(id = R.string.expressive_motion_haptics_description),
                icon = Icons.Rounded.Animation,
            )
            val effectsState by ZxEffectsStorage.state.collectAsState()
            androidx.compose.runtime.LaunchedEffect(Unit) {
                ZxEffectsStorage.ensureLoaded(context)
            }
            val edgeGlowSummary = if (effectsState.edgeGlow.enabled) {
                val styleName = when (effectsState.edgeGlow.style) {
                    EdgeGlowStyle.AMBIENT_BLOOM -> stringResource(R.string.zx_edge_glow_style_ambient_bloom)
                    EdgeGlowStyle.AURORA_SWEEP -> stringResource(R.string.zx_edge_glow_style_aurora_sweep)
                    EdgeGlowStyle.RIPPLE_PULSE -> stringResource(R.string.zx_edge_glow_style_ripple_pulse)
                }
                "${stringResource(R.string.qs_tile_state_on)} • $styleName"
            } else {
                stringResource(R.string.qs_tile_state_off)
            }
            NavigationActionPreference(
                label = stringResource(id = R.string.zx_edge_glow_section),
                destination = ZxEffects,
                subtitle = edgeGlowSummary,
                icon = Icons.Rounded.AutoAwesome,
            )
            val backgroundBlurEnabled = prefs2.backgroundBlurEnabled.asState().value
            val backgroundBlurIntensity = prefs2.backgroundBlurIntensity.asState().value.coerceIn(0, 100)
            val backgroundBlurSummary = if (backgroundBlurEnabled) {
                "${stringResource(R.string.qs_tile_state_on)} • ${stringResource(R.string.background_blur_intensity_value, backgroundBlurIntensity)}"
            } else {
                stringResource(R.string.qs_tile_state_off)
            }
            NavigationActionPreference(
                label = stringResource(id = R.string.background_blur_title),
                destination = BackgroundBlur,
                subtitle = backgroundBlurSummary,
                icon = Icons.Rounded.BlurOn,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.zx_presets_title),
                destination = PresetModes,
                subtitle = stringResource(id = R.string.zx_presets_description),
                icon = Icons.Rounded.Palette,
            )
        }

        val notificationEnabled by remember { notificationDotsEnabled(context) }.collectAsStateWithLifecycle(initialValue = false)
        val serviceEnabled = notificationServiceEnabled()
        val showNotificationCountAdapter = prefs2.showNotificationCount.getAdapter()
        val showNotificationCount = showNotificationCountAdapter.state.value
        val dotColor = prefs2.notificationDotColor.asState().value
        val dotTextColor = prefs2.notificationDotTextColor.asState().value

        PreferenceGroup(heading = stringResource(id = R.string.notification_dots)) {
            NotificationDotsPreference(enabled = notificationEnabled, serviceEnabled = serviceEnabled)
            val canDisplayNotificationDot = notificationEnabled && serviceEnabled
            ExpandAndShrink(visible = canDisplayNotificationDot) {
                ColorPreference(preference = prefs2.notificationDotColor)
            }
            ExpandAndShrink(visible = canDisplayNotificationDot) {
                SwitchPreference(
                    adapter = showNotificationCountAdapter,
                    label = stringResource(id = R.string.show_notification_count),
                    icon = Icons.Rounded.Notifications,
                )
            }
            ExpandAndShrink(visible = canDisplayNotificationDot && showNotificationCount) {
                ColorPreference(preference = prefs2.notificationDotTextColor)
            }
            ExpandAndShrink(visible = canDisplayNotificationDot && showNotificationCount) {
                NotificationDotColorContrastWarnings(
                    dotColor = dotColor,
                    dotTextColor = dotTextColor,
                )
            }
        }
    }
}

@Composable
private fun ColorStylePreference(
    adapter: PreferenceAdapter<ColorStyle>,
    modifier: Modifier = Modifier,
) {
    val entries = remember {
        ColorStyle.values().map { mode ->
            ListPreferenceEntry(
                value = mode,
                label = { stringResource(id = mode.nameResourceId) },
            )
        }
    }

    ListPreference(
        adapter = adapter,
        entries = entries,
        label = stringResource(id = R.string.color_style_label),
        icon = Icons.Rounded.Style,
        modifier = modifier,
    )
}

@Composable
private fun NotificationDotColorContrastWarnings(
    dotColor: ColorOption,
    dotTextColor: ColorOption,
    modifier: Modifier = Modifier,
) {
    val dotColorIsDynamic = when (dotColor) {
        is ColorOption.SystemAccent,
        is ColorOption.WallpaperPrimary,
        is ColorOption.Default,
        -> true

        else -> false
    }

    if (dotColorIsDynamic && dotTextColor !is ColorOption.Default) {
        WarningPreference(
            text = stringResource(id = R.string.notification_dots_color_contrast_warning_sometimes),
            modifier = modifier,
        )
    } else {
        ColorContrastWarning(
            foregroundColor = dotTextColor,
            backgroundColor = dotColor,
            text = stringResource(id = R.string.notification_dots_color_contrast_warning_always),
            modifier = modifier,
        )
    }
}
