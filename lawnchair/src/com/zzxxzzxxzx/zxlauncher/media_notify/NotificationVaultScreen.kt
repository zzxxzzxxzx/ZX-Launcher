package com.zzxxzzxxzx.zxlauncher.media_notify

import android.app.Activity
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.lawnchair.applock.AppLockAuthActivity
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3BadgePill
import com.zzxxzzxxzx.zxlauncher.privacy.ObserveSecurityLifecycle
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3ExpressiveCard
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3TonalIconContainer
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXMotionSpecs
import com.zzxxzzxxzx.zxlauncher.ui.motion.expressiveBreathe
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberAnimatorDurationScale
import com.zzxxzzxxzx.zxlauncher.ui.motion.rememberExpressiveMotionEnabled
import androidx.compose.ui.graphics.graphicsLayer

@Composable
fun NotificationVaultScreen(
    modifier: Modifier = Modifier,
) {
    M3SettingsColumnScreen(
        title = stringResource(R.string.zx_notif_vault_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        NotificationVaultContent(
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Reusable Notification Vault panel used in both Settings and Smart App Vault.
 * Enforces Biometric App Lock verification when locked apps are configured,
 * groups notifications by app, and provides Clear All + per-item delete actions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NotificationVaultContent(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val expressiveEnabled = rememberExpressiveMotionEnabled()
    val durationScale = rememberAnimatorDurationScale()
    val persisted by MediaNotifyStorage.state.collectAsState()
    val entries = persisted.entries
    val requiresBiometric = remember(persisted, context) {
        MediaNotifyStorage.requiresBiometricForVault(context)
    }

    var isUnlocked by remember(requiresBiometric) { mutableStateOf(!requiresBiometric) }
    var promptLaunched by remember { mutableStateOf(false) }

    ObserveSecurityLifecycle(enableFlagSecure = true) {
        if (requiresBiometric) {
            isUnlocked = false
            promptLaunched = false
        }
    }
    var showClearAllDialog by remember { mutableStateOf(false) }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }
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

    LaunchedEffect(Unit) {
        MediaNotifyStorage.ensureLoaded(context)
    }

    LaunchedEffect(requiresBiometric, isUnlocked) {
        if (requiresBiometric && !isUnlocked && !promptLaunched) {
            promptLaunched = true
            authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!isUnlocked) {
            M3ExpressiveCard(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    M3TonalIconContainer(
                        icon = Icons.Rounded.Lock,
                        emphasized = true,
                        size = 56.dp,
                        modifier = Modifier.expressiveBreathe(minScale = 0.96f, maxScale = 1.05f),
                    )
                    Text(
                        text = stringResource(R.string.zx_notif_vault_locked_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.zx_notif_vault_locked_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FilledTonalButton(
                        onClick = {
                            authLauncher.launch(AppLockAuthActivity.createSettingsGateIntent(context))
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.zx_notif_vault_unlock_btn))
                    }
                }
            }
            return@Column
        }

        if (!hasNotificationAccess) {
            com.zzxxzzxxzx.zxlauncher.ui.m3.M3PermissionBannerCard(
                title = stringResource(R.string.zx_media_notify_permission_required),
                description = stringResource(R.string.zx_media_notify_permission_desc),
                actionLabel = stringResource(R.string.zx_media_notify_permission_grant_btn),
                icon = Icons.Rounded.NotificationsOff,
                onActionClick = {
                    ZXNotificationService.syncComponentState(context, true)
                    ZXNotificationService.openNotificationAccessSettings(context)
                },
            )
        }

        if (entries.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.zx_notif_vault_count_summary, entries.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { showClearAllDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(18.dp),
                    )
                    Text(stringResource(R.string.zx_notif_vault_clear_all))
                }
            }
        }

        if (entries.isEmpty()) {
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
                        icon = Icons.Rounded.NotificationsOff,
                        emphasized = false,
                        size = 52.dp,
                        modifier = Modifier.expressiveBreathe(minScale = 0.96f, maxScale = 1.05f),
                    )
                    Text(
                        text = stringResource(R.string.zx_notif_vault_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            val grouped = remember(entries) {
                entries
                    .groupBy { it.packageName }
                    .entries
                    .sortedByDescending { (_, list) -> list.maxOfOrNull { it.postedAtMillis } ?: 0L }
            }

            grouped.forEach { (packageName, appEntries) ->
                key(packageName) {
                    val appLabel = appEntries.firstOrNull()?.appLabel ?: packageName
                    val isExpanded = expandedGroups[packageName] ?: true

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        ZXHaptics.clockTick(view)
                                        expandedGroups[packageName] = !isExpanded
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.zx_notif_vault_group_count,
                                            appEntries.size,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        ZXHaptics.contextClick(view)
                                        MediaNotifyStorage.deleteAppEntries(context, packageName)
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.zx_notif_vault_clear_app),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }

                                val chevronRotation by animateFloatAsState(
                                    targetValue = if (isExpanded) 180f else 0f,
                                    animationSpec = ZXMotionSpecs.expressivePopSpec(expressiveEnabled, durationScale),
                                    label = "notif_group_chevron_$packageName",
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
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
                                    appEntries.forEachIndexed { index, item ->
                                        key(item.id) {
                                            if (index > 0) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(horizontal = 14.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant,
                                                )
                                            }
                                            val dismissState = rememberSwipeToDismissBoxState(
                                                confirmValueChange = { value ->
                                                    if (value == SwipeToDismissBoxValue.EndToStart) {
                                                        ZXHaptics.contextClick(view)
                                                        MediaNotifyStorage.deleteEntry(context, item.id)
                                                        true
                                                    } else {
                                                        false
                                                    }
                                                },
                                            )
                                            SwipeToDismissBox(
                                        state = dismissState,
                                        enableDismissFromStartToEnd = false,
                                        backgroundContent = {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(MaterialTheme.colorScheme.errorContainer)
                                                    .padding(horizontal = 16.dp),
                                                contentAlignment = Alignment.CenterEnd,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Delete,
                                                    contentDescription = stringResource(R.string.zx_notif_vault_delete_item),
                                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        },
                                    ) {
                                        NotificationVaultItemRow(
                                            entry = item,
                                            onDelete = {
                                                ZXHaptics.contextClick(view)
                                                MediaNotifyStorage.deleteEntry(context, item.id)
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
            }
        }
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.zx_notif_vault_clear_all_title)) },
            text = { Text(stringResource(R.string.zx_notif_vault_clear_all_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        ZXHaptics.confirm(view)
                        MediaNotifyStorage.clearAllEntries(context)
                        showClearAllDialog = false
                    },
                ) {
                    Text(stringResource(R.string.zx_notif_vault_clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun NotificationVaultItemRow(
    entry: NotificationVaultEntry,
    onDelete: () -> Unit,
) {
    val timeText = remember(entry.postedAtMillis) {
        DateUtils.getRelativeTimeSpanString(
            entry.postedAtMillis,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
        ).toString()
    }
    val reasonLabel = when (entry.reason) {
        VaultCaptureReason.LOCKED_APP -> stringResource(R.string.zx_notif_vault_reason_locked)
        VaultCaptureReason.FOCUS_MODE -> stringResource(R.string.zx_notif_vault_reason_focus)
        VaultCaptureReason.PROTECTED_APP -> stringResource(R.string.protected_apps_notif_reason)
        VaultCaptureReason.DIGEST_BATCH -> stringResource(R.string.zx_notif_vault_reason_digest)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (entry.title.isNotBlank()) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Text(
                    text = "$reasonLabel • $timeText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
            if (entry.text.isNotBlank()) {
                Text(
                    text = entry.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.zx_notif_vault_delete_item),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
