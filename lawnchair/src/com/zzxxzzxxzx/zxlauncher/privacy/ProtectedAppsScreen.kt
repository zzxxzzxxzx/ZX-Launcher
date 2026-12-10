package com.zzxxzzxxzx.zxlauncher.privacy

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.semantics.Role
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
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.AppLock
import app.lawnchair.ui.preferences.navigation.HiddenSpaceSettings
import app.lawnchair.ui.preferences.navigation.NotificationVault
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.media_notify.MediaNotifyStorage
import com.zzxxzzxxzx.zxlauncher.media_notify.ZXNotificationService
import com.zzxxzzxxzx.zxlauncher.ui.accessibility.highContrastBorderStroke
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * LineageOS-inspired unified Protected Apps hub combining:
 * 1. Require Authentication (Biometric App Lock)
 * 2. Hide from Drawer & Search (Hidden Space)
 * 3. Hide & Archive Notifications (Notification Vault)
 *
 * Protected behind Biometric / Device Credential gate before access.
 */
@Keep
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
    var showProtectedOnly by rememberSaveable { mutableStateOf(false) }
    val expandedApps = remember { mutableStateMapOf<String, Boolean>() }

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

    PreferenceLayout(
        label = stringResource(R.string.protected_apps_title),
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
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.protected_apps_locked_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.protected_apps_locked_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FilledTonalButton(
                            onClick = {
                                ZXHaptics.contextClick(view)
                                authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(stringResource(R.string.protected_apps_unlock_btn))
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Direct shortcuts to Notification Vault, Secret Code & Decoy Mode, and App Lock options
                    PreferenceGroup(heading = stringResource(R.string.protected_apps_quick_access_section)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    ZXHaptics.clockTick(view)
                                    navController.navigate(AppLock)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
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

                    // Search & filter controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                )
                            },
                            placeholder = { Text(stringResource(R.string.protected_apps_search_hint)) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !showProtectedOnly,
                                onClick = {
                                    ZXHaptics.clockTick(view)
                                    showProtectedOnly = false
                                },
                                label = { Text(stringResource(R.string.protected_apps_filter_all)) },
                            )
                            FilterChip(
                                selected = showProtectedOnly,
                                onClick = {
                                    ZXHaptics.clockTick(view)
                                    showProtectedOnly = true
                                },
                                label = { Text(stringResource(R.string.protected_apps_filter_protected)) },
                            )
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
                            showProtectedOnly,
                            lockedApps,
                            hiddenPackages,
                            archivedNotifPackages,
                        ) {
                            allApps.filter { app ->
                                val matchesQuery = trimmedQuery.isEmpty() ||
                                    app.label.lowercase().contains(trimmedQuery) ||
                                    app.packageName.lowercase().contains(trimmedQuery)
                                val isAnyProtected = app.packageName in lockedApps ||
                                    app.packageName in hiddenPackages ||
                                    app.packageName in archivedNotifPackages
                                matchesQuery && (!showProtectedOnly || isAnyProtected)
                            }.sortedWith(
                                compareByDescending<InstalledAppItem> { app ->
                                    app.packageName in lockedApps ||
                                        app.packageName in hiddenPackages ||
                                        app.packageName in archivedNotifPackages
                                }.thenBy { it.label.lowercase() },
                            )
                        }

                        if (filteredApps.isEmpty()) {
                            Text(
                                text = stringResource(R.string.protected_apps_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                filteredApps.forEach { app ->
                                    val isLocked = app.packageName in lockedApps
                                    val isHidden = app.packageName in hiddenPackages
                                    val isNotifArchived = app.packageName in archivedNotifPackages
                                    val isExpanded = expandedApps[app.packageName] ?: false

                                    ProtectedAppCard(
                                        app = app,
                                        isLocked = isLocked,
                                        isHidden = isHidden,
                                        isNotifArchived = isNotifArchived,
                                        isExpanded = isExpanded,
                                        expressiveEnabled = expressiveEnabled,
                                        onToggleExpand = {
                                            ZXHaptics.clockTick(view)
                                            expandedApps[app.packageName] = !isExpanded
                                        },
                                        onToggleLock = { checked ->
                                            ZXHaptics.contextClick(view)
                                            val updated = if (checked) {
                                                lockedApps + app.packageName
                                            } else {
                                                lockedApps - app.packageName
                                            }
                                            lockedAppsAdapter.onChange(updated)
                                        },
                                        onToggleHide = { checked ->
                                            ZXHaptics.contextClick(view)
                                            HiddenSpaceStorage.setPackageHidden(context, app.packageName, checked)
                                        },
                                        onToggleArchiveNotifs = { checked ->
                                            ZXHaptics.contextClick(view)
                                            MediaNotifyStorage.toggleProtectedNotificationPackage(
                                                context = context,
                                                packageName = app.packageName,
                                                enabled = checked,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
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
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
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
private fun ProtectedAppCard(
    app: InstalledAppItem,
    isLocked: Boolean,
    isHidden: Boolean,
    isNotifArchived: Boolean,
    isExpanded: Boolean,
    expressiveEnabled: Boolean,
    onToggleExpand: () -> Unit,
    onToggleLock: (Boolean) -> Unit,
    onToggleHide: (Boolean) -> Unit,
    onToggleArchiveNotifs: (Boolean) -> Unit,
) {
    val iconBitmap = remember(app.packageName) {
        runCatching { app.icon?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull()
    }
    val activeCount = listOf(isLocked, isHidden, isNotifArchived).count { it }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (activeCount > 0) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
        },
        border = highContrastBorderStroke(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app.label,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = app.label,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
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
                                style = MaterialTheme.typography.labelSmall,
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
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(
                        id = if (isExpanded) {
                            R.string.privacy_audit_collapse_category
                        } else {
                            R.string.privacy_audit_expand_category
                        },
                        app.label,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = ZXMotionSpecs.spatialSpec(expressiveEnabled),
                ) + fadeIn(
                    animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
                ),
                exit = shrinkVertically(
                    animationSpec = ZXMotionSpecs.spatialSpec(expressiveEnabled),
                ) + fadeOut(
                    animationSpec = ZXMotionSpecs.effectsSpec(expressiveEnabled),
                ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    ProtectionLevelRow(
                        title = stringResource(R.string.protected_apps_level_auth_title),
                        subtitle = stringResource(R.string.protected_apps_level_auth_desc),
                        checked = isLocked,
                        onCheckedChange = onToggleLock,
                    )
                    ProtectionLevelRow(
                        title = stringResource(R.string.protected_apps_level_hide_title),
                        subtitle = stringResource(R.string.protected_apps_level_hide_desc),
                        checked = isHidden,
                        onCheckedChange = onToggleHide,
                    )
                    ProtectionLevelRow(
                        title = stringResource(R.string.protected_apps_level_notif_title),
                        subtitle = stringResource(R.string.protected_apps_level_notif_desc),
                        checked = isNotifArchived,
                        onCheckedChange = onToggleArchiveNotifs,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtectionLevelRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
