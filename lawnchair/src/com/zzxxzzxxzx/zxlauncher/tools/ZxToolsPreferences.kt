package com.zzxxzzxxzx.zxlauncher.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.AppWellbeing
import app.lawnchair.ui.preferences.navigation.EdgeSidebarSettings
import app.lawnchair.ui.preferences.navigation.WeeklyUsageReport
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.tools.booster.RamBoosterActivity
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultActivity
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics

@Composable
fun ZxToolsPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val navController = LocalNavController.current

    LaunchedEffect(Unit) {
        SmartBatterySaverManager.initialize(context)
        SmartBatterySaverManager.refreshState(context, resyncWidgets = false)
    }

    val smartBatterySaverEnabled by SmartBatterySaverManager.enabled.collectAsState()
    val smartBatterySaverActive by SmartBatterySaverManager.isSavingActive.collectAsState()

    PreferenceLayout(
        label = stringResource(R.string.zx_tools_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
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
        }

        PreferenceGroup(
            heading = stringResource(R.string.zx_tools_performance_section),
        ) {
            SwitchPreference(
                checked = smartBatterySaverEnabled,
                onCheckedChange = { enabled ->
                    SmartBatterySaverManager.setEnabled(context, enabled)
                    ZXHaptics.contextClick(view)
                },
                label = stringResource(R.string.smart_battery_saver_title),
                description = if (smartBatterySaverEnabled && smartBatterySaverActive) {
                    stringResource(R.string.smart_battery_saver_active_desc)
                } else {
                    stringResource(R.string.smart_battery_saver_description)
                },
            )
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
                label = stringResource(R.string.webapp_settings_title),
                subtitle = stringResource(R.string.webapp_settings_description),
                onClick = {
                    SmartVaultActivity.launch(context, initialTab = SmartVaultActivity.TAB_WEB_APPS)
                },
            )
            ClickablePreference(
                label = stringResource(R.string.zx_sidebar_title),
                subtitle = stringResource(R.string.zx_sidebar_description),
                onClick = { navController.navigate(EdgeSidebarSettings) },
            )
        }
    }
}
