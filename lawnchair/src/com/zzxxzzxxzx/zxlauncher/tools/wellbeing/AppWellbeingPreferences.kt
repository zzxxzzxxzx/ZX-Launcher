package com.zzxxzzxxzx.zxlauncher.tools.wellbeing

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.components.AppItem
import app.lawnchair.ui.preferences.navigation.WeeklyUsageReport
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLazyColumn
import app.lawnchair.ui.preferences.components.layout.PreferenceScaffold
import app.lawnchair.ui.preferences.components.layout.preferenceGroupItems
import app.lawnchair.util.App
import app.lawnchair.util.appComparator
import app.lawnchair.util.appsState
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3CapsuleSearchBar
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3Switch
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppWellbeingPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        AppWellbeingStorage.ensureLoaded(context)
    }

    val wellbeingState by AppWellbeingStorage.state.collectAsState()
    var hasUsagePermission by remember { mutableStateOf(AppUsageStatsHelper.hasUsageStatsPermission(context)) }
    var todayUsageMs by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var editingApp by remember { mutableStateOf<App?>(null) }

    fun refreshUsageStats() {
        val granted = AppUsageStatsHelper.hasUsageStatsPermission(context)
        hasUsagePermission = granted
        if (granted) {
            coroutineScope.launch {
                todayUsageMs = withContext(Dispatchers.IO) {
                    AppUsageStatsHelper.getTodayUsageMapMs(context)
                }
            }
        } else {
            todayUsageMs = emptyMap()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshUsageStats()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val apps by appsState(comparator = appComparator)
    val filteredApps = remember(apps, searchQuery, wellbeingState, todayUsageMs) {
        val base = if (searchQuery.isBlank()) {
            apps
        } else {
            apps.filter {
                it.label.contains(searchQuery, ignoreCase = true) ||
                    it.key.componentName.packageName.contains(searchQuery, ignoreCase = true)
            }
        }
        base.sortedWith(
            compareByDescending<App> {
                val pkg = it.key.componentName.packageName
                (wellbeingState.dailyLimitsMinutes[pkg] ?: 0) > 0 ||
                    pkg in wellbeingState.focusModePackages ||
                    pkg in wellbeingState.mindfulPackages
            }.thenByDescending {
                todayUsageMs[it.key.componentName.packageName] ?: 0L
            }.then(appComparator),
        )
    }

    val listState = rememberLazyListState()

    PreferenceScaffold(
        label = stringResource(R.string.zx_wellbeing_title),
        isExpandedScreen = LocalIsExpandedScreen.current,
        modifier = modifier,
    ) { contentPadding ->
        PreferenceLazyColumn(
            contentPadding = contentPadding,
            state = listState,
        ) {
            item(key = "usage_permission_card") {
                UsagePermissionCard(
                    granted = hasUsagePermission,
                    onGrantClick = { AppUsageStatsHelper.openUsageAccessSettings(context) },
                )
            }

            item(key = "focus_session_entry") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SelfImprovement,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.zx_focus_session_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = stringResource(R.string.zx_focus_session_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { FocusSessionActivity.launch(context) },
                        ) {
                            Text(stringResource(R.string.zx_focus_session_start_short))
                        }
                    }
                }
            }

            item(key = "weekly_report_entry") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.zx_usage_insights_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = stringResource(R.string.zx_usage_insights_description),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { navController.navigate(WeeklyUsageReport) },
                        ) {
                            Text(stringResource(R.string.zx_usage_insights_open_btn))
                        }
                    }
                }
            }

            item(key = "focus_mode_card") {
                FocusModeCard(
                    enabled = wellbeingState.focusModeEnabled,
                    selectedCount = wellbeingState.focusModePackages.size,
                    onToggle = { enabled ->
                        AppWellbeingStorage.setFocusModeEnabled(context, enabled)
                    },
                    onAutoSelectSocialAndGames = {
                        coroutineScope.launch {
                            val detected = withContext(Dispatchers.IO) {
                                AppUsageStatsHelper.detectSocialAndGamePackages(context)
                            }
                            if (detected.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    R.string.zx_wellbeing_focus_auto_select_empty,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                AppWellbeingStorage.addFocusModePackages(context, detected)
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.zx_wellbeing_focus_auto_select_done, detected.size),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                )
            }

            item(key = "mindful_launch_card") {
                MindfulLaunchCard(
                    enabled = wellbeingState.mindfulLaunchEnabled,
                    delaySeconds = wellbeingState.mindfulDelaySeconds,
                    selectedCount = wellbeingState.mindfulPackages.size,
                    onToggle = { enabled ->
                        AppWellbeingStorage.setMindfulLaunchEnabled(context, enabled)
                    },
                    onSelectDelay = { seconds ->
                        AppWellbeingStorage.setMindfulDelaySeconds(context, seconds)
                    },
                    onAutoSelectSocialAndGames = {
                        coroutineScope.launch {
                            val detected = withContext(Dispatchers.IO) {
                                AppUsageStatsHelper.detectSocialAndGamePackages(context)
                            }
                            if (detected.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    R.string.zx_wellbeing_focus_auto_select_empty,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                AppWellbeingStorage.addMindfulPackages(context, detected)
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.zx_wellbeing_focus_auto_select_done, detected.size),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                )
            }

            item(key = "app_search_field") {
                M3CapsuleSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = stringResource(R.string.zx_wellbeing_search_apps_hint),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            preferenceGroupItems(
                items = filteredApps,
                isFirstChild = false,
                heading = { stringResource(R.string.zx_wellbeing_apps_heading) },
                key = { _, app -> app.key.toString() },
            ) { _, app ->
                val pkg = app.key.componentName.packageName
                val usedMin = TimeUnit.MILLISECONDS.toMinutes(todayUsageMs[pkg] ?: 0L).toInt()
                val limitMin = wellbeingState.dailyLimitsMinutes[pkg] ?: 0
                val inFocus = pkg in wellbeingState.focusModePackages
                val inMindful = pkg in wellbeingState.mindfulPackages

                AppItem(
                    app = app,
                    onClick = { editingApp = app },
                    widget = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (limitMin > 0) {
                                        stringResource(R.string.zx_wellbeing_limit_badge, usedMin, limitMin)
                                    } else {
                                        stringResource(R.string.zx_wellbeing_used_today_short, usedMin)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (limitMin > 0 && usedMin >= limitMin) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                                if (inFocus) {
                                    Text(
                                        text = stringResource(R.string.zx_wellbeing_in_focus_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                                if (inMindful) {
                                    Text(
                                        text = stringResource(R.string.zx_mindful_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                            Checkbox(
                                checked = inFocus,
                                onCheckedChange = {
                                    AppWellbeingStorage.toggleFocusModePackage(context, pkg)
                                },
                            )
                        }
                    },
                )
            }
        }
    }

    editingApp?.let { app ->
        val pkg = app.key.componentName.packageName
        val currentLimit = wellbeingState.dailyLimitsMinutes[pkg] ?: 0
        val currentInFocus = pkg in wellbeingState.focusModePackages
        val currentInMindful = pkg in wellbeingState.mindfulPackages
        AppLimitEditorDialog(
            appLabel = app.label,
            currentLimitMinutes = currentLimit,
            inFocusMode = currentInFocus,
            inMindfulLaunch = currentInMindful,
            onSave = { newLimit, newInFocus, newInMindful ->
                AppWellbeingStorage.updateAppWellbeing(
                    context = context,
                    packageName = pkg,
                    limitMinutes = newLimit,
                    inFocusMode = newInFocus,
                    inMindfulLaunch = newInMindful,
                )
                editingApp = null
            },
            onDismiss = { editingApp = null },
        )
    }
}

@Composable
private fun UsagePermissionCard(
    granted: Boolean,
    onGrantClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (granted) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (granted) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
                modifier = Modifier.size(28.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (granted) R.string.zx_wellbeing_permission_granted_title else R.string.zx_wellbeing_permission_missing_title,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (granted) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                )
                Text(
                    text = stringResource(
                        if (granted) R.string.zx_wellbeing_permission_granted_desc else R.string.zx_wellbeing_permission_missing_desc,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (granted) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                )
            }
            if (!granted) {
                Button(onClick = onGrantClick) {
                    Text(stringResource(R.string.zx_wellbeing_grant_permission))
                }
            }
        }
    }
}

@Composable
private fun FocusModeCard(
    enabled: Boolean,
    selectedCount: Int,
    onToggle: (Boolean) -> Unit,
    onAutoSelectSocialAndGames: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                M3TonalIconContainer(
                    icon = Icons.Rounded.DoNotDisturbOn,
                    emphasized = enabled,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.zx_wellbeing_focus_mode_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.zx_wellbeing_focus_mode_summary, selectedCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                M3Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                )
            }

            FilledTonalButton(
                onClick = onAutoSelectSocialAndGames,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(18.dp),
                )
                Text(stringResource(R.string.zx_wellbeing_focus_auto_select))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MindfulLaunchCard(
    enabled: Boolean,
    delaySeconds: Int,
    selectedCount: Int,
    onToggle: (Boolean) -> Unit,
    onSelectDelay: (Int) -> Unit,
    onAutoSelectSocialAndGames: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                M3TonalIconContainer(
                    icon = Icons.Rounded.SelfImprovement,
                    emphasized = enabled,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.zx_mindful_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.zx_mindful_summary, selectedCount, delaySeconds),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                M3Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.zx_mindful_delay_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MindfulLaunchPolicy.ALLOWED_DELAY_SECONDS.forEach { sec ->
                        FilterChip(
                            selected = delaySeconds == sec,
                            onClick = { onSelectDelay(sec) },
                            label = { Text(stringResource(R.string.zx_mindful_delay_seconds, sec)) },
                        )
                    }
                }
            }

            FilledTonalButton(
                onClick = onAutoSelectSocialAndGames,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(18.dp),
                )
                Text(stringResource(R.string.zx_mindful_auto_select))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppLimitEditorDialog(
    appLabel: String,
    currentLimitMinutes: Int,
    inFocusMode: Boolean,
    inMindfulLaunch: Boolean,
    onSave: (limitMinutes: Int, inFocusMode: Boolean, inMindfulLaunch: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val presets = remember { listOf(0, 15, 30, 45, 60, 90, 120) }
    var selectedMinutes by remember(appLabel, currentLimitMinutes, inFocusMode, inMindfulLaunch) {
        mutableStateOf(currentLimitMinutes)
    }
    var selectedFocus by remember(appLabel, currentLimitMinutes, inFocusMode, inMindfulLaunch) {
        mutableStateOf(inFocusMode)
    }
    var selectedMindful by remember(appLabel, currentLimitMinutes, inFocusMode, inMindfulLaunch) {
        mutableStateOf(inMindfulLaunch)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { Icon(Icons.Rounded.HourglassTop, contentDescription = null) },
        title = { Text(text = appLabel) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.zx_wellbeing_select_limit_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { mins ->
                        FilterChip(
                            selected = selectedMinutes == mins,
                            onClick = { selectedMinutes = mins },
                            label = {
                                Text(
                                    if (mins == 0) {
                                        stringResource(R.string.zx_wellbeing_limit_none)
                                    } else {
                                        stringResource(R.string.zx_wellbeing_limit_minutes, mins)
                                    },
                                )
                            },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.zx_wellbeing_include_in_focus),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    M3Switch(
                        checked = selectedFocus,
                        onCheckedChange = { selectedFocus = it },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.zx_mindful_include_in_pause),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    M3Switch(
                        checked = selectedMindful,
                        onCheckedChange = { selectedMindful = it },
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedMinutes, selectedFocus, selectedMindful) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}
