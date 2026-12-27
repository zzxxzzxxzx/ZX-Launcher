package com.zzxxzzxxzx.zxlauncher.media_notify

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.LocalNavController
import app.lawnchair.ui.preferences.navigation.NotificationVault
import com.android.launcher3.R
import com.zzxxzzxxzx.zxlauncher.privacy.HiddenSpaceStorage
import com.zzxxzzxxzx.zxlauncher.privacy.InstalledAppItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3GroupDivider
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceGroup
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3PreferenceItem
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SettingsColumnScreen
import com.zzxxzzxxzx.zxlauncher.ui.m3.M3SwitchPreference
import com.zzxxzzxxzx.zxlauncher.ui.motion.ZXHaptics
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaNotifySettingsScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val navController = LocalNavController.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        MediaNotifyStorage.ensureLoaded(context)
    }

    val persisted by MediaNotifyStorage.state.collectAsState()
    val settings = persisted.settings
    var showDigestAppPicker by remember { mutableStateOf(false) }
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

    M3SettingsColumnScreen(
        title = stringResource(R.string.zx_media_notify_title),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        NotificationAccessStatusCard(
            granted = hasNotificationAccess,
            onOpenSettings = {
                ZXNotificationService.syncComponentState(context, true)
                ZXNotificationService.openNotificationAccessSettings(context)
            },
            modifier = Modifier.fillMaxWidth(),
        )

        M3PreferenceGroup(
            heading = stringResource(R.string.zx_notif_vault_section),
        ) {
            M3SwitchPreference(
                title = stringResource(R.string.zx_notif_vault_enable_title),
                summary = stringResource(R.string.zx_notif_vault_enable_desc),
                icon = Icons.Rounded.NotificationsOff,
                checked = settings.notificationVaultEnabled,
                onCheckedChange = { enabled ->
                    MediaNotifyStorage.updateSettings(context) {
                        it.copy(notificationVaultEnabled = enabled)
                    }
                    ZXNotificationService.syncServiceNeed(context)
                },
            )

            if (settings.notificationVaultEnabled) {
                M3GroupDivider()
                M3SwitchPreference(
                    title = stringResource(R.string.zx_notif_vault_quiet_silence_title),
                    summary = stringResource(R.string.zx_notif_vault_quiet_silence_desc),
                    icon = Icons.Rounded.DoNotDisturbOn,
                    checked = settings.quietModeAutoSilence,
                    onCheckedChange = { enabled ->
                        MediaNotifyStorage.updateSettings(context) {
                            it.copy(quietModeAutoSilence = enabled)
                        }
                    },
                )
            }

            M3GroupDivider()
            M3PreferenceItem(
                title = stringResource(R.string.zx_notif_vault_open_title),
                summary = stringResource(
                    R.string.zx_notif_vault_open_desc,
                    persisted.entries.size,
                ),
                icon = Icons.Rounded.NotificationsActive,
                showChevron = true,
                onClick = { navController.navigate(NotificationVault) },
            )
        }

        val pendingDigestCount = remember(persisted.entries, settings.lastDigestDeliveredAtMillis) {
            NotificationDigestHelper.collectUndeliveredDigestEntries(
                entries = persisted.entries,
                lastDeliveredAtMillis = settings.lastDigestDeliveredAtMillis,
            ).size
        }

        M3PreferenceGroup(
            heading = stringResource(R.string.zx_digest_section_title),
            description = stringResource(R.string.zx_digest_enable_desc),
        ) {
            M3SwitchPreference(
                title = stringResource(R.string.zx_digest_enable_title),
                summary = stringResource(R.string.zx_digest_enable_desc),
                icon = Icons.Rounded.Schedule,
                checked = settings.digestEnabled,
                onCheckedChange = { enabled ->
                    MediaNotifyStorage.updateSettings(context) {
                        it.copy(digestEnabled = enabled)
                    }
                    ZXNotificationService.syncServiceNeed(context)
                    NotificationDigestScheduler.sync(context)
                },
            )

            if (settings.digestEnabled) {
                M3GroupDivider(insetStart = 16.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.zx_digest_slots_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NotificationDigestHelper.DEFAULT_SLOT_MINUTES.forEach { slot ->
                            val selected = slot in settings.digestScheduleMinutes
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    ZXHaptics.clockTick(view)
                                    val nextSlots = if (selected) {
                                        settings.digestScheduleMinutes.filterNot { it == slot }
                                            .ifEmpty { listOf(slot) }
                                    } else {
                                        (settings.digestScheduleMinutes + slot).distinct().sorted()
                                    }
                                    MediaNotifyStorage.updateSettings(context) {
                                        it.copy(digestScheduleMinutes = nextSlots)
                                    }
                                    NotificationDigestScheduler.sync(context)
                                },
                                label = { Text(NotificationDigestHelper.formatSlotMinutes(slot)) },
                                shape = RoundedCornerShape(999.dp),
                            )
                        }
                    }
                }

                M3GroupDivider()
                M3PreferenceItem(
                    title = stringResource(R.string.zx_digest_apps_title),
                    summary = stringResource(R.string.zx_digest_apps_summary, settings.digestPackages.size),
                    icon = Icons.Rounded.Apps,
                    showChevron = true,
                    onClick = { showDigestAppPicker = true },
                )

                M3GroupDivider(insetStart = 16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.zx_digest_pending_count, pendingDigestCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = {
                            val delivered = NotificationDigestScheduler.deliverDigestNow(context)
                            ZXHaptics.confirm(view)
                            val msg = if (delivered > 0) {
                                context.getString(R.string.zx_digest_delivered_toast, delivered)
                            } else {
                                context.getString(R.string.zx_digest_empty_toast)
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                    ) {
                        Text(stringResource(R.string.zx_digest_deliver_now_btn))
                    }
                }
            }
        }
    }

    if (showDigestAppPicker) {
        val installedApps by produceState<List<InstalledAppItem>>(initialValue = emptyList(), context) {
            value = withContext(Dispatchers.IO) {
                HiddenSpaceStorage.loadLaunchableApps(context)
                    .sortedBy { it.label.lowercase(Locale.ROOT) }
            }
        }
        var searchQuery by remember { mutableStateOf("") }
        val filteredApps = remember(installedApps, searchQuery) {
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            if (q.isEmpty()) installedApps
            else installedApps.filter {
                it.label.lowercase(Locale.ROOT).contains(q) ||
                    it.packageName.lowercase(Locale.ROOT).contains(q)
            }
        }

        AlertDialog(
            onDismissRequest = { showDigestAppPicker = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.zx_digest_apps_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.zx_digest_apps_search_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            val checked = app.packageName in settings.digestPackages
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        ZXHaptics.clockTick(view)
                                        val next = settings.digestPackages.toMutableSet()
                                        if (checked) next.remove(app.packageName) else next.add(app.packageName)
                                        MediaNotifyStorage.updateSettings(context) {
                                            it.copy(digestPackages = next)
                                        }
                                        ZXNotificationService.syncServiceNeed(context)
                                        NotificationDigestScheduler.sync(context)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = null,
                                )
                                Column(modifier = Modifier.padding(start = 8.dp)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDigestAppPicker = false }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }
}

@Composable
private fun NotificationAccessStatusCard(
    granted: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!granted) {
        com.zzxxzzxxzx.zxlauncher.ui.m3.M3PermissionBannerCard(
            title = stringResource(R.string.zx_media_notify_permission_required),
            description = stringResource(R.string.zx_media_notify_permission_desc),
            actionLabel = stringResource(R.string.zx_media_notify_permission_grant_btn),
            icon = Icons.Rounded.NotificationsActive,
            onActionClick = onOpenSettings,
            modifier = modifier,
        )
        return
    }

    val containerColor = MaterialTheme.colorScheme.secondaryContainer
    val contentColor = MaterialTheme.colorScheme.onSecondaryContainer

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.zx_media_notify_permission_granted),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.zx_media_notify_permission_desc),
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
            )
        }
    }
}
