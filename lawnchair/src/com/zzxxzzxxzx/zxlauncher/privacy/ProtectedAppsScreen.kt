package com.zzxxzzxxzx.zxlauncher.privacy

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.lawnchair.applock.AppLockAuthActivity
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.navigation.AppLock
import app.lawnchair.ui.preferences.navigation.HiddenSpaceSettings
import app.lawnchair.ui.preferences.navigation.NotificationVault
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.media_notify.MediaNotifyStorage
import com.zzxxzzxxzx.zxlauncher.media_notify.ZXNotificationService
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.highContrastBorderStroke
import com.zzxxzzxxzx.zxlauncher.ui.cache.rememberCachedAppIcon
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3CapsuleSearchBar
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3ExpressiveCard
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class ProtectedAppsFilter {
    ALL,
    LOCKED,
    HIDDEN,
    NOTIF_HIDDEN,
}

/**
 * LineageOS-inspired unified Protected Apps hub combining:
 * 1. Require Authentication (Biometric App Lock)
 * 2. Hide from Drawer & Search (Hidden Space)
 * 3. Hide & Archive Notifications (Notification Vault)
 *
 * Protected behind Biometric / Device Credential gate before access.
 */
@Keep
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProtectedAppsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val navController = LocalNavController.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val prefs2 = preferenceManager2()
    val lockedAppsAdapter = prefs2.lockedApps.getAdapter()
    val lockedApps = lockedAppsAdapter.state.value

    LaunchedEffect(Unit) {
        HiddenSpaceStorage.ensureLoaded(context)
        MediaNotifyStorage.ensureLoaded(context)
    }

    val hiddenConfig by HiddenSpaceStorage.state.collectAsState()
    val mediaNotifyState by MediaNotifyStorage.state.collectAsState()
    val hiddenPackages = hiddenConfig.hiddenPackages
    val archivedNotifPackages = mediaNotifyState.settings.protectedNotificationPackages

    var isUnlocked by rememberSaveable { mutableStateOf(false) }
    var promptLaunched by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf(ProtectedAppsFilter.ALL) }
    var selectedAppForSheet by remember { mutableStateOf<InstalledAppItem?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var hasNotificationAccess by remember {
        mutableStateOf(ZXNotificationService.isNotificationAccessGranted(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationAccess = ZXNotificationService.isNotificationAccessGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            ZXHaptics.confirm(view)
            isUnlocked = true
        } else {
            ZXHaptics.reject(view)
        }
    }

    LaunchedEffect(isUnlocked) {
        if (!isUnlocked && !promptLaunched) {
            promptLaunched = true
            authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
        }
    }

    val installedApps by produceState<List<InstalledAppItem>?>(initialValue = null, isUnlocked) {
        if (isUnlocked) {
            value = withContext(Dispatchers.IO) {
                HiddenSpaceStorage.loadLaunchableApps(context)
            }
        }
    }

    M3SettingsColumnScreen(
        title = stringResource(R.string.protected_apps_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        AnimatedContent(
            targetState = isUnlocked,
            transitionSpec = {
                (scaleIn(
                    initialScale = 0.94f,
                    animationSpec = ZXMotionSpecs.spatialSpec(expressiveEnabled),
                ) + fadeIn(
                    animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
                )) togetherWith fadeOut(
                    animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
                )
            },
            label = "protected_apps_unlock_transition",
        ) { unlocked ->
            if (!unlocked) {
                M3ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        M3TonalIconContainer(
                            icon = Icons.Rounded.Shield,
                            emphasized = true,
                            size = 56.dp,
                        )
                        Text(
                            text = stringResource(R.string.protected_apps_locked_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.protected_apps_locked_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FilledTonalButton(
                            onClick = {
                                ZXHaptics.contextClick(view)
                                authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
                            },
                            shape = CircleShape,
                        ) {
                            Text(stringResource(R.string.protected_apps_unlock_btn))
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Quick Access shortcuts to Notification Vault, Secret Code & Decoy Mode, and App Lock
                    M3PreferenceGroup(heading = stringResource(R.string.protected_apps_quick_access_section)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ProtectedQuickActionCard(
                                icon = Icons.Rounded.NotificationsOff,
                                title = stringResource(R.string.zx_notif_vault_title),
                                subtitle = stringResource(
                                    R.string.zx_notif_vault_count_summary,
                                    mediaNotifyState.entries.size,
                                ),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    ZXHaptics.clockTick(view)
                                    navController.navigate(NotificationVault)
                                },
                            )
                            ProtectedQuickActionCard(
                                icon = Icons.Rounded.Key,
                                title = stringResource(R.string.protected_apps_secret_decoy_title),
                                subtitle = stringResource(R.string.protected_apps_secret_decoy_desc),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    ZXHaptics.clockTick(view)
                                    navController.navigate(HiddenSpaceSettings)
                                },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    ZXHaptics.clockTick(view)
                                    navController.navigate(AppLock)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = CircleShape,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.protected_apps_lock_options_btn))
                            }
                        }
                    }

                    if (archivedNotifPackages.isNotEmpty() && !hasNotificationAccess) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.zx_media_notify_permission_required),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        ZXHaptics.contextClick(view)
                                        ZXNotificationService.syncComponentState(context, true)
                                        ZXNotificationService.openNotificationAccessSettings(context)
                                    },
                                ) {
                                    Text(stringResource(R.string.zx_media_notify_permission_grant_btn))
                                }
                            }
                        }
                    }

                    // Material 3 Capsule Search Bar & 4-status FilterChip Bar
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        M3CapsuleSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = stringResource(R.string.protected_apps_search_hint),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val filterItems = listOf(
                                ProtectedAppsFilter.ALL to R.string.protected_apps_filter_all,
                                ProtectedAppsFilter.LOCKED to R.string.protected_apps_filter_locked,
                                ProtectedAppsFilter.HIDDEN to R.string.protected_apps_filter_hidden,
                                ProtectedAppsFilter.NOTIF_HIDDEN to R.string.protected_apps_filter_notif_hidden,
                            )
                            filterItems.forEach { (filter, labelRes) ->
                                val selected = activeFilter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        ZXHaptics.clockTick(view)
                                        activeFilter = filter
                                    },
                                    shape = CircleShape,
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    label = { Text(stringResource(labelRes)) },
                                )
                            }
                        }
                    }

                    val allApps = installedApps
                    if (allApps == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    } else {
                        val trimmedQuery = searchQuery.trim().lowercase()
                        val filteredApps = remember(
                            allApps,
                            trimmedQuery,
                            activeFilter,
                            lockedApps,
                            hiddenPackages,
                            archivedNotifPackages,
                        ) {
                            allApps.filter { app ->
                                val matchesQuery = trimmedQuery.isEmpty() ||
                                    app.label.lowercase().contains(trimmedQuery) ||
                                    app.packageName.lowercase().contains(trimmedQuery)
                                val matchesFilter = when (activeFilter) {
                                    ProtectedAppsFilter.ALL -> true
                                    ProtectedAppsFilter.LOCKED -> app.packageName in lockedApps
                                    ProtectedAppsFilter.HIDDEN -> app.packageName in hiddenPackages
                                    ProtectedAppsFilter.NOTIF_HIDDEN -> app.packageName in archivedNotifPackages
                                }
                                matchesQuery && matchesFilter
                            }.sortedWith(
                                compareByDescending<InstalledAppItem> { app ->
                                    app.packageName in lockedApps ||
                                        app.packageName in hiddenPackages ||
                                        app.packageName in archivedNotifPackages
                                }.thenBy { it.label.lowercase() },
                            )
                        }

                        if (filteredApps.isEmpty()) {
                            M3ExpressiveCard {
                                Text(
                                    text = stringResource(R.string.protected_apps_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            M3PreferenceGroup {
                                filteredApps.forEachIndexed { index, app ->
                                    if (index > 0) {
                                        M3GroupDivider(insetStart = 68.dp)
                                    }
                                    val isLocked = app.packageName in lockedApps
                                    val isHidden = app.packageName in hiddenPackages
                                    val isNotifArchived = app.packageName in archivedNotifPackages

                                    ProtectedAppRow(
                                        app = app,
                                        isLocked = isLocked,
                                        isHidden = isHidden,
                                        isNotifArchived = isNotifArchived,
                                        onClick = {
                                            ZXHaptics.clockTick(view)
                                            selectedAppForSheet = app
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Material 3 ModalBottomSheet for per-app protection permissions
    val sheetApp = selectedAppForSheet
    if (sheetApp != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val isLocked = sheetApp.packageName in lockedApps
        val isHidden = sheetApp.packageName in hiddenPackages
        val isNotifArchived = sheetApp.packageName in archivedNotifPackages

        ModalBottomSheet(
            onDismissRequest = { selectedAppForSheet = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle() },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val iconBitmap = rememberCachedAppIcon(
                        packageName = sheetApp.packageName,
                        drawable = sheetApp.icon,
                        sizeDp = 44.dp,
                    )
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = sheetApp.label,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    } else {
                        M3TonalIconContainer(
                            icon = Icons.Rounded.Apps,
                            size = 44.dp,
                            shape = RoundedCornerShape(12.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sheetApp.label,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = sheetApp.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                M3PreferenceGroup(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    M3SwitchPreference(
                        title = stringResource(R.string.protected_apps_level_auth_title),
                        summary = stringResource(R.string.protected_apps_level_auth_desc),
                        icon = Icons.Rounded.Lock,
                        emphasizedIcon = isLocked,
                        checked = isLocked,
                        onCheckedChange = { checked ->
                            val updated = if (checked) {
                                lockedApps + sheetApp.packageName
                            } else {
                                lockedApps - sheetApp.packageName
                            }
                            lockedAppsAdapter.onChange(updated)
                        },
                    )
                    M3GroupDivider(insetStart = 72.dp)
                    M3SwitchPreference(
                        title = stringResource(R.string.protected_apps_level_hide_title),
                        summary = stringResource(R.string.protected_apps_level_hide_desc),
                        icon = Icons.Rounded.VisibilityOff,
                        emphasizedIcon = isHidden,
                        checked = isHidden,
                        onCheckedChange = { checked ->
                            HiddenSpaceStorage.setPackageHidden(context, sheetApp.packageName, checked)
                        },
                    )
                    M3GroupDivider(insetStart = 72.dp)
                    M3SwitchPreference(
                        title = stringResource(R.string.protected_apps_level_notif_title),
                        summary = stringResource(R.string.protected_apps_level_notif_desc),
                        icon = Icons.Rounded.NotificationsOff,
                        emphasizedIcon = isNotifArchived,
                        checked = isNotifArchived,
                        onCheckedChange = { checked ->
                            MediaNotifyStorage.toggleProtectedNotificationPackage(
                                context = context,
                                packageName = sheetApp.packageName,
                                enabled = checked,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtectedQuickActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = highContrastBorderStroke(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtectedAppRow(
    app: InstalledAppItem,
    isLocked: Boolean,
    isHidden: Boolean,
    isNotifArchived: Boolean,
    onClick: () -> Unit,
) {
    val iconBitmap = rememberCachedAppIcon(
        packageName = app.packageName,
        drawable = app.icon,
        sizeDp = 40.dp,
    )
    val activeCount = listOf(isLocked, isHidden, isNotifArchived).count { it }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap,
                contentDescription = app.label,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
        } else {
            M3TonalIconContainer(
                icon = Icons.Rounded.Apps,
                size = 40.dp,
                shape = RoundedCornerShape(12.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (activeCount > 0) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    if (isLocked) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (isHidden) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (isNotifArchived) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.protected_apps_levels_active, activeCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.protected_apps_not_protected),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = null,
            tint = if (activeCount > 0) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(20.dp),
        )
    }
}
