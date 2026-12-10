package com.zzxxzzxxzx.zxlauncher.widgets.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetRefreshInterval
import com.zzxxzzxxzx.zxlauncher.widgets.core.WidgetUpdateScheduler
import com.zzxxzzxxzx.zxlauncher.widgets.core.ZxWidgetPreferences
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
    val selectedInterval by intervalFlow.collectAsState(initial = WidgetRefreshInterval.DEFAULT)

    PreferenceLayout(
        label = stringResource(id = R.string.zx_widgets_settings_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup(
            heading = stringResource(id = R.string.zx_widget_refresh_interval_title),
            description = stringResource(id = R.string.zx_widget_refresh_interval_global_desc),
        ) {
            WidgetRefreshInterval.entries.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = selectedInterval == option,
                            role = Role.RadioButton,
                            onClick = {
                                scope.launch {
                                    ZxWidgetPreferences.setGlobalRefreshInterval(context, option)
                                    WidgetUpdateScheduler.sync(context)
                                }
                            },
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = selectedInterval == option,
                        onClick = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = option.labelRes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(id = option.descriptionRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        PreferenceGroup(heading = stringResource(id = R.string.zx_widgets_settings_actions_heading)) {
            ClickablePreference(
                label = stringResource(id = R.string.zx_widget_refresh_all_now),
                subtitle = stringResource(id = R.string.zx_widget_refresh_all_now_desc),
                onClick = {
                    scope.launch {
                        WidgetUpdateScheduler.sync(context)
                        withContext(Dispatchers.IO) {
                            WidgetUpdateScheduler.refreshAllWidgets(context, onlyAutoEligible = false)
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
