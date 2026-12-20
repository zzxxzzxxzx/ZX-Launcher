package app.lawnchair.ui.preferences.destinations

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.lawnchair.applock.AppLockAuthActivity
import app.lawnchair.applock.AppLockManager
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.components.AppItem
import app.lawnchair.ui.preferences.components.AppItemPlaceholder
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.navigation.AppWellbeing
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLazyColumn
import app.lawnchair.ui.preferences.components.layout.PreferenceScaffold
import app.lawnchair.ui.preferences.components.layout.preferenceGroupItems
import app.lawnchair.util.App
import app.lawnchair.util.appComparator
import app.lawnchair.util.appsState
import com.android.launcher3.R
import com.android.launcher3.notification.NotificationListener
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import java.util.Comparator.comparing

@Composable
fun AppLockPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    var isAuthenticated by rememberSaveable { mutableStateOf(false) }
    var authLaunched by rememberSaveable { mutableStateOf(false) }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isAuthenticated = true
        }
    }

    LaunchedEffect(isAuthenticated) {
        if (!isAuthenticated && !authLaunched) {
            authLaunched = true
            authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
        }
    }

    PreferenceScaffold(
        label = stringResource(id = R.string.app_lock_label),
        isExpandedScreen = LocalIsExpandedScreen.current,
        modifier = modifier,
    ) { paddingValues ->
        if (!isAuthenticated) {
            AppLockGateScreen(
                onRetryUnlock = {
                    authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
                },
                onNavigateBack = {
                    navController.popBackStack()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            )
        } else {
            AppLockContent(
                contentPadding = paddingValues,
            )
        }
    }
}

@Composable
private fun AppLockGateScreen(
    onRetryUnlock: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Text(
                    text = stringResource(id = R.string.app_lock_prompt_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(id = R.string.app_lock_settings_prompt_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onRetryUnlock,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = stringResource(id = R.string.app_lock_retry),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                OutlinedButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(text = stringResource(id = R.string.app_lock_prompt_negative))
                }
            }
        }
    }
}

@Composable
private fun AppLockContent(
    contentPadding: androidx.compose.foundation.layout.PaddingValues,
) {
    val context = LocalContext.current
    val resources = context.resources
    val prefs2 = preferenceManager2()
    val msdlPlayer = MSDLPlayerWrapper.INSTANCE.get(context)

    val lockedAppsAdapter = prefs2.lockedApps.getAdapter()
    val lockedApps by lockedAppsAdapter.state
    val timeoutAdapter = prefs2.appLockTimeoutMs.getAdapter()
    val hideFromSearchAdapter = prefs2.appLockHideFromSearch.getAdapter()
    val hideNotificationsAdapter = prefs2.appLockHideNotifications.getAdapter()
    val hideNotifications by hideNotificationsAdapter.state

    LaunchedEffect(lockedApps, hideNotifications) {
        NotificationListener.requestNotificationsRefresh()
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    val apps by appsState(comparator = lockedAppsComparator(lockedApps))
    val filteredApps = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) {
            apps
        } else {
            apps.filter {
                it.label.contains(searchQuery, ignoreCase = true) ||
                    it.key.componentName.packageName.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val timeoutEntries = remember {
        listOf(
            ListPreferenceEntry(AppLockManager.TIMEOUT_IMMEDIATELY) {
                stringResource(id = R.string.app_lock_timeout_immediately)
            },
            ListPreferenceEntry(AppLockManager.TIMEOUT_1_MIN_MS) {
                stringResource(id = R.string.app_lock_timeout_1_min)
            },
            ListPreferenceEntry(AppLockManager.TIMEOUT_5_MIN_MS) {
                stringResource(id = R.string.app_lock_timeout_5_min)
            },
            ListPreferenceEntry(AppLockManager.TIMEOUT_SCREEN_OFF) {
                stringResource(id = R.string.app_lock_timeout_screen_off)
            },
        )
    }

    val listState = rememberLazyListState()

    Crossfade(targetState = apps.isNotEmpty(), label = "app_lock_apps_crossfade") { loaded ->
        PreferenceLazyColumn(
            contentPadding = contentPadding,
            state = listState,
        ) {
            item(key = "app_lock_header_card") {
                AppLockStatusHeaderCard(
                    lockedCountText = resources.getQuantityString(
                        R.plurals.apps_count,
                        lockedApps.size,
                        lockedApps.size,
                    ),
                )
            }

            item(key = "app_lock_settings_group") {
                PreferenceGroup(heading = stringResource(id = R.string.general_label)) {
                    ListPreference(
                        adapter = timeoutAdapter,
                        entries = timeoutEntries,
                        label = stringResource(id = R.string.app_lock_timeout_label),
                        icon = Icons.Rounded.Timer,
                    )
                    SwitchPreference(
                        adapter = hideFromSearchAdapter,
                        label = stringResource(id = R.string.app_lock_hide_from_search_label),
                        description = stringResource(id = R.string.app_lock_hide_from_search_description),
                        icon = Icons.Rounded.SearchOff,
                    )
                    SwitchPreference(
                        adapter = hideNotificationsAdapter,
                        label = stringResource(id = R.string.app_lock_hide_notifications_label),
                        description = stringResource(id = R.string.app_lock_hide_notifications_description),
                        icon = Icons.Rounded.NotificationsOff,
                    )
                    val navController = LocalNavController.current
                    ClickablePreference(
                        label = stringResource(id = R.string.zx_wellbeing_title),
                        subtitle = stringResource(id = R.string.zx_wellbeing_description),
                        icon = Icons.Rounded.Schedule,
                        onClick = { navController.navigate(AppWellbeing) },
                    )
                }
            }

            item(key = "app_lock_search_and_actions") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        placeholder = { Text(text = stringResource(id = R.string.app_lock_search_apps)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = stringResource(id = R.string.search_input_action_clear_results),
                                    )
                                }
                            }
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(id = R.string.app_lock_locked_apps_label),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                        Row {
                            TextButton(
                                enabled = filteredApps.isNotEmpty(),
                                onClick = {
                                    msdlPlayer.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
                                    val newSet = lockedApps.toMutableSet()
                                    filteredApps.forEach { newSet.add(it.key.componentName.packageName) }
                                    lockedAppsAdapter.onChange(newSet)
                                },
                            ) {
                                Text(
                                    text = stringResource(id = R.string.app_lock_select_all),
                                )
                            }
                            TextButton(
                                enabled = filteredApps.isNotEmpty() && lockedApps.isNotEmpty(),
                                onClick = {
                                    msdlPlayer.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
                                    if (searchQuery.isBlank()) {
                                        lockedAppsAdapter.onChange(emptySet())
                                    } else {
                                        val visiblePackages = filteredApps.mapTo(mutableSetOf()) {
                                            it.key.componentName.packageName
                                        }
                                        lockedAppsAdapter.onChange(lockedApps - visiblePackages)
                                    }
                                },
                            ) {
                                Text(
                                    text = stringResource(id = R.string.app_lock_deselect_all),
                                )
                            }
                        }
                    }
                }
            }

            if (loaded) {
                preferenceGroupItems(
                    items = filteredApps,
                    isFirstChild = true,
                    key = { _, app -> app.key.toString() },
                ) { _, app ->
                    val packageName = app.key.componentName.packageName
                    val isLocked = lockedApps.contains(packageName)
                    AppItem(
                        app = app,
                        onClick = {
                            msdlPlayer.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
                            val newSet = lockedApps.toMutableSet()
                            if (isLocked) {
                                newSet.remove(packageName)
                            } else {
                                newSet.add(packageName)
                            }
                            lockedAppsAdapter.onChange(newSet)
                        },
                    ) {
                        Checkbox(
                            checked = isLocked,
                            onCheckedChange = null,
                        )
                    }
                }
            } else {
                preferenceGroupItems(
                    count = 12,
                    isFirstChild = true,
                ) {
                    AppItemPlaceholder {
                        Spacer(Modifier.width(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AppLockStatusHeaderCard(
    lockedCountText: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.app_lock_label),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(id = R.string.app_lock_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = lockedCountText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun lockedAppsComparator(lockedApps: Set<String>): Comparator<App> = remember(lockedApps) {
    comparing<App, Int> {
        if (lockedApps.contains(it.key.componentName.packageName)) 0 else 1
    }.then(appComparator)
}
