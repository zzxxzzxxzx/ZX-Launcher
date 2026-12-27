package com.zzxxzzxxzx.zxlauncher.tools

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.navigation.AppWellbeing
import app.lawnchair.ui.preferences.navigation.EdgeSidebarSettings
import app.lawnchair.ui.preferences.navigation.QuickSettingsTiles
import app.lawnchair.ui.preferences.navigation.SmartRoutines
import app.lawnchair.ui.preferences.navigation.WeeklyUsageReport
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.onboarding.ZxOnboardingActivity
import com.zzxxzzxxzx.zxlauncher.palette.QuickCommandPaletteActivity
import com.zzxxzzxxzx.zxlauncher.routines.SmartRoutinesStorage
import com.zzxxzzxxzx.zxlauncher.sidebar.EdgeSidebarStorage
import com.zzxxzzxxzx.zxlauncher.tools.booster.RamBoosterActivity
import com.zzxxzzxxzx.zxlauncher.tools.power.SmartBatterySaverManager
import com.zzxxzzxxzx.zxlauncher.tools.vault.SmartVaultActivity
import com.zzxxzzxxzx.zxlauncher.tools.wellbeing.AppWellbeingStorage
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference

@Composable
fun ZxToolsPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current

    LaunchedEffect(Unit) {
        SmartBatterySaverManager.initialize(context)
        SmartBatterySaverManager.refreshState(context, resyncWidgets = false)
        AppWellbeingStorage.ensureLoaded(context)
        EdgeSidebarStorage.ensureLoaded(context)
        SmartRoutinesStorage.ensureLoaded(context)
    }

    val smartBatterySaverEnabled by SmartBatterySaverManager.enabled.collectAsState()
    val smartBatterySaverActive by SmartBatterySaverManager.isSavingActive.collectAsState()
    val wellbeingState by AppWellbeingStorage.state.collectAsState()
    val sidebarConfig by EdgeSidebarStorage.state.collectAsState()
    val routinesState by SmartRoutinesStorage.state.collectAsState()

    val wellbeingSummary = when {
        wellbeingState.focusModeEnabled -> stringResource(R.string.qs_tile_state_on)
        wellbeingState.dailyLimitsMinutes.values.any { it > 0 } -> {
            val limitedCount = wellbeingState.dailyLimitsMinutes.values.count { it > 0 }
            context.resources.getQuantityString(R.plurals.apps_count, limitedCount, limitedCount)
        }
        else -> stringResource(R.string.zx_wellbeing_description)
    }

    val sidebarSummary = if (sidebarConfig.enabled) {
        if (sidebarConfig.favoritePackages.isNotEmpty()) {
            val favCount = context.resources.getQuantityString(
                R.plurals.apps_count,
                sidebarConfig.favoritePackages.size,
                sidebarConfig.favoritePackages.size,
            )
            "${stringResource(R.string.qs_tile_state_on)} • $favCount"
        } else {
            stringResource(R.string.qs_tile_state_on)
        }
    } else {
        stringResource(R.string.qs_tile_state_off)
    }

    M3SettingsColumnScreen(
        title = stringResource(R.string.zx_tools_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        M3PreferenceGroup(
            heading = stringResource(R.string.zx_tools_wellbeing_section),
        ) {
            M3PreferenceItem(
                title = stringResource(R.string.zx_wellbeing_title),
                summary = wellbeingSummary,
                icon = Icons.Rounded.SelfImprovement,
                emphasizedIcon = wellbeingState.focusModeEnabled,
                onClick = { navController.navigate(AppWellbeing) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(R.string.zx_focus_session_title),
                summary = stringResource(R.string.zx_focus_session_subtitle),
                icon = Icons.Rounded.RocketLaunch,
                onClick = { com.zzxxzzxxzx.zxlauncher.tools.wellbeing.FocusSessionActivity.launch(context) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(R.string.zx_usage_insights_title),
                summary = stringResource(R.string.zx_usage_insights_description),
                icon = Icons.Rounded.BarChart,
                onClick = { navController.navigate(WeeklyUsageReport) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(R.string.zx_routines_title),
                summary = if (routinesState.masterEnabled) {
                    stringResource(R.string.qs_tile_state_on)
                } else {
                    stringResource(R.string.zx_routines_description)
                },
                icon = Icons.Rounded.Schedule,
                emphasizedIcon = routinesState.masterEnabled,
                onClick = { navController.navigate(SmartRoutines) },
            )
        }

        M3PreferenceGroup(
            heading = stringResource(R.string.zx_tools_performance_section),
        ) {
            M3SwitchPreference(
                title = stringResource(R.string.smart_battery_saver_title),
                summary = if (smartBatterySaverEnabled && smartBatterySaverActive) {
                    stringResource(R.string.smart_battery_saver_active_desc)
                } else {
                    stringResource(R.string.smart_battery_saver_description)
                },
                icon = Icons.Rounded.BatterySaver,
                emphasizedIcon = smartBatterySaverEnabled && smartBatterySaverActive,
                checked = smartBatterySaverEnabled,
                onCheckedChange = { enabled ->
                    SmartBatterySaverManager.setEnabled(context, enabled)
                },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(R.string.zx_booster_title),
                summary = stringResource(R.string.zx_booster_description),
                icon = Icons.Rounded.Bolt,
                onClick = { RamBoosterActivity.launch(context) },
            )
        }

        M3PreferenceGroup(
            heading = stringResource(R.string.zx_tools_productivity_section),
        ) {
            M3PreferenceItem(
                title = stringResource(R.string.zx_palette_title),
                summary = stringResource(R.string.zx_palette_description),
                icon = Icons.Rounded.Search,
                emphasizedIcon = true,
                onClick = { QuickCommandPaletteActivity.launch(context) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(R.string.zx_vault_title),
                summary = stringResource(R.string.zx_vault_description),
                icon = Icons.Rounded.Inventory2,
                onClick = { SmartVaultActivity.launch(context) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(R.string.webapp_settings_title),
                summary = stringResource(R.string.webapp_settings_description),
                icon = Icons.Rounded.Language,
                onClick = {
                    SmartVaultActivity.launch(context, initialTab = SmartVaultActivity.TAB_WEB_APPS)
                },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(R.string.zx_sidebar_title),
                summary = sidebarSummary,
                icon = Icons.Rounded.Dock,
                emphasizedIcon = sidebarConfig.enabled,
                onClick = { navController.navigate(EdgeSidebarSettings) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(R.string.qs_tiles_settings_title),
                summary = stringResource(R.string.qs_tiles_settings_description),
                icon = Icons.Rounded.DashboardCustomize,
                onClick = { navController.navigate(QuickSettingsTiles) },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(R.string.zx_onboarding_title),
                summary = stringResource(R.string.zx_onboarding_subtitle),
                icon = Icons.Rounded.RocketLaunch,
                onClick = { ZxOnboardingActivity.launch(context) },
            )
        }
    }
}
