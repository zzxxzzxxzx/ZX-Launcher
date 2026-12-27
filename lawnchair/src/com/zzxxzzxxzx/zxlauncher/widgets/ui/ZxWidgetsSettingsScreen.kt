package com.zzxxzzxxzx.zxlauncher.widgets.ui

import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3FilterChipSelector
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3Option
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetRefreshInterval
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetSurfaceStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ZxWidgetsSettingsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val intervalFlow = remember(context) {
        ZxWidgetPreferences.observeGlobalRefreshInterval(context)
    }
    val styleFlow = remember(context) {
        ZxWidgetPreferences.observeGlobalSurfaceStyle(context)
    }
    val searchPillPaletteFlow = remember(context) {
        ZxWidgetPreferences.observeSearchPillOpensPalette(context)
    }
    val selectedInterval by intervalFlow.collectAsState(initial = WidgetRefreshInterval.DEFAULT)
    val selectedStyle by styleFlow.collectAsState(initial = ZxWidgetSurfaceStyle.DEFAULT)
    val searchPillOpensPalette by searchPillPaletteFlow.collectAsState(initial = false)

    M3SettingsColumnScreen(
        title = stringResource(id = R.string.zx_widgets_settings_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        M3PreferenceGroup(
            heading = stringResource(id = R.string.zx_widget_style_global_title),
            description = stringResource(id = R.string.zx_widget_style_desc),
        ) {
            M3FilterChipSelector(
                options = ZxWidgetSurfaceStyle.entries.map { style ->
                    M3Option(
                        value = style,
                        label = stringResource(id = style.labelRes),
                    )
                },
                selected = selectedStyle,
                summary = stringResource(id = selectedStyle.labelRes),
                onSelect = { style ->
                    scope.launch {
                        ZxWidgetPreferences.setGlobalSurfaceStyle(context, style)
                        withContext(Dispatchers.IO) {
                            WidgetUpdateScheduler.refreshAllWidgetsSuspend(context, onlyAutoEligible = false)
                        }
                    }
                },
            )
        }

        M3PreferenceGroup(
            heading = stringResource(id = R.string.zx_widget_refresh_interval_title),
            description = stringResource(id = R.string.zx_widget_refresh_interval_global_desc),
        ) {
            M3FilterChipSelector(
                options = WidgetRefreshInterval.entries.map { option ->
                    M3Option(
                        value = option,
                        label = stringResource(id = option.labelRes),
                    )
                },
                selected = selectedInterval,
                summary = stringResource(id = selectedInterval.descriptionRes),
                onSelect = { option ->
                    scope.launch {
                        ZxWidgetPreferences.setGlobalRefreshInterval(context, option)
                        WidgetUpdateScheduler.sync(context)
                    }
                },
            )
        }

        M3PreferenceGroup(heading = stringResource(id = R.string.zx_widgets_settings_actions_heading)) {
            M3SwitchPreference(
                title = stringResource(id = R.string.zx_widget_search_pill_palette_title),
                summary = stringResource(id = R.string.zx_widget_search_pill_palette_desc),
                icon = Icons.Rounded.Search,
                emphasizedIcon = searchPillOpensPalette,
                checked = searchPillOpensPalette,
                onCheckedChange = { enabled ->
                    scope.launch {
                        ZxWidgetPreferences.setSearchPillOpensPalette(context, enabled)
                        withContext(Dispatchers.IO) {
                            WidgetUpdateScheduler.refreshAllWidgetsSuspend(context, onlyAutoEligible = false)
                        }
                    }
                },
            )
            M3GroupDivider(insetStart = 72.dp)
            M3PreferenceItem(
                title = stringResource(id = R.string.zx_widget_refresh_all_now),
                summary = stringResource(id = R.string.zx_widget_refresh_all_now_desc),
                icon = Icons.Rounded.Refresh,
                emphasizedIcon = true,
                onClick = {
                    scope.launch {
                        WidgetUpdateScheduler.sync(context)
                        withContext(Dispatchers.IO) {
                            WidgetUpdateScheduler.refreshAllWidgetsSuspend(context, onlyAutoEligible = false)
                        }
                        Toast.makeText(
                            context,
                            R.string.zx_widget_refreshed_toast,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
        }
    }
}
