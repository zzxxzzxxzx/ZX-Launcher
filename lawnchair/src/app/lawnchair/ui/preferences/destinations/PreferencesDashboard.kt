/*
 * Copyright 2021, Lawnchair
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

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import app.lawnchair.LawnchairLauncher
import app.lawnchair.preferences.observeAsState
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.ui.OverflowMenuGrouped
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import app.lawnchair.ui.preferences.components.layout.ClickableIcon
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.preferences.components.layout.ProvideDescriptionTextStyle
import app.lawnchair.ui.preferences.navigation.About
import app.lawnchair.ui.preferences.navigation.AppDrawer
import app.lawnchair.ui.preferences.navigation.BackupAndRestore
import app.lawnchair.ui.preferences.navigation.DebugMenu
import app.lawnchair.ui.preferences.navigation.ExperimentalFeatures
import app.lawnchair.ui.preferences.navigation.General
import app.lawnchair.ui.preferences.navigation.Gestures
import app.lawnchair.ui.preferences.navigation.GlassBlur
import app.lawnchair.ui.preferences.navigation.HomeScreen
import app.lawnchair.ui.preferences.navigation.PreferenceRootRoute
import app.lawnchair.ui.preferences.navigation.PrivacySecurity
import app.lawnchair.ui.preferences.navigation.SettingsSearch
import app.lawnchair.ui.preferences.navigation.ZxTools
import app.lawnchair.ui.util.addIf
import app.lawnchair.util.isDefaultLauncher
import app.lawnchair.util.restartLauncher
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import com.zzxxzzxxzx.zxlauncher.onboarding.ZxOnboardingActivity
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.highContrastBorderStroke
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsTokens
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveEntrance
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressMorph
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressivePressScale

@Composable
fun PreferencesDashboard(
    currentRoute: PreferenceRootRoute,
    onNavigate: (PreferenceRootRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val navController = LocalNavController.current
    val prefs = preferenceManager()

    val aboutDescription = if (prefs.hideVersionInfo.get()) {
        prefs.pseudonymVersion.get()
    } else {
        "${context.getString(R.string.derived_app_name)} ${BuildConfig.MAJOR_VERSION}"
    }

    M3SettingsColumnScreen(
        title = stringResource(id = R.string.settings),
        modifier = modifier,
        backArrowVisible = false,
        useLargeTopAppBar = true,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        actions = { PreferencesOverflowMenu(currentRoute = currentRoute, onNavigate = onNavigate) },
    ) {
        if (BuildConfig.APPLICATION_ID.contains("nightly") || BuildConfig.DEBUG) {
            PreferencesDebugWarning()
        }

        if (!context.isDefaultLauncher()) {
            PreferencesSetDefaultLauncherWarning()
        }

        val searchInteraction = remember { MutableInteractionSource() }
        val searchBorder = highContrastBorderStroke()
            ?: BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .expressiveEntrance(index = 0)
                .expressivePressMorph(
                    interactionSource = searchInteraction,
                    restingRadius = 28.dp,
                    pressedRadius = 18.dp,
                )
                .clickable(
                    interactionSource = searchInteraction,
                    indication = ripple(),
                    role = Role.Button,
                ) {
                    ZXHaptics.contextClick(view)
                    runCatching {
                        navController.navigate(SettingsSearch) {
                            launchSingleTop = true
                        }
                    }
                },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = searchBorder,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.settings_search_placeholder),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        val isExpandedScreen = LocalIsExpandedScreen.current

        // Cluster 1: Personalization
        M3PreferenceGroup(
            heading = stringResource(R.string.settings_group_personalization),
            entranceIndex = 1,
        ) {
            // 1. Home Screen
            M3PreferenceItem(
                title = stringResource(R.string.home_screen_label),
                summary = stringResource(R.string.home_screen_description),
                iconRes = R.drawable.ic_home_screen,
                selected = currentRoute is HomeScreen,
                showChevron = !isExpandedScreen,
                onClick = { onNavigate(HomeScreen) },
            )

            // 2. App Drawer
            M3GroupDivider()
            M3PreferenceItem(
                title = stringResource(R.string.app_drawer_label),
                summary = stringResource(R.string.app_drawer_description),
                iconRes = R.drawable.ic_apps,
                selected = currentRoute is AppDrawer,
                showChevron = !isExpandedScreen,
                onClick = { onNavigate(AppDrawer) },
            )

            // 3. Appearance & Effects
            M3GroupDivider()
            M3PreferenceItem(
                title = stringResource(R.string.general_label),
                summary = stringResource(R.string.general_description),
                iconRes = R.drawable.ic_general,
                selected = currentRoute is General,
                showChevron = !isExpandedScreen,
                onClick = { onNavigate(General) },
            )

            // 4. Glass & blur (upstream Lawnchair)
            M3GroupDivider()
            M3PreferenceItem(
                title = stringResource(R.string.glass_blur_label),
                summary = stringResource(R.string.glass_blur_description),
                iconRes = R.drawable.ic_glass_blur,
                selected = currentRoute is GlassBlur,
                showChevron = !isExpandedScreen,
                onClick = { onNavigate(GlassBlur) },
            )
        }

        // Cluster 2: Controls, Privacy & Tools
        M3PreferenceGroup(
            heading = stringResource(R.string.settings_group_controls_privacy),
            entranceIndex = 2,
        ) {
            // 5. Gestures & Actions
            M3PreferenceItem(
                title = stringResource(id = R.string.gestures_label),
                summary = stringResource(R.string.gestures_description),
                iconRes = R.drawable.ic_gestures,
                selected = currentRoute is Gestures,
                showChevron = !isExpandedScreen,
                onClick = { onNavigate(Gestures) },
            )

            // 5. Privacy & Security
            M3GroupDivider()
            M3PreferenceItem(
                title = stringResource(R.string.privacy_security_label),
                summary = stringResource(R.string.privacy_security_description),
                iconRes = R.drawable.ic_lock,
                selected = currentRoute is PrivacySecurity,
                showChevron = !isExpandedScreen,
                onClick = { onNavigate(PrivacySecurity) },
            )

            // 6. Tools & Digital Wellbeing
            M3GroupDivider()
            M3PreferenceItem(
                title = stringResource(id = R.string.zx_tools_label),
                summary = stringResource(R.string.zx_tools_description),
                iconRes = R.drawable.ic_lightbulb,
                selected = currentRoute is ZxTools,
                showChevron = !isExpandedScreen,
                onClick = { onNavigate(ZxTools) },
            )
        }

        // Cluster 3: System
        M3PreferenceGroup(
            heading = stringResource(R.string.settings_group_system),
            entranceIndex = 3,
        ) {
            // 7. Backup & Restore
            M3PreferenceItem(
                title = stringResource(R.string.backup_and_restore_label),
                summary = stringResource(R.string.backup_and_restore_description),
                iconRes = R.drawable.backup_restore,
                selected = currentRoute is BackupAndRestore,
                showChevron = !isExpandedScreen,
                onClick = { onNavigate(BackupAndRestore) },
            )

            // 8. About
            M3GroupDivider()
            M3PreferenceItem(
                title = stringResource(R.string.about_label),
                summary = aboutDescription,
                iconRes = R.drawable.ic_about,
                selected = currentRoute is About,
                showChevron = !isExpandedScreen,
                onClick = { onNavigate(About) },
            )
        }
    }
}

@Composable
fun RowScope.PreferencesOverflowMenu(
    currentRoute: PreferenceRootRoute,
    onNavigate: (PreferenceRootRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val enableDebug by preferenceManager().enableDebugMenu.observeAsState()
    val highlightColor = MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp)
    val highlightShape = MaterialTheme.shapes.large

    if (enableDebug) {
        ClickableIcon(
            imageVector = Icons.Rounded.Build,
            onClick = { onNavigate(DebugMenu) },
            contentDescription = stringResource(id = R.string.zx_debug_menu_desc),
            modifier = Modifier.addIf(currentRoute == DebugMenu) {
                Modifier
                    .clip(highlightShape)
                    .background(highlightColor)
            },
        )
    }
    val context = LocalContext.current

    OverflowMenuGrouped(
        modifier = modifier.addIf(
            listOf(ExperimentalFeatures).any {
                currentRoute == it
            },
        ) {
            Modifier
                .clip(highlightShape)
                .background(highlightColor)
        },
    ) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(0, 1),
        ) {
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.RocketLaunch,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = {
                    ZxOnboardingActivity.launch(context)
                    hideMenu()
                },
                text = {
                    Text(text = stringResource(id = R.string.zx_onboarding_title))
                },
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_about),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = {
                    openAppInfo(context)
                    hideMenu()
                },
                text = {
                    Text(text = stringResource(id = R.string.app_info_drop_target_label))
                },
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = {
                    restartLauncher(context)
                    hideMenu()
                },
                text = {
                    Text(text = stringResource(id = R.string.debug_restart_launcher))
                },
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = {
                    onNavigate(ExperimentalFeatures)
                    hideMenu()
                },
                text = {
                    Text(text = stringResource(id = R.string.experimental_features_label))
                },
            )
        }

        Spacer(Modifier.height(MenuDefaults.GroupSpacing))
    }
}

@Composable
fun PreferencesDebugWarning(
    modifier: Modifier = Modifier,
) {
    WarningPreference(
        // Don't move to strings.xml, no need to translate this warning
        text = "You are using a development build, which may contain bugs and broken features. Use at your own risk!",
        modifier = modifier,
        standalone = true,
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
        iconTint = MaterialTheme.colorScheme.onErrorContainer,
        textColor = MaterialTheme.colorScheme.onErrorContainer,
    )
}

@Composable
fun PreferencesSetDefaultLauncherWarning(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(context)
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .expressiveEntrance(index = 0)
            .expressivePressScale(interactionSource = interactionSource),
        shape = RoundedCornerShape(M3SettingsTokens.CardCornerRadius),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = highContrastBorderStroke(),
    ) {
        PreferenceTemplate(
            modifier = Modifier,
            interactionSource = interactionSource,
            colors = ListItemDefaults.segmentedColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
            onClick = {
                mMSDLPlayerWrapper.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
                Intent(Settings.ACTION_HOME_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .let { context.startActivity(it) }
                (context as? Activity)?.finish()
            },
            title = {
                ProvideDescriptionTextStyle {
                    Text(
                        text = stringResource(id = R.string.set_default_launcher_tip),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            },
            startWidget = {
                M3TonalIconContainer(
                    icon = Icons.Rounded.TipsAndUpdates,
                    emphasized = true,
                )
            },
        )
    }
}

fun openAppInfo(context: Context) {
    val launcherApps = context.getSystemService<LauncherApps>()
    val componentName = ComponentName(context, LawnchairLauncher::class.java)
    launcherApps?.startAppDetailsActivity(componentName, Process.myUserHandle(), null, null)
}
