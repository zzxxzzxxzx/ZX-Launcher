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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Search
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
                (wellbeingState.dailyLimitsMinutes[pkg] ?: 0) > 0 || pkg in wellbeingState.focusModePackages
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

            item(key = "weekly_report_entry") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                    shape = RoundedCornerShape(18.dp),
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
                                val merged = wellbeingState.focusModePackages + detected
                                AppWellbeingStorage.setFocusModePackages(context, merged)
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text(stringResource(R.string.zx_wellbeing_search_apps_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = null)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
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
        AppLimitEditorDialog(
            appLabel = app.label,
            currentLimitMinutes = currentLimit,
            inFocusMode = currentInFocus,
            onSave = { newLimit, newInFocus ->
                AppWellbeingStorage.setDailyLimitMinutes(context, pkg, newLimit)
                val nextFocus = wellbeingState.focusModePackages.toMutableSet()
                if (newInFocus) nextFocus.add(pkg) else nextFocus.remove(pkg)
                AppWellbeingStorage.setFocusModePackages(context, nextFocus)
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
        shape = RoundedCornerShape(20.dp),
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
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DoNotDisturbOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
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
                Switch(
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
private fun AppLimitEditorDialog(
    appLabel: String,
    currentLimitMinutes: Int,
    inFocusMode: Boolean,
    onSave: (limitMinutes: Int, inFocusMode: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val presets = remember { listOf(0, 15, 30, 45, 60, 90, 120) }
    var selectedMinutes by remember { mutableStateOf(currentLimitMinutes) }
    var selectedFocus by remember { mutableStateOf(inFocusMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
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
                    Switch(
                        checked = selectedFocus,
                        onCheckedChange = { selectedFocus = it },
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedMinutes, selectedFocus) }) {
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
