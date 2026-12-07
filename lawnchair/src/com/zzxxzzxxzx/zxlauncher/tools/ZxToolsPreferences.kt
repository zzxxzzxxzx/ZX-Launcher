package com.zzxxzzxxzx.zxlauncher.tools

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.AppWellbeing
import app.lawnchair.ui.preferences.navigation.EdgeSidebarSettings
import app.lawnchair.ui.preferences.navigation.Gestures
import app.lawnchair.ui.preferences.navigation.HiddenSpaceSettings
import app.lawnchair.ui.preferences.navigation.MediaNotifySettings
import app.lawnchair.ui.preferences.navigation.WeeklyUsageReport
import app.lawnchair.ui.preferences.navigation.ZxEffects
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.booster.RamBoosterActivity
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultActivity

@Composable
fun ZxToolsPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current

    PreferenceLayout(
        label = stringResource(R.string.zx_tools_label),
        isExpandedScreen = LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup(
            heading = stringResource(R.string.zx_tools_wellbeing_section),
        ) {
            ClickablePreference(
                label = stringResource(R.string.zx_wellbeing_title),
                subtitle = stringResource(R.string.zx_wellbeing_description),
                onClick = { navController.navigate(AppWellbeing) },
            )
            ClickablePreference(
                label = stringResource(R.string.zx_usage_insights_title),
                subtitle = stringResource(R.string.zx_usage_insights_description),
                onClick = { navController.navigate(WeeklyUsageReport) },
            )
            ClickablePreference(
                label = stringResource(R.string.zx_media_notify_title),
                subtitle = stringResource(R.string.zx_media_notify_description),
                onClick = { navController.navigate(MediaNotifySettings) },
            )
            ClickablePreference(
                label = stringResource(R.string.zx_hidden_space_title),
                subtitle = stringResource(R.string.zx_hidden_space_description),
                onClick = { navController.navigate(HiddenSpaceSettings) },
            )
        }

        PreferenceGroup(
            heading = stringResource(R.string.zx_tools_performance_section),
        ) {
            ClickablePreference(
                label = stringResource(R.string.zx_booster_title),
                subtitle = stringResource(R.string.zx_booster_description),
                onClick = { RamBoosterActivity.launch(context) },
            )
        }

        PreferenceGroup(
            heading = stringResource(R.string.zx_tools_productivity_section),
        ) {
            ClickablePreference(
                label = stringResource(R.string.zx_vault_title),
                subtitle = stringResource(R.string.zx_vault_description),
                onClick = { SmartVaultActivity.launch(context) },
            )
            ClickablePreference(
                label = stringResource(R.string.zx_sidebar_title),
                subtitle = stringResource(R.string.zx_sidebar_description),
                onClick = { navController.navigate(EdgeSidebarSettings) },
            )
            ClickablePreference(
                label = stringResource(R.string.zx_tools_configure_gestures),
                subtitle = stringResource(R.string.zx_tools_configure_gestures_desc),
                onClick = { navController.navigate(Gestures) },
            )
        }

        PreferenceGroup(
            heading = stringResource(R.string.zx_effects_section),
        ) {
            ClickablePreference(
                label = stringResource(R.string.zx_effects_title),
                subtitle = stringResource(R.string.zx_effects_description),
                onClick = { navController.navigate(ZxEffects) },
            )
        }
    }
}
