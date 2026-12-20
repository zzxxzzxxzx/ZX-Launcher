package app.lawnchair.ui.preferences.destinations

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.allapps.tabs.DrawerTab
import app.lawnchair.allapps.tabs.DrawerTabPosition
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.components.AppItem
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.components.layout.PreferenceLazyColumn
import app.lawnchair.ui.preferences.components.layout.PreferenceScaffold
import app.lawnchair.ui.preferences.components.layout.preferenceGroupItems
import app.lawnchair.ui.preferences.navigation.AppDrawerTabApps
import app.lawnchair.util.appsState
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import com.zzxxzzxxzx.zxlauncher.tabs.AppDrawerAutoCategorizer
import com.zzxxzzxxzx.zxlauncher.tabs.CustomTabLifecycleManager
import com.zzxxzzxxzx.zxlauncher.tabs.DrawerTabNewAppBehavior
import com.zzxxzzxxzx.zxlauncher.tabs.UncategorizedAppItem
import com.zzxxzzxxzx.zxlauncher.tabs.UncategorizedAppsCard
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3Option
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SegmentedSelector
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.webapps.WebAppRepository
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun AppDrawerTabsPreferences(
    modifier: Modifier = Modifier,
) {
    val prefs2 = preferenceManager2()
    val navController = LocalNavController.current
    val context = LocalContext.current
    val resources = context.resources
    val scope = rememberCoroutineScope()

    val enabledAdapter = prefs2.appDrawerTabsEnabled.getAdapter()
    val tabsAdapter = prefs2.appDrawerTabs.getAdapter()
    val positionAdapter = prefs2.appDrawerTabPosition.getAdapter()
    val newAppBehaviorAdapter = prefs2.appDrawerNewAppBehavior.getAdapter()
    val skippedAdapter = prefs2.appDrawerSkippedUncategorizedApps.getAdapter()

    val hiddenSpaceConfig by HiddenSpaceStorage.state.collectAsState()
    var uncategorizedApps by remember { mutableStateOf<List<UncategorizedAppItem>>(emptyList()) }

    var showAddDialog by remember { mutableStateOf(false) }
    var showAutoCategorizeDialog by remember { mutableStateOf(false) }
    var isAutoCategorizing by remember { mutableStateOf(false) }
    var renamingTab by remember { mutableStateOf<DrawerTab?>(null) }

    LaunchedEffect(Unit) {
        HiddenSpaceStorage.ensureLoaded(context)
        CustomTabLifecycleManager.reconcile(
            context = context,
            applyAutoAssignForNewApps = true,
            force = true,
        )
    }

    val currentTabs = tabsAdapter.state.value
    val currentSkipped = skippedAdapter.state.value
    LaunchedEffect(currentTabs, currentSkipped, hiddenSpaceConfig) {
        uncategorizedApps = CustomTabLifecycleManager.loadUncategorizedApps(
            context = context,
            tabs = currentTabs,
            skippedPackages = currentSkipped,
        )
    }

    M3SettingsColumnScreen(
        title = stringResource(R.string.app_drawer_tabs_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        UncategorizedAppsCard(
            apps = uncategorizedApps,
            tabs = currentTabs,
            onAssignToTab = { pkg, tabId ->
                scope.launch {
                    CustomTabLifecycleManager.assignAppToTab(
                        context = context,
                        packageName = pkg,
                        targetTabId = tabId,
                    )
                }
            },
            onSkipApp = { pkg ->
                scope.launch {
                    CustomTabLifecycleManager.skipUncategorizedApp(
                        context = context,
                        packageName = pkg,
                    )
                }
            },
        )

        M3PreferenceGroup {
            M3SwitchPreference(
                title = stringResource(R.string.app_drawer_tabs_enable_label),
                summary = stringResource(R.string.app_drawer_tabs_enable_description),
                adapter = enabledAdapter,
                icon = Icons.Rounded.Tab,
            )
            M3GroupDivider()
            M3SegmentedSelector(
                title = stringResource(R.string.app_drawer_tabs_position_label),
                options = listOf(
                    M3Option(DrawerTabPosition.TOP, stringResource(R.string.app_drawer_tabs_position_top)),
                    M3Option(DrawerTabPosition.BOTTOM, stringResource(R.string.app_drawer_tabs_position_bottom)),
                ),
                selected = positionAdapter.state.value,
                onSelect = { positionAdapter.onChange(it) },
            )
            M3GroupDivider()
            val selectedBehavior = newAppBehaviorAdapter.state.value
            val behaviorSummary = when (selectedBehavior) {
                DrawerTabNewAppBehavior.AUTO_ASSIGN ->
                    stringResource(R.string.app_drawer_tabs_new_app_auto_assign_desc)
                DrawerTabNewAppBehavior.UNCATEGORIZED_QUEUE ->
                    stringResource(R.string.app_drawer_tabs_new_app_queue_desc)
            }
            M3PreferenceItem(
                title = stringResource(R.string.app_drawer_tabs_new_app_handling_title),
                summary = behaviorSummary,
                icon = Icons.Rounded.AutoAwesome,
            )
            M3SegmentedSelector(
                options = listOf(
                    M3Option(
                        value = DrawerTabNewAppBehavior.UNCATEGORIZED_QUEUE,
                        label = stringResource(R.string.app_drawer_tabs_new_app_queue),
                        icon = Icons.Rounded.Inbox,
                    ),
                    M3Option(
                        value = DrawerTabNewAppBehavior.AUTO_ASSIGN,
                        label = stringResource(R.string.app_drawer_tabs_new_app_auto_assign),
                        icon = Icons.Rounded.AutoAwesome,
                    ),
                ),
                selected = selectedBehavior,
                onSelect = { newAppBehaviorAdapter.onChange(it) },
            )
            if (currentSkipped.isNotEmpty()) {
                M3GroupDivider()
                M3PreferenceItem(
                    title = stringResource(R.string.app_drawer_tabs_reset_skipped_title),
                    summary = stringResource(R.string.app_drawer_tabs_reset_skipped_desc, currentSkipped.size),
                    icon = Icons.Rounded.Restore,
                    onClick = {
                        scope.launch {
                            CustomTabLifecycleManager.resetSkippedApps(context)
                        }
                    },
                )
            }
        }

        M3PreferenceGroup(heading = stringResource(R.string.app_drawer_tabs_label)) {
            M3PreferenceItem(
                title = stringResource(R.string.app_drawer_tabs_all),
                summary = stringResource(R.string.app_drawer_tabs_all_pinned_desc),
                icon = Icons.Rounded.Apps,
                emphasizedIcon = true,
                trailingContent = {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.app_drawer_tabs_all_pinned_desc),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp),
                    )
                },
            )

            val view = LocalView.current
            val tabs = tabsAdapter.state.value
            val moveTab: (Int, Int) -> Unit = { fromIndex, toIndex ->
                val current = tabsAdapter.state.value
                if (fromIndex in current.indices && toIndex in current.indices && fromIndex != toIndex) {
                    ZXHaptics.clockTick(view)
                    val reordered = current.toMutableList()
                    val moved = reordered.removeAt(fromIndex)
                    reordered.add(toIndex, moved)
                    tabsAdapter.onChange(reordered)
                }
            }

            if (tabs.isEmpty()) {
                M3GroupDivider()
                Text(
                    text = stringResource(R.string.app_drawer_tabs_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tabs.forEachIndexed { index, tab ->
                        key(tab.id) {
                        Card(
                            onClick = { navController.navigate(AppDrawerTabApps(tab.id)) },
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                M3TonalIconContainer(
                                    icon = Icons.Rounded.Tab,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = resources.getQuantityString(
                                            R.plurals.apps_count,
                                            tab.packageNames.size,
                                            tab.packageNames.size,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { moveTab(index, index - 1) },
                                    enabled = index > 0,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = stringResource(R.string.app_drawer_tabs_move_up),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { moveTab(index, index + 1) },
                                    enabled = index < tabs.lastIndex,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.app_drawer_tabs_move_down),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { renamingTab = tab },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.app_drawer_tabs_rename),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        ZXHaptics.contextClick(view)
                                        tabsAdapter.onChange(tabs.filterNot { it.id == tab.id })
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.app_drawer_tabs_delete),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        }
                    }
                }
            }

            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.app_drawer_tabs_add))
            }

            FilledTonalButton(
                onClick = { showAutoCategorizeDialog = true },
                enabled = !isAutoCategorizing,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                shape = CircleShape,
            ) {
                if (isAutoCategorizing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.app_drawer_tabs_auto_categorize))
            }
        }
    }

    if (showAutoCategorizeDialog) {
        AlertDialog(
            onDismissRequest = { showAutoCategorizeDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(text = stringResource(R.string.app_drawer_tabs_auto_categorize_confirm_title)) },
            text = { Text(text = stringResource(R.string.app_drawer_tabs_auto_categorize_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAutoCategorizeDialog = false
                        isAutoCategorizing = true
                        scope.launch {
                            try {
                                val result = AppDrawerAutoCategorizer.categorizeInstalledApps(context)
                                tabsAdapter.onChange(result.tabs)
                                if (result.tabs.isNotEmpty() && !enabledAdapter.state.value) {
                                    enabledAdapter.onChange(true)
                                }
                                Toast.makeText(
                                    context,
                                    context.getString(
                                        R.string.app_drawer_tabs_auto_categorize_success,
                                        result.tabs.size,
                                        result.categorizedAppCount,
                                    ),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (_: Throwable) {
                                Toast.makeText(
                                    context,
                                    R.string.lawnchair_action_failed,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } finally {
                                isAutoCategorizing = false
                            }
                        }
                    },
                ) {
                    Text(text = stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoCategorizeDialog = false }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showAddDialog) {
        TabNameDialog(
            title = stringResource(R.string.app_drawer_tabs_add),
            initialName = "",
            onDismiss = { showAddDialog = false },
            onConfirm = { name ->
                val newTab = DrawerTab(
                    id = UUID.randomUUID().toString(),
                    title = name.trim(),
                )
                tabsAdapter.onChange(tabsAdapter.state.value + newTab)
                if (!enabledAdapter.state.value) {
                    enabledAdapter.onChange(true)
                }
                showAddDialog = false
            },
        )
    }

    renamingTab?.let { target ->
        TabNameDialog(
            title = stringResource(R.string.app_drawer_tabs_rename),
            initialName = target.title,
            onDismiss = { renamingTab = null },
            onConfirm = { newName ->
                val updated = tabsAdapter.state.value.map {
                    if (it.id == target.id) it.copy(title = newName.trim()) else it
                }
                tabsAdapter.onChange(updated)
                renamingTab = null
            },
        )
    }
}

@Composable
private fun TabNameDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(text = title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.app_drawer_tabs_name_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank(),
            ) {
                Text(text = stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
fun SelectAppsForDrawerTab(
    tabId: String,
    modifier: Modifier = Modifier,
) {
    val prefs2 = preferenceManager2()
    val context = LocalContext.current
    val tabsAdapter = prefs2.appDrawerTabs.getAdapter()
    val skippedAdapter = prefs2.appDrawerSkippedUncategorizedApps.getAdapter()
    val tabs = tabsAdapter.state.value
    val tab = tabs.firstOrNull { it.id == tabId }

    LaunchedEffect(Unit) {
        WebAppRepository.ensureLoaded(context)
    }
    val allWebApps by WebAppRepository.shortcuts.collectAsState()

    val apps by appsState()
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val selectedPackages = tab?.packageNames ?: emptySet()
    val filteredWebApps = remember(allWebApps, searchQuery) {
        if (searchQuery.isBlank()) {
            allWebApps
        } else {
            allWebApps.filter {
                it.label.contains(searchQuery, ignoreCase = true) ||
                    it.url.contains(searchQuery, ignoreCase = true)
            }
        }
    }
    val filteredApps = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) {
            apps
        } else {
            apps.filter { it.label.contains(searchQuery, ignoreCase = true) }
        }
    }

    val togglePackage: (String) -> Unit = { pkg ->
        if (tab != null) {
            val adding = pkg !in selectedPackages
            val updatedSet = if (adding) {
                selectedPackages + pkg
            } else {
                selectedPackages - pkg
            }
            val updatedTabs = tabs.map {
                if (it.id == tabId) it.copy(packageNames = updatedSet) else it
            }
            tabsAdapter.onChange(updatedTabs)
            if (adding && pkg in skippedAdapter.state.value) {
                skippedAdapter.onChange(skippedAdapter.state.value - pkg)
            }
        }
    }

    PreferenceScaffold(
        label = tab?.let { stringResource(R.string.app_drawer_tabs_select_apps, it.title) }
            ?: stringResource(R.string.app_drawer_tabs_label),
        backArrowVisible = true,
        isExpandedScreen = LocalIsExpandedScreen.current,
        modifier = modifier,
    ) { paddingValues ->
        PreferenceLazyColumn(contentPadding = paddingValues) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                            )
                        },
                        placeholder = {
                            Text(stringResource(R.string.app_lock_search_apps))
                        },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                if (tab != null) {
                                    val allPkgs = filteredApps.map { it.key.componentName.packageName }.toSet()
                                    val updatedTabs = tabs.map {
                                        if (it.id == tabId) it.copy(packageNames = selectedPackages + allPkgs) else it
                                    }
                                    tabsAdapter.onChange(updatedTabs)
                                    filteredWebApps.forEach { webApp ->
                                        if (tab.id !in webApp.drawerTabIds) {
                                            WebAppRepository.setTabMembership(
                                                context = context,
                                                shortcutId = webApp.id,
                                                tabId = tab.id,
                                                included = true,
                                            )
                                        }
                                    }
                                }
                            },
                        ) {
                            Text(stringResource(R.string.app_lock_select_all))
                        }
                        TextButton(
                            onClick = {
                                if (tab != null) {
                                    val filteredPkgs = filteredApps.map { it.key.componentName.packageName }.toSet()
                                    val updatedTabs = tabs.map {
                                        if (it.id == tabId) it.copy(packageNames = selectedPackages - filteredPkgs) else it
                                    }
                                    tabsAdapter.onChange(updatedTabs)
                                    filteredWebApps.forEach { webApp ->
                                        if (tab.id in webApp.drawerTabIds) {
                                            WebAppRepository.setTabMembership(
                                                context = context,
                                                shortcutId = webApp.id,
                                                tabId = tab.id,
                                                included = false,
                                            )
                                        }
                                    }
                                }
                            },
                        ) {
                            Text(stringResource(R.string.app_lock_deselect_all))
                        }
                    }
                }
            }

            if (filteredWebApps.isNotEmpty() && tab != null) {
                preferenceGroupItems(
                    items = filteredWebApps,
                    isFirstChild = true,
                    heading = { stringResource(R.string.webapp_drawer_strip_title) },
                    key = { _, webApp -> "webapp_${webApp.id}" },
                ) { _, webApp ->
                    val checked = tab.id in webApp.drawerTabIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClickablePreference(
                            label = webApp.label,
                            subtitle = webApp.url,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                WebAppRepository.setTabMembership(
                                    context = context,
                                    shortcutId = webApp.id,
                                    tabId = tab.id,
                                    included = !checked,
                                )
                            },
                        )
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { next ->
                                WebAppRepository.setTabMembership(
                                    context = context,
                                    shortcutId = webApp.id,
                                    tabId = tab.id,
                                    included = next,
                                )
                            },
                        )
                    }
                }
            }

            preferenceGroupItems(
                items = filteredApps,
                isFirstChild = filteredWebApps.isEmpty(),
                key = { _, app -> app.key.toString() },
            ) { _, app ->
                val pkg = app.key.componentName.packageName
                val checked = pkg in selectedPackages
                AppItem(
                    app = app,
                    onClick = { togglePackage(pkg) },
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = null,
                    )
                }
            }
        }
    }
}
